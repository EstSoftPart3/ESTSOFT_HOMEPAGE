-- 상여 종류별 설정 (2026-12-03): 일회성·반복(주기·횟수)·지급 시점·분류(직원 팝업 탭)·계약 형태별 기본 적용, 인재추천 지급 방식 틀 여러 개
-- 되돌리기: 아래 칸·줄을 지우고(ALTER TABLE ... DROP COLUMN), 인재추천 이름을 「인재추천」으로, 「인재추천 · 직접 지정」 연결은 기본 틀로 옮긴 뒤 그 항목을 지운다

ALTER TABLE TB_EEP_BONUS_M
	  ADD COLUMN KIND_CD    varchar(10) NOT NULL DEFAULT 'ONCE' COMMENT '종류 ONCE 일회성 · REPEAT 반복 (인재추천은 TARGET_CD=REFERRER)'
	, ADD COLUMN GROUP_NM   varchar(30) NULL COMMENT '분류 = 직원 팝업 상여 탭 이름(비면 종류 이름)'
	, ADD COLUMN CYCLE_M    int NULL COMMENT '반복 주기(개월). 비면 단계 목록 그대로'
	, ADD COLUMN REPEAT_CNT int NULL COMMENT '반복 횟수. 비면 퇴사까지'
	, ADD COLUMN PAY_WHEN   varchar(10) NOT NULL DEFAULT 'NEXT' COMMENT 'NEXT 채운 다음 달 급여 · SAME 채운 달 급여'
	, ADD COLUMN TYPE_DEF   varchar(500) NULL COMMENT '계약 형태별 기본 적용: 형태:금액(비면 기본):시작달, 쉼표로';

ALTER TABLE TB_EEP_BONUS_STAFF_R
	ADD COLUMN OFF_YN char(1) NOT NULL DEFAULT 'N' COMMENT 'Y = 계약 형태 기본으로 켜진 상여를 이 사람만 끔';

-- 지금 항목 분류(이름으로 찾음)
UPDATE TB_EEP_BONUS_M SET KIND_CD = 'ONCE', GROUP_NM = '일회성' WHERE BONUS_NM = '취업축하금';
UPDATE TB_EEP_BONUS_M SET KIND_CD = 'ONCE', GROUP_NM = '근속상여' WHERE BONUS_NM LIKE '%근속상여%';
UPDATE TB_EEP_BONUS_M SET KIND_CD = 'REPEAT', GROUP_NM = '연차수당' WHERE BONUS_NM = '연차수당';
-- 인재추천은 GROUP_NM = 지급 방식 틀 이름(이름은 「인재추천」 그대로 — 급여 이력·결정 문구가 이름을 씀)
UPDATE TB_EEP_BONUS_M SET GROUP_NM = '기본' WHERE TARGET_CD = 'REFERRER';

-- 인재추천 지급 방식 틀: 직접 지정(단계 없음, 연결마다 정한 달·금액)
INSERT INTO TB_EEP_BONUS_M (BONUS_NM, BASE_CD, TARGET_CD, STEPS, PER_AMT_YN, USE_YN, SORT_NO, UPDT_EMPLY_ID, KIND_CD, GROUP_NM)
SELECT '인재추천', 'CONTRACT', 'REFERRER', '', 'N', 'Y', IFNULL(MAX(X.SORT_NO), 0) + 1, 'claude', 'ONCE', '직접 지정' FROM TB_EEP_BONUS_M X
WHERE NOT EXISTS (SELECT 1 FROM TB_EEP_BONUS_M Y WHERE Y.TARGET_CD = 'REFERRER' AND Y.GROUP_NM = '직접 지정');

-- 최은철(추천인 박찬종): 1·3·6·12 가 아니라 12월 10만·3월 20만 2회만 → 「직접 지정」 틀로 옮김(조정 2건 = 1회·2회, 12개월 중지 줄은 회차가 없어 안 쓰임)
-- 되돌리기: 아래 세 UPDATE 를 BONUS_SQ = 6 으로(WHERE BONUS_SQ = 직접 지정 틀 AND STAFF_SQ = 453)
SET @MANUAL_SQ = (SELECT BONUS_SQ FROM TB_EEP_BONUS_M WHERE TARGET_CD = 'REFERRER' AND GROUP_NM = '직접 지정' LIMIT 1);
UPDATE TB_EEP_BONUS_STAFF_R SET BONUS_SQ = @MANUAL_SQ WHERE BONUS_SQ = 6 AND STAFF_SQ = 453;
UPDATE TB_EEP_BONUS_ADJ_R   SET BONUS_SQ = @MANUAL_SQ WHERE BONUS_SQ = 6 AND STAFF_SQ = 453;
UPDATE TB_EEP_BONUS_STOP_R  SET BONUS_SQ = @MANUAL_SQ WHERE BONUS_SQ = 6 AND STAFF_SQ = 453;