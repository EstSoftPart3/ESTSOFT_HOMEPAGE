package com.eep.bo.deploy.controller;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import com.eep.bo.deploy.service.PayslipService;
import com.eep.bo.deploy.service.SecretFilter;

/**
 * 급여관리 화면의 「급여명세서」·「세무서 자료」 탭(/admin/pay/slip, 급여관리 메뉴의 /admin/pay/** 권한을 같이 쓴다). 권한은 메뉴의 AUTH_PATTERN 으로 인터셉터가 막고,
 * 시크릿 직원은 급여관리와 같이 시크릿 계정에게만 보이고 그 밖의 요청은 거부한다.
 */
@Controller
public class BoPayslipController {

	@Autowired
	private PayslipService service;

	@Autowired
	private SecretFilter secret;

	@Autowired
	private com.eep.bo.equipment.service.BoEquipmentService equipment;

	@RequestMapping("/admin/pay/slip/openPayslipList.do")
	public ModelAndView openPayslipList() {
		return new ModelAndView("bo/deploy/payslip_list");
	}

	@RequestMapping(value = "/admin/pay/slip/listData.do", method = RequestMethod.POST)
	public ModelAndView listData(@RequestParam("YM") String ym, HttpSession session) {
		return run(() -> {
			SecretFilter.View v = secret.view(loginId(session));
			Map<String, Object> out = v.filterMap(service.list(ym), "rows");
			out.put("secretViewer", v.secret);
			return out;
		});
	}

	/** 발송 마감·해제(CLOSE=Y|N). 메일은 안 보내고 그 달을 보낸 것으로만 친다 */
	@RequestMapping(value = "/admin/pay/slip/closeData.do", method = RequestMethod.POST)
	public ModelAndView closeData(@RequestParam("YM") String ym, @RequestParam("CLOSE") String close, HttpSession session) {
		return run(() -> {
			service.closeSlip(ym, "Y".equals(close), loginId(session));
			return service.slipClosed(ym);
		});
	}

	@RequestMapping(value = "/admin/pay/slip/mailPreviewData.do", method = RequestMethod.POST)
	public ModelAndView mailPreviewData(@RequestParam("YM") String ym, @RequestParam("STAFF_SQ") int staffSq, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			return service.mailPreview(ym, staffSq);
		});
	}

	/** 👁 암호 보기: 그 사람의 PDF 암호(생년월일 8자리)만. 목록에는 싣지 않는다 */
	@RequestMapping(value = "/admin/pay/slip/pwData.do", method = RequestMethod.POST)
	public ModelAndView pwData(@RequestParam("STAFF_SQ") int staffSq, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			return service.password(staffSq);
		});
	}

	@RequestMapping(value = "/admin/pay/slip/openYmData.do", method = RequestMethod.POST)
	public ModelAndView openYmData() {
		return run(() -> service.firstOpenYm());
	}

	/** 미리보기: 암호 없는 PDF 를 브라우저에서 바로 본다 */
	@RequestMapping(value = "/admin/pay/slip/preview.do", method = RequestMethod.GET)
	public void preview(@RequestParam("YM") String ym, @RequestParam("STAFF_SQ") int staffSq, HttpSession session, HttpServletResponse response) throws IOException {
		try {
			secret.view(loginId(session)).guard(staffSq);
			Map<String, Object> slip = service.slip(ym, staffSq);
			write(response, service.pdf(slip, false), "application/pdf", "inline", PayslipService.fileName(slip));
		} catch (IllegalArgumentException e) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}

	/** 고른 사람들의 암호 걸린 PDF 묶음 */
	@RequestMapping(value = "/admin/pay/slip/zip.do", method = RequestMethod.POST)
	public void zip(@RequestParam("YM") String ym, @RequestParam("STAFF_SQ") String staffSqs, HttpSession session, HttpServletResponse response) throws IOException {
		try {
			SecretFilter.View v = secret.view(loginId(session));
			List<String> sqs = new ArrayList<>(Arrays.asList(staffSqs.split(",")));
			sqs.removeIf(s -> !s.matches("\\d+"));
			sqs.forEach(v::guard);
			write(response, service.zip(ym, sqs), "application/zip", "attachment", Integer.parseInt(ym.substring(5)) + "월 급여명세서.zip");
		} catch (IllegalArgumentException e) {
			response.setContentType("text/plain; charset=UTF-8");
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			response.getWriter().write(e.getMessage());
		}
	}

	@RequestMapping(value = "/admin/pay/slip/sendData.do", method = RequestMethod.POST)
	public ModelAndView sendData(@RequestParam("YM") String ym, @RequestParam("STAFF_SQ") int staffSq, HttpServletRequest request, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			return service.send(ym, staffSq, baseUrl(request), loginId(session));
		});
	}

	/** 예약발송: 고른 사람(STAFF_SQ 여러 개)을 SEND_AT(서울 'yyyy-MM-ddTHH:mm')에 */
	@RequestMapping(value = "/admin/pay/slip/reserveData.do", method = RequestMethod.POST)
	public ModelAndView reserveData(@RequestParam("YM") String ym, @RequestParam("STAFF_SQ") List<Integer> staffSqs, @RequestParam("SEND_AT") String sendAt, HttpServletRequest request, HttpSession session) {
		return run(() -> {
			SecretFilter.View v = secret.view(loginId(session));
			staffSqs.forEach(v::guard);
			return service.reserve(ym, staffSqs, sendAt, baseUrl(request), loginId(session));
		});
	}

	@RequestMapping(value = "/admin/pay/slip/rsvCancelData.do", method = RequestMethod.POST)
	public ModelAndView rsvCancelData(@RequestParam("YM") String ym, HttpSession session) {
		return run(() -> service.cancelReserve(ym, secret.view(loginId(session))::hides));
	}

	@RequestMapping(value = "/admin/pay/slip/logData.do", method = RequestMethod.POST)
	public ModelAndView logData(@RequestParam("YM") String ym, @RequestParam("STAFF_SQ") int staffSq, HttpSession session) {
		return run(() -> {
			secret.view(loginId(session)).guard(staffSq);
			return service.logs(ym, staffSq);
		});
	}

	// ── 보내는 메일 설정 ──

	@RequestMapping(value = "/admin/pay/slip/confData.do", method = RequestMethod.POST)
	public ModelAndView confData() {
		return run(() -> service.conf());
	}

	@RequestMapping(value = "/admin/pay/slip/saveBodyData.do", method = RequestMethod.POST)
	public ModelAndView saveBodyData(@RequestParam("SUBJECT") String subject, @RequestParam("BODY") String body, HttpSession session) {
		return run(() -> {
			service.saveBody(subject, body, loginId(session));
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/pay/slip/bodyVersionData.do", method = RequestMethod.POST)
	public ModelAndView bodyVersionData(@RequestParam("HIST_SQ") long histSq) {
		return run(() -> service.bodyVersion(histSq));
	}

	@RequestMapping(value = "/admin/pay/slip/revertBodyData.do", method = RequestMethod.POST)
	public ModelAndView revertBodyData(@RequestParam("HIST_SQ") long histSq, HttpSession session) {
		return run(() -> {
			service.revertBody(histSq, loginId(session));
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/pay/slip/testSendData.do", method = RequestMethod.POST)
	public ModelAndView testSendData(@RequestParam(value = "SUBJECT", defaultValue = "") String subject, @RequestParam(value = "BODY", defaultValue = "") String body,
			HttpServletRequest request, HttpSession session) {
		return run(() -> service.testSend(subject, body, baseUrl(request), loginId(session)));
	}

	// ── 회사 직인(장비 관리 대여증서와 같은 한 장) ──

	@RequestMapping(value = "/admin/pay/slip/sealData.do", method = RequestMethod.POST)
	public ModelAndView sealData() {
		return run(() -> service.sealImage());
	}

	@RequestMapping(value = "/admin/pay/slip/saveSealData.do", method = RequestMethod.POST)
	public ModelAndView saveSealData(@RequestParam("IMG") String image, HttpSession session) {
		return run(() -> {
			equipment.saveSeal(image, loginId(session));
			return "OK";
		});
	}

	// ── 세무서 자료 ──

	/** 그해 1월~YM 급여 엑셀. 시크릿 직원은 시크릿 계정이 받을 때만 들어간다 */
	@RequestMapping(value = "/admin/pay/slip/taxExcel.do", method = RequestMethod.GET)
	public void taxExcel(@RequestParam("YM") String ym, HttpSession session, HttpServletResponse response) throws IOException {
		try {
			SecretFilter.View v = secret.view(loginId(session));
			write(response, service.taxExcel(ym, v::hides), "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "attachment", PayslipService.taxFileName(ym));
		} catch (IllegalArgumentException | java.time.format.DateTimeParseException e) {
			response.setContentType("text/plain; charset=UTF-8");
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			response.getWriter().write(e.getMessage());
		}
	}

	/** 급여관리 「P4H 원천세」 탭 목록(엑셀과 같은 줄, 주민번호·계좌는 가린 값) */
	@RequestMapping(value = "/admin/pay/p4hTaxData.do", method = RequestMethod.POST)
	public ModelAndView p4hTaxData(@RequestParam("YM") String ym, HttpSession session) {
		return run(() -> service.p4hList(ym, secret.view(loginId(session))::hides));
	}

	@RequestMapping(value = "/admin/pay/p4hMailSaveData.do", method = RequestMethod.POST)
	public ModelAndView p4hMailSaveData(@RequestParam("SUBJECT") String subject, @RequestParam("BODY") String body, @RequestParam(value = "TO", required = false) String to, HttpSession session) {
		return run(() -> {
			service.saveP4hMailConf(subject, body, to, loginId(session));
			return "OK";
		});
	}

	/** TEST_TO 가 있으면 그 주소로만 시험 발송 */
	@RequestMapping(value = "/admin/pay/p4hMailSendData.do", method = RequestMethod.POST)
	public ModelAndView p4hMailSendData(@RequestParam("YM") String ym, @RequestParam(value = "TEST_TO", defaultValue = "") String testTo, HttpServletRequest request, HttpSession session) {
		return run(() -> service.sendP4h(ym, testTo, baseUrl(request), loginId(session), secret.view(loginId(session))::hides));
	}

	/** P4H 원천세 data sheet(고른 달 1장). 주민번호·계좌가 들어가므로 급여관리 권한(/admin/pay/**) 주소로 둔다 */
	@RequestMapping(value = "/admin/pay/p4hTaxExcel.do", method = RequestMethod.GET)
	public void p4hTaxExcel(@RequestParam("YM") String ym, HttpSession session, HttpServletResponse response) throws IOException {
		try {
			SecretFilter.View v = secret.view(loginId(session));
			write(response, service.p4hExcel(ym, v::hides), "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "attachment", com.eep.bo.deploy.service.P4hExcel.fileName(ym));
		} catch (IllegalArgumentException | java.time.format.DateTimeParseException e) {
			response.setContentType("text/plain; charset=UTF-8");
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			response.getWriter().write(e.getMessage());
		}
	}

	@RequestMapping(value = "/admin/pay/slip/taxConfData.do", method = RequestMethod.POST)
	public ModelAndView taxConfData(@RequestParam(value = "YM", required = false) String ym, HttpSession session) {
		return run(() -> {
			Map<String, Object> out = service.taxConf();
			if (ym != null) {
				// 그 달에 실제로 나갈 메일 미리보기. 시크릿 직원은 시크릿 계정에게만 들어간다
				out.put("preview", service.taxPreview(ym, loginId(session), secret.view(loginId(session))::hides));
			}
			return out;
		});
	}

	/** NOTE 는 YM 달의 특이사항. 안 보내면 그대로 둔다 */
	@RequestMapping(value = "/admin/pay/slip/saveTaxConfData.do", method = RequestMethod.POST)
	public ModelAndView saveTaxConfData(@RequestParam("SUBJECT") String subject, @RequestParam("BODY") String body, @RequestParam(value = "CC", defaultValue = "") String cc,
			@RequestParam(value = "CC_SELF", defaultValue = "Y") String ccSelf, @RequestParam(value = "YM", required = false) String ym, @RequestParam(value = "NOTE", required = false) String note,
			@RequestParam(value = "TO", required = false) String to, HttpSession session) {
		return run(() -> {
			service.saveTaxConf(subject, body, cc, "Y".equals(ccSelf), ym, ym == null ? null : note, to, loginId(session));
			return "OK";
		});
	}

	/** TEST_TO 가 있으면 그 주소로만 시험 발송 */
	@RequestMapping(value = "/admin/pay/slip/sendTaxData.do", method = RequestMethod.POST)
	public ModelAndView sendTaxData(@RequestParam("YM") String ym, @RequestParam(value = "TEST_TO", defaultValue = "") String testTo, HttpServletRequest request, HttpSession session) {
		return run(() -> {
			SecretFilter.View v = secret.view(loginId(session));
			return service.sendTax(ym, testTo, baseUrl(request), loginId(session), v::hides);
		});
	}

	// ── 도움 ──

	/** 메일 본문의 사이트 안 주소를 전체 주소로 바꿀 때 쓴다. 프록시 뒤라 전달된 머리말을 먼저 본다 */
	private static String baseUrl(HttpServletRequest request) {
		String proto = request.getHeader("X-Forwarded-Proto"), host = request.getHeader("X-Forwarded-Host");
		return (proto == null ? request.getScheme() : proto.split(",")[0].trim()) + "://" + (host == null ? request.getHeader("Host") : host.split(",")[0].trim());
	}

	private static void write(HttpServletResponse response, byte[] data, String type, String disposition, String name) throws IOException {
		response.setContentType(type);
		response.setHeader("X-Content-Type-Options", "nosniff");
		response.setHeader("Cache-Control", "no-store");
		response.setHeader("Content-Disposition", disposition + "; filename*=UTF-8''" + URLEncoder.encode(name, "UTF-8").replace("+", "%20"));
		response.setContentLength(data.length);
		response.getOutputStream().write(data);
	}

	private interface Call {
		Object run() throws Exception;
	}

	private static ModelAndView run(Call call) {
		ModelAndView mv = new ModelAndView("jsonView");
		try {
			mv.addObject("result", call.run());
		} catch (IllegalArgumentException e) {
			mv.addObject("error", e.getMessage());
		} catch (Exception e) {
			System.out.println("PAYSLIP_ERROR " + e.getClass().getSimpleName());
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
