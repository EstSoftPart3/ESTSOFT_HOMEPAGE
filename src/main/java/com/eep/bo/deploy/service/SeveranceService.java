package com.eep.bo.deploy.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 퇴직금·중간정산(12/2). 급여가 아니라 따로 저장한다: 급여 행·명세서·세무서 자료·4대보험에 안 들어가고, 급여관리·투입현황에 급여 줄 아래 연한 빨간 줄로 보인다.
 * 영업이익에서는 빼지 않는다(매달 1/10 적립으로 이미 뺐다). 중간정산(MID)은 퇴사가 아니라 다음 법정 퇴직금 계산을 정산 끝 다음 날부터 센다.
 * 노무 명세서 「퇴직금산정」 PDF 를 읽어 채울 수 있고, 원본은 FILE 표에 보관한다.
 */
@Service
public class SeveranceService {

	static final String RETIRE = "RETIRE", MID = "MID";
	private static final String DT = "\\d{4}-\\d{2}-\\d{2}";

	private JdbcTemplate jdbc;

	@Autowired
	public void setDataSource(@Qualifier("dataSource") DataSource dataSource) {
		jdbc = new JdbcTemplate(dataSource);
	}

	@javax.annotation.PostConstruct
	public void ensureSchema() {
		try {
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_PAY_SEVERANCE_R (SEV_SQ INT AUTO_INCREMENT PRIMARY KEY, STAFF_SQ INT NOT NULL,"
					+ " KIND_CD VARCHAR(10) NOT NULL DEFAULT 'RETIRE' COMMENT 'RETIRE 퇴직, MID 중간정산', START_DT CHAR(10) NOT NULL COMMENT '정산 시작', END_DT CHAR(10) NOT NULL COMMENT '정산 끝(퇴사일)',"
					+ " PAY_YM CHAR(7) NOT NULL COMMENT '귀속월(급여관리에 보이는 달)', PAY_DT CHAR(10) NULL, AMT BIGINT NOT NULL, IT_AMT BIGINT NOT NULL DEFAULT 0, LIT_AMT BIGINT NOT NULL DEFAULT 0,"
					+ " AVG_WAGE DECIMAL(14,2) NULL COMMENT '1일 평균임금', MEMO VARCHAR(1000) NULL, SRC_CD VARCHAR(10) NOT NULL DEFAULT 'USER' COMMENT 'USER 수기, AUTO 자동계산, PDF 명세서, EXCEL 이관',"
					+ " FILE_SQ INT NULL, FILE_PAGE INT NULL, UPDT_EMPLY_ID VARCHAR(50) NULL, UPDT_DT DATETIME NULL, KEY IX_SEV_STAFF (STAFF_SQ), KEY IX_SEV_YM (PAY_YM)) COMMENT='퇴직금·중간정산'");
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_PAY_SEVERANCE_FILE_R (FILE_SQ INT AUTO_INCREMENT PRIMARY KEY, FILE_NM VARCHAR(300) NOT NULL, FILE_SIZE INT NOT NULL,"
					+ " FILE_DATA MEDIUMBLOB NOT NULL, UPDT_EMPLY_ID VARCHAR(50) NULL, UPDT_DT DATETIME NULL) COMMENT='퇴직금산정 명세서 원본'");
		} catch (RuntimeException e) {
			System.out.println("SEVERANCE_SCHEMA_ERROR " + e.getClass().getSimpleName());
		}
	}

	private static final String COLS = "V.SEV_SQ, V.STAFF_SQ, S.STAFF_NM, S.STATUS_CD, V.KIND_CD, V.START_DT, V.END_DT, V.PAY_YM, V.PAY_DT, V.AMT, V.IT_AMT, V.LIT_AMT, V.AVG_WAGE, V.MEMO, V.SRC_CD,"
			+ " V.FILE_SQ, V.FILE_PAGE, F.FILE_NM, V.UPDT_EMPLY_ID, DATE_FORMAT(V.UPDT_DT, '%Y-%m-%d %H:%i') UPDT_DT"
			+ " FROM TB_EEP_PAY_SEVERANCE_R V JOIN TB_EEP_HR_STAFF_M S ON S.STAFF_SQ = V.STAFF_SQ LEFT JOIN TB_EEP_PAY_SEVERANCE_FILE_R F ON F.FILE_SQ = V.FILE_SQ";

	/** 전체(최근 먼저). 퇴직금 창 목록 */
	public List<Map<String, Object>> list() {
		return net(jdbc.queryForList("SELECT " + COLS + " ORDER BY V.PAY_YM DESC, S.STAFF_NM"));
	}

	/** 퇴직금 등록 때 고를 직원(퇴사자 포함) */
	public List<Map<String, Object>> staffAll() {
		return jdbc.queryForList("SELECT STAFF_SQ, STAFF_NM, STATUS_CD, DATE_FORMAT(JOIN_DT, '%Y-%m-%d') JOIN_DT, DATE_FORMAT(LEAVE_DT, '%Y-%m-%d') LEAVE_DT FROM TB_EEP_HR_STAFF_M ORDER BY STAFF_NM");
	}

	/** 그 달이 귀속월인 것. 급여관리·투입현황 빨간 줄 */
	public List<Map<String, Object>> byMonth(String ym) {
		return net(jdbc.queryForList("SELECT " + COLS + " WHERE V.PAY_YM = ? ORDER BY S.STAFF_NM", ym));
	}

	public Map<String, Object> one(int sevSq) {
		List<Map<String, Object>> l = net(jdbc.queryForList("SELECT " + COLS + " WHERE V.SEV_SQ = ?", sevSq));
		if (l.isEmpty()) throw new IllegalArgumentException("퇴직금을 찾지 못했습니다.");
		return l.get(0);
	}

	private static List<Map<String, Object>> net(List<Map<String, Object>> rows) {
		for (Map<String, Object> r : rows) r.put("NET", n(r.get("AMT")) - n(r.get("IT_AMT")) - n(r.get("LIT_AMT")));
		return rows;
	}

	/** 직원 → 중간정산 끝 날짜들. 법정 퇴직금 계산이 그 다음 날부터 센다 */
	public Map<String, List<LocalDate>> midEnds() {
		Map<String, List<LocalDate>> out = new HashMap<>();
		for (Map<String, Object> r : jdbc.queryForList("SELECT STAFF_SQ, END_DT FROM TB_EEP_PAY_SEVERANCE_R WHERE KIND_CD = 'MID'")) {
			out.computeIfAbsent(String.valueOf(r.get("STAFF_SQ")), k -> new ArrayList<>()).add(LocalDate.parse(str(r.get("END_DT"))));
		}
		return out;
	}

	/** 재직 { 시작, 끝 } 의 시작을 그 안에 든 마지막 중간정산 다음 날로 */
	static LocalDate[] afterMid(LocalDate[] s, List<LocalDate> mids) {
		if (s == null || mids == null) return s;
		LocalDate start = s[0];
		for (LocalDate m : mids) if (!m.isBefore(start) && m.isBefore(s[1])) start = m.plusDays(1);
		return start.equals(s[0]) ? s : new LocalDate[] { start, s[1] };
	}

	/**
	 * 넣기·고치기. 같은 직원·종류·정산 끝이 이미 있으면 그 줄을 고친다(명세서를 다시 올려도 두 번 생기지 않게).
	 * 퇴직소득세를 비우면(TAX_AUTO=Y) 자동 계산. 돌려주는 값 = 저장 뒤 그 줄, BEFORE = 고치기 전 줄(새로면 null)
	 */
	public Map<String, Object> save(Map<String, Object> p, String user) {
		int staffSq = num(p.get("STAFF_SQ"));
		if (staffSq <= 0 || jdbc.queryForObject("SELECT COUNT(*) FROM TB_EEP_HR_STAFF_M WHERE STAFF_SQ = ?", Integer.class, staffSq) == 0) throw new IllegalArgumentException("직원을 고르세요.");
		String kind = MID.equals(str(p.get("KIND_CD"))) ? MID : RETIRE;
		String start = str(p.get("START_DT")), end = str(p.get("END_DT")), payYm = str(p.get("PAY_YM")), payDt = str(p.get("PAY_DT")), memo = str(p.get("MEMO"));
		date(start, "정산 시작일", true);
		date(end, "정산 끝(퇴사일)", true);
		date(payDt, "지급일", false);
		if (end.compareTo(start) < 0) throw new IllegalArgumentException("정산 끝이 시작보다 빠릅니다.");
		if (payYm == null) payYm = end.substring(0, 7);
		if (!payYm.matches("\\d{4}-(0[1-9]|1[0-2])")) throw new IllegalArgumentException("귀속월은 yyyy-MM 입니다.");
		long amt = money(p.get("AMT"));
		if (amt <= 0) throw new IllegalArgumentException("퇴직금 금액을 넣으세요.");
		long it, lit;
		if ("Y".equals(p.get("TAX_AUTO"))) {
			long[] t = PayCalc.retireTax(amt, LocalDate.parse(start), LocalDate.parse(end), num(p.get("EXCL_MONTHS")));
			it = t[0];
			lit = t[1];
		} else {
			it = money(p.get("IT_AMT"));
			lit = money(p.get("LIT_AMT"));
		}
		if (it < 0 || lit < 0 || it + lit > amt) throw new IllegalArgumentException("세금이 올바르지 않습니다.");
		if (memo != null && memo.length() > 1000) throw new IllegalArgumentException("메모는 1000자까지 넣을 수 있습니다.");
		String src = str(p.get("SRC_CD"));
		if (src == null || !src.matches("USER|AUTO|PDF|EXCEL")) src = "USER";
		Integer fileSq = num(p.get("FILE_SQ")) > 0 ? num(p.get("FILE_SQ")) : null, page = num(p.get("FILE_PAGE")) > 0 ? num(p.get("FILE_PAGE")) : null;
		Object avg = str(p.get("AVG_WAGE")) == null ? null : new java.math.BigDecimal(str(p.get("AVG_WAGE")).replace(",", ""));
		int sevSq = num(p.get("SEV_SQ"));
		if (sevSq <= 0) {
			List<Integer> same = jdbc.queryForList("SELECT SEV_SQ FROM TB_EEP_PAY_SEVERANCE_R WHERE STAFF_SQ = ? AND KIND_CD = ? AND END_DT = ?", Integer.class, staffSq, kind, end);
			if (!same.isEmpty()) sevSq = same.get(0);
		}
		Map<String, Object> before = null;
		if (sevSq > 0) {
			before = one(sevSq);
			if (num(before.get("STAFF_SQ")) != staffSq) throw new IllegalArgumentException("다른 직원의 퇴직금입니다.");
			jdbc.update("UPDATE TB_EEP_PAY_SEVERANCE_R SET KIND_CD = ?, START_DT = ?, END_DT = ?, PAY_YM = ?, PAY_DT = ?, AMT = ?, IT_AMT = ?, LIT_AMT = ?, AVG_WAGE = COALESCE(?, AVG_WAGE), MEMO = ?,"
					+ " SRC_CD = ?, FILE_SQ = COALESCE(?, FILE_SQ), FILE_PAGE = COALESCE(?, FILE_PAGE), UPDT_EMPLY_ID = ?, UPDT_DT = NOW() WHERE SEV_SQ = ?",
					kind, start, end, payYm, payDt, amt, it, lit, avg, memo, src, fileSq, page, user, sevSq);
		} else {
			jdbc.update("INSERT INTO TB_EEP_PAY_SEVERANCE_R (STAFF_SQ, KIND_CD, START_DT, END_DT, PAY_YM, PAY_DT, AMT, IT_AMT, LIT_AMT, AVG_WAGE, MEMO, SRC_CD, FILE_SQ, FILE_PAGE, UPDT_EMPLY_ID, UPDT_DT)"
					+ " VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,NOW())", staffSq, kind, start, end, payYm, payDt, amt, it, lit, avg, memo, src, fileSq, page, user);
			sevSq = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);
		}
		Map<String, Object> out = one(sevSq);
		out.put("BEFORE", before);
		return out;
	}

	/** 지운 줄을 돌려준다(수정이력용) */
	public Map<String, Object> delete(int sevSq) {
		Map<String, Object> r = one(sevSq);
		jdbc.update("DELETE FROM TB_EEP_PAY_SEVERANCE_R WHERE SEV_SQ = ?", sevSq);
		return r;
	}

	public Map<String, Object> file(int fileSq) {
		List<Map<String, Object>> l = jdbc.queryForList("SELECT FILE_NM, FILE_DATA FROM TB_EEP_PAY_SEVERANCE_FILE_R WHERE FILE_SQ = ?", fileSq);
		return l.isEmpty() ? null : l.get(0);
	}

	/** 그 파일을 쓰는 퇴직금 줄의 직원들(시크릿 검사용) */
	public List<Object> fileStaff(int fileSq) {
		return jdbc.queryForList("SELECT STAFF_SQ FROM TB_EEP_PAY_SEVERANCE_R WHERE FILE_SQ = ?", Object.class, fileSq);
	}

	/**
	 * 「퇴직금산정」 PDF 를 읽어 사람마다 한 줄(저장 전 확인용). 원본은 바로 보관하고 FILE_SQ 를 붙인다.
	 * 직원 연결: 급여대장 불러오기 사번 연결표 → 같은 이름 한 명. 중간정산 추정: 정산 끝 뒤에도 재직(퇴사일 없음·31일 넘게 뒤)
	 */
	public Map<String, Object> read(String fileNm, byte[] data, String user) throws java.io.IOException {
		String text;
		int pages;
		try (PDDocument d = PDDocument.load(data)) {
			PDFTextStripper s = new PDFTextStripper();
			s.setSortByPosition(true);
			text = s.getText(d);
			pages = d.getNumberOfPages();
		}
		List<Map<String, Object>> rows = parse(text);
		if (rows.isEmpty()) throw com.eep.bo.feedback.FormReport.unread("퇴직금산정 PDF", "「퇴직금산정」 명세서를 찾지 못했습니다. 노무 명세서의 퇴직금산정 PDF 를 올려 주세요.");
		// shortcut: 확인 창에서 취소한 원본은 남는다 — 하루 지난 연결 없는 원본은 다음 읽기 때 지운다
		jdbc.update("DELETE F FROM TB_EEP_PAY_SEVERANCE_FILE_R F LEFT JOIN TB_EEP_PAY_SEVERANCE_R V ON V.FILE_SQ = F.FILE_SQ WHERE V.SEV_SQ IS NULL AND F.UPDT_DT < NOW() - INTERVAL 1 DAY");
		jdbc.update("INSERT INTO TB_EEP_PAY_SEVERANCE_FILE_R (FILE_NM, FILE_SIZE, FILE_DATA, UPDT_EMPLY_ID, UPDT_DT) VALUES (?,?,?,?,NOW())", fileNm, data.length, data, user);
		int fileSq = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);
		Map<String, Object> codes = new HashMap<>();
		for (Map<String, Object> c : jdbc.queryForList("SELECT LEDGER_CD, STAFF_SQ FROM TB_EEP_PAYROLL_CODE_R WHERE SRC_CD = ?", PayLedgerParser.KIND_PAY)) codes.put(str(c.get("LEDGER_CD")), c.get("STAFF_SQ"));
		Map<String, List<Map<String, Object>>> byName = new HashMap<>();
		for (Map<String, Object> s : jdbc.queryForList("SELECT STAFF_SQ, STAFF_NM, JOIN_DT, LEAVE_DT FROM TB_EEP_HR_STAFF_M")) byName.computeIfAbsent(str(s.get("STAFF_NM")), k -> new ArrayList<>()).add(s);
		for (Map<String, Object> r : rows) {
			r.put("FILE_SQ", fileSq);
			Object staff = codes.get(str(r.get("EMP_NO")));
			List<Map<String, Object>> same = byName.getOrDefault(str(r.get("NAME")), new ArrayList<>());
			if (staff == null && same.size() == 1) staff = same.get(0).get("STAFF_SQ");
			r.put("STAFF_SQ", staff);
			r.put("CANDIDATES", same);
			String leave = null;
			for (Map<String, Object> s : same) if (String.valueOf(s.get("STAFF_SQ")).equals(String.valueOf(staff))) leave = str(s.get("LEAVE_DT"));
			LocalDate end = LocalDate.parse(str(r.get("END_DT")));
			r.put("KIND_CD", staff != null && (leave == null || LocalDate.parse(leave.substring(0, 10)).isAfter(end.plusDays(31))) ? MID : RETIRE);
			r.put("PAY_YM", YearMonth.from(end).toString());
			Integer dup = jdbc.queryForList("SELECT SEV_SQ FROM TB_EEP_PAY_SEVERANCE_R WHERE STAFF_SQ = ? AND END_DT = ?", Integer.class, staff, end.toString()).stream().findFirst().orElse(null);
			r.put("DUP_SQ", dup);
		}
		Map<String, Object> out = new HashMap<>();
		out.put("rows", rows);
		out.put("FILE_SQ", fileSq);
		out.put("PAGES", pages);
		return out;
	}

	private static final Pattern P_HEAD = Pattern.compile("사\\s*번\\s*(\\d+)\\s+성\\s*명\\s*(\\S+)"), P_SPAN = Pattern.compile("정산입사\\s*(" + DT + ")\\s*정산퇴사\\s*(" + DT + ")"),
			P_DAYS = Pattern.compile("근속일수\\s*(\\d+)\\s*일"), P_AMT = Pattern.compile("(?m)^퇴직금\\s+([\\d,]+)(?:\\s+소득세\\s+([\\d,]+))?"), P_LIT = Pattern.compile("지방소득세\\s+([\\d,]+)"),
			P_NET = Pattern.compile("차인지급액\\s+([\\d,]+)"), P_AVG = Pattern.compile("산정급여\\s+산정상여금[^\\n]*\\n([\\d,. ]+)"), P_EXCL = Pattern.compile("제외월수\\s*(\\d+)\\s*개월");

	/** 퇴직금산정 한 장 = 한 사람. 읽은 값: EMP_NO, NAME, START_DT, END_DT, DAYS, EXCL_MONTHS, AMT, IT_AMT, LIT_AMT, NET_PDF, AVG_WAGE, PAGE, OK(지급액 − 공제 = 차인지급액) */
	static List<Map<String, Object>> parse(String text) {
		List<Map<String, Object>> out = new ArrayList<>();
		String[] blocks = text.replace("\r", "").split("(?m)^\\s*퇴직금산정\\s*$");
		for (String b : blocks) {
			Matcher h = P_HEAD.matcher(b), sp = P_SPAN.matcher(b), a = P_AMT.matcher(b);
			if (!h.find() || !sp.find() || !a.find()) continue;
			Map<String, Object> r = new HashMap<>();
			r.put("PAGE", out.size() + 1);
			r.put("EMP_NO", h.group(1));
			r.put("NAME", h.group(2));
			r.put("START_DT", sp.group(1));
			r.put("END_DT", sp.group(2));
			Matcher d = P_DAYS.matcher(b), l = P_LIT.matcher(b), nt = P_NET.matcher(b), av = P_AVG.matcher(b);
			r.put("DAYS", d.find() ? Integer.parseInt(d.group(1)) : null);
			long amt = money(a.group(1)), it = money(a.group(2)), lit = l.find() ? money(l.group(1)) : 0;
			r.put("AMT", amt);
			r.put("IT_AMT", it);
			r.put("LIT_AMT", lit);
			Long net = nt.find() ? money(nt.group(1)) : null;
			r.put("NET_PDF", net);
			// 끝 줄: 산정급여 · (산정상여금, 비면 없음) · 합계 · 평균임금 · 퇴직금 → 끝에서 두 번째
			String[] tk = av.find() ? av.group(1).trim().split("\\s+") : new String[0];
			r.put("AVG_WAGE", tk.length >= 4 ? tk[tk.length - 2].replace(",", "") : null);
			Matcher ex = P_EXCL.matcher(b);
			r.put("EXCL_MONTHS", ex.find() ? Integer.parseInt(ex.group(1)) : 0);
			r.put("OK", net != null && net == amt - it - lit);
			out.add(r);
		}
		return out;
	}

	private static void date(String v, String label, boolean required) {
		if (v == null) {
			if (required) throw new IllegalArgumentException(label + "을 넣으세요.");
			return;
		}
		if (!v.matches(DT)) throw new IllegalArgumentException(label + " 형식이 올바르지 않습니다.");
		LocalDate.parse(v);
	}

	static long money(Object o) {
		String s = o == null ? "" : o.toString().replaceAll("[^0-9-]", "");
		return s.isEmpty() || "-".equals(s) ? 0 : Long.parseLong(s);
	}

	private static long n(Object o) {
		return o == null ? 0 : o instanceof Number ? ((Number) o).longValue() : money(o);
	}

	private static String str(Object o) {
		if (o == null) return null;
		String s = o.toString().trim();
		return s.isEmpty() ? null : s;
	}

	private static int num(Object o) {
		try {
			return o == null ? 0 : Integer.parseInt(o.toString().trim());
		} catch (NumberFormatException e) {
			return 0;
		}
	}
}
