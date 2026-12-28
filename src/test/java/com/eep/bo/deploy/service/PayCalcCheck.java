package com.eep.bo.deploy.service;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;

/**
 * 프로젝트에 JUnit 이 없어 main 으로 확인한다. 이름·금액은 모두 가짜 값이다.
 * 실행: java -cp "target/classes;target/test-classes;(poi jar)" com.eep.bo.deploy.service.PayCalcCheck
 */
public class PayCalcCheck {

	public static void main(String[] args) throws Exception {
		// 일수·일할 (엑셀 AO, AQ, AV)
		same(PayCalc.workDays(LocalDate.parse("2026-01-05"), LocalDate.parse("2026-11-20"), "2026-11"), 20, "11/20 철수 근무일");
		same(PayCalc.workDays(LocalDate.parse("2026-11-16"), null, "2026-11"), 15, "11/16 투입");
		same(PayCalc.workDays(LocalDate.parse("2026-12-01"), null, "2026-11"), 0, "다음 달 투입");
		same(PayCalc.prorate(6000000, 20, 30), 4000000L, "일할 계약단가");
		same(PayCalc.prorate(6800000, 26, 28), 6314000L, "천원 미만 버림");
		// 정규: 계약단가 - 식대, 일할하지 않는다
		long[] r = PayCalc.salaried("REGULAR", 4200000, "2026-11", LocalDate.parse("2025-10-13"), null, LocalDate.parse("2026-11-30"));
		same(r[0], 4000000L, "정규 기본");
		same(r[1], 200000L, "정규 식대");
		// 수습: 온달은 216만, 식대 없음
		r = PayCalc.salaried("PROBATION", 3000000, "2026-11", LocalDate.parse("2026-09-14"), null, LocalDate.parse("2026-11-30"));
		same(r[0], 2160000L, "수습 기본");
		same(r[1], 0L, "수습 식대");
		// 수습 첫 달: 입사일부터 일할
		r = PayCalc.salaried("PROBATION", 3000000, "2026-09", LocalDate.parse("2026-09-14"), null, LocalDate.parse("2026-09-30"));
		same(r[0], 2160000L * 17 / 30, "수습 첫 달");
		// 수습해제 달(12/1 사용자 규칙 바뀜): 일할 없이 그 달부터 정규 급여
		r = PayCalc.salaried("PROBATION", 3000000, "2026-12", LocalDate.parse("2026-09-14"), LocalDate.parse("2026-12-13"), LocalDate.parse("2026-12-31"));
		same(r[0], 2800000L, "수습해제 달 기본");
		same(r[1], 200000L, "수습해제 달 식대");
		// 송화진 11월: 수습 마지막 날 11/30 → 11월은 수습(216만, 식대 없음)
		r = PayCalc.salaried("PROBATION", 2166000, "2026-11", LocalDate.parse("2026-09-01"), LocalDate.parse("2026-11-30"), LocalDate.parse("2026-11-30"));
		same(r[0], 2160000L, "송화진 11월 기본");
		same(r[1], 0L, "송화진 11월 식대");
		// 안승지 10월: 수습 마지막 날 10/19 → 10월은 정규 196.6만 + 식대 20만
		r = PayCalc.salaried("PROBATION", 2166000, "2026-10", LocalDate.parse("2026-07-20"), LocalDate.parse("2026-10-19"), LocalDate.parse("2026-10-31"));
		same(r[0], 1966000L, "안승지 10월 기본");
		same(r[1], 200000L, "안승지 10월 식대");
		// 정규 공제 자동(26.10 급여대장 값)
		same(SalaryTax.incomeTax(2160000, 1, 0), 24660L, "간이세액 216만 가족1(송화진 10월)");
		same(SalaryTax.incomeTax(1966000, 1, 0), 18420L, "간이세액 196.6만 가족1(박형빈 10월)");
		same(SalaryTax.incomeTax(4500000, 1, 0), 262840L, "간이세액 450만 가족1(홍충기 10월)");
		same(SalaryTax.incomeTax(500000, 1, 0), 0L, "77만 미만 0");
		same(SalaryTax.incomeTax(10000000, 1, 0) > 0 && SalaryTax.incomeTax(12000000, 1, 0) > SalaryTax.incomeTax(10000000, 1, 0), true, "1천만 초과 식");
		same(java.util.Arrays.toString(PayCalc.regIns(2160000)), "[102600, 77650, 10200]", "연금·건강·요양 216만");
		same(java.util.Arrays.toString(PayCalc.regIns(3134000)), "[148860, 112660, 14800]", "연금·건강·요양 313.4만");
		same(PayCalc.ltc(252510), 33170L, "요양 = 건강 252,510 × 13.14% (공단 11월 고지)");
		same(PayCalc.regEi(2466000), 22190L, "고용 246.6만 × 0.9%");
		Map<String, Object> m1 = new HashMap<>(), m2 = new HashMap<>(), m3 = new HashMap<>();
		m1.put("NP_AMT", 205200L); m1.put("HI_AMT", 155300L); m1.put("LTC_AMT", 20400L);
		m2.put("NP_AMT", 102600L); m2.put("HI_AMT", 77650L); m2.put("LTC_AMT", 10200L);
		m3.putAll(m2);
		same(java.util.Arrays.toString(BoPayrollService.carriedIns(java.util.Arrays.asList(m1, m2, m3))), "[102600, 77650, 10200, 2]", "지난 3달 중 많이 나온 값(소급 달 무시)");
		same(BoPayrollService.carriedIns(new java.util.ArrayList<>()), null, "지난 달 없음");
		// 월별 단가: 박미선 10월 1,100,000, 11월부터 1,300,000
		Map<String, Object> dp = new HashMap<>(), pr = new HashMap<>();
		dp.put("SALE_PRICE", 4300000L); dp.put("COST_PRICE", 1100000L);
		pr.put("FROM_YM", "2026-11"); pr.put("SALE_PRICE", 4300000L); pr.put("COST_PRICE", 1300000L);
		Map<String, Object> oct = new HashMap<>(dp), nov = new HashMap<>(dp), dec = new HashMap<>(dp);
		DeployPriceService.apply(oct, java.util.Arrays.asList(pr), "2026-10");
		DeployPriceService.apply(nov, java.util.Arrays.asList(pr), "2026-11");
		DeployPriceService.apply(dec, java.util.Arrays.asList(pr), "2026-12");
		same(oct.get("COST_PRICE"), 1100000L, "10월은 처음 단가");
		same(nov.get("COST_PRICE"), 1300000L, "11월부터 바뀐 단가");
		same(dec.get("COST_PRICE"), 1300000L, "12월도 바뀐 단가");
		// 특고 공제 자동(26.10 사업소득대장 값): { 고용, 산재, 소득세, 지방소득세 }
		same(java.util.Arrays.toString(PayCalc.specialDed(3900000)), "[24670, 8630, 117000, 11700]", "특고 390만(전승환 10월)");
		same(java.util.Arrays.toString(PayCalc.specialDed(1000000)), "[0, 2210, 30000, 3000]", "특고 100만 — 보수 80만 미만 고용 0(한결)");
		same(java.util.Arrays.toString(PayCalc.specialDed(1367000)), "[10640, 3020, 41010, 4100]", "특고 136.7만 — 고용 하한 133만(이희진)");
		same(java.util.Arrays.toString(PayCalc.specialDed(4800000)), "[30370, 10630, 144000, 14400]", "특고 480만");
		same(java.util.Arrays.toString(PayCalc.specialDed(0)), "[0, 0, 0, 0]", "지급 0");
		same(java.util.Arrays.toString(PayCalc.freelanceDed(PayCalc.FREE, 300000)), "[0, 0, 9000, 900]", "일반프리 30만 3.3%(최선영)");
		same(String.valueOf(PayCalc.isOwn(PayCalc.FREE)), "true", "일반프리는 본인 계약");
		same(java.util.Arrays.toString(PayCalc.freelanceDed(PayCalc.FEE_FREE, 300000)), "[0, 0, 9000, 900]", "외부수수료(개인) 30만 3.3%(최선영)");
		same(PayCalc.isOwn(PayCalc.FEE_FREE) + "/" + PayCalc.isFee(PayCalc.FEE_FREE), "true/false", "외부수수료(개인)는 급여로 지급(업체 수수료 아님)");
		// 「수습해제」 버튼(12월에 누름 = 11/30 저장) → 12월부터 정규, 11월은 수습
		same(PayCalc.released(LocalDate.parse("2026-11-30"), java.time.YearMonth.parse("2026-12")), true, "버튼 누른 달 정규");
		same(PayCalc.released(LocalDate.parse("2026-11-30"), java.time.YearMonth.parse("2026-11")), false, "버튼 전 달 수습");
		same(PayCalc.released(null, java.time.YearMonth.parse("2026-12")), false, "해제일 없으면 수습");
		// 해제가 지난 수습은 정규로 계산
		r = PayCalc.salaried("PROBATION", 3000000, "2027-01", LocalDate.parse("2026-09-14"), LocalDate.parse("2026-12-13"), LocalDate.parse("2027-01-31"));
		same(r[0], 2800000L, "해제 지난 수습");
		// 법정 퇴직금: 노무 대행 명세서 3건의 숫자(이름 없음)와 같게 나와야 한다
		Map<String, long[]> p1 = new HashMap<>(); // 3개월 꽉 찬 달, 상여 12개월 251만
		for (String m : new String[] { "2025-11", "2025-12", "2026-01" }) p1.put(m, new long[] { 2166000, 0 });
		p1.put("2025-02", new long[] { 2166000, 500000 }); p1.put("2025-03", new long[] { 2166000, 500000 }); p1.put("2025-04", new long[] { 2166000, 10000 });
		p1.put("2025-06", new long[] { 2166000, 500000 }); p1.put("2025-09", new long[] { 2166000, 500000 }); p1.put("2025-12", new long[] { 2166000, 500000 });
		Map<String, Object> l1 = PayCalc.legalRetire(LocalDate.parse("2024-10-14"), LocalDate.parse("2026-01-31"), p1);
		same(l1.get("AVG"), "77451.09", "평균임금(꽉 찬 3개월)");
		same(l1.get("SERVICE_DAYS"), 475L, "재직일수");
		same(l1.get("TOTAL"), 3023775L, "퇴직금(꽉 찬 3개월)");
		Map<String, long[]> p2 = new HashMap<>(); // 퇴사일 3/6: 창이 12/7 부터라 12월은 일할, 3월은 이미 일할 지급(419,226)
		p2.put("2025-12", new long[] { 2166000, 500000 }); p2.put("2026-01", new long[] { 2166000, 0 }); p2.put("2026-02", new long[] { 2166000, 0 }); p2.put("2026-03", new long[] { 419226, 500000 });
		p2.put("2025-06", new long[] { 2166000, 500000 }); p2.put("2025-09", new long[] { 2166000, 500000 }); p2.put("2025-03", new long[] { 2166000, 500000 });
		Map<String, Object> l2 = PayCalc.legalRetire(LocalDate.parse("2024-10-15"), LocalDate.parse("2026-03-06"), p2);
		same(l2.get("WAGE3"), 6498000L, "3개월 임금(달 중간 퇴사)");
		same(l2.get("DAYS3"), 90L, "3개월 일수");
		same(l2.get("AVG"), "77755.56", "평균임금(달 중간 퇴사)");
		same(l2.get("TOTAL"), 3246560L, "퇴직금(달 중간 퇴사)");
		Map<String, long[]> p3 = new HashMap<>(); // 소수 둘째 자리 올림(92,222.222 → 92,222.23)
		for (String m : new String[] { "2026-01", "2026-02", "2026-03" }) p3.put(m, new long[] { 2600000, 0 });
		p3.put("2025-03", new long[] { 2600000, 400000 }); p3.put("2025-05", new long[] { 2600000, 500000 }); p3.put("2025-08", new long[] { 2600000, 500000 });
		p3.put("2025-11", new long[] { 2600000, 500000 }); p3.put("2026-02", new long[] { 2600000, 500000 });
		Map<String, Object> l3 = PayCalc.legalRetire(LocalDate.parse("2022-09-27"), LocalDate.parse("2026-03-31"), p3);
		same(l3.get("AVG"), "92222.23", "평균임금 올림");
		same(l3.get("TOTAL"), 9717443L, "퇴직금(장기 근속)");
		Map<String, Object> l4 = PayCalc.legalRetire(LocalDate.parse("2026-02-01"), LocalDate.parse("2026-10-31"), p3);
		same(l4.get("TOTAL"), 0L, "1년 미만은 0");
		same(PayCalc.legalRetire(LocalDate.parse("2025-11-01"), LocalDate.parse("2026-10-31"), p3).containsKey("ONE_YEAR"), false, "딱 1년이면 대상");
		// 퇴직소득세: 노무 명세서 퇴직금산정 4건과 같은 값
		same(Arrays.toString(PayCalc.retireTax(9717443, LocalDate.parse("2022-09-27"), LocalDate.parse("2026-03-31"))), "[73210, 7320, 4]", "퇴직소득세 3년 6개월 → 4년");
		same(Arrays.toString(PayCalc.retireTax(8001090, LocalDate.parse("2021-01-01"), LocalDate.parse("2023-12-31"))), "[72020, 7200, 3]", "퇴직소득세 꽉 찬 3년");
		same(Arrays.toString(PayCalc.retireTax(14891304, LocalDate.parse("2022-01-01"), LocalDate.parse("2024-12-31"))), "[278470, 27840, 3]", "퇴직소득세 15% 구간");
		same(Arrays.toString(PayCalc.retireTax(5249931, LocalDate.parse("2021-10-13"), LocalDate.parse("2023-12-31"))), "[5990, 590, 3]", "퇴직소득세 적은 금액");
		same(Arrays.toString(PayCalc.retireTax(3246560, LocalDate.parse("2024-10-15"), LocalDate.parse("2026-03-06"))), "[0, 0, 2]", "퇴직소득세 공제 안이면 0");
		same(Arrays.toString(PayCalc.retireTax(5347374, LocalDate.parse("2021-12-14"), LocalDate.parse("2024-02-29"), 3)), "[48330, 4830, 2]", "퇴직소득세 제외월수 3개월 → 2년");
		// 재직 시작: 31일 안으로 이어진 계약은 처음부터, 더 비면 재입사로 새로. 그 달에 계약이 끝나면 끝은 종료일
		List<String[]> cs = new ArrayList<>();
		cs.add(new String[] { "2021-09-09", "2024-02-29" });
		cs.add(new String[] { "2024-03-10", "2024-07-10" });
		cs.add(new String[] { "2025-07-01", null });
		LocalDate[] sv = BoPayrollService.service(cs, null, java.time.YearMonth.parse("2024-05"));
		same(sv[0] + "~" + sv[1], "2021-09-09~2024-05-31", "이어진 계약은 처음부터");
		sv = BoPayrollService.service(cs, null, java.time.YearMonth.parse("2024-07"));
		same(sv[0] + "~" + sv[1], "2021-09-09~2024-07-10", "계약이 끝나는 달은 종료일까지");
		sv = BoPayrollService.service(cs, null, java.time.YearMonth.parse("2026-10"));
		same(sv[0] + "~" + sv[1], "2025-07-01~2026-10-31", "1년 가까이 비면 재입사로 새로");
		same(BoPayrollService.service(null, "2026-02-01", java.time.YearMonth.parse("2026-10"))[0], "2026-02-01", "계약이 없으면 입사일");
		java.util.List<String[]> re = java.util.Arrays.asList(new String[] { "2020-11-23", "2025-07-31", "N" }, new String[] { "2025-08-01", null, "Y" });
		same(BoPayrollService.service(re, null, java.time.YearMonth.parse("2026-10"))[0].toString(), "2025-08-01", "퇴직금 정산한 재입사는 앞 계약과 잇지 않음");
		re = java.util.Arrays.asList(new String[] { "2020-11-23", "2025-07-31", "N" }, new String[] { "2025-08-01", null, "N" });
		same(BoPayrollService.service(re, null, java.time.YearMonth.parse("2026-10"))[0].toString(), "2020-11-23", "정산 안 했으면 이어 봄");
		bonus();

		// 대장 합계·손익 (엑셀 BP, BQ, BV)
		Map<String, Object> row = new HashMap<>();
		row.put("PAY_YM", "2026-11");
		row.put("STAFF_SQ", 1);
		row.put("EMP_TYPE_CD", "REGULAR");
		row.put("BASE_AMT", 4000000L);
		row.put("MEAL_AMT", 200000L);
		row.put("BONUS_AMT", 500000L);
		row.put("NP_AMT", 180000L);
		row.put("HI_AMT", 141800L);
		row.put("LTC_AMT", 18350L);
		row.put("EI_AMT", 42300L);
		row.put("IT_AMT", 180000L);
		row.put("LIT_AMT", 18000L);
		row.put("MUTUAL_AMT", 20000L);
		row.put("MANUAL_FIELDS", "");
		Map<String, Object> d = new HashMap<>();
		d.put("PAY_YM", "2026-11");
		d.put("STAFF_SQ", 1);
		d.put("REAL_SALE", 7000000L);
		d.put("WORK_DAYS", 30);
		d.put("TOTAL_DAYS", 30);
		d.put("SALE_PRICE", 7000000L);
		d.put("COST_PRICE", 4200000L);
		List<Map<String, Object>> rows = new ArrayList<>();
		rows.add(row);
		List<Map<String, Object>> ds = new ArrayList<>();
		ds.add(d);
		BoPayrollService.derive(rows, ds);
		same(row.get("PAY_TOTAL"), 4700000L, "지급계");
		same(row.get("DED_TOTAL"), 600450L, "공제계");
		same(row.get("NET"), 4099550L, "실지급");
		same(row.get("COMPANY"), 382450L, "회사부담 = 4대보험 회사분");
		same(row.get("PROFIT"), 1917550L - 470000L, "영업이익(11/26 부터 퇴직금 적립 = 지급 1/10 을 뺌)");
		same(BoPayrollService.flags(row).get(0).get("K"), "상여", "확인 사항 키워드");
		row.put("LEDGER_PAY", 4900000L);
		same(BoPayrollService.flags(row).get(1).get("D").toString().split("\n")[2], "차이 +200,000", "대장차 설명");
		row.remove("LEDGER_PAY");
		// 정규 + 기타 계약(매입처 지급): 기타 몫은 급여(기본)가 아니라 외부 매입, 영업이익에서만 빠진다
		d.put("DEPLOY_TYPE", "REGULAR");
		Map<String, Object> split = new HashMap<>();
		split.put("PAY_YM", "2026-11");
		split.put("STAFF_SQ", 1);
		split.put("BASE_AMT", 600000L);
		split.put("DEPLOY_TYPE", "ETC_P4H");
		ds.add(split);
		BoPayrollService.derive(rows, ds);
		same(row.get("PAY_TOTAL"), 4700000L, "기타 계약 몫은 지급계에 안 들어감");
		same(row.get("COMPANY"), 382450L, "기타 계약 몫은 회사부담에 안 들어감");
		same(row.get("BUY"), 600000L, "외부 매입");
		same(row.get("PROFIT"), 1917550L - 470000L - 600000L, "영업이익에서 외부 매입을 뺌");
		// 계약별 급여 줄: 업체 몫 줄의 수당은 기타에 더해지고, 그 줄 공제는 그 줄 실지급에서만 빠진다(본인 급여는 그대로)
		split.put("BONUS_AMT", 50000L);
		split.put("ETC_DED", 20000L);
		BoPayrollService.derive(rows, ds);
		same(row.get("BUY"), 650000L, "업체 몫 줄 수당은 기타에 더함");
		same(split.get("PAY_TOTAL") + "/" + split.get("DED_TOTAL") + "/" + split.get("NET"), "650000/20000/630000", "업체 몫 줄 지급계·공제계·실지급");
		same(row.get("PAY_TOTAL"), 4700000L, "본인 지급계는 그대로");
		same(d.get("LINE"), false, "본인 계약 줄은 급여 행을 쓴다");
		split.remove("BONUS_AMT");
		split.remove("ETC_DED");
		// 고용보험알바(본인 계약) + P4H(기타) + MCS(수수료): 업체 몫은 기타·수수료로 따로
		d.put("DEPLOY_TYPE", "EMP_INS");
		Map<String, Object> fee = new HashMap<>(split);
		fee.put("DEPLOY_TYPE", "EXTERNAL_MCS");
		fee.put("BASE_AMT", 100000L);
		ds.add(fee);
		row.put("EMP_TYPE_CD", "EMP_INS");
		BoPayrollService.derive(rows, ds);
		same(row.get("BUY") + "/" + row.get("FEE"), "600000/100000", "알바 + 기타 + 수수료");
		same(row.get("PROFIT"), 7000000L - 4700000L - 600000L - 100000L, "알바는 회사부담 0, 기타·수수료만 뺌");
		ds.remove(fee);
		row.put("EMP_TYPE_CD", "REGULAR");
		// 본인 계약이 없으면(기타계약만) 업체 몫으로 나누지 않는다
		d.put("DEPLOY_TYPE", "ETC_P4H");
		BoPayrollService.derive(rows, ds);
		same(row.get("BUY"), 0L, "기타계약만 있으면 나누지 않음");
		ds.remove(split);
		d.remove("DEPLOY_TYPE");
		row.put("BASE_AMT", 4000000L);
		row.put("EMP_TYPE_CD", "SPECIAL");
		BoPayrollService.derive(rows, ds);
		same(row.get("COMPANY"), 0L, "특고는 회사부담 0 (엑셀과 같음)");
		// 기본급 조정: 건별 기본은 조정이 더해진 값으로 오고(BASE_AMT), 계산 과정은 조정 전 식 뒤에 조정을 붙인다
		d.put("BASE_AMT", 4100000L);
		d.put("BASE_ADJ", -100000L);
		BoPayrollService.derive(rows, ds);
		String adjHow = String.valueOf(((List<?>) row.get("BASE_HOW")).get(0));
		same(adjHow.endsWith("− 조정 100,000 = 4,100,000"), true, "기본 계산 과정에 조정 표시: " + adjHow);
		d.remove("BASE_AMT");
		d.remove("BASE_ADJ");

		// 투입현황: 진행 중 > 앞으로 > 재직자 대기
		List<Map<String, Object>> all = new ArrayList<>();
		all.add(deploy(1, "2025-01-01", "2025-12-31", "WORK"));
		all.add(deploy(1, "2026-01-05", "2026-11-20", "WORK"));
		all.add(deploy(2, "2025-01-01", "2026-10-31", "WORK"));
		all.add(deploy(3, "2025-01-01", "2026-10-31", "LEFT"));
		all.add(deploy(4, "2026-12-01", null, "WORK"));
		List<Map<String, Object>> cur = BoDeployService.current(all, LocalDate.parse("2026-11-10"));
		same(cur.size(), 3, "현재 건 수(퇴사자 제외)");
		same(cur.get(0).get("START_DT") + "/" + cur.get(0).get("STATE"), "2026-01-05/ACTIVE", "진행 중");
		same(cur.get(1).get("STATE"), "WAIT", "대기");
		same(cur.get(2).get("STATE"), "FUTURE", "투입 예정");

		// 급여 형태 기준 건: 정규·수습 건이 외부 건보다 우선
		List<Map<String, Object>> ov = new ArrayList<>();
		for (String t : new String[] { "EXTERNAL", "REGULAR", "EXTERNAL" }) {
			Map<String, Object> m = new HashMap<>();
			m.put("EMP_TYPE_CD", t);
			ov.add(m);
		}
		same(BoPayrollService.pickPrimary(ov), ov.get(1), "정규 건이 기준");
		ov.remove(1);
		same(BoPayrollService.pickPrimary(ov), ov.get(1), "정규 없으면 마지막 건");
		ov.get(0).put("EMP_TYPE_CD", "EMP_INS");
		ov.get(1).put("EMP_TYPE_CD", "ETC_P4H");
		same(BoPayrollService.pickPrimary(ov), ov.get(0), "정규 없으면 본인 계약(알바) 건이 기준");
		// 기본 계산 과정 글: 정규·수습 첫 달·프리 일할
		same(PayCalc.salariedHow("REGULAR", 4200000, "2026-11", LocalDate.parse("2025-10-13"), null, LocalDate.parse("2026-11-30")), "월 급여 4,200,000 − 식대 200,000 = 4,000,000", "정규 계산 글");
		same(PayCalc.salariedHow("PROBATION", 3000000, "2026-09", LocalDate.parse("2026-09-14"), null, LocalDate.parse("2026-09-30")), "수습급여 2,160,000 × 17/30일 = 1,224,000 (입사 첫 달)", "수습 첫 달 글");
		same(PayCalc.prorateHow(4700000, 6, 30), "(계약단가 4,700,000 ÷ 30일) × 6일 = 940,000", "일할 글");
		Map<String, Object> hr = new HashMap<>(), hd = new HashMap<>();
		hr.put("PAY_YM", "2026-11");
		hr.put("EMP_TYPE_CD", "SPECIAL");
		hr.put("MANUAL_FIELDS", "BASE_AMT");
		hr.put("BASE_AMT", 900000L);
		hd.put("DEPLOY_TYPE", "SPECIAL");
		hd.put("PRJ_NM", "개발2");
		hd.put("COST_PRICE", 4700000L);
		hd.put("WORK_DAYS", 6);
		hd.put("TOTAL_DAYS", 30);
		hd.put("BASE_AMT", 940000L);
		List<String> how = BoPayrollService.baseHow(hr, java.util.Collections.singletonList(hd));
		same(how.get(0), "개발2 · 6/30일 : (계약단가 4,700,000 ÷ 30일) × 6일 = 940,000", "건별 계산 글");
		same(how.get(1), "직접 입력 900,000 (자동 계산이면 940,000)", "수기 글");
		// 계약단가 = 기본 + 수당 전체: 정규 계약단가 3,000,000, 식대 200,000, 연구·운전·자녀 각 200,000 → 기본 2,200,000
		Map<String, Object> ar = new HashMap<>(), ad = new HashMap<>();
		ar.put("PAY_YM", "2026-11");
		ar.put("EMP_TYPE_CD", "REGULAR");
		ar.put("JOIN_DT", "2025-10-13");
		ar.put("RESEARCH_AMT", 200000L);
		ar.put("DRIVE_AMT", 200000L);
		ar.put("CHILD_AMT", 200000L);
		ad.put("DEPLOY_TYPE", "REGULAR");
		ad.put("PRJ_NM", "내부영업");
		ad.put("COST_PRICE", 3000000L);
		ad.put("WORK_DAYS", 30);
		ad.put("TOTAL_DAYS", 30);
		ad.put("BASE_AMT", 2200000L);
		same(BoPayrollService.fixedAllow(ar), 600000L, "고정 수당 합");
		same(BoPayrollService.baseHow(ar, java.util.Collections.singletonList(ad)).get(0),
				"내부영업 · 만근 : 월 급여 3,000,000 − 식대 200,000 = 2,800,000 − 수당(연구비·운전보조·자녀보육·유류비) 600,000 = 2,200,000", "수당까지 뺀 기본 글");
		secret();
		payslip();
		ledger();
		license();
		tax();
		// 퇴사 달 정규 일할(엑셀 나유리 10월), 정규·수습 건 겹침 일수, 내근직은 영업이익 0
		same(PayCalc.leaveMonth(2160000, 12, 31), 836129, "퇴사 달 일할");
		same(PayCalc.overlapDays(LocalDate.parse("2026-06-08"), null, LocalDate.parse("2026-06-08"), LocalDate.parse("2026-09-07"), "2026-06"), 23, "정규·수습 겹침");
		same(PayCalc.overlapDays(LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-10"), LocalDate.parse("2026-06-11"), null, "2026-06"), 0, "안 겹침");
		Map<String, Object> or = new HashMap<>(), od = new HashMap<>();
		or.put("PAY_YM", "2026-10"); or.put("STAFF_SQ", 9); or.put("EMP_TYPE_CD", "REGULAR"); or.put("BASE_AMT", 7800000L);
		od.put("PAY_YM", "2026-10"); od.put("STAFF_SQ", 9); od.put("DEPLOY_TYPE", "REGULAR"); od.put("OFFICE_YN", "Y"); od.put("BASE_AMT", 7800000L);
		Map<String, Object> derived = BoPayrollService.derive(new ArrayList<>(java.util.Collections.singletonList(or)), new ArrayList<>(java.util.Collections.singletonList(od))).get(0);
		same(derived.get("OFFICE") + "|" + derived.get("PROFIT") + "|" + derived.get("PAY_TOTAL"), "true|0|7800000", "내근직은 영업이익에서 빠지고 급여는 그대로");
		contractPay();
		coverCheck();
		// 상여 줄 끝 달: 이 달만 / 매달(끝 없음·끝 달) / N회
		same(PayBonusItemService.endOf("2026-12", "ONCE", "", ""), "2026-12", "상여 이 달만");
		same(PayBonusItemService.endOf("2026-12", "MONTHLY", "", ""), null, "상여 매달 계속");
		same(PayBonusItemService.endOf("2026-12", "MONTHLY", "2027-03", ""), "2027-03", "상여 매달 ~3월");
		same(PayBonusItemService.endOf("2026-12", "COUNT", "", "4"), "2027-03", "상여 4회 = 12~3월");
		paidBonus();
		System.out.println("PayCalcCheck OK");
	}

	/** 이전 상여: 줄 합이 늘 실제 지급액과 같다(상여 줄 → 규칙 회차 → 남은 금액) */
	private static void paidBonus() {
		Map<String, Object> row = new HashMap<>(), item = new HashMap<>(), old = new HashMap<>(), plan = new HashMap<>();
		row.put("PAY_YM", "2026-11"); row.put("AMT", 900000L); row.put("REF_YN", "N");
		item.put("KIND_NM", "교통비"); item.put("AMT", 400000L); item.put("START_YM", "2026-10"); item.put("END_YM", null);
		old.put("KIND_NM", "체제비"); old.put("AMT", 100000L); old.put("START_YM", "2026-09"); old.put("END_YM", "2026-10");
		plan.put("LABEL", "연차수당 3개월"); plan.put("AMT", 500000L); plan.put("YM", "2026-11"); plan.put("OK", true);
		List<Map<String, Object>> items = java.util.Arrays.asList(item, old), plans = java.util.Collections.singletonList(plan);
		same(kinds(PayBonusItemService.paidLines(row, items, plans)), "교통비400000 연차수당 3개월500000 ", "상여 줄 + 규칙 회차, 끝난 줄은 빠짐");
		row.put("AMT", 700000L);
		same(kinds(PayBonusItemService.paidLines(row, items, plans)), "교통비400000 기타300000 ", "규칙과 안 맞으면 남은 금액 한 줄");
		row.put("REF_YN", "Y"); row.put("AMT", 300000L);
		same(kinds(PayBonusItemService.paidLines(row, new ArrayList<>(), new ArrayList<>())), "인재추천300000 ", "퇴사한 추천인 줄");
	}

	private static String kinds(List<Map<String, Object>> lines) {
		StringBuilder b = new StringBuilder();
		lines.forEach(l -> b.append(l.get("KIND_NM")).append(l.get("AMT")).append(' '));
		return b.toString();
	}

	/** 세무서 엑셀: 구역 나누기(정규 + 알바, 업체 몫 빠짐), 수습, 전월 비교(노란색·기타) */
	private static void tax() throws Exception {
		Map<String, Map<String, Object>> staff = new HashMap<>();
		Map<String, Object> s1 = new HashMap<>();
		s1.put("RRN", "900101-1234567");
		s1.put("JOIN_DT", "2026-09-01");
		staff.put("1", s1);
		Map<String, Object> s2 = new HashMap<>();
		s2.put("JOIN_DT", "2025-03-02");
		s2.put("LEAVE_DT", "2026-10-10");
		staff.put("2", s2);
		java.util.function.BiFunction<Long, Long, List<Map<String, Object>>> month = (base1, base2) -> {
			Map<String, Object> r1 = new HashMap<>(), r2 = new HashMap<>(), r3 = new HashMap<>();
			r1.put("STAFF_SQ", 1); r1.put("STAFF_NM", "가"); r1.put("EMP_TYPE_CD", "REGULAR");
			r1.put("BASE_AMT", base1 + 620000L); r1.put("MEAL_AMT", 200000L); r1.put("MUTUAL_AMT", 20000L);
			r1.put("DETAILS", java.util.Arrays.asList(detail("REGULAR", base1, 3000000L), detail("EMP_INS", 620000L, 620000L), detail("ETC_P4H", 880000L, 880000L)));
			r2.put("STAFF_SQ", 2); r2.put("STAFF_NM", "나"); r2.put("EMP_TYPE_CD", "SPECIAL");
			r2.put("BASE_AMT", base2); r2.put("PAY_TOTAL", base2 + 100000L); r2.put("BONUS_AMT", 100000L);
			r2.put("DETAILS", java.util.Collections.singletonList(detail("SPECIAL", base2, 4000000L)));
			r3.put("STAFF_SQ", 3); r3.put("STAFF_NM", "업체만"); r3.put("EMP_TYPE_CD", "EXTERNAL_MCS");
			r3.put("DETAILS", java.util.Collections.singletonList(detail("EXTERNAL_MCS", 5000000L, 5000000L)));
			return java.util.Arrays.asList(r1, r2, r3);
		};
		List<TaxExcel.Line> sep = TaxExcel.lines("2026-09", month.apply(2160000L, 4000000L), staff), oct = TaxExcel.lines("2026-10", month.apply(2160000L, 1290000L), staff);
		same(oct.size(), 3, "업체 몫만 있는 사람은 빠지고 정규+알바는 두 줄");
		TaxExcel.Line reg = oct.get(0), alba = oct.get(1), free = oct.get(2);
		same(reg.sec + "|" + reg.v[TaxExcel.PAY] + "|" + reg.v[2] + "|" + reg.v[4] + "|" + reg.v[TaxExcel.PROB] + "|" + reg.v[TaxExcel.STD], TaxExcel.REG + "|2160000|900101-1234567|9/1|~11/30|" + PayCalc.PROBATION_PAY, "정규 줄: 알바 몫 뺀 기본급·입사일·수습");
		same(alba.sec + "|" + alba.v[TaxExcel.PAY] + "|" + alba.v[TaxExcel.STD], TaxExcel.ALBA + "|620000|620000", "알바 줄");
		same(free.v[TaxExcel.PAY] + "|" + free.v[TaxExcel.STD] + "|" + free.v[TaxExcel.BONUS] + "|" + free.v[TaxExcel.LEAVE], "1290000|4000000|100000|10/10", "프리 줄: 급여는 상여 빼고, 퇴사일");
		TaxExcel.compare(sep, new ArrayList<>());
		TaxExcel.compare(oct, sep);
		same(sep.get(0).added + "|" + sep.get(0).notes, "true|[신규]", "전월에 없으면 신규");
		same(free.yellow[TaxExcel.PAY] + "|" + free.yellow[TaxExcel.STD] + "|" + free.notes, "true|false|[퇴사 10/10]", "바뀐 칸만 노란색, 퇴사는 기타");
		same(reg.yellow[TaxExcel.PAY] + "|" + reg.notes, "false|[]", "그대로면 표시 없음");
		List<Map<String, Object>> months = new ArrayList<>();
		Map<String, Object> mo = new HashMap<>();
		mo.put("YM", "2026-10");
		mo.put("CLOSED", true);
		mo.put("LINES", oct);
		months.add(mo);
		try (org.apache.poi.ss.usermodel.Workbook wb = org.apache.poi.ss.usermodel.WorkbookFactory.create(new java.io.ByteArrayInputStream(TaxExcel.build(months)))) {
			Sheet sh = wb.getSheetAt(0);
			same(sh.getSheetName(), "26년 10월", "시트 이름");
			same(sh.getRow(4).getCell(3).getStringCellValue() + "|" + sh.getRow(4).getCell(18).getStringCellValue(), "가|", "정규 첫 줄 이름(D)·기타(S)");
		}
	}

	private static Map<String, Object> detail(String type, long base, long cost) {
		Map<String, Object> d = new HashMap<>();
		d.put("DEPLOY_TYPE", type);
		d.put("BASE_AMT", base);
		d.put("COST_PRICE", cost);
		return d;
	}

	/** 실제 대장과 같은 칸 배치의 가짜 파일 */
	private static void ledger() throws Exception {
		HSSFWorkbook wb = new HSSFWorkbook();
		Sheet s = wb.createSheet();
		put(s, 0, 7, "2026년 11월분  급여대장");
		put(s, 2, 7, "[귀속:2026년 11월] [지급:2026년 12월 10일]");
		String[] h1 = { "사원번호", "성  명", "기본급", "상여", "식대", "연구개발", "운전보조", "자녀보육", "", "국민연금", "건강보험", "고용보험", "장기요양보험료", "소득세", "지방소득세" };
		String[] h2 = { "입 사 일", "직  급", "", "", "", "", "", "", "", "국민연금정산", "건강보험정산", "고용보험정산", "장기요양정산", "상조회비", "공제합계" };
		String[] h3 = { "퇴 사 일", "부  서", "", "", "", "", "", "", "지급합계", "환급금이자", "", "", "", "", "차인지급액" };
		for (int c = 0; c < h1.length; c++) {
			put(s, 5, c, h1[c]);
			put(s, 6, c, h2[c]);
			put(s, 7, c, h3[c]);
		}
		put(s, 8, 0, "27");
		put(s, 8, 1, "최가상");
		num(s, 8, 2, 4000000);
		num(s, 8, 3, 500000);
		num(s, 8, 4, 200000);
		long[] ded = { 180000, 141800, 42300, 18350, 180000, 18000 };
		for (int i = 0; i < ded.length; i++) {
			num(s, 8, 9 + i, ded[i]);
		}
		num(s, 9, 13, 20000);
		num(s, 9, 14, 600450);
		num(s, 10, 8, 4700000);
		num(s, 10, 14, 4099550);
		PayLedgerParser.Result r = PayLedgerParser.parse(bytes(wb));
		same(r.kind + "/" + r.ym + "/" + r.rows.size(), "PAY/2026-11/1", "급여대장 읽기");
		same(r.rows.get(0).get("MUTUAL_AMT"), 20000L, "상조회비 위치");
		same(r.rows.get(0).get("LTC_AMT"), 18350L, "장기요양 위치");
		num(s, 10, 14, 4099551);
		try {
			PayLedgerParser.parse(bytes(wb));
			throw new AssertionError("합계가 틀린 대장을 받았다");
		} catch (IllegalArgumentException expected) {
			// 합계가 틀리면 파일 전체를 거부한다
		}

		HSSFWorkbook biz = new HSSFWorkbook();
		Sheet b = biz.createSheet();
		String[] b1 = { "NO", "코드", "성   명", "귀속년월", "지급액", "소득세", "예술/특고인 경비", "학자금상환액", "", "영수인" };
		String[] b2 = { "", "", "", "지급년월", "", "지방소득세", "고용보험료", "산재보험료", "차인지급액" };
		for (int c = 0; c < b1.length; c++) {
			put(b, 4, c, b1[c]);
		}
		for (int c = 0; c < b2.length; c++) {
			put(b, 5, c, b2[c]);
		}
		put(b, 6, 0, "1");
		put(b, 6, 1, "900012");
		put(b, 6, 2, "박테스트");
		put(b, 6, 3, "2026.11");
		num(b, 6, 4, 4200000);
		num(b, 6, 5, 126000);
		num(b, 6, 6, 840000);
		put(b, 7, 3, "2026.12");
		num(b, 7, 5, 12600);
		num(b, 7, 6, 33600);
		num(b, 7, 7, 4200);
		num(b, 7, 8, 4023600);
		r = PayLedgerParser.parse(bytes(biz));
		same(r.kind + "/" + r.ym, "BIZ/2026-11", "사업소득대장 읽기");
		same(r.rows.get(0).get("LEDGER_DED"), 176400L, "경비는 공제가 아님");
		same(r.rows.get(0).get("ACC_AMT"), 4200L, "산재 위치");
	}

	private static void license() {
		Map<String, String> m = BizLicenseParser.parse("사 업 자 등 록 증\n(법인사업자)\n등록번호 : 123-45-67890\n법인명(단체명) : 가나시스템 주식회사\n대 표 자 : 홍길동\n개업연월일 : 2015 년 03 월 02 일 법인등록번호 : 110111-1234567\n사업장 소재지 : 서울특별시 예시구 예시로 1, 2층\n본 점 소 재 지 : 서울특별시 예시구 예시로 1\n사업의 종류 : 업태 : 서비스 종목 : 소프트웨어 개발\n");
		same(m.get("BIZ_NO"), "123-45-67890", "등록번호");
		same(m.get("PARTNER_NM"), "가나시스템 주식회사", "법인명");
		same(m.get("CEO_NM"), "홍길동", "대표자");
		same(m.get("OPEN_DT"), "2015-03-02", "개업일");
		same(m.get("ADDR"), "서울특별시 예시구 예시로 1, 2층", "주소");
		same(m.get("BIZ_TYPE"), "서비스", "업태");
		same(m.get("BIZ_ITEM"), "소프트웨어 개발", "종목");
		m = BizLicenseParser.parse("상호: 신규상사\n성명: 김예시 생년월일: 1980년 01월 01일\n");
		same(m.get("PARTNER_NM") + "/" + m.get("CEO_NM"), "신규상사/김예시", "개인사업자");
		// 서류 종류와 통장사본
		same(BizLicenseParser.kindByName("MCS_사업자등록증_2020.pdf"), "LICENSE", "이름-사업자");
		same(BizLicenseParser.kindByName("mcs_logo.png") + BizLicenseParser.kindByName("CI.jpg"), "LOGOLOGO", "이름-로고");
		same(BizLicenseParser.kindByName("도장.png") + BizLicenseParser.kindByName("통장사본.pdf"), "SEALBANK", "이름-직인·통장");
		same(BizLicenseParser.kindByName("scan001.pdf") + "/" + BizLicenseParser.kindByName("circle.png"), "null/null", "이름-모름");
		String bank = "통장사본\n신한은행\n계좌번호 140-012-345678\n예금주 (주)가나시스템\n";
		same(BizLicenseParser.kindByText(bank), "BANK", "글자-통장");
		same(BizLicenseParser.kindByText("사 업 자 등 록 증\n등록번호 : 123-45-67890"), "LICENSE", "글자-사업자");
		same(BizLicenseParser.kindByText("안녕하세요"), "null", "글자-모름");
		Map<String, String> b = BizLicenseParser.bank(bank);
		same(b.get("BANK_NM") + "/" + b.get("ACCOUNT_NO") + "/" + b.get("ACCOUNT_HOLDER"), "신한/140-012-345678/(주)가나시스템", "통장 칸");
	}

	/** 급여명세서 PDF: 한글이 들어가고, 암호 없이는 안 열리고, 생년월일로 열린다. 글꼴에 없는 글자가 있어도 만들어진다 */
	private static void payslip() throws Exception {
		Map<String, Object> slip = new HashMap<>();
		slip.put("TITLE", "9월분 급여명세서");
		slip.put("NAME", "김예시😀");
		slip.put("BIRTH", "1990-01-01");
		slip.put("POSITION", "선임");
		slip.put("JOIN_DT", "2025-03-02");
		slip.put("PAY_DT", "2026-10-15");
		slip.put("DEPT", "개발팀");
		slip.put("PAY", java.util.Arrays.asList(new Object[] { "기본급", 4000000L }, new Object[] { "식대", 200000L }));
		slip.put("DED", java.util.Arrays.asList(new Object[] { "고용보험", 36000L }, new Object[] { "소득세", 120000L }, new Object[] { "지방소득세", 12000L }));
		slip.put("PAY_TOTAL", 4200000L);
		slip.put("DED_TOTAL", 168000L);
		slip.put("NET", 4032000L);
		byte[] locked = PayslipPdf.build(slip, null, null, "19900101");
		try {
			org.apache.pdfbox.pdmodel.PDDocument.load(locked).close();
			throw new AssertionError("암호 없이 명세서가 열렸다");
		} catch (org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException expected) {
			// 생년월일을 넣어야 열린다
		}
		try (org.apache.pdfbox.pdmodel.PDDocument d = org.apache.pdfbox.pdmodel.PDDocument.load(locked, "19900101")) {
			String text = new org.apache.pdfbox.text.PDFTextStripper().getText(d);
			same(text.contains("9월분 급여명세서") && text.contains("4,032,000 원") && text.contains("지방소득세"), true, "명세서 글자");
		}
		try (org.apache.pdfbox.pdmodel.PDDocument d = org.apache.pdfbox.pdmodel.PDDocument.load(PayslipPdf.build(slip, null, null, null))) {
			same(d.isEncrypted(), false, "미리보기는 암호 없음");
		}
		// 메일 문구: 값은 HTML 로 풀리지 않게 넣고, 스크립트·이벤트 속성은 걸러 낸다
		Map<String, String> vars = new HashMap<>();
		vars.put("성명", "<b>김</b>");
		same(PayslipService.fill("<p>{성명} 님</p>", vars, true), "<p>&lt;b&gt;김&lt;/b&gt; 님</p>", "본문 값 이스케이프");
		same(PayslipService.fill("{성명} 명세서", vars, false), "<b>김</b> 명세서", "제목은 글자 그대로");
		same(PayslipService.clean("<p onclick=\"x()\">a</p><script>alert(1)</script><a href=\"javascript:x\">b</a>"), "<p>a</p><a href=\"x\">b</a>", "위험한 HTML 제거");
		String out = System.getProperty("payslip.out");
		if (out != null) {
			java.nio.file.Files.write(java.nio.file.Paths.get(out), PayslipPdf.build(slip, java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("src/main/webapp/resources/img/logo.png")), null, null));
		}
	}

	/** 시크릿: 시크릿 아닌 사람에게는 행을 빼고 요청을 거부, 시크릿 계정에게는 SECRET 표시 */
	private static void secret() {
		java.util.Set<String> staff = new java.util.HashSet<>(java.util.Arrays.asList("7"));
		List<Map<String, Object>> rows = new ArrayList<>(java.util.Arrays.asList(deploy(7, "2026-01-01", null, "WORK"), deploy(8, "2026-01-01", null, "WORK")));
		same(new SecretFilter.View(false, staff).filter(rows).size(), 1, "시크릿 아닌 사람에게 시크릿 행 빠짐");
		rows.add(0, deploy(7, "2026-01-01", null, "WORK"));
		new SecretFilter.View(true, staff).filter(rows);
		same(rows.size() + "/" + rows.get(0).get("SECRET") + "/" + rows.get(1).get("SECRET"), "2/true/null", "시크릿 계정은 다 보고 표시");
		try {
			new SecretFilter.View(false, staff).guard(7);
			throw new AssertionError("숨긴 직원 요청을 받았다");
		} catch (IllegalArgumentException expected) {
			// 없는 것처럼 거부
		}
		new SecretFilter.View(true, staff).guard(7);
	}

	/** 상여: 기준일 + n개월 달성 → 익월, 만근·근속 조건, 사람별 금액, 추천인 */
	private static void bonus() {
		List<Map<String, Object>> bonuses = new ArrayList<>(), applies = new ArrayList<>(), deploys = new ArrayList<>();
		bonuses.add(item(1, "1년 근속상여", "JOIN", "SELF", "12:FULL:500000", "Y"));
		bonuses.add(item(2, "연차수당", "JOIN_OR_CONTRACT", "SELF", "3:FULL:500000,6:FULL:500000", "N"));
		bonuses.add(item(3, "인재추천", "CONTRACT", "REFERRER", "0:NONE:100000,3:TENURE:200000", "N"));
		// 1번 정규: 입사 2025-10-13. 2번 프리: 2026-03-02 시작, 2026-05-10~05-19 공백. 3번은 1번이 추천
		Map<String, Object> d1 = deploy(1, "2025-10-13", null, "WORK");
		d1.put("JOIN_DT", "2025-10-13");
		d1.put("EMP_TYPE_CD", "REGULAR");
		Map<String, Object> d2 = deploy(2, "2026-03-02", "2026-05-09", "WORK"), d2b = deploy(2, "2026-05-20", null, "WORK");
		d2.put("EMP_TYPE_CD", "SPECIAL");
		d2b.put("EMP_TYPE_CD", "SPECIAL");
		Map<String, Object> d3 = deploy(3, "2026-09-01", null, "WORK");
		d3.put("EMP_TYPE_CD", "SPECIAL");
		d3.put("STAFF_NM", "가나다");
		deploys.addAll(java.util.Arrays.asList(d1, d2, d2b, d3));
		applies.add(apply(1, 1, 800000L, null));
		applies.add(apply(2, 2, null, null));
		applies.add(apply(3, 3, null, 1));
		Map<String, List<Map<String, Object>>> by = BonusCalc.byRecipient(BonusCalc.plans(bonuses, applies, deploys));
		same(BonusCalc.sumFor(by.get("1"), "2026-11"), 800000L, "1년 근속 2026-11, 사람별 금액");
		same(BonusCalc.sumFor(by.get("2"), "2026-07"), 0L, "공백이 있으면 3개월 만근 미달");
		same(by.get("2").get(0).get("WHY"), "만근 미달: 2026-05 근무 21/31일", "만근 미달 이유");
		same(BonusCalc.sumFor(by.get("1"), "2026-10"), 100000L, "추천 계약 시 → 추천인 익월");
		same(BonusCalc.sumFor(by.get("1"), "2027-01"), 200000L, "추천 3개월 근속");
		same(by.get("1").get(1).get("LABEL"), "인재추천 1개월 (가나다)", "추천 항목 이름(계약 시 회차는 화면 용어대로 1개월)");
		bonuses.get(0).put("USE_YN", "N");
		same(BonusCalc.byRecipient(BonusCalc.plans(bonuses, applies, deploys)).get("1").size(), 2, "사용 끈 항목은 빠짐");
		try {
			BonusCalc.steps("3:FULL:abc");
			throw new AssertionError("틀린 단계를 받았다");
		} catch (IllegalArgumentException expected) {
			// 저장 전에 막는다
		}
	}

	private static Map<String, Object> item(int sq, String nm, String base, String target, String steps, String per) {
		Map<String, Object> m = new HashMap<>();
		m.put("BONUS_SQ", sq);
		m.put("BONUS_NM", nm);
		m.put("BASE_CD", base);
		m.put("TARGET_CD", target);
		m.put("STEPS", steps);
		m.put("PER_AMT_YN", per);
		m.put("USE_YN", "Y");
		return m;
	}

	private static Map<String, Object> apply(int bonus, int staff, Long amt, Integer referrer) {
		Map<String, Object> m = new HashMap<>();
		m.put("BONUS_SQ", bonus);
		m.put("STAFF_SQ", staff);
		m.put("AMT", amt);
		m.put("REFERRER_SQ", referrer);
		return m;
	}

	private static Map<String, Object> deploy(int staff, String start, String end, String status) {
		Map<String, Object> m = new HashMap<>();
		m.put("STAFF_SQ", staff);
		m.put("START_DT", start);
		m.put("END_DT", end);
		m.put("STATUS_CD", status);
		return m;
	}

	private static void put(Sheet s, int r, int c, String v) {
		Row row = s.getRow(r) == null ? s.createRow(r) : s.getRow(r);
		row.createCell(c).setCellValue(v);
	}

	private static void num(Sheet s, int r, int c, double v) {
		Row row = s.getRow(r) == null ? s.createRow(r) : s.getRow(r);
		row.createCell(c).setCellValue(v);
	}

	private static byte[] bytes(HSSFWorkbook wb) throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		wb.write(out);
		return out.toByteArray();
	}

	private static Map<String, Object> dep(String type, String s, String e) {
		Map<String, Object> d = new HashMap<>();
		d.put("EMP_TYPE_CD", type); d.put("START_DT", s); d.put("END_DT", e);
		return d;
	}

	/** 근무일수: 정규·수습 건이 그 달에 걸친 날(겹치면 한 번), 나머지 형태는 안 셈 */
	private static void coverCheck() {
		same(BoPayrollService.coverDays(java.util.Arrays.asList(dep("REGULAR", "2026-10-19", null)), "EMP_TYPE_CD", "2026-10"), 13, "10/19 복직 = 13일(오민형)");
		same(BoPayrollService.coverDays(java.util.Arrays.asList(dep("REGULAR", "2026-06-24", "2026-10-08"), dep("REGULAR", "2026-10-09", "2026-10-11"), dep("REGULAR", "2026-10-12", null)), "EMP_TYPE_CD", "2026-10"), 31, "이어진 건은 만근(김성재)");
		same(BoPayrollService.coverDays(java.util.Arrays.asList(dep("REGULAR", "2026-10-13", null), dep("PROBATION", "2026-10-13", "2027-01-12"), dep("ETC_P4H", "2026-10-01", null)), "EMP_TYPE_CD", "2026-10"), 19, "정규·수습 겹침은 한 번, P4H 는 안 셈");
		same(PayCalc.leaveMonth(5000000, 13, 31), 2096774L, "5,000,000 × 13/31 (엑셀 오민형 10월)");
		same(PayCalc.dayRound(2550000, 40, 60), 1700000L, "무급 10일/30일: 기본급 일할(백바울 11월)"); same(PayCalc.dayRound(200000, 40, 60), 133333L, "무급 10일/30일: 식대 일할");
		// 출산휴가 나라 청구(12/4): 백바울 배우자 출산휴가 10월 평일 5일 + 11월 15일, 통상임금 275만 → 상한 220만
		same(PayCalc.birthClaim(true, 2750000, 5, 15)[1], 1263160L, "배우자 출산휴가 11월 청구 = 급여대장 차액");
		same(PayCalc.birthClaim(true, 2750000, 0, 5)[1], 421060L, "배우자 출산휴가 10월 청구");
		same(PayCalc.birthClaim(true, 2750000, 15, 10)[0], 5L, "배우자 누적 20일 넘으면 남은 날만");
		same(PayCalc.birthClaim(false, 2750000, 0, 30)[1], 2200000L, "본인 출산휴가 30일 = 상한");
		same(PayCalc.birthClaim(false, 1800000, 80, 20)[1], 600000L, "본인 누적 90일까지, 상한 아래면 통상임금");
		same((long) com.eep.bo.staff.service.StaffVacationService.count(java.time.LocalDate.of(2026, 11, 1), java.time.LocalDate.of(2026, 11, 20), true), 15L, "11/1~11/20 평일 15일");
		same(PayCalc.salaried("PROBATION", 2166000, "2026-10", LocalDate.parse("2026-10-28"), LocalDate.parse("2027-01-27"), LocalDate.parse("2026-10-31"))[0], 278710L, "김시은 10월 216만 × 4/31 = 278,709.68 → 반올림 278,710(엑셀)");
		same(BoPayrollService.probSplit("PROBATION", "2026-10-13", null, java.time.YearMonth.parse("2026-10")), true, "수습 입사 달은 수습 식");
		same(BoPayrollService.probSplit("REGULAR", "2026-10-13", null, java.time.YearMonth.parse("2026-10")), false, "정규는 근무일수 일할");
		same(BoPayrollService.probSplit("PROBATION", "2026-09-01", "2026-10-19", java.time.YearMonth.parse("2026-10")), false, "수습해제 달은 수습 식 아님(정규, 근무일수 일할만)");
	}

	/** 인사카드 계약의 그 달 월 급여·구성(이슬이: 시작 6,000,000, 26.08 6,600,000 연구·자녀·식대 20만) */
	private static void contractPay() {
		Map<String, Object> c = new HashMap<>(), g = new HashMap<>(), mid = new HashMap<>();
		c.put("APPLY_DT", "0000-00-00"); c.put("MONTH_AMT", 6000000L);
		g.put("APPLY_DT", "2026-08-01"); g.put("MONTH_AMT", 6600000L); g.put("MEAL_AMT", 200000L); g.put("RESEARCH_AMT", 200000L); g.put("DRIVE_AMT", 0L); g.put("CHILD_AMT", 200000L); g.put("FUEL_AMT", 0L);
		List<Map<String, Object>> rows = new ArrayList<>(java.util.Arrays.asList(c, g));
		same(java.util.Arrays.toString(com.eep.bo.staff.service.StaffContractService.effective(rows, "2026-07-01", 31)), "[6000000, -1, -1, -1, -1, -1]", "변경 전 달은 시작 금액, 구성 모름");
		same(java.util.Arrays.toString(com.eep.bo.staff.service.StaffContractService.effective(rows, "2026-10-01", 31)), "[6600000, 200000, 200000, 0, 200000, 0]", "변경 뒤 달은 새 금액·구성");
		// 달 중간(11/16) 6,930,000 으로: 15일 × 6,600,000/30 + 15일 × 6,930,000/30
		mid.put("APPLY_DT", "2026-11-16"); mid.put("MONTH_AMT", 6930000L);
		rows.add(mid);
		same(com.eep.bo.staff.service.StaffContractService.effective(rows, "2026-11-01", 30)[0], 6600000L * 15 / 30 + 6930000L * 15 / 30, "달 중간 변경은 날짜로 나눔");
		Map<String, Object> p = new HashMap<>();
		p.put("CHILD_AMT", "250000");
		boolean blocked = false;
		try { com.eep.bo.staff.service.StaffContractService.allows(p, 6000000L); } catch (IllegalArgumentException e) { blocked = true; }
		same(blocked, true, "비과세 한도 넘으면 막음");
		p.put("CHILD_AMT", "0"); p.put("DRIVE_AMT", "150000"); p.put("FUEL_AMT", "100000");
		blocked = false;
		try { com.eep.bo.staff.service.StaffContractService.allows(p, 6000000L); } catch (IllegalArgumentException e) { blocked = true; }
		same(blocked, true, "운전보조 + 유류비 합 한도");
	}

	private static void same(Object actual, Object expected, String what) {
		if (!String.valueOf(expected).equals(String.valueOf(actual))) {
			throw new AssertionError(what + ": " + actual + " (기대 " + expected + ")");
		}
	}
}
