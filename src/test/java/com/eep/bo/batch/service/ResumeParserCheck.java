package com.eep.bo.batch.service;

import java.util.Map;

/**
 * 프로젝트에 JUnit 이 없어 main 으로 확인한다. 내용은 실제 출력본 양식을 본뜬 가짜 값이다.
 * 실행: java -cp "target/classes;target/test-classes" com.eep.bo.batch.service.ResumeParserCheck
 */
public class ResumeParserCheck {

	public static void main(String[] args) {
		String saramin = String.join("\n",
				"26. 10. 30. 오후 3:38 지원자 이력서 인쇄하기",
				"지원분야 : 웹프로그래머 입사지원일 : 2026년 10월 22일 (목)",
				"홍길동 신입",
				"남, 1996 (30세)",
				"이메일 hong@example.com 휴대폰 010-1111-2222",
				"주소 (12345) 경기 고양시 일산서구 어딘가로",
				"학력 전공 경력 희망연봉 포트폴리오",
				"가나대학교 컴퓨터 예시회사 면접 후 결정 총 5건",
				"대학교(4년) 중퇴 총 2년 5개월",
				"나의 스킬",
				"Java  Spring Boot  MySQL  React  Docker  AWS  Git  Redis  Kafka",
				"학력 대학교(4년) 중퇴",
				"https://www.saramin.co.kr/zf_user/company/applicant-resume-printing 1/10",
				"26. 10. 30. 오후 3:38 지원자 이력서 인쇄하기",
				"2014.07 ~ 2015.03 가나대학교(4년제) 컴퓨터",
				"중퇴",
				"경력 총 2년 5개월",
				"2026.05 ~ 2026.06 예시회사 개발TF · 인턴/수습 · 기획",
				"2개월",
				"2016.12 ~ 재직중 다른회사 물류 · 사원",
				"서비스 운영",
				"자격/어학/수상",
				"2021.08 JLPT 1급/PASS 일본어",
				"2025.03 OPIC intermediate Mid1급/PASS 영어",
				"2021.05 컴퓨터활용능력 2급 최종합격 대한상공회의소",
				"본인 주민등록번호 900101-1234567");
		Map<String, Object> r = ResumeParser.parse(saramin);
		same(r, "GENDER", "M");
		same(r, "AGE", "30");
		same(r, "ADDR", "경기 고양시 일산서구 어딘가로");
		same(r, "EDU", "가나대학교(4년제) 컴퓨터 중퇴");
		same(r, "CAREER", "총 2년 5개월 · 예시회사 2개월, 다른회사 재직중");
		same(r, "LANG", "JA,EN");
		same(r, "LANG_NOTE", "일본어 JLPT 1급/PASS, 영어 OPIC intermediate Mid1급/PASS");
		check(!r.toString().contains("900101"), "주민번호가 결과에 들어가면 안 된다");

		// 성별 미공개, 경력 없음, 줄 순서가 다른 졸업예정
		r = ResumeParser.parse(String.join("\n", "홍길동 신입", "1994 (31세)", "주소 (12345) 서울 금천구 어딘가", "학력 대학교(4년) 졸업예정",
				"졸업예정 다라대학교(ERICA)(4년제) 컴퓨터학부", "경험/활동/교육", "2026.09 ~ 2026.10 팀 과제 수행과제"));
		same(r, "GENDER", null);
		same(r, "AGE", "31");
		same(r, "EDU", "다라대학교(ERICA)(4년제) 컴퓨터학부 졸업예정");
		same(r, "CAREER", null);
		same(r, "LANG", null);

		// 경력 지원 양식(잡코리아 출력본)
		r = ResumeParser.parse(String.join("\n", "26. 10. 28. 오후 3:03 인쇄", "포지션 개발자 모집", "홍길동", "남, 1984년 (만 42세)", "010-1111-2222",
				"hong@example.com", "경기 광명시 하안동", "경력 총 7년", "(주)원회사 2022.09~2023.11", "게임개발 사원 1년 3개월", "담당 업무", "DB, Backend",
				"（주）이회사 2018.11~2020.05", "사원 1년 7개월", "병역 : 군필 육군/병장 2013.03 ~ 2015.02", "학력 대학교(4년) 휴학", "마바대학교 2003.03~2005.02", "스킬", "Java, Spring"));
		same(r, "GENDER", "M");
		same(r, "AGE", "42");
		same(r, "ADDR", "경기 광명시 하안동");
		same(r, "EDU", "마바대학교 휴학");
		same(r, "CAREER", "총 7년 · (주)원회사 1년 3개월, （주）이회사 1년 7개월");
		StringBuilder many = new StringBuilder("경력 총 9년 1개월\n"); // 회사가 6곳을 넘어도 모두 읽는다
		for (int i = 1; i <= 9; i++) many.append("201").append(i).append(".01 ~ 201").append(i).append(".12 가상").append(i).append("회사 개발팀 · 대리\n1년\n");
		String all = (String) ResumeParser.parse(many.toString()).get("CAREER");
		check(all.startsWith("총 9년 1개월 · 가상1회사 1년, ") && all.endsWith("가상9회사 1년"), "회사 전부: " + all);
		String cut6 = all.substring(all.indexOf("가상1"), all.indexOf(", 가상7"));
		check(ResumeParser.isLonger(cut6, all) && !ResumeParser.isLonger(cut6 + " 고침", all) && !ResumeParser.isLonger(cut6, null), "잘린 값만 바꾼다");

		// 면접결과 자동 입력: 학력(고등·대학, 편입이면 늦게 마친 학교)·자격증(취득일)·직전 연봉·프로젝트
		Map<String, Object> d = ResumeParser.details(saramin);
		same(d, "UNIV", null, "{NM=가나대학교, MAJOR=컴퓨터, ENTR=2014.07, GRAD=2015.03 중퇴}");
		same(d, "CERTS", null, "[{NM=컴퓨터활용능력 2급, DT=2021.05}]");
		same(d, "PRJS", null, "[{NM=예시회사, TEXT=2026.05 ~ 2026.06 예시회사 개발TF · 인턴/수습 · 기획\n2개월, FROM=2026-05, TO=2026-06}, {NM=다른회사, TEXT=2016.12 ~ 재직중 다른회사 물류 · 사원\n서비스 운영, FROM=2016-12, TO=}]");
		same(d, "PREV_YEAR", null, "null");
		same(d, "SKILLS", null, "[Java  Spring Boot  MySQL  React  Docker  AWS  Git  Redis  Kafka]");
		same(ResumeParser.details("스킬\nJava, Kotlin\nRedis\n학력 대학교(4년)"), "SKILLS", null, "[Java, Kotlin, Redis]");
		same(ResumeParser.details("스킬\n2020.01 ~ 2020.05 가상회사"), "SKILLS", null, "null");
		d = ResumeParser.details(String.join("\n", "희망연봉 4,500만원", "학력 대학교(4년) 졸업", "2010.03 ~ 2017.02 가나대학교(4년제) 컴퓨터공학과", "졸업 학점 3.8/4.5", "2007.03 ~ 2010.02 다라고등학교 인문계", "졸업",
				"경력 총 3년", "2022.01 ~ 2024.12 시스템회사 개발팀 · 대리", "3년", "연봉 4,200만원", "2019.01 ~ 2020.02 가나대학교 산학협력단 연구실 · 연구원", "1년 2개월",
				"경력기술서", "프로젝트명 : ○○은행 여신 고도화", "Java, Spring, Oracle", "2023.01 ~ 2023.08 △△몰 주문 시스템 구축", "Vue.js, MySQL",
				"자격/어학/수상", "2020.05.15 정보처리기사 최종합격 한국산업인력공단", "2022.06 SQLD 최종합격 한국데이터산업진흥원", "2019.01 TOEIC 900 영어", "2018.11 교내 경진대회 장려상", "포트폴리오"));
		same(d, "UNIV", null, "{NM=가나대학교, MAJOR=컴퓨터공학과, ENTR=2010.03, GRAD=2017.02}");
		same(d, "HS", null, "{NM=다라고등학교, MAJOR=인문계, ENTR=2007.03, GRAD=2010.02}");
		same(d, "CERTS", null, "[{NM=정보처리기사, DT=2020.05.15}, {NM=SQLD, DT=2022.06}]");
		same(d, "PREV_YEAR", null, "4200");
		same(d, "PRJS", null, "[{NM=○○은행 여신 고도화, TEXT=프로젝트명 : ○○은행 여신 고도화\nJava, Spring, Oracle}, {NM=△△몰 주문 시스템 구축, TEXT=2023.01 ~ 2023.08 △△몰 주문 시스템 구축\nVue.js, MySQL, FROM=2023-01, TO=2023-08}]");
		d = ResumeParser.details(String.join("\n", "학력 대학교(4년) 휴학", "마바대학교 2003.03~2005.02", "컴퓨터공학과", "스킬"));
		same(d, "UNIV", null, "{NM=마바대학교, MAJOR=컴퓨터공학과, ENTR=2003.03, GRAD=2005.02}");
		// 경력의 소제목마다 한 건(기간은 회사 근무 기간). 「주요 성과」 같은 말머리와 길어서 넘어온 줄은 소제목이 아니다
		String career = String.join("\n", "경력 총 6년", "2024.07 ~ 2026.06 가상회사 개발팀 · 과장", "2년", "가상카페 주문앱", "• 주문 화면 개발", "주요 성과", "• 응답 시간 단축", "• 회원 등급별 할인과 쿠폰 사용 내역을 한 화면에서 보도록 바꾸고 정산 배치와",
				"관리 화면 개선", "• 그 밖의 유지보수", "가상헬퍼 (2025.03 ~ 2025.08)", "• 챗봇 연동", "2019.09 ~ 2023.09 다른회사 개발팀 · 대리", "4년", "배차 서비스 운영", "자격/어학/수상");
		java.util.List<?> prjs = (java.util.List<?>) ResumeParser.details(career).get("PRJS");
		StringBuilder got = new StringBuilder();
		for (Object p : prjs) got.append(((Map<?, ?>) p).get("NM")).append(" ").append(((Map<?, ?>) p).get("FROM")).append("~").append(((Map<?, ?>) p).get("TO")).append("/");
		check("가상카페 주문앱 (가상회사) 2024-07~2026-06/가상헬퍼 (가상회사) 2025-03~2025-08/다른회사 2019-09~2023-09/".equals(got.toString()), "경력 소제목: " + got);
		// 못 읽은 것 알림: 스캔본, 프로필에 프로젝트 없음, 경력직 이력서에 프로젝트 없음, 신입·포트폴리오는 아님
		Map<String, Object> none = new java.util.HashMap<>();
		String letters = "학력 가나대학교 컴퓨터공학과 자기소개 내용이 이어지는 글";
		check(ResumeParser.unread("RESUME", true, " \n", none).toString().contains("스캔"), "스캔본");
		check(ResumeParser.isScan(" \n") && !ResumeParser.isScan(letters), "스캔본 가리기");
		check("[수행이력(프로젝트)]".equals(ResumeParser.unread("PROFILE", true, letters, none).toString()), "프로필");
		check("[학력, 경력·프로젝트]".equals(ResumeParser.unread("RESUME", true, letters, none).toString()), "경력직 이력서");
		check("[학력]".equals(ResumeParser.unread("RESUME", false, letters, none).toString()), "신입 이력서");
		check(ResumeParser.unread("PORTFOLIO", true, letters, none).isEmpty(), "포트폴리오");
		check(ResumeParser.unread("RESUME", true, career, ResumeParser.details(career)).isEmpty(), "다 읽은 이력서");
		// 프로필 표(칸은 탭)
		d = ResumeParser.details("학력\t가나대학교\t전산학과\t2009년 2월\t\n정보처리기사\t2008.11.20\t\n");
		same(d, "UNIV", null, "{NM=가나대학교, MAJOR=전산학과, GRAD=2009.02}");
		same(d, "CERTS", null, "[{NM=정보처리기사, DT=2008.11.20}]");
		// 이력카드: 학력과 자격증이 한 줄에 나란히(PDF 는 빈칸, 워드는 탭). 띄어 쓴 학교·학과, 줄인 대학 이름
		for (String gap : new String[] { "  ", " ", "\t" }) {
			d = ResumeParser.details(String.join("\n", "학력" + gap + "자격증명 취득일", "가나 고등학교 졸업 2011 년 2월" + gap + "컬러리스트기사 2016.12.26", "다라대 실내디자인 학과 졸업 2016년 2 월" + gap + "CAD Certified User 2014.11.07",
					"자동차운전면허 2012.07.17", "근무 회사명 기 간 직 위", "○○소프트 2025.12.01 - 2026.12.31 (13개월) 대리", "교육기관 시작일 종료일", "○○협회 2018.02.26 2018.06.27"));
			same(d, "HS", null, "{NM=가나고등학교, GRAD=2011.02}");
			same(d, "UNIV", null, "{NM=다라대, MAJOR=실내디자인학과, GRAD=2016.02}");
			same(d, "CERTS", null, "[{NM=컬러리스트기사, DT=2016.12.26}, {NM=CAD Certified User, DT=2014.11.07}, {NM=자동차운전면허, DT=2012.07.17}]");
		}
		// 자격증 칸이 빈 줄, 기간으로 적은 학력
		d = ResumeParser.details("학력 자격증 취득일\n가나고등학교 인문계 2005.03 ~ 2008.02\n다라대학교 컴퓨터공학과 졸업 2008.03 ~ 2012.02 정보처리기사 2011.05\n근무 회사명");
		same(d, "HS", null, "{NM=가나고등학교, MAJOR=인문계, ENTR=2005.03, GRAD=2008.02}");
		same(d, "UNIV", null, "{NM=다라대학교, MAJOR=컴퓨터공학과, ENTR=2008.03, GRAD=2012.02}");
		same(d, "CERTS", null, "[{NM=정보처리기사, DT=2011.05}]");
		check(ResumeParser.details("서비스 소개 글만 있는 포트폴리오").isEmpty(), "항목이 없으면 빈 결과(자세히)");

		check(ResumeParser.isProfile("홍길동_중급.pdf") && ResumeParser.isProfile("프로필_홍길동.pdf") && ResumeParser.isProfile("홍길동 고급 (1).pdf"), "프로필 이름");
		check(!ResumeParser.isProfile("홍길동_이력서_경력.pdf") && !ResumeParser.isProfile("포트폴리오_고급.pdf") && !ResumeParser.isProfile("홍길동.pdf") && !ResumeParser.isProfile("고급스러운.pdf"), "프로필 아닌 이름");
		check("PROFILE".equals(ResumeParser.kindOf("홍길동.pdf", "개 인 이 력 카 드")) && "RESUME".equals(ResumeParser.kindOf("홍길동.pdf", "학력")), "내용으로 가리기");
		r = ResumeParser.parseProfile("개인이력카드\n성 명\t홍길동\t주민번호\t900101-1******\t\n병 역\t군필\t주 소\t서울 강남구 어딘가\t\n", "아무개_중급.pdf");
		same(r, "APLY_NM", "홍길동");
		same(r, "ADDR", "서울 강남구 어딘가");
		same(r, "HIRE_CD", "EXP");
		same(ResumeParser.parseProfile("글 없음", "프로필_홍길동_중급.pdf"), "APLY_NM", "홍길동");
		check(ResumeParser.parse("아무 내용 없는 포트폴리오").isEmpty(), "항목이 없으면 빈 결과");
		System.out.println("OK");
	}

	private static void same(Map<String, Object> r, String key, String want) {
		Object got = r.get(key);
		check(want == null ? got == null : want.equals(got), key + ": " + got + " != " + want);
	}

	private static void same(Map<String, Object> r, String key, Object unused, String want) {
		check(want.equals(String.valueOf(r.get(key))), key + ": " + r.get(key) + " != " + want);
	}

	private static void check(boolean ok, String label) {
		if (!ok) {
			throw new AssertionError(label);
		}
	}
}
