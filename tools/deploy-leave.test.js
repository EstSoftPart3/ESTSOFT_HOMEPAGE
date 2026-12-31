// node tools/deploy-leave.test.js — 투입현황 「대기 및 철수현황」 한 사람 한 줄·퇴사일 판단 확인(deploy_list.jsp 의 함수를 그대로 꺼내 돌린다)
var a = require('assert'), src = require('fs').readFileSync(require('path').join(__dirname, '..', 'src/main/webapp/WEB-INF/jsp/bo/deploy/deploy_list.jsp'), 'utf8').replace(/\r/g, '');
function fn(name) { var i = src.indexOf('\tfunction ' + name + '('); return src.slice(i, src.indexOf('\n\t}\n', i) + 4); }
var deps = [{ STAFF_SQ: 1, DEPLOY_SQ: 1, END_DT: '2026-12-31' }, { STAFF_SQ: 1, DEPLOY_SQ: 2, END_DT: '2027-01-10' }, { STAFF_SQ: 2, DEPLOY_SQ: 3, END_DT: '2027-01-05', STATUS_CD: 'LEFT' }, { STAFF_SQ: 3, DEPLOY_SQ: 4, END_DT: '2026-11-30' }];
var T = new Function('deps', "function endingList() { return deps.slice(0, 3).map(function(x) { return { x: x, next: null }; }); }"
	+ "function staffOf(sq) { return { STAFF_SQ: sq }; } function depsOf(sq) { return deps.filter(function(x) { return x.STAFF_SQ === sq; }); }"
	+ "var today = { format: function() { return '2026-12-31'; } };" + fn('leavingList') + fn('cardLeave') + 'return { list: leavingList, leave: cardLeave };')(deps);

var l = T.list([{ s: { STAFF_SQ: 1 }, kind: 'WAIT', past: deps[0] }, { s: { STAFF_SQ: 3 }, kind: 'WAIT', past: deps[3], days: 30 }]);
a.deepStrictEqual(l.map(function(x) { return [x.s.STAFF_SQ, x.kind, x.xs.length]; }), [[1, 'END', 2], [3, 'WAIT', 1]], '한 사람 한 줄, 철수 임박 먼저, 퇴사한 사람은 뺌');

function leave(d) { return T.leave({ s: { CARD_LEAVE_DT: d, JOIN_DT: '2024-01-01' }, xs: [{ START_DT: '2025-01-01' }] }); }
a.strictEqual(leave('2026-12-20'), '2026-12-20', '퇴사일이 지남');
a.strictEqual(leave('2027-01-05'), '2027-01-05', '퇴사 예정');
a.strictEqual(leave('2023-05-01'), '', '재입사 전 퇴사일');
a.strictEqual(leave('2024-06-01'), '', '그 뒤에 새로 투입됨');
console.log('ok');
