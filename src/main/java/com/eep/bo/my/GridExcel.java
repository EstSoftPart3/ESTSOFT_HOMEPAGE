package com.eep.bo.my;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.ClientAnchor;
import org.apache.poi.ss.usermodel.Comment;
import org.apache.poi.ss.usermodel.Drawing;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 화면이 보낸 표(시트 여러 장)를 엑셀로. 엑셀 기준 화면의 「⬇ 엑셀」 공통(서버 양식이 따로 없는 화면).
 * 입력 JSON: [{ name: 시트 이름, title: 맨 위 제목(없어도 됨), head: [머리글], rows: [[값]], sum: [합계 낼 칸 번호] }]
 * 숫자(JSON number)는 숫자 칸(천 단위 쉼표), 글자는 글자 칸이라 = 로 시작해도 수식으로 실행되지 않는다. 합계 줄만 수식.
 * 칸 값 { v: 값, n: 메모 } = 칸에는 값만, 덧붙은 글은 엑셀 메모로(12/4 사용자: 금액 칸에는 금액만).
 * 줄 대신 { grp: 묶음 이름 } = 묶음 머리줄, { sub: 소계 이름 } = 앞 묶음 머리줄부터 sum 칸 소계.
 * 소계·합계는 SUBTOTAL(9) 라 합계가 소계를 다시 더하지 않는다.
 * 칸 값에 f: 수식(# = 이 줄 번호, 예 "N#-O#"), bg·fg: 바탕·글자 색 "#rrggbb", b: 굵게 — 화면 강조를 그대로(12/4 사용자).
 */
public final class GridExcel {

	private static final int MAX_ROWS = 20000, MAX_COLS = 200;

	private GridExcel() {
	}

	/** 시스템이 엑셀에 남기는 메모 머리(12/8 사용자): 사람 메모와 구분되게 「[시스템 12/8] 내용」 */
	public static String sysNote(String text) {
		java.time.LocalDate d = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
		return "[시스템 " + d.getMonthValue() + "/" + d.getDayOfMonth() + "] " + text;
	}

	@SuppressWarnings("unchecked")
	public static byte[] build(String json) {
		List<Map<String, Object>> sheets;
		try {
			sheets = new ObjectMapper().readValue(json, List.class);
		} catch (IOException e) {
			throw new IllegalArgumentException("표 자료를 읽지 못했습니다.");
		}
		if (sheets == null || sheets.isEmpty() || sheets.size() > 20) throw new IllegalArgumentException("시트가 없습니다.");
		try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream bo = new ByteArrayOutputStream()) {
			short fmt = wb.createDataFormat().getFormat("#,##0");
			CellStyle head = wb.createCellStyle(), num = wb.createCellStyle(), txt = wb.createCellStyle(), sum = wb.createCellStyle(), title = wb.createCellStyle(), grp = wb.createCellStyle();
			Font bold = wb.createFont();
			bold.setBold(true);
			head.setFont(bold);
			head.setAlignment(HorizontalAlignment.CENTER);
			head.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
			head.setFillPattern(FillPatternType.SOLID_FOREGROUND);
			num.setDataFormat(fmt);
			sum.setDataFormat(fmt);
			sum.setFont(bold);
			sum.setBorderTop(BorderStyle.THIN);
			sum.setBorderBottom(BorderStyle.THIN);
			((XSSFCellStyle) sum).setFillForegroundColor(rgb("#e9ecef"));
			sum.setFillPattern(FillPatternType.SOLID_FOREGROUND);
			title.setFont(bold);
			// 묶음 머리줄: 진한 청록 바탕 + 흰 굵은 글씨(12/4 사용자: 연한 청록은 잘 안 보임)
			XSSFFont white = wb.createFont();
			white.setBold(true);
			white.setColor(rgb("#ffffff"));
			grp.setFont(white);
			((XSSFCellStyle) grp).setFillForegroundColor(rgb("#0b6e8a"));
			grp.setFillPattern(FillPatternType.SOLID_FOREGROUND);
			Map<String, CellStyle> looks = new java.util.HashMap<>();
			for (CellStyle s : new CellStyle[] { head, num, txt }) { s.setBorderBottom(BorderStyle.HAIR); s.setBorderRight(BorderStyle.HAIR); }
			java.util.Set<String> used = new java.util.HashSet<>();
			for (Map<String, Object> s : sheets) {
				String nm = safeName(str(s.get("name")), used);
				Sheet sh = wb.createSheet(nm);
				List<Object> h = (List<Object>) s.get("head");
				List<List<Object>> rows = (List<List<Object>>) s.get("rows");
				if (h == null || h.size() > MAX_COLS) throw new IllegalArgumentException("칸이 너무 많습니다.");
				if (rows == null) rows = new java.util.ArrayList<>();
				if (rows.size() > MAX_ROWS) throw new IllegalArgumentException("줄이 너무 많습니다.");
				int r = 0;
				if (!str(s.get("title")).isEmpty()) {
					Cell c = sh.createRow(r).createCell(0);
					c.setCellValue(str(s.get("title")));
					c.setCellStyle(title);
					r += 2;
				}
				int headRow = r;
				Row hr = sh.createRow(r++);
				int[] width = new int[h.size()];
				List<Object> headBg = (List<Object>) s.get("headBg"); // 칸 묶음(수당·공제·손익) 머리글 바탕
				for (int i = 0; i < h.size(); i++) {
					String hb = headBg != null && i < headBg.size() ? str(headBg.get(i)) : "";
					put(hr, i, str(h.get(i)), hb.isEmpty() ? head : look(wb, looks, head, hb, "", true));
					width[i] = len(str(h.get(i)));
				}
				List<Object> sumCols = (List<Object>) s.get("sum");
				Drawing<?> dr = null;
				int grpFrom = headRow + 1; // 지금 묶음의 첫 줄(0부터)
				for (Object ro : rows) {
					Row xr = sh.createRow(r++);
					if (ro instanceof Map) {
						Map<String, Object> m = (Map<String, Object>) ro;
						if (m.containsKey("grp")) {
							for (int i = 0; i < h.size(); i++) put(xr, i, i == 0 ? str(m.get("grp")) : "", grp);
							grpFrom = r;
						} else if (m.containsKey("sub")) {
							totals(xr, str(m.get("sub")), sumCols, h.size(), grpFrom, r - 2, sum);
						}
						continue;
					}
					List<Object> row = (List<Object>) ro;
					for (int i = 0; i < Math.min(row.size(), h.size()); i++) {
						Object v = row.get(i), note = null;
						Map<String, Object> o = v instanceof Map ? (Map<String, Object>) v : null;
						if (o != null) { note = o.get("n"); v = o.get("v"); }
						CellStyle base = v instanceof Number ? num : txt;
						if (o != null && (o.get("bg") != null || o.get("fg") != null || Boolean.TRUE.equals(o.get("b")))) base = look(wb, looks, base, str(o.get("bg")), str(o.get("fg")), Boolean.TRUE.equals(o.get("b")));
						if (v instanceof Number) put(xr, i, ((Number) v).doubleValue(), base);
						else put(xr, i, str(v), base);
						String fx = o == null ? "" : str(o.get("f"));
						if (fx.matches("[A-Z0-9#+\\-*/(),.:]+") && fx.length() < 2000) {
							xr.getCell(i).setCellFormula(fx.replace("#", String.valueOf(r)));
							// 수식만 넣으면 계산된 값이 비어, 「제한된 보기」처럼 엑셀이 다시 계산하지 않을 때 빈칸으로 보였다(12/4) — 화면 값을 계산 결과로 같이 넣는다
							if (v instanceof Number) xr.getCell(i).setCellValue(((Number) v).doubleValue());
						}
						width[i] = Math.max(width[i], v instanceof Number ? String.format("%,.0f", ((Number) v).doubleValue()).length() : len(str(v)));
						if (note != null && !str(note).isEmpty()) {
							if (dr == null) dr = sh.createDrawingPatriarch();
							ClientAnchor a = wb.getCreationHelper().createClientAnchor();
							a.setCol1(i + 1); a.setCol2(i + 4); a.setRow1(r - 1); a.setRow2(r + 2);
							Comment cm = dr.createCellComment(a);
							cm.setString(wb.getCreationHelper().createRichTextString(sysNote(str(note))));
							cm.setAuthor("시스템");
							xr.getCell(i).setCellComment(cm);
						}
					}
				}
				if (sumCols != null && !sumCols.isEmpty() && !rows.isEmpty()) totals(sh.createRow(r), "합계", sumCols, h.size(), headRow + 1, r - 1, sum);
				wb.setForceFormulaRecalculation(true);
				Object fz = s.get("freeze"); // 왼쪽 틀고정 칸 수(예: 성명까지)
				sh.createFreezePane(fz instanceof Number ? Math.max(0, Math.min(10, ((Number) fz).intValue())) : 0, headRow + 1);
				for (int i = 0; i < width.length; i++) sh.setColumnWidth(i, Math.min(60, Math.max(6, width[i] + 2)) * 256);
			}
			wb.write(bo);
			return bo.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** 소계·합계 줄: from~to 줄(0부터) 의 sum 칸을 SUBTOTAL(9) 로 */
	private static void totals(Row sr, String label, List<Object> sumCols, int cols, int from, int to, CellStyle sum) {
		for (int i = 0; i < cols; i++) put(sr, i, i == 0 ? label : "", sum);
		if (sumCols == null || to < from) return;
		for (Object o : sumCols) {
			int i = ((Number) o).intValue();
			if (i <= 0 || i >= cols) continue;
			String col = CellReference.convertNumToColString(i);
			Cell c = sr.createCell(i);
			c.setCellFormula("SUBTOTAL(9," + col + (from + 1) + ":" + col + (to + 1) + ")");
			c.setCellValue(subtotal(sr.getSheet(), i, from, to)); // 계산 결과도 같이(제한된 보기에서 빈칸이던 것)
			c.setCellStyle(sum);
		}
	}

	/** SUBTOTAL(9) 과 같은 합: 숫자 칸만, 안쪽 소계(SUBTOTAL 수식) 칸은 뺀다 */
	private static double subtotal(Sheet sh, int col, int from, int to) {
		double s = 0;
		for (int r = from; r <= to; r++) {
			Row row = sh.getRow(r);
			Cell c = row == null ? null : row.getCell(col);
			if (c == null) continue;
			boolean f = c.getCellTypeEnum() == CellType.FORMULA; // POI 3.17: Enum 이름의 메서드
			if (f && c.getCellFormula().startsWith("SUBTOTAL")) continue;
			if (f ? c.getCachedFormulaResultTypeEnum() == CellType.NUMERIC : c.getCellTypeEnum() == CellType.NUMERIC) s += c.getNumericCellValue();
		}
		return s;
	}

	/** 화면 강조 색·굵게를 입힌 칸 모양(같은 조합은 하나만 만든다, 엑셀 칸 모양 수 제한) */
	private static CellStyle look(XSSFWorkbook wb, Map<String, CellStyle> cache, CellStyle base, String bg, String fg, boolean b) {
		String k = base.getIndex() + "|" + bg + "|" + fg + "|" + b;
		CellStyle st = cache.get(k);
		if (st != null || cache.size() > 3000) return st != null ? st : base;
		XSSFCellStyle x = wb.createCellStyle();
		x.cloneStyleFrom(base);
		if (bg.matches("#[0-9a-fA-F]{6}")) { x.setFillForegroundColor(rgb(bg)); x.setFillPattern(FillPatternType.SOLID_FOREGROUND); }
		if (fg.matches("#[0-9a-fA-F]{6}") || b) {
			XSSFFont ft = wb.createFont();
			ft.setBold(b);
			if (fg.matches("#[0-9a-fA-F]{6}")) ft.setColor(rgb(fg));
			x.setFont(ft);
		}
		cache.put(k, x);
		return x;
	}

	private static XSSFColor rgb(String hex) {
		int v = Integer.parseInt(hex.substring(1), 16);
		return new XSSFColor(new java.awt.Color(v >> 16 & 255, v >> 8 & 255, v & 255));
	}

	private static void put(Row r, int i, String v, CellStyle s) {
		Cell c = r.createCell(i);
		c.setCellValue(v);
		c.setCellStyle(s);
	}

	private static void put(Row r, int i, double v, CellStyle s) {
		Cell c = r.createCell(i);
		c.setCellValue(v);
		c.setCellStyle(s);
	}

	/** 한글은 두 칸 너비로 센다(칸 너비 맞추기용) */
	private static int len(String s) {
		int n = 0;
		for (char ch : s.toCharArray()) n += ch > 0x2E80 ? 2 : 1;
		return Math.min(n, 60);
	}

	/** 엑셀 시트 이름 규칙: 31자, []:*?/\ 못 씀, 겹치면 번호 */
	static String safeName(String s, java.util.Set<String> used) {
		String n = s.replaceAll("[\\[\\]:*?/\\\\]", "_").trim();
		if (n.isEmpty()) n = "Sheet";
		if (n.length() > 28) n = n.substring(0, 28);
		String out = n;
		for (int k = 2; !used.add(out.toLowerCase()); k++) out = n + " " + k;
		return out;
	}

	/** 엑셀에서 깨지는 그림 글자(이모지 등 BMP 밖·이음 글자)는 뺀다 */
	private static String str(Object o) {
		return o == null ? "" : o.toString().replaceAll("[\\x{10000}-\\x{10FFFF}\\uFE0F\\u200D]", "").trim();
	}
}
