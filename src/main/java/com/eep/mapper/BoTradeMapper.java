package com.eep.mapper;

import java.util.List;
import java.util.Map;

import org.mybatis.spring.annotation.MapperScan;

/** 영업 > 업체 - 매출관리·매입관리 */
@MapperScan
public interface BoTradeMapper {

	public int ensureSchema();

	public List<Map<String, Object>> selectPartners();
	public List<String> selectTypes(Map<String, Object> param);
	public List<Map<String, Object>> selectDeployLines(Map<String, Object> param);
	public List<Map<String, Object>> selectTrades(Map<String, Object> param);
	public List<Map<String, Object>> selectReferralBuyLines(Map<String, Object> param);	//퇴사한 추천인의 추천비(투입 건 없는 외부기타 급여 줄)
	public List<Map<String, Object>> selectLines(Map<String, Object> param);
	public List<Map<String, Object>> selectPrevLayout(Map<String, Object> param);
	public String selectIssueDt(Map<String, Object> param);
	public String selectTradeYm(Map<String, Object> param);

	public int insertTrade(Map<String, Object> param);
	public int updateTrade(Map<String, Object> param);
	public int deleteTrade(Map<String, Object> param);
	public int deleteLine(Map<String, Object> param);
	public int upsertLayout(Map<String, Object> param);
	public int upsertAmt(Map<String, Object> param);
	public int updateIssue(Map<String, Object> param);

	public int selectClosed(String ym);
	public int insertClose(Map<String, Object> param);
	public int deleteClose(String ym);
	public int insertRepeats(Map<String, Object> param);
	public int stopRepeat(Map<String, Object> param);

	public Map<String, Object> selectForm();
	public int upsertForm(Map<String, Object> param);
	public int deleteForm();
	public List<Map<String, Object>> selectSupplier();
	public int upsertSupplier(Map<String, Object> param);
	public List<Map<String, Object>> selectPartnerTax();
	public String selectTabOrder();
	public List<Map<String, Object>> selectHtbConf();
	public int upsertHtbConf(Map<String, Object> param);
	public int insertIssueH(Map<String, Object> param);
	public int updateIssueH(Map<String, Object> param);
	public List<Map<String, Object>> selectPendingIssueH(Map<String, Object> q);
	public List<Map<String, Object>> selectIssueH(String ym);
	public List<Map<String, Object>> selectAmends(String munseoId);	//그 장을 당초로 한 수정발급 기록

	public List<Map<String, Object>> selectIssueList(Map<String, Object> q);
	public int updatePartnerTaxEmail(Map<String, Object> param);
	public List<Map<String, Object>> selectPrevLines(Map<String, Object> param);
	public List<Map<String, Object>> selectPrevDeployAmt(Map<String, Object> param);
	public List<Map<String, Object>> selectPrevTradeAmt(Map<String, Object> param);
	public int upsertTabOrder(String v);
}
