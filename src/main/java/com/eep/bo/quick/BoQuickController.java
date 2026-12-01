package com.eep.bo.quick;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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
			out.put("staff", staff.stream().map(s -> s.get("STAFF_NM")).distinct().collect(Collectors.toList()));
			return out;
		});
	}

	@RequestMapping(value = "/admin/quick/saveQuickData.do", method = RequestMethod.POST)
	public ModelAndView saveQuickData(@RequestParam Map<String, Object> param, HttpSession session) {
		return run(() -> quick.save(param, loginId(session)));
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
