package com.eep.bo.deploy.controller;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.ModelAndView;

import com.common.upload.Upload;
import com.eep.bo.deploy.service.BoTradeService;
import com.eep.bo.deploy.service.SecretFilter;

/**
 * 영업 > 업체 - 매출관리(/admin/trade/sale/**), 매입관리(/admin/trade/buy/**). 화면은 하나이고 주소의 sale·buy 로 메뉴 권한이 갈린다.
 * 투입 건은 직원 행이라 시크릿 직원을 입구에서 걸러 낸다
 */
@Controller
public class BoTradeController {

	@Autowired
	private BoTradeService service;
	@Autowired
	private SecretFilter secret;
	@Autowired
	private com.eep.bo.deploy.service.BoDeployService deployService;
	@Autowired
	private com.eep.bo.deploy.service.HometaxBillService htb;

	// ── 홈택스빌 미리보기·발급(매출만, 세금계산서 권한 /admin/trade/sale/**) ──
	@RequestMapping(value = "/admin/trade/sale/htbConfData.do", method = RequestMethod.POST)
	public ModelAndView htbConfData() {
		return run(htb::confView);
	}

	@RequestMapping(value = "/admin/trade/sale/htbSaveData.do", method = RequestMethod.POST)
	public ModelAndView htbSaveData(@RequestParam("ID") String id, @RequestParam(value = "PASS", defaultValue = "") String pass, @RequestParam(value = "KEY", defaultValue = "") String key, @RequestParam("ENV") String env) {
		return run(() -> { htb.saveConf(id, pass, key, env); return "OK"; });
	}

	@RequestMapping(value = "/admin/trade/sale/htbTestData.do", method = RequestMethod.POST)
	public ModelAndView htbTestData() {
		return run(htb::test);
	}

	@RequestMapping(value = "/admin/trade/sale/htbPreviewData.do", method = RequestMethod.POST)
	public ModelAndView htbPreviewData(@RequestParam("YM") String ym, @RequestParam("KEY") String[] keys, HttpSession session) {
		return run(() -> htb.preview(ym, keys, visible("SALE", ym, session)));
	}

	@RequestMapping(value = "/admin/trade/sale/htbIssueData.do", method = RequestMethod.POST)
	public ModelAndView htbIssueData(@RequestParam("YM") String ym, @RequestParam("KEY") String[] keys, @RequestParam("WRITE_DT") String writeDt, @RequestParam("PURPOSE") String purpose,
			@RequestParam(value = "EMAIL", defaultValue = "") String email, @RequestParam(value = "SAVE_EMAIL", defaultValue = "N") String saveEmail, @RequestParam(value = "ENV", defaultValue = "") String env, HttpSession session) {
		return run(() -> htb.issue(ym, keys, writeDt, purpose, email, "Y".equals(saveEmail), env, loginId(session), visible("SALE", ym, session)));
	}

	@RequestMapping(value = "/admin/trade/sale/htbIssueListData.do", method = RequestMethod.POST)
	public ModelAndView htbIssueListData(@RequestParam("FROM") String from, @RequestParam("TO") String to) {
		return run(() -> htb.issueList(from, to));
	}

	/** 발급 내역에서 누른 한 장을 홈택스빌에서 조회. 시크릿 직원이 든 장은 시크릿 계정만 */
	@RequestMapping(value = "/admin/trade/sale/htbIssueDetailData.do", method = RequestMethod.POST)
	public ModelAndView htbIssueDetailData(@RequestParam("MUNSEO_ID") String munseoId, HttpSession session) {
		return run(() -> htb.detail(munseoId, hidden(session)));
	}

	/** 시크릿 직원이 든 건인지(시크릿 계정이면 늘 아니오) */
	private java.util.function.Predicate<String> hidden(HttpSession session) {
		SecretFilter.View v = secret.view(loginId(session));
		return k -> k.startsWith("D:") && v.hides(secret.staffOfDeploy(k.substring(2)));
	}

	/** 수정발급 미리보기(MOD_CD 01 착오정정, 04 계약해제) */
	@RequestMapping(value = "/admin/trade/sale/htbAmendPreviewData.do", method = RequestMethod.POST)
	public ModelAndView htbAmendPreviewData(@RequestParam("MUNSEO_ID") String munseoId, @RequestParam("MOD_CD") String code, HttpSession session) {
		return run(() -> htb.amendPreview(munseoId, code, "", hidden(session)));
	}

	@RequestMapping(value = "/admin/trade/sale/htbAmendData.do", method = RequestMethod.POST)
	public ModelAndView htbAmendData(@RequestParam("MUNSEO_ID") String munseoId, @RequestParam("MOD_CD") String code, @RequestParam(value = "EMAIL", defaultValue = "") String email,
			@RequestParam(value = "WRITE_DT", defaultValue = "") String writeDt, @RequestParam(value = "SAVE_EMAIL", defaultValue = "N") String saveEmail, @RequestParam(value = "ENV", defaultValue = "") String env, HttpSession session) {
		return run(() -> htb.amend(munseoId, code, email, writeDt, "Y".equals(saveEmail), env, loginId(session), hidden(session)));
	}

	/** 그 달(작성일자) 결과를 지금 바로 조회(5분 배치를 기다리지 않고) */
	@RequestMapping(value = "/admin/trade/sale/htbRefreshData.do", method = RequestMethod.POST)
	public ModelAndView htbRefreshData(@RequestParam("YM") String ym) {
		return run(() -> { htb.refresh(ym); return "OK"; });
	}

	@RequestMapping("/admin/trade/openSaleList.do")
	public ModelAndView openSaleList() {
		return new ModelAndView("bo/deploy/trade_list").addObject("kind", "SALE");
	}

	@RequestMapping("/admin/trade/openBuyList.do")
	public ModelAndView openBuyList() {
		return new ModelAndView("bo/deploy/trade_list").addObject("kind", "BUY");
	}

	/** 매출·매입 현황: 투입·매출·매입·급여·손익을 한 줄에. 투입·급여 데이터는 그 화면들의 주소를 그대로 부른다 */
	@RequestMapping("/admin/trade/openAllList.do")
	public ModelAndView openAllList() {
		return new ModelAndView("bo/deploy/trade_all");
	}

	/** 세금계산서: 매출 건의 묶음·발급 표시만 */
	@RequestMapping("/admin/trade/openInvoiceList.do")
	public ModelAndView openInvoiceList() {
		return new ModelAndView("bo/deploy/trade_list").addObject("kind", "SALE").addObject("invoiceOnly", true);
	}

	/** 매출·매입 마감·해제(급여 마감과 따로) */
	@RequestMapping(value = "/admin/trade/all/closeData.do", method = RequestMethod.POST)
	public ModelAndView closeData(@RequestParam("YM") String ym, @RequestParam("CLOSE") boolean close, HttpSession session) {
		return run(() -> { service.setClosed(ym, close, loginId(session)); return "OK"; });
	}

	@RequestMapping(value = "/admin/trade/{kind}/listData.do", method = RequestMethod.POST)
	public ModelAndView listData(@PathVariable("kind") String kind, @RequestParam("YM") String ym, HttpSession session) {
		return run(() -> {
			String k = BoTradeService.kind(kind);
			Map<String, Object> out = new HashMap<>(service.options(k));
			out.put("closed", service.closed(ym));
			List<Map<String, Object>> all = service.lines(k, ym);
			SecretFilter.View v = secret.view(loginId(session));
			out.put("dropped", v.filter(service.dropped(k, ym, all)));
			out.put("lines", v.filter(all));
			out.put("tabOrder", service.tabOrder());
			if ("SALE".equals(k)) out.put("issues", htb.issues(ym)); // 홈택스빌 발급 기록(장 꼬리표)
			return out;
		});
	}

	@RequestMapping(value = "/admin/trade/{kind}/saveData.do", method = RequestMethod.POST)
	public ModelAndView saveData(@PathVariable("kind") String kind, @RequestParam Map<String, Object> param, HttpSession session) {
		return run(() -> { service.saveTrade(BoTradeService.kind(kind), param, loginId(session)); return "OK"; });
	}

	@RequestMapping(value = "/admin/trade/{kind}/deleteData.do", method = RequestMethod.POST)
	public ModelAndView deleteData(@PathVariable("kind") String kind, @RequestParam("TRADE_SQ") int tradeSq) {
		return run(() -> { service.deleteTrade(BoTradeService.kind(kind), tradeSq); return "OK"; });
	}

	@RequestMapping(value = "/admin/trade/{kind}/amountData.do", method = RequestMethod.POST)
	public ModelAndView amountData(@PathVariable("kind") String kind, @RequestParam("YM") String ym, @RequestParam("KEY") String key,
			@RequestParam(value = "AMT", defaultValue = "") String amt, HttpSession session) {
		return run(() -> { String k = BoTradeService.kind(kind); service.setAmount(k, ym, key, amt, keys(k, ym, session)); return "OK"; });
	}

	@RequestMapping(value = "/admin/trade/{kind}/layoutData.do", method = RequestMethod.POST)
	public ModelAndView layoutData(@PathVariable("kind") String kind, @RequestParam("YM") String ym, @RequestParam(value = "ITEM", required = false) String[] items, HttpSession session) {
		return run(() -> { String k = BoTradeService.kind(kind); service.saveLayout(k, ym, items, keys(k, ym, session)); return "OK"; });
	}

	@RequestMapping(value = "/admin/trade/{kind}/issueData.do", method = RequestMethod.POST)
	public ModelAndView issueData(@PathVariable("kind") String kind, @RequestParam("YM") String ym, @RequestParam("KEY") String[] keys,
			@RequestParam("ON") String on, HttpSession session) {
		return run(() -> { String k = BoTradeService.kind(kind); service.issue(k, ym, keys, "Y".equals(on), keys(k, ym, session)); return "OK"; });
	}

	/** 그 달 엑셀. 화면과 같은 건(시크릿 직원 제외)을 계산서 엑셀 칸 배치로 내려 준다 */
	@RequestMapping(value = "/admin/trade/{kind}/excel.do", method = RequestMethod.GET)
	public void excel(@PathVariable("kind") String kind, @RequestParam("YM") String ym, @RequestParam(value = "P", defaultValue = "") String partner, HttpSession session, javax.servlet.http.HttpServletResponse res) throws java.io.IOException {
		byte[] file;
		String k;
		try {
			k = BoTradeService.kind(kind);
			List<Map<String, Object>> lines = new java.util.ArrayList<>(visible(k, ym, session));
			// 세금계산서 업체 탭: 거래처 번호, 직접 입력 거래처는 'n:이름'(화면 pKey 와 같음)
			if (!partner.isEmpty()) lines.removeIf(l -> !partner.equals(l.get("PARTNER_SQ") != null ? String.valueOf(l.get("PARTNER_SQ")) : "n:" + (l.get("PARTNER_NM") == null ? "" : l.get("PARTNER_NM"))));
			file = com.eep.bo.deploy.service.TradeExcel.build(k, ym, lines);
		} catch (IllegalArgumentException e) {
			res.sendError(400);
			return;
		}
		String name = java.net.URLEncoder.encode("이에스티_" + ym + "_" + ("SALE".equals(k) ? "매출" : "매입") + "_계산서.xlsx", "UTF-8").replace("+", "%20");
		res.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		res.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + name);
		res.setContentLength(file.length);
		res.getOutputStream().write(file);
	}

	// ── 홈택스 일괄발급 엑셀(매출만, 세금계산서 메뉴 권한 /admin/trade/sale/**) ──
	@RequestMapping(value = "/admin/trade/sale/invoiceConfData.do", method = RequestMethod.POST)
	public ModelAndView invoiceConfData() {
		return run(service::invoiceConf);
	}

	@RequestMapping(value = "/admin/trade/sale/supplierData.do", method = RequestMethod.POST)
	public ModelAndView supplierData(@RequestParam Map<String, Object> param) {
		return run(() -> { service.saveSupplier(param); return "OK"; });
	}

	/** 홈택스 양식이 바뀌면 다시 올린다. 저장 전에 필요한 칸이 다 있는지 검사한다 */
	@RequestMapping(value = "/admin/trade/sale/formData.do", method = RequestMethod.POST)
	public ModelAndView formData(@RequestParam("file") MultipartFile file, HttpSession session) {
		return run(() -> {
			Upload.check(file, Upload.EXCEL);
			return service.saveForm(file.getOriginalFilename(), file.getBytes(), loginId(session));
		});
	}

	/** 공급자 정보: 사업자등록증을 읽어 칸 값만 돌려준다(저장은 화면에서 확인 후). 거래처 관리와 같은 읽기 */
	@RequestMapping(value = "/admin/trade/sale/readLicenseData.do", method = RequestMethod.POST)
	public ModelAndView readLicenseData(@RequestParam("file") MultipartFile file) {
		return run(() -> { Upload u = Upload.of(file, Upload.DOCS); return deployService.readDoc(u.name, u.mime, u.data, "LICENSE"); });
	}

	@RequestMapping(value = "/admin/trade/sale/tabOrderData.do", method = RequestMethod.POST)
	public ModelAndView tabOrderData(@RequestParam(value = "KEY", required = false) String[] keys) {
		return run(() -> { service.saveTabOrder(keys); return "OK"; });
	}

	@RequestMapping(value = "/admin/trade/sale/formResetData.do", method = RequestMethod.POST)
	public ModelAndView formResetData() {
		return run(() -> { service.resetForm(); return "OK"; });
	}

	/** 내려받기 전 확인: 몇 장이 들어가고 무엇이 빠지는지 */
	@RequestMapping(value = "/admin/trade/sale/hometaxCheckData.do", method = RequestMethod.POST)
	public ModelAndView hometaxCheckData(@RequestParam("YM") String ym, @RequestParam(value = "KEY", required = false) String[] keys, HttpSession session) {
		return run(() -> service.hometax(ym, keys, visible("SALE", ym, session), false));
	}

	@RequestMapping(value = "/admin/trade/sale/hometax.do", method = RequestMethod.POST)
	public void hometax(@RequestParam("YM") String ym, @RequestParam(value = "KEY", required = false) String[] keys, HttpSession session, javax.servlet.http.HttpServletResponse res) throws java.io.IOException {
		byte[] file;
		try {
			file = (byte[]) service.hometax(ym, keys, visible("SALE", ym, session), true).get("file");
		} catch (IllegalArgumentException e) {
			res.sendError(400);
			return;
		}
		if (file == null) {
			res.sendError(404);
			return;
		}
		boolean xlsx = file.length > 1 && file[0] == 'P' && file[1] == 'K'; // 올린 양식이 xlsx 면 xlsx 로 나온다
		String name = java.net.URLEncoder.encode("세금계산서_일괄발급_" + ym + (xlsx ? ".xlsx" : ".xls"), "UTF-8").replace("+", "%20");
		res.setContentType(xlsx ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" : "application/vnd.ms-excel");
		res.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + name);
		res.setContentLength(file.length);
		res.getOutputStream().write(file);
	}

	private List<Map<String, Object>> visible(String kind, String ym, HttpSession session) {
		return secret.view(loginId(session)).filter(service.lines(kind, ym));
	}

	private Set<String> keys(String kind, String ym, HttpSession session) {
		Set<String> keys = new HashSet<>();
		for (Map<String, Object> l : visible(kind, ym, session)) keys.add(String.valueOf(l.get("KEY")));
		return keys;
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
			System.out.println("TRADE_ERROR " + e.getClass().getSimpleName());
			mv.addObject("error", "처리하지 못했습니다. (" + e.getClass().getSimpleName() + ")");
		}
		return mv;
	}

	@SuppressWarnings("unchecked")
	private static String loginId(HttpSession session) {
		Map<String, Object> info = (Map<String, Object>) session.getAttribute("loginInfo");
		return (String) ((List<Map<String, Object>>) info.get("loginInfo")).get(0).get("emplyId");
	}
}
