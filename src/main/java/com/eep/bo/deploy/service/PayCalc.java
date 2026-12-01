package com.eep.bo.deploy.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;

/** 월 급여 계산. '이에스티_투입현황' 엑셀의 수식을 그대로 옮겼다. DB 를 쓰지 않는다 */
public final class PayCalc {

	public static final String REGULAR = "REGULAR";
	public static final String PROBATION = "PROBATION";
	// 엑셀 시트 위쪽 고정값(R1, R2). 급여관리 계산기 버튼에서 고치고 TB_EEP_PAYROLL_PARAM_M 에서 읽는다(BoPayrollService.loadParams)
	static volatile long PROBATION_PAY = 2160000L;
	static volatile long MEAL = 200000L;
	static volatile long PRORATE_UNIT = 1000L;
	/** 고칠 수 있는 기준값과 허용 범위: [키, 이름, 최소, 최대] */
	static final Object[][] PARAMS = { { "PROBATION_PAY", "수습급여(월)", 0L, 20000000L }, { "MEAL", "식대(월)", 0L, 1000000L }, { "PRORATE_UNIT", "일할 버림 단위(원)", 1L, 10000L } };

	static void setParam(String k, long v) {
		if ("PROBATION_PAY".equals(k)) {
			PROBATION_PAY = v;
		} else if ("MEAL".equals(k)) {
			MEAL = v;
		} else if ("PRORATE_UNIT".equals(k)) {
			PRORATE_UNIT = v;
		}
	}

	static long param(String k) {
		return "PROBATION_PAY".equals(k) ? PROBATION_PAY : "MEAL".equals(k) ? MEAL : PRORATE_UNIT;
	}

	private PayCalc() {
	}

	/** 본인과 맺은 계약(급여로 본인에게 준다). 그 밖의 기타계약·외부(수수료·기타)는 업체에 주는 돈이다 */
	public static boolean isOwn(String type) {
		return isSalaried(type) || "SPECIAL".equals(type) || "BIZ".equals(type) || "EMP_INS".equals(type);
	}

	/** 업체에 주는 돈 가운데 수수료(외부수수료 MCS 등). 나머지 업체 몫은 '기타' */
	public static boolean isFee(String type) {
		return type != null && type.startsWith("EXTERNAL_MCS");
	}

	/** 정규·수습만 회사부담금이 사업수익에서 빠지고 고정급으로 계산한다 */
	public static boolean isSalaried(String type) {
		return REGULAR.equals(type) || PROBATION.equals(type);
	}

	public static LocalDate date(Object v) {
		String s = v == null ? "" : v.toString().trim();
		if (s.length() < 10) {
			return null;
		}
		try {
			return LocalDate.parse(s.substring(0, 10));
		} catch (DateTimeParseException e) {
			return null; // 입사일 칸은 날짜가 아닌 글자가 있을 수 있다
		}
	}

	public static int totalDays(String ym) {
		return YearMonth.parse(ym).lengthOfMonth();
	}

	/** 그 달 안의 투입일~철수일 일수. 겹치지 않으면 0 */
	public static int workDays(LocalDate start, LocalDate end, String ym) {
		YearMonth m = YearMonth.parse(ym);
		LocalDate from = start.isBefore(m.atDay(1)) ? m.atDay(1) : start;
		LocalDate to = end == null || end.isAfter(m.atEndOfMonth()) ? m.atEndOfMonth() : end;
		return to.isBefore(from) ? 0 : (int) ChronoUnit.DAYS.between(from, to) + 1;
	}

	/** 두 기간이 그 달 안에서 겹치는 일수 */
	public static int overlapDays(LocalDate s1, LocalDate e1, LocalDate s2, LocalDate e2, String ym) {
		LocalDate start = s1.isAfter(s2) ? s1 : s2;
		LocalDate end = e1 == null ? e2 : e2 == null ? e1 : e1.isBefore(e2) ? e1 : e2;
		return workDays(start, end, ym);
	}

	/** 정규직 퇴사 달 기본: 계약단가 × 근무일 ÷ 전체일(원 미만 버림), 식대는 없다 (사용자 엑셀이 손으로 넣던 값) */
	public static long leaveMonth(long cost, int days, int total) {
		return cost * days / total;
	}

	/** 무급휴가로 뺄 금액: 계약단가 ÷ 월 일수 × 무급 일수(halfDays 는 반일 단위, 하루 = 2), 원 미만 버림 */
	public static long unpaidCut(long monthly, int halfDays, int total) {
		return monthly * halfDays / (2L * total);
	}

	/** 월 금액 ÷ 전체일수 × 근무일수, 버림 단위(기본 천원) 미만 버림 */
	public static long prorate(long monthly, int days, int total) {
		return monthly * days / total / PRORATE_UNIT * PRORATE_UNIT;
	}

	/** 정규·수습의 { 기본, 식대 }. lastDay 는 그 달의 마지막 근무일(철수일 또는 말일) */
	public static long[] salaried(String type, long cost, String ym, LocalDate join, LocalDate release, LocalDate lastDay) {
		release = release == null ? null : release.plusDays(1); // 받는 값은 수습 마지막 날(만 3개월, 12/1 사용자 규칙: 7/20 입사 → 10/19 까지), 안에서는 해제 첫날로 쓴다
		YearMonth m = YearMonth.parse(ym);
		int total = m.lengthOfMonth();
		if (REGULAR.equals(type) || (release != null && !release.isAfter(m.atDay(1)))) {
			return new long[] { cost - MEAL, MEAL };
		}
		int probationDays = release != null && YearMonth.from(release).equals(m) ? release.getDayOfMonth() - 1 : 0;
		long span = join == null ? Long.MAX_VALUE : ChronoUnit.DAYS.between(join, lastDay) + 1;
		long base;
		if (span > total) {
			base = probationDays > 0 ? PROBATION_PAY * probationDays / total + (cost - MEAL) * (total - probationDays) / total : PROBATION_PAY; // 12/1 사용자 규칙: 정규 일수는 식대 뺀 기본(월 급여 − 식대)으로 일할, 식대는 따로 일할
		} else {
			base = PROBATION_PAY * span / total;
		}
		return new long[] { base, probationDays > 0 ? MEAL * (total - probationDays) / total : 0 };
	}

	/** salaried() 의 기본을 어떻게 셌는지 글로. 갈래는 salaried() 와 같다 */
	public static String salariedHow(String type, long cost, String ym, LocalDate join, LocalDate release, LocalDate lastDay) {
		YearMonth m = YearMonth.parse(ym);
		int total = m.lengthOfMonth();
		long base = salaried(type, cost, ym, join, release, lastDay)[0];
		release = release == null ? null : release.plusDays(1); // salaried 와 같게 해제 첫날로
		if (REGULAR.equals(type) || (release != null && !release.isAfter(m.atDay(1)))) {
			return "월 급여 " + won(cost) + " − 식대 " + won(MEAL) + " = " + won(base);
		}
		int probationDays = release != null && YearMonth.from(release).equals(m) ? release.getDayOfMonth() - 1 : 0;
		long span = join == null ? Long.MAX_VALUE : ChronoUnit.DAYS.between(join, lastDay) + 1;
		if (span > total && probationDays > 0) {
			return "수습급여 " + won(PROBATION_PAY) + " × " + probationDays + "/" + total + "일 + (월 급여 " + won(cost) + " − 식대 " + won(MEAL) + ") × " + (total - probationDays) + "/" + total + "일 = " + won(base) + " (수습해제 달, 식대는 정규 일수만큼 따로)";
		}
		if (span > total) {
			return "수습급여 " + won(PROBATION_PAY) + " = " + won(base);
		}
		return "수습급여 " + won(PROBATION_PAY) + " × " + span + "/" + total + "일 = " + won(base) + " (입사 첫 달)";
	}

	/** 일할: (계약단가 ÷ 월 일수) × 근무일수, 버림 단위 미만 버림 */
	public static String prorateHow(long monthly, int days, int total) {
		long v = prorate(monthly, days, total);
		return "(계약단가 " + won(monthly) + " ÷ " + total + "일) × " + days + "일 = " + won(v) + (days < total && monthly * days / total != v ? " (" + won(PRORATE_UNIT) + "원 미만 버림)" : "");
	}

	static String won(long v) {
		return String.format("%,d", v);
	}

	/**
	 * 법정 퇴직금(근로자퇴직급여 보장법): 1일 평균임금 × 30 × 재직일수 ÷ 365, 재직 1년 미만이면 0.
	 * 1일 평균임금 = (퇴직일 전 3개월 임금 + 최근 12개월 상여 × 3/12) ÷ 3개월 일수, 소수 둘째 자리 올림(노무 명세서와 같게). 퇴직금은 원 미만 버림.
	 * pays: 'YYYY-MM' → { 그 달 임금(상여 뺀 지급), 평균임금에 넣는 상여(근속상여·연차수당) }.
	 * 3개월 창이 달 중간에서 시작하면 그 달 임금은 일수로 나눈다(입사로 짧아진 창은 이미 일할 지급이라 그대로).
	 * 돌려주는 값: TOTAL, AVG, WAGE3, DAYS3, BONUS12, START, END, SERVICE_DAYS, 1년 미만이면 ONE_YEAR(1년 채울 때 예상)
	 */
	public static Map<String, Object> legalRetire(LocalDate start, LocalDate end, Map<String, long[]> pays) {
		if (start == null || end == null || start.isAfter(end)) {
			return null;
		}
		LocalDate windowFrom = end.minusMonths(3).plusDays(1), from = start.isAfter(windowFrom) ? start : windowFrom;
		long days3 = ChronoUnit.DAYS.between(from, end) + 1;
		BigDecimal wage3 = BigDecimal.ZERO;
		for (YearMonth m = YearMonth.from(from); !m.isAfter(YearMonth.from(end)); m = m.plusMonths(1)) {
			long w = pays.getOrDefault(m.toString(), new long[2])[0];
			if (m.equals(YearMonth.from(from)) && from.equals(windowFrom) && from.getDayOfMonth() > 1) {
				wage3 = wage3.add(BigDecimal.valueOf(w * (m.lengthOfMonth() - from.getDayOfMonth() + 1) / m.lengthOfMonth()));
			} else {
				wage3 = wage3.add(BigDecimal.valueOf(w));
			}
		}
		long bonus12 = 0;
		for (int i = 0; i < 12; i++) {
			bonus12 += pays.getOrDefault(YearMonth.from(end).minusMonths(i).toString(), new long[2])[1];
		}
		BigDecimal avg = wage3.add(BigDecimal.valueOf(bonus12).multiply(BigDecimal.valueOf(3)).divide(BigDecimal.valueOf(12), 10, RoundingMode.HALF_UP))
				.divide(BigDecimal.valueOf(days3), 10, RoundingMode.HALF_UP).setScale(2, RoundingMode.CEILING);
		long service = ChronoUnit.DAYS.between(start, end) + 1;
		boolean year = !start.plusYears(1).isAfter(end.plusDays(1));
		Map<String, Object> out = new HashMap<>();
		out.put("START", start.toString());
		out.put("END", end.toString());
		out.put("SERVICE_DAYS", service);
		out.put("WAGE3", wage3.longValue());
		out.put("DAYS3", days3);
		out.put("BONUS12", bonus12);
		out.put("AVG", avg);
		out.put("TOTAL", year ? retireAmount(avg, service) : 0L);
		if (!year) {
			out.put("ONE_YEAR", retireAmount(avg, 365));
		}
		return out;
	}

	private static long retireAmount(BigDecimal avg, long days) {
		return avg.multiply(BigDecimal.valueOf(30 * days)).divide(BigDecimal.valueOf(365), 0, RoundingMode.FLOOR).longValue();
	}

}
