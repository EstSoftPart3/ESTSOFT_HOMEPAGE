/**
 * 이 화면 최근 수정: 저장·삭제 같은 호출이 성공하면 {화면, 동작, 대상, 바뀐 칸} 을 서버(/admin/feedback/editData.do)에 남긴다.
 * 같은 화면을 보는 다른 관리자에게 알림·👥 목록 상자로 보인다(bo-feedback.js). 탭 안 화면(iframe)·맨 위 창 모두에서 돈다.
 * 바뀐 칸: 팝업에서 처음 누르거나 칠 때 칸 값을 찍어 두고(그 전에는 화면이 값을 채우는 중일 수 있어) 저장 호출 직전 값과 비교한다.
 */
(function () {
	var WRITE = /^(save|delete|insert|update|set|add|remove|apply|close|reopen|cancel|confirm|extend|dispose|rent|return|upload|mark|step|status|act|approve|reject|submit|restore|revert|issue|join|send|sort|link|unlink|wait|traineeFrom|import|move|create|use|stop|ack|reserve|resend|resetPassword|bonusReason|payDateData)|[a-z](Save|Delete|Insert|Isert|Update|Stop|Decide|Issue|Cancel|Send|Apply|Excl|Reg|Adj)(Memo)?Data/;
	// 이름만 저장 같은 조회(마감된 달 보기 등)와 나만 쓰는 화면 설정(보기·칸·탭 순서, 내 텔레그램)은 수정이 아니다
	var NOT = /List|Preview|ViewPreset|^editData|^closeSnap|^closedData|^usersData|^saveColumns|^saveDetailTabs|^tg/;	// 급여·개인정보는 값을 남기지 않는다. 단가·금액은 사용자 예시(단가 450→480)대로 보인다
	var SENS = /주민|jumin|rrn|ssn|계좌|account|acct|bank|은행|휴대|mobile|phone|hp|tel|cell|연락처|메일|mail|비밀번호|password|passwd|pwd|급여|연봉|월급|salary|payroll/i;

	function nameOf(url) { return String(url || '').split('?')[0].split('/').pop().replace(/\.do$/, ''); }
	function isWrite(url) { var n = nameOf(url); return WRITE.test(n) && !NOT.test(n); }
	// 위에서부터 처음 맞는 것
	var ACTS = [[/^addIssue/, '이슈 등록'], [/^ack/, '확인 처리'], [/^saveAdj/, '조정 추가'], [/^updateAdj/, '조정 수정'], [/^deleteAdj/, '조정 삭제'], [/^stopAdj/, '조정 멈춤'],
		[/^saveBonusItem/, '상여 추가'], [/^deleteBonusItem/, '상여 삭제'], [/^stopBonusItem/, '상여 멈춤'], [/delete\w*Memo/i, '메모 삭제'], [/save\w*Memo/i, '메모 저장'],
		[/^save\w*Field/, '칸 수정'], [/^(saveRowOrder|sort|move)/, '순서 변경'], [/delete|remove/i, '삭제'], [/test/i, '시험 발송'], [/^upload/, '파일 올리기'], [/send/i, '보내기'],
		[/^reopen/, '마감 해제'], [/^close/, '마감'], [/cancel/i, '취소'], [/stop/i, '멈춤'], [/^extend/, '연장'], [/^dispose/, '폐기'], [/^rent/, '대여'], [/^return/, '반납'],
		[/^approve/, '승인'], [/^reject/, '반려'], [/^submit/, '제출'], [/^(restore|revert)/, '되돌리기'], [/issue/i, '발행·발급'], [/^confirm/, '확정'], [/^unlink/, '연결 해제'], [/^link/, '연결'],
		[/^waitFrom/, '대기자 등록'], [/^traineeFrom/, '교육생 등록'], [/^import/, '가져오기'], [/^(save|insert|update|add|create)|Save|Insert|Isert|Update|Reg|Adj|^bonusReason|^payDate/, '저장']];
	function actOf(url, p) {
		var n = nameOf(url), off = p && /^(false|N)$/.test(p.CLOSE);
		if (/^close/.test(n) && off) return '마감 해제';
		if (/^savePeriod/.test(n) && p && p.CLOSE === 'Y') return '마감';
		if (/^saveBonusItem/.test(n) && p && p.ITEM_SQ) return '상여 수정';
		var a = ACTS.filter(function (x) { return x[0].test(n); })[0];
		return a ? a[1] : '상태 변경';
	}
	// 메일·전화·주민번호·계좌 모양은 가린다(날짜는 그대로)
	function scrub(s) {
		return String(s == null ? '' : s).replace(/[\w.+-]+@[\w-]+(\.[\w-]+)+/g, '(메일)')
			.replace(/\d{6}-\d{7}|\d{2,6}-\d{2,6}-\d{2,8}(-\d+)*|\b01\d{8,9}\b/g, function (x) { return /^\d{4}-\d{2}-\d{2}$/.test(x) ? x : '(번호)'; });
	}
	function hideAmt(s) { return s.replace(/-?\d{1,3}(,\d{3})+|-?\d{4,}(?![\d-]|년)/g, '(금액)'); }
	function parse(data) {
		var p = {};
		if (typeof data === 'string') { if (data.charAt(0) !== '[' && data.charAt(0) !== '{') new URLSearchParams(data).forEach(function (v, k) { p[k] = v; }); }
		return p;
	}
	var FIELD = { END_DT: '철수일', PROB_END_DT: '수습해제일', LEAVE_DT: '퇴사일', OFFICE_YN: '내근직', PURPOSE_NM: '용도', HOLDER_NM: '사용자', EDU_WEEK: '교육 주차', INTV_DT: '면접일', INTV_TM: '면접 시간', BONUS_AMT: '상여 직접 입력값',
		NP_SETTLE: '국민연금 정산', HI_SETTLE: '건강보험 정산', EI_SETTLE: '고용보험 정산', LTC_SETTLE: '장기요양 정산', IT_SETTLE: '소득세 정산', LIT_SETTLE: '지방소득세 정산' };
	// 화면에서 읽을 수 없는 것을 보낸 값에서: { target, lines, first(팝업 비교보다 먼저 쓸지) }. 내부 번호·코드는 넣지 않는다
	function describe(url, p, secretAmt) {
		var n = nameOf(url), out = { target: '', lines: [], first: /^(close|markMonth)|Adj|BonusItem/.test(n) || /_SETTLE$/.test(p.FIELD) };
		function add(label, v, amt) {
			if (v == null || v === '') return;
			if (amt) v = secretAmt ? '값 바뀜' : (/^-?\d+$/.test(v) ? Number(v).toLocaleString('ko-KR') : v);
			out.lines.push(label + ': ' + show({ val: v }));
		}
		if (/^(close|markMonth)/.test(n) && /^\d{4}-\d{2}$/.test(p.YM)) out.target = p.YM.slice(0, 4) + '년 ' + Number(p.YM.slice(5)) + '월';
		if (/Adj|BonusItem/.test(n)) {
			add('종류', p.KIND_NM); add('금액', p.AMT, true); add('달', p.START_YM || p.YM);
			add('기간', p.MODE ? { ONCE: '이 달만', MONTHLY: '매달' + (p.END_YM ? ' ~' + p.END_YM : ''), COUNT: p.COUNT + '회' }[p.MODE] : p.KEEP === 'Y' ? '매달 유지' : '');
			add('메모', p.MEMO);
		}
		if (p.FIELD && FIELD[p.FIELD]) add(FIELD[p.FIELD], p.VALUE === '' ? '(빈칸)' : /_YN$/.test(p.FIELD) ? (p.VALUE === 'Y' ? '예' : '아니오') : p.VALUE, /_(AMT|SETTLE)$/.test(p.FIELD));
		if (/^payDate/.test(n)) add('지급일', p.PAY_DT);
		add('사유', p.REASON);
		return out;
	}	// 팝업 제목에서 순번 같은 내부 번호를 뺀다: "#12", "(12)", "[12]", "순번 12", "No.12"
	function cleanTarget(t) {
		return String(t || '').replace(/(순번|번호|SQ|No\.?)\s*[:：]?\s*\d+/gi, '').replace(/[#＃]\d+|\(\s*\d+\s*\)|\[\s*\d+\s*\]/g, '').replace(/\(\s*\)|\[\s*\]/g, '')
			.replace(/[×✕]/g, '').replace(/\s+/g, ' ').replace(/^[\s·\-:]+|[\s·\-:]+$/g, '').trim();
	}
	function show(f) {
		var v = String(f.val == null ? '' : f.val).replace(/\s+/g, ' ').trim();
		if (!v) return '(빈칸)';
		var n = f.long ? 20 : 30;
		return v.length > n ? v.slice(0, n) + '…' : v;
	}
	// 한 칸: 「칸 이름: 전 → 후」, 민감한 칸은 어느 칸인지만
	function line(label, before, after, sens, long) {
		return (label || '칸') + ': ' + (sens ? '값 바뀜' : show({ val: before, long: long }) + ' → ' + show({ val: after, long: long }));
	}
	// before·after: [{k, label, val, sens, long}] → ['결과: 대기 → 합격', '휴대폰: 값 바뀜']
	function isAmt(v) { return /^-?[\d,]{3,}$/.test(String(v == null ? '' : v).trim()); }
	function diff(before, after, secretAmt) {
		var b = {}, a = {}, keys = [], out = [];
		before.forEach(function (f) { b[f.k] = f; if (keys.indexOf(f.k) < 0) keys.push(f.k); });
		after.forEach(function (f) { a[f.k] = f; if (keys.indexOf(f.k) < 0) keys.push(f.k); });
		keys.forEach(function (k) {
			var x = b[k] || { val: '' }, y = a[k] || { val: '' }, f = a[k] || b[k];
			if (String(x.val == null ? '' : x.val).trim() === String(y.val == null ? '' : y.val).trim()) return;
			out.push(line(f.label, x.val, y.val, f.sens || (secretAmt && (isAmt(x.val) || isAmt(y.val))), f.long));
		});
		return out.slice(0, 10).concat(out.length > 10 ? ['외 ' + (out.length - 10) + '칸'] : []);
	}
	// 팝업도 칸 바로 고치기도 아닐 때(줄의 버튼·칩·체크): 누른 줄의 앞 칸들 = 대상, 누른 것의 글자 = 무엇을
	function rowTarget(cells) {
		return cells.map(function (c) { return String(c || '').replace(/\s+/g, ' ').trim(); }).filter(function (c) { return c && c.length <= 30 && !/^[\d,.\-:\s]+$/.test(c); }).slice(0, 2).join(' · ');
	}
	var api = { isWrite: isWrite, actOf: actOf, cleanTarget: cleanTarget, diff: diff, line: line, rowTarget: rowTarget, describe: describe, parse: parse, scrub: scrub, hideAmt: hideAmt, SENS: SENS };
	if (typeof module !== 'undefined' && module.exports) { module.exports = api; return; }
	window.BO_EDIT = api;

	// ── 화면(브라우저) 쪽 ──
	function txt(el) { return el ? el.textContent.replace(/[*＊:：]/g, '').replace(/\s+/g, ' ').trim() : ''; }
	function labelOf(el) {
		var l = el.id && document.querySelector('label[for="' + el.id + '"]');
		if (!l) l = el.closest('label');
		if (!l) { var g = el.closest('.form-group, .input-group, td, .col, [class*="col-"]'); l = g && g.querySelector('label'); }
		if (!l) { var tr = el.closest('tr'); l = tr && tr.querySelector('th'); }
		if (!l && el.previousElementSibling && el.previousElementSibling.tagName === 'LABEL') l = el.previousElementSibling;
		return txt(l).slice(0, 30) || el.getAttribute('aria-label') || el.getAttribute('placeholder') || el.name || '';
	}
	function fields(modal) {
		var seen = {}, out = [];
		[].forEach.call(modal.querySelectorAll('input, select, textarea'), function (el, i) {
			var t = (el.type || '').toLowerCase();
			if (/^(hidden|button|submit|reset|file|image)$/.test(t)) return;
			var k = (t === 'radio' ? 'r:' : '') + (el.name || el.id || 'i' + i), radio = el.checked ? txt(el.closest('label')) || el.value : '';
			// 라디오는 이름별 한 칸: 값은 고른 것의 글자, 칸 이름은 묶음의 label/th
			if (t === 'radio' && seen[k]) { if (radio) seen[k].val = radio; return; }
			var g = t === 'radio' && el.closest('.form-group, td, tr');
			var label = t === 'radio' ? (g && txt(g.querySelector('label:not(:has(input)), th'))) || el.name : labelOf(el), val;
			if (t === 'checkbox') val = el.checked ? '체크' : '해제';
			else if (t === 'radio') val = radio;
			else if (el.tagName === 'SELECT') val = el.selectedIndex >= 0 ? el.options[el.selectedIndex].text : '';
			else val = el.value;
			var f = { k: k, label: label, val: val, long: el.tagName === 'TEXTAREA', sens: t === 'password' || t === 'email' || t === 'tel' || SENS.test((el.name || '') + ' ' + (el.id || '') + ' ' + label) };
			if (t === 'radio') seen[k] = f;
			out.push(f);
		});
		return out;
	}
	// 확인창·입력창은 대상이 아니라 물어본 내용으로 쓴다. 그 밖의 bootbox 창(상여·조정 등)은 팝업과 같게
	var SHORT = '.bootbox-alert, .bootbox-confirm, .bootbox-prompt';
	function openModal(short) {
		var m = [].filter.call(document.querySelectorAll('.modal.show'), function (x) { return short ? x.matches('.bootbox-confirm, .bootbox-prompt') : !x.matches(SHORT); });
		return m[m.length - 1] || null;
	}
	// 확인창 = 첫 물음, 입력창 = 「제목: 넣은 값」
	function asked(m) {
		var title = txt(m.querySelector('.modal-title')), inp = m.matches('.bootbox-prompt') && m.querySelector('.bootbox-input');
		if (inp) return title.slice(0, 40) + ': ' + (SENS.test(title) ? '값 바뀜' : show({ val: inp.value }));
		var b = m.querySelector('.bootbox-body'), q = (title || (b ? b.textContent : '')).replace(/\s+/g, ' ').trim().split(/[?？]/)[0];
		return q ? '확인: ' + q.slice(0, 80) : '';
	}	// 처음 누르거나 칠 때(값이 바뀌기 전, 캡처 단계) 찍는다. 팝업을 다시 열면 새로
	var pending = null, clicked = null;
	// 표 칸 바로 고치기(hr_script 의 hrEditable)가 저장 호출 바로 전에 넘긴다: { target, lines }
	api.note = function (n) { pending = n; };
	function snap(e) {
		if ((e.type !== 'keydown' || e.key === 'Enter') && e.target.closest && !e.target.closest(SHORT)) clicked = e.target;
		var m = e.target.closest && e.target.closest('.modal.show');
		if (m && !m.matches(SHORT) && !m.boSnap) m.boSnap = fields(m);
	}
	document.addEventListener('mousedown', snap, true);
	document.addEventListener('keydown', snap, true);
	document.addEventListener('touchstart', snap, true);
	function screen() {
		try {
			var top = window.top.document;
			var where = function (win) {
				var me = win.frameElement;
				var tab = [].filter.call(top.querySelectorAll('#boTabs .bo-tab'), function (w) { return w.tab && (me ? w.tab.frame === me : w.tab.self); })[0];
				if (tab) return tab.querySelector('.t').textContent.trim();
				// 12/24: 다른 화면 위에 띄운 팝업(공통 직원 팝업 등)은 「직원관리 › 직원 정보」처럼 뒤 화면 › 팝업 이름(팝업 안 팝업이면 이어서)
				return me && win.parent !== win ? where(win.parent) + ' › ' + (me.title || '팝업') : win.document.title;
			};
			return where(window);
		} catch (x) {}
		return document.title;
	}
	$(document).on('hidden.bs.modal', '.modal', function () { this.boSnap = null; })
		// 저장 직전 값으로 비교(성공 처리에서 팝업을 닫고 칸을 비우는 화면이 많다)
		.ajaxSend(function (e, xhr, o) {
			if (!isWrite(o.url)) return;
			var m = openModal(), ask = openModal(true), p = parse(o.data), act = actOf(o.url, p), n = pending;
			pending = null;
			// 급여 쪽 금액은 가린다. 투입현황의 상여 줄만 보이고, 그것도 급여 권한 없는 사람에게는 서버가 가린다
			var secretAmt = /^\/admin\/pay\//.test(o.url) && !(/BonusItem/.test(o.url) && !/^\/admin\/pay\//.test(location.pathname));
			var d = describe(o.url, p, secretAmt), gone = /삭제|멈춤/.test(act), live = clicked && clicked.isConnected !== false;
			var row = live && clicked.closest('tr'), cells = row ? [].map.call(row.cells, function (c) { return c.textContent; }) : [];
			var target = n ? n.target || '' : d.target || cleanTarget(m && txt(m.querySelector('.modal-title'))) || (m ? '' : rowTarget(cells));
			var lines = n ? n.lines : d.first && d.lines.length ? d.lines : m && m.boSnap && !gone ? diff(m.boSnap, fields(m), secretAmt) : [];
			if (!n && !lines.length) lines = d.lines;
			if (!n && ask && !d.target && !(d.lines.length && ask.matches('.bootbox-prompt'))) lines = lines.concat(asked(ask) || []);
			// 확인 없이 팝업 안 줄을 지우거나 멈춘 것: 그 줄
			if (!n && !lines.length && gone && m && row && m.contains(row)) lines = ['줄: ' + cells.map(function (c) { return c.replace(/\s+/g, ' ').trim(); }).filter(Boolean).slice(0, 3).join(' · ').slice(0, 80)];
			// 팝업 밖 버튼·칩·체크: 누른 칸과 누른 것
			if (!n && !lines.length && !m && live && !d.target) {
				var hit = clicked.closest('button, a, label, .badge, td'), td = clicked.closest('td'), hr = td && row && row.closest('table').querySelector('thead tr:last-child');
				var what = txt(hit).slice(0, 20) || (hit && hit.getAttribute('aria-label')) || '', head = hr ? txt(hr.cells[td.cellIndex]) : '';
				if (/^(저장|확인|취소|닫기|삭제)$/.test(what)) what = '';
				if (what || head) lines = [(head || '누른 것') + (what && what !== head ? ': ' + what : '')];
			}
			if (m && !n && !gone) m.boSnap = fields(m); // 같은 팝업에서 한 번 더 저장하면 그 사이 바뀐 것만
			o.boEdit = { SCREEN_URL: location.pathname, SCREEN_NM: screen(), ACT: act, TARGET: scrub(target),
				DIFF: lines.map(function (l) { l = scrub(l); return secretAmt && /^(확인|줄|누른 것): /.test(l) ? hideAmt(l) : l; }).join('\n') };
		})		.ajaxSuccess(function (e, xhr, o) {
			var r = xhr.responseJSON;
			if (!o.boEdit || (r && (r.error || r.result === false))) return;
			if (!o.boEdit.TARGET) o.boEdit.TARGET = o.boEdit.SCREEN_NM;
			$.ajax({ url: '/admin/feedback/editData.do', type: 'POST', data: o.boEdit, global: false });
		});

	// ── 「🕘 수정 이력」 팝업: 이 화면의 지난 기록을 일별·월별로(DB, 1년). 버튼은 화면 제목 옆, 투입현황은 「컬럼 순서 초기화」 옆 ──
	var WD = ['일', '월', '화', '수', '목', '금', '토'];
	function ymd(d) { return d.getFullYear() + '-' + ('0' + (d.getMonth() + 1)).slice(-2) + '-' + ('0' + d.getDate()).slice(-2); }
	function dayNm(s) { var d = new Date(s + 'T00:00:00'); return (d.getMonth() + 1) + '/' + d.getDate() + ' (' + WD[d.getDay()] + ')'; }
	function el(tag, cls, text) { var x = document.createElement(tag); if (cls) x.className = cls; if (text != null) x.textContent = text; return x; }
	api.history = function () {
		var mode = 'day', day = ymd(new Date()), ym = day.slice(0, 7), rows = [], who = '', act = '';
		var box = el('div', 'bo-hist'), bar = el('div', 'bo-hist-bar'), body = el('div', 'bo-hist-body');
		box.append(bar, body);
		function btn(text, on, fn, cls) { var b = el('button', 'btn btn-sm ' + (cls || (on ? 'btn-primary' : 'btn-outline-primary')), text); b.type = 'button'; b.onclick = fn; return b; }
		function sel(label, list, val, fn) {
			var s = el('select', 'form-control form-control-sm'); s.style.width = 'auto'; s.setAttribute('aria-label', label);
			[['', '전체 ' + label]].concat(list.map(function (x) { return [x, x]; })).forEach(function (o) { var op = el('option', '', o[1]); op.value = o[0]; s.appendChild(op); });
			s.value = val; s.onchange = function () { fn(s.value); draw(); }; return s;
		}
		function move(n) {
			if (mode === 'day') { var d = new Date(day + 'T00:00:00'); d.setDate(d.getDate() + n); day = ymd(d); }
			else { var m = new Date(ym + '-01T00:00:00'); m.setMonth(m.getMonth() + n); ym = ymd(m).slice(0, 7); }
			load();
		}
		function draw() {
			bar.innerHTML = '';
			var seg = el('div', 'btn-group'); seg.setAttribute('role', 'group');
			seg.append(btn('일별', mode === 'day', function () { mode = 'day'; load(); }), btn('월별', mode === 'month', function () { mode = 'month'; ym = day.slice(0, 7); load(); }));
			var nav = el('span', 'bo-hist-nav');
			var prev = btn('‹', false, function () { move(-1); }, 'btn-light'), next = btn('›', false, function () { move(1); }, 'btn-light');
			prev.setAttribute('aria-label', mode === 'day' ? '전날' : '전달'); next.setAttribute('aria-label', mode === 'day' ? '다음날' : '다음 달');
			nav.append(prev, el('b', '', mode === 'day' ? day + ' (' + WD[new Date(day + 'T00:00:00').getDay()] + ')' : ym), next);
			bar.append(seg, nav);
			body.innerHTML = '';
			if (mode === 'month') {
				if (!rows.length) { body.appendChild(el('p', 'bo-hist-empty', '이 달에는 수정 기록이 없습니다.')); return; }
				var by = {}, order = [];
				rows.forEach(function (r) { if (!by[r.DAY]) { by[r.DAY] = []; order.push(r.DAY); } by[r.DAY].push(r); });
				var t = el('table', 'table table-sm table-hover mb-0'), tb = el('tbody');
				t.innerHTML = '<thead><tr><th>날짜</th><th>건수</th><th>누가</th></tr></thead>';
				order.forEach(function (d) {
					var tr = el('tr'), sum = by[d].reduce(function (s, r) { return s + Number(r.CNT); }, 0);
					tr.append(el('td', '', dayNm(d)), el('td', '', String(sum)), el('td', '', by[d].map(function (r) { return (r.EMPLY_NM || '?') + ' ' + r.CNT; }).join(' · ')));
					tr.style.cursor = 'pointer'; tr.tabIndex = 0; tr.title = '눌러서 그날 기록 보기';
					tr.onclick = tr.onkeydown = function (e) { if (e.type === 'keydown' && e.key !== 'Enter') return; mode = 'day'; day = d; load(); };
					tb.appendChild(tr);
				});
				t.appendChild(tb); body.appendChild(t);
				return;
			}
			var names = [], acts = [];
			rows.forEach(function (r) { if (names.indexOf(r.EMPLY_NM) < 0) names.push(r.EMPLY_NM); if (acts.indexOf(r.ACT_NM) < 0) acts.push(r.ACT_NM); });
			bar.append(sel('사람', names, who, function (v) { who = v; }), sel('동작', acts, act, function (v) { act = v; }));
			var list = rows.filter(function (r) { return (!who || r.EMPLY_NM === who) && (!act || r.ACT_NM === act); });
			body.appendChild(el('div', 'bo-hist-day', dayNm(day) + ' · ' + list.length + '건'));
			if (!list.length) body.appendChild(el('p', 'bo-hist-empty', '이 날에는 수정 기록이 없습니다.'));
			var here = screen();
			list.forEach(function (r) {
				var ev = el('div', 'bo-hist-ev');
				ev.append(el('span', 'tm', r.TM), el('b', '', (r.EMPLY_NM || '?') + (r.MINE == 1 ? ' (나)' : '')), el('span', '', (r.ACT_NM || '') + ' · ' + (r.TARGET_NM || '')));
				// 12/24 사용자: 어느 화면에서 했는지 — 이 화면이 아닌 곳(다른 화면의 팝업 등)에서 한 것만. 예전 팝업 기록은 화면 이름 대신 사이트 제목이 남아 있다
				var at = String(r.SCREEN_NM || '').trim();
				if (at === '주식회사 이에스티소프트') at = '다른 화면 위의 팝업';
				if (at && at !== here) ev.appendChild(el('div', 'd', '화면: ' + at));
				String(r.DIFF_TXT || '').split('\n').filter(Boolean).forEach(function (l) { ev.appendChild(el('div', 'd', l)); });
				body.appendChild(ev);
			});
		}
		function load() {
			$.ajax({ url: '/admin/feedback/editHistoryData.do', type: 'POST', global: false, data: mode === 'day' ? { SCREEN_URL: location.pathname, DAY: day } : { SCREEN_URL: location.pathname, YM: ym } })
				.done(function (res) { if (res.error) { body.textContent = res.error; return; } rows = res.result || []; who = act = ''; draw(); })
				.fail(function () { body.textContent = '불러오지 못했습니다. 다시 로그인한 뒤 시도해 주세요.'; });
		}
		bootbox.dialog({ title: '🕘 ' + screen() + ' 수정 이력', message: box, size: 'large', onEscape: true, backdrop: true });
		draw(); load();
	};
	$(function () {
		if (location.pathname.indexOf('/admin/') !== 0 || !document.querySelector('.content-wrapper') || document.documentElement.classList.contains('in-pop')) return;
		// 모든 화면 같은 자리: 화면 제목 바로 오른쪽. 제목 줄이 없는 화면(홈 등)은 넣지 않는다
		var title = document.querySelector('.card-title.bTitle');
		if (!title) return;
		var b = el('button', 'btn btn-sm btn-outline-primary bo-edit-hist');
		b.type = 'button'; b.title = '이 화면을 누가 언제 무엇을 바꿨는지 일별·월별로 봅니다'; b.setAttribute('aria-label', '🕘 수정 이력');
		b.append(el('span', '', '🕘'), el('span', 'lbl', ' 수정 이력'), el('span', 'cnt'));
		b.onclick = api.history;
		title.parentNode.insertBefore(b, title.nextSibling);
	});
})();
