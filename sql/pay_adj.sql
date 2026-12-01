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

-- 매달 유지(2026-11-30): KEEP_YN='Y' 면 넣은 달(PAY_YM)부터 END_YM(비면 계속)까지 달마다 같은 금액·사유로 적용
-- 되돌리기: ALTER TABLE TB_EEP_PAY_ADJ_R DROP COLUMN KEEP_YN, DROP COLUMN END_YM;
ALTER TABLE TB_EEP_PAY_ADJ_R
	  ADD COLUMN IF NOT EXISTS KEEP_YN char(1) NOT NULL DEFAULT 'N' COMMENT 'Y = 넣은 달부터 매달 유지'
	, ADD COLUMN IF NOT EXISTS END_YM  varchar(7) NULL COMMENT '매달 유지의 마지막 달(비면 계속)';

INSERT INTO TB_EEP_PAY_ADJ_R (PAY_YM, DEPLOY_SQ, KIND_CD, AMT, REASON, UPDT_EMPLY_ID, UPDT_DT)
SELECT S.PAY_YM, S.DEPLOY_SQ, 'SALE', S.AMT, S.REASON, S.UPDT_EMPLY_ID, S.UPDT_DT
FROM TB_EEP_SALE_ADJ_R S
WHERE NOT EXISTS (SELECT 1 FROM TB_EEP_PAY_ADJ_R A WHERE A.KIND_CD = 'SALE');
