-- 화면 수정 이력(2026-11-30). 관리자 화면에서 저장·삭제 같은 호출이 성공하면 bo-edit-log.js 가 남긴다(BoFeedbackController.editData).
-- 「🕘 수정 이력」 팝업에서 화면별로 일별·월별로 본다. 1년 지난 것은 서버가 하루 한 번 지운다. 민감한 칸 값은 화면에서 이미 가려 들어온다.
-- 되돌리기: DROP TABLE TB_EEP_EDIT_LOG_H;
CREATE TABLE IF NOT EXISTS TB_EEP_EDIT_LOG_H (
	  EDIT_SQ    bigint        NOT NULL AUTO_INCREMENT
	, SCREEN_URL varchar(300)  NOT NULL COMMENT '화면 주소(탭 안 화면의 경로)'
	, SCREEN_NM  varchar(100)  NULL     COMMENT '화면 이름'
	, EMPLY_ID   varchar(50)   NOT NULL COMMENT '고친 사람'
	, EMPLY_NM   varchar(50)   NULL     COMMENT '그때 이름'
	, ACT_NM     varchar(20)   NULL     COMMENT '저장·삭제·상태 변경 등'
	, TARGET_NM  varchar(100)  NULL     COMMENT '대상(사람·건 이름)'
	, DIFF_TXT   varchar(1500) NULL     COMMENT '바뀐 칸, 한 줄에 하나'
	, REG_DT     datetime      NOT NULL DEFAULT CURRENT_TIMESTAMP
	, PRIMARY KEY (EDIT_SQ)
	, KEY IX_EDIT_LOG_SCREEN (SCREEN_URL, REG_DT)
	, KEY IX_EDIT_LOG_DT (REG_DT)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='화면 수정 이력';
