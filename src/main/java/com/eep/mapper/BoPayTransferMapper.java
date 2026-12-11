package com.eep.mapper;

import java.util.List;
import java.util.Map;

/** 급여관리 「급여이체」 탭: 직원·거래처 계좌(읽기만) */
public interface BoPayTransferMapper {
	public List<Map<String, Object>> selectStaffBanks();	//STAFF_SQ, BANK_NM, ACCOUNT_ENC(암호문)
	public List<String> selectRestStaff(String ym);			//그 달 휴직 중인 STAFF_SQ
	public List<Map<String, Object>> selectPartnerBanks();	//PARTNER_NM, BANK_NM, ACCOUNT_NO, ACCOUNT_HOLDER
	public int updatePartnerBank(Map<String, Object> p);	//PARTNER_NM 인 거래처의 BANK_NM·ACCOUNT_NO (급여이체 ✎ 수정)
}
