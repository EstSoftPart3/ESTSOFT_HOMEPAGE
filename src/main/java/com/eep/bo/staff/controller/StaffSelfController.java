package com.eep.bo.staff.controller;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
import com.eep.bo.staff.service.StaffCareerService;
import com.eep.bo.staff.service.StaffSelfService;
import com.eep.bo.system.service.BoSystemService;

/**
 * 인사 › 정보 수정 요청. /admin/selfreq/** 는 메뉴 AUTH_PATTERN 으로 인터셉터가 막고, 시크릿 직원은 시크릿 계정만 다룬다.
 * /self/** 는 로그인 없이 열리는 직원 링크: 토큰이 요청 하나만 허락하고, 본인 확인을 마친 세션에만 값을 준다.
 */
@Controller
public class StaffSelfController {

	@Autowired
	private StaffSelfService self;
	@Autowired
	private BoSystemService system;
	@Autowired
	private SecretFilter secret;

	@RequestMapping(StaffSelfService.PAGE)
	public ModelAndView openSelfReqList() {
		return new ModelAndView("bo/staff/self_list");
	}

	@RequestMapping(value = "/admin/selfreq/selfReqListData.do", method = RequestMethod.POST)
	public ModelAndView selfReqListData(HttpSession session) {
		return run(() -> secret.view(loginId(session)).filter(self.list(), "STAFF_SQ"));
	}

	@RequestMapping(value = "/admin/selfreq/targetListData.do", method = RequestMethod.POST)
	public ModelAndView targetListData(HttpSession session) {
		return run(() -> secret.view(loginId(session)).filter(self.targets(), "STAFF_SQ"));
	}

	/** 한 명씩 보낸다(여러 명이면 화면이 차례로 부른다) */
	@RequestMapping(value = "/admin/selfreq/sendSelfReqData.do", method = RequestMethod.POST)
	public ModelAndView sendSelfReqData(@RequestParam("STAFF_SQ") int staffSq, @RequestParam("ITEMS") String items, @RequestParam(value = "ACC_SQ", defaultValue = "") String accSq,
			@RequestParam("DUE_DT") String due, HttpSession session) {
		return run(() -> {
			String me = loginId(session);
			secret.view(me).guard(staffSq);
			return self.send(staffSq, items, accSq, due, me, system.access(me).superUser);
		});
	}

	@RequestMapping(value = "/admin/selfreq/resendSelfReqData.do", method = RequestMethod.POST)
	public ModelAndView resendSelfReqData(@RequestParam("REQ_SQ") long reqSq, HttpSession session) {
		return run(() -> {
			String me = guard(reqSq, session);
			return self.resend(reqSq, me, system.access(me).superUser);
		});
	}

	@RequestMapping(value = "/admin/selfreq/reviewData.do", method = RequestMethod.POST)
	public ModelAndView reviewData(@RequestParam("REQ_SQ") long reqSq, HttpSession session) {
		return run(() -> {
			guard(reqSq, session);
			return self.review(reqSq);
		});
	}

	@RequestMapping(value = "/admin/selfreq/revealSelfReqData.do", method = RequestMethod.POST)
	public ModelAndView revealSelfReqData(@RequestParam("REQ_SQ") long reqSq, @RequestParam("ID") int id, @RequestParam("OLD") String old, HttpSession session) {
		return run(() -> {
			String me = guard(reqSq, session), v = self.reveal(reqSq, id, "Y".equals(old));
			System.out.println("SELF_REQ_REVEAL by=" + me + " req=" + reqSq + " id=" + id + " old=" + old); // 누가 봤는지만, 값은 남기지 않는다
			return v;
		});
	}

	@RequestMapping(value = "/admin/selfreq/applySelfReqData.do", method = RequestMethod.POST)
	public ModelAndView applySelfReqData(@RequestParam("REQ_SQ") long reqSq, @RequestParam("REV_NO") int rev, @RequestParam("IDS") String ids, @RequestParam("WHYS") String whys,
			@RequestParam("RE_YN") String re, HttpSession session) {
		return run(() -> {
			String me = guard(reqSq, session);
			Set<Integer> on = new HashSet<>();
			for (String i : StaffCareerService.tokens(ids)) on.add(Integer.valueOf(i));
			return self.apply(reqSq, rev, on, StaffCareerService.parseMap(whys), "Y".equals(re), me, system.access(me).superUser);
		});
	}

	/** 제출한 서류 보기(이미지·PDF 만 받아 두었다) */
	@RequestMapping(value = "/admin/selfreq/selfReqFile.do", method = RequestMethod.GET)
	public void selfReqFile(@RequestParam("REQ_SQ") long reqSq, @RequestParam("FILE_SQ") long fileSq, HttpServletResponse response, HttpSession session) throws IOException {
		try {
			guard(reqSq, session);
			Object[] f = self.file(reqSq, fileSq);
			byte[] data = (byte[]) f[1];
			response.setContentType(StaffSelfService.mime((String) f[0]));
			response.setHeader("X-Content-Type-Options", "nosniff");
			response.setHeader("Cache-Control", "no-store");
			response.setHeader("Content-Disposition", "inline; filename*=UTF-8''" + URLEncoder.encode((String) f[0], "UTF-8").replace("+", "%20"));
			response.setContentLength(data.length);
			response.getOutputStream().write(data);
		} catch (IllegalArgumentException e) {
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			response.setContentType("text/plain; charset=UTF-8");
			response.getWriter().write(e.getMessage());
		}
	}

	/** 숨긴 시크릿 직원의 요청이면 없는 것처럼 막는다. @return 로그인 아이디 */
	private String guard(long reqSq, HttpSession session) {
		String me = loginId(session);
		secret.view(me).guard(self.staffOf(reqSq));
		return me;
	}

	// ── 직원 링크(로그인 없음) ──

	@RequestMapping(value = "/self/info.do", method = RequestMethod.GET)
	public ModelAndView info(@RequestParam(value = "t", required = false) String token, HttpServletResponse response) {
		response.setHeader("Cache-Control", "no-store");
		response.setHeader("Referrer-Policy", "no-referrer");
		response.setHeader("X-Robots-Tag", "noindex");
		response.setHeader("X-Frame-Options", "DENY");
		ModelAndView mv = new ModelAndView("bo/staff/self_link");
		mv.addObject("token", token);
		return mv;
	}

	/** CODE 가 없으면 본인 확인 방법(NEED)만, 맞거나 이미 확인한 세션이면 고칠 내용을 준다 */
	@RequestMapping(value = "/self/openData.do", method = RequestMethod.POST)
	public ModelAndView openData(@RequestParam("t") String token, @RequestParam(value = "CODE", required = false) String code, HttpSession session) {
		return run(() -> {
			Map<String, Object> r = self.link(token);
			if (!passed(r, session)) {
				if (code == null) {
					Map<String, Object> need = new HashMap<>();
					need.put("NEED", self.way(r.get("STAFF_SQ")));
					return need;
				}
				self.verify(r, code);
				session.setAttribute("selfOk:" + r.get("REQ_SQ"), r.get("TOKEN_HASH"));
			}
			return self.form(r);
		});
	}

	@RequestMapping(value = "/self/fileData.do", method = RequestMethod.POST)
	public ModelAndView fileData(@RequestParam("t") String token, @RequestParam("DOC_CD") String doc, @RequestParam("file") MultipartFile file, HttpSession session) {
		return run(() -> self.upload(mine(token, session), doc, Upload.of(file, Upload.DOCS)));
	}

	@RequestMapping(value = "/self/fileDeleteData.do", method = RequestMethod.POST)
	public ModelAndView fileDeleteData(@RequestParam("t") String token, @RequestParam("DOC_CD") String doc, HttpSession session) {
		return run(() -> {
			self.deleteFile(mine(token, session), doc);
			return "OK";
		});
	}

	@RequestMapping(value = "/self/submitData.do", method = RequestMethod.POST)
	public ModelAndView submitData(@RequestParam("t") String token, @RequestParam("FORM") String form, HttpSession session) {
		return run(() -> {
			mine(token, session);
			return self.submit(token, form);
		});
	}

	/** 새 링크를 보내면 토큰이 바뀌므로 예전 확인은 저절로 끝난다 */
	private static boolean passed(Map<String, Object> r, HttpSession session) {
		return r.get("TOKEN_HASH").equals(session.getAttribute("selfOk:" + r.get("REQ_SQ")));
	}

	private Map<String, Object> mine(String token, HttpSession session) {
		Map<String, Object> r = self.link(token);
		if (!passed(r, session)) throw new IllegalArgumentException("본인 확인 시간이 지났습니다. 새로고침해 다시 확인해 주세요.");
		return r;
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
			System.out.println("SELF_REQ_ERROR " + e.getClass().getSimpleName());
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
