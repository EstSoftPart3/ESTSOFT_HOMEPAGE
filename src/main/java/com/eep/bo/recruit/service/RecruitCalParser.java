package com.eep.bo.recruit.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 모집 캘린더(est.part2) 일정 읽기(plans/recruit-cal-import-spec.html).
 * 「모집(등급 인원) - 사업명」은 RecruitParser 가 그대로 읽고, 여기서는 「인터뷰 - 이름(사업명)」과 설명 속 「인터뷰 보고」만 읽는다.
 * 자체 검사: RecruitCalParserCheck
 */
public final class RecruitCalParser {

	private RecruitCalParser() {}

	private static final Pattern RECRUIT = Pattern.compile("^\\s*모\\s*집\\s*\\(.*?\\)\\s*[-–—]\\s*(.+?)\\s*$");
	private static final Pattern INTERVIEW = Pattern.compile("^\\s*인\\s*터\\s*뷰\\s*[-–—]\\s*([^()]+?)\\s*\\((.+)\\)\\s*$");
	/** 「1. 인터뷰 분위기 :」 같은 보고 칸 제목 */
	private static final Pattern SECTION = Pattern.compile("^\\s*\\d\\s*[.)]\\s*(인터뷰\\s*분위기|질의\\s*응답|답변\\s*못\\s*한\\s*질문|예상\\s*결과|투입\\s*의사)[^:：]*[:：]?\\s*(.*)$");
	private static final Pattern Q = Pattern.compile("^\\s*질\\s*문\\s*[:：]\\s*(.*)$");
	private static final Pattern A = Pattern.compile("^\\s*대\\s*답\\s*[:：]\\s*(.*)$");
	/** 질문 사이의 「- 1.」 같은 번호 줄 */
	private static final Pattern NUM = Pattern.compile("^\\s*-?\\s*\\d{1,2}\\s*\\.?\\s*$");

	/** 모집 일정이면 사업명 부분, 아니면 null */
	public static String recruitTitle(String title) {
		Matcher m = RECRUIT.matcher(s(title));
		return m.matches() ? m.group(1) : null;
	}

	/** 인터뷰 일정이면 {이름, 사업명}, 아니면 null */
	public static String[] interview(String title) {
		Matcher m = INTERVIEW.matcher(s(title));
		return m.matches() ? new String[] { m.group(1).trim(), m.group(2).trim() } : null;
	}

	private static final Pattern PHONE = Pattern.compile("(01[016789])[-.\\s]?(\\d{3,4})[-.\\s]?(\\d{4})");
	private static final Pattern INFO_HEAD = Pattern.compile("인\\s*터\\s*뷰\\s*(정\\s*보|안\\s*내|일\\s*정)|면\\s*접\\s*안\\s*내");
	private static final Pattern LABEL = Pattern.compile("^(장\\s*소|담\\s*당(?:\\s*자)?|연\\s*락(?:\\s*처)?|인\\s*솔\\s*자|일\\s*시|일\\s*자|시\\s*간|기\\s*타|개발자\\s*명)\\s*[:：]\\s*(.*)$");
	private static final Pattern WHEN = Pattern.compile("(\\d{1,2}\\s*[./월]\\s*\\d{1,2}|오[전후]\\s*\\d|\\d{1,2}\\s*:\\s*\\d{2}|\\d{1,2}\\s*시|[월화수목금토일]요일|금일|오늘|내일)");
	private static final Pattern ADDR = Pattern.compile("(서울|경기|인천|부산|대구|대전|광주|울산|세종|강원|충[북남청]|전[북남라]|경[북남상]|제주|[가-힣]{1,5}[구시군]\\s|[가-힣\\d]+(로|길)\\s*\\d|대로|빌딩|센터|타워|\\d+\\s*층|번\\s*출구|역\\s*\\d|사거리)");

	/**
	 * 인터뷰 일정 설명 속 「○○님 인터뷰정보」 묶음 → 장소(PLACE)·인터뷰 담당자(MGR_NM, MGR_TEL)·나머지 안내 줄(GUIDE). 못 읽은 칸은 빈 글.
	 * 묶음은 이름이 든 「인터뷰정보·인터뷰 안내·면접안내」 줄부터 다음 「----」·「[… 보고]」 앞까지. 묶음이 없으면 설명 전체에서 「장소 :」와 전화번호 줄만 본다(안내는 비움).
	 */
	public static Map<String, String> intvInfo(String desc, String name) {
		String[] lines = RecruitParser.stripHtml(s(desc)).replace((char) 0xA0, ' ').split("\\r?\\n"); // 붙여 넣은 글의 nbsp
		int head = -1;
		for (int i = 0; i < lines.length; i++) if (INFO_HEAD.matcher(lines[i]).find() && !lines[i].contains("보고") && (head < 0 || lines[i].contains(s(name)) || !lines[head].contains(s(name)))) head = i;
		if (head >= 0 && !lines[head].contains(s(name))) for (int i = 0; i < lines.length; i++) if (INFO_HEAD.matcher(lines[i]).find() && lines[i].contains(s(name))) { head = i; break; }
		List<String> block = new ArrayList<>();
		boolean whole = head < 0;
		for (int i = whole ? 0 : head + 1; i < lines.length; i++) {
			String t = lines[i].trim();
			if (!whole && (t.matches("^[-=_~]{3,}.*") || t.matches("^\\[.*보\\s*고.*\\].*") || (INFO_HEAD.matcher(t).find() && !block.isEmpty()))) break;
			if (whole && t.matches("^\\[.*보\\s*고.*\\].*")) break;
			block.add(t);
		}
		String place = "", mgr = "", tel = "", prev = "";
		List<String> guide = new ArrayList<>();
		for (String raw : block) {
			String t = raw.replaceFirst("^[-·•*※>\\s]+", "").trim();
			if (t.isEmpty()) { prev = ""; continue; }
			Matcher lb = LABEL.matcher(t), ph = PHONE.matcher(t);
			String label = lb.matches() ? lb.group(1).replaceAll("\\s", "") : "", val = lb.matches() ? lb.group(2).trim() : t;
			if ("장소".equals(label)) { if (whole || place.isEmpty()) { place = placeOf(val, guide); } prev = ""; continue; }
			if (ph.find()) {
				if (tel.isEmpty()) {
					tel = ph.group(1) + "-" + ph.group(2) + "-" + ph.group(3);
					String nm = val.substring(0, Math.max(0, val.indexOf(ph.group()))).replaceAll("[(（\\[]\\s*$", "");
					int cut = Math.max(nm.lastIndexOf('/'), nm.lastIndexOf(':'));
					nm = (cut >= 0 ? nm.substring(cut + 1) : nm).replaceAll("(장소\\s*)?도착\\s*시|에게|님께|으로|연락|전화|담당(자)?|인솔자|\\bpm\\b", "").replaceAll("\\s+", " ").trim();
					if (nm.isEmpty()) nm = prev.replaceAll("님$", "").trim();
					mgr = nm;
					if (!nm.isEmpty() && nm.equals(prev.replaceAll("님$", "").trim())) guide.remove(prev);
				}
				prev = "";
				continue;
			}
			if (whole) { prev = t; continue; }
			if (Arrays.asList("일시", "일자", "시간", "개발자명").contains(label) || (label.isEmpty() && WHEN.matcher(t).find() && t.length() < 40 && !ADDR.matcher(t).find())
					|| t.matches("^[가-힣]{2,4}\\s*[:：].*") && WHEN.matcher(t).find()) { prev = ""; continue; }
			if (place.isEmpty() && label.isEmpty() && ADDR.matcher(t).find()) {
				place = placeOf(t, guide);
				prev = ""; continue;
			}
			String g = "기타".equals(label) ? val : t;
			guide.add(g);
			prev = g;
		}
		Map<String, String> out = new LinkedHashMap<>();
		out.put("PLACE", cut(place, 300));
		out.put("MGR_NM", cut(mgr, 100));
		out.put("MGR_TEL", tel);
		out.put("GUIDE", whole ? "" : cut(String.join("\n", guide), 500));
		return out;
	}

	/** 「…1층 로비에서 전화주세요」 같은 꼬리는 떼어 안내로 */
	private static String placeOf(String t, List<String> guide) {
		Matcher tail = Pattern.compile("^(.*?)\\s*에서\\s*(전화\\s*주세요|전화)\\.?$").matcher(t);
		if (!tail.matches() || tail.group(1).isEmpty()) return t;
		guide.add("도착하면 전화해 주세요.");
		return tail.group(1);
	}

	/** 사업명 비교용: 띄어쓰기·괄호·따옴표·구분 기호를 빼고 소문자 */
	public static String key(String s) {
		return s(s).toLowerCase().replaceAll("[\\s\\[\\]()（）\"'“”‘’\\-–—_·.,/:]", "");
	}

	/**
	 * 설명 속 인터뷰 보고 → 인터뷰 기록 칸(mood·qa·memo). 보고가 없으면 null.
	 * moods 는 분위기 칩 목록(같은 글이면 분위기 칩으로, 아니면 메모에)
	 */
	public static Map<String, Object> report(String desc, List<String> moods) {
		String text = RecruitParser.stripHtml(s(desc));
		List<Map<String, String>> qa = new ArrayList<>();
		Map<String, StringBuilder> sec = new LinkedHashMap<>();
		String cur = null;
		Map<String, String> pair = null;
		StringBuilder field = null; // 지금 이어 붙이는 질문 또는 대답
		for (String line : text.split("\\r?\\n")) {
			Matcher m;
			if ((m = SECTION.matcher(line)).matches()) {
				cur = m.group(1).replaceAll("\\s", "");
				sec.put(cur, new StringBuilder(m.group(2).trim()));
				field = null;
				continue;
			}
			if ((m = Q.matcher(line)).matches()) {
				pair = new LinkedHashMap<>();
				pair.put("q", m.group(1).trim());
				pair.put("a", "");
				qa.add(pair);
				field = new StringBuilder(m.group(1).trim());
				cur = "Q";
				continue;
			}
			if ((m = A.matcher(line)).matches() && pair != null) {
				field = new StringBuilder(m.group(1).trim());
				cur = "A";
				pair.put("a", field.toString());
				continue;
			}
			String t = line.trim();
			if (t.isEmpty() || NUM.matcher(t).matches() || t.matches("-{5,}")) continue;
			if (("Q".equals(cur) || "A".equals(cur)) && pair != null && field != null) {
				field.append(field.length() > 0 ? " " : "").append(t);
				pair.put("Q".equals(cur) ? "q" : "a", field.toString());
			} else if (cur != null && sec.containsKey(cur)) {
				StringBuilder b = sec.get(cur);
				b.append(b.length() > 0 ? " " : "").append(t);
			}
		}
		if (qa.isEmpty() && sec.isEmpty()) return null;
		Map<String, Object> out = new LinkedHashMap<>();
		String mood = sec.containsKey("인터뷰분위기") ? sec.get("인터뷰분위기").toString().trim() : "";
		if (!mood.isEmpty() && moods != null && moods.contains(mood)) out.put("mood", mood);
		out.put("qa", qa);
		List<String> memo = new ArrayList<>();
		if (!mood.isEmpty() && !out.containsKey("mood")) memo.add("분위기: " + mood);
		String[][] names = { { "답변못한질문", "답변 못한 질문" }, { "예상결과", "예상 결과" }, { "투입의사", "투입 의사" } };
		for (String[] n : names) if (sec.containsKey(n[0]) && sec.get(n[0]).toString().trim().length() > 0) memo.add(n[1] + ": " + sec.get(n[0]).toString().trim());
		out.put("memo", cut(String.join("\n", memo), 1000));
		return out;
	}

	private static String s(Object v) {
		return v == null ? "" : String.valueOf(v);
	}

	private static String cut(String s, int max) {
		return s.length() <= max ? s : s.substring(0, max);
	}
}
