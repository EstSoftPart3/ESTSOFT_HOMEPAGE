package com.eep.mapper;

import java.util.List;
import java.util.Map;

import org.mybatis.spring.annotation.MapperScan;

/** 장비관리 Mapper. 표는 sql/equipment.sql */
@MapperScan
public interface BoEquipmentMapper {

	public List<Map<String, Object>> selectEquipmentList();
	public List<Map<String, Object>> selectStaffOptions();
	public List<String> selectActiveNos(Map<String, Object> param);
	public int insertEquipment(Map<String, Object> param);
	public int updateEquipmentField(Map<String, Object> param);
	public int deleteEquipment(Map<String, Object> param);				//대여이력이 없는 장비만
	public int updateEquipmentRented(Map<String, Object> param);		//보관중 -> 대여중
	public int updateEquipmentDisposed(Map<String, Object> param);		//STATUS_CD 로 폐기·분실

	public List<Map<String, Object>> selectRentList(Map<String, Object> param);
	public int insertRent(Map<String, Object> param);
	public int updateRentField(Map<String, Object> param);
	public int updateRentStaff(Map<String, Object> param);				//RENT_SQ 의 직원 연결(STAFF_SQ, 빈 값이면 끊음)
	public int closeRent(Map<String, Object> param);					//RENT_SQ 반납
	public int updateEquipmentReturned(Map<String, Object> param);		//RENT_SQ 의 장비를 보관중으로
	public int insertIssueByRent(Map<String, Object> param);
	public int closeRentByEquipment(Map<String, Object> param);			//분실 처리 때 진행 중 대여를 닫는다

	public int insertIssue(Map<String, Object> param);					//장비 메모로 남긴다(EQP_SQ, CONTENT)

	public List<Map<String, Object>> selectFileList(Map<String, Object> param);
	public int insertFile(Map<String, Object> param);
	public int deleteFile(Map<String, Object> param);

	public List<Map<String, Object>> selectStaffEquipment(Map<String, Object> param);
	public int insertReturnMemoByStaff(Map<String, Object> param);			//STAFF_SQ 의 대여 중 장비마다 반납 메모 (END_DT, CONTENT)
	public int updateEquipmentReturnedByStaff(Map<String, Object> param);	//STAFF_SQ 의 대여 중 장비 -> 보관중
	public int closeRentsByStaff(Map<String, Object> param);				//STAFF_SQ 의 대여 중 기록 반납 (END_DT)

	public Map<String, Object> selectOpenAudit();
	public List<Map<String, Object>> selectAuditList();
	public int insertAudit(Map<String, Object> param);
	public int insertAuditDetail(Map<String, Object> param);
	public int insertAuditMissing(Map<String, Object> param);			//진행 중 회차에 빠진 장비 추가
	public int updateAuditHolders(Map<String, Object> param);			//진행 중 회차 미응답·미발송 줄을 지금 대여자로
	public List<Map<String, Object>> selectAuditDetail(Map<String, Object> param);
	public List<Map<String, Object>> selectEqpAudits(Map<String, Object> param);		//EQP_SQ. 장비카드 전수조사 이력
	public List<Map<String, Object>> selectAuditExcl();								//조사 제외 장비(지금 기준)
	public int updateAuditResult(Map<String, Object> param);			//담당자 입력. 진행 중 회차만
	public int updateAuditResults(Map<String, Object> param);			//AUDIT_SQ, EQP_SQS[], RESULT_CD 일괄. 메모는 그대로, 진행 중 회차만
	public int updateAuditSelf(Map<String, Object> param);				//본인 응답. 진행 중 회차의 본인 행만
	public int closeAudit(Map<String, Object> param);
	public Map<String, Object> selectAuditOne(Map<String, Object> param);		//AUDIT_SQ
	public List<Map<String, Object>> selectAuditTargets(Map<String, Object> param);	//AUDIT_SQ 의 대여자별 대수·메일 주소·발송·제출
	public int saveAuditLink(Map<String, Object> param);				//AUDIT_SQ, STAFF_SQ, TOKEN_HASH, MAIL_ADDR. 다시 보내면 토큰을 바꾼다
	public int markAuditLinkSent(Map<String, Object> param);			//AUDIT_SQ, STAFF_SQ
	public Map<String, Object> selectAuditLink(Map<String, Object> param);		//TOKEN_HASH
	public List<Map<String, Object>> selectAuditLinkRows(Map<String, Object> param);	//AUDIT_SQ, STAFF_SQ 의 조사 장비
	public int updateAuditByLink(Map<String, Object> param);			//링크 제출. 진행 중 회차의 그 사람 행만
	public int submitAuditLink(Map<String, Object> param);				//AUDIT_SQ, STAFF_SQ
	public String selectLoginMail(Map<String, Object> param);			//EMPLY_ID 의 메일(전수조사 시험 발송)
	public int updateLastCheck(Map<String, Object> param);

	public List<Map<String, Object>> selectGroupRents(Map<String, Object> param);
	public Map<String, Object> selectSign(Map<String, Object> param);
	public int insertSign(Map<String, Object> param);
	public String selectSeal();
	public int saveSeal(Map<String, Object> param);

	public Map<String, Object> selectStaffByLogin(Map<String, Object> param);
	public List<Map<String, Object>> selectMyRents(Map<String, Object> param);
}
