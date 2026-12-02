package com.eep.bo.deploy.service;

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

	public Map<String, Object> list() {
		Map<String, Object> out = new HashMap<>();
		out.put("items", mapper.selectBonusList());
		out.put("applies", mapper.selectBonusApplies());
		return out;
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
		List<Map<String, Object>> steps = BonusCalc.steps(str(p.get("STEPS")));
		require(steps.size() <= 12, "지급 단계는 12개까지입니다.");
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
		if ("N".equals(p.get("ON"))) {
			mapper.deleteBonusApply(q);
			reason = nm + " 끔";
		} else {
			String amt = str(p.get("AMT")).replace(",", "").trim(), ref = str(p.get("REFERRER_SQ")).trim();
			boolean per = "Y".equals(item.get("PER_AMT_YN")), referral = "REFERRER".equals(item.get("TARGET_CD"));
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

	/** 사용 중인 인재추천 항목(받는 사람 = 추천인). 없으면 null */
	private Map<String, Object> referralItem() {
		return mapper.selectBonusList().stream().filter(b -> "REFERRER".equals(b.get("TARGET_CD")) && "Y".equals(b.get("USE_YN"))).findFirst().orElse(null);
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
		List<Map<String, Object>> links = new ArrayList<>();
		out.put("links", links);
		if (item == null) {
			return out;
		}
		Map<String, Map<String, Object>> byStaff = new HashMap<>();
		staff.forEach(s -> byStaff.put(str(s.get("STAFF_SQ")), s));
		Map<String, List<Map<String, Object>>> plans = new HashMap<>();
		payroll.bonusPlans().stream().filter(p -> str(p.get("BONUS_SQ")).equals(str(item.get("BONUS_SQ"))))
				.forEach(p -> plans.computeIfAbsent(str(p.get("PERSON_SQ")), k -> new ArrayList<>()).add(p));
		String now = YearMonth.now().toString(), first = Objects.toString(mapper.selectFirstPayYm(), now);
		Map<String, Boolean> closed = new HashMap<>();
		Map<String, String> ways = taxInfo.refWays();
		List<Map<String, Object>> paid = mapper.selectReferralPaid();
		Set<String> acked = new HashSet<>();
		paid.stream().filter(e -> "ACK".equals(e.get("KIND"))).forEach(e -> acked.add(e.get("STAFF_SQ") + ":" + e.get("START_YM")));
		Map<String, List<Map<String, Object>>> old = new LinkedHashMap<>();
		for (Map<String, Object> a : mapper.selectBonusApplies()) {
			if (!str(a.get("BONUS_SQ")).equals(str(item.get("BONUS_SQ")))) {
				continue;
			}
			Map<String, Object> l = new HashMap<>();
			Map<String, Object> person = byStaff.get(str(a.get("STAFF_SQ"))), ref = byStaff.get(str(a.get("REFERRER_SQ")));
			l.put("STAFF_SQ", a.get("STAFF_SQ"));
			l.put("STAFF_NM", a.get("STAFF_NM"));
			l.put("STAFF_LEFT", person != null && "LEFT".equals(person.get("STATUS_CD")));
			l.put("REFERRER_SQ", a.get("REFERRER_SQ"));
			l.put("REFERRER_NM", ref == null ? null : ref.get("STAFF_NM"));
			l.put("REFERRER_LEFT", ref != null && "LEFT".equals(ref.get("STATUS_CD")));
			l.put("REFERRER_WAY", ways.getOrDefault(str(a.get("REFERRER_SQ")), "CORP")); // 퇴사한 추천인에게 주는 지급 방식(12/2)
			l.put("SET_BY", a.get("EMPLY_NM") == null ? a.get("EMPLY_ID") : a.get("EMPLY_NM"));
			l.put("SET_DT", a.get("REG_DT"));
			List<Map<String, Object>> steps = new ArrayList<>();
			boolean next = false;
			for (Map<String, Object> p : plans.getOrDefault(str(a.get("STAFF_SQ")), new ArrayList<>())) {
				Map<String, Object> s = new HashMap<>(p);
				String ym = str(p.get("YM"));
				String st;
				if (Boolean.TRUE.equals(p.get("STOP"))) {
					st = "STOP";
				} else if (!Boolean.TRUE.equals(p.get("OK"))) {
					st = "MISS";
				} else if (ym.compareTo(first) < 0 || closed.computeIfAbsent(ym, payroll::closed)) {
					// 마감만으로는 지급완료가 아니다(12/2): 추천비를 계산해 넣기 시작한 달부터는 그 달 상여를 ✕ 하지 않았으면 지급, 그 앞(엑셀 이관)은 아래에서 실제 기록과 맞춘다
					String rk = a.get("REFERRER_SQ") + ":" + ym;
					st = ym.compareTo(AUTO_FROM) >= 0 && !acked.contains(rk) ? "PAID" : "NOREC";
					if ("NOREC".equals(st) && str(p.get("ADJ_REASON")).startsWith(PAID_NOTE)) {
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

	/** 추천인 정하기(빈 값이면 지우기 = 인재추천 끔, 이미 나간 급여는 그대로) */
	public void setReferrer(Object staffSq, String referrerSq, String loginId) {
		Map<String, Object> item = referralItem();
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
		Map<String, Object> item = referralItem();
		require(item != null, "상여관리에 사용 중인 「인재추천」 항목이 없습니다.");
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
				save(item, l, s, stop, why, loginId);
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
		Map<String, Object> item = referralItem();
		require(item != null, "상여관리에 사용 중인 「인재추천」 항목이 없습니다.");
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
		q.put("BONUS_SQ", item.get("BONUS_SQ"));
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
