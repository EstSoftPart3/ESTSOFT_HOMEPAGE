package com.eep.bo.hr.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;

/** main 으로 확인한다. 값은 모두 가짜다. 실행: java -cp "target/classes;target/test-classes;target/est_eep/WEB-INF/lib/*" com.eep.bo.hr.service.IntvNoteCardCheck */
public class IntvNoteCardCheck {

	@SuppressWarnings("unchecked")
	public static void main(String[] args) throws Exception {
		Map<String, Object> n = new ObjectMapper().readValue(("{'cert':['정보처리기사','SQLD','리눅스마스터'],'certDts':{'정보처리기사':'2020.05.15','SQLD':'2022.06.10'},'verdict':'추천','memo':'메모 글','project':["
				+ "{'nm':'가은행 여신 고도화','from':'2024-03','to':'2025-02','domain':['금융 > 여신'],'work':['개발','상관없음'],'pos':['백엔드','PM·PL'],'fe':['JavaScript','Vue.js'],'be':['Java','Spring'],'db':['Oracle'],'fw':['Spring','MyBatis'],'sp':['Linux','Git']},"
				+ "{'nm':'나몰 운영','from':'2025-03','now':'Y'},{'nm':'다공단 민원 (2021.01 ~ 2021.12)'},{'nm':'라사 포털 (2020.01 ~ 현재)'},"
				+ "{'nm':'기간 없음','be':['Java']},{'nm':'끝월 없음','from':'2023-01'},{'nm':'거꾸로','from':'2023-05','to':'2023-01'},{'nm':'프로젝트 외 경험','fe':['React']}]}").replace('\'', '"'), Map.class);

		List<String> skipped = new ArrayList<>();
		List<Map<String, Object>> rows = IntvNoteCard.careers(new ArrayList<>(), n.get("project"), skipped);
		eq(rows.size(), 4, "기간 있는 것만");
		eq(skipped, Arrays.asList("기간 없음", "끝월 없음", "거꾸로"), "뺀 이름");
		Map<String, Object> a = rows.get(0);
		eq(a.get("ROLE_NM"), "개발, 백엔드, PM, PL", "역할");
		eq(a.get("LANG_NM") + "|" + a.get("FRAMEWORK_NM") + "|" + a.get("DBMS_NM") + "|" + a.get("OS_NM") + "|" + a.get("TOOL_NM") + "|" + a.get("IND_NM"), "JavaScript, Java|Vue.js, Spring, MyBatis|Oracle|Linux|Git|금융 > 여신", "기술 칸 나누기");
		eq(rows.get(1).get("END_YM"), "", "진행중");
		eq(rows.get(2).get("PRJ_NM") + "|" + rows.get(2).get("START_YM") + "|" + rows.get(2).get("END_YM"), "다공단 민원|2021-01|2021-12", "예전 이름 뒤 기간");
		eq(rows.get(3).get("PRJ_NM") + "|" + rows.get(3).get("END_YM"), "라사 포털|", "예전 이름 뒤 현재");

		// 프로필과 겹치면 한 줄, 프로필 값이 먼저이고 빈 칸만 채운다
		Map<String, Object> p = new HashMap<>();
		p.put("PRJ_NM", "가은행  여신고도화");
		p.put("START_YM", "2024-03");
		p.put("END_YM", "2025-02");
		p.put("LANG_NM", "Kotlin");
		Map<String, Object> bad = new HashMap<>();
		bad.put("PRJ_NM", "프로필 날짜 틀림");
		bad.put("START_YM", "");
		skipped.clear();
		rows = IntvNoteCard.careers(Arrays.asList(p, bad), n.get("project"), skipped);
		eq(rows.size(), 4, "겹치면 한 줄");
		eq(rows.get(0).get("PRJ_NM") + "|" + rows.get(0).get("LANG_NM") + "|" + rows.get(0).get("DBMS_NM"), "가은행  여신고도화|Kotlin|Oracle", "프로필 먼저");
		eq(skipped.get(0), "프로필 날짜 틀림", "프로필의 틀린 줄만 뺀다");
		eq(IntvNoteCard.careers(new ArrayList<>(), "예전 글 한 칸", skipped).size(), 0, "예전 글");
		eq(IntvNoteCard.careers(new ArrayList<>(), null, skipped).size(), 0, "프로젝트 없음");
		eq(IntvNoteCard.careers(new ArrayList<>(), Collections.singletonList(map("nm", "긴 역할", "from", "2024-01", "now", "Y", "pos", Collections.nCopies(1, repeat("가", 99)), "work", Arrays.asList("개발"))), skipped).get(0).get("ROLE_NM"), "개발", "칸 길이");

		eq(IntvNoteCard.engineerCert(n.get("cert"), n.get("certDts")), "2020.05.15", "정보처리기사");
		eq(IntvNoteCard.engineerCert("정보처리기사", null), "취득", "취득일 없음");
		eq(IntvNoteCard.engineerCert(Arrays.asList("없음"), null), "", "없음");
		List<String[]> c = IntvNoteCard.otherCerts(n.get("cert"), n.get("certDts"));
		eq(c.size() + c.get(0)[0] + c.get(0)[1] + c.get(1)[0] + c.get(1)[1], "2SQLD2022-06리눅스마스터", "나머지 자격증");
		eq(IntvNoteCard.otherCerts(Arrays.asList("없음"), null).size(), 0, "없음은 안 넣음");

		String rep = IntvNoteCard.report("홍길동", n);
		eq(rep.startsWith("[홍길동 면접결과]\n-추천도 : 추천\n-주요 프로젝트 : 가은행 여신 고도화 (2024-03 ~ 2025-02)") && rep.endsWith("-메모 : 메모 글"), true, "보고 문구 " + rep);
		eq(IntvNoteCard.report("홍길동", new HashMap<>()), "", "기록이 없으면 빈 글");
		System.out.println("OK");
	}

	private static Map<String, Object> map(Object... kv) {
		Map<String, Object> m = new HashMap<>();
		for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
		return m;
	}

	private static String repeat(String s, int n) {
		return String.join("", Collections.nCopies(n, s));
	}

	private static void eq(Object got, Object want, String name) {
		if (!String.valueOf(want).equals(String.valueOf(got))) throw new AssertionError(name + ": " + got + " (기대 " + want + ")");
	}
}
