package com.eep.bo.recruit.service;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/** 인터뷰 가능 시간 답(공개 링크) 검사. main 으로 실행 */
public class RecruitAskCheck {

	private static final List<String> DAYS = Arrays.asList("2026-12-28", "2026-12-29");

	public static void main(String[] a) {
		String no = "{\"d\":\"2026-12-28\",\"p\":\"NO\"},{\"d\":\"2026-12-29\",\"p\":\"NO\"}";
		eq("[{d=2026-12-28, p=PM, t=14:00}, {d=2026-12-29, p=NO}]", run("[{\"d\":\"2026-12-29\",\"p\":\"NO\",\"t\":\"\"},{\"d\":\"2026-12-28\",\"p\":\"PM\",\"t\":\"14:00\",\"x\":\"<b>\"}]"));
		eq("[{d=2026-12-28, p=NO}, {d=2026-12-29, p=NO}, {d=2026-12-30, p=AM}]", run("[" + no + ",{\"d\":\"2026-12-30\",\"p\":\"AM\"}]"));
		eq("대신 되는 날을 하나 이상 눌러 주세요.", run("[" + no + "]"));
		eq("날짜마다 하나씩 눌러 주세요.", run("[{\"d\":\"2026-12-28\",\"p\":\"AM\"}]"));
		eq("날짜마다 하나씩 눌러 주세요.", run(""));
		eq("날짜를 확인해 주세요. (2026-12-01)", run("[" + no + ",{\"d\":\"2026-12-01\",\"p\":\"AM\"}]")); // 지난 날
		eq("날짜를 확인해 주세요.", run("[{\"d\":\"<script>\",\"p\":\"AM\"}]"));
		eq("답을 확인해 주세요.", run("[{\"d\":\"2026-12-28\",\"p\":\"XX\"}]"));
		eq("답을 확인해 주세요.", run("[{\"d\":\"2026-12-28\",\"p\":\"AM\",\"t\":\"25:99\"}]"));
		eq("답을 확인해 주세요.", run("[1]"));
		eq("기록 형식이 올바르지 않아요.", run("[{"));
		System.out.println("OK RecruitAskCheck");
	}

	private static String run(String raw) {
		try {
			return RecruitService.cleanAsk(DAYS, raw, LocalDate.of(2026, 12, 22)).toString();
		} catch (IllegalArgumentException e) {
			return e.getMessage();
		}
	}

	private static void eq(String want, String got) {
		if (!want.equals(got)) throw new AssertionError("기대 " + want + " / 실제 " + got);
	}
}