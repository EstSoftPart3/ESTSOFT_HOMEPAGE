/*
 * 피드백·업데이트 내역 공통(모든 관리자 화면, include_bottom.jspf 에서 불러옴). 서버는 BoFeedbackController.
 * - 상단 💬 피드백 버튼(#fbBtn): 쓰기 + 내 피드백/전체 상태 보기. 숫자는 상태가 바뀌었는데 안 본 내 피드백
 * - BO_UPDATE(sq): 업데이트 상세 팝업(기획서 형태), BO_SPEC(fbSq): 피드백 기획서 팝업
 * - 왼쪽 메뉴 '업데이트 내역'에 새 건 N 표시(본 마지막 번호는 브라우저에 기억)
 */
(function () {
	var STATUS = { NEW: '접수', REVIEW: '검토 대기', ING: '진행 중', DONE: '반영', HOLD: '보류', REJECT: '반려' };
	var TONE = { NEW: '', REVIEW: 'warn', ING: 'rent', DONE: 'ok', HOLD: '', REJECT: 'bad' };
	var KIND = { INCONV: '불편', BUG: '오류', NEW: '새 기능' };
	var UPD_URL = '/admin/update/openUpdateList.do', SEEN_KEY = 'boUpdateSeen';

	// 공통코드(FB_KIND·FB_STATUS)가 있으면 그 이름을 쓴다
	function names(grp, base) {
		var m = $.extend({}, base);
		if (window.HR_ALL_CODES) HR_ALL_CODES.forEach(function (c) { if (c.GRP === grp) m[c.CD] = c.NM; });
		return m;
	}
	window.BO_FB = { status: function () { return names('FB_STATUS', STATUS); }, kind: function () { return names('FB_KIND', KIND); }, tone: TONE,
		// 업데이트 내역 분류(TB_EEP_UPDATE_H.KIND_CD): [이름, 배지 색]
		updKind: { NEW: ['새 기능', 'rent'], UI: ['화면 개선', ''], FIX: ['오류 수정', 'bad'], PROC: ['프로세스·운영', 'warn'] },
		updPill: function (k) { var v = BO_FB.updKind[k] || BO_FB.updKind.UI; return pill(v[0], v[1]); },
		// 진행 중인 건에 의견·코멘트를 남기면 진행이 풀리고 접수로 돌아가므로 한 번 더 묻는다
		confirmIng: function (f, go) {
			if (f.STATUS_CD !== 'ING') { go(); return; }
			bootbox.confirm({ title: '진행 중인 피드백입니다', message: '지금 남기면 <b>진행이 취소되고 접수로 돌아갑니다.</b><br>다음 처리 때 개발하지 않고 이 내용까지 반영해 기획서를 다시 만들며, 관리자가 다시 진행을 눌러야 개발됩니다.<br>그래도 남길까요?',
				buttons: { cancel: { label: '취소' }, confirm: { label: '접수로 돌리고 남기기', className: 'btn-danger' } }, callback: function (ok) { if (ok) go(); } });
		} };

	function esc(s) { return $('<div>').text(s == null ? '' : String(s)).html(); }
	function pill(text, tone) { return $('<span class="fb-pill">').addClass(tone || '').text(text); }
	function post(url, data, done) {
		$.post(url, data).done(function (res) {
			if (res.error) { bootbox.alert(res.error); return; }
			done(res.result);
		}).fail(function () { bootbox.alert('처리하지 못했습니다. 다시 로그인한 뒤 시도해 주세요.'); });
	}
	function lines(txt) { return $('<ul>').append(String(txt || '').split('\n').map(function (l) { return l.trim(); }).filter(Boolean).map(function (l) { return $('<li>').text(l.replace(/^[-·•]\s*/, '')); })); }
	// Claude 가 만든 기획서 HTML 은 스크립트 없이 분리된 칸(sandbox)에서만 보인다
	function specFrame(html, h) { return $('<iframe class="fb-spec" sandbox title="기획서">').attr('srcdoc', html).css('height', h || 420); }

	// ── 업데이트 상세 ──
	// onCheck: 내 피드백에서 열면 「✅ 확인 완료」 버튼(누르면 확인 완료 탭으로)
	window.BO_UPDATE = function (sq, onCheck) {
		post('/admin/update/detailData.do', { UPD_SQ: sq }, function (u) {
			if (!u) return;
			var $b = $('<div class="fb-upd">');
			$b.append($('<div class="fb-meta">').text([u.DEPLOY_DT + ' 배포', u.SCREENS, u.COMMIT_ID ? '커밋 ' + u.COMMIT_ID : ''].filter(Boolean).join(' · ')));
			if (u.FB_SQ) $b.append($('<div class="fb-req">').append($('<b>').text('💬 요청자 ' + (u.FB_EMPLY_NM || ''))).append(document.createTextNode(' · ' + (u.FB_REG_DT || '') + ' · "' + (u.FB_CONTENT || '') + '"'))
				.append(u.FB_ACT_NM ? $('<span class="fb-mute">').text(' · 진행: ' + u.FB_ACT_NM + ' ' + (u.FB_ACT_DT || '')) : ''));
			if (u.SPEC_HTML) $b.append(specFrame(u.SPEC_HTML, 320));
			$b.append($('<div class="fb-three">').append([['수정한 것', u.CHANGED_TXT], ['테스트할 것', u.TESTS_TXT], ['주의할 것', u.CAUTIONS_TXT]].map(function (x) {
				return $('<div>').append($('<b>').text(x[0])).append(lines(x[1]));
			})));
			bootbox.dialog({ title: BO_FB.updPill(u.KIND_CD).prop('outerHTML') + (u.MAJOR_YN === 'Y' ? ' ⭐' : '') + ' ' + esc(u.TITLE) + (u.FB_SQ ? ' <span class="fb-pill warn">💬 피드백 반영</span>' : ''), message: $b, size: 'xl', onEscape: true, backdrop: true,
				buttons: $.extend({ ok: { label: '닫기', className: 'btn-sm btn-outline-secondary' } }, onCheck ? { check: { label: '✅ 확인 완료', className: 'btn-sm btn-primary', callback: onCheck } } : {}) });
		});
	};

	// ── 피드백 기획서 ──
	window.BO_SPEC = function (fbSq) {
		post('/admin/feedback/detailData.do', { FB_SQ: fbSq }, function (f) {
			if (!f || !f.SPEC_HTML) { bootbox.alert('아직 기획서가 없습니다. 평일 오전 9시 30분·11시, 오후 2시·4시에 만들어집니다.'); return; }
			bootbox.dialog({ title: '기획서 — ' + esc(String(f.CONTENT).substring(0, 60)), message: specFrame(f.SPEC_HTML, '70vh'), size: 'xl', onEscape: true, backdrop: true });
		});
	};

	// ── 피드백 팝업(상단 버튼) ──
	function activeScreen() {
		var t = document.querySelector('#boTabs .bo-tab.on');
		return (t ? t.textContent : document.title).replace(/[×✕]/g, '').trim();
	}

	function openFeedback() {
		var kind = BO_FB.kind(), tab = 'todo', data = null;
		var $kind = $('<select class="form-control form-control-sm" aria-label="종류">');
		$.each(kind, function (k, v) { $kind.append($('<option>').val(k).text(v)); });
		var $screen = $('<input class="form-control form-control-sm" maxlength="100" aria-label="화면">').val(activeScreen());
		var $ta = $('<textarea class="form-control form-control-sm enter-send ctrl-send" rows="3" maxlength="4000" aria-label="피드백 내용" placeholder="무엇이 불편한지, 어떻게 되면 좋을지 적어 주세요 · Enter 줄바꿈 · 보내기 버튼(Ctrl+Enter)으로 등록">');
		var $send = $('<button type="button" class="btn btn-sm btn-primary">보내기</button>');
		var $seg = $('<div class="fb-seg" role="tablist">'), $list = $('<div class="fb-list">');
		var $box = $('<div>').append($('<div class="form-row">')
			.append($('<div class="col-6 mb-2">').append('<label class="small mb-1">화면</label>').append($screen))
			.append($('<div class="col-6 mb-2">').append('<label class="small mb-1">종류</label>').append($kind)))
			.append('<label class="small mb-1">내용</label>').append($ta).append($('<div class="text-right mt-1">').append($send)).append($seg).append($list);

		function draw() {
			var me = data.me, status = BO_FB.status(), my = data.list.filter(function (f) { return f.EMPLY_ID === me; });
			// 12/24 사용자: 내 피드백을 확인 전 / 확인 완료로. 확인 전은 반영·반려돼 내가 볼 차례인 것부터
			var todo = my.filter(function (f) { return !f.CHECK_DT; }), done = my.filter(function (f) { return f.CHECK_DT; });
			var ended = function (f) { return f.STATUS_CD === 'DONE' || f.STATUS_CD === 'REJECT'; };
			todo = todo.filter(ended).concat(todo.filter(function (f) { return !ended(f); }));
			var rows = { todo: todo, done: done, all: data.list }[tab];
			$seg.empty().append([['todo', '확인 전', todo.length], ['done', '확인 완료', done.length], ['all', '전체', data.list.length]].map(function (s) {
				return $('<button type="button" role="tab">').attr('aria-selected', s[0] === tab).toggleClass('on', s[0] === tab).text(s[1] + ' ' + s[2]).on('click', function () { tab = s[0]; draw(); });
			}));
			$list.empty();
			if (!rows.length) $list.append($('<div class="fb-mute py-2">').text({ todo: '확인할 내 피드백이 없습니다.', done: '아직 확인한 피드백이 없습니다.', all: '아직 피드백이 없습니다.' }[tab]));
			rows.slice(0, 50).forEach(function (f) {
				var $st = pill(status[f.STATUS_CD] || f.STATUS_CD, TONE[f.STATUS_CD]);
				var $it = $('<div class="fb-it">').append($('<div class="fb-who">').append($('<b>').text(f.EMPLY_ID === me ? '나' : (f.EMPLY_NM || f.EMPLY_ID)))
					.append($('<span>').text([f.REG_DT, f.SCREEN_NM, kind[f.KIND_CD] || f.KIND_CD].filter(Boolean).join(' · '))).append($st))
					.append($('<div class="fb-txt">').text(f.CONTENT));
				var mineEnded = f.EMPLY_ID === me && ended(f);
				if (f.EMPLY_ID === me) $it.append(stages(f, ended(f)));
				if (f.STATUS_CD === 'REJECT' && f.REJECT_REASON) $it.append($('<div class="fb-why">').text('반려 사유: ' + f.REJECT_REASON));
				var open = !ended(f);
				var onCheck = mineEnded && !f.CHECK_DT ? function () { check(f, 'Y'); } : null;
				if (f.STATUS_CD === 'DONE' && f.UPD_SQ) $it.append($('<button type="button" class="btn btn-link btn-sm p-0">').text('→ 업데이트 내역 보기').on('click', function () { BO_UPDATE(f.UPD_SQ, onCheck); }));
				else if (f.HAS_SPEC == 1 && open && f.EMPLY_ID === me) mySpec($it, f);
				else if (f.HAS_SPEC == 1) $it.append($('<button type="button" class="btn btn-link btn-sm p-0">').text('기획서 보기').on('click', function () { BO_SPEC(f.FB_SQ); }));
				else if (f.STATUS_CD === 'NEW' && f.EMPLY_ID === me) $it.append($('<div class="fb-mute small">').text('기획서는 평일 9시 30분·11시·14시·16시에 만들어집니다.'));
				if (onCheck) $it.addClass('hl').append($('<div class="text-right">').append($('<button type="button" class="btn btn-sm btn-primary py-0">').text('✅ 확인 완료').on('click', onCheck)));
				else if (mineEnded) $it.append($('<div class="fb-mute small d-flex">').append($('<span class="mr-auto">').text('✅ ' + f.CHECK_DT + ' 확인 완료'),
					$('<button type="button" class="btn btn-link btn-sm p-0">').text('확인 전으로').on('click', function () { check(f, 'N'); })));
				$list.append($it);
			});
		}
		// 접수 → 기획서 → 진행 → 반영(반려) → 확인, 지금 단계까지 진하게
		function stages(f, end) {
			var at = f.CHECK_DT ? 4 : end ? 3 : f.STATUS_CD === 'ING' ? 2 : f.HAS_SPEC == 1 ? 1 : 0;
			var names = ['접수', '기획서', '진행', f.STATUS_CD === 'REJECT' ? '반려' : '반영', '확인'];
			return $('<div class="fb-stage">').append(names.map(function (n, i) { return $('<span>').toggleClass('on', i <= at).toggleClass('now', i === at).text(n); }));
		}
		function check(f, yn) {
			post('/admin/feedback/checkData.do', { FB_SQ: f.FB_SQ, CHECK: yn }, function () { tab = yn === 'Y' ? 'done' : 'todo'; load(); });
		}
		// 내 피드백에 기획서가 붙었으면: 예상 시간·바꿀 것 요약, 기획서 보기, 의견(남기면 접수로 돌아가 다시 만든다)
		function mySpec($it, f) {
			$it.addClass('hl').find('.fb-who .fb-pill').after($('<span class="fb-pill warn">').text('📄 기획서 나옴'));
			var plan = String(f.PLAN_TXT || '').split('\n').filter(function (l) { return $.trim(l); });
			var $s = $('<div class="fb-sum">').appendTo($it);
			$s.append($('<div class="fb-k">').text((f.EST_TXT ? '예상 ' + f.EST_TXT + ' · ' : '') + '바꿀 것'));
			if (plan.length) $s.append(lines(plan.slice(0, 3).join('\n')).append(plan.length > 3 ? $('<li class="fb-mute">').text('외 ' + (plan.length - 3) + '개 — 기획서에서 보기') : ''));
			$s.append($('<button type="button" class="btn btn-sm btn-outline-primary py-0">').text('📄 기획서 보기').on('click', function () { BO_SPEC(f.FB_SQ); }));
			var $c = $('<textarea class="form-control form-control-sm enter-send ctrl-send mt-2" rows="2" maxlength="4000" aria-label="기획서 의견" placeholder="이 기획서에 의견 남기기 · 맞아요 / 이렇게 바꿔 주세요 · Enter 줄바꿈 · 보내기 버튼(Ctrl+Enter)으로 등록">');
			var $go = $('<button type="button" class="btn btn-sm btn-primary py-0">의견 보내기</button>').on('click', function () {
				if (!$.trim($c.val())) { $c.focus(); return; }
				BO_FB.confirmIng(f, function () {
					$go.prop('disabled', true);
					$.post('/admin/feedback/commentData.do', { FB_SQ: f.FB_SQ, CONTENT: $c.val() }).done(function (res) {
						if (res.error) { $go.prop('disabled', false); bootbox.alert(res.error); return; }
						load();
					}).fail(function () { $go.prop('disabled', false); });
				});
			});
			$c.on('enter-send', function () { if (!$go.prop('disabled')) $go.click(); });
			$s.append($c).append($('<div class="d-flex align-items-center mt-1">').append($('<span class="fb-mute small mr-auto">').text('남기면 접수로 돌아가고, 다음 처리 때 의견까지 반영해 기획서를 다시 만들어요.')).append($go));
		}
		function load() { post('/admin/feedback/listData.do', {}, function (r) { data = r; draw(); }); }

		$send.on('click', function () {
			if (!$.trim($ta.val())) { $ta.focus(); return; }
			$send.prop('disabled', true);
			$.post('/admin/feedback/saveData.do', { SCREEN_NM: $screen.val(), SCREEN_URL: location.pathname, KIND_CD: $kind.val(), CONTENT: $ta.val() }).done(function (res) {
				$send.prop('disabled', false);
				if (res.error) { bootbox.alert(res.error); return; }
				$ta.val(''); tab = 'todo'; load();
			}).fail(function () { $send.prop('disabled', false); });
		});
		$ta.on('enter-send', function () { if (!$send.prop('disabled')) $send.click(); });

		bootbox.dialog({ title: '💬 피드백', message: $box, onEscape: true, backdrop: true }).on('shown.bs.modal', function () { $ta.focus(); });
		load();
		// 팝업을 열면 바뀐 상태를 본 것으로 친다
		$.post('/admin/feedback/seenData.do').always(function () { paintBadge(0); });
	}

	function paintBadge(n) {
		var $d = $('#fbBtn .fb-dot');
		$d.text(n || '').prop('hidden', !n);
		$('#fbBtn').attr('aria-label', '피드백' + (n ? ' (상태 바뀐 내 피드백 ' + n + '건)' : ''));
	}

	// 업데이트 내역 메뉴의 N: 본 마지막 번호보다 새 건이 있으면
	function paintNew(latest) {
		var seen = 0;
		try { seen = Number(localStorage.getItem(SEEN_KEY) || 0); } catch (e) { return; }
		if (location.pathname === UPD_URL || window.BO_UPDATE_PAGE) { try { localStorage.setItem(SEEN_KEY, latest || 0); } catch (e) {} return; }
		var on = latest && latest > seen;
		[].forEach.call(document.querySelectorAll('aside a.nav-link[href="' + UPD_URL + '"] p'), function (p) {
			var b = p.querySelector('.fb-new');
			if (on && !b) { b = document.createElement('span'); b.className = 'fb-new'; b.textContent = 'N'; p.appendChild(b); }
			if (!on && b) b.remove();
		});
	}
	window.BO_UPDATE_SEEN = function (latest) { try { localStorage.setItem(SEEN_KEY, latest || 0); } catch (e) {} };

	// ── 지금 접속 중(상단 바 #boWho). 맨 위 창만 보낸다: 화면명은 지금 탭, 작업 중은 bo-tabs.js 가 매기는 노란 점(열린 팝업·고치는 칸) ──
	function presenceState() {
		var dot = document.querySelector('#boTabs .bo-tab.on.dot') || document.querySelector('#boTabs .bo-tab.dot');
		var tab = dot || document.querySelector('#boTabs .bo-tab.on');
		var url = tab && tab.tab ? tab.tab.url : location.pathname, a = document.createElement('a');
		a.href = url;
		var busy = tab ? !!dot : !!document.querySelector('.modal.show');
		var on = document.querySelector('#boTabs .bo-tab.on'), v = document.createElement('a');
		v.href = on && on.tab ? on.tab.url : location.pathname;
		// VIEW_URL: 지금 보는 탭. 그 화면의 오늘 수정 기록을 같이 받는다
		return { SCREEN_NM: tab ? tab.textContent.replace(/[×✕]/g, '').trim() : activeScreen(), SCREEN_URL: a.pathname, BUSY: busy ? 'Y' : 'N', VIEW_URL: v.pathname };
	}
	// ── 이 화면 최근 수정(bo-edit-log.js 가 남긴 것) ──
	var VERB = { '저장': '저장했어요', '삭제': '삭제했어요', '파일 올리기': '파일을 올렸어요', '보내기': '보냈어요', '순서 변경': '순서를 바꿨어요', '상태 변경': '상태를 바꿨어요' };
	function hm(at) { var d = new Date(at); return ('0' + d.getHours()).slice(-2) + ':' + ('0' + d.getMinutes()).slice(-2); }
	function editRow(e) {
		var $r = $('<div class="bo-edit">').append($('<div>').append($('<span class="tm">').text(hm(e.at)), $('<b>').text(e.mine ? '나' : e.name),
			document.createTextNode(' ' + e.act + ' · ' + e.target)));
		String(e.diff || '').split('\n').filter(Boolean).forEach(function (l) { $r.append($('<div class="d">').text(l)); });
		return $r;
	}
	function reloadView() {
		var on = document.querySelector('#boTabs .bo-tab.on'), t = on && on.tab;
		var d = t && !t.self ? t.frame && t.frame.contentDocument : document;
		var go = function () { if (t && !t.self && t.frame) t.frame.contentWindow.location.reload(); else location.reload(); };
		if (d && d.querySelector('.modal.show, .hr-cell .form-control')) bootbox.confirm('저장하지 않은 입력이 있습니다. 새로 읽으면 사라집니다. 새로 읽을까요?', function (ok) { if (ok) go(); });
		else go();
	}
	function editToast(e, more) {
		$('#boEditToast').remove();
		var line = e.name + '님이 ' + (e.screen || '이 화면') + '에서 ' + (VERB[e.act] || e.act + ' 했어요') + ' · ' + e.target
			+ (e.diff ? ' · ' + String(e.diff).split('\n').slice(0, 2).join(', ') : '') + ' · ' + hm(e.at) + (more ? ' (외 ' + more + '건)' : '');
		var $t = $('<div id="boEditToast" role="status" aria-live="polite">').append($('<span>').text(line),
			$('<button type="button" class="btn btn-sm btn-light py-0 ml-2">새로 읽기</button>').on('click', function () { $t.remove(); reloadView(); }),
			$('<button type="button" class="x" aria-label="알림 닫기">✕</button>').on('click', function () { $t.remove(); })).appendTo('body');
		var hold = false, $x = $t.on('mouseenter', function () { hold = true; }).on('mouseleave', function () { hold = false; });
		(function wait(n) { setTimeout(function () { if (hold) wait(2000); else $x.fadeOut(400, function () { $x.remove(); }); }, n); })(8000);
	}
	// 지금 보는 탭의 창(「🕘 수정 이력」 버튼·팝업은 그 화면 안에 있다)
	function viewWin() {
		var on = document.querySelector('#boTabs .bo-tab.on'), t = on && on.tab;
		try { return t && !t.self && t.frame ? t.frame.contentWindow : window; } catch (e) { return window; }
	}
	function openHistory() { var w = viewWin(); if (w.BO_EDIT && w.BO_EDIT.history) w.BO_EDIT.history(); }
	function paintHistCount(n) {
		try { var b = viewWin().document.querySelector('.bo-edit-hist .cnt'); if (b) b.textContent = n ? String(n) : ''; } catch (e) {}
	}
	var editSeen = {};
	function noticeEdits(view, edits) {
		var max = edits.reduce(function (m, e) { return Math.max(m, e.at); }, 0);
		// 처음 보는 화면은 기준만 잡는다(예전 기록은 목록 상자에서만)
		if (!(view in editSeen)) { editSeen[view] = max; return; }
		var fresh = edits.filter(function (e) { return e.at > editSeen[view] && !e.mine; });
		editSeen[view] = Math.max(editSeen[view], max);
		if (fresh.length) editToast(fresh[0], fresh.length - 1);
	}
	function paintWho(list, edits) {
		edits = edits || [];
		var $w = $('#boWho').empty().append('<i class="fas fa-user-friends" aria-hidden="true"></i>');
		$w.attr('title', list.length ? '' : '지금 접속한 다른 관리자가 없습니다');
		list.slice(0, 8).forEach(function (u) {
			var tip = u.name + ' · ' + (u.busy ? '작업 중: ' : '') + u.screen;
			$w.append($('<span class="bo-who-chip" tabindex="0" role="img">').toggleClass('busy', !!u.busy).text(String(u.name).charAt(0)).attr('aria-label', tip));
		});
		if (list.length > 8) $w.append($('<span class="bo-who-chip more" tabindex="0" role="img">').text('+' + (list.length - 8)).attr('aria-label', '외 ' + (list.length - 8) + '명'));
		// 영역에 마우스를 올리거나 칩에 포커스가 오면 펼쳐지는 전체 목록(CSS :hover·:focus-within). 휴대폰은 숫자 칩 → 시트
		// 접속자가 없어도 이 화면 오늘 수정 기록이 있으면 펼친다
		if (list.length || edits.length) {
			var $pop = $('<div class="bo-who-pop" role="tooltip">');
			if (list.length) $pop.append($('<div class="h">').text('지금 접속 중 ' + list.length + '명'));
			list.forEach(function (u) {
				$pop.append($('<div class="r">').toggleClass('busy', !!u.busy).append($('<span class="c">').text(String(u.name).charAt(0)), $('<b>').text(u.name),
					$('<span class="s">').text((u.busy ? '작업 중: ' : '') + u.screen)));
			});
			if (edits.length) $pop.append($('<div class="h">').text('이 화면 최근 수정 (오늘 ' + edits.length + '건)'), edits.map(editRow),
				$('<button type="button" class="bo-edit-all">→ 전체 수정 이력 보기</button>').on('click', openHistory));
			$w.append($pop);
		}
		if (!list.length && edits.length) $w.attr('title', '');
		// 휴대폰(767px 이하)에서만 보이는 숫자 칩 하나. 칩·툴팁 대신 누르면 목록(데스크톱은 CSS 로 숨김)
		whoList = list; whoEdits = edits;
		$w.append($('<button type="button" class="bo-who-n" aria-haspopup="dialog">').toggleClass('busy', list.some(function (u) { return u.busy; }))
			.text('👥 ' + list.length).attr('aria-label', '지금 접속 중 ' + list.length + '명'));
	}
	var whoList = [], whoEdits = [];
	function openWho() {
		var rows = whoList.map(function (u) {
			return $('<div class="bo-sheet-row">').append($('<span class="t">').append($('<b>').text(u.name), document.createTextNode(' · '),
				u.busy ? $('<span class="busy">').text('작업 중: ' + u.screen) : document.createTextNode(u.screen)))[0];
		});
		if (!rows.length) rows = [$('<div class="bo-sheet-row">').append($('<span class="t">').text('지금 접속한 다른 관리자가 없습니다'))[0]];
		if (whoEdits.length) rows = rows.concat($('<div class="bo-sheet-row bo-edit-h">').text('이 화면 최근 수정 (오늘 ' + whoEdits.length + '건)')[0],
			whoEdits.map(function (e) { return $('<div class="bo-sheet-row">').append(editRow(e))[0]; }));
		var sheet, all = $('<button type="button" class="t">').text('🕘 전체 수정 이력 보기').on('click', function () { sheet.close(); openHistory(); });
		rows.push($('<div class="bo-sheet-row">').append(all)[0]);
		sheet = window.boSheet('지금 접속 중 ' + whoList.length + '명', rows);
	}
	// 휴대폰 ⋯ 메뉴: 상단 바에서 숨긴 피드백·홈페이지/관리자 전환
	function openMore() {
		var sheet, n = $('#fbBtn .fb-dot:not([hidden])').text();
		var fb = $('<button type="button" class="t">').text('💬 피드백' + (n ? ' (상태 바뀐 내 피드백 ' + n + '건)' : '')).on('click', function () { sheet.close(); $('#fbBtn').trigger('click'); });
		var rows = [$('<div class="bo-sheet-row">').append(fb)[0]];
		$('.main-header .mode-switch:not([hidden]) a').each(function () {
			rows.push($('<div class="bo-sheet-row">').toggleClass('on', $(this).hasClass('active')).append($(this).clone().attr('class', 't'))[0]);
		});
		sheet = window.boSheet('더보기', rows);
	}
	function startPresence() {
		var last = '', sentAt = 0;
		function send(st) {
			last = JSON.stringify(st); sentAt = Date.now();
			// global:false — 배경 신호라 재시작 중 502·끊김이 나도 화면의 ajaxError 경고창(면접 등)을 띄우지 않게
			$.ajax({ url: '/admin/feedback/presenceData.do', type: 'POST', data: st, global: false }).done(function (res) {
				var r = res && res.result;
				if (!r) return;
				paintWho(r.list || [], r.edits);
				if (r.edits) { noticeEdits(st.VIEW_URL, r.edits); paintHistCount(r.edits.length); }
			});
		}
		// 2초마다 살펴 팝업을 열고 닫거나 탭을 바꾸면 바로, 아니면 30초(같은 화면에 다른 사람이 있으면 5초)마다 보낸다
		setInterval(function () {
			var st = presenceState(), gap = whoList.some(function (u) { return u.same; }) ? 5000 : 30000;
			if (JSON.stringify(st) !== last || Date.now() - sentAt >= gap) send(st);
		}, 2000);
		send(presenceState());
	}

	$(function () {
		$(document).on('click', '#fbBtn', openFeedback);
		// 탭 안 화면(iframe)은 상단 메뉴가 없어 맨 위 창만 숫자를 읽는다
		if (window.top !== window || !document.getElementById('fbBtn')) return;
		if (document.getElementById('boWho')) startPresence();
		if (window.boSheet) { $(document).on('click', '.bo-who-n', openWho); $(document).on('click', '#boMore', openMore); }
		// global:false — 배경 호출이라 느려도 로딩 창을 띄우지 않는다
		$.ajax({ url: '/admin/feedback/badgeData.do', type: 'POST', global: false }).done(function (res) {
			if (!res.result) return;
			paintBadge(res.result.unseen);
			paintNew(res.result.latestUpdate);
		});
	});
})();
