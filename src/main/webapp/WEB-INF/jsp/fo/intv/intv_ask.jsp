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
	.grp.alt { border: 2px solid #f08c00; border-radius: 12px; background: #fff9f0; padding: 12px; margin-top: 12px; } .grp .t { font-weight: 800; margin-bottom: 8px; }
	.no { border: 1px solid #ced4da; border-radius: 8px; background: #fff; padding: 0 14px; min-height: 40px; font-size: 14px; font-weight: 700; } .no[aria-pressed=true] { background: #c92a2a; border-color: #c92a2a; color: #fff; }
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
<script src="/resources/common/ask-slot.js?v=20261223a"></script>
<script>
(function() {
	var token = (/[?&]t=([A-Za-z0-9_-]+)/.exec(location.search) || [])[1] || '', $app = $('#app');
	function msg(icon, title, text) { $app.empty().append($('<div class="msg">').append($('<div class="big">').text(icon)).append($('<h1>').text(title)).append($('<div class="meta">').text(text))); $('.bar').remove(); }
	var mdw = AskSlot.mdw;
	if (!token) return msg('⚠️', '링크가 올바르지 않아요', '받은 링크를 그대로 열어 주세요.');
	$.ajax({ url: '/intvAskData.do', type: 'POST', data: { t: token }, dataType: 'json' }).done(function(res) {
		if (res.error) return msg('⏰', '열 수 없어요', res.error);
		paint(res.result);
	}).fail(function() { msg('⚠️', '연결하지 못했어요', '잠시 뒤 다시 열어 주세요.'); });

	function paint(d) {
		var val = {}, slots = d.slots || {}; // 날짜 → 되는 시간("AM,15:00~16:00") 또는 NO
		(d.ans || []).forEach(function(x) { val[x.d] = x.p === 'ALL' ? 'AM,PM' : x.p; });
		var $list = $('<div class="grp">'), $alt = $('<div class="grp alt">'), $altRows = $('<div>'), $err = $('<div class="err" role="alert">'), $btn = $('<button type="button">보내기</button>');
		function asked(day) { return d.days.indexOf(day) >= 0; }
		function row(day) {
			var $r = $('<div class="as-card">').attr('data-d', day), mine = asked(day);
			function show() {
				var no = val[day] === 'NO';
				$r.empty().append($('<div class="as-top">').append($('<b>').text(mdw(day))).append(mine
					? $('<button type="button" class="no">').attr({ 'aria-pressed': no, 'aria-label': mdw(day) + ' 안 돼요' }).text((no ? '✓ ' : '') + '안 돼요').on('click', function() { val[day] = no ? '' : 'NO'; $err.text(''); show(); alt(); $r.find('.no').trigger('focus'); })
					: $('<button type="button" class="as-x">✕</button>').attr('aria-label', mdw(day) + ' 빼기').on('click', function() { flip(day); $week[0].repaint(); })));
				if (mine) $r.append($('<div class="meta">').text('고객사 가능 시간: ').append($('<b>').text(AskSlot.label(slots[day]))));
				$r.append(AskSlot.cells({ d: day, value: no ? '' : val[day], allow: mine ? slots[day] : '', change: function(v) { var was = val[day] === 'NO'; val[day] = v; $err.text(''); if (was) { show(); alt(); } } }));
			}
			show();
			return $r;
		}
		// 물은 날이 모두 「안 돼요」일 때만 다른 날을 고른다
		function allNo() { return d.days.every(function(x) { return val[x] === 'NO'; }); }
		function alt() { $alt.prop('hidden', !allNo()); }
		function flip(day) { if (day in val) delete val[day]; else val[day] = 'AM,PM'; $err.text(''); altRows(); }
		function altRows() { $altRows.empty(); Object.keys(val).filter(function(x) { return !asked(x); }).sort().forEach(function(x) { $altRows.append(row(x)); }); }
		var $week = AskSlot.week({ on: function(x) { return x in val && !asked(x); }, off: asked, click: flip });
		d.days.forEach(function(x) { $list.append(row(x)); });
		altRows(); alt();
		var tel = String(d.tel || '').replace(/[^0-9+]/g, '');
		$app.empty().append('<h1>언제 가능하세요?</h1>').append($('<div class="meta">').text([d.STAFF_NM + ' 님', (d.CLIENT_NM || '') + ' 인터뷰'].join(' · ')))
			.append($('<div class="meta">').text('회신 기한 ' + mdw(d.due) + ' ' + d.due.substring(11) + (d.nm ? ' · 문의 ' + d.nm + ' ' : ' ')).append(tel ? $('<a>').attr('href', 'tel:' + tel).text('📞 ' + d.tel) : ''))
			.append('<div style="font-weight:800;margin-top:14px">되는 시간을 모두 눌러 주세요</div>').append($list).append($alt.append('<div class="t">대신 되는 날을 눌러 주세요</div>').append($week).append($altRows)).append($err);
		$('body').append($('<div class="bar">').append($btn));
		$btn.on('click', function() {
			var no = allNo(), ans = Object.keys(val).filter(function(x) { return asked(x) || no; }).map(function(x) { return { d: x, p: val[x] }; });
			$err.text('');
			if (d.days.some(function(x) { return !val[x]; }) || ans.some(function(x) { return !x.p; })) return $err.text('날짜마다 되는 시간이나 「안 돼요」를 눌러 주세요.');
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
