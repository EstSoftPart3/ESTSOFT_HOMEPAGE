package com.eep.bo.deploy.service;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * xlsx(zip 조각들) 한 시트에 시스템 메모를 넣는다(12/8 사용자). 원본 서식을 안 깨려고 POI 로 다시 쓰지 않고 메모 조각만 고친다.
 * 사람 메모가 있는 칸: 사람 글은 그대로 두고 「──────────」 줄 아래에 시스템 글을 덧붙인다. 다시 돌리면 시스템 줄만 새것으로 바뀐다.
 * 메모가 없는 칸: 작성자 「시스템」 새 메모(comments 조각 + 보이는 상자 VML 모양). 시트에 메모 조각이 없으면 새로 만든다.
 * shortcut: 새 엑셀 「스레드 댓글」(threadedComments)은 손대지 않음 — 그런 칸은 엑셀이 스레드 댓글을 먼저 보여 줘 시스템 줄이 안 보일 수 있음, 그런 원본이 오면 그때 처리.
 */
final class XlsxNotes {

	static final String SEP = "──────────";
	private static final String NS_REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
	private static final Pattern SYS_RUN = Pattern.compile("<r>(?:(?!</r>).)*?<t[^>]*>\\n?(?:" + SEP + "\\n)?\\[시스템 [^<]*</t></r>", Pattern.DOTALL);

	private XlsxNotes() {
	}

	static void write(Map<String, byte[]> parts, String sheetPath, Map<String, String> notes) {
		String dir = sheetPath.substring(0, sheetPath.lastIndexOf('/') + 1), relsPath = dir + "_rels/" + sheetPath.substring(dir.length()) + ".rels";
		String rels = parts.containsKey(relsPath) ? s(parts.get(relsPath))
				: "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"></Relationships>";
		String sheet = s(parts.get(sheetPath)), types = s(parts.get("[Content_Types].xml"));
		String cPath = target(rels, "/comments", dir), vPath = target(rels, "/vmlDrawing", dir);
		if (cPath == null) {
			cPath = free(parts, "xl/comments", ".xml");
			parts.put(cPath, b("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><comments xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><authors></authors><commentList></commentList></comments>"));
			rels = addRel(rels, NS_REL + "/comments", "../" + cPath.substring(3));
			types = types.replace("</Types>", "<Override PartName=\"/" + cPath + "\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.comments+xml\"/></Types>");
		}
		if (vPath == null) {
			vPath = free(parts, "xl/drawings/vmlDrawing", ".vml");
			parts.put(vPath, b("<xml xmlns:v=\"urn:schemas-microsoft-com:vml\" xmlns:o=\"urn:schemas-microsoft-com:office:office\" xmlns:x=\"urn:schemas-microsoft-com:office:excel\">"
					+ "<o:shapelayout v:ext=\"edit\"><o:idmap v:ext=\"edit\" data=\"" + (900 + parts.size() % 90) + "\"/></o:shapelayout>"
					+ "<v:shapetype id=\"_x0000_t202\" coordsize=\"21600,21600\" o:spt=\"202\" path=\"m,l,21600r21600,l21600,xe\"><v:stroke joinstyle=\"miter\"/><v:path gradientshapeok=\"t\" o:connecttype=\"rect\"/></v:shapetype></xml>"));
			String id = nextRelId(rels);
			rels = addRel(rels, id, NS_REL + "/vmlDrawing", "../" + vPath.substring(3));
			sheet = addLegacyDrawing(sheet, id);
			if (!types.contains("Extension=\"vml\"")) types = types.replace("</Types>", "<Default Extension=\"vml\" ContentType=\"application/vnd.openxmlformats-officedocument.vmlDrawing\"/></Types>");
		}
		String cx = s(parts.get(cPath)), vx = s(parts.get(vPath));
		int author = author(cx);
		if (author < 0) {
			cx = cx.replace("<authors/>", "<authors></authors>");
			author = count(cx.substring(0, Math.max(0, cx.indexOf("</authors>"))), "<author>") + count(cx.substring(0, Math.max(0, cx.indexOf("</authors>"))), "<author/>");
			cx = cx.replace("</authors>", "<author>시스템</author></authors>");
		}
		cx = cx.replace("<commentList/>", "<commentList></commentList>");
		long shapeId = nextShapeId(vx);
		for (Map.Entry<String, String> n : notes.entrySet()) {
			String ref = n.getKey(), txt = esc(n.getValue());
			Matcher m = Pattern.compile("<comment\\b[^>]*\\bref=\"" + ref + "\"[^>]*>(.*?)</comment>", Pattern.DOTALL).matcher(cx);
			if (m.find()) {
				Matcher t = Pattern.compile("<text>(.*)</text>", Pattern.DOTALL).matcher(m.group(1));
				String inner = t.find() ? t.group(1) : "";
				inner = SYS_RUN.matcher(inner).replaceAll("");
				String plain = inner.replaceAll("<[^>]+>", "");
				String body;
				if (plain.trim().isEmpty()) body = run(txt); // 시스템 글만 있던 메모 → 새 글로 바꿈
				else {
					if (!inner.contains("<r>")) inner = "<r>" + inner.replaceAll("<rPh\\b.*?</rPh>|<phoneticPr[^>]*/>", "") + "</r>"; // 그냥 글(<t>)을 글 조각(<r>)으로 감싸야 뒤에 조각을 붙일 수 있음
					body = inner + run("\n" + SEP + "\n" + txt);
				}
				String open = cx.substring(m.start(), m.start(1));
				cx = cx.substring(0, m.start()) + open + "<text>" + body + "</text></comment>" + cx.substring(m.end());
			} else {
				cx = cx.replace("</commentList>", "<comment ref=\"" + ref + "\" authorId=\"" + author + "\"><text>" + run(txt) + "</text></comment></commentList>");
				int[] rc = rc(ref);
				vx = vx.replace("</xml>", "<v:shape id=\"_x0000_s" + (shapeId++) + "\" type=\"#_x0000_t202\" style=\"position:absolute;margin-left:80pt;margin-top:2pt;width:200pt;height:40pt;z-index:1;visibility:hidden\" fillcolor=\"#ffffe1\" o:insetmode=\"auto\">"
						+ "<v:fill color2=\"#ffffe1\"/><v:shadow on=\"t\" color=\"black\" obscured=\"t\"/><v:path o:connecttype=\"none\"/><v:textbox/>"
						+ "<x:ClientData ObjectType=\"Note\"><x:MoveWithCells/><x:SizeWithCells/><x:Anchor>" + (rc[1] + 1) + ", 15, " + rc[0] + ", 2, " + (rc[1] + 4) + ", 15, " + (rc[0] + 3) + ", 4</x:Anchor>"
						+ "<x:AutoFill>False</x:AutoFill><x:Row>" + rc[0] + "</x:Row><x:Column>" + rc[1] + "</x:Column></x:ClientData></v:shape></xml>");
			}
		}
		parts.put(cPath, b(cx));
		parts.put(vPath, b(vx));
		parts.put(relsPath, b(rels));
		parts.put(sheetPath, b(sheet));
		parts.put("[Content_Types].xml", b(types));
	}

	private static String run(String escaped) {
		return "<r><t xml:space=\"preserve\">" + escaped + "</t></r>";
	}

	/** rels 에서 Type 이 suffix 로 끝나는 조각의 zip 경로(시트 폴더 기준 상대 경로 풀기) */
	static String target(String rels, String typeSuffix, String dir) {
		Matcher r = Pattern.compile("<Relationship\\b[^>]*>").matcher(rels);
		while (r.find()) {
			String type = OrigDedService.attr(r.group(), "Type"), t = OrigDedService.attr(r.group(), "Target");
			if (type == null || t == null || !type.endsWith(typeSuffix)) continue;
			if (t.startsWith("/")) return t.substring(1);
			String p = dir + t;
			while (p.contains("/../")) p = p.replaceFirst("[^/]+/\\.\\./", "");
			return p;
		}
		return null;
	}

	private static String addRel(String rels, String type, String target) {
		return addRel(rels, nextRelId(rels), type, target);
	}

	private static String addRel(String rels, String id, String type, String target) {
		return rels.replace("</Relationships>", "<Relationship Id=\"" + id + "\" Type=\"" + type + "\" Target=\"" + target + "\"/></Relationships>");
	}

	private static String nextRelId(String rels) {
		int i = 1;
		while (rels.contains("Id=\"rId" + i + "\"")) i++;
		return "rId" + i;
	}

	/** legacyDrawing 은 시트 XML 에서 정해진 자리(drawing 뒤, legacyDrawingHF·picture·…·extLst 앞)에 와야 한다 */
	private static String addLegacyDrawing(String sheet, String id) {
		if (!sheet.contains("xmlns:r=")) sheet = sheet.replaceFirst("<worksheet\\b", "<worksheet xmlns:r=\"" + NS_REL + "\"");
		String tag = "<legacyDrawing r:id=\"" + id + "\"/>";
		Matcher m = Pattern.compile("<(legacyDrawingHF|picture|oleObjects|controls|webPublishItems|tableParts|extLst)\\b").matcher(sheet);
		int at = m.find() ? m.start() : sheet.lastIndexOf("</worksheet>");
		return sheet.substring(0, at) + tag + sheet.substring(at);
	}

	private static int author(String cx) {
		Matcher m = Pattern.compile("<authors>(.*?)</authors>", Pattern.DOTALL).matcher(cx);
		if (!m.find()) return -1;
		Matcher a = Pattern.compile("<author>(.*?)</author>|<author/>", Pattern.DOTALL).matcher(m.group(1));
		for (int i = 0; a.find(); i++) if ("시스템".equals(a.group(1))) return i;
		return -1;
	}

	private static long nextShapeId(String vx) {
		long max = 0;
		Matcher m = Pattern.compile("_x0000_s(\\d+)").matcher(vx);
		while (m.find()) max = Math.max(max, Long.parseLong(m.group(1)));
		if (max > 0) return max + 1;
		Matcher d = Pattern.compile("<o:idmap[^>]*data=\"(\\d+)").matcher(vx);
		return (d.find() ? Long.parseLong(d.group(1)) : 1) * 1024 + 1;
	}

	private static String free(Map<String, byte[]> parts, String head, String ext) {
		int i = 1;
		while (parts.containsKey(head + i + ext)) i++;
		return head + i + ext;
	}

	/** A1 → {행, 열} (0부터) */
	static int[] rc(String ref) {
		return new int[] { Integer.parseInt(ref.replaceAll("[A-Z]", "")) - 1, org.apache.poi.ss.util.CellReference.convertColStringToIndex(ref.replaceAll("\\d", "")) };
	}

	private static int count(String s, String sub) {
		int n = 0;
		for (int i = s.indexOf(sub); i >= 0; i = s.indexOf(sub, i + 1)) n++;
		return n;
	}

	static String esc(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	private static String s(byte[] b) {
		return new String(b, StandardCharsets.UTF_8);
	}

	private static byte[] b(String s) {
		return s.getBytes(StandardCharsets.UTF_8);
	}
}
