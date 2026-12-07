package com.eep.bo.deploy.service;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.PostConstruct;
import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 투입현황 마감(12/7 사용자: 급여관리처럼). 마감하는 순간 그 달에 걸친 투입 건(사람·단가·날짜·업체)과 그 건들의 월별 단가를 SNAP 에 그대로 저장하고,
 * 마감된 달을 볼 때는 화면이 지금 값 대신 이 값을 쓴다(나중에 투입 건을 고쳐도 마감된 달은 그대로). 해제는 사유와 함께 이력(_H)에 남는다.
 */
@Service
public class DeployCloseService {

	private static final ObjectMapper JSON = new ObjectMapper();

	private JdbcTemplate jdbc;

	@Autowired
	private BoDeployService deploys;

	@Autowired
	public void setDataSource(@Qualifier("dataSource") DataSource ds) {
		jdbc = new JdbcTemplate(ds);
	}

	@PostConstruct
	public void ensureSchema() {
		try {
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_DEPLOY_CLOSE_M (YM CHAR(7) NOT NULL PRIMARY KEY, SNAP LONGTEXT NOT NULL, EMPLY_ID VARCHAR(50), CLOSE_DT DATETIME NOT NULL)"
					+ " DEFAULT CHARSET=utf8mb4 COMMENT='투입현황 마감(그 달 투입 건 스냅샷)'");
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_DEPLOY_CLOSE_H (H_SQ INT NOT NULL AUTO_INCREMENT PRIMARY KEY, YM CHAR(7) NOT NULL, ACT_CD VARCHAR(10) NOT NULL, REASON VARCHAR(1000),"
					+ " EMPLY_ID VARCHAR(50), REG_DT DATETIME NOT NULL, KEY IX_DEPLOY_CLOSE_H (YM)) DEFAULT CHARSET=utf8mb4 COMMENT='투입현황 마감·해제 이력'");
		} catch (RuntimeException e) {
			System.out.println("DEPLOY_CLOSE_SCHEMA_ERROR " + e.getClass().getSimpleName());
		}
	}

	/** 마감된 달 → { CLOSE_DT, EMPLY_NM } */
	public Map<String, Object> closedMonths() {
		Map<String, Object> out = new LinkedHashMap<>();
		jdbc.queryForList("SELECT C.YM, DATE_FORMAT(C.CLOSE_DT, '%Y-%m-%d %H:%i') AS CLOSE_DT, IFNULL((SELECT E.EMPLY_NM FROM TB_EEP_EMPLY_M E WHERE E.EMPLY_ID = C.EMPLY_ID LIMIT 1), C.EMPLY_ID) AS EMPLY_NM"
				+ " FROM TB_EEP_DEPLOY_CLOSE_M C ORDER BY C.YM").forEach(r -> {
					Map<String, Object> v = new HashMap<>(r);
					out.put(String.valueOf(r.get("YM")), v);
				});
		return out;
	}

	/** 마감 때 저장한 { all: 그 달에 걸친 투입 건, prices: 그 건들의 월별 단가 }. 마감 안 된 달이면 null */
	@SuppressWarnings("unchecked")
	public Map<String, Object> snap(String ym, boolean canPay) {
		month(ym);
		List<String> s = jdbc.queryForList("SELECT SNAP FROM TB_EEP_DEPLOY_CLOSE_M WHERE YM = ?", String.class, ym);
		if (s.isEmpty()) return null;
		Map<String, Object> out;
		try {
			out = JSON.readValue(s.get(0), Map.class);
		} catch (java.io.IOException e) {
			throw new IllegalStateException("마감 자료를 읽지 못했습니다.");
		}
		if (!canPay) { // deployList(false) 와 같이 금액은 뺀다
			((List<Map<String, Object>>) out.get("all")).forEach(r -> r.keySet().removeAll(java.util.Arrays.asList("SALE_PRICE", "COST_PRICE", "CLIENT_DIRECT_CD", "CLIENT_DIRECT_AMT")));
			out.put("prices", new HashMap<>());
		}
		return out;
	}

	@SuppressWarnings("unchecked")
	public void close(String ym, String loginId) {
		YearMonth m = month(ym);
		if (!jdbc.queryForList("SELECT YM FROM TB_EEP_DEPLOY_CLOSE_M WHERE YM = ?", ym).isEmpty()) throw new IllegalArgumentException("이미 마감된 달입니다.");
		Map<String, Object> src = deploys.deployList(true);
		String first = m.atDay(1).toString(), last = m.atEndOfMonth().toString();
		List<Map<String, Object>> rows = new ArrayList<>();
		Set<String> ids = new HashSet<>();
		for (Map<String, Object> r : (List<Map<String, Object>>) src.get("all")) {
			String s = day(r.get("START_DT")), e = day(r.get("END_DT"));
			if (s.isEmpty() || s.compareTo(last) > 0 || (!e.isEmpty() && e.compareTo(first) < 0)) continue;
			Map<String, Object> x = new LinkedHashMap<>();
			r.forEach((k, v) -> x.put(k, v instanceof java.util.Date ? v.toString() : v)); // 날짜는 화면과 같은 yyyy-MM-dd 글로
			rows.add(x);
			ids.add(String.valueOf(r.get("DEPLOY_SQ")));
		}
		Map<String, Object> prices = new HashMap<>();
		((Map<Object, Object>) src.get("prices")).forEach((k, v) -> { if (ids.contains(String.valueOf(k))) prices.put(String.valueOf(k), v); });
		Map<String, Object> snap = new HashMap<>();
		snap.put("all", rows);
		snap.put("prices", prices);
		try {
			jdbc.update("INSERT INTO TB_EEP_DEPLOY_CLOSE_M (YM, SNAP, EMPLY_ID, CLOSE_DT) VALUES (?, ?, ?, NOW())", ym, JSON.writeValueAsString(snap), loginId);
		} catch (com.fasterxml.jackson.core.JsonProcessingException e) {
			throw new IllegalStateException("마감 자료를 만들지 못했습니다.");
		}
		log(ym, "CLOSE", null, loginId);
	}

	public void reopen(String ym, String reason, String loginId) {
		month(ym);
		reason = reason == null ? "" : reason.trim();
		if (reason.isEmpty()) throw new IllegalArgumentException("마감 해제 사유를 입력해 주세요.");
		if (reason.length() > 1000) throw new IllegalArgumentException("사유는 1000자까지 적을 수 있습니다.");
		if (jdbc.update("DELETE FROM TB_EEP_DEPLOY_CLOSE_M WHERE YM = ?", ym) == 0) throw new IllegalArgumentException("마감된 달이 아닙니다.");
		log(ym, "REOPEN", reason, loginId);
	}

	/** 마감·해제 이력(최근부터) */
	public List<Map<String, Object>> history(String ym) {
		month(ym);
		return jdbc.queryForList("SELECT H.ACT_CD, H.REASON, DATE_FORMAT(H.REG_DT, '%Y-%m-%d %H:%i') AS REG_DT, IFNULL((SELECT E.EMPLY_NM FROM TB_EEP_EMPLY_M E WHERE E.EMPLY_ID = H.EMPLY_ID LIMIT 1), H.EMPLY_ID) AS EMPLY_NM"
				+ " FROM TB_EEP_DEPLOY_CLOSE_H H WHERE H.YM = ? ORDER BY H.H_SQ DESC", ym);
	}

	private void log(String ym, String act, String reason, String loginId) {
		jdbc.update("INSERT INTO TB_EEP_DEPLOY_CLOSE_H (YM, ACT_CD, REASON, EMPLY_ID, REG_DT) VALUES (?, ?, ?, ?, NOW())", ym, act, reason, loginId);
	}

	private static YearMonth month(String ym) {
		try {
			return YearMonth.parse(ym);
		} catch (RuntimeException e) {
			throw new IllegalArgumentException("기준월이 올바르지 않습니다.");
		}
	}

	private static String day(Object v) {
		String s = v == null ? "" : v.toString().trim();
		return s.length() > 10 ? s.substring(0, 10) : s;
	}
}
