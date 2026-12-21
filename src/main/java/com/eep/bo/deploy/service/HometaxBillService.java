package com.eep.bo.deploy.service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.eep.mapper.BoTradeMapper;

import common.util.RrnCipher;

/**
 * 세금계산서 홈택스빌(ASP, 신안소프트) 정발행. 장 하나를 미리보기로 확인한 뒤 보내고, 결과(국세청 승인번호)는 5분마다 조회한다.
 * 보낸 장은 기존 「발급 완료」 잠금(TRADE_LINE_R.ISSUE_DT)을 걸고, 발급 실패면 잠금을 푼다.
 * 설정(회사 ID·비밀번호·인증키·환경)은 TB_EEP_CAL_CONF_M 의 INVOICE.HTB.*, 비밀번호·인증키는 RrnCipher 로 암호화.
 */
@Service
public class HometaxBillService {

	/** 홈택스빌 예제 소스의 발행 주소(테스트) */
	static final String TEST_URL = "http://115.68.1.5:8084/homtax/";
	// shortcut: 운영 발행 주소를 아직 모른다(홈택스빌 문의 중), 받으면 여기에 넣어야 운영 전환이 된다
	static final String PROD_URL = "";
	/** 모든 줄 수량·단가 고정(사용자 결정): 비우면 홈택스빌이 1~4줄은 빈칸, 5줄부터 0으로 갈라 찍는다. 미리보기도 이 값을 쓴다 */
	static final String QTY = "1", PRICE = "0";

	@Autowired
	private BoTradeMapper mapper;
	@Autowired
	private BoTradeService trade;

	// ── 설정 ──
	private Map<String, String> conf() {
		Map<String, String> c = new HashMap<>();
		for (Map<String, Object> r : mapper.selectHtbConf()) c.put(s(r.get("K")), s(r.get("V")));
		return c;
	}

	/** 화면용: 비밀번호·인증키는 있는지만 */
	public Map<String, Object> confView() {
		Map<String, String> c = conf();
		Map<String, Object> out = new HashMap<>();
		out.put("ID", s(c.get("ID")));
		out.put("HAS_PASS", !s(c.get("PASS")).isEmpty());
		out.put("HAS_KEY", !s(c.get("KEY")).isEmpty());
		out.put("ENV", env(c));
		out.put("PROD_READY", !PROD_URL.isEmpty());
		return out;
	}

	/** 비밀번호·인증키는 비우면 그대로 둔다 */
	public void saveConf(String id, String pass, String key, String env) {
		String i = s(id).trim();
		if (!i.matches("[A-Za-z0-9_.-]{1,50}")) throw new IllegalArgumentException("회사 ID를 확인해 주세요.");
		if (!"TEST".equals(env) && !"PROD".equals(env)) throw new IllegalArgumentException("환경을 골라 주세요.");
		if ("PROD".equals(env) && PROD_URL.isEmpty()) throw new IllegalArgumentException("운영 발행 주소를 아직 받지 못해 운영으로 바꿀 수 없습니다. 홈택스빌에서 운영 주소를 받으면 개발 담당에게 알려 주세요.");
		put("ID", i);
		put("ENV", env);
		if (!s(pass).trim().isEmpty()) put("PASS", RrnCipher.encrypt(pass.trim()));
		if (!s(key).trim().isEmpty()) put("KEY", RrnCipher.encrypt(key.trim()));
	}

	private void put(String k, String v) {
		Map<String, Object> q = new HashMap<>();
		q.put("K", k);
		q.put("V", v);
		mapper.upsertHtbConf(q);
	}

	private static String env(Map<String, String> c) {
		return "PROD".equals(c.get("ENV")) ? "PROD" : "TEST";
	}

	private Map<String, String> auth() {
		Map<String, String> c = conf();
		if (s(c.get("ID")).isEmpty() || s(c.get("PASS")).isEmpty() || s(c.get("KEY")).isEmpty()) throw new IllegalArgumentException("⚙ 발급 설정에서 홈택스빌 회사 ID·비밀번호·인증키를 먼저 넣어 주세요.");
		Map<String, String> a = new HashMap<>();
		a.put("hometaxbill_id", c.get("ID"));
		a.put("spass", RrnCipher.decrypt(c.get("PASS")));
		a.put("apikey", RrnCipher.decrypt(c.get("KEY")));
		a.put("ENV", env(c));
		return a;
	}

	/** 연결 확인: 없는 문서번호로 결과 조회를 불러 응답(인증 오류인지 등)을 그대로 보여 준다 */
	public String test() throws Exception {
		Map<String, String> a = auth();
		JSONObject r = call(a.get("ENV"), "getpkey", req(a, "EST-PING"));
		String env = a.get("ENV").equals("PROD") ? "운영" : "테스트";
		// RERR03(없는 문서번호)은 회사 ID·비밀번호·인증키 검증을 지난 뒤에 나오는 응답
		if ("RERR03".equals(s(r.get("code")))) return "✅ " + env + " 연결·인증 정상";
		return "❌ " + env + " · 응답 " + s(r.get("code")) + " " + s(r.get("msg"));
	}

	// ── 미리보기·발급 ──
	/**
	 * 한 장(keys = 그 장의 건 키)을 계산서 모양으로 모으고 발급 전 점검을 붙인다.
	 * checks: { OK: true/false, BLOCK: 막는 것인지, TEXT }
	 */
	public Map<String, Object> preview(String ym, String[] keys, List<Map<String, Object>> visible) {
		YearMonth m = BoTradeService.month(ym);
		Set<String> want = new HashSet<>(Arrays.asList(keys == null ? new String[0] : keys));
		List<Map<String, Object>> g = new ArrayList<>();
		for (Map<String, Object> l : visible) if (want.contains(s(l.get("KEY")))) g.add(l);
		if (g.isEmpty() || g.size() != want.size()) throw new IllegalArgumentException("계산서를 다시 불러와 주세요.");
		Object inv = g.get(0).get("INV_NO"), psq = g.get(0).get("PARTNER_SQ");
		for (Map<String, Object> l : g) if (l.get("INV_NO") == null || !inv.equals(l.get("INV_NO")) || !s(psq).equals(s(l.get("PARTNER_SQ")))) throw new IllegalArgumentException("묶음을 먼저 저장해 주세요.");
		g.sort((a, b) -> Integer.compare(num(a.get("SORT_NO")), num(b.get("SORT_NO"))));
		Map<String, String> sup = trade.supplier();
		Map<String, Object> p = null;
		for (Map<String, Object> r : mapper.selectPartnerTax()) if (s(r.get("PARTNER_SQ")).equals(s(psq)) && !s(psq).isEmpty()) p = r;
		long[] amt = new long[g.size()], tax = HometaxExcel.taxes(g, amt);
		long supply = 0, taxSum = 0;
		List<Map<String, Object>> items = new ArrayList<>();
		for (int i = 0; i < g.size(); i++) {
			Map<String, Object> it = new HashMap<>();
			it.put("KEY", g.get(i).get("KEY"));
			it.put("ITEM_NM", HometaxExcel.cut(s(g.get(i).get("ITEM_NM")), 100));
			it.put("PERIOD", period(g.get(i)));
			it.put("AMT", amt[i]);
			it.put("TAX", tax[i]);
			items.add(it);
			supply += amt[i];
			taxSum += tax[i];
		}
		List<Map<String, Object>> checks = new ArrayList<>();
		check(checks, HometaxExcel.digits(sup.get("BIZ_NO")).length() == 10 && !sup.get("NM").isEmpty() && !sup.get("CEO").isEmpty(), true, "공급자(우리 회사) 사업자번호·상호·대표자 — ⚙ 발급 설정");
		check(checks, p != null, true, "공급받는자가 매출/매입처 관리에 등록된 거래처");
		check(checks, p != null && HometaxExcel.digits(s(p.get("BIZ_NO"))).length() == 10 && !s(p.get("CEO_NM")).trim().isEmpty(), true, "공급받는자 사업자번호·대표자 — 매출/매입처 관리");
		check(checks, p != null && !s(p.get("TAX_EMAIL")).trim().isEmpty(), false, "공급받는자 세금계산서 이메일(없으면 거래처로 메일이 가지 않음)");
		boolean issued = false;
		for (Map<String, Object> l : g) issued |= l.get("ISSUE_DT") != null;
		check(checks, !issued, true, "아직 발급하지 않은 장(두 번 발급 막음)");
		check(checks, supply > 0, true, "공급가액이 0보다 큼");
		Map<String, Object> out = new HashMap<>();
		out.put("SUPPLIER", sup);
		out.put("PARTNER", p);
		out.put("PARTNER_NM", g.get(0).get("PARTNER_NM"));
		out.put("INV_NO", inv);
		out.put("ITEMS", items);
		out.put("QTY", QTY);
		out.put("PRICE", PRICE);
		out.put("SUPPLY", supply);
		out.put("TAX", taxSum);
		LocalDate end = HometaxExcel.lastWeekday(m), today = LocalDate.now(ZoneId.of("Asia/Seoul"));
		out.put("WRITE_DT", (end.isAfter(today) ? today : end).toString()); // 미래 작성일자는 발급 안 됨
		out.put("TODAY", today.toString());
		out.put("CHECKS", checks);
		out.put("ENV", env(conf()));
		return out;
	}

	private static void check(List<Map<String, Object>> checks, boolean ok, boolean block, String text) {
		Map<String, Object> c = new HashMap<>();
		c.put("OK", ok);
		c.put("BLOCK", block);
		c.put("TEXT", text);
		checks.add(c);
	}

	/** 미리보기를 다시 만들어 막는 점검이 없을 때만 보낸다. 성공하면 장을 발급 완료로 잠그고 기록을 남긴다 */
	public Map<String, Object> issue(String ym, String[] keys, String writeDt, String purpose, String email, boolean saveEmail, String env, String loginId, List<Map<String, Object>> visible) throws Exception {
		Map<String, Object> pv = preview(ym, keys, visible);
		// 테스트로 알고 누른 창이 열려 있는 사이 설정이 운영으로 바뀌면 실제로 나가지 않게
		if (!pv.get("ENV").equals(env)) throw new IllegalArgumentException("발급 환경(테스트·운영)이 바뀌었습니다: 화면을 새로 고친 뒤 다시 해 주세요.");
		@SuppressWarnings("unchecked")
		Map<String, Object> p = (Map<String, Object>) pv.get("PARTNER");
		String mail = s(email).trim();
		if (!mail.isEmpty()) {
			if (!mail.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || mail.length() > 100) throw new IllegalArgumentException("세금계산서 이메일을 확인해 주세요.");
			if (p != null) p.put("TAX_EMAIL", mail);
		}
		@SuppressWarnings("unchecked")
		List<Map<String, Object>> checks = (List<Map<String, Object>>) pv.get("CHECKS");
		for (Map<String, Object> c : checks) if (Boolean.TRUE.equals(c.get("BLOCK")) && !Boolean.TRUE.equals(c.get("OK"))) throw new IllegalArgumentException("발급할 수 없습니다: " + c.get("TEXT"));
		LocalDate wd = PayCalc.date(writeDt);
		YearMonth m = BoTradeService.month(ym);
		if (wd == null || !YearMonth.from(wd).equals(m)) throw new IllegalArgumentException("작성일자는 " + ym + " 안의 날짜여야 합니다.");
		if (wd.isAfter(LocalDate.now(ZoneId.of("Asia/Seoul")))) throw new IllegalArgumentException("작성일자는 오늘 이후로 할 수 없습니다: 오늘이나 그 전 날짜를 골라 주세요.");
		if (!"01".equals(purpose) && !"02".equals(purpose)) throw new IllegalArgumentException("영수/청구를 골라 주세요.");
		Map<String, String> a = auth();
		String munseo = "EST" + LocalDateTime.now(ZoneId.of("Asia/Seoul")).format(DateTimeFormatter.ofPattern("yyMMddHHmmssSSS")) + ThreadLocalRandom.current().nextInt(100, 1000);
		@SuppressWarnings("unchecked")
		JSONObject body = request(a, munseo, trade.supplier(), p, (List<Map<String, Object>>) pv.get("ITEMS"), wd, purpose, (Long) pv.get("SUPPLY"), (Long) pv.get("TAX"));
		JSONObject r = call(a.get("ENV"), "post", body);
		if (!"0".equals(s(r.get("code")))) throw new IllegalArgumentException("홈택스빌이 받지 않았습니다: " + s(r.get("code")) + " " + s(r.get("msg")));
		Map<String, Object> h = new HashMap<>();
		h.put("MUNSEO_ID", munseo);
		h.put("YM", ym);
		h.put("PARTNER_SQ", p.get("PARTNER_SQ"));
		h.put("INV_NO", pv.get("INV_NO"));
		h.put("KEYS_TXT", String.join(",", keys));
		h.put("ENV_CD", a.get("ENV"));
		h.put("WRITE_DT", wd.toString());
		h.put("SUPPLY_AMT", pv.get("SUPPLY"));
		h.put("TAX_AMT", pv.get("TAX"));
		h.put("MSG", s(r.get("msg")));
		h.put("REQ_EMPLY_ID", loginId);
		mapper.insertIssueH(h);
		// 운영으로 보낸 장만 잠근다(묶음·금액 못 고침). 발급 실패로 돌아오면 refresh 가 푼다. 테스트는 미발급 그대로
		if ("PROD".equals(a.get("ENV"))) trade.issue("SALE", ym, keys, true, new HashSet<>(Arrays.asList(keys)));
		if (saveEmail && !mail.isEmpty() && p != null) {
			Map<String, Object> q = new HashMap<>();
			q.put("PARTNER_SQ", p.get("PARTNER_SQ"));
			q.put("TAX_EMAIL", mail);
			mapper.updatePartnerTaxEmail(q);
		}
		Map<String, Object> out = new HashMap<>();
		out.put("MUNSEO_ID", munseo);
		out.put("ENV", a.get("ENV"));
		return out;
	}

	/** 홈택스빌 정발행 요청(예제 RestApiSample_post 와 같은 칸). 청구(02)면 외상미수금, 영수(01)면 현금에 합계 */
	@SuppressWarnings("unchecked")
	static JSONObject request(Map<String, String> a, String munseo, Map<String, String> sup, Map<String, Object> p, List<Map<String, Object>> items, LocalDate wd, String purpose, long supply, long tax) {
		JSONObject d = req(a, munseo);
		String ymd = wd.format(DateTimeFormatter.BASIC_ISO_DATE);
		String[][] blank = { { "signature" }, { "issueid" }, { "description" }, { "modifytype" }, { "originalissueid" }, { "si_id" }, { "si_startdt" }, { "si_enddt" }, { "ir_busename" }, { "ir_name" }, { "ir_cell" }, { "ie_taxnumber" },
				{ "ie_busename1" }, { "ie_name1" }, { "ie_cell1" }, { "ie_busename2" }, { "ie_name2" }, { "ie_cell2" }, { "ie_email2" }, { "su_companynumber" }, { "su_biztype" }, { "su_companyname" }, { "su_bizclassification" },
				{ "su_taxnumber" }, { "su_ceoname" }, { "su_busename" }, { "su_name" }, { "su_cell" }, { "su_email" }, { "su_companyaddress" }, { "scheck" }, { "draft" } };
		for (String[] b : blank) d.put(b[0], b[0].equals("scheck") || b[0].equals("draft") ? "0" : "");
		d.put("typecode1", "01"); // 01 일반 세금계산서
		d.put("typecode2", "01");
		d.put("issuedate", ymd);
		d.put("purposetype", purpose);
		d.put("si_hcnt", "0");
		d.put("ir_companynumber", HometaxExcel.digits(sup.get("BIZ_NO")));
		d.put("ir_biztype", HometaxExcel.cut(sup.get("TYPE"), 40));
		d.put("ir_companyname", HometaxExcel.cut(sup.get("NM"), 70));
		d.put("ir_bizclassification", HometaxExcel.cut(sup.get("ITEM"), 60));
		d.put("ir_ceoname", HometaxExcel.cut(sup.get("CEO"), 30));
		d.put("ir_email", HometaxExcel.cut(sup.get("EMAIL"), 40));
		d.put("ir_companyaddress", HometaxExcel.cut(sup.get("ADDR"), 150));
		d.put("ie_companynumber", HometaxExcel.digits(s(p.get("BIZ_NO"))));
		d.put("ie_biztype", HometaxExcel.cut(s(p.get("BIZ_TYPE")), 40));
		d.put("ie_companyname", HometaxExcel.cut(s(p.get("PARTNER_NM")), 70));
		d.put("ie_bizclassification", HometaxExcel.cut(s(p.get("BIZ_ITEM")), 60));
		d.put("partytypecode", "01"); // 01 사업자등록번호
		d.put("ie_ceoname", HometaxExcel.cut(s(p.get("CEO_NM")), 30));
		d.put("ie_email1", HometaxExcel.cut(s(p.get("TAX_EMAIL")), 40));
		d.put("ie_companyaddress", HometaxExcel.cut(s(p.get("ADDR")), 150));
		String total = String.valueOf(supply + tax);
		d.put("cash", "01".equals(purpose) ? total : "0");
		d.put("uncollected", "02".equals(purpose) ? total : "0");
		d.put("chargetotal", String.valueOf(supply));
		d.put("taxtotal", String.valueOf(tax));
		d.put("grandtotal", total);
		JSONArray list = new JSONArray();
		for (Map<String, Object> it : items) {
			JSONObject o = new JSONObject();
			o.put("description", ""); // 품목 비고
			o.put("supplyprice", s(it.get("AMT")));
			o.put("quantity", QTY);
			o.put("unit", HometaxExcel.cut(s(it.get("PERIOD")), 60)); // 규격: 기간
			o.put("subject", s(it.get("ITEM_NM")));
			o.put("gyymmdd", ymd);
			o.put("tax", s(it.get("TAX")));
			o.put("unitprice", PRICE);
			list.add(o);
		}
		d.put("taxdetailList", list);
		return d;
	}

	@SuppressWarnings("unchecked")
	private static JSONObject req(Map<String, String> a, String munseo) {
		JSONObject d = new JSONObject();
		d.put("hometaxbill_id", a.get("hometaxbill_id"));
		d.put("spass", a.get("spass"));
		d.put("apikey", a.get("apikey"));
		d.put("homemunseo_id", munseo);
		return d;
	}

	private static JSONObject call(String env, String path, JSONObject body) throws Exception {
		String base = "PROD".equals(env) ? PROD_URL : TEST_URL;
		if (base.isEmpty()) throw new IllegalArgumentException("운영 발행 주소가 없어 보낼 수 없습니다.");
		HttpURLConnection con = (HttpURLConnection) new URL(base + path).openConnection();
		con.setConnectTimeout(10000);
		con.setReadTimeout(20000);
		con.setRequestMethod("POST");
		con.setRequestProperty("Content-Type", "application/json");
		con.setDoOutput(true);
		try (OutputStreamWriter w = new OutputStreamWriter(con.getOutputStream(), StandardCharsets.UTF_8)) {
			w.write(body.toJSONString());
		}
		if (con.getResponseCode() != 200) throw new IllegalArgumentException("홈택스빌 서버 응답 오류(" + con.getResponseCode() + ")");
		StringBuilder sb = new StringBuilder();
		try (BufferedReader br = new BufferedReader(new InputStreamReader(con.getInputStream(), StandardCharsets.UTF_8))) {
			for (String line; (line = br.readLine()) != null;) sb.append(line);
		}
		return (JSONObject) new JSONParser().parse(sb.toString());
	}

	// ── 결과 조회 ──
	/** 그 달 발급 기록(화면 꼬리표용) */
	public List<Map<String, Object>> issues(String ym) {
		return mapper.selectIssueH(ym);
	}

	/** 발급 내역 화면: 작성일자 기간(yyyy-MM-dd) */
	public List<Map<String, Object>> issueList(String from, String to) {
		LocalDate f = PayCalc.date(from), t = PayCalc.date(to);
		if (f == null || t == null || f.isAfter(t)) throw new IllegalArgumentException("조회 기간을 확인해 주세요.");
		Map<String, Object> q = new HashMap<>();
		q.put("FROM", f.toString());
		q.put("TO", t.toString());
		return mapper.selectIssueList(q);
	}

	@Scheduled(cron = "0 */5 * * * *")
	public void poll() {
		try {
			refresh();
		} catch (Exception e) {
			System.out.println("HTB_POLL_ERROR " + e.getClass().getSimpleName());
		}
	}

	/** 결과를 모르는 기록을 조회한다. 발급완료(08)면 승인번호를 남기고, 실패(09·99)면 장의 발급 잠금을 푼다 */
	public void refresh() throws Exception {
		List<Map<String, Object>> rows = mapper.selectPendingIssueH();
		if (rows.isEmpty()) return;
		Map<String, String> a = auth();
		for (Map<String, Object> h : rows) {
			if (!s(h.get("ENV_CD")).equals(a.get("ENV"))) continue; // 다른 환경에서 보낸 건은 그 환경으로 바꿨을 때 조회
			JSONObject r = call(a.get("ENV"), "getpkey", req(a, s(h.get("MUNSEO_ID"))));
			String st = s(r.get("declarestatus")).trim(), iid = s(r.get("issueid")).trim(); // 결과가 없으면 공백 한 칸으로 온다
			if (st.isEmpty()) continue;
			Map<String, Object> u = new HashMap<>();
			u.put("MUNSEO_ID", h.get("MUNSEO_ID"));
			u.put("STATUS_CD", st);
			u.put("ISSUE_ID", iid.isEmpty() ? null : iid);
			String msg = (s(r.get("msg2")) + " " + s(r.get("msg"))).trim();
			u.put("MSG", msg.length() > 500 ? msg.substring(0, 500) : msg);
			mapper.updateIssueH(u);
			if (("09".equals(st) || "99".equals(st)) && "PROD".equals(s(h.get("ENV_CD")))) {
				String[] keys = s(h.get("KEYS_TXT")).split(",");
				trade.issue("SALE", s(h.get("YM")), keys, false, new HashSet<>(Arrays.asList(keys)));
			}
		}
	}

	private static String period(Map<String, Object> l) {
		String a = s(l.get("START_DT")), b = s(l.get("END_DT"));
		if (a.length() < 10 || b.length() < 10) return "";
		return Integer.parseInt(a.substring(5, 7)) + "/" + Integer.parseInt(a.substring(8, 10)) + "~" + Integer.parseInt(b.substring(5, 7)) + "/" + Integer.parseInt(b.substring(8, 10));
	}

	private static int num(Object o) {
		return o == null ? 0 : ((Number) o).intValue();
	}

	private static String s(Object o) {
		return o == null ? "" : o.toString();
	}
}
