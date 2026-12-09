package com.eep.bo.equipment.controller;

import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.multipart.MultipartFile;

import com.common.upload.Upload;
import org.springframework.web.servlet.ModelAndView;

import com.eep.bo.equipment.service.BoEquipmentService;

/** 장비 - 장비대장, 전수조사, 대여증서. 권한은 /admin/** 인터셉터가 맡고 쓰기는 POST 만 받는다 */
@Controller
public class BoEquipmentController {

	@Autowired
	private BoEquipmentService service;

	@RequestMapping("/admin/equipment/openEquipmentList.do")
	public ModelAndView openEquipmentList() {
		return new ModelAndView("bo/equipment/equipment_list");
	}

	@RequestMapping("/admin/equipment/openAuditList.do")
	public ModelAndView openAuditList() {
		return new ModelAndView("bo/equipment/audit_list");
	}

	@RequestMapping(value = "/admin/equipment/equipmentListData.do", method = RequestMethod.POST)
	public ModelAndView equipmentListData() {
		return call(service::list);
	}

	@RequestMapping(value = "/admin/equipment/equipmentCardData.do", method = RequestMethod.POST)
	public ModelAndView equipmentCardData(@RequestParam("EQP_SQ") int eqpSq) {
		return call(() -> service.card(eqpSq));
	}

	@RequestMapping(value = "/admin/equipment/saveEquipmentFieldData.do", method = RequestMethod.POST)
	public ModelAndView saveEquipmentFieldData(@RequestParam Map<String, Object> param, HttpSession session) {
		return write(param, session, () -> service.saveField(param));
	}

	@RequestMapping(value = "/admin/equipment/insertEquipmentData.do", method = RequestMethod.POST)
	public ModelAndView insertEquipmentData(@RequestParam Map<String, Object> param, HttpSession session) {
		param.put("UPDT_EMPLY_ID", loginId(session));
		return call(() -> service.insert(param));
	}

	@RequestMapping(value = "/admin/equipment/deleteEquipmentData.do", method = RequestMethod.POST)
	public ModelAndView deleteEquipmentData(@RequestParam("EQP_SQ") int eqpSq) {
		return call(() -> { service.delete(eqpSq); return "OK"; });
	}

	@RequestMapping(value = "/admin/equipment/suggestNoData.do", method = RequestMethod.POST)
	public ModelAndView suggestNoData(@RequestParam("TYPE_CD") String type) {
		return call(() -> service.suggestNo(type));
	}

	@RequestMapping(value = "/admin/equipment/rentEquipmentData.do", method = RequestMethod.POST)
	public ModelAndView rentEquipmentData(@RequestParam Map<String, Object> param, HttpSession session) {
		param.put("UPDT_EMPLY_ID", loginId(session));
		return call(() -> service.rent(param));
	}

	@RequestMapping(value = "/admin/equipment/returnEquipmentData.do", method = RequestMethod.POST)
	public ModelAndView returnEquipmentData(@RequestParam Map<String, Object> param, HttpSession session) {
		return write(param, session, () -> service.returnRents(param));
	}

	@RequestMapping(value = "/admin/equipment/disposeEquipmentData.do", method = RequestMethod.POST)
	public ModelAndView disposeEquipmentData(@RequestParam Map<String, Object> param, HttpSession session) {
		return write(param, session, () -> service.dispose(param));
	}

	@RequestMapping(value = "/admin/equipment/saveRentFieldData.do", method = RequestMethod.POST)
	public ModelAndView saveRentFieldData(@RequestParam Map<String, Object> param, HttpSession session) {
		return write(param, session, () -> service.saveRentField(param));
	}

	@RequestMapping(value = "/admin/equipment/addIssueData.do", method = RequestMethod.POST)
	public ModelAndView addIssueData(@RequestParam Map<String, Object> param, HttpSession session) {
		return write(param, session, () -> service.addIssue(param));
	}

	@RequestMapping(value = "/admin/equipment/uploadFileData.do", method = RequestMethod.POST)
	public ModelAndView uploadFileData(@RequestParam("EQP_SQ") int eqpSq, @RequestParam("DOC_CD") String doc, @RequestParam("file") MultipartFile file, HttpSession session) {
		Upload[] u = new Upload[1];
		return Upload.noted(call(() -> { u[0] = Upload.of(file); service.uploadFile(eqpSq, doc, u[0].name, u[0].mime, u[0].data, loginId(session)); return "OK"; }), u);
	}

	@RequestMapping(value = "/admin/equipment/deleteFileData.do", method = RequestMethod.POST)
	public ModelAndView deleteFileData(@RequestParam Map<String, Object> param, HttpSession session) {
		return write(param, session, () -> service.deleteFile(param));
	}

	@RequestMapping(value = "/admin/equipment/staffEquipmentData.do", method = RequestMethod.POST)
	public ModelAndView staffEquipmentData(@RequestParam("STAFF_SQ") int staffSq) {
		return call(() -> service.staffEquipment(staffSq));
	}

	@RequestMapping(value = "/admin/equipment/saveSealData.do", method = RequestMethod.POST)
	public ModelAndView saveSealData(@RequestParam("IMG") String image, HttpSession session) {
		return call(() -> { service.saveSeal(image, loginId(session)); return "OK"; });
	}

	// ── 전수조사 ──

	@RequestMapping(value = "/admin/equipment/auditListData.do", method = RequestMethod.POST)
	public ModelAndView auditListData() {
		return call(service::audits);
	}

	@RequestMapping(value = "/admin/equipment/createAuditData.do", method = RequestMethod.POST)
	public ModelAndView createAuditData(@RequestParam("AUDIT_YM") String ym, HttpSession session) {
		return call(() -> service.createAudit(ym, loginId(session)));
	}

	@RequestMapping(value = "/admin/equipment/auditDetailData.do", method = RequestMethod.POST)
	public ModelAndView auditDetailData(@RequestParam("AUDIT_SQ") int auditSq) {
		return call(() -> service.auditDetail(auditSq));
	}

	/** 조사 제외 장비(지금 기준). 주소가 *udit* 라 전수조사 권한으로 열린다 */
	@RequestMapping(value = "/admin/equipment/auditExclData.do", method = RequestMethod.POST)
	public ModelAndView auditExclData() {
		return call(() -> service.auditExcl());
	}

	@RequestMapping(value = "/admin/equipment/saveAuditResultData.do", method = RequestMethod.POST)
	public ModelAndView saveAuditResultData(@RequestParam Map<String, Object> param, HttpSession session) {
		return write(param, session, () -> service.saveAuditResult(param));
	}

	/** 체크한 장비의 결과를 한 번에 바꾼다. 메모(NOTE)는 그대로 둔다 */
	@RequestMapping(value = "/admin/equipment/saveAuditResultsData.do", method = RequestMethod.POST)
	public ModelAndView saveAuditResultsData(@RequestParam("AUDIT_SQ") int auditSq, @RequestParam("RESULT_CD") String result,
			@RequestParam(value = "EQP_SQ", required = false) int[] eqpSqs, HttpSession session) {
		return call(() -> service.saveAuditResults(auditSq, result, eqpSqs, loginId(session)));
	}

	@RequestMapping(value = "/admin/equipment/closeAuditData.do", method = RequestMethod.POST)
	public ModelAndView closeAuditData(@RequestParam("AUDIT_SQ") int auditSq) {
		return call(() -> { service.closeAudit(auditSq); return "OK"; });
	}

	/** AGAIN=Y 면 제출 안 한 사람 모두에게 새 링크로 다시, 아니면 아직 안 받은 사람만 */
	@RequestMapping(value = "/admin/equipment/sendAuditMailData.do", method = RequestMethod.POST)
	public ModelAndView sendAuditMailData(@RequestParam("AUDIT_SQ") int auditSq, @RequestParam(value = "AGAIN", required = false) String again, @RequestParam(value = "STAFF", required = false) String staff) {
		return call(() -> service.sendAuditMails(auditSq, "Y".equals(again), staff));
	}

	/** 전수조사 보고서 PDF: 화면이 만든 보고서 모델(JSON)을 그대로 그린다(주소에 udit 가 있어 전수조사 권한으로 열린다) */
	@RequestMapping(value = "/admin/equipment/auditReportPdf.do", method = RequestMethod.POST)
	public void auditReportPdf(@RequestParam("TITLE") String title, @RequestParam("MODEL") String model, javax.servlet.http.HttpServletResponse res) throws java.io.IOException {
		if (model.length() > 200000) { res.sendError(400, "보고서가 너무 깁니다."); return; }
		Map<String, Object> m;
		try {
			m = new org.codehaus.jackson.map.ObjectMapper().readValue(model, new org.codehaus.jackson.type.TypeReference<Map<String, Object>>() { });
		} catch (java.io.IOException e) { res.sendError(400, "보고서 형식이 맞지 않습니다."); return; }
		byte[] pdf = com.eep.bo.equipment.service.AuditReportPdf.build(m);
		String file = java.net.URLEncoder.encode(title.replaceAll("[\\\\/:*?\"<>|\\r\\n]", "_") + ".pdf", "UTF-8").replace("+", "%20");
		res.setContentType("application/pdf");
		res.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + file);
		res.setContentLength(pdf.length);
		res.getOutputStream().write(pdf);
	}

	/** 시험 메일을 받을 내 메일 주소(보내기 전 확인 창에 보인다) */
	@RequestMapping(value = "/admin/equipment/auditTestMailData.do", method = RequestMethod.POST)
	public ModelAndView auditTestMailData(HttpSession session) {
		return call(() -> service.loginMail(loginId(session)));
	}

	/** 고른 대여자에게 갈 메일을 내 메일로 [테스트]. 실제 기록은 바뀌지 않는다 */
	@RequestMapping(value = "/admin/equipment/sendAuditTestData.do", method = RequestMethod.POST)
	public ModelAndView sendAuditTestData(@RequestParam("AUDIT_SQ") int auditSq, @RequestParam("STAFF_SQ") int staffSq, HttpSession session) {
		return call(() -> service.sendAuditTest(auditSq, staffSq, loginId(session)));
	}

	// ── 전수조사 메일 링크: /admin 밖이라 로그인 없이 열린다. 토큰이 그 회차·그 사람 장비만 허락한다 ──

	@RequestMapping(value = "/equipment/audit.do", method = RequestMethod.GET)
	public ModelAndView auditLink(@RequestParam(value = "t", required = false) String token, javax.servlet.http.HttpServletResponse response) {
		response.setHeader("Cache-Control", "no-store");
		response.setHeader("Referrer-Policy", "no-referrer");
		response.setHeader("X-Robots-Tag", "noindex");
		ModelAndView mv = new ModelAndView("bo/equipment/audit_link");
		mv.addObject("view", service.auditLinkView(token));
		mv.addObject("token", token);
		return mv;
	}

	/** ITEMS: [{EQP_SQ, RESULT_CD, NOTE}] JSON. 쉼표가 든 특이사항이 배열로 쪼개지지 않게 JSON 한 칸으로 받는다 */
	@RequestMapping(value = "/equipment/auditLinkData.do", method = RequestMethod.POST)
	public ModelAndView auditLinkData(@RequestParam("t") String token, @RequestParam("ITEMS") String items) {
		return call(() -> {
			List<Map<String, Object>> list;
			try {
				list = new org.codehaus.jackson.map.ObjectMapper().readValue(items, new org.codehaus.jackson.type.TypeReference<List<Map<String, Object>>>() { });
			} catch (java.io.IOException e) {
				throw new IllegalArgumentException("보낸 내용이 올바르지 않습니다.");
			}
			return service.auditLinkSubmit(token, list);
		});
	}

	// ── 대여증서 ──

	@RequestMapping("/admin/equipment/certificate.do")
	public ModelAndView certificate(@RequestParam("group") String group) {
		ModelAndView mv = new ModelAndView("bo/equipment/certificate");
		Map<String, Object> cert = service.certificate(group);
		mv.addObject("cert", cert);
		// 계정이 있는 직원은 본인 로그인으로 서명한다. 담당자 화면 서명은 게스트만
		mv.addObject("canSign", cert.get("sign") == null && Boolean.TRUE.equals(cert.get("guest")));
		mv.addObject("canUpload", cert.get("sign") == null);
		mv.addObject("signUrl", "/admin/equipment/signCertificateData.do");
		return mv;
	}

	@RequestMapping(value = "/admin/equipment/signCertificateData.do", method = RequestMethod.POST)
	public ModelAndView signCertificateData(@RequestParam("group") String group, @RequestParam("IMG") String image, HttpServletRequest request, HttpSession session) {
		return call(() -> {
			if (!Boolean.TRUE.equals(service.certificate(group).get("guest"))) throw new IllegalArgumentException("계정이 있는 직원은 홈페이지의 내 장비에서 직접 서명해야 합니다.");
			service.sign(group, image, loginId(session), "GUEST", ip(request));
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/equipment/uploadSignedData.do", method = RequestMethod.POST)
	public ModelAndView uploadSignedData(@RequestParam("group") String group, @RequestParam("file") MultipartFile file, HttpServletRequest request, HttpSession session) {
		Upload[] u = new Upload[1];
		return Upload.noted(call(() -> { u[0] = Upload.of(file); service.uploadSigned(group, u[0].name, u[0].mime, u[0].data, loginId(session), ip(request)); return "OK"; }), u);
	}

	public static String ip(HttpServletRequest request) {
		String forwarded = request.getHeader("X-Forwarded-For");
		return forwarded != null && !forwarded.isEmpty() ? forwarded.split(",")[0].trim() : request.getRemoteAddr();
	}

	private interface Call {
		Object run() throws Exception;
	}

	private ModelAndView write(Map<String, Object> param, HttpSession session, Runnable action) {
		param.put("UPDT_EMPLY_ID", loginId(session));
		return call(() -> { action.run(); return "OK"; });
	}

	/** 드라이브 응답 본문(토큰·경로가 섞일 수 있음)은 화면에 내보내지 않는다 */
	private static ModelAndView call(Call call) {
		ModelAndView mv = new ModelAndView("jsonView");
		try {
			mv.addObject("result", call.run());
		} catch (IllegalArgumentException e) {
			mv.addObject("error", e.getMessage());
		} catch (DataIntegrityViolationException e) {
			mv.addObject("error", "이미 사용 중인 번호이거나 이미 처리된 건입니다. 입력이 너무 길어도 저장되지 않습니다.");
		} catch (HttpStatusCodeException e) {
			mv.addObject("error", "구글 드라이브 처리에 실패했습니다. (" + e.getStatusCode().value() + ") 내 연동의 드라이브 연결과 내 구글 계정의 폴더 권한을 확인해 주세요.");
		} catch (Exception e) {
			System.out.println("EQUIPMENT_ERROR " + e.getClass().getSimpleName());
			mv.addObject("error", "처리하지 못했습니다. (" + e.getClass().getSimpleName() + ")");
		}
		return mv;
	}

	@SuppressWarnings("unchecked")
	private static String loginId(HttpSession session) {
		Map<String, Object> info = (Map<String, Object>) session.getAttribute("loginInfo");
		List<Map<String, Object>> list = (List<Map<String, Object>>) info.get("loginInfo");
		return (String) list.get(0).get("emplyId");
	}
}
