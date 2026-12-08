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
 * 전수조사 보고서 A4 PDF. 내용은 화면(audit_list.jsp reportModel)이 만든 모델 그대로, 모양은 PDF 만 따로(12/8 사용자: 보고서 형식에 얽매이지 않게).
 * 색 머리띠 · 요약 카드 · 종류별 막대 · 줄무늬 표(쪽이 넘어가면 머리 다시) · 쪽 번호. DB 를 쓰지 않는다.
 * model: title, meta[글], cards[[이름, 값, 이상?]], chart[[종류, 대여, 보관 정상, 보관 고장]], sections[{title, head[], rows[칸[] 또는 {sum, cells}], left[], widths[]}], foot[글]
 * 칸은 글자 또는 {t, bad, muted}
 */
public final class AuditReportPdf {

	private static final float W = PDRectangle.A4.getWidth(), H = PDRectangle.A4.getHeight(), LEFT = 42, RIGHT = W - 42, BOTTOM = 56, CELL = 9.5f;
	private static final Color TEAL = new Color(11, 110, 138), TEAL_LT = new Color(127, 196, 214), TEAL_BG = new Color(230, 242, 245), TILE = new Color(244, 248, 250),
			ZEBRA = new Color(247, 249, 250), LINE = new Color(222, 228, 232), BAD = new Color(185, 28, 28), BAD_LT = new Color(229, 115, 115), MUTED = new Color(130, 138, 145),
			INK = new Color(34, 40, 45), WHITE = Color.WHITE;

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
				p.c = null;
			}
			p.footers(str(m.get("title")));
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
		y = H - 48;
	}

	private boolean need(float h) throws IOException {
		if (y - h >= BOTTOM) return false;
		page();
		return true;
	}

	@SuppressWarnings("unchecked")
	private void draw(Map<String, Object> m) throws IOException {
		// 머리띠: 작은 꼬리표 · 제목 · 정보 줄
		rect(0, H - 92, W, 92, TEAL, null);
		text(bold, 8.5f, "ESTSOFT  ·  장비 전수조사", LEFT, H - 30, TEAL_LT);
		text(bold, 20, str(m.get("title")), LEFT, H - 58, WHITE);
		text(reg, 9.5f, String.join("   |   ", strs(m.get("meta"))), LEFT, H - 78, new Color(214, 236, 242));
		y = H - 112;
		cards(list(m.get("cards")));
		chart(list(m.get("chart")));
		for (Object so : list(m.get("sections"))) section((Map<String, Object>) so);
		y -= 8;
		for (String f : strs(m.get("foot"))) {
			for (String ln : wrap(reg, 8.5f, f, RIGHT - LEFT)) {
				need(12);
				text(reg, 8.5f, ln, LEFT, y - 9, MUTED);
				y -= 12;
			}
		}
	}

	/** 요약 카드: 연한 바탕 · 왼쪽 색 띠 · 큰 숫자(이상이면 빨강) */
	private void cards(List<Object> cards) throws IOException {
		if (cards.isEmpty()) return;
		float gap = 10, cw = (RIGHT - LEFT - gap * (cards.size() - 1)) / cards.size(), ch = 54;
		need(ch);
		for (int i = 0; i < cards.size(); i++) {
			List<Object> cd = list(cards.get(i));
			boolean bad = cd.size() > 2 && Boolean.TRUE.equals(cd.get(2));
			float x = LEFT + i * (cw + gap);
			rect(x, y - ch, cw, ch, bad ? new Color(253, 236, 236) : TILE, null);
			rect(x, y - ch, 4, ch, bad ? BAD : TEAL, null);
			text(reg, 9, str(cd.get(0)), x + 14, y - 17, MUTED);
			String v = str(cd.size() > 1 ? cd.get(1) : "");
			text(bold, 21, v, x + 14, y - 43, bad ? BAD : INK);
			text(reg, 9, "대", x + 14 + bold.getStringWidth(safe(bold, v)) / 1000 * 21 + 3, y - 43, MUTED);
		}
		y -= ch + 10;
	}

	/** 종류별 막대: 대여(진한 청록) · 보관 정상(연한 청록) · 보관 고장(빨강), 길이는 가장 많은 종류 기준 */
	private void chart(List<Object> rows) throws IOException {
		if (rows.isEmpty()) return;
		float rowH = 17, nameW = 62, numW = 150, barW = RIGHT - LEFT - nameW - numW;
		need(26 + 16 + rowH * rows.size());
		title("종류별 구성");
		// 범례
		float lx = RIGHT;
		String[][] legend = { { "보관 고장", "" }, { "보관 정상", "" }, { "대여", "" } };
		Color[] lc = { BAD_LT, TEAL_LT, TEAL };
		for (int i = 0; i < legend.length; i++) {
			float tw = reg.getStringWidth(legend[i][0]) / 1000 * 8.5f;
			lx -= tw;
			text(reg, 8.5f, legend[i][0], lx, y + 13, MUTED);
			lx -= 12;
			rect(lx, y + 12, 8, 8, lc[i], null);
			lx -= 12;
		}
		int max = 1;
		for (Object o : rows) {
			List<Object> r = list(o);
			max = Math.max(max, num(r, 1) + num(r, 2) + num(r, 3));
		}
		y -= 4;
		for (Object o : rows) {
			List<Object> r = list(o);
			int rent = num(r, 1), ok = num(r, 2), bad = num(r, 3), tot = rent + ok + bad;
			text(bold, 9.5f, str(r.get(0)), LEFT, y - 12, INK);
			float x = LEFT + nameW;
			rect(x, y - 14, barW, 11, ZEBRA, null);
			int[] v = { rent, ok, bad };
			Color[] col = { TEAL, TEAL_LT, BAD_LT };
			for (int i = 0; i < 3; i++) {
				float w = barW * v[i] / max;
				if (w > 0) rect(x, y - 14, w, 11, col[i], null);
				x += w;
			}
			String s = tot + "대  ·  대여 " + rent + "  ·  보관 " + (ok + bad) + (bad > 0 ? " (고장 " + bad + ")" : "");
			text(reg, 8.5f, s, LEFT + nameW + barW + 10, y - 12, bad > 0 ? BAD : MUTED);
			y -= rowH;
		}
		y -= 6;
	}

	private void title(String t) throws IOException {
		y -= 14;
		rect(LEFT, y - 12, 8, 8, TEAL, null);
		text(bold, 12, t, LEFT + 14, y - 11.5f, INK);
		y -= 22;
	}

	@SuppressWarnings("unchecked")
	private void section(Map<String, Object> s) throws IOException {
		List<String> head = strs(s.get("head"));
		int n = head.size();
		if (n == 0) return;
		float[] w = widths(list(s.get("widths")), n);
		List<Object> left = list(s.get("left"));
		need(36 + 22 + 22); // 제목·머리·첫 줄은 같은 쪽에
		title(str(s.get("title")));
		Object[] h = head.toArray(new Object[0]);
		row(h, w, 1, false, left, false);
		int i = 0;
		for (Object ro : list(s.get("rows"))) {
			boolean sum = ro instanceof Map && Boolean.TRUE.equals(((Map<String, Object>) ro).get("sum"));
			List<Object> cells = ro instanceof Map ? list(((Map<String, Object>) ro).get("cells")) : list(ro);
			if (row(cells.toArray(), w, 0, sum, left, i++ % 2 == 1)) {
				// 쪽이 넘어갔으면 머리를 다시 그리고 그 줄을 다시 그린다
				row(h, w, 1, false, left, false);
				row(cells.toArray(), w, 0, sum, left, false);
			}
		}
	}

	/** 한 줄. head=1 이면 머리(청록 바탕 흰 글). 쪽이 모자라면 아무것도 안 그리고 새 쪽을 연 뒤 true */
	@SuppressWarnings("unchecked")
	private boolean row(Object[] cells, float[] w, int head, boolean sum, List<Object> left, boolean zebra) throws IOException {
		boolean hd = head == 1;
		PDFont f = hd || sum ? bold : reg;
		List<List<String>> lines = new ArrayList<>();
		int max = 1;
		for (int i = 0; i < w.length; i++) {
			List<String> ls = wrap(f, CELL, i < cells.length ? cellText(cells[i]) : "", w[i] - 12);
			lines.add(ls);
			max = Math.max(max, ls.size());
		}
		float h = max * 12.5f + 10;
		if (!hd && y - h < BOTTOM) {
			page();
			return true;
		}
		Color fill = hd ? TEAL : sum ? TEAL_BG : zebra ? ZEBRA : null;
		if (fill != null) rect(LEFT, y - h, RIGHT - LEFT, h, fill, null);
		if (!hd) line(LEFT, y - h, RIGHT, y - h, sum ? TEAL_LT : LINE);
		float x = LEFT;
		for (int i = 0; i < w.length; i++) {
			Object cell = i < cells.length ? cells[i] : "";
			Map<String, Object> o = cell instanceof Map ? (Map<String, Object>) cell : null;
			boolean bad = o != null && Boolean.TRUE.equals(o.get("bad")), muted = o != null && Boolean.TRUE.equals(o.get("muted"));
			Color fg = hd ? WHITE : bad ? BAD : muted ? MUTED : INK;
			boolean l = !hd && (left.contains(i) || left.contains((long) i));
			PDFont cf = bad ? bold : f;
			for (int k = 0; k < lines.get(i).size(); k++) {
				String t = lines.get(i).get(k);
				float ty = y - 5 - CELL - k * 12.5f;
				if (l) text(cf, CELL, t, x + 6, ty, fg);
				else centerIn(cf, CELL, t, x, w[i], ty, fg);
			}
			x += w[i];
		}
		y -= h;
		return false;
	}

	/** 모든 쪽 아래: 가는 줄 · 제목 · 쪽 번호 */
	private void footers(String title) throws IOException {
		int n = doc.getNumberOfPages();
		for (int i = 0; i < n; i++) {
			try (PDPageContentStream fc = new PDPageContentStream(doc, doc.getPage(i), PDPageContentStream.AppendMode.APPEND, true, true)) {
				c = fc;
				line(LEFT, 36, RIGHT, 36, LINE);
				text(reg, 8, title, LEFT, 24, MUTED);
				String pg = (i + 1) + " / " + n;
				text(reg, 8, pg, RIGHT - reg.getStringWidth(pg) / 1000 * 8, 24, MUTED);
			}
		}
		c = null;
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

	private static int num(List<Object> r, int i) {
		Object o = i < r.size() ? r.get(i) : null;
		if (o instanceof Number) return ((Number) o).intValue();
		try {
			return Integer.parseInt(str(o).trim());
		} catch (NumberFormatException e) {
			return 0;
		}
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
		c.setLineWidth(0.6f);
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
