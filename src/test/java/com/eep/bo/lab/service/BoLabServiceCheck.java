package com.eep.bo.lab.service;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * 프로젝트에 JUnit 이 없어 main 으로 확인한다.
 * 실행: java -cp "target/classes;target/test-classes;target/est_eep/WEB-INF/lib/*" com.eep.bo.lab.service.BoLabServiceCheck
 */
public class BoLabServiceCheck {

	/** 1x1 투명 PNG */
	private static final String PNG = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==";

	public static void main(String[] args) {
		// 결재라인 검사
		HashSet<String> admins = new HashSet<>(Arrays.asList("hong", "ceo", "lee"));
		same(BoLabService.checkSteps(new String[] { " 부서장 ", "대표" }, new String[] { "hong", "ceo" }, admins).get(0)[0], "부서장", "단계명 공백 정리");
		same(BoLabService.checkSteps(null, null, admins).size(), 0, "빈 결재라인 허용");
		fails(() -> BoLabService.checkSteps(new String[] { "부서장", "대표" }, new String[] { "hong", "hong" }, admins), "같은 계정 두 번");
		fails(() -> BoLabService.checkSteps(new String[] { "부서장" }, new String[] { "nobody" }, admins), "관리자 아닌 계정");
		fails(() -> BoLabService.checkSteps(new String[] { " " }, new String[] { "hong" }, admins), "빈 단계명");
		fails(() -> BoLabService.checkSteps(new String[] { "a" }, new String[] { "hong", "ceo" }, admins), "개수 불일치");
		fails(() -> BoLabService.checkSteps(new String[6], new String[6], admins), "6단계 초과");

		// 과제 기간 (달 단위, 첫 달과 끝 달 포함)
		same(BoLabService.inPeriod("2026-03", "2026-03-15", "2026-11-02"), true, "첫 달 포함");
		same(BoLabService.inPeriod("2026-12", "2026-03-15", "2026-11-02"), false, "종료 후");

		// 폴더 주소
		same(BoLabService.folderId(" https://drive.google.com/drive/folders/abc_D-1?usp=sharing "), "abc_D-1", "주소에서 ID");
		fails(() -> BoLabService.folderId("a' or name != 'x"), "잘못된 폴더 ID");

		// 서명 이미지와 에디터 빈 내용
		BoLabService.checkSign(PNG);
		for (String bad : new String[] { null, "", "data:image/svg+xml;base64,PHN2Zz4=", "data:image/png;base64,AAAA", "data:image/png;base64,\"><script>" }) {
			fails(() -> BoLabService.checkSign(bad), "잘못된 서명 " + bad);
		}
		same(BoLabService.isBlankHtml("<p>&nbsp;</p><br>"), true, "에디터 빈 내용");

		// 담당자 항목 요약: hwp 에서 옮긴 형식 두 가지
		String hwp = "<p>[공통]</p><p>comm_ui001 - CommonHeader.tsx - 2단 구성</p><p>담당자: 백바울 연구소장</p><p>기간: 9월</p>"
				+ "<p>salary001 - 연봉 계산 입력 6종</p><p>담당자: 정영우 연구원</p><p>main_p001 - 배너 축소</p><p>담당자: 백바울 연구소장</p>"
				+ "<p>- 입사지원 로직 (이정수 연구원, 12월 1일 ~ 12월 31일)</p><p>- 추천 공고 (이정수 연구원)</p><p>- 기타 (이정수라, 12월)</p>";
		same(BoLabService.workItems(hwp, "백바울"), Arrays.asList("2단 구성", "배너 축소"), "담당자 줄 형식, 코드·파일명 제거");
		same(BoLabService.workItems(hwp, "정영우"), Arrays.asList("연봉 계산 입력 6종"), "다른 사람 항목 제외");
		same(BoLabService.cleanItem("auth_ui001 - LoginForm.tsx - 개인/기업 전용 경로 분리(?loginType=COMPANY), 탭 토글 제거"), "개인/기업 전용 경로 분리, 탭 토글 제거", "코드 괄호 제거");
		same(BoLabService.cleanItem("comm_ui001 - CommonHeader.tsx - 1단(로고) + 2단(전체 네비) 구성"), "1단(로고) + 2단(전체 네비) 구성", "설명 괄호 유지");
		same(BoLabService.cleanItem("vote003 - 중복 투표 DB 차단(TBL_VOTE_RECORD_S UNIQUE)"), "중복 투표 DB 차단", "테이블명 괄호 제거");
		same(BoLabService.cleanItem("vote003 - 중복 투표 DB 차단（TBL_VOTE_RECORD_S UNIQUE）"), "중복 투표 DB 차단", "전각 괄호 제거");
		same(BoLabService.workItems("<p>tooltip001 - tooltip.tsx</p><p>담당자: 백바울</p><p>기간: 9월</p><p>내용: 툴팁이 열리지 않던 오류를 고쳤습니다.</p>", "백바울"),
				Arrays.asList("툴팁이 열리지 않던 오류를 고쳤습니다."), "제목이 코드뿐이면 내용 문장");
		same(BoLabService.workItems(hwp, "이정수"), Arrays.asList("입사지원 로직", "추천 공고"), "괄호 이름 형식, 비슷한 이름 제외");
		same(BoLabService.workItems(hwp, "이슬이").size(), 0, "담당 없음");
		// 업무요약 복사용 기간·내용 줄
		List<Map<String, Object>> det = BoLabService.workDetails("<p>1. 보드 이전</p><p>담당자: 오민형 연구소장</p><p>기간: 2026년 11월 02일 ~ 2026년 11월 05일</p><p>내용:</p><p>· 가 이전</p><p>· 나 추가</p><p><br></p><p>2. 다음</p><p>담당자: 이국환 연구원</p>", "오민형");
		same(det.size(), 1, "상세 1건");
		same(det.get(0).get("ITEM"), "1. 보드 이전", "상세 제목");
		same(det.get(0).get("PERIOD"), "2026년 11월 02일 ~ 2026년 11월 05일", "상세 기간");
		same(det.get(0).get("LINES"), Arrays.asList("가 이전", "나 추가"), "상세 내용 줄(다음 항목 앞에서 멈춤)");
		same(BoLabService.workDetails(hwp, "이정수").get(0).get("PERIOD"), "12월 1일 ~ 12월 31일", "괄호 형식 기간");
		same(BoLabService.workDetails(hwp, "백바울").get(0).get("PERIOD"), "9월", "기간만 있고 내용 없음");
		Map<String, Object> mj = new HashMap<>();
		mj.put("YM", "2026-02"); mj.put("PRJ_NM", "과제 & A"); mj.put("PERIOD", "2025-01-01 ~ 2026-12-31");
		mj.put("PDF_LINK", "https://drive.google.com/file/d/X/view"); mj.put("DRIVE_FOLDER_ID", "F1-x");
		Map<String, Object> me = new HashMap<>(), other = new HashMap<>();
		me.put("STAFF_NM", "<b>홍</b>"); me.put("ROLE_CD", "HEAD"); me.put("ITEMS", Arrays.asList("<script>x</script>", "내 일 2")); me.put("FROM_DT", "2026-02-01"); me.put("TO_DT", "2026-02-28");
		other.put("STAFF_NM", "김연구"); other.put("ROLE_CD", "MEMBER"); other.put("ITEMS", Arrays.asList("남의 일")); other.put("FROM_DT", "2026-02-10"); other.put("TO_DT", "2026-02-28");
		Map<String, Object> done = new HashMap<>(); done.put("STEP_NM", "대표"); done.put("DONE_NM", "임대표"); done.put("DONE_DT", "2026-03-02 10:00:00");
		String mail = BoLabService.mailHtml("<b>홍</b>", mj, Arrays.asList(done), Arrays.asList(me, other));
		yes(!mail.contains("<script>") && mail.contains("&lt;b&gt;홍") && mail.contains("과제 &amp; A"), "마감 메일 이스케이프");
		yes(mail.indexOf("내 작업 (2건)") < mail.indexOf("연구과제") && mail.indexOf("연구과제") < mail.indexOf("연구원별 업무요약"), "본인 작업이 맨 위");
		yes(mail.contains("2026-02-01 ~ 2026-02-28") && mail.contains("김연구 <span style=\"color:#6c757d;\">연구원 · 02/10 ~ 02/28") && mail.contains("남의 일"), "연구 기간·연구원 기간·전체 요약");
		yes(mail.contains("대표 임대표 <span style=\"color:#198754;\">승인 2026-03-02") && mail.contains("drive/folders/F1-x") && mail.contains("file/d/X/view"), "결재·드라이브 링크");
		String cc = BoLabService.mailHtml("임대표", mj, Arrays.asList(done), Arrays.asList(me, other));
		yes(cc.contains("참조로 보내 드립니다") && !cc.contains("내 작업") && cc.contains("남의 일") && cc.contains("내 일 2"), "대표 참조 메일: 내 작업 칸 없음, 전체 요약 있음");
		Map<String, Object> s1 = new HashMap<>(), s2 = new HashMap<>(), s3 = new HashMap<>();
		s1.put("STEP_NM", "부서장"); s2.put("STEP_NM", "대표이사"); s3.put("STEP_NM", "검토");
		same(BoLabService.ceoStep(Arrays.asList(s1, s2, s3)), s2, "대표 단계 = 이름에 대표");
		same(BoLabService.ceoStep(Arrays.asList(s1, s3)), s3, "대표 단계 없으면 마지막 단계");
		same(BoLabService.ceoStep(new java.util.ArrayList<>()), null, "결재 단계 없음");

		// PDF: 단계 수만큼 결재란, 서명, 마감, 에디터 서식 유지
		Map<String, Object> j = new HashMap<>();
		j.put("YM", "2026-11");
		j.put("WRITER_NM", "작성자");
		j.put("PRJ_NM", "<script>alert(1)</script>");
		j.put("SNAP_MEMBERS", "홍길동(연구소장)");
		j.put("CONTENT", "<p><b>첫 줄</b></p><table><tr><td>칸</td></tr></table>");
		List<Map<String, Object>> steps = Arrays.asList(step("부서장", "홍길동", PNG), step("검토", "이부장", PNG), step("대표", "김대표", ""));
		List<Map<String, Object>> h = Arrays.asList(row("SUBMIT", "작성자", "2026-11-09 10:00:00"), row("SUBMIT", "작성자", "2026-11-10 10:00:00"), row("CLOSE", "연구소장", "2026-11-12 09:00:00"));
		String html = BoLabService.pdfHtml(j, steps, h);
		yes(!html.contains("<script>") && html.contains("&lt;script&gt;"), "태그 이스케이프");
		yes(html.contains("<p><b>첫 줄</b></p><table>"), "에디터 서식 유지");
		yes(html.split("<img src=\"" + PNG.replace("+", "\\+") + "\"", -1).length == 3, "서명 2개");
		yes(html.contains(">검토<") && html.contains(">대표<"), "단계 이름 열");
		yes(html.contains("연구소장 (2026-11-12 09:00:00)"), "마감 기록");
		yes(html.contains("2026-11-10 10:00:00") && !html.contains("2026-11-09 10:00:00"), "마지막 제출일");

		// 승인 요청 메일 링크: 그 결재자·그 단계·결재 중일 때만, 한 번만, 7일까지
		same(BoLabService.hash("abc"), "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", "토큰 SHA-256");
		Map<String, Object> link = new HashMap<>(), lj = new HashMap<>(), ls = new HashMap<>();
		link.put("STEP_NO", 2); link.put("EMPLY_ID", "ceo"); link.put("EXPIRED", 0);
		lj.put("STATUS_CD", "SUBMITTED"); lj.put("CUR_STEP", 2);
		ls.put("EMPLY_ID", "ceo");
		same(BoLabService.linkProblem(link, lj, ls), null, "링크 사용 가능");
		yes(BoLabService.linkProblem(null, lj, ls) != null, "없는 링크");
		link.put("EXPIRED", 1); yes(BoLabService.linkProblem(link, lj, ls).contains("만료"), "만료된 링크"); link.put("EXPIRED", 0);
		link.put("USED_DT", "2026-11-17 10:00"); yes(BoLabService.linkProblem(link, lj, ls).contains("이미"), "쓴 링크"); link.remove("USED_DT");
		lj.put("CUR_STEP", 3); yes(BoLabService.linkProblem(link, lj, ls) != null, "단계가 넘어간 링크"); lj.put("CUR_STEP", 2);
		ls.put("EMPLY_ID", "other"); yes(BoLabService.linkProblem(link, lj, ls) != null, "결재자가 바뀐 단계"); ls.put("EMPLY_ID", "ceo");
		lj.put("STATUS_CD", "DRAFT"); yes(BoLabService.linkProblem(link, lj, ls) != null, "반려된 일지"); lj.put("STATUS_CD", "SUBMITTED");
		Map<String, Object> rj = new HashMap<>(j); rj.put("CUR_STEP", 3);
		List<Map<String, Object>> rs = Arrays.asList(stepNo(1, "부서장", "오민형", "2026-11-11"), stepNo(2, "검토", "이부장", "2026-11-12"), stepNo(3, "대표", "<b>김대표</b>", null));
		Map<String, Object> person = new HashMap<>(); person.put("STAFF_NM", "홍길동"); person.put("ITEMS", Arrays.asList("가", "나", "다"));
		String reqMail = BoLabService.requestHtml("김대표", rj, rs, Arrays.asList(person), "https://x/lab/approve.do?t=AB_c-1");
		yes(reqMail.contains("href=\"https://x/lab/approve.do?t=AB_c-1\"") && reqMail.contains("가, 나 외 1건") && reqMail.contains("승인 대기") && !reqMail.contains("<b>김대표</b>") && !reqMail.contains("<script>"), "승인 요청 메일 본문");
		System.out.println("ALL OK");
	}

	private static Map<String, Object> step(String nm, String done, String sign) {
		Map<String, Object> m = new HashMap<>();
		m.put("STEP_NM", nm);
		m.put("DONE_NM", done);
		m.put("DONE_DT", "2026-11-11 10:00:00");
		m.put("SIGN_IMG", sign);
		return m;
	}

	private static Map<String, Object> stepNo(int no, String nm, String who, String done) {
		Map<String, Object> m = new HashMap<>();
		m.put("STEP_NO", no);
		m.put("STEP_NM", nm);
		m.put("EMPLY_NM", who);
		m.put("DONE_DT", done);
		return m;
	}

	private static Map<String, Object> row(String action, String nm, String dt) {
		Map<String, Object> m = new HashMap<>();
		m.put("ACTION_CD", action);
		m.put("ACTOR_NM", nm);
		m.put("REG_DT", dt);
		return m;
	}

	private static void fails(Runnable r, String name) {
		try {
			r.run();
			throw new AssertionError(name + ": 거부해야 함");
		} catch (IllegalArgumentException expected) {
			System.out.println("ok  " + name + " 거부");
		}
	}

	private static void same(Object a, Object b, String name) {
		if (a == null ? b != null : !a.equals(b)) throw new AssertionError(name + ": " + a + " != " + b);
		System.out.println("ok  " + name);
	}

	private static void yes(boolean v, String name) {
		same(v, true, name);
	}
}
