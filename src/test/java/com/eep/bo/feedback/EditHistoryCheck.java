package com.eep.bo.feedback;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 수정 이력 묶기 자체 검사. 실행: java -cp target/classes;target/test-classes com.eep.bo.feedback.EditHistoryCheck */
public class EditHistoryCheck {
	static Map<String, Object> m(Object... kv) {
		Map<String, Object> r = new HashMap<>();
		for (int i = 0; i < kv.length; i += 2) r.put((String) kv[i], kv[i + 1]);
		return r;
	}
	static void eq(Object a, Object b) { if (!String.valueOf(a).equals(String.valueOf(b))) throw new AssertionError(a + " != " + b); }

	public static void main(String[] a) {
		Timestamp t = Timestamp.valueOf("2026-11-30 14:32:05");
		List<Map<String, Object>> leg = new ArrayList<>();
		leg.add(m("AT", t, "EMPLY_ID", "lee", "EMPLY_NM", "이국환", "FIELD_NM", "SALE_PRICE", "STAFF_NM", "홍길동", "PRJ_NM", "A사 차세대", "BEFORE_VAL", "4500000", "AFTER_VAL", "4800000"));
		leg.add(m("AT", Timestamp.valueOf("2026-11-29 09:00:00"), "EMPLY_ID", "kim", "EMPLY_NM", "김영희", "FIELD_NM", "NEW", "STAFF_NM", "박민수", "PRJ_NM", null));
		List<Map<String, Object>> d = EditHistory.fromLegacy(leg, "D", true);
		eq(d.get(0).get("TARGET_NM"), "홍길동 · A사 차세대");
		eq(d.get(0).get("DIFF_TXT"), "매출단가: 4,500,000 → 4,800,000");
		eq(d.get(1).get("ACT_NM"), "등록");
		eq(d.get(1).get("DIFF_TXT"), "");
		eq(EditHistory.fromLegacy(leg, "D", false).get(0).get("DIFF_TXT"), "매출단가: 값 바뀜");
		List<Map<String, Object>> pay = new ArrayList<>();
		pay.add(m("AT", t, "EMPLY_ID", "lee", "FIELD_NM", "D:1295 REAL_SALE", "STAFF_NM", "홍길동", "PAY_YM", "2026-11", "BEFORE_VAL", "1", "AFTER_VAL", "2"));
		eq(EditHistory.fromLegacy(pay, "P", true).get(0).get("DIFF_TXT"), "투입별 실매출: 값 바뀜");
		eq(EditHistory.fromLegacy(pay, "P", true).get(0).get("TARGET_NM"), "홍길동 · 2026-11 급여");
		// 같은 사람·10초 안의 새 기록은 같은 저장 → 하나만, 다른 사람 것은 남는다
		List<Map<String, Object>> fresh = new ArrayList<>();
		fresh.add(m("AT", Timestamp.valueOf("2026-11-30 14:32:09"), "EMPLY_ID", "lee", "EMPLY_NM", "이국환"));
		fresh.add(m("AT", Timestamp.valueOf("2026-11-30 15:00:00"), "EMPLY_ID", "park", "EMPLY_NM", "박지수"));
		List<Map<String, Object>> all = EditHistory.merge(fresh, d);
		eq(all.size(), 3);
		eq(all.get(0).get("EMPLY_NM"), "박지수");
		List<Map<String, Object>> day = EditHistory.day(all, "lee");
		eq(day.get(1).get("TM"), "14:32");
		eq(day.get(1).get("MINE"), 1);
		List<Map<String, Object>> mon = EditHistory.month(all);
		eq(mon.size(), 3);
		eq(mon.get(2).get("DAY"), "2026-11-29");
		// 삭제처럼 칸별 이력에 글이 없으면 같은 저장의 새 기록 글(확인: …)을 붙인다
		List<Map<String, Object>> del = EditHistory.fromLegacy(java.util.Collections.singletonList(m("AT", t, "EMPLY_ID", "lee", "EMPLY_NM", "이국환", "FIELD_NM", "DELETE", "STAFF_NM", "정효진", "PRJ_NM", null)), "D", true);
		List<Map<String, Object>> f2 = java.util.Collections.singletonList(m("AT", Timestamp.valueOf("2026-11-30 14:32:06"), "EMPLY_ID", "lee", "DIFF_TXT", "확인: 이 투입 건을 삭제할까요"));
		List<Map<String, Object>> dm = EditHistory.merge(f2, del);
		eq(dm.size(), 1);
		eq(dm.get(0).get("DIFF_TXT"), "확인: 이 투입 건을 삭제할까요");
		// 지운 투입 건 내용 + 확인 글 + 어느 화면(팝업)에서
		List<Map<String, Object>> del2 = EditHistory.fromLegacy(java.util.Collections.singletonList(m("AT", t, "EMPLY_ID", "lee", "EMPLY_NM", "이국환", "FIELD_NM", "DELETE", "STAFF_NM", "정효진", "BEFORE_VAL", "KB국민은행 메시지 서비스 유지보수 · 2026-12-16 ~ 미정")), "D", true);
		List<Map<String, Object>> f3 = java.util.Collections.singletonList(m("AT", Timestamp.valueOf("2026-11-30 14:32:06"), "EMPLY_ID", "lee", "SCREEN_NM", "직원관리 › 직원 정보", "DIFF_TXT", "확인: 이 투입 건을 삭제할까요"));
		Map<String, Object> d3 = EditHistory.day(EditHistory.merge(f3, del2), "x").get(0);
		eq(d3.get("DIFF_TXT"), "지운 투입 건: KB국민은행 메시지 서비스 유지보수 · 2026-12-16 ~ 미정\n확인: 이 투입 건을 삭제할까요");
		eq(d3.get("SCREEN_NM"), "직원관리 › 직원 정보");
		eq(EditHistory.show("2026-11-30"), "2026-11-30");
		eq(EditHistory.show(""), "(빈칸)");
		// 그 밖의 화면 이력: 동작 이름, 메일·전화 가림, 사람 없으면 「자동」
		eq(EditHistory.hide("주소 서버 설정 → est.test@gmail.com, 010-1234-5678"), "주소 서버 설정 → (메일), (전화)");
		List<Map<String, Object>> o = new ArrayList<>();
		o.add(m("AT", t, "EMPLY_ID", "BATCH", "EMPLY_NM", null, "ACT_CD", "CAL", "TARGET_NM", "한전 · 나주 운영", "DIFF_TXT", "캘린더에 같은 모집이 다시 올라옴"));
		Map<String, Object> r = EditHistory.fromOther(o, "R").get(0);
		eq(r.get("ACT_NM"), "캘린더 갱신");
		eq(r.get("EMPLY_NM"), "자동");
		eq(EditHistory.OTHER.get("/admin/lab/openJournalList.do"), "L");
		// 새 기록: 시크릿 직원 이름이 든 것은 빼고, 급여 권한이 없으면 금액을 가린다
		List<Map<String, Object>> v = new ArrayList<>();
		v.add(m("TARGET_NM", "홍길동 상여", "DIFF_TXT", "종류: 체제비\n금액: 400,000\n확인: 체제비 400,000 줄을 지울까요"));
		v.add(m("TARGET_NM", "비밀이 상여", "DIFF_TXT", null));
		List<String> hid = java.util.Arrays.asList("비밀이");
		eq(EditHistory.visible(v, "TARGET_NM", "DIFF_TXT", new ArrayList<>(), false).size(), 2);
		List<Map<String, Object>> w = EditHistory.visible(v, "TARGET_NM", "DIFF_TXT", hid, true);
		eq(w.size(), 1);
		eq(w.get(0).get("DIFF_TXT"), "종류: 체제비\n금액: 값 바뀜\n확인: 체제비 (금액) 줄을 지울까요");
		System.out.println("ok");
	}
}
