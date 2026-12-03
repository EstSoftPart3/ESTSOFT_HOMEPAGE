package com.eep.bo.my;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.eep.bo.batch.service.GoogleDriveApi;

/**
 * 엑셀 기준 화면의 「☁ 드라이브」: 화면이 만든 엑셀을 그 화면 설정(DriveConfService XL_*)의 폴더 › 연도 폴더에 올린다.
 * 같은 이름이 있어도 덮어쓰지 않게 파일 이름 끝에 올린 시각(yyyyMMdd-HHmm)을 붙인다(12/3 사용자 결정). 연동은 회사 공용 계정.
 */
@Service
public class XlDriveService {

	public static final String NO_FOLDER = "NO_FOLDER";
	private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm");

	@Autowired
	private DriveConfService conf;
	@Autowired
	private GoogleLinkService link;
	@Autowired
	private GoogleDriveApi drive;

	public static void check(String screen) {
		if (screen == null || !screen.startsWith("XL_")) throw new IllegalArgumentException("알 수 없는 화면입니다.");
		DriveConfService.page(screen);
	}

	/** 올리기 탭에 보일 것: 폴더를 골랐는지, 경로(연도 폴더까지 이름으로), 파일 이름 예시, 마감 자동 여부 */
	public Map<String, Object> info(String screen, String ym, String card) {
		check(screen);
		Map<String, Object> out = new HashMap<>();
		String folder = conf.get(screen, "FOLDER");
		boolean ok = DriveConfService.isFolderId(folder);
		out.put("folderOk", ok);
		out.put("auto", hasAuto(screen) && !"N".equals(conf.get(screen, "AUTO")));
		out.put("name", fileName(screen, ym, card, LocalDateTime.now()));
		if (ok) {
			List<Map<String, Object>> path = new ArrayList<>(drive.pathOf(folder, link.accessToken(GoogleLinkService.COMPANY, GoogleLinkService.DRIVE)));
			String year = yearFolder(screen, ym);
			if (year != null) {
				Map<String, Object> y = new HashMap<>();
				y.put("name", year);
				path.add(y);
			}
			out.put("path", path);
		}
		return out;
	}

	/** 올리고 { name, link } . 연도 폴더는 없으면 만든다 */
	public Map<String, Object> upload(String screen, String ym, String card, byte[] data) {
		check(screen);
		String folder = conf.get(screen, "FOLDER");
		if (!DriveConfService.isFolderId(folder)) throw new IllegalStateException(NO_FOLDER);
		String token = link.accessToken(GoogleLinkService.COMPANY, GoogleLinkService.DRIVE);
		String parent = folder, year = yearFolder(screen, ym);
		if (year != null) {
			String id = drive.childFolderId(folder, year, token);
			parent = id != null ? id : drive.createFolder(year, folder, token);
		}
		String name = fileName(screen, ym, card, LocalDateTime.now());
		Map<String, Object> f = drive.upload(name, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", data, parent, token);
		Map<String, Object> out = new HashMap<>();
		out.put("name", name);
		out.put("link", f.get("webViewLink"));
		out.put("folder", "https://drive.google.com/drive/folders/" + parent);
		return out;
	}

	private boolean hasAuto(String screen) {
		for (String[] f : DriveConfService.FIELDS.get(screen)) if ("AUTO".equals(f[0])) return true;
		return false;
	}

	private String yearFolder(String screen, String ym) {
		String p = conf.get(screen, "YEAR");
		if ("-".equals(p.trim())) return null;
		String n = DriveConfService.render(p, vars(ym, ""));
		return n.isEmpty() ? null : n;
	}

	String fileName(String screen, String ym, String card, LocalDateTime now) {
		String n = DriveConfService.render(conf.get(screen, "NAME"), vars(ym, card)).replaceAll("[\\\\/:*?\"<>|\\r\\n]", "_");
		return (n.isEmpty() ? DriveConfService.SCREENS.get(screen)[0] : n) + "_" + now.format(STAMP) + ".xlsx";
	}

	/** ym 은 YYYY-MM(직원관리·퀵처럼 달이 없는 화면은 오늘 달) */
	static Map<String, String> vars(String ym, String card) {
		Map<String, String> v = new HashMap<>();
		String y = ym != null && ym.matches("\\d{4}-\\d{2}") ? ym : java.time.YearMonth.now().toString();
		v.put("연도", y.substring(0, 4));
		v.put("월", String.valueOf(Integer.parseInt(y.substring(5, 7))));
		v.put("카드", card == null ? "" : card);
		return v;
	}
}
