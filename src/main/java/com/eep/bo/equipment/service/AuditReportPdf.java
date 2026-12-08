package com.eep.bo.equipment.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

/**
 * 전수조사 보고서 A4 PDF. 화면(audit_list.jsp reportModel)이 만든 모델을 그대로 그린다. DB 를 쓰지 않는다.
 * model: title, meta[글], cards[[이름, 값, 이상?]], sections[{title, head[], rows[칸[] 또는 {sum, cells}], left[왼쪽 정렬 칸], widths[]}], foot[글]
 * 칸은 글자 또는 {t, bad, muted}
 */
public final class AuditReportPdf {

	private static final float W = PDRectangle.A4.getWidth(), H = PDRectangle.A4.getHeight(), LEFT = 50, RIGHT = W - 50, BOTTOM = 50, CELL = 10;
	private static final Color LINE = new Color(213, 219, 224), HEAD = new Color(243, 246, 248), BAD = new Color(185, 28, 28), MUTED = new Color(136, 136, 136), BAR = new Color(11, 110, 138);

	private final PDDocument doc;
	private final PDFont reg, bold;
	private PDPageContentStream c;
	private float y;

	private AuditReportPdf(PDDocument doc, PDFont reg, PDFont bold) {
		this.doc = doc;
		this.reg = reg;
		this.bold = bold;
	}

	public static byte[] build(Map<String, Object> m) throws IOException {
		try (PDDocument doc = new PDDocument(); InputStream r = font("NanumGothic-Regular.ttf"); InputStream b = font("NanumGothic-Bold.ttf")) {
			AuditReportPdf p = new AuditReportPdf(doc, PDType0Font.load(doc, r), PDType0Font.load(doc, b));
			try {
				p.page();
				p.draw(m);
			} finally {
				if (p.c != null) p.c.close();
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			doc.save(out);
			return out.toByteArray();
		}
	}

	private void page() throws IOException {
		if (c != null) c.close();
		PDPage pg = new PDPage(PDRectangle.A4);
		doc.addPage(pg);
		c = new PDPageContentStream(doc, pg);
		y = H - 50;
	}

	private void need(float h) throws IOException {
		if (y - h < BOTTOM) page();
	}

	@SuppressWarnings("unchecked")
	private void draw(Map<String, Object> m) throws IOException {
		// 제목 · 정보 줄 · 굵은 밑줄
		center(bold, 18, str(m.get("title")), y - 18);
		y -= 36;
		center(reg, 9.5f, String.join("    ", strs(m.get("meta"))), y - 10);
		y -= 18;
		c.setLineWidth(1.5f);
		line(LEFT, y, RIGHT, y, Color.BLACK);
		c.setLineWidth(0.6f);
		y -= 16;
		// 요약 카드
		List<Object> cards = list(m.get("cards"));
		if (!cards.isEmpty()) {
			float gap = 8, cw = (RIGHT - LEFT - gap * (cards.size() - 1)) / cards.size(), ch = 46;
			need(ch);
			for (int i = 0; i < cards.size(); i++) {
				List<Object> cd = list(cards.get(i));
				float x = LEFT + i * (cw + gap);
				rect(x, y - ch, cw, ch, null, LINE);
				centerIn(reg, 9, str(cd.get(0)), x, cw, y - 15, MUTED);
				centerIn(bold, 16, str(cd.size() > 1 ? cd.get(1) : ""), x, cw, y - 36, cd.size() > 2 && Boolean.TRUE.equals(cd.get(2)) ? BAD : Color.BLACK);
			}
			y -= ch + 6;
		}
		for (Object so : list(m.get("sections"))) section((Map<String, Object>) so);
		y -= 6;
		for (String f : strs(m.get("foot"))) {
			for (String ln : wrap(reg, 9, f, RIGHT - LEFT)) {
				need(13);
				text(reg, 9, ln, LEFT, y - 9, MUTED);
				y -= 13;
			}
		}
	}

	@SuppressWarnings("unchecked")
	private void section(Map<String, Object> s) throws IOException {
		List<String> head = strs(s.get("head"));
		int n = head.size();
		if (n == 0) return;
		float[] w = widths(list(s.get("widths")), n);
		List<Object> left = list(s.get("left"));
		need(22 + 20 + 20); // 제목·머리·첫 줄은 같은 쪽에
		y -= 12;
		rect(LEFT, y - 14, 3, 14, BAR, null);
		text(bold, 11.5f, str(s.get("title")), LEFT + 9, y - 11.5f, Color.BLACK);
		y -= 20;
		row(head.toArray(new Object[0]), w, true, false, Collections.emptyList());
		for (Object ro : list(s.get("rows"))) {
			boolean sum = ro instanceof Map && Boolean.TRUE.equals(((Map<String, Object>) ro).get("sum"));
			List<Object> cells = ro instanceof Map ? list(((Map<String, Object>) ro).get("cells")) : list(ro);
			row(cells.toArray(), w, false, sum, left);
		}
	}

	@SuppressWarnings("unchecked")
	private void row(Object[] cells, float[] w, boolean head, boolean sum, List<Object> left) throws IOException {
		PDFont f = head || sum ? bold : reg;
		List<List<String>> lines = new ArrayList<>();
		int max = 1;
		for (int i = 0; i < w.length; i++) {
			List<String> ls = wrap(f, CELL, i < cells.length ? cellText(cells[i]) : "", w[i] - 10);
			lines.add(ls);
			max = Math.max(max, ls.size());
		}
		float h = max * 13 + 8;
		if (y - h < BOTTOM) page();
		float x = LEFT;
		for (int i = 0; i < w.length; i++) {
			Object cell = i < cells.length ? cells[i] : "";
			Map<String, Object> o = cell instanceof Map ? (Map<String, Object>) cell : null;
			Color fg = o != null && Boolean.TRUE.equals(o.get("bad")) ? BAD : o != null && Boolean.TRUE.equals(o.get("muted")) ? MUTED : Color.BLACK;
			rect(x, y - h, w[i], h, head || sum ? HEAD : null, LINE);
			boolean l = !head && (left.contains(i) || left.contains((long) i));
			for (int k = 0; k < lines.get(i).size(); k++) {
				String t = lines.get(i).get(k);
				float ty = y - 4 - CELL - k * 13;
				PDFont cf = o != null && Boolean.TRUE.equals(o.get("bad")) ? bold : f;
				if (l) text(cf, CELL, t, x + 5, ty, fg);
				else centerIn(cf, CELL, t, x, w[i], ty, fg);
			}
			x += w[i];
		}
		y -= h;
	}

	private float[] widths(List<Object> ws, int n) {
		float[] w = new float[n];
		float total = 0;
		for (int i = 0; i < n; i++) {
			w[i] = i < ws.size() && ws.get(i) instanceof Number ? ((Number) ws.get(i)).floatValue() : 1;
			total += w[i];
		}
		for (int i = 0; i < n; i++) w[i] = w[i] / total * (RIGHT - LEFT);
		return w;
	}

	@SuppressWarnings("unchecked")
	private static String cellText(Object c) {
		return c instanceof Map ? str(((Map<String, Object>) c).get("t")) : str(c);
	}

	private List<String> wrap(PDFont f, float size, String s, float width) throws IOException {
		List<String> out = new ArrayList<>();
		StringBuilder cur = new StringBuilder();
		String t = safe(f, s);
		for (int i = 0; i < t.length(); ) {
			int cp = t.codePointAt(i);
			String ch = new String(Character.toChars(cp));
			if (cur.length() > 0 && f.getStringWidth(cur + ch) / 1000 * size > width) {
				out.add(cur.toString());
				cur.setLength(0);
			}
			cur.append(ch);
			i += Character.charCount(cp);
		}
		out.add(cur.toString());
		return out;
	}

	private void rect(float x, float yy, float w, float h, Color fill, Color stroke) throws IOException {
		if (fill != null) {
			c.setNonStrokingColor(fill);
			c.addRect(x, yy, w, h);
			c.fill();
		}
		if (stroke != null) {
			c.setStrokingColor(stroke);
			c.addRect(x, yy, w, h);
			c.stroke();
		}
	}

	private void line(float x1, float y1, float x2, float y2, Color col) throws IOException {
		c.setStrokingColor(col);
		c.moveTo(x1, y1);
		c.lineTo(x2, y2);
		c.stroke();
	}

	private void text(PDFont f, float size, String s, float x, float yy, Color col) throws IOException {
		c.setNonStrokingColor(col);
		c.beginText();
		c.setFont(f, size);
		c.newLineAtOffset(x, yy);
		c.showText(safe(f, s));
		c.endText();
	}

	private void center(PDFont f, float size, String s, float yy) throws IOException {
		centerIn(f, size, s, 0, W, yy, Color.BLACK);
	}

	private void centerIn(PDFont f, float size, String s, float x, float w, float yy, Color col) throws IOException {
		String t = safe(f, s);
		text(f, size, t, x + (w - f.getStringWidth(t) / 1000 * size) / 2, yy, col);
	}

	/** 글꼴에 없는 글자(이모지 등)는 PDF 생성을 실패시키므로 ? 로 바꾼다 */
	private static String safe(PDFont f, String s) {
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < s.length(); ) {
			int cp = s.codePointAt(i);
			String ch = new String(Character.toChars(cp));
			try {
				f.encode(ch);
				out.append(ch);
			} catch (IOException | IllegalArgumentException e) {
				out.append('?');
			}
			i += Character.charCount(cp);
		}
		return out.toString().replace("\r", "").replace("\n", " ").replace("\t", " ");
	}

	@SuppressWarnings("unchecked")
	private static List<Object> list(Object o) {
		return o instanceof List ? (List<Object>) o : Collections.emptyList();
	}

	private static List<String> strs(Object o) {
		List<String> out = new ArrayList<>();
		for (Object x : list(o)) out.add(str(x));
		return out;
	}

	private static String str(Object o) {
		return o == null ? "" : String.valueOf(o);
	}

	private static InputStream font(String name) {
		InputStream in = AuditReportPdf.class.getClassLoader().getResourceAsStream("fonts/" + name);
		if (in == null) throw new IllegalStateException("글꼴 파일이 없습니다: fonts/" + name);
		return in;
	}
}
