<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%><%
	response.setHeader("Cache-Control", "no-store");
%><!doctype html>
<%-- 담당자 알림톡의 「전화 걸기」(로그인 없음). 인터뷰 링크 토큰(?t=)이 곧 권한이고, 링크가 만료되면 번호를 주지 않는다 --%>
<html lang="ko">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex, nofollow">
<meta name="referrer" content="no-referrer">
<title>전화 걸기</title>
<style>
	body { margin: 0; background: #f5f7f9; color: #1f2933; font: 15px/1.5 "Pretendard", "Malgun Gothic", -apple-system, sans-serif; }
	.msg { max-width: 420px; margin: 0 auto; text-align: center; padding: 100px 20px; } h1 { font-size: 22px; margin: 6px 0; } .meta { color: #5f6b76; }
	a.call { display: block; margin-top: 24px; background: #2b8a3e; color: #fff; border-radius: 14px; padding: 18px; font-size: 21px; font-weight: 800; text-decoration: none; }
</style>
</head>
<body>
<div class="msg" id="app"><div class="meta">불러오는 중…</div></div>
<script src="/resources/bo/plugins/jquery/jquery.min.js"></script>
<script>
(function() {
	var token = (/[?&]t=([A-Za-z0-9_-]+)/.exec(location.search) || [])[1] || '', $app = $('#app');
	function msg(title, text) { $app.empty().append($('<h1>').text(title)).append($('<div class="meta">').text(text)); }
	if (!token) return msg('링크가 올바르지 않아요', '받은 알림톡의 버튼을 다시 눌러 주세요.');
	$.ajax({ url: '/intvCallData.do', type: 'POST', data: { t: token }, dataType: 'json' }).done(function(res) {
		if (res.error) return msg('열 수 없어요', res.error);
		var d = res.result, tel = String(d.TEL || '').replace(/[^0-9+]/g, '');
		msg(d.STAFF_NM, [d.CLIENT_NM, d.INTV_DT].filter(Boolean).join(' · '));
		if (!tel) return $app.append($('<div class="meta">').text('인사카드에 휴대폰 번호가 없어요.'));
		$app.append($('<a class="call">').attr('href', 'tel:' + tel).text('📞 ' + d.TEL)).append($('<div class="meta" style="margin-top:12px">').text('전화 화면이 안 뜨면 초록 버튼을 눌러 주세요.'));
		location.href = 'tel:' + tel;
	}).fail(function() { msg('연결하지 못했어요', '잠시 뒤 다시 열어 주세요.'); });
})();
</script>
</body>
</html>
