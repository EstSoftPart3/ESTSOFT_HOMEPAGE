-- 메일 설정: 참조(CC)를 메일마다 정한다(각 화면의 ⚙ 보내는 메일 설정). 숨은 참조(BCC)와 따로. 비면 참조 없음.
-- mail_use_sender.sql 다음에 실행. 앱 배포 전에 먼저 실행한다(새 조회문이 이 칸을 읽는다). 세무서 메일은 탭 안 참조 칸을 쓴다.
-- 되돌리기: ALTER TABLE TB_EEP_MAIL_USE_M DROP COLUMN CC;

ALTER TABLE TB_EEP_MAIL_USE_M ADD COLUMN IF NOT EXISTS CC varchar(1000) NULL COMMENT '참조(쉼표로 여러 주소, 비면 없음)' AFTER REPLY_TO;

SELECT USE_CD, REPLY_TO, CC, BCC FROM TB_EEP_MAIL_USE_M;
