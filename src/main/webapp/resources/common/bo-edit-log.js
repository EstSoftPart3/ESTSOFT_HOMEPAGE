/**
 * 이 화면 최근 수정: 저장·삭제 같은 호출이 성공하면 {화면, 동작, 대상, 바뀐 칸} 을 서버(/admin/feedback/editData.do)에 남긴다.
 * 같은 화면을 보는 다른 관리자에게 알림·👥 목록 상자로 보인다(bo-feedback.js). 탭 안 화면(iframe)·맨 위 창 모두에서 돈다.
 * 바뀐 칸: 팝업에서 처음 누르거나 칠 때 칸 값을 찍어 두고(그 전에는 화면이 값을 채우는 중일 수 있어) 저장 호출 직전 값과 비교한다.
 */
(function () {
	var WRITE = /^(save|delete|insert|update|set|add|remove|apply|close|reopen|cancel|confirm|extend|dispose|rent|return|upload|mark|step|status|act|approve|reject|submit|restore|revert|issue|join|send|sort|link|unlink|wait|traineeFrom|import|move|create|use)/;
	// 급여·개인정보는 값을 남기지 않는다. 단가·금액은 사용자 예시(단가 450→480)대로 보인다
	var SENS = /주민|jumin|rrn|ssn|계좌|account|acct|bank|은행|휴대|mobile|phone|hp|tel|cell|연락처|메일|mail|비밀번호|password|passwd|pwd|급여|연봉|월급|salary|payroll/i;

	function isWrite(url) {
		var n = String(url || '').split('?')[0].split('/').pop();
		return WRITE.test(n) && n.indexOf('List') < 0 && n.indexOf('editData') < 0;
	}
	function actOf(url) {
		var n = String(url || '').split('?')[0].split('/').pop();
		if (/^(delete|remove)/.test(n)) return '삭제';
		if (/^upload/.test(n)) return '파일 올리기';
		if (/^send/.test(n)) return '보내기';
		if (/^(sort|move)/.test(n)) return '순서 변경';
		if (/^(save|insert|update|add|create|import)/.test(n)) return '저장';
		return '상태 변경';
	}
	// 팝업 제목에서 순번 같은 내부 번호를 뺀다: "#12", "(12)", "[12]", "순번 12", "No.12"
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
	function diff(before, after) {
		var b = {}, a = {}, keys = [], out = [];
		before.forEach(function (f) { b[f.k] = f; if (keys.indexOf(f.k) < 0) keys.push(f.k); });
		after.forEach(function (f) { a[f.k] = f; if (keys.indexOf(f.k) < 0) keys.push(f.k); });
		keys.forEach(function (k) {
			var x = b[k] || { val: '' }, y = a[k] || { val: '' }, f = a[k] || b[k];
			if (String(x.val == null ? '' : x.val).trim() === String(y.val == null ? '' : y.val).trim()) return;
			out.push(line(f.label, x.val, y.val, f.sens, f.long));
		});
		return out.slice(0, 10).concat(out.length > 10 ? ['외 ' + (out.length - 10) + '칸'] : []);
	}
	// 팝업도 칸 바로 고치기도 아닐 때(줄의 버튼·칩·체크): 누른 줄의 앞 칸들 = 대상, 누른 것의 글자 = 무엇을
	function rowTarget(cells) {
		return cells.map(function (c) { return String(c || '').replace(/\s+/g, ' ').trim(); }).filter(function (c) { return c && c.length <= 30 && !/^[\d,.\-:\s]+$/.test(c); }).slice(0, 2).join(' · ');
	}
	var api = { isWrite: isWrite, actOf: actOf, cleanTarget: cleanTarget, diff: diff, line: line, rowTarget: rowTarget, SENS: SENS };
	if (typeof module !== 'undefined' && module.exports) { module.exports = api; return; }
	window.BO_EDIT = api;

	// ── 화면(브라우저) 쪽 ──
	function txt(el) { return el ? el.textContent.replace(/[*＊:：]/g, '').replace(/\s+/g, ' ').trim() : ''; }
	function labelOf(el) {
		var l = el.id && document.querySelector('label[for="' + el.id + '"]');
		if (!l) l = el.closest('label');
		if (!l) { var g = el.closest('.form-group, .input-group, td, .col, [class*="col-"]'); l = g && g.querySelector('label'); }
		if (!l) { var tr = el.closest('tr'); l = tr && tr.querySelector('th'); }
		return txt(l).slice(0, 30) || el.getAttribute('placeholder') || el.getAttribute('aria-label') || el.name || '';
	}
	function fields(modal) {
		var seen = {}, out = [];
		[].forEach.call(modal.querySelectorAll('input, select, textarea'), function (el, i) {
			var t = (el.type || '').toLowerCase();
			if (/^(hidden|button|submit|reset|file|image)$/.test(t) || el.closest('.bootbox')) return;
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
	function openModal() {
		var m = [].filter.call(document.querySelectorAll('.modal.show'), function (x) { return !x.classList.contains('bootbox'); });
		return m[m.length - 1] || null;
	}
	// 처음 누르거나 칠 때(값이 바뀌기 전, 캡처 단계) 찍는다. 팝업을 다시 열면 새로
	var pending = null, clicked = null;
	// 표 칸 바로 고치기(hr_script 의 hrEditable)가 저장 호출 바로 전에 넘긴다: { target, lines }
	api.note = function (n) { pending = n; };
	function snap(e) {
		if (e.type !== 'keydown' && e.target.closest) clicked = e.target;
		var m = e.target.closest && e.target.closest('.modal.show');
		if (m && !m.classList.contains('bootbox') && !m.boSnap) m.boSnap = fields(m);
	}
	document.addEventListener('mousedown', snap, true);
	document.addEventListener('keydown', snap, true);
	document.addEventListener('touchstart', snap, true);
	function screen() {
		try {
			var top = window.top.document, me = window.frameElement;
			var tab = [].filter.call(top.querySelectorAll('#boTabs .bo-tab'), function (w) { return w.tab && (me ? w.tab.frame === me : w.tab.self); })[0];
			if (tab) return tab.querySelector('.t').textContent.trim();
		} catch (x) {}
		return document.title;
	}
	$(document).on('hidden.bs.modal', '.modal', function () { this.boSnap = null; })
		// 저장 직전 값으로 비교(성공 처리에서 팝업을 닫고 칸을 비우는 화면이 많다)
		.ajaxSend(function (e, xhr, o) {
			if (!isWrite(o.url)) return;
			var m = openModal(), act = actOf(o.url), n = pending;
			pending = null;
			o.boEdit = { SCREEN_URL: location.pathname, SCREEN_NM: screen(), ACT: act,
				TARGET: n ? n.target || '' : cleanTarget(m && txt(m.querySelector('.modal-title'))) || '',
				DIFF: n ? n.lines.join('\n') : m && m.boSnap && act !== '삭제' ? diff(m.boSnap, fields(m)).join('\n') : '' };
			if (m && !n && act !== '삭제') m.boSnap = fields(m); // 같은 팝업에서 한 번 더 저장하면 그 사이 바뀐 것만
			// 팝업 밖 줄의 버튼·칩·체크: 누른 줄과 누른 것으로라도 남긴다(「저장 · 화면 이름」만 남지 않게)
			var row = !n && !m && clicked && clicked.isConnected !== false && clicked.closest('tr');
			if (row) {
				if (!o.boEdit.TARGET) o.boEdit.TARGET = rowTarget([].map.call(row.cells, function (c) { return c.textContent; }));
				var what = txt(clicked.closest('button, a, label, .badge, td')).slice(0, 20), th = row.closest('table') && clicked.closest('td');
				var head = th && row.closest('table').querySelector('thead tr:last-child') ? txt(row.closest('table').querySelector('thead tr:last-child').cells[th.cellIndex]) : '';
				if (!o.boEdit.DIFF && (what || head)) o.boEdit.DIFF = (head || '누른 것') + (what && what !== head ? ': ' + what : '');
			}
		})
		.ajaxSuccess(function (e, xhr, o) {
			var r = xhr.responseJSON;
			if (!o.boEdit || (r && (r.error || r.result === false))) return;
			if (!o.boEdit.TARGET) o.boEdit.TARGET = o.boEdit.SCREEN_NM;
			$.ajax({ url: '/admin/feedback/editData.do', type: 'POST', data: o.boEdit, global: false });
		});
})();
