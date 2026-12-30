package com.eep.bo.deploy.service;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.eep.bo.batch.service.GoogleDriveApi;
import com.eep.bo.my.DriveConfService;
import com.eep.bo.staff.service.StaffDriveService;
import com.eep.mapper.BoDeployMapper;

/** 투입현황과 매출/매입처. 단가는 급여 권한자에게만 내려보내고 받는다 */
@Service
public class BoDeployService {

	private static final Pattern BIZ_NO = Pattern.compile("\\d{3}-\\d{2}-\\d{5}");
	private static final String[] PARTNER_TEXT = { "BIZ_NO", "CEO_NM", "OPEN_DT", "ADDR", "BIZ_TYPE", "BIZ_ITEM", "MGR_NM", "MGR_POS", "MGR_TEL", "MGR_HP", "MGR_EMAIL", "TAX_EMAIL", "BANK_NM", "ACCOUNT_NO", "ACCOUNT_HOLDER" };
	private static final List<String> FILE_KINDS = Arrays.asList("LICENSE", "LOGO", "SEAL", "BANK");
	private static final String[] DEPLOY_TEXT = { "SALE_PARTNER_SQ", "BUY_PARTNER_SQ", "CLIENT_NM", "PRJ_NM", "WORK_AREA", "GRADE_CD", "END_DT", "PROB_END_DT", "MEMO" };
	private static final String COLUMN_PREF = "DEPLOY_COLUMNS";
	private static final String PAY_COLUMN_PREF = "PAY_COLUMNS";
	private static final Pattern COLUMN_ORDER = Pattern.compile("[A-Z][A-Z0-9_]{0,39}(,[A-Z][A-Z0-9_]{0,39})*");
	private static final int MAX_FILE = 5 * 1024 * 1024;

	@Autowired
	private BoDeployMapper mapper;

	@Autowired
	private StaffDriveService staffDrive;

	@Autowired
	private com.eep.bo.staff.service.BoStaffService staffService;

	@Autowired
	private com.eep.bo.staff.service.StaffCareerService career;

	@Autowired
	private GoogleDriveApi drive;

	@Autowired
	private DeployPriceService prices;

	@Autowired
	private DriveConfService driveConf;

	// ── 공통 ──

	public Map<String, Object> options(String loginId) {
		Map<String, Object> out = new HashMap<>();
		out.put("codes", mapper.selectCodes());
		out.put("staff", mapper.selectStaffOptions());
		out.put("rejoin", mapper.selectRejoinContracts());
		out.put("partners", mapper.selectPartnerList());
		out.put("columns", columnOrder(loginId));
		out.put("detailTabs", columnOrder(loginId, DETAIL_TABS_PREF));
		out.put("rowOrders", rowOrders());
		return out;
	}

	/** 투입현황 「직접 순서」(12/7 사용자): 칩 묶음별 사람 순서, 모든 관리자가 같이 쓴다. 칩 → [STAFF_SQ…] */
	private static final String ROW_PREF_ID = "_SHARED", ROW_PREF = "DEPLOY_ROWS_";
	private static final Pattern ROW_CHIP = Pattern.compile("[A-Z_][A-Z0-9_]{0,39}"), ROW_ORDER = Pattern.compile("\\d{1,9}(,\\d{1,9})*");

	private Map<String, Object> rowOrders() {
		Map<String, Object> out = new HashMap<>();
		mapper.selectPrefsLike(pref(ROW_PREF_ID, ROW_PREF + "%")).forEach(r -> out.put(String.valueOf(r.get("PREF_KEY")).substring(ROW_PREF.length()), Arrays.asList(String.valueOf(r.get("PREF_VAL")).split(","))));
		return out;
	}

	/** 빈 값이면 그 묶음 직접 순서를 지운다 */
	public void saveRowOrder(String chip, String order) {
		if (chip == null || !ROW_CHIP.matcher(chip).matches()) throw new IllegalArgumentException("알 수 없는 묶음입니다.");
		Map<String, Object> p = pref(ROW_PREF_ID, ROW_PREF + chip);
		if (order == null || order.isEmpty()) { mapper.deletePref(p); return; }
		if (order.length() > 1000 || !ROW_ORDER.matcher(order).matches()) throw new IllegalArgumentException("순서 값이 올바르지 않습니다.");
		p.put("PREF_VAL", order);
		mapper.savePref(p);
	}

	/** 투입 상세 팝업 탭 순서(계정마다). 값은 탭 키(INFO,HIST,CTR…) */
	private static final String DETAIL_TABS_PREF = "DEPLOY_DETAIL_TABS";

	public void saveDetailTabs(String loginId, String order) {
		saveColumns(loginId, order, DETAIL_TABS_PREF);
	}

	private List<String> columnOrder(String loginId) {
		return columnOrder(loginId, COLUMN_PREF);
	}

	/** 급여관리 표의 칸 순서(계약 칸 묶음 안에서만) */
	public List<String> payColumnOrder(String loginId) {
		return columnOrder(loginId, PAY_COLUMN_PREF);
	}

	private List<String> columnOrder(String loginId, String key) {
		String saved = mapper.selectPref(pref(loginId, key));
		return saved == null || saved.isEmpty() ? new ArrayList<>() : Arrays.asList(saved.split(","));
	}

	public void saveColumns(String loginId, String order) {
		saveColumns(loginId, order, COLUMN_PREF);
	}

	public void savePayColumns(String loginId, String order) {
		saveColumns(loginId, order, PAY_COLUMN_PREF);
	}

	/**
	 * 빈 값이면 저장을 지워 기본 순서로 돌아간다. 값은 칸 이름 형식(영문 대문자·숫자·밑줄)만 받는다.
	 * 고정 목록으로 받으면 화면에 새 칸(입사일·실매출·추천인 등)을 넣을 때마다 저장이 조용히 실패해 새로고침하면 순서가 되돌아갔다.
	 * 화면은 저장값 중 지금 있는 칸만 쓰므로 모르는 이름은 무시된다
	 */
	private void saveColumns(String loginId, String order, String key) {
		Map<String, Object> p = pref(loginId, key);
		if (order == null || order.isEmpty()) {
			mapper.deletePref(p);
			return;
		}
		if (order.length() > 2000 || !COLUMN_ORDER.matcher(order).matches()) {
			throw new IllegalArgumentException("알 수 없는 컬럼입니다.");
		}
		p.put("PREF_VAL", order);
		mapper.savePref(p);
	}

	private static Map<String, Object> pref(String loginId, String key) {
		Map<String, Object> p = new HashMap<>();
		p.put("EMPLY_ID", loginId);
		p.put("PREF_KEY", key);
		return p;
	}

	// ── 투입 ──

	/** 사람별 현재 건과 전체 건. 단가는 canPay 일 때만 담는다 */
	public Map<String, Object> deployList(boolean canPay) {
		List<Map<String, Object>> all = mapper.selectDeployList();
		if (!canPay) {
			all.forEach(r -> {
				r.remove("SALE_PRICE");
				r.remove("COST_PRICE");
				r.remove("CLIENT_DIRECT_CD");
				r.remove("CLIENT_DIRECT_AMT");
			});
		}
		Map<String, Object> out = new HashMap<>();
		out.put("all", all);
		out.put("prices", canPay ? prices.all() : new HashMap<>()); // 월별 단가(화면이 기준월 단가로 바꿔 보인다)
		out.put("current", current(all, LocalDate.now()));
		out.put("canPay", canPay);
		out.put("memoCounts", mapper.selectDeployMemoCounts());
		out.put("chgCounts", mapper.selectDeployChangeCounts());
		out.put("payCounts", canPay ? mapper.selectPayMonthCounts() : new ArrayList<>());
		return out;
	}

	/** 진행 중인 건을 모두, 없으면 앞으로 시작할 건, 그것도 없으면 재직자의 마지막 건(대기) */
	static List<Map<String, Object>> current(List<Map<String, Object>> all, LocalDate today) {
		Map<Object, List<Map<String, Object>>> byStaff = new LinkedHashMap<>();
		for (Map<String, Object> r : all) {
			byStaff.computeIfAbsent(r.get("STAFF_SQ"), k -> new ArrayList<>()).add(r);
		}
		List<Map<String, Object>> out = new ArrayList<>();
		for (List<Map<String, Object>> rows : byStaff.values()) {
			List<Map<String, Object>> active = new ArrayList<>();
			Map<String, Object> future = null;
			for (Map<String, Object> r : rows) {
				LocalDate start = PayCalc.date(r.get("START_DT")), end = PayCalc.date(r.get("END_DT"));
				if (start.isAfter(today)) {
					future = future == null ? r : future;
				} else if (end == null || !end.isBefore(today)) {
					active.add(r);
				}
			}
			if (!active.isEmpty()) {
				active.forEach(r -> r.put("STATE", "ACTIVE"));
				out.addAll(active);
			} else if (future != null) {
				future.put("STATE", "FUTURE");
				out.add(future);
			} else if (!"LEFT".equals(rows.get(0).get("STATUS_CD"))) {
				Map<String, Object> last = rows.get(rows.size() - 1);
				last.put("STATE", "WAIT");
				out.add(last);
			}
		}
		return out;
	}

	// ── 바로 수정·수정이력·메모 ──

	/** 수정이력에 남기는 칸. 단가는 급여 권한이 있을 때만 남기고 보여 준다 */
	static final List<String> TRACK = Arrays.asList("EMP_TYPE_CD", "SALE_PARTNER_SQ", "BUY_PARTNER_SQ", "CLIENT_NM", "PRJ_NM", "WORK_AREA", "GRADE_CD",
			"START_DT", "END_DT", "PROB_END_DT", "SALE_PRICE", "COST_PRICE", "MEMO", "CLIENT_DIRECT_CD", "CLIENT_DIRECT_AMT", "OFFICE_YN", "REST_FROM_DT", "REST_TO_DT");
	static final List<String> PRICES = Arrays.asList("SALE_PRICE", "COST_PRICE", "CLIENT_DIRECT_CD", "CLIENT_DIRECT_AMT", "SALE_ADJ", "BASE_ADJ");
	/** 고객사 직접계약: 매출단가 옆 아이콘 팝업에서만 고친다(saveDirect) */
	static final List<String> DIRECT = Arrays.asList("CLIENT_DIRECT_CD", "CLIENT_DIRECT_AMT");

	private Map<String, Object> deployOne(Object deploySq) {
		Map<String, Object> q = new HashMap<>();
		q.put("DEPLOY_SQ", deploySq);
		return mapper.selectDeployOne(q);
	}

	private static String norm(Object v) {
		return v == null ? "" : v.toString().trim();
	}

	private static String brief(Map<String, Object> d) {
		return (norm(d.get("CLIENT_NM")) + " " + norm(d.get("PRJ_NM"))).trim() + " · " + norm(d.get("START_DT")) + " ~ " + (norm(d.get("END_DT")).isEmpty() ? "미정" : norm(d.get("END_DT")));
	}

	private void change(Object deploySq, Object staffSq, String field, String before, String after, String reason, String loginId) {
		Map<String, Object> h = new HashMap<>();
		h.put("DEPLOY_SQ", deploySq);
		h.put("STAFF_SQ", staffSq);
		h.put("FIELD", field);
		h.put("BEFORE_VAL", before == null || before.isEmpty() ? null : before);
		h.put("AFTER_VAL", after == null || after.isEmpty() ? null : after);
		h.put("REASON", reason);
		h.put("EMPLY_ID", loginId);
		mapper.insertDeployChange(h);
	}

	/** 저장 전후 행을 칸별로 비교해 바뀐 것만 이력에 남긴다 */
	private void diff(Map<String, Object> before, Map<String, Object> after, boolean canPay, String reason, String loginId) {
		for (String f : TRACK) {
			if (PRICES.contains(f) && !canPay) {
				continue;
			}
			String b = norm(before.get(f)), a = norm(after.get(f));
			boolean same = PRICES.contains(f) && !"CLIENT_DIRECT_CD".equals(f) ? BoPayrollService.n(b.isEmpty() ? 0 : before.get(f)) == BoPayrollService.n(a.isEmpty() ? 0 : after.get(f)) : b.equals(a);
			if (!same) {
				change(after.get("DEPLOY_SQ"), after.get("STAFF_SQ"), f, b, a, reason, loginId);
			}
		}
	}

	/** 목록에서 칸 하나를 바로 고친다. 검사는 saveDeploy 와 같다 */
	public void saveField(Object deploySq, String field, String value, boolean canPay, String loginId, String reason) {
		saveField(deploySq, field, value, canPay, loginId, reason, "");
	}

	/** fromYm: 매출·계약단가를 그 달부터만 바꾼다(투입 시작 달보다 뒤일 때, 12/1 월별 단가). 비면 투입 전체 */
	public void saveField(Object deploySq, String field, String value, boolean canPay, String loginId, String reason, String fromYm) {
		require(TRACK.contains(field), "고칠 수 없는 칸입니다.");
		require(canPay || !PRICES.contains(field), "단가는 급여 권한이 있어야 고칠 수 있습니다.");
		Map<String, Object> row = deployOne(deploySq);
		if (("SALE_PRICE".equals(field) || "COST_PRICE".equals(field)) && row != null && fromYm != null && fromYm.matches("\\d{4}-\\d{2}")
				&& fromYm.compareTo(norm(row.get("START_DT")).substring(0, 7)) > 0) {
			long v = money(value);
			Map<String, Object> at = new HashMap<>(row);
			DeployPriceService.apply(at, prices.all().get(String.valueOf(deploySq)), fromYm);
			prices.saveFrom(row, fromYm, field, v, loginId);
			change(deploySq, row.get("STAFF_SQ"), field, norm(at.get(field)), String.valueOf(v), fromYm + "부터" + (reason == null ? "" : " · " + reason), loginId);
			return;
		}
		if (DIRECT.contains(field)) { // 되돌리기로 들어온 직접계약 칸 하나
			require(row != null, "투입 건을 찾지 못했습니다. 새로 고쳐 주세요.");
			String cd = "CLIENT_DIRECT_CD".equals(field) ? value : norm(row.get("CLIENT_DIRECT_CD")), amt = "CLIENT_DIRECT_AMT".equals(field) ? value : norm(row.get("CLIENT_DIRECT_AMT"));
			saveDirect(deploySq, cd, amt, canPay, loginId, reason);
			return;
		}
		require(row != null, "투입 건을 찾지 못했습니다. 새로 고쳐 주세요.");
		Map<String, Object> p = new HashMap<>();
		row.forEach((k, v) -> p.put(k, v == null ? "" : v.toString()));
		p.put(field, value == null ? "" : value.trim());
		p.put("UPDT_EMPLY_ID", loginId);
		p.put("_REASON", reason);
		saveDeploy(p, canPay);
	}

	/** staffSq 는 화면이 보낸 직원. 이력의 직원과 같아야 한다(시크릿 검사를 그 직원으로 했으므로) */
	/**
	 * 고객사 직접계약 종류·금액. 종류가 비면 둘 다 지운다. 금액은 0보다 크고 매출단가보다 작아야 한다.
	 * 종류는 공통코드 HR_CLIENT_DIRECT 값(화면이 공통코드로 고르게 한다)
	 */
	public void saveDirect(Object deploySq, String cd, String amt, boolean canPay, String loginId, String reason) {
		require(canPay, "고객사 직접계약은 급여 권한이 있어야 고칠 수 있습니다.");
		Map<String, Object> before = deployOne(deploySq);
		require(before != null, "투입 건을 찾지 못했습니다. 새로 고쳐 주세요.");
		String c = cd == null ? "" : cd.trim();
		long a = c.isEmpty() ? 0 : money(amt);
		require(c.isEmpty() || c.matches("[A-Z0-9_]{1,20}"), "직접계약 종류가 올바르지 않습니다.");
		require(c.isEmpty() || (a > 0 && a < BoPayrollService.n(before.get("SALE_PRICE"))), "직접계약 금액은 0보다 크고 매출단가보다 작아야 합니다.");
		Map<String, Object> p = new HashMap<>();
		p.put("DEPLOY_SQ", deploySq);
		p.put("CLIENT_DIRECT_CD", c.isEmpty() ? null : c);
		p.put("CLIENT_DIRECT_AMT", c.isEmpty() ? null : a);
		p.put("UPDT_EMPLY_ID", loginId);
		mapper.updateDeployDirect(p);
		diff(before, deployOne(deploySq), true, reason, loginId);
	}

	public void revert(Object chgSq, Object staffSq, boolean canPay, String loginId) {
		Map<String, Object> q = new HashMap<>();
		q.put("CHG_SQ", chgSq);
		Map<String, Object> h = mapper.selectDeployChange(q);
		require(h != null && norm(h.get("STAFF_SQ")).equals(norm(staffSq)), "이력을 찾지 못했습니다.");
		require(!"Y".equals(h.get("REVERTED_YN")), "이미 되돌린 이력입니다.");
		require(TRACK.contains(norm(h.get("FIELD_NM"))), "칸을 고친 이력만 되돌릴 수 있습니다.");
		require(deployOne(h.get("DEPLOY_SQ")) != null, "지운 투입 건은 되돌릴 수 없습니다.");
		saveField(h.get("DEPLOY_SQ"), norm(h.get("FIELD_NM")), norm(h.get("BEFORE_VAL")), canPay, loginId, "되돌리기 #" + chgSq);
		mapper.markDeployReverted(q);
	}

	public List<Map<String, Object>> changes(Object staffSq, boolean canPay) {
		Map<String, Object> q = new HashMap<>();
		q.put("STAFF_SQ", staffSq);
		List<Map<String, Object>> list = mapper.selectDeployChanges(q);
		if (!canPay) {
			list.removeIf(h -> PRICES.contains(norm(h.get("FIELD_NM"))));
		}
		return list;
	}

	public List<Map<String, Object>> memos(Object staffSq) {
		Map<String, Object> q = new HashMap<>();
		q.put("STAFF_SQ", staffSq);
		return mapper.selectDeployMemos(q);
	}

	public void addMemo(Object staffSq, String content, String loginId) {
		String c = content == null ? "" : content.trim();
		require(!c.isEmpty() && c.length() <= 1000, "메모는 1~1000자로 입력해 주세요.");
		Map<String, Object> q = new HashMap<>();
		q.put("STAFF_SQ", staffSq);
		q.put("CONTENT", c);
		q.put("EMPLY_ID", loginId);
		mapper.insertDeployMemo(q);
	}

	public String memoStaff(Object memoSq) {
		Map<String, Object> q = new HashMap<>();
		q.put("MEMO_SQ", memoSq);
		return mapper.selectDeployMemoStaff(q);
	}

	public void deleteMemo(Object memoSq, String loginId) {
		Map<String, Object> q = new HashMap<>();
		q.put("MEMO_SQ", memoSq);
		q.put("EMPLY_ID", loginId);
		require(mapper.deleteDeployMemo(q) == 1, "본인이 남긴 메모만 지울 수 있습니다.");
	}

	public void saveDeploy(Map<String, Object> p, boolean canPay) {
		require(!text(p, "STAFF_SQ").isEmpty() || !text(p, "DEPLOY_SQ").isEmpty(), "직원을 목록에서 골라 주세요.");
		require(!text(p, "EMP_TYPE_CD").isEmpty(), "고용형태를 골라 주세요.");
		LocalDate start = PayCalc.date(p.get("START_DT"));
		require(start != null, "투입일을 입력해 주세요.");
		String end = text(p, "END_DT"), release = text(p, "PROB_END_DT");
		require(end.isEmpty() || (PayCalc.date(end) != null && !PayCalc.date(end).isBefore(start)), "철수일은 투입일보다 빠를 수 없습니다.");
		require(release.isEmpty() || PayCalc.date(release) != null, "수습해제일이 날짜가 아닙니다.");
		payWay(p);
		// 12/30 사용자: 일반프리(수수료)도 우리가 지급하니 매입처는 우리 회사(정규·특고·고용보험알바와 같게)
		if (PayCalc.FEE_FREE.equals(text(p, "EMP_TYPE_CD"))) {
			p.put("BUY_PARTNER_SQ", mapper.selectPartnerList().stream().filter(x -> PayTransferService.OWN_PARTNER.equals(String.valueOf(x.get("PARTNER_NM")).trim()) && !"D".equals(x.get("USE_YN")))
					.map(x -> String.valueOf(x.get("PARTNER_SQ"))).findFirst().orElse(""));
		}
		boolean keepMemo = !p.containsKey("MEMO"); // 상세 팝업은 메모 칸을 보내지 않는다(메모는 💬 메모 탭) — 지금 값을 지킨다
		for (String f : DEPLOY_TEXT) {
			p.put(f, text(p, f));
		}
		p.put("SALE_PRICE", canPay ? money(p.get("SALE_PRICE")) : 0L);
		p.put("COST_PRICE", canPay ? money(p.get("COST_PRICE")) : 0L);
		p.put("CAN_PAY", canPay);
		String who = text(p, "UPDT_EMPLY_ID"), reason = text(p, "_REASON");
		if (text(p, "DEPLOY_SQ").isEmpty()) {
			mapper.insertDeploy(p);
			change(p.get("DEPLOY_SQ"), p.get("STAFF_SQ"), "NEW", null, brief(p), null, who);
		} else {
			Map<String, Object> before = deployOne(p.get("DEPLOY_SQ"));
			require(before != null, "투입 건을 찾지 못했습니다. 새로 고쳐 주세요.");
			if (keepMemo) p.put("MEMO", text(before, "MEMO"));
			// 내근직: 보내지 않은 요청(칸 바로 수정 등)은 지금 값을 지킨다
			p.put("OFFICE_YN", p.containsKey("OFFICE_YN") ? ("Y".equals(p.get("OFFICE_YN")) ? "Y" : "N") : before.get("OFFICE_YN"));
			// 휴직: REST_YN 을 보낸 요청(투입 상세)만 바꾸고, 그 밖의 요청은 지금 기간을 지킨다
			if (p.containsKey("REST_YN")) {
				boolean rest = "Y".equals(p.get("REST_YN"));
				LocalDate from = rest ? PayCalc.date(p.get("REST_FROM_DT")) : null, to = rest ? PayCalc.date(p.get("REST_TO_DT")) : null;
				require(!rest || from != null, "휴직 시작일을 입력해 주세요.");
				require(!rest || text(p, "REST_TO_DT").isEmpty() || (to != null && !to.isBefore(from)), "휴직 종료일은 시작일보다 빠를 수 없습니다.");
				p.put("REST_FROM_DT", from == null ? "" : from.toString());
				p.put("REST_TO_DT", to == null ? "" : to.toString());
			} else {
				p.put("REST_FROM_DT", text(before, "REST_FROM_DT"));
				p.put("REST_TO_DT", text(before, "REST_TO_DT"));
			}
			mapper.updateDeploy(p);
			Map<String, Object> after = deployOne(p.get("DEPLOY_SQ"));
			// 투입 전체로 고친 단가는 달별 단가 줄에도
			for (String f : new String[] { "SALE_PRICE", "COST_PRICE" }) {
				if (canPay && BoPayrollService.n(before.get(f)) != BoPayrollService.n(after.get(f))) prices.saveAll(p.get("DEPLOY_SQ"), f, BoPayrollService.n(after.get(f)));
			}
			diff(before, after, canPay, reason.isEmpty() ? null : reason, who);
		}
	}

	/**
	 * 외부수수료 지급 방식(12/2): 형태는 외부수수료(EXTERNAL_MCS) 하나로 고르고, 지급 방식 CORP 법인사업자·BIZ 개인사업자(매입, 업체 계산서)
	 * PERSON 개인 3.3% 는 우리가 급여로 주므로 형태를 FEE_FREE 로 저장한다(급여·세무 계산이 이 형태로 돈다). 그 밖의 형태는 지급 방식 없음
	 */
	static void payWay(Map<String, Object> p) {
		// 12/2 뒤에 정리: 지급 방식 고르기는 없앴다. 형태가 곧 방식 — 외부수수료(사업자) EXTERNAL_MCS = 업체 계산서, 일반프리(수수료) FEE_FREE = 개인 3.3%
		String type = text(p, "EMP_TYPE_CD");
		p.put("PAY_WAY_CD", "EXTERNAL_MCS".equals(type) ? "CORP" : "");
	}

	/** 철수일만 늘린다. 단가는 급여 권한자가 넣었을 때만 바꾸고, 메모는 덧붙인다 */
	public void extendDeploy(Map<String, Object> p, boolean canPay) {
		LocalDate end = PayCalc.date(p.get("END_DT"));
		require(end != null, "새 철수일을 입력해 주세요.");
		p.put("END_DT", end.toString());
		p.put("CAN_PAY", canPay);
		p.put("SALE_PRICE", canPay && !text(p, "SALE_PRICE").isEmpty() ? money(p.get("SALE_PRICE")) : null);
		p.put("COST_PRICE", canPay && !text(p, "COST_PRICE").isEmpty() ? money(p.get("COST_PRICE")) : null);
		String memo = text(p, "MEMO");
		p.put("MEMO", memo.isEmpty() ? "" : "[연장 " + LocalDate.now() + "] " + memo);
		Map<String, Object> before = deployOne(p.get("DEPLOY_SQ"));
		require(before != null && mapper.updateDeployEnd(p) == 1, "철수일은 투입일보다 빠를 수 없습니다.");
		diff(before, deployOne(p.get("DEPLOY_SQ")), canPay, "연장", text(p, "UPDT_EMPLY_ID"));
	}

	/** 사내 투입 건과 인사카드 수행이력을 합쳐 최신 순으로. 진행 중이 맨 위 */
	public List<Map<String, Object>> projectHistory(Object staffSq, boolean canPay) {
		return career.items(staffSq); // 인사카드 수행이력 탭과 같은 내용(같은 프로젝트의 이어지는 투입은 한 줄)
	}

	/** STAFF_TO(WAIT 대기 · LEFT 퇴사, 퇴사면 LEAVE_DT)가 있으면 남은 투입이 없는 재직자의 상태도 함께 바꾼다(피드백 77). 안내할 말이 없으면 빈 글 */
	public String deleteDeploy(Map<String, Object> p) {
		require(mapper.countDeployClosed(p) == 0, "마감된 급여에 들어간 투입 건은 삭제할 수 없습니다.");
		Map<String, Object> before = deployOne(p.get("DEPLOY_SQ"));
		// 12/24: 다른 사람이 먼저 지운 건을 옛 화면에서 또 지우면 아무것도 안 지우고 「삭제됨」처럼 보였다
		require(before != null, "이미 삭제된 투입 건이에요(다른 화면에서 먼저 지웠어요). 화면을 새로 읽어요.");
		String to = text(p, "STAFF_TO"), leave = text(p, "LEAVE_DT");
		boolean left = "LEFT".equals(to);
		Map<String, Object> st = null;
		if (!to.isEmpty()) { // 지우기 전에 모두 확인한다
			require(left || "WAIT".equals(to), "직원 상태 값이 올바르지 않습니다.");
			require(!left || leave.matches("\\d{4}-\\d{2}-\\d{2}") && PayCalc.date(leave) != null, "퇴사일을 입력해 주세요.");
			Map<String, Object> q = new HashMap<>(p);
			q.put("STAFF_SQ", before.get("STAFF_SQ"));
			q.put("TODAY", LocalDate.now(java.time.ZoneId.of("Asia/Seoul")).toString());
			st = mapper.selectStaffAfterDelete(q);
			require(st != null && "WORK".equals(st.get("STATUS_CD")) && ((Number) st.get("LIVE_CNT")).intValue() == 0, "그사이 직원 상태나 다른 투입 건이 바뀌었습니다. 화면을 새로 읽고 다시 해 주세요.");
		}
		mapper.deleteDeploy(p);
		String moved = to.isEmpty() ? "" : " · 직원 상태 재직 → " + (left ? "퇴사(" + leave + ")" : "대기");
		change(before.get("DEPLOY_SQ"), before.get("STAFF_SQ"), "DELETE", brief(before) + moved, null, null, text(p, "UPDT_EMPLY_ID"));
		if (st == null) return "";
		if (left) staffField(before.get("STAFF_SQ"), "LEAVE_DT", leave, p);
		staffField(before.get("STAFF_SQ"), "STATUS_CD", to, p);
		List<String> notes = new ArrayList<>();
		notes.add("투입 건을 삭제하고 직원 상태를 " + (left ? "퇴사" : "대기") + "로 바꿨습니다.");
		if (((Number) st.get("CONTRACT_CNT")).intValue() > 0) notes.add("끝나지 않은 계약이 남아 있어요. 직원관리 인사카드의 계약 목록에서 정리해 주세요.");
		if (left && ((Number) st.get("EQP_CNT")).intValue() > 0) notes.add("반납하지 않은 장비가 " + st.get("EQP_CNT") + "대 있습니다.");
		String drive = staffDrive.statusChanged(before.get("STAFF_SQ"), "WORK", to);
		if (drive != null) notes.add(drive);
		return String.join("\n", notes);
	}

	private void staffField(Object staffSq, String field, String value, Map<String, Object> p) {
		Map<String, Object> q = new HashMap<>();
		q.put("STAFF_SQ", staffSq);
		q.put("FIELD", field);
		q.put("VALUE", value);
		q.put("UPDT_EMPLY_ID", p.get("UPDT_EMPLY_ID"));
		staffService.fieldSave(q);
	}

	// ── 매출/매입처 ──

	public List<Map<String, Object>> partnerList() {
		return mapper.selectPartnerList();
	}

	/**
	 * files: 종류(LICENSE·LOGO·SEAL·BANK) -> FILE_NM, FILE_TYPE, FILE_DATA. removes: 지울 종류.
	 * 사업자등록증은 거래처 행에, 나머지는 TB_EEP_PARTNER_FILE_R 에 둔다.
	 */
	public void savePartner(Map<String, Object> p, Map<String, Map<String, Object>> files, List<String> removes) {
		require(!text(p, "PARTNER_NM").isEmpty(), "상호를 입력해 주세요.");
		require("Y".equals(p.get("SALE_YN")) || "Y".equals(p.get("BUY_YN")), "매출처·매입처 중 하나 이상 골라 주세요.");
		for (String f : PARTNER_TEXT) {
			p.put(f, text(p, f));
		}
		p.put("PARTNER_NM", text(p, "PARTNER_NM"));
		p.put("SALE_YN", "Y".equals(p.get("SALE_YN")) ? "Y" : "N");
		p.put("BUY_YN", "Y".equals(p.get("BUY_YN")) ? "Y" : "N");
		p.put("USE_YN", "N".equals(p.get("USE_YN")) ? "N" : "Y");
		String sq = text(p, "PARTNER_SQ"), no = text(p, "BIZ_NO");
		require(no.isEmpty() || BIZ_NO.matcher(no).matches(), "사업자등록번호는 000-00-00000 형식으로 입력해 주세요.");
		if (!no.isEmpty()) {
			Map<String, Object> q = new HashMap<>();
			q.put("BIZ_NO", no);
			q.put("PARTNER_SQ", sq.isEmpty() ? 0 : Integer.parseInt(sq));
			require(mapper.countBizNo(q) == 0, "이미 등록된 사업자등록번호입니다.");
		}
		for (String k : files.keySet()) {
			require(FILE_KINDS.contains(k), "알 수 없는 서류 종류입니다.");
			Map<String, Object> f = files.get(k);
			checkFile((String) f.get("FILE_NM"), (byte[]) f.get("FILE_DATA"));
		}
		Map<String, Object> lic = files.get("LICENSE");
		p.put("FILE_NM", lic == null ? null : lic.get("FILE_NM"));
		p.put("FILE_TYPE", lic == null ? null : lic.get("FILE_TYPE"));
		p.put("FILE_DATA", lic == null ? null : lic.get("FILE_DATA"));
		p.put("LICENSE_DEL", lic == null && removes.contains("LICENSE"));
		if (sq.isEmpty()) {
			mapper.insertPartner(p);
		} else {
			mapper.updatePartner(p);
		}
		for (String k : removes) {
			if (!"LICENSE".equals(k) && FILE_KINDS.contains(k) && !files.containsKey(k)) {
				Map<String, Object> q = new HashMap<>();
				q.put("PARTNER_SQ", p.get("PARTNER_SQ"));
				q.put("FILE_CD", k);
				mapper.deletePartnerFile(q);
			}
		}
		for (Map.Entry<String, Map<String, Object>> e : files.entrySet()) {
			if (!"LICENSE".equals(e.getKey())) {
				Map<String, Object> q = new HashMap<>(e.getValue());
				q.put("PARTNER_SQ", p.get("PARTNER_SQ"));
				q.put("FILE_CD", e.getKey());
				q.put("UPDT_EMPLY_ID", p.get("UPDT_EMPLY_ID"));
				mapper.savePartnerFile(q);
			}
		}
	}

	public List<Map<String, Object>> partnerDeploys(Map<String, Object> p) {
		return mapper.selectPartnerDeploys(p);
	}

	/** 투입 기록이 있으면 숨기기만 하고(지난 기록에 이름 유지) "HIDE", 없으면 지우고 "DELETE" */
	public String deletePartner(Map<String, Object> p) {
		if (mapper.countPartnerUse(p) > 0) {
			mapper.hidePartner(p);
			return "HIDE";
		}
		mapper.deletePartnerFile(p);
		mapper.deletePartner(p);
		return "DELETE";
	}

	/** KIND 가 없거나 LICENSE 면 사업자등록증, 아니면 첨부 서류 */
	public Map<String, Object> partnerFile(Map<String, Object> p) {
		String kind = text(p, "KIND");
		if (kind.isEmpty() || "LICENSE".equals(kind)) {
			return mapper.selectPartnerFile(p);
		}
		p.put("FILE_CD", kind);
		return mapper.selectPartnerAttach(p);
	}

	/**
	 * 서류 한 장을 읽어 종류와 칸 값을 돌려준다. kind 가 비면 파일 이름, 그다음 글자로 종류를 맞힌다.
	 * 로고·직인은 글자를 읽지 않는다. 글자 있는 PDF 는 바로, 스캔·사진은 구글 드라이브 OCR 로 읽는다.
	 */
	public Map<String, Object> readDoc(String fileName, String fileType, byte[] data, String kind) throws IOException {
		checkFile(fileName, data);
		String k = kind == null || kind.isEmpty() ? BizLicenseParser.kindByName(fileName) : kind;
		require(k == null || FILE_KINDS.contains(k), "알 수 없는 서류 종류입니다.");
		Map<String, Object> out = new HashMap<>();
		String warning = "";
		Map<String, String> fields = new HashMap<>();
		if (!"LOGO".equals(k) && !"SEAL".equals(k)) {
			String text = isPdf(fileName) ? pdfText(data) : "";
			if (text.trim().length() < 20) {
				try {
					text = ocr(fileName, fileType, data);
				} catch (IllegalArgumentException e) {
					warning = "자동입력을 못 했습니다. " + e.getMessage();
				} catch (Exception e) {
					System.out.println("PARTNER_OCR_ERROR " + e.getClass().getSimpleName());
					warning = "글자를 읽지 못했습니다. 직접 입력해 주세요.";
				}
			}
			if (k == null) {
				k = BizLicenseParser.kindByText(text);
			}
			if ("LICENSE".equals(k)) {
				fields = BizLicenseParser.parse(text);
			} else if ("BANK".equals(k)) {
				fields = BizLicenseParser.bank(text);
			}
			if (("LICENSE".equals(k) || "BANK".equals(k)) && fields.isEmpty() && warning.isEmpty()) {
				if (text.trim().length() < 20) warning = "글자를 읽지 못했습니다. 직접 입력해 주세요."; // 흐린 사진은 양식 문제가 아니다
				else warning = "글자는 읽었지만 채울 값을 찾지 못했습니다. 직접 입력해 주세요.";
				if (text.trim().length() >= 20 && com.eep.bo.feedback.FormReport.report("LICENSE".equals(k) ? "거래처 사업자등록증" : "거래처 통장 사본", "글자는 읽었지만 채울 값을 찾지 못했습니다.", null)) warning += com.eep.bo.feedback.FormReport.NOTE;
			}
		}
		out.put("kind", k);
		out.put("fields", fields);
		out.put("warning", warning);
		return out;
	}

	private String ocr(String fileName, String fileType, byte[] data) {
		String driveRoot = driveConf.get("PARTNER", "TEMP");
		require(driveRoot != null && !driveRoot.isEmpty(), "매출·매입처 ⚙ 드라이브 설정에서 임시 폴더를 먼저 정해 주세요.");
		String token = staffDrive.token();
		String id = (String) drive.upload("거래처-임시-" + fileName, fileType, data, driveRoot, token).get("id");
		try {
			return drive.ocrText(id, token);
		} finally {
			drive.delete(id, token);
		}
	}

	private static String pdfText(byte[] data) throws IOException {
		try (PDDocument doc = PDDocument.load(data)) {
			return new PDFTextStripper().getText(doc);
		} catch (org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException e) {
			return "";
		}
	}

	private static boolean isPdf(String name) {
		return name != null && name.toLowerCase().endsWith(".pdf");
	}

	private static void checkFile(String name, byte[] data) {
		require(data != null && data.length > 0, "파일이 비어 있습니다.");
		require(data.length <= MAX_FILE, "파일은 5MB 까지 올릴 수 있습니다.");
		require(name != null && name.toLowerCase().matches(".*\\.(pdf|jpg|jpeg|png)"), "PDF, JPG, PNG 파일만 올릴 수 있습니다.");
	}

	static long money(Object v) {
		String s = v == null ? "" : v.toString().replace(",", "").trim();
		if (s.isEmpty()) {
			return 0;
		}
		try {
			return Long.parseLong(s);
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException("금액은 숫자로 입력해 주세요.");
		}
	}

	private static String text(Map<String, Object> p, String k) {
		return p.get(k) == null ? "" : p.get(k).toString().trim();
	}

	private static void require(boolean ok, String message) {
		if (!ok) {
			throw new IllegalArgumentException(message);
		}
	}
}
