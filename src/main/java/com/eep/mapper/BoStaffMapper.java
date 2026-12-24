package com.eep.mapper;

import java.util.List;
import java.util.Map;

import org.mybatis.spring.annotation.MapperScan;

@MapperScan
public interface BoStaffMapper {

	/**
	 * 직원 - 직원관리(인사카드) Mapper Interface
	 *
	 * **/

	public List<Map<String, Object>> selectPartnerOptions();						//업체관리에서 쓰는 업체(사업자프리 업체 고르기)
	public List<Map<String, Object>> selectStaffList();							//재직·퇴사 전체 (주민번호·계좌번호는 암호문 그대로)
	public String selectStaffSecret(Map<String, Object> param);					//STAFF_SQ, COL(RRN_ENC|ACCOUNT_ENC) 의 암호문
	public int insertStaff(Map<String, Object> param);							//등록 (STATUS_CD, STAFF_NM)
	public int updateStaffField(Map<String, Object> param);						//한 칸 수정 (FIELD 는 서비스의 허용 목록)
	public int deleteStaff(Map<String, Object> param);							//삭제
	public Map<String, Object> selectEmplyLinkCheck(Map<String, Object> param);	//VALUE 계정의 존재 수(ACCOUNT_CNT), STAFF_SQ 외 연결 수(TAKEN_CNT)

	public Map<String, Object> selectStaffOne(Map<String, Object> param);		//STAFF_SQ 한 명 (암호문 포함, 서버 안에서만 쓴다)
	public int updateStaffSecret(Map<String, Object> param);					//STAFF_SQ, SECRET_YN (계정 없는 직원의 시크릿)
	public int updateStaffFolder(Map<String, Object> param);					//STAFF_SQ, DRIVE_FOLDER_ID
	public List<Map<String, Object>> selectStaffDocList(Map<String, Object> param);	//STAFF_SQ 의 서류 파일
	public int insertStaffDoc(Map<String, Object> param);						//서류 파일 연결 (같은 파일·칸이면 무시)
	public int deleteStaffDoc(Map<String, Object> param);						//DOC_SQ, STAFF_SQ 연결 끊기 (드라이브 파일은 둔다)

	public int deleteStaffPrjAll(Map<String, Object> param);					//STAFF_SQ 의 수행이력 전부

	public List<Map<String, Object>> selectStaffItemList(Map<String, Object> param);	//STAFF_SQ 의 학력·교육·비상연락 추가 건
	public int insertStaffItem(Map<String, Object> param);						//추가 건 등록
	public int updateStaffItem(Map<String, Object> param);						//추가 건 수정 (ITEM_SQ, STAFF_SQ, ITEM_CD)
	public int deleteStaffItem(Map<String, Object> param);						//추가 건 삭제 (ITEM_SQ, STAFF_SQ)
	public int deleteStaffItemAll(Map<String, Object> param);					//STAFF_SQ 의 추가 건 전부

	public Map<String, Object> selectStaffByTrainee(Map<String, Object> param);	//TRN_SQ 로 만든 대기 카드 (STAFF_SQ, STATUS_CD, JOIN_DT). 없으면 null
	public int updateTraineeCard(Map<String, Object> param);					//TRN_SQ 카드의 재직 상태. ORG_NM 이 있으면 소속 교육생·신입을 그 값으로
	public int insertWaitFromTrainee(Map<String, Object> param);				//TRN_SQ 또는 INTV_SQ 교육생의 대기 카드. 이미 있으면 넣지 않는다
	public int insertWaitFromIntv(Map<String, Object> param);					//면접자(INTV_SQ)의 대기 카드. 이미 있거나 교육생인 신입이면 넣지 않는다
	public List<Map<String, Object>> selectSameWait(Map<String, Object> param);	//아직 등록 안 한 면접자(INTV_SQ)와 이름이 같은 대기자
	public int linkWaitToIntv(Map<String, Object> param);						//대기 카드(SAME_SQ)에 면접자(INTV_SQ)를 이어 준다
}
