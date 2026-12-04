-- 12/4: 종류 한 단계 — 「일회성」 분류였던 취업축하금은 종류 「취업축하금」으로
-- 되돌리기: UPDATE TB_EEP_BONUS_M SET GROUP_NM = '일회성' WHERE GROUP_NM = '취업축하금' AND TARGET_CD = 'SELF';
UPDATE TB_EEP_BONUS_M SET GROUP_NM = '취업축하금' WHERE GROUP_NM = '일회성' AND TARGET_CD = 'SELF';
