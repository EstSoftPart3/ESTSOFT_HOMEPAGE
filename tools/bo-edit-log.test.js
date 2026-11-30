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
console.log('ok');
