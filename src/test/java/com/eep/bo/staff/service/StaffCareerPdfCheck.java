package com.eep.bo.staff.service;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.util.Matrix;

/**
 * 가짜 이력카드 표를 PDF 로 그려 되읽는다(글꼴은 윈도우 맑은 고딕). 인자를 주면 그 PDF 를 읽어 보여 준다.
 * 실행: java -cp "target/classes;target/test-classes;<의존 jar>" com.eep.bo.staff.service.StaffCareerPdfCheck
 */
public class StaffCareerPdfCheck {

	public static void main(String[] args) throws Exception {
		if (args.length > 0) {
			for (Map<String, Object> r : StaffCareerPdf.parse(Files.readAllBytes(Paths.get(args[0])))) System.out.println(r);
			return;
		}
		for (int rot : new int[] { 0, 90 }) {
			List<Map<String, Object>> rows = StaffCareerPdf.parse(table(rot));
			check(rows.size() == 2, rot + "도: 줄 수 " + rows);
			Map<String, Object> a = rows.get(0), b = rows.get(1);
			check("은행 여신 고도화".equals(a.get("PRJ_NM")) && "2024-03".equals(a.get("START_YM")) && "2025-02".equals(a.get("END_YM")), "첫 줄 " + a);
			check("Java, JSP".equals(a.get("LANG_NM")) && "Oracle".equals(a.get("DBMS_NM")), "여러 값 " + a);
			check("쇼핑몰 운영".equals(b.get("PRJ_NM")) && "".equals(b.get("END_YM")) && "".equals(b.get("LANG_NM")) && "MySQL".equals(b.get("DBMS_NM")), "다음 쪽(머리글 없음)·빈 칸 " + b);
		}
		System.out.println("OK");
	}

	private static byte[] table(int rot) throws Exception {
		try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			PDFont font = PDType0Font.load(doc, new File("C:/Windows/Fonts/malgun.ttf"));
			page(doc, font, rot, new String[][] { { "프로젝트명", "참여기간", "언어", "DBMS" }, { "은행 여신 고도화", "2024.03 ~\n2025.02", "Java\nJSP", "Oracle" } });
			page(doc, font, rot, new String[][] { { "쇼핑몰 운영", "2022.01 ~", "", "MySQL" } });
			doc.save(out);
			return out.toByteArray();
		}
	}

	private static void page(PDDocument doc, PDFont font, int rot, String[][] rows) throws Exception {
		PDPage p = new PDPage(PDRectangle.A4);
		p.setRotation(rot);
		doc.addPage(p);
		try (PDPageContentStream c = new PDPageContentStream(doc, p)) {
			if (rot == 90) c.transform(new Matrix(0, 1, -1, 0, PDRectangle.A4.getWidth(), 0)); // 돌려 저장해도 보이는 모양은 같다
			float top = 500, w = 120, h = 40;
			for (int r = 0; r < rows.length; r++) {
				for (int i = 0; i < rows[r].length; i++) {
					c.addRect(40 + i * w, top - (r + 1) * h, w, h);
					c.stroke();
					String[] ls = rows[r][i].split("\n");
					for (int k = 0; k < ls.length; k++) {
						c.beginText();
						c.setFont(font, 9);
						c.newLineAtOffset(44 + i * w, top - r * h - 14 - k * 12);
						c.showText(ls[k]);
						c.endText();
					}
				}
			}
		}
	}

	private static void check(boolean ok, String label) {
		if (!ok) throw new AssertionError(label);
	}
}
