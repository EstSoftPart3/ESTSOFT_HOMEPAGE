package com.eep.bo.batch.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 프로젝트에 JUnit 이 없어 main 으로 확인한다. 이름·번호는 가짜이고, 제목 형식은 실제 인터뷰 일정에서 본 변형들이다.
 * 실행: java -cp "target/classes;target/test-classes" com.eep.bo.batch.service.InterviewCalendarParserCheck
 */
public class InterviewCalendarParserCheck {

	private static Map<String, Object> intv(String sq, String name, String phone, String date) {
		Map<String, Object> r = new java.util.HashMap<>();
		r.put("SQ", sq); r.put("APLY_NM", name); r.put("PHONE", phone); r.put("INTV_DT", date);
		return r;
	}

	private static String match(List<Map<String, Object>> rows, String name, String phone, String date) {
		Map<String, Object> hit = InterviewCalendarParser.matchIntv(rows, intv(null, name, phone, null), date);
		return hit == null ? null : (String) hit.get("SQ");
	}

	private static void matches() {
		List<Map<String, Object>> rows = java.util.Arrays.asList(intv("1", "홍길동", "010-1111-2222", "2026-03-04"), intv("2", "홍길동", "010-3333-4444", "2026-03-04"),
				intv("3", "김가상", null, "2026-03-05"), intv("4", "이가상", "01055556666", "2026-03-06"), intv("5", "박가상", "010-7777-8888", "2026-03-06"), intv("6", "박가상", "010-7777-8888", "2026-04-06"));
		same(match(rows, "홍길동", "010-3333-4444", "2026-03-04"), "2", "같은 날 같은 이름은 휴대폰으로");
		same(match(rows, "홍길동", null, "2026-03-04"), null, "휴대폰 없이 둘이면 안 고름");
		same(match(rows, "김가상", "010-1111-2222", "2026-03-05"), "3", "휴대폰이 비면 이름·날짜로");
		same(match(rows, "김가상", "010-1111-2222", "2026-03-09"), null, "휴대폰이 비고 날짜가 다르면 안 고름");
		same(match(rows, "이가상", "010-5555-6666", "2026-03-09"), "4", "날짜가 바뀌어도 이름·휴대폰이 같으면");
		same(match(rows, "이가상", "010-9999-0000", "2026-03-06"), "4", "그날 그 이름이 한 명이면 휴대폰이 달라도(잘못 적은 번호)");
		same(match(rows, "이가상", "010-9999-0000", "2026-03-09"), null, "날짜도 휴대폰도 다르면 다른 사람");
		same(match(rows, "홍길동", "010-9999-0000", "2026-03-04"), null, "둘인데 휴대폰이 다 다르면 안 고름");
		same((String) InterviewCalendarParser.matchIntv(rows, title("[백]신입-김가상(사람인_공고/신입/010-1111-2222/불합격)"), "2026-03-05").get("SQ"), "3", "[백]신입-이름");
		same(match(rows, "박가상", "010-7777-8888", "2026-04-06"), "6", "두 번 본 사람은 날짜로");
		same(match(rows, "박가상", "010-7777-8888", "2026-05-01"), null, "두 번 본 사람인데 날짜가 다르면 안 고름");
	}

	public static void main(String[] args) {
		matches();
		Map<String, Object> r = title("[신입]홍길동(사람인_공고/010-1111-2222)");
		eq(r, "APLY_NM", "홍길동");
		eq(r, "PHONE", "010-1111-2222");
		eq(r, "APLY_ROUTE", "SARAMIN");
		eq(r, "APLY_TARGET", "이에스티");
		eq(r, "CAREER", "신입");
		eq(r, "ATTEND_ST", null);

		r = title("[취소][신입]홍길동(사람인_농협은행/010-1111-2222)");
		eq(r, "ATTEND_ST", "CANCEL");
		eq(r, "APLY_TARGET", "농협은행");

		r = title("[경력재지원]-홍길동(6년4개월/잡코리아_농협은행/010-1111-2222)");
		eq(r, "APLY_NM", "홍길동");
		eq(r, "CAREER", "경력 6년4개월");
		eq(r, "APLY_ROUTE", "JOBKOREA");

		r = title("[경력]면접-홍길동(새마을은행계정계/010-1111-2222)");
		eq(r, "APLY_NM", "홍길동");
		eq(r, "APLY_ROUTE", null);
		eq(r, "APLY_TARGET", "새마을은행계정계");

		r = title("[경력]홍길동(사람인_삼성이커머스/010-1111-2222/노쇼)");
		eq(r, "ATTEND_ST", "ABSENT");

		r = title("[불참][신입]홍길동(사람인_공고/010-1111-2222)");
		eq(r, "ATTEND_ST", "ABSENT");

		r = title("[합격][신입]홍길동(사람인_공고/010-1111-2222)");
		eq(r, "RESULT_ST", "PASS");

		r = title("[합격/프리/통보대기/*]면접-홍길동(사람인_공고/신입/ 010-1111-2222)");
		eq(r, "APLY_NM", "홍길동");
		eq(r, "CAREER", "신입");
		eq(r, "PHONE", "010-1111-2222");

		// 괄호 없이 '/' 로 이어 쓴 제목
		r = title("[신입]홍길동/사람인_공고/010-1111-2222");
		eq(r, "APLY_NM", "홍길동");
		eq(r, "PHONE", "010-1111-2222");
		eq(r, "APLY_ROUTE", "SARAMIN");
		eq(r, "CAREER", "신입");
		eq(title("[신입]홍길동/사람인_공고"), "PHONE", null); // 전화번호가 없어도 태그가 있으면 넣는다

		// 실제로 들어온 짝 없는 닫는 괄호, 여는 괄호만 있는 경우
		r = title("[신입]홍길동/사람인_공고/010-1111-2222)");
		eq(r, "APLY_NM", "홍길동");
		eq(r, "PHONE", "010-1111-2222");
		r = title("[신입]홍길동(사람인_공고/010-1111-2222");
		eq(r, "PHONE", "010-1111-2222");
		eq(r, "APLY_TARGET", "이에스티");

		// 손으로 쓴 제목의 오타들: 모두 홍길동, 010-1111-2222, 신입으로 읽혀야 한다
		for (String typo : new String[] {
				"[신입-홍길동(사람인_공고/010-1111-2222)",     // 닫는 대괄호 대신 '-' (실제 사례)
				"[신입-홍길동(사람인_공고/010-1111-2222",      // 거기에 닫는 괄호도 빠짐 (실제 사례)
				"[신입 홍길동(사람인_공고/010-1111-2222)",     // 닫는 대괄호 대신 공백
				"신입]홍길동(사람인_공고/010-1111-2222)",      // 여는 대괄호 빠짐
				"(신입)홍길동(사람인_공고/010-1111-2222)",     // 대괄호 대신 괄호
				"【신입】홍길동（사람인_공고／010-1111-2222）", // 전각 기호
				"[신입] 홍길동 (사람인_공고/010 1111 2222)",   // 띄어쓰기, 번호 공백 구분
				"[신입]홍길동(사람인_공고/010.1111.2222)",     // 번호 점 구분
				"[신입]홍길동(사람인_공고/01011112222)" }) {     // 번호 붙여 씀
			r = title(typo);
			eq(r, "APLY_NM", "홍길동");
			eq(r, "PHONE", "010-1111-2222");
			eq(r, "CAREER", "신입");
		}
		r = title("[신입,취소]홍길동(사람인_공고/010-1111-2222)");
		eq(r, "ATTEND_ST", "CANCEL");
		// 경력 면접도 가져온다. 실제 사례처럼 전화번호가 없어도 태그·경로가 있으면 넣는다
		r = title("[경력-홍길동(잡코리아_클라우드인프라/)");
		eq(r, "APLY_NM", "홍길동");
		eq(r, "PHONE", null);
		eq(r, "HIRE_CD", "EXP");
		eq(r, "CAREER", "경력");
		eq(r, "APLY_ROUTE", "JOBKOREA");
		eq(r, "APLY_TARGET", "클라우드인프라");
		r = title("[경력 7년]홍길동(잡코리아_DBA/010-1111-2222)");
		eq(r, "CAREER", "경력 7년");
		eq(r, "HIRE_CD", "EXP");
		r = title("[경력] 면접 홍길동님(사람인_공고/010-1111-2222)");
		eq(r, "APLY_NM", "홍길동");
		eq(r, "HIRE_CD", "EXP");
		r = title("[경력재지원]:홍길동(6년4개월/잡코리아_농협은행)");
		eq(r, "APLY_NM", "홍길동");
		eq(r, "CAREER", "경력 6년4개월");
		r = title("홍길동(잡코리아_DBA)");
		eq(r, "HIRE_CD", "NEW");
		eq(r, "CAREER", null);
		eq(r, "APLY_ROUTE", "JOBKOREA");
		eq(title("[신입]홍길동(사람인_공고/010-1111-2222)"), "HIRE_CD", "NEW");
		// 면접 표시가 하나도 없는 일반 일정은 넣지 않는다
		check(InterviewCalendarParser.parseTitle("모집(중급1,고급 2) - LG화학") == null, "모집 일정");
		check(InterviewCalendarParser.parseTitle("인터뷰 - 곽진아(kt gis)") == null, "다른 인터뷰 일정");
		check(InterviewCalendarParser.parseTitle("방문 - 한강희(재계약서)") == null, "방문 일정");
		check(InterviewCalendarParser.parseTitle("홍길동(재계약서)") == null, "표시 없는 이름(괄호)");

		// 추천인 표기(실제 사례: [경력]이름(누구 추천/번호))
		r = title("[경력]홍길동(김철수 추천/010-1111-2222)");
		eq(r, "APLY_ROUTE", "REFERRAL");
		eq(r, "REFERRER", "김철수");
		eq(r, "APLY_TARGET", "이에스티");
		eq(r, "HIRE_CD", "EXP");
		eq(title("[신입]홍길동(김철수_추천)"), "REFERRER", "김철수");
		eq(title("[신입]홍길동(추천/010-1111-2222)"), "REFERRER", null);

		// 개인 캘린더도 읽으므로 면접처럼 보이는 일정만 실행 상세에 남긴다
		check(InterviewCalendarParser.looksLikeInterview("[경력]홍길동(김철수 추천/010-1111-2222)"), "읽히는 면접");
		check(InterviewCalendarParser.looksLikeInterview("[신입 홍길동"), "태그는 있는데 못 읽는 제목은 실패로 보여야 한다");
		check(InterviewCalendarParser.looksLikeInterview("[취소][경력] 홍길동"), "뒤쪽 태그");
		check(InterviewCalendarParser.looksLikeInterview("홍길동 면접"), "면접 글자");
		check(InterviewCalendarParser.looksLikeInterview("출근 - [신입]홍길동(010-1111-2222)"), "전화번호");
		check(!InterviewCalendarParser.looksLikeInterview("방문 - 한강희(재계약서)"), "방문 일정");
		check(!InterviewCalendarParser.looksLikeInterview("급여명세서 발송"), "개인 업무");
		check(!InterviewCalendarParser.looksLikeInterview("인터뷰 - 곽진아(kt gis)"), "고객사 인터뷰");
		check(!InterviewCalendarParser.looksLikeInterview(null), "제목 없음");

		// 일정 첨부: PDF 중 이름에 이력서가 든 것을 우선한다
		List<Map<String, Object>> attach = new java.util.ArrayList<>();
		attach.add(attachment("a1", "홍길동_포트폴리오.pdf", "application/pdf"));
		attach.add(attachment("a2", "경영지원관리", "application/vnd.google-apps.document"));
		attach.add(attachment("a3", "홍길동_이력서_경력.pdf", "application/pdf"));
		same(com.eep.bo.calendar.service.GoogleCalendarApi.resumeAttachment(attach), "a3", "이력서 PDF 우선");
		same(com.eep.bo.calendar.service.GoogleCalendarApi.resumeAttachment(attach.subList(0, 2)), "a1", "이력서가 없으면 첫 PDF");
		same(com.eep.bo.calendar.service.GoogleCalendarApi.resumeAttachment(attach.subList(1, 2)), null, "PDF 가 없으면 없음");
		same(com.eep.bo.calendar.service.GoogleCalendarApi.resumeAttachment(null), null, "첨부 없음");

		// 프로필: 워드가 먼저, 없으면 「이름_중급.pdf」. 프로필 PDF 는 이력서로 잡지 않는다
		attach.add(attachment("a4", "홍길동_중급.pdf", "application/pdf"));
		same(com.eep.bo.calendar.service.GoogleCalendarApi.docAttachment(attach, false), "a4", "프로필 PDF");
		same(com.eep.bo.calendar.service.GoogleCalendarApi.docAttachment(attach, true), "a1", "포트폴리오");
		same(com.eep.bo.calendar.service.GoogleCalendarApi.resumeAttachment(attach.subList(3, 4)), null, "프로필 PDF 는 이력서가 아님");
		attach.add(attachment("a5", "홍길동_고급.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"));
		same(com.eep.bo.calendar.service.GoogleCalendarApi.docAttachment(attach, false), "a5", "프로필은 워드가 먼저");

		check(GoogleDriveApi.namedFor("홍길동_이력서_신입.pdf", "홍길동"), "이름으로 시작하는 이력서");
		check(GoogleDriveApi.namedFor("홍길동 이력서.pdf", "홍길동"), "이름 뒤 공백");
		check(!GoogleDriveApi.namedFor("홍길동_이력서.pdf", "홍길"), "다른 사람 이름의 앞부분이면 아님");
		check(!GoogleDriveApi.namedFor("김철수_이력서.pdf", "홍길동"), "다른 사람");

		r = title("[신입]ooo(010-1111-2222)");
		eq(r, "APLY_NM", "ooo");
		eq(r, "APLY_TARGET", "이에스티");

		check(InterviewCalendarParser.parseTitle("월례회의 - 전원참석") == null, "면접 형식이 아닌 제목");
		eq(title("[신입]홍길동(사람인_공고)"), "PHONE", null); // 전화번호가 없어도 신입 태그가 있으면 넣는다
		check(InterviewCalendarParser.parseTitle(null) == null, "제목 없음");

		String ics = "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\nDTSTART:20261103T050000Z\r\nUID:aaa@google.com\r\n"
				+ "SUMMARY:[신입]홍길동(사람인_공고/010-1111-\r\n 2222)\r\nSTATUS:CONFIRMED\r\nEND:VEVENT\r\n"
				+ "BEGIN:VEVENT\r\nDTSTART;TZID=Asia/Seoul:20261104T153000\r\nUID:bbb@google.com\r\nSUMMARY:출근 - [신입]홍길동(010-1111-2222)\r\nEND:VEVENT\r\n"
				+ "BEGIN:VEVENT\r\nDTSTART;VALUE=DATE:20261105\r\nUID:ccc@google.com\r\nSUMMARY:[신입/합격]홍길동(010-1111-2222)\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n";
		List<Map<String, String>> events = InterviewCalendarParser.parseIcs(ics);
		check(events.size() == 3, "VEVENT 3건");
		same(events.get(0).get("DATE"), "2026-11-03", "UTC -> 서울 날짜");
		same(events.get(0).get("TIME"), "14:00", "UTC -> 서울 시간");
		same(events.get(0).get("TITLE"), "[신입]홍길동(사람인_공고/010-1111-2222)", "접힌 줄 펼치기");
		same(events.get(1).get("TIME"), "15:30", "TZID 시간");
		same(InterviewCalendarParser.excludeReason(events.get(1)), "출근 일정", "출근 제외");
		same(InterviewCalendarParser.excludeReason(events.get(2)), "종일 일정", "종일 제외");
		same(InterviewCalendarParser.excludeReason(events.get(0)), null, "면접은 포함");
		same(exclude("[경력]면접-홍길동(새마을은행계정계/010-1111-2222)"), null, "경력 면접도 포함");
		same(exclude("[합격/경력]홍길동(010-1111-2222)"), null, "슬래시로 묶인 경력도 포함");
		eq(title("[합격/경력]홍길동(010-1111-2222)"), "HIRE_CD", "EXP");
		eq(title("[취소][경력]홍길동(사람인_공고/010-1111-2222)"), "HIRE_CD", "EXP");
		same(exclude("[신입]홍길동(사람인_공고/010-1111-2222)"), null, "신입은 포함");

		Map<String, Object> t = title("[이]경력면접-홍길동(사람인_공고/경력/010-1111-2222/당일취소,날짜변경요청)");
		eq(t, "APLY_NM", "홍길동");
		eq(t, "HIRE_CD", "EXP");
		eq(t, "ATTEND_ST", "CANCEL");
		eq(t, "APLY_TARGET", "이에스티");
		eq(title("[당일취소][백]면접-홍길동(사람인_공고/경력/010-1111-2222)"), "ATTEND_ST", "CANCEL");
		eq(title("화상면접-홍길동(사람인_공고/경력/010-1111-2222)"), "APLY_NM", "홍길동");
		eq(title("경력면접 - 홍길동(010-1111-2222)"), "HIRE_CD", "EXP");
		eq(title("경력-홍길동(잡코리아_공고/010-1111-2222)"), "APLY_NM", "홍길동");
		t = title("면접-홍길동(사람인_공고/경력/010-1111-2222/불합격/사무X)");
		eq(t, "RESULT_ST", "FAIL");
		eq(t, "APLY_TARGET", "이에스티");
		eq(title("[백]면접-홍길동(잡코리아_농협은행/경력/010-1111-2222/합격/답변대기)"), "RESULT_ST", "PASS");
		same(InterviewCalendarParser.plainText("급여 : 300<br>- 스킬 &amp; <b>JAVA</b>\n점수 < 3"), "급여 : 300\n- 스킬 & JAVA\n점수 < 3", "설명 태그 떼기");
		same(InterviewCalendarParser.plainText(null), "", "설명 없음");

		// 2026-11-02 는 월요일
		same(InterviewCalendarParser.weekOf(LocalDate.of(2026, 11, 2))[0].toString(), "2026-11-02", "월요일");
		same(InterviewCalendarParser.weekOf(LocalDate.of(2026, 11, 6))[1].toString(), "2026-11-08", "금요일이 든 주의 일요일");
		same(InterviewCalendarParser.weekOf(LocalDate.of(2026, 11, 7))[0].toString(), "2026-10-26", "토요일은 지난주");
		same(InterviewCalendarParser.weekOf(LocalDate.of(2026, 11, 8))[0].toString(), "2026-10-26", "일요일은 지난주");

		String err = InterviewCalendarParser.cleanError(new RuntimeException("I/O error on GET request for \"https://calendar.google.com/calendar/ical/x/private-secret/basic.ics\": timeout"));
		check(!err.contains("private-secret"), "오류 글에서 비공개 주소 제거");
		check(!InterviewCalendarParser.maskPhone("홍길동(010-1111-2222)").contains("1111"), "전화번호 가리기");

		same(InterviewCalendarParser.maskIcalUrl("https://calendar.google.com/calendar/ical/a.b%40gmail.com/private-1234567890abcd/basic.ics"), "a.b@gmail.com · private-****abcd", "iCal 주소 가리기");
		same(InterviewCalendarParser.maskIcalUrl("이상한 값"), "****", "형식이 다른 주소");
		same(InterviewCalendarParser.maskMiddle("1234567890abcdef"), "123456****cdef", "가운데 가리기");
		same(InterviewCalendarParser.maskMiddle("short"), "****", "짧은 값은 전부 가리기");

		java.time.LocalDateTime at1350 = LocalDate.of(2026, 11, 5).atTime(13, 50);
		List<java.time.LocalDateTime> due = InterviewCalendarParser.preRunTargets(at1350.minusMinutes(1), at1350);
		check(due.size() == 1, "1분마다 확인이면 한 시각만");
		same(due.get(0).toLocalTime().toString(), "14:00", "13:50 에 14:00 면접을 찾는다");
		check(InterviewCalendarParser.preRunTargets(at1350, at1350).isEmpty(), "같은 분을 두 번 보지 않는다");
		check(InterviewCalendarParser.preRunTargets(at1350.minusMinutes(3), at1350).size() == 3, "건너뛴 분도 본다");
		check(InterviewCalendarParser.preRunTargets(at1350.minusDays(1), at1350).size() == 120, "오래 멈췄으면 2시간만 본다");
		same(InterviewCalendarParser.maskMiddle(""), null, "빈 값");

		System.out.println("OK");
	}

	private static String exclude(String title) {
		Map<String, String> e = new java.util.HashMap<>();
		e.put("TITLE", title);
		e.put("ALL_DAY", "N");
		return InterviewCalendarParser.excludeReason(e);
	}

	private static Map<String, Object> attachment(String fileId, String title, String mimeType) {
		Map<String, Object> a = new java.util.HashMap<>();
		a.put("fileId", fileId);
		a.put("title", title);
		a.put("mimeType", mimeType);
		return a;
	}

	private static Map<String, Object> title(String title) {
		Map<String, Object> r = InterviewCalendarParser.parseTitle(title);
		check(r != null, "해석 실패: " + title);
		return r;
	}

	private static void eq(Map<String, Object> r, String key, String want) {
		same((String) r.get(key), want, key);
	}

	private static void same(String got, String want, String label) {
		check(want == null ? got == null : want.equals(got), label + ": " + got + " != " + want);
	}

	private static void check(boolean ok, String label) {
		if (!ok) {
			throw new AssertionError(label);
		}
	}
}
