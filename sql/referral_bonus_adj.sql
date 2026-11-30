-- 상여(인재추천) 회차 조정 (2026-11-30): 연결마다 회차 금액·지급 달 바꾸기, 회차 추가
-- 되돌리기: DROP TABLE TB_EEP_BONUS_ADJ_R;

CREATE TABLE IF NOT EXISTS TB_EEP_BONUS_ADJ_R (
	  BONUS_SQ  int NOT NULL
	, STAFF_SQ  int NOT NULL COMMENT '상여를 켠 사람(인재추천은 추천인재)'
	, MONTHS    int NOT NULL COMMENT '회차(단계 개월). 기본 단계에 없는 값이면 추가 회차'
	, AMT       bigint NULL COMMENT '바꾼 금액(비면 기본)'
	, YM        char(7) NULL COMMENT '바꾼 지급 달 YYYY-MM(비면 계산한 달)'
	, REASON    varchar(300) NOT NULL
	, EMPLY_ID  varchar(50) NOT NULL
	, REG_DT    datetime NOT NULL DEFAULT CURRENT_TIMESTAMP
	, PRIMARY KEY (BONUS_SQ, STAFF_SQ, MONTHS)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='상여 회차 조정(금액·지급 달·추가 회차)';
