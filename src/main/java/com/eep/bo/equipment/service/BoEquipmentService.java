package com.eep.bo.equipment.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.eep.bo.batch.service.GoogleDriveApi;
import com.eep.bo.my.DriveConfService;
import com.eep.bo.staff.service.StaffDriveService;
import com.eep.bo.system.service.MailConfService;
import com.eep.mapper.BoEquipmentMapper;
import com.eep.mapper.BoStaffMapper;

/** 장비대장, 대여·반납, 전수조사, 대여증서. 직원 화면의 본인 확인은 FoEquipmentController 가 세션으로 한다 */
@Service
public class BoEquipmentService {

	private static final Map<String, String> TYPES = new HashMap<>();
	static {
		TYPES.put("NB", "노트북");
		TYPES.put("MT", "모니터");
		TYPES.put("DT", "데스크탑");
		TYPES.put("MU", "마우스");
		TYPES.put("KB", "키보드");
	}
	// 컬럼명이 SQL 에 그대로 들어가므로 허용 목록으로만 받는다
	private static final Set<String> FIELDS = new HashSet<>(Arrays.asList("EQP_NO", "BRAND_NM", "MODEL_NM", "SERIAL_NO", "CPU_SPEC", "MEM_SPEC", "SSD_SPEC", "HDD_SPEC", "LAN_YN", "ETC_TXT", "LOCATION_NM", "AUDIT_EXCL_YN"));
	private static final Set<String> RENT_FIELDS = new HashSet<>(Arrays.asList("HOLDER_NM", "START_DT", "END_DT", "PURPOSE_NM", "PROJECT_NM", "HANDOVER_NM", "REVIEW_DONE_YN"));
	private static final Pattern IMAGE = Pattern.compile("^data:image/(png|jpeg);base64,[A-Za-z0-9+/=]+$");
	private static final long MAX_FILE = 20L * 1024 * 1024;
	private static final int MAX_IMAGE = 700 * 1024;

	/** 기존 장비대여증서 양식의 법령 인용과 동의 문구 원문 */
	static final String LAW_TEXT = "형법 [시행 2010.10.16] [법률 제10259호, 2010. 4.15, 일부개정]\n"
			+ "제366조(재물손괴등) 타인의 재물, 문서 또는 전자기록등 특수매체기록을 손괴 또는 은닉 기타 방법으로 기 효용을 해한 자는 3년이하의 징역 또는 700만원 이하의 벌금에 처한다. <개정 1995.12.29>\n"
			+ "제371조(미수범) 제366조, 제367조와 제369조의 미수범은 처벌한다\n"
			+ "민법 [시행 2009. 8. 9] [법률 제9650호, 2009. 5. 8, 일부개정]\n"
			+ "제750조 (불법행위의 내용) 고의 또는 과실로 인한 위법행위로 타인에게 손해를 가한 자는 그 손해를 배상할 책임이 있다. 에 의거하여 준수한다.\n\n"
			+ "상기인은(는) 이에스티로부터 장비를 대여 받았음을 증명하며 대여금은 무상으로 하나,\n"
			+ "대여 기간 동안 개인의 부주의로 인한 파손 및 손상에 대해 수리비를 책임져야 함에 동의 합니다.";

	@Autowired
	private BoEquipmentMapper mapper;
	@Autowired
	private BoStaffMapper staffMapper;
	@Autowired
	private GoogleDriveApi drive;
	@Autowired
	private StaffDriveService staffDrive;
	@Autowired
	private DriveConfService driveConf;
	@Autowired
	private MailConfService mailConf;

	private TransactionTemplate tx;

	@Autowired
	public void setDataSource(@Qualifier("dataSource") DataSource ds) { // dataSourceSpied 와 2개라 이름을 지정해야 기동된다
		tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
	}

	// ── 장비대장 ──

	public Map<String, Object> list() {
		Map<String, Object> out = new HashMap<>();
		out.put("list", mapper.selectEquipmentList());
		List<Map<String, Object>> staff = mapper.selectStaffOptions();
		for (Map<String, Object> s : staff) s.put("GENDER", gender((String) s.remove("RRN_ENC")));	// 같은 이름 구분용, 주민번호는 내보내지 않음
		out.put("staff", staff);
		out.put("seal", mapper.selectSeal() != null);
		return out;
	}

	/** 주민번호 7번째 자리: 홀수 남, 짝수 여. 없거나 풀리지 않으면 null */
	static String gender(String stored) {
		if (stored == null || stored.isEmpty()) return null;
		try {
			String d = (common.util.RrnCipher.isEncrypted(stored) ? common.util.RrnCipher.decrypt(stored) : stored).replaceAll("[^0-9]", "");
			return d.length() < 7 ? null : (d.charAt(6) - '0') % 2 == 1 ? "남" : "여";
		} catch (RuntimeException e) {
			return null;
		}
	}

	public Map<String, Object> card(Object eqpSq) {
		Map<String, Object> p = one("EQP_SQ", eqpSq), out = new HashMap<>();
		out.put("rents", mapper.selectRentList(p));
		out.put("files", mapper.selectFileList(p));
		out.put("audits", mapper.selectEqpAudits(p)); // 달마다 전수조사 응답·특이사항
		return out;
	}

	public void saveField(Map<String, Object> param) {
		String field = str(param, "FIELD");
		if (!FIELDS.contains(field)) throw new IllegalArgumentException("이 항목은 고칠 수 없습니다.");
		if ("EQP_NO".equals(field)) {
			param.put("VALUE", normalizeNo(str(param, "VALUE")));
			if (str(param, "VALUE").isEmpty()) throw new IllegalArgumentException("장비번호를 입력해 주세요.");
		}
		mapper.updateEquipmentField(param);
	}

	public Object insert(Map<String, Object> param) {
		if (!TYPES.containsKey(str(param, "TYPE_CD"))) throw new IllegalArgumentException("장비 구분을 골라 주세요.");
		String no = normalizeNo(str(param, "EQP_NO"));
		if (no.isEmpty()) throw new IllegalArgumentException("장비번호를 입력해 주세요.");
		param.put("EQP_NO", no);
		mapper.insertEquipment(param);
		return param.get("EQP_SQ");
	}

	public void delete(Object eqpSq) {
		if (mapper.deleteEquipment(one("EQP_SQ", eqpSq)) == 0) throw new IllegalArgumentException("대여이력이 있는 장비는 삭제할 수 없습니다.");
	}

	public String suggestNo(String type) {
		if (!TYPES.containsKey(type)) return "";
		return suggestNo(type, mapper.selectActiveNos(one("TYPE_CD", type)));
	}

	/** 보유 장비가 쓰지 않는 가장 작은 번호. 폐기·분실 장비의 번호도 다시 쓴다 */
	static String suggestNo(String type, List<String> active) {
		Set<Integer> used = new HashSet<>();
		Pattern p = Pattern.compile("-" + type + "-(\\d+)$");
		for (String no : active) {
			Matcher m = p.matcher(no);
			if (m.find()) used.add(Integer.parseInt(m.group(1)));
		}
		int n = 1;
		while (used.contains(n)) n++;
		return String.format("ESTSW-EQPMNT-%s-%03d", type, n);
	}

	static String normalizeNo(String no) {
		return no.trim().replace('_', '-').replace('–', '-').replace('—', '-').replaceAll("\\s", "").toUpperCase();
	}

	// ── 대여·반납 ──

	/** @return RENT_GROUP 과 GUEST(본인 로그인으로 서명할 수 없는 사용자) */
	public Map<String, Object> rent(Map<String, Object> param) {
		List<String> eqps = ids(str(param, "EQP_SQS"));
		if (eqps.isEmpty()) throw new IllegalArgumentException("대여할 장비를 골라 주세요.");
		date(str(param, "START_DT"), "대여일");
		// 대여는 직원에게만 한다(퇴사자도 지난 대여 기록용으로 허용, 12/8). 교육실·서버용처럼 사람이 아닌 곳은 보관 위치로 둔다
		if (str(param, "STAFF_SQ").isEmpty()) throw new IllegalArgumentException("직원을 골라 주세요.");
		Map<String, Object> staff = staffMapper.selectStaffOne(one("STAFF_SQ", param.get("STAFF_SQ")));
		if (staff == null) throw new IllegalArgumentException("직원을 찾지 못했습니다.");
		param.put("HOLDER_NM", staff.get("STAFF_NM"));
		boolean guest = staff.get("EMPLY_ID") == null;
		String group = UUID.randomUUID().toString();
		param.put("RENT_GROUP", group);
		tx.execute(status -> {
			for (String eqp : eqps) {
				param.put("EQP_SQ", eqp);
				if (mapper.updateEquipmentRented(param) != 1) throw new IllegalArgumentException("보관중이 아닌 장비가 있어 대여하지 못했습니다. 목록을 새로고침해 주세요.");
				mapper.insertRent(param);
			}
			return null;
		});
		Map<String, Object> out = one("RENT_GROUP", group);
		out.put("GUEST", guest);
		return out;
	}

	public void returnRents(Map<String, Object> param) {
		List<String> rents = ids(str(param, "RENT_SQS"));
		if (rents.isEmpty()) throw new IllegalArgumentException("반납할 장비를 골라 주세요.");
		date(str(param, "END_DT"), "반납일");
		String issue = str(param, "ISSUE").trim();
		param.put("CONTENT", issue);
		tx.execute(status -> {
			for (String rent : rents) {
				param.put("RENT_SQ", rent);
				if (mapper.closeRent(param) != 1) throw new IllegalArgumentException("이미 반납됐거나 반납일이 대여일보다 빠른 장비가 있습니다.");
				mapper.updateEquipmentReturned(param);
				if (!issue.isEmpty()) mapper.insertIssueByRent(param);
			}
			return null;
		});
	}

	public void dispose(Map<String, Object> param) {
		String to = str(param, "STATUS_CD");
		if (!"DISPOSED".equals(to) && !"LOST".equals(to)) throw new IllegalArgumentException("처리 구분이 올바르지 않습니다.");
		date(str(param, "DISPOSE_DT"), "처리일");
		param.put("FROM", "LOST".equals(to) ? Arrays.asList("STOCK", "RENT") : Arrays.asList("STOCK"));
		tx.execute(status -> {
			if (mapper.updateEquipmentDisposed(param) != 1) throw new IllegalArgumentException("폐기하려면 먼저 반납 처리해 주세요.");
			mapper.closeRentByEquipment(param);
			return null;
		});
	}

	public void saveRentField(Map<String, Object> param) {
		String field = str(param, "FIELD"), val = str(param, "VALUE").trim();
		if (!RENT_FIELDS.contains(field)) throw new IllegalArgumentException("이 항목은 고칠 수 없습니다.");
		if ("HOLDER_NM".equals(field) && val.isEmpty()) throw new IllegalArgumentException("사용자를 입력해 주세요.");
		if ("REVIEW_DONE_YN".equals(field) && !"Y".equals(val)) throw new IllegalArgumentException("확정 값이 올바르지 않습니다.");
		if (field.endsWith("_DT") && !val.isEmpty()) date(val, "날짜");
		// 12/10 사용자 규칙: 대여자는 직원 중에서만(회사에 두는 장비는 반납 처리로 보관 위치)
		boolean holder = "HOLDER_NM".equals(field);
		if (holder && !str(param, "STAFF_SQ").trim().matches("\\d+")) throw new IllegalArgumentException("대여자는 직원 목록에서 골라 주세요. 회사에 두는 장비는 반납 처리로 보관 위치를 적어 주세요.");
		mapper.updateRentField(param);
		if (holder) mapper.updateRentStaff(param);
	}

	/** 전수조사에서 장비 메모로 남긴다 */
	public void addIssue(Map<String, Object> param) {
		if (str(param, "CONTENT").trim().isEmpty()) throw new IllegalArgumentException("메모 내용을 입력해 주세요.");
		mapper.insertIssue(param);
	}

	public List<Map<String, Object>> staffEquipment(Object staffSq) {
		return mapper.selectStaffEquipment(one("STAFF_SQ", staffSq));
	}

	// ── 첨부 ──

	public void uploadFile(Object eqpSq, String doc, String name, String mime, byte[] data, String loginId) {
		if (!"RECEIPT".equals(doc) && !"ETC".equals(doc)) throw new IllegalArgumentException("첨부 종류가 올바르지 않습니다.");
		Map<String, Object> file = upload(name, mime, data, driveConf.get("EQUIP", "RECEIPT".equals(doc) ? "RECEIPT" : "ETC"));
		Map<String, Object> p = one("EQP_SQ", eqpSq);
		p.put("DOC_CD", doc);
		p.put("FILE_ID", file.get("id"));
		p.put("FILE_NM", file.get("name"));
		p.put("WEB_LINK", file.get("webViewLink"));
		p.put("UPDT_EMPLY_ID", loginId);
		mapper.insertFile(p);
	}

	public void deleteFile(Map<String, Object> param) {
		mapper.deleteFile(param);
	}

	/** 요청한 관리자의 내 연동 드라이브로 올린다. 폴더·이름은 장비대장 ⚙(DriveConfService EQUIP) */
	private Map<String, Object> upload(String name, String mime, byte[] data, String sub) {
		if (data == null || data.length == 0) throw new IllegalArgumentException("파일이 비어 있습니다.");
		if (data.length > MAX_FILE) throw new IllegalArgumentException("20MB 이하 파일만 올릴 수 있습니다.");
		String token = staffDrive.token(), rootName = driveConf.get("EQUIP", "ROOT"), parent;
		if (com.eep.bo.my.DriveConfService.isFolderId(rootName)) {
			parent = rootName; // ⚙ 에서 폴더를 직접 고른 경우
		} else {
			List<Map<String, Object>> roots = drive.search("mimeType = '" + GoogleDriveApi.FOLDER + "' and trashed = false and name = '" + rootName.replace("\\", "\\\\").replace("'", "\\'") + "'", token);
			if (roots.isEmpty()) throw new IllegalArgumentException("내 연동 드라이브 계정에서 '" + rootName + "' 폴더를 찾지 못했습니다. 장비대장 ⚙ 드라이브 설정에서 최상위 폴더를 골라 주세요.");
			parent = (String) roots.get(0).get("id");
		}
		// 하위 폴더도 ⚙ 에서 직접 골랐으면 그 폴더, 이름이면 최상위 아래에서 찾고 없으면 만든다
		String folder = com.eep.bo.my.DriveConfService.isFolderId(sub) ? sub : drive.childFolderId(parent, sub, token);
		if (folder == null) folder = drive.createFolder(sub, parent, token);
		String original = name == null || name.isEmpty() ? "file" : name;
		int dot = original.lastIndexOf('.');
		Map<String, String> v = new java.util.HashMap<>();
		v.put("원래이름", dot > 0 ? original.substring(0, dot) : original);
		v.put("올린날짜", java.time.LocalDate.now().toString().replace("-", ""));
		String stored = DriveConfService.render(driveConf.get("EQUIP", "FILE"), v);
		stored = (stored.isEmpty() ? v.get("원래이름") : stored) + (dot > 0 ? original.substring(dot) : "");
		return drive.upload(stored, mime == null || mime.isEmpty() ? "application/octet-stream" : mime, data, folder, token);
	}

	// ── 전수조사 ──

	public List<Map<String, Object>> audits() {
		return mapper.selectAuditList();
	}

	public Object createAudit(String ym, String loginId) {
		if (!ym.matches("\\d{4}-(0[1-9]|1[0-2])")) throw new IllegalArgumentException("조사 월을 골라 주세요.");
		if (mapper.selectOpenAudit() != null) throw new IllegalArgumentException("진행 중인 회차를 먼저 마감해 주세요.");
		Map<String, Object> p = one("AUDIT_YM", ym);
		p.put("UPDT_EMPLY_ID", loginId);
		tx.execute(status -> {
			mapper.insertAudit(p);
			mapper.insertAuditDetail(p);
			return null;
		});
		return p.get("AUDIT_SQ");
	}

	public List<Map<String, Object>> auditDetail(Object auditSq) {
		Map<String, Object> p = one("AUDIT_SQ", auditSq);
		// 진행 중 회차면 회차를 만든 뒤 생긴 대여·반납·사용자 변경을 먼저 반영(마감 회차는 두 문장 모두 건드리지 않음)
		mapper.insertAuditMissing(p);
		mapper.updateAuditHolders(p);
		return mapper.selectAuditDetail(p);
	}

	public List<Map<String, Object>> auditExcl() {
		return mapper.selectAuditExcl();
	}

	public void saveAuditResult(Map<String, Object> param) {
		checkResult(str(param, "RESULT_CD"), true);
		if (mapper.updateAuditResult(param) != 1) throw new IllegalArgumentException("마감된 회차는 고칠 수 없습니다.");
	}

	/** @return 바뀐 대수 */
	public int saveAuditResults(int auditSq, String result, int[] eqpSqs, String loginId) {
		checkResult(result, true);
		if (eqpSqs == null || eqpSqs.length == 0) throw new IllegalArgumentException("결과를 바꿀 장비를 골라 주세요.");
		if (eqpSqs.length > 1000) throw new IllegalArgumentException("한 번에 1000대까지 바꿀 수 있습니다.");
		Map<String, Object> p = one("AUDIT_SQ", auditSq);
		p.put("RESULT_CD", result);
		p.put("EQP_SQS", eqpSqs);
		p.put("UPDT_EMPLY_ID", loginId);
		int n = mapper.updateAuditResults(p);
		if (n == 0) throw new IllegalArgumentException("마감된 회차는 고칠 수 없습니다.");
		return n;
	}

	public void closeAudit(Object auditSq) {
		Map<String, Object> p = one("AUDIT_SQ", auditSq);
		tx.execute(status -> {
			if (mapper.closeAudit(p) != 1) throw new IllegalArgumentException("이미 마감된 회차입니다.");
			mapper.updateLastCheck(p);
			return null;
		});
	}

	private static void checkResult(String result, boolean allowNone) {
		if (!"OK".equals(result) && !"BAD".equals(result) && !"LOST".equals(result) && !(allowNone && "NONE".equals(result))) throw new IllegalArgumentException("결과 값이 올바르지 않습니다.");
	}

	// ── 전수조사 메일 링크: 대여자마다 로그인 없이 그 사람 장비만 응답·제출하는 링크(연구일지 승인 메일과 같은 방식) ──

	public static final String MAIL_AUDIT = "EQP_AUDIT";
	private static final java.security.SecureRandom RANDOM = new java.security.SecureRandom();

	/** @param again true 면 제출 안 한 사람 모두(새 링크로 다시), false 면 아직 안 받은 사람만. @return SENT 보낸 수, FAIL 못 보낸 사람(이유) */
	public Map<String, Object> sendAuditMails(int auditSq, boolean again, String staff) {
		Map<String, Object> a = mapper.selectAuditOne(one("AUDIT_SQ", auditSq));
		if (a == null || !"OPEN".equals(a.get("STATUS_CD"))) throw new IllegalArgumentException("진행 중인 회차만 메일을 보낼 수 있습니다.");
		// staff(쉼표 목록)가 오면 확인창에 보인 그 사람들에게만(이미 받았어도 새 링크로)
		java.util.Set<String> only = staff == null || staff.trim().isEmpty() ? null : new java.util.HashSet<>(java.util.Arrays.asList(staff.split("\\s*,\\s*")));
		int sent = 0;
		List<String> fail = new ArrayList<>();
		for (Map<String, Object> t : mapper.selectAuditTargets(one("AUDIT_SQ", auditSq))) {
			if (t.get("SUBMIT_DT") != null) continue;
			if (only != null ? !only.contains(String.valueOf(t.get("STAFF_SQ"))) : !again && t.get("SEND_DT") != null) continue;
			String who = str(t, "HOLDER_NM"), addr = str(t, "ADDR");
			if (addr.isEmpty()) { fail.add(who + "(메일 주소 없음)"); continue; }
			try {
				String token = newToken();
				Map<String, Object> p = one("AUDIT_SQ", auditSq);
				p.put("STAFF_SQ", t.get("STAFF_SQ"));
				p.put("TOKEN_HASH", com.eep.bo.lab.service.BoLabService.hash(token));
				p.put("MAIL_ADDR", addr);
				MailConfService.Mail m = auditMail(a, t, addr, token, "");
				mapper.saveAuditLink(p); // 메일이 닿기 전에 링크가 살아 있어야 한다. 실패하면 발송일은 남기지 않는다
				mailConf.send(m);
				mapper.markAuditLinkSent(p);
				sent++;
			} catch (IllegalArgumentException e) {
				fail.add(who + "(" + e.getMessage() + ")");
			} catch (RuntimeException | javax.mail.MessagingException e) {
				System.out.println("EQP_AUDIT_MAIL_ERROR staff=" + t.get("STAFF_SQ") + " " + e.getClass().getSimpleName());
				fail.add(who + "(" + e.getClass().getSimpleName() + ")");
			}
		}
		Map<String, Object> out = one("SENT", sent);
		out.put("FAIL", fail);
		return out;
	}

	private MailConfService.Mail auditMail(Map<String, Object> audit, Map<String, Object> target, String addr, String token, String prefix) throws javax.mail.MessagingException {
		MailConfService.Mail m = mailConf.create(MAIL_AUDIT, false);
		m.h.setTo(addr);
		m.h.setSubject(prefix + "[이에스티소프트] " + audit.get("AUDIT_YM") + " 장비 전수조사 - 장비 확인 후 제출해 주세요");
		m.h.setText(auditMailHtml(str(target, "HOLDER_NM"), str(audit, "AUDIT_YM"), str(target, "CNT"), com.eep.bo.lab.service.BoLabService.SITE + "/equipment/audit.do?t=" + token), true);
		return m;
	}

	private static String newToken() {
		byte[] raw = new byte[32];
		RANDOM.nextBytes(raw);
		return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
	}

	// shortcut: 시험 링크는 메모리에만 둬서 서버 재시작(배포) 때 끝난다. 여러 서버로 늘리면 표로 옮긴다
	private final Map<String, Object[]> tests = new java.util.concurrent.ConcurrentHashMap<>();
	private static final long TEST_MILLIS = 24L * 60 * 60 * 1000;

	/** 시험 메일을 받을 로그인한 관리자 메일(인사카드 개인 → 회사 → 계정 메일) */
	public String loginMail(String loginId) {
		String addr = mapper.selectLoginMail(one("EMPLY_ID", loginId));
		if (addr == null || addr.isEmpty()) throw new IllegalArgumentException("내 계정에 메일 주소가 없습니다. 계정 관리나 인사카드에서 메일을 넣어 주세요.");
		return addr;
	}

	/** 고른 대여자에게 갈 메일을 로그인한 관리자 메일로 [테스트] 보낸다. 실제 링크·발송·제출 기록은 그대로. @return 받은 주소 */
	public String sendAuditTest(int auditSq, int staffSq, String loginId) throws javax.mail.MessagingException {
		Map<String, Object> a = mapper.selectAuditOne(one("AUDIT_SQ", auditSq));
		if (a == null || !"OPEN".equals(a.get("STATUS_CD"))) throw new IllegalArgumentException("진행 중인 회차만 시험할 수 있습니다.");
		Map<String, Object> target = null;
		for (Map<String, Object> t : mapper.selectAuditTargets(one("AUDIT_SQ", auditSq))) if (str(t, "STAFF_SQ").equals(String.valueOf(staffSq))) target = t;
		if (target == null) throw new IllegalArgumentException("이 회차의 대여자가 아닙니다.");
		String addr = loginMail(loginId);
		String token = newToken();
		long now = System.currentTimeMillis();
		tests.values().removeIf(v -> (long) v[2] < now);
		tests.put(com.eep.bo.lab.service.BoLabService.hash(token), new Object[] { auditSq, staffSq, now + TEST_MILLIS });
		mailConf.send(auditMail(a, target, addr, token, "[테스트] "));
		return addr;
	}

	static String auditMailHtml(String who, String ym, String cnt, String url) {
		return "<div style=\"font-family:'Malgun Gothic',sans-serif;font-size:14px;line-height:1.7;color:#222\">"
				+ esc(who) + " 님, 회사에서 빌려 간 장비 <b>" + esc(cnt) + "대</b>를 확인해 주세요.<br>장비마다 이상 여부를 고르고 제출하면 끝납니다.<br><br>"
				+ "<a href=\"" + esc(url) + "\" style=\"display:inline-block;background:#0b6e8a;color:#fff;padding:10px 20px;border-radius:6px;text-decoration:none;font-weight:bold\">"
				+ esc(ym) + " 장비 확인하러 가기</a><br><br>"
				+ "<span style=\"color:#888;font-size:12px\">이 링크는 본인 전용이며 회차가 마감되면 쓸 수 없습니다. 메일을 다시 받으면 가장 최근 메일의 링크를 써 주세요.</span></div>";
	}

	private static String esc(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}

	/** 실제 링크, 없으면 하루 안의 시험 링크(TEST=Y, 그 사람 이름·회차 상태는 지금 값) */
	private Map<String, Object> auditLink(String token) {
		if (token == null || token.isEmpty() || token.length() > 100) return null;
		String hash = com.eep.bo.lab.service.BoLabService.hash(token);
		Map<String, Object> link = mapper.selectAuditLink(one("TOKEN_HASH", hash));
		Object[] t = tests.get(hash);
		if (link != null || t == null || (long) t[2] < System.currentTimeMillis()) return link;
		Map<String, Object> a = mapper.selectAuditOne(one("AUDIT_SQ", t[0]));
		if (a == null) return null;
		a.put("STAFF_SQ", t[1]);
		for (Map<String, Object> x : mapper.selectAuditTargets(one("AUDIT_SQ", t[0]))) if (str(x, "STAFF_SQ").equals(String.valueOf(t[1]))) a.put("STAFF_NM", x.get("HOLDER_NM"));
		a.put("TEST", "Y");
		return a;
	}

	/** 메일 링크 화면 내용. 쓸 수 없는 링크면 ERROR 만 담는다 */
	public Map<String, Object> auditLinkView(String token) {
		Map<String, Object> link = auditLink(token), out = new HashMap<>();
		if (link == null) out.put("ERROR", "잘못된 링크이거나, 메일을 다시 받아 예전 링크가 끝났습니다. 가장 최근에 받은 메일의 링크를 열어 주세요.");
		else if (!"OPEN".equals(link.get("STATUS_CD"))) out.put("ERROR", link.get("AUDIT_YM") + " 전수조사가 마감되었습니다.");
		else {
			out.put("ym", link.get("AUDIT_YM"));
			out.put("name", link.get("STAFF_NM"));
			out.put("submitted", link.get("SUBMIT_DT"));
			out.put("rows", mapper.selectAuditLinkRows(link));
			out.put("types", TYPES);
			out.put("test", "Y".equals(link.get("TEST")));
		}
		return out;
	}

	/** 링크에서 제출. 그 사람 장비 전부의 결과가 와야 하고, 고장·분실은 특이사항이 있어야 한다 */
	public String auditLinkSubmit(String token, List<Map<String, Object>> items) {
		Map<String, Object> link = auditLink(token);
		if (link == null || !"OPEN".equals(link.get("STATUS_CD"))) throw new IllegalArgumentException("제출할 수 없는 링크입니다. 회차가 마감되었거나 새 메일이 발송되었습니다.");
		Set<String> mine = new HashSet<>(), got = new HashSet<>();
		for (Map<String, Object> r : mapper.selectAuditLinkRows(link)) mine.add(str(r, "EQP_SQ"));
		for (Map<String, Object> i : items) {
			checkResult(str(i, "RESULT_CD"), false);
			String note = str(i, "NOTE").trim();
			if (!"OK".equals(i.get("RESULT_CD")) && note.isEmpty()) throw new IllegalArgumentException("고장·분실을 고른 장비는 특이사항을 적어 주세요.");
			if (note.length() > 1000) throw new IllegalArgumentException("특이사항은 1000자까지 적을 수 있습니다.");
			got.add(str(i, "EQP_SQ"));
		}
		if (!got.equals(mine) || items.size() != mine.size()) throw new IllegalArgumentException("모든 장비의 상태를 골라 주세요. 목록이 바뀌었다면 새로고침해 주세요.");
		if ("Y".equals(link.get("TEST"))) return "TEST"; // 시험 링크는 검사까지만 하고 저장하지 않는다
		tx.execute(status -> {
			for (Map<String, Object> i : items) {
				Map<String, Object> p = new HashMap<>(link);
				p.put("EQP_SQ", i.get("EQP_SQ"));
				p.put("RESULT_CD", i.get("RESULT_CD"));
				p.put("NOTE", str(i, "NOTE").trim());
				p.put("CHECK_EMPLY_ID", link.get("EMPLY_ID"));
				if (mapper.updateAuditByLink(p) != 1) throw new IllegalArgumentException("회차가 마감되어 제출하지 못했습니다.");
			}
			mapper.submitAuditLink(link);
			return null;
		});
		return "OK";
	}

	// ── 대여증서 ──

	/** 서명 전에는 현재 정보로, 서명 뒤에는 서명 시점의 내용으로 보여 준다 */
	public Map<String, Object> certificate(String group) {
		List<Map<String, Object>> rows = groupRows(group);
		Map<String, Object> out = new HashMap<>(), sign = mapper.selectSign(one("RENT_GROUP", group));
		out.put("group", group);
		out.put("holder", rows.get(0).get("HOLDER_NM"));
		out.put("guest", rows.get(0).get("EMPLY_ID") == null);
		out.put("staffSq", rows.get(0).get("STAFF_SQ"));
		out.put("seal", mapper.selectSeal());
		out.put("sign", sign);
		String doc = sign == null ? null : (String) sign.get("DOC_TEXT");
		out.put("pages", doc != null ? Arrays.asList(doc.split("\f")) : certificatePages(rows, LocalDate.now()));
		return out;
	}

	static List<String> certificatePages(List<Map<String, Object>> rows, LocalDate today) {
		List<String> pages = new ArrayList<>();
		for (Map<String, Object> r : rows) {
			pages.add("∎성명 : " + str(r, "HOLDER_NM") + "\n∎연락처 : " + str(r, "PHONE") + "\n∎대여 장비 항목 : " + TYPES.getOrDefault(str(r, "TYPE_CD"), str(r, "TYPE_CD"))
					+ "\n∎사내 장비 관리번호 : " + str(r, "EQP_NO") + "\n∎Product number : " + str(r, "MODEL_NM") + "\n∎serial number : " + str(r, "SERIAL_NO")
					+ "\n∎대여일 : " + str(r, "START_DT") + "\n\n" + LAW_TEXT + "\n\n" + today.getYear() + "년 " + today.getMonthValue() + "월 " + today.getDayOfMonth() + "일");
		}
		return pages;
	}

	public void sign(String group, String image, String signerId, String kind, String ip) {
		if (!validImage(image, true)) throw new IllegalArgumentException("서명을 입력해 주세요.");
		Map<String, Object> p = one("RENT_GROUP", group);
		p.put("SIGN_TP", "SCREEN");
		p.put("DOC_TEXT", String.join("\f", certificatePages(groupRows(group), LocalDate.now())));
		p.put("SIGN_IMG", image);
		p.put("SIGNER_ID", signerId);
		p.put("SIGNER_KIND", kind);
		p.put("SIGN_IP", ip);
		mapper.insertSign(p);
	}

	public void uploadSigned(String group, String name, String mime, byte[] data, String loginId, String ip) {
		groupRows(group);
		Map<String, Object> file = upload(name, mime, data, driveConf.get("EQUIP", "SIGN"));
		Map<String, Object> p = one("RENT_GROUP", group);
		p.put("SIGN_TP", "UPLOAD");
		p.put("FILE_ID", file.get("id"));
		p.put("FILE_NM", file.get("name"));
		p.put("WEB_LINK", file.get("webViewLink"));
		p.put("SIGNER_ID", loginId);
		p.put("SIGNER_KIND", "GUEST");
		p.put("SIGN_IP", ip);
		mapper.insertSign(p);
	}

	public void saveSeal(String image, String loginId) {
		if (!validImage(image, false)) throw new IllegalArgumentException("500KB 이하의 PNG 또는 JPG 직인 이미지를 올려 주세요.");
		Map<String, Object> p = one("SEAL_IMG", image);
		p.put("UPDT_EMPLY_ID", loginId);
		mapper.saveSeal(p);
	}

	/** data URL 이 화면에 그대로 들어가므로 형식을 엄격히 본다 */
	static boolean validImage(String image, boolean pngOnly) {
		return image != null && image.length() <= MAX_IMAGE && IMAGE.matcher(image).matches() && (!pngOnly || image.startsWith("data:image/png;"));
	}

	private List<Map<String, Object>> groupRows(String group) {
		List<Map<String, Object>> rows = mapper.selectGroupRents(one("RENT_GROUP", group));
		if (rows.isEmpty()) throw new IllegalArgumentException("대여 건을 찾지 못했습니다.");
		return rows;
	}

	// ── 직원 화면 ──

	public Map<String, Object> staffByLogin(String loginId) {
		return loginId == null ? null : mapper.selectStaffByLogin(one("EMPLY_ID", loginId));
	}

	public List<Map<String, Object>> myRents(Object staffSq) {
		return mapper.selectMyRents(one("STAFF_SQ", staffSq));
	}

	/** 미응답 장비 수 + 서명 대기 묶음 수 */
	public int pending(Object staffSq) {
		int count = 0;
		Set<Object> groups = new LinkedHashSet<>();
		for (Map<String, Object> r : myRents(staffSq)) {
			if ("NONE".equals(r.get("RESULT_CD"))) count++;
			if ("Y".equals(r.get("SIGN_WAIT"))) groups.add(r.get("RENT_GROUP"));
		}
		return count + groups.size();
	}

	public void respond(Map<String, Object> param) {
		checkResult(str(param, "RESULT_CD"), false);
		if (!"OK".equals(param.get("RESULT_CD")) && str(param, "NOTE").trim().isEmpty()) throw new IllegalArgumentException("문제 내용을 입력해 주세요.");
		if (mapper.updateAuditSelf(param) != 1) throw new IllegalArgumentException("지금 응답할 수 있는 장비가 아닙니다.");
	}

	public boolean ownsGroup(String group, Object staffSq) {
		for (Map<String, Object> r : groupRows(group)) {
			if (r.get("STAFF_SQ") == null || !String.valueOf(r.get("STAFF_SQ")).equals(String.valueOf(staffSq))) return false;
		}
		return true;
	}

	// ── 공통 ──

	private static List<String> ids(String csv) {
		List<String> out = new ArrayList<>();
		for (String s : csv.split(",")) {
			if (s.trim().matches("\\d+")) out.add(s.trim());
		}
		return out;
	}

	private static void date(String val, String label) {
		try {
			LocalDate.parse(val);
		} catch (Exception e) {
			throw new IllegalArgumentException(label + "을(를) yyyy-MM-dd 형식으로 입력해 주세요.");
		}
	}

	private static Map<String, Object> one(String k, Object v) {
		Map<String, Object> m = new HashMap<>();
		m.put(k, v);
		return m;
	}

	private static String str(Map<String, Object> m, String k) {
		Object v = m.get(k);
		return v == null ? "" : v.toString();
	}
}
