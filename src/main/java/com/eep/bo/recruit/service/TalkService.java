package com.eep.bo.recruit.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

import com.eep.bo.my.TelegramService;
import com.fasterxml.jackson.databind.ObjectMapper;

import common.util.RrnCipher;

/**
 * 모집 인터뷰 카카오 알림톡(NHN Cloud KakaoTalk Bizmessage v2.3, plans/fb14-interview-alimtalk.html).
 * 예약은 저장하지 않는다: 1분마다 인터뷰 일시·설정·진행 체크로 「지금 보낼 것」을 계산하므로 일정이 바뀌거나 취소되면 남은 글도 저절로 바뀐다.
 * 표(TB_EEP_RECRUIT_TALK_H)에는 보낸 것과 관리자가 뺀 것만 남고, UNIQUE(지원, EVT_KEY) 로 같은 글은 한 번만 간다.
 * 키는 화면에서 시스템 관리자가 넣고 암호로 저장한다(TB_EEP_CAL_CONF_M). 꺼져 있으면 아무것도 쌓지도 보내지도 않는다.
 */
@Service
public class TalkService {

	private static final Logger log = LoggerFactory.getLogger(TalkService.class);
	static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
	static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
	static final String CONF_ON = "ALIMTALK_ON", CONF_APP = "ALIMTALK_APPKEY", CONF_SECRET = "ALIMTALK_SECRET", CONF_SENDER = "ALIMTALK_SENDER", CONF_TIMES = "ALIMTALK_TIMES";
	static final String NONE = "해당 없음";
	/** 늦어도 이만큼 안에서만 보낸다(재시작으로 놓친 분은 보내고, 이미 지난 시점은 건너뜀) */
	static final int GRACE = 10;
	/** 진행 체크 단계 순서. 이미 누른 단계와 그 앞 단계는 더 묻지 않는다 */
	static final List<String> CHK = Arrays.asList("attend", "arrive", "start", "end");
	private static final String[] CHK_NM = { "참석", "도착", "시작", "종료" };

	/** 템플릿 코드 → 그 글에 들어가는 변수(카카오에 등록한 #{변수}와 같아야 한다) */
	static final Map<String, List<String>> TPL = new LinkedHashMap<>();
	static {
		String mgr = "영업담당자,영업연락처,링크";
		tpl("intv_fix", "이름,고객사,일시,방식,장소,인터뷰담당자,안내," + mgr);
		tpl("intv_day_before", "이름,고객사,일시,방식,장소," + mgr);
		tpl("intv_today", "이름,고객사,일시,방식,장소," + mgr);
		tpl("intv_check", "이름,고객사,일시,진행단계," + mgr);
		tpl("intv_record", "이름,고객사,작성기한,영업연락처,링크");
		tpl("intv_progress", "영업담당자,이름,고객사,일시,진행단계,확인시각,링크,모집번호");
		tpl("intv_miss", "영업담당자,이름,고객사,일시,미확인항목,연락처,링크");
		tpl("intv_ask", "이름,고객사,확인일정,회신기한,영업연락처,링크");
		tpl("intv_change", "이름,고객사,변경사유,일시,방식,장소," + mgr);
		tpl("intv_reask", "이름,고객사,변경사유,기존일시,확인일정,회신기한," + mgr);
		tpl("intv_cancel", "이름,고객사,취소사유,기존일시,영업담당자,영업연락처");
	}

	private static void tpl(String code, String vars) { TPL.put(code, Arrays.asList(vars.split(","))); }

	/** 보내는 때 기본값(2026-12-24 확정 표). 화면에서 고친 값이 덮는다 */
	private static final Map<String, Object> TIMES = new LinkedHashMap<>();
	static {
		for (String k : new String[] { "fix", "day", "att", "arr", "sta", "end", "prog", "miss" }) TIMES.put(k, "Y");
		TIMES.put("dayTm", "18:00");
		TIMES.put("attTm", "09:00");
		TIMES.put("attRep", 60);
		TIMES.put("arrMin", 30);
		TIMES.put("staMin", 5);
		TIMES.put("endMin", 15);
	}

	private JdbcTemplate jdbc;
	private final RestTemplate rest;
	private final ObjectMapper om = new ObjectMapper();
	private final ExecutorService pool = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "recruit-talk");
		t.setDaemon(true);
		return t;
	});
	String api = "https://kakaotalk-bizmessage.api.nhncloudservice.com"; // 시험 때만 바꾼다

	@Autowired
	private TelegramService telegram;

	public TalkService() {
		SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
		f.setConnectTimeout(10000);
		f.setReadTimeout(15000);
		rest = new RestTemplate(f);
	}

	@Autowired
	public void setDataSource(@Qualifier("dataSource") DataSource ds) {
		jdbc = new JdbcTemplate(ds);
	}

	/** 발송 기록 표. 이미 있으면 아무것도 하지 않는다 */
	@PostConstruct
	public void ensureSchema() {
		try {
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_RECRUIT_TALK_H (TALK_SQ INT AUTO_INCREMENT PRIMARY KEY, RECRUIT_SQ INT NOT NULL, APPLY_SQ INT NOT NULL, STAFF_SQ INT NULL,"
					+ " EVT_KEY VARCHAR(60) NOT NULL COMMENT '같은 글 한 번만', TPL_CD VARCHAR(20) NOT NULL, LABEL VARCHAR(50) NOT NULL, TO_NM VARCHAR(100) NULL, TO_TEL VARCHAR(20) NULL, PARAM_JSON TEXT NULL,"
					+ " RESULT_CD VARCHAR(10) NOT NULL COMMENT 'READY SENDING SENT OK FAIL SKIP', ERR_MSG VARCHAR(300) NULL, REQ_ID VARCHAR(60) NULL, REG_DT DATETIME NOT NULL, SEND_DT DATETIME NULL,"
					+ " UNIQUE KEY UX_RECRUIT_TALK (APPLY_SQ, EVT_KEY), KEY IX_RECRUIT_TALK_RESULT (RESULT_CD), KEY IX_RECRUIT_TALK_REG (REG_DT)) DEFAULT CHARSET=utf8mb4 COMMENT='모집 인터뷰 알림톡 발송 기록'");
		} catch (RuntimeException e) {
			log.error("알림톡 발송 기록 표 준비 실패: {}", e.getClass().getSimpleName());
		}
	}

	@PreDestroy
	public void stop() {
		pool.shutdown();
	}

	// ── 설정 ──

	public boolean on() { return "Y".equals(conf(CONF_ON)) && ready(); }

	private boolean ready() { return conf(CONF_APP) != null && conf(CONF_SECRET) != null && conf(CONF_SENDER) != null; }

	/** 설정 창. 키는 있는지만 알려 주고 값은 돌려주지 않는다 */
	public Map<String, Object> view() {
		Map<String, Object> out = new HashMap<>();
		out.put("on", on());
		out.put("ready", ready());
		out.put("times", times());
		out.put("recent", jdbc.queryForList("SELECT STAFF_SQ, LABEL, TO_NM, RESULT_CD, ERR_MSG, DATE_FORMAT(COALESCE(SEND_DT, REG_DT), '%m/%d %H:%i') AS AT FROM TB_EEP_RECRUIT_TALK_H"
				+ " WHERE RESULT_CD <> 'SKIP' ORDER BY TALK_SQ DESC LIMIT 50"));
		return out;
	}

	/** 새 키를 넣으면 NHN 에 물어 맞을 때만 저장한다. 빈 칸은 지금 값을 그대로 둔다 */
	public void saveKeys(String app, String secret, String sender) {
		String a = val(app, CONF_APP), s = val(secret, CONF_SECRET), n = val(sender, CONF_SENDER);
		require(a != null && s != null && n != null, "앱 키 · 비밀 키 · 발신 키를 모두 넣어 주세요.");
		for (String k : new String[] { a, s, n }) require(k.matches("[A-Za-z0-9_-]{8,100}"), "키는 영문·숫자만 들어갑니다. 콘솔에서 다시 복사해 주세요.");
		approved(a, s, n);
		saveConf(CONF_APP, RrnCipher.encrypt(a));
		saveConf(CONF_SECRET, RrnCipher.encrypt(s));
		saveConf(CONF_SENDER, RrnCipher.encrypt(n));
	}

	private String val(String in, String key) { return in == null || in.trim().isEmpty() ? secretConf(key) : in.trim(); }

	/** 켤 때는 쓰는 문구가 모두 승인됐는지 먼저 본다(하나라도 없으면 그 글만 계속 실패한다) */
	public void turn(boolean on) {
		if (on) {
			require(ready(), "앱 키 · 비밀 키 · 발신 키를 먼저 저장해 주세요.");
			List<String> miss = new ArrayList<>(TPL.keySet());
			miss.removeAll(approved(secretConf(CONF_APP), secretConf(CONF_SECRET), secretConf(CONF_SENDER)));
			require(miss.isEmpty(), "아직 승인되지 않은 문구가 있어 켤 수 없습니다: " + String.join(", ", miss));
		}
		saveConf(CONF_ON, on ? "Y" : "N");
	}

	public void saveTimes(String raw) {
		Map<String, Object> in = parse(raw), out = new LinkedHashMap<>();
		for (String k : TIMES.keySet()) {
			String v = str(in.get(k)).trim();
			if (TIMES.get(k) instanceof Integer) {
				int max = "attRep".equals(k) ? 240 : 120, min = "attRep".equals(k) ? 10 : 1;
				require(v.matches("\\d{1,3}") && Integer.parseInt(v) >= min && Integer.parseInt(v) <= max, "분은 " + min + "~" + max + " 사이로 넣어 주세요.");
				out.put(k, Integer.parseInt(v));
			} else if (k.endsWith("Tm")) {
				require(v.matches("([01]\\d|2[0-3]):[0-5]\\d"), "시각을 확인해 주세요.");
				out.put(k, v);
			} else out.put(k, "Y".equals(v) ? "Y" : "N");
		}
		saveConf(CONF_TIMES, json(out));
	}

	static Map<String, Object> defaults() { return new LinkedHashMap<>(TIMES); }

	Map<String, Object> times() {
		Map<String, Object> out = defaults();
		String v = conf(CONF_TIMES);
		if (v != null) out.putAll(parse(v));
		return out;
	}

	private List<String> approved(String app, String secret, String sender) {
		List<String> out = new ArrayList<>();
		Map<?, ?> res = call(HttpMethod.GET, app, secret, "/senders/" + sender + "/templates?templateStatus=TSC03&pageSize=1000", null, null);
		Map<?, ?> body = (Map<?, ?>) res.get("templateListResponse");
		if (body != null && body.get("templates") != null) for (Object t : (List<?>) body.get("templates")) out.add(str(((Map<?, ?>) t).get("templateCode")));
		return out;
	}

	// ── 언제 보내나(순수 계산, TalkCheck) ──

	/** 본인에게 갈 글 하나. rank = 이 글이 묻는 단계(1 참석 ~ 4 종료), 0 은 안내만 */
	static final class Ev {
		final String code, tpl, label;
		final int rank;
		final LocalDateTime at;

		Ev(String code, String tpl, String label, int rank, LocalDateTime at) {
			this.code = code;
			this.tpl = tpl;
			this.label = label;
			this.rank = rank;
			this.at = at;
		}
	}

	/** 전날부터 종료까지(확정 글은 저장할 때 바로 간다) */
	static List<Ev> plan(LocalDateTime intv, Map<String, Object> t) {
		List<Ev> out = new ArrayList<>();
		if (yes(t, "day")) out.add(new Ev("DAY", "intv_day_before", "전날", 0, intv.toLocalDate().minusDays(1).atTime(LocalTime.parse(str(t.get("dayTm"))))));
		if (yes(t, "att")) {
			LocalDateTime base = intv.toLocalDate().atTime(LocalTime.parse(str(t.get("attTm")))), last = intv.minusMinutes(30);
			if (intv.isBefore(base.plusHours(1))) base = intv.minusHours(2);
			int n = 0;
			for (LocalDateTime at = base; !at.isAfter(last); at = at.plusMinutes(num(t.get("attRep")))) out.add(new Ev("ATT" + n++, "intv_today", "참석 확인", 1, at));
		}
		if (yes(t, "arr")) out.add(new Ev("ARR", "intv_check", "도착 확인", 2, intv.minusMinutes(num(t.get("arrMin")))));
		if (yes(t, "sta")) out.add(new Ev("STA", "intv_check", "시작 확인", 3, intv.minusMinutes(num(t.get("staMin")))));
		if (yes(t, "end")) out.add(new Ev("END", "intv_record", "종료 확인", 4, intv.plusMinutes(num(t.get("endMin")))));
		return out;
	}

	/** 누른 단계 중 가장 뒤(0 = 없음) */
	static int pressed(Map<String, Object> chk) {
		int r = 0;
		for (int i = 0; i < CHK.size(); i++) if (chk.get(CHK.get(i)) != null) r = i + 1;
		return r;
	}

	static boolean within(LocalDateTime at, LocalDateTime now) { return !now.isBefore(at) && now.isBefore(at.plusMinutes(GRACE)); }

	/** 이 글이 갈 차례가 남아 있나(시각은 빼고): 일정을 정한 뒤의 시점이고, 불참이 아니고, 아직 안 누른 단계 */
	static boolean open(Ev e, Map<String, Object> chk) {
		return !e.at.isBefore(at(chk.get("from"), e.at)) && chk.get("absent") == null && (e.rank == 0 || pressed(chk) < e.rank);
	}

	/** 담당자 「미확인」 글을 지금 보낼까. code = FIX·DAY·ATT·ARR·STA·END, sent = 본인에게 그 글을 (처음) 보낸 시각 */
	static boolean miss(String code, LocalDateTime intv, LocalDateTime sent, Map<String, Object> chk, LocalDateTime now) {
		if (chk.get("absent") != null || sent == null) return false;
		int p = pressed(chk);
		switch (code) {
		case "ARR": return p < 2 && within(intv.minusMinutes(10), now);
		case "STA": return p < 3 && within(intv.plusMinutes(5), now);
		case "END": return p < 4 && within(sent.plusMinutes(30), now);
		default: // 확정·전날·참석: 1시간 뒤까지 화면을 안 열었으면
			LocalDateTime last = at(chk.get("last"), LocalDateTime.MIN);
			return p < 1 && last.isBefore(sent.withSecond(0).withNano(0)) && now.isBefore(intv) && within(sent.plusHours(1), now);
		}
	}

	private static LocalDateTime at(Object v, LocalDateTime def) { return v == null ? def : LocalDateTime.parse(v.toString().substring(0, 16), DT); }

	private static boolean yes(Map<String, Object> t, String k) { return "Y".equals(t.get(k)); }

	// ── 1분 배치 ──

	/** 컨테이너는 UTC 지만 시각은 서울로 계산한다 */
	@Scheduled(cron = "10 * * * * *")
	public void tick() {
		try {
			if (!ready()) return;
			if (on()) due(LocalDateTime.now(SEOUL).withSecond(0).withNano(0));
			pool.submit(() -> { flush(); results(); });
		} catch (RuntimeException e) {
			log.error("알림톡 배치 실패: {}", e.getClass().getSimpleName());
		}
	}

	void due(LocalDateTime now) {
		Map<String, Object> t = times();
		for (Map<String, Object> a : jdbc.queryForList(ROW + " WHERE A.STEP_CD IN ('INTV', 'INTV_SUB', 'INTV_CHK') AND A.LINK_TOKEN IS NOT NULL AND A.INTV_DT > ?", now.minusHours(3).format(DT))) {
			try {
				Map<String, Object> chk = parse(str(a.get("LINK_CHK")));
				if (!sends(a, chk)) continue;
				String day = str(a.get("INTV_DT"));
				LocalDateTime intv = at(day, null);
				Map<String, Map<String, Object>> done = records(a.get("APPLY_SQ"), day);
				for (Ev e : plan(intv, t)) {
					if (!within(e.at, now) || !open(e, chk) || done.containsKey(e.code) || (e.rank == 1 && skipped(done))) continue;
					queue(a, day + "|" + e.code, e.tpl, e.label, false, extra("진행단계", e.rank == 2 ? "도착" : "시작"));
				}
				if (!yes(t, "miss")) continue;
				String[][] m = { { "FIX", "FIX", "일정 확정 안내" }, { "DAY", "DAY", "하루 전 안내" }, { "ATT", null, "참석" }, { "ARR", "ARR", "도착" }, { "STA", "STA", "시작" }, { "END", "END", "종료" } };
				for (String[] x : m) {
					Map<String, Object> r = x[1] == null ? firstAtt(done) : done.get(x[1]);
					if (r == null || "SKIP".equals(r.get("RESULT_CD")) || done.containsKey("M_" + x[0]) || !miss(x[0], intv, at(r.get("AT"), null), chk, now)) continue;
					queue(a, day + "|M_" + x[0], "intv_miss", "미확인 " + x[2], true, extra("미확인항목", x[2]));
				}
			} catch (RuntimeException e) { // 한 사람의 값이 이상해도 나머지는 보낸다
				log.error("알림톡 계산 실패: {}", e.getClass().getSimpleName());
			}
		}
	}

	private static boolean skipped(Map<String, Map<String, Object>> done) { return done.get("ATT0") != null && "SKIP".equals(done.get("ATT0").get("RESULT_CD")); }

	/** 처음 보낸 참석 확인(당일에 일정을 잡으면 ATT0 이 아닐 수 있다) */
	private static Map<String, Object> firstAtt(Map<String, Map<String, Object>> done) {
		for (Map.Entry<String, Map<String, Object>> e : done.entrySet()) if (e.getKey().matches("ATT\\d+")) return e.getValue();
		return null;
	}

	/** 이 일정으로 남은 기록: 코드 → 기록(보낸 순) */
	private Map<String, Map<String, Object>> records(Object applySq, String day) {
		Map<String, Map<String, Object>> out = new LinkedHashMap<>();
		for (Map<String, Object> r : jdbc.queryForList("SELECT TALK_SQ, EVT_KEY, TPL_CD, LABEL, RESULT_CD, ERR_MSG, DATE_FORMAT(COALESCE(SEND_DT, REG_DT), '%Y-%m-%d %H:%i') AS AT FROM TB_EEP_RECRUIT_TALK_H"
				+ " WHERE APPLY_SQ = ? AND EVT_KEY LIKE ? ORDER BY TALK_SQ", applySq, day + "|%")) out.put(str(r.get("EVT_KEY")).substring(day.length() + 1), r);
		return out;
	}

	// ── 모집 관리·인터뷰 링크가 부르는 것 ──

	static final String ROW = "SELECT A.APPLY_SQ, A.RECRUIT_SQ, A.STAFF_SQ, A.STEP_CD, DATE_FORMAT(A.INTV_DT, '%Y-%m-%d %H:%i') AS INTV_DT, A.INTV_WAY, A.INTV_PLACE, A.INTV_MGR_NM, A.INTV_MGR_TEL, A.INTV_GUIDE,"
			+ " A.LINK_TOKEN, A.LINK_CHK, IF(A.CAL_UID IS NULL, 'N', 'Y') AS FROM_CAL, S.STAFF_NM, S.PHONE, R.CLIENT_NM FROM TB_EEP_RECRUIT_APPLY_R A"
			+ " JOIN TB_EEP_HR_STAFF_M S ON S.STAFF_SQ = A.STAFF_SQ JOIN TB_EEP_RECRUIT_M R ON R.RECRUIT_SQ = A.RECRUIT_SQ AND R.DEL_YN = 'N'";

	Map<String, Object> row(Object applySq) { return jdbc.queryForMap(ROW + " WHERE A.APPLY_SQ = ?", applySq); }

	/** 이 인터뷰에 자동으로 보낼까. 일정 창에서 고른 값이 먼저, 안 골랐으면 캘린더에서 가져온 것만 안 보낸다 */
	static boolean sends(Map<String, Object> a, Map<String, Object> chk) { return chk.get("talk") == null ? !"Y".equals(a.get("FROM_CAL")) : "Y".equals(chk.get("talk")); }

	/** 취소·재조율했다가 같은 일시로 다시 잡으면 처음부터 다시 보낸다: 그 일시로 남은 기록의 키를 비켜 둔다 */
	void reset(Object applySq, String day) {
		jdbc.update("UPDATE TB_EEP_RECRUIT_TALK_H SET EVT_KEY = CONCAT('OLD', TALK_SQ, '|', EVT_KEY) WHERE APPLY_SQ = ? AND EVT_KEY LIKE ?", applySq, day + "|%");
	}

	/** 확정 안내. 같은 일정에는 한 번 */
	void fix(Object applySq) {
		Map<String, Object> a = row(applySq);
		if (yes(times(), "fix")) queue(a, a.get("INTV_DT") + "|FIX", "intv_fix", "확정", false, null);
	}

	void change(Object applySq, String why) {
		Map<String, Object> a = row(applySq);
		queue(a, a.get("INTV_DT") + "|CHG" + stamp(), "intv_change", "일정 변경", false, extra("변경사유", why));
	}

	/** a = 바뀌기 전의 row(취소하면 일정이나 지원이 지워진다) */
	void cancel(Map<String, Object> a, String why) {
		queue(a, a.get("INTV_DT") + "|CANCEL", "intv_cancel", "취소", false, extra("취소사유", why, "기존일시", when(a.get("INTV_DT"))));
	}

	/** 가능 시간 묻기. old 가 있으면 재조율 */
	void ask(Object applySq, String token, String days, String due, String old, String why, String mgrNm, String mgrTel) {
		Map<String, Object> a = row(applySq), x = extra("확인일정", days, "회신기한", due, "링크", token, "기존일시", old, "변경사유", why, "영업담당자", mgr(mgrNm, mgrTel), "영업연락처", mgrTel);
		queue(a, "ASK|" + token.substring(0, 20), old == null ? "intv_ask" : "intv_reask", old == null ? "가능 시간 묻기" : "일정 재조율", false, x);
	}

	/** 본인이 진행 체크를 누름 → 담당자에게 바로. 단계마다 한 번 */
	void progress(Object applySq, String key, String why) {
		if (!on() || !yes(times(), "prog")) return;
		int i = CHK.indexOf(key);
		if (i < 0 && !"absent".equals(key)) return;
		Map<String, Object> a = row(applySq);
		if (a.get("INTV_DT") == null || !sends(a, parse(str(a.get("LINK_CHK"))))) return;
		String nm = i >= 0 ? CHK_NM[i] : "불참" + (why.isEmpty() ? "" : " (" + why + ")");
		queue(a, a.get("INTV_DT") + "|P_" + key, "intv_progress", i >= 0 ? nm + " 누름" : "불참", true, extra("진행단계", nm, "확인시각", when(LocalDateTime.now(SEOUL).format(DT))));
	}

	/** 일정 창의 💬 줄: 글마다 보낼 때·상태 */
	public Map<String, Object> list(Object applySq) {
		Map<String, Object> a = row(applySq), chk = parse(str(a.get("LINK_CHK"))), out = new HashMap<>();
		boolean sends = sends(a, chk);
		out.put("on", on());
		out.put("talk", sends);
		out.put("tel", mask(tel(a.get("PHONE"))));
		out.put("mgr", str(chk.get("sendNm")));
		List<Map<String, Object>> rows = new ArrayList<>();
		out.put("rows", rows);
		String day = str(a.get("INTV_DT"));
		if (day.isEmpty()) return out;
		LocalDateTime now = LocalDateTime.now(SEOUL);
		Map<String, Map<String, Object>> done = records(applySq, day);
		if (done.get("FIX") != null) rows.add(line("FIX", "확정", null, done.get("FIX"), null));
		boolean linked = a.get("LINK_TOKEN") != null, att = false;
		for (Ev e : plan(at(day, null), times())) {
			Map<String, Object> r = done.get(e.code);
			boolean past = !now.isBefore(e.at.plusMinutes(GRACE)) || e.at.isBefore(at(chk.get("from"), e.at));
			if (r == null && e.rank == 1) { // 참석 확인 반복은 다음 한 번만 예약으로 보인다
				if (att || past || skipped(done)) continue;
				att = true;
			}
			String st = past ? "지남" : chk.get("absent") != null ? "불참이라 멈춤" : !open(e, chk) ? "이미 눌러 안 보냄" : !sends || !linked ? "안 보냄" : "예약";
			rows.add(line(e.code, e.label, e.at.format(DT), r, st));
		}
		for (Map.Entry<String, Map<String, Object>> e : done.entrySet()) if (e.getKey().matches("(CHG|CANCEL|R).*")) rows.add(line(e.getKey(), str(e.getValue().get("LABEL")), null, e.getValue(), null));
		return out;
	}

	private static Map<String, Object> line(String code, String label, String at, Map<String, Object> r, String st) {
		Map<String, Object> m = new HashMap<>();
		m.put("code", code);
		m.put("label", label);
		m.put("at", r == null || "SKIP".equals(r.get("RESULT_CD")) && at != null ? at : r.get("AT"));
		m.put("st", r == null ? st : resultName(str(r.get("RESULT_CD"))));
		m.put("err", r == null ? null : r.get("ERR_MSG"));
		m.put("sq", r == null ? null : r.get("TALK_SQ"));
		return m;
	}

	static String resultName(String c) { return "OK".equals(c) ? "받음" : "SENT".equals(c) ? "보냄" : "FAIL".equals(c) ? "실패" : "SKIP".equals(c) ? "뺌" : "보내는 중"; }

	/** 예약 빼기·되살리기 */
	void skip(Object applySq, String code, boolean skip) {
		Map<String, Object> a = row(applySq);
		require(code.matches("DAY|ATT\\d+|ARR|STA|END") && a.get("INTV_DT") != null, "뺄 수 없는 글입니다.");
		String key = a.get("INTV_DT") + "|" + (code.startsWith("ATT") ? "ATT0" : code); // 참석 확인은 반복까지 모두
		if (!skip) jdbc.update("DELETE FROM TB_EEP_RECRUIT_TALK_H WHERE APPLY_SQ = ? AND EVT_KEY = ? AND RESULT_CD = 'SKIP'", applySq, key);
		else require(jdbc.update("INSERT IGNORE INTO TB_EEP_RECRUIT_TALK_H (RECRUIT_SQ, APPLY_SQ, STAFF_SQ, EVT_KEY, TPL_CD, LABEL, RESULT_CD, REG_DT) VALUES (?, ?, ?, ?, '-', ?, 'SKIP', ?)",
				a.get("RECRUIT_SQ"), applySq, a.get("STAFF_SQ"), key, code.startsWith("ATT") ? "참석 확인" : code, now()) == 1, "이미 보낸 글입니다. 새로 고쳐 주세요.");
	}

	/** 보낸 글 다시 보내기(그때 내용 그대로, 번호는 지금 인사카드) */
	void again(Object applySq, Object talkSq) {
		require(on(), "알림톡이 꺼져 있습니다.");
		List<Map<String, Object>> l = jdbc.queryForList("SELECT TPL_CD, LABEL, PARAM_JSON FROM TB_EEP_RECRUIT_TALK_H WHERE TALK_SQ = ? AND APPLY_SQ = ? AND PARAM_JSON IS NOT NULL AND TPL_CD NOT IN ('intv_progress', 'intv_miss')", talkSq, applySq);
		require(!l.isEmpty(), "보낸 기록을 찾지 못했습니다.");
		Map<String, Object> a = row(applySq);
		require(a.get("INTV_DT") != null, "인터뷰 일정이 없습니다.");
		String label = str(l.get(0).get("LABEL"));
		insert(a, a.get("INTV_DT") + "|R" + stamp(), str(l.get(0).get("TPL_CD")), label.endsWith("(다시)") ? label : label + " (다시)", str(a.get("STAFF_NM")), tel(a.get("PHONE")), str(l.get(0).get("PARAM_JSON")));
	}

	// ── 보내기 ──

	private void queue(Map<String, Object> a, String key, String tpl, String label, boolean toMgr, Map<String, Object> extra) {
		Map<String, Object> chk = parse(str(a.get("LINK_CHK")));
		Map<String, Object> p = params(tpl, a, chk, extra, toMgr || TPL.get(tpl).contains("영업담당자") ? mgr(str(chk.get("sendNm")), str(chk.get("sendTel"))) : "");
		insert(a, key, tpl, label, toMgr ? str(chk.get("sendNm")) : str(a.get("STAFF_NM")), tel(toMgr ? chk.get("sendTel") : a.get("PHONE")), json(p));
	}

	private void insert(Map<String, Object> a, String key, String tpl, String label, String toNm, String tel, String param) {
		boolean ok = tel.matches("01\\d{8,9}");
		String why = ok ? null : tel.isEmpty() ? "휴대폰 번호 없음" : "휴대폰 번호가 아님";
		int n = jdbc.update("INSERT IGNORE INTO TB_EEP_RECRUIT_TALK_H (RECRUIT_SQ, APPLY_SQ, STAFF_SQ, EVT_KEY, TPL_CD, LABEL, TO_NM, TO_TEL, PARAM_JSON, RESULT_CD, ERR_MSG, REG_DT) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
				a.get("RECRUIT_SQ"), a.get("APPLY_SQ"), a.get("STAFF_SQ"), key, tpl, label, cut(toNm, 100), cut(tel, 20), param, ok ? "READY" : "FAIL", why, now());
		if (n == 1 && !ok) warn(a.get("APPLY_SQ") + "|" + key, label, why, a.get("RECRUIT_SQ"));
		if (n == 1 && ok) pool.submit(this::flush);
	}

	/** 글에 넣을 값. 빈 값은 「해당 없음」(변수가 비면 발송이 거절된다) */
	static Map<String, Object> params(String tpl, Map<String, Object> a, Map<String, Object> chk, Map<String, Object> extra, String mgr) {
		Map<String, Object> v = new HashMap<>();
		String day = str(a.get("INTV_DT"));
		v.put("이름", a.get("STAFF_NM"));
		v.put("고객사", a.get("CLIENT_NM"));
		v.put("일시", when(day));
		v.put("방식", RecruitService.wayName(str(a.get("INTV_WAY"))));
		v.put("장소", a.get("INTV_PLACE"));
		v.put("인터뷰담당자", (str(a.get("INTV_MGR_NM")) + " " + str(a.get("INTV_MGR_TEL"))).trim());
		v.put("안내", a.get("INTV_GUIDE"));
		v.put("영업담당자", mgr);
		v.put("영업연락처", chk.get("sendTel"));
		v.put("연락처", a.get("PHONE"));
		v.put("링크", a.get("LINK_TOKEN"));
		v.put("모집번호", a.get("RECRUIT_SQ"));
		if (!day.isEmpty()) v.put("작성기한", dayName(LocalDate.parse(day.substring(0, 10)).plusDays(3)));
		if (extra != null) v.putAll(extra);
		Map<String, Object> out = new LinkedHashMap<>();
		for (String k : TPL.get(tpl)) out.put(k, str(v.get(k)).trim().isEmpty() ? NONE : str(v.get(k)).trim());
		return out;
	}

	/** 담당자 이름 + 직급(인사카드에 이름과 번호가 같은 사람이 있을 때) */
	private String mgr(String nm, String tel) {
		if (nm.isEmpty()) return "";
		List<String> l = jdbc.queryForList("SELECT IFNULL(POSITION_NM, '') FROM TB_EEP_HR_STAFF_M WHERE STAFF_NM = ? AND REPLACE(REPLACE(IFNULL(PHONE, ''), '-', ''), ' ', '') = ? LIMIT 1", String.class, nm, tel(tel));
		return l.isEmpty() ? nm : (nm + " " + l.get(0)).trim();
	}

	/** READY 를 하나씩 잡아(로컬 실행이 같은 DB 로 돌아도 한쪽만) 보낸다. 응답이 끊긴 것은 갔는지 모르므로 다시 보내지 않는다 */
	void flush() {
		try {
			if (!on()) return;
			String old = LocalDateTime.now(SEOUL).minusMinutes(30).format(DT);
			jdbc.update("UPDATE TB_EEP_RECRUIT_TALK_H SET RESULT_CD = 'FAIL', ERR_MSG = '제때 보내지 못해 멈춤' WHERE RESULT_CD = 'READY' AND REG_DT < ?", old);
			jdbc.update("UPDATE TB_EEP_RECRUIT_TALK_H SET RESULT_CD = 'FAIL', ERR_MSG = '보내는 중 끊김(갔는지 확인 안 됨)' WHERE RESULT_CD = 'SENDING' AND SEND_DT < ?", old);
			for (Map<String, Object> r : jdbc.queryForList("SELECT TALK_SQ, RECRUIT_SQ, TPL_CD, LABEL, TO_TEL, PARAM_JSON FROM TB_EEP_RECRUIT_TALK_H WHERE RESULT_CD = 'READY' ORDER BY TALK_SQ LIMIT 100")) {
				if (jdbc.update("UPDATE TB_EEP_RECRUIT_TALK_H SET RESULT_CD = 'SENDING', SEND_DT = ? WHERE TALK_SQ = ? AND RESULT_CD = 'READY'", now(), r.get("TALK_SQ")) == 0) continue;
				String req = null, err = null;
				try {
					req = send(r);
				} catch (RuntimeException e) {
					err = e instanceof IllegalArgumentException ? e.getMessage() : e.getClass().getSimpleName();
				}
				jdbc.update("UPDATE TB_EEP_RECRUIT_TALK_H SET RESULT_CD = ?, REQ_ID = ?, ERR_MSG = ? WHERE TALK_SQ = ?", err == null ? "SENT" : "FAIL", req, cut(err, 300), r.get("TALK_SQ"));
				if (err != null) warn(str(r.get("TALK_SQ")), str(r.get("LABEL")), err, r.get("RECRUIT_SQ"));
			}
		} catch (RuntimeException e) {
			log.error("알림톡 발송 실패: {}", e.getClass().getSimpleName());
		}
	}

	/** @return 요청 ID */
	private String send(Map<String, Object> r) {
		Map<String, Object> to = new HashMap<>(), body = new HashMap<>(), resend = new HashMap<>();
		resend.put("isResend", false); // 문자 대체 발송은 쓰지 않는다
		to.put("recipientNo", r.get("TO_TEL"));
		to.put("templateParameter", parse(str(r.get("PARAM_JSON"))));
		to.put("resendParameter", resend);
		body.put("senderKey", secretConf(CONF_SENDER));
		body.put("templateCode", r.get("TPL_CD"));
		body.put("recipientList", Arrays.asList(to));
		Map<?, ?> msg = (Map<?, ?>) call(HttpMethod.POST, secretConf(CONF_APP), secretConf(CONF_SECRET), "/messages", body, "est-talk-" + r.get("TALK_SQ")).get("message");
		require(msg != null && msg.get("sendResults") instanceof List && !((List<?>) msg.get("sendResults")).isEmpty(), "NHN 응답을 읽지 못함");
		Map<?, ?> one = (Map<?, ?>) ((List<?>) msg.get("sendResults")).get(0);
		require("0".equals(str(one.get("resultCode"))), "거절: " + str(one.get("resultMessage")));
		return str(msg.get("requestId"));
	}

	/** 카카오가 실제로 전했는지 확인. 하루가 지나도 모르면 「보냄」으로 둔다 */
	void results() {
		try {
			for (Map<String, Object> r : jdbc.queryForList("SELECT TALK_SQ, RECRUIT_SQ, LABEL, REQ_ID FROM TB_EEP_RECRUIT_TALK_H WHERE RESULT_CD = 'SENT' AND SEND_DT > ? ORDER BY TALK_SQ LIMIT 50", LocalDateTime.now(SEOUL).minusDays(1).format(DT))) {
				Map<?, ?> m = (Map<?, ?>) call(HttpMethod.GET, secretConf(CONF_APP), secretConf(CONF_SECRET), "/messages/" + r.get("REQ_ID") + "/1", null, null).get("message");
				String st = m == null ? "" : str(m.get("messageStatus"));
				if ("COMPLETED".equals(st)) jdbc.update("UPDATE TB_EEP_RECRUIT_TALK_H SET RESULT_CD = 'OK' WHERE TALK_SQ = ?", r.get("TALK_SQ"));
				if (!"FAILED".equals(st) && !"CANCEL".equals(st)) continue;
				String why = str(m.get("resultCodeName")).isEmpty() ? "카카오톡으로 전하지 못함" : str(m.get("resultCodeName"));
				jdbc.update("UPDATE TB_EEP_RECRUIT_TALK_H SET RESULT_CD = 'FAIL', ERR_MSG = ? WHERE TALK_SQ = ?", cut(why, 300), r.get("TALK_SQ"));
				warn(str(r.get("TALK_SQ")), str(r.get("LABEL")), why, r.get("RECRUIT_SQ"));
			}
		} catch (RuntimeException e) {
			log.warn("알림톡 결과 확인 실패: {}", e.getClass().getSimpleName());
		}
	}

	/** 못 보낸 것을 연결된 시스템 관리자 텔레그램으로. 시크릿 직원이 있을 수 있어 이름은 적지 않는다 */
	private void warn(String key, String label, String why, Object recruitSq) {
		try {
			telegram.notice("RC_TALK", cut(Integer.toHexString(key.hashCode()) + "-" + key.replaceAll("\\D", ""), 20), "⚠ 인터뷰 알림톡을 보내지 못했습니다 · " + label + "\n이유: " + why, RecruitService.PAGE + "?open=" + recruitSq);
		} catch (RuntimeException e) {
			log.warn("알림톡 실패 알림을 보내지 못함: {}", e.getClass().getSimpleName());
		}
	}

	/** 앱 키가 주소에 들어가므로 오류에 주소를 남기지 않는다 */
	private Map<?, ?> call(HttpMethod method, String app, String secret, String path, Object body, String idem) {
		HttpHeaders h = new HttpHeaders();
		h.setContentType(new MediaType("application", "json", java.nio.charset.StandardCharsets.UTF_8));
		h.set("X-Secret-Key", secret);
		if (idem != null) h.set("X-NC-API-IDEMPOTENCY-KEY", idem);
		Map<?, ?> res;
		try {
			byte[] raw = rest.exchange(java.net.URI.create(api + "/alimtalk/v2.3/appkeys/" + app + path), method, new HttpEntity<>(body == null ? null : om.writeValueAsBytes(body), h), byte[].class).getBody();
			res = om.readValue(raw, Map.class);
		} catch (HttpStatusCodeException e) {
			throw new IllegalArgumentException("NHN 오류 " + e.getStatusCode().value() + (e.getStatusCode().value() == 401 || e.getStatusCode().value() == 403 ? " (키를 확인해 주세요)" : ""));
		} catch (java.io.IOException e) {
			throw new IllegalArgumentException("NHN 응답을 읽지 못함");
		} catch (org.springframework.web.client.ResourceAccessException e) {
			throw new IllegalArgumentException("NHN 응답 없음(갔는지 확인 안 됨)");
		}
		Map<?, ?> head = (Map<?, ?>) res.get("header");
		require(head != null && Boolean.TRUE.equals(head.get("isSuccessful")), "NHN 오류: " + (head == null ? "응답 없음" : str(head.get("resultMessage"))));
		return res;
	}

	// ── 공통 ──

	/** 「12/28(월) 14:00」 */
	static String when(Object at) {
		String s = str(at);
		return s.length() < 16 ? "" : dayName(LocalDate.parse(s.substring(0, 10))) + " " + s.substring(11, 16);
	}

	static String dayName(LocalDate d) { return d.getMonthValue() + "/" + d.getDayOfMonth() + "(" + "월화수목금토일".charAt(d.getDayOfWeek().getValue() - 1) + ")"; }

	private static String tel(Object v) { return str(v).replaceAll("\\D", ""); }

	static String mask(String tel) { return tel.length() < 10 ? "" : tel.substring(0, 3) + "-****-" + tel.substring(tel.length() - 4); }

	private static String now() { return LocalDateTime.now(SEOUL).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")); }

	private static String stamp() { return LocalDateTime.now(SEOUL).format(DateTimeFormatter.ofPattern("yyMMddHHmm")); }

	private static Map<String, Object> extra(Object... kv) {
		Map<String, Object> m = new HashMap<>();
		for (int i = 0; i < kv.length; i += 2) m.put(str(kv[i]), kv[i + 1]);
		return m;
	}

	private String secretConf(String key) {
		String v = conf(key);
		return v == null ? null : RrnCipher.decrypt(v);
	}

	private String conf(String key) {
		List<String> r = jdbc.queryForList("SELECT CONF_VAL FROM TB_EEP_CAL_CONF_M WHERE CONF_KEY = ?", String.class, key);
		return r.isEmpty() || r.get(0) == null || r.get(0).isEmpty() ? null : r.get(0);
	}

	private void saveConf(String key, String val) {
		jdbc.update("INSERT INTO TB_EEP_CAL_CONF_M (CONF_KEY, CONF_VAL, UPDT_DT) VALUES (?, ?, NOW()) ON DUPLICATE KEY UPDATE CONF_VAL = VALUES(CONF_VAL), UPDT_DT = NOW()", key, val);
	}

	@SuppressWarnings("unchecked")
	private Map<String, Object> parse(String raw) {
		try {
			Object o = raw == null || raw.trim().isEmpty() ? null : om.readValue(raw, Object.class);
			return o instanceof Map ? new LinkedHashMap<>((Map<String, Object>) o) : new LinkedHashMap<>();
		} catch (java.io.IOException e) {
			throw new IllegalArgumentException("값을 읽지 못했습니다.");
		}
	}

	private String json(Object o) {
		try {
			return om.writeValueAsString(o);
		} catch (com.fasterxml.jackson.core.JsonProcessingException e) {
			throw new IllegalStateException(e);
		}
	}

	private static String str(Object v) { return v == null ? "" : v.toString(); }

	private static int num(Object v) { return Integer.parseInt(str(v)); }

	private static String cut(String s, int n) { return s == null || s.length() <= n ? s : s.substring(0, n); }

	private static void require(boolean ok, String message) {
		if (!ok) throw new IllegalArgumentException(message);
	}
}
