package com.eep.bo.deploy.service;

import java.util.HashMap;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** 정규직 소득세 간이세액표용 사람별 공제대상가족 수(본인 포함)·8~20세 자녀 수. 없으면 1명·0명 (12/1) */
@Service
public class PayTaxInfoService {

	private JdbcTemplate jdbc;

	@Autowired
	public void setDataSource(@Qualifier("dataSource") DataSource dataSource) {
		jdbc = new JdbcTemplate(dataSource);
	}

	@javax.annotation.PostConstruct
	public void ensureSchema() {
		try {
			jdbc.execute("CREATE TABLE IF NOT EXISTS TB_EEP_PAY_TAX_R (STAFF_SQ INT NOT NULL PRIMARY KEY, FAMILY_CNT INT NOT NULL DEFAULT 1, CHILD_CNT INT NOT NULL DEFAULT 0,"
					+ " UPDT_EMPLY_ID VARCHAR(50) NULL, UPDT_DT DATETIME NULL) COMMENT='근로소득 간이세액 공제대상가족·자녀 수'");
			jdbc.execute("ALTER TABLE TB_EEP_PAY_TAX_R ADD COLUMN IF NOT EXISTS REF_WAY_CD VARCHAR(10) NULL COMMENT '퇴사한 추천인 추천비 지급 방식: CORP·BIZ 사업자(매입), PERSON 개인 3.3%(급여)'");
		} catch (RuntimeException e) {
			System.out.println("PAY_TAX_SCHEMA " + e.getClass().getSimpleName());
		}
	}

	/** STAFF_SQ(문자) → 추천비 지급 방식(CORP·BIZ·PERSON). 없으면 사업자(CORP)로 본다 (12/2) */
	public Map<String, String> refWays() {
		Map<String, String> out = new HashMap<>();
		jdbc.queryForList("SELECT STAFF_SQ, REF_WAY_CD FROM TB_EEP_PAY_TAX_R WHERE REF_WAY_CD IS NOT NULL").forEach(r -> out.put(String.valueOf(r.get("STAFF_SQ")), String.valueOf(r.get("REF_WAY_CD"))));
		return out;
	}

	public void saveRefWay(Object staffSq, String way, String loginId) {
		if (!"CORP".equals(way) && !"BIZ".equals(way) && !"PERSON".equals(way)) throw new IllegalArgumentException("지급 방식을 골라 주세요.");
		jdbc.update("INSERT INTO TB_EEP_PAY_TAX_R (STAFF_SQ, REF_WAY_CD, UPDT_EMPLY_ID, UPDT_DT) VALUES (?,?,?,NOW())"
				+ " ON DUPLICATE KEY UPDATE REF_WAY_CD = VALUES(REF_WAY_CD), UPDT_EMPLY_ID = VALUES(UPDT_EMPLY_ID), UPDT_DT = NOW()", staffSq, way, loginId);
	}

	/** STAFF_SQ(문자) → { 가족 수, 자녀 수 } */
	public Map<String, int[]> all() {
		Map<String, int[]> out = new HashMap<>();
		jdbc.queryForList("SELECT STAFF_SQ, FAMILY_CNT, CHILD_CNT FROM TB_EEP_PAY_TAX_R")
				.forEach(r -> out.put(String.valueOf(r.get("STAFF_SQ")), new int[] { ((Number) r.get("FAMILY_CNT")).intValue(), ((Number) r.get("CHILD_CNT")).intValue() }));
		return out;
	}

	public void save(Object staffSq, int fam, int child, String loginId) {
		if (fam < 1 || fam > 11 || child < 0 || child >= fam) throw new IllegalArgumentException("가족 수는 1~11명(본인 포함), 자녀 수는 가족 수보다 적어야 합니다.");
		jdbc.update("INSERT INTO TB_EEP_PAY_TAX_R (STAFF_SQ, FAMILY_CNT, CHILD_CNT, UPDT_EMPLY_ID, UPDT_DT) VALUES (?,?,?,?,NOW())"
				+ " ON DUPLICATE KEY UPDATE FAMILY_CNT = VALUES(FAMILY_CNT), CHILD_CNT = VALUES(CHILD_CNT), UPDT_EMPLY_ID = VALUES(UPDT_EMPLY_ID), UPDT_DT = NOW()", staffSq, fam, child, loginId);
	}
}
