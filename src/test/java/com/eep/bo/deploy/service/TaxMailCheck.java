package com.eep.bo.deploy.service;

import java.util.ArrayList;
import java.util.List;

/**
 * 세무서 메일 본문 조각(입사자·퇴사자 표, 특이사항, 주민번호 가림). 프로젝트에 JUnit 이 없어 main 으로 확인한다. 이름·번호는 모두 가짜 값이다.
 * 실행: java -cp "target/classes;target/test-classes" com.eep.bo.deploy.service.TaxMailCheck
 */
public class TaxMailCheck {

	public static void main(String[] args) {
		same(PayslipService.maskRrn("900101-2345678"), "900101-2******", "주민번호 뒷자리 가림");
		same(PayslipService.maskRrn("9001012345678"), "900101-2******", "줄표 없는 주민번호");
		same(PayslipService.maskRrn(""), "", "주민번호 없음");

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
		ok(!in.contains("2345678") && !in.contains("1234567"), "본문에 주민번호 뒷자리가 없다");
		ok(in.contains("background:#ffff00") && !in.contains("#ff0000"), "입사자는 노랑");
		String out = PayslipService.peopleTable("퇴사자", ls.subList(0, 1), false);
		ok(out.contains("background:#ff0000") && !out.contains("#ffff00"), "퇴사자는 빨강");
		same(out.split("<table").length - 1, 1, "계약직만 있으면 표 1개");
		System.out.println("TaxMailCheck OK");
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
