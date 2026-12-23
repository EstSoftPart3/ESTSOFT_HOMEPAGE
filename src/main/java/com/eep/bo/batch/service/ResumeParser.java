package com.eep.bo.batch.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 이력서 PDF 글자에서 면접관리 칸 값을 뽑는다. 사람인·잡코리아 출력본 기준이고, 못 찾은 칸은 넣지 않는다.
 * 주민등록번호 등 나머지 내용은 읽지 않으며 원문은 어디에도 저장하지 않는다.
 */
public final class ResumeParser {

	private static final Pattern NOISE = Pattern.compile("saramin\\.co\\.kr|^about:blank|^\\d{2}\\. \\d{1,2}\\. \\d{1,2}\\. 오[전후] .*(인쇄|인쇄하기)$");
	private static final Pattern PERSON = Pattern.compile("^(?:(남|여),\\s*)?\\d{4}년?\\s*\\((?:만\\s*)?(\\d{1,2})세\\)$");
	// 형식을 모르는 이력서: 줄 어디에든 "(이름) 남, 1997년 (만 29세)" 같은 조각이 있으면 쓴다
	private static final Pattern PERSON_ANY = Pattern.compile("(?:([가-힣]{2,4})\\s+)?(남|여)\\s*[,/·]?\\s*(?:19|20)\\d{2}\\s*년?\\s*\\(?\\s*(?:만\\s*)?(\\d{1,2})\\s*세");
	private static final Pattern PHONE = Pattern.compile("(?<!\\d)(01[016789])[-. ]?(\\d{3,4})[-. ]?(\\d{4})(?!\\d)");
	private static final Pattern ADDR_LABEL = Pattern.compile("^(?:주소|현주소|거주지)\\s*[:：]?\\s*(.+)$");
	// 파일명의 이름: "개발자 모집_홍길동_20261117.pdf", "홍길동 지원자 이력서.pdf", "홍길동_이력서.pdf"
	private static final Pattern FILE_NAME = Pattern.compile("(?:^|[_\\s-])([가-힣]{2,4})(?=_\\d{6,8}|\\s*(?:님\\s*)?(?:지원자|이력서)|[_\\s-]+이력서)");
	private static final Pattern MAIL = Pattern.compile("^[\\w.+-]+@[\\w.-]+$");
	private static final Pattern EDU_HEAD = Pattern.compile("^학력\\s+(?:대학|고등|대학원|중학|초등|검정|박사|석사)\\S*(?:\\(\\S+\\))?\\s*(\\S*)$");
	private static final Pattern EDU_ROW = Pattern.compile("^(?:\\d{4}\\.\\d{2}\\s*~\\s*(?:\\d{4}\\.\\d{2})?\\s*|(?:졸업예정|졸업|중퇴|휴학|재학중?)\\s+)(.+)$");
	private static final Pattern SECTION = Pattern.compile("^(학력\\s|경력\\s*총|경력기술서|자격/어학/수상|경험/활동/교육|교육이수|포트폴리오|자기소개|나의 스킬|스킬$|자격증$|간략 소개|취업우대|희망근무|주/야간|병역)");
	private static final Pattern CAREER_TOTAL = Pattern.compile("^경력\\s*총\\s*(.+)$");
	// 사람인: 2022.01 ~ 2022.02 회사 부서 · 직급 / 잡코리아: 회사 2022.09~2023.11
	private static final Pattern JOB_SARAMIN = Pattern.compile("^\\d{4}\\.\\d{2}\\s*~\\s*(\\d{4}\\.\\d{2}|재직중)\\s+(\\S+).*$");
	private static final Pattern JOB_JOBKOREA = Pattern.compile("^(.+?)\\s+\\d{4}\\.\\d{2}\\s*~\\s*(\\d{4}\\.\\d{2}|재직중)$");
	private static final Pattern PERIOD = Pattern.compile("(\\d+년(?:\\s*\\d+개월)?|\\d+개월)$");
	private static final Pattern LANG_ROW = Pattern.compile("^\\d{4}\\.\\d{2}\\s+(.+\\S)\\s+(영어|일본어|중국어|힌디어|포르투갈어|러시아어|독일어|인도네시아어|프랑스어|베트남어|스페인어)$");
	private static final Map<String, String> LANG_CODES = new HashMap<>();
	static {
		String[][] codes = { { "영어", "EN" }, { "일본어", "JA" }, { "중국어", "ZH" }, { "힌디어", "HI" }, { "포르투갈어", "PT" }, { "러시아어", "RU" },
				{ "독일어", "DE" }, { "인도네시아어", "ID" }, { "프랑스어", "FR" }, { "베트남어", "VI" }, { "스페인어", "ES" } };
		for (String[] c : codes) {
			LANG_CODES.put(c[0], c[1]);
		}
	}

	private ResumeParser() {
	}

	/**
	 * 형식을 모르는 이력서까지 받는 화면용. parse 결과에 이름(APLY_NM)·연락처(PHONE)·지원 사이트(APLY_ROUTE)를 더한다.
	 * 이름은 파일명이 먼저고, 없으면 성별·나이 줄 앞의 이름을 쓴다.
	 */
	public static Map<String, Object> parseAny(String text, String fileName) {
		Map<String, Object> row = parse(text);
		Matcher any = PERSON_ANY.matcher(text);
		if (any.find()) {
			row.putIfAbsent("GENDER", "남".equals(any.group(2)) ? "M" : "F");
			row.putIfAbsent("AGE", any.group(3));
			if (any.group(1) != null) {
				row.put("APLY_NM", any.group(1));
			}
		}
		Matcher name = FILE_NAME.matcher(fileName == null ? "" : fileName.replaceAll("\\.pdf$", ""));
		if (name.find()) {
			row.put("APLY_NM", name.group(1));
		}
		Matcher phone = PHONE.matcher(text);
		if (phone.find()) {
			row.put("PHONE", phone.group(1) + "-" + phone.group(2) + "-" + phone.group(3));
		}
		if (!row.containsKey("ADDR")) {
			for (String line : text.replace("\r", "").split("\n")) {
				Matcher addr = ADDR_LABEL.matcher(line.trim());
				if (addr.matches()) {
					row.put("ADDR", cut(addr.group(1).trim(), 200));
					break;
				}
			}
		}
		// 구분: '경력 총 1년 2개월'처럼 기간이 적혀 있으면 경력, 신입이거나 경력 기간이 없으면 신입(화면에서 저장 전에 바꾼다)
		Matcher total = Pattern.compile("(?m)^\\s*경력\\s*총\\s*(.+)$").matcher(text);
		row.put("HIRE_CD", total.find() && total.group(1).matches(".*\\d+\\s*(년|개월).*") ? "EXP" : "NEW");
		String lower = text.toLowerCase();
		if (lower.contains("saramin")) {
			row.put("APLY_ROUTE", "SARAMIN");
		} else if (lower.contains("jobkorea")) {
			row.put("APLY_ROUTE", "JOBKOREA");
		}
		return row;
	}

	/** @return 찾은 칸만 든 맵: GENDER, AGE, ADDR, EDU, CAREER, LANG, LANG_NOTE */
	public static Map<String, Object> parse(String text) {
		List<String> lines = new ArrayList<>();
		for (String raw : text.replace("\r", "").split("\n")) {
			String line = raw.trim();
			if (!line.isEmpty() && !NOISE.matcher(line).find()) {
				lines.add(line);
			}
		}
		Map<String, Object> row = new LinkedHashMap<>();
		person(lines, row);
		address(lines, row);
		education(lines, row);
		career(lines, row);
		language(lines, row);
		return row;
	}

	private static void person(List<String> lines, Map<String, Object> row) {
		for (String line : lines) {
			Matcher m = PERSON.matcher(line);
			if (m.matches()) {
				if (m.group(1) != null) {
					row.put("GENDER", "남".equals(m.group(1)) ? "M" : "F");
				}
				row.put("AGE", m.group(2));
				return;
			}
		}
	}

	private static void address(List<String> lines, Map<String, Object> row) {
		String addr = null;
		for (int i = 0; i < lines.size() && addr == null; i++) {
			String line = lines.get(i);
			if (line.startsWith("주소 ")) {
				addr = line.substring(3).replaceFirst("^\\(\\d{5}\\)\\s*", "");
			} else if (MAIL.matcher(line).matches() && i + 1 < lines.size() && !SECTION.matcher(lines.get(i + 1)).find()) {
				addr = lines.get(i + 1); // 잡코리아: 메일 다음 줄이 주소다
			}
		}
		if (addr != null && !addr.trim().isEmpty()) {
			row.put("ADDR", cut(addr.trim(), 200));
		}
	}

	private static void education(List<String> lines, Map<String, Object> row) {
		for (int i = 0; i < lines.size(); i++) {
			Matcher head = EDU_HEAD.matcher(lines.get(i));
			if (!head.matches()) {
				continue;
			}
			if (i + 1 >= lines.size() || SECTION.matcher(lines.get(i + 1)).find()) {
				return;
			}
			Matcher school = EDU_ROW.matcher(lines.get(i + 1));
			// 잡코리아는 학교 이름 뒤에 기간이 붙어 나온다
			String name = (school.matches() ? school.group(1).trim() : lines.get(i + 1)).replaceAll("\\s*\\d{4}\\.\\d{2}\\s*~\\s*(?:\\d{4}\\.\\d{2})?", "").trim();
			row.put("EDU", cut((name + " " + head.group(1)).trim(), 200));
			return;
		}
	}

	private static final Pattern TOTAL = Pattern.compile("\\d+\\s*년(?:\\s*\\d+\\s*개월)?|\\d+\\s*개월");

	/** 이력서에 적힌 총 경력과 회사별 기간. 예) 총 7개월 · 비트맥스 5개월, 소만사 2개월. 화면(careerSum)은 앞의 「총」 을 쓴다(겹친 기간·재직중 때문에 합과 다를 수 있다) */
	private static void career(List<String> lines, Map<String, Object> row) {
		for (int i = 0; i < lines.size(); i++) {
			Matcher total = CAREER_TOTAL.matcher(lines.get(i));
			if (total.matches()) {
				List<String> jobs = jobs(lines, i + 1);
				if (!jobs.isEmpty()) {
					Matcher t = TOTAL.matcher(total.group(1));
					row.put("CAREER", cut((t.find() ? "총 " + t.group() + " · " : "") + String.join(", ", jobs), 500));
				}
				return;
			}
		}
	}

	/** old 가 now 의 회사 목록을 중간에서 자른 값인지(한 번 하는 다시 읽기에서 사람이 고친 값을 지키는 기준) */
	static boolean isLonger(String old, String now) {
		return now != null && now.replaceFirst("^총 [\\d년개월 ]+ · ", "").startsWith(old + ", ");
	}

	private static List<String> jobs(List<String> lines, int from) {
		List<String> jobs = new ArrayList<>();
		for (int i = from; i < lines.size(); i++) {
			String line = lines.get(i);
			if (SECTION.matcher(line).find()) {
				break;
			}
			Matcher saramin = JOB_SARAMIN.matcher(line), jobkorea = JOB_JOBKOREA.matcher(line);
			String company = saramin.matches() ? saramin.group(2) : jobkorea.matches() ? jobkorea.group(1).trim() : null;
			if (company == null) {
				continue;
			}
			boolean current = line.contains("재직중");
			Matcher period = i + 1 < lines.size() ? PERIOD.matcher(lines.get(i + 1)) : null;
			jobs.add(company + (period != null && period.find() ? " " + period.group(1) : current ? " 재직중" : ""));
		}
		return jobs;
	}

	private static void language(List<String> lines, Map<String, Object> row) {
		Set<String> codes = new LinkedHashSet<>(), notes = new LinkedHashSet<>();
		for (String line : lines) {
			Matcher m = LANG_ROW.matcher(line);
			if (m.matches()) {
				codes.add(LANG_CODES.get(m.group(2)));
				notes.add(m.group(2) + " " + m.group(1));
			}
		}
		if (!codes.isEmpty()) {
			row.put("LANG", String.join(",", codes));
			row.put("LANG_NOTE", cut(String.join(", ", notes), 500));
		}
	}

	// ── 서류 종류 ──

	private static final Pattern GRADE_NAME = Pattern.compile("(초급|중급|고급|특급)(?![가-힣])");

	public static boolean isPdf(byte[] b) {
		return b != null && b.length > 4 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F';
	}

	/** 파일 이름이 프로필인지: 「프로필」 이나 등급이 든 이름(이름_중급.pdf). 「이력서」·「포트폴리오」 가 들면 아니다 */
	public static boolean isProfile(String fileName) {
		String n = java.text.Normalizer.normalize(fileName == null ? "" : fileName, java.text.Normalizer.Form.NFC);
		return !n.contains("이력서") && !n.contains("포트폴리오") && (n.contains("프로필") || GRADE_NAME.matcher(n).find());
	}

	/** PDF 의 종류. 이름으로 모르면 내용(이력카드 양식 제목)으로 가린다 */
	public static String kindOf(String fileName, String text) {
		String n = java.text.Normalizer.normalize(fileName == null ? "" : fileName, java.text.Normalizer.Form.NFC);
		if (isProfile(n)) return "PROFILE";
		if (n.contains("포트폴리오")) return "PORTFOLIO";
		return !n.contains("이력서") && text.replaceAll("\\s+", "").toUpperCase().matches("(?s).*(SKILLINVENTORY|개인이력카드).*") ? "PROFILE" : "RESUME";
	}

	private static final Pattern PROFILE_FILE = Pattern.compile("^(?:프로필[_\\s-]*)?([가-힣]{2,4})(?=[_\\s.(-])");
	private static final Pattern PROFILE_NM = Pattern.compile("성\\s*명\\s*[:：]?\\s*([가-힣]{2,4})(?![가-힣])");
	private static final Pattern PROFILE_ADDR = Pattern.compile("주\\s*소[\\s:：]+([가-힣][^\\t\\n]{4,})");

	/** 프로필(이력카드)에서 면접자 칸 값. 프로필은 경력직만 쓴다 */
	public static Map<String, Object> parseProfile(String text, String fileName) {
		Map<String, Object> row = parseAny(text, fileName);
		row.remove("EDU"); // 이력서 양식의 학력 줄이 아니다
		row.put("HIRE_CD", "EXP");
		row.put("KIND", "PROFILE");
		Matcher file = PROFILE_FILE.matcher(java.text.Normalizer.normalize(fileName == null ? "" : fileName, java.text.Normalizer.Form.NFC)), nm = PROFILE_NM.matcher(text), addr = PROFILE_ADDR.matcher(text);
		if (nm.find()) row.put("APLY_NM", nm.group(1));
		else if (file.find()) row.put("APLY_NM", file.group(1));
		if (!row.containsKey("ADDR") && addr.find()) row.put("ADDR", cut(addr.group(1).trim(), 200));
		return row;
	}

	// ── 면접결과 자동 입력 ──

	public static final int MAX_PRJS = 50; // 잘못 읽은 서류가 화면을 채우지 않게 하는 끝값
	private static final String YM = "((?:19|20)\\d{2})\\s*[./년-]\\s*(\\d{1,2})(?:\\s*[./월-]\\s*(\\d{1,2})(?!\\d))?\\s*[월일.]?";
	private static final Pattern DATE = Pattern.compile("(?<!\\d)" + YM);
	private static final String RANGE = YM + "\\s*[~～–-]\\s*(?:" + YM + "|현재|진행\\s*중|재직\\s*중)?";
	private static final Pattern SCHOOL = Pattern.compile("([가-힣A-Za-z]{2,20}?(?:고등학교|대학교|대학원|대학|고교|여고|대(?=\\s+\\S+(?:학과|학부|전공)\\s)))(?![가-힣])((?:\\s*\\([^)]*\\))*)");
	private static final Pattern STATE = Pattern.compile("졸업\\s*예정|재학\\s*중?|중퇴|휴학|수료|졸업");
	private static final Pattern MAJOR = Pattern.compile("([가-힣A-Za-z·]{2,20}(?:학과|학부|전공|계열|공학|과))(?![가-힣])");
	private static final Pattern NOT_SCHOOL = Pattern.compile("산학협력|병원|연구|행사|사업|시스템|구축|프로젝트|개발");
	private static final Pattern KNOWN_CERT = Pattern.compile("정보처리산업기사|정보처리기사|정보처리기능사|정보보안산업기사|정보보안기사|리눅스마스터\\s*\\d급|네트워크관리사\\s*\\d급|컴퓨터활용능력\\s*\\d급|빅데이터분석기사|전자계산기조직응용기사|(?<![A-Za-z])(?:SQLD|SQLP|ADsP|ADP|OCJP|OCP|OCA|CCNA|PMP|CISSP|CISA)(?![A-Za-z])");
	private static final Pattern NOT_CERT = Pattern.compile("(?i)필기|예정|준비|응시|불합격|수상|대회|장려|우수|최우수|대상|JLPT|OPIC|오픽|TOEIC|토익|토플|TOEFL|TEPS|HSK|IELTS|JPT");
	private static final Pattern CERT_SECTION = Pattern.compile("^(?:자격/어학/수상|자격증?|자격\\s*사항|보유\\s*자격증?|취득\\s*자격증?)$");
	private static final Pattern PRJ_PERIOD = Pattern.compile("(?<!\\d)" + RANGE);
	private static final Pattern PRJ_LABEL = Pattern.compile("^[^가-힣A-Za-z]{0,6}(?:프로젝트\\s*명|프로젝트|과제명|사업명)\\s*[:：\\]]\\s*(\\S.*)$");
	private static final Pattern PRJ_FRONT = Pattern.compile("^[^가-힣A-Za-z\\d]{0,4}" + RANGE + "[)\\]\\s:|]*(\\S.*)$"), PRJ_BACK = Pattern.compile("^(.*[가-힣A-Za-z)].*?)[\\s(\\[|:]*" + RANGE + "[)\\]\\s]*$");
	private static final Pattern PRJ_WORD = Pattern.compile("프로젝트|구축|고도화|차세대|시스템|플랫폼|서비스|개발|운영|유지보수|쇼핑몰|홈페이지|사이트"), NOT_PRJ = Pattern.compile(" · |과정|교육|학원|아카데미|부트캠프|캠퍼스|대학|고등학교|(?:사원|대리|과장|차장|부장|주임|인턴|선임|책임|수석|팀장)$");
	private static final Pattern PREV_PAY = Pattern.compile("연봉\\s*[:：]?\\s*(\\d{1,2},?\\d{3})\\s*만");

	/**
	 * 면접결과 칸을 채울 값. 못 찾은 것은 넣지 않는다.
	 * HS·UNIV {NM, MAJOR, ENTR, GRAD}, CERTS [{NM, DT}], PRJS [{NM, FROM, TO, TEXT}](FROM·TO 는 yyyy-MM, 기간을 못 찾으면 없고 TO 가 비면 진행중), PREV_YEAR 직전 연봉(만원), SKILLS 스킬 목록 줄들
	 */
	public static Map<String, Object> details(String text) {
		List<String> lines = new ArrayList<>();
		for (String raw : text.replace("\r", "").split("\n")) {
			String line = raw.trim();
			if (!line.isEmpty() && !NOISE.matcher(line).find()) lines.add(line);
		}
		Map<String, Object> out = new LinkedHashMap<>();
		skills(lines, out);
		lines = splitCard(lines);
		schools(lines, out);
		certs(lines, out);
		projects(lines, out);
		for (String line : lines) {
			Matcher m = PREV_PAY.matcher(line);
			if (!line.contains("희망") && m.find()) {
				out.put("PREV_YEAR", m.group(1).replace(",", ""));
				break;
			}
		}
		return out;
	}

	private static final Pattern SKILL_HEAD = Pattern.compile("^(?:나의\\s*스킬|보유\\s*(?:스킬|기술)|스킬)\\s*:?\\s*(.*)$");
	private static final Pattern SKILL_END = Pattern.compile("^(?:학력|경력|자격|병역|어학|수상|포트폴리오|자기소개|우대|희망|교육|활동)|습니다|\\d{4}");

	/** 이력서의 스킬 목록 줄들(SKILLS). 이름으로 나누는 것은 선택지를 아는 화면이 한다 */
	private static void skills(List<String> lines, Map<String, Object> out) {
		for (int i = 0; i < lines.size(); i++) {
			Matcher m = SKILL_HEAD.matcher(lines.get(i));
			if (!m.matches()) continue;
			List<String> got = new ArrayList<>();
			if (!m.group(1).isEmpty()) got.add(m.group(1));
			for (int j = i + 1; j < lines.size() && got.size() < 8 && !SECTION.matcher(lines.get(j)).find() && !SKILL_END.matcher(lines.get(j)).find(); j++) got.add(lines.get(j));
			if (!got.isEmpty()) {
				out.put("SKILLS", got);
				return;
			}
		}
	}

	private static final Pattern CARD_HEAD = Pattern.compile("^학\\s*력(?:\\s*사항)?\\s+자\\s*격\\s*증?\\s*명?(?:\\s+취\\s*득\\s*(?:년\\s*월\\s*)?일?)?$");
	private static final Pattern CARD_END = Pattern.compile("회\\s*사\\s*명|교\\s*육\\s*기\\s*관|^근\\s*무|^경\\s*력|^구\\s*분");

	/**
	 * 이력카드의 「학력 | 자격증명 | 취득일」 표는 학교와 자격증이 한 줄에 나란히 나온다.
	 * 그 줄을 학력 구역과 자격증 구역으로 나눠, 아래 schools·certs 가 다른 양식과 같이 읽게 한다
	 */
	private static List<String> splitCard(List<String> lines) {
		int head = -1;
		for (int i = 0; i < lines.size() && head < 0; i++) if (CARD_HEAD.matcher(lines.get(i)).matches()) head = i;
		if (head < 0) return lines;
		List<String> edu = new ArrayList<>(), cert = new ArrayList<>();
		int i = head + 1;
		for (; i < lines.size() && !CARD_END.matcher(lines.get(i)).find(); i++) {
			String line = lines.get(i), left = line;
			int from = -1, end = 0, prev = 0; // 마지막 날짜의 시작·끝, 그 앞 날짜의 끝
			Matcher d = DATE.matcher(line);
			while (d.find()) {
				prev = end;
				from = d.start();
				end = d.end();
			}
			if (from >= 0 && line.substring(end).trim().isEmpty()) { // 줄 끝 날짜 = 취득일
				Matcher st = STATE.matcher(line.substring(prev, from));
				int cut = prev;
				while (st.find()) cut = prev + st.end();
				String nm = line.substring(cut, from).replaceAll("^[\\s)~～–-]+", "").trim();
				if (nm.length() >= 2 && !nm.matches(".*(?:학교|대학|학과|학부).*")) {
					cert.add(line.substring(from).trim() + " " + nm);
					left = line.substring(0, cut);
				}
			}
			if (!left.trim().isEmpty()) edu.add(left.trim().replaceAll("(?<=[가-힣])\\s+(?=(?:고등학교|대학교|대학원|학과|학부|전공)(?:\\s|$))", ""));
		}
		List<String> out = new ArrayList<>(lines.subList(0, head));
		out.add("학력");
		out.addAll(edu);
		out.add("자격증");
		out.addAll(cert);
		out.add("경력기술서"); // 자격증 구역을 닫는다
		out.addAll(lines.subList(i, lines.size()));
		return out;
	}

	private static void schools(List<String> lines, Map<String, Object> out) {
		int from = -1, to = lines.size();
		for (int i = 0; i < lines.size(); i++) {
			String line = lines.get(i);
			if (from < 0 && (EDU_HEAD.matcher(line).matches() || line.matches("학\\s*력(?:\\s*사항)?"))) from = i + 1;
			else if (from >= 0 && (SECTION.matcher(line).find() || line.matches("경\\s*력.*"))) {
				to = i;
				break;
			}
		}
		boolean section = from >= 0;
		for (int i = Math.max(0, from); i < to; i++) {
			String line = lines.get(i);
			Matcher m = SCHOOL.matcher(line);
			if (!m.find() || !section && (!DATE.matcher(line).find() || NOT_SCHOOL.matcher(line).find())) continue;
			String name = m.group(1), next = section && i + 1 < to && !SCHOOL.matcher(lines.get(i + 1)).find() ? lines.get(i + 1) : "";
			if (name.endsWith("대학원")) continue;
			String key = name.matches(".*(고등학교|고교|여고)") ? "HS" : "UNIV";
			Map<String, Object> s = new LinkedHashMap<>();
			s.put("NM", name);
			String rest = (line.substring(0, m.start()) + " " + line.substring(m.end())).replaceAll(RANGE, " ").replaceAll(YM, " ")
					.replaceAll("졸업\\s*예정|재학\\s*중?|중퇴|휴학|수료|졸업|학점.*|주간|야간|본교|분교|[~|]", " ").replaceAll("\\s+", " ").trim();
			Matcher major = MAJOR.matcher(rest);
			String mj = major.find() ? major.group(1) : rest.matches("[가-힣A-Za-z·() ]{2,30}") ? rest : "";
			if (mj.isEmpty() && (major = MAJOR.matcher(next)).find()) mj = major.group(1);
			if (!mj.isEmpty()) s.put("MAJOR", mj);
			List<String> dates = new ArrayList<>();
			Matcher d = DATE.matcher(line);
			while (d.find()) dates.add(d.group(1) + "." + pad(d.group(2)));
			Matcher st = STATE.matcher(line + " " + next);
			String state = st.find() ? st.group().replaceAll("\\s+", "") : "";
			boolean open = dates.size() == 1 && line.matches(".*" + YM + "\\s*[~～].*"); // 끝나는 날이 없는 기간
			if (dates.size() > 1 || open) s.put("ENTR", dates.get(0));
			String grad = open || dates.isEmpty() ? "" : dates.get(dates.size() > 1 ? 1 : 0);
			if (!"졸업".equals(state)) grad = (grad + " " + state).trim();
			if (!grad.isEmpty()) s.put("GRAD", grad);
			Map<?, ?> old = (Map<?, ?>) out.get(key); // 편입 등으로 여러 줄이면 늦게 마친 학교
			if (old == null || String.valueOf(s.get("GRAD")).matches("\\d.*") && String.valueOf(s.get("GRAD")).compareTo(String.valueOf(old.get("GRAD"))) > 0) out.put(key, s);
		}
	}

	private static void certs(List<String> lines, Map<String, Object> out) {
		Map<String, Map<String, Object>> found = new LinkedHashMap<>();
		boolean in = false;
		for (String line : lines) {
			if (CERT_SECTION.matcher(line).matches()) in = true;
			else if (SECTION.matcher(line).find()) in = false;
			Matcher known = KNOWN_CERT.matcher(line), date = DATE.matcher(line);
			String dt = date.find() ? date.group(1) + "." + pad(date.group(2)) + (date.group(3) == null ? "" : "." + pad(date.group(3))) : "";
			if (NOT_CERT.matcher(line).find()) continue;
			boolean hit = false;
			while (known.find()) {
				cert(found, known.group().replaceAll("\\s+", " "), dt);
				hit = true;
			}
			if (hit || !in || dt.isEmpty() || date.start() > 0 || LANG_ROW.matcher(line).matches()) continue;
			String nm = line.substring(date.end()).replaceAll("\\s*(?:최종\\s*합격|합격|취득).*$", "").replaceAll("\\s+\\S*(?:공단|회의소|진흥원|협회|재단|공사|센터|위원회)$", "").trim();
			if (nm.length() >= 2 && nm.length() <= 30) cert(found, nm, dt);
		}
		if (!found.isEmpty()) out.put("CERTS", new ArrayList<>(found.values()));
	}

	private static void cert(Map<String, Map<String, Object>> found, String nm, String dt) {
		Map<String, Object> c = found.get(nm);
		if (c == null) {
			found.put(nm, c = new LinkedHashMap<>());
			c.put("NM", nm);
			c.put("DT", "");
		}
		if ("".equals(c.get("DT"))) c.put("DT", dt);
	}

	/** 「프로젝트명 : …」 줄이나 기간이 붙은 프로젝트 이름 줄부터 다음 프로젝트 앞까지. 회사 경력 줄은 뺀다 */
	private static void projects(List<String> lines, Map<String, Object> out) {
		List<Map<String, Object>> prjs = new ArrayList<>();
		StringBuilder body = null;
		boolean career = false;
		for (int i = 0; i < lines.size(); i++) {
			String line = lines.get(i), nm = null;
			if (SECTION.matcher(line).find()) {
				career = CAREER_TOTAL.matcher(line).matches();
				body = null;
				continue;
			}
			Matcher label = PRJ_LABEL.matcher(line), front = PRJ_FRONT.matcher(line), back = PRJ_BACK.matcher(line);
			if (label.matches()) nm = label.group(1).replaceAll(RANGE, "").trim();
			else if (!career && !(i + 1 < lines.size() && lines.get(i + 1).matches("(?:\\d+년\\s*)?(?:\\d+개월)?"))) {
				String x = front.matches() ? front.group(7) : back.matches() ? back.group(1) : "";
				if (PRJ_WORD.matcher(x).find() && !NOT_PRJ.matcher(x).find()) nm = x.replaceAll("^[-•■□●○▶*#·\\s]+\\s", "").trim();
			}
			if (nm != null && !nm.isEmpty()) {
				if (prjs.size() == MAX_PRJS) break;
				Map<String, Object> p = new LinkedHashMap<>();
				p.put("NM", cut(nm, 100));
				body = new StringBuilder(line);
				p.put("TEXT", body);
				prjs.add(p);
			} else if (body != null && body.length() < 3000) body.append('\n').append(line);
		}
		if (prjs.isEmpty()) careerProjects(lines, prjs);
		for (Map<String, Object> p : prjs) {
			String text = p.get("TEXT").toString();
			if (p.containsKey("FROM")) { // 회사 근무 기간을 이미 넣은 것
				p.put("TEXT", text);
				continue;
			}
			Matcher m = PRJ_PERIOD.matcher(text);
			if (m.find()) {
				p.put("FROM", m.group(1) + "-" + pad(m.group(2)));
				p.put("TO", m.group(4) == null ? "" : m.group(4) + "-" + pad(m.group(5)));
			}
			p.put("TEXT", text);
		}
		if (!prjs.isEmpty()) out.put("PRJS", prjs);
	}

	private static final Pattern BULLET = Pattern.compile("^[•·∙‧◦▪*-]\\s*\\S.*");
	private static final Pattern NOT_TITLE = Pattern.compile("^(?:주요|담당|수행|핵심|업무|상세|사용|개발|보유|기타|세부)?\\s*(?:성과|업무|역할|내용|기술|기술\\s*스택|스택|환경|도구|언어|이력|프로젝트|기여|기여도|활동|소개|설명|실적)(?:\\s*(?:및|·|/|,|&)\\s*\\S+)?$|^(?:근무지역|퇴사\\s*사유|연봉|직무|직급|부서|고용형태).*");

	/**
	 * 따로 적은 프로젝트가 없는 이력서: 「경력」 구역의 회사 아래 소제목(다음 줄이 글머리표인 짧은 줄)마다 「소제목 (회사)」 하나, 소제목이 없으면 회사 하나.
	 * 이력서에는 회사 기간뿐이라 소제목에 기간이 없으면 회사 근무 기간을 넣는다
	 */
	private static void careerProjects(List<String> lines, List<Map<String, Object>> prjs) {
		int from = 0, to;
		while (from < lines.size() && !CAREER_TOTAL.matcher(lines.get(from)).matches()) from++;
		for (to = ++from; to < lines.size() && !SECTION.matcher(lines.get(to)).find(); ) to++;
		int full = 0;
		for (int i = from; i < to; i++) full = Math.max(full, width(lines.get(i)));
		String company = null;
		Map<String, Object> job = null;
		StringBuilder body = null;
		boolean titled = false;
		for (int i = from; i < to; i++) {
			String line = lines.get(i);
			Matcher saramin = JOB_SARAMIN.matcher(line), jobkorea = JOB_JOBKOREA.matcher(line);
			if (saramin.matches() || jobkorea.matches()) {
				if (prjs.size() >= MAX_PRJS) return;
				company = saramin.matches() ? saramin.group(2) : jobkorea.group(1).trim();
				titled = false;
				prjs.add(job = project(company, line, null));
				body = (StringBuilder) job.get("TEXT");
				continue;
			}
			if (job == null) continue;
			String nm = line.replaceAll(RANGE, "").replaceAll("^[\\s■□●○▶◆◇<\\[(]+|[\\s>\\])(:：]+$", "").trim();
			boolean title = i + 1 < to && BULLET.matcher(lines.get(i + 1)).matches() && !BULLET.matcher(line).matches() && nm.length() >= 2 && nm.length() <= 40 && !nm.endsWith(".")
					&& !NOT_TITLE.matcher(nm).matches() && !TOTAL.matcher(nm).matches()
					&& width(lines.get(i - 1)) + width(line.split("\\s")[0]) < full * 0.93; // 앞줄에 자리가 있는데 바뀐 줄만. 아니면 길어서 넘어온 줄이다
			if (title) {
				if (!titled) prjs.remove(job); // 소제목이 있는 회사는 회사 줄 대신 소제목들로
				titled = true;
				if (prjs.size() >= MAX_PRJS) return;
				Map<String, Object> p = project(nm + " (" + company + ")", line, job);
				prjs.add(p);
				body = (StringBuilder) p.get("TEXT");
			} else if (body.length() < 3000) body.append('\n').append(line);
		}
	}

	/** 기간은 그 줄에서, 없으면 회사(job) 기간 */
	private static Map<String, Object> project(String nm, String line, Map<String, Object> job) {
		Map<String, Object> p = new LinkedHashMap<>();
		p.put("NM", cut(nm, 100));
		p.put("TEXT", new StringBuilder(line));
		Matcher m = PRJ_PERIOD.matcher(line);
		if (m.find()) {
			p.put("FROM", m.group(1) + "-" + pad(m.group(2)));
			p.put("TO", m.group(4) == null ? "" : m.group(4) + "-" + pad(m.group(5)));
		} else if (job != null) {
			p.put("FROM", job.get("FROM"));
			p.put("TO", job.get("TO"));
		}
		return p;
	}

	/** 화면에서 차지하는 너비(한글 2, 나머지 1) */
	private static int width(String s) {
		int w = 0;
		for (char c : s.toCharArray()) w += c >= 0x1100 ? 2 : 1;
		return w;
	}

	public static final String SCAN = "글자(스캔한 그림 파일)";

	/** 글자가 거의 없으면 스캔한 그림이다. 양식 문제가 아니라서 피드백에 올리지 않는다 */
	public static boolean isScan(String text) {
		return text.replaceAll("\\s", "").length() < 20;
	}

	/** 양식이 달라 못 읽은 것의 이름. 다 읽었으면 빈 목록. 정해진 양식이 없는 포트폴리오는 보지 않는다. cv 는 parse·details·수행이력 표에서 읽은 값 */
	public static List<String> unread(String kind, boolean exp, String text, Map<String, Object> cv) {
		List<String> out = new ArrayList<>();
		boolean profile = "PROFILE".equals(kind);
		if (!profile && !"RESUME".equals(kind)) return out;
		if (isScan(text)) {
			out.add(SCAN);
			return out;
		}
		if (!profile && !cv.containsKey("HS") && !cv.containsKey("UNIV") && !cv.containsKey("EDU") && text.matches("(?s).*(?:학\\s*력|대학교|고등학교).*")) out.add("학력");
		if ((profile || exp) && !cv.containsKey("PRJS")) out.add(profile ? "수행이력(프로젝트)" : "경력·프로젝트");
		return out;
	}

	private static String pad(String n) {
		return n.length() == 1 ? "0" + n : n;
	}

	private static String cut(String s, int max) {
		return s.length() > max ? s.substring(0, max) : s;
	}
}
