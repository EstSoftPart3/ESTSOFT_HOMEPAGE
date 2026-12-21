package com.eep.bo.calendar.service;

import com.eep.bo.batch.service.ResumeParser;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLEncoder;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

/**
 * 구글 캘린더 REST 호출 (OAuth 웹 로그인 + 읽기 전용).
 * 액세스 토큰은 세션에만 두고, 만료되면 다시 로그인한다(access_type=online).
 */
@Component
public class GoogleCalendarApi {

	public static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	private static final String AUTH_URL  = "https://accounts.google.com/o/oauth2/v2/auth";
	private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
	private static final String API_URL   = "https://www.googleapis.com/calendar/v3";
	private static final String SCOPE     = "https://www.googleapis.com/auth/calendar.readonly";
	private static final DateTimeFormatter DB_DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
	// toString() 은 초가 0 이면 생략해서 구글이 거부한다
	private static final DateTimeFormatter RFC3339 = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

	private final RestTemplate rest = new RestTemplate();

	public String authUrl(String clientId, String redirectUri, String state) {
		return AUTH_URL + "?response_type=code&access_type=online&prompt=select_account"
				+ "&client_id=" + enc(clientId)
				+ "&redirect_uri=" + enc(redirectUri)
				+ "&scope=" + enc(SCOPE)
				+ "&state=" + enc(state);
	}

	@SuppressWarnings("unchecked")
	public String exchangeCode(String clientId, String clientSecret, String redirectUri, String code) {
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("grant_type", "authorization_code");
		form.add("code", code);
		form.add("client_id", clientId);
		form.add("client_secret", clientSecret);
		form.add("redirect_uri", redirectUri);
		Map<String, Object> res = rest.postForObject(TOKEN_URL, form, Map.class);
		return (String) res.get("access_token");
	}

	/** 로그인한 계정이 볼 수 있는 캘린더 목록 (id, summary, primary, color, role: owner·writer·reader) */
	@SuppressWarnings("unchecked")
	public List<Map<String, Object>> calendarList(String token) {
		List<Map<String, Object>> result = new ArrayList<>();
		for (Map<String, Object> item : (List<Map<String, Object>>) get(API_URL + "/users/me/calendarList?minAccessRole=reader", token).get("items")) {
			Map<String, Object> cal = new HashMap<>();
			cal.put("id", item.get("id"));
			cal.put("summary", item.get("summaryOverride") != null ? item.get("summaryOverride") : item.get("summary"));
			cal.put("primary", Boolean.TRUE.equals(item.get("primary")));
			cal.put("color", item.get("backgroundColor"));
			cal.put("role", item.get("accessRole"));
			result.add(cal);
		}
		return result;
	}

	/**
	 * from~to(종료일 포함) 사이에 시작하는 일정을 DB 저장 형태로 돌려준다.
	 * 반복 일정은 회차별로 펼친다(singleEvents=true).
	 */
	@SuppressWarnings("unchecked")
	public List<Map<String, Object>> events(String token, String calId, LocalDate from, LocalDate to) {
		String base = API_URL + "/calendars/" + enc(calId) + "/events?singleEvents=true&orderBy=startTime&maxResults=2500"
				+ "&timeMin=" + enc(from.atStartOfDay(SEOUL).format(RFC3339))
				+ "&timeMax=" + enc(to.plusDays(1).atStartOfDay(SEOUL).format(RFC3339));

		List<Map<String, Object>> result = new ArrayList<>();
		String pageToken = null;
		do {
			Map<String, Object> page = get(pageToken == null ? base : base + "&pageToken=" + enc(pageToken), token);
			List<Map<String, Object>> items = (List<Map<String, Object>>) page.get("items");
			if (items != null) {
				for (Map<String, Object> item : items) {
					if ("cancelled".equals(item.get("status"))) continue;
					result.add(toRow(calId, item));
				}
			}
			pageToken = (String) page.get("nextPageToken");
		} while (pageToken != null);
		return result;
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> toRow(String calId, Map<String, Object> item) {
		Map<String, Object> start = (Map<String, Object>) item.get("start");
		Map<String, Object> end = (Map<String, Object>) item.get("end");
		boolean allDay = start.get("dateTime") == null;

		Map<String, Object> row = new HashMap<>();
		row.put("CAL_ID", calId);
		row.put("GCAL_EVT_ID", item.get("id"));
		// 면접 배치는 예전 iCal UID 로 면접을 찾으므로 같은 값(iCalUID)도 넘긴다
		row.put("ICAL_UID", item.get("iCalUID"));
		row.put("EVT_TITLE", cut((String) item.get("summary"), 500));
		row.put("EVT_DESC", item.get("description"));
		row.put("EVT_LOC", cut((String) item.get("location"), 500));
		row.put("ALL_DAY_YN", allDay ? "Y" : "N");
		row.put("START_DT", toDbDt(start, false));
		row.put("END_DT", end == null ? null : toDbDt(end, true));
		row.put("ATTACH_FILE_ID", resumeAttachment((List<Map<String, Object>>) item.get("attachments")));
		row.put("PROFILE_ATTACH", docAttachment((List<Map<String, Object>>) item.get("attachments"), false));
		row.put("PORTFOLIO_ATTACH", docAttachment((List<Map<String, Object>>) item.get("attachments"), true));
		return row;
	}

	/** 일정에 붙은 PDF 중 이름에 '이력서' 가 든 것을 우선해 드라이브 파일 ID 하나. 없으면 null */
	public static String resumeAttachment(List<Map<String, Object>> attachments) {
		String first = null;
		for (Map<String, Object> a : attachments == null ? Collections.<Map<String, Object>> emptyList() : attachments) {
			if (a.get("fileId") == null || !"application/pdf".equals(a.get("mimeType"))) continue;
			if (String.valueOf(a.get("title")).contains("이력서")) return (String) a.get("fileId");
			if (first == null && !ResumeParser.isProfile(String.valueOf(a.get("title")))) first = (String) a.get("fileId");
		}
		return first;
	}

	/** 면접 일정 첨부: portfolio=false 면 프로필(워드가 먼저, 없으면 이름이 「이름_중급.pdf」·「프로필」 인 PDF), true 면 이름에 '포트폴리오' 가 든 PDF. 드라이브 파일 ID, 없으면 null */
	public static String docAttachment(List<Map<String, Object>> attachments, boolean portfolio) {
		String pdf = null;
		for (Map<String, Object> a : attachments == null ? Collections.<Map<String, Object>> emptyList() : attachments) {
			String title = String.valueOf(a.get("title")).toLowerCase();
			if (a.get("fileId") == null) continue;
			boolean isPdf = "application/pdf".equals(a.get("mimeType"));
			if (portfolio ? isPdf && title.contains("포트폴리오") : title.endsWith(".docx")) return (String) a.get("fileId");
			if (!portfolio && pdf == null && isPdf && ResumeParser.isProfile(title)) pdf = (String) a.get("fileId");
		}
		return pdf;
	}

	/** 종일 일정의 구글 종료일은 다음날(미포함)이라 하루 빼서 그날 23:59:59 로 둔다 */
	private static String toDbDt(Map<String, Object> t, boolean isEnd) {
		if (t.get("dateTime") != null) {
			return OffsetDateTime.parse((String) t.get("dateTime")).atZoneSameInstant(SEOUL).toLocalDateTime().format(DB_DT);
		}
		LocalDate d = LocalDate.parse((String) t.get("date"));
		return isEnd ? d.minusDays(1).atTime(23, 59, 59).format(DB_DT) : d.atStartOfDay().format(DB_DT);
	}

	@SuppressWarnings("unchecked")
	private Map<String, Object> get(String url, String token) {
		HttpHeaders headers = new HttpHeaders();
		headers.set("Authorization", "Bearer " + token);
		// String 대신 URI 로 넘겨야 이미 인코딩한 쿼리를 RestTemplate 이 다시 인코딩하지 않는다
		return rest.exchange(URI.create(url), HttpMethod.GET, new HttpEntity<Void>(headers), Map.class).getBody();
	}

	private static String cut(String s, int max) {
		return s == null || s.length() <= max ? s : s.substring(0, max);
	}

	private static String enc(String s) {
		try {
			return URLEncoder.encode(s, "UTF-8");
		} catch (UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}
}
