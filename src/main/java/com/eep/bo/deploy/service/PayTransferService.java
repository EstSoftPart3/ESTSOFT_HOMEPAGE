package com.eep.bo.deploy.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.eep.mapper.BoPayTransferMapper;

import common.util.RrnCipher;

/**
 * 급여관리 「급여이체」 탭(12/10): 그 달 급여 줄에서 은행 대량이체 엑셀(급여이체명세등록)을 만든다. 저장하는 값은 없다.
 * 급여 = 본인에게 주는 실지급(NET, 사업자프리·인재추천 개인 빼고, 일반프리 포함) / 사업소득 = 사업자프리(BIZ, 인사카드 계좌) + 업체 몫(거래처 계좌, 업체별 합). 인재추천 개인 3.3% 는 넣지 않는다.
 * 계좌 원문은 엑셀에만 넣고 화면에는 끝 4자리만.
 */
@Service
public class PayTransferService {

	public static final String PAY = "PAY", BIZ = "BIZ";
	static final String OWN_PARTNER = "이에스티"; // 사내 계약의 기본 매입 거래처(실제 받는 곳 아님)

	@Autowired
	private BoPayrollService payroll;

	@Autowired
	private BoPayTransferMapper mapper;

	/** 화면 목록(계좌 가림) + 지급일·파일 이름 */
	public Map<String, Object> list(String ym, Predicate<Object> hide) {
		Map<String, Object> m = payroll.month(ym), out = new HashMap<>();
		List<Map<String, Object>> rows = lines(m, hide);
		// 급여관리처럼 내근직·휴직중을 따로 칩으로(휴직이 먼저). 화면 거르기용이라 엑셀에는 영향 없음
		java.util.Set<String> rest = new java.util.HashSet<>(mapper.selectRestStaff(ym));
		for (Map<String, Object> r : rows) {
			String sq = str(r.get("KEY")).substring(1);
			if (str(r.get("KEY")).startsWith("S")) r.put("STATE", rest.contains(sq) ? "REST" : Boolean.TRUE.equals(r.get("OFFICE")) ? "OFFICE" : null);
			r.remove("OFFICE");
		}
		markChanged(ym, rows);
		rows.forEach(r -> r.remove("ACC_PLAIN"));
		out.put("rows", rows);
		out.put("PAY_DT", m.get("PAY_DT"));
		out.put("closed", m.get("closed"));
		out.put("FILE_PAY", fileName(PAY, str(m.get("PAY_DT"))));
		out.put("FILE_BIZ", fileName(BIZ, str(m.get("PAY_DT"))));
		out.put("ACC_FMT", ACC_FMT);
		return out;
	}

	public static String fileName(String kind, String payDt) {
		return "급여이체명세등록_" + (BIZ.equals(kind) ? "사업소득_" : "") + payDt.replace("-", "") + ".xls";
	}

	/** 고른 줄(keys)만, vat 에 든 줄은 부가세 10% 를 더해 엑셀로. 은행코드·계좌가 없는 줄은 뺀다. [0] 파일 이름, [1] 내용 */
	public Object[] excel(String ym, String kind, Collection<String> keys, Collection<String> vat, Predicate<Object> hide) throws IOException {
		Map<String, Object> m = payroll.month(ym);
		List<Map<String, Object>> pick = new ArrayList<>();
		for (Map<String, Object> r : lines(m, hide)) {
			if (kind.equals(r.get("TAB")) && keys.contains(str(r.get("KEY"))) && r.get("PROBLEM") == null) pick.add(r);
		}
		if (pick.isEmpty()) throw new IllegalArgumentException("내려받을 줄이 없습니다. 체크한 줄 중 은행코드·계좌가 맞는 줄만 엑셀에 들어갑니다.");
		for (Map<String, Object> r : pick) r.put("TOTAL", total(n(r.get("AMT")), BIZ.equals(kind) && vat.contains(str(r.get("KEY")))));
		remember(ym, pick);
		String name = fileName(kind, str(m.get("PAY_DT")));
		return new Object[] { name, build(kind, name.substring(0, name.length() - 4), pick) };
	}

	@Autowired
	private com.eep.bo.staff.service.BoStaffService staffService;

	/** ✎ 수정·빨간 줄에서 넣은 은행·계좌를 인사카드에 저장(인사카드 칸 저장과 같은 길: 계좌는 암호화). 계좌는 은행별 - 를 넣어 저장 */
	public void saveAccount(Object staffSq, String bankNm, String account, String loginId) {
		String b = str(bankNm).trim(), a = checkedAccount(b, account);
		for (String[] f : new String[][] { { "BANK_NM", b }, { "ACCOUNT", a } }) {
			Map<String, Object> p = new HashMap<>();
			p.put("STAFF_SQ", staffSq);
			p.put("FIELD", f[0]);
			p.put("VALUE", f[1]);
			p.put("UPDT_EMPLY_ID", loginId);
			staffService.fieldSave(p);
		}
	}

	/** 업체 줄(사업자프리 거래처·업체 몫)의 은행·계좌·예금주 → 거래처 관리에 저장. holder 가 null 이면 예금주는 그대로, 예금주만 고칠 땐 계좌를 비워 은행·계좌는 그대로 */
	public void savePartnerAccount(String partnerNm, String bankNm, String account, String holder) {
		String nm = str(partnerNm).trim();
		Map<String, Object> p = new HashMap<>();
		p.put("PARTNER_NM", nm);
		if (holder == null || !str(account).trim().isEmpty()) {
			p.put("BANK_NM", str(bankNm).trim());
			p.put("ACCOUNT_NO", checkedAccount(str(bankNm).trim(), account));
		}
		if (holder != null) {
			if (holder.trim().length() > 200) throw new IllegalArgumentException("예금주는 200자까지 적어 주세요.");
			p.put("ACCOUNT_HOLDER", holder.trim());
		}
		if (nm.isEmpty() || mapper.updatePartnerBank(p) == 0) throw new IllegalArgumentException("거래처 관리에 없는 업체입니다.");
	}

	private static String checkedAccount(String bankNm, String account) {
		String a = str(account).trim();
		if (bankCode(bankNm) == null) throw new IllegalArgumentException("은행을 골라 주세요.");
		if (!a.matches("[0-9][0-9-]{4,28}[0-9]")) throw new IllegalArgumentException("계좌번호는 숫자와 - 만 6~30자로 적어 주세요.");
		return accFmt(bankCode(bankNm), a);
	}

	// 은행별 계좌 - 자리 { 은행코드, 자릿수, 끊는 길이 }. 화면(ACC_FMT)도 이 표를 받아 쓴다. 모르는 은행·자릿수는 적은 그대로
	static final String[][] ACC_FMT = { { "004", "14", "6,2,6" }, { "004", "12", "3,2,4,3" }, { "088", "12", "3,3,6" }, { "088", "11", "3,2,6" }, { "020", "13", "4,3,6" },
			{ "081", "14", "3,6,5" }, { "003", "14", "3,6,2,3" }, { "011", "13", "3,4,4,2" }, { "011", "14", "6,2,6" }, { "090", "13", "4,2,7" }, { "092", "12", "4,4,4" },
			{ "089", "12", "3,3,6" }, { "023", "11", "3,2,6" }, { "071", "14", "6,2,6" }, { "045", "13", "4,2,6,1" }, { "032", "12", "3,4,4,1" }, { "031", "12", "3,2,6,1" }, { "007", "12", "3,2,6,1" } };

	/** 숫자만 적힌 계좌에 은행별 - 넣기. 이미 - 가 있거나 표에 없으면 그대로 */
	static String accFmt(String code, String acc) {
		String a = str(acc).trim(), d = a.replaceAll("\\D", "");
		if (a.contains("-")) return a;
		for (String[] f : ACC_FMT) {
			if (!f[0].equals(code) || d.length() != Integer.parseInt(f[1])) continue;
			StringBuilder sb = new StringBuilder();
			int i = 0;
			for (String n : f[2].split(",")) {
				if (i > 0) sb.append('-');
				sb.append(d, i, i + Integer.parseInt(n));
				i += Integer.parseInt(n);
			}
			return sb.toString();
		}
		return a;
	}

	/**
	 * 비고(12/10 사용자): 출산휴가 금액 내역 + 급여관리 꼬리표(일할·상여·변동 등, 확인 ✕ 한 것은 빠짐). NOTE_D 는 마우스를 올리면 보이는 설명
	 */
	@SuppressWarnings("unchecked")
	static void note(Map<String, Object> l, Map<String, Object> r, long net) {
		List<String> t = new ArrayList<>(), d = new ArrayList<>();
		long claim = n(r.get("CLAIM_AMT"));
		if (claim > 0) {
			t.add("👶 출산휴가 — 나라 지원금 " + won(claim) + " + 회사 " + won(net) + " = " + won(claim + net));
			d.add("이 줄은 회사가 주는 " + won(net) + "만 이체합니다(지원금은 나라에서 따로 받음).");
		}
		for (Map<String, Object> f : (List<Map<String, Object>>) r.getOrDefault("FLAGS", new ArrayList<>())) {
			String k = str(f.get("K")), desc = str(f.get("D"));
			// 「변동」은 실지급 차이(설명 마지막 줄 끝 괄호)로
			java.util.regex.Matcher m = java.util.regex.Pattern.compile("실지급 .*\\(([+-][0-9,]+)\\)\\s*$").matcher(desc);
			t.add(m.find() ? "지난달 대비 " + m.group(1) : f.get("L") != null ? str(f.get("L")) : k);
			d.add("[" + k + "] " + desc);
		}
		if (!t.isEmpty()) {
			l.put("NOTE", String.join(" · ", t));
			l.put("NOTE_D", String.join("\n\n", d));
		}
	}

	static String won(long v) {
		return String.format("%,d", v);
	}

	// ── 계좌 바뀜: 엑셀을 받을 때 그 달 줄의 은행·계좌를 암호화해 남기고, 다음 달 목록에서 지난달과 다르면 표시 ──
	private org.springframework.jdbc.core.JdbcTemplate jdbc;

	@Autowired
	public void setDataSource(@org.springframework.beans.factory.annotation.Qualifier("dataSource") javax.sql.DataSource ds) {
		jdbc = new org.springframework.jdbc.core.JdbcTemplate(ds);
	}

	@javax.annotation.PostConstruct
	public void ensureSchema() {
		try {
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_PAY_XFER_ACC_R (YM CHAR(7) NOT NULL, K VARCHAR(100) NOT NULL, ACC_ENC VARCHAR(500) NOT NULL, UPDT_DT DATETIME NULL,"
					+ " PRIMARY KEY (YM, K)) COMMENT='급여이체 엑셀로 나간 은행·계좌(암호화) — 다음 달 계좌 바뀜 표시용'");
		} catch (RuntimeException e) {
			System.out.println("PAY_XFER_ACC_SCHEMA " + e.getClass().getSimpleName());
		}
	}

	static String accKey(Map<String, Object> r) {
		return str(r.get("BANK_CD")) + ":" + str(r.get("ACC_PLAIN")).replaceAll("[^0-9]", "");
	}

	private void remember(String ym, List<Map<String, Object>> rows) {
		for (Map<String, Object> r : rows) {
			jdbc.update("REPLACE INTO TB_EEP_PAY_XFER_ACC_R (YM, K, ACC_ENC, UPDT_DT) VALUES (?, ?, ?, NOW())", ym, str(r.get("KEY")), RrnCipher.encrypt(accKey(r)));
		}
	}

	/** 지난달 엑셀로 나간 계좌와 다르면 비고 앞에 「🔁 계좌 변경」 */
	private void markChanged(String ym, List<Map<String, Object>> rows) {
		Map<String, String> prev = new HashMap<>();
		jdbc.queryForList("SELECT K, ACC_ENC FROM TB_EEP_PAY_XFER_ACC_R WHERE YM = ?", java.time.YearMonth.parse(ym).minusMonths(1).toString())
				.forEach(p -> prev.put(str(p.get("K")), RrnCipher.decrypt(str(p.get("ACC_ENC")))));
		for (Map<String, Object> r : rows) {
			String p = prev.get(str(r.get("KEY")));
			if (p == null || r.get("PROBLEM") != null || p.equals(accKey(r))) continue;
			r.put("NOTE", "🔁 계좌 변경" + (r.get("NOTE") == null ? "" : " · " + r.get("NOTE")));
			r.put("NOTE_D", "지난달 이체 계좌와 은행·계좌번호가 다릅니다. 맞는지 확인하세요." + (r.get("NOTE_D") == null ? "" : "\n\n" + r.get("NOTE_D")));
		}
	}

	/** 부가세 10%(원 미만 버림)를 더한 총액 */
	static long total(long amt, boolean vat) {
		return amt + (vat ? amt / 10 : 0);
	}

	@SuppressWarnings("unchecked")
	private List<Map<String, Object>> lines(Map<String, Object> month, Predicate<Object> hide) {
		Map<String, Map<String, Object>> staff = new HashMap<>(), partner = new HashMap<>();
		mapper.selectStaffBanks().forEach(s -> staff.put(str(s.get("STAFF_SQ")), s));
		mapper.selectPartnerBanks().forEach(p -> partner.putIfAbsent(str(p.get("PARTNER_NM")).trim(), p));
		List<Map<String, Object>> out = new ArrayList<>();
		Map<String, Map<String, Object>> vendors = new LinkedHashMap<>();
		payroll.loadParams(); // P4H_FEE: 마감된 달만 열면 기준값을 읽은 적이 없을 수 있다
		String p4h = null; // P4H 계약 업체 이름(수수료를 더할 줄)
		for (Map<String, Object> r : (List<Map<String, Object>>) month.get("rows")) {
			if (hide.test(r.get("STAFF_SQ"))) continue;
			String type = str(r.get("EMP_TYPE_CD"));
			List<Map<String, Object>> ds = (List<Map<String, Object>>) r.getOrDefault("DETAILS", new ArrayList<>());
			// 급여 줄에는 수습으로 남아 있어도 수습해제일이 지난 달이면 급여관리 화면처럼 정규로 보인다
			java.time.YearMonth ym = java.time.YearMonth.parse(str(r.get("PAY_YM")));
			if (PayCalc.PROBATION.equals(type) && ds.stream().anyMatch(d -> PayCalc.released(PayCalc.date(d.get("PROB_END_DT")), ym))) type = PayCalc.REGULAR;
			boolean own = ds.isEmpty() ? PayCalc.isOwn(type) : ds.stream().anyMatch(d -> PayCalc.isOwn(str(d.get("DEPLOY_TYPE"))));
			if (own) {
				long net = n(r.get("NET"));
				// 12/10 사용자: 사업소득은 사업자(사업자프리 BIZ·업체)만. 일반프리(FREE·FEE_FREE)는 급여 파일에(같은 날 정정), 인재추천 개인 3.3% 는 넣지 않는다
				if (net > 0 && !PayCalc.REF_FREE.equals(type)) {
					Map<String, Object> s = staff.getOrDefault(str(r.get("STAFF_SQ")), new HashMap<>());
					// 12/10 사용자: 사업자프리는 투입 건 매입 거래처(이에스티 기본값이 아니고 거래처 관리에 있는)의 계좌로 — 예) 김재영 → 청룡소프트
					String biz = !"BIZ".equals(type) ? "" : ds.stream().filter(d -> "BIZ".equals(d.get("DEPLOY_TYPE")) && !Boolean.TRUE.equals(d.get("LINE")))
							.map(d -> str(d.get("BUY_PARTNER_NM")).trim()).filter(x -> !x.isEmpty() && !OWN_PARTNER.equals(x) && partner.containsKey(x)).findFirst().orElse("");
					// 투입 건에 업체가 없으면 인사카드에서 고른 사업자프리 업체
					if ("BIZ".equals(type) && biz.isEmpty() && partner.containsKey(str(s.get("BIZ_PARTNER_NM")).trim())) biz = str(s.get("BIZ_PARTNER_NM")).trim();
					Map<String, Object> pb = partner.get(biz);
					Map<String, Object> l = pb != null
							? line("B" + r.get("STAFF_SQ"), BIZ, biz + " (" + str(r.get("STAFF_NM")) + ")", type, str(pb.get("BANK_NM")), str(pb.get("ACCOUNT_NO")), str(pb.get("ACCOUNT_HOLDER")).trim().isEmpty() ? biz : str(pb.get("ACCOUNT_HOLDER")).trim(), net)
							: line("S" + r.get("STAFF_SQ"), "BIZ".equals(type) ? BIZ : PAY, str(r.get("STAFF_NM")), type, str(s.get("BANK_NM")), str(s.get("ACCOUNT_ENC")), str(r.get("STAFF_NM")), net);
					if (pb != null) l.put("PARTNER", biz); // ✎ 수정은 거래처 관리에
					note(l, r, net);
					l.put("OFFICE", ds.stream().anyMatch(d -> "Y".equals(d.get("OFFICE_YN")))); // 급여관리 isOffice 와 같게 건 하나라도 내근이면
					out.add(l);
				}
				// 본인 계약과 같이 있는 업체 몫 줄(LINE)은 그 업체에
				for (Map<String, Object> d : ds) {
					if (!Boolean.TRUE.equals(d.get("LINE"))) continue;
					vendor(vendors, partner, str(d.get("BUY_PARTNER_NM")), str(r.get("STAFF_NM")), n(d.get("PAY_TOTAL")));
					if (P4hExcel.TYPE.equals(d.get("DEPLOY_TYPE"))) p4h = str(d.get("BUY_PARTNER_NM")).trim();
				}
			} else {
				// 업체 몫만 있는 사람(P4H·외부업체 등): 급여 줄 지급계가 곧 업체에 줄 돈(P4H 원천세 탭과 같은 값)
				String p = ds.stream().map(d -> str(d.get("BUY_PARTNER_NM"))).filter(x -> !x.isEmpty()).findFirst().orElse("");
				vendor(vendors, partner, p, str(r.get("STAFF_NM")), n(r.get("PAY_TOTAL")));
				if (P4hExcel.TYPE.equals(type)) p4h = p.trim();
			}
		}
		// P4H 는 그 달 수수료(원천세 자료 첫 줄)도 같이 이체한다(12/10 사용자)
		Map<String, Object> pv = p4h == null ? null : vendors.get(p4h);
		if (pv != null && n(pv.get("AMT")) > 0 && PayCalc.P4H_FEE > 0) {
			pv.put("AMT", n(pv.get("AMT")) + PayCalc.P4H_FEE);
			pv.put("NOTE", "수수료 " + String.format("%,d", PayCalc.P4H_FEE) + " 포함");
		}
		vendors.values().stream().filter(v -> n(v.get("AMT")) > 0).forEach(out::add);
		// 이름 → 금액 순(엑셀도 같은 순서)
		out.sort((a, b) -> {
			int c = str(a.get("NAME")).compareTo(str(b.get("NAME")));
			return c != 0 ? c : Long.compare(n(a.get("AMT")), n(b.get("AMT")));
		});
		return out;
	}

	private static void vendor(Map<String, Map<String, Object>> vendors, Map<String, Map<String, Object>> partner, String name, String who, long amt) {
		if (amt == 0) return;
		String nm = name.trim();
		Map<String, Object> v = vendors.get(nm);
		if (v == null) {
			Map<String, Object> p = partner.getOrDefault(nm, new HashMap<>());
			String holder = str(p.get("ACCOUNT_HOLDER")).trim();
			v = line("P" + nm, BIZ, nm.isEmpty() ? "(거래처 미지정)" : nm, "VENDOR", str(p.get("BANK_NM")), str(p.get("ACCOUNT_NO")), holder.isEmpty() ? nm : holder, 0);
			if (nm.isEmpty()) v.put("PROBLEM", "투입 건에 매입 거래처가 없습니다");
			else if (p.isEmpty()) v.put("PROBLEM", "거래처 관리에 없는 이름입니다");
			else v.put("PARTNER", nm);
			v.put("WHO", new ArrayList<String>());
			vendors.put(nm, v);
		}
		v.put("AMT", n(v.get("AMT")) + amt);
		@SuppressWarnings("unchecked")
		List<String> w = (List<String>) v.get("WHO");
		if (!w.contains(who)) w.add(who);
	}

	private static Map<String, Object> line(String key, String tab, String name, String type, String bankNm, String accStored, String holder, long amt) {
		Map<String, Object> l = new HashMap<>();
		String acc = plain(accStored).trim(), code = bankCode(bankNm);
		l.put("KEY", key);
		l.put("TAB", tab);
		l.put("NAME", name);
		l.put("TYPE", type);
		l.put("BANK_NM", bankNm.trim());
		l.put("BANK_CD", code);
		l.put("ACCOUNT", acc.isEmpty() ? "" : RrnCipher.maskTailStored(acc));
		l.put("ACC_PLAIN", acc);
		l.put("HOLDER", holder);
		l.put("AMT", amt);
		if (acc.isEmpty()) l.put("PROBLEM", "계좌가 없습니다");
		else if (code == null) l.put("PROBLEM", bankNm.trim().isEmpty() ? "은행명이 없습니다" : "은행코드를 모릅니다(은행명 확인)");
		return l;
	}

	// 금융결제원 은행코드. 앞에서부터 처음 맞는 것(카카오뱅크·케이뱅크·저축은행을 먼저 본다)
	private static final String[][] BANKS = { { "카카오", "090" }, { "케이뱅크", "089" }, { "K뱅크", "089" }, { "토스", "092" }, { "저축", "050" }, { "SHINHAN", "088" }, { "KDB", "002" }, { "산업", "002" },
			{ "IBK", "003" }, { "기업", "003" }, { "KB", "004" }, { "국민", "004" }, { "수협", "007" }, { "NH", "011" }, { "농협", "011" }, { "우리", "020" }, { "SC", "023" }, { "제일", "023" },
			{ "씨티", "027" }, { "IM", "031" }, { "아이엠", "031" }, { "대구", "031" }, { "부산", "032" }, { "광주", "034" }, { "제주", "035" }, { "전북", "037" }, { "경남", "039" },
			{ "MG", "045" }, { "새마을", "045" }, { "신협", "048" }, { "우체국", "071" }, { "KEB", "081" }, { "하나", "081" }, { "신한", "088" } };

	/** 은행명(인사카드·거래처 글자) → 3자리 코드. 숫자 3자리면 그대로, 모르면 null */
	static String bankCode(String bankNm) {
		String b = str(bankNm).replaceAll("\\s", "").toUpperCase();
		if (b.isEmpty()) return null;
		if (b.matches("\\d{3}")) return b;
		for (String[] x : BANKS) if (b.contains(x[0])) return x[1];
		return null;
	}

	/** 지금 쓰는 양식 그대로: 머리줄 없음, A 은행코드(글자) · B 계좌 · C 금액 · D 이름 (사업소득은 D·E 모두 예금주(피드백 15), 금액 쉼표 서식) */
	static byte[] build(String kind, String sheet, List<Map<String, Object>> rows) throws IOException {
		boolean biz = BIZ.equals(kind);
		try (HSSFWorkbook wb = new HSSFWorkbook(); ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
			Sheet sh = wb.createSheet(sheet);
			CellStyle money = wb.createCellStyle();
			money.setDataFormat(wb.createDataFormat().getFormat("#,##0"));
			int i = 0;
			for (Map<String, Object> r : rows) {
				Row row = sh.createRow(i++);
				row.createCell(0).setCellValue(str(r.get("BANK_CD")));
				row.createCell(1).setCellValue(str(r.get("ACC_PLAIN")));
				row.createCell(2).setCellValue(n(r.get("TOTAL")));
				if (biz) row.getCell(2).setCellStyle(money);
				row.createCell(3).setCellValue(str(r.get(biz ? "HOLDER" : "NAME")));
				if (biz) row.createCell(4).setCellValue(str(r.get("HOLDER")));
			}
			int[] w = biz ? new int[] { 4, 18, 10, 19, 21 } : new int[] { 4, 18, 9, 7 };
			for (int c = 0; c < w.length; c++) sh.setColumnWidth(c, w[c] * 256 + 200);
			wb.write(bos);
			return bos.toByteArray();
		}
	}

	private static String plain(String stored) {
		try {
			return RrnCipher.isEncrypted(stored) ? RrnCipher.decrypt(stored) : stored;
		} catch (RuntimeException e) {
			return "";
		}
	}

	static long n(Object v) {
		return BoPayrollService.n(v);
	}

	static String str(Object v) {
		return v == null ? "" : String.valueOf(v);
	}
}
