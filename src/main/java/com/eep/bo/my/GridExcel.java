package com.eep.bo.my;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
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
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 화면이 보낸 표(시트 여러 장)를 엑셀로. 엑셀 기준 화면의 「⬇ 엑셀」 공통(서버 양식이 따로 없는 화면).
 * 입력 JSON: [{ name: 시트 이름, title: 맨 위 제목(없어도 됨), head: [머리글], rows: [[값]], sum: [합계 낼 칸 번호] }]
 * 숫자(JSON number)는 숫자 칸(천 단위 쉼표), 글자는 글자 칸이라 = 로 시작해도 수식으로 실행되지 않는다. 합계 줄만 SUM 수식.
 */
public final class GridExcel {

	private static final int MAX_ROWS = 20000, MAX_COLS = 200;

	private GridExcel() {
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
			CellStyle head = wb.createCellStyle(), num = wb.createCellStyle(), txt = wb.createCellStyle(), sum = wb.createCellStyle(), title = wb.createCellStyle();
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
			title.setFont(bold);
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
				for (int i = 0; i < h.size(); i++) {
					put(hr, i, str(h.get(i)), head);
					width[i] = len(str(h.get(i)));
				}
				for (List<Object> row : rows) {
					Row xr = sh.createRow(r++);
					for (int i = 0; i < Math.min(row.size(), h.size()); i++) {
						Object v = row.get(i);
						if (v instanceof Number) put(xr, i, ((Number) v).doubleValue(), num);
						else put(xr, i, str(v), txt);
						width[i] = Math.max(width[i], v instanceof Number ? String.format("%,.0f", ((Number) v).doubleValue()).length() : len(str(v)));
					}
				}
				List<Object> sumCols = (List<Object>) s.get("sum");
				if (sumCols != null && !sumCols.isEmpty() && !rows.isEmpty()) {
					Row sr = sh.createRow(r);
					put(sr, 0, "합계", sum);
					for (Object o : sumCols) {
						int i = ((Number) o).intValue();
						if (i <= 0 || i >= h.size()) continue;
						String col = CellReference.convertNumToColString(i);
						Cell c = sr.createCell(i);
						c.setCellFormula("SUM(" + col + (headRow + 2) + ":" + col + r + ")");
						c.setCellStyle(sum);
					}
				}
				sh.createFreezePane(0, headRow + 1);
				for (int i = 0; i < width.length; i++) sh.setColumnWidth(i, Math.min(60, Math.max(6, width[i] + 2)) * 256);
			}
			wb.write(bo);
			return bo.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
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

	private static String str(Object o) {
		return o == null ? "" : o.toString();
	}
}
