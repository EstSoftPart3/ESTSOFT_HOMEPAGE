package com.eep.bo.staff.service;

import java.awt.geom.Point2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.apache.pdfbox.contentstream.PDFGraphicsStreamEngine;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.graphics.image.PDImage;
import org.apache.pdfbox.util.Matrix;
import org.apache.pdfbox.util.Vector;

/**
 * PDF 로 저장한 이력카드의 SKILL INVENTORY 표를 읽는다. 결과는 StaffCareerWord.parse 와 같은 모양이다.
 * PDF 에는 표가 없고 선과 글자뿐이라, 글자마다 둘러싼 선으로 칸을 찾고 기간이 든 칸을 프로젝트 한 줄로 본다.
 * shortcut: 스캔(그림) PDF 와 선 없는 표는 못 읽어 빈 목록이 된다. 그런 파일이 많아지면 글자 인식을 붙인다.
 */
public final class StaffCareerPdf {

	private static final Pattern PRJ_HEAD = Pattern.compile("프로젝트|업무명");

	private StaffCareerPdf() {
	}

	public static List<Map<String, Object>> parse(byte[] pdf) throws IOException {
		List<Map<String, Object>> out = new ArrayList<>();
		try (PDDocument doc = PDDocument.load(pdf)) {
			List<Cell> cols = null; // 앞 쪽에서 읽은 머리글(표가 다음 쪽으로 이어지면 머리글이 없을 수 있다)
			String[] fields = null;
			for (PDPage page : doc.getPages()) {
				List<Cell> cells = new Reader(page).cells();
				for (Cell band : cells) {
					if (!StaffCareerWord.PERIOD.matcher(band.text().replace('\n', ' ')).find()) continue;
					List<Cell> head = head(cells, band);
					if (head != null) {
						String[] labels = new String[head.size()];
						for (int i = 0; i < labels.length; i++) labels[i] = head.get(i).text();
						String[] f = StaffCareerWord.headFields(Collections.singletonList(labels));
						if (f != null) {
							fields = f;
							cols = head;
						}
					}
					if (fields == null || !"PERIOD".equals(field(fields, cols, band))) continue;
					String[] row = new String[fields.length];
					for (int i = 0; i < row.length; i++) {
						Cell c = at(cells, cols.get(i).midX(), band.midY());
						row[i] = c == null ? "" : c.text();
					}
					Map<String, Object> r = StaffCareerWord.parseRow(row, fields);
					if (r != null) out.add(r);
				}
			}
		}
		return out;
	}

	/** 기간 칸 위쪽에서 가장 가까운 「프로젝트」 머리글 칸을 찾아, 그 높이 안에서 맨 아래 칸들을 왼쪽부터 돌려준다 */
	private static List<Cell> head(List<Cell> cells, Cell band) {
		Cell prj = null;
		for (Cell c : cells) {
			String label = c.text().replaceAll("\\s+", "");
			if (c.bottom >= band.top - 2 && label.length() <= 12 && PRJ_HEAD.matcher(label).find() && (prj == null || c.bottom < prj.bottom)) prj = c;
		}
		if (prj == null) return null;
		List<Cell> out = new ArrayList<>();
		for (Cell c : cells) {
			if (c.midY() < prj.bottom || c.midY() > prj.top) continue;
			boolean leaf = true;
			for (Cell o : cells) if (o != c && o.midY() >= prj.bottom && o.midY() < c.bottom && o.midX() > c.left && o.midX() < c.right) leaf = false;
			if (leaf) out.add(c);
		}
		out.sort((a, b) -> Float.compare(a.left, b.left));
		return out;
	}

	private static String field(String[] fields, List<Cell> cols, Cell c) {
		for (int i = 0; i < fields.length; i++) if (cols.get(i).midX() > c.left && cols.get(i).midX() < c.right) return fields[i];
		return "";
	}

	private static Cell at(List<Cell> cells, float x, float y) {
		for (Cell c : cells) if (c.has(x, y)) return c;
		return null;
	}

	private static class Glyph {
		float x, y, w, size;
		String s;
	}

	private static class Cell {
		float left, right, bottom, top;
		final List<Glyph> glyphs = new ArrayList<>();
		private String text;

		float midX() { return (left + right) / 2; }
		float midY() { return (bottom + top) / 2; }
		boolean has(float x, float y) { return x > left && x < right && y > bottom && y < top; }

		/** 칸이 좁아 저절로 넘어간 줄은 잇고, 일부러 바꾼 줄은 줄바꿈으로 남긴다(여러 값을 나누는 기준) */
		String text() {
			if (text != null) return text;
			List<List<Glyph>> lines = new ArrayList<>();
			List<Glyph> all = new ArrayList<>(glyphs);
			all.sort((a, b) -> Float.compare(b.y, a.y));
			for (Glyph g : all) {
				List<Glyph> last = lines.isEmpty() ? null : lines.get(lines.size() - 1);
				if (last == null || Math.abs(last.get(0).y - g.y) > g.size * 0.5f) lines.add(last = new ArrayList<>());
				last.add(g);
			}
			StringBuilder b = new StringBuilder();
			float end = 0;
			for (List<Glyph> line : lines) {
				line.sort((a, c) -> Float.compare(a.x, c.x));
				StringBuilder t = new StringBuilder();
				Glyph prev = null;
				float first = 0; // 첫 낱말 너비
				boolean word = true;
				for (Glyph g : line) {
					if (prev != null && g.x - prev.x - prev.w > g.size * 0.2f && t.charAt(t.length() - 1) != ' ') t.append(' ');
					t.append(g.s);
					word = word && t.indexOf(" ") < 0;
					if (word) first = g.x + g.w - line.get(0).x;
					prev = g;
				}
				if (b.length() > 0) {
					char a = b.charAt(b.length() - 1), c = t.charAt(0);
					boolean latin = /* 영문은 빈칸에서 넘어가므로, 자리가 남았는데 바뀐 줄은 다른 값이다 */ a < 128 && c < 128 && Character.isLetterOrDigit(a) && Character.isLetterOrDigit(c);
					if (right - end > (latin ? prev.size * 1.2f : first + prev.size * 0.8f)) b.append('\n');
				}
				b.append(t);
				end = prev.x + prev.w;
			}
			return text = b.toString().trim();
		}
	}

	/** 한 쪽의 가로·세로 선과 글자를 모은다 */
	private static class Reader extends PDFGraphicsStreamEngine {
		private final List<float[]> hs = new ArrayList<>(), vs = new ArrayList<>(); // {위치, 시작, 끝}
		private final List<Glyph> glyphs = new ArrayList<>();
		private List<List<Point2D>> path = new ArrayList<>();
		private final int rot;
		private final float w, h;

		Reader(PDPage page) {
			super(page);
			rot = page.getRotation();
			w = page.getMediaBox().getWidth();
			h = page.getMediaBox().getHeight();
		}

		List<Cell> cells() throws IOException {
			processPage(getPage());
			List<Cell> out = new ArrayList<>();
			for (Glyph g : glyphs) {
				float x = g.x + g.w / 2, y = g.y + g.size * 0.3f;
				Cell c = at(out, x, y);
				if (c == null) {
					float[] lr = around(vs, x, y), bt = around(hs, y, x);
					if (lr == null || bt == null) continue; // 표 밖 글자
					c = new Cell();
					c.left = lr[0];
					c.right = lr[1];
					c.bottom = bt[0];
					c.top = bt[1];
					out.add(c);
				}
				c.glyphs.add(g);
			}
			return out;
		}

		/** at 양쪽에서 가장 가까운 선. cross 를 지나는 선만 본다 */
		private static float[] around(List<float[]> lines, float at, float cross) {
			float a = Float.NEGATIVE_INFINITY, b = Float.POSITIVE_INFINITY;
			for (float[] l : lines) {
				if (l[1] - 1 > cross || l[2] + 1 < cross) continue;
				if (l[0] <= at && l[0] > a) a = l[0];
				if (l[0] > at && l[0] < b) b = l[0];
			}
			return Float.isInfinite(a) || Float.isInfinite(b) ? null : new float[] { a, b };
		}

		/** 돌려 저장한 쪽은 보이는 방향으로 맞춘다 */
		private Point2D see(double x, double y) {
			return rot == 90 ? new Point2D.Double(y, w - x) : rot == 270 ? new Point2D.Double(h - y, x) : rot == 180 ? new Point2D.Double(w - x, h - y) : new Point2D.Double(x, y);
		}

		private void line(double x1, double y1, double x2, double y2) {
			double dx = Math.abs(x1 - x2), dy = Math.abs(y1 - y2);
			if (dy <= 3 && dx > 3) hs.add(new float[] { (float) (y1 + y2) / 2, (float) Math.min(x1, x2), (float) Math.max(x1, x2) });
			else if (dx <= 3 && dy > 3) vs.add(new float[] { (float) (x1 + x2) / 2, (float) Math.min(y1, y2), (float) Math.max(y1, y2) });
		}

		@Override
		protected void showGlyph(Matrix m, PDFont font, int code, String unicode, Vector d) throws IOException {
			if (unicode == null || unicode.isEmpty()) return;
			Point2D a = see(m.getTranslateX(), m.getTranslateY());
			Point2D.Float e = m.transformPoint(d.getX(), 0);
			Point2D b = see(e.x, e.y);
			Glyph g = new Glyph();
			g.x = (float) Math.min(a.getX(), b.getX());
			g.y = (float) a.getY();
			g.w = (float) Math.abs(b.getX() - a.getX());
			g.size = Math.max(1, Math.abs(m.getScalingFactorY()));
			g.s = unicode;
			if (!unicode.trim().isEmpty() || !glyphs.isEmpty()) glyphs.add(g);
		}

		@Override
		public void appendRectangle(Point2D p0, Point2D p1, Point2D p2, Point2D p3) {
			path.add(new ArrayList<>(Arrays.asList(p0, p1, p2, p3, p0)));
		}

		@Override
		public void moveTo(float x, float y) {
			path.add(new ArrayList<>(Collections.singletonList(new Point2D.Float(x, y))));
		}

		@Override
		public void lineTo(float x, float y) {
			if (path.isEmpty()) moveTo(x, y);
			else path.get(path.size() - 1).add(new Point2D.Float(x, y));
		}

		@Override
		public void curveTo(float x1, float y1, float x2, float y2, float x3, float y3) {
			lineTo(x3, y3);
		}

		@Override
		public Point2D getCurrentPoint() {
			if (path.isEmpty()) return new Point2D.Float();
			List<Point2D> p = path.get(path.size() - 1);
			return p.get(p.size() - 1);
		}

		@Override
		public void closePath() {
			if (!path.isEmpty()) path.get(path.size() - 1).add(path.get(path.size() - 1).get(0));
		}

		@Override
		public void endPath() {
			path = new ArrayList<>();
		}

		@Override
		public void strokePath() {
			for (List<Point2D> p : path) {
				for (int i = 1; i < p.size(); i++) {
					Point2D a = see(p.get(i - 1).getX(), p.get(i - 1).getY()), b = see(p.get(i).getX(), p.get(i).getY());
					line(a.getX(), a.getY(), b.getX(), b.getY());
				}
			}
			endPath();
		}

		/** 워드는 표 선을 가는 네모로 칠해 그린다. 두꺼운 네모(배경색)는 선이 아니라 line 이 거른다 */
		@Override
		public void fillPath(int rule) {
			for (List<Point2D> p : path) {
				double x1 = Double.MAX_VALUE, y1 = Double.MAX_VALUE, x2 = -Double.MAX_VALUE, y2 = -Double.MAX_VALUE;
				for (Point2D q : p) {
					Point2D s = see(q.getX(), q.getY());
					x1 = Math.min(x1, s.getX());
					x2 = Math.max(x2, s.getX());
					y1 = Math.min(y1, s.getY());
					y2 = Math.max(y2, s.getY());
				}
				line(x1, y1, x2, y2);
			}
			endPath();
		}

		@Override
		public void fillAndStrokePath(int rule) {
			strokePath();
		}

		@Override
		public void drawImage(PDImage image) {
		}

		@Override
		public void clip(int rule) {
		}

		@Override
		public void shadingFill(COSName name) {
		}
	}
}
