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
		same(BonusCalc.yearStep(3, 3), "1년차 1회(3개월)", "연차수당 첫 회차");
		same(BonusCalc.yearStep(12, "3"), "1년차 4회(12개월)", "연차수당 1년 끝");
		same(BonusCalc.yearStep(15, 3), "2년차 1회(15개월)", "연차수당 해마다 다시");
		same(BonusCalc.yearStep(10, 5), "10개월", "12를 못 나누는 주기");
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
		// 12/8 엑셀 규칙: 채운 기간 마지막 날이 든 달 + 익월(취업축하)·익익월(연차수당)
		same(BonusCalc.payYm(LocalDate.parse("2026-10-01"), 3, "FULL", "NEXT"), "2026-10", "7/1 입사 취업축하 10월");
		same(BonusCalc.payYm(LocalDate.parse("2026-10-01"), 3, "FULL", "NEXT2"), "2026-11", "7/1 입사 연차수당 11월");
		same(BonusCalc.payYm(LocalDate.parse("2026-10-20"), 3, "FULL", "NEXT2"), "2026-12", "7/20 입사 연차수당 12월");
		same(BonusCalc.payYm(LocalDate.parse("2026-04-10"), 3, "FULL", "NEXT2"), "2026-06", "1/10~4/9 → 6월분");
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

		// 12/3 종류별: 반복(3개월마다·퇴사까지, 채운 달 지급) + 계약 형태 기본(BIZ 만, 26-11 부터) · 직접 지정 틀(단계 없음)
		List<Map<String, Object>> b2 = Arrays.asList(map("BONUS_SQ", 7, "BONUS_NM", "연차수당", "BASE_CD", "CONTRACT", "TARGET_CD", "SELF", "STEPS", "3:NONE:500000",
				"PER_AMT_YN", "N", "USE_YN", "Y", "KIND_CD", "REPEAT", "CYCLE_M", 3, "PAY_WHEN", "SAME", "TYPE_DEF", "BIZ:300000:2026-11,REGULAR::2026-11"),
				map("BONUS_SQ", 8, "BONUS_NM", "인재추천", "BASE_CD", "CONTRACT", "TARGET_CD", "REFERRER", "STEPS", "", "PER_AMT_YN", "N", "USE_YN", "Y"));
		List<Map<String, Object>> a2 = Arrays.asList(map("BONUS_SQ", 8, "STAFF_SQ", 1, "REFERRER_SQ", 9), map("BONUS_SQ", 7, "STAFF_SQ", 2, "OFF_YN", "Y"));
		List<Map<String, Object>> j2 = Arrays.asList(map("BONUS_SQ", 8, "STAFF_SQ", 1, "MONTHS", 3, "AMT", 100000L, "YM", "2026-12", "REASON", "1회"));
		Map<String, Map<String, Object>> r = new HashMap<>();
		for (Map<String, Object> x : BonusCalc.plans(b2, a2, deploys, new ArrayList<>(), j2, LocalDate.parse("2026-11-30"))) {
			r.put(x.get("BONUS_SQ") + ":" + x.get("PERSON_SQ") + ":" + x.get("MONTHS"), x);
		}
		// 1: 기본으로 켜짐(BIZ), 계약 26/1/2 → 3·6·9…개월, 26-11 전 회차는 안 만듦, 채운 달 지급, 형태 금액 300,000
		same(r.containsKey("7:1:6"), false, "기본으로 정하기 전 회차 없음(26-07)");
		same(r.containsKey("7:1:9"), false, "채운 달 지급 26-10 도 26-11 전이라 없음");
		same(r.get("7:1:12").get("YM"), "2027-01", "12개월 = 27/1/2 채운 달");
		same(r.get("7:1:12").get("AMT"), 300000, "계약 형태 금액");
		same(r.get("7:1:12").get("DEF"), true, "기본으로 켜짐");
		same(r.containsKey("7:2:3"), false, "이 사람만 끔(OFF_YN)");
		same(r.get("8:1:3").get("STEP"), "1회", "직접 지정 틀 회차 이름");
		same(BonusCalc.typeDef("BIZ:300000:2026-11,bad").size(), 1, "틀린 조각 버림");

		// 12/24 인재추천 틀: 1회성(투입 익월 한 번) · 근속 유지 시 매월(재직하는 달마다, 퇴사하면 끝), 금액은 연결마다(PER_AMT_YN)
		List<Map<String, Object>> b3 = Arrays.asList(
				map("BONUS_SQ", 9, "BONUS_NM", "인재추천", "BASE_CD", "CONTRACT", "TARGET_CD", "REFERRER", "STEPS", "0:NONE:0", "PER_AMT_YN", "Y", "USE_YN", "Y", "KIND_CD", "ONCE", "PAY_WHEN", "NEXT"),
				map("BONUS_SQ", 10, "BONUS_NM", "인재추천", "BASE_CD", "CONTRACT", "TARGET_CD", "REFERRER", "STEPS", "1:TENURE:0", "PER_AMT_YN", "Y", "USE_YN", "Y", "KIND_CD", "REPEAT", "CYCLE_M", 1, "PAY_WHEN", "NEXT"));
		List<Map<String, Object>> a3 = Arrays.asList(map("BONUS_SQ", 9, "STAFF_SQ", 1, "REFERRER_SQ", 9, "AMT", 300000L), map("BONUS_SQ", 10, "STAFF_SQ", 2, "REFERRER_SQ", 9, "AMT", 50000L));
		Map<String, Map<String, Object>> t = new HashMap<>();
		for (Map<String, Object> x : BonusCalc.plans(b3, a3, deploys, new ArrayList<>(), new ArrayList<>(), LocalDate.parse("2026-11-30"))) {
			t.put(x.get("BONUS_SQ") + ":" + x.get("PERSON_SQ") + ":" + x.get("MONTHS"), x);
		}
		same(t.get("9:1:0").get("YM"), "2026-02", "1회성 = 투입 익월");
		same(t.get("9:1:0").get("AMT"), 300000, "1회성 연결 금액");
		same(t.get("10:2:1").get("YM"), "2026-05", "매월 첫 달(3/2 투입 → 4/1 근무 → 5월 급여)");
		same(t.get("10:2:4").get("OK"), true, "퇴사 전 마지막 달");
		same(t.get("10:2:4").get("AMT"), 50000, "매월 연결 금액");
		same(t.get("10:2:1").get("STEP"), "1개월", "매월 회차 이름");
		same(t.containsKey("10:2:5"), false, "퇴사 뒤 매월 끝");

		// 12/24 연차수당 기준일: 정규직 계약 시작부터(업체·프리로 일한 기간은 빼고), 인사카드 계약 목록에만 있어도
		List<Map<String, Object>> b4 = Arrays.asList(map("BONUS_SQ", 7, "BONUS_NM", "연차수당", "BASE_CD", "JOIN_OR_CONTRACT", "TARGET_CD", "SELF", "STEPS", "3:FULL:500000", "PER_AMT_YN", "N", "USE_YN", "Y", "KIND_CD", "REPEAT", "CYCLE_M", 3, "PAY_WHEN", "NEXT2"));
		List<Map<String, Object>> a4 = Arrays.asList(map("BONUS_SQ", 7, "STAFF_SQ", 1), map("BONUS_SQ", 7, "STAFF_SQ", 2), map("BONUS_SQ", 7, "STAFF_SQ", 3), map("BONUS_SQ", 7, "STAFF_SQ", 4, "BASE_DT", "2026-08-01"));
		Map<String, Object> d1 = deploy(1, "2026-03-02", "2026-07-31", null), d2 = deploy(2, "2026-03-02", "2026-07-31", null), d2r = deploy(2, "2026-08-01", null, null), d3 = deploy(3, "2026-03-02", null, null), d4 = deploy(4, "2026-03-02", null, null);
		d1.put("REG_DT", "2026-08-10");
		d2.put("JOIN_DT", "2026-03-02");
		d2r.put("JOIN_DT", "2026-03-02");
		d2r.put("EMP_TYPE_CD", "REGULAR");
		Map<String, Map<String, Object>> u = new HashMap<>();
		for (Map<String, Object> x : BonusCalc.plans(b4, a4, Arrays.asList(d1, d2, d2r, d3, d4), new ArrayList<>(), new ArrayList<>(), LocalDate.parse("2026-11-30"))) {
			u.put(x.get("PERSON_SQ") + ":" + x.get("MONTHS"), x);
		}
		same(u.get("1:3").get("BASE_DT"), "2026-08-10", "계약 목록의 정규직 시작일");
		same(u.get("1:3").get("BASE_WHY"), "정규직 계약 시작", "기준일 근거");
		same(u.get("1:3").get("OK"), true, "투입 건이 없어도 정규직이면 근무");
		same(u.get("2:3").get("BASE_DT"), "2026-08-01", "계약 목록이 없으면 첫 정규직 투입일");
		same(u.get("3:3").get("BASE_WHY"), "첫 투입일", "정규직이 아니면 예전대로");
		same(u.get("4:3").get("BASE_WHY"), "이 사람만 정한 기준일", "직접 정한 기준일이 먼저");
		same(BoPayrollService.regularStart(Arrays.asList(new String[] { "2023-11-16", "2024-02-29", "N", "REGULAR" }, new String[] { "2024-03-18", "2024-07-31", "N", "EMP_INS" },
				new String[] { "2024-08-12", "2024-10-31", "N", "PROBATION" }, new String[] { "2024-11-01", null, "N", "REGULAR" })), "2024-08-12", "이어진 수습·정규는 한 계약, 끊기면 다시");
		same(BoPayrollService.regularStart(null), null, "계약 없음");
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
