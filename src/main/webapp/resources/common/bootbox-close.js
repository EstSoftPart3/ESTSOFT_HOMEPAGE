// 팝업 공통 규칙(피드백 8, 12/16) — 화면 팝업(.modal)·bootbox 창 모두
// 닫기: ×·닫기/취소 버튼·Esc·바깥 클릭. 열 때 값과 지금 값이 다를 때만 「저장하지 않은 내용이 있어요」(계속 쓰기 / 버리고 닫기 / 저장하고 닫기).
//   화면이 코드로 닫는 것(저장·삭제 성공 뒤 modal('hide'))은 묻지 않는다. 일부러 안 닫히게 하려면 bootbox 창에 onEscape: false.
// 저장: 주 버튼(바닥글 파란 버튼·submit)을 누르면 요청이 끝날 때까지 잠금(두 번 저장 방지), 성공해 닫히면 「저장했어요」.
// 단축키: 팝업 어디서나 Ctrl+Enter = 주 버튼(메모 칸 .ctrl-send·.enter-send 는 그 칸 규칙, include_bottom).
(function () {
	if (!window.jQuery || !$.fn.modal || !$.fn.modal.Constructor) return;
	var SHORT = '.bootbox-alert,.bootbox-confirm,.bootbox-prompt';
	// 팝업 위 팝업을 닫으면 Bootstrap 4 가 body.modal-open 을 지워 아래 팝업이 스크롤되지 않는다
	$(document).on('hidden.bs.modal', function () { if ($('.modal.show').length) $('body').addClass('modal-open'); });

	// 바깥 클릭은 누를 때와 뗄 때 모두 바깥일 때만(피드백 17). 팝업 안에서 끌다(글 고르기·칸 크기) 바깥에서 떼면
	// click 이 바깥(.modal)에 떨어져 bootbox 가 닫던 것. 다른 처리보다 먼저 받도록 맨 앞에 건다
	var downOn = null;
	document.addEventListener('mousedown', function (e) { downOn = e.target; }, true);
	document.addEventListener('click', function (e) {
		if (e.isTrusted && $(e.target).is('.modal') && downOn !== e.target) { e.stopImmediatePropagation(); e.preventDefault(); }
	}, true);

	// 값 비교: 칸 하나하나의 이름·값·체크. 사용자가 처음 손대기 전(포커스·마우스 누름)과 화면이 값을 채운 뒤(ajax)마다 다시 찍는다
	// 고른 채로 들고 있다가 저장할 때 보내는 칩도 비교한다(누르면 바로 저장되는 칩은 넣지 않는다)
	// shortcut: 칩은 아래 이름만 본다, 저장 전까지 화면에만 있는 새 칩을 만들면 여기에 더한다
	var CHIP = '.in-chip[aria-pressed=true],.rc-wayb[aria-pressed=true],.sc-chip[aria-pressed=true],.sc-pin[aria-pressed=true],.rc-opt[aria-checked=true],.pk-it[aria-checked=true]';
	function snap(m) {
		return $(m).find(':input,' + CHIP).not($(m).find(':button,[type=submit],[type=reset],[type=hidden],.custom-control-input,[data-flag]').not(CHIP)) /* 누르면 바로 저장되는 스위치는 뺀다 */.map(function (i) {
			if ($(this).is(CHIP)) return $(this).closest('[role=group]').attr('aria-label') + ':' + ($(this).attr('aria-label') || $(this).text());
			return (this.name || this.id || i) + '=' + (this.type === 'checkbox' || this.type === 'radio' ? this.checked : $(this).val());
		}).get().join('\u0001');
	}
	function reSnap(m) { if (!$(m).data('boTouched')) $(m).data('boSnap', snap(m)); }
	function dirty(m) { return $(m).data('boSnap') != null && $(m).data('boSnap') !== snap(m); }
	$(document).on('show.bs.modal shown.bs.modal', '.modal', function (e) {
		if (e.target === this) { $(this).removeData('boTouched'); $(this).data('boSnap', snap(this)); }
	});
	$(document).ajaxComplete(function () { setTimeout(function () { $('.modal.show').each(function () { reSnap(this); }); }, 50); });
	document.addEventListener('focusin', function (e) { var m = $(e.target).closest('.modal')[0]; if (m) reSnap(m); }, true);
	document.addEventListener('mousedown', function (e) { var m = $(e.target).closest('.modal')[0]; if (m) reSnap(m); }, true);
	// 사람이 직접 고친 것(isTrusted)부터는 다시 찍지 않는다
	document.addEventListener('input', function (e) { if (e.isTrusted) $(e.target).closest('.modal').data('boTouched', 1); }, true);
	document.addEventListener('change', function (e) { if (e.isTrusted) $(e.target).closest('.modal').data('boTouched', 1); }, true);
	// 칩·달력처럼 코드로 값을 바꾸는 칸도 있어 본문 클릭도 손댄 것으로 본다(탭·링크는 화면 이동이라 빼고)
	// 탭·접기 버튼은 보는 곳만 바꾼다: 그때까지 바꾼 것이 없으면 이어서 화면이 만들거나 채우는 칸은 새 기준으로(빈 곳을 먼저 눌렀어도)
	document.addEventListener('click', function (e) {
		var $t = $(e.target), m = $t.closest('.modal')[0];
		if (!e.isTrusted || !m) return;
		if ($t.closest('.nav-link,[role=tab],button[aria-expanded],summary').length) {
			if (!dirty(m)) $(m).removeData('boTouched');
			setTimeout(function () { reSnap(m); }, 0);
		} else if (!$t.closest('[data-toggle],a[href]').length && $t.closest('.modal-body').length) $(m).data('boTouched', 1);
	}, true);

	// 팝업 안 버튼(보내기·저장·등록 등)으로 서버 저장이 성공하면 그때 값을 새 기준으로(피드백 17: 보내기 뒤 × 는 묻지 않음).
	// 읽기 요청(목록·상세 등)과 {error} 응답은 저장으로 보지 않는다. 화면 처리(입력칸 비우기·목록 다시 읽기)가 끝난 뒤 찍는다
	// shortcut: jQuery ajax 만 본다(fetch 로 저장하는 팝업은 예전처럼 물음), 그런 팝업이 나오면 여기에 같이 건다
	var saving = null, READ = /(list|detail|search|select|get|load|view|badge|presence|seen|preview|count|find|check)[A-Za-z]*\.do/i;
	document.addEventListener('click', function (e) {
		var $b = $(e.target).closest('button,.btn,[type=submit]'), m = $b.closest('.modal')[0];
		if (e.isTrusted && m && !$(m).is(SHORT) && !$b.is('[data-dismiss],.close,.bootbox-close-button')) saving = { m: m, t: Date.now() };
	}, true);
	$(document).ajaxSuccess(function (ev, xhr, s, res) {
		var sv = saving;
		if (!sv || Date.now() - sv.t > 15000 || !/post/i.test(s.type || '') || READ.test(s.url || '') || res && res.error) return;
		saving = null;
		setTimeout(function () { if ($(sv.m).is('.show')) { $(sv.m).removeData('boTouched'); $(sv.m).data('boSnap', snap(sv.m)); } }, 0);
	});

	// 사람이 닫으려는 동작 표시(같은 이벤트 처리 안에서만 유효). 캡처 단계라 Bootstrap·bootbox 처리보다 먼저 붙는다
	var userClose = null;
	function mark(m) { userClose = m; setTimeout(function () { userClose = null; }, 0); }
	function top() { return $('.modal.show').last()[0]; }
	document.addEventListener('click', function (e) {
		var $t = $(e.target), m = $t.closest('.modal')[0];
		if (!m) return;
		if (e.target === m || $t.closest('[data-dismiss="modal"],.close,.bootbox-close-button').length
			|| /^(닫기|취소)$/.test($.trim($t.closest('.modal-footer .btn').text()))) mark(m);
	}, true);
	document.addEventListener('keydown', function (e) { if (e.key === 'Escape') mark(top()); }, true);
	document.addEventListener('keyup', function (e) { if (e.key === 'Escape') mark(top()); }, true); // bootbox 는 keyup 으로 닫는다

	// 주 버튼: 바닥글의 파란 버튼, 없으면 submit
	function mainBtn(m) {
		var $f = $(m).find('.modal-footer').first().find('.btn,button').filter(':visible:not(:disabled)');
		var $b = $f.filter('.btn-primary').last();
		return $b.length ? $b : $f.filter('[type=submit]').last();
	}

	var proto = $.fn.modal.Constructor.prototype, hide = proto.hide;
	proto.hide = function () {
		var m = this._element, $m = $(m);
		if (userClose === m && !$m.is(SHORT) && !$m.data('boAsking') && dirty(m)) {
			$m.data('boAsking', 1);
			var save = mainBtn(m), buttons = {
				discard: { label: '버리고 닫기', className: 'btn-danger', callback: function () { $m.removeData('boSnap'); $m.modal('hide'); } }
			};
			if (save.length) buttons.save = { label: '저장하고 닫기', className: 'btn-outline-primary', callback: function () { save.click(); } };
			buttons.keep = { label: '계속 쓰기', className: 'btn-primary' };
			bootbox.dialog({ title: '저장하지 않은 내용이 있어요', message: '바꾼 내용을 저장하지 않고 닫으면 사라져요.', buttons: buttons, className: 'bo-close-ask', onEscape: true })
				.on('shown.bs.modal', function () { $(this).find('.modal-footer .btn-primary').focus(); })
				.on('hidden.bs.modal', function () { $m.removeData('boAsking'); });
			return;
		}
		return hide.apply(this, arguments);
	};

	// 저장 중 잠금 + 성공해 닫히면 알림. 누른 처리(submit 포함)가 끝난 뒤 요청이 나가 있으면 잠근다
	var lastSave = null;
	$(document).on('click', '.modal-footer .btn-primary, .modal-footer [type=submit]', function () {
		var m = $(this).closest('.modal')[0], b = this;
		if (!m || $(m).is(SHORT) || $(m).is('.bo-close-ask')) return;
		lastSave = { m: m, t: Date.now() };
		setTimeout(function () {
			if (!$.active) return;
			b.disabled = true;
			var off = function () { b.disabled = false; $(document).off('ajaxStop', off); };
			$(document).on('ajaxStop', off);
			setTimeout(off, 20000);
		}, 0);
	});
	$(document).on('hidden.bs.modal', '.modal', function (e) {
		if (e.target !== this || !lastSave || lastSave.m !== this || Date.now() - lastSave.t > 15000) return;
		lastSave = null;
		// 화면이 자기 알림(bootbox.alert)을 띄우면 겹치지 않게 넘긴다
		setTimeout(function () {
			if ($('.bootbox-alert.show').length) return;
			var $t = $('#boSavedToast');
			if (!$t.length) $t = $('<div id="boSavedToast" role="status" aria-live="polite">').css({ position: 'fixed', left: '50%', bottom: 24, transform: 'translateX(-50%)', zIndex: 2050, padding: '8px 16px', borderRadius: 8, background: '#1f7a4d', color: '#fff', fontSize: 13, boxShadow: '0 4px 14px rgba(0,0,0,.2)', display: 'none' }).appendTo('body');
			$t.text('저장했어요').stop(true, true).fadeIn(150).delay(1800).fadeOut(400);
		}, 300);
	});

	// Ctrl+Enter = 주 버튼(맨 위 팝업). 메모 칸(.enter-send·.ctrl-send)은 그 칸이 처리
	$(document).on('keydown', function (e) {
		if (e.key !== 'Enter' || !(e.ctrlKey || e.metaKey) || (e.originalEvent && e.originalEvent.isComposing)) return;
		var m = top();
		if (!m || !$.contains(m, e.target) && e.target !== m || $(e.target).is('textarea.enter-send, textarea.bootbox-input-textarea')) return;
		var b = mainBtn(m);
		if (b.length) { e.preventDefault(); b.click(); }
	});

	if (!window.bootbox) return;
	// bootbox 창: 바깥 클릭·Esc 로 닫히게(기본은 안 닫힘). 확인 여부는 위 hide 가 같이 본다
	var dialog = bootbox.dialog;
	bootbox.dialog = function (o) {
		if (o && typeof o === 'object') {
			if (o.onEscape === undefined) o.onEscape = true;
			if (o.backdrop === undefined && o.onEscape !== false) o.backdrop = true;
		}
		return dialog.apply(this, arguments);
	};

	// 알림 창(bootbox.alert) 공통 모양(12/18): 아이콘 + 굵은 한 줄 요점 + 회색 상자 안 사유, 문장마다 줄바꿈.
	// 「A: B」면 A 가 요점·B 가 사유, 아니면 첫 문장이 요점. 오류 낱말이 있으면 빨간 ❌, 아니면 파란 ℹ. HTML 을 넘기는 알림은 그대로 둔다
	var BAD = /오류|실패|않았|않습니다|없습니다|없어요|못했|못합|할 수 없|error|ERR|먼저|확인해|다시 /i;
	function esc(s) { return $('<div>').text(s).html(); }
	function pretty(msg) {
		var t = $.trim(msg), head = t, body = '', i = t.indexOf(': '), j = t.search(/[.?!。](\s|$)/);
		if (i > 0 && i <= 60) { head = t.slice(0, i); body = t.slice(i + 2); }
		else if (j > 0 && j < t.length - 1) { head = t.slice(0, j + 1); body = $.trim(t.slice(j + 1)); }
		body = body.replace(/([.?!])\s+(?=\S)/g, '$1\n');
		var bad = BAD.test(t);
		return '<div class="bo-alert ' + (bad ? 'bad' : 'info') + '"><div class="bo-alert-ic" aria-hidden="true">' + (bad ? '!' : 'i') + '</div><div class="bo-alert-tx">'
			+ '<div class="bo-alert-hd">' + esc(head) + '</div>' + (body ? '<div class="bo-alert-bd">' + esc(body) + '</div>' : '') + '</div></div>';
	}
	$('<style>').text('.bo-alert-modal .modal-content{border:0;border-radius:12px;box-shadow:0 12px 36px rgba(0,0,0,.18)}.bo-alert-modal .modal-body{padding:22px 22px 8px}.bo-alert-modal .modal-footer{border-top:0;padding:8px 22px 18px}'
		+ '.bo-alert{display:flex;gap:14px;align-items:flex-start}.bo-alert-ic{flex:0 0 34px;height:34px;border-radius:50%;display:flex;align-items:center;justify-content:center;font-weight:800;font-size:18px;color:#fff;font-family:Georgia,serif}'
		+ '.bo-alert.bad .bo-alert-ic{background:#d93025}.bo-alert.info .bo-alert-ic{background:#1a73e8}.bo-alert-tx{flex:1;min-width:0}'
		+ '.bo-alert-hd{font-size:15px;font-weight:700;line-height:1.45;color:#202124;word-break:keep-all;overflow-wrap:anywhere;padding-top:5px}'
		+ '.bo-alert-bd{margin-top:10px;padding:10px 12px;border-radius:8px;background:#f5f6f8;color:#3c4043;font-size:13px;line-height:1.6;white-space:pre-line;word-break:keep-all;overflow-wrap:anywhere}'
		+ '.bo-alert.bad .bo-alert-bd{background:#fdf1f0;color:#8a1c14}').appendTo('head');
	var alert0 = bootbox.alert;
	bootbox.alert = function (a, cb) {
		if (typeof a !== 'string' || /<[a-z][^>]*>/i.test(a)) return alert0.apply(this, arguments);
		return alert0.call(this, { message: pretty(a), callback: cb, className: 'bootbox-alert bo-alert-modal' /* bootbox-alert 표식이 있어야 공통 CSS 가 바닥글을 위로 올리지 않는다 */, centerVertical: true, buttons: { ok: { label: '확인', className: 'btn-primary px-4' } } });
	};
})();
