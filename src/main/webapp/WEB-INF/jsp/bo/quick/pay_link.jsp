<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><%--
  퀵 결제 요청 메일의 링크 화면(로그인 없이, 휴대폰에서도). 토큰은 그 퀵 한 건에만 쓰인다.
  여는 것만으로는 바뀌지 않고 「확인」을 눌러야 저장된다. 데이터는 JSON 으로 넘기고 textContent 로만 그린다(equipment/audit_link.jsp 와 같은 방식).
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
<title>퀵 결제 입력</title>
<style>
* { box-sizing: border-box; }
body { margin: 0; background: #eef1f4; color: #212529; font: 15px/1.6 "Malgun Gothic", "Apple SD Gothic Neo", sans-serif; }
.wrap { max-width: 480px; margin: 0 auto; padding: 16px; }
.top { background: #0a4a78; color: #fff; border-radius: 10px 10px 0 0; padding: 16px 18px; }
.top small { opacity: .8; display: block; }
.top b { font-size: 19px; }
.card { background: #fff; border-radius: 0 0 10px 10px; padding: 14px 18px 18px; box-shadow: 0 1px 3px rgba(0,0,0,.08); }
.msg { background: #fff; border-radius: 10px; padding: 28px 18px; text-align: center; box-shadow: 0 1px 3px rgba(0,0,0,.08); }
.msg b { display: block; font-size: 18px; margin-bottom: 6px; }
dl { display: grid; grid-template-columns: 74px 1fr; gap: 4px 10px; margin: 0 0 14px; padding-bottom: 14px; border-bottom: 1px solid #dee2e6; }
dt { color: #6c757d; } dd { margin: 0; overflow-wrap: anywhere; }
label { display: block; font-weight: 700; margin: 10px 0 4px; }
input { width: 100%; font: inherit; font-size: 17px; padding: 10px 12px; border: 1px solid #adb5bd; border-radius: 8px; background: #fff; }
.err { color: #b02a37; font-size: 13px; min-height: 22px; margin-top: 8px; }
button { width: 100%; font: inherit; font-weight: 700; font-size: 16px; border-radius: 8px; padding: 12px; border: 0; background: #0b6e8a; color: #fff; cursor: pointer; }
button:disabled { opacity: .55; cursor: default; }
</style>
</head>
<body>
<div class="wrap" id="app">
	<div class="top"><small>이에스티소프트 · 퀵 발송</small><b>결제 내용 입력</b></div>
	<form class="card" id="form">
		<dl id="info"></dl>
		<label for="cost">결제 비용(원)</label><input id="cost" inputmode="numeric" autocomplete="off" required placeholder="예: 23,000">
		<label for="payDt">결제일</label><input type="date" id="payDt" required>
		<div class="err" id="err" role="alert"></div>
		<button id="send">확인</button>
	</form>
</div>
<script>
(function() {
	var view = <%= json %>, token = '<%= token %>', $ = function(id) { return document.getElementById(id); };
	function won(n) { return Number(n || 0).toLocaleString('ko-KR') + '원'; }
	function message(title, sub) {
		var m = document.createElement('div'), b = document.createElement('b'), d = document.createElement('div');
		m.className = 'msg'; b.textContent = title; d.textContent = sub; m.appendChild(b); m.appendChild(d);
		$('app').replaceChildren(m);
	}
	if (view.ERROR) { message('열 수 없는 링크입니다', view.ERROR); return; }
	if (view.PAY_CD === 'DONE') { message('이미 결제 완료된 건입니다', view.SEND_DT + ' ' + view.RECV_NM + ' · ' + (view.COST_AMT == null ? '비용 미입력' : won(view.COST_AMT)) + ' · 결제일 ' + (view.PAY_DT || '없음') + '. 고칠 것이 있으면 퀵 발송 담당자에게 알려 주세요.'); return; }

	[['발송일', view.SEND_DT], ['수령인', view.RECV_NM], ['구간', (view.FROM_NM || '-') + ' → ' + (view.TO_ADDR || '-')], ['배송 물품', view.ITEM_TXT || '-']].forEach(function(p) {
		var t = document.createElement('dt'), d = document.createElement('dd');
		t.textContent = p[0]; d.textContent = p[1]; $('info').appendChild(t); $('info').appendChild(d);
	});
	function comma() { var n = $('cost').value.replace(/\D/g, '').slice(0, 8); $('cost').value = n ? Number(n).toLocaleString('ko-KR') : ''; }
	if (view.COST_AMT != null) $('cost').value = view.COST_AMT;
	comma();
	$('cost').oninput = comma;
	var now = new Date();
	$('payDt').value = new Date(now - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10);

	$('form').onsubmit = function(e) {
		e.preventDefault();
		var cost = $('cost').value.replace(/\D/g, ''), dt = $('payDt').value;
		$('err').textContent = '';
		if (!Number(cost)) { $('err').textContent = '결제 비용을 넣어 주세요.'; $('cost').focus(); return; }
		if (dt < view.SEND_DT && !confirm('결제일(' + dt + ')이 발송일(' + view.SEND_DT + ')보다 빠릅니다. 이대로 확인할까요?')) return;
		$('send').disabled = true;
		fetch('/quick/payLinkData.do', { method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8' }, body: 't=' + encodeURIComponent(token) + '&COST_AMT=' + cost + '&PAY_DT=' + encodeURIComponent(dt) })
			.then(function(r) { return r.json(); })
			.then(function(res) {
				if (res.error) { $('err').textContent = res.error; $('send').disabled = false; return; }
				message('결제 완료로 저장했습니다', won(cost) + ' · 결제일 ' + dt + '. 퀵 발송 대장에 들어갔습니다. 창을 닫아도 됩니다.');
			})
			.catch(function() { $('err').textContent = '저장하지 못했습니다. 잠시 뒤 다시 시도해 주세요.'; $('send').disabled = false; });
	};
})();
</script>
</body>
</html>