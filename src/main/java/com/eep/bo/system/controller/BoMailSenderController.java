package com.eep.bo.system.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import com.eep.bo.system.service.BoSystemService;
import com.eep.bo.system.service.MailConfService;

/**
 * 각 화면의 「⚙ 보내는 메일 설정」(include_mail_sender.jspf). /admin/my/ 라 모든 관리자가 부르지만,
 * 메일마다 그 메일을 보내는 화면의 권한이 있어야 열고 저장한다(아래 SCREEN, 메뉴 AUTH_PATTERN 재사용). 계정 고르기 권한은 MailConfService.saveSender.
 */
@Controller
public class BoMailSenderController {

	/** 메일 → 그 메일을 보내는 화면 주소. 없는 메일(홈페이지 외부·가입)은 슈퍼관리자만 */
	static final Map<String, String> SCREEN = new HashMap<>();
	static {
		for (String u : new String[] { MailConfService.PAYSLIP, MailConfService.PAYSLIP_TEST, MailConfService.TAX }) SCREEN.put(u, "/admin/pay/slip/openPayslipList.do");
		for (String u : new String[] { MailConfService.LAB_REQ, MailConfService.LAB_RESEND, MailConfService.LAB_CLOSE, MailConfService.LAB_CEO }) SCREEN.put(u, "/admin/lab/openJournalList.do");
		SCREEN.put("RECRUIT_INTV", "/admin/recruit/openRecruitList.do");
		SCREEN.put("EQP_AUDIT", "/admin/equipment/openAuditList.do");
		SCREEN.put("QUICK_PAY", "/admin/quick/openQuickList.do");
		SCREEN.put("SELF_REQ", "/admin/selfreq/openSelfReqList.do");
		SCREEN.put(MailConfService.GRANT, "/admin/member/memberList.do");
		SCREEN.put(MailConfService.GRANT_REQ, "/admin/member/memberList.do");
	}

	@Autowired
	private MailConfService mail;
	@Autowired
	private BoSystemService system;

	@RequestMapping(value = "/admin/my/mailSenderData.do", method = RequestMethod.POST)
	public ModelAndView mailSenderData(@RequestParam("USES") String uses, HttpSession session) {
		return run(() -> {
			BoSystemService.Access ac = system.access(loginId(session));
			List<String> ok = new ArrayList<>();
			for (String u : uses.split(",")) if (allowed(ac, u.trim()) && !ok.contains(u.trim())) ok.add(u.trim());
			if (ok.isEmpty()) throw new IllegalArgumentException("이 메일의 설정을 볼 권한이 없습니다.");
			return mail.senders(ok, loginId(session), ac.superUser);
		});
	}

	@RequestMapping(value = "/admin/my/saveMailSenderData.do", method = RequestMethod.POST)
	public ModelAndView saveMailSenderData(@RequestParam Map<String, Object> p, HttpSession session) {
		return run(() -> {
			BoSystemService.Access ac = system.access(loginId(session));
			if (!allowed(ac, String.valueOf(p.get("USE_CD")))) throw new IllegalArgumentException("이 메일의 설정을 바꿀 권한이 없습니다.");
			mail.saveSender(p, loginId(session), ac.superUser);
			return "OK";
		});
	}

	static boolean allowed(BoSystemService.Access ac, String use) {
		String screen = SCREEN.get(use);
		return ac.superUser || screen != null && ac.allows(screen);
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
			System.out.println("MAIL_SENDER_ERROR " + e.getClass().getSimpleName());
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
