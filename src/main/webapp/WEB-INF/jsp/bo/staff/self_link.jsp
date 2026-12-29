<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><%--
  정보 수정 요청 메일의 직원 링크 화면(로그인 없이, 휴대폰에서도). 본인 확인을 마쳐야 /self/openData.do 가 값을 준다.
  화면에는 토큰만 넘기고, 받은 값은 textContent·value 로만 그린다(quick/pay_link.jsp 와 같은 방식).
--%><%
	String token = String.valueOf(request.getAttribute("token")).replaceAll("[^A-Za-z0-9_-]", "");
%><!doctype html>
<html lang="ko">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex">
<meta name="referrer" content="no-referrer">
<title>내 정보 확인</title>
<style>
* { box-sizing: border-box; }
body { margin: 0; background: #eef1f4; color: #212529; font: 15px/1.6 "Malgun Gothic", "Apple SD Gothic Neo", sans-serif; }
.wrap { max-width: 520px; margin: 0 auto; padding: 16px 16px 40px; }
.top { background: #0a4a78; color: #fff; border-radius: 10px; padding: 16px 18px; margin-bottom: 12px; }
.top small { opacity: .8; display: block; }
.top b { font-size: 19px; }
.card { background: #fff; border-radius: 10px; padding: 14px 18px 18px; margin-bottom: 12px; box-shadow: 0 1px 3px rgba(0,0,0,.08); }
.card h2 { font-size: 16px; margin: 0 0 6px; }
.msg { text-align: center; padding: 28px 18px; }
.msg b { display: block; font-size: 18px; margin-bottom: 6px; }
label { display: block; font-size: 13px; color: #495057; margin: 8px 0 2px; }
input, select { width: 100%; font: inherit; font-size: 16px; padding: 9px 11px; border: 1px solid #adb5bd; border-radius: 8px; background: #fff; }
input[readonly] { background: #f1f3f5; color: #6c757d; }
input[type=checkbox] { width: 18px; height: 18px; vertical-align: -3px; margin-right: 6px; }
.two { display: grid; grid-template-columns: 1fr 1fr; gap: 0 10px; }
.row { border: 1px solid #dee2e6; border-radius: 8px; padding: 8px 12px 12px; margin-top: 10px; }
.row.new { border-color: #0b6e8a; background: #f6fbfc; }
.row .hd { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.hint { color: #6c757d; font-size: 13px; }
.why { background: #fff4e5; border: 1px solid #f3c98b; border-radius: 8px; padding: 8px 12px; margin: 0 0 6px; font-size: 14px; overflow-wrap: anywhere; }
.err { color: #b02a37; font-size: 14px; min-height: 22px; margin: 6px 0; white-space: pre-line; }
button { font: inherit; border-radius: 8px; cursor: pointer; }
.main { width: 100%; font-weight: 700; font-size: 16px; padding: 12px; border: 0; background: #0b6e8a; color: #fff; }
.sub { padding: 6px 12px; border: 1px solid #0b6e8a; background: #fff; color: #0b6e8a; font-size: 14px; }
.del { padding: 2px 10px; border: 1px solid #ced4da; background: #fff; color: #b02a37; font-size: 13px; flex: none; }
button:disabled { opacity: .55; cursor: default; }
.doc { display: flex; justify-content: space-between; align-items: center; gap: 8px; padding: 8px 0; border-bottom: 1px solid #eef0f2; }
.doc span { overflow-wrap: anywhere; min-width: 0; }
.doc small { display: block; color: #0b6e8a; }
.doc label { margin: 0; flex: none; }
.doc input { position: absolute; width: 1px; height: 1px; opacity: 0; }
.doc input:focus-visible + .sub { outline: 3px solid #86c5d6; }
.chips { display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 6px; }
.chips button { padding: 4px 11px; border: 1px solid #ced4da; border-radius: 999px; background: #fff; font-size: 14px; max-width: 100%; overflow-wrap: anywhere; }
.chips button[aria-pressed=true] { background: #0b6e8a; border-color: #0b6e8a; color: #fff; }
summary { cursor: pointer; font-weight: 700; padding: 4px 0; overflow-wrap: anywhere; }
summary small { display: block; font-weight: 400; color: #6c757d; }
</style>
</head>
<body>
<div class="wrap">
	<div class="top"><small>이에스티소프트 · 인사정보</small><b id="title">내 정보 확인</b></div>
	<div id="app"></div>
</div>
<script>
(function() {
	var token = '<%= token %>', app = document.getElementById('app'), S, start, need, seq = 0;
	// 항목마다 칸 [이름표 코드, 이름, 종류/안내]
	var NAMES = { PHONE: '전화번호', EMAIL: '개인 메일', ADDR: '주소', STATION: '지하철역', BANK: '급여 계좌', EMG: '비상연락망', EDU: '학력', MIL: '병역', TRAIN: '교육·자격', ETC: '기타', CAREER: '수행이력', RRN: '주민등록번호', DOCS: '서류' };
	var FIELDS = {
		PHONE: [['PHONE', '전화번호', { type: 'tel' }]], EMAIL: [['EMAIL', '개인 메일', { type: 'email' }]], ADDR: [['ADDR', '주소(시도)', { ph: '예: 서울시 구로구' }]], STATION: [['STATION', '가까운 지하철역']],
		EDU: [['FINAL_EDU', '최종학력']], MIL: [['MIL_IN_DT', '입대일'], ['MIL_OUT_DT', '전역일'], ['MIL_EXEMPT', '면제사유']], TRAIN: [['CERT_DT', '정보처리기사(취득일)']],
		ETC: [['PREV_CAREER', '이전경력'], ['HOBBY', '취미'], ['LANG_SKILL', '외국어'], ['SPECIALTY', '특기']]
	};
	var LISTS = {
		EMG: { add: '연락처 추가', f: [['C1', '관계', { ph: '예: 배우자' }], ['C2', '전화번호', { type: 'tel' }]] },
		EDU: { add: '학력 추가', f: [['C1', '구분', { list: 'EDU_KINDS' }], ['C2', '학교'], ['C3', '학과'], ['C4', '졸업(년월)'], ['C5', '상태', { list: 'EDU_STATES' }]] },
		TRAIN: { add: '교육·자격 추가', f: [['C1', '교육·자격 이름'], ['C2', '기관'], ['C3', '시작일(취득일)'], ['C4', '종료일']] },
		CAREER: { add: '프로젝트 추가', f: [['PRJ_NM', '프로젝트명', { lock: 1 }], ['CLIENT_NM', '고객사', { lock: 1 }], ['START_YM', '시작월', { type: 'month', lock: 1 }], ['END_YM', '종료월(진행중이면 비움)', { type: 'month', lock: 1 }],
			['COMPANY_NM', '근무회사'], ['WORK_NM', '담당업무'], ['WORK_AREA', '근무지'], ['ROLE_NM', '역할', { chips: 1 }], ['LANG_NM', '언어', { chips: 1 }], ['FRAMEWORK_NM', '프레임워크', { chips: 1 }],
			['DBMS_NM', 'DBMS', { chips: 1 }], ['TOOL_NM', 'TOOL', { chips: 1 }], ['IND_NM', '산업', { chips: 1 }], ['APP_NM', '응용', { chips: 1 }], ['OS_NM', 'O.S', { chips: 1 }], ['MACHINE_NM', '기종', { chips: 1 }], ['ETC_NM', '기타']] }
	};

	function el(tag, cls, text) { var e = document.createElement(tag); if (cls) e.className = cls; if (text !== undefined) e.textContent = text; return e; }
	function btn(cls, text, click) { var b = el('button', cls, text); b.type = 'button'; b.onclick = click; return b; }
	// 오래 열어 두어 본인 확인이 끝났으면, 적은 내용은 두고 확인만 다시 받은 뒤 이어서 보낸다
	function post(url, data, file) {
		return raw(url, data, file).then(function(r) {
			if (!r.error || r.error.indexOf('본인 확인 시간') !== 0) return r;
			return raw('/self/openData.do', {}).then(function(o) {
				if (o.error) return o;
				need = o.result.NEED;
				return new Promise(function(ok) {
					var f = codeForm(function() { f.remove(); ok(raw(url, data, file)); });
					app.prepend(f); scrollTo(0, 0); f.querySelector('input').focus();
				});
			});
		});
	}
	function raw(url, data, file) {
		var b = file ? new FormData() : new URLSearchParams();
		b.append('t', token);
		for (var k in data) b.append(k, data[k]);
		if (file) b.append('file', file);
		return fetch(url, { method: 'POST', body: b }).then(function(r) { if (!r.ok) throw 0; return r.json(); })
			.catch(function() { return { error: '연결하지 못했습니다. 잠시 뒤 다시 시도해 주세요.' }; });
	}
	function message(title, sub, act) {
		var m = el('div', 'card msg');
		m.append(el('b', '', title), el('div', '', sub));
		if (act) { m.append(el('p')); m.append(act); }
		app.replaceChildren(m);
		scrollTo(0, 0);
	}

	// ── 본인 확인 ──
	function codeForm(done) {
		var birth = need === 'BIRTH', f = el('form', 'card'), i = el('input'), e = el('div', 'err'), b = el('button', 'main', '확인'), l = el('label', '', birth ? '생년월일 6자리' : '전화번호 뒤 4자리');
		i.id = 'code'; i.inputMode = 'numeric'; i.autocomplete = 'off'; i.maxLength = birth ? 6 : 4; i.required = true; i.placeholder = birth ? '예: 900102' : '예: 1234';
		l.htmlFor = 'code'; e.setAttribute('role', 'alert');
		f.append(el('h2', '', '본인 확인'), l, i, el('div', 'hint', '5번 틀리면 10분 동안 입력할 수 없습니다.'), e, b);
		f.onsubmit = function(ev) {
			ev.preventDefault();
			b.disabled = true;
			post('/self/openData.do', { CODE: i.value.trim() }).then(function(r) {
				b.disabled = false;
				if (r.error) { e.textContent = r.error; i.select(); return; }
				done(r.result);
			});
		};
		return f;
	}

	// ── 입력 ──
	function input(obj, k, name, o, locked) {
		o = o || {};
		if (o.chips) return chips(obj, k, name);
		var box = el('div'), id = 'f' + (++seq), l = el('label', '', name), i;
		if (o.list) {
			i = el('select');
			[''].concat(S[o.list]).concat(obj[k] && S[o.list].indexOf(obj[k]) < 0 ? [obj[k]] : []).forEach(function(v) { var p = el('option', '', v || '고르기'); p.value = v; i.append(p); });
		} else {
			i = el('input');
			i.type = o.type || 'text';
			if (o.ph) i.placeholder = o.ph;
		}
		i.id = id; l.htmlFor = id; i.value = obj[k] || ''; i.readOnly = !!locked;
		// month 를 모르는 브라우저(사파리)에서는 글자 칸이 된다
		if (o.type === 'month') i.placeholder = '예: 2024-03';
		i.addEventListener('input', function() { obj[k] = i.value; count(); });
		i.addEventListener('change', function() { obj[k] = i.value; count(); });
		box.append(l, i);
		return box;
	}
	// 여러 값 칸: 고른 값과 추천 6개를 눌러 켜고 끄고, 없는 값은 직접 적는다. 저장은 "a, b"
	function chips(obj, k, name) {
		var box = el('div'), id = 'f' + (++seq), l = el('label', '', name), w = el('div', 'chips'), i = el('input');
		function vals() { return String(obj[k] || '').split(',').map(n1).filter(Boolean); }
		function set(v) { obj[k] = v.join(', '); paint(); count(); }
		function paint() {
			var on = vals(), rest = (S.CHIPS && S.CHIPS[k] || []).filter(function(v) { return on.indexOf(v) < 0; }).slice(0, 6);
			w.replaceChildren.apply(w, on.concat(rest).map(function(v) {
				var b = btn('', v, function() { var now = vals(), at = now.indexOf(v); if (at < 0) now.push(v); else now.splice(at, 1); set(now); });
				b.setAttribute('aria-pressed', on.indexOf(v) >= 0);
				return b;
			}));
		}
		function add() { var now = vals(); i.value.split(',').map(n1).forEach(function(v) { if (v && now.indexOf(v) < 0) now.push(v); }); if (n1(i.value)) set(now); i.value = ''; }
		i.id = id; l.htmlFor = id; i.placeholder = '직접 입력(쉼표로 여러 개)';
		i.onchange = add;
		i.onkeydown = function(e) { if (e.key === 'Enter') { e.preventDefault(); add(); } };
		paint();
		box.append(l, w, i);
		return box;
	}
	function cardOf(it) {
		var c = el('section', 'card'), F = S.F;
		c.append(el('h2', '', NAMES[it]));
		S.NOTES.filter(function(n) { return n.ITEM === it; }).forEach(function(n) { c.append(el('p', 'why', '다시 확인해 주세요 · ' + n.LABEL + ': ' + n.WHY)); });
		if (it === 'BANK') {
			c.append(input(F, 'BANK_NM', '은행'), el('div', 'hint', '지금 계좌: ' + (S.ACCOUNT_NOW || '없음')), input(F, 'ACCOUNT', '새 계좌번호', { ph: '바꿀 때만 전체 번호 입력' }), el('div', 'hint', '비워 두면 지금 계좌를 그대로 써요. 본인 명의 계좌만 넣어 주세요.'));
		} else if (it === 'RRN') {
			if (S.RRN_NOW) c.append(el('div', 'hint', '입력한 번호: ' + S.RRN_NOW));
			c.append(input(F, 'RRN', '주민등록번호 13자리', { ph: '900102-1234567' }));
		} else if (it === 'DOCS') docs(c);
		else (FIELDS[it] || []).forEach(function(f) { c.append(input(F, f[0], f[1], f[2])); });
		if (LISTS[it]) { var b = el('div'); c.append(b); rows(it, b); }
		return c;
	}
	function rows(it, box, open) {
		var d = LISTS[it], list = S.L[it];
		box.replaceChildren();
		list.forEach(function(r) {
			var dep = String(r.K || '').charAt(0) === 'D', w = el('div', 'row' + (r.K ? '' : ' new')), body = it === 'CAREER' ? el('details') : el('div'), g = el('div', it === 'CAREER' ? '' : 'two');
			var del = dep ? null : btn('del', '삭제', function() {
				if (r.K && !confirm('이 내용을 삭제할까요? 담당자가 확인한 뒤 인사카드에서 지워집니다.')) return;
				list.splice(list.indexOf(r), 1); rows(it, box); count();
			});
			if (it === 'CAREER') {
				var s = el('summary', '', r.PRJ_NM || '새 프로젝트');
				s.append(el('small', '', r.K ? [r.CLIENT_NM, r.START_YM + ' ~ ' + (r.END_YM || '진행중')].filter(Boolean).join(' · ') : '아래 칸을 채워 주세요'));
				body.append(s); body.open = r === open;
				if (dep) body.append(el('div', 'hint', '회사 투입 기록이라 이름·고객사·기간은 회사에서 관리해요. 나머지만 고칠 수 있어요.'));
			}
			d.f.forEach(function(f) { g.append(input(r, f[0], f[1], f[2], dep && f[2] && f[2].lock)); });
			body.append(g);
			w.append(body);
			if (del) { var h = el('div', 'hd'); h.append(el('span', 'hint', r.K ? '' : '새로 추가'), del); w.append(h); }
			box.append(w);
		});
		if (!list.length) box.append(el('p', 'hint', '등록된 내용이 없어요.'));
		var add = btn('sub', '＋ ' + d.add, function() { var n = {}; d.f.forEach(function(f) { n[f[0]] = ''; }); list.push(n); rows(it, box, n); count(); });
		add.style.marginTop = '10px';
		box.append(add);
	}
	function docs(c) {
		var err = el('div', 'err');
		c.append(el('div', 'hint', '사진(jpg·png)이나 PDF, 한 파일 7MB까지. 올린 뒤 아래 「제출하기」를 눌러야 담당자에게 전달돼요.'));
		S.DOCS.forEach(function(d) {
			var w = el('div', 'doc'), nm = el('span', '', d.NM), sm = el('small', '', d.FILE_NM || ''), l = el('label'), f = el('input'), b = el('span', 'sub', d.FILE_NM ? '바꾸기' : '올리기'), x = btn('del', '빼기', function() {
				post('/self/fileDeleteData.do', { DOC_CD: d.CD }).then(function(r) { if (r.error) { err.textContent = r.error; return; } d.FILE_NM = null; paint(); });
			});
			function paint() { sm.textContent = d.FILE_NM || ''; b.textContent = d.FILE_NM ? '바꾸기' : '올리기'; x.hidden = !d.FILE_NM; count(); }
			f.type = 'file'; f.accept = '.pdf,.jpg,.jpeg,.png'; f.setAttribute('aria-label', d.NM + ' 파일 고르기');
			b.style.borderRadius = '8px';
			f.onchange = function() {
				if (!f.files[0]) return;
				err.textContent = ''; b.textContent = '올리는 중…';
				post('/self/fileData.do', { DOC_CD: d.CD }, f.files[0]).then(function(r) { f.value = ''; if (r.error) err.textContent = d.NM + ': ' + r.error; else { d.FILE_NM = r.result; } paint(); });
			};
			nm.append(sm); l.append(f, b); w.append(nm, l, x); c.append(w);
			x.hidden = !d.FILE_NM;
		});
		c.append(err);
	}

	// ── 바뀐 개수·제출 ──
	var send, errBox;
	function n1(v) { return String(v == null ? '' : v).replace(/\s+/g, ' ').trim(); }
	function same(a, b) { for (var k in a) if (n1(a[k]) !== n1(b[k])) return false; return true; }
	function changes() {
		// 처음 받은 값(이미 제출한 것이 있으면 그 개수부터)과 다른 것만 센다. 정확한 비교는 서버가 한다
		var n = 0, F = S.F, B = start.F;
		if ('BANK_NM' in F) n += n1(F.BANK_NM) !== n1(B.BANK_NM) || n1(F.ACCOUNT) ? 1 : 0;
		for (var k in F) if (k !== 'BANK_NM' && k !== 'ACCOUNT' && n1(F[k]) !== n1(B[k])) n++;
		for (var it in S.L) {
			var old = {};
			start.L[it].forEach(function(r) { if (r.K) old[r.K] = r; });
			S.L[it].forEach(function(r) { if (!r.K) n++; else { if (!same(r, old[r.K])) n++; delete old[r.K]; } });
			n += Object.keys(old).length;
		}
		S.DOCS.forEach(function(d) { if (d.FILE_NM) n++; });
		return n;
	}
	function count() {
		if (!send) return;
		var n = changes();
		send.textContent = S.STATUS_CD === 'SENT' ? (n ? '제출하기 (' + n + '개 바뀜)' : '바뀐 내용 없음으로 제출') : '다시 제출하기';
	}
	function submit() {
		errBox.textContent = ''; send.disabled = true;
		post('/self/submitData.do', { FORM: JSON.stringify({ F: S.F, L: S.L }) }).then(function(r) {
			send.disabled = false;
			if (r.error) { errBox.textContent = r.error; return; }
			if (r.result) message('제출했습니다', r.result + '개 바뀐 내용을 담당자가 확인한 뒤 인사카드에 적용합니다. 담당자가 확인하기 전까지는 다시 고쳐 제출할 수 있습니다.', btn('sub', '다시 고치기', load));
			else message('확인해 주셔서 고맙습니다', '바뀐 내용 없이 제출했습니다. 창을 닫아도 됩니다.');
		});
	}
	function draw(v) {
		S = v;
		start = JSON.parse(JSON.stringify({ F: v.F, L: v.L }));
		document.getElementById('title').textContent = v.NAME + ' 님의 정보';
		app.replaceChildren();
		var top = el('div', 'card');
		top.append(el('div', '', v.STATUS_CD === 'RE' ? '담당자가 다시 확인을 부탁한 항목이에요. 사유를 보고 고쳐서 제출해 주세요.' : v.STATUS_CD === 'SUBMIT' ? '이미 제출했어요. 담당자가 확인하기 전까지 다시 고쳐 제출할 수 있어요.' : '바뀐 내용만 고치고 맨 아래에서 제출해 주세요. 그대로면 바로 제출하면 돼요.'),
			el('div', 'hint', '제출 기한 ' + v.DUE_DT));
		app.append(top);
		v.ITEMS.forEach(function(it) { app.append(cardOf(it)); });
		errBox = el('div', 'err'); errBox.setAttribute('role', 'alert');
		send = btn('main', '', submit);
		app.append(errBox, send);
		count(); scrollTo(0, 0);
	}
	function load() {
		post('/self/openData.do', {}).then(function(r) {
			if (r.error) message('열 수 없는 링크입니다', r.error);
			else if (r.result.NEED) { need = r.result.NEED; app.replaceChildren(codeForm(draw)); }
			else draw(r.result);
		});
	}
	load();
})();
</script>
</body>
</html>
