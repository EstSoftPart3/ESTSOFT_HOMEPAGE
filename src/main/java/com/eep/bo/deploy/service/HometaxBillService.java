package com.eep.bo.deploy.service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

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
	/** 운영 발행 주소. 신안소프트가 알려 준 것이 아니라 찾은 것: 12/24 조회로 우리 인증키 통과, 틀린 키 거절, 테스트 문서 없음을 확인 */
	static final String PROD_URL = "https://www.hometaxbill.com:8084/homtax/";
	/** 모든 줄 수량·단가 고정(사용자 결정): 비우면 홈택스빌이 1~4줄은 빈칸, 5줄부터 0으로 갈라 찍는다. 미리보기도 이 값을 쓴다 */
	static final String QTY = "1", PRICE = "0";
	/** 홈택스빌 칸 길이(EUC-KR 바이트): { 칸, 길이, 이름 }. 미리보기에서 미리 잘라 보내는 값과 같게 보인다 */
	private static final String[][] SUP_FIT = { { "NM", "70", "상호" }, { "CEO", "30", "대표자" }, { "ADDR", "150", "주소" }, { "TYPE", "40", "업태" }, { "ITEM", "60", "종목" }, { "EMAIL", "40", "이메일" } };
	private static final String[][] PARTNER_FIT = { { "PARTNER_NM", "70", "상호" }, { "CEO_NM", "30", "대표자" }, { "ADDR", "150", "주소" }, { "BIZ_TYPE", "40", "업태" }, { "BIZ_ITEM", "60", "종목" } };
	/** 응답을 못 받은 건을 「접수 안 됨」으로 보기까지 기다리는 시간(늦게 접수될 수 있어 바로 풀지 않는다) */
	static final int WAIT_MIN = 10;

	@Autowired
	private BoTradeMapper mapper;
	@Autowired
	private BoTradeService trade;
	@Autowired
	private DeployCloseService deployClose;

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
		return out;
	}

	/** 비밀번호·인증키는 비우면 그대로 둔다 */
	public void saveConf(String id, String pass, String key, String env) {
		String i = s(id).trim();
		if (!i.matches("[A-Za-z0-9_.-]{1,50}")) throw new IllegalArgumentException("회사 ID를 확인해 주세요.");
		if (!"TEST".equals(env) && !"PROD".equals(env)) throw new IllegalArgumentException("환경을 골라 주세요.");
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
		boolean issued = false;
		for (Map<String, Object> l : g) issued |= l.get("ISSUE_DT") != null;
		check(checks, !issued, true, "아직 발급하지 않은 장(두 번 발급 막음)");
		check(checks, supply > 0, true, "공급가액이 0보다 큼");
		fit(checks, sup, SUP_FIT, "공급자");
		if (p != null) fit(checks, p, PARTNER_FIT, "공급받는자");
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
		out.put("CLOSED", deployClose.closedMonths().containsKey(m.toString()));
		out.put("ENV", env(conf()));
		return out;
	}

	/** 홈택스빌 칸보다 긴 값을 잘라 넣고, 잘린 칸을 알린다(막지는 않음) */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	static void fit(List<Map<String, Object>> checks, Map m, String[][] limits, String who) {
		for (String[] f : limits) {
			String v = s(m.get(f[0])).trim(), c = HometaxExcel.cut(v, Integer.parseInt(f[1]));
			if (c.equals(v)) continue;
			m.put(f[0], c);
			check(checks, false, false, who + " " + f[2] + " 칸이 길어 뒤가 빠집니다. 위에 보이는 데까지만 나갑니다(빠지는 부분: " + v.substring(c.length()) + ")");
		}
	}

	private static void check(List<Map<String, Object>> checks, boolean ok, boolean block, String text) {
		Map<String, Object> c = new HashMap<>();
		c.put("OK", ok);
		c.put("BLOCK", block);
		c.put("TEXT", text);
		checks.add(c);
	}

	/**
	 * 미리보기를 다시 만들어 막는 점검이 없을 때만 보낸다.
	 * 보내기 전에 기록(WAIT)과 장 잠금을 먼저 남긴다: 응답이 끊겨도 같은 장이 두 번 나가지 않고, 접수됐는지는 refresh 가 문서번호로 확인한다.
	 */
	public Map<String, Object> issue(String ym, String[] keys, String writeDt, String purpose, String email, boolean saveEmail, String env, String loginId, List<Map<String, Object>> visible) throws Exception {
		Map<String, Object> pv = preview(ym, keys, visible);
		// 테스트로 알고 누른 창이 열려 있는 사이 설정이 운영으로 바뀌면 실제로 나가지 않게
		if (!pv.get("ENV").equals(env)) throw new IllegalArgumentException("발급 환경(테스트·운영)이 바뀌었습니다: 화면을 새로 고친 뒤 다시 해 주세요.");
		// 운영은 그 달 투입현황을 마감해야 나간다(12/24 사용자)
		if ("PROD".equals(env) && !Boolean.TRUE.equals(pv.get("CLOSED"))) throw new IllegalArgumentException(ym + " 투입현황 마감 전이라 발급할 수 없습니다. 투입현황에서 마감한 뒤 다시 해 주세요.");
		@SuppressWarnings("unchecked")
		Map<String, Object> p = (Map<String, Object>) pv.get("PARTNER");
		@SuppressWarnings("unchecked")
		List<Map<String, Object>> checks = (List<Map<String, Object>>) pv.get("CHECKS");
		for (Map<String, Object> c : checks) if (Boolean.TRUE.equals(c.get("BLOCK")) && !Boolean.TRUE.equals(c.get("OK"))) throw new IllegalArgumentException("발급할 수 없습니다: " + c.get("TEXT"));
		// 이메일 없이는 테스트도 안 나간다. 저장된 주소로 대신 보내지 않고 화면에 보이던 값만 쓴다(12/31 사용자)
		String mail = mail(email);
		p.put("TAX_EMAIL", mail);
		LocalDate wd = PayCalc.date(writeDt);
		YearMonth m = BoTradeService.month(ym);
		if (wd == null || !YearMonth.from(wd).equals(m)) throw new IllegalArgumentException("작성일자는 " + ym + " 안의 날짜여야 합니다.");
		if (wd.isAfter(LocalDate.now(ZoneId.of("Asia/Seoul")))) throw new IllegalArgumentException("작성일자는 오늘 이후로 할 수 없습니다: 오늘이나 그 전 날짜를 골라 주세요.");
		if (!"01".equals(purpose) && !"02".equals(purpose)) throw new IllegalArgumentException("영수/청구를 골라 주세요.");
		Map<String, String> a = auth();
		String munseo = munseo();
		@SuppressWarnings("unchecked")
		JSONObject body = request(a, munseo, (Map<String, String>) pv.get("SUPPLIER"), p, (List<Map<String, Object>>) pv.get("ITEMS"), wd, purpose, (Long) pv.get("SUPPLY"), (Long) pv.get("TAX"));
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
		h.put("STATUS_CD", "WAIT");
		h.put("REQ_EMPLY_ID", loginId);
		boolean prod = "PROD".equals(a.get("ENV"));
		synchronized (this) { // 동시에 누른 둘째 요청은 첫째의 기록을 보고 멈춘다
			long live = 0; // 나가 있는 공급가액(계약해제로 취소가 끝난 장은 0이 되어 다시 발급할 수 있다)
			for (Map<String, Object> o : mapper.selectIssueH(ym)) {
				if (!s(o.get("ENV_CD")).equals(a.get("ENV")) || Collections.disjoint(Arrays.asList(s(o.get("KEYS_TXT")).split(",")), Arrays.asList(keys))) continue;
				if ("WAIT".equals(s(o.get("STATUS_CD")))) throw new IllegalArgumentException("이 계산서는 방금 보냈고 홈택스빌에 접수됐는지 확인하고 있습니다. 「발급 내역」에서 결과를 본 뒤 다시 해 주세요.");
				long amt = ((Number) o.get("SUPPLY_AMT")).longValue();
				if (amt > 0 ? !failed(s(o.get("STATUS_CD"))) : "08".equals(s(o.get("STATUS_CD")))) live += amt;
			}
			if (prod && live > 0) throw new IllegalArgumentException("이미 발급한 품목이 들어 있습니다. 「발급 내역」을 확인해 주세요.");
			// 운영으로 보낸 장만 잠근다(묶음·금액 못 고침). 실패로 끝나면 apply 가 푼다. 테스트는 미발급 그대로
			if (prod) trade.issue("SALE", ym, keys, true, new HashSet<>(Arrays.asList(keys)));
			mapper.insertIssueH(h);
		}
		String[] res = post(h, body);
		String st = res[0];
		if ("REJ".equals(st)) throw new IllegalArgumentException(res[1]);
		if (saveEmail) saveMail(p.get("PARTNER_SQ"), mail);
		Map<String, Object> out = new HashMap<>();
		out.put("MUNSEO_ID", munseo);
		out.put("ENV", a.get("ENV"));
		out.put("STATUS_CD", st);
		return out;
	}

	private static String munseo() {
		return "EST" + LocalDateTime.now(ZoneId.of("Asia/Seoul")).format(DateTimeFormatter.ofPattern("yyMMddHHmmssSSS")) + ThreadLocalRandom.current().nextInt(100, 1000);
	}

	private static String mail(String email) {
		String mail = s(email).trim();
		if (mail.isEmpty()) throw new IllegalArgumentException("공급받는자 이메일이 없어 발급할 수 없습니다. 미리보기에서 이메일을 넣어 주세요.");
		if (!mail.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) throw new IllegalArgumentException("공급받는자 이메일 형식을 확인해 주세요.");
		if (mail.length() > 40) throw new IllegalArgumentException("세금계산서 이메일은 40자까지 보낼 수 있습니다. 더 짧은 주소를 넣어 주세요.");
		return mail;
	}

	private void saveMail(Object partnerSq, String mail) {
		Map<String, Object> q = new HashMap<>();
		q.put("PARTNER_SQ", partnerSq);
		q.put("TAX_EMAIL", mail);
		mapper.updatePartnerTaxEmail(q);
	}

	/** 기록(WAIT)을 남긴 장을 보내고 결과를 반영한다. @return { SENT·REJ·WAIT, 안내 } */
	private String[] post(Map<String, Object> h, JSONObject body) {
		String st = "WAIT", msg = "홈택스빌 응답을 받지 못해 접수됐는지 확인하고 있습니다";
		try {
			JSONObject r = call(s(h.get("ENV_CD")), "post", body);
			String code = s(r.get("code")).trim();
			if ("0".equals(code)) {
				st = "SENT";
				msg = s(r.get("msg"));
			} else if (!code.isEmpty()) {
				st = "REJ";
				msg = "홈택스빌이 받지 않았습니다: " + code + " " + s(r.get("msg"));
			}
		} catch (ConnectException | UnknownHostException e) { // 연결 전에 끊겼으니 보낸 것이 없다
			st = "REJ";
			msg = "홈택스빌에 연결하지 못해 보내지 않았습니다. 잠시 뒤 다시 해 주세요.";
		} catch (Exception e) { // 시간 초과 등: 접수됐을 수도 있다
			System.out.println("HTB_ISSUE_UNKNOWN " + h.get("MUNSEO_ID") + " " + e.getClass().getSimpleName());
		}
		apply(h, st, null, msg);
		return new String[] { st, msg };
	}

	// ── 수정발급: 발급완료된 장을 홈택스빌에 저장된 내용 그대로 마이너스로 취소하고(N), 착오정정이면 지금 업체 정보로 새로 낸다(R) ──
	private static final String FIX = "01", CANCEL = "04";

	/** 살아 있는(실패하지 않은) 수정발급 기록 */
	private List<Map<String, Object>> amends(String munseoId) {
		List<Map<String, Object>> l = new ArrayList<>(mapper.selectAmends(munseoId));
		l.removeIf(c -> failed(s(c.get("STATUS_CD"))));
		return l;
	}

	/** 아직 안 나간 쪽: N 취소분, R 새 계산서. 한쪽이 실패했으면 그쪽만 다시 보낸다 */
	private List<String> missing(String munseoId, String code) {
		List<String> kinds = new ArrayList<>(FIX.equals(code) ? Arrays.asList("N", "R") : Arrays.asList("N"));
		for (Map<String, Object> c : amends(munseoId)) {
			if (!code.equals(s(c.get("MOD_CD")))) throw new IllegalArgumentException("이미 다른 사유로 수정발급한 계산서입니다.");
			if ("WAIT".equals(s(c.get("STATUS_CD")))) throw new IllegalArgumentException("방금 보낸 수정발급이 홈택스빌에 접수됐는지 확인하고 있습니다. 「발급 내역」에서 결과를 본 뒤 다시 해 주세요.");
			kinds.remove(((Number) c.get("SUPPLY_AMT")).longValue() < 0 ? "N" : "R");
		}
		if (kinds.isEmpty()) throw new IllegalArgumentException("이미 수정발급한 계산서입니다.");
		return kinds;
	}

	/** 보낼 요청을 만든다(미리보기와 발급이 같이 쓴다). out: 당초 기록 REC, 종류별 요청 N·R, 알릴 것 WARN */
	private Map<String, Object> amendBodies(String munseoId, String code, String mail, String writeDt, Predicate<String> hidden) throws Exception {
		Map<String, Object> h = one(munseoId);
		for (String k : s(h.get("KEYS_TXT")).split(",")) if (hidden.test(k)) throw new IllegalArgumentException("이 계산서는 볼 수 없습니다.");
		if (!FIX.equals(code) && !CANCEL.equals(code)) throw new IllegalArgumentException("수정 사유를 골라 주세요.");
		long supply = ((Number) h.get("SUPPLY_AMT")).longValue(), tax = ((Number) h.get("TAX_AMT")).longValue();
		if (!"08".equals(s(h.get("STATUS_CD"))) || s(h.get("ISSUE_ID")).isEmpty() || supply <= 0) throw new IllegalArgumentException("국세청 승인까지 끝난 계산서만 수정발급할 수 있습니다.");
		Map<String, String> a = auth();
		if (!s(h.get("ENV_CD")).equals(a.get("ENV"))) throw new IllegalArgumentException("지금 발급 환경과 다른 환경에서 보낸 계산서라 수정발급할 수 없습니다.");
		JSONObject r = call(a.get("ENV"), "getpkeyAll", req(a, munseoId));
		if (r.get("taxdetailList") == null) throw new IllegalArgumentException("홈택스빌에서 당초 계산서를 찾지 못했습니다.");
		Map<String, Object> d = doc(r);
		List<Map<String, Object>> plus = new ArrayList<>(), minus = new ArrayList<>();
		long sum = 0, taxSum = 0;
		for (Object o : (List<?>) d.get("ITEMS")) {
			Map<?, ?> it = (Map<?, ?>) o;
			long amt = won(it.get("AMT")), t = won(it.get("TAX"));
			sum += amt;
			taxSum += t;
			for (int sign : new int[] { 1, -1 }) {
				Map<String, Object> n = new HashMap<>();
				n.put("ITEM_NM", it.get("ITEM_NM"));
				n.put("PERIOD", it.get("PERIOD"));
				n.put("AMT", sign * amt);
				n.put("TAX", sign * t);
				(sign > 0 ? plus : minus).add(n);
			}
		}
		if (sum != supply || taxSum != tax || won(d.get("SUPPLY")) != supply || won(d.get("TAX")) != tax) throw new IllegalArgumentException("홈택스빌에 저장된 금액이 우리 기록과 달라 수정발급할 수 없습니다. 홈택스빌에 확인해 주세요.");
		LocalDate first = LocalDate.parse(s(d.get("WRITE_DT")), DateTimeFormatter.BASIC_ISO_DATE), wd = first; // 착오정정은 당초 작성일자 그대로
		if (CANCEL.equals(code)) {
			wd = PayCalc.date(writeDt);
			if (wd == null || wd.isBefore(first) || wd.isAfter(LocalDate.now(ZoneId.of("Asia/Seoul")))) throw new IllegalArgumentException("계약 해제일은 당초 작성일자(" + first + ")부터 오늘까지의 날짜여야 합니다.");
		}
		String note = FIX.equals(code) ? "기재사항 착오정정" : "계약해제, 당초 작성일자 " + first, purpose = s(d.get("PURPOSE"));
		Map<String, Object> out = new HashMap<>();
		List<Map<String, Object>> warn = new ArrayList<>();
		out.put("REC", h);
		out.put("WARN", warn);
		out.put("WRITE_DT", wd.toString());
		out.put("FIRST_DT", first.toString());
		@SuppressWarnings("unchecked")
		Map<String, String> oldSup = new HashMap<>((Map<String, String>) (Map<?, ?>) (Map<?, ?>) d.get("SUPPLIER"));
		@SuppressWarnings("unchecked")
		Map<String, Object> oldP = new HashMap<>((Map<String, Object>) d.get("PARTNER"));
		Map<String, Object> now = null;
		for (Map<String, Object> x : mapper.selectPartnerTax()) if (s(x.get("PARTNER_SQ")).equals(s(h.get("PARTNER_SQ")))) now = new HashMap<>(x);
		if (mail == null) mail = now == null ? s(oldP.get("TAX_EMAIL")) : s(now.get("TAX_EMAIL")).trim(); // 미리보기 처음 값
		out.put("EMAIL", mail);
		oldP.put("TAX_EMAIL", mail);
		out.put("N", amendBody(request(a, "", oldSup, oldP, minus, wd, purpose, -supply, -tax), code, h, note));
		if (FIX.equals(code)) {
			if (now == null || !HometaxExcel.digits(s(now.get("BIZ_NO"))).equals(HometaxExcel.digits(s(oldP.get("BIZ_NO"))))) throw new IllegalArgumentException("거래처 사업자번호가 당초 계산서와 달라 착오정정으로 낼 수 없습니다. 매출/매입처 관리를 확인해 주세요.");
			Map<String, String> sup = trade.supplier();
			fit(warn, sup, SUP_FIT, "공급자");
			fit(warn, now, PARTNER_FIT, "공급받는자");
			now.put("TAX_EMAIL", mail);
			out.put("R", amendBody(request(a, "", sup, now, plus, wd, purpose, supply, tax), code, h, note));
		}
		return out;
	}

	@SuppressWarnings("unchecked")
	private static JSONObject amendBody(JSONObject d, String code, Map<String, Object> h, String note) {
		d.put("typecode1", "02"); // 02 수정세금계산서
		d.put("modifytype", code);
		d.put("originalissueid", h.get("ISSUE_ID"));
		d.put("description", note);
		return d;
	}

	public Map<String, Object> amendPreview(String munseoId, String code, String writeDt, Predicate<String> hidden) throws Exception {
		List<String> kinds = missing(munseoId, code);
		String today = LocalDate.now(ZoneId.of("Asia/Seoul")).toString();
		Map<String, Object> b = amendBodies(munseoId, code, null, s(writeDt).isEmpty() ? today : writeDt, hidden), out = new HashMap<>();
		List<Map<String, Object>> docs = new ArrayList<>();
		for (String k : kinds) {
			Map<String, Object> d = doc((JSONObject) b.get(k));
			d.put("KIND", k);
			docs.add(d);
		}
		out.put("DOCS", docs);
		for (String k : new String[] { "REC", "WARN", "EMAIL", "WRITE_DT", "FIRST_DT" }) out.put(k, b.get(k));
		out.put("TODAY", today);
		return out;
	}

	/** 취소분을 먼저 보내고, 접수됐을 때만 새 계산서를 보낸다. 두 기록을 미리 남겨 두 번 나가지 않게 한다(중간에 끊기면 refresh 가 「접수 안 됨」으로 푼다) */
	@SuppressWarnings("unchecked")
	public Map<String, Object> amend(String munseoId, String code, String email, String writeDt, boolean saveEmail, String env, String loginId, Predicate<String> hidden) throws Exception {
		String mail = mail(email);
		Map<String, Object> b = amendBodies(munseoId, code, mail, writeDt, hidden), o = (Map<String, Object>) b.get("REC");
		if (!s(o.get("ENV_CD")).equals(env)) throw new IllegalArgumentException("발급 환경(테스트·운영)이 바뀌었습니다: 화면을 새로 고친 뒤 다시 해 주세요.");
		Map<String, Map<String, Object>> hs = new java.util.LinkedHashMap<>();
		synchronized (this) {
			for (String k : missing(munseoId, code)) {
				JSONObject body = (JSONObject) b.get(k);
				Map<String, Object> h = new HashMap<>();
				for (String c : new String[] { "YM", "PARTNER_SQ", "INV_NO", "KEYS_TXT", "ENV_CD" }) h.put(c, o.get(c));
				h.put("MUNSEO_ID", munseo());
				h.put("WRITE_DT", b.get("WRITE_DT"));
				h.put("SUPPLY_AMT", won(body.get("chargetotal")));
				h.put("TAX_AMT", won(body.get("taxtotal")));
				h.put("STATUS_CD", "WAIT");
				h.put("REQ_EMPLY_ID", loginId);
				h.put("MOD_CD", code);
				h.put("ORIG_ID", munseoId);
				body.put("homemunseo_id", h.get("MUNSEO_ID"));
				mapper.insertIssueH(h);
				hs.put(k, h);
			}
		}
		List<String> sent = new ArrayList<>();
		String st = "SENT", msg = "";
		for (Map.Entry<String, Map<String, Object>> e : hs.entrySet()) {
			if (!"SENT".equals(st)) {
				apply(e.getValue(), "REJ", null, "취소분이 접수되지 않아 새 계산서는 보내지 않았습니다.");
				continue;
			}
			String[] res = post(e.getValue(), (JSONObject) b.get(e.getKey()));
			st = res[0];
			msg = res[1];
			if ("SENT".equals(st)) sent.add(e.getKey());
		}
		if ("REJ".equals(st) && sent.isEmpty()) throw new IllegalArgumentException(msg);
		if (saveEmail) saveMail(o.get("PARTNER_SQ"), mail);
		Map<String, Object> out = new HashMap<>();
		out.put("STATUS_CD", st);
		out.put("MSG", msg);
		return out;
	}

	private static long won(Object v) {
		return new java.math.BigDecimal(s(v).trim()).longValueExact();
	}

	/** 홈택스빌 정발행 요청(예제 RestApiSample_post 와 같은 칸). 칸 길이는 preview 의 fit 이 이미 맞췄다. 청구(02)면 외상미수금, 영수(01)면 현금에 합계 */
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
		d.put("ir_biztype", s(sup.get("TYPE")));
		d.put("ir_companyname", s(sup.get("NM")));
		d.put("ir_bizclassification", s(sup.get("ITEM")));
		d.put("ir_ceoname", s(sup.get("CEO")));
		d.put("ir_email", s(sup.get("EMAIL")));
		d.put("ir_companyaddress", s(sup.get("ADDR")));
		d.put("ie_companynumber", HometaxExcel.digits(s(p.get("BIZ_NO"))));
		d.put("ie_biztype", s(p.get("BIZ_TYPE")));
		d.put("ie_companyname", s(p.get("PARTNER_NM")));
		d.put("ie_bizclassification", s(p.get("BIZ_ITEM")));
		d.put("partytypecode", "01"); // 01 사업자등록번호
		d.put("ie_ceoname", s(p.get("CEO_NM")));
		d.put("ie_email1", s(p.get("TAX_EMAIL")).trim());
		d.put("ie_companyaddress", s(p.get("ADDR")));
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

	/** 자체 검사에서 바꿔 끼우려고 private static 이 아니다 */
	JSONObject call(String env, String path, JSONObject body) throws Exception {
		HttpURLConnection con = (HttpURLConnection) new URL(("PROD".equals(env) ? PROD_URL : TEST_URL) + path).openConnection();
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
			refresh(null);
		} catch (Exception e) {
			System.out.println("HTB_POLL_ERROR " + e.getClass().getSimpleName());
		}
	}

	/** 결과를 모르는 기록을 홈택스빌에서 조회한다. ym(작성일자 달)을 주면 그 달 전부, 없으면 최근 7일(5분 배치) */
	public void refresh(String ym) throws Exception {
		if (ym != null) BoTradeService.month(ym);
		Map<String, Object> q = new HashMap<>();
		q.put("YM", ym);
		List<Map<String, Object>> rows = mapper.selectPendingIssueH(q);
		if (rows.isEmpty()) return;
		Map<String, String> a = auth();
		for (Map<String, Object> h : rows) {
			if (!s(h.get("ENV_CD")).equals(a.get("ENV"))) continue; // 다른 환경에서 보낸 건은 그 환경으로 바꿨을 때 조회
			settle(h, call(a.get("ENV"), "getpkey", req(a, s(h.get("MUNSEO_ID")))));
		}
	}

	/** 조회 응답을 기록에 반영한다. 응답을 못 받았던 건(WAIT)이 홈택스빌에 없으면(RERR03) 시간이 지난 뒤에만 「접수 안 됨」으로 푼다 */
	private void settle(Map<String, Object> h, JSONObject r) {
		String st = s(r.get("declarestatus")).trim(), iid = s(r.get("issueid")).trim(); // 결과가 없으면 공백 한 칸으로 온다
		if (!st.isEmpty()) {
			String msg = (s(r.get("msg2")) + " " + s(r.get("msg"))).trim();
			apply(h, st, iid.isEmpty() ? null : iid, "-".equals(msg) ? "" : msg);
		} else if ("WAIT".equals(s(h.get("STATUS_CD"))) && "RERR03".equals(s(r.get("code")).trim()) && num(h.get("AGE_MIN")) >= WAIT_MIN) {
			apply(h, "REJ", null, "홈택스빌에 접수되지 않았습니다. 다시 보내 주세요.");
		}
	}

	/** 상태를 바꾼다. 그 사이 다른 조회가 먼저 바꿨으면(UPDATE 0건) 잠금을 다시 풀지 않는다 */
	private void apply(Map<String, Object> h, String st, String issueId, String msg) {
		Map<String, Object> u = new HashMap<>();
		u.put("MUNSEO_ID", h.get("MUNSEO_ID"));
		u.put("OLD_CD", h.get("STATUS_CD"));
		u.put("STATUS_CD", st);
		u.put("ISSUE_ID", issueId);
		u.put("MSG", msg.length() > 500 ? msg.substring(0, 500) : msg);
		if (mapper.updateIssueH(u) != 1 || !"PROD".equals(s(h.get("ENV_CD")))) return;
		// 잠금을 푸는 때: 발급이 실패했거나, 계약해제 취소가 국세청까지 끝났을 때. 수정발급이 실패한 것은 당초 계산서가 살아 있어 그대로 둔다
		if (s(h.get("MOD_CD")).isEmpty() ? !failed(st) : !CANCEL.equals(h.get("MOD_CD")) || !"08".equals(st)) return;
		String[] keys = s(h.get("KEYS_TXT")).split(",");
		trade.issue("SALE", s(h.get("YM")), keys, false, new HashSet<>(Arrays.asList(keys)));
	}

	/** 발급되지 않고 끝난 상태: 발급실패·인증서 오류·접수 안 됨 */
	private static boolean failed(String st) {
		return "09".equals(st) || "99".equals(st) || "REJ".equals(st);
	}

	/** 발급 내역에서 누른 한 장: 홈택스빌에 저장된 내용을 그대로 가져온다. hidden 은 이 사람에게 숨길 건인지(시크릿 직원) */
	public Map<String, Object> detail(String munseoId, Predicate<String> hidden) throws Exception {
		Map<String, Object> h = one(munseoId);
		for (String k : s(h.get("KEYS_TXT")).split(",")) if (hidden.test(k)) throw new IllegalArgumentException("이 계산서는 볼 수 없습니다.");
		Map<String, String> a = auth();
		if (!s(h.get("ENV_CD")).equals(a.get("ENV"))) throw new IllegalArgumentException("지금 발급 환경(" + ("PROD".equals(a.get("ENV")) ? "운영" : "테스트") + ")과 다른 환경에서 보낸 계산서라 홈택스빌에서 조회할 수 없습니다.");
		JSONObject r = call(a.get("ENV"), "getpkeyAll", req(a, munseoId));
		if (PENDING.contains(s(h.get("STATUS_CD")))) {
			settle(h, r);
			h = one(munseoId);
		}
		Map<String, Object> out = new HashMap<>();
		out.put("REC", h);
		out.put("DOC", r.get("taxdetailList") == null ? null : doc(r));
		out.put("AMENDS", amends(munseoId));
		return out;
	}

	private static final List<String> PENDING = Arrays.asList("WAIT", "SENT", "01", "10", "03", "04", "05", "06");

	private Map<String, Object> one(String munseoId) {
		Map<String, Object> q = new HashMap<>();
		q.put("MUNSEO_ID", munseoId);
		List<Map<String, Object>> l = mapper.selectIssueList(q);
		if (l.isEmpty()) throw new IllegalArgumentException("발급 기록을 찾지 못했습니다.");
		return l.get(0);
	}

	/** getpkeyAll 응답에서 화면에 쓰는 칸만 고른다(응답에 인증키가 들어 있어 통째로 내보내지 않는다). 칸 이름은 preview 와 같다 */
	static Map<String, Object> doc(JSONObject r) {
		Map<String, Object> out = pick(r, "SUPPLY", "chargetotal", "TAX", "taxtotal", "TOTAL", "grandtotal", "CASH", "cash", "DUE", "uncollected", "WRITE_DT", "issuedate", "PURPOSE", "purposetype", "SEND_DT", "senddate", "MOD_CD", "modifytype", "NOTE", "description", "ORIG_ISSUE_ID", "originalissueid");
		if (s(out.get("SEND_DT")).startsWith("1900")) out.put("SEND_DT", ""); // 아직 국세청에 안 보냄
		out.put("SUPPLIER", pick(r, "BIZ_NO", "ir_companynumber", "NM", "ir_companyname", "CEO", "ir_ceoname", "ADDR", "ir_companyaddress", "TYPE", "ir_biztype", "ITEM", "ir_bizclassification", "EMAIL", "ir_email"));
		out.put("PARTNER", pick(r, "BIZ_NO", "ie_companynumber", "PARTNER_NM", "ie_companyname", "CEO_NM", "ie_ceoname", "ADDR", "ie_companyaddress", "BIZ_TYPE", "ie_biztype", "BIZ_ITEM", "ie_bizclassification", "TAX_EMAIL", "ie_email1"));
		List<Map<String, Object>> items = new ArrayList<>();
		for (Object o : (JSONArray) r.get("taxdetailList")) items.add(pick((JSONObject) o, "ITEM_NM", "subject", "PERIOD", "unit", "QTY", "quantity", "PRICE", "unitprice", "AMT", "supplyprice", "TAX", "tax", "YMD", "gyymmdd"));
		out.put("ITEMS", items);
		return out;
	}

	private static Map<String, Object> pick(JSONObject r, String... names) {
		Map<String, Object> m = new HashMap<>();
		for (int i = 0; i < names.length; i += 2) m.put(names[i], s(r.get(names[i + 1])).trim());
		return m;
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
