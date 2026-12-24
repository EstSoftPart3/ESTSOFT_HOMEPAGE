package com.eep.bo.hr.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.util.HtmlUtils;

import com.eep.bo.batch.service.GoogleDriveApi;
import com.eep.bo.batch.service.ResumeParser;
import com.eep.bo.staff.service.StaffCareerPdf;
import com.eep.bo.staff.service.StaffCareerWord;
import com.eep.bo.hr.dao.BoHrDao;
import com.eep.bo.staff.service.BoStaffService;
import com.eep.mapper.BoEquipmentMapper;
import com.eep.mapper.BoHrMapper;
import com.eep.mapper.BoStaffMapper;

@Service
public class BoHrServiceImpl implements BoHrService {

	private static final List<String> STATUS_CODES = Arrays.asList("ING", "END", "DROP");
	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
	private static final List<String> SKILL_COLS = Arrays.asList("SK_JSP", "SK_THYMELEAF", "SK_VUE", "SK_REACT", "SK_NODE_FE",
			"SK_SPRING", "SK_JAVA", "SK_NODE_BE", "SK_NEXACRO", "SK_WEBSQUARE", "SK_EXBUILDER");
	private static final List<String> SKILL_VALS = Arrays.asList("", "상", "중", "하");
	private static final List<String> WEEK_CODES = Arrays.asList("1", "2", "3", "OVER");
	// 목록에서 바로 고칠 수 있는 글자 칸. 코드·날짜 칸은 각 저장 메서드에서 따로 검사한다
	private static final List<String> INTV_TEXT_FIELDS = Arrays.asList("APLY_NM", "INTV_TM", "PHONE", "JOIN_DT");
	private static final List<String> TRAINEE_TEXT_FIELDS = Arrays.asList("TRN_NM", "AGE", "INTERVIEW_AVAIL");
	// 항목별 코드 그룹. 비어 있거나 파라미터가 없으면 값 없음으로 저장한다
	private static final String[][] INTV_CODES = { { "GENDER", "HR_GENDER" }, { "APLY_ROUTE", "HR_ROUTE" }, { "ATTEND_ST", "HR_ATTEND" },
			{ "RESULT_ST", "HR_RESULT" }, { "NOTICE_ST", "HR_NOTICE" }, { "JOIN_ST", "HR_JOIN" }, { "LOCAL_YN", "HR_LOCAL" }, { "LANG", "HR_LANG" }, { "HIRE_CD", "HR_HIRE" } };
	private static final String[][] TRAINEE_CODES = { { "LEAVE_NOTE", "HR_LEAVE" }, { "GENDER", "HR_GENDER" }, { "INTERVIEW_YN", "HR_INTERVIEW" },
			{ "LOCAL_YN", "HR_LOCAL" }, { "EARLY_YN", "HR_OXT" }, { "SPECIAL_YN", "HR_OXT" }, { "LANG", "HR_LANG" } };

	@Autowired
	private BoHrDao BoHrDao;
	@Autowired
	private BoHrMapper hrMapper;
	@Autowired
	private BoStaffMapper staffMapper;
	@Autowired
	private BoEquipmentMapper eqpMapper;
	@Autowired
	private BoStaffService staffService;
	@Autowired
	private com.eep.bo.staff.service.StaffDriveService staffDrive;
	@Autowired
	private com.eep.bo.batch.service.BoBatchService batchService;

	@Autowired
	private com.eep.bo.staff.service.StaffCareerService careerService;

	private TransactionTemplate tx;
	private org.springframework.jdbc.core.JdbcTemplate jdbc;

	@Autowired
	public void setDataSource(@Qualifier("dataSource") DataSource ds) { // dataSourceSpied 와 2개라 이름을 지정해야 기동된다
		tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
		jdbc = new org.springframework.jdbc.core.JdbcTemplate(ds);
	}

	@Override
	public List<Map<String, Object>> CodeList() {
		return BoHrDao.CodeList();
	}

	@Override
	public List<Map<String, Object>> IntvList() {
		return BoHrDao.IntvList();
	}

	@Override
	public void IntvSave(Map<String, Object> param) {
		require(param, "APLY_NM", "이름을 입력해 주세요.");
		checkDate(param, "INTV_DT", "면접일자");
		checkCodes(param, INTV_CODES);
		// 추천·소개가 아니면 숨겨진 칸에 남은 추천자명을 저장하지 않는다
		if (!"REFERRAL".equals(param.get("APLY_ROUTE"))) {
			param.put("REFERRER", null);
		}
		if (str(param, "INTV_SQ").isEmpty()) {
			BoHrDao.IntvInsert(param);
		} else {
			Map<String, Object> before = hrMapper.selectIntvResume(param);
			BoHrDao.IntvUpdate(param);
			moveResume(before, param.get("INTV_DT"), param);
		}
	}

	@Override
	public Map<String, Object> ReadResume(byte[] pdf, String fileName) {
		// 원문과 파일은 남기지 않고 칸 값만 돌려준다
		if (!ResumeParser.isPdf(pdf)) {
			try {
				return ResumeParser.parseProfile(wordText(pdf, new StringBuilder()), fileName);
			} catch (Exception e) {
				throw new IllegalArgumentException("워드 파일을 읽지 못했습니다. .docx 형식인지 확인해 주세요.");
			}
		}
		try (PDDocument doc = PDDocument.load(pdf)) {
			PDFTextStripper stripper = new PDFTextStripper();
			stripper.setSortByPosition(true);
			String text = stripper.getText(doc), kind = ResumeParser.kindOf(fileName, text);
			Map<String, Object> row = "PROFILE".equals(kind) ? ResumeParser.parseProfile(text, fileName) : ResumeParser.parseAny(text, fileName);
			row.put("KIND", kind);
			return row;
		} catch (InvalidPasswordException e) {
			throw new IllegalArgumentException("암호가 걸린 PDF입니다. 암호를 해제한 뒤 다시 끌어 놓아 주세요.");
		} catch (java.io.IOException e) {
			throw new IllegalArgumentException("PDF를 읽지 못했습니다. 파일이 손상되지 않았는지 확인해 주세요.");
		}
	}

	@Override
	public void IntvResumeSave(Object intvSq, String kind, String fileName, byte[] pdf) {
		Map<String, Object> row = intvResume(intvSq);
		if (!hasText(row.get("INTV_DT"))) {
			throw new IllegalArgumentException("면접일자가 없어 파일을 올릴 폴더를 정할 수 없습니다.");
		}
		row.put("INTV_SQ", intvSq);
		if ("PROFILE".equals(kind)) { // 이력서 찾기(GoogleDriveApi.resumePdf)가 「프로필」 이 든 이름을 건너뛴다
			String id = batchService.saveResume((String) row.get("INTV_DT"), (String) row.get("APLY_NM"), fileName.startsWith("프로필") ? fileName : "프로필_" + fileName, pdf);
			jdbc.update("UPDATE TB_EEP_HR_INTV_M SET PROFILE_FILE_ID = ? WHERE INTV_SQ = ?", id, intvSq);
			return;
		}
		if ("PORTFOLIO".equals(kind)) {
			// 같은 이름 폴더에 두므로 이력서 찾기(GoogleDriveApi.resumePdf)가 건너뛰게 이름 앞에 표시한다
			String name = fileName.startsWith(GoogleDriveApi.PORTFOLIO_PREFIX) ? fileName : GoogleDriveApi.PORTFOLIO_PREFIX + "_" + fileName;
			row.put("PORTFOLIO_FILE_ID", batchService.saveResume((String) row.get("INTV_DT"), (String) row.get("APLY_NM"), name, pdf));
			hrMapper.updateIntvPortfolio(row);
			return;
		}
		row.put("RESUME_FILE_ID", batchService.saveResume((String) row.get("INTV_DT"), (String) row.get("APLY_NM"), fileName, pdf));
		hrMapper.updateIntvResume(row);
	}

	@Override
	public byte[] IntvResumeFile(Object intvSq, String kind) {
		return docFile(intvSq, kind, com.common.upload.Upload.MAX_BYTES);
	}

	/** 서버 메모리가 모자라지 않게 막은 큰 파일 */
	private static class TooBig extends IllegalArgumentException {
		private static final long serialVersionUID = 1L;

		TooBig(long max) {
			super("파일이 " + max / 1024 / 1024 + "MB 를 넘어 여기서 열 수 없습니다. 드라이브의 면접자 폴더에서 열어 주세요.");
		}
	}

	private byte[] docFile(Object intvSq, String kind, long max) {
		Map<String, Object> row = intvResume(intvSq);
		String fileId = (String) row.get(kind + "_FILE_ID");
		if (hasText(fileId) && batchService.fileSize(fileId) > max) throw new TooBig(max);
		if ("PORTFOLIO".equals(kind) || "PROFILE".equals(kind)) {
			// 포트폴리오·프로필은 올린 파일만 본다(폴더에서 찾지 않는다)
			String id = (String) row.get(kind + "_FILE_ID");
			return hasText(id) ? batchService.resumeFile(id, null, null) : null;
		}
		return batchService.resumeFile((String) row.get("RESUME_FILE_ID"), (String) row.get("INTV_DT"), (String) row.get("APLY_NM"));
	}

	@Override
	public Map<String, Object> IntvDocText(Object intvSq, String kind) {
		Map<String, Object> out = new HashMap<>();
		byte[] b;
		try {
			b = docFile(intvSq, kind, com.eep.bo.batch.service.GoogleDriveApi.MAX_PDF_BYTES);
		} catch (TooBig e) { // 큰 포트폴리오 하나 때문에 이력서로 채우는 것까지 막지 않는다
			out.put("text", "");
			out.put("unread", ("PORTFOLIO".equals(kind) ? "포트폴리오" : "PROFILE".equals(kind) ? "프로필" : "이력서") + ": " + e.getMessage());
			return out;
		}
		if (b == null) return out;
		boolean pdf = ResumeParser.isPdf(b), profile = "PROFILE".equals(kind);
		String text;
		try {
			if (pdf) {
				text = pdfText(b);
			} else { // 워드는 브라우저가 못 보여 주므로 문단·표만 간단한 html 로
				StringBuilder h = new StringBuilder();
				text = wordText(b, h);
				out.put("html", h.toString());
			}
		} catch (Exception e) {
			throw new IllegalArgumentException("파일 내용을 읽지 못했습니다.");
		}
		Map<String, Object> cv = ResumeParser.details(text);
		if (profile) {
			try {
				List<Map<String, Object>> prjs = profilePrjs(profileRows(b));
				if (!prjs.isEmpty()) cv.put("PRJS", prjs);
			} catch (Exception e) {
				log.warn("프로필 수행이력 표를 읽지 못함: {}", e.getClass().getSimpleName()); // 글에서 찾은 것만 쓴다
			}
		} else if ("RESUME".equals(kind)) cv.putAll(ResumeParser.parse(text));
		out.put("cv", cv);
		boolean exp = !jdbc.queryForList("SELECT 1 FROM TB_EEP_HR_INTV_M WHERE INTV_SQ = ? AND HIRE_CD = 'EXP'", intvSq).isEmpty();
		List<String> unread = ResumeParser.unread(kind, exp, text, cv);
		if (!unread.isEmpty()) out.put("unread", unreadDoc(intvSq, kind, unread));
		out.put("pdf", pdf);
		out.put("text", text.length() > 200000 ? text.substring(0, 200000) : text);
		return out;
	}

	/** 못 읽은 것을 피드백에 등록하고(스캔한 그림은 빼고) 화면에 보일 글을 돌려준다 */
	private static String unreadDoc(Object intvSq, String kind, List<String> unread) {
		String doc = "PROFILE".equals(kind) ? "프로필" : "이력서", what = String.join(", ", unread);
		return doc + "에서 못 읽음: " + what + "." + (!unread.contains(ResumeParser.SCAN) && com.eep.bo.feedback.FormReport.report("면접 " + doc, what, "/admin/hr/openInterviewList.do?INTV_SQ=" + intvSq) ? com.eep.bo.feedback.FormReport.NOTE : "");
	}

	private static String pdfText(byte[] b) throws java.io.IOException {
		try (PDDocument doc = PDDocument.load(b)) {
			PDFTextStripper st = new PDFTextStripper();
			st.setSortByPosition(true);
			return st.getText(doc);
		}
	}

	/** 워드의 문단·표를 글(칸은 탭)로 돌려주고, 같은 내용을 h 에 이스케이프한 html 로 담는다 */
	private static String wordText(byte[] b, StringBuilder h) throws java.io.IOException {
		StringBuilder t = new StringBuilder();
		try (org.apache.poi.xwpf.usermodel.XWPFDocument doc = new org.apache.poi.xwpf.usermodel.XWPFDocument(new java.io.ByteArrayInputStream(b))) {
			for (org.apache.poi.xwpf.usermodel.IBodyElement e : doc.getBodyElements()) {
				if (e instanceof org.apache.poi.xwpf.usermodel.XWPFParagraph) {
					String s = ((org.apache.poi.xwpf.usermodel.XWPFParagraph) e).getText();
					if (hasText(s)) { t.append(s).append('\n'); h.append("<p>").append(HtmlUtils.htmlEscape(s)).append("</p>"); }
				} else if (e instanceof org.apache.poi.xwpf.usermodel.XWPFTable) {
					wordTable((org.apache.poi.xwpf.usermodel.XWPFTable) e, t, h);

				}
			}
		}
		return t.toString();
	}

	/** 표를 글(칸은 탭)과 html 로. 가로(gridSpan)·세로(vMerge)로 합친 칸은 colspan·rowspan 으로 원본 모양대로 그린다 */
	static void wordTable(org.apache.poi.xwpf.usermodel.XWPFTable table, StringBuilder t, StringBuilder h) {
		List<org.apache.poi.xwpf.usermodel.XWPFTableRow> rows = table.getRows();
		List<Map<Integer, Integer>> merged = new java.util.ArrayList<>(); // 줄마다 {칸 시작 자리: 위 칸에 이어짐 1, 세로 합침 시작 2, 그 밖 0}
		for (org.apache.poi.xwpf.usermodel.XWPFTableRow r : rows) {
			Map<Integer, Integer> m = new HashMap<>();
			int col = 0;
			for (org.apache.poi.xwpf.usermodel.XWPFTableCell c : r.getTableCells()) {
				org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr p = c.getCTTc().getTcPr();
				boolean v = p != null && p.getVMerge() != null;
				m.put(col, !v ? 0 : p.getVMerge().getVal() == org.openxmlformats.schemas.wordprocessingml.x2006.main.STMerge.RESTART ? 2 : 1);
				col += span(p);
			}
			merged.add(m);
		}
		h.append("<table>");
		for (int i = 0; i < rows.size(); i++) {
			h.append("<tr>");
			int col = 0;
			for (org.apache.poi.xwpf.usermodel.XWPFTableCell c : rows.get(i).getTableCells()) {
				StringBuilder s = new StringBuilder();
				for (org.apache.poi.xwpf.usermodel.XWPFParagraph p : c.getParagraphs()) s.append(s.length() > 0 ? "\n" : "").append(p.getText());
				t.append(s.toString().replaceAll("\\s*\n\\s*", " ")).append('\t');
				int cs = span(c.getCTTc().getTcPr()), rs = 1, state = merged.get(i).get(col);
				if (state == 2) while (i + rs < rows.size() && Integer.valueOf(1).equals(merged.get(i + rs).get(col))) rs++;
				if (state != 1) {
					h.append("<td").append(cs > 1 ? " colspan=\"" + cs + "\"" : "").append(rs > 1 ? " rowspan=\"" + rs + "\"" : "").append('>')
							.append(HtmlUtils.htmlEscape(s.toString().trim()).replace("\n", "<br>")).append("</td>");
				}
				col += cs;
			}
			t.append('\n');
			h.append("</tr>");
		}
		h.append("</table>");
	}

	private static int span(org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr p) {
		return p == null || p.getGridSpan() == null ? 1 : Math.max(1, p.getGridSpan().getVal().intValue());
	}

	/** 프로필(워드·PDF)의 SKILL INVENTORY 표. 워드에 그 표가 없으면 회사 경력 표로 대신한다 */
	private static List<Map<String, Object>> profileRows(byte[] b) throws java.io.IOException {
		if (ResumeParser.isPdf(b)) return StaffCareerPdf.parse(b);
		List<Map<String, Object>> rows = StaffCareerWord.parse(new java.io.ByteArrayInputStream(b));
		return rows.isEmpty() ? StaffCareerWord.parseJobs(new java.io.ByteArrayInputStream(b)) : rows;
	}

	/** 면접결과 「주요 프로젝트」 에 넣을 최근 순 {NM, FROM, TO, TEXT, SK}. TEXT 는 화면이 칩 낱말을 찾는 글, SK 는 표의 기술 칸(선택지에 없으면 화면이 추가한다) */
	static List<Map<String, Object>> profilePrjs(List<Map<String, Object>> rows) {
		List<Map<String, Object>> sorted = new java.util.ArrayList<>(rows), out = new java.util.ArrayList<>();
		sorted.sort((a, b) -> String.valueOf(b.get("START_YM")).compareTo(String.valueOf(a.get("START_YM"))));
		for (Map<String, Object> r : sorted.subList(0, Math.min(ResumeParser.MAX_PRJS, sorted.size()))) {
			Map<String, Object> p = new HashMap<>();
			p.put("NM", r.get("PRJ_NM"));
			p.put("FROM", r.get("START_YM"));
			p.put("TO", r.get("END_YM")); // 비면 진행중
			p.put("TEXT", join(r.values()));
			Map<String, Object> sk = new HashMap<>();
			String[][] cols = { { "LANG", "LANG_NM" }, { "DB", "DBMS_NM" }, { "FW", "FRAMEWORK_NM" }, { "SP", "TOOL_NM" }, { "OS", "OS_NM" } };
			for (String[] c : cols) if (hasText(r.get(c[1]))) sk.put(c[0], r.get(c[1]));
			p.put("SK", sk);
			out.add(p);
		}
		return out;
	}

	private Map<String, Object> intvResume(Object intvSq) {
		Map<String, Object> p = new HashMap<>();
		p.put("INTV_SQ", intvSq);
		Map<String, Object> row = hrMapper.selectIntvResume(p);
		if (row == null) {
			throw new IllegalArgumentException("면접자를 찾을 수 없습니다.");
		}
		return row;
	}

	private static boolean hasText(Object v) {
		return v != null && !v.toString().trim().isEmpty();
	}

	@Override
	public void IntvDelete(Map<String, Object> param) {
		Map<String, Object> row = hrMapper.selectIntvResume(param);
		BoHrDao.IntvDelete(param);
		// 드라이브 이력서는 휴지통으로. 같은 날·같은 이름 면접자가 남아 있으면 그 사람 것이므로 둔다. 실패해도 삭제는 그대로, 안내만 한다
		if (row == null || hrMapper.countIntvSameDay(row) > 0) return;
		try {
			if (batchService.trashResume((String) row.get("RESUME_FILE_ID"), (String) row.get("INTV_DT"), (String) row.get("APLY_NM")) != null) {
				param.put("DRIVE_NOTE", "드라이브의 이력서 폴더를 휴지통으로 보냈습니다(30일 안에 되살릴 수 있음).");
			}
		} catch (Exception e) {
			param.put("DRIVE_NOTE", "면접자는 삭제했지만 드라이브 이력서는 지우지 못했습니다. 드라이브에서 직접 지워 주세요.");
		}
	}

	@Override
	public boolean TraineeFromIntv(Map<String, Object> param) {
		boolean ok = tx.execute(s -> {
			if (BoHrDao.TraineeFromIntv(param) == 0) return false;
			staffMapper.insertWaitFromTrainee(param); // 교육진행중으로 들어오므로 대기 카드를 만든다(INTV_SQ 로 찾음)
			return true;
		});
		// 드라이브 '1. 대기자 관리/(0000.00.00) 이름'. 실패해도 등록은 그대로, 안내 문구만 돌려준다
		if (ok) param.put("DRIVE_NOTE", staffDrive.traineeCreated(hrMapper.selectPersonName(param)));
		return ok;
	}

	@Override
	public boolean WaitFromIntv(Map<String, Object> param) {
		String same = str(param, "SAME_SQ");
		if (!"NEW".equals(same)) {
			List<Map<String, Object>> rows = staffMapper.selectSameWait(param);
			if (same.isEmpty() && !rows.isEmpty()) throw new SameWait(rows);
			if (!same.isEmpty() && rows.stream().noneMatch(r -> same.equals(String.valueOf(r.get("STAFF_SQ"))))) {
				throw new IllegalArgumentException("그사이 대기자나 면접자 정보가 바뀌었습니다. 화면을 새로 읽고 다시 등록해 주세요.");
			}
		}
		boolean link = !same.isEmpty() && !"NEW".equals(same);
		if ((link ? staffMapper.linkWaitToIntv(param) : staffMapper.insertWaitFromIntv(param)) == 0) return false;
		// 교육생과 같은 '1. 대기자 관리/(0000.00.00) 이름' 폴더. 직원으로 등록할 때 그 폴더를 이어 쓴다
		String drive = staffDrive.traineeCreated(hrMapper.selectPersonName(param));
		String filled = fillWaitCard(param);
		param.put("DRIVE_NOTE", String.join(" ", Arrays.asList(drive == null ? "" : drive, filled)).trim());
		return true;
	}

	// ── 미등록 합격자(직원관리·투입현황 알림) ── 최근 3개월, 입사 거절·취소·무응답은 뺀다(2026-12-17 사용자 결정)
	private static final String NOT_DECLINED = " AND IFNULL(I.JOIN_ST, '') NOT IN ('REJECT', 'JOIN_CANCEL', 'NO_REPLY')";
	private static final String ROUTE_NM = "(SELECT D.COMN_DTL_CD_NM FROM TB_EEP_COMN_CD_M C JOIN TB_EEP_COMN_DTL_CD_S D ON D.COMN_CD_SQ = C.COMN_CD_SQ"
			+ " WHERE C.COMN_CD = 'HR_ROUTE' AND D.COMN_DTL_CD = I.APLY_ROUTE AND D.DEL_YN = 'N' LIMIT 1)";
	private static final String MISSING_COLS = " DATE_FORMAT(I.INTV_DT, '%Y-%m-%d') AS INTV_DT, I.INTV_TM, I.APLY_TARGET, " + ROUTE_NM + " AS ROUTE_NM, I.REFERRER, I.CAREER, I.STATION, I.PHONE, I.INTV_NOTE,"
			+ " IF(I.RESUME_FILE_ID IS NOT NULL, 'Y', 'N') AS RESUME_YN, IF(I.PROFILE_FILE_ID IS NOT NULL, 'Y', 'N') AS PROFILE_YN";

	/** 손으로 만든 직원·대기자 카드는 면접·교육생 연결이 비어 있어, 이름+휴대폰(숫자만)이 같으면 이미 등록된 것으로 본다(2026-12-17 사용자 결정) */
	private static String notStaff(String nm, String phone) {
		return " AND NOT EXISTS (SELECT 1 FROM TB_EEP_HR_STAFF_M S2 WHERE S2.STAFF_NM = " + nm + " AND S2.PHONE <> ''"
				+ " AND REGEXP_REPLACE(S2.PHONE, '[^0-9]', '') = REGEXP_REPLACE(" + phone + ", '[^0-9]', ''))";
	}

	/**
	 * KIND: EXP_WAIT(경력 합격 → 대기자), NEW_TRN(신입 합격 → 교육생), TRN_WAIT(교육 완료 → 대기자). SQ 는 앞 둘은 면접자 번호, 셋째는 교육생 번호.
	 * from·to 는 'yyyy-MM'(그 달 포함), 비거나 틀리면 이번 달. 면접은 면접일, 교육 완료는 상태를 바꾼 때(UPDT_DT)로 본다(2026-12-17 사용자 결정)
	 */
	@Override
	public List<Map<String, Object>> MissingList(String from, String to) {
		java.time.YearMonth now = java.time.YearMonth.now(), f = ym(from, now), t = ym(to, now);
		if (t.isBefore(f)) { java.time.YearMonth x = f; f = t; t = x; }
		String a = f.atDay(1).toString(), b = t.plusMonths(1).atDay(1).toString();
		return jdbc.queryForList(
				"SELECT 'EXP_WAIT' AS KIND, I.INTV_SQ AS SQ, I.APLY_NM AS NM, I.HIRE_CD," + MISSING_COLS + " FROM TB_EEP_HR_INTV_M I"
				+ " WHERE I.RESULT_ST = 'PASS' AND I.HIRE_CD = 'EXP' AND I.INTV_DT >= ? AND I.INTV_DT < ?" + NOT_DECLINED
				+ " AND NOT EXISTS (SELECT 1 FROM TB_EEP_HR_STAFF_M S WHERE S.INTV_SQ = I.INTV_SQ)" + notStaff("I.APLY_NM", "I.PHONE")
				+ " UNION ALL SELECT 'NEW_TRN', I.INTV_SQ, I.APLY_NM, I.HIRE_CD," + MISSING_COLS + " FROM TB_EEP_HR_INTV_M I"
				+ " WHERE I.RESULT_ST = 'PASS' AND I.HIRE_CD = 'NEW' AND I.INTV_DT >= ? AND I.INTV_DT < ?" + NOT_DECLINED
				+ " AND NOT EXISTS (SELECT 1 FROM TB_EEP_HR_TRAINEE_M T WHERE T.INTV_SQ = I.INTV_SQ)"
				+ " AND NOT EXISTS (SELECT 1 FROM TB_EEP_HR_STAFF_M S WHERE S.INTV_SQ = I.INTV_SQ)" + notStaff("I.APLY_NM", "I.PHONE")
				+ " UNION ALL SELECT 'TRN_WAIT', T.TRN_SQ, T.TRN_NM, 'NEW'," + MISSING_COLS + " FROM TB_EEP_HR_TRAINEE_M T LEFT JOIN TB_EEP_HR_INTV_M I ON I.INTV_SQ = T.INTV_SQ"
				+ " WHERE T.STATUS_CD = 'END' AND T.UPDT_DT >= ? AND T.UPDT_DT < ?"
				+ " AND NOT EXISTS (SELECT 1 FROM TB_EEP_HR_STAFF_M S WHERE S.TRN_SQ = T.TRN_SQ)"
				// 교육생 표엔 휴대폰이 없어 연결된 면접, 없으면 이름·성별·나이가 같은 면접의 휴대폰을 쓴다
				+ notStaff("T.TRN_NM", "COALESCE(NULLIF(I.PHONE, ''), (SELECT I2.PHONE FROM TB_EEP_HR_INTV_M I2 WHERE I2.APLY_NM = T.TRN_NM"
						+ " AND I2.GENDER = T.GENDER AND I2.AGE = T.AGE AND I2.PHONE <> '' ORDER BY I2.INTV_DT DESC LIMIT 1))")
				+ " ORDER BY INTV_DT DESC", a, b, a, b, a, b);
	}

	private static java.time.YearMonth ym(String s, java.time.YearMonth def) {
		try { return s == null || s.isEmpty() ? def : java.time.YearMonth.parse(s); } catch (java.time.format.DateTimeParseException e) { return def; }
	}

	@Override
	public String MissingRegister(String kind, Object sq, String same, String loginId) {
		Map<String, Object> p = new HashMap<>();
		p.put("UPDT_EMPLY_ID", loginId);
		if ("EXP_WAIT".equals(kind) || "NEW_WAIT".equals(kind)) { // NEW_WAIT = 신입을 교육 없이 대기자로
			p.put("INTV_SQ", sq);
			p.put("SAME_SQ", same);
			if (!WaitFromIntv(p)) throw new IllegalArgumentException("이미 대기자나 교육생으로 등록된 면접자입니다.");
		} else if ("NEW_TRN".equals(kind)) {
			p.put("INTV_SQ", sq);
			if (!TraineeFromIntv(p)) throw new IllegalArgumentException("이미 교육생·대기자로 등록됐거나 신입이 아닌 면접자입니다.");
		} else if ("TRN_WAIT".equals(kind)) {
			p.put("TRN_SQ", sq);
			if (staffMapper.insertWaitFromTrainee(p) == 0) throw new IllegalArgumentException("이미 대기자로 등록된 교육생입니다.");
		} else {
			throw new IllegalArgumentException("알 수 없는 등록입니다.");
		}
		return (String) p.get("DRIVE_NOTE");
	}

	// ── 면접결과 기록(칩) ──
	// 키 → [공통코드 그룹 이름, 기본 예시...]. 공통코드 HR_INTV_<키> 로 만들고, 그 뒤로는 화면의 ＋·✎ 나 공통코드관리에서 고친다(2026-11-20 사용자 승인)
	static final Map<String, String[]> NOTE_CODES = new java.util.LinkedHashMap<>();
	static {
		NOTE_CODES.put("SCHED", new String[] { "면접결과 일정", "즉시 가능", "상시 가능", "2주 내", "1개월 내", "협의 필요" });
		NOTE_CODES.put("AREA", new String[] { "면접결과 출근 가능 지역", "홍대", "여의도", "중구·종로", "잠실", "강남", "마곡", "판교", "구로·가산", "상암", "전 지역" });
		NOTE_CODES.put("DOMAIN", new String[] { "면접결과 업무단", "이커머스", "그룹웨어", "금융", "공공", "제조", "물류", "통신", "의료", "교육" });
		NOTE_CODES.put("WORK", new String[] { "면접결과 업무 형태", "개발", "운영", "상관없음" });
		NOTE_CODES.put("POS", new String[] { "면접결과 포지션", "풀스택", "백엔드", "프론트엔드", "퍼블리셔", "DBA", "PM·PL" });
		NOTE_CODES.put("SCORE", new String[] { "면접결과 점수", "상", "중상", "중", "중하", "하" });
		NOTE_CODES.put("FE", new String[] { "면접결과 프론트", "JSP", "jQuery", "JavaScript", "Vue.js", "React", "Thymeleaf", "WebSquare", "Nexacro" });
		NOTE_CODES.put("BE", new String[] { "면접결과 백엔드", "Java", "Spring", "Spring Boot", "전자정부 F/W", "Node.js", "Python", "C#" });
		NOTE_CODES.put("DB", new String[] { "면접결과 DB", "Oracle", "MySQL", "MariaDB", "PostgreSQL", "MSSQL", "Tibero" });
		NOTE_CODES.put("FW", new String[] { "면접결과 프레임워크", "Spring", "Spring Boot", "전자정부 F/W", "MyBatis", "JPA" });
		NOTE_CODES.put("SP", new String[] { "면접결과 특수", "Linux", "Jenkins", "Git", "SVN", "AWS", "Docker", "Jennifer" });
		NOTE_CODES.put("GRADE", new String[] { "면접결과 지원등급", "초급", "중급", "고급", "특급" });
		NOTE_CODES.put("PERS", new String[] { "면접결과 성격", "밝음", "차분함", "성실해 보임", "자신감 있음", "말투 불친절", "자기주장 강함", "소극적" });
		NOTE_CODES.put("COMM", new String[] { "면접결과 소통", "원활", "보통", "아쉬움" });
		NOTE_CODES.put("AUTO", new String[] { "면접결과 자동지원", "예", "아니오" });
		NOTE_CODES.put("CERT", new String[] { "면접결과 정보처리기사", "정보처리기사", "정보처리산업기사", "없음" });
		NOTE_CODES.put("VERDICT", new String[] { "면접결과 추천도", "강력추천", "추천", "보통", "보류", "비추천" });
		NOTE_CODES.put("MAJOR", new String[] { "면접결과 전공", "전공", "유사 전공", "비전공" });
		NOTE_CODES.put("TRAIN", new String[] { "면접결과 교육 이수", "국비교육", "부트캠프", "학원", "독학", "없음" });
		NOTE_CODES.put("TECH", new String[] { "면접결과 기술 이해도", "상", "중상", "중", "중하", "하" });
		NOTE_CODES.put("WORKLV", new String[] { "면접결과 업무 이해도", "상", "중상", "중", "중하", "하" }); // 2026-12-21 사용자 요청
		NOTE_CODES.put("ATTI", new String[] { "면접결과 태도", "성실함", "적극적", "밝음", "차분함", "소극적", "산만함" });
		NOTE_CODES.put("WILL", new String[] { "면접결과 입사 의지", "높음", "보통", "낮음" });
		// 화면에 고정돼 있던 칩도 ＋·✎ 로 고치게 공통코드로(2026-12-14 사용자 승인)
		NOTE_CODES.put("COMMUTE", new String[] { "면접결과 출퇴근 최대", "30분", "1시간", "1시간 30분", "2시간 이상" });
		NOTE_CODES.put("MILITARY", new String[] { "면접결과 병역", "군필", "미필", "면제", "해당 없음" });
		NOTE_CODES.put("MARRIED", new String[] { "면접결과 결혼", "미혼", "기혼" });
		NOTE_CODES.put("CONTRACT", new String[] { "면접결과 희망 계약방식", "정규직", "계약직", "프리랜서(특고인)", "프리랜서(개인사업자)" }); // 2026-12-16 사용자 요청
		// 업무 도메인 2단계 세부(피드백 11, 진행 승인): 「위 칩 > 세부」 이름. 화면 ＋ 로 늘린다
		NOTE_CODES.put("DOMAIN2", new String[] { "면접결과 업무 도메인 세부", "금융 > 여신", "금융 > 수신", "금융 > 카드", "금융 > 보험", "금융 > 증권", "금융 > 차세대",
				"공공 > 행정", "공공 > 국방", "이커머스 > 주문·결제", "이커머스 > 정산", "물류 > WMS", "물류 > TMS", "통신 > 빌링", "의료 > EMR", "제조 > MES" });
	}
	private static final com.fasterxml.jackson.databind.ObjectMapper JSON = new com.fasterxml.jackson.databind.ObjectMapper();
	private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(BoHrServiceImpl.class);

	/** 면접 표에 프로필·면접결과 칸을 넣고 칩 공통코드를 만든다(2026-11-20 사용자 승인). 이미 있으면 그대로 */
	@javax.annotation.PostConstruct
	public void ensureSchema() {
		try {
			jdbc.execute("ALTER TABLE TB_EEP_HR_INTV_M ADD COLUMN IF NOT EXISTS PROFILE_FILE_ID VARCHAR(100) NULL COMMENT '프로필 워드 드라이브 파일 ID'");
			jdbc.execute("ALTER TABLE TB_EEP_HR_INTV_M ADD COLUMN IF NOT EXISTS INTV_NOTE TEXT NULL COMMENT '면접결과 기록 JSON'");
			// 학력 칸(피드백 19, 2026-12-21 사용자 승인)
			jdbc.execute("ALTER TABLE TB_EEP_HR_INTV_M ADD COLUMN IF NOT EXISTS EDU_MAJOR VARCHAR(200) NULL COMMENT '학과(전공)',"
					+ " ADD COLUMN IF NOT EXISTS EDU_ENTR_YR VARCHAR(20) NULL COMMENT '입학년도', ADD COLUMN IF NOT EXISTS EDU_GRAD_YR VARCHAR(20) NULL COMMENT '졸업년도'");
			for (String k : NOTE_CODES.keySet()) noteGroup(k);
			// 「종합」 → 「추천도」(2026-12-16 사용자 요청): 이미 있는 그룹에 강력추천을 맨 앞으로 한 번만 넣는다(나중에 빼면 다시 넣지 않음)
			int v = noteGroup("VERDICT");
			jdbc.update("UPDATE TB_EEP_COMN_CD_M SET COMN_CD_NM = '면접결과 추천도' WHERE COMN_CD_SQ = ? AND COMN_CD_NM = '면접결과 종합'", v);
			jdbc.update("INSERT INTO TB_EEP_COMN_DTL_CD_S (COMN_CD_SQ, COMN_DTL_CD, COMN_DTL_CD_NM, COMN_DTL_CD_ORD, REG_DT, USE_YN, DEL_YN)"
					+ " SELECT ?, '강력추천', '강력추천', 0, NOW(), 'Y', 'N' FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM TB_EEP_COMN_DTL_CD_S WHERE COMN_CD_SQ = ? AND COMN_DTL_CD_NM = '강력추천')", v, v);
		} catch (RuntimeException e) {
			log.error("면접결과 칸·코드 준비 실패: {}", e.getClass().getSimpleName());
		}
	}

	/** HR_INTV_<키> 그룹 번호. 없으면 만들고 기본 예시를 넣는다. 칩은 이름을 그대로 값으로 쓴다 */
	private int noteGroup(String kind) {
		String[] def = NOTE_CODES.get(kind);
		if (def == null) throw new IllegalArgumentException("알 수 없는 항목입니다.");
		String grp = "HR_INTV_" + kind;
		List<Integer> g = jdbc.queryForList("SELECT COMN_CD_SQ FROM TB_EEP_COMN_CD_M WHERE COMN_CD = ? AND DEL_YN = 'N'", Integer.class, grp);
		if (!g.isEmpty()) return g.get(0);
		jdbc.update("INSERT INTO TB_EEP_COMN_CD_M (COMN_CD, COMN_CD_NM, NOTE, REG_DT, USE_YN, DEL_YN) VALUES (?, ?, '면접관리 면접결과 기록', NOW(), 'Y', 'N')", grp, def[0]);
		int sq = jdbc.queryForObject("SELECT COMN_CD_SQ FROM TB_EEP_COMN_CD_M WHERE COMN_CD = ? AND DEL_YN = 'N'", Integer.class, grp);
		for (int i = 1; i < def.length; i++) jdbc.update("INSERT INTO TB_EEP_COMN_DTL_CD_S (COMN_CD_SQ, COMN_DTL_CD, COMN_DTL_CD_NM, COMN_DTL_CD_ORD, REG_DT, USE_YN, DEL_YN) VALUES (?, ?, ?, ?, NOW(), 'Y', 'N')", sq, def[i], def[i], i);
		return sq;
	}

	@Override
	public List<Map<String, Object>> IntvCodeSave(String kind, String act, String raw) {
		if ("AUTO".equals(act)) { // 자동입력: 「종류 탭 이름」 줄마다. 사람이 뺀 예시는 되살리지 않는다
			String[] rows = raw == null ? new String[0] : raw.split("\n");
			for (int i = 0; i < Math.min(rows.length, 300); i++) {
				String[] x = rows[i].split("\t");
				String nm = x.length < 2 ? "" : x[1].trim().replaceAll("\\s+", " ");
				if (nm.isEmpty() || nm.length() > 50 || !AUTO_KINDS.contains(x[0])) continue;
				int grp = noteGroup(x[0]);
				if (jdbc.queryForObject("SELECT COUNT(*) FROM TB_EEP_COMN_DTL_CD_S WHERE COMN_CD_SQ = ? AND COMN_DTL_CD_NM = ?", Integer.class, grp, nm) == 0) addCode(grp, nm);
			}
			return CodeList();
		}
		String n = raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
		if (n.isEmpty() || n.length() > 50) throw new IllegalArgumentException("이름은 1~50자로 넣어 주세요.");
		// 지방 가능은 교육생 관리와 같이 쓰는 HR_LOCAL(값 = 코드). 추가만 받고, 빼기는 공통코드관리에서
		boolean local = "LOCAL".equals(kind);
		if (local && "DEL".equals(act)) throw new IllegalArgumentException("지방 가능 예시는 교육생 관리와 같이 쓰므로 공통코드관리에서 빼 주세요.");
		int g = local ? jdbc.queryForObject("SELECT COMN_CD_SQ FROM TB_EEP_COMN_CD_M WHERE COMN_CD = 'HR_LOCAL' AND DEL_YN = 'N' LIMIT 1", Integer.class) : noteGroup(kind);
		if ("DEL".equals(act)) {
			jdbc.update("UPDATE TB_EEP_COMN_DTL_CD_S SET DEL_YN = 'Y', UPDT_DT = NOW() WHERE COMN_CD_SQ = ? AND DEL_YN = 'N' AND COMN_DTL_CD_NM = ?", g, n);
		} else if (jdbc.queryForObject("SELECT COUNT(*) FROM TB_EEP_COMN_DTL_CD_S WHERE COMN_CD_SQ = ? AND COMN_DTL_CD_NM = ? AND DEL_YN = 'N'", Integer.class, g, n) == 0) {
			addCode(g, n);
		}
		return CodeList();
	}

	private static final List<String> AUTO_KINDS = Arrays.asList("FE", "BE", "DB", "FW", "SP", "CERT");

	private void addCode(int g, String n) {
		jdbc.update("INSERT INTO TB_EEP_COMN_DTL_CD_S (COMN_CD_SQ, COMN_DTL_CD, COMN_DTL_CD_NM, COMN_DTL_CD_ORD, REG_DT, USE_YN, DEL_YN)"
				+ " SELECT ?, ?, ?, IFNULL(MAX(COMN_DTL_CD_ORD), 0) + 1, NOW(), 'Y', 'N' FROM TB_EEP_COMN_DTL_CD_S WHERE COMN_CD_SQ = ?", g, n, n, g);
	}

	@Override
	public void IntvNoteSave(Object intvSq, String note, String prev, String loginId) {
		String v = note == null || note.trim().isEmpty() || "{}".equals(note.trim()) ? null : note;
		if (v != null) {
			if (v.length() > 20000) throw new IllegalArgumentException("기록이 너무 깁니다. 메모를 줄여 주세요.");
			readNote(v); // JSON 이 아니면 저장하지 않는다
		}
		if (prev != null && jdbc.queryForList("SELECT 1 FROM TB_EEP_HR_INTV_M WHERE INTV_SQ = ? AND BINARY COALESCE(INTV_NOTE, '') = BINARY ?", intvSq, prev).isEmpty()) {
			throw new IllegalArgumentException("그사이 다른 사람이 면접결과를 고쳤습니다. 그 내용은 그대로 두었습니다.");
		}
		if (jdbc.update("UPDATE TB_EEP_HR_INTV_M SET INTV_NOTE = ?, UPDT_EMPLY_ID = ?, UPDT_DT = NOW() WHERE INTV_SQ = ?", v, loginId, intvSq) == 0) {
			throw new IllegalArgumentException("면접자를 찾을 수 없습니다.");
		}
	}

	private static Map<String, Object> readNote(String v) {
		try {
			Map<String, Object> m = JSON.readValue(v, new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() { });
			return m == null ? new HashMap<>() : m;
		} catch (java.io.IOException e) {
			throw new IllegalArgumentException("기록 형식이 올바르지 않습니다.");
		}
	}

	/**
	 * 대기 카드를 면접 정보로 채운다(비어 있는 칸만). 우선순위: 면접결과 기록 → 면접 칸 → 이력서 PDF.
	 * 수행이력은 프로필(워드·PDF)의 SKILL INVENTORY 표와 면접결과의 주요 프로젝트를 합쳐 v1 로 넣는다. 실패해도 등록은 그대로, 안내 문구만 돌려준다
	 */
	private String fillWaitCard(Map<String, Object> param) {
		List<Object> staff = jdbc.queryForList("SELECT STAFF_SQ FROM TB_EEP_HR_STAFF_M WHERE INTV_SQ = ?", Object.class, param.get("INTV_SQ"));
		if (staff.isEmpty()) return "";
		Object staffSq = staff.get(0);
		Map<String, Object> i = jdbc.queryForMap("SELECT DATE_FORMAT(INTV_DT, '%Y-%m-%d') AS INTV_DT, APLY_NM, ADDR, STATION, EDU, EDU_MAJOR, EDU_GRAD_YR, CAREER, HOBBY, SPECIALTY, LANG_NOTE, RESUME_FILE_ID, PROFILE_FILE_ID, INTV_NOTE FROM TB_EEP_HR_INTV_M WHERE INTV_SQ = ?", param.get("INTV_SQ"));
		Map<String, Object> n = hasText(i.get("INTV_NOTE")) ? readNote((String) i.get("INTV_NOTE")) : new HashMap<>();
		List<String> notes = new java.util.ArrayList<>();
		Map<String, Object> cv = new HashMap<>();
		try { // 이력서는 면접 칸이 빈 것을 채우는 데만 쓴다
			byte[] pdf = batchService.resumeFile((String) i.get("RESUME_FILE_ID"), (String) i.get("INTV_DT"), (String) i.get("APLY_NM"));
			if (pdf != null) cv = ResumeParser.parse(pdfText(pdf));
		} catch (Exception e) {
			notes.add("이력서는 읽지 못했습니다.");
		}
		// 고졸이면 대학 칸이 아니라 고교 전공·졸업 칸에 넣는다
		String school = first(i.get("EDU"), cv.get("EDU")).matches("(?s).*(고졸|고등).*") ? "HS" : "UNIV";
		String[][] cols = { // 직원 칸, 값, 칸 길이
				{ "ADDR", first(i.get("ADDR"), n.get("addr"), cv.get("ADDR")), "500" }, // 12/11 부터 주소·역은 면접 칸 하나만 쓴다(예전 기록은 addr·station)
				{ "STATION", first(i.get("STATION"), n.get("station")), "200" },
				{ "WISH_LOC", join(n.get("area")), "500" },
				{ "WORK_DOMAIN", join(n.get("domain"), n.get("work"), n.get("pos")), "500" },
				{ "HS_NM", first(n.get("hs")), "200" },
				{ "HS_MAJOR", first(n.get("hsMajor")), "200" },
				{ "HS_GRAD", first(n.get("hsGrad")), "50" },
				{ "UNIV_NM", first(n.get("univ")), "200" },
				{ "UNIV_MAJOR", first(n.get("univMajor")), "200" },
				{ "UNIV_GRAD", first(n.get("univGrad")), "50" }, // 면접결과에 적은 것이 먼저, 아래 기본 정보 값은 남은 빈 칸에
				{ school + "_MAJOR", first(i.get("EDU_MAJOR")), "200" },
				{ school + "_GRAD", first(i.get("EDU_GRAD_YR")), "50" },
				{ "FINAL_EDU", first(i.get("EDU"), cv.get("EDU")), "50" },
				{ "SCORE", first(n.get("score")), "50" },
				{ "GRADE_NM", first(n.get("grade")), "50" },
				{ "REAL_CAREER", first(n.get("years")), "100" },
				// 희망 단가는 화면에서 payMin~payMax(만원) 하나로 합쳤다(2026-12-16). 예전 기록의 price·priceMin~priceMax 도 읽는다
				{ "WISH_PRICE", first(range(n.get("payMin"), n.get("payMax"), "만원"), n.get("price"), range(n.get("priceMin"), n.get("priceMax"), "")), "200" },
				{ "SK_FE", join(n.get("fe")), "500" },
				{ "SK_BE", join(n.get("be")), "500" },
				{ "SK_DB", join(n.get("db")), "500" },
				{ "SK_FW", join(n.get("fw")), "500" },
				{ "EXPERTISE", join(n.get("sp")), "500" },
				{ "AUTO_APLY_YN", first(n.get("auto")), "20" },
				{ "CERT_DT", IntvNoteCard.engineerCert(n.get("cert"), n.get("certDts")), "50" },
				{ "PREV_CAREER", first(i.get("CAREER"), cv.get("CAREER")), "500" },
				{ "HOBBY", first(i.get("HOBBY")), "200" },
				{ "SPECIALTY", first(i.get("SPECIALTY")), "200" },
				{ "LANG_SKILL", first(i.get("LANG_NOTE"), cv.get("LANG_NOTE")), "200" },
				{ "MEMO", first(param.get("REPORT"), IntvNoteCard.report((String) i.get("APLY_NM"), n)), "20000" } };
		int filled = 0;
		for (String[] c : cols) {
			if (c[1].isEmpty()) continue;
			String v = c[1].length() > Integer.parseInt(c[2]) ? c[1].substring(0, Integer.parseInt(c[2])) : c[1];
			filled += jdbc.update("UPDATE TB_EEP_HR_STAFF_M SET " + c[0] + " = ? WHERE STAFF_SQ = ? AND (" + c[0] + " IS NULL OR " + c[0] + " = '')", v, staffSq);
		}
		if (filled > 0) notes.add("면접 정보로 " + filled + "칸을 채웠습니다.");
		List<String[]> certs = IntvNoteCard.otherCerts(n.get("cert"), n.get("certDts"));
		// 있던 카드에 이어 줄 때 이미 있는 자격증은 또 넣지 않는다
		List<String> had = jdbc.queryForList("SELECT C1 FROM TB_EEP_HR_STAFF_ITEM_R WHERE STAFF_SQ = ? AND ITEM_CD = 'TRAIN'", String.class, staffSq);
		certs.removeIf(c -> had.contains(c[0]));
		for (String[] c : certs) {
			Map<String, Object> p = new HashMap<>();
			p.put("STAFF_SQ", staffSq);
			p.put("ITEM_CD", "TRAIN");
			p.put("C1", c[0]);
			p.put("C4", c[1]);
			p.put("UPDT_EMPLY_ID", param.get("UPDT_EMPLY_ID"));
			staffService.itemSave(p);
		}
		if (!certs.isEmpty()) notes.add("자격증 " + certs.size() + "건을 교육·자격에 넣었습니다.");
		List<Map<String, Object>> profile = new java.util.ArrayList<>();
		if (hasText(i.get("PROFILE_FILE_ID"))) {
			try {
				profile = profileRows(batchService.resumeFile((String) i.get("PROFILE_FILE_ID"), null, null));
				if (profile.isEmpty()) notes.add(unreadDoc(param.get("INTV_SQ"), "PROFILE", Arrays.asList("수행이력(프로젝트)")));
			} catch (Exception e) {
				notes.add("프로필은 읽지 못했습니다. 직원관리 수행이력에서 워드를 직접 가져와 주세요.");
			}
		}
		List<String> skipped = new java.util.ArrayList<>();
		List<Map<String, Object>> rows = IntvNoteCard.careers(profile, n.get("project"), skipped);
		if (!rows.isEmpty()) {
			try {
				notes.add("수행이력 " + careerService.importApply(staffSq, rows, profile.isEmpty() ? "면접결과" : "면접 프로필·면접결과", (String) param.get("UPDT_EMPLY_ID")) + "건을 넣었습니다.");
			} catch (Exception e) {
				log.warn("대기자 수행이력을 넣지 못함: {}", e.getClass().getSimpleName());
				notes.add("수행이력은 넣지 못했습니다. 직원관리 수행이력에서 직접 넣어 주세요.");
			}
		}
		if (!skipped.isEmpty()) notes.add("기간이 없어 수행이력에서 뺀 프로젝트: " + String.join(", ", skipped));
		return String.join(" ", notes);
	}

	/** 「최소 ~ 최대」 + 단위. 둘 다 비면 빈 글 */
	static String range(Object min, Object max, String unit) {
		String a = first(min), b = first(max);
		return a.isEmpty() && b.isEmpty() ? "" : (b.isEmpty() ? a : a + " ~ " + b) + unit;
	}

	/** 처음으로 비어 있지 않은 값(목록이면 쉼표로 이은 것) */
	private static String first(Object... vs) {
		for (Object v : vs) {
			String s = join(v);
			if (!s.isEmpty()) return s;
		}
		return "";
	}

	/** 값·목록을 쉼표로 잇는다. 빈 것은 뺀다 */
	private static String join(Object... vs) {
		List<String> out = new java.util.ArrayList<>();
		for (Object v : vs) {
			if (v instanceof java.util.Collection) for (Object x : (java.util.Collection<?>) v) { if (hasText(x)) out.add(x.toString().trim()); }
			else if (hasText(v)) out.add(v.toString().trim());
		}
		return String.join(", ", out);
	}

	/** 면접일이 바뀌면 드라이브의 이력서 이름 폴더도 새 날짜 폴더로 옮긴다. 실패해도 저장은 그대로, 안내만 한다 */
	private void moveResume(Map<String, Object> before, Object newDt, Map<String, Object> param) {
		if (before == null || !hasText(newDt) || !hasText(before.get("INTV_DT")) || newDt.equals(before.get("INTV_DT"))) return;
		// 같은 날·같은 이름 면접자가 예전 날짜에 남아 있으면 누구 폴더인지 알 수 없어 두고 간다
		if (hrMapper.countIntvSameDay(before) > 0) return;
		try {
			if (batchService.moveResume((String) before.get("RESUME_FILE_ID"), (String) before.get("INTV_DT"), newDt.toString(), (String) before.get("APLY_NM"))) {
				param.put("DRIVE_NOTE", "드라이브의 이력서 폴더도 " + newDt + " 폴더로 옮겼습니다.");
			}
		} catch (Exception e) {
			param.put("DRIVE_NOTE", "면접일은 바꿨지만 드라이브 이력서 폴더는 옮기지 못했습니다. 드라이브에서 직접 옮겨 주세요.");
		}
	}

	/** 교육생 상태가 바뀐 뒤 드라이브 폴더: 새 교육생이면 대기자 관리에 만들고, 중도이탈·「교육종료만」이면 퇴사자 관리로 옮긴다(대기자로 등록하면 그대로 둠) */
	private void traineeDrive(Map<String, Object> param, String from, String to) {
		if (to.equals(from)) return;
		String name = hrMapper.selectPersonName(param);
		if (name == null) return;
		if (from == null && "ING".equals(to)) param.put("DRIVE_NOTE", staffDrive.traineeCreated(name));
		else if ("DROP".equals(to) || "END".equals(to) && "N".equals(param.get("WAIT_YN"))) param.put("DRIVE_NOTE", staffDrive.traineeLeft(name));
	}

	@Override
	public List<Map<String, Object>> TraineeList() {
		return BoHrDao.TraineeList();
	}

	@Override
	public void TraineeSave(Map<String, Object> param) {
		require(param, "TRN_NM", "이름을 입력해 주세요.");
		checkDate(param, "EDU_START_DT", "교육 시작일");
		if (!STATUS_CODES.contains(str(param, "STATUS_CD"))) {
			throw new IllegalArgumentException("상태를 선택해 주세요.");
		}
		checkCodes(param, TRAINEE_CODES);
		String from = str(param, "TRN_SQ").isEmpty() ? null : hrMapper.selectTraineeStatus(param);
		tx.execute(s -> {
			if (str(param, "TRN_SQ").isEmpty()) {
				BoHrDao.TraineeInsert(param);
			} else {
				BoHrDao.TraineeUpdate(param);
			}
			syncStaff(param.get("TRN_SQ"), from, str(param, "STATUS_CD"), param);
			return null;
		});
		traineeDrive(param, from, str(param, "STATUS_CD"));
	}

	@Override
	public void TraineeFieldSave(Map<String, Object> param) {
		String field = str(param, "FIELD"), value = str(param, "VALUE");
		// 컬럼명이 SQL 에 그대로 들어가므로 허용 목록으로만 받는다
		if (!TRAINEE_TEXT_FIELDS.contains(field) && !hasCodeField(TRAINEE_CODES, field) && !"STATUS_CD".equals(field) && !"EDU_WEEK".equals(field) && !"EDU_START_DT".equals(field)) {
			throw new IllegalArgumentException("이 항목은 목록에서 고칠 수 없습니다.");
		}
		if ("TRN_NM".equals(field) && value.trim().isEmpty()) {
			throw new IllegalArgumentException("이름을 입력해 주세요.");
		}
		if ("STATUS_CD".equals(field) && !STATUS_CODES.contains(value)) {
			throw new IllegalArgumentException("상태 값이 올바르지 않습니다.");
		}
		if ("EDU_WEEK".equals(field)) {
			if (!WEEK_CODES.contains(value)) {
				throw new IllegalArgumentException("주차 값이 올바르지 않습니다.");
			}
			param.put("WEEK_NO", "OVER".equals(value) ? 4 : Integer.parseInt(value));
			if (BoHrDao.TraineeWeekUpdate(param) == 0) {
				throw new IllegalArgumentException("교육 시작일이 없어 주차를 정할 수 없습니다. 시작일을 먼저 넣어 주세요.");
			}
			return;
		}
		if ("EDU_START_DT".equals(field)) {
			checkDate(param, "VALUE", "교육 시작일");
		}
		checkFieldCode(TRAINEE_CODES, field, param);
		if (!"STATUS_CD".equals(field)) {
			BoHrDao.TraineeFieldUpdate(param);
			return;
		}
		String from = hrMapper.selectTraineeStatus(param);
		tx.execute(s -> {
			BoHrDao.TraineeFieldUpdate(param);
			syncStaff(param.get("TRN_SQ"), from, value, param);
			return null;
		});
		traineeDrive(param, from, value);
	}

	/** 교육생 상태가 바뀌면 직원관리 대기 카드를 맞춘다. 교육종료·중도이탈은 대기 카드의 대여 장비를 반납하고, 중도이탈은 대기 카드를 지운다.
	 * 교육종료는 WAIT_YN 으로 고른다: Y 대기자로 등록(소속 신입), N 교육종료만(대기 카드를 퇴사로). 없으면 AskWait 로 화면에 묻는다 */
	private void syncStaff(Object trnSq, String from, String to, Map<String, Object> param) {
		if (trnSq == null || to.equals(from)) return;
		Map<String, Object> key = new HashMap<>();
		key.put("TRN_SQ", trnSq);
		key.put("UPDT_EMPLY_ID", param.get("UPDT_EMPLY_ID"));
		Map<String, Object> staff = staffMapper.selectStaffByTrainee(key);
		// 이미 계약해 재직 등으로 옮긴 카드는 건드리지 않는다
		boolean waiting = staff != null && "WAIT".equals(staff.get("STATUS_CD"));
		// 「교육종료만」으로 퇴사에 옮긴 카드(입사일 없음)는 다시 대기로 돌릴 수 있다
		boolean open = staff == null || waiting || "LEFT".equals(staff.get("STATUS_CD")) && str(staff, "JOIN_DT").isEmpty();
		boolean end = "END".equals(to), only = end && "N".equals(param.get("WAIT_YN"));
		if (end && open && !only && !"Y".equals(param.get("WAIT_YN"))) throw new AskWait();
		if (waiting && !"ING".equals(to)) {
			Map<String, Object> s = new HashMap<>();
			s.put("STAFF_SQ", staff.get("STAFF_SQ"));
			List<Map<String, Object>> rents = eqpMapper.selectStaffEquipment(s);
			if (!rents.isEmpty()) {
				if (!"Y".equals(param.get("RETURN_YN"))) throw new NeedReturn(rents);
				s.put("END_DT", LocalDate.now(SEOUL).toString());
				s.put("UPDT_EMPLY_ID", param.get("UPDT_EMPLY_ID"));
				s.put("CONTENT", "교육생 " + ("END".equals(to) ? "교육종료" : "중도이탈") + " 처리로 자동 반납");
				eqpMapper.insertReturnMemoByStaff(s);
				eqpMapper.updateEquipmentReturnedByStaff(s);
				eqpMapper.closeRentsByStaff(s);
			}
		}
		if (only) {
			if (waiting) {
				key.put("STATUS_CD", "LEFT");
				staffMapper.updateTraineeCard(key);
			}
		} else if (!"DROP".equals(to)) {
			if (staff == null) {
				staffMapper.insertWaitFromTrainee(key);
			} else if (open) {
				key.put("STATUS_CD", "WAIT");
				key.put("ORG_NM", end ? "신입" : "교육생");
				staffMapper.updateTraineeCard(key);
			}
			if (end && open) param.put("WAIT_STAFF_SQ", staffMapper.selectStaffByTrainee(key).get("STAFF_SQ"));
		} else if (waiting) {
			Map<String, Object> s = new HashMap<>();
			s.put("STAFF_SQ", staff.get("STAFF_SQ"));
			staffService.delete(s);
		}
	}

	@Override
	public void IntvFieldSave(Map<String, Object> param) {
		String field = str(param, "FIELD"), value = str(param, "VALUE");
		if (!INTV_TEXT_FIELDS.contains(field) && !hasCodeField(INTV_CODES, field) && !"INTV_DT".equals(field)) {
			throw new IllegalArgumentException("이 항목은 목록에서 고칠 수 없습니다.");
		}
		if ("APLY_NM".equals(field) && value.trim().isEmpty()) {
			throw new IllegalArgumentException("이름을 입력해 주세요.");
		}
		if ("INTV_DT".equals(field)) {
			checkDate(param, "VALUE", "면접일자");
		}
		if ("HIRE_CD".equals(field) && value.trim().isEmpty()) {
			param.put("VALUE", "NEW"); // 구분은 비울 수 없는 칸이라 비우면 신입으로 둔다
		}
		checkFieldCode(INTV_CODES, field, param);
		Map<String, Object> before = "INTV_DT".equals(field) ? hrMapper.selectIntvResume(param) : null;
		BoHrDao.IntvFieldUpdate(param);
		moveResume(before, value, param);
		// 추천·소개가 아니게 되면 남은 추천자명을 지운다
		if ("APLY_ROUTE".equals(field) && !"REFERRAL".equals(value)) {
			BoHrDao.IntvReferrerClear(param);
		}
	}

	private static boolean hasCodeField(String[][] fields, String field) {
		return Arrays.stream(fields).anyMatch(f -> f[0].equals(field));
	}

	private void checkFieldCode(String[][] fields, String field, Map<String, Object> param) {
		for (String[] f : fields) {
			if (f[0].equals(field)) {
				Map<String, Object> one = new java.util.HashMap<>();
				one.put(field, param.get("VALUE"));
				checkCodes(one, new String[][] { f });
			}
		}
	}

	@Override
	public void TraineeSkillSave(Map<String, Object> param) {
		// 컬럼명이 SQL 에 그대로 들어가므로 허용 목록으로만 받는다
		if (!SKILL_COLS.contains(str(param, "SKILL_COL")) || !SKILL_VALS.contains(str(param, "SKILL_VAL"))) {
			throw new IllegalArgumentException("기술 평가 값이 올바르지 않습니다.");
		}
		BoHrDao.TraineeSkillUpdate(param);
	}

	@Override
	public void TraineeDelete(Map<String, Object> param) {
		String from = hrMapper.selectTraineeStatus(param);
		tx.execute(s -> {
			syncStaff(param.get("TRN_SQ"), from, "DROP", param); // 삭제도 중도이탈처럼 대기 카드를 정리한다
			BoHrDao.TraineeDelete(param);
			return null;
		});
	}

	private void checkCodes(Map<String, Object> param, String[][] fields) {
		List<Map<String, Object>> codes = BoHrDao.CodeList();
		for (String[] field : fields) {
			String vals = str(param, field[0]);
			// 외국어처럼 여러 개를 고르는 칸은 코드를 쉼표로 이어 보낸다
			for (String val : vals.isEmpty() ? new String[0] : vals.split(",")) {
				if (codes.stream().noneMatch(c -> field[1].equals(c.get("GRP")) && val.equals(c.get("CD")))) {
					throw new IllegalArgumentException("선택할 수 없는 값입니다: " + val);
				}
			}
		}
	}

	private static void require(Map<String, Object> param, String key, String message) {
		if (str(param, key).trim().isEmpty()) {
			throw new IllegalArgumentException(message);
		}
	}

	private static void checkDate(Map<String, Object> param, String key, String label) {
		String val = str(param, key);
		if (!val.isEmpty()) {
			try {
				LocalDate.parse(val);
			} catch (Exception e) {
				throw new IllegalArgumentException(label + "는 yyyy-MM-dd 형식으로 입력해 주세요.");
			}
		}
	}

	private static String str(Map<String, Object> param, String key) {
		Object val = param.get(key);
		return val == null ? "" : val.toString();
	}
}
