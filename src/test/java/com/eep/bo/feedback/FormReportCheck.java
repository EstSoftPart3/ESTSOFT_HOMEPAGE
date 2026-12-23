package com.eep.bo.feedback;

/** 못 읽은 문서 피드백 묶기 자체 검사. 실행: java -cp target/classes;target/test-classes com.eep.bo.feedback.FormReportCheck */
public class FormReportCheck {
	static void check(boolean ok, String label) { if (!ok) throw new AssertionError(label); }

	public static void main(String[] a) {
		String head = FormReport.head("면접 이력서", "학력"), u = "/admin/hr/openInterviewList.do?INTV_SQ=";
		String one = FormReport.merge(null, head, u + "475"), two = FormReport.merge(one, head, u + "47");
		check(one.equals(head + "\n" + u + "475"), "첫 등록");
		check(two.equals(one + "\n" + u + "47"), "번호가 앞부분만 같은 다른 사람은 이어 붙인다");
		check(FormReport.merge(two, head, u + "475") == null && FormReport.merge(two, head, u + "47") == null, "같은 사람은 두 번 붙지 않는다");
		check(FormReport.merge(head + u + "475 에서 볼 수 있습니다.", head, u + "475") == null, "예전 글 모양");
		String none = FormReport.merge(null, head, null);
		check(none.endsWith("올린 사람에게 받아야 합니다.") && FormReport.merge(none, head, null) == null, "주소가 없는 문서");
		check(!FormReport.head("면접 이력서", "학력, 경력").startsWith(head), "이유가 다르면 다른 건");
		System.out.println("OK");
	}
}