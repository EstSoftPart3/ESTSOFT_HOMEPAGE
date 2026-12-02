package com.eep.bo.deploy.service;

import java.util.ArrayList;
import java.util.List;

/**
 * 세무서 메일 본문 조각(입사자·퇴사자 표, 특이사항, 주민번호 모양). 프로젝트에 JUnit 이 없어 main 으로 확인한다. 이름·번호는 모두 가짜 값이다.
 * 실행: java -cp "target/classes;target/test-classes" com.eep.bo.deploy.service.TaxMailCheck
 */
public class TaxMailCheck {

	public static void main(String[] args) {
		same(PayslipService.rrnText("900101-2345678"), "900101-2345678", "주민번호 전체");
		same(PayslipService.rrnText("9001012345678"), "900101-2345678", "줄표 없는 주민번호도 같은 모양으로");
		same(PayslipService.rrnText(""), "", "주민번호 없음");

		same(PayslipService.noteHtml(" \n\n"), "", "빈 특이사항은 제목째로 빠진다");
		String note = PayslipService.noteHtml("1. 김예시 무급 휴가\n\n박예시 <출산>휴가\n3) 끝");
		ok(note.contains("1. 김예시 무급 휴가<br>2. 박예시 &lt;출산&gt;휴가<br>3. 끝<br>"), "번호 다시 매김·빈 줄 제거·꺾쇠 막기: " + note);

		List<TaxExcel.Line> ls = new ArrayList<>();
		ls.add(line(TaxExcel.FREE, 2, "이예시", "940312-1234567", "계약직", "11/1", null));
		ls.add(line(TaxExcel.REG, 1, "김예시", "900101-2345678", "정규직", "11/28", null));
		same(PayslipService.peopleTable("입사자", new ArrayList<>(), true), "", "입사자 없으면 빈 값");
		String in = PayslipService.peopleTable("입사자", ls, true);
		ok(in.startsWith("<div>* 입사자</div><table"), "제목 다음에 표");
		ok(in.indexOf("김예시") < in.indexOf("이예시"), "정규직 표가 계약직 표보다 먼저");
		same(in.split("<table").length - 1, 2, "정규직·계약직 표 2개");
		ok(in.contains("900101-2345678") && in.contains("940312-1234567"), "본문 표에 주민번호 전체가 들어간다");
		ok(in.contains("background:#ffff00") && !in.contains("#ff0000"), "입사자는 노랑");
		String out = PayslipService.peopleTable("퇴사자", ls.subList(0, 1), false);
		ok(out.contains("background:#ff0000") && !out.contains("#ffff00"), "퇴사자는 빨강");
		same(out.split("<table").length - 1, 1, "계약직만 있으면 표 1개");

		// 기타 칸의 휴직·무급 휴가: 이어진 것은 처음부터 끝까지, 같은 종류는 합치고, 유급 휴가는 적지 않는다
		List<java.util.Map<String, Object>> vs = new ArrayList<>();
		vs.add(vac("2026-10-23", "2026-10-23", "ANNUAL", "Y"));
		vs.add(vac("2026-10-26", "2026-10-31", "MATERNITY", "Y"));
		vs.add(vac("2026-11-01", "2026-11-20", "MATERNITY", "N"));
		vs.add(vac("2026-11-21", "2027-05-22", "PARENTAL", "N"));
		String want = "출산휴가(261026~261120),육아휴직(261121~270522)";
		same(PayslipService.leaveNote(vs, java.time.YearMonth.parse("2026-10")), want, "10월: 이어진 휴직을 끝까지");
		same(PayslipService.leaveNote(vs, java.time.YearMonth.parse("2026-11")), want, "11월: 처음부터");
		same(PayslipService.leaveNote(vs, java.time.YearMonth.parse("2026-09")), "", "시작 전 달에는 없다");
		same(PayslipService.leaveNote(vs, java.time.YearMonth.parse("2027-06")), "", "끝난 다음 달에는 없다");
		List<java.util.Map<String, Object>> v2 = new ArrayList<>();
		v2.add(vac("2026-05-01", "2026-10-18", "LEAVE", "N"));
		v2.add(vac("2026-11-03", "2026-11-04", "PERSONAL", "N"));
		v2.add(vac("2026-11-10", null, "LEAVE", "N"));
		same(PayslipService.leaveNote(v2, java.time.YearMonth.parse("2026-10")), "무급휴직(260501~261018)", "10월: 끝난 휴직만");
		same(PayslipService.leaveNote(v2, java.time.YearMonth.parse("2026-11")), "무급 개인사유(261103~261104),무급휴직(261110~)", "11월: 무급 휴가와 끝이 없는 휴직");

		// 엑셀 줄: 시크릿 먼저·입사일 순, 수습해제는 해제 달에만, 기본급이 바뀌어도 기타에 적지 않는다
		java.util.Map<String, java.util.Map<String, Object>> staff = new java.util.HashMap<>();
		List<java.util.Map<String, Object>> rows = new ArrayList<>();
		rows.add(pay(staff, 1, "늦은입사", "2026-09-01", "2026-10-31", false));
		rows.add(pay(staff, 2, "이른입사", "2026-07-20", "2026-10-19", false));
		rows.add(pay(staff, 3, "시크릿", "2026-08-01", null, true));
		rows.add(pay(staff, 4, "작년입사", "2025-04-07", null, false));
		List<TaxExcel.Line> oct = TaxExcel.lines("2026-10", rows, staff), nov = TaxExcel.lines("2026-11", rows, staff);
		same(names(nov), "시크릿,작년입사,이른입사,늦은입사", "시크릿 먼저, 그다음 입사일 순");
		same(noteOf(oct, "이른입사"), "수습해제", "10/19 까지 수습 → 10월에 수습해제");
		same(noteOf(nov, "이른입사"), "", "다음 달에는 없다");
		same(noteOf(oct, "늦은입사"), "", "10/31 까지 수습 → 10월에는 없다");
		same(noteOf(nov, "늦은입사"), "수습해제", "11월에 수습해제");
		same(nov.get(2).v[4], "7/20", "올해 입사한 정규직은 입사일이 있다");
		same(nov.get(1).v[4], "4/7", "그 전 해 입사도 월/일로 통일");
		// 퇴사자 줄은 이름부터 기타까지 빨간 바탕, 번호 칸과 다른 사람 줄은 그대로
		staff.get("4").put("LEAVE_DT", "2026-11-10");
		java.util.Map<String, Object> mo = new java.util.HashMap<>();
		mo.put("YM", "2026-11");
		mo.put("CLOSED", true);
		mo.put("LINES", TaxExcel.lines("2026-11", rows, staff));
		try (org.apache.poi.xssf.usermodel.XSSFWorkbook wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(TaxExcel.build(java.util.Arrays.asList(mo))))) {
			short redIdx = org.apache.poi.ss.usermodel.IndexedColors.RED.getIndex();
			int reds = 0;
			for (org.apache.poi.ss.usermodel.Row row : wb.getSheetAt(0)) {
				org.apache.poi.ss.usermodel.Cell nm = row.getCell(3);
				if (nm == null || nm.getCellTypeEnum() != org.apache.poi.ss.usermodel.CellType.STRING) continue;
				boolean left = "작년입사".equals(nm.getStringCellValue());
				for (int c = 2; c <= 18; c++) {
					org.apache.poi.ss.usermodel.Cell cell = row.getCell(c);
					boolean red = cell != null && cell.getCellStyle().getFillForegroundColor() == redIdx;
					ok(red == (left && c >= 3), nm.getStringCellValue() + " 줄 " + c + "번 칸 빨강 여부");
					if (red) reds++;
				}
			}
			same(reds, 16, "퇴사자 한 줄의 이름~기타 16칸");
		} catch (java.io.IOException e) {
			throw new AssertionError(e);
		}
		staff.get("4").remove("LEAVE_DT");
		rows.get(3).put("BASE_AMT", 9999999L);
		List<TaxExcel.Line> nov2 = TaxExcel.lines("2026-11", rows, staff);
		TaxExcel.compare(nov2, oct);
		same(noteOf(nov2, "작년입사"), "", "기본급이 바뀌어도 기타에 적지 않는다");
		ok(nov2.get(1).yellow[TaxExcel.PAY], "바뀐 기본급 칸은 노란색");
		System.out.println("TaxMailCheck OK");
	}

	private static java.util.Map<String, Object> vac(String s, String e, String cd, String paid) {
		java.util.Map<String, Object> v = new java.util.HashMap<>();
		v.put("START_DT", s);
		v.put("END_DT", e);
		v.put("VAC_CD", cd);
		v.put("PAID_YN", paid);
		return v;
	}

	private static java.util.Map<String, Object> pay(java.util.Map<String, java.util.Map<String, Object>> staff, int sq, String name, String join, String probEnd, boolean secret) {
		java.util.Map<String, Object> s = new java.util.HashMap<>(), r = new java.util.HashMap<>(), d = new java.util.HashMap<>();
		s.put("JOIN_DT", join);
		s.put("RRN", "900101-2345678");
		staff.put(String.valueOf(sq), s);
		d.put("DEPLOY_TYPE", "REGULAR");
		d.put("BASE_AMT", 3000000L);
		d.put("PROB_END_DT", probEnd);
		r.put("STAFF_SQ", sq);
		r.put("STAFF_NM", name);
		r.put("EMP_TYPE_CD", "REGULAR");
		r.put("BASE_AMT", 3000000L);
		r.put("DETAILS", java.util.Arrays.asList(d));
		if (secret) {
			r.put("SECRET", true);
		}
		return r;
	}

	private static String names(List<TaxExcel.Line> ls) {
		StringBuilder b = new StringBuilder();
		for (TaxExcel.Line l : ls) {
			b.append(b.length() > 0 ? "," : "").append(l.v[1]);
		}
		return b.toString();
	}

	private static String noteOf(List<TaxExcel.Line> ls, String name) {
		for (TaxExcel.Line l : ls) {
			if (name.equals(l.v[1])) {
				return String.join(",", l.notes);
			}
		}
		throw new AssertionError(name + " 줄이 없다");
	}

	private static TaxExcel.Line line(String sec, int sq, String name, String rrn, String type, String join, String leave) {
		TaxExcel.Line l = new TaxExcel.Line(sec, sq);
		l.v[1] = name;
		l.v[2] = rrn;
		l.v[3] = type;
		l.v[4] = join;
		l.v[TaxExcel.LEAVE] = leave;
		return l;
	}

	private static void same(Object a, Object b, String what) {
		ok(String.valueOf(a).equals(String.valueOf(b)), what + " (" + a + " ≠ " + b + ")");
	}

	private static void ok(boolean cond, String what) {
		if (!cond) {
			throw new AssertionError(what);
		}
	}
}
