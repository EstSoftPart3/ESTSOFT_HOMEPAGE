// node tools/bo-edit-log.test.js — 수정 기록의 바뀐 칸 비교·동작 이름·대상 정리 확인
var a = require('assert'), E = require('../src/main/webapp/resources/common/bo-edit-log.js');
function f(k, label, val, o) { return Object.assign({ k: k, label: label, val: val }, o || {}); }

a.deepStrictEqual(E.diff([f('r', '결과', '대기'), f('p', '단가', '450')], [f('r', '결과', '합격'), f('p', '단가', '480')]), ['결과: 대기 → 합격', '단가: 450 → 480']);
a.deepStrictEqual(E.diff([f('n', '이름', '홍길동')], [f('n', '이름', ' 홍길동 ')]), [], '앞뒤 공백만 다르면 안 바뀜');
a.deepStrictEqual(E.diff([f('h', '휴대폰', '010-1', { sens: true })], [f('h', '휴대폰', '010-2', { sens: true })]), ['휴대폰: 값 바뀜']);
a.deepStrictEqual(E.diff([f('m', '메모', '', { long: true })], [f('m', '메모', '가나다라마바사아자차카타파하가나다라마바사', { long: true })]), ['메모: (빈칸) → 가나다라마바사아자차카타파하가나다라마바…']);
a.deepStrictEqual(E.diff([], [f('x', '새 칸', 'A')]), ['새 칸: (빈칸) → A'], '나중에 생긴 칸');
var many = [], many2 = [];
for (var i = 0; i < 12; i++) { many.push(f('k' + i, 'c' + i, '1')); many2.push(f('k' + i, 'c' + i, '2')); }
a.strictEqual(E.diff(many, many2).length, 11);
a.strictEqual(E.diff(many, many2)[10], '외 2칸');

a.ok(E.SENS.test('emplyHp 휴대폰') && E.SENS.test('BANK_ACCT') && E.SENS.test('월급') && !E.SENS.test('UNIT_PRICE 단가'));

a.strictEqual(E.actOf('/admin/recruit/saveData.do'), '저장');
a.strictEqual(E.actOf('/admin/recruit/deleteData.do'), '삭제');
a.strictEqual(E.actOf('/admin/recruit/statusData.do'), '상태 변경');
a.ok(E.isWrite('/admin/x/saveData.do') && !E.isWrite('/admin/x/selectList.do') && !E.isWrite('/admin/feedback/editData.do') && !E.isWrite('/admin/x/detailData.do'));

a.strictEqual(E.cleanTarget('홍길동 면접 상세 (#123)'), '홍길동 면접 상세');
a.strictEqual(E.cleanTarget('순번 45 · 계약 수정'), '계약 수정');
a.strictEqual(E.cleanTarget('2026-11 매출'), '2026-11 매출', '날짜는 남김');
// 표 칸 바로 고치기(hrEditable) 한 줄
a.strictEqual(E.line('단가', '4,500,000', '4,800,000', false), '단가: 4,500,000 → 4,800,000');
a.strictEqual(E.line('기본', '3,000,000', '3,100,000', true), '기본: 값 바뀜');
a.strictEqual(E.line('비고', '', '', false), '비고: (빈칸) → (빈칸)');
// 줄 버튼·칩: 앞 칸 중 숫자·긴 글이 아닌 두 칸
a.strictEqual(E.rowTarget(['', ' 홍길동 ', '2026-11-01', 'A사 차세대', '아주 긴 글'.repeat(10)]), '홍길동 · A사 차세대');
// 조회·개인 화면 설정은 수정이 아니다, 이름 중간의 동사도 잡는다
['/admin/deploy/closeSnapData.do', '/admin/card/closedData.do', '/admin/system/mail/usersData.do', '/admin/my/useViewPresetData.do', '/admin/deploy/saveColumnsData.do', '/admin/deploy/saveDetailTabsData.do',
	'/admin/pay/importPreviewData.do', '/admin/pay/payDatesData.do', '/admin/trade/sale/htbIssueListData.do', '/admin/staff/staffSecretData.do', '/admin/pay/monthData.do'].forEach(function (u) { a.ok(!E.isWrite(u), u); });
['/admin/deploy/closeData.do', '/admin/deploy/stopAdjData.do', '/admin/pay/ackData.do', '/admin/pay/payDateData.do', '/admin/board/notice/noticeBoardUpdateData.do', '/admin/pay/sevSaveData.do', '/admin/hr/traineeSaveMemoData.do',
	'/admin/trade/sale/htbIssueData.do', '/admin/staff/referralAdjData.do', '/admin/deploy/saveRowOrderData.do'].forEach(function (u) { a.ok(E.isWrite(u), u); });
a.strictEqual(E.actOf('/admin/deploy/closeData.do', { CLOSE: 'true' }), '마감');
a.strictEqual(E.actOf('/admin/deploy/closeData.do', { CLOSE: 'false' }), '마감 해제');
a.strictEqual(E.actOf('/admin/pay/saveBonusItemData.do', { ITEM_SQ: '3' }), '상여 수정');
a.strictEqual(E.actOf('/admin/deploy/saveFieldData.do'), '칸 수정');
a.strictEqual(E.actOf('/admin/hr/traineeDeleteMemoData.do'), '메모 삭제');
a.deepStrictEqual(E.describe('/admin/deploy/closeData.do', E.parse('YM=2026-11&CLOSE=false&REASON=%EB%8B%A8%EA%B0%80+%EC%88%98%EC%A0%95')), { target: '2026년 11월', lines: ['사유: 단가 수정'], first: true });
var bonus = E.parse('STAFF_SQ=12&ITEM_SQ=&KIND_NM=%EC%B2%B4%EC%A0%9C%EB%B9%84&AMT=400000&START_YM=2026-12&MODE=ONCE&MEMO=');
a.deepStrictEqual(E.describe('/admin/pay/saveBonusItemData.do', bonus).lines, ['종류: 체제비', '금액: 400,000', '달: 2026-12', '기간: 이 달만']);
a.strictEqual(E.describe('/admin/pay/saveBonusItemData.do', bonus, true).lines[1], '금액: 값 바뀜');
a.deepStrictEqual(E.describe('/admin/deploy/saveFieldData.do', { DEPLOY_SQ: '9', FIELD: 'BUY_PARTNER_SQ', VALUE: '77' }).lines, [], '내부 번호는 안 남김');
a.deepStrictEqual(E.diff([f('m', '금액', '1,000')], [f('m', '금액', '2,000')], true), ['금액: 값 바뀜']);
a.strictEqual(E.scrub('a@b.co.kr 010-1234-5678 110-222-333444 900101-1234567 2026-12-31'), '(메일) (번호) (번호) (번호) 2026-12-31');
a.strictEqual(E.hideAmt('2026년 2026-12 400,000 5000000'), '2026년 2026-12 (금액) (금액)');
console.log('ok');
