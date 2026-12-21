package com.eep.bo.hr.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 면접결과 기록(INTV_NOTE)을 인사카드에 넣을 모양으로 바꾼다: 주요 프로젝트 → 수행이력 줄, 자격증 → 교육·자격 줄, 보고 문구. DB 는 만지지 않는다 */
class IntvNoteCard {

	private static final String YM = "\\d{4}-(0[1-9]|1[0-2])";
	/** 예전 기록은 이름 뒤에 「(2024.03 ~ 2025.02)」 로 기간이 붙어 있다. 끝이 없거나 글이면 진행중 */
	private static final Pattern OLD_PERIOD = Pattern.compile("^(.*\\S)\\s*\\((\\d{4})[.-](\\d{2})\\s*~\\s*(?:(\\d{4})[.-](\\d{2})|[^()]*)\\)$");
	/** 프론트·백엔드 칩 중 수행이력 「언어」 칸에 갈 것. 나머지는 FRAMEWORK 칸 */
	private static final Set<String> LANGS = new HashSet<>(Arrays.asList("java", "javascript", "typescript", "jsp", "python", "c", "c#", "c++", "php", "html", "html5", "css", "css3", "kotlin", "sql", "pl/sql", "asp", "go", "ruby", "scala", "swift", "dart", "r"));
	private static final Set<String> OS = new HashSet<>(Arrays.asList("linux", "unix", "windows", "aix", "hp-ux", "centos", "ubuntu"));

	/**
	 * 프로필 표에서 읽은 줄 + 면접결과의 주요 프로젝트. 같은 프로젝트(이름, 시작월)는 한 줄로 두고 프로필 값이 먼저, 빈 칸만 면접결과로 채운다.
	 * 수행이력은 기간이 꼭 있어야 해서 기간이 없거나 틀린 것은 빼고 이름을 skipped 에 담는다
	 */
	static List<Map<String, Object>> careers(List<Map<String, Object>> profile, Object project, List<String> skipped) {
		List<Map<String, Object>> out = new ArrayList<>();
		for (Map<String, Object> r : profile) {
			if (dated(r)) out.add(new LinkedHashMap<>(r));
			else skipped.add(s(r.get("PRJ_NM")));
		}
		int fromProfile = out.size();
		for (Object o : list(project)) {
			Map<String, Object> p = row(o);
			String nm = s(p.get("PRJ_NM")), start = s(p.get("START_YM"));
			if (nm.isEmpty() || nm.equals("프로젝트 외 경험") && start.isEmpty()) continue;
			Map<String, Object> same = null;
			for (Map<String, Object> r : out.subList(0, fromProfile)) {
				if (same == null && key(nm).equals(key(s(r.get("PRJ_NM")))) && (start.isEmpty() || start.equals(s(r.get("START_YM"))))) same = r;
			}
			if (same != null) {
				for (Map.Entry<String, Object> e : p.entrySet()) if (!e.getKey().endsWith("_YM") && s(same.get(e.getKey())).isEmpty()) same.put(e.getKey(), e.getValue());
			} else if (dated(p) && !"N".equals(p.get("END"))) out.add(p);
			else skipped.add(nm);
		}
		return out;
	}

	/** 프로젝트 카드 하나 → 수행이력 칸. 끝월이 비었는데 진행중도 아니면 END=N */
	private static Map<String, Object> row(Object o) {
		Map<?, ?> p = o instanceof Map ? (Map<?, ?>) o : Collections.singletonMap("nm", o);
		String nm = s(p.get("nm")), from = s(p.get("from")), to = s(p.get("to"));
		boolean now = "Y".equals(p.get("now"));
		Matcher m = OLD_PERIOD.matcher(nm);
		if (from.isEmpty() && m.matches()) {
			nm = m.group(1);
			from = m.group(2) + "-" + m.group(3);
			to = m.group(4) == null ? "" : m.group(4) + "-" + m.group(5);
			now = to.isEmpty();
		}
		List<String> roles = new ArrayList<>(), langs = new ArrayList<>(), fws = new ArrayList<>(), os = new ArrayList<>(), tools = new ArrayList<>();
		for (String x : strs(p.get("work"))) if (!x.equals("상관없음")) roles.add(x);
		for (String x : strs(p.get("pos"))) roles.addAll(Arrays.asList(x.split("·")));
		for (String x : strs(p.get("fe"))) (LANGS.contains(x.toLowerCase()) ? langs : fws).add(x);
		for (String x : strs(p.get("be"))) (LANGS.contains(x.toLowerCase()) ? langs : fws).add(x);
		fws.addAll(strs(p.get("fw")));
		for (String x : strs(p.get("sp"))) (OS.contains(x.toLowerCase()) ? os : tools).add(x);
		Map<String, Object> r = new LinkedHashMap<>();
		r.put("PRJ_NM", nm);
		r.put("START_YM", from);
		r.put("END_YM", now ? "" : to);
		if (!now && to.isEmpty()) r.put("END", "N");
		r.put("ROLE_NM", join(roles, 100)); // 숫자는 표의 칸 길이
		r.put("IND_NM", join(strs(p.get("domain")), 200));
		r.put("LANG_NM", join(langs, 500));
		r.put("FRAMEWORK_NM", join(fws, 500));
		r.put("DBMS_NM", join(strs(p.get("db")), 500));
		r.put("OS_NM", join(os, 200));
		r.put("TOOL_NM", join(tools, 500));
		return r;
	}

	private static boolean dated(Map<String, Object> r) {
		String a = s(r.get("START_YM")), b = s(r.get("END_YM"));
		return !s(r.get("PRJ_NM")).isEmpty() && a.matches(YM) && (b.isEmpty() || b.matches(YM) && b.compareTo(a) >= 0);
	}

	/** 인사카드 「정보처리기사」 칸: 취득일, 날짜를 안 적었으면 「취득」, 없으면 빈 글 */
	static String engineerCert(Object certs, Object dates) {
		return strs(certs).contains("정보처리기사") ? s(date(dates, "정보처리기사")).isEmpty() ? "취득" : s(date(dates, "정보처리기사")) : "";
	}

	/** 나머지 자격증 {이름, 취득월 yyyy-MM 또는 빈 글}. 교육·자격 목록에 한 줄씩 넣는다 */
	static List<String[]> otherCerts(Object certs, Object dates) {
		List<String[]> out = new ArrayList<>();
		for (String c : strs(certs)) {
			if (c.equals("정보처리기사") || c.equals("없음")) continue;
			String d = s(date(dates, c)).replace('.', '-');
			d = d.length() >= 7 ? d.substring(0, 7) : "";
			out.add(new String[] { c.length() > 100 ? c.substring(0, 100) : c, d.matches(YM) ? d : "" });
		}
		return out;
	}

	private static final String[][] REPORT = { { "일정", "sched" }, { "희망 투입지역", "area" }, { "불가 지역", "areaNo" }, { "출퇴근 최대", "commute" }, { "병역", "military" }, { "결혼", "married" }, { "기타", "etc" },
			{ "성격 · 말투", "pers" }, { "소통", "comm" }, { "추천도", "verdict" }, { "지원등급", "grade" }, { "연차", "years" }, { "희망 계약방식", "contract" }, { "자동지원", "auto" } };

	/** 비고에 넣을 면접결과. 면접 화면에서 등록하면 화면이 만든 보고 문구를 쓰고, 미등록 합격자 팝업처럼 문구가 없을 때만 이것을 쓴다. 빈 항목은 뺀다 */
	static String report(String name, Map<String, Object> n) {
		List<String> out = new ArrayList<>();
		for (String[] f : REPORT) add(out, f[0], join(strs(n.get(f[1])), 5000));
		for (Object o : list(n.get("project"))) {
			Map<String, Object> r = row(o);
			String from = s(r.get("START_YM"));
			add(out, "주요 프로젝트", s(r.get("PRJ_NM")) + (from.isEmpty() ? "" : " (" + from + " ~ " + s(r.get("END_YM")) + ")"));
		}
		add(out, "직전 연봉(만원)", s(n.get("prevYear")));
		add(out, "메모", s(n.get("memo")));
		return out.isEmpty() ? "" : "[" + name + " 면접결과]\n" + String.join("\n", out);
	}

	private static void add(List<String> out, String label, String v) {
		if (!v.isEmpty()) out.add("-" + label + " : " + v);
	}

	private static Object date(Object dates, String cert) {
		return dates instanceof Map ? ((Map<?, ?>) dates).get(cert) : null;
	}

	private static Collection<?> list(Object v) {
		return v instanceof Collection ? (Collection<?>) v : s(v).isEmpty() ? Collections.emptyList() : Collections.singletonList(v);
	}

	private static List<String> strs(Object v) {
		List<String> out = new ArrayList<>();
		for (Object x : list(v)) if (!s(x).isEmpty() && !out.contains(s(x))) out.add(s(x));
		return out;
	}

	/** 쉼표로 잇되 칸 길이를 넘으면 뒤 값을 통째로 뺀다 */
	private static String join(List<String> vs, int max) {
		StringBuilder b = new StringBuilder();
		for (String v : new java.util.LinkedHashSet<>(vs)) if (b.length() + v.length() + 2 <= max) b.append(b.length() == 0 ? "" : ", ").append(v);
		return b.toString();
	}

	private static String key(String nm) {
		return nm.replaceAll("\\s", "").toLowerCase();
	}

	private static String s(Object v) {
		return v == null ? "" : v.toString().trim();
	}
}
