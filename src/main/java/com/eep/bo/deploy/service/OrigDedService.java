package com.eep.bo.deploy.service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

/**
 * 원본 「직원 투입현황」 엑셀의 기준월 시트 공제 13칸(국민연금~지방소득정산)에 시스템 공제값 넣기(12/7 사용자).
 * 원본의 다른 데이터·수식·서식은 손대지 않는다: POI 로는 읽기만 하고(이름·투입일·머리글 찾기),
 * 쓰기는 xlsx(zip) 안의 그 시트 XML 에서 해당 칸의 값만 바꾼다. 다른 파일 조각은 바이트 그대로 옮긴다.
 * 수식이 든 칸은 바꾸지 않고 알려 준다. 열 때 수식이 새 값으로 다시 계산되게 workbook.xml 의 calcPr 에 fullCalcOnLoad 만 켠다.
 */
@Service
public class OrigDedService {

	public static final int N = 13; // 화면 엑셀 공제 칸 순서(XL_DED)와 같은 순서

	/** 시스템 줄: 이름, 투입일(yyyy-MM-dd), 공제 13개 */
	public static class SysRow {
		public String name, start;
		public long[] v;
		boolean used;
	}

	public static class Result {
		public String sheet;
		public List<Map<String, Object>> changes = new ArrayList<>(), unmatched = new ArrayList<>(), formulas = new ArrayList<>(), sysOnly = new ArrayList<>();
		public Map<String, Long> writes = new LinkedHashMap<>(); // A1 주소 → 값
		public Map<String, String> notes = new LinkedHashMap<>(); // A1 주소 → 시스템 메모(지금 → 넣은 값)
	}

	public Result plan(byte[] file, String ym, List<SysRow> sys) throws IOException {
		Result res = new Result();
		String yy = ym.substring(2, 4), mm = String.valueOf(Integer.parseInt(ym.substring(5, 7)));
		try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(file))) {
			Sheet s = null;
			for (int i = 0; i < wb.getNumberOfSheets(); i++) {
				String nm = wb.getSheetName(i).replace(" ", "");
				if (nm.startsWith(yy + "년" + mm + "월")) { s = wb.getSheetAt(i); res.sheet = wb.getSheetName(i); break; }
			}
			if (s == null) throw new IllegalArgumentException("「" + yy + "년" + mm + "월」로 시작하는 시트가 없습니다.");
			DataFormatter df = new DataFormatter();
			int nameCol = -1, startCol = -1, dedCol = -1, headRow = -1;
			for (int r = 0; r <= Math.min(20, s.getLastRowNum()); r++) {
				Row row = s.getRow(r);
				if (row == null) continue;
				for (Cell c : row) {
					String t = df.formatCellValue(c).replace(" ", "");
					if (t.equals("성명") && nameCol < 0) { nameCol = c.getColumnIndex(); headRow = Math.max(headRow, r); }
					if (t.equals("투입일") && startCol < 0) startCol = c.getColumnIndex();
					if (t.equals("국민연금") && dedCol < 0) { dedCol = c.getColumnIndex(); headRow = Math.max(headRow, r); }
				}
			}
			if (nameCol < 0 || startCol < 0 || dedCol < 0) throw com.eep.bo.feedback.FormReport.unread("공제 반영 원본 엑셀", "머리글(성명·투입일·국민연금)을 찾지 못했습니다.");
			for (int r = headRow + 1; r <= s.getLastRowNum(); r++) {
				Row row = s.getRow(r);
				if (row == null) continue;
				String name = text(df, row.getCell(nameCol)).trim();
				if (name.isEmpty()) continue;
				String start = date(df, row.getCell(startCol));
				SysRow hit = null;
				for (SysRow x : sys) if (!x.used && x.name.equals(name) && x.start.equals(start)) { hit = x; break; }
				if (hit == null) for (SysRow x : sys) if (!x.used && x.name.equals(name)) { hit = x; break; }
				if (hit == null) { res.unmatched.add(map("ROW", r + 1, "NAME", name, "START", start)); continue; }
				hit.used = true;
				for (int k = 0; k < N; k++) {
					Cell c = row.getCell(dedCol + k);
					String ref = new CellReference(r, dedCol + k, false, false).formatAsString(); // $ 없는 A1
					if (c != null && c.getCellTypeEnum() == CellType.FORMULA) {
						res.formulas.add(map("ROW", r + 1, "NAME", name, "COL", head(df, s, headRow, dedCol + k), "REF", ref));
						continue;
					}
					boolean blank = c == null || c.getCellTypeEnum() == CellType.BLANK || df.formatCellValue(c).trim().isEmpty();
					long old = blank ? 0 : num(df, c);
					long nv = hit.v[k];
					if (blank && nv == 0) continue; // 빈 칸은 0 이면 그대로 빈 칸
					if (!blank && old == nv) continue;
					res.writes.put(ref, nv);
					res.notes.put(ref, com.eep.bo.my.GridExcel.sysNote((blank ? "빈칸" : String.format("%,d", old)) + " → " + String.format("%,d", nv)));
					res.changes.add(map("ROW", r + 1, "NAME", name, "COL", head(df, s, headRow, dedCol + k), "OLD", blank ? null : old, "NEW", nv));
				}
			}
		}
		for (SysRow x : sys) {
			if (x.used) continue;
			boolean any = false;
			for (long v : x.v) any |= v != 0;
			if (any) res.sysOnly.add(map("NAME", x.name, "START", x.start));
		}
		return res;
	}

	/** plan 의 쓰기만 적용한 새 파일 */
	public byte[] apply(byte[] file, Result res) throws IOException {
		Map<String, byte[]> parts = new LinkedHashMap<>();
		try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(file))) {
			for (ZipEntry e; (e = zin.getNextEntry()) != null; ) parts.put(e.getName(), read(zin));
		}
		String sheetPath = sheetPath(parts, res.sheet);
		String xml = new String(parts.get(sheetPath), StandardCharsets.UTF_8);
		for (Map.Entry<String, Long> w : res.writes.entrySet()) xml = setCell(xml, w.getKey(), w.getValue());
		parts.put(sheetPath, xml.getBytes(StandardCharsets.UTF_8));
		if (!res.notes.isEmpty()) XlsxNotes.write(parts, sheetPath, res.notes);
		String wbx = new String(parts.get("xl/workbook.xml"), StandardCharsets.UTF_8);
		Matcher cp = Pattern.compile("<calcPr\\b[^>]*?/?>").matcher(wbx);
		if (cp.find()) {
			String tag = cp.group().replaceAll("\\sfullCalcOnLoad=\"[^\"]*\"", "");
			tag = tag.replaceFirst("<calcPr", "<calcPr fullCalcOnLoad=\"1\"");
			wbx = wbx.substring(0, cp.start()) + tag + wbx.substring(cp.end());
			parts.put("xl/workbook.xml", wbx.getBytes(StandardCharsets.UTF_8));
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream(file.length + 4096);
		try (ZipOutputStream zout = new ZipOutputStream(out)) {
			for (Map.Entry<String, byte[]> p : parts.entrySet()) {
				zout.putNextEntry(new ZipEntry(p.getKey()));
				zout.write(p.getValue());
				zout.closeEntry();
			}
		}
		return out.toByteArray();
	}

	/** 시트 이름 → xl/worksheets/sheetN.xml (workbook.xml 의 r:id → workbook.xml.rels 의 Target) */
	static String sheetPath(Map<String, byte[]> parts, String sheet) {
		String wb = new String(parts.get("xl/workbook.xml"), StandardCharsets.UTF_8), rels = new String(parts.get("xl/_rels/workbook.xml.rels"), StandardCharsets.UTF_8);
		Matcher m = Pattern.compile("<sheet\\b[^>]*>").matcher(wb);
		String rid = null;
		while (m.find()) {
			String tag = m.group();
			if (unesc(attr(tag, "name")).equals(sheet)) { rid = attr(tag, "r:id"); break; }
		}
		if (rid == null) throw new IllegalStateException("시트를 찾지 못했습니다.");
		Matcher r = Pattern.compile("<Relationship\\b[^>]*>").matcher(rels);
		while (r.find()) {
			if (rid.equals(attr(r.group(), "Id"))) {
				String t = attr(r.group(), "Target");
				return t.startsWith("/") ? t.substring(1) : "xl/" + t;
			}
		}
		throw new IllegalStateException("시트 파일을 찾지 못했습니다.");
	}

	/** 그 칸의 값만 바꾼다(스타일 s 등 속성은 그대로, 글자 형식 t 만 뺌). 칸이 없으면 그 줄의 열 순서 자리에 넣는다 */
	static String setCell(String xml, String ref, long v) {
		String rowNo = ref.replaceAll("[A-Z]", ""), val = "<v>" + v + "</v>";
		Matcher c = Pattern.compile("<c r=\"" + ref + "\"([^>]*?)(/>|>(.*?)</c>)", Pattern.DOTALL).matcher(xml);
		if (c.find()) {
			if (c.group(3) != null && c.group(3).contains("<f")) throw new IllegalStateException(ref + " 에 수식이 있습니다.");
			String attrs = c.group(1).replaceAll("\\s+t=\"[^\"]*\"", "").replaceAll("\\s*/$", "");
			return xml.substring(0, c.start()) + "<c r=\"" + ref + "\"" + attrs + ">" + val + "</c>" + xml.substring(c.end());
		}
		Matcher row = Pattern.compile("<row r=\"" + rowNo + "\"([^>]*?)(/>|>(.*?)</row>)", Pattern.DOTALL).matcher(xml);
		if (!row.find()) throw new IllegalStateException(rowNo + " 행을 찾지 못했습니다.");
		String cell = "<c r=\"" + ref + "\">" + val + "</c>";
		if (row.group(3) == null) return xml.substring(0, row.start()) + "<row r=\"" + rowNo + "\"" + row.group(1).replaceAll("\\s*/$", "") + ">" + cell + "</row>" + xml.substring(row.end());
		int want = CellReference.convertColStringToIndex(ref.replaceAll("\\d", ""));
		Matcher cs = Pattern.compile("<c r=\"([A-Z]+)" + rowNo + "\"").matcher(xml);
		cs.region(row.start(3), row.end(3));
		int at = row.end(3);
		while (cs.find()) if (CellReference.convertColStringToIndex(cs.group(1)) > want) { at = cs.start(); break; }
		return xml.substring(0, at) + cell + xml.substring(at);
	}

	static String attr(String tag, String name) {
		Matcher m = Pattern.compile("\\s" + Pattern.quote(name) + "=\"([^\"]*)\"").matcher(tag);
		return m.find() ? m.group(1) : null;
	}

	static String unesc(String s) {
		return s == null ? "" : s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&");
	}

	static byte[] read(ZipInputStream in) throws IOException {
		ByteArrayOutputStream b = new ByteArrayOutputStream();
		byte[] buf = new byte[8192];
		for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
		return b.toByteArray();
	}

	static String text(DataFormatter df, Cell c) { return c == null ? "" : df.formatCellValue(c); }

	static String date(DataFormatter df, Cell c) {
		if (c == null) return "";
		CellType t = c.getCellTypeEnum() == CellType.FORMULA ? c.getCachedFormulaResultTypeEnum() : c.getCellTypeEnum();
		if (t == CellType.NUMERIC && DateUtil.isCellDateFormatted(c)) return new java.text.SimpleDateFormat("yyyy-MM-dd").format(c.getDateCellValue());
		return df.formatCellValue(c).trim();
	}

	static long num(DataFormatter df, Cell c) {
		if (c.getCellTypeEnum() == CellType.NUMERIC) return Math.round(c.getNumericCellValue());
		String s = df.formatCellValue(c).replaceAll("[,원\\s]", "");
		try { return Math.round(Double.parseDouble(s)); } catch (NumberFormatException e) { return 0; }
	}

	static String head(DataFormatter df, Sheet s, int headRow, int col) {
		Row r = s.getRow(headRow);
		return r == null ? "" : text(df, r.getCell(col)).trim();
	}

	static Map<String, Object> map(Object... kv) {
		Map<String, Object> m = new LinkedHashMap<>();
		for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
		return m;
	}
}
