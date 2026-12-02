-- 메일 설정: 답장·숨은 참조·담당자 연락처를 메일마다 정한다(각 화면의 ⚙ 보내는 메일 설정, plans/mail-conf-screen-spec.html).
-- NULL 이면 계정 값, '' 이면 없음. mail_conf_from_nm.sql 다음에 실행. 앱 배포 전에 먼저 실행한다(새 조회문이 이 칸을 읽는다).
-- 되돌리기: ALTER TABLE TB_EEP_MAIL_USE_M DROP COLUMN REPLY_TO, DROP COLUMN BCC, DROP COLUMN CONTACT;

ALTER TABLE TB_EEP_MAIL_USE_M
	ADD COLUMN IF NOT EXISTS REPLY_TO varchar(200) NULL COMMENT '답장 받을 주소(NULL 이면 계정 값, 빈 값이면 없음)' AFTER FROM_NM,
	ADD COLUMN IF NOT EXISTS BCC varchar(200) NULL COMMENT '숨은 참조(NULL 이면 계정 값, 빈 값이면 없음)' AFTER REPLY_TO,
	ADD COLUMN IF NOT EXISTS CONTACT varchar(100) NULL COMMENT '담당자 연락처(NULL 이면 계정 값, 빈 값이면 없음)' AFTER BCC;

SELECT USE_CD, ACC_SQ, FROM_NM, REPLY_TO, BCC, CONTACT FROM TB_EEP_MAIL_USE_M;
