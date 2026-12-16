package com.eep.bo.deploy.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.servlet.ServletContext;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import com.eep.bo.system.service.MailConfService;
import com.eep.mapper.BoPayslipMapper;

import common.util.RrnCipher;

/**
 * 급여명세서: 마감된 달의 급여대장 값으로 PDF 를 만들어(여는 암호 = 생년월일 8자리) 직원의 개인 메일로 보낸다.
 * 메일 문구는 이 화면에서, 보내는 계정·세무서 받는 주소는 시스템관리 › 메일 설정(MailConfService)에서 정한다.
 */
@Service
public class PayslipService {

	private static final String[][] PAY_LABELS = { { "BASE_AMT", "기본급" }, { "MEAL_AMT", "식대" }, { "RESEARCH_AMT", "연구비" }, { "DRIVE_AMT", "운전보조금" }, { "CHILD_AMT", "자녀보육수당" },
			{ "BONUS_AMT", "상여" }, { "FUEL_AMT", "유류비" } };
	private static final String[][] DED_LABELS = { { "NP_AMT", "국민연금" }, { "HI_AMT", "건강보험" }, { "LTC_AMT", "장기요양보험" }, { "EI_AMT", "고용보험" }, { "ACC_AMT", "산재보험" },
			{ "IT_AMT", "소득세" }, { "LIT_AMT", "지방소득세" }, { "NP_SETTLE", "국민연금 정산" }, { "HI_SETTLE", "건강보험 정산" }, { "EI_SETTLE", "고용보험 정산" }, { "LTC_SETTLE", "장기요양 정산" },
			{ "IT_SETTLE", "소득세 정산" }, { "LIT_SETTLE", "지방소득세 정산" }, { "MUTUAL_AMT", "상조회비" }, { "ETC_DED", "기타공제" } };
	/** 제목·본문에 넣을 수 있는 값. 금액은 일부러 없다: 본문에 금액이 보이면 PDF 에 암호를 건 의미가 없다 */
	static final List<String> VARS = Arrays.asList("성명", "귀속월", "지급일자", "부서", "직급", "회사명", "담당자 연락처");
	static final String COMPANY = "주식회사 이에스티소프트";
	static final String DEFAULT_SUBJECT = "[이에스티소프트] {귀속월} 급여명세서 - {성명}";
	static final String DEFAULT_BODY = "<p>{성명} 님, 안녕하세요.</p>"
			+ "<p>{귀속월} 급여명세서를 첨부해 드립니다.<br>지급일자는 <b>{지급일자}</b> 입니다.</p>"
			+ "<p style=\"background:#fff5dc;padding:6px 8px;border-radius:4px\">첨부 PDF 는 <b>생년월일 8자리</b>(예: 19900101)로 열 수 있습니다.</p>"
			+ "<p>문의: 경영지원팀 {담당자 연락처}</p>"
			+ "<hr><p style=\"color:#5f6b75;font-size:11px\">본 메일은 발신 전용입니다. 개인정보가 담긴 메일이니 다른 사람에게 전달하지 마세요.</p>";
	private static final Pattern VAR = Pattern.compile("\\{([^{}<>]{1,20})\\}");
	private static final Pattern EMAIL = Pattern.compile("[^@\\s<>\"]+@[^@\\s<>\"]+\\.[^@\\s<>\"]+");

	@Autowired
	private BoPayslipMapper mapper;

	@Autowired
	private BoPayrollService payroll;

	@Autowired
	private MailConfService mailConf;

	@Autowired
	private ServletContext servletContext;

	@Autowired
	private com.eep.mapper.BoEquipmentMapper equipmentMapper;

	@Autowired
	private com.eep.bo.staff.service.StaffVacationService vacation;

	@Autowired
	private SecretFilter secret;

	private org.springframework.jdbc.core.JdbcTemplate jdbc;

	@Autowired
	public void setDataSource(@org.springframework.beans.factory.annotation.Qualifier("dataSource") javax.sql.DataSource dataSource) {
		jdbc = new org.springframework.jdbc.core.JdbcTemplate(dataSource);
	}

	@javax.annotation.PostConstruct
	public void ensureSchema() {
		try {
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_PAYSLIP_CLOSE_M (PAY_YM CHAR(7) NOT NULL PRIMARY KEY, EMPLY_ID VARCHAR(50) NULL, REG_DT DATETIME NULL, MEMO VARCHAR(200) NULL)"
					+ " COMMENT='급여명세서 발송 마감(달마다, 안 보내는 사람·수기 발송도 보낸 것으로 친다)'");
		} catch (RuntimeException e) {
			System.out.println("PAYSLIP_CLOSE_SCHEMA_ERROR " + e.getClass().getSimpleName());
		}
		try {
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_PAYSLIP_RSV_R (RSV_SQ BIGINT AUTO_INCREMENT PRIMARY KEY, PAY_YM CHAR(7) NOT NULL, STAFF_SQ INT NOT NULL, SEND_AT DATETIME NOT NULL,"
					+ " BASE_URL VARCHAR(200) NULL, STATUS_CD VARCHAR(10) NOT NULL DEFAULT 'WAIT', EMPLY_ID VARCHAR(50) NULL, REG_DT DATETIME NULL, DONE_DT DATETIME NULL, KEY IX_PAYSLIP_RSV (STATUS_CD, SEND_AT))"
					+ " COMMENT='급여명세서 예약발송(SEND_AT 서울 시각, WAIT·SENDING·DONE·FAIL·CANCEL). 1분 배치가 보낸다'");
		} catch (RuntimeException e) {
			System.out.println("PAYSLIP_RSV_SCHEMA_ERROR " + e.getClass().getSimpleName());
		}
	}

	// ── 예약발송(12/14): 체크한 사람을 정한 시각에. 1분 배치(rsvTick)가 지금 보내기(send)와 같은 길로 보낸다 ──

	static final java.time.ZoneId SEOUL = java.time.ZoneId.of("Asia/Seoul");

	/** 예약: 같은 사람의 그 달 대기 예약은 새 시각으로 바꾼다. 시각은 서울 기준 'yyyy-MM-ddTHH:mm' */
	public int reserve(String ym, List<Integer> staffSqs, String sendAt, String baseUrl, String loginId) {
		require(payroll.closed(ym), "마감된 달만 예약할 수 있습니다. 급여관리에서 먼저 마감해 주세요.");
		require(!slipClosed(ym), "발송 마감한 달입니다.");
		require("Y".equals(conf(MailConfService.PAYSLIP).get("VERIFIED_YN")), NOT_VERIFIED);
		require(!staffSqs.isEmpty(), "예약할 사람을 골라 주세요.");
		java.time.LocalDateTime at;
		try {
			at = java.time.LocalDateTime.parse(str(sendAt)).withSecond(0);
		} catch (RuntimeException e) {
			throw new IllegalArgumentException("보낼 날짜·시각을 골라 주세요.");
		}
		java.time.LocalDateTime now = java.time.LocalDateTime.now(SEOUL);
		require(at.isAfter(now.plusMinutes(1)), "지금보다 뒤의 시각을 골라 주세요.");
		require(at.isBefore(now.plusDays(60)), "60일 안의 시각만 예약할 수 있습니다.");
		for (Integer sq : staffSqs) {
			jdbc.update("UPDATE TB_EEP_PAYSLIP_RSV_R SET STATUS_CD = 'CANCEL', DONE_DT = NOW() WHERE PAY_YM = ? AND STAFF_SQ = ? AND STATUS_CD = 'WAIT'", ym, sq);
			jdbc.update("INSERT INTO TB_EEP_PAYSLIP_RSV_R (PAY_YM, STAFF_SQ, SEND_AT, BASE_URL, STATUS_CD, EMPLY_ID, REG_DT) VALUES (?, ?, ?, ?, 'WAIT', ?, NOW())",
					ym, sq, java.sql.Timestamp.valueOf(at), baseUrl, loginId);
		}
		return staffSqs.size();
	}

	/** 그 달 대기 예약 취소(가려진 시크릿 직원 예약은 건드리지 않음). 몇 건 취소했는지 */
	public int cancelReserve(String ym, java.util.function.Predicate<Object> hide) {
		int n = 0;
		for (Map<String, Object> r : jdbc.queryForList("SELECT RSV_SQ, STAFF_SQ FROM TB_EEP_PAYSLIP_RSV_R WHERE PAY_YM = ? AND STATUS_CD = 'WAIT'", ym)) {
			if (!hide.test(r.get("STAFF_SQ"))) n += jdbc.update("UPDATE TB_EEP_PAYSLIP_RSV_R SET STATUS_CD = 'CANCEL', DONE_DT = NOW() WHERE RSV_SQ = ? AND STATUS_CD = 'WAIT'", r.get("RSV_SQ"));
		}
		return n;
	}

	/** 그 달 대기 예약: STAFF_SQ → 'yyyy-MM-dd HH:mm' */
	Map<String, String> reserved(String ym) {
		Map<String, String> out = new HashMap<>();
		jdbc.queryForList("SELECT STAFF_SQ, DATE_FORMAT(SEND_AT, '%Y-%m-%d %H:%i') AT FROM TB_EEP_PAYSLIP_RSV_R WHERE PAY_YM = ? AND STATUS_CD = 'WAIT'", ym)
				.forEach(r -> out.put(str(r.get("STAFF_SQ")), str(r.get("AT"))));
		return out;
	}

	/** 1분 배치: 때가 된 예약을 한 건씩 잡아(WAIT→SENDING, 두 곳에서 돌아도 한 번만) 보낸다. 발송 마감한 달이면 취소 */
	@org.springframework.scheduling.annotation.Scheduled(cron = "20 * * * * *")
	public void rsvTick() {
		List<Map<String, Object>> due;
		try {
			due = jdbc.queryForList("SELECT RSV_SQ, PAY_YM, STAFF_SQ, BASE_URL, EMPLY_ID FROM TB_EEP_PAYSLIP_RSV_R WHERE STATUS_CD = 'WAIT' AND SEND_AT <= ? ORDER BY SEND_AT, RSV_SQ",
					java.sql.Timestamp.valueOf(java.time.LocalDateTime.now(SEOUL)));
		} catch (RuntimeException e) {
			System.out.println("PAYSLIP_RSV_ERROR " + e.getClass().getSimpleName());
			return;
		}
		for (Map<String, Object> r : due) {
			Object sq = r.get("RSV_SQ");
			if (jdbc.update("UPDATE TB_EEP_PAYSLIP_RSV_R SET STATUS_CD = 'SENDING' WHERE RSV_SQ = ? AND STATUS_CD = 'WAIT'", sq) == 0) continue;
			String st;
			try {
				String ym = str(r.get("PAY_YM"));
				st = slipClosed(ym) ? "CANCEL" : "OK".equals(send(ym, r.get("STAFF_SQ"), str(r.get("BASE_URL")), str(r.get("EMPLY_ID"))).get("RESULT")) ? "DONE" : "FAIL";
			} catch (RuntimeException e) {
				st = "FAIL"; // 마감 해제·계정 문제 등. 실패 이력은 send 가 남기지 못한 경우라 상태로만
				System.out.println("PAYSLIP_RSV_SEND_ERROR " + e.getClass().getSimpleName());
			}
			jdbc.update("UPDATE TB_EEP_PAYSLIP_RSV_R SET STATUS_CD = ?, DONE_DT = NOW() WHERE RSV_SQ = ?", st, sq);
		}
	}

	// ── 발송 마감(12/8): 그 달 명세서를 다 보냈다고 사람이 닫는다. 메일은 안 나간다 ──

	public boolean slipClosed(String ym) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM TB_EEP_PAYSLIP_CLOSE_M WHERE PAY_YM = ?", Integer.class, ym) > 0;
	}

	public void closeSlip(String ym, boolean close, String loginId) {
		require(ym != null && ym.matches("\\d{4}-\\d{2}"), "달이 올바르지 않습니다.");
		if (close) {
			require(payroll.closed(ym), "급여관리에서 마감한 달만 발송 마감할 수 있습니다.");
			jdbc.update("INSERT IGNORE INTO TB_EEP_PAYSLIP_CLOSE_M (PAY_YM, EMPLY_ID, REG_DT) VALUES (?, ?, NOW())", ym, loginId);
		} else {
			jdbc.update("DELETE FROM TB_EEP_PAYSLIP_CLOSE_M WHERE PAY_YM = ?", ym);
		}
	}

	/** 급여명세서 탭이 처음 열 달: 급여 마감됐는데 발송 마감 안 된 가장 이른 달, 없으면 마지막 발송 마감 다음 달 */
	public String firstOpenYm() {
		List<String> open = jdbc.queryForList("SELECT C.PAY_YM FROM TB_EEP_PAYROLL_CLOSE_M C WHERE C.CLOSED_YN = 'Y'"
				+ " AND NOT EXISTS (SELECT 1 FROM TB_EEP_PAYSLIP_CLOSE_M S WHERE S.PAY_YM = C.PAY_YM) ORDER BY C.PAY_YM LIMIT 1", String.class);
		if (!open.isEmpty()) {
			return open.get(0);
		}
		String last = jdbc.queryForObject("SELECT MAX(PAY_YM) FROM TB_EEP_PAYSLIP_CLOSE_M", String.class);
		return last == null ? null : java.time.YearMonth.parse(last).plusMonths(1).toString();
	}

	// ── 목록·명세서 ──

	/** 급여관리와 같은 사람 목록 + 명세서를 보낼 수 있는지(생년월일·메일) + 마지막 발송 */
	@SuppressWarnings("unchecked")
	public Map<String, Object> list(String ym) {
		Map<String, Object> month = payroll.month(ym);
		Map<String, Map<String, Object>> staff = staffInfo(), last = new HashMap<>();
		Map<String, Object> q = new HashMap<>();
		q.put("YM", ym);
		mapper.selectLastLogs(q).forEach(l -> last.put(str(l.get("STAFF_SQ")), l));
		Map<String, String> rsv = reserved(ym);
		List<Map<String, Object>> rows = new ArrayList<>();
		for (Map<String, Object> r : (List<Map<String, Object>>) month.get("rows")) {
			if (Boolean.TRUE.equals(r.get("REF_ONLY"))) {
				continue; // 퇴사한 추천인의 추천비(외부기타 지급)는 급여명세서 대상이 아니다
			}
			String sq = str(r.get("STAFF_SQ"));
			Map<String, Object> s = staff.getOrDefault(sq, new HashMap<>()), row = new HashMap<>();
			List<String> types = new ArrayList<>(), prj = new ArrayList<>();
			for (Map<String, Object> d : (List<Map<String, Object>>) r.get("DETAILS")) {
				types.add(str(d.get("DEPLOY_TYPE")));
				prj.add((str(d.get("CLIENT_NM")) + " " + str(d.get("PRJ_NM"))).trim());
			}
			for (String k : new String[] { "STAFF_SQ", "STAFF_NM", "EMP_TYPE_CD", "PAY_TOTAL", "DED_TOTAL", "NET" }) {
				row.put(k, r.get(k));
			}
			row.put("TYPES", types);
			row.put("PRJ", prj.isEmpty() ? "" : prj.get(0) + (prj.size() > 1 ? " 외 " + (prj.size() - 1) : ""));
			row.put("HAS_BIRTH", !birth8(s).isEmpty());
			row.put("EMAIL", str(s.get("EMAIL")).trim());
			row.put("JOIN_DT", str(s.get("JOIN_DT")).length() >= 10 ? str(s.get("JOIN_DT")).substring(0, 10) : "");
			row.put("LAST", last.get(sq));
			row.put("RSV", rsv.get(sq)); // 대기 중인 예약 시각
			rows.add(row);
		}
		Map<String, Object> out = new HashMap<>();
		out.put("rows", rows);
		out.put("closed", month.get("closed"));
		out.put("PAY_DT", month.get("PAY_DT"));
		out.put("slipClosed", slipClosed(ym));
		out.put("ready","Y".equals(mailConf.accountInfo(MailConfService.PAYSLIP).get("VERIFIED_YN")));
		return out;
	}

	private Map<String, Map<String, Object>> staffInfo() {
		Map<String, Map<String, Object>> m = new HashMap<>();
		mapper.selectStaffInfo().forEach(s -> m.put(str(s.get("STAFF_SQ")), s));
		return m;
	}

	/** 👁 암호 보기(전화로 알려 줄 때): 그 사람의 PDF 암호. 없으면 빈 값 */
	public String password(Object staffSq) {
		return birth8(staffInfo().getOrDefault(str(staffSq), new HashMap<>()));
	}

	/** 주민번호에서 생년월일 8자리. 없거나 읽지 못하면 빈 값 */
	private static String birth8(Map<String, Object> staff) {
		String rrn = str(staff.get("RRN_ENC"));
		if (rrn.isEmpty()) {
			return "";
		}
		try {
			String b = BoPayrollService.birth(RrnCipher.isEncrypted(rrn) ? RrnCipher.decrypt(rrn) : rrn).replace("-", "");
			return b.matches("(18|19|20)\\d{6}") ? b : "";
		} catch (RuntimeException e) {
			return "";
		}
	}

	/** 한 사람의 명세서 내용. EMAIL·PASSWORD 는 발송용이라 PDF 에는 안 들어간다 */
	@SuppressWarnings("unchecked")
	public Map<String, Object> slip(String ym, Object staffSq) {
		Map<String, Object> month = payroll.month(ym), row = null;
		for (Map<String, Object> r : (List<Map<String, Object>>) month.get("rows")) {
			if (str(r.get("STAFF_SQ")).equals(str(staffSq))) {
				row = r;
			}
		}
		require(row != null, "그 달 급여가 없는 직원입니다.");
		Map<String, Object> s = staffInfo().getOrDefault(str(staffSq), new HashMap<>()), slip = new HashMap<>();
		String b = birth8(s);
		slip.put("YM", ym);
		slip.put("TITLE", Integer.parseInt(ym.substring(5)) + "월분 급여명세서");
		slip.put("NAME", str(row.get("STAFF_NM")));
		slip.put("BIRTH", b.isEmpty() ? "" : b.substring(0, 4) + "-" + b.substring(4, 6) + "-" + b.substring(6));
		slip.put("POSITION", str(s.get("POSITION_NM")));
		slip.put("JOIN_DT", str(s.get("JOIN_DT")));
		slip.put("PAY_DT", str(month.get("PAY_DT")));
		slip.put("DEPT", str(s.get("DEPT_NM")).isEmpty() ? str(s.get("ORG_NM")) : str(s.get("DEPT_NM")));
		slip.put("PAY", items(row, PAY_LABELS));
		slip.put("DED", items(row, DED_LABELS));
		slip.put("PAY_TOTAL", row.get("PAY_TOTAL"));
		slip.put("DED_TOTAL", row.get("DED_TOTAL"));
		slip.put("NET", row.get("NET"));
		slip.put("CLAIM", row.get("CLAIM_AMT")); // 출산휴가 나라 청구(지원금), 없으면 null
		slip.put("EMAIL",str(s.get("EMAIL")).trim());
		slip.put("PASSWORD", b);
		return slip;
	}

	/** 금액이 있는 항목만 */
	private static List<Object[]> items(Map<String, Object> row, String[][] labels) {
		List<Object[]> out = new ArrayList<>();
		for (String[] l : labels) {
			long v = BoPayrollService.n(row.get(l[0]));
			if (v != 0) {
				out.add(new Object[] { l[1], v });
			}
		}
		return out;
	}

	public byte[] pdf(Map<String, Object> slip, boolean locked) throws IOException {
		require(!locked || !str(slip.get("PASSWORD")).isEmpty(), slip.get("NAME") + "님은 인사카드에 주민번호가 없어 암호(생년월일)를 걸 수 없습니다.");
		return PayslipPdf.build(slip, logo(), seal(), locked ? str(slip.get("PASSWORD")) : null);
	}

	/** 회사 직인: 장비 관리 대여증서와 같은 한 장(TB_EEP_EQP_SEAL_M, data URL). 없으면 null → 「(인)」 글자만 */
	byte[] seal() {
		String img = equipmentMapper.selectSeal();
		return img == null || img.indexOf(',') < 0 ? null : java.util.Base64.getDecoder().decode(img.substring(img.indexOf(',') + 1));
	}

	/** 등록된 직인 이미지(data URL), 없으면 null — 직인 창 미리보기·버튼 색 */
	public String sealImage() {
		return equipmentMapper.selectSeal();
	}

	private byte[] logo() {
		try (InputStream in = servletContext.getResourceAsStream("/resources/img/logo.png")) {
			if (in == null) {
				return null;
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buf = new byte[8192];
			for (int n; (n = in.read(buf)) > 0; ) {
				out.write(buf, 0, n);
			}
			return out.toByteArray();
		} catch (IOException e) {
			return null;
		}
	}

	public static String fileName(Map<String, Object> slip) {
		return Integer.parseInt(str(slip.get("YM")).substring(5)) + "월 이에스티_급여명세서_" + str(slip.get("NAME")).replaceAll("[\\\\/:*?\"<>|]", "") + ".pdf";
	}

	/** 고른 사람들의 암호 걸린 PDF 묶음. 주민번호가 없는 사람은 빠진다 */
	public byte[] zip(String ym, List<String> staffSqs) throws IOException {
		require(payroll.closed(ym), "마감된 달만 내려받을 수 있습니다.");
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(out, java.nio.charset.StandardCharsets.UTF_8)) {
			for (String sq : staffSqs) {
				Map<String, Object> slip = slip(ym, sq);
				if (str(slip.get("PASSWORD")).isEmpty()) {
					continue;
				}
				zip.putNextEntry(new ZipEntry(fileName(slip)));
				zip.write(pdf(slip, true));
				zip.closeEntry();
			}
		}
		return out.toByteArray();
	}

	// ── 발송 ──

	/** 한 사람에게 보낸다. 결과는 발송 이력에 남고, 실패해도 예외 대신 { RESULT: FAIL, MSG } 로 돌려준다(여러 명을 이어서 보내므로) */
	public Map<String, Object> send(String ym, Object staffSq, String baseUrl, String loginId) {
		require(payroll.closed(ym), "마감된 달만 보낼 수 있습니다. 급여관리에서 먼저 마감해 주세요.");
		require(!slipClosed(ym), "발송 마감한 달입니다. 더 보내려면 「발송 마감 해제」를 먼저 눌러 주세요.");
		Map<String, Object> conf = conf(MailConfService.PAYSLIP);
		require("Y".equals(conf.get("VERIFIED_YN")), NOT_VERIFIED);
		Map<String, Object> slip = slip(ym, staffSq), log = new HashMap<>();
		String to = str(slip.get("EMAIL")), error = null;
		try {
			require(EMAIL.matcher(to).matches(), "인사카드에 개인 메일이 없습니다.");
			Map<String, Object> c2 = new HashMap<>(conf);
			c2.put("BODY", claimBody(body(conf), slip));
			mail(MailConfService.PAYSLIP, c2, to, vars(slip, conf), fileName(slip), pdf(slip, true), baseUrl);
		} catch (IllegalArgumentException e) {
			error = e.getMessage();
		} catch (Exception e) {
			error = reason(e);
		}
		log.put("YM", ym);
		log.put("STAFF_SQ", staffSq);
		log.put("CHANNEL", "MAIL");
		log.put("TO_ADDR", to.isEmpty() ? null : to);
		log.put("RESULT", error == null ? "OK" : "FAIL");
		log.put("ERROR_MSG", error == null ? null : error.substring(0, Math.min(300, error.length())));
		log.put("EMPLY_ID", loginId);
		mapper.insertLog(log);
		Map<String, Object> out = new HashMap<>();
		out.put("RESULT", log.get("RESULT"));
		out.put("MSG", error);
		return out;
	}

	/** 메일 미리보기(12/10): 그 사람에게 실제로 나갈 받는 주소·제목·본문(출산휴가 문단 포함)·첨부 이름. 보내지 않는다 */
	public Map<String, Object> mailPreview(String ym, Object staffSq) {
		Map<String, Object> conf = conf(MailConfService.PAYSLIP), slip = slip(ym, staffSq), out = new HashMap<>();
		Map<String, String> v = vars(slip, conf);
		out.put("TO", slip.get("EMAIL"));
		out.put("FROM", (str(conf.get("FROM_NM")) + " <" + str(conf.get("FROM_ADDR")) + ">").trim());
		out.put("SUBJECT", fill(subject(conf), v, false));
		out.put("BODY", fill(claimBody(body(conf), slip), v, true));
		out.put("FILE", fileName(slip));
		return out;
	}

	public List<Map<String, Object>> logs(String ym, Object staffSq) {
		Map<String, Object> q = new HashMap<>();
		q.put("YM", ym);
		q.put("STAFF_SQ", staffSq);
		return mapper.selectLogs(q);
	}

	private static Map<String, String> vars(Map<String, Object> slip, Map<String, Object> conf) {
		Map<String, String> v = new LinkedHashMap<>();
		String ym = str(slip.get("YM"));
		v.put("성명", str(slip.get("NAME")));
		v.put("귀속월", ym.substring(0, 4) + "년 " + Integer.parseInt(ym.substring(5)) + "월");
		v.put("지급일자", str(slip.get("PAY_DT")));
		v.put("부서", str(slip.get("DEPT")));
		v.put("직급", str(slip.get("POSITION")));
		v.put("회사명", COMPANY);
		v.put("담당자 연락처", str(conf.get("CONTACT")));
		return v;
	}

	static String fill(String template, Map<String, String> vars, boolean html) {
		String out = template;
		for (Map.Entry<String, String> e : vars.entrySet()) {
			out = out.replace("{" + e.getKey() + "}", html ? esc(e.getValue()) : e.getValue());
		}
		return out;
	}

	private static String esc(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}

	static final String NOT_VERIFIED = "보내는 계정의 연결 확인이 안 됐습니다. 시스템관리 › 메일 설정에서 연결 확인을 먼저 해 주세요.";

	/** 메일 문구(이 화면) + 그 메일이 쓰는 계정(메일 설정): FROM_NM, FROM_ADDR, CONTACT, VERIFIED_YN … */
	private Map<String, Object> conf(String use) {
		Map<String, Object> c = mapper.selectConf(), a = mailConf.accountInfo(use);
		// 문구를 한 번도 저장하지 않으면 제목·내용이 모두 NULL 이라 MyBatis 가 줄 자체를 null 로 준다: 빈 값으로 보고 기본 문구를 쓴다
		if (c == null) c = new HashMap<>();
		for (String k : new String[] { "FROM_NM", "FROM_ADDR", "REPLY_TO", "BCC", "CONTACT", "VERIFIED_YN", "VERIFIED_DT", "VERIFY_MSG", "ACC_NM" }) c.put(k, a.get(k));
		c.remove("APP_PW_ENC");
		return c;
	}

	/** 보내는 사람·답장·숨은참조는 메일 설정의 계정 값이 들어간다 */
	private void mail(String use, Map<String, Object> conf, String to, Map<String, String> vars, String fileName, byte[] pdf, String baseUrl) throws Exception {
		MailConfService.Mail m = mailConf.create(use, true);
		MimeMessageHelper h = m.h;
		boolean test = MailConfService.PAYSLIP_TEST.equals(use);
		MailConfService.setTo(h, to, test ? "테스트 받는 주소" : "받는 주소(인사카드 개인 메일)", test ? "테스트 발송 창의 받는 주소를 고쳐 주세요." : MailConfService.CARD_FIX);
		h.setSubject(fill(subject(conf), vars, false));
		// 본문 이미지·링크의 사이트 안 주소는 받는 사람이 열 수 있게 전체 주소로 바꾼다
		h.setText(fill(body(conf), vars, true).replaceAll("(?i)(src|href)=\"/(?!/)", "$1=\"" + Matcher.quoteReplacement(baseUrl) + "/"), true);
		h.addAttachment(fileName, new ByteArrayResource(pdf));
		mailConf.send(m);
	}

	private static String subject(Map<String, Object> conf) {
		return str(conf.get("SUBJECT")).isEmpty() ? DEFAULT_SUBJECT : str(conf.get("SUBJECT"));
	}

	/** 출산휴가 지원금이 있는 사람만: 「지급일자」 문단 뒤(없으면 맨 뒤)에 실지급액 내역 한 문단을 붙인다. 저장된 문구는 안 바뀐다 */
	static String claimBody(String body, Map<String, Object> slip) {
		long claim = BoPayrollService.n(slip.get("CLAIM")), net = BoPayrollService.n(slip.get("NET"));
		if (claim <= 0) return body;
		String p = String.format("<p>이번 달 실지급액은 아래와 같습니다.<br><b>%,d원</b>(출산휴가 지원금, 나중에 나라에 대위신청으로 돌려받을 금액) + <b>%,d원</b>(급여대장 차인지급액) = <b>%,d원</b></p>", claim, net - claim, net);
		int at = body.indexOf("{지급일자}"), end = at < 0 ? -1 : body.indexOf("</p>", at);
		return end < 0 ? body + p : body.substring(0, end + 4) + p + body.substring(end + 4);
	}

	private static String body(Map<String, Object> conf) {
		return str(conf.get("BODY")).isEmpty() ? DEFAULT_BODY : str(conf.get("BODY"));
	}

	/** 메일 오류를 사람 말로 */
	private static String reason(Throwable e) {
		return MailConfService.reason(e);
	}

	// ── 메일 문구 (보내는 계정은 시스템관리 › 메일 설정) ──

	/** 화면에 주는 설정: 문구 + 보내는 계정 요약(앱 비밀번호는 없다) */
	public Map<String, Object> conf() {
		Map<String, Object> c = conf(MailConfService.PAYSLIP);
		c.put("SUBJECT", subject(c));
		c.put("BODY", body(c));
		c.put("DEFAULT_SUBJECT", DEFAULT_SUBJECT);
		c.put("DEFAULT_BODY", DEFAULT_BODY);
		c.put("VARS", VARS);
		c.put("hist", mapper.selectConfHist());
		return c;
	}

	public void saveBody(String subject, String body, String loginId) {
		String s = str(subject).trim(), b = clean(str(body));
		require(!s.isEmpty() && s.length() <= 300, "제목을 1~300자로 입력해 주세요.");
		require(!b.replaceAll("(?s)<[^>]*>|&nbsp;|\\s", "").isEmpty() && b.length() <= 200000, "메일 내용을 입력해 주세요.");
		for (String text : new String[] { s, b }) {
			Matcher m = VAR.matcher(text);
			while (m.find()) {
				require(VARS.contains(m.group(1)), "쓸 수 없는 값입니다: {" + m.group(1) + "}. 금액은 본문에 넣을 수 없고(PDF 에만), 넣을 수 있는 값은 " + VARS + " 입니다.");
			}
		}
		Map<String, Object> q = new HashMap<>();
		q.put("SUBJECT", s);
		q.put("BODY", b);
		q.put("EMPLY_ID", loginId);
		mapper.updateConfBody(q);
		hist("BODY", "메일 내용 수정", s, b, loginId);
	}

	public void revertBody(Object histSq, String loginId) {
		Map<String, Object> q = new HashMap<>();
		q.put("HIST_SQ", histSq);
		Map<String, Object> h = mapper.selectConfHistOne(q);
		require(h != null, "그 버전을 찾지 못했습니다.");
		saveBody(str(h.get("SUBJECT")), str(h.get("BODY")), loginId);
	}

	public Map<String, Object> bodyVersion(Object histSq) {
		Map<String, Object> q = new HashMap<>();
		q.put("HIST_SQ", histSq);
		Map<String, Object> h = mapper.selectConfHistOne(q);
		require(h != null, "그 버전을 찾지 못했습니다.");
		return h;
	}

	/** 내 계정 메일(없으면 보내는 주소 자신)로 예시 값·예시 PDF(암호 19900101)를 실제로 보낸다. 저장하기 전 문구로도 보낼 수 있다 */
	public String testSend(String subject, String body, String baseUrl, String loginId) throws IOException {
		Map<String, Object> q = new HashMap<>();
		q.put("EMPLY_ID", loginId);
		Map<String, Object> conf = conf(MailConfService.PAYSLIP_TEST), slip = sample();
		String mine = str(mapper.selectEmplyEmail(q)).trim(), to = EMAIL.matcher(mine).matches() ? mine : str(conf.get("FROM_ADDR")); // 내 계정에 메일이 없으면 보내는 주소 자신에게
		require(EMAIL.matcher(to).matches(), "시스템관리 › 메일 설정에서 보내는 Gmail 주소를 먼저 넣어 주세요.");
		if (!str(subject).trim().isEmpty()) {
			conf.put("SUBJECT", str(subject).trim());
		}
		if (!str(body).trim().isEmpty()) {
			conf.put("BODY", clean(str(body)));
		}
		try {
			mail(MailConfService.PAYSLIP_TEST, conf, to, vars(slip, conf), fileName(slip), PayslipPdf.build(slip, logo(), seal(), "19900101"), baseUrl);
		} catch (IllegalArgumentException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalArgumentException(reason(e));
		}
		return to;
	}

	static Map<String, Object> sample() {
		Map<String, Object> slip = new HashMap<>();
		String ym = java.time.YearMonth.now().minusMonths(1).toString();
		slip.put("YM", ym);
		slip.put("TITLE", Integer.parseInt(ym.substring(5)) + "월분 급여명세서");
		slip.put("NAME", "김예시");
		slip.put("BIRTH", "1990-01-01");
		slip.put("POSITION", "선임");
		slip.put("JOIN_DT", "2025-03-02");
		slip.put("PAY_DT", java.time.YearMonth.now().atDay(15).toString());
		slip.put("DEPT", "개발팀");
		slip.put("PAY", Arrays.asList(new Object[] { "기본급", 4000000L }, new Object[] { "식대", 200000L }));
		slip.put("DED", Arrays.asList(new Object[] { "고용보험", 36000L }, new Object[] { "소득세", 120000L }, new Object[] { "지방소득세", 12000L }));
		slip.put("PAY_TOTAL", 4200000L);
		slip.put("DED_TOTAL", 168000L);
		slip.put("NET", 4032000L);
		return slip;
	}

	// ── 세무서 자료: 그해 1월~고른 달 급여 엑셀(달마다 시트)을 정해 둔 주소로 보낸다 ──

	/** 뒤 3개는 그 달 자료로 만드는 덩어리(표·목록)라 값이 아니라 HTML 로 들어간다 */
	private static final String[] TAX_BLOCKS = { "입사자 표", "퇴사자 표", "특이사항" };
	static final List<String> TAX_VARS = Arrays.asList("귀속월", "회사명", "담당자 연락처", TAX_BLOCKS[0], TAX_BLOCKS[1], TAX_BLOCKS[2]);
	static final String TAX_SUBJECT = "[이에스티소프트] {귀속월} 급여 자료";
	static final String TAX_BODY = "<p>안녕하세요. {회사명} 입니다.<br>{귀속월} 급여자료 전달드립니다.</p>"
			+ "<p>{입사자 표}</p><p>{퇴사자 표}</p><p>{특이사항}</p>"
			+ "<p>첨부 엑셀은 {귀속월} 한 달 치이고, 전월과 달라진 칸은 노란색으로 표시했습니다.</p>"
			+ "<p>감사합니다.<br>문의: 경영지원팀 {담당자 연락처}</p>";

	public static String taxFileName(String ym) {
		return "이에스티_" + ym.substring(0, 4) + "년_급여관리_" + Integer.parseInt(ym.substring(5)) + "월.xlsx";
	}

	/** 직원별 주민번호(복호화된 전체)·입퇴사일 */
	private Map<String, Map<String, Object>> taxStaff() {
		Map<String, Map<String, Object>> staff = staffInfo();
		staff.values().forEach(s -> {
			String rrn = str(s.remove("RRN_ENC"));
			try {
				s.put("RRN", RrnCipher.isEncrypted(rrn) ? RrnCipher.decrypt(rrn) : rrn);
			} catch (RuntimeException e) {
				s.put("RRN", "");
			}
		});
		return staff;
	}

	/** hide: 이 사람을 빼야 하는지(시크릿 직원을 시크릿이 아닌 계정이 받을 때) */
	@SuppressWarnings("unchecked")
	public byte[] taxExcel(String ym, java.util.function.Predicate<Object> hide) throws IOException {
		// 그 달 시트 하나만(12/2 사용자: 여러 달이 있으면 헷갈림). 노란 칸은 지금처럼 전월과 비교
		java.time.YearMonth end = java.time.YearMonth.parse(ym), m = end;
		Map<String, Map<String, Object>> staff = taxStaff();
		List<TaxExcel.Line> prev = taxLines(m.minusMonths(1).toString(), staff, hide);
		List<Map<String, Object>> months = new ArrayList<>();
		for (; !m.isAfter(end); m = m.plusMonths(1)) {
			List<TaxExcel.Line> cur = taxLines(m.toString(), staff, hide);
			TaxExcel.compare(cur, prev);
			prev = cur;
			Map<String, Object> mo = new HashMap<>();
			mo.put("YM", m.toString());
			mo.put("CLOSED", payroll.closed(m.toString()));
			mo.put("LINES", cur);
			months.add(0, mo); // 최근 달이 맨 앞
		}
		return TaxExcel.build(months);
	}

	/** 그 달 급여 행에서 가릴 사람을 빼고, 시크릿 직원에 표시를 한다(엑셀에서 맨 위로 올린다) */
	@SuppressWarnings("unchecked")
	private List<Map<String, Object>> taxRows(String ym, java.util.function.Predicate<Object> hide) {
		List<Map<String, Object>> rows = new ArrayList<>((List<Map<String, Object>>) payroll.month(ym).get("rows"));
		rows.removeIf(r -> hide.test(r.get("STAFF_SQ")));
		java.util.Set<String> secrets = secret.secretStaff();
		rows.forEach(r -> {
			if (secrets.contains(str(r.get("STAFF_SQ")))) {
				r.put("SECRET", true);
			}
		});
		return rows;
	}

	private List<TaxExcel.Line> taxLines(String ym, Map<String, Map<String, Object>> staff, java.util.function.Predicate<Object> hide) {
		return taxLines(ym, taxRows(ym, hide), staff);
	}

	/** 엑셀 줄 + 기타 칸에 적을 휴직·무급 휴가(사람의 첫 줄에) */
	private List<TaxExcel.Line> taxLines(String ym, List<Map<String, Object>> rows, Map<String, Map<String, Object>> staff) {
		List<TaxExcel.Line> lines = TaxExcel.lines(ym, rows, staff);
		Map<String, List<Map<String, Object>>> vacs = new HashMap<>();
		for (Map<String, Object> v : vacation.range("1900-01-01", "2999-12-31")) { // 시작일 순. 이어진 휴직의 처음부터 적으려고 전체를 읽는다
			vacs.computeIfAbsent(str(v.get("STAFF_SQ")), k -> new ArrayList<>()).add(v);
		}
		java.util.Set<String> done = new java.util.HashSet<>();
		for (TaxExcel.Line l : lines) {
			String sq = l.key.substring(l.key.lastIndexOf('/') + 1);
			if (vacs.containsKey(sq) && done.add(sq)) {
				String note = leaveNote(vacs.get(sq), java.time.YearMonth.parse(ym));
				if (!note.isEmpty()) {
					l.notes.add(note);
				}
			}
		}
		return lines;
	}

	/**
	 * 한 사람의 휴가(시작일 순)에서 그 달에 걸친 휴직류(출산휴가·육아휴직·무급휴직)와 무급 휴가를 "출산휴가(261026~261120),육아휴직(261121~270522)" 로.
	 * 날짜가 이어진 것은 한 묶음으로 보고(같은 종류는 기간을 합침) 묶음이 그 달에 걸치면 처음부터 끝까지 적는다.
	 */
	static String leaveNote(List<Map<String, Object>> vacs, java.time.YearMonth m) {
		Map<String, String> typeNm = new HashMap<>();
		for (String[] t : com.eep.bo.staff.service.StaffVacationService.TYPES) {
			typeNm.put(t[0], t[1]);
		}
		java.time.format.DateTimeFormatter f = java.time.format.DateTimeFormatter.ofPattern("yyMMdd");
		List<String> out = new ArrayList<>();
		List<Object[]> chain = new ArrayList<>(); // { 이름, 시작, 끝(null = 미정) }
		for (int i = 0; i <= vacs.size(); i++) {
			Map<String, Object> v = i < vacs.size() ? vacs.get(i) : null;
			String cd = v == null ? "" : str(v.get("VAC_CD"));
			boolean leave = Arrays.asList("MATERNITY", "SPOUSE_BIRTH", "PARENTAL", "LEAVE").contains(cd);
			if (v != null && !leave && !"N".equals(str(v.get("PAID_YN")))) {
				continue; // 유급 휴가는 적지 않는다
			}
			java.time.LocalDate s = v == null ? null : java.time.LocalDate.parse(str(v.get("START_DT"))), e = v == null || str(v.get("END_DT")).isEmpty() ? null : java.time.LocalDate.parse(str(v.get("END_DT")));
			Object[] last = chain.isEmpty() ? null : chain.get(chain.size() - 1);
			boolean cont = v != null && last != null && last[2] != null && !s.isAfter(((java.time.LocalDate) last[2]).plusDays(1));
			if (!cont && last != null) {
				// 묶음이 끝났다: 그 달에 걸쳤으면 적는다
				java.time.LocalDate from = (java.time.LocalDate) chain.get(0)[1], to = (java.time.LocalDate) last[2];
				if (!from.isAfter(m.atEndOfMonth()) && (to == null || !to.isBefore(m.atDay(1)))) {
					for (Object[] c : chain) {
						out.add(c[0] + "(" + f.format((java.time.LocalDate) c[1]) + "~" + (c[2] == null ? "" : f.format((java.time.LocalDate) c[2])) + ")");
					}
				}
				chain.clear();
				last = null;
			}
			if (v == null) {
				break;
			}
			String nm = (leave ? "" : "무급 ") + typeNm.getOrDefault(cd, "휴가");
			if (last != null && last[0].equals(nm)) {
				last[2] = e;
			} else {
				chain.add(new Object[] { nm, s, e });
			}
		}
		return String.join(",", out);
	}

	/** P4H 원천세 data sheet(한 달). 주민번호·계좌는 인사카드 값을 풀어 넣는다. hide: 시크릿 직원을 시크릿이 아닌 계정이 받을 때 뺀다 */
	@SuppressWarnings("unchecked")
	public byte[] p4hExcel(String ym, java.util.function.Predicate<Object> hide) throws IOException {
		return P4hExcel.build(ym, p4hLines(ym, hide, false));
	}

	/** 급여관리 「P4H 원천세」 탭의 목록(엑셀과 같은 줄). 화면에는 주민번호 뒷자리·계좌 앞자리를 가린다 */
	public Map<String, Object> p4hList(String ym, java.util.function.Predicate<Object> hide) {
		List<Map<String, Object>> rows = new ArrayList<>();
		for (Object[] l : p4hLines(ym, hide, true)) {
			Map<String, Object> r = new HashMap<>();
			r.put("STAFF_NM", l[0]);
			r.put("RRN", l[1]);
			r.put("AMT", l[2]);
			r.put("TERM", l[3]);
			r.put("ACCOUNT", l[4]);
			r.put("MARK", l[7]);
			rows.add(r);
		}
		// 세무서 자료(taxConf + preview)와 같은 모양: 위에는 문구·받는 곳·보낸 기록, preview 에는 그 달 목록과 나갈 메일
		Map<String, Object> out = p4hMailConf(), pv = p4hPreview(ym, hide);
		pv.put("rows", rows);
		pv.put("FEE", PayCalc.P4H_FEE);
		pv.put("YYMM", P4hExcel.yymm(ym));
		out.put("preview", pv);
		return out;
	}

	// ── P4H 원천세 메일: 세무서 자료와 같은 방식(문구는 설정 이력 표의 P4H 줄, 받는 곳·참조·계정은 메일 설정, 보낸 기록은 CHANNEL P4H) ──

	static final List<String> P4H_VARS = Arrays.asList("귀속월", "회사명", "담당자 연락처", "인원");
	static final String P4H_SUBJECT = "[이에스티소프트] {귀속월} 원천세 자료";
	static final String P4H_BODY = "<p>안녕하세요. {회사명} 입니다.<br>{귀속월} 원천세 자료 전달드립니다.</p>"
			+ "<p>대상은 {인원}명이며, 첨부 엑셀에서 전월과 달라진 부분(새로 들어온 분, 금액·계약기간·계좌 변경)은 노란색으로 표시했습니다.<br>확인하신 뒤 실수령금액과 신고 여부를 회신 부탁드립니다.</p>"
			+ "<p>감사합니다.<br>문의: 경영지원팀 {담당자 연락처}</p>";

	/** 문구·받는 곳·계정 상태·보낸 기록. 메일 설정에 P4H 메일이 아직 없으면 error 에 이유만 담는다(목록은 그대로 보이게) */
	public Map<String, Object> p4hMailConf() {
		Map<String, Object> out = new HashMap<>(), c = mapper.selectMailConf("P4H");
		c = c == null ? new HashMap<>() : c;
		out.put("SUBJECT", str(c.get("SUBJECT")).isEmpty() ? P4H_SUBJECT : c.get("SUBJECT"));
		out.put("BODY", str(c.get("BODY")).isEmpty() ? P4H_BODY : c.get("BODY"));
		out.put("REG_DT", c.get("REG_DT"));
		out.put("DEFAULT_SUBJECT", P4H_SUBJECT);
		out.put("DEFAULT_BODY", P4H_BODY);
		out.put("VARS", P4H_VARS);
		out.put("logs", mapper.selectMailLogs("P4H"));
		try {
			Map<String, Object> mail = mailConf.accountInfo(MailConfService.P4H);
			out.put("TO_ADDR", String.join(", ", mailConf.to(MailConfService.P4H)));
			for (String k : new String[] { "ACC_NM", "FROM_ADDR", "CC", "CONTACT" }) out.put(k, mail.get(k));
			out.put("ready", "Y".equals(mail.get("VERIFIED_YN")));
		} catch (IllegalArgumentException e) {
			out.put("error", e.getMessage());
			out.put("ready", false);
		}
		return out;
	}

	public void saveP4hMailConf(String subject, String body, String toList, String loginId) {
		if (toList != null) mailConf.saveTo(MailConfService.P4H, toList, loginId);
		String s = str(subject).trim(), b = clean(str(body));
		require(!s.isEmpty() && s.length() <= 300, "제목을 1~300자로 입력해 주세요.");
		require(!b.replaceAll("(?s)<[^>]*>|&nbsp;|\\s", "").isEmpty() && b.length() <= 200000, "메일 내용을 입력해 주세요.");
		for (String text : new String[] { s, b }) {
			Matcher m = VAR.matcher(text);
			while (m.find()) {
				require(P4H_VARS.contains(m.group(1)), "쓸 수 없는 값입니다: {" + m.group(1) + "}. 넣을 수 있는 값은 " + P4H_VARS + " 입니다.");
			}
		}
		String to = String.join(", ", mailConf.to(MailConfService.P4H));
		hist("P4H", to.isEmpty() ? "-" : to, s, b, loginId);
	}

	/** 실제로 나갈 메일 그대로: 받는 곳·참조·제목·본문·첨부 이름 */
	public Map<String, Object> p4hPreview(String ym, java.util.function.Predicate<Object> hide) {
		java.time.YearMonth m = java.time.YearMonth.parse(ym);
		Map<String, Object> c = p4hMailConf(), out = new HashMap<>();
		int n = p4hLines(ym, hide, true).size();
		Map<String, String> v = new LinkedHashMap<>();
		v.put("귀속월", ym.substring(0, 4) + "년 " + m.getMonthValue() + "월");
		v.put("회사명", COMPANY);
		v.put("담당자 연락처", str(c.get("CONTACT")));
		v.put("인원", String.valueOf(n));
		boolean sent = mapper.selectMailLogs("P4H").stream().anyMatch(l -> ym.equals(str(l.get("PAY_YM"))) && "OK".equals(l.get("RESULT")));
		out.put("TO", str(c.get("TO_ADDR")));
		out.put("CC", str(c.get("CC")));
		out.put("SUBJECT", (sent ? "[정정] " : "") + fill(str(c.get("SUBJECT")), v, false));
		out.put("BODY", fill(str(c.get("BODY")), v, true));
		out.put("FILE", P4hExcel.fileName(ym));
		out.put("COUNT", n);
		out.put("CLOSED", payroll.closed(ym));
		out.put("SENT", sent);
		out.put("ready", c.get("ready"));
		return out;
	}

	/**
	 * 미리보기와 같은 메일에 원천세 엑셀을 붙여 보낸다. 마감된 달만, 결과는 발송 이력(CHANNEL P4H).
	 * testTo 가 있으면 시험 발송: 그 주소로만(참조 없이, 제목 앞 [테스트]) 보내고 마감 전이어도 되며 이력에 남기지 않는다.
	 */
	public String sendP4h(String ym, String testTo, String baseUrl, String loginId, java.util.function.Predicate<Object> hide) throws IOException {
		boolean test = !str(testTo).trim().isEmpty();
		require(test || payroll.closed(ym), "마감된 달만 보낼 수 있습니다. 급여관리에서 먼저 마감해 주세요(내려받기·시험 발송은 언제든 됩니다).");
		Map<String, Object> pv = p4hPreview(ym, hide);
		require(Boolean.TRUE.equals(pv.get("ready")), NOT_VERIFIED);
		require(((Integer) pv.get("COUNT")) > 0, "이 달에 P4H 계약으로 지급하는 사람이 없습니다.");
		return sendDoc(MailConfService.P4H, ym, testTo, pv, P4hExcel.fileName(ym), p4hExcel(ym, hide), baseUrl, loginId);
	}

	@SuppressWarnings("unchecked")
	private List<Object[]> p4hLines(String ym, java.util.function.Predicate<Object> hide, boolean mask) {
		payroll.loadParams(); // 수수료(P4H_FEE): 마감된 달만 열면 기준값을 읽은 적이 없을 수 있다
		// 전월과 비교해 추가·변경 표시(노란색), 새로 들어온 사람은 맨 아래
		return P4hExcel.mark(p4hRaw(ym, hide, mask), p4hRaw(java.time.YearMonth.parse(ym).minusMonths(1).toString(), hide, mask));
	}

	@SuppressWarnings("unchecked")
	private List<Object[]> p4hRaw(String ym, java.util.function.Predicate<Object> hide, boolean mask) {
		List<Map<String, Object>> rows = new ArrayList<>((List<Map<String, Object>>) payroll.month(ym).get("rows"));
		rows.removeIf(r -> hide.test(r.get("STAFF_SQ")));
		Map<String, Map<String, Object>> staff = new HashMap<>();
		for (Map<String, Object> s : mapper.selectP4hStaff(ym)) {
			String rrn = str(s.remove("RRN_ENC")), acc = str(s.remove("ACCOUNT_ENC"));
			s.put("RRN", mask ? str(RrnCipher.maskStored(rrn)) : plain(rrn));
			s.put("ACCOUNT", (str(s.get("BANK_NM")) + " " + (mask ? str(RrnCipher.maskTailStored(acc)) : plain(acc))).trim());
			staff.put(str(s.get("STAFF_SQ")), s);
		}
		return P4hExcel.lines(rows, staff);
	}

	private static String plain(Object stored) {
		String v = str(stored);
		try {
			return RrnCipher.isEncrypted(v) ? RrnCipher.decrypt(v) : v;
		} catch (RuntimeException e) {
			return "";
		}
	}

	// 달별 특이사항·참조는 설정 이력 표에 줄을 쌓고 마지막 줄을 지금 값으로 쓴다(TAX 문구와 같은 방식, 표를 새로 만들지 않는다)
	private Map<String, Object> taxExtra(String kind, String summary) {
		Map<String, Object> q = new HashMap<>();
		q.put("KIND_CD", kind);
		q.put("SUMMARY", summary);
		return mapper.selectTaxExtra(q);
	}

	/** 참조: { CC 주소들, CC_SELF 보내는 사람 본인도 넣을지(기본 Y) } */
	private Map<String, Object> taxCc() {
		Map<String, Object> r = taxExtra("TAXCC", null), out = new HashMap<>();
		out.put("CC", r == null ? "" : str(r.get("BODY")));
		out.put("CC_SELF", r == null ? "Y" : str(r.get("SUMMARY")));
		return out;
	}

	/** 특이사항 자동 후보 = 엑셀 기타 칸에 적히는 것과 같다(휴직·무급 휴가, 수습해제). 입사·퇴사는 표가 따로 있어 뺀다. 한 줄에 하나 */
	private static String autoNote(List<TaxExcel.Line> lines) {
		List<String> out = new ArrayList<>();
		for (TaxExcel.Line l : lines) {
			for (String n : l.notes) {
				if (!n.equals("신규") && !n.startsWith("퇴사")) {
					out.add(l.v[1] + " " + n);
				}
			}
		}
		return String.join("\n", out);
	}

	/** 본문 표의 주민번호: 가리지 않고 전체를 000000-0000000 모양으로(12/2 사용자: 보내던 메일처럼 본문에도 전체). 13자리가 아니면 적힌 그대로 */
	static String rrnText(String rrn) {
		String d = rrn.replaceAll("\\D", "");
		return d.length() == 13 ? d.substring(0, 6) + "-" + d.substring(6) : rrn.trim();
	}

	private static String td(Object v, String style) {
		String s = str(v);
		return "<td style=\"border:1px solid #000;padding:2px 12px;text-align:center;min-width:56px;" + style + "\">" + (s.isEmpty() ? "&nbsp;" : esc(s)) + "</td>";
	}

	/** 입사자(노랑)·퇴사자(빨강) 표: 이름·주민번호·형태·입사일·퇴사일. 정규직 표와 계약직 표를 나눈다. 없으면 빈 값 */
	static String peopleTable(String title, List<TaxExcel.Line> ls, boolean in) {
		String hi = in ? "background:#ffff00" : "background:#ff0000;color:#ffffff";
		StringBuilder sb = new StringBuilder();
		for (boolean reg : new boolean[] { true, false }) {
			StringBuilder rows = new StringBuilder();
			for (TaxExcel.Line l : ls) {
				if (TaxExcel.REG.equals(l.sec) == reg) {
					rows.append("<tr>").append(td(l.v[1], hi)).append(td(rrnText(str(l.v[2])), in ? hi : "")).append(td(l.v[3], "")).append(td(l.v[4], in ? hi : "")).append(td(l.v[TaxExcel.LEAVE], in ? "" : hi)).append("</tr>");
				}
			}
			if (rows.length() > 0) {
				sb.append("<table style=\"border-collapse:collapse;margin:4px 0 10px;font-size:13px\">").append(rows).append("</table>");
			}
		}
		return sb.length() == 0 ? "" : "<div>* " + title + "</div>" + sb;
	}

	/** 특이사항: 빈 줄을 빼고 번호를 매긴다(직접 적은 번호는 떼고 다시 매김) */
	static String noteHtml(String note) {
		StringBuilder sb = new StringBuilder();
		int n = 0;
		for (String line : note.split("\\r?\\n")) {
			String t = line.trim().replaceFirst("^\\d+[.)]\\s*", "");
			if (!t.isEmpty()) {
				sb.append(++n).append(". ").append(esc(t)).append("<br>");
			}
		}
		return n == 0 ? "" : "<div>* 특이사항</div><div>" + sb + "</div>";
	}

	/**
	 * 보내기 전 미리보기 = 실제로 나갈 메일 그대로(받는 곳·참조·제목·본문·첨부 이름)와 대상 인원.
	 * 입사자 = 전월 자료에 없던 사람, 퇴사자 = 그 달 퇴사일이 있는 사람(엑셀 기타 칸의 신규·퇴사와 같은 기준).
	 */
	@SuppressWarnings("unchecked")
	public Map<String, Object> taxPreview(String ym, String loginId, java.util.function.Predicate<Object> hide) {
		java.time.YearMonth m = java.time.YearMonth.parse(ym);
		Map<String, Map<String, Object>> staff = taxStaff();
		List<Map<String, Object>> rows = taxRows(ym, hide);
		List<TaxExcel.Line> lines = taxLines(ym, rows, staff), prev = taxLines(m.minusMonths(1).toString(), staff, hide), in = new ArrayList<>(), left = new ArrayList<>();
		TaxExcel.compare(lines, prev);
		java.util.Set<String> before = new java.util.HashSet<>(), people = new java.util.LinkedHashSet<>(), seenIn = new java.util.HashSet<>(), seenOut = new java.util.HashSet<>();
		prev.forEach(l -> before.add(l.key.substring(l.key.lastIndexOf('/') + 1)));
		Map<String, Object> out = new HashMap<>();
		for (TaxExcel.Line l : lines) {
			String sq = l.key.substring(l.key.lastIndexOf('/') + 1);
			people.add(sq);
			out.merge(TaxExcel.REG.equals(l.sec) ? "COUNT_REG" : TaxExcel.ALBA.equals(l.sec) ? "COUNT_ALBA" : "COUNT_FREE", 1, (a, b) -> (Integer) a + 1);
			if (!before.contains(sq) && seenIn.add(sq)) {
				in.add(l);
			}
			if (l.v[TaxExcel.LEAVE] != null && seenOut.add(sq)) {
				left.add(l);
			}
		}
		// 업체 몫만 있는 사람(P4H·외부 단독)은 이에스티 급여가 아니라 자료에서 빠진다
		List<String> excluded = new ArrayList<>();
		for (Map<String, Object> r : rows) {
			if (!people.contains(str(r.get("STAFF_SQ"))) && !Boolean.TRUE.equals(r.get("REF_ONLY"))) {
				excluded.add(str(r.get("STAFF_NM")));
			}
		}
		Map<String, Object> savedNote = taxExtra("TAXNOTE", ym), conf = conf(MailConfService.TAX), tax = mapper.selectTaxConf(), cc = taxCc();
		String auto = autoNote(lines), note = savedNote == null ? auto : str(savedNote.get("BODY"));
		Map<String, String> v = new LinkedHashMap<>();
		v.put("귀속월", ym.substring(0, 4) + "년 " + m.getMonthValue() + "월");
		v.put("회사명", COMPANY);
		v.put("담당자 연락처", str(conf.get("CONTACT")));
		String body = fill(tax == null || str(tax.get("BODY")).isEmpty() ? TAX_BODY : str(tax.get("BODY")), v, true);
		String[] blocks = { peopleTable("입사자", in, true), peopleTable("퇴사자", left, false), noteHtml(note) };
		boolean placed = false;
		for (int i = 0; i < blocks.length; i++) {
			String ph = "{" + TAX_BLOCKS[i] + "}";
			placed |= body.contains(ph);
			body = body.replace("<p>" + ph + "</p>", blocks[i]).replace(ph, blocks[i]);
		}
		if (!placed) {
			body += String.join("", blocks); // 예전에 저장한 문구에는 자리가 없다: 끝에 붙인다
		}
		boolean sent = mapper.selectTaxLogs().stream().anyMatch(l -> ym.equals(str(l.get("PAY_YM"))) && "OK".equals(l.get("RESULT")));
		String to = String.join(", ", mailConf.to(MailConfService.TAX));
		// 참조: 정해 둔 주소 + (켜 두면) 보내는 사람 본인. 받는 주소와 겹치면 뺀다
		java.util.Set<String> ccs = new java.util.LinkedHashSet<>();
		// ⚙ 보내는 메일 설정의 참조도 함께(12/2 사용자: 모든 메일 설정에 참조)
		for (String a : (str(cc.get("CC")) + "," + str(mailConf.accountInfo(MailConfService.TAX).get("CC"))).split("\\s*,\\s*")) {
			ccs.add(a.trim());
		}
		if ("Y".equals(cc.get("CC_SELF"))) {
			Map<String, Object> q = new HashMap<>();
			q.put("EMPLY_ID", loginId);
			ccs.add(str(mapper.selectEmplyEmail(q)).trim());
		}
		ccs.removeIf(a -> !EMAIL.matcher(a).matches() || Arrays.asList(to.split(", ")).contains(a));
		out.put("TO", to);
		out.put("CC", String.join(", ", ccs));
		out.put("SUBJECT", (sent ? "[정정] " : "") + fill(tax == null || str(tax.get("SUBJECT")).isEmpty() ? TAX_SUBJECT : str(tax.get("SUBJECT")), v, false));
		out.put("BODY", body);
		out.put("FILE", taxFileName(ym));
		out.put("IN_CNT", in.size());
		out.put("OUT_CNT", left.size());
		out.put("EXCLUDED", excluded);
		out.put("NOTE", note);
		out.put("AUTO_NOTE", auto);
		out.put("sections", TaxExcel.view(lines, RrnCipher::mask)); // 탭의 「목록」: 엑셀 그 달 시트와 같은 줄(주민번호 뒷자리 가림)
		out.put("COUNT", lines.size());
		out.put("CLOSED", payroll.closed(ym));
		out.put("SENT", sent);
		return out;
	}

	public Map<String, Object> taxConf() {
		Map<String, Object> c = mapper.selectTaxConf(), out = new HashMap<>();
		c = c == null ? new HashMap<>() : c;
		out.putAll(taxCc());
		Map<String, Object> mail = mailConf.accountInfo(MailConfService.TAX);
		out.put("TO_ADDR", String.join(", ", mailConf.to(MailConfService.TAX))); // 받는 주소는 메일 설정에서 정한다
		out.put("ACC_NM", mail.get("ACC_NM"));
		out.put("SUBJECT", str(c.get("SUBJECT")).isEmpty() ? TAX_SUBJECT : c.get("SUBJECT"));
		out.put("BODY", str(c.get("BODY")).isEmpty() ? TAX_BODY : c.get("BODY"));
		out.put("REG_DT", c.get("REG_DT"));
		out.put("DEFAULT_SUBJECT", TAX_SUBJECT);
		out.put("DEFAULT_BODY", TAX_BODY);
		out.put("VARS", TAX_VARS);
		out.put("FROM_NM", mail.get("FROM_NM"));
		out.put("FROM_ADDR", mail.get("FROM_ADDR"));
		out.put("CONTACT", mail.get("CONTACT"));
		out.put("ready", "Y".equals(mail.get("VERIFIED_YN")));
		out.put("logs", mapper.selectTaxLogs());
		return out;
	}

	/**
	 * 문구·참조와 그 달 특이사항(note 가 null 이면 그대로 둔다)을 저장한다. 받는 주소는 메일 설정에서 정하고, 이력 SUMMARY 에 저장할 때의 받는 주소를 남긴다.
	 */
	public void saveTaxConf(String subject, String body, String cc, boolean ccSelf, String ym, String note, String toList, String loginId) {
		if (toList != null) mailConf.saveTo(MailConfService.TAX, toList, loginId); // 받는 주소(탭의 메일 설정에서 고친다). null 이면 그대로
		String to = String.join(", ", mailConf.to(MailConfService.TAX)), s = str(subject).trim(), b = clean(str(body));
		List<String> ccs = new ArrayList<>();
		for (String a : str(cc).split("[,;\\s]+")) {
			if (!a.isEmpty()) {
				require(EMAIL.matcher(a).matches(), "참조 주소를 확인해 주세요: " + a);
				ccs.add(a);
			}
		}
		String ccText = String.join(", ", ccs), self = ccSelf ? "Y" : "N";
		require(ccText.length() <= 1000, "참조 주소가 너무 많습니다.");
		require(note == null || note.length() <= 5000, "특이사항은 5000자까지 적을 수 있습니다.");
		require(!s.isEmpty() && s.length() <= 300, "제목을 1~300자로 입력해 주세요.");
		require(!b.replaceAll("(?s)<[^>]*>|&nbsp;|\\s", "").isEmpty() && b.length() <= 200000, "메일 내용을 입력해 주세요.");
		for (String text : new String[] { s, b }) {
			Matcher m = VAR.matcher(text);
			while (m.find()) {
				require(TAX_VARS.contains(m.group(1)), "쓸 수 없는 값입니다: {" + m.group(1) + "}. 넣을 수 있는 값은 " + TAX_VARS + " 입니다.");
			}
		}
		hist("TAX", to.isEmpty() ? "-" : to, s, b, loginId);
		Map<String, Object> now = taxCc();
		if (!ccText.equals(now.get("CC")) || !self.equals(now.get("CC_SELF"))) {
			hist("TAXCC", self, "", ccText, loginId);
		}
		if (note != null) {
			java.time.YearMonth.parse(ym);
			hist("TAXNOTE", ym, "", note.trim(), loginId);
		}
	}

	/**
	 * 미리보기와 같은 메일을 보낸다. 마감된 달만. 결과는 발송 이력(CHANNEL TAX)에 남기고, 실패하면 이유를 오류로 돌려준다.
	 * testTo 가 있으면 시험 발송: 그 주소로만(참조 없이, 제목 앞 [테스트]) 보내고 마감 전이어도 되며 이력에 남기지 않는다.
	 */
	public String sendTax(String ym, String testTo, String baseUrl, String loginId, java.util.function.Predicate<Object> hide) throws IOException {
		boolean test = !str(testTo).trim().isEmpty();
		require(test || payroll.closed(ym), "마감된 달만 보낼 수 있습니다. 급여관리에서 먼저 마감해 주세요(내려받기·시험 발송은 언제든 됩니다).");
		require("Y".equals(conf(MailConfService.TAX).get("VERIFIED_YN")), NOT_VERIFIED);
		return sendDoc(MailConfService.TAX, ym, testTo, taxPreview(ym, loginId, hide), taxFileName(ym), taxExcel(ym, hide), baseUrl, loginId);
	}

	/**
	 * 자료 메일(세무서 자료·P4H 원천세) 공통 보내기: 미리보기(pv 의 TO·CC·SUBJECT·BODY)와 같은 메일에 엑셀을 붙인다. 결과는 발송 이력(CHANNEL = 메일 코드).
	 * testTo 가 있으면 시험 발송: 그 주소로만(참조·숨은 참조 없이, 제목 앞 [테스트]) 보내고 이력에 남기지 않는다.
	 */
	private String sendDoc(String use, String ym, String testTo, Map<String, Object> pv, String fileName, byte[] xlsx, String baseUrl, String loginId) {
		boolean test = !str(testTo).trim().isEmpty();
		String to = test ? testTo.trim() : str(pv.get("TO")), cc = test ? "" : str(pv.get("CC")), error = null;
		require(!test || EMAIL.matcher(to).matches(), "시험으로 받을 메일 주소를 확인해 주세요.");
		require(!to.isEmpty(), "받는 주소가 없습니다. 메일 설정 탭에서 넣어 주세요.");
		try {
			MailConfService.Mail m = mailConf.create(use, true);
			m.h.setTo(to.split("\\s*,\\s*"));
			// 미리보기의 참조로 통째로 바꾼다. 시험 발송은 적은 주소로만
			m.h.setCc(cc.isEmpty() ? new String[0] : cc.split("\\s*,\\s*"));
			if (test) {
				m.h.setBcc(new String[0]);
			}
			m.h.setSubject((test ? "[테스트] " : "") + pv.get("SUBJECT"));
			m.h.setText(str(pv.get("BODY")).replaceAll("(?i)(src|href)=\"/(?!/)", "$1=\"" + Matcher.quoteReplacement(baseUrl) + "/"), true);
			m.h.addAttachment(fileName, new ByteArrayResource(xlsx));
			mailConf.send(m);
		} catch (IllegalArgumentException e) {
			error = e.getMessage();
		} catch (Exception e) {
			error = reason(e);
		}
		if (test) {
			require(error == null, error);
			return to;
		}
		to += cc.isEmpty() ? "" : " (참조 " + cc + ")";
		Map<String, Object> log = new HashMap<>();
		log.put("YM", ym);
		log.put("STAFF_SQ", 0);
		log.put("CHANNEL", use);
		log.put("TO_ADDR", to.substring(0, Math.min(200, to.length())));
		log.put("RESULT", error == null ? "OK" : "FAIL");
		log.put("ERROR_MSG", error == null ? null : error.substring(0, Math.min(300, error.length())));
		log.put("EMPLY_ID", loginId);
		mapper.insertLog(log);
		require(error == null, error);
		return to;
	}

	/** 급여 담당자만 쓰는 칸이지만, 메일로 나가므로 스크립트·폼·이벤트 속성은 걸러 낸다 */
	static String clean(String html) {
		return html.replaceAll("(?is)<(script|iframe|object|embed|form|style)\\b[^>]*>.*?</\\1\\s*>", "")
				.replaceAll("(?is)<(script|iframe|object|embed|form|input|link|meta|style)\\b[^>]*>", "")
				.replaceAll("(?i)\\son\\w+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)", "")
				.replaceAll("(?i)javascript\\s*:", "");
	}

	private void hist(String kind, String summary, String subject, String body, String loginId) {
		Map<String, Object> q = new HashMap<>();
		q.put("KIND_CD", kind);
		q.put("SUMMARY", summary.substring(0, Math.min(500, summary.length())));
		q.put("SUBJECT", subject);
		q.put("BODY", body);
		q.put("EMPLY_ID", loginId);
		mapper.insertConfHist(q);
	}

	private static String str(Object v) {
		return Objects.toString(v, "");
	}

	private static void require(boolean ok, String message) {
		if (!ok) {
			throw new IllegalArgumentException(message);
		}
	}
}
