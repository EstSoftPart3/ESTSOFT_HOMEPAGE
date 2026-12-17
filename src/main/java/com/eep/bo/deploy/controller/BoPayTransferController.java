package com.eep.bo.deploy.controller;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import com.eep.bo.deploy.service.PayTransferService;
import com.eep.bo.deploy.service.SecretFilter;

/** 급여관리 「급여이체」 탭(/admin/pay/** 권한을 같이 쓴다). 시크릿 직원은 시크릿 계정에게만 */
@Controller
public class BoPayTransferController {

	@Autowired
	private PayTransferService service;

	@Autowired
	private SecretFilter secret;

	@RequestMapping("/admin/pay/transfer/openTransfer.do")
	public ModelAndView openTransfer() {
		return new ModelAndView("bo/deploy/pay_transfer");
	}

	@RequestMapping(value = "/admin/pay/transfer/listData.do", method = RequestMethod.POST)
	public ModelAndView listData(@RequestParam("YM") String ym, HttpSession session) {
		ModelAndView mv = new ModelAndView("jsonView");
		try {
			String id = loginId(session);
			Map<String, Object> out = service.list(ym, secret.view(id)::hides);
			// 급여명세서처럼: 시크릿 계정에게만 시크릿 직원 줄(S·B + 직원 번호)에 SECRET. 남에게는 서버가 이미 뺐다
			boolean viewer = secret.isViewer(id);
			if (viewer) {
				java.util.Set<String> ss = secret.secretStaff();
				for (Map<String, Object> r : (List<Map<String, Object>>) out.get("rows")) {
					String k = String.valueOf(r.get("KEY"));
					if (k.matches("[SB]\\d+") && ss.contains(k.substring(1))) r.put("SECRET", true);
				}
			}
			out.put("secretViewer", viewer);
			mv.addObject("result", out);
		} catch (IllegalArgumentException | java.time.format.DateTimeParseException e) {
			mv.addObject("error", e.getMessage());
		} catch (Exception e) {
			System.out.println("PAY_TRANSFER_ERROR " + e.getClass().getSimpleName());
			mv.addObject("error", "처리하지 못했습니다. (" + e.getClass().getSimpleName() + ")");
		}
		return mv;
	}

	/** ✎ 수정·빨간 줄 입력 → 직원 줄은 인사카드, 업체 줄(PARTNER_NM)은 거래처 관리의 은행·계좌에 저장 */
	@RequestMapping(value = "/admin/pay/transfer/saveAccountData.do", method = RequestMethod.POST)
	public ModelAndView saveAccountData(@RequestParam(value = "STAFF_SQ", required = false) Integer staffSq, @RequestParam(value = "PARTNER_NM", required = false) String partnerNm,
			@RequestParam("BANK_NM") String bankNm, @RequestParam("ACCOUNT") String account, @RequestParam(value = "HOLDER", required = false) String holder, HttpSession session) {
		ModelAndView mv = new ModelAndView("jsonView");
		try {
			if (staffSq != null) secret.view(loginId(session)).guard(staffSq);
			if (partnerNm != null && !partnerNm.trim().isEmpty()) service.savePartnerAccount(partnerNm, bankNm, account, holder);
			else if (staffSq != null) service.saveAccount(staffSq, bankNm, account, loginId(session));
			else throw new IllegalArgumentException("고칠 줄을 찾지 못했습니다.");
			mv.addObject("result", "OK");
		} catch (IllegalArgumentException e) {
			mv.addObject("error", e.getMessage());
		} catch (Exception e) {
			System.out.println("PAY_TRANSFER_ERROR " + e.getClass().getSimpleName());
			mv.addObject("error", "저장하지 못했습니다. (" + e.getClass().getSimpleName() + ")");
		}
		return mv;
	}

	/** KIND = PAY(급여)|BIZ(사업소득), KEY = 넣을 줄(여러 개), VAT = 부가세 10% 더할 줄 */
	@RequestMapping(value = "/admin/pay/transfer/excel.do", method = RequestMethod.POST)
	public void excel(@RequestParam("YM") String ym, @RequestParam("KIND") String kind, @RequestParam(value = "KEY", required = false) List<String> keys,
			@RequestParam(value = "VAT", required = false) List<String> vat, HttpSession session, HttpServletResponse response) throws IOException {
		try {
			Object[] x = service.excel(ym, PayTransferService.BIZ.equals(kind) ? kind : PayTransferService.PAY, keys == null ? new ArrayList<>() : keys,
					vat == null ? new ArrayList<>() : vat, secret.view(loginId(session))::hides);
			byte[] data = (byte[]) x[1];
			response.setContentType("application/vnd.ms-excel");
			response.setHeader("X-Content-Type-Options", "nosniff");
			response.setHeader("Cache-Control", "no-store");
			response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + URLEncoder.encode((String) x[0], "UTF-8").replace("+", "%20"));
			response.setContentLength(data.length);
			response.getOutputStream().write(data);
		} catch (IllegalArgumentException | java.time.format.DateTimeParseException e) {
			response.setContentType("text/plain; charset=UTF-8");
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			response.getWriter().write(e.getMessage());
		}
	}

	@SuppressWarnings("unchecked")
	private static String loginId(HttpSession session) {
		Map<String, Object> info = (Map<String, Object>) session.getAttribute("loginInfo");
		List<Map<String, Object>> list = (List<Map<String, Object>>) info.get("loginInfo");
		return (String) list.get(0).get("emplyId");
	}
}
