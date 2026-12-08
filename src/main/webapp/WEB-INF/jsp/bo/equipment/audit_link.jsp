<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><%--
  장비 전수조사 메일의 링크 화면(로그인 없이, 휴대폰에서도). 토큰은 그 회차·그 사람 장비에만 쓰인다.
  데이터는 JSON 으로 넘기고 화면은 textContent 로만 그린다(lab/approve_link.jsp 와 같은 방식).
--%><%
	String json = new org.codehaus.jackson.map.ObjectMapper().writeValueAsString(request.getAttribute("view"))
		.replace("<", "\\u003c").replace(">", "\\u003e").replace("&", "\\u0026").replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
	String token = String.valueOf(request.getAttribute("token")).replaceAll("[^A-Za-z0-9_-]", "");
%><!doctype html>
<html lang="ko">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex">
<meta name="referrer" content="no-referrer">
<title>장비 전수조사</title>
<style>
* { box-sizing: border-box; }
body { margin: 0; background: #eef1f4; color: #212529; font: 15px/1.6 "Malgun Gothic", "Apple SD Gothic Neo", sans-serif; }
.wrap { max-width: 640px; margin: 0 auto; padding: 16px 16px 90px; }
.top { background: #0a4a78; color: #fff; border-radius: 10px 10px 0 0; padding: 16px 18px; }
.top small { opacity: .8; display: block; }
.top b { font-size: 19px; }
.card { background: #fff; border-radius: 0 0 10px 10px; padding: 14px 16px; box-shadow: 0 1px 3px rgba(0,0,0,.08); }
.msg { background: #fff; border-radius: 10px; padding: 28px 18px; text-align: center; box-shadow: 0 1px 3px rgba(0,0,0,.08); }
.msg b { display: block; font-size: 18px; margin-bottom: 6px; }
.eq { border: 1px solid #dee2e6; border-radius: 8px; padding: 10px 12px; margin-top: 8px; background: #fff; }
/* 12/8 사용자: 장비 구분별 영역 */
.grp { margin-top: 14px; background: #f4f7f9; border: 1px solid #e1e7ec; border-radius: 10px; padding: 10px 10px 12px; }
.grp-h { display: flex; justify-content: space-between; align-items: center; font-weight: 700; color: #0a4a78; padding: 0 2px; }
.grp-h span { font-weight: 400; font-size: 12px; color: #6c757d; }
.eq .fold-no { display: none; }
/* 접힌 카드: 한 줄(✓ 이름 · 번호 | 작은 버튼) */
.eq.fold { display: flex; align-items: center; gap: 8px; padding: 6px 10px; background: #f3faf7; border-color: #cfe6dc; }
.eq.fold .hd { flex: 1; min-width: 0; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; cursor: pointer; font-size: 13px; }
.eq.fold .hd::before { content: '\2713  '; color: #0b6e8a; font-weight: 700; }
.eq.fold .hd b { font-weight: 600; }
.eq.fold .fold-no { display: inline; color: #212529; font-weight: 700; font-size: 12px; margin-left: 6px; }
.eq.fold .sub, .eq.fold textarea { display: none; }
.eq.fold .opts { margin-top: 0; flex: 0 0 auto; gap: 4px; }
.eq.fold .opts button { flex: 0 0 auto; font-size: 12px; padding: 3px 8px; }
.eq.bad { border-color: #e8a0a0; }
.eq .sub { color: #6c757d; font-size: 12px; }
.eq .eq-no { color: #212529; font-size: 13.5px; font-weight: 700; letter-spacing: .2px; }
.opts { display: flex; gap: 6px; margin-top: 8px; }
.opts button { flex: 1; font: inherit; font-size: 14px; border-radius: 6px; padding: 8px 4px; border: 1px solid #adb5bd; background: #fff; cursor: pointer; }
.opts button[aria-pressed="true"].OK { background: #0b6e8a; border-color: #0b6e8a; color: #fff; }
.opts button[aria-pressed="true"].BAD { background: #b02a37; border-color: #b02a37; color: #fff; }
.opts button[aria-pressed="true"].LOST { background: #343a40; border-color: #343a40; color: #fff; }
textarea { width: 100%; min-height: 60px; margin-top: 8px; font: inherit; font-size: 14px; padding: 6px 8px; border: 1px solid #adb5bd; border-radius: 6px; }
.warn { background: #fff3cd; color: #664d03; border-radius: 6px; padding: 8px 10px; font-size: 13px; margin-bottom: 8px; }
.info { background: #e7f1fb; color: #0a4a78; border-radius: 6px; padding: 8px 10px; font-size: 13px; margin-bottom: 4px; }
.note { color: #6c757d; font-size: 12px; margin-top: 12px; }
.bar { position: fixed; left: 0; right: 0; bottom: 0; background: #fff; border-top: 1px solid #dee2e6; padding: 10px 16px; }
.bar div { max-width: 608px; margin: 0 auto; }
.bar .left { color: #b02a37; font-size: 13px; min-height: 20px; }
.bar button { width: 100%; font: inherit; font-weight: 700; font-size: 16px; border-radius: 8px; padding: 12px; border: 0; background: #0b6e8a; color: #fff; cursor: pointer; }
.bar button:disabled { opacity: .55; cursor: default; }
</style>
</head>
<body>
<div class="wrap" id="app"></div>
<script>
(function() {
	var view = <%= json %>, token = '<%= token %>', app = document.getElementById('app');
	var LABEL = { OK: '이상 없음', BAD: '문제 있음', LOST: '분실' };
	function el(tag, cls, text) { var e = document.createElement(tag); if (cls) e.className = cls; if (text != null) e.textContent = text; return e; }
	function message(title, sub) {
		app.innerHTML = '';
		var m = el('div', 'msg'); m.appendChild(el('b', null, title)); if (sub) m.appendChild(el('div', null, sub));
		app.appendChild(m);
		var bar = document.querySelector('.bar'); if (bar) bar.remove();
	}
	if (view.ERROR) { message('열 수 없는 링크입니다', view.ERROR); return; }

	var rows = view.rows || [], types = view.types || {};
	// 처음 여는 사람은 모두 비어 있고, 이미 제출한 사람은 제출한 값으로 채운다
	var pick = {};
	rows.forEach(function(r) { pick[r.EQP_SQ] = { RESULT_CD: r.RESULT_CD === 'NONE' ? '' : r.RESULT_CD, NOTE: r.NOTE || '' }; });

	var top = el('div', 'top'); top.appendChild(el('small', null, '이에스티소프트 · 장비 전수조사'));
	top.appendChild(el('b', null, view.ym + ' 장비 확인'));
	app.appendChild(top);
	var card = el('div', 'card'); app.appendChild(card);
	if (view.test) card.appendChild(el('div', 'warn', '시험 화면입니다. 제출해도 저장되지 않습니다.'));
	card.appendChild(el('div', null, (view.name || '') + ' 님이 빌려 간 장비 ' + rows.length + '대입니다. 장비마다 상태를 고르고 제출해 주세요.'));
	if (view.submitted) card.appendChild(el('div', 'info', view.submitted + ' 에 제출했습니다. 마감 전까지 고쳐서 다시 제출할 수 있습니다.'));

	// 12/8 사용자: 장비 구분별로 영역을 나눈다(줄은 구분 순서로 온다). 머리에 구분·대수·고른 수
	var grp = null, grpOf = {};
	rows.forEach(function(r) {
		if (!grp || grp.cd !== r.TYPE_CD) {
			grp = el('div', 'grp'); grp.cd = r.TYPE_CD; grp.list = [];
			var h = el('div', 'grp-h'); h.appendChild(document.createTextNode(types[r.TYPE_CD] || r.TYPE_CD || '기타')); grp.cnt = el('span'); h.appendChild(grp.cnt); grp.appendChild(h);
			card.appendChild(grp);
		}
		grp.list.push(r); grpOf[r.EQP_SQ] = grp;
		var p = pick[r.EQP_SQ], box = el('div', 'eq');
		// 12/8 사용자: 「이상 없음」이면 카드를 한 줄로 얇게(✓ 이름 · 번호 + 작은 버튼). 줄을 누르면 다시 펼쳐 특이사항을 적는다
		var hd = el('div', 'hd'); hd.appendChild(el('b', null, [r.BRAND_NM, r.MODEL_NM].filter(Boolean).join(' ') || (types[r.TYPE_CD] || r.TYPE_CD || ''))); hd.appendChild(el('span', 'fold-no', r.EQP_NO)); box.appendChild(hd);
		hd.onclick = function() { if (box.classList.contains('fold')) { box.memoOpen = true; paint(); note.focus(); } };
		// 12/8 사용자: 사내관리번호(장비에 붙은 라벨)를 굵게 강조
		var no = el('div', 'sub'); no.appendChild(el('b', 'eq-no', r.EQP_NO)); if (r.START_DT) no.appendChild(document.createTextNode(' · 대여 ' + r.START_DT)); box.appendChild(no);
		// 12/8 사용자: 어디에 쓰는지(용도 2단계, 예: 내부사용(서버))도 보이게. 틀리면 특이사항에 적는다
		box.appendChild(el('div', 'sub', '용도 ' + (r.PURPOSE_NM || '적힌 용도 없음')));
		var opts = el('div', 'opts'); opts.setAttribute('role', 'group'); opts.setAttribute('aria-label', r.EQP_NO + ' 상태');
		var note = el('textarea'); note.placeholder = '특이사항 (문제 있음·분실은 꼭 적어 주세요)'; note.value = p.NOTE; note.setAttribute('aria-label', r.EQP_NO + ' 특이사항'); note.maxLength = 1000;
		note.oninput = function() { p.NOTE = note.value; paint(); };
		Object.keys(LABEL).forEach(function(k) {
			var b = el('button', k, LABEL[k]); b.type = 'button';
			b.onclick = function() { p.RESULT_CD = k; box.memoOpen = false; paint(); };
			opts.appendChild(b);
		});
		box.appendChild(opts); box.appendChild(note);
		box.paint = function() {
			Array.prototype.forEach.call(opts.children, function(b) { b.setAttribute('aria-pressed', b.className === p.RESULT_CD); });
			var fold = p.RESULT_CD === 'OK' && !box.memoOpen && !p.NOTE.trim();
			box.className = 'eq' + (p.RESULT_CD && p.RESULT_CD !== 'OK' ? ' bad' : '') + (fold ? ' fold' : '');
			hd.title = fold ? '눌러서 펼치기(특이사항 적기)' : '';
		};
		grp.appendChild(box);
	});
	card.appendChild(el('div', 'note', '목록에 없는 장비를 갖고 있거나 이미 반납한 장비가 보이면 그 장비의 특이사항에 적어 주세요. 이 링크는 본인만 사용해 주세요.'));

	var bar = el('div', 'bar'), inner = el('div'), left = el('div', 'left'), send = el('button', null, view.submitted ? '다시 제출하기' : '제출하기');
	send.type = 'button';
	inner.appendChild(left); inner.appendChild(send); bar.appendChild(inner); document.body.appendChild(bar);

	function problem() {
		var none = 0, noNote = 0;
		rows.forEach(function(r) { var p = pick[r.EQP_SQ]; if (!p.RESULT_CD) none++; else if (p.RESULT_CD !== 'OK' && !p.NOTE.trim()) noNote++; });
		return none ? none + '대를 아직 고르지 않았습니다.' : noNote ? '문제 있음·분실을 고른 ' + noNote + '대의 특이사항을 적어 주세요.' : '';
	}
	function paint() {
		Array.prototype.forEach.call(card.querySelectorAll('.eq'), function(b) { b.paint(); });
		Array.prototype.forEach.call(card.querySelectorAll('.grp'), function(g) { var done = g.list.filter(function(r) { return pick[r.EQP_SQ].RESULT_CD; }).length; g.cnt.textContent = g.list.length + '대 · 고름 ' + done + '/' + g.list.length; });
		var why = problem(); left.textContent = why; send.disabled = !!why;
	}
	paint();

	send.onclick = function() {
		if (problem()) return;
		send.disabled = true;
		var items = rows.map(function(r) { return { EQP_SQ: r.EQP_SQ, RESULT_CD: pick[r.EQP_SQ].RESULT_CD, NOTE: pick[r.EQP_SQ].NOTE.trim() }; });
		var bad = items.filter(function(i) { return i.RESULT_CD !== 'OK'; }).length;
		var body = 't=' + encodeURIComponent(token) + '&ITEMS=' + encodeURIComponent(JSON.stringify(items));
		fetch('/equipment/auditLinkData.do', { method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8' }, body: body })
			.then(function(r) { return r.json(); })
			.then(function(res) {
				if (res.error) { alert(res.error); paint(); return; }
				if (res.result === 'TEST') { message('시험 제출 완료', '입력은 모두 맞습니다. 시험 링크라 저장하지 않았습니다.'); return; }
				message('제출했습니다', view.ym + ' 전수조사 · ' + rows.length + '대' + (bad ? ' (문제 있음·분실 ' + bad + '대)' : '') + '. 마감 전까지 이 링크로 다시 고칠 수 있습니다.');
			})
			.catch(function() { alert('제출하지 못했습니다. 잠시 뒤 다시 시도해 주세요.'); paint(); });
	};
})();
</script>
</body>
</html>
