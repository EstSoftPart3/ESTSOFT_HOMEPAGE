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

	public static void main(String[] args) {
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
		System.out.println("ALL OK");
	}

	static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError("FAIL " + what);
		System.out.println("OK " + what);
	}
}
