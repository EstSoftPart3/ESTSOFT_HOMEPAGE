package com.eep.bo.hr.service;

import java.util.List;
import java.util.Map;

public interface BoHrService {

	/**
	 * 업무툴 - 면접·교육생 관리 Service
	 * 값이 잘못되면 IllegalArgumentException(사용자에게 보여줄 메시지)을 던진다
	 *
	 * **/

	List<Map<String, Object>> CodeList();										//셀렉트박스 코드
	List<Map<String, Object>> IntvList();										//면접자 전체 목록
	void IntvSave(Map<String, Object> param);									//면접자 등록·수정
	void IntvDelete(Map<String, Object> param);									//면접자 삭제
	Map<String, Object> ReadResume(byte[] pdf, String fileName);				//이력서·프로필 파일에서 면접자 칸 값 읽기(저장 안 함). KIND 는 서류 종류
	void IntvResumeSave(Object intvSq, String kind, String fileName, byte[] data);	//면접자 서류(RESUME·PORTFOLIO PDF, PROFILE DOCX·PDF)를 드라이브에 올리고 위치를 기억
	byte[] IntvResumeFile(Object intvSq, String kind);							//면접자 서류 파일. 없으면 null
	Map<String, Object> IntvDocText(Object intvSq, String kind);				//면접자 서류 글(text, 프로필은 미리보기 html, cv 는 읽은 칸·학력·자격증·프로젝트, pdf 는 PDF 여부). 없으면 빈 맵
	void IntvNoteSave(Object intvSq, String note, String prev, String loginId);	//면접결과 기록(칩으로 고른 값 JSON). prev 가 있으면 저장된 기록이 그것과 같을 때만
	List<Map<String, Object>> IntvCodeSave(String kind, String act, String name);	//면접결과 칩 예시 추가(ADD)·빼기(DEL). 바뀐 화면용 코드 전체를 돌려준다
	boolean TraineeFromIntv(Map<String, Object> param);							//면접자를 교육생으로 등록. 이미 등록돼 있으면 false
	boolean WaitFromIntv(Map<String, Object> param);							//면접자를 직원관리 대기자로 등록. 이미 등록돼 있으면 false. SAME_SQ: 비면 같은 이름 대기자가 있을 때 SameWait, NEW 면 다른 사람, 번호면 그 카드에 이어 줌
	List<Map<String, Object>> MissingList(String from, String to);									//from~to 달(yyyy-MM) 합격자·교육 완료자 중 대기자(신입은 교육생)로 아직 등록 안 된 사람
	String MissingRegister(String kind, Object sq, String same, String loginId);			//위 목록 한 명 등록. 안내 문구를 돌려준다

	List<Map<String, Object>> TraineeList();									//교육생 전체 목록
	void TraineeSave(Map<String, Object> param);								//교육생 등록·수정
	void TraineeFieldSave(Map<String, Object> param);							//목록·칸반에서 칸 하나 저장
	void IntvFieldSave(Map<String, Object> param);								//목록에서 칸 하나 저장
	void TraineeSkillSave(Map<String, Object> param);							//기술 평가 한 칸 수정
	void TraineeDelete(Map<String, Object> param);								//교육생 삭제

	/** 면접자와 이름이 같은 대기자가 있을 때. 화면에서 같은 사람인지 물어 SAME_SQ 를 붙여 다시 보낸다 */
	class SameWait extends RuntimeException {
		private static final long serialVersionUID = 1L;
		public final List<Map<String, Object>> rows;

		public SameWait(List<Map<String, Object>> rows) {
			super("같은 이름의 대기자가 있습니다.");
			this.rows = rows;
		}
	}

	/** 교육종료로 바꿀 때 직원관리 대기자로 등록할지 아직 안 골랐을 때. 화면에서 물어 WAIT_YN=Y·N 을 붙여 다시 보낸다 */
	class AskWait extends RuntimeException {
		private static final long serialVersionUID = 1L;

		public AskWait() {
			super("대기자로 등록할지 골라 주세요.");
		}
	}

	/** 교육종료·중도이탈 전에 반납할 대여 장비가 있을 때. 화면에서 목록으로 확인받고 RETURN_YN=Y 로 다시 보낸다 */
	class NeedReturn extends RuntimeException {
		private static final long serialVersionUID = 1L;
		public final List<Map<String, Object>> rents;

		public NeedReturn(List<Map<String, Object>> rents) {
			super("반납하지 않은 대여 장비가 있습니다.");
			this.rents = rents;
		}
	}
}
