<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%><%
	response.setHeader("Cache-Control", "no-store");
%><!doctype html>
<%-- 인터뷰 가능 시간 답하기(로그인 없음, plans/recruit-intv-ask-spec.html). 토큰(?t=)이 곧 권한. /intvAskData.do, /intvAskSave.do --%>
<html lang="ko">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex, nofollow">
<meta name="referrer" content="no-referrer">
<title>인터뷰 가능 시간</title>
<style>
	* { box-sizing: border-box; }
	body { margin: 0; background: #f5f7f9; color: #1f2933; font: 15px/1.5 "Pretendard", "Malgun Gothic", -apple-system, sans-serif; }
	button, select { font: inherit; color: inherit; }
	.wrap { max-width: 640px; margin: 0 auto; padding: 18px 16px 90px; }
	h1 { font-size: 20px; margin: 0; } .meta { color: #6b7680; font-size: 13px; } .meta a { color: #0b6e8a; font-weight: 700; }
	.grp { background: #fff; border: 1px solid #dfe4e8; border-radius: 12px; padding: 4px 12px; margin-top: 12px; } .grp.alt { border: 2px solid #f08c00; background: #fff9f0; padding: 12px; } .grp .t { font-weight: 800; margin-bottom: 8px; }
	.dr { display: grid; grid-template-columns: 66px repeat(4, 1fr); gap: 5px; align-items: center; padding: 11px 0; border-bottom: 1px dashed #dfe4e8; } .dr:last-child { border-bottom: 0; }
	.dr > b { font-size: 14px; } .dr > button { border: 1px solid #ced4da; border-radius: 9px; background: #fff; padding: 10px 0; font-size: 14px; font-weight: 700; white-space: nowrap; }
	.dr > button[aria-pressed=true] { background: #0b6e8a; border-color: #0b6e8a; color: #fff; } .dr > button.no[aria-pressed=true] { background: #868e96; border-color: #868e96; }
	.dr .tm { grid-column: 2 / -1; font-size: 13px; color: #6b7680; } .dr select { border: 1px solid #ced4da; border-radius: 8px; background: #fff; padding: 6px 8px; font-size: 15px; }
	.days { display: grid; grid-template-columns: repeat(5, 1fr); gap: 5px; text-align: center; } .days b { font-size: 12px; color: #868e96; }
	.days button { border: 1px solid #ced4da; border-radius: 9px; background: #fff; padding: 10px 0; font-size: 14px; font-weight: 700; } .days button[aria-pressed=true] { background: #0b6e8a; border-color: #0b6e8a; color: #fff; } .days button:disabled { color: #ced4da; border-style: dashed; }
	.bar { position: fixed; left: 0; right: 0; bottom: 0; background: #fff; border-top: 1px solid #dfe4e8; padding: 10px 16px; }
	.bar button { display: block; width: 100%; max-width: 608px; margin: 0 auto; border: 0; border-radius: 10px; background: #0b6e8a; color: #fff; font-size: 16px; font-weight: 800; padding: 12px; } .bar button:disabled { opacity: .6; }
	.err { color: #c92a2a; font-size: 14px; text-align: center; margin-top: 10px; font-weight: 700; }
	.msg { text-align: center; padding: 120px 20px; } .msg .big { font-size: 44px; } .msg h1 { margin: 6px 0; }
	[hidden] { display: none !important; }
</style>
</head>
<body>
<div class="wrap" id="app"><div class="msg"><div class="meta">불러오는 중…</div></div></div>
<script src="/resources/bo/plugins/jquery/jquery.min.js"></script>
<script>
(function() {
	var token = (/[?&]t=([A-Za-z0-9_-]+)/.exec(location.search) || [])[1] || '', $app = $('#app');
	var PARTS = [['AM', '오전'], ['PM', '오후'], ['ALL', '종일'], ['NO', '안 돼요']], TIMES = { AM: ['09:00', '10:00', '11:00'], PM: ['13:00', '14:00', '15:00', '16:00', '17:00'] };
	function msg(icon, title, text) { $app.empty().append($('<div class="msg">').append($('<div class="big">').text(icon)).append($('<h1>').text(title)).append($('<div class="meta">').text(text))); $('.bar').remove(); }
	function ymd(d) { return d.getFullYear() + '-' + ('0' + (d.getMonth() + 1)).slice(-2) + '-' + ('0' + d.getDate()).slice(-2); }
	function mdw(s) { return (+s.substring(5, 7)) + '/' + (+s.substring(8, 10)) + ' ' + '일월화수목금토'.charAt(new Date(+s.substring(0, 4), +s.substring(5, 7) - 1, +s.substring(8, 10)).getDay()); }
	if (!token) return msg('⚠️', '링크가 올바르지 않아요', '받은 링크를 그대로 열어 주세요.');
	$.ajax({ url: '/intvAskData.do', type: 'POST', data: { t: token }, dataType: 'json' }).done(function(res) {
		if (res.error) return msg('⏰', '열 수 없어요', res.error);
		paint(res.result);
	}).fail(function() { msg('⚠️', '연결하지 못했어요', '잠시 뒤 다시 열어 주세요.'); });

	function paint(d) {
		var val = {}; // 날짜 → { p, t }
		(d.ans || []).forEach(function(x) { val[x.d] = { p: x.p, t: x.t || '' }; });
		var $list = $('<div class="grp">'), $alt = $('<div class="grp alt">'), $altRows = $('<div>'), $err = $('<div class="err" role="alert">'), $btn = $('<button type="button">보내기</button>');
		function row(day) {
			var $r = $('<div class="dr">').append($('<b>').text(mdw(day))), $tm = $('<div class="tm">');
			PARTS.forEach(function(p) {
				$r.append($('<button type="button">').addClass(p[0] === 'NO' ? 'no' : '').attr({ 'data-p': p[0], 'aria-label': mdw(day) + ' ' + p[1] }).text(p[1]).on('click', function() { val[day] = { p: p[0], t: '' }; $err.text(''); show(); alt(); }));
			});
			function show() {
				var v = val[day] || {}, ts = TIMES[v.p];
				$r.children('button').each(function() { $(this).attr('aria-pressed', $(this).attr('data-p') === v.p); });
				$tm.empty().prop('hidden', !ts);
				if (!ts) return;
				var $s = $('<select>').attr('aria-label', mdw(day) + ' 좋은 시간').append('<option value="">상관없음</option>').on('change', function() { val[day].t = this.value; });
				ts.forEach(function(t) { $s.append($('<option>').val(t).text(t)); });
				$tm.append('좋은 시간 ').append($s.val(v.t || '')).append(' (선택)');
			}
			$r.append($tm);
			show();
			return $r;
		}
		// 물은 날이 모두 「안 돼요」일 때만 다른 날을 고른다
		function allNo() { return d.days.every(function(x) { return val[x] && val[x].p === 'NO'; }); }
		function alt() { $alt.prop('hidden', !allNo()); }
		var $g = $('<div class="days">'), c = new Date(), now = ymd(c);
		'월화수목금'.split('').forEach(function(w) { $g.append($('<b>').text(w)); });
		c.setDate(c.getDate() + (c.getDay() === 6 ? 2 : c.getDay() === 0 ? 1 : 1 - c.getDay()));
		for (var i = 0; i < 19; i++, c.setDate(c.getDate() + 1)) { // 물은 날이 두 주를 다 채워도 고를 날이 남게 세 주
			if (c.getDay() % 6 === 0) continue;
			(function(s) {
				$g.append($('<button type="button">').attr({ 'aria-pressed': !!val[s] && d.days.indexOf(s) < 0, 'data-d': s }).prop('disabled', s < now || d.days.indexOf(s) >= 0 || /-(01-01|03-01|05-05|06-06|08-15|10-03|10-09|12-25)$/.test(s)).text(+s.substring(5, 7) + '/' + +s.substring(8, 10))
					.on('click', function() { if (val[s]) delete val[s]; else val[s] = { p: 'ALL', t: '' }; $(this).attr('aria-pressed', !!val[s]); altRows(); }));
			})(ymd(c));
		}
		function altRows() { $altRows.empty(); Object.keys(val).filter(function(x) { return d.days.indexOf(x) < 0; }).sort().forEach(function(x) { $altRows.append(row(x)); }); }
		d.days.forEach(function(x) { $list.append(row(x)); });
		altRows(); alt();
		var tel = String(d.tel || '').replace(/[^0-9+]/g, '');
		$app.empty().append('<h1>언제 가능하세요?</h1>').append($('<div class="meta">').text([d.STAFF_NM + ' 님', (d.CLIENT_NM || '') + ' 인터뷰'].join(' · ')))
			.append($('<div class="meta">').text('회신 기한 ' + mdw(d.due) + ' ' + d.due.substring(11) + (d.nm ? ' · 문의 ' + d.nm + ' ' : ' ')).append(tel ? $('<a>').attr('href', 'tel:' + tel).text('📞 ' + d.tel) : ''))
			.append($list).append($alt.append('<div class="t">대신 되는 날을 눌러 주세요</div>').append($g).append($altRows)).append($err);
		$('body').append($('<div class="bar">').append($btn));
		$btn.on('click', function() {
			var no = allNo(), ans = Object.keys(val).filter(function(x) { return d.days.indexOf(x) >= 0 || (no && val[x].p !== 'NO'); }).map(function(x) { return { d: x, p: val[x].p, t: val[x].t }; });
			$err.text('');
			if (d.days.some(function(x) { return !val[x]; })) return $err.text('날짜마다 하나씩 눌러 주세요.');
			if (no && ans.length === d.days.length) return $err.text('대신 되는 날을 하나 이상 눌러 주세요.');
			$btn.prop('disabled', true).text('보내는 중…');
			$.ajax({ url: '/intvAskSave.do', type: 'POST', data: { t: token, ANS: JSON.stringify(ans) }, dataType: 'json' }).done(function(res) {
				if (res.error) { $err.text(res.error); $btn.prop('disabled', false).text('보내기'); return; }
				msg('✅', '보냈어요', '감사합니다. 일정이 정해지면 다시 안내해 드릴게요. 회신 기한까지는 이 링크로 다시 들어와 고칠 수 있어요.');
			}).fail(function() { $err.text('보내지 못했어요. 잠시 뒤 다시 눌러 주세요.'); $btn.prop('disabled', false).text('보내기'); });
		});
	}
})();
</script>
</body>
</html>
