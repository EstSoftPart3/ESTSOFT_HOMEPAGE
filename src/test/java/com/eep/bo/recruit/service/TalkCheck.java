package com.eep.bo.recruit.service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/** 알림톡을 언제 보내는지(2026-12-24 확정 표)와 글에 들어갈 값 검사. main 으로 실행 */
public class TalkCheck {

	private static final LocalDateTime INTV = t("2026-12-28 14:00");

	public static void main(String[] a) {
		eq("DAY 12-27 18:00, ATT0 12-28 09:00, ATT1 12-28 10:00, ATT2 12-28 11:00, ATT3 12-28 12:00, ATT4 12-28 13:00, ARR 12-28 13:30, STA 12-28 13:55, END 12-28 14:15", plan(INTV));
		eq("DAY 12-27 18:00, ATT0 12-28 07:30, ATT1 12-28 08:30, ARR 12-28 09:00, STA 12-28 09:25, END 12-28 09:45", plan(t("2026-12-28 09:30"))); // 10시 전 = 2시간 전
		eq("DAY 12-27 18:00, ATT0 12-28 09:00, ARR 12-28 09:30, STA 12-28 09:55, END 12-28 10:15", plan(t("2026-12-28 10:00")));
		// 갈 차례: 누른 단계와 앞 단계·불참은 멈춤, 일정을 정하기 전 시점은 건너뜀
		eq("DAY ATT0 ATT1 ATT2 ATT3 ATT4 ARR STA END", open());
		eq("DAY ARR STA END", open("attend", "x"));
		eq("DAY END", open("start", "x")); // 도착을 안 누르고 시작을 눌러도 도착은 안 물음
		eq("", open("absent", "x"));
		eq("ATT2 ATT3 ATT4 ARR STA END", open("from", "2026-12-28 10:20"));
		eq("true true false false", TalkService.within(INTV, INTV) + " " + TalkService.within(INTV, INTV.plusMinutes(9)) + " " + TalkService.within(INTV, INTV.plusMinutes(10)) + " " + TalkService.within(INTV, INTV.minusMinutes(1)));
		// 담당자 미확인
		LocalDateTime sent = t("2026-12-28 09:00");
		eq("true false", TalkService.miss("ATT", INTV, sent, chk(), t("2026-12-28 10:00")) + " " + TalkService.miss("ATT", INTV, sent, chk(), t("2026-12-28 09:59")));
		eq("false", "" + TalkService.miss("ATT", INTV, sent, chk("last", "2026-12-28 09:00"), t("2026-12-28 10:00"))); // 받고 열어 봄
		eq("true", "" + TalkService.miss("ATT", INTV, sent, chk("last", "2026-12-27 20:00"), t("2026-12-28 10:00"))); // 어제 연 것은 아님
		eq("false", "" + TalkService.miss("ATT", INTV, sent, chk("attend", "x"), t("2026-12-28 10:00")));
		eq("true false", TalkService.miss("ARR", INTV, sent, chk("attend", "x", "last", "2026-12-28 13:40"), t("2026-12-28 13:50")) + " " + TalkService.miss("ARR", INTV, sent, chk("arrive", "x"), t("2026-12-28 13:50")));
		eq("true false", TalkService.miss("STA", INTV, sent, chk(), t("2026-12-28 14:05")) + " " + TalkService.miss("STA", INTV, null, chk(), t("2026-12-28 14:05"))); // 본인 글이 안 갔으면 담당자도 없음
		eq("true false", TalkService.miss("END", INTV, t("2026-12-28 14:15"), chk(), t("2026-12-28 14:45")) + " " + TalkService.miss("END", INTV, t("2026-12-28 14:15"), chk("absent", "x"), t("2026-12-28 14:45")));
		// 캘린더에서 가져온 것은 켠 것만
		eq("true false true false", sends("N", null) + " " + sends("Y", null) + " " + sends("Y", "Y") + " " + sends("N", "N"));
		// 글에 넣을 값
		Map<String, Object> r = map("INTV_DT", "2026-12-28 14:00", "STAFF_NM", "홍길동", "CLIENT_NM", "가나은행", "INTV_WAY", "VIDEO", "INTV_PLACE", " ", "LINK_TOKEN", "tok", "RECRUIT_SQ", 7);
		eq("{이름=홍길동, 고객사=가나은행, 일시=12/28(월) 14:00, 방식=화상, 장소=해당 없음, 인터뷰담당자=해당 없음, 안내=해당 없음, 영업담당자=김영업 팀장, 영업연락처=010-0000-0000, 링크=tok}",
				"" + TalkService.params("intv_fix", r, chk("sendTel", "010-0000-0000"), null, "김영업 팀장"));
		eq("12/31(목)", "" + TalkService.params("intv_record", r, chk(), null, "").get("작성기한"));
		eq("010-****-5678", TalkService.mask("01012345678"));
		System.out.println("TalkCheck OK");
	}

	private static String plan(LocalDateTime intv) {
		StringBuilder b = new StringBuilder();
		for (TalkService.Ev e : TalkService.plan(intv, TalkService.defaults())) b.append(b.length() == 0 ? "" : ", ").append(e.code).append(' ').append(e.at.format(TalkService.DT).substring(5));
		return b.toString();
	}

	private static String open(Object... chk) {
		StringBuilder b = new StringBuilder();
		for (TalkService.Ev e : TalkService.plan(INTV, TalkService.defaults())) if (TalkService.open(e, map(chk))) b.append(b.length() == 0 ? "" : " ").append(e.code);
		return b.toString();
	}

	private static boolean sends(String cal, String talk) { return TalkService.sends(map("FROM_CAL", cal), talk == null ? map() : map("talk", talk)); }

	private static LocalDateTime t(String s) { return LocalDateTime.parse(s, TalkService.DT); }

	private static Map<String, Object> chk(Object... kv) { return map(kv); }

	private static Map<String, Object> map(Object... kv) {
		Map<String, Object> m = new HashMap<>();
		for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
		return m;
	}

	private static void eq(String want, String got) {
		if (!want.equals(got)) throw new AssertionError("\n기대 " + want + "\n실제 " + got);
	}
}