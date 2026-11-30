-- 실매출·기본급 조정 여러 건 (2026-11-30): 달·투입 건마다 금액(+/-)과 사유를 여러 줄, 하나씩 삭제
-- 예전 TB_EEP_SALE_ADJ_R(달·건마다 한 줄)의 내용을 KIND_CD='SALE' 로 복사한다. 예전 표는 그대로 두고 더 쓰지 않는다
-- 되돌리기: DROP TABLE TB_EEP_PAY_ADJ_R; (코드도 되돌리면 예전 표를 다시 읽는다)

CREATE TABLE IF NOT EXISTS TB_EEP_PAY_ADJ_R (
	  ADJ_SQ        int NOT NULL AUTO_INCREMENT
	, PAY_YM        varchar(7) NOT NULL COMMENT '기준월 YYYY-MM'
	, DEPLOY_SQ     int NOT NULL COMMENT '투입 건'
	, KIND_CD       varchar(10) NOT NULL COMMENT 'SALE 실매출 조정 / BASE 기본급 조정'
	, AMT           bigint NOT NULL COMMENT '+ 더함 / - 뺌'
	, REASON        varchar(300) NOT NULL
	, UPDT_EMPLY_ID varchar(50) NULL
	, UPDT_DT       datetime NULL
	, PRIMARY KEY (ADJ_SQ)
	, KEY IX_PAY_ADJ (PAY_YM, DEPLOY_SQ)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='투입 건 실매출·기본급 조정(여러 건)';

INSERT INTO TB_EEP_PAY_ADJ_R (PAY_YM, DEPLOY_SQ, KIND_CD, AMT, REASON, UPDT_EMPLY_ID, UPDT_DT)
SELECT S.PAY_YM, S.DEPLOY_SQ, 'SALE', S.AMT, S.REASON, S.UPDT_EMPLY_ID, S.UPDT_DT
FROM TB_EEP_SALE_ADJ_R S
WHERE NOT EXISTS (SELECT 1 FROM TB_EEP_PAY_ADJ_R A WHERE A.KIND_CD = 'SALE');
