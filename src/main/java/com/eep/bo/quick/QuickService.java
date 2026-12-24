package com.eep.bo.quick;

import java.io.ByteArrayInputStream;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.mail.MessagingException;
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
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import com.eep.bo.equipment.service.BoEquipmentService;
import com.eep.bo.lab.service.BoLabService;
import com.eep.bo.system.service.MailConfService;

/**
 * 퀵 발송 대장(드라이브 「복리후생 관리 › 01. 퀵 발송 대장」 엑셀을 옮김, plans/quick-delivery-spec.html).
 * 한 줄 = 퀵 한 번. 월별 합계에서 달마다 「세금계산서 대조함」 체크를 남긴다.
 * 표·메뉴(경영지원 › 복리후생 › 퀵 발송 대장)·결제상태 코드는 기동 때 없으면 만든다.
 * 되돌리기: DELETE FROM TB_EEP_ROLE_MENU_R WHERE MENU_CODE = 'W00001'; DELETE FROM TB_EEP_MENU WHERE MENU_CODE IN ('W00001', 'W001');
 *          DROP TABLE TB_EEP_QUICK_M, TB_EEP_QUICK_CHK_R, TB_EEP_QUICK_LINK_R; DELETE FROM TB_EEP_MAIL_USE_M WHERE USE_CD = 'QUICK_PAY'; 공통코드관리에서 EQP_QUICK_PAY 그룹 삭제
 */
@Service
public class QuickService {

	static final String PAGE = "/admin/quick/openQuickList.do";

	private JdbcTemplate jdbc;

	@Autowired
	private MailConfService mailConf;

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
			// 결제 요청 메일의 링크(건마다 하나, 다시 보내면 새 토큰)와 메일 설정의 「퀵 결제 요청」(TO_LIST = 결제자)
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_QUICK_LINK_R (QUICK_SQ BIGINT PRIMARY KEY, TOKEN_HASH CHAR(64) NOT NULL COMMENT '토큰의 SHA-256(원문은 저장하지 않는다)', LINK_DT DATETIME NOT NULL,"
					+ " MAIL_DT DATETIME NULL COMMENT '메일 발송 성공', USED_DT DATETIME NULL COMMENT '링크에서 결제 입력', UNIQUE KEY UX_QUICK_LINK (TOKEN_HASH)) DEFAULT CHARSET=utf8mb4 COMMENT='퀵 결제 요청 메일 링크'");
			jdbc.update("INSERT IGNORE INTO TB_EEP_MAIL_USE_M (USE_CD, ACC_SQ, TO_LIST) VALUES (?, 1, NULL)", MAIL_PAY);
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

	private static final String KST = "DATE_ADD(UTC_TIMESTAMP(), INTERVAL 9 HOUR)";
	private static final String COLS = "QUICK_SQ, DATE_FORMAT(SEND_DT, '%Y-%m-%d') SEND_DT, RECV_NM, FROM_NM, TO_ADDR, ITEM_TXT, COST_AMT, PAY_CD,"
			+ " DATE_FORMAT(PAY_DT, '%Y-%m-%d') PAY_DT, MEMO, IFNULL(UPDT_EMPLY_ID, REG_EMPLY_ID) UPDT_EMPLY_ID";

	/** 전부(최근 먼저) — 엑셀 79건 규모라 한 번에 준다 */
	public List<Map<String, Object>> list() {
		return jdbc.queryForList("SELECT " + COLS + ", DATE_FORMAT(MAIL_DT, '%Y-%m-%d %H:%i') MAIL_DT, DATE_FORMAT(USED_DT, '%Y-%m-%d %H:%i') USED_DT"
				+ " FROM TB_EEP_QUICK_M LEFT JOIN TB_EEP_QUICK_LINK_R USING (QUICK_SQ) ORDER BY SEND_DT DESC, QUICK_SQ DESC");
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
		KeyHolder key = new GeneratedKeyHolder(); // LAST_INSERT_ID() 를 따로 부르면 다른 풀 연결을 탈 수 있다
		jdbc.update(con -> {
			PreparedStatement ps = con.prepareStatement("INSERT INTO TB_EEP_QUICK_M (SEND_DT, RECV_NM, FROM_NM, TO_ADDR, ITEM_TXT, COST_AMT, PAY_CD, PAY_DT, MEMO, REG_EMPLY_ID) VALUES (?,?,?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS);
			for (int i = 0; i < v.length; i++) ps.setObject(i + 1, v[i]);
			return ps;
		}, key);
		return key.getKey().longValue();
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
		r.put("COST_AMT", amount(p.get("COST_AMT")));
		String pay = str(p.get("PAY_CD"));
		require(pay.isEmpty() || "WAIT".equals(pay) || "DONE".equals(pay), "결제상태를 골라 주세요.");
		r.put("PAY_CD", "DONE".equals(pay) ? "DONE" : "WAIT");
		r.put("PAY_DT", "DONE".equals(pay) ? date(str(p.get("PAY_DT")), "결제일") : null);
		return r;
	}

	/** 「23,000원」도 받음, 비면 null */
	static Integer amount(Object v) {
		String amt = str(v).replaceAll("[,\\s원]", "");
		if (amt.isEmpty()) return null;
		require(amt.matches("\\d{1,8}"), "비용은 0 이상 숫자로 넣어 주세요.");
		return Integer.valueOf(amt);
	}

	public void delete(long sq) {
		require(jdbc.update("DELETE FROM TB_EEP_QUICK_M WHERE QUICK_SQ = ?", sq) == 1, "퀵 발송 건을 찾지 못했습니다. 새로 고쳐 주세요.");
		jdbc.update("DELETE FROM TB_EEP_QUICK_LINK_R WHERE QUICK_SQ = ?", sq);
	}

	// ── 결제 요청 메일: 결제자가 로그인 없이 그 건의 비용·결제일만 넣는 링크(장비 전수조사 메일과 같은 방식) ──

	static final String MAIL_PAY = "QUICK_PAY";
	private static final int LINK_DAYS = 90;

	/** 검토중인 건을 결제자(메일 설정 「퀵 결제 요청」의 받는 사람)에게 보낸다. 다시 보내면 예전 링크는 끝난다. @return 화면에 보일 한 줄 */
	public String sendPayMail(long sq) {
		List<Map<String, Object>> found = jdbc.queryForList("SELECT " + COLS + " FROM TB_EEP_QUICK_M WHERE QUICK_SQ = ?", sq);
		require(!found.isEmpty() && "WAIT".equals(found.get(0).get("PAY_CD")), "검토중인 건만 결제 요청 메일을 보낼 수 있습니다.");
		String[] to = mailConf.to(MAIL_PAY);
		require(to.length > 0, "결제자가 정해지지 않았습니다. 화면 위 「💳 결제자」에서 먼저 정해 주세요.");
		Map<String, Object> r = found.get(0);
		String token = BoEquipmentService.newToken();
		try {
			MailConfService.Mail m = mailConf.create(MAIL_PAY, false);
			m.h.setTo(to);
			m.h.setSubject("[이에스티소프트] 퀵 결제 요청 - " + r.get("SEND_DT") + " " + r.get("RECV_NM"));
			m.h.setText(payMailHtml(r, BoLabService.SITE + "/quick/pay.do?t=" + token), true);
			// 메일이 닿기 전에 링크가 살아 있어야 한다. 실패하면 발송일은 남지 않는다
			jdbc.update("INSERT INTO TB_EEP_QUICK_LINK_R (QUICK_SQ, TOKEN_HASH, LINK_DT) VALUES (?, ?, " + KST + ")"
					+ " ON DUPLICATE KEY UPDATE TOKEN_HASH = VALUES(TOKEN_HASH), LINK_DT = VALUES(LINK_DT), MAIL_DT = NULL, USED_DT = NULL", sq, BoLabService.hash(token));
			mailConf.send(m);
		} catch (RuntimeException | MessagingException e) {
			throw new IllegalArgumentException("결제 요청 메일을 보내지 못했습니다.\n" + MailConfService.reason(e));
		}
		jdbc.update("UPDATE TB_EEP_QUICK_LINK_R SET MAIL_DT = " + KST + " WHERE QUICK_SQ = ?", sq);
		List<String> names = new ArrayList<>();
		for (Map<String, Object> p : mailConf.toInfo(MAIL_PAY)) if (p.get("EMAIL") != null) names.add(str(p.get("NM") == null ? p.get("EMAIL") : p.get("NM")));
		return String.join(", ", names) + " 님에게 결제 요청 메일을 보냈습니다.";
	}

	static String payMailHtml(Map<String, Object> r, String url) {
		return "<div style=\"font-family:'Malgun Gothic',sans-serif;font-size:14px;line-height:1.7;color:#222\">퀵 발송 비용 결제를 요청드립니다.<br><br>"
				+ "<b>발송일</b> " + esc(r.get("SEND_DT")) + "<br><b>수령인</b> " + esc(r.get("RECV_NM")) + "<br><b>배송 물품</b> " + esc(r.get("ITEM_TXT") == null ? "-" : r.get("ITEM_TXT")) + "<br><br>"
				+ "결제한 뒤 아래 버튼을 눌러 비용과 결제일을 넣고 확인하면 퀵 발송 대장에 결제 완료로 들어갑니다.<br><br>"
				+ "<a href=\"" + esc(url) + "\" style=\"display:inline-block;background:#0b6e8a;color:#fff;padding:10px 20px;border-radius:6px;text-decoration:none;font-weight:bold\">결제 내용 입력하기</a><br><br>"
				+ "<span style=\"color:#888;font-size:12px\">이 링크는 로그인 없이 이 퀵 한 건만 입력할 수 있으니 다른 사람에게 전달하지 말아 주세요. " + LINK_DAYS + "일 동안 쓸 수 있고, 메일을 다시 받으면 가장 최근 메일의 링크를 써 주세요.</span></div>";
	}

	private static String esc(Object v) {
		return HtmlUtils.htmlEscape(str(v));
	}

	/** 링크 화면 내용. 쓸 수 없는 링크면 ERROR 만 */
	public Map<String, Object> payLinkView(String token) {
		List<Map<String, Object>> l = jdbc.queryForList("SELECT DATE_FORMAT(Q.SEND_DT, '%Y-%m-%d') SEND_DT, RECV_NM, FROM_NM, TO_ADDR, ITEM_TXT, COST_AMT, PAY_CD, DATE_FORMAT(PAY_DT, '%Y-%m-%d') PAY_DT"
				+ " FROM TB_EEP_QUICK_LINK_R L JOIN TB_EEP_QUICK_M Q ON Q.QUICK_SQ = L.QUICK_SQ WHERE L.TOKEN_HASH = ? AND L.LINK_DT > " + KST + " - INTERVAL " + LINK_DAYS + " DAY", BoLabService.hash(str(token)));
		if (!l.isEmpty()) return l.get(0);
		Map<String, Object> out = new HashMap<>();
		out.put("ERROR", "잘못된 링크이거나 기간이 지났습니다. 메일을 여러 번 받았으면 가장 최근 메일의 링크를 열어 주세요.");
		return out;
	}

	/** 링크에서 확인: 비용·결제일을 넣고 완료로. 검토중일 때 한 번만 */
	public void payByLink(String token, String cost, String payDt) {
		Integer amt = amount(cost);
		LocalDate d = date(payDt, "결제일");
		require(amt != null && amt > 0, "결제 비용을 넣어 주세요.");
		require(d != null, "결제일을 넣어 주세요.");
		int n = jdbc.update("UPDATE TB_EEP_QUICK_M Q JOIN TB_EEP_QUICK_LINK_R L ON L.QUICK_SQ = Q.QUICK_SQ SET Q.COST_AMT = ?, Q.PAY_CD = 'DONE', Q.PAY_DT = ?, Q.UPDT_EMPLY_ID = 'MAIL_LINK', Q.UPDT_DT = NOW(), L.USED_DT = " + KST
				+ " WHERE L.TOKEN_HASH = ? AND Q.PAY_CD = 'WAIT' AND L.LINK_DT > " + KST + " - INTERVAL " + LINK_DAYS + " DAY", amt, d, BoLabService.hash(str(token)));
		require(n > 0, "이미 결제 완료로 처리됐거나 끝난 링크입니다. 새로고침해 주세요.");
	}

	/** 지금 결제자 [{NM, EMAIL, MISSING}] */
	public List<Map<String, Object>> payer() {
		return mailConf.toInfo(MAIL_PAY);
	}

	/** 결제자로 고를 수 있는 계정(메일이 있는 것만) */
	public List<Map<String, Object>> payerUsers() {
		List<Map<String, Object>> l = mailConf.users();
		l.removeIf(u -> u.get("EMAIL") == null);
		return l;
	}

	public void savePayer(String to, String user) {
		mailConf.saveTo(MAIL_PAY, to, user);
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
