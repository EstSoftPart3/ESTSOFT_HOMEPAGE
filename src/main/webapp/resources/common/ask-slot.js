// 인터뷰 가능 시간 고르기 공통 조각: 담당자 창(recruit_list.jsp)과 본인 답 화면(intv_ask.jsp)이 같이 쓴다.
// 하루의 시간은 문자열 하나: "AM", "PM", "15:00~16:00" 을 쉼표로 잇는다. 빈 값 = 종일. 서버는 RecruitService.cleanSlot
(function() {
	var NAMES = { AM: '오전', PM: '오후', ALL: '종일', NO: '안 돼요' }, FROM = 8, TO = 20, HALF = [];
	for (var m = FROM * 60; m <= TO * 60; m += 30) HALF.push(('0' + Math.floor(m / 60)).slice(-2) + ':' + ('0' + m % 60).slice(-2));
	function ymd(d) { return d.getFullYear() + '-' + ('0' + (d.getMonth() + 1)).slice(-2) + '-' + ('0' + d.getDate()).slice(-2); }
	function mdw(s) { return (+s.substring(5, 7)) + '/' + (+s.substring(8, 10)) + '(' + '일월화수목금토'.charAt(new Date(+s.substring(0, 4), +s.substring(5, 7) - 1, +s.substring(8, 10)).getDay()) + ')'; }
	function list(p) { return String(p || '').split(',').filter(Boolean); }
	function label(p) { return !p || p === 'AM,PM' ? '종일' : list(p).map(function(x) { return NAMES[x] || x; }).join('·'); }
	// t 부터 30분이 고객사가 되는 시간인가
	function covered(allow, t) {
		return !allow || list(allow).some(function(x) { return x === 'AM' ? t < '12:00' : x === 'PM' ? t >= '12:00' : t >= x.substring(0, 5) && t < x.substring(6); });
	}

	/** 한 주씩 넘기는 평일 줄(이번 주부터 4주). o = { on(날짜), off(날짜), click(날짜) } */
	function week(o) {
		var $w = $('<div class="as-week">'), at = 0, first = new Date(), now = ymd(first);
		first.setDate(first.getDate() + (first.getDay() === 6 ? 2 : first.getDay() === 0 ? 1 : 1 - first.getDay())); // 주말이면 다음 주부터
		function day(i) { return ymd(new Date(first.getFullYear(), first.getMonth(), first.getDate() + at * 7 + i)); }
		function move(n) { return $('<button type="button" class="as-mv">').attr('aria-label', n < 0 ? '앞 주' : '다음 주').text(n < 0 ? '◀' : '▶').prop('disabled', at + n < 0 || at + n > 3).on('click', function() { at += n; paint(); $w.find('.as-mv').eq(n < 0 ? 0 : 1).trigger('focus'); }); }
		function paint() {
			var $g = $('<div class="as-days">');
			$w.empty().append($('<div class="as-nav">').append(move(-1)).append($('<b aria-live="polite">').text((at + 1) + ' / 4주')).append(move(1))).append($g);
			'월화수목금'.split('').forEach(function(x) { $g.append($('<small>').text(x)); });
			for (var i = 0; i < 5; i++) (function(s) {
				// shortcut: 날짜가 정해진 공휴일만 막음(설·추석·대체공휴일 제외), 공휴일 표가 생기면 바꿀 것
				$g.append($('<button type="button" class="as-c">').attr({ 'aria-label': mdw(s), 'data-d': s, 'aria-pressed': !!o.on(s) }).text(+s.substring(5, 7) + '/' + +s.substring(8, 10))
					.prop('disabled', s < now || /-(01-01|03-01|05-05|06-06|08-15|10-03|10-09|12-25)$/.test(s) || !!(o.off && o.off(s))).on('click', function() { o.click(s); $(this).attr('aria-pressed', !!o.on(s)); }));
			})(day(i));
		}
		paint();
		$w[0].repaint = paint;
		return $w;
	}

	/** 오전 · 오후 · 직접 입력(시작 ~ 끝) 네 칸, 여러 개 고름. o = { d: 날짜, value, allow(되는 시간, 빈 값이면 다), change(새 값) } */
	function cells(o) {
		var v = {}, $c = $('<div class="as-cells">');
		list(o.value).forEach(function(x) { if (x === 'ALL') v.AM = v.PM = 1; else if (/~/.test(x)) { v.s = x.substring(0, 5); v.e = x.substring(6); } else v[x] = 1; });
		function ends(s) { var r = [], i = HALF.indexOf(s); while (i >= 0 && i < HALF.length - 1 && covered(o.allow, HALF[i])) r.push(HALF[++i]); return r; }
		function put() { paint(); o.change([v.AM && 'AM', v.PM && 'PM', v.s && v.s + '~' + v.e].filter(Boolean).join(',')); }
		function half(k) {
			return $('<button type="button" class="as-c">').attr({ 'data-p': k, 'aria-pressed': !!v[k], 'aria-label': mdw(o.d) + ' ' + NAMES[k] }).text((v[k] ? '✓ ' : '') + NAMES[k]).prop('disabled', !!o.allow && list(o.allow).indexOf(k) < 0)
				.on('click', function() { v[k] = !v[k]; put(); $c.children('[data-p=' + k + ']').trigger('focus'); });
		}
		function pick(name, times, val, f) {
			var $s = $('<select class="as-c">').attr('aria-label', mdw(o.d) + ' 직접 입력 ' + name).toggleClass('on', !!val).prop('disabled', !times.length).append($('<option value="">').text(name));
			times.forEach(function(t) { $s.append($('<option>').val(t).text(t)); });
			return $s.val(val || '').on('change', function() { f(this.value); put(); });
		}
		function paint() {
			$c.empty().append('<i></i><i></i><b class="as-h">직접 입력</b>').append(half('AM')).append(half('PM'))
				.append(pick('시작', HALF.slice(0, -1).filter(function(t) { return covered(o.allow, t); }), v.s, function(t) {
					var es = ends(t), mine = list(o.allow).filter(function(x) { return /~/.test(x) && t >= x.substring(0, 5) && t < x.substring(6); })[0];
					v.s = t;
					// 끝은 저절로: 고객사가 정한 시간이면 그 끝까지, 아니면 한 시간
					v.e = !t ? '' : v.e && es.indexOf(v.e) >= 0 ? v.e : mine ? mine.substring(6) : es[Math.min(1, es.length - 1)];
				})).append('<span>~</span>').append(pick('끝', v.s ? ends(v.s) : [], v.e, function(t) { v.e = t; if (!t) v.s = ''; }));
		}
		paint();
		return $c;
	}

	$('<style>').text('.as-nav{display:flex;align-items:center;justify-content:space-between;margin-bottom:6px}.as-mv{border:1px solid #ced4da;border-radius:8px;background:#fff;min-width:48px;min-height:40px}.as-mv:disabled{opacity:.35}'
		+ '.as-days{display:grid;grid-template-columns:repeat(5,1fr);gap:4px;text-align:center}.as-days small{color:#868e96}'
		+ '.as-c{box-sizing:border-box;width:100%;min-width:0;min-height:44px;border:1px solid #ced4da;border-radius:8px;background:#fff;color:#1f2933;padding:0 2px;font-size:14px;font-weight:700;text-align:center;white-space:nowrap}'
		+ 'select.as-c{font-size:16px;font-weight:400;-webkit-appearance:none;-moz-appearance:none;appearance:none;text-align-last:center}'
		+ '.as-c[aria-pressed=true],select.as-c.on{background:#0b6e8a;border-color:#0b6e8a;color:#fff;font-weight:700}select.as-c option{background:#fff;color:#1f2933}.as-c:disabled{background:#f1f3f5;color:#adb5bd;border-style:dashed;opacity:1}'
		+ '.as-cells{display:grid;grid-template-columns:1fr 1fr 1.05fr 10px 1.05fr;gap:2px 4px;align-items:center;text-align:center}.as-h{grid-column:3/6;font-size:12px;color:#495057}'
		+ '.as-card{border:1px solid #dfe4e8;border-radius:10px;background:#fff;padding:8px 10px 10px;margin-top:8px}.as-top{display:flex;align-items:center;justify-content:space-between;min-height:34px}'
		+ '.as-x{border:0;background:none;color:#868e96;min-width:40px;min-height:34px}').appendTo('head');

	window.AskSlot = { week: week, cells: cells, label: label, mdw: mdw, ymd: ymd };
})();
