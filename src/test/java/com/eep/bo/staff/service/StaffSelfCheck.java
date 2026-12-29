package com.eep.bo.staff.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 정보 수정 요청의 비교 규칙(요청 안 한 항목 무시, 계좌 끝 4자리, 회사 투입 이력 고정, 그사이 바뀐 칸 보존). 값은 모두 가짜다.
 * 실행: java -cp "target/classes;target/test-classes;target/est_eep/WEB-INF/lib/*" com.eep.bo.staff.service.StaffSelfCheck
 */
public class StaffSelfCheck {

	private static final List<String> ALL = new ArrayList<>(StaffSelfService.ITEMS.keySet());
	private static final List<Map<String, Object>> NONE = Collections.emptyList();

	public static void main(String[] args) {
		Map<String, Object> staff = map("PHONE", "010-1111-2222", "EMAIL", "a@test.kr", "ADDR", "서울", "BANK_NM", "가나", "ACCOUNT_ENC", "110-222-333333", "RRN_ENC", "900102-1234567",
				"EMG_REL1", "부모", "EMG_TEL1", "010-3333-4444", "HS_NM", "가고", "DOC_ID", "-");
		StaffSelfService.Card card = card(staff);

		// 본인 확인
		check("BIRTH".equals(StaffSelfService.way(staff)) && StaffSelfService.matches(staff, "900102") && !StaffSelfService.matches(staff, "900103") && !StaffSelfService.matches(staff, ""), "생년월일 확인");
		Map<String, Object> noRrn = map("PHONE", "010-1111-2222");
		check("PHONE".equals(StaffSelfService.way(noRrn)) && StaffSelfService.matches(noRrn, "2222") && !StaffSelfService.matches(noRrn, "1111"), "전화 뒤 4자리 확인");
		check(StaffSelfService.way(map()) == null && !StaffSelfService.matches(map(), ""), "둘 다 없으면 확인 불가");

		// 처음 값에는 계좌·주민번호 원문이 없고, 그대로 내면 바뀐 것이 없다
		Map<String, Object> form = StaffSelfService.blank(ALL, card);
		check(!form.toString().contains("333333") && !form.toString().contains("1234567"), "화면 값에 원문 없음");
		check(StaffSelfService.diff(ALL, card, form, NONE).isEmpty(), "그대로 내면 바뀐 것 없음");
		check(!card.docs.contains("DOC_REG") && !card.docs.contains("DOC_ID") && card.docs.contains("DOC_GRAD"), "미제출 서류만(해당없음·올린 것 빼고)");

		// 한 칸 고침, 요청하지 않은 항목은 무시
		form = StaffSelfService.blank(ALL, card);
		f(form).put("ADDR", " 부산 ");
		f(form).put("PHONE", "010-9999-8888");
		List<Map<String, Object>> d = StaffSelfService.diff(Arrays.asList("ADDR"), card, form, NONE);
		check(d.size() == 1 && "부산".equals(v(d.get(0)).get("ADDR")), "요청한 항목만: " + d);
		f(form).put("PHONE", "12");
		rejected(card, form, "틀린 전화번호");

		// 계좌: 비우면 그대로, 새 번호는 가려서 보이고, 다시 낼 때 비우면 이미 낸 번호를 쓴다
		form = StaffSelfService.blank(ALL, card);
		f(form).put("ACCOUNT", "999-888-7777");
		d = StaffSelfService.diff(ALL, card, form, NONE);
		check(d.size() == 1 && "가나 · ******7777".equals(StaffSelfService.show(d.get(0), v(d.get(0)))), "새 계좌 가림: " + StaffSelfService.show(d.get(0), v(d.get(0))));
		f(form).put("ACCOUNT", "");
		check(StaffSelfService.diff(ALL, card, form, d).toString().contains("999-888-7777"), "다시 낼 때 비우면 낸 계좌 유지");
		f(form).put("ACCOUNT", "110222333333");
		check(StaffSelfService.diff(ALL, card, form, NONE).isEmpty(), "같은 계좌는 바뀐 것 아님");

		// 주민번호는 비어 있을 때만
		form = StaffSelfService.blank(ALL, card);
		f(form).put("RRN", "9001021234568");
		check(StaffSelfService.diff(ALL, card, form, NONE).isEmpty(), "이미 있는 주민번호는 못 바꿈");
		d = StaffSelfService.diff(Arrays.asList("RRN"), card(noRrn), map("F", map("RRN", "9001021234568")), NONE);
		check("900102-*******".equals(StaffSelfService.show(d.get(0), v(d.get(0)))), "빈 주민번호 채우기");

		// 여러 건: 추가·삭제·필수, 모르는 줄
		form = StaffSelfService.blank(ALL, card);
		rows(form, "EMG").remove(0);
		rows(form, "EMG").add(map("C1", "배우자", "C2", "010-5555-6666"));
		d = StaffSelfService.diff(ALL, card, form, NONE);
		check(d.size() == 2 && "ADD".equals(d.get(0).get("ACT")) && "DEL".equals(d.get(1).get("ACT")) && "B0".equals(d.get(1).get("K")), "비상연락망 추가·삭제: " + d);
		rows(form, "EMG").get(0).put("K", "I99");
		rejected(card, form, "남의 줄 번호");

		// 수행이력: 회사 투입 건은 이름·고객사·기간 고정, 지울 수 없음. 직접 입력한 건은 다 고친다
		form = StaffSelfService.blank(ALL, card);
		Map<String, Object> dep = rows(form, "CAREER").get(0);
		dep.put("PRJ_NM", "바꾼이름");
		dep.put("WORK_NM", "화면 개발");
		d = StaffSelfService.diff(ALL, card, form, NONE);
		check(d.size() == 1 && "포털".equals(v(d.get(0)).get("PRJ_NM")) && "화면 개발".equals(v(d.get(0)).get("WORK_NM")), "투입 건 이름 고정: " + d);
		check("포털\n담당업무: 화면 개발".equals(StaffSelfService.show(d.get(0), v(d.get(0)))), "바뀐 칸만 보임");
		rows(form, "CAREER").clear();
		d = StaffSelfService.diff(ALL, card, form, NONE);
		check(d.size() == 1 && "P7".equals(d.get(0).get("K")), "직접 입력한 건만 지워짐: " + d);
		rows(form, "CAREER").add(map("PRJ_NM", "새 일"));
		rejected(card, form, "시작월 없는 프로젝트");

		// 다시 열면 낸 값이 얹히고, 그대로 다시 내면 같은 결과
		form = StaffSelfService.blank(ALL, card);
		f(form).put("ADDR", "부산");
		rows(form, "EMG").get(0).put("C2", "010-7777-7777");
		rows(form, "EMG").add(map("C1", "형제", "C2", "010-1234-1234"));
		d = StaffSelfService.diff(ALL, card, form, NONE);
		Map<String, Object> again = StaffSelfService.blank(ALL, card);
		StaffSelfService.overlay(again, d);
		check(StaffSelfService.diff(ALL, card, again, d).size() == 3, "낸 값 다시 열기");

		// 담당자가 그사이 고친 다른 칸은 그대로 둔다
		Map<String, String> old = strs("C1", "부모", "C2", "1"), now = strs("C1", "모", "C2", "1"), val = strs("C1", "부모", "C2", "2");
		check(strs("C1", "모", "C2", "2").equals(StaffSelfService.merged(now, old, val)), "바꾼 칸만 적용");

		check("[PHONE, DOCS]".equals(StaffSelfService.codes("DOCS, PHONE,XX").toString()), "모르는 항목 코드 빼기");
		check(StaffSelfService.mailHtml("<b>홍", java.time.LocalDate.of(2027, 1, 5), false, "https://x").contains("&lt;b&gt;홍") && StaffSelfService.mailHtml("홍", java.time.LocalDate.of(2027, 1, 5), true, "https://x").contains("1월 5일(화)"), "메일 글");
		System.out.println("StaffSelfCheck OK");
	}

	private static StaffSelfService.Card card(Map<String, Object> staff) {
		List<Map<String, Object>> careers = Arrays.asList(map("SRC", "DEPLOY", "DEPLOY_SQ", 3, "PRJ_NM", "포털", "CLIENT_NM", "가은행", "START_YM", "2026-01", "LANG_NM", "Java,\nJSP"),
				map("SRC", "PRJ", "PRJ_SQ", 7, "PRJ_NM", "민원", "START_YM", "2024-01", "END_YM", "2024-06"));
		return StaffSelfService.card(staff, new ArrayList<>(), careers, Collections.singleton("DOC_REG"));
	}

	private static void rejected(StaffSelfService.Card card, Map<String, Object> form, String what) {
		try {
			StaffSelfService.diff(ALL, card, form, NONE);
		} catch (IllegalArgumentException e) {
			return;
		}
		check(false, what + " 은 거절해야 한다");
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> f(Map<String, Object> form) {
		return (Map<String, Object>) form.get("F");
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> rows(Map<String, Object> form, String item) {
		return (List<Map<String, Object>>) ((Map<String, Object>) form.get("L")).get(item);
	}

	@SuppressWarnings("unchecked")
	private static Map<String, String> v(Map<String, Object> c) {
		return (Map<String, String>) c.get("V");
	}

	private static Map<String, Object> map(Object... kv) {
		Map<String, Object> m = new HashMap<>();
		for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
		return m;
	}

	private static Map<String, String> strs(String... kv) {
		Map<String, String> m = new LinkedHashMap<>();
		for (int i = 0; i < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
		return m;
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}
}
