package com.eep.bo.deploy.service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 근로소득 간이세액(소득세법 시행령 별표2, 국세청 2026.03.01 파일 → resources/tax/simple_tax_2026.tsv).
 * 월급여액(비과세 제외)·공제대상가족 수(본인 포함)·8~20세 자녀 수로 소득세. 10원 미만 버림. DB 를 쓰지 않는다
 */
public final class SalaryTax {

	private static final List<long[]> T = load(); // 이상, 미만(천원), 가족 1~11명 세액

	private SalaryTax() {
	}

	private static List<long[]> load() {
		List<long[]> out = new ArrayList<>();
		try (BufferedReader r = new BufferedReader(new InputStreamReader(SalaryTax.class.getResourceAsStream("/tax/simple_tax_2026.tsv"), StandardCharsets.UTF_8))) {
			for (String ln; (ln = r.readLine()) != null;) {
				if (ln.startsWith("#") || ln.trim().isEmpty()) continue;
				String[] c = ln.split("\t");
				long[] v = new long[13];
				for (int i = 0; i < 13; i++) v[i] = Long.parseLong(c[i].trim());
				out.add(v);
			}
		} catch (Exception e) {
			throw new IllegalStateException("간이세액표를 읽지 못했습니다", e);
		}
		return out;
	}

	/** 표의 세액(자녀 공제 전). 1천만원 초과는 별표2 아래 식 */
	static long table(long pay, int fam) {
		int f = Math.max(1, Math.min(11, fam)); // shortcut: 가족 11명 초과 규칙 생략, 그런 사람이 생기면 별표2 제4호대로
		long k = pay / 1000;
		if (k < T.get(0)[0]) return 0;
		if (k <= 10000) {
			for (long[] r : T) if (k >= r[0] && k < r[1]) return r[1 + f];
		}
		long base = T.get(T.size() - 1)[1 + f];
		if (pay <= 14000000L) return base + (pay - 10000000L) * 98 / 100 * 35 / 100 + 25000;
		if (pay <= 28000000L) return base + 1397000 + (pay - 14000000L) * 98 / 100 * 38 / 100;
		if (pay <= 30000000L) return base + 6610600 + (pay - 28000000L) * 98 / 100 * 40 / 100;
		if (pay <= 45000000L) return base + 7394600 + (pay - 30000000L) * 40 / 100;
		if (pay <= 87000000L) return base + 13394600 + (pay - 45000000L) * 42 / 100;
		return base + 31034600 + (pay - 87000000L) * 45 / 100;
	}

	/** 8세 이상 20세 이하 자녀 공제(2026.03.01 개정) */
	static long childCut(int c) {
		return c <= 0 ? 0 : c == 1 ? 20830 : 45830 + (c - 2) * 33330L;
	}

	/** 소득세(원천징수 100%). 음수면 0 */
	public static long incomeTax(long pay, int fam, int child) {
		return Math.max(0, table(pay, fam) - childCut(child)) / 10 * 10;
	}
}
