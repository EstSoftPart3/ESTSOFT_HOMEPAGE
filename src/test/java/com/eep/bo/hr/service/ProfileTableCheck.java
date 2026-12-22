package com.eep.bo.hr.service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRow;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTbl;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTc;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STMerge;

import com.eep.bo.staff.service.StaffCareerWord;

/** 머리글이 다른 프로필 표 읽기·미리보기. 값은 모두 가짜다. 실행: java -cp "target/classes;target/test-classes;target/est_eep/WEB-INF/lib/*" com.eep.bo.hr.service.ProfileTableCheck */
public class ProfileTableCheck {

	/** 칸 앞의 「2|」 는 가로로 2칸 합침, 「V|」·「v|」 는 세로 합침 시작·이어짐 */
	private static void table(XWPFDocument d, String[]... rows) {
		CTTbl t = d.createTable().getCTTbl();
		t.removeTr(0);
		for (String[] cells : rows) {
			CTRow r = t.addNewTr();
			for (String x : cells) {
				CTTc c = r.addNewTc();
				CTTcPr p = c.addNewTcPr();
				if (x.matches("(?s)\\d+\\|.*")) p.addNewGridSpan().setVal(new BigInteger(x.substring(0, x.indexOf('|'))));
				if (x.startsWith("V|")) p.addNewVMerge().setVal(STMerge.RESTART);
				if (x.startsWith("v|")) p.addNewVMerge();
				for (String line : x.replaceFirst("(?s)^(\\d+|V|v)\\|", "").split("\n", -1)) c.addNewP().addNewR().addNewT().setStringValue(line);
			}
		}
	}
	private static byte[] bytes(XWPFDocument d) throws Exception {
		ByteArrayOutputStream o = new ByteArrayOutputStream();
		d.write(o);
		return o.toByteArray();
	}

	public static void main(String[] args) throws Exception {
		XWPFDocument d = new XWPFDocument();
		String[][] jobs = { { "회 사 명", "기 간", "직위", "담 당 업 무" }, { "가상전자 (나무 경유)", "2026.09 – 현재", "프리랜서", "앱 개발\n서버 개발" }, { "다라상사", "2019.04 - 2019.05", "팀원", "웹 개발" } };
		table(d, jobs);
		table(d, new String[] { "V|업무명", "V|참여기간", "V|고객사", "V|근무회사", "2|개발분야", "", "5|개발환경" }, new String[] { "v|", "v|", "v|", "v|", "산업", "응용", "역할", "기종", "OS", "언어", "TOOL", "통신/서버" },
				new String[] { "예약 앱\n정산 앱", "2026.09\n~\n현재", "가상전자", "나무", "", "O", "개발/설계", "", "\nAndroid", "Kotlin, Java", "Git", "Retrofit" },
				new String[] { "프로젝트 상세설명", "11|2025.01~2025.02 기간 고도화\n- Spring, Oracle 연동" },
				new String[] { "쇼핑 웹", "2019.04.01 ~2019.05.31", "다라상사", "다라상사", "유통", "", "개발", "", "", "Java", "", "" });
		StringBuilder t = new StringBuilder(), h = new StringBuilder();
		byte[] b = bytes(d);
		BoHrServiceImpl.wordTable(new XWPFDocument(new ByteArrayInputStream(b)).getTables().get(1), t, h);
		List<Map<String, Object>> r = StaffCareerWord.parse(new ByteArrayInputStream(b));
		eq(r.size(), 2, "프로젝트 수 " + r);
		Map<String, Object> a = r.get(0);
		eq(a.get("PRJ_NM") + "|" + a.get("START_YM") + "|" + a.get("END_YM") + "|" + a.get("CLIENT_NM") + "|" + a.get("COMPANY_NM"), "예약 앱 정산 앱|2026-09||가상전자|나무", "이름·기간");
		eq(a.get("IND_NM") + "|" + a.get("APP_NM") + "|" + a.get("ROLE_NM") + "|" + a.get("OS_NM") + "|" + a.get("LANG_NM") + "|" + a.get("TOOL_NM") + "|" + a.get("ETC_NM"), "||개발, 설계|Android|Kotlin, Java|Git|Retrofit", "칸 맞추기·O 표시 빼기");
		eq(r.get(1).get("START_YM") + "~" + r.get(1).get("END_YM") + r.get(1).get("DETAIL_TX"), "2019-04~2019-05null", "일자가 붙은 기간");
		List<Map<String, Object>> prjs = BoHrServiceImpl.profilePrjs(r);
		eq(prjs.size() + "" + prjs.get(0).get("NM") + String.valueOf(prjs.get(0).get("TEXT")).contains("Spring, Oracle"), "2예약 앱 정산 앱true", "상세설명의 기술");

		// 경력 표만 있는 프로필
		List<Map<String, Object>> j = StaffCareerWord.parseJobs(new ByteArrayInputStream(b));
		eq(j.size() + "|" + j.get(0).get("PRJ_NM") + "|" + j.get(0).get("START_YM") + "|" + j.get(0).get("END_YM") + "|" + j.get(1).get("END_YM"), "2|가상전자 (나무 경유) 앱 개발 서버 개발|2026-09||2019-05", "경력 표");
		XWPFDocument only = new XWPFDocument();
		table(only, jobs);
		eq(StaffCareerWord.parse(new ByteArrayInputStream(bytes(only))).size(), 0, "경력 표를 수행이력으로 잘못 읽지 않음");

		// 미리보기: 합친 칸은 원본 모양, 글은 줄바꿈 자리에 빈칸
		String html = h.toString();
		eq(html.startsWith("<table><tr><td rowspan=\"2\">업무명</td>") && html.contains("<td colspan=\"5\">개발환경</td></tr><tr><td>산업</td>") && html.contains("<td colspan=\"11\">2025.01") && html.contains("예약 앱<br>정산 앱"), true, html);
		eq(t.toString().contains("예약 앱 정산 앱\t2026.09 ~ 현재\t"), true, t.toString());
		System.out.println("OK");
	}

	private static void eq(Object got, Object want, String name) {
		if (!String.valueOf(want).equals(String.valueOf(got))) throw new AssertionError(name + ": " + got + " (기대 " + want + ")");
	}
}