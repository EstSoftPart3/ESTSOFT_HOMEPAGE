package com.eep.bo.quick;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;

/** 퀵 결제 링크 자가검사: main 으로 실행한다(DB·메일 없이). */
public class QuickServiceCheck {

	static int matched;
	static String sql;
	static Object[] args;

	public static void main(String[] a) throws Exception {
		ok(QuickService.amount("23,000원") == 23000 && QuickService.amount(" ") == null, "비용 읽기");
		Map<String, Object> r = new HashMap<>();
		r.put("SEND_DT", "2026-12-24");
		r.put("RECV_NM", "<b>홍길동</b>");
		String html = QuickService.payMailHtml(r, "https://x/quick/pay.do?t=abc");
		ok(html.contains("&lt;b&gt;홍길동") && !html.contains("<b>홍길동") && html.contains("href=\"https://x/quick/pay.do?t=abc\""), "메일 내용 이스케이프");

		QuickService s = new QuickService();
		Field f = QuickService.class.getDeclaredField("jdbc");
		f.setAccessible(true);
		f.set(s, new JdbcTemplate() {
			@Override
			public int update(String q, Object... v) {
				sql = q;
				args = v;
				return matched;
			}
		});
		fails(() -> s.payByLink("t", "", "2026-12-24"), "비용 빈칸");
		fails(() -> s.payByLink("t", "0", "2026-12-24"), "비용 0");
		fails(() -> s.payByLink("t", "-5", "2026-12-24"), "비용 음수");
		fails(() -> s.payByLink("t", "5000", ""), "결제일 빈칸");
		fails(() -> s.payByLink("t", "5000", "2026-02-30"), "없는 날짜");
		ok(sql == null, "검사에서 걸리면 DB 를 부르지 않는다");
		matched = 0;
		fails(() -> s.payByLink("t", "5000", "2026-12-24"), "완료·끝난 링크");
		matched = 2;
		s.payByLink("token", "5,000", "2026-12-24");
		ok(sql.contains("Q.PAY_CD = 'WAIT'") && sql.contains("INTERVAL 90 DAY"), "검토중·기간 안에서만");
		ok(args[0].equals(5000) && "2026-12-24".equals(args[1].toString()) && args[2].toString().matches("[0-9a-f]{64}"), "비용·결제일·토큰 해시");
		System.out.println("OK");
	}

	private static void fails(Runnable r, String what) {
		try {
			r.run();
		} catch (IllegalArgumentException e) {
			return;
		}
		throw new AssertionError("막지 못함: " + what);
	}

	private static void ok(boolean b, String what) {
		if (!b) throw new AssertionError(what);
	}
}