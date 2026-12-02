package com.eep.bo.deploy.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * P4H 에 보내는 '주식회사 P4H 원천세 data sheet'. 사용자가 손으로 만들던 'P4H_원천세 내역.xlsx' 의 한 달 시트와 같은 양식(C~M 칸).
 * 금액 = 그 달 P4H 계약(ETC_P4H)으로 업체에 주는 돈(급여관리에 보이는 값), 0원은 뺀다. 실수령·신고 여부 칸은 P4H 가 채우는 빈칸.
 */
public final class P4hExcel {

	static final String TYPE = "ETC_P4H";
	static final long FEE = 100000; // 매달 P4H 수수료(예시 파일 고정 값)
	private static final String[] HEAD = { "순번", "구분", "이름", "주민번호", "근무월", "금액", "실수령금액", "원천세 신고 여부", "지급명세서 신고 여부", "예상 계약기간 참고", "지급 계좌번호" };
	private static final double[] WIDTH = { 7.5, 5.9, 5.2, 8.8, 8.8, 16.1, 8.9, 11.7, 17.4, 28.1, 19.6, 18.6, 24.6 }; // A~M
	private static final int C0 = 2; // C 칸부터 (A·B 는 사용자 엑셀의 확인용 칸)

	private P4hExcel() {
	}

	public static String fileName(String ym) {
		return "P4H_원천세 내역_" + yymm(ym) + ".xlsx";
	}

	/**
	 * 한 달 급여 행(BoPayrollService.month 의 rows) → 사람마다 { 이름, 주민번호, 금액, 계약기간, 계좌 }. 투입일 순.
	 * staff: STAFF_SQ → { RRN, ACCOUNT }(복호화된 값)
	 */
	@SuppressWarnings("unchecked")
	static List<Object[]> lines(List<Map<String, Object>> rows, Map<String, Map<String, Object>> staff) {
		List<Object[]> out = new ArrayList<>();
		for (Map<String, Object> r : rows) {
			long amt = 0;
			boolean line = false, any = false;
			LocalDate from = null, to = null;
			for (Map<String, Object> d : (List<Map<String, Object>>) r.getOrDefault("DETAILS", new ArrayList<>())) {
				if (!TYPE.equals(d.get("DEPLOY_TYPE"))) {
					continue;
				}
				any = true;
				// 본인 계약과 함께 있는 업체 몫 줄은 그 줄 지급계, 아니면 건별 기본(조정 포함)
				boolean l = Boolean.TRUE.equals(d.get("LINE"));
				line |= l;
				amt += BoPayrollService.n(d.get(l ? "PAY_TOTAL" : "BASE_AMT"));
				LocalDate s = PayCalc.date(d.get("START_DT")), e = PayCalc.date(d.get("END_DT"));
				if (s != null && (from == null || s.isBefore(from))) from = s;
				if (e != null && (to == null || e.isAfter(to))) to = e;
			}
			// P4H 계약만 있는 사람은 급여 줄이 곧 업체 지급액(화면에서 직접 고친 값 포함)
			if (any && !line && TYPE.equals(r.get("EMP_TYPE_CD"))) {
				amt = BoPayrollService.n(r.get("PAY_TOTAL"));
			}
			if (!any || amt == 0) {
				continue;
			}
			Map<String, Object> s = staff.getOrDefault(String.valueOf(r.get("STAFF_SQ")), new HashMap<>());
			String a = from == null ? "" : yymm(from.toString()), b = to == null ? "" : yymm(to.toString());
			out.add(new Object[] { r.get("STAFF_NM"), s.get("RRN"), amt, a.equals(b) ? a : a + "~" + b, s.get("ACCOUNT"), from, String.valueOf(r.get("STAFF_SQ")), "" });
		}
		// Comparator.comparing(인터페이스 정적 메서드)은 쓰지 않는다: 운영 Spring 의 클래스 스캔(ASM 4)이 못 읽어 기동이 실패한다
		out.sort((x, y) -> {
			LocalDate p = x[5] == null ? LocalDate.MAX : (LocalDate) x[5], q = y[5] == null ? LocalDate.MAX : (LocalDate) y[5];
			return p.equals(q) ? String.valueOf(x[0]).compareTo(String.valueOf(y[0])) : p.compareTo(q);
		});
		return out;
	}

	/**
	 * 전월 줄과 비교해 표시를 l[7] 에 적는다(12/2 사용자: 추가·변경은 노란색). "N" = 새로 들어온 사람(줄 전체), 그 밖에는 달라진 칸의 번호(2 금액·3 계약기간·4 계좌).
	 * 새로 들어온 사람은 맨 아래로 보낸다(나머지 순서는 그대로).
	 */
	static List<Object[]> mark(List<Object[]> cur, List<Object[]> prev) {
		Map<Object, Object[]> p = new HashMap<>();
		prev.forEach(l -> p.put(l[6], l));
		List<Object[]> old = new ArrayList<>(), added = new ArrayList<>();
		for (Object[] l : cur) {
			Object[] b = p.get(l[6]);
			if (b == null) {
				l[7] = "N";
				added.add(l);
				continue;
			}
			StringBuilder m = new StringBuilder();
			for (int i = 2; i <= 4; i++) {
				if (!String.valueOf(l[i]).equals(String.valueOf(b[i]))) {
					m.append(i);
				}
			}
			l[7] = m.toString();
			old.add(l);
		}
		old.addAll(added);
		return old;
	}

	static byte[] build(String ym, List<Object[]> lines) throws IOException {
		try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
			Sheet sh = wb.createSheet(ym.substring(2, 4) + "년" + Integer.parseInt(ym.substring(5, 7)) + "월");
			for (int i = 0; i < WIDTH.length; i++) {
				sh.setColumnWidth(i, (int) (WIDTH[i] * 256));
			}
			Font f10 = wb.createFont(), f16 = wb.createFont();
			f10.setFontName("맑은 고딕");
			f10.setFontHeightInPoints((short) 10);
			f16.setFontName("맑은 고딕");
			f16.setFontHeightInPoints((short) 16);
			f16.setBold(true);
			short won = wb.createDataFormat().getFormat("\"₩\"#,##0");
			CellStyle title = wb.createCellStyle(), note = wb.createCellStyle();
			title.setFont(f16);
			title.setAlignment(HorizontalAlignment.CENTER);
			note.setFont(f10);
			CellStyle mid = box(wb, f10, true, false, (short) 0), left = box(wb, f10, false, false, (short) 0), money = box(wb, f10, false, false, won);
			CellStyle grey = box(wb, f10, true, true, (short) 0), greyMoney = box(wb, f10, false, true, won);

			put(sh.createRow(1), C0, "주식회사 P4H 원천세 data sheet", title);
			sh.addMergedRegion(new CellRangeAddress(1, 2, C0, C0 + 9));
			put(sh.createRow(4), C0 + 1, "※ 이번 달에 처리해야하는 셀을 음영처리 부탁드립니다.", note);
			Row head = sh.createRow(6);
			for (int i = 0; i < HEAD.length; i++) {
				put(head, C0 + i, HEAD[i], mid);
			}
			Row fee = sh.createRow(7);
			for (int i = 0; i < HEAD.length; i++) {
				put(fee, C0 + i, i == 1 ? "수수료" : i == 5 ? (Object) FEE : "", i == 5 ? greyMoney : grey);
			}
			sh.addMergedRegion(new CellRangeAddress(7, 7, C0 + 2, C0 + 4));
			sh.addMergedRegion(new CellRangeAddress(7, 7, C0 + 6, C0 + 10));
			CellStyle midY = yellow(wb, mid), leftY = yellow(wb, left), moneyY = yellow(wb, money);
			int no = 0;
			for (Object[] l : lines) {
				Row row = sh.createRow(8 + no);
				Object[] v = { ++no, "원천세", l[0], l[1], Integer.parseInt(yymm(ym)), l[2], "", "", "", l[3], l[4] };
				String m = String.valueOf(l[7]);
				for (int i = 0; i < v.length; i++) {
					// 새로 들어온 사람은 줄 전체, 아니면 전월과 달라진 칸(금액 5·계약기간 9·계좌 10)만 노란색
					boolean y = m.equals("N") || (i == 5 && m.contains("2")) || (i == 9 && m.contains("3")) || (i == 10 && m.contains("4"));
					put(row, C0 + i, v[i] == null ? "" : v[i], i == 5 ? (y ? moneyY : money) : i == 0 || i == 10 ? (y ? leftY : left) : y ? midY : mid);
				}
			}
			wb.write(bos);
			return bos.toByteArray();
		}
	}

	/** 2026-10(-01) → 2610 */
	static String yymm(String ymd) {
		return ymd.substring(2, 4) + ymd.substring(5, 7);
	}

	private static CellStyle box(XSSFWorkbook wb, Font font, boolean center, boolean grey, short format) {
		CellStyle s = wb.createCellStyle();
		s.setFont(font);
		s.setBorderTop(BorderStyle.THIN);
		s.setBorderBottom(BorderStyle.THIN);
		s.setBorderLeft(BorderStyle.THIN);
		s.setBorderRight(BorderStyle.THIN);
		if (center) {
			s.setAlignment(HorizontalAlignment.CENTER);
		}
		if (grey) {
			s.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
			s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
		}
		if (format != 0) {
			s.setDataFormat(format);
		}
		return s;
	}

	private static CellStyle yellow(XSSFWorkbook wb, CellStyle base) {
		CellStyle s = wb.createCellStyle();
		s.cloneStyleFrom(base);
		s.setFillForegroundColor(IndexedColors.YELLOW.getIndex());
		s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
		return s;
	}

	private static void put(Row row, int col, Object v, CellStyle style) {
		Cell c = row.createCell(col);
		if (v instanceof Number) {
			c.setCellValue(((Number) v).doubleValue());
		} else {
			c.setCellValue(String.valueOf(v));
		}
		c.setCellStyle(style);
	}
}
