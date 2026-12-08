package com.eep.bo.equipment.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

/** 전수조사 보고 글을 A4 PDF 로. 화면에서 만든 글을 줄 그대로 찍고, 첫 줄은 굵게. DB 를 쓰지 않는다 */
public final class AuditReportPdf {

	private static final float LEFT = 56, WIDTH = PDRectangle.A4.getWidth() - 112, TOP = PDRectangle.A4.getHeight() - 60, BOTTOM = 56, SIZE = 11, LINE = 18;

	private AuditReportPdf() {
	}

	public static byte[] build(String text) throws IOException {
		try (PDDocument doc = new PDDocument(); InputStream r = font("NanumGothic-Regular.ttf"); InputStream b = font("NanumGothic-Bold.ttf")) {
			PDFont regular = PDType0Font.load(doc, r), bold = PDType0Font.load(doc, b);
			List<String[]> lines = new ArrayList<>(); // [글, 굵게]
			String[] src = String.valueOf(text).replace("\r", "").split("\n", -1);
			for (int i = 0; i < src.length; i++) {
				PDFont f = i == 0 ? bold : regular;
				for (String w : wrap(f, safe(f, src[i]))) lines.add(new String[] { w, i == 0 ? "B" : "" });
			}
			PDPageContentStream c = null;
			float y = 0;
			try {
				for (String[] ln : lines) {
					if (c == null || y < BOTTOM) {
						if (c != null) c.close();
						PDPage page = new PDPage(PDRectangle.A4);
						doc.addPage(page);
						c = new PDPageContentStream(doc, page);
						y = TOP;
					}
					if (!ln[0].isEmpty()) {
						c.beginText();
						c.setFont(ln[1].isEmpty() ? regular : bold, ln[1].isEmpty() ? SIZE : 14);
						c.newLineAtOffset(LEFT, y);
						c.showText(ln[0]);
						c.endText();
					}
					y -= ln[1].isEmpty() ? LINE : LINE + 8;
				}
				if (c == null) doc.addPage(new PDPage(PDRectangle.A4));
			} finally {
				if (c != null) c.close();
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			doc.save(out);
			return out.toByteArray();
		}
	}

	/** 폭을 넘으면 글자 단위로 다음 줄로 넘긴다(한글은 띄어쓰기가 드물어 글자 단위) */
	private static List<String> wrap(PDFont f, String s) throws IOException {
		List<String> out = new ArrayList<>();
		StringBuilder cur = new StringBuilder();
		for (int i = 0; i < s.length(); ) {
			int cp = s.codePointAt(i);
			String ch = new String(Character.toChars(cp));
			if (cur.length() > 0 && f.getStringWidth(cur + ch) / 1000 * SIZE > WIDTH) {
				out.add(cur.toString());
				cur.setLength(0);
				cur.append("    ");
			}
			cur.append(ch);
			i += Character.charCount(cp);
		}
		out.add(cur.toString());
		return out;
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
		return out.toString();
	}

	private static InputStream font(String name) {
		InputStream in = AuditReportPdf.class.getClassLoader().getResourceAsStream("fonts/" + name);
		if (in == null) throw new IllegalStateException("글꼴 파일이 없습니다: fonts/" + name);
		return in;
	}
}
