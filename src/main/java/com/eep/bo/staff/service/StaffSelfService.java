package com.eep.bo.staff.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.mail.MessagingException;
import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.util.HtmlUtils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.common.upload.Upload;
import com.eep.bo.equipment.service.BoEquipmentService;
import com.eep.bo.lab.service.BoLabService;
import com.eep.bo.system.service.MailConfService;

import common.util.RrnCipher;

/**
 * 인사 › 정보 수정 요청(plans/staff-self-update-spec.html). 담당자가 고른 항목을 직원이 메일 링크에서 고쳐 제출하고, 담당자가 비교해 고른 것만 인사카드에 적용한다.
 * 제출본(DATA_ENC)은 {CHG: 바뀐 것, NOTES: 재요청 사유} JSON 을 통째로 암호화하고 검토가 끝나면 지운다. LOG_TXT 에는 값 없이 항목 이름만 남긴다.
 * 표·메뉴·메일 설정 줄은 기동 때 없으면 만든다.
 * 되돌리기: DELETE FROM TB_EEP_ROLE_MENU_R WHERE MENU_CODE = 'H00012'; DELETE FROM TB_EEP_MENU WHERE MENU_CODE = 'H00012';
 *          DROP TABLE TB_EEP_HR_SELF_REQ_M, TB_EEP_HR_SELF_FILE_R; DELETE FROM TB_EEP_MAIL_USE_M WHERE USE_CD = 'SELF_REQ';
 */
@Service
public class StaffSelfService {

	public static final String PAGE = "/admin/selfreq/openSelfReqList.do";
	static final String MAIL = "SELF_REQ";
	static final int DAYS = 7, MAX_DAYS = 30, MAX_ROWS = 60;
	private static final int TRIES = 5, LOCK_MIN = 10;
	/** 암호화하면 1.8배쯤 커져 DB 한 번에 보낼 수 있는 크기(16MB)를 넘지 않게 */
	private static final int MAX_FILE = 7 * 1024 * 1024;
	private static final String KST = "DATE_ADD(UTC_TIMESTAMP(), INTERVAL 9 HOUR)";
	private static final String DEAD = "제출 기한이 지났거나 새 링크가 발송되었습니다. 인사 담당자에게 문의해 주세요.";
	private static final ObjectMapper JSON = new ObjectMapper();

	/** 요청할 항목 → 이름, 인사카드 칸 {컬럼, 이름}... */
	static final Map<String, String> ITEMS = new LinkedHashMap<>();
	static final Map<String, String[][]> FIELDS = new HashMap<>();
	/** 여러 건 항목의 기존 인사카드 칸(직원관리 화면의 LISTS 와 같다). 추가한 건은 항목 표에 있다 */
	static final Map<String, String[][]> BASE = new HashMap<>();
	private static final Map<String, Integer> MAX = new HashMap<>();
	static {
		item("PHONE", "전화번호", "PHONE", "전화번호");
		item("EMAIL", "개인 메일", "EMAIL", "개인 메일");
		item("ADDR", "주소", "ADDR", "주소(시도)");
		item("STATION", "지하철역", "STATION", "인근지하철역");
		item("BANK", "급여 계좌", "BANK_NM", "은행", "ACCOUNT", "계좌번호");
		item("EMG", "비상연락망");
		item("EDU", "학력", "FINAL_EDU", "최종학력");
		item("MIL", "병역", "MIL_IN_DT", "입대일", "MIL_OUT_DT", "전역일", "MIL_EXEMPT", "면제사유");
		item("TRAIN", "교육·자격", "CERT_DT", "정보처리기사");
		item("ETC", "기타", "PREV_CAREER", "이전경력", "HOBBY", "취미", "LANG_SKILL", "외국어", "SPECIALTY", "특기");
		item("CAREER", "수행이력");
		item("RRN", "주민등록번호", "RRN", "주민등록번호");
		item("DOCS", "서류");
		BASE.put("EMG", new String[][] { { "EMG_REL1", "EMG_TEL1" }, { "EMG_REL2", "EMG_TEL2" } });
		BASE.put("EDU", new String[][] { { "HS_KIND", "HS_NM", "HS_MAJOR", "HS_GRAD", "HS_STATE" }, { "UNIV_KIND", "UNIV_NM", "UNIV_MAJOR", "UNIV_GRAD", "UNIV_STATE" } });
		BASE.put("TRAIN", new String[][] { { "EDU_NM", "EDU_ORG", "EDU_START_DT", "EDU_END_DT" } });
		// 표 칸 길이. 여기 없으면 200
		Object[][] m = { { "ADDR", 500 }, { "PHONE", 50 }, { "BANK_NM", 50 }, { "FINAL_EDU", 50 }, { "MIL_IN_DT", 50 }, { "MIL_OUT_DT", 50 }, { "CERT_DT", 50 }, { "PREV_CAREER", 500 },
				{ "EMG.C1", 50 }, { "EMG.C2", 50 }, { "EDU.C1", 30 }, { "EDU.C4", 50 }, { "EDU.C5", 10 }, { "TRAIN.C1", 100 }, { "TRAIN.C3", 50 }, { "TRAIN.C4", 50 },
				{ "CAREER.PRJ_NM", 300 }, { "CAREER.WORK_NM", 500 }, { "CAREER.ROLE_NM", 100 }, { "CAREER.LANG_NM", 500 }, { "CAREER.DBMS_NM", 500 }, { "CAREER.TOOL_NM", 500 },
				{ "CAREER.FRAMEWORK_NM", 500 }, { "CAREER.ETC_NM", 500 } };
		for (Object[] x : m) MAX.put((String) x[0], (Integer) x[1]);
	}

	private static void item(String cd, String nm, String... f) {
		ITEMS.put(cd, nm);
		String[][] l = new String[f.length / 2][];
		for (int i = 0; i < l.length; i++) l[i] = new String[] { f[i * 2], f[i * 2 + 1] };
		FIELDS.put(cd, l);
	}

	/** 비교에 쓰는 인사카드 값. ACCOUNT·RRN 은 원문이라 화면으로 내보내지 않는다 */
	static class Card {
		final Map<String, String> f = new HashMap<>();
		/** 항목 → 열쇠(B0·B1 기존 칸, I번호 추가한 건, D번호 투입 건, P번호 직접 입력) → 줄 */
		final Map<String, Map<String, Map<String, String>>> l = new HashMap<>();
		/** 파일이 없는 서류 코드 */
		final Set<String> docs = new LinkedHashSet<>();
	}

	private JdbcTemplate jdbc;
	@Autowired
	private BoStaffService staffs;
	@Autowired
	private StaffCareerService career;
	@Autowired
	private StaffDriveService drive;
	@Autowired
	private MailConfService mailConf;

	@Autowired
	public void setDataSource(@Qualifier("dataSource") DataSource dataSource) {
		jdbc = new JdbcTemplate(dataSource);
	}

	@javax.annotation.PostConstruct
	public void ensureSchema() {
		try {
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_HR_SELF_REQ_M (REQ_SQ BIGINT AUTO_INCREMENT PRIMARY KEY, STAFF_SQ INT NOT NULL,"
					+ " STATUS_CD VARCHAR(10) NOT NULL DEFAULT 'SENT' COMMENT 'SENT 제출 대기, SUBMIT 검토 필요, RE 재요청, DONE 완료', ITEMS VARCHAR(200) NOT NULL COMMENT '요청 항목 코드(쉼표)',"
					+ " TOKEN_HASH CHAR(64) NULL COMMENT '링크 토큰의 SHA-256(원문은 저장하지 않는다)', DUE_DT DATE NOT NULL, MAIL_ADDR VARCHAR(200) NULL, ACC_SQ VARCHAR(20) NULL COMMENT '보낸 메일 계정',"
					+ " SEND_EMPLY_ID VARCHAR(50) NULL, SEND_DT DATETIME NULL COMMENT '메일 발송 성공', SUBMIT_DT DATETIME NULL, REV_NO INT NOT NULL DEFAULT 0 COMMENT '제출 횟수',"
					+ " FAIL_CNT INT NOT NULL DEFAULT 0, LOCK_DT DATETIME NULL COMMENT '본인 확인 잠금이 풀리는 때', DATA_ENC LONGTEXT NULL COMMENT '제출본·재요청 사유(암호화, 끝나면 지움)',"
					+ " LOG_TXT MEDIUMTEXT NULL COMMENT '기록 JSON(값 없이 항목 이름만)', REG_DT DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, UNIQUE KEY UX_SELF_TOKEN (TOKEN_HASH), KEY IX_SELF_STAFF (STAFF_SQ))"
					+ " DEFAULT CHARSET=utf8mb4 COMMENT='인사정보 본인 수정 요청'");
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_HR_SELF_FILE_R (FILE_SQ BIGINT AUTO_INCREMENT PRIMARY KEY, REQ_SQ BIGINT NOT NULL, DOC_CD VARCHAR(20) NOT NULL, FILE_NM VARCHAR(255) NOT NULL,"
					+ " DATA_ENC LONGTEXT NOT NULL COMMENT '파일(암호화). 적용하면 드라이브로 옮기고 지운다', REG_DT DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, UNIQUE KEY UX_SELF_FILE (REQ_SQ, DOC_CD))"
					+ " DEFAULT CHARSET=utf8mb4 COMMENT='본인 수정 요청에 올린 서류'");
			jdbc.update("INSERT IGNORE INTO TB_EEP_MAIL_USE_M (USE_CD, ACC_SQ, TO_LIST) VALUES (?, 1, NULL)", MAIL);
			// 직원관리와 같은 묶음에 메뉴를 넣고, 처음 넣을 때만 직원관리 권한을 가진 역할에 같이 준다
			int n = jdbc.update("INSERT INTO TB_EEP_MENU (MENU_CODE, MENU_NM, REL_CODE, MENU_DEPTH, MENU_URL, ICON_NM, SORT_NO, USE_YN, AUTH_PATTERN, NEW_WIN_YN, FRST_REGISTER, FRST_REG_DT, LAST_UPDT_DT)"
					+ " SELECT 'H00012', '정보 수정 요청', S.REL_CODE, S.MENU_DEPTH, ?, NULL, (SELECT IFNULL(MAX(M.SORT_NO), 0) + 1 FROM (SELECT SORT_NO, REL_CODE FROM TB_EEP_MENU) M WHERE M.REL_CODE = S.REL_CODE),"
					+ " 'Y', '/admin/selfreq/**', 'N', 'system', NOW(), NOW() FROM (SELECT REL_CODE, MENU_DEPTH FROM TB_EEP_MENU WHERE MENU_URL = '/admin/staff/openStaffList.do' LIMIT 1) S"
					+ " WHERE NOT EXISTS (SELECT 1 FROM (SELECT MENU_CODE, MENU_URL FROM TB_EEP_MENU) X WHERE X.MENU_CODE = 'H00012' OR X.MENU_URL = ?)", PAGE, PAGE);
			if (n == 1) jdbc.update("INSERT IGNORE INTO TB_EEP_ROLE_MENU_R (ROLE_SQ, MENU_CODE) SELECT R.ROLE_SQ, 'H00012' FROM TB_EEP_ROLE_MENU_R R"
					+ " JOIN TB_EEP_MENU M ON M.MENU_CODE = R.MENU_CODE WHERE M.MENU_URL = '/admin/staff/openStaffList.do'");
		} catch (RuntimeException e) {
			System.out.println("SELF_REQ_SCHEMA_ERROR " + e.getClass().getSimpleName() + " " + e.getMessage());
		}
	}

	// ── 담당자: 목록·보내기 ──

	public List<Map<String, Object>> list() {
		// 제출하지 않고 기한이 지난 요청에 남은 서류 파일은 지운다
		jdbc.update("DELETE F FROM TB_EEP_HR_SELF_FILE_R F LEFT JOIN TB_EEP_HR_SELF_REQ_M R ON R.REQ_SQ = F.REQ_SQ WHERE R.REQ_SQ IS NULL OR R.STATUS_CD = 'DONE' OR (R.STATUS_CD <> 'SUBMIT' AND R.DUE_DT < DATE(" + KST + "))");
		List<Map<String, Object>> rows = jdbc.queryForList("SELECT R.REQ_SQ, R.STAFF_SQ, IF(R.STATUS_CD IN ('SENT', 'RE') AND R.DUE_DT < DATE(" + KST + "), 'LATE', R.STATUS_CD) AS STATUS_CD, R.ITEMS,"
				+ " DATE_FORMAT(R.DUE_DT, '%Y-%m-%d') AS DUE_DT, DATE_FORMAT(R.SEND_DT, '%Y-%m-%d %H:%i') AS SEND_DT, DATE_FORMAT(R.SUBMIT_DT, '%Y-%m-%d %H:%i') AS SUBMIT_DT,"
				+ " IFNULL((SELECT E.EMPLY_NM FROM TB_EEP_EMPLY_M E WHERE E.EMPLY_ID = R.SEND_EMPLY_ID LIMIT 1), R.SEND_EMPLY_ID) AS SEND_NM, S.STAFF_NM, S.DEPT_NM"
				+ " FROM TB_EEP_HR_SELF_REQ_M R JOIN TB_EEP_HR_STAFF_M S ON S.STAFF_SQ = R.STAFF_SQ ORDER BY R.REQ_SQ DESC");
		for (Map<String, Object> r : rows) r.put("ITEM_NMS", names(codes(s(r.get("ITEMS")))));
		return rows;
	}

	/** 보내기 창에 보일 직원: 받을 주소(없으면 보낼 수 없는 까닭), 재직자 전부 */
	public List<Map<String, Object>> targets() {
		List<Map<String, Object>> rows = jdbc.queryForList("SELECT STAFF_SQ, STAFF_NM, DEPT_NM, STATUS_CD, EMAIL, COMPANY_EMAIL, PHONE, RRN_ENC,"
				+ " (SELECT COUNT(*) FROM TB_EEP_HR_SELF_REQ_M R WHERE R.STAFF_SQ = S.STAFF_SQ AND R.STATUS_CD = 'SUBMIT') AS WAITING FROM TB_EEP_HR_STAFF_M S ORDER BY STAFF_NM");
		for (Map<String, Object> r : rows) {
			String mail = mailOf(r), way = way(r);
			r.put("NO_RRN", secret(r.remove("RRN_ENC")).isEmpty());
			r.remove("PHONE");
			r.put("MAIL", mail);
			r.put("WHY", mail.isEmpty() ? "메일 주소가 없어 보낼 수 없음" : way == null ? "본인 확인에 쓸 주민번호·전화번호가 없음" : ((Number) r.remove("WAITING")).intValue() > 0 ? "제출한 정보를 먼저 검토해 주세요" : null);
		}
		return rows;
	}

	/** 한 명에게 보낸다. 끝나지 않은 요청이 있으면 그 요청을 새 항목·새 링크로 바꾼다(직원마다 링크 하나). @return 받은 주소 */
	public synchronized String send(int staffSq, String itemCsv, String accSq, String due, String loginId, boolean superUser) {
		Map<String, Object> staff = staffs.one(staffSq);
		Card card = card(staff);
		List<String> items = codes(itemCsv);
		if (!card.f.get("RRN").isEmpty()) items.remove("RRN");
		if (card.docs.isEmpty()) items.remove("DOCS");
		require(!items.isEmpty(), "이 직원에게 요청할 항목이 없습니다(주민등록번호는 비어 있을 때만, 서류는 미제출이 있을 때만 요청합니다).");
		List<Map<String, Object>> open = jdbc.queryForList("SELECT REQ_SQ, STATUS_CD FROM TB_EEP_HR_SELF_REQ_M WHERE STAFF_SQ = ? AND STATUS_CD <> 'DONE' ORDER BY REQ_SQ DESC LIMIT 1", staffSq);
		long sq;
		if (open.isEmpty()) {
			KeyHolder key = new GeneratedKeyHolder();
			jdbc.update(con -> {
				PreparedStatement ps = con.prepareStatement("INSERT INTO TB_EEP_HR_SELF_REQ_M (STAFF_SQ, ITEMS, DUE_DT) VALUES (?, ?, ?)", Statement.RETURN_GENERATED_KEYS);
				ps.setInt(1, staffSq);
				ps.setString(2, String.join(",", items));
				ps.setString(3, dueDate(due).toString());
				return ps;
			}, key);
			sq = key.getKey().longValue();
		} else {
			require(!"SUBMIT".equals(open.get(0).get("STATUS_CD")), "제출한 정보가 검토를 기다리고 있습니다. 먼저 검토해 주세요.");
			sq = ((Number) open.get(0).get("REQ_SQ")).longValue();
			jdbc.update("UPDATE TB_EEP_HR_SELF_REQ_M SET STATUS_CD = 'SENT', ITEMS = ?, DATA_ENC = NULL, SUBMIT_DT = NULL WHERE REQ_SQ = ?", String.join(",", items), sq);
			jdbc.update("DELETE FROM TB_EEP_HR_SELF_FILE_R WHERE REQ_SQ = ?", sq);
		}
		return mail(sq, staff, accSq, due, loginId, superUser, "보냄: " + names(items));
	}

	/** 같은 항목으로 새 링크를 다시 보낸다(재요청 사유는 그대로) */
	public synchronized String resend(long reqSq, String loginId, boolean superUser) {
		Map<String, Object> r = row(reqSq);
		require("SENT".equals(r.get("STATUS_CD")) || "RE".equals(r.get("STATUS_CD")), "제출 대기·재요청·기한 지남인 요청만 다시 보낼 수 있습니다.");
		return mail(reqSq, staffs.one(r.get("STAFF_SQ")), account(r, loginId, superUser), null, loginId, superUser, "다시 보냄");
	}

	/** 처음 보낸 계정은 본인이거나 슈퍼관리자일 때만 이어 쓰고, 아니면 메일 설정의 계정 */
	private static String account(Map<String, Object> r, String loginId, boolean superUser) {
		return superUser || loginId.equals(r.get("SEND_EMPLY_ID")) ? s(r.get("ACC_SQ")) : "";
	}

	private String mail(long sq, Map<String, Object> staff, String accSq, String due, String loginId, boolean superUser, String log) {
		String to = mailOf(staff);
		require(!to.isEmpty(), staff.get("STAFF_NM") + " 님은 인사카드에 메일 주소가 없어 보낼 수 없습니다.");
		require(way(staff) != null, staff.get("STAFF_NM") + " 님은 본인 확인에 쓸 주민등록번호와 전화번호가 모두 없어 보낼 수 없습니다.");
		LocalDate d = dueDate(due);
		String token = BoEquipmentService.newToken();
		boolean re = "RE".equals(row(sq).get("STATUS_CD"));
		// 메일이 닿기 전에 링크가 살아 있어야 한다. 실패하면 SEND_DT 가 비어 목록에 「메일 실패」 로 보인다
		jdbc.update("UPDATE TB_EEP_HR_SELF_REQ_M SET TOKEN_HASH = ?, DUE_DT = ?, MAIL_ADDR = ?, ACC_SQ = ?, SEND_EMPLY_ID = ?, SEND_DT = NULL, FAIL_CNT = 0, LOCK_DT = NULL WHERE REQ_SQ = ?",
				BoLabService.hash(token), d.toString(), to, accSq, loginId, sq);
		try {
			MailConfService.Mail m = mailConf.create(MAIL, false, accSq, loginId, superUser);
			MailConfService.setTo(m.h, to, "받는 주소", MailConfService.CARD_FIX);
			m.h.setSubject("[이에스티소프트] 인사정보를 " + (re ? "다시 " : "") + "확인해 주세요");
			m.h.setText(mailHtml(s(staff.get("STAFF_NM")), d, re, BoLabService.SITE + "/self/info.do?t=" + token), true);
			mailConf.send(m);
		} catch (RuntimeException | MessagingException e) {
			throw new IllegalArgumentException(staff.get("STAFF_NM") + " 님에게 메일을 보내지 못했습니다.\n" + MailConfService.reason(e));
		}
		jdbc.update("UPDATE TB_EEP_HR_SELF_REQ_M SET SEND_DT = " + KST + " WHERE REQ_SQ = ?", sq);
		log(sq, loginId, log);
		return to;
	}

	static String mailHtml(String name, LocalDate due, boolean re, String url) {
		return "<div style=\"font-family:'Malgun Gothic',sans-serif;font-size:14px;line-height:1.7;color:#222\">" + HtmlUtils.htmlEscape(name) + " 님, 안녕하세요.<br><br>"
				+ (re ? "제출해 주신 인사정보 중 다시 확인할 항목이 있습니다. 아래 버튼을 눌러 사유를 보시고 고쳐서 다시 제출해 주세요." : "회사에 등록된 인사정보를 확인하시고, 바뀐 내용이 있으면 고쳐서 제출해 주세요.") + "<br><br>"
				+ "<b>제출 기한</b> " + due.getYear() + "년 " + due.getMonthValue() + "월 " + due.getDayOfMonth() + "일(" + "월화수목금토일".charAt(due.getDayOfWeek().getValue() - 1) + ")<br><br>"
				+ "<a href=\"" + HtmlUtils.htmlEscape(url) + "\" style=\"display:inline-block;background:#0b6e8a;color:#fff;padding:10px 20px;border-radius:6px;text-decoration:none;font-weight:bold\">내 정보 확인하기</a><br><br>"
				+ "<span style=\"color:#666;font-size:12px\">이 링크는 본인 전용이니 다른 사람에게 전달하지 말아 주세요. 메일을 다시 받으면 가장 최근 메일의 링크만 열립니다.</span></div>";
	}

	// ── 담당자: 검토·적용 ──

	public int staffOf(long reqSq) {
		return ((Number) row(reqSq).get("STAFF_SQ")).intValue();
	}

	/** 상세: 바뀐 항목 비교(검토 필요일 때), 재요청 사유, 기록 */
	public Map<String, Object> review(long reqSq) {
		Map<String, Object> r = row(reqSq), staff = staffs.one(r.get("STAFF_SQ")), data = data(r), out = new HashMap<>();
		Card card = card(staff);
		List<Map<String, Object>> rows = new ArrayList<>();
		if ("SUBMIT".equals(r.get("STATUS_CD"))) for (Map<String, Object> c : list(data.get("CHG"))) rows.add(view(c, card));
		out.put("CHG", rows);
		out.put("NOTES", list(data.get("NOTES")));
		out.put("LOG", list(StaffCareerService.parseMap("{\"L\":" + (s(r.get("LOG_TXT")).isEmpty() ? "[]" : r.get("LOG_TXT")) + "}").get("L")));
		out.put("REV_NO", r.get("REV_NO"));
		out.put("STATUS_CD", r.get("STATUS_CD"));
		out.put("STAFF_NM", staff.get("STAFF_NM"));
		out.put("SUBMIT_DT", r.get("SUBMIT_DT"));
		out.put("WAY", "BIRTH".equals(way(staff)) ? "생년월일 일치" : "전화번호 뒤 4자리 일치");
		return out;
	}

	/** 비교 한 줄. 계좌·주민번호는 가린다 */
	private static Map<String, Object> view(Map<String, Object> c, Card card) {
		Map<String, String> now = now(c, card), old = strs(c.get("B")), val = strs(c.get("V"));
		String act = s(c.get("ACT"));
		Map<String, Object> v = new HashMap<>();
		for (String k : new String[] { "ID", "ITEM", "ACT", "LABEL" }) v.put(k, c.get(k));
		if ("DOC".equals(act)) {
			v.put("NOW", card.docs.contains(s(c.get("K"))) ? "미제출" : "파일 있음");
			v.put("NEW", val.get("FILE_NM"));
			v.put("FILE_SQ", val.get("FILE_SQ"));
			return v;
		}
		v.put("NOW", "ADD".equals(act) ? "(없음)" : now == null ? "(인사카드에서 지워짐)" : show(c, now));
		v.put("NEW", "DEL".equals(act) ? "(삭제)" : show(c, val));
		v.put("STALE", !"ADD".equals(act) && !old.equals(now)); // 제출한 뒤에 인사카드가 바뀌었다
		if (!s(val.get("ACCOUNT")).isEmpty()) v.put("SECRET", "ACCOUNT");
		if (val.containsKey("RRN")) v.put("SECRET", "RRN");
		return v;
	}

	/** 👁 원문: 제출한 값(OLD 가 Y 면 인사카드 값) */
	public String reveal(long reqSq, int id, boolean old) {
		Map<String, Object> r = row(reqSq);
		for (Map<String, Object> c : list(data(r).get("CHG"))) {
			if (num(c.get("ID")) != id) continue;
			String f = "RRN".equals(c.get("ITEM")) ? "RRN" : "ACCOUNT";
			return old ? card(staffs.one(r.get("STAFF_SQ"))).f.get(f) : s(strs(c.get("V")).get(f));
		}
		throw new IllegalArgumentException("제출한 값을 찾지 못했습니다. 새로 열어 주세요.");
	}

	/** {name, data} */
	public Object[] file(long reqSq, long fileSq) {
		List<Map<String, Object>> l = jdbc.queryForList("SELECT FILE_NM, DATA_ENC FROM TB_EEP_HR_SELF_FILE_R WHERE REQ_SQ = ? AND FILE_SQ = ?", reqSq, fileSq);
		require(!l.isEmpty(), "파일이 바뀌었거나 지워졌습니다. 새로 열어 주세요.");
		return new Object[] { l.get(0).get("FILE_NM"), Base64.getDecoder().decode(RrnCipher.decrypt((String) l.get(0).get("DATA_ENC"))) };
	}

	/**
	 * 체크한 것(ids)만 인사카드에 적용한다. 나머지는 re 면 사유(whys: 번호 → 글)와 함께 다시 요청하고, 아니면 버린다.
	 * 하나라도 적용하지 못하면 남은 것은 「검토 필요」 로 두고 까닭을 알린다. @return 화면에 보일 글
	 * shortcut: 두 사람이 같이 눌러도 한 번만 적용되게 synchronized 로 막는다, 서버를 여러 대로 늘리면 DB 잠금으로 바꾼다
	 */
	public synchronized String apply(long reqSq, int rev, Collection<Integer> ids, Map<String, Object> whys, boolean re, String loginId, boolean superUser) {
		Map<String, Object> r = row(reqSq), data = data(r);
		require("SUBMIT".equals(r.get("STATUS_CD")) && num(r.get("REV_NO")) == rev, "직원이 다시 제출했거나 이미 처리한 요청입니다. 새로 열어 주세요.");
		List<Map<String, Object>> rest = list(data.get("CHG")), todo = new ArrayList<>();
		boolean docs = false;
		for (Map<String, Object> c : rest) {
			if (ids.contains(num(c.get("ID")))) {
				todo.add(c);
				docs |= "DOC".equals(c.get("ACT"));
			} else if (re) {
				String why = s(whys.get(s(c.get("ID")))).trim();
				require(!why.isEmpty() && why.length() <= 200, "「" + c.get("LABEL") + "」 의 사유를 200자 안으로 적어 주세요.");
				c.put("WHY", why);
			}
		}
		if (docs) drive.token(); // 드라이브가 연결돼 있지 않으면 아무것도 적용하기 전에 알린다
		Object staffSq = r.get("STAFF_SQ");
		List<String> done = new ArrayList<>(), failed = new ArrayList<>();
		for (Map<String, Object> c : todo) {
			try {
				applyOne(c, staffSq, reqSq, loginId);
			} catch (IllegalArgumentException e) {
				failed.add(c.get("LABEL") + ": " + e.getMessage());
				continue;
			} catch (RuntimeException e) {
				System.out.println("SELF_REQ_APPLY_ERROR " + e.getClass().getSimpleName());
				failed.add(c.get("LABEL") + ": " + (e instanceof HttpStatusCodeException ? "구글 드라이브에 올리지 못했습니다" : "저장하지 못했습니다") + " (" + e.getClass().getSimpleName() + ")");
				continue;
			}
			done.add(s(c.get("LABEL")));
			rest.remove(c);
			save(reqSq, data); // 중간에 멈춰도 적용한 것이 두 번 들어가지 않게 바로 뺀다
		}
		String did = done.isEmpty() ? "" : "적용: " + String.join(", ", done);
		if (!failed.isEmpty()) {
			if (!did.isEmpty()) log(reqSq, loginId, did);
			return done.size() + "개를 적용했고 " + failed.size() + "개는 적용하지 못했습니다. 남은 항목은 「검토 필요」 에 그대로 있습니다.\n" + String.join("\n", failed);
		}
		if (rest.isEmpty() || !re) {
			List<String> drop = new ArrayList<>();
			for (Map<String, Object> c : rest) drop.add(s(c.get("LABEL")));
			log(reqSq, loginId, (did + (drop.isEmpty() ? "" : (did.isEmpty() ? "" : " / ") + "적용 안 함: " + String.join(", ", drop))));
			finish(reqSq);
			return done.size() + "개를 적용하고 끝냈습니다.";
		}
		List<Map<String, Object>> notes = new ArrayList<>(), keep = new ArrayList<>();
		Set<String> items = new LinkedHashSet<>();
		List<String> again = new ArrayList<>();
		for (Map<String, Object> c : rest) {
			Map<String, Object> n = new HashMap<>();
			n.put("ITEM", c.get("ITEM"));
			n.put("LABEL", c.get("LABEL"));
			n.put("WHY", c.remove("WHY"));
			notes.add(n);
			items.add(s(c.get("ITEM")));
			again.add(s(c.get("LABEL")));
			if ("DOC".equals(c.get("ACT")) || "RRN".equals(c.get("ITEM"))) continue;
			// 계좌 원문은 지우고 은행 이름만 다시 채워 보인다
			Map<String, String> v = strs(c.get("V"));
			if (v.remove("ACCOUNT") != null) c.put("V", v);
			keep.add(c);
		}
		data.put("CHG", keep);
		data.put("NOTES", notes);
		save(reqSq, data);
		jdbc.update("DELETE FROM TB_EEP_HR_SELF_FILE_R WHERE REQ_SQ = ?", reqSq);
		jdbc.update("UPDATE TB_EEP_HR_SELF_REQ_M SET STATUS_CD = 'RE', ITEMS = ? WHERE REQ_SQ = ?", String.join(",", items), reqSq);
		if (!did.isEmpty()) log(reqSq, loginId, did);
		String head = done.size() + "개를 적용하고 " + again.size() + "개를 재요청했습니다.";
		try {
			mail(reqSq, staffs.one(staffSq), account(r, loginId, superUser), null, loginId, superUser, "재요청: " + String.join(", ", again));
			return head;
		} catch (IllegalArgumentException e) { // 적용은 끝났으니 메일만 다시 보내면 된다
			return head + "\n하지만 재요청 메일은 가지 않았습니다. 목록에서 체크해 「다시 보내기」 를 눌러 주세요.\n" + e.getMessage();
		}
	}

	private void applyOne(Map<String, Object> c, Object staffSq, long reqSq, String loginId) {
		String act = s(c.get("ACT")), item = s(c.get("ITEM")), k = s(c.get("K"));
		Map<String, String> val = strs(c.get("V")), old = strs(c.get("B"));
		if ("DOC".equals(act)) {
			Object[] f = file(reqSq, Long.parseLong(val.get("FILE_SQ")));
			drive.upload(staffSq, k, (String) f[0], mime((String) f[0]), (byte[]) f[1], loginId);
			return;
		}
		if ("SET".equals(act)) {
			for (Map.Entry<String, String> e : val.entrySet()) if (!e.getValue().equals(old.get(e.getKey()))) field(staffSq, e.getKey(), e.getValue(), loginId);
			return;
		}
		Map<String, String> now = now(c, card(staffs.one(staffSq)));
		if (now == null && "DEL".equals(act)) return; // 이미 지워졌다
		require(now != null || "ADD".equals(act), "인사카드에서 지워진 항목입니다. 체크를 끄고 다시 진행해 주세요.");
		Map<String, String> v = "ADD".equals(act) ? val : merged(now, old, val);
		Map<String, Object> p = new HashMap<>();
		p.put("STAFF_SQ", staffSq);
		p.put("UPDT_EMPLY_ID", loginId);
		if ("CAREER".equals(item)) {
			String prjSq = "", deploySq = "";
			for (Map<String, Object> it : career.items(staffSq)) if (!k.isEmpty() && k.equals(careerKey(it))) {
				prjSq = s(it.get("PRJ_SQ"));
				deploySq = s(it.get("DEPLOY_SQ"));
				for (String c1 : StaffCareerService.COLS) if (v.containsKey(c1) && v.get(c1).equals(now.get(c1))) v.put(c1, s(it.get(c1))); // 안 바뀐 칸은 저장된 글자 그대로
			}
			if ("DEL".equals(act)) {
				career.delete(staffSq, Arrays.asList(prjSq), loginId);
				return;
			}
			p.putAll(v);
			p.put("PRJ_SQ", prjSq);
			p.put("DEPLOY_SQ", deploySq);
			p.put("ONGOING_YN", v.get("END_YM").isEmpty() ? "Y" : "N");
			career.save(p, loginId);
			return;
		}
		if (k.startsWith("B")) {
			String[] cols = BASE.get(item)[Integer.parseInt(k.substring(1))];
			for (int i = 0; i < cols.length; i++) {
				String to = "DEL".equals(act) ? "" : v.get("C" + (i + 1));
				if (!to.equals(now.get("C" + (i + 1)))) field(staffSq, cols[i], to, loginId);
			}
			return;
		}
		p.put("ITEM_CD", item);
		p.put("ITEM_SQ", k.isEmpty() ? "" : k.substring(1));
		if ("DEL".equals(act)) staffs.itemDelete(p);
		else {
			for (int i = 1; i <= 5; i++) p.put("C" + i, s(v.get("C" + i)));
			staffs.itemSave(p);
		}
	}

	private void field(Object staffSq, String field, String value, String loginId) {
		Map<String, Object> p = new HashMap<>();
		p.put("STAFF_SQ", staffSq);
		p.put("FIELD", field);
		p.put("VALUE", value);
		p.put("UPDT_EMPLY_ID", loginId);
		staffs.fieldSave(p);
	}

	/** 직원을 지울 때 함께 */
	public void deleteAll(Object staffSq) {
		jdbc.update("DELETE F FROM TB_EEP_HR_SELF_FILE_R F JOIN TB_EEP_HR_SELF_REQ_M R ON R.REQ_SQ = F.REQ_SQ WHERE R.STAFF_SQ = ?", staffSq);
		jdbc.update("DELETE FROM TB_EEP_HR_SELF_REQ_M WHERE STAFF_SQ = ?", staffSq);
	}

	// ── 직원: 링크 화면(로그인 없음). 토큰으로 요청 하나만 열리고, 본인 확인을 마친 세션에만 값을 준다 ──

	/** 열 수 있는 요청 줄. 끝났거나 기한이 지났으면 오류 */
	public Map<String, Object> link(String token) {
		List<Map<String, Object>> l = jdbc.queryForList("SELECT REQ_SQ, STAFF_SQ, STATUS_CD, ITEMS, DATE_FORMAT(DUE_DT, '%Y-%m-%d') AS DUE_DT, DATA_ENC, REV_NO, TOKEN_HASH, DUE_DT < DATE(" + KST + ") AS LATE"
				+ " FROM TB_EEP_HR_SELF_REQ_M WHERE TOKEN_HASH = ?", BoLabService.hash(s(token)));
		require(!l.isEmpty(), DEAD);
		require(!"DONE".equals(l.get(0).get("STATUS_CD")), "이미 처리가 끝난 요청입니다. 더 고칠 것이 있으면 인사 담당자에게 알려 주세요.");
		require("SUBMIT".equals(l.get(0).get("STATUS_CD")) || num(l.get(0).get("LATE")) == 0, DEAD);
		return l.get(0);
	}

	/** 본인 확인 방법: BIRTH 생년월일 6자리, PHONE 전화번호 뒤 4자리, 없으면 null */
	static String way(Map<String, Object> staff) {
		return digits(secret(staff.get("RRN_ENC"))).length() >= 6 ? "BIRTH" : digits(s(staff.get("PHONE"))).length() >= 9 ? "PHONE" : null;
	}

	public String way(Object staffSq) {
		return way(staffs.one(staffSq));
	}

	/** 맞으면 돌아오고, 틀리면 오류. 링크마다 5번 틀리면 10분 잠근다 */
	public synchronized void verify(Map<String, Object> r, String code) {
		Object sq = r.get("REQ_SQ");
		require(jdbc.queryForObject("SELECT COUNT(*) FROM TB_EEP_HR_SELF_REQ_M WHERE REQ_SQ = ? AND LOCK_DT > " + KST, Integer.class, sq) == 0, "5번 틀려 잠시 잠겼습니다. 10분 뒤에 다시 입력해 주세요.");
		if (matches(staffs.one(r.get("STAFF_SQ")), s(code).trim())) {
			jdbc.update("UPDATE TB_EEP_HR_SELF_REQ_M SET FAIL_CNT = 0, LOCK_DT = NULL WHERE REQ_SQ = ?", sq);
			return;
		}
		// LOCK_DT 를 먼저 정한다(MariaDB 는 앞 칸부터 차례로 바꾼다)
		jdbc.update("UPDATE TB_EEP_HR_SELF_REQ_M SET LOCK_DT = IF(FAIL_CNT + 1 >= " + TRIES + ", " + KST + " + INTERVAL " + LOCK_MIN + " MINUTE, NULL), FAIL_CNT = IF(FAIL_CNT + 1 >= " + TRIES + ", 0, FAIL_CNT + 1) WHERE REQ_SQ = ?", sq);
		throw new IllegalArgumentException("인사카드의 정보와 다릅니다. 다시 입력해 주세요. 5번 틀리면 10분 동안 입력할 수 없습니다.");
	}

	static boolean matches(Map<String, Object> staff, String code) {
		String way = way(staff), rrn = digits(secret(staff.get("RRN_ENC"))), tel = digits(s(staff.get("PHONE")));
		String want = "BIRTH".equals(way) ? rrn.substring(0, 6) : "PHONE".equals(way) ? tel.substring(tel.length() - 4) : null;
		return want != null && MessageDigest.isEqual(want.getBytes(StandardCharsets.UTF_8), code.getBytes(StandardCharsets.UTF_8));
	}

	/** 직원 화면 내용: 요청한 항목의 지금 값 위에 이미 제출한(또는 재요청된) 값을 얹는다 */
	public Map<String, Object> form(Map<String, Object> r) {
		Map<String, Object> staff = staffs.one(r.get("STAFF_SQ")), data = data(r);
		Card card = card(staff);
		List<String> items = codes(s(r.get("ITEMS")));
		List<Map<String, Object>> chg = list(data.get("CHG")), docs = new ArrayList<>();
		Map<String, Object> out = blank(items, card);
		overlay(out, chg);
		String acc = card.f.get("ACCOUNT"), rrn = "";
		for (Map<String, Object> c : chg) {
			acc = s(strs(c.get("V")).getOrDefault("ACCOUNT", "")).isEmpty() ? acc : strs(c.get("V")).get("ACCOUNT");
			if ("RRN".equals(c.get("ITEM"))) rrn = strs(c.get("V")).get("RRN");
		}
		out.put("ACCOUNT_NOW", acc.isEmpty() ? "" : RrnCipher.maskTailStored(acc));
		out.put("RRN_NOW", rrn.isEmpty() ? "" : RrnCipher.mask(rrn));
		if (items.contains("DOCS")) {
			Map<String, Object> have = new HashMap<>();
			for (Map<String, Object> f : jdbc.queryForList("SELECT DOC_CD, FILE_NM FROM TB_EEP_HR_SELF_FILE_R WHERE REQ_SQ = ?", r.get("REQ_SQ"))) have.put(s(f.get("DOC_CD")), f.get("FILE_NM"));
			for (String d : card.docs) {
				Map<String, Object> x = new HashMap<>();
				x.put("CD", d);
				x.put("NM", StaffDriveService.DOC_NAMES.get(d));
				x.put("FILE_NM", have.get(d));
				docs.add(x);
			}
		}
		out.put("DOCS", docs);
		if (items.contains("CAREER")) {
			Map<String, List<String>> chips = career.chips(r.get("STAFF_SQ"));
			chips.keySet().retainAll(StaffCareerService.MULTI); // 고객사·회사 이름은 다른 직원 것이라 보내지 않는다
			out.put("CHIPS", chips);
		}
		out.put("ITEMS", items);
		out.put("NOTES", list(data.get("NOTES")));
		out.put("NAME", staff.get("STAFF_NM"));
		out.put("DUE_DT", r.get("DUE_DT"));
		out.put("STATUS_CD", r.get("STATUS_CD"));
		out.put("EDU_KINDS", BoStaffService.EDU_KINDS);
		out.put("EDU_STATES", BoStaffService.EDU_STATES);
		return out;
	}

	public String upload(Map<String, Object> r, String doc, Upload u) {
		require(codes(s(r.get("ITEMS"))).contains("DOCS") && card(staffs.one(r.get("STAFF_SQ"))).docs.contains(doc), "요청받은 서류가 아닙니다.");
		require(u.data.length <= MAX_FILE, "7MB 이하 파일만 올릴 수 있습니다. 사진으로 찍어 올리거나 나눠 주세요.");
		String name = u.name.length() > 200 ? u.name.substring(u.name.length() - 200) : u.name;
		// 바꿔 올리면 번호가 새로 생겨, 담당자가 이미 본 파일과 섞이지 않는다
		jdbc.update("REPLACE INTO TB_EEP_HR_SELF_FILE_R (REQ_SQ, DOC_CD, FILE_NM, DATA_ENC) VALUES (?, ?, ?, ?)", r.get("REQ_SQ"), doc, name, RrnCipher.encrypt(Base64.getEncoder().encodeToString(u.data)));
		return name;
	}

	public void deleteFile(Map<String, Object> r, String doc) {
		jdbc.update("DELETE FROM TB_EEP_HR_SELF_FILE_R WHERE REQ_SQ = ? AND DOC_CD = ?", r.get("REQ_SQ"), doc);
	}

	/** 제출. 바뀐 것이 없으면 검토 없이 끝낸다. @return 바뀐 개수 */
	public synchronized int submit(String token, String formJson) {
		Map<String, Object> r = link(token), data = data(r); // 잠금 안에서 다시 읽는다(그사이 담당자가 끝냈을 수 있다)
		require(formJson.length() <= 500000, "내용이 너무 깁니다.");
		Object sq = r.get("REQ_SQ");
		List<String> items = codes(s(r.get("ITEMS")));
		Card card = card(staffs.one(r.get("STAFF_SQ")));
		List<Map<String, Object>> chg = diff(items, card, StaffCareerService.parseMap(formJson), list(data.get("CHG")));
		if (items.contains("DOCS")) for (Map<String, Object> f : jdbc.queryForList("SELECT FILE_SQ, DOC_CD, FILE_NM FROM TB_EEP_HR_SELF_FILE_R WHERE REQ_SQ = ? ORDER BY FILE_SQ", sq)) {
			Map<String, String> v = new HashMap<>();
			v.put("FILE_SQ", s(f.get("FILE_SQ")));
			v.put("FILE_NM", s(f.get("FILE_NM")));
			chg.add(change("DOCS", "DOC", s(f.get("DOC_CD")), "서류 · " + StaffDriveService.DOC_NAMES.get(s(f.get("DOC_CD"))), v, new HashMap<>()));
		}
		for (int i = 0; i < chg.size(); i++) chg.get(i).put("ID", i + 1);
		if (chg.isEmpty()) {
			jdbc.update("UPDATE TB_EEP_HR_SELF_REQ_M SET SUBMIT_DT = " + KST + " WHERE REQ_SQ = ?", sq);
			log(sq, null, "바뀐 내용 없음으로 제출");
			finish(sq);
			return 0;
		}
		data.put("CHG", chg);
		save(sq, data);
		jdbc.update("UPDATE TB_EEP_HR_SELF_REQ_M SET STATUS_CD = 'SUBMIT', SUBMIT_DT = " + KST + ", REV_NO = REV_NO + 1 WHERE REQ_SQ = ?", sq);
		log(sq, null, "제출: " + chg.size() + "개 바뀜");
		return chg.size();
	}

	// ── 비교(순수 함수, StaffSelfCheck) ──

	private Card card(Map<String, Object> staff) {
		Object sq = staff.get("STAFF_SQ");
		Map<String, Object> p = new HashMap<>();
		p.put("STAFF_SQ", sq);
		Set<String> linked = new HashSet<>();
		for (Map<String, Object> d : drive.docs(sq)) linked.add(s(d.get("DOC_CD")));
		return card(staff, staffs.itemList(p), career.items(sq), linked);
	}

	static Card card(Map<String, Object> staff, List<Map<String, Object>> rows, List<Map<String, Object>> careers, Set<String> linked) {
		Card c = new Card();
		for (String[][] l : FIELDS.values()) for (String[] f : l) c.f.put(f[0], norm(staff.get(f[0])));
		c.f.put("ACCOUNT", secret(staff.get("ACCOUNT_ENC")));
		c.f.put("RRN", secret(staff.get("RRN_ENC")));
		for (Map.Entry<String, String[][]> b : BASE.entrySet()) {
			Map<String, Map<String, String>> l = new LinkedHashMap<>();
			c.l.put(b.getKey(), l);
			for (int i = 0; i < b.getValue().length; i++) {
				Map<String, String> v = new LinkedHashMap<>();
				boolean any = false;
				for (int j = 0; j < b.getValue()[i].length; j++) {
					v.put("C" + (j + 1), norm(staff.get(b.getValue()[i][j])));
					any |= !v.get("C" + (j + 1)).isEmpty();
				}
				if (any) l.put("B" + i, v);
			}
		}
		for (Map<String, Object> r : rows) {
			if (!BASE.containsKey(s(r.get("ITEM_CD")))) continue;
			c.l.get(s(r.get("ITEM_CD"))).put("I" + r.get("ITEM_SQ"), pick(cols(s(r.get("ITEM_CD"))), r));
		}
		Map<String, Map<String, String>> l = new LinkedHashMap<>();
		for (Map<String, Object> it : careers) l.put(careerKey(it), pick(cols("CAREER"), it));
		c.l.put("CAREER", l);
		for (String d : StaffDriveService.DOC_NAMES.keySet()) if (!linked.contains(d) && !"-".equals(s(staff.get(d)))) c.docs.add(d); // '-' 는 해당없음
		return c;
	}

	static String careerKey(Map<String, Object> it) {
		return "DEPLOY".equals(it.get("SRC")) ? "D" + it.get("DEPLOY_SQ") : "P" + it.get("PRJ_SQ");
	}

	static String[] cols(String item) {
		if ("CAREER".equals(item)) return StaffCareerService.COLS;
		String[] c = new String[BASE.get(item)[0].length];
		for (int i = 0; i < c.length; i++) c[i] = "C" + (i + 1);
		return c;
	}

	private static Map<String, String> pick(String[] cols, Map<?, ?> row) {
		Map<String, String> v = new LinkedHashMap<>();
		for (String c : cols) v.put(c, StaffCareerService.MULTI.contains(c) ? norm(String.join(", ", StaffCareerService.tokens(s(row.get(c))))) : norm(row.get(c)));
		return v;
	}

	/** 직원 화면의 처음 값 {F: 칸, L: 여러 건}. 계좌·주민번호 원문은 넣지 않는다 */
	static Map<String, Object> blank(List<String> items, Card card) {
		Map<String, Object> f = new HashMap<>(), l = new HashMap<>(), out = new HashMap<>();
		for (String it : items) {
			for (String[] x : FIELDS.get(it)) f.put(x[0], "ACCOUNT".equals(x[0]) || "RRN".equals(x[0]) ? "" : card.f.get(x[0]));
			if (!card.l.containsKey(it)) continue;
			List<Map<String, Object>> rows = new ArrayList<>();
			for (Map.Entry<String, Map<String, String>> e : card.l.get(it).entrySet()) {
				Map<String, Object> r = new LinkedHashMap<String, Object>(e.getValue());
				r.put("K", e.getKey());
				rows.add(r);
			}
			l.put(it, rows);
		}
		out.put("F", f);
		out.put("L", l);
		return out;
	}

	@SuppressWarnings("unchecked")
	static void overlay(Map<String, Object> form, List<Map<String, Object>> chg) {
		Map<String, Object> f = (Map<String, Object>) form.get("F"), l = (Map<String, Object>) form.get("L");
		for (Map<String, Object> c : chg) {
			Map<String, String> v = strs(c.get("V"));
			if ("SET".equals(c.get("ACT"))) {
				for (Map.Entry<String, String> e : v.entrySet()) if (f.containsKey(e.getKey()) && !"ACCOUNT".equals(e.getKey()) && !"RRN".equals(e.getKey())) f.put(e.getKey(), e.getValue());
				continue;
			}
			List<Map<String, Object>> rows = (List<Map<String, Object>>) l.get(c.get("ITEM"));
			if (rows == null) continue;
			if ("ADD".equals(c.get("ACT"))) {
				rows.add(0, new LinkedHashMap<String, Object>(v));
				continue;
			}
			for (int i = rows.size() - 1; i >= 0; i--) {
				if (!s(c.get("K")).equals(rows.get(i).get("K"))) continue;
				if ("DEL".equals(c.get("ACT"))) rows.remove(i);
				else rows.get(i).putAll(merged(strs(rows.get(i)), strs(c.get("B")), v));
			}
		}
	}

	/** 직원이 낸 값과 지금 인사카드의 차이. 요청하지 않은 항목은 보내도 무시한다. prev: 이미 제출한 것(다시 적지 않은 계좌·주민번호를 이어 쓴다) */
	static List<Map<String, Object>> diff(List<String> items, Card card, Map<String, Object> form, List<Map<String, Object>> prev) {
		List<Map<String, Object>> out = new ArrayList<>();
		Map<?, ?> f = form.get("F") instanceof Map ? (Map<?, ?>) form.get("F") : new HashMap<>(), l = form.get("L") instanceof Map ? (Map<?, ?>) form.get("L") : new HashMap<>();
		for (String item : items) {
			String nm = ITEMS.get(item);
			if ("BANK".equals(item)) {
				String acc = secretIn(f, prev, "ACCOUNT"), bank = f.containsKey("BANK_NM") ? norm(f.get("BANK_NM")) : card.f.get("BANK_NM");
				require(acc.isEmpty() || acc.matches("[0-9-]{6,30}"), "계좌번호는 숫자와 - 로 6~30자를 입력해 주세요.");
				boolean accNew = !acc.isEmpty() && !digits(acc).equals(digits(card.f.get("ACCOUNT")));
				if (!accNew && bank.equals(card.f.get("BANK_NM"))) continue;
				require(!bank.isEmpty(), "급여 계좌의 은행을 입력해 주세요.");
				length("BANK_NM", "은행", bank);
				Map<String, String> v = new LinkedHashMap<>(), b = new LinkedHashMap<>();
				v.put("BANK_NM", bank);
				b.put("BANK_NM", card.f.get("BANK_NM"));
				if (accNew) {
					v.put("ACCOUNT", acc);
					b.put("ACCOUNT", card.f.get("ACCOUNT"));
				}
				out.add(change(item, "SET", "", nm, v, b));
				continue;
			}
			if ("RRN".equals(item)) {
				String rrn = secretIn(f, prev, "RRN");
				if (rrn.isEmpty() || !card.f.get("RRN").isEmpty()) continue;
				require(digits(rrn).length() == 13 && rrn.matches("[0-9 -]+"), "주민등록번호 13자리를 입력해 주세요.");
				rrn = digits(rrn);
				out.add(change(item, "SET", "", nm, one("RRN", rrn.substring(0, 6) + "-" + rrn.substring(6)), one("RRN", "")));
				continue;
			}
			for (String[] x : FIELDS.get(item)) {
				String v = norm(f.get(x[0])), b = card.f.get(x[0]);
				if (!f.containsKey(x[0]) || v.equals(b)) continue;
				length(x[0], x[1], v);
				if ("PHONE".equals(x[0])) require(digits(v).matches("\\d{9,11}"), "전화번호를 확인해 주세요.");
				if ("EMAIL".equals(x[0])) require(v.matches("[^@\\s<>\",]+@[^@\\s<>\",]+\\.[^@\\s<>\",]+"), "개인 메일 주소를 확인해 주세요.");
				out.add(change(item, "SET", "", x[1], one(x[0], v), one(x[0], b)));
			}
			if (card.l.containsKey(item) && l.get(item) instanceof List) rows(item, card.l.get(item), (List<?>) l.get(item), out);
		}
		return out;
	}

	private static void rows(String item, Map<String, Map<String, String>> now, List<?> sent, List<Map<String, Object>> out) {
		String nm = ITEMS.get(item);
		require(sent.size() <= MAX_ROWS + now.size(), nm + "은(는) 한 번에 " + MAX_ROWS + "건까지 넣을 수 있습니다.");
		boolean career = "CAREER".equals(item);
		Set<String> seen = new HashSet<>();
		for (Object o : sent) {
			require(o instanceof Map, "내용을 읽지 못했습니다. 새로고침해 주세요.");
			Map<?, ?> r = (Map<?, ?>) o;
			String k = s(r.get("K"));
			Map<String, String> old = now.get(k), v = pick(cols(item), r);
			require(k.isEmpty() || old != null && seen.add(k), "그사이 회사 기록이 바뀌었습니다. 새로고침해 주세요.");
			if (career && k.startsWith("D")) for (String c : new String[] { "PRJ_NM", "CLIENT_NM", "START_YM", "END_YM" }) v.put(c, old.get(c)); // 회사 투입 기록은 투입현황을 따른다
			if (v.equals(old)) continue;
			for (String c : v.keySet()) if (old == null || !v.get(c).equals(old.get(c))) length(item + "." + c, nm, v.get(c));
			Map<String, Object> chk = new HashMap<String, Object>(v);
			if (career) {
				chk.put("ONGOING_YN", v.get("END_YM").isEmpty() ? "Y" : "N");
				StaffCareerService.clean(chk);
			} else if (!k.startsWith("B")) {
				chk.put("ITEM_CD", item);
				BoStaffService.checkItem(chk);
			} else require(!v.get("C1").isEmpty() || !v.get("C2").isEmpty(), nm + "의 내용을 입력하거나 삭제를 눌러 주세요."); // 기존 칸은 구분이 비어 있기도 하다
			out.add(change(item, k.isEmpty() ? "ADD" : "EDIT", k, nm, v, old == null ? new HashMap<>() : old));
		}
		for (Map.Entry<String, Map<String, String>> e : now.entrySet())
			if (!seen.contains(e.getKey()) && !e.getKey().startsWith("D")) out.add(change(item, "DEL", e.getKey(), nm, new HashMap<>(), e.getValue()));
	}

	private static Map<String, Object> change(String item, String act, String k, String label, Map<String, String> v, Map<String, String> b) {
		Map<String, Object> c = new LinkedHashMap<>();
		c.put("ITEM", item);
		c.put("ACT", act);
		c.put("K", k);
		c.put("LABEL", label + ("ADD".equals(act) ? " 추가" : "EDIT".equals(act) ? " 수정" : "DEL".equals(act) ? " 삭제" : ""));
		c.put("V", v);
		c.put("B", b);
		return c;
	}

	/** 바뀐 항목의 지금 인사카드 값(제출 때 B 와 같은 칸). 줄이 없어졌으면 null */
	static Map<String, String> now(Map<String, Object> c, Card card) {
		if (!"SET".equals(c.get("ACT"))) {
			Map<String, Map<String, String>> l = card.l.get(s(c.get("ITEM")));
			return l == null ? null : l.get(s(c.get("K")));
		}
		Map<String, String> v = new LinkedHashMap<>();
		for (String k : strs(c.get("B")).keySet()) v.put(k, card.f.get(k));
		return v;
	}

	/** 직원이 바꾼 칸만 지금 값 위에 얹는다(그사이 담당자가 고친 다른 칸은 그대로) */
	static Map<String, String> merged(Map<String, String> now, Map<String, String> old, Map<String, String> val) {
		Map<String, String> m = new LinkedHashMap<>(now);
		for (Map.Entry<String, String> e : val.entrySet()) if (!e.getValue().equals(old.get(e.getKey()))) m.put(e.getKey(), e.getValue());
		return m;
	}

	/** 비교 화면 글. 수행이력 수정은 바뀐 칸만 */
	static String show(Map<String, Object> c, Map<String, String> v) {
		List<String> out = new ArrayList<>();
		if ("CAREER".equals(c.get("ITEM"))) {
			Map<String, String> a = strs(c.get("V")), b = strs(c.get("B"));
			boolean edit = "EDIT".equals(c.get("ACT"));
			if (edit) out.add(b.get("PRJ_NM"));
			for (String k : StaffCareerService.COLS) {
				String t = s(v.get(k));
				if (edit ? !s(a.get(k)).equals(s(b.get(k))) : !t.isEmpty() || "END_YM".equals(k)) out.add(StaffCareerService.LABEL.get(k) + ": " + (t.isEmpty() ? "END_YM".equals(k) ? "진행중" : "(없음)" : t));
			}
			return String.join("\n", out);
		}
		for (Map.Entry<String, String> e : v.entrySet()) {
			String t = e.getValue();
			if (!s(t).isEmpty()) out.add("ACCOUNT".equals(e.getKey()) ? RrnCipher.maskTailStored(t) : "RRN".equals(e.getKey()) ? RrnCipher.mask(t) : t);
		}
		return out.isEmpty() ? "(없음)" : String.join(" · ", out);
	}

	/** 새로 적은 계좌·주민번호. 비웠으면 이미 제출해 둔 값 */
	private static String secretIn(Map<?, ?> f, List<Map<String, Object>> prev, String key) {
		String v = norm(f.get(key));
		if (v.isEmpty()) for (Map<String, Object> c : prev) if (strs(c.get("V")).containsKey(key)) return strs(c.get("V")).get(key);
		return v;
	}

	private static void length(String key, String nm, String v) {
		int max = MAX.getOrDefault(key, 200);
		require(v.length() <= max, nm + "에 너무 긴 값이 있습니다(한 칸 " + max + "자까지).");
	}

	// ── 저장·공통 ──

	private Map<String, Object> row(long reqSq) {
		List<Map<String, Object>> l = jdbc.queryForList("SELECT REQ_SQ, STAFF_SQ, STATUS_CD, ITEMS, ACC_SQ, SEND_EMPLY_ID, DATE_FORMAT(SUBMIT_DT, '%Y-%m-%d %H:%i') AS SUBMIT_DT, REV_NO, DATA_ENC, LOG_TXT FROM TB_EEP_HR_SELF_REQ_M WHERE REQ_SQ = ?", reqSq);
		require(!l.isEmpty(), "요청을 찾지 못했습니다. 새로 고쳐 주세요.");
		return l.get(0);
	}

	private static Map<String, Object> data(Map<String, Object> r) {
		String enc = s(r.get("DATA_ENC"));
		return enc.isEmpty() ? new HashMap<>() : StaffCareerService.parseMap(RrnCipher.decrypt(enc));
	}

	private void save(Object reqSq, Map<String, Object> data) {
		jdbc.update("UPDATE TB_EEP_HR_SELF_REQ_M SET DATA_ENC = ? WHERE REQ_SQ = ?", RrnCipher.encrypt(json(data)), reqSq);
	}

	/** 끝: 제출본과 파일을 지운다 */
	private void finish(Object reqSq) {
		jdbc.update("DELETE FROM TB_EEP_HR_SELF_FILE_R WHERE REQ_SQ = ?", reqSq);
		jdbc.update("UPDATE TB_EEP_HR_SELF_REQ_M SET STATUS_CD = 'DONE', DATA_ENC = NULL WHERE REQ_SQ = ?", reqSq);
	}

	/** by 가 null 이면 직원 본인 */
	private void log(Object reqSq, String by, String text) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("DT", LocalDateTime.now(ZoneId.of("Asia/Seoul")).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
		List<String> nm = by == null ? new ArrayList<>() : jdbc.queryForList("SELECT EMPLY_NM FROM TB_EEP_EMPLY_M WHERE EMPLY_ID = ? LIMIT 1", String.class, by);
		m.put("BY", by == null ? "직원 본인" : nm.isEmpty() || nm.get(0) == null ? by : nm.get(0));
		m.put("TXT", text);
		String j = json(m);
		jdbc.update("UPDATE TB_EEP_HR_SELF_REQ_M SET LOG_TXT = IF(LOG_TXT IS NULL, CONCAT('[', ?, ']'), CONCAT(LEFT(LOG_TXT, CHAR_LENGTH(LOG_TXT) - 1), ',', ?, ']')) WHERE REQ_SQ = ?", j, j, reqSq);
	}

	static String mailOf(Map<String, Object> staff) {
		String m = s(staff.get("EMAIL")).trim();
		return m.contains("@") ? m : s(staff.get("COMPANY_EMAIL")).trim();
	}

	static LocalDate dueDate(String due) {
		LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
		if (s(due).isEmpty()) return today.plusDays(DAYS);
		require(due.matches("\\d{4}-\\d{2}-\\d{2}"), "제출 기한을 골라 주세요.");
		LocalDate d = LocalDate.parse(due);
		require(!d.isBefore(today) && !d.isAfter(today.plusDays(MAX_DAYS)), "제출 기한은 오늘부터 " + MAX_DAYS + "일 안으로 골라 주세요.");
		return d;
	}

	/** 아는 항목만, 정해진 순서로 */
	static List<String> codes(String csv) {
		List<String> in = Arrays.asList(s(csv).split("\\s*,\\s*")), out = new ArrayList<>();
		for (String c : ITEMS.keySet()) if (in.contains(c)) out.add(c);
		return out;
	}

	private static String names(List<String> codes) {
		List<String> out = new ArrayList<>();
		for (String c : codes) out.add(ITEMS.get(c));
		return String.join(", ", out);
	}

	public static String mime(String name) {
		String n = name.toLowerCase();
		return n.endsWith(".pdf") ? "application/pdf" : n.endsWith(".png") ? "image/png" : "image/jpeg";
	}

	private static String json(Object o) {
		try {
			return JSON.writeValueAsString(o);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> list(Object o) {
		return o instanceof List ? (List<Map<String, Object>>) o : new ArrayList<>();
	}

	private static Map<String, String> strs(Object o) {
		Map<String, String> m = new LinkedHashMap<>();
		if (o instanceof Map) for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) m.put(s(e.getKey()), s(e.getValue()));
		return m;
	}

	private static Map<String, String> one(String k, String v) {
		Map<String, String> m = new LinkedHashMap<>();
		m.put(k, v);
		return m;
	}

	/** 암호문이면 풀고, 아니면 그대로 */
	private static String secret(Object stored) {
		String v = s(stored);
		return RrnCipher.isEncrypted(v) ? RrnCipher.decrypt(v) : v;
	}

	/** 입력칸이 줄바꿈을 지워도 「바뀜」 으로 보이지 않게 빈칸을 하나로 맞춘다 */
	private static String norm(Object o) {
		return s(o).replaceAll("\\s+", " ").trim();
	}

	private static String digits(String v) {
		return s(v).replaceAll("[^0-9]", "");
	}

	private static int num(Object o) {
		return o instanceof Boolean ? (Boolean) o ? 1 : 0 : o == null ? 0 : Integer.parseInt(o.toString());
	}

	private static String s(Object o) {
		return o == null ? "" : o.toString();
	}

	private static void require(boolean ok, String message) {
		if (!ok) throw new IllegalArgumentException(message);
	}
}
