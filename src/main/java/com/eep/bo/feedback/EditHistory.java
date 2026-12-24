package com.eep.bo.feedback;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 「🕘 수정 이력」 팝업 묶기: 새 수정 기록(TB_EEP_EDIT_LOG_H) + 투입현황·급여관리의 예전 칸별 변경 이력.
 * 같은 저장이 양쪽에 남은 것(새 기능 이후 투입·급여 칸 고치기)은 칸별 이력 쪽만 남긴다.
 */
final class EditHistory {

	static final String DEPLOY_PAGE = "/admin/deploy/openDeployList.do";
	static final String PAY_PAGE = "/admin/pay/openPayList.do";
	/** 두 기록을 같은 저장으로 보는 간격 */
	private static final long SAME_MS = 10_000L;

	private static final Map<String, String> DEPLOY = new HashMap<>();
	private static final Map<String, String> PAY = new HashMap<>();
	static {
		String[][] d = { { "EMP_TYPE_CD", "형태" }, { "SALE_PARTNER_SQ", "매출처" }, { "BUY_PARTNER_SQ", "매입처" }, { "CLIENT_NM", "고객사" }, { "PRJ_NM", "프로젝트" },
				{ "WORK_AREA", "근무지역" }, { "GRADE_CD", "등급" }, { "START_DT", "투입일" }, { "END_DT", "철수일" }, { "PROB_END_DT", "수습해제일" }, { "SALE_PRICE", "매출단가" },
				{ "COST_PRICE", "계약단가" }, { "MEMO", "메모" }, { "OFFICE_YN", "내근직" }, { "REST_FROM_DT", "휴직 시작일" }, { "REST_TO_DT", "휴직 종료일" },
				{ "SALE_ADJ", "실매출 조정" }, { "BASE_ADJ", "기본급 조정" }, { "CLIENT_DIRECT_CD", "직접계약" }, { "CLIENT_DIRECT_AMT", "직접계약 금액" }, { "STAFF_SQ", "직원 연결" } };
		String[][] p = { { "BASE_AMT", "기본" }, { "MEAL_AMT", "식대" }, { "RESEARCH_AMT", "연구비" }, { "DRIVE_AMT", "운전보조금" }, { "CHILD_AMT", "자녀보육" },
				{ "BONUS_AMT", "상여" }, { "FUEL_AMT", "유류비" }, { "NP_AMT", "국민연금" }, { "HI_AMT", "건강보험" }, { "LTC_AMT", "장기요양" }, { "EI_AMT", "고용보험" },
				{ "ACC_AMT", "산재보험" }, { "IT_AMT", "소득세" }, { "LIT_AMT", "지방소득세" }, { "NP_SETTLE", "국민연금 정산" }, { "HI_SETTLE", "건강보험 정산" },
				{ "EI_SETTLE", "고용보험 정산" }, { "LTC_SETTLE", "장기요양 정산" }, { "IT_SETTLE", "소득세 정산" }, { "LIT_SETTLE", "지방소득세 정산" },
				{ "MUTUAL_AMT", "상조회비" }, { "ETC_DED", "기타공제" }, { "CLOSE", "마감" }, { "REOPEN", "마감 해제" }, { "MEMO", "메모" }, { "BONUS", "상여 적용" }, { "BONUS_ITEM", "상여 줄" }, { "SEVERANCE", "퇴직금" },
				{ "BONUS_EXCLUDE", "상여 제외" }, { "ROW", "급여 줄" }, { "EMP_TYPE_CD", "형태" }, { "STAFF_SQ", "직원 연결" } };
		for (String[] x : d) {
			DEPLOY.put(x[0], x[1]);
		}
		for (String[] x : p) {
			PAY.put(x[0], x[1]);
		}
	}

	/** 그 밖의 화면 → selectOtherEdits 의 SRC */
	static final Map<String, String> OTHER = new HashMap<>();
	private static final Map<String, String> OTHER_ACT = new HashMap<>();
	static {
		OTHER.put("/admin/recruit/openRecruitList.do", "R");
		OTHER.put("/admin/staff/openStaffList.do", "S");
		OTHER.put("/admin/equipment/openEquipmentList.do", "E");
		OTHER.put("/admin/lab/openJournalList.do", "L");
		OTHER.put("/admin/system/mail/openMailConf.do", "M");
		String[][] a = { { "NEW", "등록" }, { "CAL", "캘린더 갱신" }, { "APPLY", "지원" }, { "CANCEL", "지원 취소" }, { "DELETE", "삭제" }, { "EDIT", "저장" },
				{ "INTV", "인터뷰 확정" }, { "LINK", "링크 만듦" }, { "NOTE", "기록 제출" }, { "STATUS", "상태 변경" }, { "STEP", "단계 변경" }, { "WORD", "워드 저장" },
				{ "VERSION", "버전 저장" }, { "IMPORT", "워드 반영" }, { "RESTORE", "되돌림" }, { "RENT", "대여 등록" }, { "ISSUE", "이슈 등록" },
				{ "CREATE", "작성 시작" }, { "SAVE", "저장" }, { "SUBMIT", "제출" }, { "APPROVE", "승인" }, { "REJECT", "반려" }, { "CLOSE", "마감" },
				{ "UPLOAD", "파일 올리기" }, { "MAIL", "메일 발송" }, { "REQ_MAIL", "요청 메일" }, { "CONF", "설정 변경" } };
		for (String[] x : a) {
			OTHER_ACT.put(x[0], x[1]);
		}
	}

	private EditHistory() {
	}

	/** 이력 글 속 메일 주소·전화번호는 가린다 */
	static String hide(Object v) {
		String s = v == null ? "" : String.valueOf(v).replaceAll("\\s+", " ").trim();
		s = s.replaceAll("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+", "(메일)").replaceAll("01[0-9]-?\\d{3,4}-?\\d{4}", "(전화)");
		return s.length() > 120 ? s.substring(0, 120) + "…" : s;
	}

	static List<Map<String, Object>> fromOther(List<Map<String, Object>> rows, String src) {
		List<Map<String, Object>> out = new ArrayList<>();
		for (Map<String, Object> r : rows) {
			Map<String, Object> o = new HashMap<>();
			String a = String.valueOf(r.get("ACT_CD"));
			o.put("AT", r.get("AT"));
			o.put("EMPLY_ID", r.get("EMPLY_ID"));
			o.put("EMPLY_NM", r.get("EMPLY_NM") == null ? "자동" : r.get("EMPLY_NM"));
			o.put("ACT_NM", OTHER_ACT.containsKey(a) ? OTHER_ACT.get(a) : a);
			o.put("TARGET_NM", hide(r.get("TARGET_NM")));
			o.put("DIFF_TXT", hide(r.get("DIFF_TXT")));
			o.put("LEGACY", true);
			out.add(o);
		}
		return out;
	}

	static String label(String src, String f) {
		if ("P".equals(src) && f.startsWith("D:")) {
			return f.contains("REAL_SALE") ? "투입별 실매출" : f.contains("BASE_AMT") ? "투입별 기본" : "투입별 금액";
		}
		String l = ("D".equals(src) ? DEPLOY : PAY).get(f);
		return l == null ? f : l;
	}

	static String act(String f) {
		switch (f) {
		case "NEW": return "등록";
		case "DELETE": return "삭제";
		case "CLOSE": return "마감";
		case "REOPEN": return "마감 해제";
		case "SALE_ADJ": return "실매출 조정";
		case "BASE_ADJ": return "기본급 조정";
		default: return "저장";
		}
	}

	/** 급여관리는 메모 말고는 값을 가린다(급여). 투입현황 금액 칸은 급여 권한이 없으면 가린다 */
	static boolean masked(String src, String f, boolean canPay) {
		if ("P".equals(src)) {
			return !"MEMO".equals(f);
		}
		return !canPay && (f.equals("SALE_PRICE") || f.equals("COST_PRICE") || f.equals("CLIENT_DIRECT_AMT") || f.equals("SALE_ADJ") || f.equals("BASE_ADJ"));
	}

	static String show(Object v) {
		String s = v == null ? "" : String.valueOf(v).replaceAll("\\s+", " ").trim();
		if (s.isEmpty()) {
			return "(빈칸)";
		}
		if (s.matches("-?\\d{4,15}")) {
			s = String.format("%,d", Long.parseLong(s));
		}
		return s.length() > 30 ? s.substring(0, 30) + "…" : s;
	}

	static List<Map<String, Object>> fromLegacy(List<Map<String, Object>> rows, String src, boolean canPay) {
		List<Map<String, Object>> out = new ArrayList<>();
		for (Map<String, Object> r : rows) {
			String f = String.valueOf(r.get("FIELD_NM")), who = r.get("STAFF_NM") == null ? "" : String.valueOf(r.get("STAFF_NM"));
			String more = "D".equals(src) ? (r.get("PRJ_NM") == null ? "" : String.valueOf(r.get("PRJ_NM"))) : (r.get("PAY_YM") == null ? "" : r.get("PAY_YM") + " 급여");
			Map<String, Object> o = new HashMap<>();
			o.put("AT", r.get("AT"));
			o.put("EMPLY_ID", r.get("EMPLY_ID"));
			o.put("EMPLY_NM", r.get("EMPLY_NM") == null ? r.get("EMPLY_ID") : r.get("EMPLY_NM"));
			o.put("ACT_NM", act(f));
			o.put("TARGET_NM", who.isEmpty() ? more : more.isEmpty() ? who : who + " · " + more);
			boolean whole = f.equals("NEW") || f.equals("DELETE") || f.equals("CLOSE") || f.equals("REOPEN");
			// 12/24 사용자: 무엇을 지웠는지·등록했는지 — 투입 건은 「고객사 프로젝트 · 투입일 ~ 철수일」(금액 없음). 지운 건은 지금 표에 없어 이 글이 유일한 단서
			String what = !"D".equals(src) ? "" : f.equals("DELETE") ? hide(r.get("BEFORE_VAL")) : f.equals("NEW") ? hide(r.get("AFTER_VAL")) : "";
			o.put("DIFF_TXT", whole ? (what.isEmpty() ? "" : (f.equals("DELETE") ? "지운 투입 건: " : "등록한 투입 건: ") + what) :label(src, f) + ": " + (masked(src, f, canPay) ? "값 바뀜" : show(r.get("BEFORE_VAL")) + " → " + show(r.get("AFTER_VAL"))));
			o.put("LEGACY", true);
			out.add(o);
		}
		return out;
	}

	/**
	 * 화면이 보낸 새 기록을 보는 사람에 맞게: 시크릿 직원 이름이 든 것은 빼고(직원 번호가 없어 이름으로 본다. 같은 이름도 같이 빠진다),
	 * 급여 권한이 없으면 투입현황의 금액을 가린다. target·diff = 칸 이름(DB 줄과 알림용 메모리 줄이 다르다)
	 */
	static List<Map<String, Object>> visible(List<Map<String, Object>> rows, String target, String diff, List<String> hidden, boolean hideAmt) {
		List<Map<String, Object>> out = new ArrayList<>();
		for (Map<String, Object> r : rows) {
			String all = r.get(target) + "\n" + r.get(diff);
			if (hidden.stream().anyMatch(all::contains)) {
				continue;
			}
			Map<String, Object> o = new HashMap<>(r);
			if (hideAmt && r.get(diff) != null) {
				o.put(diff, String.valueOf(r.get(diff)).replaceAll("(?m)^([^:\\n]*(?:금액|단가|급여|상여|수수료|조정)[^:\\n]*): (?!값 바뀜).*$", "$1: 값 바뀜")
						.replaceAll("-?\\d{1,3}(?:,\\d{3})+", "(금액)"));
			}
			out.add(o);
		}
		return out;
	}

	private static long ms(Object at) {
		return at instanceof Date ? ((Date) at).getTime() : at instanceof java.time.LocalDateTime
				? java.sql.Timestamp.valueOf((java.time.LocalDateTime) at).getTime() : 0L;
	}

	/** 새 기록 중 같은 사람의 칸별 이력이 10초 안에 있는 것은 같은 저장이라 뺀다. 최신 순 */
	static List<Map<String, Object>> merge(List<Map<String, Object>> fresh, List<Map<String, Object>> legacy) {
		List<Map<String, Object>> out = new ArrayList<>(legacy);
		for (Map<String, Object> e : fresh) {
			long t = ms(e.get("AT"));
			Map<String, Object> same = null;
			for (Map<String, Object> l : legacy) {
				if (String.valueOf(l.get("EMPLY_ID")).equals(String.valueOf(e.get("EMPLY_ID"))) && Math.abs(ms(l.get("AT")) - t) <= SAME_MS) {
					same = l;
					break;
				}
			}
			if (same == null) {
				out.add(e);
				continue;
			}
			// 12/24: 같은 저장이면 새 기록의 화면 이름과 「확인: …」 글을 칸별 이력 줄에 붙인다(같은 삭제인데 줄 모양이 달랐다)
			same.putIfAbsent("SCREEN_NM", e.get("SCREEN_NM"));
			String have = same.get("DIFF_TXT") == null ? "" : String.valueOf(same.get("DIFF_TXT"));
			StringBuilder add = new StringBuilder(have);
			for (String l : String.valueOf(e.get("DIFF_TXT") == null ? "" : e.get("DIFF_TXT")).split("\n")) {
				if ((have.isEmpty() || l.startsWith("확인: ")) && !l.isEmpty() && !have.contains(l)) {
					add.append(add.length() > 0 ? "\n" : "").append(l);
				}
			}
			same.put("DIFF_TXT", add.toString());
		}
		out.sort((a, b) -> Long.compare(ms(b.get("AT")), ms(a.get("AT"))));
		return out;
	}

	static List<Map<String, Object>> day(List<Map<String, Object>> rows, String me) {
		java.text.SimpleDateFormat hm = new java.text.SimpleDateFormat("HH:mm");
		List<Map<String, Object>> out = new ArrayList<>();
		for (Map<String, Object> r : rows.subList(0, Math.min(rows.size(), 1000))) {
			Map<String, Object> o = new HashMap<>();
			o.put("TM", hm.format(new Date(ms(r.get("AT")))));
			o.put("EMPLY_NM", r.get("EMPLY_NM"));
			o.put("ACT_NM", r.get("ACT_NM"));
			o.put("TARGET_NM", r.get("TARGET_NM"));
			o.put("DIFF_TXT", r.get("DIFF_TXT"));
			o.put("SCREEN_NM", r.get("SCREEN_NM"));
			o.put("MINE", me.equals(String.valueOf(r.get("EMPLY_ID"))) ? 1 : 0);
			out.add(o);
		}
		return out;
	}

	/** 월별: 날짜·사람별 건수(최신 날짜, 많은 사람 먼저) */
	static List<Map<String, Object>> month(List<Map<String, Object>> rows) {
		java.text.SimpleDateFormat d = new java.text.SimpleDateFormat("yyyy-MM-dd");
		Map<String, Map<String, Object>> by = new LinkedHashMap<>();
		for (Map<String, Object> r : rows) {
			String k = d.format(new Date(ms(r.get("AT")))) + "\t" + r.get("EMPLY_NM");
			Map<String, Object> m = by.computeIfAbsent(k, x -> {
				Map<String, Object> n = new HashMap<>();
				n.put("DAY", x.split("\t")[0]);
				n.put("EMPLY_NM", r.get("EMPLY_NM"));
				n.put("CNT", 0);
				return n;
			});
			m.put("CNT", (Integer) m.get("CNT") + 1);
		}
		List<Map<String, Object>> out = new ArrayList<>(by.values());
		out.sort((a, b) -> {
			int c = String.valueOf(b.get("DAY")).compareTo(String.valueOf(a.get("DAY")));
			return c != 0 ? c : (Integer) b.get("CNT") - (Integer) a.get("CNT");
		});
		return out;
	}
}
