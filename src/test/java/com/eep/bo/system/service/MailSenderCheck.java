package com.eep.bo.system.service;

/**
 * 각 화면 ⚙ 보내는 메일 설정의 계정 고르기 권한. 프로젝트에 JUnit 이 없어 main 으로 확인한다.
 * 실행: java -cp "target/classes;target/test-classes" com.eep.bo.system.service.MailSenderCheck
 */
public class MailSenderCheck {

	public static void main(String[] args) {
		ok(MailConfService.canPick(true, "3", ""), "슈퍼관리자는 본인 계정이 없어도 아무 계정");
		ok(MailConfService.canPick(true, "2", "4"), "슈퍼관리자는 남의 계정도");
		ok(MailConfService.canPick(false, "4", "4"), "일반 관리자는 본인 계정");
		ok(!MailConfService.canPick(false, "2", "4"), "일반 관리자는 남의 계정 안 됨");
		ok(!MailConfService.canPick(false, "", ""), "본인 계정 없고 빈 값으로 보내도 안 됨");
		ok(!MailConfService.canPick(false, "4", ""), "본인 계정 없으면 아무 계정도 안 됨");
		ok(MailConfService.ccList(" a@x.com; b@y.co.kr  a@x.com,").equals("a@x.com, b@y.co.kr"), "참조: 구분자 섞여도 정리·중복 제거");
		ok(MailConfService.ccList("  ").isEmpty(), "참조 비우면 없음");
		try { MailConfService.ccList("a@x.com, 이상한값"); throw new AssertionError("잘못된 참조 주소가 통과"); } catch (IllegalArgumentException expected) {}
		System.out.println("MailSenderCheck OK");
	}

	private static void ok(boolean v, String what) {
		if (!v) throw new AssertionError(what);
	}
}
