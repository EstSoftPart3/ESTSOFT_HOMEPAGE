package com.eep.bo.hr.controller;

import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import com.eep.bo.hr.service.BoHrService;

/**
 * 직원관리·투입현황의 「⚠ 미등록 합격자」 알림·팝업. 면접관리 권한이 없어도 쓰도록 각 화면 권한 주소
 * (직원관리 /admin/staff/**, 투입현황 /admin/deploy/**)로 같은 기능을 연다.
 */
@Controller
public class HrMissingController {

	@Autowired
	private BoHrService BoHrService;

	@RequestMapping(value = { "/admin/staff/hrMissingData.do", "/admin/deploy/hrMissingData.do" }, method = RequestMethod.POST)
	public ModelAndView missingData(@RequestParam(value = "FROM", required = false) String from, @RequestParam(value = "TO", required = false) String to) {
		return json("list", BoHrService.MissingList(from, to));
	}

	@RequestMapping(value = { "/admin/staff/hrMissingRegData.do", "/admin/deploy/hrMissingRegData.do" }, method = RequestMethod.POST)
	public ModelAndView missingRegData(@RequestParam("KIND") String kind, @RequestParam("SQ") int sq, @RequestParam(value = "SAME_SQ", defaultValue = "") String same, HttpSession session) {
		try {
			ModelAndView mv = json("result", "OK");
			mv.addObject("driveNote", BoHrService.MissingRegister(kind, sq, same, loginId(session)));
			return mv;
		} catch (BoHrService.SameWait e) {
			return json("sameWait", e.rows);
		} catch (IllegalArgumentException e) {
			return json("error", e.getMessage());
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
