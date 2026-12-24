package com.eep.bo.quick;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.ModelAndView;

import com.common.upload.Upload;
import com.eep.bo.deploy.service.SecretFilter;

/** 경영지원 › 복리후생 › 퀵 발송 대장. 주소 권한은 메뉴 AUTH_PATTERN(/admin/quick/**) 으로 인터셉터가 막는다 */
@Controller
public class BoQuickController {

	@Autowired
	private QuickService quick;

	@Autowired
	private SecretFilter secret;

	@RequestMapping(QuickService.PAGE)
	public ModelAndView openQuickList() {
		return new ModelAndView("bo/quick/quick_list");
	}

	@RequestMapping(value = "/admin/quick/quickListData.do", method = RequestMethod.POST)
	public ModelAndView quickListData(HttpSession session) {
		return run(() -> {
			Map<String, Object> out = new HashMap<>();
			out.put("rows", quick.list());
			out.put("checks", quick.checks());
			List<Map<String, Object>> staff = secret.view(loginId(session)).filter(quick.staff(), "STAFF_SQ");
			out.put("payer", quick.payer());
			out.put("staff", staff.stream().map(s -> s.get("STAFF_NM")).distinct().collect(Collectors.toList()));
			return out;
		});
	}

	@RequestMapping(value = "/admin/quick/saveQuickData.do", method = RequestMethod.POST)
	public ModelAndView saveQuickData(@RequestParam Map<String, Object> param, HttpSession session) {
		return run(() -> {
			boolean isNew = QuickService.str(param.get("QUICK_SQ")).isEmpty();
			long sq = quick.save(param, loginId(session));
			if (!isNew || "DONE".equals(param.get("PAY_CD"))) return "";
			try {
				return "등록했습니다. " + quick.sendPayMail(sq);
			} catch (IllegalArgumentException e) { // 메일이 안 나가도 등록은 그대로
				return "등록했지만 결제 요청 메일은 가지 않았습니다.\n" + e.getMessage();
			}
		});
	}

	/** 검토중인 건에 결제 요청 메일(다시) 보내기 */
	@RequestMapping(value = "/admin/quick/sendPayMailData.do", method = RequestMethod.POST)
	public ModelAndView sendPayMailData(@RequestParam("QUICK_SQ") long sq) {
		return run(() -> quick.sendPayMail(sq));
	}

	/** 결제자 고르기 창의 계정 목록 */
	@RequestMapping(value = "/admin/quick/payerUserListData.do", method = RequestMethod.POST)
	public ModelAndView payerUserListData(HttpSession session) {
		return run(() -> {
			List<String> hidden = secret.hiddenNames(loginId(session));
			return quick.payerUsers().stream().filter(u -> !hidden.contains(u.get("EMPLY_NM"))).collect(Collectors.toList());
		});
	}

	@RequestMapping(value = "/admin/quick/savePayerData.do", method = RequestMethod.POST)
	public ModelAndView savePayerData(@RequestParam("EMPLY_ID") String to, HttpSession session) {
		return run(() -> {
			quick.savePayer(to, loginId(session));
			return "OK";
		});
	}

	// ── 결제 요청 메일의 링크: /admin 밖이라 로그인 없이 열린다. 토큰이 그 퀵 한 건만 허락한다 ──

	@RequestMapping(value = "/quick/pay.do", method = RequestMethod.GET)
	public ModelAndView payLink(@RequestParam(value = "t", required = false) String token, HttpServletResponse response) {
		response.setHeader("Cache-Control", "no-store");
		response.setHeader("Referrer-Policy", "no-referrer");
		response.setHeader("X-Robots-Tag", "noindex");
		ModelAndView mv = new ModelAndView("bo/quick/pay_link");
		mv.addObject("view", quick.payLinkView(token));
		mv.addObject("token", token);
		return mv;
	}

	@RequestMapping(value = "/quick/payLinkData.do", method = RequestMethod.POST)
	public ModelAndView payLinkData(@RequestParam("t") String token, @RequestParam("COST_AMT") String cost, @RequestParam("PAY_DT") String payDt) {
		return run(() -> {
			quick.payByLink(token, cost, payDt);
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/quick/deleteQuickData.do", method = RequestMethod.POST)
	public ModelAndView deleteQuickData(@RequestParam("QUICK_SQ") long sq) {
		return run(() -> {
			quick.delete(sq);
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/quick/setPaidData.do", method = RequestMethod.POST)
	public ModelAndView setPaidData(@RequestParam("SQS") String sqs, @RequestParam("PAY_DT") String payDt, HttpSession session) {
		return run(() -> quick.setPaid(sqs, payDt, loginId(session)));
	}

	@RequestMapping(value = "/admin/quick/markMonthData.do", method = RequestMethod.POST)
	public ModelAndView markMonthData(@RequestParam("YM") String ym, @RequestParam("ON") String on, HttpSession session) {
		return run(() -> {
			quick.mark(ym, "Y".equals(on), loginId(session));
			return "OK";
		});
	}

	@RequestMapping(value = "/admin/quick/importQuickData.do", method = RequestMethod.POST)
	public ModelAndView importQuickData(@RequestParam("file") MultipartFile file, HttpSession session) {
		return run(() -> {
			Upload.check(file, Upload.EXCEL);
			return quick.importExcel(file.getBytes(), loginId(session));
		});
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
			System.out.println("QUICK_ERROR " + e.getClass().getSimpleName() + " " + e.getMessage());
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
