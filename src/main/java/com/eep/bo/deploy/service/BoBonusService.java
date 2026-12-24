package com.eep.bo.deploy.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.eep.mapper.BoDeployMapper;

/** 상여관리(조건)와 직원관리의 상여 적용 토글. 금액 계산은 BonusCalc, 급여 반영은 BoPayrollService.sync */
@Service
public class BoBonusService {

	/** 급여 계산이 추천비를 넣기 시작한 달(추천 연결을 넣은 2026-11-30). 그 앞 달은 엑셀 이관이라 실제 기록으로 지급 여부를 본다 */
	static final String AUTO_FROM = "2026-11";
	/** 이 말로 시작하는 조정 사유 = 그 달 상여 기록은 없지만 다른 경로로 준 것이 확인된 회차 */
	static final String PAID_NOTE = "지급 확인";

	@Autowired
	private BoDeployMapper mapper;

	@Autowired
	private BoPayrollService payroll;

	@Autowired
	private PayTaxInfoService taxInfo;

	@Autowired
	private com.eep.bo.my.TelegramService telegram;

	@Autowired
	private SecretFilter secret;

	/** items = 상여 항목, applies = 켠 사람(계약 형태 기본으로 켜진 사람 DEF=Y 포함, 이 사람만 끈 줄은 뺌) */
	public Map<String, Object> list() {
		Map<String, Object> out = new HashMap<>();
		List<Map<String, Object>> items = mapper.selectBonusList();
		out.put("items", items);
		out.put("applies", BonusCalc.effective(items, mapper.selectBonusApplies(), mapper.selectDeployList(), java.time.LocalDate.now()));
		return out;
	}

	/** 계약 형태 기본을 바꾸면 새로 켜질 사람 · 꺼질 사람(저장 전 미리보기) */
	public Map<String, Object> typePreview(Object bonusSq, String typeDef) {
		List<Map<String, Object>> items = mapper.selectBonusList(), raw = mapper.selectBonusApplies(), deploys = mapper.selectDeployList();
		Map<String, Object> item = items.stream().filter(b -> str(b.get("BONUS_SQ")).equals(str(bonusSq))).findFirst().orElse(null);
		Map<String, Object> next = new HashMap<>(item == null ? new HashMap<>() : item);
		next.put("BONUS_SQ", item == null ? "NEW" : item.get("BONUS_SQ"));
		next.put("USE_YN", "Y");
		next.put("TARGET_CD", "SELF");
		next.put("TYPE_DEF", mergeTypeDef(item == null ? "" : str(item.get("TYPE_DEF")), typeDef));
		java.time.LocalDate today = java.time.LocalDate.now();
		Set<String> before = new HashSet<>(), after = new HashSet<>();
		Map<String, String> names = new HashMap<>();
		if (item != null) {
			BonusCalc.effective(java.util.Collections.singletonList(item), raw, deploys, today).stream().filter(a -> str(a.get("BONUS_SQ")).equals(str(bonusSq))).forEach(a -> before.add(str(a.get("STAFF_SQ"))));
		}
		BonusCalc.effective(java.util.Collections.singletonList(next), raw, deploys, today).stream().filter(a -> str(a.get("BONUS_SQ")).equals(str(next.get("BONUS_SQ")))).forEach(a -> {
			after.add(str(a.get("STAFF_SQ")));
			names.put(str(a.get("STAFF_SQ")), str(a.get("STAFF_NM")));
		});
		deploys.forEach(d -> names.putIfAbsent(str(d.get("STAFF_SQ")), str(d.get("STAFF_NM"))));
		Map<String, Object> out = new HashMap<>();
		out.put("on", after.stream().filter(s -> !before.contains(s)).map(names::get).sorted().collect(Collectors.toList()));
		out.put("off", before.stream().filter(s -> !after.contains(s)).map(names::get).sorted().collect(Collectors.toList()));
		return out;
	}

	/** 화면이 보낸 "REGULAR:,SPECIAL:300000" 에 시작달을 붙인다: 전에도 기본이던 형태는 그 달 그대로, 새 형태는 이번 달 */
	static String mergeTypeDef(String old, String sent) {
		Map<String, String[]> was = BonusCalc.typeDef(old);
		List<String> out = new ArrayList<>();
		String now = YearMonth.now().toString();
		for (String one : str(sent).split(",")) {
			String[] p = one.trim().split(":", -1);
			if (p.length < 1 || !p[0].matches("[A-Z_]{1,20}")) continue;
			String amt = p.length > 1 ? p[1].replace(",", "").trim() : "";
			require(amt.matches("\\d{0,9}"), "계약 형태별 금액은 숫자로 적어 주세요.");
			out.add(p[0] + ":" + amt + ":" + (was.containsKey(p[0]) ? was.get(p[0])[1] : now));
		}
		return String.join(",", out);
	}

	/** 직원관리용: 조건, 켠 것, 단계별 지급 예정(마우스 올림 설명), 추천인 고를 직원 */
	public Map<String, Object> staffData() {
		Map<String, Object> out = list();
		out.put("plans", payroll.bonusPlans());
		out.put("staff", mapper.selectStaffOptions());
		return out;
	}

	public void save(Map<String, Object> p, String loginId) {
		String nm = str(p.get("BONUS_NM")).trim();
		require(!nm.isEmpty() && nm.length() <= 50, "상여 항목 이름은 1~50자로 입력해 주세요.");
		require(BonusCalc.BASES.contains(str(p.get("BASE_CD"))), "기준일을 골라 주세요.");
		require("SELF".equals(p.get("TARGET_CD")) || "REFERRER".equals(p.get("TARGET_CD")), "받는 사람을 골라 주세요.");
		boolean referral = "REFERRER".equals(p.get("TARGET_CD"));
		List<Map<String, Object>> steps = BonusCalc.steps(str(p.get("STEPS")));
		require(steps.size() <= 12, "지급 단계는 12개까지입니다.");
		require(referral || !steps.isEmpty(), "지급 단계를 하나 이상 넣어 주세요.");
		// 종류별 설정(12/3): 일회성 · 반복(주기·횟수) · 지급 시점 · 분류(직원 팝업 탭) · 계약 형태별 기본 적용
		// 12/24: 인재추천도 반복(「근속 유지 시 매월」 틀)
		String kind = "REPEAT".equals(p.get("KIND_CD")) ? "REPEAT" : "ONCE", grp = str(p.get("GROUP_NM")).trim();
		require(grp.length() <= 30, "분류 이름은 30자까지입니다.");
		Integer cycle = intOrNull(p.get("CYCLE_M"), 1, 120, "반복 주기는 1~120개월로 적어 주세요."), cnt = intOrNull(p.get("REPEAT_CNT"), 1, 200, "반복 횟수는 1~200회로 적어 주세요.");
		require(!"REPEAT".equals(kind) || cycle == null || steps.size() == 1, "주기로 반복하면 첫 회차 한 줄만 넣어 주세요.");
		p.put("KIND_CD", kind);
		p.put("GROUP_NM", grp.isEmpty() ? null : grp);
		p.put("CYCLE_M", "REPEAT".equals(kind) ? cycle : null);
		p.put("REPEAT_CNT", "REPEAT".equals(kind) && cycle != null ? cnt : null);
		p.put("PAY_WHEN", "SAME".equals(p.get("PAY_WHEN")) || "NEXT2".equals(p.get("PAY_WHEN")) ? p.get("PAY_WHEN") : "NEXT");
		Map<String, Object> old = str(p.get("BONUS_SQ")).isEmpty() ? null : mapper.selectBonusList().stream().filter(b -> str(b.get("BONUS_SQ")).equals(str(p.get("BONUS_SQ")))).findFirst().orElse(null);
		String def = referral ? "" : mergeTypeDef(old == null ? "" : str(old.get("TYPE_DEF")), str(p.get("TYPE_DEF")));
		require(def.length() <= 500, "계약 형태별 기본이 너무 깁니다.");
		p.put("TYPE_DEF", def.isEmpty() ? null : def);
		p.put("BONUS_NM", nm);
		p.put("STEPS", steps.stream().map(s -> s.get("MONTHS") + ":" + s.get("COND") + ":" + s.get("AMT")).collect(Collectors.joining(",")));
		p.put("PER_AMT_YN", "Y".equals(p.get("PER_AMT_YN")) ? "Y" : "N");
		p.put("USE_YN", "N".equals(p.get("USE_YN")) ? "N" : "Y");
		p.put("UPDT_EMPLY_ID", loginId);
		if (str(p.get("BONUS_SQ")).isEmpty()) {
			mapper.insertBonus(p);
		} else {
			require(mapper.updateBonus(p) == 1, "상여 항목을 찾지 못했습니다.");
		}
	}

	public void setUse(Object bonusSq, boolean on, String loginId) {
		Map<String, Object> q = new HashMap<>();
		q.put("BONUS_SQ", bonusSq);
		q.put("USE_YN", on ? "Y" : "N");
		q.put("UPDT_EMPLY_ID", loginId);
		require(mapper.updateBonusUse(q) == 1, "상여 항목을 찾지 못했습니다.");
	}

	public void delete(Object bonusSq) {
		Map<String, Object> q = new HashMap<>();
		q.put("BONUS_SQ", bonusSq);
		require(mapper.deleteBonus(q) == 1, "켠 직원이 있어 지울 수 없습니다. 사용을 끄면 다음 계산부터 빠집니다.");
	}

	/** 이 항목을 못 지우게 막는 줄: 켠 직원 + 「이 사람만 끔」 기록(OFF_YN=Y) */
	public List<Map<String, Object>> holders(int bonusSq) {
		return mapper.selectBonusApplies().stream().filter(a -> str(a.get("BONUS_SQ")).equals(String.valueOf(bonusSq))).collect(Collectors.toList());
	}

	/** 직원 한 명에게 상여를 켜거나 끈다. 켜고 끈 것은 이번 달 수정이력에 남는다 */
	public void apply(Map<String, Object> p, String loginId) {
		Map<String, Object> item = mapper.selectBonusList().stream().filter(b -> str(b.get("BONUS_SQ")).equals(str(p.get("BONUS_SQ")))).findFirst().orElse(null);
		require(item != null, "상여 항목을 찾지 못했습니다.");
		require(!str(p.get("STAFF_SQ")).isEmpty(), "직원을 골라 주세요.");
		Map<String, Object> q = new HashMap<>();
		q.put("BONUS_SQ", item.get("BONUS_SQ"));
		q.put("STAFF_SQ", p.get("STAFF_SQ"));
		q.put("EMPLY_ID", loginId);
		String nm = str(item.get("BONUS_NM")), reason;
		// 계약 형태 기본으로 켜지는 사람인지(그 사람은 끄면 「끔」 줄을 남겨야 기본이 다시 켜지지 않는다)
		boolean byDefault = !BonusCalc.effective(java.util.Collections.singletonList(item), new ArrayList<>(), mapper.selectDeployList().stream()
				.filter(d -> str(d.get("STAFF_SQ")).equals(str(p.get("STAFF_SQ")))).collect(Collectors.toList()), java.time.LocalDate.now()).isEmpty();
		String amt = str(p.get("AMT")).replace(",", "").trim();
		if ("N".equals(p.get("ON"))) {
			if (byDefault) {
				q.put("OFF_YN", "Y");
				mapper.saveBonusApply(q);
			} else {
				mapper.deleteBonusApply(q);
			}
			reason = nm + " 끔";
		} else if (byDefault && amt.isEmpty() && "Y".equals(p.get("RESET"))) {
			mapper.deleteBonusApply(q); // 「기본으로」: 개별 줄을 지워 계약 형태 기본을 따르게
			reason = nm + " 계약 형태 기본으로";
		} else {
			String ref = str(p.get("REFERRER_SQ")).trim();
			boolean per = "Y".equals(item.get("PER_AMT_YN")) || byDefault, referral = "REFERRER".equals(item.get("TARGET_CD"));
			q.put("OFF_YN", "N");
			q.put("AMT", per && !amt.isEmpty() ? BoDeployService.money(amt) : null);
			require(q.get("AMT") == null || (Long) q.get("AMT") >= 0, "금액은 0 이상이어야 합니다.");
			q.put("REFERRER_SQ", referral && !ref.isEmpty() ? ref : null);
			require(!ref.equals(str(p.get("STAFF_SQ"))), "자기 자신을 추천인으로 고를 수 없습니다.");
			mapper.saveBonusApply(q);
			reason = nm + " 켬" + (q.get("AMT") != null ? " · 금액 " + String.format("%,d", (Long) q.get("AMT")) : "") + (referral ? (ref.isEmpty() ? " · 추천인 미지정" : " · 추천인 " + staffName(ref)) : "");
		}
		payroll.change(YearMonth.now().toString(), p.get("STAFF_SQ"), "BONUS", null, null, reason, loginId);
	}

	// ── 인재추천: 추천인(나를 추천한 사람) · 추천인재(내가 추천한 사람) ──

	/** 인재추천 지급 방식 틀(받는 사람 = 추천인) 전부. GROUP_NM = 틀 이름(기본 · 직접 지정 …) */
	private List<Map<String, Object>> referralItems() {
		return mapper.selectBonusList().stream().filter(b -> "REFERRER".equals(b.get("TARGET_CD"))).collect(Collectors.toList());
	}

	/** 새 추천 연결에 쓰는 틀: 사용 중인 첫 틀. 없으면 null */
	private Map<String, Object> referralItem() {
		return referralItems().stream().filter(b -> "Y".equals(b.get("USE_YN"))).findFirst().orElse(null);
	}

	/** 그 추천인재 연결이 쓰는 틀(연결이 없으면 새 연결용 틀) */
	private Map<String, Object> referralItemOf(Object staffSq) {
		Set<String> sqs = referralItems().stream().map(b -> str(b.get("BONUS_SQ"))).collect(Collectors.toSet());
		String sq = mapper.selectBonusApplies().stream().filter(a -> sqs.contains(str(a.get("BONUS_SQ"))) && str(a.get("STAFF_SQ")).equals(str(staffSq))).map(a -> str(a.get("BONUS_SQ"))).findFirst().orElse(null);
		return sq == null ? referralItem() : referralItems().stream().filter(b -> str(b.get("BONUS_SQ")).equals(sq)).findFirst().orElse(null);
	}

	/** 추천 연결의 지급 방식 틀 바꾸기: 켠 줄·회차 조정·지급중지를 함께 옮긴다(이미 나간 급여는 그대로) */
	public void setReferralRule(Object staffSq, Object toSq, String loginId) {
		Map<String, Object> from = referralItemOf(staffSq), to = referralItems().stream().filter(b -> str(b.get("BONUS_SQ")).equals(str(toSq))).findFirst().orElse(null);
		require(to != null && "Y".equals(to.get("USE_YN")), "지급 방식을 찾지 못했습니다.");
		require(from != null && mapper.selectBonusApplies().stream().anyMatch(a -> str(a.get("BONUS_SQ")).equals(str(from.get("BONUS_SQ"))) && str(a.get("STAFF_SQ")).equals(str(staffSq))), "추천인을 먼저 정해 주세요.");
		if (str(from.get("BONUS_SQ")).equals(str(to.get("BONUS_SQ")))) return;
		Map<String, Object> q = new HashMap<>();
		q.put("BONUS_SQ", from.get("BONUS_SQ"));
		q.put("STAFF_SQ", staffSq);
		q.put("TO_SQ", to.get("BONUS_SQ"));
		mapper.moveBonusApply(q);
		mapper.moveBonusAdj(q);
		mapper.moveBonusStop(q);
		Object ref = mapper.selectBonusApplies().stream().filter(a -> str(a.get("BONUS_SQ")).equals(str(to.get("BONUS_SQ"))) && str(a.get("STAFF_SQ")).equals(str(staffSq))).map(a -> a.get("REFERRER_SQ")).findFirst().orElse(staffSq);
		payroll.change(YearMonth.now().toString(), ref == null ? staffSq : ref, "BONUS", null, null, "인재추천 " + staffName(str(staffSq)) + " 지급 방식 " + from.get("GROUP_NM") + " → " + to.get("GROUP_NM"), loginId);
	}

	/** 12/24: 「1회성」·「매월」 틀(사람마다 금액)은 추천 연결마다 금액을 적는다 = 그 연결의 STAFF_R.AMT */
	public void setReferralAmt(Object staffSq, String amt, String loginId) {
		Map<String, Object> item = referralItemOf(staffSq);
		require(item != null && "Y".equals(item.get("PER_AMT_YN")), "이 지급 방식은 금액이 정해져 있어요.");
		Map<String, Object> a = mapper.selectBonusApplies().stream().filter(x -> str(x.get("BONUS_SQ")).equals(str(item.get("BONUS_SQ"))) && str(x.get("STAFF_SQ")).equals(str(staffSq))).findFirst().orElse(null);
		require(a != null, "추천인을 먼저 정해 주세요.");
		String v = str(amt).replaceAll("[^0-9]", "");
		require(!v.isEmpty() && v.length() <= 10, "금액을 숫자로 적어 주세요.");
		Map<String, Object> q = new HashMap<>(a);
		q.put("AMT", Long.parseLong(v));
		q.put("EMPLY_ID", loginId);
		mapper.saveBonusApply(q);
		payroll.change(YearMonth.now().toString(), a.get("REFERRER_SQ") == null ? staffSq : a.get("REFERRER_SQ"), "BONUS", null, null, "인재추천 " + staffName(str(staffSq)) + " 금액 " + v + "원", loginId);
	}

	/**
	 * 투입현황·급여관리·직원관리의 추천인·추천인재 칸.
	 * links: 추천 연결마다 { STAFF_SQ 추천인재, REFERRER_SQ 추천인, 이름·퇴사, steps: 회차 [{MONTHS, STEP, AMT, ACHIEVE_DT, YM, STATUS, WHY, STOP_*}] }
	 * STATUS: PAID 지급완료 · NOREC 마감한 달인데 지급 기록 없음 · NOW 이번 달 · NEXT 다음 회차 · LATER 그 뒤 · STOP 중지 · MISS 못 채움(퇴직·투입 종료). OUT = 추천인 급여 줄이 없어 외부기타로 나감
	 */
	public Map<String, Object> referrals() {
		Map<String, Object> out = new HashMap<>();
		Map<String, Object> item = referralItem();
		List<Map<String, Object>> staff = mapper.selectReferralStaff();
		out.put("staff", staff);
		out.put("BONUS_SQ", item == null ? null : item.get("BONUS_SQ"));
		// 지급 방식 틀(12/3): 연결마다 고른다
		Map<String, Map<String, Object>> rules = new LinkedHashMap<>();
		referralItems().forEach(b -> rules.put(str(b.get("BONUS_SQ")), b));
		out.put("rules", new ArrayList<>(rules.values()));
		List<Map<String, Object>> links = new ArrayList<>();
		out.put("links", links);
		if (rules.isEmpty()) {
			return out;
		}
		Map<String, Map<String, Object>> byStaff = new HashMap<>();
		staff.forEach(s -> byStaff.put(str(s.get("STAFF_SQ")), s));
		Map<String, List<Map<String, Object>>> plans = new HashMap<>();
		payroll.bonusPlans().stream().filter(p -> rules.containsKey(str(p.get("BONUS_SQ"))))
				.forEach(p -> plans.computeIfAbsent(p.get("BONUS_SQ") + ":" + p.get("PERSON_SQ"), k -> new ArrayList<>()).add(p));
		String now = YearMonth.now().toString(), first = Objects.toString(mapper.selectFirstPayYm(), now);
		Map<String, Boolean> closed = new HashMap<>();
		Map<String, String> ways = taxInfo.refWays();
		List<Map<String, Object>> paid = mapper.selectReferralPaid();
		Set<String> acked = new HashSet<>();
		paid.stream().filter(e -> "ACK".equals(e.get("KIND"))).forEach(e -> acked.add(e.get("STAFF_SQ") + ":" + e.get("START_YM")));
		Map<String, List<Map<String, Object>>> old = new LinkedHashMap<>();
		for (Map<String, Object> a : mapper.selectBonusApplies()) {
			Map<String, Object> rule = rules.get(str(a.get("BONUS_SQ")));
			if (rule == null) {
				continue;
			}
			Map<String, Object> l = new HashMap<>();
			l.put("BONUS_SQ", a.get("BONUS_SQ"));
			l.put("RULE_NM", rule.get("GROUP_NM") == null ? rule.get("BONUS_NM") : rule.get("GROUP_NM"));
			Map<String, Object> person = byStaff.get(str(a.get("STAFF_SQ"))), ref = byStaff.get(str(a.get("REFERRER_SQ")));
			l.put("STAFF_SQ", a.get("STAFF_SQ"));
			l.put("STAFF_NM", a.get("STAFF_NM"));
			l.put("STAFF_LEFT", person != null && "LEFT".equals(person.get("STATUS_CD")));
			l.put("REFERRER_SQ", a.get("REFERRER_SQ"));
			l.put("LINK_AMT", a.get("AMT")); // 「1회성」·「매월」 틀은 연결마다 금액
			l.put("REFERRER_NM", ref == null ? null : ref.get("STAFF_NM"));
			l.put("REFERRER_LEFT", ref != null && "LEFT".equals(ref.get("STATUS_CD")));
			l.put("REFERRER_WAY", ways.getOrDefault(str(a.get("REFERRER_SQ")), "CORP")); // 퇴사한 추천인에게 주는 지급 방식(12/2)
			l.put("SET_BY", a.get("EMPLY_NM") == null ? a.get("EMPLY_ID") : a.get("EMPLY_NM"));
			l.put("SET_DT", a.get("REG_DT"));
			List<Map<String, Object>> steps = new ArrayList<>();
			boolean next = false;
			for (Map<String, Object> p : plans.getOrDefault(a.get("BONUS_SQ") + ":" + a.get("STAFF_SQ"), new ArrayList<>())) {
				Map<String, Object> s = new HashMap<>(p);
				String ym = str(p.get("YM"));
				String st;
				if (Boolean.TRUE.equals(p.get("STOP"))) {
					st = "STOP";
				} else if (!Boolean.TRUE.equals(p.get("OK")) && !Boolean.TRUE.equals(p.get("MET"))) { // MET = 조건은 채웠고 결정 대기(급여에서 빠져 있음)
					st = "MISS";
				} else if (ym.compareTo(first) < 0 || closed.computeIfAbsent(ym, payroll::closed)) {
					// 마감만으로는 지급완료가 아니다(12/2): 추천비를 계산해 넣기 시작한 달부터는 그 달 상여를 ✕ 하지 않았으면 지급, 그 앞(엑셀 이관)은 아래에서 실제 기록과 맞춘다
					String rk = a.get("REFERRER_SQ") + ":" + ym;
					st = ym.compareTo(AUTO_FROM) >= 0 && !acked.contains(rk) ? "PAID" : "NOREC";
					if (Boolean.TRUE.equals(p.get("WAIT"))) {
						st = "NOREC"; // 결정 없이 마감 — 급여에 안 들어갔다(12/3)
					} else if ("NOREC".equals(st) && str(p.get("ADJ_REASON")).startsWith(PAID_NOTE)) {
						// shortcut: 상여 밖(업체 지급 P4H 몫 등)으로 준 회차는 조정 사유 머리말로 지급완료를 표시한다(엑셀 이관 달 정리용, DB 로만 넣음), 화면에서 넣을 일이 생기면 조정 표에 칸을 둔다
						st = "PAID";
						s.put("PAID_NOTE", p.get("ADJ_REASON"));
					} else if ("NOREC".equals(st)) {
						s.put("PERSON_NM", a.get("STAFF_NM"));
						old.computeIfAbsent(rk, k -> new ArrayList<>()).add(s);
					}
				} else if (ym.compareTo(now) <= 0) {
					st = "NOW";
				} else if (!next) {
					st = "NEXT";
					next = true;
				} else {
					st = "LATER";
				}
				s.put("STATUS", st);
				s.put("OUT", Boolean.TRUE.equals(l.get("REFERRER_LEFT")));
				steps.add(s);
			}
			l.put("BASE_DT", steps.isEmpty() ? null : steps.get(0).get("BASE_DT"));
			l.put("steps", steps);
			links.add(l);
		}
		// 엑셀 이관 달: 추천인의 그 달 기록 금액 안에서 회차를 지급완료로(메모에 추천인재 이름이 있는 회차부터). 남는 회차는 NOREC(지급 기록 없음)
		old.forEach((rk, list) -> {
			String sq = rk.substring(0, rk.indexOf(':')), ym = rk.substring(rk.indexOf(':') + 1);
			long sum = 0;
			StringBuilder memo = new StringBuilder();
			for (Map<String, Object> e : paid) {
				if (!"ACK".equals(e.get("KIND")) && str(e.get("STAFF_SQ")).equals(sq) && ym.compareTo(str(e.get("START_YM"))) >= 0 && ym.compareTo(str(e.get("END_YM"))) <= 0) {
					sum += BoPayrollService.n(e.get("AMT"));
					memo.append(e.get("MEMO")).append(' ');
				}
			}
			// Comparator.comparing(인터페이스 static) 은 Spring 3.2 의 ASM 이 못 읽어 기동 실패 → 람다로
			list.sort((x, y) -> Boolean.compare(memo.indexOf(str(x.get("PERSON_NM"))) < 0, memo.indexOf(str(y.get("PERSON_NM"))) < 0));
			for (Map<String, Object> s : list) {
				long amt = BoPayrollService.n(s.get("AMT"));
				if (amt <= sum) {
					sum -= amt;
					s.put("STATUS", "PAID");
				}
			}
		});
		return out;
	}

	// ── 결정할 것(12/2 사용자: 담당자는 의사결정만) ──

	/**
	 * 지급 달이 된 상여·인재추천 회차 중 담당자가 아직 정하지 않은 것. 돈 계산은 그대로(급여에 이미 들어가 있음)이고 여기서는 확인·빼기·미루기만 받는다.
	 * - 상여: 마감 안 한 달 중 이번 달까지 온 회차(조건 못 채운 것도 「만근 미달」 사실과 함께)
	 * - 인재추천: 위와 같고, 지난 마감 달인데 지급 기록이 없는 회차(NOREC)도 다시 올린다
	 * 지급중지·지급 확인(조정 사유가 PAID_NOTE 로 시작)·그 달 상여 ✕ 한 것은 뺀다. FACTS = 판단에 필요한 사실 [{t, bad}]
	 */
	@SuppressWarnings("unchecked")
	public List<Map<String, Object>> due() {
		String now = YearMonth.now().toString();
		List<Map<String, Object>> out = new ArrayList<>();
		Map<String, Map<String, Object>> byStaff = new HashMap<>();
		mapper.selectReferralStaff().forEach(s -> byStaff.put(str(s.get("STAFF_SQ")), s));
		Map<String, String> names = new HashMap<>();
		mapper.selectBonusList().forEach(b -> names.put(str(b.get("BONUS_SQ")), str(b.get("BONUS_NM"))));
		Set<String> acked = new HashSet<>();
		mapper.selectReferralPaid().stream().filter(e -> "ACK".equals(e.get("KIND"))).forEach(e -> acked.add(e.get("STAFF_SQ") + ":" + e.get("START_YM")));
		Map<String, Boolean> closed = new HashMap<>();
		Set<String> refSqs = referralItems().stream().map(b -> str(b.get("BONUS_SQ"))).collect(Collectors.toSet());
		// 인재추천은 referrals() 의 상태(NOREC 판정 포함)를 그대로 쓴다
		if (!refSqs.isEmpty()) {
			for (Map<String, Object> l : (List<Map<String, Object>>) referrals().get("links")) {
				for (Map<String, Object> s : (List<Map<String, Object>>) l.get("steps")) {
					String st = str(s.get("STATUS")), ym = str(s.get("YM"));
					boolean late = "NOREC".equals(st), open = "NOW".equals(st) || ("MISS".equals(st) && !ym.isEmpty() && ym.compareTo(now) <= 0 && !closed.computeIfAbsent(ym, payroll::closed));
					if (!(late || open) || decided(s) || acked.contains(l.get("REFERRER_SQ") + ":" + ym)) continue;
					Map<String, Object> d = row(s, str(l.get("BONUS_SQ")), names, byStaff, l.get("REFERRER_SQ"));
					List<Map<String, Object>> f = (List<Map<String, Object>>) d.get("FACTS");
					if (late) fact(f, refYm(ym) + " 예정이었는데 지급 기록이 없어요", true);
					d.put("LATE", late);
					out.add(d);
				}
			}
		}
		for (Map<String, Object> p : payroll.bonusPlans()) {
			String ym = str(p.get("YM"));
			if (refSqs.contains(str(p.get("BONUS_SQ"))) || ym.isEmpty() || ym.compareTo(now) > 0 || Boolean.TRUE.equals(p.get("STOP")) || decided(p)) continue;
			// 12/8 사용자: 결정제 앞 달(DECIDE_FROM 전)은 조건을 채우면 이미 급여 상여에 들어가 있다 — 지급누락이 아니니 묻지 않는다
			if (ym.compareTo(BoPayrollService.DECIDE_FROM) < 0 && Boolean.TRUE.equals(p.get("OK"))) continue;
			// 마감한 달은 결정 없이 마감된 것(WAIT)만 다시 올린다
			if ((closed.computeIfAbsent(ym, payroll::closed) && !Boolean.TRUE.equals(p.get("WAIT"))) || acked.contains(p.get("RECIPIENT_SQ") + ":" + ym)) continue;
			Map<String, Object> d = row(p, str(p.get("BONUS_SQ")), names, byStaff, p.get("RECIPIENT_SQ"));
			d.put("LATE", ym.compareTo(now) < 0);
			out.add(d);
		}
		out.sort((x, y) -> {
			int c = Boolean.compare(!Boolean.TRUE.equals(x.get("LATE")), !Boolean.TRUE.equals(y.get("LATE")));
			return c != 0 ? c : (str(x.get("RECIPIENT_NM")) + str(x.get("YM"))).compareTo(str(y.get("RECIPIENT_NM")) + str(y.get("YM")));
		});
		return out;
	}

	private static String shortDt(LocalDate d) {
		return (d.getYear() % 100) + "." + d.getMonthValue() + "." + d.getDayOfMonth();
	}

	private static boolean decided(Map<String, Object> s) {
		return str(s.get("ADJ_REASON")).startsWith(PAID_NOTE);
	}

	private static String refYm(String ym) {
		return ym.length() < 7 ? ym : ym.substring(2, 4) + "년 " + Integer.parseInt(ym.substring(5, 7)) + "월";
	}

	private static void fact(List<Map<String, Object>> f, String t, boolean bad) {
		Map<String, Object> m = new HashMap<>();
		m.put("t", t);
		m.put("bad", bad);
		f.add(m);
	}

	/** 결정 줄 하나: 누가(받는 사람)·무엇(항목 회차)·얼마·언제 + 사실 */
	private Map<String, Object> row(Map<String, Object> s, String bonusSq, Map<String, String> names, Map<String, Map<String, Object>> byStaff, Object recipient) {
		Map<String, Object> d = new HashMap<>();
		Map<String, Object> who = byStaff.getOrDefault(str(recipient), new HashMap<>()), person = byStaff.getOrDefault(str(s.get("PERSON_SQ")), new HashMap<>());
		boolean referral = Boolean.TRUE.equals(s.get("REFERRAL"));
		d.put("BONUS_SQ", bonusSq);
		d.put("BONUS_NM", names.get(bonusSq));
		d.put("STEP", s.get("STEP"));
		d.put("MONTHS", s.get("MONTHS"));
		d.put("PERSON_SQ", s.get("PERSON_SQ"));
		d.put("PERSON_NM", person.get("STAFF_NM"));
		d.put("RECIPIENT_SQ", recipient);
		d.put("RECIPIENT_NM", who.get("STAFF_NM"));
		d.put("AMT", s.get("AMT"));
		d.put("YM", s.get("YM"));
		d.put("REFERRAL", referral);
		List<Map<String, Object>> f = new ArrayList<>();
		boolean left = "LEFT".equals(who.get("STATUS_CD"));
		d.put("LEFT", left);
		if (referral) fact(f, left ? "추천인 퇴직" + (who.get("LEAVE_DT") == null ? "" : "(" + str(who.get("LEAVE_DT")).substring(0, Math.min(10, str(who.get("LEAVE_DT")).length())) + ")") : "추천인 재직 중", left);
		else if (left) fact(f, "퇴직" + (who.get("LEAVE_DT") == null ? "" : "(" + str(who.get("LEAVE_DT")).substring(0, Math.min(10, str(who.get("LEAVE_DT")).length())) + ")"), true);
		// 12/8 사용자: 지급 조건을 한눈에 — 「26.4.1 ~ 26.9.30 · 6개월 만근」
		LocalDate b0 = PayCalc.date(s.get("BASE_DT")), a0 = PayCalc.date(s.get("ACHIEVE_DT"));
		String cond = str(s.get("COND"));
		int mo = BoPayrollService.n(s.get("MONTHS")) > 0 ? (int) BoPayrollService.n(s.get("MONTHS")) : 0;
		boolean goal = b0 != null && a0 != null && !"ADD".equals(cond);
		if (goal) {
			d.put("GOAL_OK", Boolean.TRUE.equals(s.get("OK")) || Boolean.TRUE.equals(s.get("MET")));
			d.put("GOAL_TXT", mo == 0 ? (referral ? "추천인재 투입" : "계약 시작") : mo + "개월 " + ("FULL".equals(cond) ? "만근" : "CUM".equals(cond) ? "누적 근무" : "TENURE".equals(cond) ? "근속" : "경과"));
			d.put("GOAL_SPAN", "CUM".equals(cond) && !str(s.get("WORK_SPAN")).isEmpty() ? s.get("WORK_SPAN") : mo == 0 ? shortDt(b0) : shortDt(b0) + " ~ " + shortDt(a0.minusDays(1)));
		}
		if (goal && (Boolean.TRUE.equals(s.get("OK")) || Boolean.TRUE.equals(s.get("MET")))) {
			// 조건 칸(GOAL_*)으로 보이므로 「채움」 사실은 따로 안 적는다
		} else if (Boolean.TRUE.equals(s.get("OK")) || Boolean.TRUE.equals(s.get("MET"))) {
			Object target = s.get("TARGET");
			fact(f, target != null ? "근무 " + (str(s.get("WORK_SPAN")).isEmpty() ? target + "일" : s.get("WORK_SPAN")) + " — 채움" :str(s.get("ACHIEVE_DT")).isEmpty() ? "지급 달을 정한 회차" : str(s.get("ACHIEVE_DT")) + " 조건 채움", false);
		} else {
			fact(f, "못 채움: " + (s.get("WHY") == null ? "조건 미달" : s.get("WHY")) + " — 지급하면 그래도 나가요", true);
		}
		if (!referral && b0 != null) fact(f, "기준일 " + shortDt(b0) + " · " + s.get("BASE_WHY"), false);
		if (s.get("ADJ_REASON") != null) fact(f, "조정: " + s.get("ADJ_REASON"), false);
		d.put("FACTS", f);
		return d;
	}

	/**
	 * 결정 하나 저장. how = PAY 지급(확인) · NEXT 다음 달로 · STOP 지급 안 함(사유 필수).
	 * PAY 는 회차 조정에 「지급 확인」 사유와 지급 달(예정 달, 지났으면 이번 달)을 남긴다 — 조건을 못 채웠어도 그 달에 나간다.
	 * NEXT 는 지급 달을 한 달 뒤로 옮기고(다음 달 다시 올라옴), STOP 은 회차 지급중지. 받는 사람 급여 이력에 남긴다
	 */
	public void decide(Object bonusSq, Object personSq, String months, String how, String reason, String loginId) {
		String why = str(reason).trim(), now = YearMonth.now().toString();
		require(why.length() <= 150, "사유는 150자까지 적을 수 있습니다.");
		require("PAY".equals(how) || "NEXT".equals(how) || "STOP".equals(how), "결정이 올바르지 않습니다.");
		// 12/3 사용자: 정상 지급이 아니면(익월이관·미지급) 사유를 남긴다
		require("PAY".equals(how) || !why.isEmpty(), ("STOP".equals(how) ? "미지급" : "익월이관") + "은 사유를 적어 주세요.");
		Map<String, Object> p = payroll.bonusPlans().stream().filter(x -> str(x.get("BONUS_SQ")).equals(str(bonusSq)) && str(x.get("PERSON_SQ")).equals(str(personSq)) && str(x.get("MONTHS")).equals(str(months)))
				.findFirst().orElse(null);
		require(p != null, "회차를 찾지 못했습니다. 화면을 새로 고쳐 주세요.");
		Map<String, Object> q = new HashMap<>();
		q.put("BONUS_SQ", p.get("BONUS_SQ"));
		q.put("STAFF_SQ", p.get("PERSON_SQ"));
		q.put("MONTHS", p.get("MONTHS"));
		q.put("EMPLY_ID", loginId);
		String ym = str(p.get("YM")), label = str(p.get("LABEL")), what;
		if ("STOP".equals(how)) {
			q.put("REASON", why);
			mapper.insertBonusStop(q);
			what = "지급 안 함: " + why;
		} else {
			String base = ym.isEmpty() || ym.compareTo(now) < 0 ? now : ym;
			String target = "PAY".equals(how) && !payroll.closed(base) ? base : YearMonth.parse(base).plusMonths(1).toString();
			require(!payroll.closed(target), YearMonth.parse(target) + " 급여가 마감돼 있어요.");
			String old = str(p.get("ADJ_REASON"));
			String head = "PAY".equals(how) ? PAID_NOTE + " · " + (why.isEmpty() ? "담당자 결정" : why) : "다음 달로 미룸(" + refYm(target) + ")" + (why.isEmpty() ? "" : " · " + why);
			String full = old.isEmpty() || old.startsWith("다음 달로") ? head : head + " · " + old;
			q.put("AMT", Boolean.TRUE.equals(p.get("ADJ")) ? p.get("AMT") : null);
			q.put("YM", target);
			q.put("REASON", full.length() > 200 ? full.substring(0, 200) : full);
			mapper.saveBonusAdj(q);
			what = "PAY".equals(how) ? "지급 확인 · " + target + " 급여" : "다음 달로(" + target + ")";
		}
		payroll.change(now, p.get("RECIPIENT_SQ"), "BONUS", null, null, label + " " + what, loginId);
	}

	/**
	 * 매달 결정할 것을 휴대폰(텔레그램, 시스템 관리자)으로 알린다. 평일 서울 09:05(= UTC 00:05) 에 보고, 그 달에 처음 결정할 것이 생긴 날 한 번만(발송 기록이 막음).
	 * 같은 달 안에 새로 생긴 건은 화면 빨간 숫자로만 보인다
	 */
	@org.springframework.scheduling.annotation.Scheduled(cron = "0 5 0 * * MON-FRI")
	public void dueNotice() {
		try {
			List<Map<String, Object>> all = due();
			if (all.isEmpty()) return;
			// 12/10 사용자: 시크릿 직원 건은 시크릿 계정에게만(화면 bonusDueData 와 같은 거르기). 거른 뒤 0건이면 그 사람에겐 안 간다
			telegram.notice("BONUS_DUE", YearMonth.now().toString(), id -> {
			SecretFilter.View v = secret.view(id);
			List<Map<String, Object>> d = v.filter(v.filter(new ArrayList<>(all), "PERSON_SQ"), "RECIPIENT_SQ");
			if (d.isEmpty()) return null;
			StringBuilder t = new StringBuilder("💰 상여 · 인재추천 확인사항 " + d.size() + "건\n");
			d.stream().limit(10).forEach(x -> t.append("· ").append(x.get("RECIPIENT_NM")).append(" ").append(x.get("BONUS_NM")).append(" ").append(x.get("STEP"))
					.append(Boolean.TRUE.equals(x.get("REFERRAL")) ? "(" + x.get("PERSON_NM") + ")" : "").append(" ").append(String.format("%,d", BoPayrollService.n(x.get("AMT"))))
					.append(Boolean.TRUE.equals(x.get("LATE")) ? " · 지난 달 미결정" : "").append("\n"));
			if (d.size() > 10) t.append("외 ").append(d.size() - 10).append("건\n");
			t.append("투입현황 › 「상여」 탭에서 지급 · 다음 달로 · 지급 안 함 중 골라 주세요. 「지급」을 눌러야 급여에 들어가요.");
			return t.toString();
			}, "/admin/deploy/openDeployList.do?page=BONUS");
		} catch (RuntimeException e) {
			System.out.println("BONUS_DUE_NOTICE_ERROR " + e.getClass().getSimpleName());
		}
	}

	/** 추천인 정하기(빈 값이면 지우기 = 인재추천 끔, 이미 나간 급여는 그대로) */
	public void setReferrer(Object staffSq, String referrerSq, String loginId) {
		Map<String, Object> item = referralItemOf(staffSq);
		require(item != null, "상여관리에 사용 중인 「인재추천」 항목이 없습니다.");
		Map<String, Object> p = new HashMap<>();
		p.put("BONUS_SQ", item.get("BONUS_SQ"));
		p.put("STAFF_SQ", staffSq);
		String ref = str(referrerSq).trim();
		if (ref.isEmpty()) {
			p.put("ON", "N");
		} else {
			require(mapper.selectReferralStaff().stream().anyMatch(s -> str(s.get("STAFF_SQ")).equals(ref)), "추천인을 찾지 못했습니다.");
			p.put("REFERRER_SQ", ref);
		}
		apply(p, loginId);
	}

	/**
	 * 회차 지급중지(stop) / 다시 지급. months 가 ALL 이면 아직 안 나간 회차 모두. ym 이 있으면 그 달에 나갈 회차만(급여관리 「퇴사한 추천인」 줄 ✕).
	 * 중지는 사유 필수. 지급완료(마감)된 회차는 바꾸지 않는다.
	 */
	@SuppressWarnings("unchecked")
	public void stop(Object staffSq, String months, String ym, boolean stop, String reason, String loginId) {
		require(referralItem() != null, "상여관리에 사용 중인 「인재추천」 항목이 없습니다.");
		String why = str(reason).trim();
		require(!stop || !why.isEmpty(), "사유를 적어 주세요.");
		require(why.length() <= 200, "사유는 200자까지 적을 수 있습니다.");
		boolean byMonth = !str(ym).isEmpty();
		int done = 0;
		for (Map<String, Object> l : (List<Map<String, Object>>) referrals().get("links")) {
			// 달 지정(급여관리 줄 ✕)은 그 사람이 받는(추천인인) 연결 모두, 아니면 그 추천인재 연결 하나
			if (!str(byMonth ? l.get("REFERRER_SQ") : l.get("STAFF_SQ")).equals(str(staffSq))) {
				continue;
			}
			for (Map<String, Object> s : (List<Map<String, Object>>) l.get("steps")) {
				String st = str(s.get("STATUS"));
				boolean pick = byMonth ? ym.equals(s.get("YM")) : "ALL".equals(months) || str(s.get("MONTHS")).equals(str(months));
				if (!pick || (stop == "STOP".equals(st))) {
					continue; // 고른 회차가 아니거나 이미 그 상태
				}
				if ("PAID".equals(st)) {
					require("ALL".equals(months), "이미 지급된 회차는 바꿀 수 없습니다.");
					continue;
				}
				save(l, l, s, stop, why, loginId); // 연결의 BONUS_SQ = 그 연결이 쓰는 틀
				done++;
			}
		}
		require(done > 0, stop ? "중지할 회차가 없습니다." : "다시 지급할 회차가 없습니다.");
	}

	private void save(Map<String, Object> item, Map<String, Object> link, Map<String, Object> s, boolean stop, String why, String loginId) {
		{
			Map<String, Object> q = new HashMap<>();
			q.put("BONUS_SQ", item.get("BONUS_SQ"));
			q.put("STAFF_SQ", link.get("STAFF_SQ"));
			q.put("MONTHS", s.get("MONTHS"));
			q.put("REASON", why);
			q.put("EMPLY_ID", loginId);
			if (stop) {
				mapper.insertBonusStop(q);
			} else {
				mapper.deleteBonusStop(q);
			}
			// 받는 사람(추천인) 쪽 이력에 남긴다
			Object to = link.get("REFERRER_SQ") == null ? link.get("STAFF_SQ") : link.get("REFERRER_SQ");
			payroll.change(YearMonth.now().toString(), to, "BONUS", null, null,
					"인재추천 " + link.get("STAFF_NM") + " " + s.get("STEP") + (stop ? " 지급중지: " + why : " 다시 지급" + (why.isEmpty() ? "" : ": " + why)), loginId);
		}
	}

	/**
	 * 회차 조정: months 회차의 금액(amt)·지급 달(ym)을 바꾼다. months 가 NEW 면 추가 회차(금액·지급 달 필수). del 이면 조정을 지운다(추가 회차는 없어진다).
	 * 사유 필수. 지급완료(마감)된 회차와 마감된 달로는 바꾸지 않는다. 받는 사람 급여 이력에 남긴다
	 */
	@SuppressWarnings("unchecked")
	public void adjust(Object staffSq, String months, String amt, String ym, String reason, boolean del, String loginId) {
		require(referralItem() != null, "상여관리에 사용 중인 「인재추천」 항목이 없습니다.");
		String why = str(reason).trim(), a = str(amt).replace(",", "").trim(), m = str(ym).trim();
		require(!why.isEmpty(), "사유를 적어 주세요.");
		require(why.length() <= 200, "사유는 200자까지 적을 수 있습니다.");
		require(a.isEmpty() || a.matches("\\d{1,9}"), "금액은 숫자로 적어 주세요.");
		require(m.isEmpty() || m.matches("\\d{4}-(0[1-9]|1[0-2])"), "지급 달이 올바르지 않습니다.");
		Map<String, Object> link = ((List<Map<String, Object>>) referrals().get("links")).stream().filter(l -> str(l.get("STAFF_SQ")).equals(str(staffSq))).findFirst().orElse(null);
		require(link != null && link.get("REFERRER_SQ") != null, "추천인이 있는 연결만 조정할 수 있습니다.");
		List<Map<String, Object>> steps = (List<Map<String, Object>>) link.get("steps");
		int mo;
		if ("NEW".equals(months)) {
			require(!a.isEmpty() && !m.isEmpty(), "추가 회차는 금액과 지급 달을 모두 적어 주세요.");
			mo = 200;
			for (Map<String, Object> s : steps) mo = Math.max(mo, Integer.parseInt(str(s.get("MONTHS"))) + 1);
		} else {
			mo = Integer.parseInt(str(months));
			String key = String.valueOf(mo);
			Map<String, Object> s = steps.stream().filter(x -> str(x.get("MONTHS")).equals(key)).findFirst().orElse(null);
			require(s != null, "회차를 찾지 못했습니다.");
			// 마감된 달로 계산돼 「지급완료」로 보이지만 실제로 안 나간 회차(엑셀 일정·이관)는 열린 달로 옮길 수만 있다
			require(!"PAID".equals(s.get("STATUS")) || (!del && !m.isEmpty()), "지급완료 회차는 열린 지급 달로 옮기는 것만 할 수 있습니다.");
			require(del || !a.isEmpty() || !m.isEmpty(), "금액이나 지급 달을 적어 주세요.");
		}
		require(m.isEmpty() || !payroll.closed(m), "마감된 달로는 정할 수 없습니다.");
		Map<String, Object> q = new HashMap<>();
		q.put("BONUS_SQ", link.get("BONUS_SQ"));
		q.put("STAFF_SQ", link.get("STAFF_SQ"));
		q.put("MONTHS", mo);
		q.put("AMT", a.isEmpty() ? null : Long.parseLong(a));
		q.put("YM", m.isEmpty() ? null : m);
		q.put("REASON", why);
		q.put("EMPLY_ID", loginId);
		if (del) mapper.deleteBonusAdj(q);
		else mapper.saveBonusAdj(q);
		payroll.change(YearMonth.now().toString(), link.get("REFERRER_SQ"), "BONUS", null, null,
				"인재추천 " + link.get("STAFF_NM") + " 회차 " + (del ? "조정 지움" : "조정" + (a.isEmpty() ? "" : " " + a + "원") + (m.isEmpty() ? "" : " " + m + " 지급")) + ": " + why, loginId);
	}

	/**
	 * 회차 상태의 사유만 고친다(12/3): 미지급(지급중지)이면 중지 사유, 그 밖(익월이관·지급완료·지급누락)은 회차 조정 사유.
	 * 조정 사유의 머리말(「지급 확인」·「다음 달로 미룸(…)」)은 계산·판정에 쓰이므로 남기고 뒤만 바꾼다. 누락 사유는 「누락 사유 · …」로 둔다
	 */
	public void reason(Object bonusSq, Object personSq, String months, String reason, String loginId) {
		String why = str(reason).trim();
		require(!why.isEmpty() && why.length() <= 150, "사유를 150자까지 적어 주세요.");
		Map<String, Object> p = payroll.bonusPlans().stream().filter(x -> str(x.get("BONUS_SQ")).equals(str(bonusSq)) && str(x.get("PERSON_SQ")).equals(str(personSq)) && str(x.get("MONTHS")).equals(str(months)))
				.findFirst().orElse(null);
		require(p != null, "회차를 찾지 못했습니다. 화면을 새로 고쳐 주세요.");
		Map<String, Object> q = new HashMap<>();
		q.put("BONUS_SQ", p.get("BONUS_SQ"));
		q.put("STAFF_SQ", p.get("PERSON_SQ"));
		q.put("MONTHS", p.get("MONTHS"));
		q.put("EMPLY_ID", loginId);
		q.put("REASON", why);
		if (Boolean.TRUE.equals(p.get("STOP"))) {
			mapper.updateBonusStopReason(q);
		} else {
			Map<String, Object> j = mapper.selectBonusAdjs().stream().filter(x -> str(x.get("BONUS_SQ")).equals(str(p.get("BONUS_SQ"))) && str(x.get("STAFF_SQ")).equals(str(p.get("PERSON_SQ")))
					&& str(x.get("MONTHS")).equals(str(p.get("MONTHS")))).findFirst().orElse(null);
			String old = j == null ? "" : str(j.get("REASON")), head;
			if (old.startsWith(PAID_NOTE)) head = PAID_NOTE;
			else if (old.startsWith("다음 달로 미룸(")) head = old.substring(0, old.indexOf(')') + 1);
			else head = "누락 사유";
			String full = head + " · " + why;
			q.put("AMT", j == null ? null : j.get("AMT"));
			q.put("YM", j == null ? null : j.get("YM"));
			q.put("REASON", full.length() > 200 ? full.substring(0, 200) : full);
			mapper.saveBonusAdj(q);
		}
		payroll.change(YearMonth.now().toString(), p.get("RECIPIENT_SQ"), "BONUS", null, null, p.get("LABEL") + " 사유: " + why, loginId);
	}

	private static Integer intOrNull(Object v, int min, int max, String message) {
		String s = str(v).trim();
		if (s.isEmpty()) return null;
		require(s.matches("\\d{1,4}") && Integer.parseInt(s) >= min && Integer.parseInt(s) <= max, message);
		return Integer.parseInt(s);
	}

	private String staffName(String sq) {
		return mapper.selectReferralStaff().stream().filter(s -> str(s.get("STAFF_SQ")).equals(sq)).map(s -> str(s.get("STAFF_NM"))).findFirst().orElse("#" + sq);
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
