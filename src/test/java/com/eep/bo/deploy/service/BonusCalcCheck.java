package com.eep.bo.deploy.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 인재추천 누적 근무·지급중지 확인(JUnit 이 없어 main). 이름·금액은 가짜 값이다.
 * 실행: java -cp "target/classes;target/test-classes" com.eep.bo.deploy.service.BonusCalcCheck
 */
public class BonusCalcCheck {

	public static void main(String[] args) {
		List<Map<String, Object>> bonuses = Arrays.asList(map("BONUS_SQ", 6, "BONUS_NM", "인재추천", "BASE_CD", "CONTRACT", "TARGET_CD", "REFERRER",
				"STEPS", "0:NONE:100000,3:CUM:200000,6:CUM:300000,12:CUM:400000", "PER_AMT_YN", "N", "USE_YN", "Y"));
		List<Map<String, Object>> applies = Arrays.asList(map("BONUS_SQ", 6, "STAFF_SQ", 1, "REFERRER_SQ", 9), map("BONUS_SQ", 6, "STAFF_SQ", 2, "REFERRER_SQ", 9));
		// 1: 26/1/2~4/30 투입, 8/1 복귀(끝 없음) · 2: 26/3/2~7/31 투입 후 퇴사
		List<Map<String, Object>> deploys = new ArrayList<>(Arrays.asList(
				deploy(1, "2026-01-02", "2026-04-30", null), deploy(1, "2026-08-01", null, null),
				deploy(2, "2026-03-02", "2026-07-31", "2026-07-31")));
		List<Map<String, Object>> stops = Arrays.asList(map("BONUS_SQ", 6, "STAFF_SQ", 1, "MONTHS", 12, "REASON", "테스트"));
		Map<String, Map<String, Object>> p = new HashMap<>();
		for (Map<String, Object> x : BonusCalc.plans(bonuses, applies, deploys, stops, LocalDate.parse("2026-11-30"))) {
			p.put(x.get("PERSON_SQ") + ":" + x.get("MONTHS"), x);
		}
		same(p.get("1:0").get("YM"), "2026-02", "1개월 = 투입 익월");
		same(p.get("1:0").get("STEP"), "1개월", "인재추천 계약 회차 이름");
		same(p.get("1:3").get("ACHIEVE_DT"), "2026-04-02", "쉬지 않은 3개월");
		// 1/2~4/30 = 119일, 6개월 = 181일 → 8/1 부터 62일째(10/1)까지 근무, 10/2 채움
		same(p.get("1:6").get("ACHIEVE_DT"), "2026-10-02", "쉰 기간 빼고 6개월");
		same(p.get("1:6").get("YM"), "2026-11", "채운 날 익월");
		same(p.get("1:12").get("OK"), false, "중지한 회차");
		same(p.get("1:12").get("WHY"), "중지: 테스트", "중지 사유");
		same(p.get("2:3").get("OK"), true, "퇴사 전 채운 3개월");
		same(p.get("2:6").get("WHY"), "퇴직", "퇴사로 못 채움");
		same(p.get("2:6").get("YM"), "", "못 채우면 지급월 없음");
		same(p.get("1:0").get("RECIPIENT_SQ"), 9, "받는 사람은 추천인");
		// 회차 조정: 2의 6개월(퇴직으로 못 채움)을 금액·달 지정, 추가 회차 하나
		List<Map<String, Object>> adjs = Arrays.asList(map("BONUS_SQ", 6, "STAFF_SQ", 2, "MONTHS", 6, "AMT", 50000L, "YM", "2027-03", "REASON", "메모"),
				map("BONUS_SQ", 6, "STAFF_SQ", 2, "MONTHS", 200, "AMT", 70000L, "YM", "2027-06", "REASON", "나머지"));
		Map<String, Map<String, Object>> q = new HashMap<>();
		for (Map<String, Object> x : BonusCalc.plans(bonuses, applies, deploys, stops, adjs, LocalDate.parse("2026-11-30"))) {
			q.put(x.get("PERSON_SQ") + ":" + x.get("MONTHS"), x);
		}
		same(q.get("2:6").get("AMT"), 50000, "조정 금액");
		same(q.get("2:6").get("YM"), "2027-03", "조정 지급 달");
		same(q.get("2:6").get("OK"), true, "지급 달을 정하면 지급");
		same(q.get("2:200").get("STEP"), "추가 1", "추가 회차 이름");
		same(BonusCalc.sumFor(Arrays.asList(q.get("2:200")), "2027-06"), 70000, "추가 회차 금액");
		same(q.get("1:12").get("OK"), false, "조정 없는 중지는 그대로");
		System.out.println("BonusCalcCheck OK");
	}

	private static Map<String, Object> deploy(int staff, String start, String end, String leave) {
		return map("STAFF_SQ", staff, "STAFF_NM", "가짜" + staff, "EMP_TYPE_CD", "BIZ", "START_DT", start, "END_DT", end, "LEAVE_DT", leave, "JOIN_DT", null);
	}

	private static Map<String, Object> map(Object... kv) {
		Map<String, Object> m = new HashMap<>();
		for (int i = 0; i < kv.length; i += 2) {
			m.put((String) kv[i], kv[i + 1]);
		}
		return m;
	}

	private static void same(Object got, Object want, String what) {
		if (!String.valueOf(want).equals(String.valueOf(got))) {
			throw new AssertionError(what + ": " + got + " (기대 " + want + ")");
		}
	}
}
