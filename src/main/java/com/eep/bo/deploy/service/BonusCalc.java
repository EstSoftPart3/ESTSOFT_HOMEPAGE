package com.eep.bo.deploy.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 상여관리 조건 × 직원관리에서 켠 것 → 단계별 지급 예정. DB 를 쓰지 않는다.
 * 모든 상여는 기준일부터 n개월 달성하면 달성한 달의 익월 급여 상여 칸에 들어간다.
 */
public final class BonusCalc {

	public static final List<String> BASES = Arrays.asList("JOIN", "CONTRACT", "JOIN_OR_CONTRACT");
	public static final List<String> CONDS = Arrays.asList("FULL", "TENURE", "NONE", "CUM");
	/** 누적 근무를 셀 끝(기준일부터). 그 안에 못 채우면 못 채운 것으로 본다 */
	private static final int CUM_LIMIT_YEARS = 20;

	private BonusCalc() {
	}

	/** "3:FULL:500000,6:TENURE:300000" → [{MONTHS, COND, AMT}]. 형식이 틀리면 IllegalArgumentException */
	public static List<Map<String, Object>> steps(String s) {
		List<Map<String, Object>> out = new ArrayList<>();
		if (Objects.toString(s, "").trim().isEmpty()) {
			return out; // 인재추천 「직접 지정」 틀: 단계 없이 연결마다 추가 회차로만 준다
		}
		for (String one : Objects.toString(s, "").split(",")) {
			String[] p = one.trim().split(":");
			if (p.length != 3 || !p[0].matches("\\d{1,3}") || !CONDS.contains(p[1]) || !p[2].matches("\\d{1,9}") || Integer.parseInt(p[0]) > 120) {
				throw new IllegalArgumentException("지급 단계가 올바르지 않습니다: " + one);
			}
			Map<String, Object> m = new HashMap<>();
			m.put("MONTHS", Integer.parseInt(p[0]));
			m.put("COND", p[1]);
			m.put("AMT", Long.parseLong(p[2]));
			out.add(m);
		}
		return out;
	}

	/**
	 * 지급 예정 목록. deploys 는 selectDeployList(직원의 입사·퇴사일 포함).
	 * 항목: BONUS_SQ, LABEL, PERSON_SQ(조건을 따지는 사람), RECIPIENT_SQ(받는 사람), BASE_DT, ACHIEVE_DT, YM(지급월), AMT, OK, WHY(못 받는 이유)
	 */
	public static List<Map<String, Object>> plans(List<Map<String, Object>> bonuses, List<Map<String, Object>> applies, List<Map<String, Object>> deploys) {
		return plans(bonuses, applies, deploys, new ArrayList<>(), LocalDate.now());
	}

	/**
	 * stops = 회차 지급중지(BONUS_SQ, STAFF_SQ, MONTHS, REASON, EMPLY_NM, REG_DT). 중지한 회차는 OK=false, STOP=true.
	 * 누적 근무(CUM) 회차는 WORKED(오늘까지 근무 일수)·TARGET(채울 일수)도 붙인다. 못 채우면 ACHIEVE_DT·YM 이 비고 WHY 가 「퇴직」·「투입 종료」.
	 */
	public static List<Map<String, Object>> plans(List<Map<String, Object>> bonuses, List<Map<String, Object>> applies, List<Map<String, Object>> deploys,
			List<Map<String, Object>> stops, LocalDate today) {
		return plans(bonuses, applies, deploys, stops, new ArrayList<>(), today);
	}

	/**
	 * adjs = 회차 조정(BONUS_SQ, STAFF_SQ, MONTHS, AMT, YM, REASON). 그 회차의 금액·지급 달을 바꾸고(지급 달을 정하면 조건과 상관없이 그 달에 지급),
	 * 기본 단계에 없는 MONTHS 는 추가 회차로 만든다. 조정한 회차는 ADJ=true, ADJ_REASON.
	 */
	public static List<Map<String, Object>> plans(List<Map<String, Object>> bonuses, List<Map<String, Object>> applies, List<Map<String, Object>> deploys,
			List<Map<String, Object>> stops, List<Map<String, Object>> adjs, LocalDate today) {
		Map<String, Map<String, Object>> stopBy = new HashMap<>();
		for (Map<String, Object> s : stops) {
			stopBy.put(s.get("BONUS_SQ") + ":" + s.get("STAFF_SQ") + ":" + s.get("MONTHS"), s);
		}
		Map<String, Map<String, Map<String, Object>>> adjBy = new HashMap<>();
		for (Map<String, Object> j : adjs) {
			adjBy.computeIfAbsent(j.get("BONUS_SQ") + ":" + j.get("STAFF_SQ"), k -> new LinkedHashMap<>()).put(str(j.get("MONTHS")), j);
		}
		Map<String, List<Map<String, Object>>> byStaff = new HashMap<>();
		for (Map<String, Object> d : deploys) {
			byStaff.computeIfAbsent(str(d.get("STAFF_SQ")), k -> new ArrayList<>()).add(d);
		}
		Map<String, Map<String, Object>> byBonus = new LinkedHashMap<>();
		for (Map<String, Object> b : bonuses) {
			if ("Y".equals(b.get("USE_YN"))) {
				byBonus.put(str(b.get("BONUS_SQ")), b);
			}
		}
		List<Map<String, Object>> out = new ArrayList<>();
		for (Map<String, Object> a : effective(bonuses, applies, deploys, today)) {
			Map<String, Object> b = byBonus.get(str(a.get("BONUS_SQ")));
			List<Map<String, Object>> ds = byStaff.get(str(a.get("STAFF_SQ")));
			boolean referral = "REFERRER".equals(b == null ? null : b.get("TARGET_CD"));
			if (b != null && ds != null && "JOIN_OR_CONTRACT".equals(b.get("BASE_CD"))) ds = withRegular(ds);
			Object recipient = referral ? a.get("REFERRER_SQ") : a.get("STAFF_SQ");
			LocalDate base = b == null || ds == null ? null : base(str(b.get("BASE_CD")), ds);
			String baseWhy = base == null ? "" : baseWhy(str(b.get("BASE_CD")), ds);
			if (base != null && PayCalc.date(a.get("BASE_DT")) != null) { // 이 사람만 기준일(재투입·복직 뒤 다시 세기)
				LocalDate own = PayCalc.date(a.get("BASE_DT"));
				if (!own.equals(base)) baseWhy = "이 사람만 정한 기준일";
				base = own;
			}
			if (base == null || recipient == null || str(recipient).isEmpty()) {
				continue;
			}
			List<Map<String, Object>> steps = expand(b, steps(str(b.get("STEPS"))), base, ds, today);
			boolean manual = steps.isEmpty();
			Map<String, Map<String, Object>> adj = adjBy.getOrDefault(b.get("BONUS_SQ") + ":" + a.get("STAFF_SQ"), new HashMap<>());
			List<String> base0 = new ArrayList<>();
			steps.forEach(s -> base0.add(str(s.get("MONTHS"))));
			for (Map<String, Object> j : adj.values()) {
				if (!base0.contains(str(j.get("MONTHS")))) { // 추가 회차: 조건 없이 정한 달에 정한 금액
					Map<String, Object> s = new HashMap<>();
					s.put("MONTHS", Integer.parseInt(str(j.get("MONTHS"))));
					s.put("COND", "ADD");
					s.put("AMT", j.get("AMT") == null ? 0L : BoPayrollService.n(j.get("AMT")));
					steps.add(s);
				}
			}
			int added = 0;
			for (Map<String, Object> s : steps) {
				int months = (Integer) s.get("MONTHS");
				String cond = str(s.get("COND"));
				Map<String, Object> m = new HashMap<>();
				Map<String, Object> j = adj.get(String.valueOf(months));
				LocalDate achieve;
				String why;
				if ("ADD".equals(cond)) {
					achieve = null;
					why = null;
				} else if ("CUM".equals(cond)) {
					int target = (int) java.time.temporal.ChronoUnit.DAYS.between(base, base.plusMonths(months));
					achieve = cumAchieve(base, target, ds);
					why = achieve != null ? null : PayCalc.date(ds.get(0).get("LEAVE_DT")) != null ? "퇴직" : "투입 종료";
					m.put("TARGET", target);
					m.put("WORKED", worked(base, today, ds));
					m.put("WORK_SPAN", span(base, today, ds)); // 12/3 사용자: 「N일 채움」 대신 근무 기간·총 개월·일
				} else {
					achieve = base.plusMonths(months);
					why = check(cond, months, base, achieve, ds);
				}
				Map<String, Object> stop = stopBy.get(b.get("BONUS_SQ") + ":" + a.get("STAFF_SQ") + ":" + months);
				if (stop != null) {
					why = "중지: " + str(stop.get("REASON"));
					m.put("STOP", true);
					m.put("STOP_REASON", stop.get("REASON"));
					m.put("STOP_BY", stop.get("EMPLY_NM"));
					m.put("STOP_DT", stop.get("REG_DT"));
				}
				// 사람별 금액: 「사람마다 금액」을 허용했거나 계약 형태 기본 금액(DEF)
				long amt = ("Y".equals(b.get("PER_AMT_YN")) || "Y".equals(a.get("DEF"))) && a.get("AMT") != null ? BoPayrollService.n(a.get("AMT")) : (Long) s.get("AMT");
				String ym = achieve == null ? "" : payYm(achieve, months, cond, str(b.get("PAY_WHEN")));
				// 계약 형태 기본으로 켜진 사람은 기본으로 정한 달부터만(지난 회차가 지급누락으로 쏟아지지 않게)
				if (!str(a.get("FROM_YM")).isEmpty() && !ym.isEmpty() && ym.compareTo(str(a.get("FROM_YM"))) < 0 && j == null) {
					continue;
				}
				if (j != null) {
					if (j.get("AMT") != null) amt = BoPayrollService.n(j.get("AMT"));
					if (!str(j.get("YM")).isEmpty()) {
						ym = str(j.get("YM"));
						if (stop == null) why = null; // 지급 달을 정하면 조건과 상관없이 그 달에 준다
					}
					m.put("ADJ", true);
					m.put("ADJ_REASON", j.get("REASON"));
					m.put("ADJ_BY", j.get("EMPLY_NM"));
				}
				m.put("BONUS_SQ", b.get("BONUS_SQ"));
				m.put("KIND_CD", b.get("KIND_CD")); // 꼬리표 색: 반복 = 노랑, 일회성 = 초록
				// 인재추천의 계약 시 회차는 화면 용어대로 「1개월」(투입 익월 지급)
				String step = "ADD".equals(cond) ? (manual ? (++added) + "회" : "추가 " + (++added)) : months == 0 ? (referral ? "1개월" : "계약")
						: !referral && "REPEAT".equals(b.get("KIND_CD")) ? yearStep(months, b.get("CYCLE_M")) : months + "개월";
				m.put("STEP", step);
				m.put("REFERRAL", referral);
				m.put("LABEL", str(b.get("BONUS_NM")) + (steps.size() > 1 ? " " + step : "")
						+ (referral ? " (" + str(ds.get(0).get("STAFF_NM")) + ")" : ""));
				m.put("PERSON_SQ", a.get("STAFF_SQ"));
				m.put("DEF", "Y".equals(a.get("DEF")));
				m.put("RECIPIENT_SQ", recipient);
				m.put("MONTHS", months);
				m.put("COND", s.get("COND"));
				m.put("BASE_DT", base.toString());
				m.put("BASE_WHY", baseWhy);
				m.put("ACHIEVE_DT", achieve == null ? "" : achieve.toString());
				m.put("YM", ym);
				m.put("AMT", amt);
				m.put("OK", why == null);
				m.put("WHY", why);
				out.add(m);
			}
		}
		return out;
	}

	/**
	 * 지급 달 = 채운 기간의 마지막 날이 든 달 + (SAME 0 · NEXT 익월 1 · NEXT2 익익월 2).
	 * 12/8 사용자 엑셀: 7/1 입사 → 9/30 까지 3개월 → 취업축하 10월·연차수당 11월, 1/10 → 4/9 → 연차수당 6월.
	 * 만근(FULL) 회차만 마지막 날로 보고, 계약 시(0개월)·누적(CUM)·추가 회차는 예전처럼 달성일 기준
	 */
	static String payYm(LocalDate achieve, int months, String cond, String payWhen) {
		LocalDate last = months > 0 && "FULL".equals(cond) ? achieve.minusDays(1) : achieve;
		return YearMonth.from(last).plusMonths("SAME".equals(payWhen) ? 0 : "NEXT2".equals(payWhen) ? 2 : 1).toString();
	}

	/**
	 * 반복 상여(KIND_CD=REPEAT, CYCLE_M 있음): 첫 단계(개월·조건·금액)를 주기마다 되풀이한다. REPEAT_CNT 가 비면 퇴사까지 —
	 * 끝없는 회차를 다 만들지 않도록 퇴사일 또는 오늘부터 12개월 뒤까지만 만든다. 주기가 없으면 단계 목록 그대로
	 */
	static List<Map<String, Object>> expand(Map<String, Object> b, List<Map<String, Object>> steps, LocalDate base, List<Map<String, Object>> ds, LocalDate today) {
		int cycle = num(b.get("CYCLE_M"));
		if (!"REPEAT".equals(b.get("KIND_CD")) || cycle <= 0 || steps.isEmpty()) {
			return steps;
		}
		int first = (Integer) steps.get(0).get("MONTHS"), cnt = num(b.get("REPEAT_CNT"));
		LocalDate leave = PayCalc.date(ds.get(0).get("LEAVE_DT")), until = today.plusMonths(12);
		if (leave != null && leave.isBefore(until)) until = leave;
		List<Map<String, Object>> out = new ArrayList<>();
		for (int k = 0; cnt <= 0 || k < cnt; k++) {
			int mo = first + k * cycle;
			if (k > 0 && (base.plusMonths(mo).isAfter(until) || mo > 1200)) break;
			Map<String, Object> s = new HashMap<>(steps.get(0));
			s.put("MONTHS", mo);
			out.add(s);
		}
		return out;
	}

	/**
	 * 켠 사람 = 켠 줄(이 사람만 끈 줄 OFF_YN=Y 은 뺀다) + 계약 형태 기본(TYPE_DEF)으로 켜진 사람(DEF=Y, FROM_YM = 그 형태를 기본으로 정한 달, AMT = 형태별 금액).
	 * 기본은 사용 중인 본인 상여만, 지금 계약 형태(오늘 걸친 계약, 없으면 마지막 계약)로 본다. 기본으로 정하기 전에 퇴사한 사람은 뺀다
	 */
	public static List<Map<String, Object>> effective(List<Map<String, Object>> bonuses, List<Map<String, Object>> applies, List<Map<String, Object>> deploys, LocalDate today) {
		java.util.Set<String> has = new java.util.HashSet<>();
		List<Map<String, Object>> out = new ArrayList<>();
		for (Map<String, Object> a : applies) {
			has.add(a.get("BONUS_SQ") + ":" + a.get("STAFF_SQ"));
			if (!"Y".equals(a.get("OFF_YN"))) out.add(a);
		}
		Map<String, List<Map<String, Object>>> byStaff = new LinkedHashMap<>();
		for (Map<String, Object> d : deploys) {
			byStaff.computeIfAbsent(str(d.get("STAFF_SQ")), k -> new ArrayList<>()).add(d);
		}
		for (Map<String, Object> b : bonuses) {
			Map<String, String[]> def = typeDef(str(b.get("TYPE_DEF")));
			if (def.isEmpty() || !"Y".equals(b.get("USE_YN")) || "REFERRER".equals(b.get("TARGET_CD"))) continue;
			for (Map.Entry<String, List<Map<String, Object>>> e : byStaff.entrySet()) {
				if (has.contains(b.get("BONUS_SQ") + ":" + e.getKey())) continue;
				Map<String, Object> d0 = e.getValue().get(0);
				String type = currentType(e.getValue(), today);
				String[] d = def.get(type);
				LocalDate leave = PayCalc.date(d0.get("LEAVE_DT"));
				if (d == null || (leave != null && YearMonth.from(leave).toString().compareTo(d[1]) < 0)) continue;
				Map<String, Object> v = new HashMap<>();
				v.put("BONUS_SQ", b.get("BONUS_SQ"));
				v.put("STAFF_SQ", d0.get("STAFF_SQ"));
				v.put("STAFF_NM", d0.get("STAFF_NM"));
				v.put("AMT", d[0].isEmpty() ? null : Long.parseLong(d[0]));
				v.put("DEF", "Y");
				v.put("FROM_YM", d[1]);
				v.put("TYPE_CD", type);
				out.add(v);
			}
		}
		return out;
	}

	/** "REGULAR::2026-12,SPECIAL:300000:2026-12" → {형태: [금액(빈 값 = 기본), 시작달]}. 틀린 조각은 버린다 */
	public static Map<String, String[]> typeDef(String s) {
		Map<String, String[]> m = new LinkedHashMap<>();
		for (String one : Objects.toString(s, "").split(",")) {
			String[] p = one.trim().split(":", -1);
			if (p.length == 3 && p[0].matches("[A-Z_]{1,20}") && p[1].matches("\\d{0,9}") && p[2].matches("\\d{4}-\\d{2}")) m.put(p[0], new String[] { p[1], p[2] });
		}
		return m;
	}

	/** 오늘 걸친 계약의 형태, 없으면 가장 늦게 시작한 계약의 형태 */
	static String currentType(List<Map<String, Object>> ds, LocalDate today) {
		Map<String, Object> last = null;
		for (Map<String, Object> d : ds) {
			LocalDate s = PayCalc.date(d.get("START_DT")), e = PayCalc.date(d.get("END_DT"));
			if (s != null && !today.isBefore(s) && (e == null || !today.isAfter(e))) return str(d.get("EMP_TYPE_CD"));
			if (s != null && (last == null || s.isAfter(PayCalc.date(last.get("START_DT"))))) last = d;
		}
		return last == null ? "" : str(last.get("EMP_TYPE_CD"));
	}

	private static int num(Object v) {
		String s = str(v).trim();
		return s.matches("\\d{1,4}") ? Integer.parseInt(s) : 0;
	}

	/** 받는 사람별로 묶는다 */
	public static Map<String, List<Map<String, Object>>> byRecipient(List<Map<String, Object>> plans) {
		Map<String, List<Map<String, Object>>> m = new HashMap<>();
		plans.forEach(p -> m.computeIfAbsent(str(p.get("RECIPIENT_SQ")), k -> new ArrayList<>()).add(p));
		return m;
	}

	/** 그 달에 지급할 금액(조건을 채운 것만) */
	public static long sumFor(List<Map<String, Object>> plans, String ym) {
		long sum = 0;
		for (Map<String, Object> p : plans == null ? new ArrayList<Map<String, Object>>() : plans) {
			if (ym.equals(p.get("YM")) && Boolean.TRUE.equals(p.get("OK"))) {
				sum += (Long) p.get("AMT");
			}
		}
		return sum;
	}

	/** 반복 상여 회차 이름(12/24 사용자: 연차수당은 해마다 1~4회차). 3개월마다면 15개월 = 「2년차 1회(15개월)」. 12를 못 나누는 주기는 「N개월」 그대로 */
	static String yearStep(int months, Object cycleM) {
		int c = cycleM == null || str(cycleM).isEmpty() ? 0 : Integer.parseInt(str(cycleM));
		if (c <= 0 || 12 % c != 0 || months % c != 0) return months + "개월";
		int per = 12 / c, k = months / c;
		return ((k - 1) / per + 1) + "년차 " + ((k - 1) % per + 1) + "회(" + months + "개월)";
	}

	static LocalDate base(String code, List<Map<String, Object>> ds) {
		LocalDate join = PayCalc.date(ds.get(0).get("JOIN_DT")), contract = null;
		for (Map<String, Object> d : ds) {
			LocalDate s = PayCalc.date(d.get("START_DT"));
			if (s != null && (contract == null || s.isBefore(contract))) {
				contract = s;
			}
		}
		if ("JOIN".equals(code)) {
			return join;
		}
		if ("CONTRACT".equals(code)) {
			return contract;
		}
		LocalDate reg = regular(ds);
		return reg != null ? reg : contract;
	}

	/** 정규·수습이 된 날: 인사카드 계약 목록(REG_DT) → 투입 건. 투입 건만 있으면 입사일이되, 정규직 전에 다른 형태로 투입됐으면 첫 정규·수습 투입일. 정규직이 아니면 null */
	private static LocalDate regular(List<Map<String, Object>> ds) {
		LocalDate reg = PayCalc.date(ds.get(0).get("REG_DT")), join = PayCalc.date(ds.get(0).get("JOIN_DT")), first = null, other = null;
		if (reg != null) return reg;
		for (Map<String, Object> d : ds) {
			LocalDate s = PayCalc.date(d.get("START_DT"));
			if (s == null) continue;
			if (PayCalc.isSalaried(str(d.get("EMP_TYPE_CD")))) first = first == null || s.isBefore(first) ? s : first;
			else other = other == null || s.isBefore(other) ? s : other;
		}
		return first != null && (join == null || other != null && other.isBefore(first) && join.isBefore(first)) ? first : first == null ? null : join;
	}

	/** 계약 목록에만 있는 정규직 계약도 근무로 세도록 투입 건에 더한다(연차수당만 — 인재추천 누적 근무는 그대로) */
	private static List<Map<String, Object>> withRegular(List<Map<String, Object>> ds) {
		if (PayCalc.date(ds.get(0).get("REG_DT")) == null) return ds;
		Map<String, Object> r = new HashMap<>(ds.get(0));
		r.put("EMP_TYPE_CD", "REGULAR");
		r.put("START_DT", r.get("REG_DT"));
		r.put("END_DT", null);
		List<Map<String, Object>> out = new ArrayList<>(ds);
		out.add(r);
		return out;
	}

	/** 기준일을 그렇게 정한 근거(화면 「기준일 26.12.16 · 정규직 계약 시작」) */
	private static String baseWhy(String code, List<Map<String, Object>> ds) {
		if ("JOIN".equals(code)) return "입사일";
		return "JOIN_OR_CONTRACT".equals(code) && regular(ds) != null ? "정규직 계약 시작" : "첫 투입일";
	}

	private static boolean salaried(List<Map<String, Object>> ds) {
		return ds.stream().anyMatch(d -> PayCalc.isSalaried(str(d.get("EMP_TYPE_CD"))));
	}

	/**
	 * 그 날 근무했는지. 투입 기간 안이면 근무, 정규·수습은 재직 기간 전체를 근무로 본다.
	 * shortcut: 근태(결근·휴직) 기록이 없어 투입·재직 기간으로만 본다, 근태를 관리하게 되면 그 기록으로 바꾼다
	 */
	static boolean covered(List<Map<String, Object>> ds, LocalDate day) {
		Map<String, Object> staff = ds.get(0);
		LocalDate join = PayCalc.date(staff.get("JOIN_DT")), leave = PayCalc.date(staff.get("LEAVE_DT"));
		if (leave != null && day.isAfter(leave)) {
			return false;
		}
		if (salaried(ds) && join != null && !day.isBefore(join)) {
			return true;
		}
		for (Map<String, Object> d : ds) {
			LocalDate s = PayCalc.date(d.get("START_DT")), e = PayCalc.date(d.get("END_DT"));
			if (s != null && !day.isBefore(s) && (e == null || !day.isAfter(e))) {
				return true;
			}
		}
		return false;
	}

	/** 누적 근무 target 일을 채운 날(마지막 근무일 다음 날). 쉰 기간은 빼고 센다. 못 채우면 null */
	static LocalDate cumAchieve(LocalDate base, int target, List<Map<String, Object>> ds) {
		int n = 0;
		for (LocalDate d = base, end = base.plusYears(CUM_LIMIT_YEARS); d.isBefore(end); d = d.plusDays(1)) {
			if (n >= target) {
				return d;
			}
			if (covered(ds, d)) {
				n++;
			} else if (!anyLater(ds, d)) {
				return null; // 뒤에 근무 기록이 없다(퇴사·철수 뒤)
			}
		}
		return n >= target ? base.plusYears(CUM_LIMIT_YEARS) : null;
	}

	/** 기준일부터 오늘까지 근무한 일수 */
	static int worked(LocalDate base, LocalDate today, List<Map<String, Object>> ds) {
		int n = 0;
		for (LocalDate d = base; !d.isAfter(today); d = d.plusDays(1)) {
			n += covered(ds, d) ? 1 : 0;
		}
		return n;
	}

	/**
	 * 기준일부터 오늘(그 전에 끝났으면 마지막 근무일)까지 근무한 기간을 「25.7.1~25.12.31 · 6개월 0일」로. 끊긴 기간은 「, 」로 잇는다.
	 * 개월·일은 근무 일수를 기준일부터 이어 셈(회차 기준 TARGET 과 같은 셈이라 184일 = 6개월 0일)
	 */
	static String span(LocalDate base, LocalDate today, List<Map<String, Object>> ds) {
		StringBuilder b = new StringBuilder();
		LocalDate from = null, prev = null;
		int n = 0;
		for (LocalDate d = base; !d.isAfter(today); d = d.plusDays(1)) {
			if (covered(ds, d)) {
				n++;
				if (from == null) from = d;
				prev = d;
			} else if (from != null) {
				b.append(b.length() > 0 ? ", " : "").append(dt(from)).append("~").append(dt(prev));
				from = null;
			}
		}
		if (from != null) b.append(b.length() > 0 ? ", " : "").append(dt(from)).append("~").append(prev.equals(today) ? "근무 중" : dt(prev));
		if (n == 0) return "";
		java.time.Period p = java.time.Period.between(base, base.plusDays(n));
		long months = p.toTotalMonths();
		return b + " · " + (months > 0 ? months + "개월 " : "") + p.getDays() + "일";
	}

	private static String dt(LocalDate d) {
		return (d.getYear() % 100) + "." + d.getMonthValue() + "." + d.getDayOfMonth();
	}

	/** day 뒤에 근무할 날이 남아 있는지(투입 시작이 뒤에 있거나 끝이 없는 투입·재직) */
	private static boolean anyLater(List<Map<String, Object>> ds, LocalDate day) {
		LocalDate leave = PayCalc.date(ds.get(0).get("LEAVE_DT"));
		if (leave != null && !day.isBefore(leave)) {
			return false;
		}
		for (Map<String, Object> d : ds) {
			LocalDate s = PayCalc.date(d.get("START_DT")), e = PayCalc.date(d.get("END_DT"));
			if (s != null && (s.isAfter(day) || e == null || e.isAfter(day))) {
				return true;
			}
		}
		return salaried(ds) && PayCalc.date(ds.get(0).get("JOIN_DT")) != null && leave == null;
	}

	/** 조건을 채웠으면 null, 아니면 이유. 만근 = 기준일부터 달성일 전날까지 매일 근무 */
	static String check(String cond, int months, LocalDate base, LocalDate achieve, List<Map<String, Object>> ds) {
		if ("NONE".equals(cond) || months == 0 && !"TENURE".equals(cond)) {
			return null;
		}
		if ("TENURE".equals(cond)) {
			LocalDate day = months == 0 ? base : achieve.minusDays(1);
			return covered(ds, day) ? null : "근속 미달: " + day + " 근무 기록 없음";
		}
		for (LocalDate d = base; d.isBefore(achieve); d = d.plusDays(1)) {
			if (!covered(ds, d)) {
				YearMonth m = YearMonth.from(d);
				int worked = 0, total = 0;
				for (LocalDate x = d.withDayOfMonth(1); !x.isAfter(m.atEndOfMonth()); x = x.plusDays(1)) {
					if (!x.isBefore(base) && x.isBefore(achieve)) {
						total++;
						worked += covered(ds, x) ? 1 : 0;
					}
				}
				return "만근 미달: " + m + " 근무 " + worked + "/" + total + "일";
			}
		}
		return null;
	}

	private static String str(Object v) {
		return Objects.toString(v, "");
	}
}
