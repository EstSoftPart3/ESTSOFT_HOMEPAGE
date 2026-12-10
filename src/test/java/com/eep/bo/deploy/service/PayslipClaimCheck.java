package com.eep.bo.deploy.service;

import java.util.HashMap;
import java.util.Map;

/** 출산휴가 실지급 내역 문단 확인: java -cp target/classes;target/test-classes com.eep.bo.deploy.service.PayslipClaimCheck */
public class PayslipClaimCheck {
	public static void main(String[] a) {
		Map<String, Object> s = new HashMap<>();
		s.put("NET", 1635323L);
		String body = "<p>안녕</p><p>지급일자는 <b>{지급일자}</b> 입니다.</p><p>문의</p>";
		check(PayslipService.claimBody(body, s).equals(body), "지원금 없으면 그대로");
		s.put("CLAIM", 1263160L);
		String out = PayslipService.claimBody(body, s);
		check(out.contains("<b>1,263,160원</b>") && out.contains("<b>372,163원</b>") && out.contains("<b>1,635,323원</b>"), "금액");
		check(out.indexOf("실지급액") > out.indexOf("{지급일자}") && out.indexOf("실지급액") < out.indexOf("문의"), "지급일자 문단 뒤");
		check(PayslipService.claimBody("<p>x</p>", s).startsWith("<p>x</p><p>이번 달"), "지급일자 없으면 맨 뒤");
		System.out.println("PayslipClaimCheck OK");
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}
}
