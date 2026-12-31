package com.eep.bo.deploy.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.simple.JSONArray;
import org.json.simple.JSONObject;

/** 홈택스빌 정발행 요청 JSON 자체 검사. 실행: java -ea -cp ... HometaxBillCheck */
public class HometaxBillCheck {

	public static void main(String[] args) throws Exception {
		Map<String, String> a = new HashMap<>();
		a.put("hometaxbill_id", "id");
		a.put("spass", "pw");
		a.put("apikey", "key");
		Map<String, String> sup = new HashMap<>();
		sup.put("BIZ_NO", "000-00-00000");
		sup.put("NM", "예시회사");
		sup.put("CEO", "홍대표");
		sup.put("EMAIL", "tax@example.com");
		Map<String, Object> p = new HashMap<>();
		p.put("BIZ_NO", "111-11-11111");
		p.put("PARTNER_NM", "가나다");
		p.put("CEO_NM", "김대표");
		p.put("TAX_EMAIL", "bill@example.com");
		List<Map<String, Object>> items = new ArrayList<>();
		for (int i = 0; i < 12; i++) { // 4줄 넘는 장도 줄 수 그대로
			Map<String, Object> it = new HashMap<>();
			it.put("ITEM_NM", "용역-" + i);
			it.put("PERIOD", "11/1~11/30");
			it.put("AMT", 1000000L);
			it.put("TAX", 100000L);
			items.add(it);
		}
		JSONObject d = HometaxBillService.request(a, "EST1", sup, p, items, LocalDate.of(2026, 11, 30), "02", 12000000L, 1200000L);
		check("id".equals(d.get("hometaxbill_id")) && "EST1".equals(d.get("homemunseo_id")), "인증·문서번호");
		check("20261130".equals(d.get("issuedate")) && "02".equals(d.get("purposetype")) && "01".equals(d.get("typecode1")), "작성일자·청구·일반");
		check("0000000000".equals(d.get("ir_companynumber")) && "1111111111".equals(d.get("ie_companynumber")), "사업자번호 숫자만");
		check("12000000".equals(d.get("chargetotal")) && "1200000".equals(d.get("taxtotal")) && "13200000".equals(d.get("grandtotal")), "합계");
		check("13200000".equals(d.get("uncollected")) && "0".equals(d.get("cash")), "청구면 외상미수금");
		check(((JSONArray) d.get("taxdetailList")).size() == 12, "품목 12줄 그대로");
		JSONObject first = (JSONObject) ((JSONArray) d.get("taxdetailList")).get(0);
		check("1000000".equals(first.get("supplyprice")) && "20261130".equals(first.get("gyymmdd")) && "11/1~11/30".equals(first.get("unit")) && "".equals(first.get("description")) && "0".equals(first.get("unitprice")) && "1".equals(first.get("quantity")), "품목 칸(규격 기간, 비고 빈칸, 수량 1, 단가 0)");
		JSONObject r = HometaxBillService.request(a, "EST2", sup, p, items, LocalDate.of(2026, 11, 30), "01", 12000000L, 1200000L);
		check("13200000".equals(r.get("cash")) && "0".equals(r.get("uncollected")), "영수면 현금");
		once();
		System.out.println("ALL OK");
	}

	/** 두 번 발급 방지·결과 반영·종목 잘림: 표와 홈택스빌을 흉내 내 issue·refresh·detail 을 그대로 돌린다 */
	@SuppressWarnings("unchecked")
	static void once() throws Exception {
		String key = common.util.RrnCipher.encrypt("x"), today = LocalDate.now(java.time.ZoneId.of("Asia/Seoul")).toString(), ym = today.substring(0, 7);
		String[] env = { "PROD" };
		List<Map<String, Object>> hist = new ArrayList<>();
		List<Boolean> locks = new ArrayList<>();
		List<JSONObject> sent = new ArrayList<>();
		Object[] reply = new Object[1];
		StringBuilder item = new StringBuilder();
		for (int i = 0; i < 60; i++) item.append('가'); // 120바이트
		com.eep.mapper.BoTradeMapper mapper = (com.eep.mapper.BoTradeMapper) java.lang.reflect.Proxy.newProxyInstance(HometaxBillCheck.class.getClassLoader(), new Class[] { com.eep.mapper.BoTradeMapper.class }, (o, m, a) -> {
			switch (m.getName()) {
			case "selectHtbConf": return java.util.Arrays.asList(map("K", "ID", "V", "id"), map("K", "PASS", "V", key), map("K", "KEY", "V", key), map("K", "ENV", "V", env[0]));
			case "selectPartnerTax": return java.util.Arrays.asList(map("PARTNER_SQ", 1, "PARTNER_NM", "가나다", "BIZ_NO", "1111111111", "CEO_NM", "김대표", "BIZ_ITEM", item.toString(), "TAX_EMAIL", "bill@example.com"));
			case "insertIssueH": hist.add(new HashMap<>((Map<String, Object>) a[0])); return 1;
			case "updateIssueH":
				for (Map<String, Object> h : hist) if (h.get("MUNSEO_ID").equals(((Map<String, Object>) a[0]).get("MUNSEO_ID")) && h.get("STATUS_CD").equals(((Map<String, Object>) a[0]).get("OLD_CD"))) {
					h.putAll((Map<String, Object>) a[0]);
					return 1;
				}
				return 0;
			default: return new ArrayList<>(hist); // selectIssueH·selectPendingIssueH·selectIssueList
			}
		});
		HometaxBillService svc = new HometaxBillService() {
			@Override
			JSONObject call(String e, String path, JSONObject body) throws Exception {
				if (path.equals("post")) sent.add(body);
				if (reply[0] instanceof Exception) throw (Exception) reply[0];
				return (JSONObject) new org.json.simple.parser.JSONParser().parse((String) reply[0]);
			}
		};
		set(svc, "mapper", mapper);
		set(svc, "trade", new BoTradeService() {
			@Override
			public Map<String, String> supplier() {
				Map<String, String> s = new HashMap<>();
				for (String k : new String[] { "NM", "CEO", "ADDR", "TYPE", "ITEM", "EMAIL" }) s.put(k, "예시");
				s.put("BIZ_NO", "0000000000");
				return s;
			}

			@Override
			public void issue(String kind, String y, String[] keys, boolean on, java.util.Set<String> valid) {
				locks.add(on);
			}
		});
		boolean[] closed = { false };
		set(svc, "deployClose", new DeployCloseService() {
			@Override
			public Map<String, Object> closedMonths() {
				return closed[0] ? map(ym, "x") : new HashMap<>();
			}
		});
		String[] keys = { "D:1" };
		String[] mail = { "bill@example.com" };
		java.util.concurrent.Callable<String> go = () -> {
			List<Map<String, Object>> v = new ArrayList<>();
			v.add(map("KEY", "D:1", "PARTNER_SQ", 1, "PARTNER_NM", "가나다", "INV_NO", 1, "SORT_NO", 1, "ITEM_NM", "용역", "AMT", 1000L));
			try {
				return (String) svc.issue(ym, keys, today, "02", mail[0], false, env[0], "u", v).get("STATUS_CD");
			} catch (IllegalArgumentException e) {
				return e.getMessage();
			}
		};
		check(go.call().contains("투입현황 마감") && sent.isEmpty() && hist.isEmpty() && locks.isEmpty(), "투입현황 마감 전에는 운영 발급 안 나감");
		closed[0] = true;
		mail[0] = " ";
		check(go.call().contains("이메일이 없어") && sent.isEmpty() && hist.isEmpty() && locks.isEmpty(), "이메일을 비우면 거래처에 저장돼 있어도 안 나감");
		mail[0] = "bill@";
		check(go.call().contains("이메일 형식") && sent.isEmpty() && hist.isEmpty(), "이메일 형식이 틀리면 안 나감");
		mail[0] = "bill@example.com";
		// 응답이 끊김 → 기록·잠금이 남고 다시 눌러도 안 나간다
		reply[0] = new java.net.SocketTimeoutException();
		check("WAIT".equals(go.call()) && sent.size() == 1 && locks.toString().equals("[true]"), "응답 끊김: 확인 중으로 남기고 잠금");
		check(go.call().contains("접수됐는지") && sent.size() == 1, "다시 눌러도 안 나감");
		check(((String) sent.get(0).get("ie_bizclassification")).length() == 30, "종목 60바이트까지");
		// 아직 없다는 답: 10분 전에는 풀지 않고, 지나면 풀어 다시 보낼 수 있다
		reply[0] = "{\"code\":\"RERR03\",\"declarestatus\":\" \"}";
		hist.get(0).put("AGE_MIN", 3L);
		svc.refresh(null);
		check("WAIT".equals(hist.get(0).get("STATUS_CD")), "3분: 계속 확인 중");
		hist.get(0).put("AGE_MIN", 10L);
		svc.refresh(null);
		check("REJ".equals(hist.get(0).get("STATUS_CD")) && locks.toString().equals("[true, false]"), "10분: 접수 안 됨, 잠금 풀림");
		reply[0] = "{\"code\":\"0\",\"msg\":\"\"}";
		check("SENT".equals(go.call()) && sent.size() == 2, "그 뒤 정상 발급");
		check(go.call().contains("이미 발급") && sent.size() == 2, "발급한 품목은 다시 안 나감(화면이 옛 값이어도)");
		// 거절·연결 실패는 바로 풀린다
		hist.clear(); locks.clear();
		reply[0] = "{\"code\":\"E1\",\"msg\":\"bad\"}";
		check(go.call().contains("E1 bad") && locks.toString().equals("[true, false]"), "거절: 잠금 풀림");
		reply[0] = new java.net.ConnectException();
		check(go.call().contains("보내지 않았습니다") && locks.size() == 4, "연결 실패: 잠금 풀림");
		// 두 사람이 동시에 눌러도 한 장
		hist.clear(); sent.clear();
		reply[0] = "{\"code\":\"0\"}";
		java.util.concurrent.ExecutorService ex = java.util.concurrent.Executors.newFixedThreadPool(8);
		ex.invokeAll(java.util.Collections.nCopies(8, go));
		ex.shutdown();
		check(sent.size() == 1, "동시에 8번 눌러도 1장");
		// 상세: 인증키를 내보내지 않고, 상태도 그 자리에서 맞춘다
		reply[0] = "{\"apikey\":\"SECRET\",\"declarestatus\":\"08\",\"issueid\":\"N1\",\"senddate\":\"1900-01-01 00:00:00.0\",\"chargetotal\":\"1000\",\"taxdetailList\":[{\"subject\":\"용역\",\"quantity\":\"1.00\"}]}";
		Map<String, Object> dt = svc.detail("x", k -> false);
		check("08".equals(((Map<String, Object>) dt.get("REC")).get("STATUS_CD")) && "".equals(((Map<String, Object>) dt.get("DOC")).get("SEND_DT")) && !dt.toString().contains("SECRET"), "상세: 상태 반영, 인증키 없음");
		boolean denied = false;
		try { svc.detail("x", k -> true); } catch (IllegalArgumentException e) { denied = true; }
		check(denied, "시크릿 직원이 든 장은 거절");
		// 테스트 환경은 여러 번 보낼 수 있고 잠그지 않는다
		env[0] = "TEST"; closed[0] = false; hist.clear(); sent.clear(); locks.clear();
		reply[0] = "{\"code\":\"0\"}";
		go.call(); go.call();
		check(sent.size() == 2 && locks.isEmpty(), "테스트는 마감 전에도 반복 발급·잠금 없음");
	}

	static Map<String, Object> map(Object... kv) {
		Map<String, Object> m = new HashMap<>();
		for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
		return m;
	}

	static void set(Object o, String field, Object v) throws Exception {
		java.lang.reflect.Field f = HometaxBillService.class.getDeclaredField(field);
		f.setAccessible(true);
		f.set(o, v);
	}

	static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError("FAIL " + what);
		System.out.println("OK " + what);
	}
}
