package com.eep.mapper;

import java.util.List;
import java.util.Map;

/** 급여명세서: 보내는 메일 설정, 설정 이력, 발송 이력. 표는 sql/payslip.sql */
public interface BoPayslipMapper {
	public List<Map<String, Object>> selectStaffInfo();							//STAFF_SQ, 이름·직급·부서·입사일·개인 메일·주민번호(암호문)
	public List<Map<String, Object>> selectP4hStaff(String ym);					//그 달 P4H 계약이 있는 사람의 주민번호·은행·계좌(암호문)
	public Map<String, Object> selectMailConf(String kind);						//KIND_CD 의 마지막 문구(P4H 원천세 메일)
	public List<Map<String, Object>> selectMailLogs(String channel);			//CHANNEL 의 보낸 기록 50건
	public String selectEmplyEmail(Map<String, Object> param);					//EMPLY_ID 의 계정 메일(시험 발송 받는 곳)
	public Map<String, Object> selectConf();									//메일 문구 SUBJECT, BODY (계정은 BoMailMapper)
	public int updateConfBody(Map<String, Object> param);						//SUBJECT, BODY
	public int insertConfHist(Map<String, Object> param);						//KIND_CD, SUMMARY, SUBJECT, BODY, EMPLY_ID
	public List<Map<String, Object>> selectConfHist();							//최근 50건 (본문 제외)
	public Map<String, Object> selectConfHistOne(Map<String, Object> param);	//HIST_SQ 의 SUBJECT, BODY
	public int insertLog(Map<String, Object> param);							//YM, STAFF_SQ, CHANNEL, TO_ADDR, RESULT, ERROR_MSG, EMPLY_ID
	public List<Map<String, Object>> selectLastLogs(Map<String, Object> param);	//YM → 사람별 마지막 발송
	public List<Map<String, Object>> selectLogs(Map<String, Object> param);		//YM, STAFF_SQ
	public Map<String, Object> selectTaxConf();									//세무서 자료 메일: 마지막 TAX 설정(TO_ADDR, SUBJECT, BODY)
	public Map<String, Object> selectTaxExtra(Map<String, Object> param);		//KIND_CD(TAXCC·TAXNOTE), SUMMARY(없으면 종류의 마지막 줄)
	public List<Map<String, Object>> selectTaxLogs();							//세무서 자료 발송 최근 50건
}
