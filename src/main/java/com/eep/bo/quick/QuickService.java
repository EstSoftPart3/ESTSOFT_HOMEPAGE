package com.eep.bo.quick;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.sql.DataSource;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 퀵 발송 대장(드라이브 「복리후생 관리 › 01. 퀵 발송 대장」 엑셀을 옮김, plans/quick-delivery-spec.html).
 * 한 줄 = 퀵 한 번. 월별 합계에서 달마다 「세금계산서 대조함」 체크를 남긴다.
 * 표·메뉴(경영지원 › 복리후생 › 퀵 발송 대장)·결제상태 코드는 기동 때 없으면 만든다.
 * 되돌리기: DELETE FROM TB_EEP_ROLE_MENU_R WHERE MENU_CODE = 'W00001'; DELETE FROM TB_EEP_MENU WHERE MENU_CODE IN ('W00001', 'W001');
 *          DROP TABLE TB_EEP_QUICK_M, TB_EEP_QUICK_CHK_R; 공통코드관리에서 EQP_QUICK_PAY 그룹 삭제
 */
@Service
public class QuickService {

	static final String PAGE = "/admin/quick/openQuickList.do";

	private JdbcTemplate jdbc;

	@Autowired
	public void setDataSource(@Qualifier("dataSource") DataSource dataSource) {
		jdbc = new JdbcTemplate(dataSource);
	}

	@javax.annotation.PostConstruct
	public void ensureSchema() {
		try {
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_QUICK_M (QUICK_SQ BIGINT AUTO_INCREMENT PRIMARY KEY, SEND_DT DATE NOT NULL, RECV_NM VARCHAR(100) NOT NULL,"
					+ " FROM_NM VARCHAR(100) NULL, TO_ADDR VARCHAR(200) NULL, ITEM_TXT VARCHAR(300) NULL, COST_AMT INT NULL, PAY_CD VARCHAR(10) NOT NULL DEFAULT 'WAIT',"
					+ " PAY_DT DATE NULL, MEMO VARCHAR(500) NULL, REG_EMPLY_ID VARCHAR(50) NULL, REG_DT DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,"
					+ " UPDT_EMPLY_ID VARCHAR(50) NULL, UPDT_DT DATETIME NULL, KEY IX_QUICK_SEND (SEND_DT)) DEFAULT CHARSET=utf8mb4 COMMENT='퀵 발송 대장'");
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_QUICK_CHK_R (YM CHAR(7) PRIMARY KEY, EMPLY_ID VARCHAR(50) NOT NULL, CHK_DT DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP)"
					+ " DEFAULT CHARSET=utf8mb4 COMMENT='퀵 발송 달별 세금계산서 대조함'");
			// 결제상태 공통코드(화면은 코드가 비면 기본값을 쓴다)
			jdbc.update("INSERT INTO TB_EEP_COMN_CD_M (COMN_CD, COMN_CD_NM, USE_YN, DEL_YN, REG_DT) SELECT 'EQP_QUICK_PAY', '퀵 결제상태', 'Y', 'N', DATE_FORMAT(NOW(), '%Y-%m-%d') FROM DUAL"
					+ " WHERE NOT EXISTS (SELECT 1 FROM TB_EEP_COMN_CD_M WHERE COMN_CD = 'EQP_QUICK_PAY')");
			jdbc.update("INSERT INTO TB_EEP_COMN_DTL_CD_S (COMN_CD_SQ, COMN_DTL_CD, COMN_DTL_CD_NM, COMN_DTL_CD_ORD, USE_YN, DEL_YN, REG_DT)"
					+ " SELECT C.COMN_CD_SQ, V.CD, V.NM, V.ORD, 'Y', 'N', DATE_FORMAT(NOW(), '%Y-%m-%d') FROM TB_EEP_COMN_CD_M C"
					+ " JOIN (SELECT 'WAIT' CD, '검토중' NM, 1 ORD UNION ALL SELECT 'DONE', '완료', 2) V"
					+ " WHERE C.COMN_CD = 'EQP_QUICK_PAY' AND C.DEL_YN = 'N'"
					+ " AND NOT EXISTS (SELECT 1 FROM TB_EEP_COMN_DTL_CD_S D WHERE D.COMN_CD_SQ = C.COMN_CD_SQ)");
		} catch (RuntimeException e) {
			System.out.println("QUICK_SCHEMA_ERROR " + e.getClass().getSimpleName() + " " + e.getMessage());
		}
		try {
			ensureMenu();
		} catch (RuntimeException e) {
			System.out.println("QUICK_MENU_ERROR " + e.getClass().getSimpleName() + " " + e.getMessage());
		}
	}

	/** 경영지원(1단계) 아래 「복리후생」 묶음과 그 아래 화면 메뉴. 화면 메뉴를 처음 넣을 때만 장비대장 권한을 가진 역할에 같이 준다 */
	private void ensureMenu() {
		List<String> parent = jdbc.queryForList("SELECT MENU_CODE FROM TB_EEP_MENU WHERE MENU_NM = '경영지원' AND MENU_DEPTH = '1' AND MENU_URL IS NULL ORDER BY SORT_NO LIMIT 1", String.class);
		if (parent.isEmpty()) {
			System.out.println("QUICK_MENU_SKIP no 경영지원");
			return;
		}
		if (!jdbc.queryForList("SELECT MENU_CODE FROM TB_EEP_MENU WHERE MENU_URL = ?", String.class, PAGE).isEmpty()) {
			return;
		}
		String top = parent.get(0);
		List<String> group = jdbc.queryForList("SELECT MENU_CODE FROM TB_EEP_MENU WHERE REL_CODE = ? AND MENU_NM = '복리후생' AND MENU_URL IS NULL LIMIT 1", String.class, top);
		if (group.isEmpty()) {
			jdbc.update("INSERT INTO TB_EEP_MENU (MENU_CODE, MENU_NM, REL_CODE, MENU_DEPTH, MENU_URL, ICON_NM, SORT_NO, USE_YN, AUTH_PATTERN, NEW_WIN_YN, FRST_REGISTER, FRST_REG_DT, LAST_UPDT_DT)"
					+ " SELECT 'W001', '복리후생', ?, '2', NULL, 'fa-gift', (SELECT IFNULL(MAX(M.SORT_NO), 0) + 1 FROM (SELECT SORT_NO, REL_CODE FROM TB_EEP_MENU) M WHERE M.REL_CODE = ?), 'Y', NULL, 'N', 'system', NOW(), NOW()"
					+ " FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM (SELECT MENU_CODE FROM TB_EEP_MENU) X WHERE X.MENU_CODE = 'W001')", top, top);
			group = jdbc.queryForList("SELECT MENU_CODE FROM TB_EEP_MENU WHERE REL_CODE = ? AND MENU_NM = '복리후생' AND MENU_URL IS NULL LIMIT 1", String.class, top);
			if (group.isEmpty()) {
				System.out.println("QUICK_MENU_SKIP W001 used");
				return;
			}
		}
		String g = group.get(0);
		int n = jdbc.update("INSERT INTO TB_EEP_MENU (MENU_CODE, MENU_NM, REL_CODE, MENU_DEPTH, MENU_URL, ICON_NM, SORT_NO, USE_YN, AUTH_PATTERN, NEW_WIN_YN, FRST_REGISTER, FRST_REG_DT, LAST_UPDT_DT)"
				+ " SELECT 'W00001', '퀵 발송 대장', ?, '3', ?, NULL, (SELECT IFNULL(MAX(M.SORT_NO), 0) + 1 FROM (SELECT SORT_NO, REL_CODE FROM TB_EEP_MENU) M WHERE M.REL_CODE = ?), 'Y', '/admin/quick/**', 'N', 'system', NOW(), NOW()"
				+ " FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM (SELECT MENU_CODE FROM TB_EEP_MENU) X WHERE X.MENU_CODE = 'W00001')", g, PAGE, g);
		if (n == 1) {
			jdbc.update("INSERT IGNORE INTO TB_EEP_ROLE_MENU_R (ROLE_SQ, MENU_CODE) SELECT R.ROLE_SQ, 'W00001' FROM TB_EEP_ROLE_MENU_R R"
					+ " JOIN TB_EEP_MENU M ON M.MENU_CODE = R.MENU_CODE WHERE M.MENU_URL = '/admin/equipment/openEquipmentList.do'");
		}
	}

	private static final String COLS = "QUICK_SQ, DATE_FORMAT(SEND_DT, '%Y-%m-%d') SEND_DT, RECV_NM, FROM_NM, TO_ADDR, ITEM_TXT, COST_AMT, PAY_CD,"
			+ " DATE_FORMAT(PAY_DT, '%Y-%m-%d') PAY_DT, MEMO, IFNULL(UPDT_EMPLY_ID, REG_EMPLY_ID) UPDT_EMPLY_ID";

	/** 전부(최근 먼저) — 엑셀 79건 규모라 한 번에 준다 */
	public List<Map<String, Object>> list() {
		return jdbc.queryForList("SELECT " + COLS + " FROM TB_EEP_QUICK_M ORDER BY SEND_DT DESC, QUICK_SQ DESC");
	}

	/** 달별 대조함 표시 */
	public List<Map<String, Object>> checks() {
		return jdbc.queryForList("SELECT Q.YM, Q.EMPLY_ID, IFNULL(U.EMPLY_NM, Q.EMPLY_ID) EMPLY_NM, DATE_FORMAT(Q.CHK_DT, '%Y-%m-%d %H:%i') CHK_DT"
				+ " FROM TB_EEP_QUICK_CHK_R Q LEFT JOIN TB_EEP_EMPLY_M U ON U.EMPLY_ID = Q.EMPLY_ID");
	}

	/** 수령인 고르기용 재직 직원(STAFF_SQ 는 시크릿 거르기용) */
	public List<Map<String, Object>> staff() {
		return jdbc.queryForList("SELECT STAFF_SQ, STAFF_NM FROM TB_EEP_HR_STAFF_M WHERE STATUS_CD <> 'LEFT' ORDER BY STAFF_NM");
	}

	public long save(Map<String, Object> p, String user) {
		Map<String, Object> r = clean(p);
		long sq = str(p.get("QUICK_SQ")).isEmpty() ? 0 : Long.parseLong(str(p.get("QUICK_SQ")));
		Object[] v = { r.get("SEND_DT"), r.get("RECV_NM"), r.get("FROM_NM"), r.get("TO_ADDR"), r.get("ITEM_TXT"), r.get("COST_AMT"), r.get("PAY_CD"), r.get("PAY_DT"), r.get("MEMO"), user };
		if (sq > 0) {
			int n = jdbc.update("UPDATE TB_EEP_QUICK_M SET SEND_DT = ?, RECV_NM = ?, FROM_NM = ?, TO_ADDR = ?, ITEM_TXT = ?, COST_AMT = ?, PAY_CD = ?, PAY_DT = ?, MEMO = ?,"
					+ " UPDT_EMPLY_ID = ?, UPDT_DT = NOW() WHERE QUICK_SQ = ?", concat(v, sq));
			require(n == 1, "퀵 발송 건을 찾지 못했습니다. 새로 고쳐 주세요.");
			return sq;
		}
		jdbc.update("INSERT INTO TB_EEP_QUICK_M (SEND_DT, RECV_NM, FROM_NM, TO_ADDR, ITEM_TXT, COST_AMT, PAY_CD, PAY_DT, MEMO, REG_EMPLY_ID) VALUES (?,?,?,?,?,?,?,?,?,?)", v);
		return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
	}

	/** 입력 검사·다듬기. 결제일은 「완료」일 때만 남긴다 */
	static Map<String, Object> clean(Map<String, Object> p) {
		Map<String, Object> r = new HashMap<>();
		r.put("SEND_DT", date(str(p.get("SEND_DT")), "일시"));
		require(r.get("SEND_DT") != null, "일시(발송일)를 넣어 주세요.");
		r.put("RECV_NM", text(p.get("RECV_NM"), 100, "수령인"));
		require(r.get("RECV_NM") != null, "수령인을 넣어 주세요.");
		r.put("FROM_NM", text(p.get("FROM_NM"), 100, "출발지"));
		r.put("TO_ADDR", text(p.get("TO_ADDR"), 200, "도착지"));
		r.put("ITEM_TXT", text(p.get("ITEM_TXT"), 300, "배송 물품"));
		r.put("MEMO", text(p.get("MEMO"), 500, "비고"));
		String amt = str(p.get("COST_AMT")).replaceAll("[,\\s원]", "");
		if (amt.isEmpty()) {
			r.put("COST_AMT", null);
		} else {
			require(amt.matches("\\d{1,8}"), "비용은 0 이상 숫자로 넣어 주세요.");
			r.put("COST_AMT", Integer.parseInt(amt));
		}
		String pay = str(p.get("PAY_CD"));
		require(pay.isEmpty() || "WAIT".equals(pay) || "DONE".equals(pay), "결제상태를 골라 주세요.");
		r.put("PAY_CD", "DONE".equals(pay) ? "DONE" : "WAIT");
		r.put("PAY_DT", "DONE".equals(pay) ? date(str(p.get("PAY_DT")), "결제일") : null);
		return r;
	}

	public void delete(long sq) {
		require(jdbc.update("DELETE FROM TB_EEP_QUICK_M WHERE QUICK_SQ = ?", sq) == 1, "퀵 발송 건을 찾지 못했습니다. 새로 고쳐 주세요.");
	}

	/** 체크한 줄을 한 번에 결제 완료(결제일 함께) */
	public int setPaid(String sqs, String payDt, String user) {
		LocalDate d = date(payDt, "결제일");
		require(d != null, "결제일을 넣어 주세요.");
		List<Long> ids = new ArrayList<>();
		for (String s : str(sqs).split(",")) {
			if (s.trim().matches("\\d+")) ids.add(Long.parseLong(s.trim()));
		}
		require(!ids.isEmpty() && ids.size() <= 500, "결제 완료로 바꿀 줄을 체크해 주세요.");
		int n = 0;
		for (Long id : ids) {
			n += jdbc.update("UPDATE TB_EEP_QUICK_M SET PAY_CD = 'DONE', PAY_DT = ?, UPDT_EMPLY_ID = ?, UPDT_DT = NOW() WHERE QUICK_SQ = ?", d, user, id);
		}
		return n;
	}

	/** 달 대조함 켜기·끄기 */
	public void mark(String ym, boolean on, String user) {
		require(ym != null && ym.matches("\\d{4}-(0[1-9]|1[0-2])"), "달을 확인해 주세요.");
		if (on) {
			jdbc.update("REPLACE INTO TB_EEP_QUICK_CHK_R (YM, EMPLY_ID, CHK_DT) VALUES (?, ?, NOW())", ym, user);
		} else {
			jdbc.update("DELETE FROM TB_EEP_QUICK_CHK_R WHERE YM = ?", ym);
		}
	}

	// ── 원본 엑셀 옮기기: 대장이 비었을 때만. 머리글 「일시」 줄 아래부터 일시·수령인이 있는 줄, 맨 아래 규칙 글은 건너뛴다 ──

	public int count() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM TB_EEP_QUICK_M", Integer.class);
	}

	public int importExcel(byte[] file, String user) throws Exception {
		require(count() == 0, "이미 등록된 건이 있어 엑셀을 가져올 수 없습니다(처음 한 번만).");
		List<Map<String, Object>> rows = parse(file);
		if (rows.isEmpty()) throw com.eep.bo.feedback.FormReport.unread("퀵 발송 대장 엑셀", "가져올 줄을 찾지 못했습니다. 「일시·수령인·출발지·도착지·배송장비·비용·결제상태·결제일」 머리글이 있는 퀵 발송 대장 엑셀인지 확인해 주세요.");
		for (Map<String, Object> r : rows) {
			jdbc.update("INSERT INTO TB_EEP_QUICK_M (SEND_DT, RECV_NM, FROM_NM, TO_ADDR, ITEM_TXT, COST_AMT, PAY_CD, PAY_DT, MEMO, REG_EMPLY_ID) VALUES (?,?,?,?,?,?,?,?,?,?)",
					r.get("SEND_DT"), r.get("RECV_NM"), r.get("FROM_NM"), r.get("TO_ADDR"), r.get("ITEM_TXT"), r.get("COST_AMT"), r.get("PAY_CD"), r.get("PAY_DT"), r.get("MEMO"), user);
		}
		return rows.size();
	}

	private static final DataFormatter FORMAT = new DataFormatter();

	/** 줄마다 clean 과 같은 형태. 결제상태 「완료」면 결제일을 그대로(발송일보다 빨라도 — 화면에 ⚠), 빈칸은 검토중 */
	static List<Map<String, Object>> parse(byte[] file) throws Exception {
		List<Map<String, Object>> out = new ArrayList<>();
		try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(file))) {
			Sheet sh = wb.getSheetAt(0);
			int[] col = null;
			for (Row row : sh) {
				if (col == null) {
					col = header(row);
					continue;
				}
				LocalDate send = cellDate(row.getCell(col[0]));
				String recv = cellText(row.getCell(col[1]));
				if (send == null || recv.isEmpty()) continue;
				Map<String, Object> p = new HashMap<>();
				p.put("SEND_DT", send.toString());
				p.put("RECV_NM", recv);
				p.put("FROM_NM", cellText(row.getCell(col[2])));
				p.put("TO_ADDR", cellText(row.getCell(col[3])));
				p.put("ITEM_TXT", cellText(row.getCell(col[4])));
				p.put("COST_AMT", cellText(row.getCell(col[5])));
				boolean done = "완료".equals(cellText(row.getCell(col[6])));
				p.put("PAY_CD", done ? "DONE" : "WAIT");
				LocalDate pay = cellDate(row.getCell(col[7]));
				p.put("PAY_DT", pay == null ? "" : pay.toString());
				p.put("MEMO", cellText(row.getCell(col[7] + 1))); // 결제일 오른쪽 제목 없는 칸 = 비고
				out.add(clean(p));
			}
		}
		return out;
	}

	/** 「일시」로 시작하는 머리글 줄이면 칸 위치(일시·수령인·출발지·도착지·배송장비·비용·결제상태·결제일), 아니면 null */
	static int[] header(Row row) {
		String[] names = { "일시", "수령인", "출발지", "도착지", "배송장비", "비용", "결제상태", "결제일" };
		int[] at = new int[names.length];
		Arrays.fill(at, -1);
		for (Cell c : row) {
			String t = cellText(c).replaceAll("\\s", "");
			for (int i = 0; i < names.length; i++) {
				if (at[i] < 0 && t.equals(names[i])) at[i] = c.getColumnIndex();
			}
		}
		for (int a : at) {
			if (a < 0) return null;
		}
		return at;
	}

	static String cellText(Cell c) {
		if (c == null) return "";
		if (c.getCellTypeEnum() == CellType.NUMERIC && !DateUtil.isCellDateFormatted(c)) {
			double d = c.getNumericCellValue();
			return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
		}
		return FORMAT.formatCellValue(c).trim();
	}

	/** 날짜 칸: 엑셀 날짜(숫자) 또는 「2021-10-29」 같은 글 */
	static LocalDate cellDate(Cell c) {
		if (c == null) return null;
		if (c.getCellTypeEnum() == CellType.NUMERIC || (c.getCellTypeEnum() == CellType.FORMULA && c.getCachedFormulaResultTypeEnum() == CellType.NUMERIC)) {
			double d = c.getNumericCellValue();
			return d > 20000 && d < 80000 ? DateUtil.getJavaDate(d).toInstant().atZone(ZoneId.systemDefault()).toLocalDate() : null;
		}
		try {
			return date(FORMAT.formatCellValue(c).trim(), "일시");
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/** yyyy-MM-dd (점·빗금도 받음), 비면 null */
	static LocalDate date(String s, String what) {
		String t = str(s).trim().replaceAll("[./]", "-");
		if (t.isEmpty()) return null;
		try {
			String[] p = t.split("-");
			return LocalDate.of(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
		} catch (RuntimeException e) {
			throw new IllegalArgumentException(what + "을(를) 2026-12-01 처럼 넣어 주세요.");
		}
	}

	static String text(Object v, int max, String what) {
		String s = str(v).replaceAll("\\s+", " ").trim();
		require(s.length() <= max, what + "은(는) " + max + "자까지 넣을 수 있습니다.");
		return s.isEmpty() ? null : s;
	}

	private static Object[] concat(Object[] a, Object b) {
		Object[] r = Arrays.copyOf(a, a.length + 1);
		r[a.length] = b;
		return r;
	}

	static String str(Object v) {
		return Objects.toString(v, "");
	}

	static void require(boolean ok, String message) {
		if (!ok) throw new IllegalArgumentException(message);
	}
}
