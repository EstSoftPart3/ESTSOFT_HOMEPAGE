package com.eep.bo.deploy.service;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.eep.mapper.BoDeployMapper;

/**
 * 사람이 넣는 상여 줄(12/1): 종류·금액·기간(이 달만 / 매달 ~끝 / N회). 한 사람 한 달에 여러 건.
 * 급여 상여 = 규칙 상여(상여 칩·인재추천, BonusCalc) + 그 달에 걸린 상여 줄 합(BoPayrollService.sync).
 * 마감된 달에 걸린 줄은 고치기·지우기를 막고 「이 달부터 멈춤」만 된다(조정과 같은 규칙).
 */
@Service
public class PayBonusItemService {

	/** 종류 기본값(공통코드 PAY_BONUS_KIND 가 없을 때 화면이 쓴다) */
	public static final String[] KINDS = { "체제비", "등급수당", "교통비", "연차수당", "취업축하", "근속상여", "계약연장", "인재추천", "명절상여", "성과급", "기타" };

	private JdbcTemplate jdbc;

	@Autowired
	private BoDeployMapper mapper;

	@Autowired
	public void setDataSource(@Qualifier("dataSource") DataSource dataSource) {
		jdbc = new JdbcTemplate(dataSource);
	}

	@javax.annotation.PostConstruct
	public void ensureSchema() {
		try {
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_PAY_BONUS_R (ITEM_SQ BIGINT AUTO_INCREMENT PRIMARY KEY, STAFF_SQ INT NOT NULL, START_YM CHAR(7) NOT NULL,"
					+ " END_YM CHAR(7) NULL COMMENT '비면 계속(매달)', KIND_NM VARCHAR(30) NOT NULL, AMT BIGINT NOT NULL, MEMO VARCHAR(500) NULL,"
					+ " UPDT_EMPLY_ID VARCHAR(50) NULL, UPDT_DT DATETIME NULL, KEY IX_PAY_BONUS_STAFF (STAFF_SQ), KEY IX_PAY_BONUS_YM (START_YM)) COMMENT='급여 상여 줄(사람이 넣는 상여)'");
		} catch (RuntimeException e) {
			System.out.println("PAY_BONUS_SCHEMA_ERROR " + e.getClass().getSimpleName());
		}
	}

	private static final String COLS = "ITEM_SQ, STAFF_SQ, START_YM, END_YM, KIND_NM, AMT, MEMO, UPDT_EMPLY_ID, DATE_FORMAT(UPDT_DT, '%Y-%m-%d') UPDT_DT";
	private static final String APPLY = "START_YM <= ? AND (END_YM IS NULL OR END_YM >= ?)";

	/** 그 달에 걸린 줄, 직원번호(문자) → 줄들 */
	public Map<String, List<Map<String, Object>>> byMonth(String ym) {
		BoPayrollService.checkYm(ym);
		Map<String, List<Map<String, Object>>> out = new HashMap<>();
		for (Map<String, Object> r : jdbc.queryForList("SELECT " + COLS + " FROM TB_EEP_PAY_BONUS_R WHERE " + APPLY + " ORDER BY STAFF_SQ, START_YM, ITEM_SQ", ym, ym)) {
			out.computeIfAbsent(String.valueOf(r.get("STAFF_SQ")), k -> new ArrayList<>()).add(r);
		}
		return out;
	}

	/** 끝 달이 있는 줄 전부(규칙 상여와 겹치는지 볼 때) */
	public List<Map<String, Object>> dated() {
		return jdbc.queryForList("SELECT " + COLS + " FROM TB_EEP_PAY_BONUS_R WHERE END_YM IS NOT NULL");
	}

	/** 한 사람의 줄 전부(최근 시작 먼저) */
	public List<Map<String, Object>> list(int staffSq) {
		return jdbc.queryForList("SELECT " + COLS + " FROM TB_EEP_PAY_BONUS_R WHERE STAFF_SQ = ? ORDER BY START_YM DESC, ITEM_SQ DESC", staffSq);
	}

	/** 마감된 달에 상여가 나간 급여 줄(최근 달 먼저). 급여 줄이 없는 추천인은 추천비가 기본 칸에 들어 있어 그 값을 AMT 로 둔다 */
	public List<Map<String, Object>> paidRows() {
		return jdbc.queryForList("SELECT * FROM (SELECT P.PAY_YM, P.STAFF_SQ, S.STAFF_NM, IF(S.STATUS_CD = 'LEFT', 'Y', 'N') LEFT_YN, P.EMP_TYPE_CD, P.MEMO,"
				+ " IF(P.EMP_TYPE_CD IN (?, ?), 'Y', 'N') REF_YN, P.BONUS_AMT + IF(P.EMP_TYPE_CD IN (?, ?), P.BASE_AMT, 0) AMT"
				+ " FROM TB_EEP_PAYROLL_M P JOIN TB_EEP_PAYROLL_CLOSE_M C ON C.PAY_YM = P.PAY_YM AND C.CLOSED_YN = 'Y' JOIN TB_EEP_HR_STAFF_M S ON S.STAFF_SQ = P.STAFF_SQ) T"
				+ " WHERE AMT <> 0 ORDER BY PAY_YM DESC, STAFF_NM, STAFF_SQ", BoPayrollService.REFERRAL_TYPE, PayCalc.REF_FREE, BoPayrollService.REFERRAL_TYPE, PayCalc.REF_FREE);
	}

	/** 지급한 급여 줄 하나를 종류별 줄로 나눈다: 상여 줄 → 규칙 회차(남은 금액과 합이 같을 때) → 그래도 남으면 한 줄. 줄 합은 늘 실제 지급액과 같다 */
	static List<Map<String, Object>> paidLines(Map<String, Object> row, List<Map<String, Object>> items, List<Map<String, Object>> plans) {
		String ym = str(row.get("PAY_YM"));
		List<Map<String, Object>> out = new ArrayList<>();
		long rest = BoPayrollService.n(row.get("AMT"));
		for (Map<String, Object> i : items) {
			if (str(i.get("START_YM")).compareTo(ym) > 0 || (i.get("END_YM") != null && str(i.get("END_YM")).compareTo(ym) < 0)) continue;
			out.add(paidLine(row, i.get("KIND_NM"), i.get("AMT"), i.get("MEMO")));
			rest -= BoPayrollService.n(i.get("AMT"));
		}
		if (rest != 0 && rest == BonusCalc.sumFor(plans, ym)) {
			for (Map<String, Object> p : plans) {
				if (!ym.equals(p.get("YM")) || !Boolean.TRUE.equals(p.get("OK"))) continue;
				Map<String, Object> l = paidLine(row, p.get("LABEL"), p.get("AMT"), "");
				l.put("PERSON_SQ", p.get("PERSON_SQ"));
				out.add(l);
			}
		} else if (rest != 0) {
			out.add(paidLine(row, "Y".equals(row.get("REF_YN")) ? "인재추천" : "기타", rest, row.get("MEMO")));
		}
		return out;
	}

	private static Map<String, Object> paidLine(Map<String, Object> row, Object kind, Object amt, Object memo) {
		Map<String, Object> m = new HashMap<>();
		for (String k : new String[] { "PAY_YM", "STAFF_SQ", "STAFF_NM", "LEFT_YN", "EMP_TYPE_CD" }) m.put(k, row.get(k));
		m.put("KIND_NM", kind);
		m.put("AMT", amt);
		m.put("MEMO", memo);
		return m;
	}

	/** 상여 줄 전부 */
	List<Map<String, Object>> all() {
		return jdbc.queryForList("SELECT " + COLS + " FROM TB_EEP_PAY_BONUS_R ORDER BY START_YM, ITEM_SQ");
	}

	public static long sum(List<Map<String, Object>> items) {
		long s = 0;
		if (items != null) for (Map<String, Object> r : items) s += BoPayrollService.n(r.get("AMT"));
		return s;
	}

	public Object staffOf(long itemSq) {
		List<Map<String, Object>> l = jdbc.queryForList("SELECT STAFF_SQ FROM TB_EEP_PAY_BONUS_R WHERE ITEM_SQ = ?", itemSq);
		require(!l.isEmpty(), "상여 줄을 찾지 못했습니다. 새로 고쳐 주세요.");
		return l.get(0).get("STAFF_SQ");
	}

	private Map<String, Object> one(long itemSq) {
		List<Map<String, Object>> l = jdbc.queryForList("SELECT " + COLS + " FROM TB_EEP_PAY_BONUS_R WHERE ITEM_SQ = ?", itemSq);
		require(!l.isEmpty(), "상여 줄을 찾지 못했습니다. 새로 고쳐 주세요.");
		return l.get(0);
	}

	/** from~to(비면 끝없음) 사이에 마감된 달이 있으면 true */
	boolean closedBetween(String from, String to) {
		Map<String, Object> q = new HashMap<>();
		q.put("FROM_YM", from);
		q.put("TO_YM", to == null || to.isEmpty() ? null : to);
		return mapper.countClosedBetween(q) > 0;
	}

	/**
	 * 넣기·고치기. MODE: ONCE 이 달만 / MONTHLY 매달(END_YM 비면 계속) / COUNT N회(COUNT 달). 돌려주는 값은 줄 번호.
	 * 새 줄은 시작 달이 마감이면 안 되고, 매달·N회는 기간 안에 마감 달이 있으면 안 된다. 고치기는 그 줄이 마감 달에 걸려 있으면 막는다
	 */
	public long save(Map<String, Object> p, String user) {
		String kind = str(p.get("KIND_NM")).trim(), memo = str(p.get("MEMO")).trim(), start = str(p.get("START_YM")), mode = str(p.get("MODE"));
		BoPayrollService.checkYm(start);
		require(!kind.isEmpty() && kind.length() <= 30, "상여 종류를 고르거나 30자 안으로 넣어 주세요.");
		require(memo.length() <= 500, "메모는 500자까지 넣을 수 있습니다.");
		long amt;
		try {
			amt = Long.parseLong(str(p.get("AMT")).replaceAll("[,\\s원]", ""));
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException("금액을 숫자로 넣어 주세요.");
		}
		require(amt != 0 && Math.abs(amt) <= 100000000L, "금액을 넣어 주세요(1억 원 안).");
		String end = endOf(start, mode, str(p.get("END_YM")), str(p.get("COUNT")));
		require(!closedBetween(start, end), "기간 안에 마감된 달이 있습니다. 마감을 해제하거나 기간을 줄여 주세요.");
		long sq = str(p.get("ITEM_SQ")).isEmpty() ? 0 : Long.parseLong(str(p.get("ITEM_SQ")));
		if (sq > 0) {
			Map<String, Object> old = one(sq);
			require(!closedBetween(str(old.get("START_YM")), str(old.get("END_YM"))), "마감된 달에 걸린 상여 줄은 고칠 수 없습니다. 「이 달부터 멈춤」으로 끝내고 새로 넣어 주세요.");
			jdbc.update("UPDATE TB_EEP_PAY_BONUS_R SET START_YM = ?, END_YM = ?, KIND_NM = ?, AMT = ?, MEMO = ?, UPDT_EMPLY_ID = ?, UPDT_DT = NOW() WHERE ITEM_SQ = ?", start, end, kind, amt, memo, user, sq);
			return sq;
		}
		int staffSq = Integer.parseInt(str(p.get("STAFF_SQ")));
		jdbc.update("INSERT INTO TB_EEP_PAY_BONUS_R (STAFF_SQ, START_YM, END_YM, KIND_NM, AMT, MEMO, UPDT_EMPLY_ID, UPDT_DT) VALUES (?,?,?,?,?,?,?,NOW())", staffSq, start, end, kind, amt, memo, user);
		return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
	}

	/** 끝 달: 이 달만 = 시작, 매달 = 넣은 끝(비면 null), N회 = 시작 + N - 1 */
	static String endOf(String start, String mode, String endYm, String count) {
		if ("MONTHLY".equals(mode)) {
			if (endYm == null || endYm.isEmpty()) return null;
			BoPayrollService.checkYm(endYm);
			require(endYm.compareTo(start) >= 0, "끝 달이 시작 달보다 빠릅니다.");
			return endYm;
		}
		if ("COUNT".equals(mode)) {
			int n;
			try {
				n = Integer.parseInt(count);
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException("몇 회인지 숫자로 넣어 주세요.");
			}
			require(n >= 1 && n <= 120, "회수는 1~120 사이로 넣어 주세요.");
			return YearMonth.parse(start).plusMonths(n - 1).toString();
		}
		return start;
	}

	public void delete(long itemSq) {
		Map<String, Object> old = one(itemSq);
		require(!closedBetween(str(old.get("START_YM")), str(old.get("END_YM"))), "마감된 달에 걸린 상여 줄은 지울 수 없습니다. 「이 달부터 멈춤」으로 끝내 주세요.");
		jdbc.update("DELETE FROM TB_EEP_PAY_BONUS_R WHERE ITEM_SQ = ?", itemSq);
	}

	/** ym 부터 멈춤(끝 달 = ym 전달). 앞 달은 그대로 */
	public void stop(long itemSq, String ym, String user) {
		BoPayrollService.checkYm(ym);
		Map<String, Object> old = one(itemSq);
		String start = str(old.get("START_YM")), end = str(old.get("END_YM"));
		require(ym.compareTo(start) > 0, "시작 달에서는 멈출 수 없습니다. 지우거나 고쳐 주세요.");
		require(end.isEmpty() || end.compareTo(ym) >= 0, "이미 끝난 상여 줄입니다.");
		require(!closedBetween(ym, end), "이 달이나 뒤 달이 마감되어 있어 멈출 수 없습니다.");
		jdbc.update("UPDATE TB_EEP_PAY_BONUS_R SET END_YM = ?, UPDT_EMPLY_ID = ?, UPDT_DT = NOW() WHERE ITEM_SQ = ?", YearMonth.parse(ym).minusMonths(1).toString(), user, itemSq);
	}

	/** 옮기기용: 검사 없이 한 달짜리 줄을 넣는다(마감 달 기록 포함). 같은 사람·달·종류·금액이 있으면 넣지 않는다 */
	public boolean importOnce(int staffSq, String ym, String kind, long amt, String memo, String user) {
		Integer dup = jdbc.queryForObject("SELECT COUNT(*) FROM TB_EEP_PAY_BONUS_R WHERE STAFF_SQ = ? AND START_YM = ? AND END_YM = ? AND KIND_NM = ? AND AMT = ?", Integer.class, staffSq, ym, ym, kind, amt);
		if (dup != null && dup > 0) return false;
		jdbc.update("INSERT INTO TB_EEP_PAY_BONUS_R (STAFF_SQ, START_YM, END_YM, KIND_NM, AMT, MEMO, UPDT_EMPLY_ID, UPDT_DT) VALUES (?,?,?,?,?,?,?,NOW())", staffSq, ym, ym, kind, amt, memo, user);
		return true;
	}

	private static String str(Object v) {
		return Objects.toString(v, "");
	}

	private static void require(boolean ok, String message) {
		if (!ok) throw new IllegalArgumentException(message);
	}
}
