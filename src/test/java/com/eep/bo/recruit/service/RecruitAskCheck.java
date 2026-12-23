package com.eep.bo.recruit.service;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 인터뷰 가능 시간 답(공개 링크) 검사. main 으로 실행 */
public class RecruitAskCheck {

	private static final List<String> DAYS = Arrays.asList("2026-12-28", "2026-12-29");

	public static void main(String[] a) {
		String no = "{\"d\":\"2026-12-28\",\"p\":\"NO\"},{\"d\":\"2026-12-29\",\"p\":\"NO\"}";
		eq("[{d=2026-12-28, p=PM,14:00~15:00}, {d=2026-12-29, p=NO}]", run("[{\"d\":\"2026-12-29\",\"p\":\"NO\"},{\"d\":\"2026-12-28\",\"p\":\"14:00~15:00,PM\",\"x\":\"<b>\"}]"));
		eq("AM,PM", RecruitService.cleanSlot("ALL"));
		eq("종일 종일 오전·15:00~16:00 안 돼요", RecruitService.slotName("") + " " + RecruitService.slotName("AM,PM") + " " + RecruitService.slotName("AM,15:00~16:00") + " " + RecruitService.slotName("NO"));
		// 12/28 은 고객사가 오전과 15~16시만 된다
		for (String p : new String[] { "AM", "AM,15:00~16:00", "15:30~16:00", "10:00~12:00" }) eq("[{d=2026-12-28, p=" + p + "}, {d=2026-12-29, p=NO}]", limited(p));
		for (String p : new String[] { "PM", "AM,PM", "11:30~12:30", "15:00~16:30", "ALL" }) eq("고객사가 되는 시간 안에서 골라 주세요. (2026-12-28)", limited(p));
		for (String p : new String[] { "16:00~15:00", "15:00~15:00", "07:00~08:00", "20:00~20:30", "15:00~16:00,17:00~18:00", "15:10~16:00", "XX" }) eq("시간을 확인해 주세요.", limited(p));
		eq("날짜마다 되는 시간이나 「안 돼요」를 눌러 주세요.", limited(""));
		eq("[{d=2026-12-28, p=NO}, {d=2026-12-29, p=NO}, {d=2026-12-30, p=AM}]", run("[" + no + ",{\"d\":\"2026-12-30\",\"p\":\"AM\"}]"));
		eq("대신 되는 날을 하나 이상 눌러 주세요.", run("[" + no + "]"));
		eq("날짜마다 되는 시간이나 「안 돼요」를 눌러 주세요.", run("[{\"d\":\"2026-12-28\",\"p\":\"AM\"}]"));
		eq("날짜마다 되는 시간이나 「안 돼요」를 눌러 주세요.", run(""));
		eq("날짜를 확인해 주세요. (2026-12-01)", run("[" + no + ",{\"d\":\"2026-12-01\",\"p\":\"AM\"}]")); // 지난 날
		eq("날짜를 확인해 주세요.", run("[{\"d\":\"<script>\",\"p\":\"AM\"}]"));
		eq("답을 확인해 주세요.", run("[1]"));
		eq("기록 형식이 올바르지 않아요.", run("[{"));
		System.out.println("OK RecruitAskCheck");
	}

	private static String run(String raw) {
		return run(Collections.emptyMap(), raw);
	}

	private static String limited(String p) {
		return run(Collections.singletonMap("2026-12-28", "AM,15:00~16:00"), "[{\"d\":\"2026-12-28\",\"p\":\"" + p + "\"},{\"d\":\"2026-12-29\",\"p\":\"NO\"}]");
	}

	private static String run(java.util.Map<String, Object> slots, String raw) {
		try {
			return RecruitService.cleanAsk(DAYS, slots, raw, LocalDate.of(2026, 12, 22)).toString();
		} catch (IllegalArgumentException e) {
			return e.getMessage();
		}
	}

	private static void eq(String want, String got) {
		if (!want.equals(got)) throw new AssertionError("기대 " + want + " / 실제 " + got);
	}
}