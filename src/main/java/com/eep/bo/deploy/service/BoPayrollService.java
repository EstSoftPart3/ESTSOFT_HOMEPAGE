package com.eep.bo.deploy.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.eep.mapper.BoDeployMapper;

/**
 * 월 급여대장. 마감 전 달은 열 때마다 투입 건으로 기본·식대·상여를 다시 계산하고, 사람이 고친 칸은 건드리지 않는다.
 * 공제는 급여대장·사업소득대장 파일에서 불러온다(세금은 계산하지 않는다).
 */
@Service
public class BoPayrollService {

	static final List<String> PAY_FIELDS = Arrays.asList("BASE_AMT", "MEAL_AMT", "RESEARCH_AMT", "DRIVE_AMT", "CHILD_AMT", "BONUS_AMT", "FUEL_AMT");
	static final List<String> DED_FIELDS = Arrays.asList("NP_AMT", "HI_AMT", "LTC_AMT", "EI_AMT", "ACC_AMT", "IT_AMT", "LIT_AMT",
			"NP_SETTLE", "HI_SETTLE", "EI_SETTLE", "LTC_SETTLE", "IT_SETTLE", "LIT_SETTLE", "MUTUAL_AMT", "ETC_DED");
	/** 자동으로 채우는 칸. 사람이 고치면 MANUAL_FIELDS 에 남기고, 빈 값으로 고치면 다시 자동이 된다 */
	private static final List<String> AUTO_FIELDS = Arrays.asList("BASE_AMT", "MEAL_AMT", "BONUS_AMT", "RESEARCH_AMT", "DRIVE_AMT", "CHILD_AMT", "FUEL_AMT");
	/** 인사카드 계약 구성에서 채우는 고정 수당(순서 = monthPay 의 2~5번) */
	static final List<String> ALLOW_FIELDS = Arrays.asList("RESEARCH_AMT", "DRIVE_AMT", "CHILD_AMT", "FUEL_AMT");
	/** 공제가 있어야 하는 고용형태. 기타계약·외부업체·사업자프리는 공제가 없는 것이 정상이다 */
	/** 특고 자동 공제 칸(PayCalc.specialDed 순서) */
	static final List<String> SP_DED = Arrays.asList("EI_AMT", "ACC_AMT", "IT_AMT", "LIT_AMT");
	/** 정규·수습 자동 공제 칸(sync 의 값 순서) */
	static final List<String> REG_DED = Arrays.asList("NP_AMT", "HI_AMT", "LTC_AMT", "EI_AMT", "IT_AMT", "LIT_AMT");

	/** 지난 달들(가까운 달부터)의 { 연금, 건강, 요양, 나온 달 수 } 중 가장 많이 나온 값(같으면 가까운 달). 0 이 아닌 값이 없으면 null */
	static long[] carriedIns(List<Map<String, Object>> past) {
		Map<String, Integer> cnt = new LinkedHashMap<>();
		Map<String, long[]> val = new HashMap<>();
		for (Map<String, Object> r : past) {
			long[] v = { n(r.get("NP_AMT")), n(r.get("HI_AMT")), n(r.get("LTC_AMT")) };
			if (v[0] + v[1] <= 0) continue;
			String k = v[0] + "/" + v[1] + "/" + v[2];
			cnt.merge(k, 1, Integer::sum);
			val.putIfAbsent(k, v);
		}
		String best = null;
		for (Map.Entry<String, Integer> e : cnt.entrySet()) if (best == null || e.getValue() > cnt.get(best)) best = e.getKey();
		if (best == null) return null;
		long[] v = val.get(best);
		// 장기요양은 이어받지 않고 건강보험에서 다시 계산(엑셀 대장 33,180 → 공단 33,170, 임은수 12/10)
		return new long[] { v[0], v[1], PayCalc.ltc(v[1]), cnt.get(best) };
	}

	/** 이어받은 공제 칸: 연금·건강은 지난달과 같은 값, 고용은 지난달 0(연금·건강은 있음)이라 0 */
	static List<String> carried(Map<String, Object> r, Map<String, Object> p) {
		List<String> out = new ArrayList<>();
		if (p == null) return out;
		for (String f : new String[] { "NP_AMT", "HI_AMT" }) if (n(r.get(f)) > 0 && n(r.get(f)) == n(p.get(f))) out.add(f);
		if (n(r.get("EI_AMT")) == 0 && n(p.get("EI_AMT")) == 0 && n(p.get("NP_AMT")) + n(p.get("HI_AMT")) > 0) out.add("EI_AMT");
		return out;
	}

	/** 특고 공제 자동 계산을 시작한 달(12/1 사용자). 그 전 달 공제는 투입현황·대장에서 넣은 값 그대로(📄) */
	static final String SP_AUTO_FROM = "2026-11";
	/** 상조회비를 지난달 값으로 이어받기 시작하는 달(11월은 사람이 맞춰 둔 값이라 건드리지 않는다) */
	static final String MUTUAL_FROM = "2026-12";
	/** 정규·수습이 기본으로 내는 상조회비 */
	static final long MUTUAL_DEFAULT = 20000;
	private static final Set<String> NEED_DED =new HashSet<>(Arrays.asList("REGULAR", "PROBATION", "SPECIAL", PayCalc.FREE, PayCalc.FEE_FREE, PayCalc.REF_FREE, "EMP_INS"));
	private static final String SS_IMPORT = "payImport";
	/** 상여 칩 키워드. 이 칩의 ✕ 는 숨김이 아니라 그 달 상여 제외다 */
	static final String BONUS_K = "상여";
	/** 급여 줄이 없는 추천인의 인재추천비 줄: 투입 건 없이 외부기타 형태로 기본 칸에 금액 */
	static final String REFERRAL_TYPE = "EXTERNAL_ETC", REFERRAL_K = "퇴사한 추천인";

	static boolean isReferral(Map<String, Object> plan) {
		return Boolean.TRUE.equals(plan.get("REFERRAL"));
	}

	@Autowired
	private BoDeployMapper mapper;

	@Autowired
	private com.eep.bo.staff.service.StaffContractService contracts;

	@Autowired
	private com.eep.bo.staff.service.StaffVacationService vacations;

	@Autowired
	private PayBonusItemService bonusItems;

	@Autowired
	private DeployPriceService prices;

	@Autowired
	private PayTaxInfoService taxInfo;

	@Autowired
	private SeveranceService severance;

	/** 퇴직금 저장. 급여 줄 표시는 없고 수정이력(귀속월)에만 남긴다(12/2 사용자) */
	public Map<String, Object> saveSeverance(Map<String, Object> p, String loginId) {
		Map<String, Object> r = severance.save(p, loginId);
		@SuppressWarnings("unchecked")
		Map<String, Object> b = (Map<String, Object>) r.remove("BEFORE");
		String nm = SeveranceService.MID.equals(r.get("KIND_CD")) ? "중간정산" : "퇴직금";
		change(str(r.get("PAY_YM")), r.get("STAFF_SQ"), "SEVERANCE", b == null ? null : b.get("AMT"), r.get("AMT"), nm + (b == null ? " 등록" : " 수정") + " " + r.get("START_DT") + "~" + r.get("END_DT"), loginId);
		return r;
	}

	public void deleteSeverance(int sevSq, String loginId) {
		Map<String, Object> r = severance.delete(sevSq);
		change(str(r.get("PAY_YM")), r.get("STAFF_SQ"), "SEVERANCE", r.get("AMT"), null, (SeveranceService.MID.equals(r.get("KIND_CD")) ? "중간정산" : "퇴직금") + " 삭제", loginId);
	}

	public Object severanceStaff(int sevSq) {
		return severance.one(sevSq).get("STAFF_SQ");
	}

	public List<Map<String, Object>> severanceList() {
		return severance.list();
	}

	/** 상여 줄 넣기·고치기(사람이 넣는 상여, 여러 건). 급여 수정이력에 남긴다 */
	public long saveBonusItem(Map<String, Object> p, String loginId) {
		long sq = bonusItems.save(p, loginId);
		String mode = str(p.get("MODE")), what = p.get("KIND_NM") + " " + p.get("AMT") + ("MONTHLY".equals(mode) ? " 매달" + (str(p.get("END_YM")).isEmpty() ? "" : "~" + p.get("END_YM")) : "COUNT".equals(mode) ? " " + p.get("COUNT") + "회" : "");
		if (what.length() > 30) what = what.substring(0, 30); // 수정이력 값 칸 길이(긴 종류 이름이면 넘쳐 저장이 실패하던 것)
		change(str(p.get("START_YM")), p.get("STAFF_SQ") == null || str(p.get("STAFF_SQ")).isEmpty() ? bonusItems.staffOf(sq) : p.get("STAFF_SQ"), "BONUS_ITEM", null, what, str(p.get("ITEM_SQ")).isEmpty() ? "상여 줄 추가" : "상여 줄 수정", loginId);
		return sq;
	}

	public void deleteBonusItem(long itemSq, String ym, String loginId) {
		Object staff = bonusItems.staffOf(itemSq);
		bonusItems.delete(itemSq);
		change(ym, staff, "BONUS_ITEM", null, null, "상여 줄 삭제", loginId);
	}

	public void stopBonusItem(long itemSq, String ym, String loginId) {
		Object staff = bonusItems.staffOf(itemSq);
		bonusItems.stop(itemSq, ym, loginId);
		change(ym, staff, "BONUS_ITEM", null, null, "상여 줄 이 달부터 멈춤", loginId);
	}

	public List<Map<String, Object>> bonusItemList(int staffSq) {
		return bonusItems.list(staffSq);
	}

	/** 이전 상여 전체보기(피드백 79): 마감된 달에 실제로 나간 상여를 종류별 줄로, 최근 달 먼저. 업체 계약·퇴사한 사람도 포함 */
	public List<Map<String, Object>> paidBonuses() {
		Map<String, List<Map<String, Object>>> plans = BonusCalc.byRecipient(bonusPlans()), items = new HashMap<>();
		bonusItems.all().forEach(i -> items.computeIfAbsent(str(i.get("STAFF_SQ")), k -> new ArrayList<>()).add(i));
		List<Map<String, Object>> out = new ArrayList<>();
		bonusItems.paidRows().forEach(r -> out.addAll(PayBonusItemService.paidLines(r, items.getOrDefault(str(r.get("STAFF_SQ")), new ArrayList<>()), plans.getOrDefault(str(r.get("STAFF_SQ")), new ArrayList<>()))));
		return out;
	}

	public Object bonusItemStaff(long itemSq) {
		return bonusItems.staffOf(itemSq);
	}

	public boolean closed(String ym) {
		return "Y".equals(mapper.selectClosed(one("YM", ym)));
	}

	/** 마지막으로 마감한 급여 달(없으면 null) */
	public String lastClosedYm() {
		return mapper.selectLastClosedYm();
	}

	static final List<String> ADJ_KINDS =Arrays.asList("SALE", "BASE");

	/** 그 달 그 투입 건에 걸리는 조정 목록(kind = SALE 실매출 / BASE 기본급). 그 달에 넣은 것과 앞 달부터 매달 유지 중인 것 */
	public List<Map<String, Object>> adjList(String ym, Object deploySq, String kind) {
		checkYm(ym);
		require(ADJ_KINDS.contains(kind), "조정 종류가 올바르지 않습니다.");
		Map<String, Object> q = one("APPLY_YM", ym);
		q.put("DEPLOY_SQ", deploySq);
		q.put("KIND_CD", kind);
		return mapper.selectPayAdjs(q);
	}

	/**
	 * 조정 한 건 추가: 그 달 그 투입 건의 실매출(SALE)·기본급(BASE)에 금액(+ 더함 / − 뺌)과 사유를 남긴다. 여러 건을 넣을 수 있고 합계가 더해진다.
	 * keep 이면 그 달부터 매달 같은 금액·사유로 적용된다(멈출 때까지). 실매출은 급여·영업이익·매출 현황에, 기본급은 그 계약 줄 기본에 들어간다. 투입 수정이력에도 남긴다
	 */
	public void addAdj(String ym, Object deploySq, String kind, String amt, String reason, boolean keep, String loginId) {
		checkYm(ym);
		require(ADJ_KINDS.contains(kind), "조정 종류가 올바르지 않습니다.");
		require(!closed(ym), "마감된 달은 고칠 수 없습니다. 마감을 해제한 뒤 고쳐 주세요.");
		Map<String, Object> q = one("YM", ym);
		q.put("DEPLOY_SQ", deploySq);
		Map<String, Object> d = mapper.selectDeployOne(q);
		require(d != null, "투입 건을 찾지 못했습니다. 새로 고쳐 주세요.");
		long v = adjAmt(amt);
		String why = adjWhy(reason);
		require(!keep || mapper.countClosedBetween(one("FROM_YM", ym)) == 0, "뒤에 마감된 달이 있어 매달 유지로 넣을 수 없습니다. 이 달만 넣어 주세요.");
		q.put("KIND_CD", kind);
		q.put("AMT", v);
		q.put("REASON", why);
		q.put("KEEP_YN", keep ? "Y" : "N");
		q.put("UPDT_EMPLY_ID", loginId);
		mapper.insertPayAdj(q);
		if ("BASE".equals(kind)) {
			shiftManualBase(ym, d.get("STAFF_SQ"), deploySq, v, loginId);
		}
		adjHistory(d, kind, null, adjText(ym, v, why, keep, null), loginId);
	}

	private static long adjAmt(String amt) {
		String a = amt == null ? "" : amt.replaceAll("[,\\s원]", "");
		require(a.matches("-?\\d{1,12}") && Long.parseLong(a) != 0, "금액은 0 이 아닌 숫자로 넣어 주세요(뺄 때는 앞에 -). 없애려면 삭제하세요.");
		return Long.parseLong(a);
	}

	private static String adjWhy(String reason) {
		String why = reason == null ? "" : reason.trim();
		require(!why.isEmpty(), "사유를 적어 주세요.");
		require(why.length() <= 300, "사유는 300자까지 적을 수 있습니다.");
		return why;
	}

	private static String adjText(Object ym, Object amt, Object why, boolean keep, Object endYm) {
		return ym + (keep ? "부터 매달" + (endYm == null || str(endYm).isEmpty() ? "" : "(~" + endYm + ")") : "") + " " + amt + " (" + why + ")";
	}

	private Map<String, Object> adjOne(Object adjSq) {
		List<Map<String, Object>> found = mapper.selectPayAdjs(one("ADJ_SQ", adjSq));
		require(!found.isEmpty(), "조정을 찾지 못했습니다. 새로 고쳐 주세요.");
		return found.get(0);
	}

	/** 이 조정이 걸리는 달(넣은 달, 매달 유지면 끝 달까지) 가운데 마감된 달이 있는지. 있으면 고치거나 지울 때 마감된 달 금액이 바뀐다 */
	private boolean touchesClosed(Map<String, Object> j) {
		Map<String, Object> q = one("FROM_YM", j.get("PAY_YM"));
		q.put("TO_YM", "Y".equals(j.get("KEEP_YN")) ? (str(j.get("END_YM")).isEmpty() ? null : j.get("END_YM")) : j.get("PAY_YM"));
		return mapper.countClosedBetween(q) > 0;
	}

	/**
	 * 조정 한 건의 금액·사유·매달 유지 고치기(keep: Y/N, null 이면 그대로). 기본급 조정은 바뀐 차이만큼 직접 넣은 급여 기본에도 반영한다(shiftManualBase, 넣은 달만).
	 * 마감된 달에 걸린 조정은 고치지 못한다 — 「이 달부터 멈춤」으로 끝내고 새로 넣는다
	 */
	public void updateAdj(Object adjSq, String amt, String reason, String keep, String loginId) {
		Map<String, Object> j = adjOne(adjSq);
		String ym = str(j.get("PAY_YM")), kind = str(j.get("KIND_CD"));
		require(!touchesClosed(j), "마감된 달에 걸린 조정은 고칠 수 없습니다. 매달 유지 중이면 「이 달부터 멈춤」으로 끝내고 새로 넣어 주세요.");
		long v = adjAmt(amt);
		String why = adjWhy(reason);
		boolean was = "Y".equals(j.get("KEEP_YN")), now = keep == null ? was : "Y".equals(keep);
		require(!now || was || mapper.countClosedBetween(one("FROM_YM", ym)) == 0, "뒤에 마감된 달이 있어 매달 유지로 바꿀 수 없습니다.");
		if (v == n(j.get("AMT")) && why.equals(str(j.get("REASON"))) && was == now) {
			return;
		}
		Object end = now && was ? j.get("END_YM") : null;
		Map<String, Object> q = one("ADJ_SQ", adjSq);
		q.put("AMT", v);
		q.put("REASON", why);
		q.put("KEEP_YN", now ? "Y" : "N");
		q.put("END_YM", end);
		q.put("UPDT_EMPLY_ID", loginId);
		mapper.updatePayAdj(q);
		Map<String, Object> d = mapper.selectDeployOne(one("DEPLOY_SQ", j.get("DEPLOY_SQ")));
		if (d != null) {
			if ("BASE".equals(kind) && v != n(j.get("AMT"))) {
				shiftManualBase(ym, d.get("STAFF_SQ"), j.get("DEPLOY_SQ"), v - n(j.get("AMT")), loginId);
			}
			adjHistory(d, kind, adjText(ym, j.get("AMT"), j.get("REASON"), was, j.get("END_YM")), adjText(ym, v, why, now, end), loginId);
		}
	}

	/** 매달 유지 중인 조정을 ym 부터 멈춘다(끝 달 = ym 전달). 앞 달들(마감 포함)은 그대로 */
	public void stopAdj(Object adjSq, String ym, String loginId) {
		checkYm(ym);
		Map<String, Object> j = adjOne(adjSq);
		String from = str(j.get("PAY_YM")), kind = str(j.get("KIND_CD"));
		require("Y".equals(j.get("KEEP_YN")), "매달 유지 중인 조정만 멈출 수 있습니다.");
		require(ym.compareTo(from) > 0, "넣은 달에서는 멈출 수 없습니다. 수정에서 매달 유지를 끄거나 삭제해 주세요.");
		Map<String, Object> c = one("FROM_YM", ym);
		c.put("TO_YM", str(j.get("END_YM")).isEmpty() ? null : j.get("END_YM"));
		require(mapper.countClosedBetween(c) == 0, "이 달이나 뒤 달이 마감되어 있어 멈출 수 없습니다. 마감을 해제한 뒤 해 주세요.");
		String end = YearMonth.parse(ym).minusMonths(1).toString();
		Map<String, Object> q = one("ADJ_SQ", adjSq);
		q.put("AMT", j.get("AMT"));
		q.put("REASON", j.get("REASON"));
		q.put("KEEP_YN", "Y");
		q.put("END_YM", end);
		q.put("UPDT_EMPLY_ID", loginId);
		mapper.updatePayAdj(q);
		Map<String, Object> d = mapper.selectDeployOne(one("DEPLOY_SQ", j.get("DEPLOY_SQ")));
		if (d != null) {
			adjHistory(d, kind, adjText(from, j.get("AMT"), j.get("REASON"), true, j.get("END_YM")), adjText(from, j.get("AMT"), j.get("REASON"), true, end), loginId);
		}
	}

	/** 조정 한 건 삭제. 마감된 달에 걸린 조정은 지우지 못한다(매달 유지면 「이 달부터 멈춤」) */
	public void deleteAdj(Object adjSq, String loginId) {
		Map<String, Object> j = adjOne(adjSq);
		String ym = str(j.get("PAY_YM")), kind = str(j.get("KIND_CD"));
		require(!touchesClosed(j), "마감된 달에 걸린 조정은 지울 수 없습니다. 매달 유지 중이면 「이 달부터 멈춤」을 눌러 주세요.");
		Map<String, Object> d = mapper.selectDeployOne(one("DEPLOY_SQ", j.get("DEPLOY_SQ")));
		mapper.deletePayAdj(one("ADJ_SQ", adjSq));
		if (d != null) {
			if ("BASE".equals(kind)) {
				shiftManualBase(ym, d.get("STAFF_SQ"), j.get("DEPLOY_SQ"), -n(j.get("AMT")), loginId);
			}
			adjHistory(d, kind, adjText(ym, j.get("AMT"), j.get("REASON"), "Y".equals(j.get("KEEP_YN")), j.get("END_YM")), null, loginId);
		}
	}
	/** 조정이 걸린 투입 건의 사람(시크릿 가림 확인용). 없으면 null */
	public Object adjStaff(Object adjSq) {
		List<Map<String, Object>> found = mapper.selectPayAdjs(one("ADJ_SQ", adjSq));
		Map<String, Object> d = found.isEmpty() ? null : mapper.selectDeployOne(one("DEPLOY_SQ", found.get(0).get("DEPLOY_SQ")));
		return d == null ? null : d.get("STAFF_SQ");
	}

	private void adjHistory(Map<String, Object> d, String kind, String before, String after, String loginId) {
		Map<String, Object> h = new HashMap<>();
		h.put("DEPLOY_SQ", d.get("DEPLOY_SQ"));
		h.put("STAFF_SQ", d.get("STAFF_SQ"));
		h.put("FIELD", kind + "_ADJ");
		h.put("BEFORE_VAL", before);
		h.put("AFTER_VAL", after);
		h.put("REASON", ("SALE".equals(kind) ? "실매출 조정" : "기본급 조정") + (after == null ? " 삭제" : before == null ? " 추가" : " 수정"));
		h.put("EMPLY_ID", loginId);
		mapper.insertDeployChange(h);
	}

	/**
	 * 기본급 조정이 급여 기본에 들어가는 길: 자동 계산이면 다음 계산(sync) 때 더해지고, 업체 몫 계약 줄은 읽을 때 더해진다(selectPayrollDetails).
	 * 사람이 직접 넣은 급여 기본(MANUAL BASE_AMT)은 다시 계산하지 않으므로 여기서 그 값에 조정만큼 바로 더한다
	 */
	private void shiftManualBase(String ym, Object staffSq, Object deploySq, long delta, String loginId) {
		Map<String, Object> q = one("YM", ym);
		q.put("STAFF_SQ", staffSq);
		List<Map<String, Object>> rows = mapper.selectPayrollRows(q);
		if (rows.isEmpty() || !manual(rows.get(0)).contains("BASE_AMT")) {
			return;
		}
		List<Map<String, Object>> ds = mapper.selectPayrollDetails(q);
		boolean hasOwn = ds.stream().anyMatch(x -> PayCalc.isOwn(str(x.get("DEPLOY_TYPE"))));
		Map<String, Object> d = ds.stream().filter(x -> str(x.get("DEPLOY_SQ")).equals(str(deploySq))).findFirst().orElse(null);
		if (d == null || (hasOwn && !PayCalc.isOwn(str(d.get("DEPLOY_TYPE"))))) {
			return; // 업체 몫 계약 줄: 급여 기본이 아니다
		}
		Map<String, Object> cur = rows.get(0);
		long value = n(cur.get("BASE_AMT")) + delta;
		q.put("FIELD", "BASE_AMT");
		q.put("VALUE", value);
		q.put("MANUAL_FIELDS", str(cur.get("MANUAL_FIELDS")));
		q.put("UPDT_EMPLY_ID", loginId);
		mapper.updatePayrollField(q);
		change(ym, staffSq, "BASE_AMT", cur.get("BASE_AMT"), value, "기본급 조정 " + (delta > 0 ? "+" : "") + delta, loginId);
	}

	/** 그 달 대장. 마감 전이면 먼저 다시 계산한다 */
	public Map<String, Object> month(String ym) {
		checkYm(ym);
		boolean closed = closed(ym);
		if (!closed) {
			sync(ym);
		}
		List<Map<String, Object>> raw = mapper.selectPayrollRows(one("YM", ym));
		if (!closed) {
			// 계산식 설명에 무급휴가 차감을 보이려고(sync 와 같은 휴가). 마감 달은 저장된 값 그대로라 붙이지 않는다
			Map<Object, List<Map<String, Object>>> un = vacations.unpaid(ym);
			Map<String, List<Map<String, Object>>> bySq = new HashMap<>();
			un.forEach((k, v) -> bySq.put(String.valueOf(k), v));
			raw.forEach(r -> { if (bySq.containsKey(String.valueOf(r.get("STAFF_SQ")))) r.put("UNPAID", bySq.get(String.valueOf(r.get("STAFF_SQ")))); });
		}
		List<Map<String, Object>> rows = derive(raw, mapper.selectPayrollDetails(one("YM", ym)));
		claims(ym, rows);
		// 정규 자동 공제 근거(🧮 말풍선)와 소득세 가족·자녀 수
		Map<String, int[]> ti = taxInfo.all();
		rows.stream().filter(r -> REG_DED.equals(r.get("DED_AUTO"))).forEach(r -> {
			int[] t = ti.getOrDefault(String.valueOf(r.get("STAFF_SQ")), new int[] { 1, 0 });
			long tax = n(r.get("BASE_AMT")) + n(r.get("BONUS_AMT"));
			r.put("TAX_FAM", t[0]);
			r.put("TAX_CHILD", t[1]);
			r.put("DED_HOW", "과세 급여(기본+상여) " + won(tax) + "\n소득세 = 간이세액표(가족 " + t[0] + "명 · 8~20세 자녀 " + t[1] + "명) " + won(SalaryTax.incomeTax(tax, t[0], t[1]))
					+ " · 지방소득세 10%\n고용 = 과세 급여 × " + BigDecimal.valueOf(PayCalc.REG_EI_R, 3).stripTrailingZeros().toPlainString() + "%"
					+ "\n요양 = 건강보험 × 13.14%\n연금·건강(🔁) = 지난 3달에 가장 많이 나온 값을 이어받음(새 입사는 기본 × 요율)\n(10원 미만 버림 · 소득세 칸의 🧮 를 누르면 가족·자녀 수 고침)");
		});
		Map<Object, Map<String, Object>> prev = new HashMap<>();
		derive(mapper.selectPayrollRows(one("YM", YearMonth.parse(ym).minusMonths(1).toString())), new ArrayList<>()).forEach(r -> prev.put(r.get("STAFF_SQ"), r));
		// 정규 공제 중 지난달 값을 이어받은 칸(🔁): 연금·건강이 지난달과 같으면, 고용은 지난달 0 이라 0 인 임원
		rows.stream().filter(r -> REG_DED.equals(r.get("DED_AUTO"))).forEach(r -> r.put("DED_CARRY", carried(r, prev.get(r.get("STAFF_SQ")))));
		Map<String, List<Map<String, Object>>> plans = BonusCalc.byRecipient(bonusPlans());
		retire(ym, rows, plans);
		Map<String, List<Map<String, Object>>> lines = bonusItems.byMonth(ym);
		// 꼬리표 색: 직접 넣은 줄도 이름이 상여관리 상여와 겹치면(취업축하 ⊂ 취업축하금) 그 종류(REPEAT·ONCE)를 붙인다
		List<Map<String, Object>> masters = mapper.selectBonusList();
		lines.values().forEach(l -> l.forEach(i -> {
			String k = str(i.get("KIND_NM"));
			for (Map<String, Object> b : masters) {
				String nm = str(b.get("BONUS_NM"));
				if (k.length() >= 3 && !nm.isEmpty() && (nm.contains(k) || k.contains(nm))) { i.put("BONUS_KIND", b.get("KIND_CD")); break; }
			}
		}));
		for (Map<String, Object> r : rows) {
			r.put("BONUS_PLAN", plans.getOrDefault(String.valueOf(r.get("STAFF_SQ")), new ArrayList<>()));
			r.put("BONUS_ITEMS", lines.getOrDefault(String.valueOf(r.get("STAFF_SQ")), new ArrayList<>()));
			Map<String, Object> p = prev.get(r.get("STAFF_SQ"));
			List<Map<String, Object>> flags = flags(r);
			if (p != null && n(p.get("NET")) > 0 && n(r.get("NET")) > 0) {
				double pct = Math.round((n(r.get("NET")) - n(p.get("NET"))) * 1000.0 / n(p.get("NET"))) / 10.0;
				r.put("DELTA_PCT", pct);
			}
			// 지난달과 달라진 칸(12/1 사용자: 실지급 % 말고 무엇이 바뀌었는지). 칩 키는 「변동」 고정(확인 ✕ 가 달마다 유지되게), 글자는 「≠ 지난달 n」
			if (p != null) {
				List<String> diff = new ArrayList<>();
				for (String[] c : CHANGE_COLS) {
					long a = n(p.get(c[0])), b = n(r.get(c[0]));
					if (a != b) diff.add(c[1] + " " + won(a) + " → " + won(b) + " (" + signed(b - a) + ")");
				}
				if (!str(p.get("EMP_TYPE_CD")).equals(str(r.get("EMP_TYPE_CD")))) diff.add(0, "형태 " + p.get("EMP_TYPE_CD") + " → " + r.get("EMP_TYPE_CD"));
				if (!diff.isEmpty()) {
					flag(flags, CHANGE_K, String.join("\n", diff) + "\n─\n실지급 " + won(n(p.get("NET"))) + " → " + won(n(r.get("NET"))) + " (" + signed(n(r.get("NET")) - n(p.get("NET"))) + ")");
					flags.get(flags.size() - 1).put("L", "≠ 지난달 " + diff.size());
				}
			}
		}
		Map<String, Object> out = new HashMap<>();
		out.put("rows", rows);
		out.put("closed", closed);
		out.put("SEVERANCE", severanceOf(ym, rows));
		// 확인 완료(✕)한 칩은 빼고, 메모·수정이력 건수를 붙인다
		Map<String, Object> q = one("YM", ym);
		Map<String, Set<String>> acks = new HashMap<>();
		mapper.selectAcks(q).forEach(a -> acks.computeIfAbsent(String.valueOf(a.get("STAFF_SQ")), k -> new HashSet<>()).add(str(a.get("FLAG_K"))));
		Map<String, Long> memo = counts(mapper.selectMemoCounts(q)), chg = counts(mapper.selectChangeCounts(q));
		for (Map<String, Object> r : rows) {
			String sq = String.valueOf(r.get("STAFF_SQ"));
			Set<String> a = acks.getOrDefault(sq, new HashSet<>());
			@SuppressWarnings("unchecked")
			List<Map<String, Object>> f = (List<Map<String, Object>>) r.get("FLAGS");
			f.removeIf(x -> a.contains(x.get("K")));
			r.put("MEMO_CNT", memo.getOrDefault(sq, 0L));
			r.put("CHG_CNT", chg.getOrDefault(sq, 0L));
		}
		String payDt = mapper.selectPayDate(q);
		out.put("PAY_DT", payDt != null && !payDt.isEmpty() ? payDt : YearMonth.parse(ym).plusMonths(1).atDay(15).toString()); // 따로 정하지 않으면 익월 15일
		return out;
	}

	/**
	 * 출산휴가 나라 청구(12/4): 그 달 유급 출산휴가(본인·배우자)가 있는 줄에 CLAIM_AMT(나라 청구)·CLAIM_HOW(계산법)를 붙인다.
	 * 급여는 그대로 실지급(PAY_TOTAL)하고, 나라 지원분은 비과세라 급여대장에는 실지급 − 나라 청구만 적힌다. 통상임금 = 그 달 월 급여(COST_PRICE)
	 */
	void claims(String ym, List<Map<String, Object>> rows) {
		Map<String, Map<String, Object>> b = vacations.births(ym);
		if (b.isEmpty()) return;
		for (Map<String, Object> r : rows) {
			Map<String, Object> v = b.get(String.valueOf(r.get("STAFF_SQ")));
			if (v == null) continue;
			boolean spouse = com.eep.bo.staff.service.StaffVacationService.SPOUSE_BIRTH.equals(v.get("VAC_CD"));
			long wage = n(r.get("COST_PRICE"));
			int before = (int) n(v.get("BEFORE")), days = (int) n(v.get("DAYS"));
			r.put("CLAIM_AMT", PayCalc.birthClaim(spouse, wage, before, days)[1]);
			r.put("CLAIM_HOW", PayCalc.birthClaimHow(spouse, wage, before, days, str(v.get("FROM")), str(v.get("TO")), n(r.get("PAY_TOTAL"))));
		}
	}

	/**
	 * 그 달 퇴직금 줄(급여 줄 아래 연한 빨강): 저장된 퇴직금·중간정산 + 이 달에 계약이 끝나 퇴사하는데 아직 저장 안 된 정규·수습은 자동 계산(AUTO, 법정 퇴직금·퇴직소득세).
	 * 자동 줄은 저장 전 미리보기라 눌러서 저장해야 퇴직금 표에 들어간다
	 */
	List<Map<String, Object>> severanceOf(String ym, List<Map<String, Object>> rows) {
		List<Map<String, Object>> out = severance.byMonth(ym);
		Set<String> saved = new HashSet<>();
		out.stream().filter(s -> SeveranceService.RETIRE.equals(s.get("KIND_CD"))).forEach(s -> saved.add(String.valueOf(s.get("STAFF_SQ"))));
		for (Map<String, Object> r : rows) {
			@SuppressWarnings("unchecked")
			Map<String, Object> i = (Map<String, Object>) r.get("RETIRE_INFO");
			if (r.get("LEAVING") == null || i == null || n(i.get("TOTAL")) <= 0 || saved.contains(String.valueOf(r.get("STAFF_SQ")))) {
				continue;
			}
			long amt = n(i.get("TOTAL"));
			long[] t = PayCalc.retireTax(amt, LocalDate.parse(str(i.get("START"))), LocalDate.parse(str(i.get("END"))));
			Map<String, Object> a = new HashMap<>();
			a.put("AUTO", true);
			a.put("STAFF_SQ", r.get("STAFF_SQ"));
			a.put("STAFF_NM", r.get("STAFF_NM"));
			a.put("KIND_CD", SeveranceService.RETIRE);
			a.put("START_DT", i.get("START"));
			a.put("END_DT", i.get("END"));
			a.put("PAY_YM", ym);
			a.put("PAY_DT", YearMonth.parse(ym).plusMonths(1).atDay(15).toString());
			a.put("AMT", amt);
			a.put("IT_AMT", t[0]);
			a.put("LIT_AMT", t[1]);
			a.put("NET", amt - t[0] - t[1]);
			a.put("AVG_WAGE", i.get("AVG"));
			a.put("SRC_CD", "AUTO");
			out.add(a);
		}
		return out;
	}

	/** 그 달에 계약이 끝나고 31일 안에 이어지는 계약이 없으면 끝날짜(퇴사), 아니면 null */
	static String leaving(List<String[]> cs, YearMonth m) {
		if (cs == null) {
			return null;
		}
		String end = null;
		for (String[] c : cs) {
			if (!LocalDate.parse(c[0]).isAfter(m.atEndOfMonth())) {
				end = c[1];
			}
		}
		if (end == null || !YearMonth.from(LocalDate.parse(end)).equals(m)) {
			return null;
		}
		for (String[] c : cs) {
			LocalDate s = LocalDate.parse(c[0]), e = LocalDate.parse(end);
			if (s.isAfter(e) && !s.isAfter(e.plusDays(31))) {
				return null;
			}
		}
		return end;
	}

	/**
	 * 정규·수습 줄에 법정 퇴직금(보여 주기만, 영업이익에서 빼지 않음): RETIRE = 이 달 말 퇴사 가정 총액 − 지난달 말 총액, RETIRE_INFO = 말풍선 근거.
	 * 평균임금 상여는 근속상여·연차수당만(취업축하금·인재추천은 임금 아님, 11/26 사용자 결정). 재직 시작은 인사카드 계약 목록의 이어진 계약 처음.
	 */
	void retire(String ym, List<Map<String, Object>> rows, Map<String, List<Map<String, Object>>> plans) {
		YearMonth m0 = YearMonth.parse(ym);
		Map<String, Map<String, long[]>> pays = new HashMap<>(); // STAFF_SQ → YM → { 임금(상여 뺀 지급), 평균임금 상여 }
		for (int i = 0; i <= 13; i++) {
			String m = m0.minusMonths(i).toString();
			for (Map<String, Object> r : i == 0 ? rows : mapper.selectPayrollRows(one("YM", m))) {
				String sq = String.valueOf(r.get("STAFF_SQ"));
				long wage = 0;
				for (String f : PAY_FIELDS) {
					wage += "BONUS_AMT".equals(f) ? 0 : n(r.get(f));
				}
				// shortcut: 상여 종류는 상여관리 계획으로만 가린다 — 시스템 이전(엑셀 이관) 달의 상여는 모두 근속상여로 본다
				long gift = 0;
				for (Map<String, Object> p : plans.getOrDefault(sq, new ArrayList<>())) {
					String label = str(p.get("LABEL"));
					if (m.equals(p.get("YM")) && Boolean.TRUE.equals(p.get("OK")) && (label.startsWith("취업축하") || label.startsWith("인재추천"))) {
						gift += n(p.get("AMT"));
					}
				}
				long[] v = pays.computeIfAbsent(sq, k -> new HashMap<>()).computeIfAbsent(m, k -> new long[2]);
				v[0] += wage;
				v[1] += Math.max(0, n(r.get("BONUS_AMT")) - gift);
			}
		}
		Map<String, List<String[]>> cs = contracts.periods();
		Map<String, List<LocalDate>> mids = severance.midEnds();
		for (Map<String, Object> r : rows) {
			if (!Boolean.TRUE.equals(r.get("SALARIED"))) {
				continue;
			}
			String sq = String.valueOf(r.get("STAFF_SQ"));
			Map<String, long[]> p = pays.getOrDefault(sq, new HashMap<>());
			// 중간정산했으면 그 다음 날부터 센다
			LocalDate[] now = SeveranceService.afterMid(service(cs.get(sq), r.get("JOIN_DT"), m0), mids.get(sq)),
					before = SeveranceService.afterMid(service(cs.get(sq), r.get("JOIN_DT"), m0.minusMonths(1)), mids.get(sq));
			// 퇴사 = 인사카드 퇴사일이 이 달인 사람만(12/2 사용자: 철수와 퇴사는 다름 — 계약이 끝나도 퇴사가 아니면 퇴직금 자동 줄 없음)
			LocalDate lv = PayCalc.date(r.get("LEAVE_DT"));
			r.put("LEAVING", lv != null && YearMonth.from(lv).equals(m0) ? lv.toString() : null);
			Map<String, Object> a = now == null ? null : PayCalc.legalRetire(now[0], now[1], p);
			if (a == null) {
				continue;
			}
			Map<String, Object> b = before == null ? null : PayCalc.legalRetire(before[0], before[1], p);
			long prev = b == null ? 0 : n(b.get("TOTAL"));
			a.put("PREV_TOTAL", prev);
			r.put("RETIRE", n(a.get("TOTAL")) - prev);
			r.put("RETIRE_INFO", a);
		}
	}

	/** 인사카드 계약 목록의 마지막 정규·수습 계약 시작일(31일 안으로 이어진 정규·수습은 한 계약으로). 없으면 null */
	static String regularStart(List<String[]> cs) {
		List<String[]> reg = new ArrayList<>();
		for (String[] c : cs == null ? new ArrayList<String[]>() : cs) {
			if (PayCalc.isSalaried(c[3])) reg.add(c);
		}
		return reg.isEmpty() ? null : service(reg, null, YearMonth.of(9999, 12))[0].toString();
	}

	/** { 재직 시작, 계산 끝 }: 그 달 말에 걸친(또는 그 전 마지막) 계약에서 31일 안으로 이어진 앞 계약까지. 계약이 없으면 인사카드 입사일. 그 달에 계약이 끝나면 끝은 종료일 */
	static LocalDate[] service(List<String[]> cs, Object join, YearMonth m) {
		LocalDate end = m.atEndOfMonth();
		if (cs == null || cs.isEmpty()) {
			LocalDate j = PayCalc.date(join);
			return j == null || j.isAfter(end) ? null : new LocalDate[] { j, end };
		}
		int at = -1;
		for (int i = 0; i < cs.size(); i++) {
			if (!LocalDate.parse(cs.get(i)[0]).isAfter(end)) {
				at = i;
			}
		}
		if (at < 0) {
			return null;
		}
		LocalDate start = LocalDate.parse(cs.get(at)[0]);
		String endDt = cs.get(at)[1];
		if (endDt != null && YearMonth.from(LocalDate.parse(endDt)).equals(m)) {
			end = LocalDate.parse(endDt);
		}
		for (int i = at - 1; i >= 0; i--) {
			String e = cs.get(i)[1];
			boolean settled = cs.get(i + 1).length > 2 && "Y".equals(cs.get(i + 1)[2]); // 재입사 때 앞 재직 퇴직금 정산함
			if (settled || e != null && LocalDate.parse(e).plusDays(31).isBefore(start)) {
				break;
			}
			LocalDate s = LocalDate.parse(cs.get(i)[0]);
			start = s.isBefore(start) ? s : start;
		}
		return new LocalDate[] { start, end };
	}

	/** 홈 달력: from~to 달의 급여 지급일(정하지 않았으면 익월 15일)과 마감 여부. 급여를 다시 계산하지 않고 읽기만 한다 */
	public List<Map<String, Object>> payDates(String from, String to) {
		List<Map<String, Object>> out = new java.util.ArrayList<>();
		for (YearMonth m = YearMonth.parse(from), end = YearMonth.parse(to); !m.isAfter(end) && out.size() < 24; m = m.plusMonths(1)) {
			Map<String, Object> q = one("YM", m.toString());
			String payDt = mapper.selectPayDate(q);
			Map<String, Object> r = new HashMap<>();
			r.put("YM", m.toString());
			r.put("PAY_DT", payDt != null && !payDt.isEmpty() ? payDt : m.plusMonths(1).atDay(15).toString());
			r.put("CLOSED", "Y".equals(mapper.selectClosed(q)));
			out.add(r);
		}
		return out;
	}

	private static Map<String, Long> counts(List<Map<String, Object>> rows) {
		Map<String, Long> m = new HashMap<>();
		rows.forEach(r -> m.put(String.valueOf(r.get("STAFF_SQ")), n(r.get("CNT"))));
		return m;
	}

	// ── 2차: 확인 완료·지급일자·메모·수정이력·상세 ──

	public void ack(String ym, Object staffSq, String keyword, String loginId) {
		checkYm(ym);
		require(keyword != null && keyword.matches("[가-힣A-Za-z0-9]{1,20}"), "확인 사항이 올바르지 않습니다.");
		Map<String, Object> q = one("YM", ym);
		q.put("STAFF_SQ", staffSq);
		q.put("FLAG_K", keyword);
		q.put("EMPLY_ID", loginId);
		require(!REFERRAL_K.equals(keyword), "추천비는 사유를 적고 지워 주세요.");
		if (BONUS_K.equals(keyword)) {
			require(!closed(ym), "마감된 달은 상여를 뺄 수 없습니다.");
			if (mapper.saveAck(q) == 1) {
				change(ym, staffSq, "BONUS_EXCLUDE", null, null, "이번 달 상여 제외", loginId);
			}
			return;
		}
		mapper.saveAck(q);
	}

	/** 켠 상여 전체의 단계별 지급 예정 */
	public List<Map<String, Object>> bonusPlans() {
		return plans(mapper.selectDeployList());
	}

	/**
	 * 12/3 사용자: DECIDE_FROM 달부터 상여·추천비 회차는 담당자가 「지급」(조정 사유가 「지급 확인」)을 눌러야 급여에 들어간다.
	 * 그 전에는 OK=false · WAIT=true(결정 대기), 조건을 채웠는지는 MET 에 둔다. 결정 없이 마감한 달의 회차도 WAIT 로 남아 「지급 기록 없음」으로 다시 올라온다.
	 * 그 앞 달(이미 마감·이관된 달)과 지급중지는 그대로
	 */
	static final String DECIDE_FROM = "2026-12";

	private List<Map<String, Object>> plans(List<Map<String, Object>> deploys) {
		List<Map<String, Object>> bonuses = mapper.selectBonusList();
		Map<String, List<String[]>> cs = contracts.periods();
		deploys.forEach(d -> d.put("REG_DT", regularStart(cs.get(str(d.get("STAFF_SQ"))))));
		List<Map<String, Object>> out = BonusCalc.plans(bonuses, mapper.selectBonusApplies(), deploys, mapper.selectBonusStops(), mapper.selectBonusAdjs(), LocalDate.now());
		// 12/8: 같은 달에 같은 이름의 상여 줄을 사람이 넣어 뒀으면(급여관리 엑셀에서 옮긴 연차수당 등) 그 줄로 준 것 — 규칙 회차는 지급완료로 두고 합계에 다시 넣지 않는다
		Map<String, String> names = new HashMap<>();
		bonuses.forEach(b -> names.put(str(b.get("BONUS_SQ")), str(b.get("BONUS_NM"))));
		Map<String, String> items = new HashMap<>();
		for (Map<String, Object> i : bonusItems.dated()) {
			for (YearMonth m = YearMonth.parse(str(i.get("START_YM"))), e = YearMonth.parse(str(i.get("END_YM"))); !m.isAfter(e); m = m.plusMonths(1)) {
				items.merge(i.get("STAFF_SQ") + ":" + m, str(i.get("KIND_NM")), (x, y) -> x + "," + y);
			}
		}
		for (Map<String, Object> p : out) {
			String nm = names.getOrDefault(str(p.get("BONUS_SQ")), ""), got = items.get(p.get("RECIPIENT_SQ") + ":" + p.get("YM"));
			if (got == null || Boolean.TRUE.equals(p.get("REFERRAL")) || Boolean.TRUE.equals(p.get("STOP"))) continue;
			for (String k : got.split(",")) {
				if (k.length() >= 3 && (nm.contains(k) || k.contains(nm))) {
					p.put("ADJ_REASON", BoBonusService.PAID_NOTE + " · 상여 줄(" + k + ")로 지급");
					p.put("OK", false);
					p.put("ITEM_PAID", true);
					break;
				}
			}
		}
		for (Map<String, Object> p : out) {
			String ym = str(p.get("YM"));
			if (ym.compareTo(DECIDE_FROM) < 0 || Boolean.TRUE.equals(p.get("STOP")) || str(p.get("ADJ_REASON")).startsWith(BoBonusService.PAID_NOTE)) {
				continue;
			}
			p.put("MET", Boolean.TRUE.equals(p.get("OK")));
			p.put("OK", false);
			p.put("WAIT", true);
			if (Boolean.TRUE.equals(p.get("MET"))) p.put("WHY", "결정 대기");
		}
		return out;
	}

	public void payDate(String ym, String date, String loginId) {
		checkYm(ym);
		require(PayCalc.date(date) != null, "지급일자가 날짜가 아닙니다.");
		Map<String, Object> q = one("YM", ym);
		q.put("PAY_DT", PayCalc.date(date).toString());
		q.put("EMPLY_ID", loginId);
		mapper.savePayDate(q);
	}

	public List<Map<String, Object>> memos(Object staffSq, String ym) {
		Map<String, Object> q = one("STAFF_SQ", staffSq);
		q.put("YM", ym == null || ym.isEmpty() ? null : ym);
		return mapper.selectMemos(q);
	}

	public void addMemo(String ym, Object staffSq, String content, String loginId) {
		checkYm(ym);
		String c = content == null ? "" : content.trim();
		require(!c.isEmpty() && c.length() <= 1000, "메모는 1~1000자로 입력해 주세요.");
		Map<String, Object> q = one("YM", ym);
		q.put("STAFF_SQ", staffSq);
		q.put("CONTENT", c);
		q.put("EMPLY_ID", loginId);
		mapper.insertMemo(q);
	}

	public void deleteMemo(Object memoSq, String loginId) {
		Map<String, Object> q = one("MEMO_SQ", memoSq);
		q.put("EMPLY_ID", loginId);
		require(mapper.deleteMemo(q) == 1, "본인이 남긴 메모만 지울 수 있습니다.");
	}

	public List<Map<String, Object>> changes(Object staffSq, String ym) {
		Map<String, Object> q = one("STAFF_SQ", staffSq);
		q.put("YM", ym == null || ym.isEmpty() ? null : ym);
		return mapper.selectChanges(q);
	}

	/** 수정이력 한 건을 되돌린다. 되돌린 것도 이력에 남는다 */
	public void revert(Object chgSq, String loginId) {
		Map<String, Object> h = mapper.selectChange(one("CHG_SQ", chgSq));
		require(h != null, "이력을 찾지 못했습니다.");
		String ym = str(h.get("PAY_YM")), field = str(h.get("FIELD_NM"));
		require(!"Y".equals(h.get("REVERTED_YN")), "이미 되돌린 이력입니다.");
		require(PAY_FIELDS.contains(field) || DED_FIELDS.contains(field), "금액 칸만 되돌릴 수 있습니다.");
		require(!"BASE_AMT".equals(field), "기본급은 직접 고치지 않습니다. 기본 칸 옆 ± 조정으로 고쳐 주세요.");
		require(!closed(ym), "마감된 달은 되돌릴 수 없습니다. 마감을 해제한 뒤 되돌려 주세요.");
		Map<String, Object> q = one("YM", ym);
		q.put("STAFF_SQ", h.get("STAFF_SQ"));
		List<Map<String, Object>> found = mapper.selectPayrollRows(q);
		require(!found.isEmpty(), "급여 행을 찾지 못했습니다.");
		Map<String, Object> cur = found.get(0);
		Set<String> manual = manual(cur);
		if (AUTO_FIELDS.contains(field)) {
			// 사람이 고친 것을 되돌리면 자동값으로, 자동으로 되돌린 것을 되돌리면 다시 수기값으로
			if (h.get("REASON") == null) {
				manual.remove(field);
			} else if ("자동으로 되돌림".equals(h.get("REASON"))) {
				manual.add(field);
			}
		}
		long value = h.get("BEFORE_VAL") == null || str(h.get("BEFORE_VAL")).isEmpty() ? 0 : BoDeployService.money(h.get("BEFORE_VAL"));
		q.put("FIELD", field);
		q.put("VALUE", value);
		q.put("MANUAL_FIELDS", String.join(",", manual));
		q.put("UPDT_EMPLY_ID", loginId);
		mapper.updatePayrollField(q);
		change(ym, h.get("STAFF_SQ"), field, cur.get(field), value, "되돌리기 #" + chgSq, loginId);
		mapper.markReverted(one("CHG_SQ", chgSq));
	}

	/** 직원 상세 팝업: 인적사항, 그 달 행, 그 해 월별, 상여 내역 */
	@SuppressWarnings("unchecked")
	public Map<String, Object> detail(Object staffSq, String ym) {
		checkYm(ym);
		Map<String, Object> card = mapper.selectStaffCard(one("STAFF_SQ", staffSq));
		require(card != null, "직원을 찾지 못했습니다.");
		String rrn = str(card.remove("RRN_ENC"));
		card.put("BIRTH_DT", birth(rrn.isEmpty() ? "" : common.util.RrnCipher.isEncrypted(rrn) ? common.util.RrnCipher.decrypt(rrn) : rrn));
		Map<String, Object> all = one("STAFF_SQ", staffSq);
		List<Map<String, Object>> rows = derive(mapper.selectPayrollRows(all), mapper.selectPayrollDetails(all));
		Map<String, Object> out = new HashMap<>();
		out.put("card", card);
		out.put("year", rows.stream().filter(r -> str(r.get("PAY_YM")).startsWith(ym.substring(0, 4))).toArray());
		// 지급 = 마감된 달, 이번 달 = 작성중인 달, 예정 = 앞으로, 제외 = 상여 칩 ✕, 미달 = 조건 못 채움, 직접 입력 = 조건 밖 금액
		List<Map<String, Object>> plan = BonusCalc.byRecipient(bonusPlans()).getOrDefault(String.valueOf(staffSq), new ArrayList<>());
		Map<String, Map<String, Object>> byYm = new HashMap<>(), excluded = new HashMap<>();
		rows.forEach(r -> byYm.put(str(r.get("PAY_YM")), r));
		mapper.selectStaffAcks(one("STAFF_SQ", staffSq)).forEach(a -> excluded.put(str(a.get("PAY_YM")), a));
		Map<String, Boolean> closedYm = new HashMap<>();
		List<Map<String, Object>> bonus = new ArrayList<>();
		for (Map<String, Object> p : plan) {
			String m = str(p.get("YM"));
			Map<String, Object> row = byYm.get(m);
			if (m.compareTo(ym) <= 0 && row == null) {
				continue; // 이 시스템 이전 달
			}
			Map<String, Object> b = new HashMap<>(p);
			Map<String, Object> ex = excluded.get(m);
			b.put("BASIS", "기준 " + p.get("BASE_DT") + " → " + p.get("MONTHS") + "개월 " + p.get("ACHIEVE_DT") + ("FULL".equals(p.get("COND")) ? " · 만근" : "TENURE".equals(p.get("COND")) ? " · 근속" : ""));
			if (ex != null) {
				b.put("STATUS", "제외");
				b.put("NOTE", str(ex.get("EMPLY_NM")) + " · " + str(ex.get("REG_DT")));
			} else if (!Boolean.TRUE.equals(p.get("OK"))) {
				b.put("STATUS", "미달");
				b.put("NOTE", p.get("WHY"));
			} else if (m.compareTo(ym) > 0) {
				b.put("STATUS", "예정");
			} else {
				b.put("STATUS", closedYm.computeIfAbsent(m, this::closed) ? "지급" : "이번 달");
			}
			bonus.add(b);
		}
		for (Map<String, Object> r : rows) {
			String m = str(r.get("PAY_YM"));
			if (n(r.get("BONUS_AMT")) > 0 && (manual(r).contains("BONUS_AMT") || BonusCalc.sumFor(plan, m) == 0 || excluded.containsKey(m))) {
				Map<String, Object> b = new HashMap<>();
				b.put("YM", m);
				b.put("AMT", n(r.get("BONUS_AMT")));
				b.put("LABEL", "엑셀 이관".equals(r.get("MEMO")) ? "상여(엑셀 이관)" : "상여(직접 입력)");
				b.put("BASIS", "상여관리 조건 밖");
				b.put("STATUS", closedYm.computeIfAbsent(m, this::closed) ? "지급" : "이번 달");
				bonus.add(b);
			}
		}
		bonus.sort((a, b) -> str(b.get("YM")).compareTo(str(a.get("YM"))));
		out.put("bonus", bonus);
		return out;
	}

	/** 주민번호(원문)에서 생년월일만. 뒷자리 첫 숫자로 세기를 정한다 */
	static String birth(String rrn) {
		String d = rrn.replaceAll("[^0-9]", "");
		if (d.length() < 7) {
			return "";
		}
		char g = d.charAt(6);
		String century = g == '1' || g == '2' || g == '5' || g == '6' ? "19" : g == '3' || g == '4' || g == '7' || g == '8' ? "20" : "18";
		return century + d.substring(0, 2) + "-" + d.substring(2, 4) + "-" + d.substring(4, 6);
	}

	/** 한 사람의 그 해 월별 내역 */
	public List<Map<String, Object>> staffYear(Object staffSq, String year) {
		Map<String, Object> q = one("YEAR", year);
		q.put("STAFF_SQ", staffSq);
		return derive(mapper.selectPayrollRows(q), mapper.selectPayrollDetails(q));
	}

	/** 투입 건 하나의 월별 단가와 지급. 투입 이력 마우스 올림 카드용 */
	public Map<String, Object> deployHistory(Object staffSq, Object deploySq) {
		Map<String, Object> q = new HashMap<>();
		q.put("STAFF_SQ", staffSq);
		List<Map<String, Object>> details = mapper.selectPayrollDetails(q);
		List<Map<String, Object>> rows = derive(mapper.selectPayrollRows(q), details);
		Map<Object, Map<String, Object>> byYm = new HashMap<>();
		rows.forEach(r -> byYm.put(r.get("PAY_YM"), r));
		List<Map<String, Object>> rates = new ArrayList<>();
		long sale = 0, pay = 0, profit = 0;
		Map<String, Object> last = null;
		List<Map<String, Object>> months = new ArrayList<>();
		for (Map<String, Object> d : details) {
			if (!String.valueOf(deploySq).equals(String.valueOf(d.get("DEPLOY_SQ")))) {
				continue;
			}
			Map<String, Object> month = byYm.get(d.get("PAY_YM"));
			boolean only = month != null && ((List<?>) month.get("DETAILS")).size() == 1;
			sale += n(d.get("REAL_SALE"));
			pay += only ? n(month.get("PAY_TOTAL")) : n(d.get("BASE_AMT"));
			// 그 달 건이 하나뿐이면 사람 영업이익(회사부담·퇴직금 적립까지 뺀 값), 여럿이면 이 건 매출 − 기본
			profit += only ? n(month.get("PROFIT")) : n(d.get("REAL_SALE")) - n(d.get("BASE_AMT"));
			// 한 달에 투입 건이 여럿이면 공제는 사람 단위라 나눌 수 없어 이 건의 기본만 보인다
			Map<String, Object> mo = new HashMap<>();
			mo.put("PAY_YM", d.get("PAY_YM"));
			mo.put("WORK_DAYS", d.get("WORK_DAYS"));
			mo.put("TOTAL_DAYS", d.get("TOTAL_DAYS"));
			mo.put("SALE_PRICE", n(d.get("SALE_PRICE")));
			mo.put("COST_PRICE", n(d.get("COST_PRICE")));
			mo.put("REAL_SALE", n(d.get("REAL_SALE")));
			mo.put("PAY", only ? n(month.get("PAY_TOTAL")) : n(d.get("BASE_AMT")));
			mo.put("DED", only ? month.get("DED_TOTAL") : null);
			mo.put("NET", only ? month.get("NET") : null);
			mo.put("PROFIT", only ? n(month.get("PROFIT")) : n(d.get("REAL_SALE")) - n(d.get("BASE_AMT")));
			mo.put("SHARED", !only);
			months.add(mo);
			Map<String, Object> prevRate = rates.isEmpty() ? null : rates.get(rates.size() - 1);
			if (prevRate != null && n(prevRate.get("SALE_PRICE")) == n(d.get("SALE_PRICE")) && n(prevRate.get("COST_PRICE")) == n(d.get("COST_PRICE"))) {
				prevRate.put("TO_YM", d.get("PAY_YM"));
			} else {
				Map<String, Object> rate = new HashMap<>();
				rate.put("FROM_YM", d.get("PAY_YM"));
				rate.put("TO_YM", d.get("PAY_YM"));
				rate.put("SALE_PRICE", n(d.get("SALE_PRICE")));
				rate.put("COST_PRICE", n(d.get("COST_PRICE")));
				rates.add(rate);
			}
			if (month != null) {
				last = month;
			}
		}
		Map<String, Object> out = new HashMap<>();
		out.put("rates", rates);
		out.put("last", last);
		out.put("MONTHS", months);
		out.put("SALE", sale);
		out.put("PAY", pay);
		out.put("PROFIT", profit);
		return out;
	}

	// ── 다시 계산 ──

	// ── 계산 기준값 (급여관리 계산기 버튼) ──

	/** DB 의 기준값을 계산에 쓴다. 표가 없거나 읽지 못하면 코드 기본값 그대로 */
	void loadParams() {
		try {
			mapper.selectPayrollParams().forEach(p -> PayCalc.setParam(str(p.get("PARAM_K")), n(p.get("PARAM_V"))));
		} catch (RuntimeException e) {
			System.out.println("PAYROLL_PARAM_LOAD " + e.getClass().getSimpleName());
		}
	}

	public List<Map<String, Object>> params() {
		Map<String, Map<String, Object>> saved = new HashMap<>();
		mapper.selectPayrollParams().forEach(p -> saved.put(str(p.get("PARAM_K")), p));
		List<Map<String, Object>> out = new ArrayList<>();
		for (Object[] d : PayCalc.PARAMS) {
			Map<String, Object> m = new HashMap<>(saved.getOrDefault((String) d[0], new HashMap<>()));
			m.put("PARAM_K", d[0]);
			m.put("NM", d[1]);
			m.put("MIN", d[2]);
			m.put("MAX", d[3]);
			m.putIfAbsent("PARAM_V", PayCalc.param((String) d[0]));
			out.add(m);
		}
		return out;
	}

	/** 기준값을 바꾼다. 마감된 달은 다시 계산하지 않으므로 그대로이고, 바꾼 것은 수정이력(직원 없음)에 남는다 */
	public void saveParam(String key, String raw, String loginId) {
		Object[] def = null;
		for (Object[] d : PayCalc.PARAMS) {
			if (d[0].equals(key)) {
				def = d;
			}
		}
		require(def != null, "고칠 수 없는 기준값입니다.");
		long v = BoDeployService.money(raw);
		require(v >= (Long) def[2] && v <= (Long) def[3], def[1] + "은(는) " + won((Long) def[2]) + " ~ " + won((Long) def[3]) + " 사이로 입력해 주세요.");
		require(!"PRORATE_UNIT".equals(key) || Arrays.asList(1L, 10L, 100L, 1000L, 10000L).contains(v), "버림 단위는 1·10·100·1,000·10,000 중 하나입니다.");
		loadParams();
		long before = PayCalc.param(key);
		Map<String, Object> q = one("PARAM_K", key);
		q.put("PARAM_V", v);
		q.put("EMPLY_ID", loginId);
		mapper.savePayrollParam(q);
		PayCalc.setParam(key, v);
		change(YearMonth.now().toString(), 0, "PARAM_" + key, before, v, "계산 기준값 변경", loginId);
	}

	void sync(String ym) {
		loadParams();
		YearMonth m = YearMonth.parse(ym);
		int total = m.lengthOfMonth();
		Map<Object, List<Map<String, Object>>> byStaff = new LinkedHashMap<>();
		List<Map<String, Object>> deploys = mapper.selectDeployList();
		Map<String, List<Map<String, Object>>> monthPrices = prices.all();
		for (Map<String, Object> d : deploys) {
			DeployPriceService.apply(d, monthPrices.get(String.valueOf(d.get("DEPLOY_SQ"))), ym); // 그 달 단가(월별 단가 줄)
			byStaff.computeIfAbsent(d.get("STAFF_SQ"), k -> new ArrayList<>()).add(d);
		}
		Map<String, List<Map<String, Object>>> plans = BonusCalc.byRecipient(plans(deploys));
		Set<String> noBonus = new HashSet<>(); // 상여 칩 ✕ 로 이번 달 상여에서 뺀 사람
		mapper.selectAcks(one("YM", ym)).forEach(a -> {
			if (BONUS_K.equals(a.get("FLAG_K"))) {
				noBonus.add(String.valueOf(a.get("STAFF_SQ")));
			}
		});
		// 인사카드·홈에서 등록한 무급휴가(엑셀에서 옮긴 휴가는 이미 반영된 기록이라 빠짐). 마감 전 달만 여기를 지난다
		Map<String, List<Map<String, Object>>> unpaid = new HashMap<>();
		vacations.unpaid(ym).forEach((k, v) -> unpaid.put(String.valueOf(k), v));
		Map<Object, Map<String, Object>> existing = new HashMap<>();
		mapper.selectPayrollRows(one("YM", ym)).forEach(r -> existing.put(r.get("STAFF_SQ"), r));
		// 정규 공제 자동용: 지난 3달 급여 줄(가까운 달부터)과 사람별 가족·자녀 수
		Map<String, List<Map<String, Object>>> hist = new HashMap<>();
		Map<String, int[]> taxInfos = new HashMap<>();
		if (ym.compareTo(SP_AUTO_FROM) >= 0) {
			for (int i = 1; i <= 3; i++) mapper.selectPayrollRows(one("YM", m.minusMonths(i).toString())).forEach(r -> hist.computeIfAbsent(String.valueOf(r.get("STAFF_SQ")), k -> new ArrayList<>()).add(r));
			taxInfos.putAll(taxInfo.all());
		}
		// 사람이 고친 건별 기본(급여 줄 MANUAL_FIELDS 의 D+투입번호)은 다시 계산해도 그 값을 둔다(P4H 실제 지급액 등)
		Map<String, Long> oldDetail = new HashMap<>();
		// 건별 기본은 조정 전 값(BASE_RAW)으로 다룬다. 기본급 조정(사유와 함께 넣은 +/−)은 건별 줄에는 읽을 때, 급여 기본에는 아래에서 더한다
		mapper.selectPayrollDetails(one("YM", ym)).forEach(d -> oldDetail.put(d.get("STAFF_SQ") + "/" + d.get("DEPLOY_SQ"), n(d.get("BASE_RAW"))));
		Map<String, Long> baseAdj = new HashMap<>();
		mapper.selectPayAdjs(one("APPLY_YM", ym)).forEach(j -> { if ("BASE".equals(j.get("KIND_CD"))) baseAdj.merge(str(j.get("DEPLOY_SQ")), n(j.get("AMT")), Long::sum); });
		// 정규·수습의 월 급여와 수당 구성은 인사카드 계약(급여 변경 줄)이 기준. 계약이 없으면 투입 건의 계약단가
		Map<String, long[]> cpay = contracts.monthPay(ym);
		// 사람이 넣은 상여 줄(그 달에 걸린 것). 상여 = 규칙 상여 + 이 합
		Map<String, List<Map<String, Object>>> bonusLines = bonusItems.byMonth(ym);
		List<Object> keepDeploy = new ArrayList<>(), keepStaff = new ArrayList<>();
		for (List<Map<String, Object>> rows : byStaff.values()) {
			Map<String, Object> staff = rows.get(0);
			LocalDate leave = PayCalc.date(staff.get("LEAVE_DT"));
			if (leave != null && leave.isBefore(m.atDay(1))) {
				continue;
			}
			List<Map<String, Object>> overlap = new ArrayList<>();
			Map<String, Object> lastPast = null;
			for (Map<String, Object> d : rows) {
				LocalDate start = PayCalc.date(d.get("START_DT")), end = PayCalc.date(d.get("END_DT"));
				int days = PayCalc.workDays(start, end, ym);
				if (days > 0) {
					d.put("WORK_DAYS", days);
					overlap.add(d);
				} else if (!start.isAfter(m.atDay(1))) {
					lastPast = d;
				}
			}
			Map<String, Object> primary = overlap.isEmpty() ? lastPast : pickPrimary(overlap);
			// 투입이 없는 달은 고정급(정규·수습) 재직자만 대기로 넣는다
			if (primary == null || (overlap.isEmpty() && (!PayCalc.isSalaried(str(primary.get("EMP_TYPE_CD"))) || "LEFT".equals(staff.get("STATUS_CD"))))) {
				continue;
			}
			if (overlap.isEmpty()) {
				primary.put("WORK_DAYS", 0);
				overlap.add(primary);
			}
			String type = str(primary.get("EMP_TYPE_CD"));
			boolean hasOwn = overlap.stream().anyMatch(x -> PayCalc.isOwn(str(x.get("EMP_TYPE_CD"))));
			Set<String> manualNow = manual(existing.getOrDefault(staff.get("STAFF_SQ"), new HashMap<>()));
			long base = 0, meal = 0;
			long[] cp = PayCalc.isSalaried(type) ? cpay.get(String.valueOf(staff.get("STAFF_SQ"))) : null;
			boolean cpKnown = cp != null && (cp[1] >= 0 || cp[2] >= 0 || cp[3] >= 0 || cp[4] >= 0 || cp[5] >= 0);
			long unpaidOver = 0, allowP = 0;
			// 근무일수 일할(12/1 사용자: 모든 직원 근무일수대로): 정규·수습 건이 그 달에 걸친 날(겹치면 한 번)이 월 일수보다 적으면
			// 월 급여 × 근무일수 ÷ 월 일수, 식대 없음(퇴사 달과 같은 식. 12/3 사용자: 예전 엑셀은 기본급·식대 각각 일할이었지만 행정 처리가 바뀌어 식대 비과세를 빼지 않고 기본급만 준다). 수습 입사·해제 달은 수습 식(salaried)이 이미 날짜로 나눠 뺌
			// 12/7 사용자: 정규·수습 급여는 근무일수(인사카드 입사~퇴사) 기준 — 철수 뒤 대기여도 재직 중이면 일할 안 함.
			// 같은 달에 본인 계약이 다른 형태(프리 등)로 바뀐 사람만 예전처럼 정규·수습 투입이 걸친 날
			boolean conv = overlap.stream().anyMatch(x -> PayCalc.isOwn(str(x.get("EMP_TYPE_CD"))) && !PayCalc.isSalaried(str(x.get("EMP_TYPE_CD"))));
			int cover = !PayCalc.isSalaried(type) ? total : conv ? coverDays(overlap, "EMP_TYPE_CD", ym) : PayCalc.empDays(staff.get("JOIN_DT"), staff.get("LEAVE_DT"), ym);
			boolean partial = cover > 0 && cover < total && !probSplit(type, staff.get("JOIN_DT"), primary.get("PROB_END_DT"), m);
			for (Map<String, Object> d : overlap) {
				int days = (Integer) d.get("WORK_DAYS");
				// 기준 건(정규·수습)은 인사카드 계약의 그 달 월 급여, 나머지는 투입 건 계약단가
				long cost = d == primary && cp != null && PayCalc.isSalaried(str(d.get("EMP_TYPE_CD"))) ? cp[0] : n(d.get("COST_PRICE"));
				long b;
				// 건마다 그 건의 형태로 계산한다: 정규 옆의 외부·기타 계약도 엑셀처럼 그 건 계약단가를 일할로 더한다
				if (!PayCalc.isSalaried(type) || !PayCalc.isSalaried(str(d.get("EMP_TYPE_CD")))) {
					b = PayCalc.prorate(n(d.get("COST_PRICE")), days, total);
				} else if (d == primary) {
					LocalDate end = PayCalc.date(d.get("END_DT"));
					if (!conv) end = PayCalc.date(staff.get("LEAVE_DT")); // 근무일수 기준: 마지막 근무일은 퇴사일
					LocalDate lastDay = end != null && YearMonth.from(end).equals(m) ? end : m.atEndOfMonth();
					LocalDate release = PayCalc.date(d.get("PROB_END_DT"));
					long[] bm = PayCalc.salaried(type, cost, ym, PayCalc.date(staff.get("JOIN_DT")), release, lastDay);
					b = bm[0];
					meal = bm[1];
					// 계약에 식대를 정해 두었으면 그 식대(정규 만근 갈래만: 수습 달은 수습급여 식이 따로 센다)
					if (cpKnown && cp[1] >= 0 && (PayCalc.REGULAR.equals(type) || PayCalc.released(release, m))) {
						b += meal - cp[1];
						meal = cp[1];
					}
					long allow = cpKnown ? Math.max(0, cp[2]) + Math.max(0, cp[3]) + Math.max(0, cp[4]) + Math.max(0, cp[5]) : fixedAllow(existing.get(staff.get("STAFF_SQ")));
					if (partial) {
						b = PayCalc.leaveMonth(b + meal, cover, total);
						meal = 0;
						// 계약 구성 수당은 같은 비율로 나눠 넣는다(아래 auto). 급여 줄에 넣은 수당은 그대로라 전액을 빼서 합계를 맞춘다
						if (cpKnown) allow = allow * cover / total;
					}
					// 월 급여 = 기본 + 수당 전체(12/1 사용자 기준): 고정 수당(연구비·운전보조·자녀보육·유류비)도 기본에서 뺀다. 상여는 밖.
					// 수당은 계약 구성이 있으면 그 값, 없으면 그 달 급여 줄에 넣어 둔 값
					b = Math.max(0, b - allow);
					allowP = allow;
				} else {
					b = 0; // 고정급은 한 달에 한 번만
				}
				// 무급휴가: 이 투입 기간과 겹치는 날만큼 (계약단가 ÷ 월 일수) × 일수를 뺀다(달력일, 반차 0.5일)
				// 투입 건이 없는 달(대기, 근무일 0)은 그 달 전체를 본다: 대기 중 무급휴직이면 그만큼 빠짐
				// 12/31 사용자(김인태): 정규·수습 기준 건은 근무일수 칸(인사카드 기준)과 같게 그 달 전체에서 무급 날을 센다(투입이 먼저 끝나도)
				boolean whole = days == 0 || (d == primary && PayCalc.isSalaried(type) && !conv);
				int unpaidHalf = com.eep.bo.staff.service.StaffVacationService.unpaidHalfDays(unpaid.get(String.valueOf(staff.get("STAFF_SQ"))),
						whole ? m.atDay(1) : PayCalc.date(d.get("START_DT")), whole ? null : PayCalc.date(d.get("END_DT")), ym);
				if (unpaidHalf > 0 && b > 0 && d == primary && PayCalc.isSalaried(type)) {
					// 정규·수습: 12/31 사용자 — 무급 달도 입사·퇴사 달처럼 (기본+식대) × (월 일수 − 무급 일수) ÷ 월 일수를 기본급으로만, 식대 없음.
					// 수당은 그대로 두고 그 무급 몫은 기본에서 뺀다. 기본이 모자라면(한 달 내내 무급 등) 남는 몫은 수당에서 뺀다(아래)
					long paid = 2L * total - unpaidHalf;
					long nb = PayCalc.dayRound(b + meal + allowP, paid, 2 * total) - allowP;
					meal = 0;
					unpaidOver = Math.max(0, -nb);
					b = Math.max(0, nb);
				} else if (unpaidHalf > 0 && b > 0) {
					b = Math.max(0, b - PayCalc.unpaidCut(cost, unpaidHalf, total));
				}
				Long kept = oldDetail.get(d.get("STAFF_SQ") + "/" + d.get("DEPLOY_SQ"));
				if (kept != null && manualNow.contains("D" + d.get("DEPLOY_SQ"))) {
					b = kept;
				}
				// 본인 계약이 있는 사람의 기타계약·외부(수수료·기타)는 업체에 주는 돈이라 급여 기본에 넣지 않는다. 건별 기본(PAYROLL_D)에는 남겨 derive 가 기타·수수료로 센다
				if (!hasOwn || PayCalc.isOwn(str(d.get("EMP_TYPE_CD")))) {
					base += b + baseAdj.getOrDefault(str(d.get("DEPLOY_SQ")), 0L);
				}
				Map<String, Object> row = new HashMap<>();
				row.put("YM", ym);
				row.put("DEPLOY_SQ", d.get("DEPLOY_SQ"));
				row.put("STAFF_SQ", d.get("STAFF_SQ"));
				row.put("WORK_DAYS", days);
				row.put("TOTAL_DAYS", total);
				// 고객사 직접계약 금액만큼 우리 매출이 준다
				long sale = Math.max(0, n(d.get("SALE_PRICE")) - n(d.get("CLIENT_DIRECT_AMT")));
				row.put("SALE_PRICE", sale);
				row.put("COST_PRICE", cost); // 정규·수습 기준 건은 그 달 월 급여(계산 근거 글과 맞춤)
				// 같은 기간의 정규 건과 수습 건은 한 투입이라 매출은 기준 건 쪽에서만 센다
				int saleDays = days;
				if (d != primary && PayCalc.isSalaried(str(d.get("EMP_TYPE_CD"))) && PayCalc.isSalaried(type)) {
					saleDays -= PayCalc.overlapDays(PayCalc.date(d.get("START_DT")), PayCalc.date(d.get("END_DT")), PayCalc.date(primary.get("START_DT")), PayCalc.date(primary.get("END_DT")), ym);
				}
				row.put("REAL_SALE", PayCalc.prorate(sale, Math.max(0, saleDays), total));
				row.put("BASE_AMT", b);
				mapper.savePayrollDetail(row);
				keepDeploy.add(d.get("DEPLOY_SQ"));
			}
			String sq = String.valueOf(staff.get("STAFF_SQ"));
			long bonus = (noBonus.contains(sq) ? 0 : BonusCalc.sumFor(plans.get(sq), ym)) + PayBonusItemService.sum(bonusLines.get(sq));
			Map<String, Object> cur = existing.get(staff.get("STAFF_SQ"));
			Map<String, Object> auto = new HashMap<>();
			auto.put("YM", ym);
			auto.put("STAFF_SQ", staff.get("STAFF_SQ"));
			auto.put("EMP_TYPE_CD", type);
			auto.put("BASE_AMT", base);
			auto.put("MEAL_AMT", meal);
			auto.put("BONUS_AMT", bonus);
			// 고정 수당: 계약 구성이 있으면 그 값, 없으면 지금 급여 줄 값 그대로(사람이 고친 칸은 아래에서 지킨다)
			long over = Math.min(meal, unpaidOver);
			auto.put("MEAL_AMT", meal - over);
			over = unpaidOver - over;
			for (int i = 0; i < ALLOW_FIELDS.size(); i++) {
				long a = cpKnown ? Math.max(0, cp[i + 2]) * (partial ? cover : 1) / (partial ? total : 1) : cur == null ? 0L : n(cur.get(ALLOW_FIELDS.get(i)));
				// 무급으로 남은 몫은 계약 구성 수당에서만 뺀다(급여 줄 값은 다음 계산 때 또 깎이므로 건드리지 않음)
				// shortcut: 계약 구성이 없는 사람의 수당은 무급이어도 그대로, 그런 사람이 생기면 계약에 구성을 넣는다
				long c = cpKnown ? Math.min(a, over) : 0;
				over -= c;
				auto.put(ALLOW_FIELDS.get(i), a - c);
			}
			if (cur == null) {
				mapper.insertPayroll(auto);
			} else {
				Set<String> manual = manual(cur);
				boolean changed = !type.equals(cur.get("EMP_TYPE_CD"));
				for (String f : AUTO_FIELDS) {
					if (manual.contains(f)) {
						auto.put(f, n(cur.get(f)));
					}
					changed |= n(auto.get(f)) != n(cur.get(f));
				}
				if (changed) {
					mapper.updatePayrollAuto(auto);
				}
			}
			// 특고 공제 자동(12/1): 대장을 넣은 줄(LEDGER_PAY)은 대장 값, 사람이 고친 칸(수기)은 그 값을 둔다
			if (PayCalc.isFreelance(type) && ym.compareTo(SP_AUTO_FROM) >= 0 && (cur == null || cur.get("LEDGER_PAY") == null)) {
				long pay = 0;
				for (String f : AUTO_FIELDS) pay += n(auto.get(f));
				long[] sd = PayCalc.freelanceDed(type, pay);
				Set<String> manual = cur == null ? new HashSet<>() : manual(cur);
				Map<String, Object> q = one("YM", ym);
				q.put("STAFF_SQ", staff.get("STAFF_SQ"));
				boolean diff = false;
				for (int i = 0; i < SP_DED.size(); i++) {
					String f = SP_DED.get(i);
					long v = manual.contains(f) ? n(cur.get(f)) : sd[i];
					q.put(f, v);
					diff |= cur == null ? v != 0 : v != n(cur.get(f));
				}
				if (diff) mapper.updatePayrollSpecialDed(q);
			} else if (PayCalc.isSalaried(type) && ym.compareTo(SP_AUTO_FROM) >= 0 && (cur == null || cur.get("LEDGER_PAY") == null)) {
				// 정규·수습 공제 자동(12/1): 연금·건강·요양 = 지난 3달에 가장 많이 나온 값(신고 보수 기준, 0 만 있으면 가입 안 함), 없으면(새 입사) 기본 × 요율
				// 고용 = 과세 급여(기본+상여) × 0.9% (지난달 고용 0 인 임원은 0), 소득세 = 간이세액표(가족·자녀 수), 지방 = 소득세 10%
				String sk = String.valueOf(staff.get("STAFF_SQ"));
				List<Map<String, Object>> past = hist.getOrDefault(sk, new ArrayList<>());
				long taxable = n(auto.get("BASE_AMT")) + n(auto.get("BONUS_AMT"));
				long[] ins = carriedIns(past);
				LocalDate join = PayCalc.date(staff.get("JOIN_DT"));
				boolean fresh = join != null && !YearMonth.from(join).isBefore(m.minusMonths(4));
				// 새 입사는 한 달만 나온 값(취득 달 소급 등, 송화진 10월 두 배)을 믿지 않고 기본 × 요율
				// 신고 보수: 수습으로 들어온 사람은 수습급여(26.10 대장의 102,600 = 2,160,000 × 4.75%), 아니면 기본
				long declared = PayCalc.PROBATION.equals(type) || primary.get("PROB_END_DT") != null ? PayCalc.PROBATION_PAY : n(auto.get("BASE_AMT"));
				if (ins == null || (fresh && ins[3] < 2)) ins = fresh ? PayCalc.regIns(declared) : ins == null ? new long[3] : ins;
				if (taxable == 0) ins = new long[3]; // 무급휴직 등 지급 0 인 달은 공제도 0
				Map<String, Object> p1 = past.isEmpty() ? null : past.get(0);
				long ei = p1 != null && n(p1.get("EI_AMT")) == 0 && n(p1.get("NP_AMT")) + n(p1.get("HI_AMT")) > 0 ? 0 : PayCalc.regEi(taxable);
				int[] ti = taxInfos.getOrDefault(sk, new int[] { 1, 0 });
				long it = SalaryTax.incomeTax(taxable, ti[0], ti[1]);
				long[] v = { ins[0], ins[1], ins[2], ei, it, it / 10 / 10 * 10 };
				Set<String> manual = cur == null ? new HashSet<>() : manual(cur);
				Map<String, Object> q = one("YM", ym);
				q.put("STAFF_SQ", staff.get("STAFF_SQ"));
				boolean diff = false;
				for (int i = 0; i < REG_DED.size(); i++) {
					String f = REG_DED.get(i);
					long x = manual.contains(f) ? n(cur.get(f)) : v[i];
					q.put(f, x);
					diff |= cur == null ? x != 0 : x != n(cur.get(f));
				}
				if (diff) mapper.updatePayrollRegDed(q);
			}
			// 상조회비(12/2 사용자: 계약이 달라지지 않으면 계속 유지): 지난달 값을 이어받는다. 대장을 넣은 줄·사람이 고친 칸(0 포함)·지급 없는 달은 그대로
			if (ym.compareTo(MUTUAL_FROM) >= 0 && base > 0 && (cur == null || (cur.get("LEDGER_PAY") == null && !manual(cur).contains("MUTUAL_AMT")))) {
				// 이어받을 지난달 줄이 없는 정규·수습(새 입사·형태 전환)은 기본으로 낸다(12/2 사용자). 안 내는 사람은 0 을 넣어 두면 그 뒤로 0 이 이어진다
				long want = PayCalc.isSalaried(type) ? MUTUAL_DEFAULT : cur == null ? 0 : n(cur.get("MUTUAL_AMT"));
				for (Map<String, Object> h : hist.getOrDefault(sq, new ArrayList<>())) {
					String ht = str(h.get("EMP_TYPE_CD"));
					if (m.minusMonths(1).toString().equals(str(h.get("PAY_YM"))) && (type.equals(ht) || (PayCalc.isSalaried(type) && PayCalc.isSalaried(ht)))) want = n(h.get("MUTUAL_AMT"));
				}
				if (want != (cur == null ? 0 : n(cur.get("MUTUAL_AMT")))) {
					Map<String, Object> q = one("YM", ym);
					q.put("STAFF_SQ", staff.get("STAFF_SQ"));
					q.put("MUTUAL_AMT", want);
					mapper.updatePayrollMutual(q);
				}
			}
			keepStaff.add(staff.get("STAFF_SQ"));
		}
		// 급여 줄이 없는 추천인(퇴사 등)의 이 달 인재추천비: 외부기타 줄(급여가 아닌 기타 지급, 매입에도 나감)로 넣는다
		Map<String, String> refWays = taxInfo.refWays(); // 12/2: 개인 3.3% 면 REF_FREE(급여로 3.3%), 아니면 인재추천(사업자, 매입)
		Set<String> kept = new HashSet<>();
		keepStaff.forEach(k -> kept.add(String.valueOf(k)));
		plans.forEach((sq, list) -> {
			long amt = list.stream().filter(p -> isReferral(p) && ym.equals(p.get("YM")) && Boolean.TRUE.equals(p.get("OK"))).mapToLong(p -> n(p.get("AMT"))).sum();
			if (amt == 0 || kept.contains(sq) || noBonus.contains(sq)) {
				return;
			}
			Map<String, Object> cur = existing.entrySet().stream().filter(e -> String.valueOf(e.getKey()).equals(sq)).map(Map.Entry::getValue).findFirst().orElse(null);
			Map<String, Object> auto = new HashMap<>();
			auto.put("YM", ym);
			auto.put("STAFF_SQ", Integer.valueOf(sq));
			String rt = "PERSON".equals(refWays.get(sq)) ? PayCalc.REF_FREE : REFERRAL_TYPE;
			auto.put("EMP_TYPE_CD", rt);
			auto.put("BASE_AMT", cur != null && manual(cur).contains("BASE_AMT") ? n(cur.get("BASE_AMT")) : amt);
			auto.put("MEAL_AMT", 0L);
			auto.put("BONUS_AMT", 0L);
			if (cur == null) {
				mapper.insertPayroll(auto);
			} else if (!rt.equals(cur.get("EMP_TYPE_CD")) || n(cur.get("BASE_AMT")) != n(auto.get("BASE_AMT")) || n(cur.get("MEAL_AMT")) != 0 || n(cur.get("BONUS_AMT")) != 0) {
				mapper.updatePayrollAuto(auto);
			}
			keepStaff.add(auto.get("STAFF_SQ"));
		});
		Map<String, Object> q = one("YM", ym);
		q.put("KEEP", keepDeploy);
		mapper.deletePayrollDetailsExcept(q);
		q.put("KEEP", keepStaff);
		mapper.deleteEmptyPayroll(q);
	}

	/** 그 달에 정규·수습 건이 걸친 날수(여러 건이 겹치면 한 번). typeKey: sync 는 EMP_TYPE_CD, 급여 상세는 DEPLOY_TYPE */
	static int coverDays(List<Map<String, Object>> ds, String typeKey, String ym) {
		YearMonth m = YearMonth.parse(ym);
		boolean[] on = new boolean[m.lengthOfMonth() + 1];
		for (Map<String, Object> d : ds) {
			if (!PayCalc.isSalaried(str(d.get(typeKey)))) continue;
			LocalDate s = PayCalc.date(d.get("START_DT")), e = PayCalc.date(d.get("END_DT"));
			int from = s == null || s.isBefore(m.atDay(1)) ? 1 : YearMonth.from(s).equals(m) ? s.getDayOfMonth() : 99;
			int to = e == null || e.isAfter(m.atEndOfMonth()) ? m.lengthOfMonth() : YearMonth.from(e).equals(m) ? e.getDayOfMonth() : 0;
			for (int i = from; i <= to && i < on.length; i++) on[i] = true;
		}
		int n = 0;
		for (int i = 1; i < on.length; i++) if (on[i]) n++;
		return n;
	}

	/** 수습 입사 달(아직 수습): PayCalc.salaried 가 이미 입사일로 나눠 세므로 근무일수 일할을 또 하지 않는다. 수습해제 달은 일할 없이 정규(12/1 사용자) */
	static boolean probSplit(String type, Object join, Object release, YearMonth m) {
		if (!PayCalc.PROBATION.equals(type) || PayCalc.released(PayCalc.date(release), m)) return false;
		LocalDate j = PayCalc.date(join);
		return j != null && YearMonth.from(j).equals(m);
	}

	/** 계약단가 안에 든 고정 수당(연구비·운전보조·자녀보육·유류비). 식대는 PayCalc 가 따로 뺀다 */
	static long fixedAllow(Map<String, Object> r) {
		return r == null ? 0 : n(r.get("RESEARCH_AMT")) + n(r.get("DRIVE_AMT")) + n(r.get("CHILD_AMT")) + n(r.get("FUEL_AMT"));
	}

	/** 그 달 급여 형태의 기준 건. 정규·수습 건, 없으면 본인 계약 건(특고·사업자·알바), 그것도 없으면 마지막 건(목록은 투입일 순) */
	static Map<String, Object> pickPrimary(List<Map<String, Object>> overlap) {
		for (boolean salariedOnly : new boolean[] { true, false }) {
			for (int i = overlap.size() - 1; i >= 0; i--) {
				String t = str(overlap.get(i).get("EMP_TYPE_CD"));
				if (salariedOnly ? PayCalc.isSalaried(t) : PayCalc.isOwn(t)) {
					return overlap.get(i);
				}
			}
		}
		return overlap.get(overlap.size() - 1);
	}

	/**
	 * 기본 칸을 어떻게 셌는지 투입 건별 한 줄씩. sync 와 같은 식을 지금 기준값으로 다시 써 보고,
	 * 저장된 건별 기본과 다르면(마감 달의 엑셀 값, 바뀐 기준값) 저장된 금액만 보인다
	 */
	static List<String> baseHow(Map<String, Object> r, List<Map<String, Object>> ds) {
		List<String> out = new ArrayList<>();
		String ym = str(r.get("PAY_YM"));
		long auto = 0;
		boolean ownPerson = ds.stream().anyMatch(d -> PayCalc.isOwn(str(d.get("DEPLOY_TYPE"))));
		int cover = ym.isEmpty() ? 0 : coverDays(ds, "DEPLOY_TYPE", ym);
		for (Map<String, Object> d : ds) {
			String t = str(d.get("DEPLOY_TYPE")).isEmpty() ? str(r.get("EMP_TYPE_CD")) : str(d.get("DEPLOY_TYPE"));
			// 기본급 조정(사유와 함께 넣은 +/−)은 계산식 끝에 따로 붙인다. 아래 식은 조정 전 금액으로 맞춰 본다
			long adj = n(d.get("BASE_ADJ")), b = n(d.get("BASE_AMT")) - adj, cost = n(d.get("COST_PRICE"));
			int days = (int) n(d.get("WORK_DAYS")), total = (int) n(d.get("TOTAL_DAYS"));
			boolean vendor = ownPerson && !PayCalc.isOwn(t);
			auto += vendor ? 0 : b + adj;
			// 돈 흐름 카드용: 이 건이 급여·기타·수수료 중 무엇인지
			d.put("KIND", !vendor ? "PAY" : PayCalc.isFee(t) ? "FEE" : "ETC");
			// 마감 전 달의 무급휴가 차감(sync 와 같은 식). 아래 식은 차감 전 금액으로 맞춰 보고 끝에 차감을 붙인다
			@SuppressWarnings("unchecked")
			List<Map<String, Object>> un = (List<Map<String, Object>>) r.get("UNPAID");
			int half = ym.isEmpty() || total == 0 ? 0 : com.eep.bo.staff.service.StaffVacationService.unpaidHalfDays(un,
					days == 0 || PayCalc.isSalaried(t) ? YearMonth.parse(ym).atDay(1) : PayCalc.date(d.get("START_DT")), days == 0 || PayCalc.isSalaried(t) ? null : PayCalc.date(d.get("END_DT")), ym); // 정규·수습은 그 달 전체(sync 와 같게)
			// 정규·수습의 무급 달은 (기본+식대)를 일할해 기본급으로만 준 값이라 차감 식 대신 아래에서 한 줄로 적는다
			long cut = half > 0 && b > 0 && !PayCalc.isSalaried(t) ? PayCalc.unpaidCut(cost, half, total) : 0;
			String tail = cut > 0 ? " − 무급휴가 " + (half % 2 == 0 ? String.valueOf(half / 2) : half / 2 + ".5") + "일 " + won(cut) + " = " + won(b) : "";
			b += cut;
			String how;
			if (ym.isEmpty() || total == 0) {
				how = won(b);
			} else if (!PayCalc.isSalaried(t)) {
				how = PayCalc.prorate(cost, days, total) == b ? PayCalc.prorateHow(cost, days, total) : won(b) + " (저장된 값)";
			} else if (b == 0 && (days > 0 || half > 0)) {
				how = half > 0 ? "0 (무급 " + (half % 2 == 0 ? String.valueOf(half / 2) : half / 2 + ".5") + "일 — 식대·수당도 그만큼 빠짐)" : "0 (고정급은 한 달에 한 건만 셉니다)";
			} else if (cover > 0 && cover < total && !probSplit(t, r.get("JOIN_DT"), d.get("PROB_END_DT"), YearMonth.parse(ym))) {
				// 근무일수 일할(sync 와 같은 식). 수당은 급여 줄 값(계약 구성이면 이미 같은 비율로 나뉜 값)을 뺀다
				long[] bm = PayCalc.salaried(t, cost, ym, PayCalc.date(r.get("JOIN_DT")), PayCalc.date(d.get("PROB_END_DT")), YearMonth.parse(ym).atEndOfMonth());
				long fa = fixedAllow(r), full = bm[0] + bm[1], v = PayCalc.leaveMonth(full, cover, total);
				how = v - fa == b ? "근무 " + cover + "/" + total + "일: " + (full == cost ? "월 급여 " : "수습급여 ") + won(full) + " × " + cover + "/" + total + " = " + won(v)
						+ (fa > 0 ? " − 수당 " + won(fa) + " = " + won(b) : "") + " (식대 없음)" : won(b) + " (저장된 값)";
			} else {
				YearMonth m = YearMonth.parse(ym);
				LocalDate end = PayCalc.date(d.get("END_DT"));
				LocalDate lastDay = end != null && YearMonth.from(end).equals(m) ? end : m.atEndOfMonth();
				String s = PayCalc.salariedHow(t, cost, ym, PayCalc.date(r.get("JOIN_DT")), PayCalc.date(d.get("PROB_END_DT")), lastDay);
				// 계약단가 안의 고정 수당(연구비·운전보조·자녀보육·유류비)을 뺀 값이 기본(sync 와 같은 식)
				long fa = fixedAllow(r);
				how = fa > 0 && s.contains("= " + won(b + fa)) ? s + " − 수당(연구비·운전보조·자녀보육·유류비) " + won(fa) + " = " + won(b)
						: s.contains("= " + won(b)) ? s : won(b) + " (저장된 값)";
			}
			if (cut > 0) how = how.endsWith("(저장된 값)") ? won(b - cut) + " (저장된 값)" : how + tail;
			if (half > 0 && b > 0 && PayCalc.isSalaried(t)) how = won(b) + " (무급 " + (half % 2 == 0 ? String.valueOf(half / 2) : half / 2 + ".5") + "일을 뺀 날만큼 (기본급+식대)를 일할해 기본급으로, 식대 없음)";
			if (adj != 0) how += " " + (adj > 0 ? "+" : "−") + " 조정 " + won(Math.abs(adj)) + (str(d.get("BASE_ADJ_REASON")).isEmpty() ? "" : "(" + d.get("BASE_ADJ_REASON") + ")") + " = " + won(n(d.get("BASE_AMT")));
			d.put("HOW", how);
			out.add((vendor ? (PayCalc.isFee(t) ? "[수수료 · 급여 아님] " : "[기타 · 급여 아님] ") : "") + label(d) + " · " + (days < total ? days + "/" + total + "일" : "만근") + " : " + how);
		}
		if (manual(r).contains("BASE_AMT")) {
			out.add("직접 입력 " + won(n(r.get("BASE_AMT"))) + (ds.isEmpty() ? "" : " (자동 계산이면 " + won(auto) + ")"));
		}
		return out;
	}

	/** 합계·손익·확인 사항을 붙인다. details 는 같은 범위의 투입 건별 행 */
	static List<Map<String, Object>> derive(List<Map<String, Object>> rows, List<Map<String, Object>> details) {
		Map<String, List<Map<String, Object>>> byKey = new HashMap<>();
		for (Map<String, Object> d : details) {
			byKey.computeIfAbsent(d.get("PAY_YM") + "/" + d.get("STAFF_SQ"), k -> new ArrayList<>()).add(d);
		}
		for (Map<String, Object> r : rows) {
			List<Map<String, Object>> ds = byKey.getOrDefault(r.get("PAY_YM") + "/" + r.get("STAFF_SQ"), new ArrayList<>());
			long pay = 0, ded = 0, sale = 0, days = 0, totalDays = 0;
			for (String f : PAY_FIELDS) {
				pay += n(r.get(f));
			}
			for (String f : DED_FIELDS) {
				ded += n(r.get(f));
			}
			String type = str(r.get("EMP_TYPE_CD"));
			boolean salaried = PayCalc.isSalaried(type);
			// 본인 계약이 있는 사람의 기타계약·외부 몫은 업체에 주는 돈: 급여(기본)가 아니라 기타(BUY)·수수료(FEE)로 영업이익에서만 뺀다
			boolean hasOwn = ds.stream().anyMatch(d -> PayCalc.isOwn(str(d.get("DEPLOY_TYPE"))));
			long buy = 0, fee = 0, ownSale = 0;
			for (Map<String, Object> d : ds) {
				if (PayCalc.isOwn(str(d.get("DEPLOY_TYPE"))) || str(d.get("DEPLOY_TYPE")).isEmpty()) ownSale += n(d.get("REAL_SALE"));
				sale += n(d.get("REAL_SALE"));
				days += n(d.get("WORK_DAYS"));
				totalDays = n(d.get("TOTAL_DAYS"));
				String dt = str(d.get("DEPLOY_TYPE"));
				if (PayCalc.isSalaried(dt)) {
					salaried = true;
				}
				// 계약별 급여 줄: 본인 계약과 함께 있는 업체 몫 계약은 그 줄의 기본·수당·공제·정산을 따로 가진다(LINE=true). 줄 지급계가 기타·수수료로 나간다
				boolean line = hasOwn && !dt.isEmpty() && !PayCalc.isOwn(dt);
				d.put("LINE", line);
				if (line) {
					long lp = 0, ld = 0;
					for (String f : PAY_FIELDS) {
						lp += n(d.get(f));
					}
					for (String f : DED_FIELDS) {
						ld += n(d.get(f));
					}
					d.put("PAY_TOTAL", lp);
					d.put("DED_TOTAL", ld);
					d.put("NET", lp - ld);
					if (PayCalc.isFee(dt)) {
						fee += lp;
					} else {
						buy += lp;
					}
				}
			}
			// 법정 퇴직금(retire())은 보여 주기만. 영업이익에서는 아래 퇴직금 적립(지급계 1/10)을 뺀다(11/26 엑셀 기준으로 바꿈)
			long company = salaried ? n(r.get("NP_AMT")) + n(r.get("HI_AMT")) + n(r.get("EI_AMT")) + n(r.get("LTC_AMT")) + n(r.get("ACC_AMT")) : 0;
			r.put("SALARIED", salaried);
			Map<String, Object> latest = ds.isEmpty() ? null : ds.get(ds.size() - 1);
			r.put("DETAILS", ds);
			// 공제 출처: 대장을 넣은 줄 = FILE(📄), 특고 자동 = AUTO(🧮). 수기 칸은 MANUAL_FIELDS 로 화면이 가린다
			boolean autoMonth = r.get("LEDGER_PAY") == null && str(r.get("PAY_YM")).compareTo(SP_AUTO_FROM) >= 0;
			boolean spAuto = PayCalc.isFreelance(type) && autoMonth, regAuto = PayCalc.isSalaried(type) && autoMonth;
			r.put("DED_SRC", spAuto || regAuto ? "AUTO" : r.get("LEDGER_PAY") != null || (ded != 0 && str(r.get("PAY_YM")).compareTo(SP_AUTO_FROM) < 0) ? "FILE" : "");
			if (spAuto || regAuto) r.put("DED_AUTO", spAuto ? SP_DED : REG_DED);
			if (spAuto) r.put("DED_HOW", PayCalc.freelanceDedHow(type, pay));
			r.put("PAY_TOTAL", pay);
			r.put("DED_TOTAL", ded);
			r.put("NET", pay - ded);
			r.put("REAL_SALE", sale);
			r.put("COMPANY", company);
			// 외부수수료(개인): 급여로 3.3% 떼고 주지만 영업이익에서는 수수료로 센다(지급계와 두 번 빼지 않음)
			long payCost = pay;
			if (PayCalc.FEE_FREE.equals(type)) {
				fee += pay;
				payCost = 0;
			} else if (PayCalc.REF_FREE.equals(type)) { // 인재추천 · 개인 3.3%: 사업자 추천비처럼 기타 칸으로
				buy += pay;
				payCost = 0;
			}
			// 본인 계약 줄에 보일 몫(12/4 사용자: 업체 몫 계약 줄의 지급계와 기타·수수료가 두 번 보이지 않게). 업체 몫 줄 금액은 그 줄 지급계로만
			long lineBuy = 0, lineFee = 0;
			for (Map<String, Object> d : ds) {
				if (Boolean.TRUE.equals(d.get("LINE"))) {
					if (PayCalc.isFee(str(d.get("DEPLOY_TYPE")))) lineFee += n(d.get("PAY_TOTAL"));
					else lineBuy += n(d.get("PAY_TOTAL"));
				}
			}
			r.put("OWN_BUY", buy - lineBuy);
			r.put("OWN_FEE", fee - lineFee);
			r.put("OWN_SALE", ownSale);
			r.put("BUY", buy);
			r.put("FEE", fee);
			// 투입현황에서 내근직으로 켠 건만 있는 사람(임원·내근)은 엑셀처럼 영업이익에서 뺀다. 급여·공제는 그대로
			boolean office = !ds.isEmpty() && ds.stream().allMatch(d -> "Y".equals(d.get("OFFICE_YN")));
			r.put("OFFICE", office);
			// 퇴직금 적립: 정규·수습은 (기본+식대+연구비+상여+유류비) 1/10 을 영업이익에서 뺀다(11/26 결정, 엑셀 「퇴직금」 수식과 같음 — 운전보조·자녀보육은 빠짐)
			long retireAcc = "REGULAR".equals(type) || "PROBATION".equals(type)
					? Math.round((n(r.get("BASE_AMT")) + n(r.get("MEAL_AMT")) + n(r.get("RESEARCH_AMT")) + n(r.get("BONUS_AMT")) + n(r.get("FUEL_AMT"))) / 10.0) : 0;
			r.put("RETIRE_ACC", retireAcc);
			r.put("PROFIT", office ? 0 : sale - payCost - company - buy - fee - retireAcc);
			r.put("WORK_DAYS", Math.min(days, totalDays));
			r.put("TOTAL_DAYS", totalDays);
			// 근무일수(급여용): 정규·수습은 인사카드 재직일, 나머지는 투입일수와 같다
			// 정규·수습 무급 휴가·휴직 날은 뺀다(급여 일할과 같은 날수, 반차 0.5일). UNPAID 는 마감 전 달에만 붙는다
			Object empDays = r.get("WORK_DAYS");
			if (PayCalc.isSalaried(type) && !str(r.get("PAY_YM")).isEmpty()) {
				String pym = str(r.get("PAY_YM"));
				LocalDate join = PayCalc.date(r.get("JOIN_DT")), from = join == null ? YearMonth.parse(pym).atDay(1) : join;
				@SuppressWarnings("unchecked")
				int half = com.eep.bo.staff.service.StaffVacationService.unpaidHalfDays((List<Map<String, Object>>) r.get("UNPAID"), from, PayCalc.date(r.get("LEAVE_DT")), pym);
				int all = PayCalc.empDays(r.get("JOIN_DT"), r.get("LEAVE_DT"), pym);
				empDays = half % 2 == 0 ? (Object) Math.max(0, all - half / 2) : (Object) Math.max(0, all - half / 2.0);
			}
			r.put("EMP_DAYS", empDays);
			r.put("SALE_PRICE", latest == null ? 0 : n(latest.get("SALE_PRICE")));
			r.put("COST_PRICE", latest == null ? 0 : n(latest.get("COST_PRICE")));
			r.put("BASE_HOW", baseHow(r, ds));
			r.put("REF_ONLY", ds.isEmpty() && (REFERRAL_TYPE.equals(type) || PayCalc.REF_FREE.equals(type)));
		}
		return rows;
	}

	/** 확인 사항: { K 짧은 키워드, D 마우스를 올리면 보일 계산·근거(줄바꿈 구분) } */
	@SuppressWarnings("unchecked")
	static List<Map<String, Object>> flags(Map<String, Object> r) {
		List<Map<String, Object>> f = new ArrayList<>();
		if (NEED_DED.contains(str(r.get("EMP_TYPE_CD"))) && n(r.get("DED_TOTAL")) == 0) {
			flag(f, "공제없음", "공제 합계가 0원입니다.\n공제 불러오기로 대장을 넣거나 칸을 눌러 입력하세요.");
		}
		if (n(r.get("WORK_DAYS")) == 0 && n(r.get("TOTAL_DAYS")) > 0) {
			flag(f, "대기", "이번 달 투입이 없습니다.\n고정급 기본 " + won(n(r.get("BASE_AMT"))) + " 은 그대로 지급합니다.");
		} else if (PayCalc.isSalaried(str(r.get("EMP_TYPE_CD"))) ? n(r.get("EMP_DAYS")) < n(r.get("TOTAL_DAYS")) : n(r.get("WORK_DAYS")) < n(r.get("TOTAL_DAYS"))) {
			StringBuilder d = new StringBuilder();
			for (Map<String, Object> x : (List<Map<String, Object>>) r.get("DETAILS")) {
				if (n(x.get("WORK_DAYS")) < n(x.get("TOTAL_DAYS"))) {
					long cost = n(x.get("COST_PRICE")), raw = n(x.get("TOTAL_DAYS")) == 0 ? 0 : cost * n(x.get("WORK_DAYS")) / n(x.get("TOTAL_DAYS"));
					d.append(d.length() > 0 ? "\n" : "").append(label(x)).append(": (계약단가 ").append(won(cost)).append(" ÷ ").append(x.get("TOTAL_DAYS"))
							.append("일) × ").append(x.get("WORK_DAYS")).append("일 = ").append(won(n(x.get("BASE_AMT"))))
							.append(raw != n(x.get("BASE_AMT")) && raw / PayCalc.PRORATE_UNIT * PayCalc.PRORATE_UNIT == n(x.get("BASE_AMT")) ? " (" + won(PayCalc.PRORATE_UNIT) + "원 미만 버림)" : "");
				}
			}
			flag(f, "일할", d.toString());
		}
		List<Map<String, Object>> plan = (List<Map<String, Object>>) r.getOrDefault("BONUS_PLAN", new ArrayList<>());
		if (n(r.get("BONUS_AMT")) > 0) {
			StringBuilder d = new StringBuilder();
			for (Map<String, Object> b : plan) {
				if (str(b.get("YM")).equals(r.get("PAY_YM")) && Boolean.TRUE.equals(b.get("OK"))) {
					d.append(b.get("LABEL")).append(" ").append(won(n(b.get("AMT")))).append(" (").append(b.get("ACHIEVE_DT")).append(" 달성)\n");
				}
			}
			flag(f, BONUS_K, d + "상여 칸 " + won(n(r.get("BONUS_AMT"))) + (manual(r).contains("BONUS_AMT") ? " (직접 입력)" : "") + "\n✕ 를 누르면 이번 달 상여에서 뺍니다.");
		}
		if (Boolean.TRUE.equals(r.get("REF_ONLY"))) {
			StringBuilder d = new StringBuilder();
			for (Map<String, Object> b : plan) {
				if (isReferral(b) && str(b.get("YM")).equals(r.get("PAY_YM")) && Boolean.TRUE.equals(b.get("OK"))) {
					d.append(b.get("LABEL")).append(" ").append(won(n(b.get("AMT")))).append(" (").append(b.get("ACHIEVE_DT")).append(" 달성)\n");
				}
			}
			flag(f, REFERRAL_K, d + (PayCalc.REF_FREE.equals(r.get("EMP_TYPE_CD")) ? "급여 줄이 없어 인재추천 · 개인 3.3% 로 지급합니다(3.3% 떼고, 세무서 엑셀 프리랜서).\n"
					: "급여 줄이 없어 인재추천(사업자)으로 지급합니다(기타 칸, 매입에도 나감).\n") + "지급 방식은 추천 창(💰)에서 바꿉니다. ✕ 를 누르면 사유를 적고 이 달 추천비를 지웁니다.");
		}
		StringBuilder miss = new StringBuilder();
		for (Map<String, Object> b : plan) {
			if (str(b.get("YM")).equals(r.get("PAY_YM")) && !Boolean.TRUE.equals(b.get("OK")) && !Boolean.TRUE.equals(b.get("STOP")) && !Boolean.TRUE.equals(b.get("WAIT"))) { // 결정 대기는 확인사항 탭에서
				miss.append(b.get("LABEL")).append(" ").append(won(n(b.get("AMT")))).append("\n").append(b.get("WHY")).append("\n");
			}
		}
		if (miss.length() > 0) {
			flag(f, "만근미달", miss + "조건을 못 채워 상여에 넣지 않았습니다. 지급하려면 상여 칸을 직접 고치세요.");
		}
		if (!manual(r).isEmpty()) {
			List<String> names = new ArrayList<>();
			for (String m : manual(r)) {
				names.add(m.equals("BASE_AMT") ? "기본" : m.equals("MEAL_AMT") ? "식대" : m.equals("BONUS_AMT") ? "상여" : m.matches("D\\d+") ? "계약 건별 기본(업체 몫 등)" : m);
			}
			flag(f, "수기", "사람이 고친 칸: " + String.join(", ", names) + "\n자동계산을 덮어쓰지 않습니다. 빈칸으로 저장하면 자동값으로 돌아갑니다.");
		}
		if (r.get("LEDGER_PAY") != null && n(r.get("LEDGER_PAY")) != n(r.get("PAY_TOTAL"))) {
			flag(f, "대장차", "대장 지급합계 " + won(n(r.get("LEDGER_PAY"))) + "\n화면 지급계 " + won(n(r.get("PAY_TOTAL"))) + "\n차이 " + signed(n(r.get("LEDGER_PAY")) - n(r.get("PAY_TOTAL")))
					+ "\n대장이 맞으면 해당 지급 칸을 고치세요.");
		}
		odd(f, r);
		r.put("FLAGS", f);
		return f;
	}

	/**
	 * 「확인사항」 탭의 이상한 것(12/3 사용자): 매출 0 · 영업이익 마이너스 · 업체/단가 빠짐. 다른 확인 사항처럼 ✕(확인 완료)로 그 달에서 숨긴다.
	 * 내근직·그 달 근무가 없는 줄(대기·추천비만)·휴가/퇴직금 건은 뺀다. 단가 빠짐은 본인에게 주는 프리 형태만(정규는 계약 급여, 업체 몫은 0원이 정상일 수 있음)
	 */
	@SuppressWarnings("unchecked")
	private static void odd(List<Map<String, Object>> f, Map<String, Object> r) {
		List<Map<String, Object>> ds = (List<Map<String, Object>>) r.getOrDefault("DETAILS", new ArrayList<>());
		if (!Boolean.TRUE.equals(r.get("OFFICE")) && !ds.isEmpty() && n(r.get("WORK_DAYS")) > 0) {
			long out = n(r.get("PAY_TOTAL")) + n(r.get("BUY")) + (PayCalc.FEE_FREE.equals(r.get("EMP_TYPE_CD")) ? 0 : n(r.get("FEE")));
			if (n(r.get("REAL_SALE")) == 0 && out > 0) {
				flag(f, "매출0", "이번 달 실매출이 0원인데 나가는 돈이 " + won(out) + " 있습니다.\n매출단가·매출처가 빠졌는지 보고, 맞으면 ✕(확인)을 누르세요.");
			} else if (n(r.get("PROFIT")) < 0) {
				flag(f, "손익마이너스", "영업이익 " + signed(n(r.get("PROFIT"))) + "\n실매출 " + won(n(r.get("REAL_SALE"))) + " − 나가는 돈 " + won(out) + " − 회사부담·적립\n단가가 맞는지 보고, 맞으면 ✕(확인)을 누르세요.");
			}
		}
		List<String> noPartner = new ArrayList<>(), noCost = new ArrayList<>();
		for (Map<String, Object> d : ds) {
			String t = str(d.get("DEPLOY_TYPE")), prj = str(d.get("PRJ_NM"));
			if (prj.contains("휴가") || prj.contains("퇴직금")) {
				continue;
			}
			if ("EXTERNAL_MCS".equals(t) && str(d.get("BUY_PARTNER_NM")).isEmpty()) {
				noPartner.add(label(d));
			}
			if (n(d.get("COST_PRICE")) == 0 && PayCalc.isOwn(t) && !PayCalc.isSalaried(t)) {
				noCost.add(label(d));
			}
		}
		if (!noPartner.isEmpty()) {
			flag(f, "업체없음", "외부수수료(사업자)인데 업체(매입처)가 없습니다.\n" + String.join("\n", noPartner) + "\n형태 칸의 🏢 를 눌러 업체를 고르세요.");
		}
		if (!noCost.isEmpty()) {
			flag(f, "단가0", "계약단가가 0원입니다.\n" + String.join("\n", noCost) + "\n계약단가를 넣거나, 맞으면 ✕(확인)을 누르세요.");
		}
	}

	static final String CHANGE_K = "변동";
	/** 지난달과 견줄 칸(지급·공제) */
	static final String[][] CHANGE_COLS = { { "BASE_AMT", "기본" }, { "MEAL_AMT", "식대" }, { "RESEARCH_AMT", "연구비" }, { "DRIVE_AMT", "운전보조" }, { "CHILD_AMT", "자녀보육" },
			{ "BONUS_AMT", "상여" }, { "FUEL_AMT", "유류비" }, { "NP_AMT", "국민연금" }, { "HI_AMT", "건강보험" }, { "LTC_AMT", "장기요양" }, { "EI_AMT", "고용보험" },
			{ "ACC_AMT", "산재보험" }, { "IT_AMT", "소득세" }, { "LIT_AMT", "지방소득세" }, { "NP_SETTLE", "국민연금 정산" }, { "HI_SETTLE", "건강보험 정산" },
			{ "EI_SETTLE", "고용보험 정산" }, { "LTC_SETTLE", "장기요양 정산" }, { "IT_SETTLE", "소득세 정산" }, { "LIT_SETTLE", "지방소득세 정산" },
			{ "MUTUAL_AMT", "상조회비" }, { "ETC_DED", "기타공제" } };

	private static void flag(List<Map<String, Object>> f, String keyword, String detail) {
		Map<String, Object> m = new HashMap<>();
		m.put("K", keyword);
		m.put("D", detail);
		f.add(m);
	}

	private static String label(Map<String, Object> d) {
		String s = (str(d.get("CLIENT_NM")) + " " + str(d.get("PRJ_NM"))).trim();
		return s.isEmpty() ? "투입" : s;
	}

	private static String won(long v) {
		return String.format("%,d", v);
	}

	private static String signed(long v) {
		return (v > 0 ? "+" : "") + String.format("%,d", v);
	}

	// ── 수정·마감 ──

	public void saveField(Map<String, Object> p, String loginId) {
		String ym = str(p.get("YM")), field = str(p.get("FIELD")), raw = str(p.get("VALUE")).replace(",", "").trim();
		checkYm(ym);
		require(!closed(ym), "마감된 달은 고칠 수 없습니다. 마감을 해제한 뒤 고쳐 주세요.");
		require(PAY_FIELDS.contains(field) || DED_FIELDS.contains(field) || "MEMO".equals(field), "고칠 수 없는 칸입니다.");
		Map<String, Object> q = one("YM", ym);
		q.put("STAFF_SQ", p.get("STAFF_SQ"));
		List<Map<String, Object>> found = mapper.selectPayrollRows(q);
		require(!found.isEmpty(), "급여 행을 찾지 못했습니다. 새로 고쳐 주세요.");
		Map<String, Object> cur = found.get(0);
		Set<String> manual = manual(cur);
		// 자동 칸(지급 칸 + 특고 공제 4칸): 값을 넣으면 수기로 고정, 빈 값이면 자동으로 되돌림
		boolean autoLike = AUTO_FIELDS.contains(field) || (PayCalc.isFreelance(str(cur.get("EMP_TYPE_CD"))) && SP_DED.contains(field))
				|| (PayCalc.isSalaried(str(cur.get("EMP_TYPE_CD"))) && REG_DED.contains(field))
				|| ("MUTUAL_AMT".equals(field) && ym.compareTo(MUTUAL_FROM) >= 0);
		// 계약별 급여 줄: DEPLOY_SQ 를 보냈고 그 건이 본인 계약과 함께 있는 업체 몫 계약이면 그 줄(PAYROLL_D)에 저장한다. 아니면 지금처럼 급여 행
		List<Map<String, Object>> ds = "MEMO".equals(field) ? new ArrayList<>() : mapper.selectPayrollDetails(q);
		// 기본급은 직접 고치지 않는다(11/30 결정): 사유와 함께 넣는 기본급 조정으로만. 빈 값(자동으로 되돌리기)과 투입 건이 없는 급여 줄(조정을 걸 건이 없음)만 받는다
		require(!"BASE_AMT".equals(field) || raw.isEmpty() || ds.isEmpty(), "기본급은 직접 고칠 수 없습니다. 기본 칸 옆 ± 조정으로 사유와 함께 고쳐 주세요.");
		if (!str(p.get("DEPLOY_SQ")).isEmpty() && !"MEMO".equals(field)) {
			boolean hasOwn = ds.stream().anyMatch(d -> PayCalc.isOwn(str(d.get("DEPLOY_TYPE"))));
			Map<String, Object> d = ds.stream().filter(x -> str(x.get("DEPLOY_SQ")).equals(str(p.get("DEPLOY_SQ")))).findFirst().orElse(null);
			require(d != null, "그 달 투입 건을 찾지 못했습니다. 새로 고쳐 주세요.");
			String dt = str(d.get("DEPLOY_TYPE"));
			if (hasOwn && !dt.isEmpty() && !PayCalc.isOwn(dt)) {
				saveLineField(ym, cur, d, field, raw, manual, loginId);
				return;
			}
			if ("BASE_AMT".equals(field)) {
				manual.remove("D" + d.get("DEPLOY_SQ")); // 본인 계약 건에 걸어 둔 건별 고정도 함께 푼다
			}
		}
		Object value;
		if ("MEMO".equals(field)) {
			value = raw;
		} else if (raw.isEmpty() && autoLike) {
			manual.remove(field);
			value = n(cur.get(field)); // 다음 계산 때 자동값으로 바뀐다
		} else {
			value = BoDeployService.money(raw.isEmpty() ? "0" : raw);
			require(DED_FIELDS.contains(field) || (Long) value >= 0, "지급 금액은 0 이상이어야 합니다.");
			if (autoLike) {
				manual.add(field);
			}
		}
		q.put("FIELD", field);
		q.put("VALUE", value);
		q.put("MANUAL_FIELDS", String.join(",", manual));
		q.put("UPDT_EMPLY_ID", loginId);
		mapper.updatePayrollField(q);
		if (!"MEMO".equals(field)) {
			change(ym, p.get("STAFF_SQ"), field, cur.get(field), value, raw.isEmpty() && autoLike ? "자동으로 되돌림" : null, loginId);
		}
	}

	/**
	 * 업체 몫 계약 줄의 한 칸. 기본은 값을 넣으면 그 건을 수기로 고정(급여 행 MANUAL_FIELDS 의 D+투입번호), 빈칸이면 고정을 풀어 다음 계산 때 계약단가 일할로 돌아간다.
	 * 이력은 급여 수정이력에 LINE_칸이름 으로 남긴다(사유에 그 계약 이름). 되돌리기는 칸을 다시 고치는 것으로 한다
	 */
	private void saveLineField(String ym, Map<String, Object> cur, Map<String, Object> d, String field, String raw, Set<String> manual, String loginId) {
		Map<String, Object> q = one("YM", ym);
		q.put("STAFF_SQ", cur.get("STAFF_SQ"));
		q.put("DEPLOY_SQ", d.get("DEPLOY_SQ"));
		String pin = "D" + d.get("DEPLOY_SQ");
		boolean base = "BASE_AMT".equals(field), unpin = base && raw.isEmpty();
		long value = unpin ? n(d.get(field)) : BoDeployService.money(raw.isEmpty() ? "0" : raw);
		require(DED_FIELDS.contains(field) || value >= 0, "지급 금액은 0 이상이어야 합니다.");
		if (!unpin) {
			q.put("FIELD", field);
			// 화면의 기본은 기본급 조정이 더해진 값이다. 넣은 값이 그대로 보이게 조정 합을 뺀 값을 저장한다
			q.put("VALUE", base ? value - n(d.get("BASE_ADJ")) : value);
			require(mapper.updatePayrollDetailField(q) == 1, "그 달 투입 건을 찾지 못했습니다. 새로 고쳐 주세요.");
		}
		if (base && (unpin ? manual.remove(pin) : manual.add(pin))) {
			q.put("MANUAL_FIELDS", String.join(",", manual));
			q.put("UPDT_EMPLY_ID", loginId);
			mapper.updatePayrollManual(q);
		}
		change(ym, cur.get("STAFF_SQ"), "LINE_" + field, d.get(field), value, "계약 줄: " + label(d) + (unpin ? " · 자동으로 되돌림" : ""), loginId);
	}

	public void setClosed(String ym, boolean close, String reason, String loginId) {
		checkYm(ym);
		require(close || !reason.trim().isEmpty(), "마감 해제 사유를 입력해 주세요.");
		if (close) {
			sync(ym); // 마감하는 순간의 투입 상태로 확정한다
		}
		Map<String, Object> q = one("YM", ym);
		q.put("CLOSED_YN", close ? "Y" : "N");
		q.put("EMPLY_ID", loginId);
		mapper.saveClosed(q);
		change(ym, 0, close ? "CLOSE" : "REOPEN", null, null, close ? null : reason.trim(), loginId);
	}

	// ── 대장 불러오기 ──

	/** 파일들을 읽어 직원과 맞춰 보여 주고, 반영할 때 쓰도록 세션에 둔다 */
	public Map<String, Object> importPreview(String ym, List<byte[]> files, Map<String, Object> session) {
		checkYm(ym);
		require(!closed(ym), "마감된 달에는 불러올 수 없습니다.");
		require(!files.isEmpty(), "급여대장이나 사업소득대장 파일을 골라 주세요.");
		List<Map<String, Object>> rows = new ArrayList<>(), summary = new ArrayList<>();
		for (byte[] f : files) {
			PayLedgerParser.Result r = PayLedgerParser.parse(f);
			if (r.ym == null) throw com.eep.bo.feedback.FormReport.unread("급여·사업소득대장 엑셀", "대장 제목에서 귀속월을 찾지 못했습니다.");
			require(ym.equals(r.ym), (PayLedgerParser.KIND_PAY.equals(r.kind) ? "급여대장" : "사업소득대장") + "의 귀속월(" + r.ym + ")이 " + ym + " 과 다릅니다.");
			r.rows.forEach(x -> x.put("SRC_CD", r.kind));
			rows.addAll(r.rows);
			Map<String, Object> s = new HashMap<>();
			s.put("KIND", r.kind);
			s.put("COUNT", r.rows.size());
			summary.add(s);
		}
		Map<String, Object> codes = new HashMap<>();
		mapper.selectLedgerCodes().forEach(c -> codes.put(c.get("SRC_CD") + "/" + c.get("LEDGER_CD"), c.get("STAFF_SQ")));
		Map<String, List<Object>> byName = new HashMap<>();
		for (Map<String, Object> s : mapper.selectStaffOptions()) {
			byName.computeIfAbsent(str(s.get("STAFF_NM")), k -> new ArrayList<>()).add(s.get("STAFF_SQ"));
		}
		Map<Object, Map<String, Object>> pays = new HashMap<>();
		List<Map<String, Object>> payRows = derive(mapper.selectPayrollRows(one("YM", ym)), mapper.selectPayrollDetails(one("YM", ym)));
		claims(ym, payRows);
		payRows.forEach(r -> pays.put(String.valueOf(r.get("STAFF_SQ")), r));
		for (Map<String, Object> r : rows) {
			Object staff = codes.get(r.get("SRC_CD") + "/" + r.get("LEDGER_CD"));
			List<Object> same = byName.get(str(r.get("LEDGER_NM")));
			if (staff == null && same != null && same.size() == 1) {
				staff = same.get(0);
			}
			r.put("STAFF_SQ", staff);
			Map<String, Object> pay = staff == null ? null : pays.get(String.valueOf(staff));
			r.put("SYSTEM_PAY", pay == null ? null : pay.get("PAY_TOTAL"));
			r.put("CLAIM_AMT", pay == null ? null : pay.get("CLAIM_AMT")); // 출산휴가 나라 청구: 대장 지급 = 실지급 − 청구
			r.put("CLAIM_HOW", pay == null ? null : pay.get("CLAIM_HOW"));
			// 사업소득대장(특고): 자동 계산과 다른 공제 칸
			if (!PayLedgerParser.KIND_PAY.equals(r.get("SRC_CD"))) {
				long[] sd = PayCalc.freelanceDed(pay == null ? "SPECIAL" : str(pay.get("EMP_TYPE_CD")), n(r.get("LEDGER_PAY")));
				List<String> diff = new ArrayList<>();
				String[] nm = { "고용", "산재", "소득세", "지방세" };
				for (int i = 0; i < SP_DED.size(); i++) if (n(r.get(SP_DED.get(i))) != sd[i]) diff.add(nm[i] + " " + won(n(r.get(SP_DED.get(i)))) + " (자동 " + won(sd[i]) + ")");
				r.put("AUTO_DIFF", String.join(", ", diff));
			}
		}
		session.put(SS_IMPORT, new Object[] { ym, rows });
		Map<String, Object> out = new HashMap<>();
		out.put("rows", rows);
		out.put("files", summary);
		return out;
	}

	/** links: 행 번호 -> 고른 STAFF_SQ (자동으로 못 맞춘 행). 같은 사람이 두 대장에 있으면 더한다 */
	@SuppressWarnings("unchecked")
	public int importApply(String ym, Map<String, Object> links, Map<String, Object> session, String loginId) {
		Object[] saved = (Object[]) session.get(SS_IMPORT);
		require(saved != null && ym.equals(saved[0]), "불러온 파일이 없습니다. 파일을 다시 골라 주세요.");
		require(!closed(ym), "마감된 달에는 불러올 수 없습니다.");
		List<Map<String, Object>> rows = (List<Map<String, Object>>) saved[1];
		Map<String, Map<String, Object>> merged = new LinkedHashMap<>();
		for (int i = 0; i < rows.size(); i++) {
			Map<String, Object> r = rows.get(i);
			String chosen = str(links.get("LINK_" + i));
			Object staff = chosen.isEmpty() ? r.get("STAFF_SQ") : chosen;
			if (staff == null) {
				continue;
			}
			if (!chosen.isEmpty()) {
				Map<String, Object> code = new HashMap<>();
				code.put("SRC_CD", r.get("SRC_CD"));
				code.put("LEDGER_CD", r.get("LEDGER_CD"));
				code.put("STAFF_SQ", staff);
				mapper.saveLedgerCode(code);
			}
			Map<String, Object> m = merged.computeIfAbsent(String.valueOf(staff), k -> new HashMap<>());
			m.put("SRC_CD", m.containsKey("SRC_CD") ? m.get("SRC_CD") : r.get("SRC_CD"));
			for (String f : DED_FIELDS) {
				m.put(f, n(m.get(f)) + n(r.get(f)));
			}
			m.put("LEDGER_PAY", n(m.get("LEDGER_PAY")) + n(r.get("LEDGER_PAY")));
		}
		Map<String, Map<String, Object>> current = new HashMap<>();
		mapper.selectPayrollRows(one("YM", ym)).forEach(r -> current.put(String.valueOf(r.get("STAFF_SQ")), r));
		for (Map.Entry<String, Map<String, Object>> e : merged.entrySet()) {
			Map<String, Object> q = e.getValue();
			q.put("YM", ym);
			q.put("STAFF_SQ", e.getKey());
			q.put("UPDT_EMPLY_ID", loginId);
			Map<String, Object> cur = current.get(e.getKey());
			if (cur == null) {
				// 이번 달 투입이 없는 사람도 공제는 남긴다. 고용형태는 대장 종류로 짐작하고 투입을 넣으면 다시 맞춰진다
				Map<String, Object> ins = one("YM", ym);
				ins.put("STAFF_SQ", e.getKey());
				ins.put("EMP_TYPE_CD", PayLedgerParser.KIND_PAY.equals(q.get("SRC_CD")) ? PayCalc.REGULAR : "SPECIAL");
				ins.put("BASE_AMT", 0L);
				ins.put("MEAL_AMT", 0L);
				ins.put("BONUS_AMT", 0L);
				mapper.insertPayroll(ins);
				cur = new HashMap<>();
			}
			mapper.updatePayrollDeductions(q);
			for (String f : DED_FIELDS) {
				if (n(cur.get(f)) != n(q.get(f))) {
					change(ym, e.getKey(), f, cur.get(f), q.get(f), "대장 불러오기", loginId);
				}
			}
		}
		session.remove(SS_IMPORT);
		return merged.size();
	}

	// ── 도움 ──

	void change(String ym, Object staffSq, String field, Object before, Object after, String reason, String loginId) {
		Map<String, Object> h = one("YM", ym);
		h.put("STAFF_SQ", staffSq);
		h.put("FIELD", field);
		h.put("BEFORE_VAL", before == null ? null : before.toString());
		h.put("AFTER_VAL", after == null ? null : after.toString());
		h.put("REASON", reason);
		h.put("UPDT_EMPLY_ID", loginId);
		mapper.insertPayrollChange(h);
	}

	private static Set<String> manual(Map<String, Object> r) {
		Set<String> s = new HashSet<>();
		for (String f : str(r.get("MANUAL_FIELDS")).split(",")) {
			if (!f.isEmpty()) {
				s.add(f);
			}
		}
		return s;
	}

	static void checkYm(String ym) {
		require(ym != null && ym.matches("\\d{4}-(0[1-9]|1[0-2])"), "월은 yyyy-MM 형식이어야 합니다.");
	}

	private static Map<String, Object> one(String k, Object v) {
		Map<String, Object> m = new HashMap<>();
		m.put(k, v);
		return m;
	}

	static long n(Object v) {
		return v == null ? 0 : v instanceof Number ? ((Number) v).longValue() : Long.parseLong(v.toString());
	}

	private static String str(Object v) {
		return Objects.toString(v, "");
	}

	private static void require(boolean ok, String message) {
		if (!ok) {
			throw new IllegalArgumentException(message);
		}
	}
}
