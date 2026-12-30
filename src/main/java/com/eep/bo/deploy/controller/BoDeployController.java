package com.eep.bo.deploy.controller;

import java.io.IOException;
import java.net.URLEncoder;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.servlet.ModelAndView;

import com.common.upload.Upload;
import com.eep.bo.deploy.service.BoBonusService;
import com.eep.bo.deploy.service.BoDeployService;
import com.eep.bo.deploy.service.BoPayrollService;
import com.eep.bo.deploy.service.SecretFilter;
import com.eep.bo.system.service.BoSystemService;

/**
 * 직원 - 투입현황(/admin/deploy), 급여관리(/admin/pay), 매출/매입처(/admin/partner).
 * 주소별 권한은 메뉴의 AUTH_PATTERN 으로 인터셉터가 막는다. 투입현황의 단가는 급여관리 권한이 있을 때만 주고받는다.
 */
@Controller
public class BoDeployController {

	private static final String PAY_PAGE = "/admin/pay/openPayList.do";

	@Autowired
	private BoDeployService deployService;

	@Autowired
	private BoPayrollService payrollService;

	@Autowired
	private BoSystemService systemService;

	@Autowired
	private BoBonusService bonusService;

	@Autowired
	private SecretFilter secret;

	@Autowired
	private com.eep.bo.recruit.service.RecruitService recruitService;

	@Autowired
	private com.eep.bo.staff.service.StaffCareerService career;

	@Autowired
	private com.eep.bo.staff.service.StaffVacationService vacations;

	// ── 투입현황 ──

	@RequestMapping("/admin/deploy/openDeployList.do")
	public ModelAndView openDeployList() {
		// 처음 열 때의 달(12/7 사용자): 마지막으로 마감한 달의 다음 달(이번 달 넘지 않게). 마감한 달이 없으면 이번 달
		java.time.YearMonth now = java.time.YearMonth.now(java.time.ZoneId.of("Asia/Seoul"));
		String ym = deployClose.closedMonths().keySet().stream().reduce((a, b) -> b).map(l -> java.time.YearMonth.parse(l).plusMonths(1)).filter(n -> !n.isAfter(now)).orElse(now).toString();
		return new ModelAndView("bo/deploy/deploy_list").addObject("depYm", ym);
	}

	@RequestMapping(value = "/admin/deploy/deployListData.do", method = RequestMethod.POST)
	public ModelAndView deployListData(HttpSession session) {
		String id = loginId(session);
		SecretFilter.View v = secret.view(id);
		Map<String, Object> out = v.filterMap(deployService.deployList(canPay(id)), "all", "current", "memoCounts", "chgCounts", "payCounts");
		// 월별 단가도 볼 수 있는 투입 건 것만(시크릿)
		java.util.Set<String> seen = new java.util.HashSet<>();
		((List<Map<String, Object>>) out.get("all")).forEach(r -> seen.add(String.valueOf(r.get("DEPLOY_SQ"))));
		((Map<String, Object>) out.get("prices")).keySet().retainAll(seen);
		out.put("me", id);
		out.put("canStaff", canStaff(id));
		out.putAll(v.filterMap(deployService.options(id), "staff", "rejoin"));
		// 대기 현황의 「프로필 버전」「지원 중 모집」 칸
		out.put("profiles", v.filter(recruitService.profiles()));
		out.put("recruitApplies", v.filter(recruitService.activeApplies()));
		// 인사카드 휴가(🏖 표시·휴직 판단·상세 팝업 휴가 탭). 직원관리 권한이 없어도 투입현황에서 보이게 서버에서 같이 보낸다
		out.put("vacations", v.filter(vacations.range("2000-01-01", "2099-12-31")));
		out.put("secretViewer", v.secret);
		out.put("depClosed", deployClose.closedMonths()); // 투입현황 마감된 달
		return json("data", out);
	}

	@Autowired
	private com.eep.bo.deploy.service.DeployCloseService deployClose;

	/** 투입현황 마감된 달의 저장 값(그 달에 걸친 투입 건·월별 단가). 시크릿·급여 권한은 목록과 같게 거른다 */
	@RequestMapping(value = "/admin/deploy/closeSnapData.do", method = RequestMethod.POST)
	public ModelAndView closeSnapData(@RequestParam("YM") String ym, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			Map<String, Object> s = deployClose.snap(ym, canPay(id));
			if (s == null) throw new IllegalArgumentException("마감된 달이 아닙니다.");
			Map<String, Object> out = secret.view(id).filterMap(s, "all");
			java.util.Set<String> seen = new java.util.HashSet<>();
			((List<Map<String, Object>>) out.get("all")).forEach(r -> seen.add(String.valueOf(r.get("DEPLOY_SQ"))));
			((Map<String, Object>) out.get("prices")).keySet().retainAll(seen);
			out.put("history", deployClose.history(ym));
			return out;
		});
	}

	/** 투입현황 마감(CLOSE=true) / 해제(사유 필수, 이력에 남음) */
	@RequestMapping(value = "/admin/deploy/closeData.do", method = RequestMethod.POST)
	public ModelAndView deployCloseData(@RequestParam("YM") String ym, @RequestParam("CLOSE") boolean close, @RequestParam(value = "REASON", defaultValue = "") String reason, HttpSession session) {
		return run(() -> {
			if (close) deployClose.close(ym, loginId(session));
			else deployClose.reopen(ym, reason, loginId(session));
			return "OK";
		});
	}

	/** 대기 현황 프로필 버전 칩: 그 버전 워드 받기 */
	@RequestMapping(value = "/admin/deploy/profileWord.do", method = RequestMethod.GET)
	public void profileWord(@RequestParam("STAFF_SQ") int staffSq, @RequestParam(value = "VER_NO", defaultValue = "") String verNo, HttpServletResponse response, HttpSession session) throws IOException {
		com.eep.bo.recruit.controller.BoRecruitController.word(career, secret.view(loginId(session)), staffSq, verNo, response);
	}

	@RequestMapping(value = "/admin/deploy/saveDeployData.do", method = RequestMethod.POST)
	public ModelAndView saveDeployData(@RequestParam Map<String, Object> param, HttpSession session) {
		return run(() -> {
			param.put("UPDT_EMPLY_ID", loginId(session));
			SecretFilter.View v = secret.view(loginId(session));
			v.guard(param.get("STAFF_SQ"));
			if (param.get("DEPLOY_SQ") != null && !String.valueOf(param.get("DEPLOY_SQ")).isEmpty()) {
				v.guard(secret.staffOfDeploy(param.get("DEPLOY_SQ")));
			}
			deployService.saveDeploy(param, canPay(loginId(session)));
			return "OK";
		});
	}

	// ── 실매출·기본급 조정(그 달 그 투입 건, 금액 +/− 와 사유를 여러 건). KIND = SALE | BASE. 급여 권한이 있어야 한다 ──

	@RequestMapping(value = "/admin/deploy/adjListData.do", method = RequestMethod.POST)
	public ModelAndView adjListData(@RequestParam("YM") String ym, @RequestParam("DEPLOY_SQ") long deploySq, @RequestParam("KIND") String kind, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			if (!canPay(id)) throw new IllegalArgumentException("조정은 급여 권한이 있어야 볼 수 있습니다.");
			secret.view(id).guard(secret.staffOfDeploy(deploySq));
			return payrollService.adjList(ym, deploySq, kind);
		});
	}

	@RequestMapping(value = "/admin/deploy/saveAdjData.do", method = RequestMethod.POST)
	public ModelAndView saveAdjData(@RequestParam("YM") String ym, @RequestParam("DEPLOY_SQ") long deploySq, @RequestParam("KIND") String kind, @RequestParam(value = "AMT", defaultValue = "0") String amt,
			@RequestParam(value = "REASON", defaultValue = "") String reason, @RequestParam(value = "KEEP", defaultValue = "N") String keep, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			if (!canPay(id)) throw new IllegalArgumentException("조정은 급여 권한이 있어야 고칠 수 있습니다.");
			secret.view(id).guard(secret.staffOfDeploy(deploySq));
			payrollService.addAdj(ym, deploySq, kind, amt, reason, "Y".equals(keep), id);
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/deploy/updateAdjData.do", method = RequestMethod.POST)
	public ModelAndView updateAdjData(@RequestParam("ADJ_SQ") long adjSq, @RequestParam(value = "AMT", defaultValue = "0") String amt, @RequestParam(value = "REASON", defaultValue = "") String reason, @RequestParam(value = "KEEP", required = false) String keep, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			if (!canPay(id)) throw new IllegalArgumentException("조정은 급여 권한이 있어야 고칠 수 있습니다.");
			secret.view(id).guard(payrollService.adjStaff(adjSq));
			payrollService.updateAdj(adjSq, amt, reason, keep, id);
			return "OK";
		});
	}

	/** 매달 유지 중인 조정을 YM 부터 멈춘다(앞 달은 그대로) */
	@RequestMapping(value = "/admin/deploy/stopAdjData.do", method = RequestMethod.POST)
	public ModelAndView stopAdjData(@RequestParam("ADJ_SQ") long adjSq, @RequestParam("YM") String ym, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			if (!canPay(id)) throw new IllegalArgumentException("조정은 급여 권한이 있어야 고칠 수 있습니다.");
			secret.view(id).guard(payrollService.adjStaff(adjSq));
			payrollService.stopAdj(adjSq, ym, id);
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/deploy/deleteAdjData.do", method = RequestMethod.POST)
	public ModelAndView deleteAdjData(@RequestParam("ADJ_SQ") long adjSq, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			if (!canPay(id)) throw new IllegalArgumentException("조정은 급여 권한이 있어야 고칠 수 있습니다.");
			secret.view(id).guard(payrollService.adjStaff(adjSq));
			payrollService.deleteAdj(adjSq, id);
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/deploy/deleteDeployData.do", method = RequestMethod.POST)
	public ModelAndView deleteDeployData(@RequestParam Map<String, Object> param, HttpSession session) {
		return run(() -> {
			param.put("UPDT_EMPLY_ID", loginId(session));
			secret.view(loginId(session)).guard(secret.staffOfDeploy(param.get("DEPLOY_SQ")));
			// 직원 상태를 같이 바꾸는 것은 직원관리에서 고칠 수 있는 사람만
			if (param.get("STAFF_TO") != null && !"".equals(param.get("STAFF_TO")) && !canStaff(loginId(session))) throw new IllegalArgumentException("직원 상태는 직원관리 권한이 있어야 바꿀 수 있습니다.");
			return deployService.deleteDeploy(param);
		});
	}

	@RequestMapping(value = "/admin/deploy/extendDeployData.do", method = RequestMethod.POST)
	public ModelAndView extendDeployData(@RequestParam Map<String, Object> param, HttpSession session) {
		return run(() -> {
			param.put("UPDT_EMPLY_ID", loginId(session));
			secret.view(loginId(session)).guard(secret.staffOfDeploy(param.get("DEPLOY_SQ")));
			deployService.extendDeploy(param, canPay(loginId(session)));
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/deploy/projectHistoryData.do", method = RequestMethod.POST)
	public ModelAndView projectHistoryData(@RequestParam("STAFF_SQ") int staffSq, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			return deployService.projectHistory(staffSq, canPay(loginId(session)));
		});
	}

	/** 목록 칸 바로 수정. 단가 칸은 급여 권한이 있어야 한다 */
	@RequestMapping(value = "/admin/deploy/saveFieldData.do", method = RequestMethod.POST)
	public ModelAndView saveDeployFieldData(@RequestParam("DEPLOY_SQ") int deploySq, @RequestParam("FIELD") String field, @RequestParam(value = "VALUE", defaultValue = "") String value,
			@RequestParam(value = "FROM_YM", defaultValue = "") String fromYm, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			secret.view(id).guard(secret.staffOfDeploy(deploySq));
			deployService.saveField(deploySq, field, value, canPay(id), id, null, fromYm);
			return "OK";
		});
	}

	/** 고객사 직접계약 종류·금액. 종류(CLIENT_DIRECT_CD)를 비우면 지운다 */
	@RequestMapping(value = "/admin/deploy/saveDirectData.do", method = RequestMethod.POST)
	public ModelAndView saveDirectData(@RequestParam("DEPLOY_SQ") int deploySq, @RequestParam(value = "CLIENT_DIRECT_CD", defaultValue = "") String cd,
			@RequestParam(value = "CLIENT_DIRECT_AMT", defaultValue = "") String amt, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			secret.view(id).guard(secret.staffOfDeploy(deploySq));
			deployService.saveDirect(deploySq, cd, amt, canPay(id), id, null);
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/deploy/changeListData.do", method = RequestMethod.POST)
	public ModelAndView deployChangeListData(@RequestParam("STAFF_SQ") int staffSq, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			secret.view(id).guard(staffSq);
			return deployService.changes(staffSq, canPay(id));
		});
	}

	@RequestMapping(value = "/admin/deploy/revertData.do", method = RequestMethod.POST)
	public ModelAndView deployRevertData(@RequestParam("CHG_SQ") long chgSq, @RequestParam("STAFF_SQ") int staffSq, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			secret.view(id).guard(staffSq);
			deployService.revert(chgSq, staffSq, canPay(id), id);
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/deploy/memoListData.do", method = RequestMethod.POST)
	public ModelAndView deployMemoListData(@RequestParam("STAFF_SQ") int staffSq, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			Map<String, Object> out = new HashMap<>();
			out.put("list", deployService.memos(staffSq));
			out.put("me", loginId(session));
			return out;
		});
	}

	@RequestMapping(value = "/admin/deploy/saveMemoData.do", method = RequestMethod.POST)
	public ModelAndView deploySaveMemoData(@RequestParam("STAFF_SQ") int staffSq, @RequestParam("CONTENT") String content, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			deployService.addMemo(staffSq, content, loginId(session));
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/deploy/deleteMemoData.do", method = RequestMethod.POST)
	public ModelAndView deployDeleteMemoData(@RequestParam("MEMO_SQ") long memoSq, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(deployService.memoStaff(memoSq));
			deployService.deleteMemo(memoSq, loginId(session));
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/deploy/saveColumnsData.do", method = RequestMethod.POST)
	public ModelAndView saveColumnsData(@RequestParam(value = "ORDER", required = false) String order, HttpSession session) {
		return run(() -> {
			deployService.saveColumns(loginId(session), order);
			return "OK";
		});
	}

	/** 투입현황 직접 순서(칩 묶음별, 모든 관리자 공용). ORDER = STAFF_SQ 쉼표 목록, 빈 값이면 지움 */
	@RequestMapping(value = "/admin/deploy/saveRowOrderData.do", method = RequestMethod.POST)
	public ModelAndView saveRowOrderData(@RequestParam("CHIP") String chip, @RequestParam(value = "ORDER", required = false) String order) {
		return run(() -> {
			deployService.saveRowOrder(chip, order);
			return "OK";
		});
	}

	/** 투입 상세 팝업 탭 순서(계정마다, 빈 값이면 기본 순서) */
	@RequestMapping(value = "/admin/deploy/saveDetailTabsData.do", method = RequestMethod.POST)
	public ModelAndView saveDetailTabsData(@RequestParam(value = "ORDER", required = false) String order, HttpSession session) {
		return run(() -> {
			deployService.saveDetailTabs(loginId(session), order);
			return "OK";
		});
	}

	// ── 매출/매입처 ──

	@RequestMapping("/admin/partner/openPartnerList.do")
	public ModelAndView openPartnerList() {
		return new ModelAndView("bo/deploy/partner_list");
	}

	@RequestMapping(value = "/admin/partner/partnerListData.do", method = RequestMethod.POST)
	public ModelAndView partnerListData() {
		return json("list", deployService.partnerList());
	}

	@RequestMapping(value = "/admin/partner/savePartnerData.do", method = RequestMethod.POST)
	/** 서류 파일은 종류 이름(LICENSE·LOGO·SEAL·BANK)으로, 지울 종류는 REMOVE 에 쉼표로 받는다 */
	public ModelAndView savePartnerData(@RequestParam Map<String, Object> param, MultipartHttpServletRequest request, HttpSession session) {
		List<Upload> ups = new ArrayList<>();
		return Upload.noted(run(() -> {
			String remove = String.valueOf(param.getOrDefault("REMOVE", ""));
			param.remove("REMOVE");
			param.put("UPDT_EMPLY_ID", loginId(session));
			Map<String, Map<String, Object>> files = new HashMap<>();
			for (Map.Entry<String, MultipartFile> e : request.getFileMap().entrySet()) {
				MultipartFile f = e.getValue();
				if (!f.isEmpty()) {
					Upload u = Upload.of(f, Upload.DOCS);
					ups.add(u);
					Map<String, Object> m = new HashMap<>();
					m.put("FILE_NM", u.name);
					m.put("FILE_TYPE", u.mime);
					m.put("FILE_DATA", u.data);
					files.put(e.getKey(), m);
				}
			}
			deployService.savePartner(param, files, remove.isEmpty() ? new ArrayList<>() : Arrays.asList(remove.split(",")));
			return "OK";
		}), ups.toArray(new Upload[0]));
	}

	@RequestMapping(value = "/admin/partner/partnerDeployData.do", method = RequestMethod.POST)
	public ModelAndView partnerDeployData(@RequestParam Map<String, Object> param) {
		return json("list", deployService.partnerDeploys(param));
	}

	@RequestMapping(value = "/admin/partner/deletePartnerData.do", method = RequestMethod.POST)
	public ModelAndView deletePartnerData(@RequestParam Map<String, Object> param, HttpSession session) {
		return run(() -> {
			param.put("UPDT_EMPLY_ID", loginId(session));
			return deployService.deletePartner(param);
		});
	}

	@RequestMapping(value = "/admin/partner/readDocData.do", method = RequestMethod.POST)
	public ModelAndView readDocData(@RequestParam("file") MultipartFile file, @RequestParam(value = "KIND", required = false) String kind) {
		// 저장 때와 같이 줄인 파일로 읽는다(서류 5MB 제한을 줄인 크기로 본다)
		return run(() -> { Upload u = Upload.of(file, Upload.DOCS); return deployService.readDoc(u.name, u.mime, u.data, kind); });
	}

	@RequestMapping(value = "/admin/partner/partnerFile.do", method = RequestMethod.GET)
	public void partnerFile(@RequestParam Map<String, Object> param, HttpServletResponse response) throws IOException {
		Map<String, Object> f = deployService.partnerFile(param);
		if (f == null || f.get("FILE_DATA") == null) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND);
			return;
		}
		byte[] data = (byte[]) f.get("FILE_DATA");
		String name = String.valueOf(f.get("FILE_NM"));
		response.setContentType(name.toLowerCase().endsWith(".pdf") ? "application/pdf" : name.toLowerCase().endsWith(".png") ? "image/png" : "image/jpeg");
		response.setHeader("X-Content-Type-Options", "nosniff");
		response.setHeader("Content-Disposition", "inline; filename*=UTF-8''" + URLEncoder.encode(name, "UTF-8").replace("+", "%20"));
		response.setContentLength(data.length);
		response.getOutputStream().write(data);
	}

	// ── 원본 투입현황 엑셀에 공제 넣기(12/7 사용자): 올린 원본의 기준월 시트 공제 13칸만 화면 공제값으로 채워 돌려준다. 원본은 저장하지 않는다 ──

	@Autowired
	private com.eep.bo.deploy.service.OrigDedService origDed;

	/** 미리보기: 바뀔 칸·짝 없는 줄·수식 칸. ROWS = [{N:이름, S:투입일, V:[공제 13개]}] (화면 엑셀과 같은 값) */
	@RequestMapping(value = "/admin/pay/origDedPreviewData.do", method = RequestMethod.POST)
	public ModelAndView origDedPreviewData(@RequestParam("file") MultipartFile file, @RequestParam("YM") String ym, @RequestParam("ROWS") String rows) {
		return run(() -> {
			com.eep.bo.deploy.service.OrigDedService.Result r = origDedPlan(file, ym, rows);
			Map<String, Object> out = new java.util.HashMap<>();
			out.put("SHEET", r.sheet); out.put("CHANGES", r.changes); out.put("UNMATCHED", r.unmatched); out.put("FORMULAS", r.formulas); out.put("SYS_ONLY", r.sysOnly);
			return out;
		});
	}

	@RequestMapping(value = "/admin/pay/origDedFile.do", method = RequestMethod.POST)
	public void origDedFile(@RequestParam("file") MultipartFile file, @RequestParam("YM") String ym, @RequestParam("ROWS") String rows, HttpServletResponse response) throws IOException {
		byte[] data;
		try {
			data = origDed.apply(file.getBytes(), origDedPlan(file, ym, rows));
		} catch (IllegalArgumentException | IllegalStateException e) {
			response.sendError(HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
			return;
		}
		String name = String.valueOf(file.getOriginalFilename()).replaceAll("[\\\\/:*?\"<>|\\r\\n]", "_").replaceFirst("(?i)(\\.xls[xm])$", "_공제반영$1");
		response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + URLEncoder.encode(name, "UTF-8").replace("+", "%20"));
		response.setContentLength(data.length);
		response.getOutputStream().write(data);
	}

	private com.eep.bo.deploy.service.OrigDedService.Result origDedPlan(MultipartFile file, String ym, String rows) throws IOException {
		Upload.check(file, "xlsx", "xlsm");
		if (!ym.matches("\\d{4}-\\d{2}")) throw new IllegalArgumentException("기준월이 올바르지 않습니다.");
		List<com.eep.bo.deploy.service.OrigDedService.SysRow> sys = new java.util.ArrayList<>();
		@SuppressWarnings("unchecked")
		List<Map<String, Object>> list = (List<Map<String, Object>>) new com.fasterxml.jackson.databind.ObjectMapper().readValue(rows, List.class);
		for (Map<String, Object> m : list) {
			com.eep.bo.deploy.service.OrigDedService.SysRow x = new com.eep.bo.deploy.service.OrigDedService.SysRow();
			x.name = String.valueOf(m.get("N")).trim();
			x.start = m.get("S") == null ? "" : String.valueOf(m.get("S")).trim();
			List<?> v = (List<?>) m.get("V");
			if (v == null || v.size() != com.eep.bo.deploy.service.OrigDedService.N) throw new IllegalArgumentException("공제값이 올바르지 않습니다.");
			x.v = new long[v.size()];
			for (int i = 0; i < v.size(); i++) x.v[i] = Math.round(Double.parseDouble(String.valueOf(v.get(i))));
			sys.add(x);
		}
		return origDed.plan(file.getBytes(), ym, sys);
	}

	// ── 급여관리 ──

	@RequestMapping(PAY_PAGE)
	public ModelAndView openPayList() {
		// 급여관리 = 투입현황 화면의 급여 모드(같은 표·같은 기능, 프로젝트 칸만 빼고 급여 칸을 늘 펼침)
		// 처음 열 때의 달(12/10 사용자, 12/7 「마감 안 한 달부터」 대신): 지난달 급여 지급일자까지는 지난달, 다음 날부터 이번 달. 모든 급여 탭이 이 달을 따른다
		java.time.LocalDate today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
		java.time.YearMonth prev = java.time.YearMonth.from(today).minusMonths(1);
		String payDt = String.valueOf(payrollService.payDates(prev.toString(), prev.toString()).get(0).get("PAY_DT"));
		String ym = today.isAfter(java.time.LocalDate.parse(payDt.substring(0, 10))) ? java.time.YearMonth.from(today).toString() : prev.toString();
		return new ModelAndView("bo/deploy/deploy_list").addObject("payMode", true).addObject("payYm", ym);
	}

	/** 예전 급여관리 화면. 급여 모드가 급여 상세 팝업·공제 불러오기를 이 화면 위 팝업(?embed=1&popup=1)으로 띄운다 */
	@RequestMapping("/admin/pay/openPayDetail.do")
	public ModelAndView openPayDetail() {
		return new ModelAndView("bo/deploy/pay_list");
	}

	@RequestMapping(value = "/admin/pay/monthData.do", method = RequestMethod.POST)
	public ModelAndView monthData(@RequestParam(value = "YM", required = false) String ym, HttpSession session) {
		return run(() -> {
			SecretFilter.View v = secret.view(loginId(session));
			Map<String, Object> out = v.filterMap(payrollService.month(ym == null || ym.isEmpty() ? YearMonth.now().toString() : ym), "rows", "SEVERANCE");
			out.put("secretViewer", v.secret);
			out.put("columns", deployService.payColumnOrder(loginId(session)));
			return out;
		});
	}

	@RequestMapping(value = "/admin/pay/saveColumnsData.do", method = RequestMethod.POST)
	public ModelAndView savePayColumnsData(@RequestParam(value = "ORDER", required = false) String order, HttpSession session) {
		return run(() -> {
			deployService.savePayColumns(loginId(session), order);
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/pay/paramData.do", method = RequestMethod.POST)
	public ModelAndView paramData() {
		return run(() -> payrollService.params());
	}

	@RequestMapping(value = "/admin/pay/saveParamData.do", method = RequestMethod.POST)
	public ModelAndView saveParamData(@RequestParam("PARAM_K") String key, @RequestParam("PARAM_V") String value, HttpSession session) {
		return run(() -> {
			payrollService.saveParam(key, value, loginId(session));
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/pay/staffYearData.do", method = RequestMethod.POST)
	public ModelAndView staffYearData(@RequestParam("STAFF_SQ") int staffSq, @RequestParam("YEAR") String year, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			return payrollService.staffYear(staffSq, year);
		});
	}

	@RequestMapping(value = "/admin/pay/deployHistoryData.do", method = RequestMethod.POST)
	public ModelAndView deployHistoryData(@RequestParam("STAFF_SQ") int staffSq, @RequestParam("DEPLOY_SQ") int deploySq, HttpSession session) {
		return run(() -> {
			SecretFilter.View v = secret.view(loginId(session));
			v.guard(staffSq);
			v.guard(secret.staffOfDeploy(deploySq));
			return payrollService.deployHistory(staffSq, deploySq);
		});
	}

	@RequestMapping(value = "/admin/pay/detailData.do", method = RequestMethod.POST)
	public ModelAndView detailData(@RequestParam("STAFF_SQ") int staffSq, @RequestParam("YM") String ym, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			return payrollService.detail(staffSq, ym);
		});
	}

	@RequestMapping(value = "/admin/pay/ackData.do", method = RequestMethod.POST)
	public ModelAndView ackData(@RequestParam("YM") String ym, @RequestParam("STAFF_SQ") int staffSq, @RequestParam("FLAG_K") String keyword, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			payrollService.ack(ym, staffSq, keyword, loginId(session));
			return "OK";
		});
	}

	// ── 퇴직금·중간정산(급여와 따로 저장, 급여관리·투입현황에 급여 줄 아래 빨간 줄). /admin/pay/** 권한 ──

	@RequestMapping(value = "/admin/pay/sevListData.do", method = RequestMethod.POST)
	public ModelAndView sevListData(HttpSession session) {
		return run(() -> {
			SecretFilter.View v = secret.view(loginId(session));
			Map<String, Object> out = new HashMap<>();
			out.put("rows", v.filter(payrollService.severanceList()));
			out.put("staff", v.filter(severance.staffAll())); // 퇴사자도 고를 수 있게 전체 직원
			return out;
		});
	}

	@RequestMapping(value = "/admin/pay/sevSaveData.do", method = RequestMethod.POST)
	public ModelAndView sevSaveData(@RequestParam Map<String, Object> param, HttpSession session) {
		return run(() -> {
			SecretFilter.View v = secret.view(loginId(session));
			v.guard(param.get("STAFF_SQ"));
			String sq = String.valueOf(param.getOrDefault("SEV_SQ", ""));
			if (sq.matches("\\d+")) v.guard(payrollService.severanceStaff(Integer.parseInt(sq)));
			return payrollService.saveSeverance(param, loginId(session));
		});
	}

	@RequestMapping(value = "/admin/pay/sevDeleteData.do", method = RequestMethod.POST)
	public ModelAndView sevDeleteData(@RequestParam("SEV_SQ") int sevSq, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(payrollService.severanceStaff(sevSq));
			payrollService.deleteSeverance(sevSq, loginId(session));
			return "OK";
		});
	}

	/** 「퇴직금산정」 PDF 읽기: 사람마다 한 줄(저장 전 확인), 원본은 보관 */
	@RequestMapping(value = "/admin/pay/sevReadData.do", method = RequestMethod.POST)
	public ModelAndView sevReadData(@RequestParam("file") MultipartFile file, HttpSession session) {
		return run(() -> {
			Upload u = Upload.of(file, "pdf");
			return secret.view(loginId(session)).filterMap(severance.read(u.name, u.data, loginId(session)), "rows");
		});
	}

	@RequestMapping(value = "/admin/pay/sevFile.do", method = RequestMethod.GET)
	public void sevFile(@RequestParam("FILE_SQ") int fileSq, HttpServletResponse response, HttpSession session) throws IOException {
		SecretFilter.View v = secret.view(loginId(session));
		Map<String, Object> f = severance.file(fileSq);
		if (f == null || severance.fileStaff(fileSq).stream().anyMatch(v::hides)) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND);
			return;
		}
		byte[] data = (byte[]) f.get("FILE_DATA");
		response.setContentType("application/pdf");
		response.setHeader("X-Content-Type-Options", "nosniff");
		response.setHeader("Content-Disposition", "inline; filename*=UTF-8''" + URLEncoder.encode(String.valueOf(f.get("FILE_NM")), "UTF-8").replace("+", "%20"));
		response.setContentLength(data.length);
		response.getOutputStream().write(data);
	}

	@Autowired
	private com.eep.bo.deploy.service.SeveranceService severance;

	// ── 상여 줄(사람이 넣는 상여 여러 건: 종류·금액·이 달만/매달/N회). 급여 권한이 있어야 한다 ──

	@RequestMapping(value = "/admin/pay/bonusItemListData.do", method = RequestMethod.POST)
	public ModelAndView bonusItemListData(@RequestParam("STAFF_SQ") int staffSq, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			if (!canPay(id)) throw new IllegalArgumentException("상여는 급여 권한이 있어야 볼 수 있습니다.");
			secret.view(id).guard(staffSq);
			return payrollService.bonusItemList(staffSq);
		});
	}

	/** 이전 상여 전체보기: 마감된 달에 나간 상여 전부. 시크릿 직원의 줄은 빼고, 시크릿 추천인재 이름이 든 종류는 「인재추천」으로만 */
	@RequestMapping(value = "/admin/pay/bonusPaidData.do", method = RequestMethod.POST)
	public ModelAndView bonusPaidData(HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			if (!canPay(id)) throw new IllegalArgumentException("상여는 급여 권한이 있어야 볼 수 있습니다.");
			SecretFilter.View v = secret.view(id);
			List<Map<String, Object>> list = v.filter(payrollService.paidBonuses());
			list.forEach(r -> { if (v.hides(r.remove("PERSON_SQ"))) r.put("KIND_NM", "인재추천"); });
			return list;
		});
	}

	/** 퇴사한 추천인 추천비 지급 방식(CORP 법인사업자·BIZ 개인사업자 = 매입, PERSON 개인 3.3% = 급여) (12/2) */
	@RequestMapping(value = "/admin/pay/saveRefWayData.do", method = RequestMethod.POST)
	public ModelAndView saveRefWayData(@RequestParam("STAFF_SQ") int staffSq, @RequestParam("WAY") String way, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			if (!canPay(id)) throw new IllegalArgumentException("급여 권한이 있어야 고칠 수 있습니다.");
			secret.view(id).guard(staffSq);
			taxInfo.saveRefWay(staffSq, way, id);
			return "OK";
		});
	}

	/** 정규직 소득세(간이세액표) 공제대상가족·자녀 수 */
	@RequestMapping(value = "/admin/pay/saveTaxFamilyData.do", method = RequestMethod.POST)
	public ModelAndView saveTaxFamilyData(@RequestParam("STAFF_SQ") int staffSq, @RequestParam("FAMILY_CNT") int fam, @RequestParam("CHILD_CNT") int child, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			if (!canPay(id)) throw new IllegalArgumentException("급여 권한이 있어야 고칠 수 있습니다.");
			secret.view(id).guard(staffSq);
			taxInfo.save(staffSq, fam, child, id);
			return "OK";
		});
	}

	@Autowired
	private com.eep.bo.deploy.service.PayTaxInfoService taxInfo;

	@RequestMapping(value = "/admin/pay/saveBonusItemData.do", method = RequestMethod.POST)
	public ModelAndView saveBonusItemData(@RequestParam Map<String, Object> param, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			if (!canPay(id)) throw new IllegalArgumentException("상여는 급여 권한이 있어야 고칠 수 있습니다.");
			Object staff = param.get("ITEM_SQ") == null || String.valueOf(param.get("ITEM_SQ")).isEmpty() ? param.get("STAFF_SQ") : payrollService.bonusItemStaff(Long.parseLong(String.valueOf(param.get("ITEM_SQ"))));
			secret.view(id).guard(staff);
			param.put("STAFF_SQ", staff);
			return payrollService.saveBonusItem(param, id);
		});
	}

	@RequestMapping(value = "/admin/pay/deleteBonusItemData.do", method = RequestMethod.POST)
	public ModelAndView deleteBonusItemData(@RequestParam("ITEM_SQ") long itemSq, @RequestParam("YM") String ym, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			if (!canPay(id)) throw new IllegalArgumentException("상여는 급여 권한이 있어야 고칠 수 있습니다.");
			secret.view(id).guard(payrollService.bonusItemStaff(itemSq));
			payrollService.deleteBonusItem(itemSq, ym, id);
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/pay/stopBonusItemData.do", method = RequestMethod.POST)
	public ModelAndView stopBonusItemData(@RequestParam("ITEM_SQ") long itemSq, @RequestParam("YM") String ym, HttpSession session) {
		return run(() -> {
			String id = loginId(session);
			if (!canPay(id)) throw new IllegalArgumentException("상여는 급여 권한이 있어야 고칠 수 있습니다.");
			secret.view(id).guard(payrollService.bonusItemStaff(itemSq));
			payrollService.stopBonusItem(itemSq, ym, id);
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/pay/payDatesData.do", method = RequestMethod.POST)
	public ModelAndView payDatesData(@RequestParam("FROM") String from, @RequestParam("TO") String to) {
		return run(() -> payrollService.payDates(from, to));
	}

	@RequestMapping(value = "/admin/pay/payDateData.do", method = RequestMethod.POST)
	public ModelAndView payDateData(@RequestParam("YM") String ym, @RequestParam("PAY_DT") String date, HttpSession session) {
		return run(() -> {
			payrollService.payDate(ym, date, loginId(session));
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/pay/memoListData.do", method = RequestMethod.POST)
	public ModelAndView memoListData(@RequestParam("STAFF_SQ") int staffSq, @RequestParam(value = "YM", required = false) String ym, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			Map<String, Object> out = new java.util.HashMap<>();
			out.put("list", payrollService.memos(staffSq, ym));
			out.put("me", loginId(session));
			return out;
		});
	}

	@RequestMapping(value = "/admin/pay/saveMemoData.do", method = RequestMethod.POST)
	public ModelAndView saveMemoData(@RequestParam("YM") String ym, @RequestParam("STAFF_SQ") int staffSq, @RequestParam("CONTENT") String content, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			payrollService.addMemo(ym, staffSq, content, loginId(session));
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/pay/deleteMemoData.do", method = RequestMethod.POST)
	public ModelAndView deleteMemoData(@RequestParam("MEMO_SQ") long memoSq, HttpSession session) {
		return run(() -> {
			payrollService.deleteMemo(memoSq, loginId(session));
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/pay/changeListData.do", method = RequestMethod.POST)
	public ModelAndView changeListData(@RequestParam("STAFF_SQ") int staffSq, @RequestParam(value = "YM", required = false) String ym, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			return payrollService.changes(staffSq, ym);
		});
	}

	@RequestMapping(value = "/admin/pay/revertData.do", method = RequestMethod.POST)
	public ModelAndView revertData(@RequestParam("CHG_SQ") long chgSq, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(secret.staffOfChange(chgSq));
			payrollService.revert(chgSq, loginId(session));
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/pay/saveFieldData.do", method = RequestMethod.POST)
	public ModelAndView saveFieldData(@RequestParam Map<String, Object> param, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(param.get("STAFF_SQ"));
			payrollService.saveField(param, loginId(session));
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/pay/closeData.do", method = RequestMethod.POST)
	public ModelAndView closeData(@RequestParam("YM") String ym, @RequestParam("CLOSE") boolean close, @RequestParam(value = "REASON", defaultValue = "") String reason, HttpSession session) {
		return run(() -> {
			payrollService.setClosed(ym, close, reason, loginId(session));
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/pay/importPreviewData.do", method = RequestMethod.POST)
	public ModelAndView importPreviewData(@RequestParam("YM") String ym, MultipartHttpServletRequest request, HttpSession session) {
		return run(() -> {
			List<byte[]> data = new ArrayList<>();
			for (MultipartFile f : request.getFiles("files")) {
				if (!f.isEmpty()) {
					Upload.check(f, Upload.EXCEL);
					data.add(f.getBytes());
				}
			}
			return secret.view(loginId(session)).filterMap(payrollService.importPreview(ym, data, new SessionMap(session)), "rows");
		});
	}

	@RequestMapping(value = "/admin/pay/importApplyData.do", method = RequestMethod.POST)
	public ModelAndView importApplyData(@RequestParam Map<String, Object> param, HttpSession session) {
		return run(() -> {
			// 짝 없는 줄에 직접 고른 직원(LINK_n)도 숨긴 시크릿 직원이면 막는다(자동 짝 줄은 미리보기에서 이미 걸러짐)
			SecretFilter.View v = secret.view(loginId(session));
			param.forEach((k, val) -> { if (k.startsWith("LINK_") && val != null && !String.valueOf(val).isEmpty()) v.guard(val); });
			return payrollService.importApply(String.valueOf(param.get("YM")), param, new SessionMap(session), loginId(session));
		});
	}

	// ── 상여관리 (조건) · 직원관리 상여 토글 ──

	@RequestMapping("/admin/bonus/openBonusList.do")
	public ModelAndView openBonusList() {
		return new ModelAndView("bo/deploy/bonus_list");
	}

	@RequestMapping(value = "/admin/bonus/bonusListData.do", method = RequestMethod.POST)
	public ModelAndView bonusListData(HttpSession session) {
		return run(() -> {
			SecretFilter.View v = secret.view(loginId(session));
			Map<String, Object> out = v.filterMap(bonusService.list(), "applies");
			if (!v.secret) {
				// 적용 인원도 보이는 사람만 센다
				@SuppressWarnings("unchecked")
				List<Map<String, Object>> applies = (List<Map<String, Object>>) out.get("applies");
				@SuppressWarnings("unchecked")
				List<Map<String, Object>> items = (List<Map<String, Object>>) out.get("items");
				items.forEach(b -> b.put("APPLY_CNT", applies.stream().filter(a -> String.valueOf(a.get("BONUS_SQ")).equals(String.valueOf(b.get("BONUS_SQ")))).count()));
			}
			return out;
		});
	}

	@RequestMapping(value = "/admin/bonus/saveBonusData.do", method = RequestMethod.POST)
	public ModelAndView saveBonusData(@RequestParam Map<String, Object> param, HttpSession session) {
		return run(() -> {
			bonusService.save(param, loginId(session));
			return "OK";
		});
	}

	/** 계약 형태별 기본을 바꾸면 새로 켜질·꺼질 사람(저장 전 미리보기). TYPE_DEF = "REGULAR:,SPECIAL:300000" */
	@RequestMapping(value = "/admin/bonus/bonusTypePreviewData.do", method = RequestMethod.POST)
	public ModelAndView bonusTypePreviewData(@RequestParam(value = "BONUS_SQ", required = false) String bonusSq, @RequestParam(value = "TYPE_DEF", required = false) String typeDef) {
		return run(() -> bonusService.typePreview(bonusSq, typeDef));
	}

	@RequestMapping(value = "/admin/bonus/useBonusData.do", method = RequestMethod.POST)
	public ModelAndView useBonusData(@RequestParam("BONUS_SQ") int bonusSq, @RequestParam("USE_YN") String use, HttpSession session) {
		return run(() -> {
			bonusService.setUse(bonusSq, "Y".equals(use), loginId(session));
			return "OK";
		});
	}

	/** 삭제를 막는 직원 명단. 시크릿 직원은 볼 수 있는 계정에게만, 아니면 몇 명인지만(HIDDEN) */
	@RequestMapping(value = "/admin/bonus/bonusHoldersData.do", method = RequestMethod.POST)
	public ModelAndView bonusHoldersData(@RequestParam("BONUS_SQ") int bonusSq, HttpSession session) {
		return run(() -> {
			List<Map<String, Object>> all = bonusService.holders(bonusSq);
			int total = all.size();
			Map<String, Object> out = new HashMap<>();
			List<Map<String, Object>> list = secret.view(loginId(session)).filter(all);
			out.put("list", list);
			out.put("HIDDEN", total - list.size());
			return out;
		});
	}

	@RequestMapping(value = "/admin/bonus/deleteBonusData.do", method = RequestMethod.POST)
	public ModelAndView deleteBonusData(@RequestParam("BONUS_SQ") int bonusSq) {
		return run(() -> {
			bonusService.delete(bonusSq);
			return "OK";
		});
	}

	/** 직원관리 화면이 부른다. 상여관리 권한이 없으면 인터셉터가 막아 칩 열이 안 생긴다 */
	@RequestMapping(value = "/admin/bonus/staffBonusData.do", method = RequestMethod.POST)
	public ModelAndView staffBonusData(HttpSession session) {
		return run(() -> {
			SecretFilter.View v = secret.view(loginId(session));
			Map<String, Object> out = v.filterMap(bonusService.staffData(), "applies", "staff");
			@SuppressWarnings("unchecked")
			List<Map<String, Object>> plans = (List<Map<String, Object>>) out.get("plans");
			v.filter(plans, "PERSON_SQ");
			v.filter(plans, "RECIPIENT_SQ");
			return out;
		});
	}

	@RequestMapping(value = "/admin/bonus/applyBonusData.do", method = RequestMethod.POST)
	public ModelAndView applyBonusData(@RequestParam Map<String, Object> param, HttpSession session) {
		return run(() -> {
			SecretFilter.View v = secret.view(loginId(session));
			v.guard(param.get("STAFF_SQ"));
			v.guard(param.get("REFERRER_SQ"));
			bonusService.apply(param, loginId(session));
			return "OK";
		});
	}

	// ── 인재추천: 투입현황·급여관리·직원관리가 각자 메뉴 권한 경로로 부른다 ──

	@RequestMapping(value = { "/admin/deploy/referralData.do", "/admin/pay/referralData.do", "/admin/staff/referralData.do" }, method = RequestMethod.POST)
	public ModelAndView referralData(HttpSession session) {
		return run(() -> {
			SecretFilter.View v = secret.view(loginId(session));
			Map<String, Object> out = v.filterMap(bonusService.referrals(), "links", "staff");
			@SuppressWarnings("unchecked")
			List<Map<String, Object>> links = (List<Map<String, Object>>) out.get("links");
			v.filter(links, "REFERRER_SQ");
			return out;
		});
	}

	@RequestMapping(value = { "/admin/deploy/referrerSaveData.do", "/admin/pay/referrerSaveData.do", "/admin/staff/referrerSaveData.do" }, method = RequestMethod.POST)
	public ModelAndView referrerSaveData(@RequestParam("STAFF_SQ") int staffSq, @RequestParam(value = "REFERRER_SQ", required = false) String referrerSq, HttpSession session) {
		return run(() -> {
			SecretFilter.View v = secret.view(loginId(session));
			v.guard(staffSq);
			v.guard(referrerSq == null || referrerSq.trim().isEmpty() ? null : referrerSq.trim());
			bonusService.setReferrer(staffSq, referrerSq, loginId(session));
			return "OK";
		});
	}

	/** 추천 연결의 지급 방식 틀 바꾸기(12/3) */
	@RequestMapping(value = { "/admin/deploy/referralRuleData.do", "/admin/pay/referralRuleData.do", "/admin/staff/referralRuleData.do" }, method = RequestMethod.POST)
	public ModelAndView referralRuleData(@RequestParam("STAFF_SQ") int staffSq, @RequestParam("BONUS_SQ") int bonusSq, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			bonusService.setReferralRule(staffSq, bonusSq, loginId(session));
			return "OK";
		});
	}

	/** 「1회성」·「매월」 틀: 이 추천 연결의 금액 */
	@RequestMapping(value = { "/admin/deploy/referralRuleAmtData.do", "/admin/pay/referralRuleAmtData.do", "/admin/staff/referralRuleAmtData.do" }, method = RequestMethod.POST)
	public ModelAndView referralRuleAmtData(@RequestParam("STAFF_SQ") int staffSq, @RequestParam("AMT") String amt, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			bonusService.setReferralAmt(staffSq, amt, loginId(session));
			return "OK";
		});
	}

	/** STOP=Y 지급중지(사유 필수) / N 다시 지급. MONTHS = 회차 또는 ALL. YM 이 있으면 STAFF_SQ 는 받는 사람(급여관리 「퇴사한 추천인」 줄) */
	@RequestMapping(value = { "/admin/deploy/referralStopData.do", "/admin/pay/referralStopData.do", "/admin/staff/referralStopData.do" }, method = RequestMethod.POST)
	public ModelAndView referralStopData(@RequestParam("STAFF_SQ") int staffSq, @RequestParam(value = "MONTHS", required = false) String months,
			@RequestParam(value = "YM", required = false) String ym, @RequestParam("STOP") String stop, @RequestParam(value = "REASON", required = false) String reason, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			bonusService.stop(staffSq, months, ym, "Y".equals(stop), reason, loginId(session));
			return "OK";
		});
	}

	/** 회차 조정: MONTHS = 회차 또는 NEW(추가), AMT·YM(비면 기본), REASON 필수, DEL=Y 면 조정 지움 */
	@RequestMapping(value = { "/admin/deploy/referralAdjData.do", "/admin/pay/referralAdjData.do", "/admin/staff/referralAdjData.do" }, method = RequestMethod.POST)
	public ModelAndView referralAdjData(@RequestParam("STAFF_SQ") int staffSq, @RequestParam("MONTHS") String months, @RequestParam(value = "AMT", required = false) String amt,
			@RequestParam(value = "YM", required = false) String ym, @RequestParam(value = "REASON", required = false) String reason, @RequestParam(value = "DEL", required = false) String del, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			bonusService.adjust(staffSq, months, amt, ym, reason, "Y".equals(del), loginId(session));
			return "OK";
		});
	}

	// ── 상여·인재추천 결정할 것(12/2): 급여 권한 경로 ──

	@RequestMapping(value = "/admin/pay/bonusDueData.do", method = RequestMethod.POST)
	public ModelAndView bonusDueData(HttpSession session) {
		return run(() -> {
			SecretFilter.View v = secret.view(loginId(session));
			List<Map<String, Object>> list = bonusService.due();
			v.filter(list, "PERSON_SQ");
			v.filter(list, "RECIPIENT_SQ");
			return list;
		});
	}

	/** HOW = PAY 지급 · NEXT 다음 달로 · STOP 지급 안 함(사유 필수). PERSON_SQ = 조건을 따지는 사람(인재추천이면 추천인재) */
	@RequestMapping(value = "/admin/pay/bonusDecideData.do", method = RequestMethod.POST)
	public ModelAndView bonusDecideData(@RequestParam("BONUS_SQ") int bonusSq, @RequestParam("PERSON_SQ") int personSq, @RequestParam("MONTHS") String months,
			@RequestParam("HOW") String how, @RequestParam(value = "REASON", required = false) String reason, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(personSq);
			bonusService.decide(bonusSq, personSq, months, how, reason, loginId(session));
			return "OK";
		});
	}

	/** 회차 상태 사유 고치기(12/3): 미지급·익월이관·지급누락·지급완료 */
	@RequestMapping(value = { "/admin/pay/bonusReasonData.do", "/admin/bonus/bonusReasonData.do", "/admin/deploy/bonusReasonData.do", "/admin/staff/bonusReasonData.do" }, method = RequestMethod.POST)
	public ModelAndView bonusReasonData(@RequestParam("BONUS_SQ") int bonusSq, @RequestParam("PERSON_SQ") int personSq, @RequestParam("MONTHS") String months,
			@RequestParam("REASON") String reason, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(personSq);
			bonusService.reason(bonusSq, personSq, months, reason, loginId(session));
			return "OK";
		});
	}

	// ── 도움 ──

	private boolean canStaff(String loginId) {
		return systemService.access(loginId).allows("/admin/staff/saveStaffFieldData.do");
	}

	private boolean canPay(String loginId) {
		return systemService.access(loginId).allows(PAY_PAGE);
	}

	/** 서비스가 세션을 Map 으로만 다루게 한다 */
	@SuppressWarnings("serial")
	private static class SessionMap extends java.util.AbstractMap<String, Object> {
		private final HttpSession session;

		SessionMap(HttpSession session) {
			this.session = session;
		}

		@Override
		public Object get(Object key) {
			return session.getAttribute(String.valueOf(key));
		}

		@Override
		public Object put(String key, Object value) {
			session.setAttribute(key, value);
			return null;
		}

		@Override
		public Object remove(Object key) {
			session.removeAttribute(String.valueOf(key));
			return null;
		}

		@Override
		public java.util.Set<Entry<String, Object>> entrySet() {
			return java.util.Collections.emptySet();
		}
	}

	private interface Call {
		Object run() throws Exception;
	}

	private static ModelAndView run(Call call) {
		try {
			return json("result", call.run());
		} catch (IllegalArgumentException e) {
			return json("error", e.getMessage());
		} catch (Exception e) {
			System.out.println("DEPLOY_ERROR " + e.getClass().getSimpleName() + " " + e.getMessage());
			return json("error", "처리하지 못했습니다. (" + e.getClass().getSimpleName() + ")");
		}
	}

	@SuppressWarnings("unchecked")
	private static String loginId(HttpSession session) {
		Map<String, Object> info = (Map<String, Object>) session.getAttribute("loginInfo");
		List<Map<String, Object>> list = (List<Map<String, Object>>) info.get("loginInfo");
		return (String) list.get(0).get("emplyId");
	}

	private static ModelAndView json(String key, Object value) {
		ModelAndView mv = new ModelAndView("jsonView");
		mv.addObject(key, value);
		return mv;
	}
}
