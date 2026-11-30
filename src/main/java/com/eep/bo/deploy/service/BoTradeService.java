package com.eep.bo.deploy.service;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.PostConstruct;
import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.eep.mapper.BoTradeMapper;

/**
 * 매출관리·매입관리. 한 달의 건 = 투입 건(자동) + 일반 건(직접 등록).
 * 세금계산서는 건을 거래처별로 몇 줄씩 묶은 것이고(INV_NO), 실제 발행은 홈택스에서 하고 여기서는 묶음·순서·발급 표시만 둔다
 */
@Service
public class BoTradeService {

	@Autowired
	private BoTradeMapper mapper;
	@Autowired
	private DataSource dataSource;

	private TransactionTemplate tx;

	@PostConstruct
	public void init() {
		tx = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
		try {
			mapper.ensureSchema();
		} catch (RuntimeException e) {
			System.out.println("TRADE_SCHEMA_ERROR " + e.getClass().getSimpleName());
		}
	}

	public static String kind(String path) {
		if ("sale".equals(path)) return "SALE";
		if ("buy".equals(path)) return "BUY";
		throw new IllegalArgumentException("주소가 올바르지 않습니다.");
	}

	public Map<String, Object> options(String kind) {
		Map<String, Object> out = new HashMap<>();
		out.put("partners", mapper.selectPartners());
		out.put("types", mapper.selectTypes(q(kind, null)));
		return out;
	}

	/** 그 달의 모든 건. 투입 건에는 STAFF_SQ 가 있어 컨트롤러가 시크릿 직원을 걸러 낸다 */
	public List<Map<String, Object>> lines(String kind, String ym) {
		YearMonth m = month(ym);
		Map<String, Object> q = q(kind, ym);
		q.put("FROM_DT", m.atDay(1).toString());
		q.put("TO_DT", m.atEndOfMonth().toString());
		// shortcut: 반복 건은 그 달을 처음 열 때 만든다(동시에 두 사람이 처음 열면 두 번 생길 수 있다), 겹치면 배치로 옮긴다
		if (!closed(ym)) mapper.insertRepeats(q);
		Map<String, Map<String, Object>> saved = new HashMap<>();
		for (Map<String, Object> l : mapper.selectLines(q)) saved.put(l.get("SRC_CD") + ":" + l.get("SRC_SQ"), l);
		// 전달 묶음(PREV_INV·PREV_SORT): 이 달에 묶은 적 없는 거래처를 화면이 전달과 같게 자동으로 묶는다
		q.put("PREV_YM", m.minusMonths(1).toString());
		Map<String, Map<String, Object>> prev = new HashMap<>();
		for (Map<String, Object> l : mapper.selectPrevLayout(q)) prev.put(s(l.get("ID")), l);
		// 전달 금액·단가(화면 '변동' 꼬리표만, 엑셀엔 안 씀). 매출만
		Map<String, Map<String, Object>> prevAmt = new HashMap<>(), prevTrade = new HashMap<>(), prevStaff = new HashMap<>();
		if ("SALE".equals(kind)) {
			for (Map<String, Object> r : mapper.selectPrevDeployAmt(q)) {
				prevAmt.put(s(r.get("DEPLOY_SQ")), r);
				Map<String, Object> o = prevStaff.get(s(r.get("STAFF_SQ")));
				if (o == null || n(r.get("AMT")) > n(o.get("AMT"))) prevStaff.put(s(r.get("STAFF_SQ")), r); // 그 사람의 전달 대표 건(금액 큰 것)
			}
			for (Map<String, Object> r : mapper.selectPrevTradeAmt(q)) prevTrade.put(s(r.get("ROOT_SQ")), r);
		}
		List<Map<String, Object>> out = new ArrayList<>();
		int total = m.lengthOfMonth();
		for (Map<String, Object> d : mapper.selectDeployLines(q)) {
			LocalDate start = PayCalc.date(d.get("START_DT")), end = PayCalc.date(d.get("END_DT"));
			if (start == null) continue;
			int days = PayCalc.workDays(start, end, ym);
			boolean sale = "SALE".equals(kind), closed = "Y".equals(d.get("CLOSED_YN"));
			long monthly = sale ? Math.max(0, n(d.get("SALE_PRICE")) - n(d.get("DIRECT_AMT"))) : n(d.get("COST_PRICE"));
			Object fixed = sale ? d.get("REAL_SALE") : d.get("BASE_AMT");
			// 마감한 달은 급여관리에 남은 금액(급여에 행이 없는 건은 0: 정규·수습처럼 겹친 건을 급여는 한 번만 센다), 아니면 투입 단가 일할
			// 마감 전 달도 그 달 실매출 조정(투입현황에서 넣은 +/-)은 더한다
			long adj = sale ? n(d.get("SALE_ADJ")) : 0;
			long calc = closed ? n(fixed) : PayCalc.prorate(monthly, days, total) + adj;
			Map<String, Object> l = line("D", d.get("DEPLOY_SQ"), "투입", d, saved);
			if (calc == 0 && l.get("AMT_FIXED") == null) continue;
			l.put("STAFF_SQ", d.get("STAFF_SQ"));
			l.put("STAFF_NM", d.get("STAFF_NM"));
			l.put("NEW", !start.isBefore(m.atDay(1))); // 이 달에 투입 시작(화면 '신규' 꼬리표만, 엑셀엔 안 씀)
			l.put("ITEM_NM", s(d.get("PRJ_NM")) + "-" + s(d.get("STAFF_NM")));
			l.put("PRJ_NM", d.get("PRJ_NM"));
			l.put("MONTHLY", monthly);
			LocalDate from = start.isBefore(m.atDay(1)) ? m.atDay(1) : start, to = end == null || end.isAfter(m.atEndOfMonth()) ? m.atEndOfMonth() : end;
			l.put("START_DT", from.toString());
			l.put("END_DT", to.toString());
			l.put("CALC_AMT", calc);
			l.put("AMT", l.get("AMT_FIXED") == null ? calc : n(l.get("AMT_FIXED")));
			l.put("HOW", closed ? (fixed != null ? "마감한 달의 급여관리 금액" : "마감한 달 급여관리에 없는 건(0)") : "월 " + monthly + " ÷ " + total + "일 × " + days + "일" + (adj != 0 ? " + 실매출 조정 " + adj : ""));
			prev(l, prev.get("D:" + d.get("DEPLOY_SQ")));
			// 변동: 같은 투입 건의 전달, 없으면 같은 사람의 전달 건(프로젝트를 옮긴 경우 → 신규 아님)
			Map<String, Object> pa = prevAmt.get(s(d.get("DEPLOY_SQ")));
			boolean sameDeploy = pa != null;
			if (pa == null) pa = prevStaff.get(s(d.get("STAFF_SQ")));
			if (pa != null) {
				l.put("NEW", false);
				List<String> chg = new ArrayList<>();
				if (!sameDeploy && !s(pa.get("PRJ_NM")).equals(s(d.get("PRJ_NM")))) chg.add("ITEM");
				if (n(pa.get("SALE_PRICE")) != monthly) chg.add("UNIT");
				boolean prevFull = n(pa.get("WORK_DAYS")) >= n(pa.get("TOTAL_DAYS")), curFull = days >= total;
				if (prevFull != curFull || (!curFull && n(pa.get("WORK_DAYS")) != days)) chg.add("DATE");
				if (n(pa.get("AMT")) != n(l.get("AMT"))) chg.add("AMT");
				change(l, chg, s(pa.get("PRJ_NM")) + "-" + s(d.get("STAFF_NM")), n(pa.get("SALE_PRICE")), n(pa.get("WORK_DAYS")) + "/" + n(pa.get("TOTAL_DAYS")) + "일", n(pa.get("AMT")));
			}
			out.add(l);
		}
		// 매입: 퇴사한 추천인의 인재추천비(급여관리의 외부기타 줄과 같은 값). 개인에게 주는 돈이라 부가세 없음
		// shortcut: 급여관리가 그 달을 계산(열람)한 뒤에 생긴다, 매입을 먼저 보는 일이 잦으면 여기서도 급여 계산을 돌린다
		if (!"SALE".equals(kind)) {
			for (Map<String, Object> r : mapper.selectReferralBuyLines(q)) {
				Map<String, Object> l = line("B", r.get("STAFF_SQ"), "인재추천", r, saved);
				l.put("STAFF_SQ", r.get("STAFF_SQ"));
				l.put("STAFF_NM", r.get("STAFF_NM"));
				l.put("PARTNER_NM", "개인 · " + s(r.get("STAFF_NM")));
				l.put("ITEM_NM", "인재추천-" + s(r.get("STAFF_NM")));
				l.put("AMT", n(r.get("BASE_AMT")));
				l.put("NO_VAT", true);
				l.put("HOW", "급여관리 「퇴사한 추천인」 외부기타 줄 금액");
				out.add(l);
			}
		}
		for (Map<String, Object> t : mapper.selectTrades(q)) {
			Map<String, Object> l = line("M", t.get("TRADE_SQ"), s(t.get("TYPE_NM")), t, saved);
			l.put("ITEM_NM", t.get("ITEM_NM"));
			l.put("START_DT", t.get("START_DT"));
			l.put("END_DT", t.get("END_DT"));
			l.put("AMT", n(t.get("AMT")));
			l.put("MEMO", t.get("MEMO"));
			l.put("REPEAT_UNTIL", t.get("REPEAT_UNTIL"));
			l.put("ROOT_SQ", t.get("ROOT_SQ"));
			l.put("NEW", s(t.get("ROOT_SQ")).equals(s(t.get("TRADE_SQ")))); // 이 달에 처음 등록(반복으로 복사된 건 아님)
			prev(l, prev.get("R:" + t.get("ROOT_SQ")));
			Map<String, Object> pt = prevTrade.get(s(t.get("ROOT_SQ")));
			if (pt != null && !Boolean.TRUE.equals(l.get("NEW"))) {
				List<String> chg = new ArrayList<>();
				if (!s(pt.get("ITEM_NM")).equals(s(l.get("ITEM_NM")))) chg.add("ITEM");
				if (n(pt.get("AMT")) != n(l.get("AMT"))) chg.add("AMT");
				change(l, chg, s(pt.get("ITEM_NM")), null, null, n(pt.get("AMT")));
			}
			out.add(l);
		}
		return out;
	}

	/** 전달에서 빠진 건: 전달 계산서에 묶였는데 이번 달 건(lines)에 없는 것. 투입 건은 STAFF_SQ 가 있어 컨트롤러가 시크릿 직원을 거른다 */
	public List<Map<String, Object>> dropped(String kind, String ym, List<Map<String, Object>> lines) {
		Map<String, Object> q = q(kind, ym);
		q.put("PREV_YM", month(ym).minusMonths(1).toString());
		Set<String> now = new java.util.HashSet<>();
		for (Map<String, Object> l : lines) now.add("D".equals(l.get("SRC_CD")) ? "D:" + l.get("SRC_SQ") : "R:" + l.get("ROOT_SQ"));
		List<Map<String, Object>> out = new ArrayList<>();
		for (Map<String, Object> r : mapper.selectPrevLines(q)) if (!now.contains(s(r.get("ID")))) out.add(r);
		return out;
	}

	/** 변동 꼬리표(화면만): ITEM 품목명·UNIT 단가·DATE 근무 기간·AMT 금액이 전달과 다름. 전달 값은 꼬리표 설명용 */
	private static void change(Map<String, Object> l, List<String> chg, String prevItem, Long prevUnit, String prevDays, long prevAmt) {
		if (chg.isEmpty()) return;
		l.put("CHG", chg);
		l.put("PREV_ITEM", prevItem);
		l.put("PREV_UNIT", prevUnit);
		l.put("PREV_DAYS", prevDays);
		l.put("PREV_AMT", prevAmt);
	}

	private static void prev(Map<String, Object> l, Map<String, Object> p) {
		if (p == null) return;
		l.put("PREV_INV", p.get("INV_NO"));
		l.put("PREV_SORT", p.get("SORT_NO"));
	}

	private static Map<String, Object> line(String src, Object sq, String type, Map<String, Object> row, Map<String, Map<String, Object>> saved) {
		Map<String, Object> l = new HashMap<>(), sv = saved.get(src + ":" + sq);
		l.put("KEY", src + ":" + sq);
		l.put("SRC_CD", src);
		l.put("SRC_SQ", sq);
		l.put("TYPE_NM", type);
		l.put("PARTNER_SQ", row.get("PARTNER_SQ"));
		l.put("PARTNER_NM", row.get("PARTNER_NM"));
		if (sv != null) {
			// 계산서 번호 0 = 초기화해 대기 건으로 둔 것: 묶음 없음으로 보이고 화면이 대기 건에 둔다
			boolean wait = sv.get("INV_NO") != null && n(sv.get("INV_NO")) == 0;
			l.put("INV_NO", wait ? null : sv.get("INV_NO"));
			l.put("WAIT", wait);
			l.put("SORT_NO", sv.get("SORT_NO"));
			l.put("ISSUE_DT", sv.get("ISSUE_DT"));
			l.put("AMT_FIXED", sv.get("AMT"));
		}
		return l;
	}

	public void saveTrade(String kind, Map<String, Object> p, String loginId) {
		String ym = s(p.get("YM"));
		month(ym);
		open(ym);
		// 매달 반복: 비우면 반복 없음, 종료월(yyyy-MM) 또는 9999-12(끌 때까지)
		String until = s(p.get("REPEAT_UNTIL")).trim();
		if (!until.isEmpty() && (!until.matches("\\d{4}-(0[1-9]|1[0-2])") || until.compareTo(ym) < 0)) throw new IllegalArgumentException("반복 종료월은 이 달이나 그 뒤로 골라 주세요.");
		p.put("REPEAT_UNTIL", until);
		// 거래처는 등록된 곳을 고르거나, 등록하지 않은 곳은 이름만 적는다
		String partnerNm = s(p.get("PARTNER_SQ")).isEmpty() ? s(p.get("PARTNER_NM")).trim() : "";
		if (s(p.get("PARTNER_SQ")).isEmpty() && (partnerNm.isEmpty() || partnerNm.length() > 200)) throw new IllegalArgumentException("거래처를 고르거나 이름을 200자 안으로 입력해 주세요.");
		p.put("PARTNER_NM", partnerNm);
		String item = s(p.get("ITEM_NM")).trim(), type = s(p.get("TYPE_NM")).trim();
		if (item.isEmpty() || item.length() > 300) throw new IllegalArgumentException("품목을 300자 안으로 입력해 주세요.");
		if (type.isEmpty() || type.length() > 50 || "투입".equals(type)) throw new IllegalArgumentException("구분을 입력해 주세요. ('투입'은 투입 건에만 씁니다)");
		for (String f : new String[] { "START_DT", "END_DT" }) {
			if (!s(p.get(f)).isEmpty() && PayCalc.date(p.get(f)) == null) throw new IllegalArgumentException("날짜를 확인해 주세요.");
		}
		String amt = s(p.get("AMT")).replace(",", "").trim();
		if (!amt.matches("-?\\d{1,13}")) throw new IllegalArgumentException("공급가액을 숫자로 입력해 주세요.");
		p.put("KIND_CD", kind);
		p.put("ITEM_NM", item);
		p.put("TYPE_NM", type);
		p.put("AMT", Long.parseLong(amt));
		p.put("UPDT_EMPLY_ID", loginId);
		if (s(p.get("TRADE_SQ")).isEmpty()) {
			mapper.insertTrade(p);
			return;
		}
		String saved = tradeYm(kind, p.get("TRADE_SQ"));
		open(saved);
		notIssued(kind, saved, "M", p.get("TRADE_SQ"));
		mapper.updateTrade(p);
	}

	public void deleteTrade(String kind, Object tradeSq) {
		String ym = tradeYm(kind, tradeSq);
		open(ym);
		notIssued(kind, ym, "M", tradeSq);
		Map<String, Object> q = key(kind, ym, "M:" + tradeSq);
		q.put("TRADE_SQ", tradeSq);
		q.put("PREV_YM", YearMonth.parse(ym).minusMonths(1).toString());
		tx.execute(st -> {
			mapper.stopRepeat(q); // 지운 달에 다시 생기지 않게 반복을 전달까지로 줄인다
			mapper.deleteTrade(q);
			mapper.deleteLine(q);
			return null;
		});
	}

	private String tradeYm(String kind, Object tradeSq) {
		Map<String, Object> q = q(kind, null);
		q.put("TRADE_SQ", tradeSq);
		String ym = mapper.selectTradeYm(q);
		if (ym == null) throw new IllegalArgumentException("건을 찾지 못했습니다.");
		return ym;
	}

	/** 투입 건 금액을 이 달만 고친다. 비우면 계산 금액으로 돌아간다 */
	public void setAmount(String kind, String ym, String key, String amt, Set<String> valid) {
		month(ym);
		open(ym);
		if (!key.startsWith("D:") || !valid.contains(key)) throw new IllegalArgumentException("건을 찾지 못했습니다.");
		String v = amt == null ? "" : amt.replace(",", "").trim();
		if (!v.isEmpty() && !v.matches("-?\\d{1,13}")) throw new IllegalArgumentException("금액을 숫자로 입력해 주세요.");
		Map<String, Object> q = key(kind, ym, key);
		notIssued(kind, ym, "D", q.get("SRC_SQ"));
		q.put("AMT", v.isEmpty() ? null : Long.parseLong(v));
		mapper.upsertAmt(q);
	}

	/** items: "D:12:1:0" = 건:계산서 번호:순서. 화면에 보이는 건(valid)만 받는다 */
	public void saveLayout(String kind, String ym, String[] items, Set<String> valid) {
		month(ym);
		List<Map<String, Object>> rows = new ArrayList<>();
		for (String it : items == null ? new String[0] : items) {
			String[] p = it.split(":");
			if (p.length != 4 || !valid.contains(p[0] + ":" + p[1]) || !p[2].matches("\\d{1,4}") || !p[3].matches("\\d{1,4}")) throw new IllegalArgumentException("묶음을 다시 불러와 주세요.");
			Map<String, Object> q = key(kind, ym, p[0] + ":" + p[1]);
			if (Integer.parseInt(p[2]) == 0) notIssued(kind, ym, p[0], p[1]); // 초기화(대기 건)는 미발급만
			q.put("INV_NO", Integer.parseInt(p[2]));
			q.put("SORT_NO", Integer.parseInt(p[3]));
			rows.add(q);
		}
		tx.execute(st -> {
			rows.forEach(mapper::upsertLayout);
			return null;
		});
	}

	/** 발급 완료 표시·취소. 묶음이 저장된 건만 된다 */
	public void issue(String kind, String ym, String[] keys, boolean on, Set<String> valid) {
		month(ym);
		String today = LocalDate.now(ZoneId.of("Asia/Seoul")).toString();
		tx.execute(st -> {
			for (String k : keys) {
				if (!valid.contains(k)) throw new IllegalArgumentException("건을 찾지 못했습니다.");
				Map<String, Object> q = key(kind, ym, k);
				q.put("ISSUE_DT", on ? today : null);
				if (mapper.updateIssue(q) != 1) throw new IllegalArgumentException("묶음을 먼저 저장해 주세요.");
			}
			return null;
		});
	}

	/** 매출·매입 마감(급여 마감과 따로). 마감한 달은 건 등록·수정·삭제와 금액 고치기를 막는다. 세금계산서 묶음·발급 표시는 그대로 된다 */
	public boolean closed(String ym) {
		return mapper.selectClosed(ym) > 0;
	}

	public void setClosed(String ym, boolean close, String loginId) {
		month(ym);
		if (!close) {
			mapper.deleteClose(ym);
			return;
		}
		Map<String, Object> q = q(null, ym);
		q.put("UPDT_EMPLY_ID", loginId);
		mapper.insertClose(q);
	}

	// ── 홈택스 일괄발급 엑셀 ──
	private static final String[] SUP = { "BIZ_NO", "NM", "CEO", "ADDR", "TYPE", "ITEM", "EMAIL" };

	public Map<String, String> supplier() {
		Map<String, String> out = new HashMap<>();
		for (String k : SUP) out.put(k, "");
		for (Map<String, Object> r : mapper.selectSupplier()) out.put(s(r.get("K")), s(r.get("V")));
		return out;
	}

	public void saveSupplier(Map<String, Object> p) {
		String biz = HometaxExcel.digits(s(p.get("BIZ_NO")));
		if (biz.length() != 10) throw new IllegalArgumentException("사업자번호 10자리를 입력해 주세요.");
		String mail = s(p.get("EMAIL")).trim();
		if (!mail.isEmpty() && !mail.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) throw new IllegalArgumentException("이메일을 확인해 주세요.");
		if (s(p.get("NM")).trim().isEmpty() || s(p.get("CEO")).trim().isEmpty()) throw new IllegalArgumentException("상호와 대표자를 입력해 주세요.");
		tx.execute(st -> {
			for (String k : SUP) {
				Map<String, Object> q = new HashMap<>();
				q.put("K", k);
				String v = "BIZ_NO".equals(k) ? biz : s(p.get(k)).trim();
				q.put("V", v.length() > 500 ? v.substring(0, 500) : v);
				mapper.upsertSupplier(q);
			}
			return null;
		});
	}

	/** 지금 쓰는 양식: 올린 것이 없으면 앱에 든 기본 양식 */
	private byte[] formBytes() throws java.io.IOException {
		Map<String, Object> f = mapper.selectForm();
		if (f != null) return (byte[]) f.get("FILE_DATA");
		try (java.io.InputStream in = getClass().getResourceAsStream(HometaxExcel.DEFAULT_FORM)) {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] b = new byte[8192];
			for (int n; (n = in.read(b)) > 0;) out.write(b, 0, n);
			return out.toByteArray();
		}
	}

	public Map<String, Object> invoiceConf() throws java.io.IOException {
		Map<String, Object> out = new HashMap<>(), f = mapper.selectForm();
		out.put("supplier", supplier());
		out.put("formNm", f == null ? "기본 양식(세금계산서등록양식(일반).xls, 2026-11 홈택스)" : f.get("FILE_NM"));
		out.put("formDt", f == null ? "" : f.get("UPDT_DT"));
		out.put("formCustom", f != null);
		out.put("formSummary", HometaxExcel.form(formBytes()).summary());
		return out;
	}

	public String saveForm(String name, byte[] data, String loginId) {
		String summary = HometaxExcel.form(data).summary();
		Map<String, Object> q = new HashMap<>();
		q.put("FILE_NM", name.length() > 200 ? name.substring(0, 200) : name);
		q.put("FILE_DATA", data);
		q.put("UPDT_EMPLY_ID", loginId);
		mapper.upsertForm(q);
		return summary;
	}

	/** 업체 탭 순서: 거래처 번호 또는 'n:직접 입력 이름' 목록 */
	public String tabOrder() {
		return s(mapper.selectTabOrder());
	}

	public void saveTabOrder(String[] keys) {
		StringBuilder v = new StringBuilder();
		for (String k : keys == null ? new String[0] : keys) {
			if (!k.matches("\\d{1,9}|n:[^|]{1,200}")) throw new IllegalArgumentException("탭 순서를 다시 불러와 주세요.");
			if (v.length() + k.length() + 1 > 500) break; // 설정 칸 500자: 넘치는 뒤쪽 업체는 기본 순서(이름순)
			v.append(v.length() > 0 ? "|" : "").append(k);
		}
		mapper.upsertTabOrder(v.toString());
	}

	public void resetForm() {
		mapper.deleteForm();
	}

	/** 고른 건(keys)이 속한 미발급 계산서를 장 단위로 모은다. 거래처 정보가 모자란 장은 skipped 로 빼고, file 은 build 가 true 일 때만 */
	public Map<String, Object> hometax(String ym, String[] keys, List<Map<String, Object>> visible, boolean build) throws java.io.IOException {
		YearMonth m = month(ym);
		byte[] form = formBytes();
		HometaxExcel.Form fm = HometaxExcel.form(form);
		Map<String, String> sup = supplier();
		if (fm.supplier() && (sup.get("BIZ_NO").isEmpty() || sup.get("NM").isEmpty() || sup.get("CEO").isEmpty())) throw new IllegalArgumentException("⚙ 설정에서 우리 회사(공급자) 정보를 먼저 입력해 주세요.");
		Set<String> want = new java.util.HashSet<>(java.util.Arrays.asList(keys == null ? new String[0] : keys));
		Map<String, Map<String, Object>> partners = new HashMap<>();
		for (Map<String, Object> p : mapper.selectPartnerTax()) partners.put(s(p.get("PARTNER_SQ")), p);
		// 장 = 거래처 + 계산서 번호, 화면과 같은 순서
		Map<String, List<Map<String, Object>>> groups = new java.util.TreeMap<>();
		for (Map<String, Object> l : visible) {
			if (!want.contains(s(l.get("KEY"))) || l.get("INV_NO") == null || l.get("ISSUE_DT") != null) continue;
			String g = s(l.get("PARTNER_NM")) + "\t" + s(l.get("PARTNER_SQ")) + "\t" + String.format("%04d", ((Number) l.get("INV_NO")).intValue());
			groups.computeIfAbsent(g, x -> new ArrayList<>()).add(l);
		}
		List<HometaxExcel.Invoice> invoices = new ArrayList<>();
		List<String> skipped = new ArrayList<>(), okKeys = new ArrayList<>();
		for (Map.Entry<String, List<Map<String, Object>>> e : groups.entrySet()) {
			List<Map<String, Object>> g = e.getValue();
			g.sort((a, b) -> Integer.compare(((Number) a.get("SORT_NO")).intValue(), ((Number) b.get("SORT_NO")).intValue()));
			String[] k = e.getKey().split("\t", -1);
			String label = k[0] + " 계산서 " + Integer.parseInt(k[2]);
			Map<String, Object> p = partners.get(k[1]);
			String why = p == null ? "거래처로 등록되지 않은 곳(매출/매입처 관리에서 등록)"
					: HometaxExcel.digits(s(p.get("BIZ_NO"))).length() != 10 ? "거래처 사업자번호 없음"
					: s(p.get("CEO_NM")).trim().isEmpty() ? "거래처 대표자 없음"
					: g.size() > fm.items ? "품목이 " + fm.items + "줄을 넘음(나누기)" : null;
			if (why != null) { skipped.add(label + ": " + why); continue; }
			invoices.add(new HometaxExcel.Invoice(p, g));
			for (Map<String, Object> l : g) okKeys.add(s(l.get("KEY")));
		}
		if (invoices.size() > fm.max) throw new IllegalArgumentException("한 파일에 " + fm.max + "장까지 넣을 수 있습니다. 거래처를 골라 나눠 내려받아 주세요.");
		LocalDate writeDt = HometaxExcel.lastWeekday(m);
		Map<String, Object> out = new HashMap<>();
		out.put("count", invoices.size());
		out.put("skipped", skipped);
		out.put("keys", okKeys);
		out.put("writeDt", writeDt.toString());
		if (build && !invoices.isEmpty()) out.put("file", HometaxExcel.build(form, sup, invoices, writeDt));
		return out;
	}

	private void open(String ym) {
		if (closed(ym)) throw new IllegalArgumentException("매출·매입을 마감한 달입니다. 마감을 해제한 뒤 고쳐 주세요.");
	}

	private void notIssued(String kind, String ym, String src, Object sq) {
		if (mapper.selectIssueDt(key(kind, ym, src + ":" + sq)) != null) throw new IllegalArgumentException("발급 완료로 표시한 건입니다. 세금계산서 화면에서 발급을 취소한 뒤 고쳐 주세요.");
	}

	private static Map<String, Object> key(String kind, String ym, String key) {
		String[] p = key.split(":");
		if (p.length != 2 || !p[0].matches("[DM]") || !p[1].matches("\\d{1,9}")) throw new IllegalArgumentException("건을 찾지 못했습니다.");
		Map<String, Object> q = q(kind, ym);
		q.put("SRC_CD", p[0]);
		q.put("SRC_SQ", Integer.parseInt(p[1]));
		return q;
	}

	private static Map<String, Object> q(String kind, String ym) {
		Map<String, Object> q = new HashMap<>();
		q.put("KIND_CD", kind);
		q.put("YM", ym);
		return q;
	}

	static YearMonth month(String ym) {
		if (ym == null || !ym.matches("\\d{4}-(0[1-9]|1[0-2])")) throw new IllegalArgumentException("기준월을 확인해 주세요.");
		return YearMonth.parse(ym);
	}

	private static long n(Object o) {
		return o == null ? 0 : ((Number) o).longValue();
	}

	private static String s(Object o) {
		return o == null ? "" : o.toString();
	}
}
