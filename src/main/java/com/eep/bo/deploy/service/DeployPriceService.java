package com.eep.bo.deploy.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 투입 건의 월별 단가(12/1): 매출·계약단가가 달마다 바뀔 수 있다. 투입 건 칸의 단가 = 처음 단가,
 * 이 표의 줄 = 그 달(FROM_YM)부터 바뀐 단가. 그 달 단가 = FROM_YM ≤ 달 인 마지막 줄, 없으면 투입 건 칸.
 */
@Service
public class DeployPriceService {

	private JdbcTemplate jdbc;

	@Autowired
	public void setDataSource(@Qualifier("dataSource") DataSource dataSource) {
		jdbc = new JdbcTemplate(dataSource);
	}

	@javax.annotation.PostConstruct
	public void ensureSchema() {
		try {
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_DEPLOY_PRICE_R (DEPLOY_SQ INT NOT NULL, FROM_YM CHAR(7) NOT NULL, SALE_PRICE BIGINT NOT NULL, COST_PRICE BIGINT NOT NULL,"
					+ " UPDT_EMPLY_ID VARCHAR(50) NULL, UPDT_DT DATETIME NULL, PRIMARY KEY (DEPLOY_SQ, FROM_YM)) COMMENT='투입 건 월별 단가(그 달부터 바뀐 단가)'");
		} catch (RuntimeException e) {
			System.out.println("DEPLOY_PRICE_SCHEMA " + e.getClass().getSimpleName());
		}
	}

	/** 투입 건별 단가 줄(FROM_YM 오름차순) */
	public Map<String, List<Map<String, Object>>> all() {
		Map<String, List<Map<String, Object>>> out = new HashMap<>();
		jdbc.queryForList("SELECT DEPLOY_SQ, FROM_YM, SALE_PRICE, COST_PRICE FROM TB_EEP_DEPLOY_PRICE_R ORDER BY DEPLOY_SQ, FROM_YM")
				.forEach(r -> out.computeIfAbsent(String.valueOf(r.get("DEPLOY_SQ")), k -> new ArrayList<>()).add(r));
		return out;
	}

	/** 투입 건 d 의 SALE_PRICE·COST_PRICE 를 그 달 단가로 바꿔 넣는다(sync·목록 계산용 복사본에) */
	public static void apply(Map<String, Object> d, List<Map<String, Object>> rows, String ym) {
		if (rows == null) return;
		for (Map<String, Object> r : rows) {
			if (String.valueOf(r.get("FROM_YM")).compareTo(ym) > 0) break;
			d.put("SALE_PRICE", r.get("SALE_PRICE"));
			d.put("COST_PRICE", r.get("COST_PRICE"));
		}
	}

	/** field(SALE_PRICE·COST_PRICE)를 fromYm 부터 v 로. 그 달 줄이 없으면 그 달 단가로 새 줄, 뒤 달 줄들도 같은 칸을 v 로 */
	public void saveFrom(Map<String, Object> deploy, String fromYm, String field, long v, String loginId) {
		Object sq = deploy.get("DEPLOY_SQ");
		Map<String, Object> at = new HashMap<>(deploy);
		apply(at, all().get(String.valueOf(sq)), fromYm);
		at.put(field, v);
		jdbc.update("INSERT INTO TB_EEP_DEPLOY_PRICE_R (DEPLOY_SQ, FROM_YM, SALE_PRICE, COST_PRICE, UPDT_EMPLY_ID, UPDT_DT) VALUES (?,?,?,?,?,NOW())"
				+ " ON DUPLICATE KEY UPDATE SALE_PRICE = VALUES(SALE_PRICE), COST_PRICE = VALUES(COST_PRICE), UPDT_EMPLY_ID = VALUES(UPDT_EMPLY_ID), UPDT_DT = NOW()",
				sq, fromYm, BoPayrollService.n(at.get("SALE_PRICE")), BoPayrollService.n(at.get("COST_PRICE")), loginId);
		jdbc.update("UPDATE TB_EEP_DEPLOY_PRICE_R SET " + ("SALE_PRICE".equals(field) ? "SALE_PRICE" : "COST_PRICE") + " = ?, UPDT_EMPLY_ID = ?, UPDT_DT = NOW() WHERE DEPLOY_SQ = ? AND FROM_YM > ?", v, loginId, sq, fromYm);
	}

	/** 투입 전체로 고친 칸: 달별 줄들의 같은 칸도 v 로 */
	public void saveAll(Object deploySq, String field, long v) {
		jdbc.update("UPDATE TB_EEP_DEPLOY_PRICE_R SET " + ("SALE_PRICE".equals(field) ? "SALE_PRICE" : "COST_PRICE") + " = ? WHERE DEPLOY_SQ = ?", v, deploySq);
	}
}
