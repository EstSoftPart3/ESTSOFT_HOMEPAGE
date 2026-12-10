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
	/** 일반프리: 특수고용이 아닌 프리랜서, 사업소득 3.3% 만 뗀다 */
	public static final String FREE = "FREE";
	/** 외부수수료(개인): 성격은 수수료(영업이익 수수료 칸)지만 계산서가 없어 우리가 급여로 3.3% 떼고 준다 */
	public static final String FEE_FREE = "FEE_FREE";
	/** 인재추천 · 개인 3.3%: 퇴사한 추천인에게 우리가 급여로 3.3% 떼고 주는 추천비(사업자면 EXTERNAL_ETC 「인재추천」, 매입) */
	public static final String REF_FREE = "REF_FREE";
	// 엑셀 시트 위쪽 고정값(R1, R2). 급여관리 계산기 버튼에서 고치고 TB_EEP_PAYROLL_PARAM_M 에서 읽는다(BoPayrollService.loadParams)
	static volatile long PROBATION_PAY = 2160000L;
	static volatile long MEAL = 200000L;
	static volatile long PRORATE_UNIT = 1000L;
	/** 고칠 수 있는 기준값과 허용 범위: [키, 이름, 최소, 최대] */
	// 특고 공제(26.10 사업소득대장 기준): 비율은 0.01% 단위. 보수 = 지급 − 지급 × 경비율
	static volatile long SP_COST_BP = 2090L, SP_EI_BP = 80L, SP_ACC_BP = 28L, SP_EI_MIN = 800000L, SP_EI_FLOOR = 1330000L;
	static final Object[][] PARAMS = { { "PROBATION_PAY", "수습급여(월)", 0L, 20000000L }, { "MEAL", "식대(월)", 0L, 1000000L }, { "PRORATE_UNIT", "일할 버림 단위(원)", 1L, 10000L },
			{ "SP_COST_BP", "특고 필요경비율(0.01%, 2090 = 20.9%)", 0L, 10000L }, { "SP_EI_BP", "특고 고용보험 본인 요율(0.01%, 80 = 0.8%)", 0L, 1000L },
			{ "SP_ACC_BP", "특고 산재보험 본인 요율(0.01%, 28 = 0.28%)", 0L, 1000L }, { "SP_EI_MIN", "특고 고용보험 제외(보수가 이 금액 미만이면 0)", 0L, 10000000L },
			{ "SP_EI_FLOOR", "특고 고용보험 보수 하한", 0L, 10000000L },
			{ "REG_NP_R", "정규 국민연금 본인 요율(0.001%, 4750 = 4.75%)", 0L, 20000L }, { "REG_HI_R", "정규 건강보험 본인 요율(0.001%, 3595 = 3.595%)", 0L, 20000L },
			{ "REG_LTC_R", "정규 장기요양 본인 요율(보수 대비 0.0001%, 4724 = 0.4724%)", 0L, 200000L }, { "REG_EI_R", "정규 고용보험 본인 요율(0.001%, 900 = 0.9%)", 0L, 20000L },
			{ "P4H_FEE", "P4H 수수료(월, 원천세 자료 첫 줄)", 0L, 10000000L } };
	// P4H 원천세 data sheet 의 수수료 줄(P4H 원천세 탭 「수수료 설정」)
	static volatile long P4H_FEE = 100000L;
	// 정규·수습 4대보험 본인 요율(0.001% 단위, 26.10 급여대장: 연금 2,160,000 → 102,600 · 건강 77,650 · 요양 10,200 · 고용 과세급여 × 0.9%)
	static volatile long REG_NP_R = 4750L, REG_HI_R = 3595L, REG_LTC_R = 4724L, REG_EI_R = 900L;

	static void setParam(String k, long v) {
		switch (k) {
			case "PROBATION_PAY": PROBATION_PAY = v; break;
			case "MEAL": MEAL = v; break;
			case "PRORATE_UNIT": PRORATE_UNIT = v; break;
			case "SP_COST_BP": SP_COST_BP = v; break;
			case "SP_EI_BP": SP_EI_BP = v; break;
			case "SP_ACC_BP": SP_ACC_BP = v; break;
			case "SP_EI_MIN": SP_EI_MIN = v; break;
			case "SP_EI_FLOOR": SP_EI_FLOOR = v; break;
			case "REG_NP_R": REG_NP_R = v; break;
			case "REG_HI_R": REG_HI_R = v; break;
			case "REG_LTC_R": REG_LTC_R = v; break;
			case "REG_EI_R": REG_EI_R = v; break;
			case "P4H_FEE": P4H_FEE = v; break;
			default: break;
		}
	}

	static long param(String k) {
		switch (k) {
			case "PROBATION_PAY": return PROBATION_PAY;
			case "MEAL": return MEAL;
			case "SP_COST_BP": return SP_COST_BP;
			case "SP_EI_BP": return SP_EI_BP;
			case "SP_ACC_BP": return SP_ACC_BP;
			case "SP_EI_MIN": return SP_EI_MIN;
			case "SP_EI_FLOOR": return SP_EI_FLOOR;
			case "REG_NP_R": return REG_NP_R;
			case "REG_HI_R": return REG_HI_R;
			case "REG_LTC_R": return REG_LTC_R;
			case "REG_EI_R": return REG_EI_R;
			case "P4H_FEE": return P4H_FEE;
			default: return PRORATE_UNIT;
		}
	}

	/** 정규·수습 { 국민연금, 건강, 장기요양 } — 신고 보수(base) 기준, 10원 미만 버림 */
	public static long[] regIns(long base) {
		long hi = base * REG_HI_R / 100000 / 10 * 10;
		return new long[] { base * REG_NP_R / 100000 / 10 * 10, hi, ltc(hi) };
	}

	/** 장기요양 본인 몫 = 건강보험료 × (요양률 ÷ 건강률, 공단 고시처럼 13.14% 로 반올림), 10원 미만 버림 */
	public static long ltc(long hi) {
		if (REG_HI_R <= 0) return 0;
		long r = Math.round(REG_LTC_R * 10000.0 / REG_HI_R); // 4724 / 3595 → 13140 (= 13.140%)
		return hi * r / 100000 / 10 * 10;
	}

	/** 정규·수습 고용보험 본인 몫: 과세 급여 × 요율, 10원 미만 버림 */
	public static long regEi(long taxable) {
		return taxable * REG_EI_R / 100000 / 10 * 10;
	}

	/** 특고 공제 { 고용, 산재, 소득세, 지방소득세 }. 모두 10원 미만 버림. 고용은 보수가 제외 기준 미만이면 0, 하한 미만이면 하한으로 */
	public static long[] specialDed(long pay) {
		if (pay <= 0) return new long[4];
		long bosu = pay - pay * SP_COST_BP / 10000, it = pay * 3 / 100 / 10 * 10;
		long ei = bosu < SP_EI_MIN ? 0 : Math.max(bosu, SP_EI_FLOOR) * SP_EI_BP / 10000 / 10 * 10;
		return new long[] { ei, bosu * SP_ACC_BP / 10000 / 10 * 10, it, it / 10 / 10 * 10 };
	}

	/** 일반프리(FREE): 사업소득 3.3% 만. 칸 순서는 specialDed 와 같게 { 고용 0, 산재 0, 소득세 3%, 지방소득세 10% } */
	public static long[] freeDed(long pay) {
		if (pay <= 0) return new long[4];
		long it = pay * 3 / 100 / 10 * 10;
		return new long[] { 0, 0, it, it / 10 / 10 * 10 };
	}

	public static String freeDedHow(long pay) {
		long[] d = freeDed(pay);
		return "3.3% (일반프리·일반프리(수수료)·인재추천 개인) — 고용·산재 없음\n소득세 지급 " + won(pay) + " × 3% = " + won(d[2]) + " · 지방소득세 10% = " + won(d[3]) + "\n(10원 미만 버림)";
	}

	/** 특고·일반프리 자동 공제(같은 칸) */
	public static boolean isFreelance(String type) {
		return "SPECIAL".equals(type) || isFree33(type);
	}

	/** 3.3% 만 떼는 형태: 일반프리·외부수수료(개인) */
	public static boolean isFree33(String type) {
		return FREE.equals(type) || FEE_FREE.equals(type) || REF_FREE.equals(type);
	}

	public static long[] freelanceDed(String type, long pay) {
		return isFree33(type) ? freeDed(pay) : specialDed(pay);
	}

	public static String freelanceDedHow(String type, long pay) {
		return isFree33(type) ? freeDedHow(pay) : specialDedHow(pay);
	}

	/** specialDed 의 근거 글 */
	public static String specialDedHow(long pay) {
		long cost = pay * SP_COST_BP / 10000, bosu = pay - cost;
		long[] d = specialDed(pay);
		return "지급 " + won(pay) + " − 필요경비 " + bp(SP_COST_BP) + " " + won(cost) + " = 보수 " + won(bosu)
				+ "\n고용 " + (bosu < SP_EI_MIN ? "0 (보수 " + won(SP_EI_MIN) + " 미만 제외)" : (bosu < SP_EI_FLOOR ? "하한 " + won(SP_EI_FLOOR) : "보수") + " × " + bp(SP_EI_BP) + " = " + won(d[0]))
				+ "\n산재 보수 × " + bp(SP_ACC_BP) + " = " + won(d[1]) + "\n소득세 지급 × 3% = " + won(d[2]) + " · 지방소득세 10% = " + won(d[3]) + "\n(10원 미만 버림)";
	}

	private static String bp(long v) {
		return BigDecimal.valueOf(v, 2).stripTrailingZeros().toPlainString() + "%";
	}

	private PayCalc() {
	}

	/** 본인과 맺은 계약(급여로 본인에게 준다). 그 밖의 기타계약·외부(수수료·기타)는 업체에 주는 돈이다 */
	public static boolean isOwn(String type) {
		return isSalaried(type) || "SPECIAL".equals(type) || isFree33(type) || "BIZ".equals(type) || "EMP_INS".equals(type);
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

	/** 근무일수(12/7 사용자): 인사카드 입사~퇴사가 그 달에 걸친 날수. 급여 일할용(매출은 투입일수 workDays) */
	public static int empDays(Object join, Object leave, String ym) {
		LocalDate j = date(join);
		return workDays(j == null ? YearMonth.parse(ym).atDay(1) : j, date(leave), ym);
	}

	/** 두 기간이 그 달 안에서 겹치는 일수 */
	public static int overlapDays(LocalDate s1, LocalDate e1, LocalDate s2, LocalDate e2, String ym) {
		LocalDate start = s1.isAfter(s2) ? s1 : s2;
		LocalDate end = e1 == null ? e2 : e2 == null ? e1 : e1.isBefore(e2) ? e1 : e2;
		return workDays(start, end, ym);
	}

	/** 정규직 입사·퇴사 달 기본: 월 급여 × 근무일 ÷ 전체일, 식대는 없다(12/3 사용자: 식대 비과세를 빼지 않고 기본급만) */
	public static long leaveMonth(long cost, int days, int total) {
		return dayRound(cost, days, total);
	}

	/** 월 금액 × 일수 ÷ 월 일수, 원 단위 반올림(엑셀은 소수까지 두고 원으로 보여 줌 — 12/1 사용자: 엑셀과 같게) */
	static long dayRound(long monthly, long days, int total) {
		return (monthly * days * 2 + total) / (2L * total);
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
		YearMonth m = YearMonth.parse(ym);
		int total = m.lengthOfMonth();
		if (REGULAR.equals(type) || released(release, m)) {
			return new long[] { cost - MEAL, MEAL };
		}
		// 수습 달은 수습급여(식대 없음). 일할은 입사 첫 달 근무일수만(12/1 사용자: 수습이냐 아니냐로만)
		long span = join == null ? Long.MAX_VALUE : ChronoUnit.DAYS.between(join, lastDay) + 1;
		return new long[] { span > total ? PROBATION_PAY : dayRound(PROBATION_PAY, span, total), 0 };
	}

	/** 그 달이 수습 해제(정규 급여) 달인지. probLast = 수습해제일 칸(수습 마지막 날). 해제 첫날이 든 달부터 일할 없이 정규 — 「수습해제」 버튼은 전달 말일을 넣는다 */
	public static boolean released(LocalDate probLast, YearMonth m) {
		return probLast != null && !YearMonth.from(probLast.plusDays(1)).isAfter(m);
	}

	/** salaried() 의 기본을 어떻게 셌는지 글로. 갈래는 salaried() 와 같다 */
	public static String salariedHow(String type, long cost, String ym, LocalDate join, LocalDate release, LocalDate lastDay) {
		YearMonth m = YearMonth.parse(ym);
		int total = m.lengthOfMonth();
		long base = salaried(type, cost, ym, join, release, lastDay)[0];
		if (REGULAR.equals(type) || released(release, m)) {
			return "월 급여 " + won(cost) + " − 식대 " + won(MEAL) + " = " + won(base);
		}
		long span = join == null ? Long.MAX_VALUE : ChronoUnit.DAYS.between(join, lastDay) + 1;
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

	/** 출산휴가 나라 지원 상한(2026, 30일당·배우자는 하루 = 상한 ÷ 209 × 8) */
	public static final long BIRTH_CAP = 2_200_000L;

	/**
	 * 출산휴가 나라 청구(우선지원대상기업, 12/4 사용자 결정). wage = 통상임금(기본+고정 수당+식대), before = 같은 휴가를 이 달 앞에 쓴 일수, days = 이 달 일수.
	 * 배우자: 평일 누적 20일까지, 하루 = min(통상, 상한) ÷ 209 × 8. 본인: 달력 누적 90일까지, min(통상, 상한) × 일수 ÷ 30. 10원 올림(급여대장 차액과 같게).
	 * { 청구 일수, 청구 금액 }
	 */
	public static long[] birthClaim(boolean spouse, long wage, int before, int days) {
		long base = Math.min(wage, BIRTH_CAP), use = Math.max(0, Math.min(days, (spouse ? 20 : 90) - before));
		long num = spouse ? base * 8 * use : base * use, den = spouse ? 209 : 30; // 원 = num / den
		return new long[] { use, (num + den * 10 - 1) / (den * 10) * 10 };
	}

	/** birthClaim 계산 글(말풍선). pay = 실지급(급여 지급계) */
	public static String birthClaimHow(boolean spouse, long wage, int before, int days, String from, String to, long pay) {
		long[] c = birthClaim(spouse, wage, before, days);
		long base = Math.min(wage, BIRTH_CAP);
		String unit = spouse ? "평일" : "달력";
		return (spouse ? "배우자 출산휴가" : "출산전후휴가(본인)") + " " + from.substring(5).replace('-', '/') + "~" + to.substring(5).replace('-', '/') + " · " + unit + " " + days + "일"
				+ (before > 0 ? " (앞서 " + before + "일)" : "") + " → 누적 " + Math.min(before + days, spouse ? 20 : 90) + "/" + (spouse ? 20 : 90) + "일"
				+ "\n통상임금 " + won(wage) + (wage > BIRTH_CAP ? " → 상한 " + won(BIRTH_CAP) : "")
				+ (spouse ? "\n하루 = " + won(base) + " ÷ 209 × 8 = " + String.format("%,.1f", base * 8 / 209.0) : "\n하루 = " + won(base) + " ÷ 30 = " + String.format("%,.1f", base / 30.0))
				+ "\n나라 청구 = 하루 × " + c[0] + "일 = " + won(c[1]) + " (10원 올림)"
				+ "\n회사 부담 = 실지급 " + won(pay) + " − " + won(c[1]) + " = " + won(pay - c[1]) + " (급여대장 지급 금액)"
				+ (c[0] < days ? "\n누적 " + (spouse ? 20 : 90) + "일을 넘은 " + (days - c[0]) + "일은 나라 지원 없음" : "");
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

	/**
	 * 퇴직소득세(2023년 이후 귀속 규칙): 근속연수공제 → 환산급여(×12÷근속연수) → 환산급여공제 → 기본세율 → ×근속연수÷12, 10원 미만 버림. 지방세 = 소득세 10%(10원 미만 버림).
	 * 근속연수 = 정산 기간(시작~끝)의 해 수, 1년 미만 남은 기간은 1년으로 올림. 돌려주는 값 { 소득세, 지방세, 근속연수 }.
	 * 노무 명세서 퇴직금산정 소득세·지방세와 원 단위까지 같다(PayCalcCheck)
	 * shortcut: 2022년 이전 귀속(근속연수공제가 다름)은 계산하지 않고 명세서 값을 넣는다
	 */
	public static long[] retireTax(long amt, LocalDate start, LocalDate end) {
		return retireTax(amt, start, end, 0);
	}

	/** exclMonths = 근속에서 빼는 달 수(명세서 「제외월수」, 휴직 등) */
	public static long[] retireTax(long amt, LocalDate start, LocalDate end, int exclMonths) {
		if (amt <= 0 || start == null || end == null || start.isAfter(end)) {
			return new long[] { 0, 0, 0 };
		}
		java.time.Period p = java.time.Period.between(start, end.plusDays(1));
		long months = p.getYears() * 12L + p.getMonths() + (p.getDays() > 0 ? 1 : 0) - Math.max(0, exclMonths);
		long n = Math.max(1, (months + 11) / 12);
		long ded = Math.min(amt, n <= 5 ? 1_000_000 * n : n <= 10 ? 5_000_000 + 2_000_000 * (n - 5) : n <= 20 ? 15_000_000 + 2_500_000 * (n - 10) : 40_000_000 + 3_000_000 * (n - 20));
		long conv = (amt - ded) * 12 / n;
		long convDed = conv <= 8_000_000 ? conv : conv <= 70_000_000 ? 8_000_000 + (conv - 8_000_000) * 60 / 100 : conv <= 100_000_000 ? 45_200_000 + (conv - 70_000_000) * 55 / 100
				: conv <= 300_000_000 ? 61_700_000 + (conv - 100_000_000) * 45 / 100 : 151_700_000 + (conv - 300_000_000) * 35 / 100;
		long base = Math.max(0, conv - convDed);
		long[][] rate = { { 14_000_000, 6, 0 }, { 50_000_000, 15, 1_260_000 }, { 88_000_000, 24, 5_760_000 }, { 150_000_000, 35, 15_440_000 }, { 300_000_000, 38, 19_940_000 },
				{ 500_000_000, 40, 25_940_000 }, { 1_000_000_000, 42, 35_940_000 }, { Long.MAX_VALUE, 45, 65_940_000 } };
		long convTax = 0;
		for (long[] r : rate) {
			if (base <= r[0]) {
				convTax = base * r[1] / 100 - r[2];
				break;
			}
		}
		long it = convTax * n / 12 / 10 * 10;
		return new long[] { it, it / 10 / 10 * 10, n };
	}

	private static long retireAmount(BigDecimal avg, long days) {
		return avg.multiply(BigDecimal.valueOf(30 * days)).divide(BigDecimal.valueOf(365), 0, RoundingMode.FLOOR).longValue();
	}

}
