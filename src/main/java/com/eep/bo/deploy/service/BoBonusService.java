package com.eep.bo.deploy.service;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.eep.mapper.BoDeployMapper;

/** 상여관리(조건)와 직원관리의 상여 적용 토글. 금액 계산은 BonusCalc, 급여 반영은 BoPayrollService.sync */
@Service
public class BoBonusService {

	@Autowired
	private BoDeployMapper mapper;

	@Autowired
	private BoPayrollService payroll;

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
	 * STATUS: PAID 지급완료 · NOW 이번 달 · NEXT 다음 회차 · LATER 그 뒤 · STOP 중지 · MISS 못 채움(퇴직·투입 종료). OUT = 추천인 급여 줄이 없어 외부기타로 나감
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
					st = "PAID";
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
