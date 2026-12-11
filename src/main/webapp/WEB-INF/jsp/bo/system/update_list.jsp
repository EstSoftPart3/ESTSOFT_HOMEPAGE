<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_head.jspf"%>
<style>
	.ul-bar { display: flex; flex-wrap: wrap; gap: 6px; align-items: center; padding: 10px 14px; border-bottom: 1px solid rgba(17,17,17,.06); }
	.ul-sep { width: 1px; height: 20px; background: rgba(17,17,17,.12); margin: 0 4px; }
	.ul-sec { display: flex; align-items: center; gap: 8px; padding: 14px 14px 8px; font-weight: 800; font-size: 14px; }
	.ul-sec .cnt { background: rgba(17,17,17,.08); border-radius: 999px; padding: 0 8px; font-size: 11.5px; }
	.ul-sec small { font-weight: 400; color: #8a949c; }
	/* 최근 업데이트: 한 줄 5개, 옆으로 넘김(scroll-snap) */
	.ul-row { display: flex; align-items: center; gap: 8px; padding: 0 14px 4px; }
	.ul-nav { flex: none; width: 32px; height: 32px; border-radius: 50%; border: 1px solid rgba(17,17,17,.15); background: #fff; font-size: 18px; line-height: 1; color: #444; }
	.ul-nav:disabled { opacity: .3; }
	.ul-strip { flex: 1; min-width: 0; display: flex; gap: 10px; overflow-x: auto; scroll-snap-type: x mandatory; scroll-behavior: smooth; scrollbar-width: none; padding: 2px 0 6px; }
	.ul-strip::-webkit-scrollbar { display: none; }
	.ul-card { flex: 0 0 calc((100% - 40px) / 5); scroll-snap-align: start; border: 1px solid rgba(17,17,17,.12); border-radius: 10px; padding: 10px 12px; background: #fff; cursor: pointer; display: flex; flex-direction: column; gap: 4px; min-width: 0; }
	.ul-card:hover, .ul-card:focus { border-color: #0b6e8a; box-shadow: 0 2px 8px rgba(11,110,138,.12); outline: none; }
	.ul-pos { text-align: center; color: #8a949c; font-size: 11.5px; padding-bottom: 4px; }
	.ul-top { display: flex; gap: 6px; align-items: center; font-size: 11.5px; color: #5f6b75; white-space: nowrap; }
	.ul-cut { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
	.ul-card .ul-t { font-weight: 800; font-size: 14px; color: #111; }
	.ul-card .ul-s { font-size: 12.5px; color: #444; }
	.ul-card .ul-scr { font-size: 11.5px; color: #8a949c; }
	.ul-edit { margin-left: auto; border: 0; background: none; color: #8a949c; padding: 0 4px; line-height: 1; }
	.ul-edit:hover { color: #0b6e8a; }
	/* 화면별 업데이트: 왼쪽 메뉴 트리 + 오른쪽 날짜별 */
	.ul-split { display: grid; grid-template-columns: 260px minmax(0, 1fr); border-top: 1px solid rgba(17,17,17,.08); }
	.ul-tree { border-right: 1px solid rgba(17,17,17,.08); padding: 6px 0; font-size: 13px; }
	.ul-node { display: flex; align-items: center; gap: 4px; padding: 4px 12px; cursor: pointer; white-space: nowrap; border-left: 3px solid transparent; }
	.ul-node:hover, .ul-node:focus { background: #f4fafc; outline: none; }
	.ul-node.on { background: #eef9fc; color: #0b6e8a; font-weight: 800; border-left-color: #0b6e8a; }
	.ul-node.grp > .ul-nm { font-weight: 800; }
	.ul-node .ul-tg { width: 14px; flex: none; color: #8a949c; text-align: center; }
	.ul-node .ul-nm { overflow: hidden; text-overflow: ellipsis; }
	.ul-node .ul-n { margin-left: auto; color: #8a949c; font-size: 11px; padding-left: 6px; }
	.ul-node.etc { color: #8a949c; border-top: 1px solid rgba(17,17,17,.06); margin-top: 4px; }
	.ul-tree-btn { display: none; }
	.ul-right { min-width: 0; padding-bottom: 6px; }
	.ul-rt { padding: 8px 14px 4px; font-weight: 800; display: flex; gap: 8px; align-items: center; }
	.ul-rt .cnt { background: rgba(17,17,17,.08); border-radius: 999px; padding: 0 8px; font-size: 11.5px; }
	.ul-rt small { font-weight: 400; color: #8a949c; }
	.ul-day { display: flex; align-items: center; gap: 8px; padding: 8px 14px; border-top: 1px solid rgba(17,17,17,.06); cursor: pointer; white-space: nowrap; overflow: hidden; }
	.ul-day:hover, .ul-day:focus { background: #f4fafc; outline: none; }
	.ul-day .ul-d { font-weight: 800; min-width: 92px; }
	.ul-day .ul-peek { color: #8a949c; font-size: 12.5px; min-width: 0; }
	.ul-body { padding: 0 14px 8px 30px; }
	.ul-tbl { width: 100%; font-size: 13px; }
	.ul-tbl td { padding: 5px 8px; border-top: 1px solid rgba(17,17,17,.06); white-space: nowrap; }
	.ul-tbl tr { cursor: pointer; } .ul-tbl tr:hover { background: #f4fafc; }
	.ul-tbl td.ul-wide { max-width: 0; width: 60%; }
	.ul-tbl td.ul-scr { max-width: 0; width: 30%; color: #8a949c; }
	@media (max-width: 767px) {
		.ul-card { flex-basis: 78%; }
		.ul-nav { display: none; }
		.ul-split { grid-template-columns: minmax(0, 1fr); }
		.ul-tree { display: none; border-right: 0; border-bottom: 1px solid rgba(17,17,17,.08); }
		.ul-split.tree-open .ul-tree { display: block; }
		.ul-tree-btn { display: flex; gap: 6px; align-items: center; width: calc(100% - 28px); margin: 8px 14px 0; padding: 7px 12px; border: 1px solid #0b6e8a; border-radius: 8px; background: #eef9fc; color: #0b6e8a; font-weight: 800; min-height: 36px; }
		.ul-node { padding: 8px 12px; }
		.ul-body { padding-left: 14px; }
		.ul-tbl td.ul-scr, .ul-tbl td.ul-cmt { display: none; }
		.ul-day .ul-d { min-width: 0; }
	}
</style>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_open.jspf"%>
				<div class="card-header d-flex align-items-center">
					<h3 class="card-title bTitle"><b>업데이트 내역</b></h3>
					<span class="small text-muted ml-3">크게 바뀐 것은 위 카드로, 아래는 화면별·날짜별로 · 누르면 바뀐 화면과 수정·테스트·주의 내용</span>
				</div>
				<div class="card-body">
					<%-- 검색필터 한 영역(bo-flt, 공통): 종류 칩 --%>
					<div class="bo-flt"><div class="flt-row"><div class="ul-bar flt-chk" id="ulBar"></div></div></div>
					<div class="cal-panel">
						<div class="ul-sec" id="ulRecentHead"></div>
						<div class="ul-row">
							<button type="button" class="ul-nav" id="ulPrev" aria-label="이전 업데이트">‹</button>
							<div class="ul-strip" id="ulRecent"></div>
							<button type="button" class="ul-nav" id="ulNext" aria-label="다음 업데이트">›</button>
						</div>
						<div class="ul-pos" id="ulPos"></div>
						<div class="ul-sec">🗂 화면별 업데이트 <small>왼쪽 메뉴에서 화면을 고르면 그 화면의 업데이트를 날짜별로</small></div>
						<div class="ul-split" id="ulSplit">
							<button type="button" class="ul-tree-btn" id="ulTreeBtn" aria-expanded="false"></button>
							<div class="ul-tree" id="ulTree" role="tree" aria-label="화면"></div>
							<div class="ul-right" id="ulRight"></div>
						</div>
					</div>
				</div>
			<%@ include file="/WEB-INF/jsp/bo/boinclude/page_close.jspf"%>

	<div class="modal fade" id="ukModal" tabindex="-1" role="dialog" aria-labelledby="ukTitle">
		<div class="modal-dialog modal-sm" role="document"><div class="modal-content">
			<div class="modal-header"><h5 class="modal-title" id="ukTitle">분류 고치기</h5><button type="button" class="close" data-dismiss="modal" aria-label="닫기">×</button></div>
			<div class="modal-body">
				<div class="small text-muted mb-2 ul-cut" id="ukName"></div>
				<div id="ukKinds" class="mb-2"></div>
				<label class="mb-0"><input type="checkbox" id="ukMajor"> ⭐ 주요 변경(위 「최근 업데이트」에 보임)</label>
			</div>
			<div class="modal-footer"><button type="button" class="btn btn-sm btn-outline-secondary" data-dismiss="modal">취소</button><button type="button" class="btn btn-sm btn-primary" id="ukSave">저장</button></div>
		</div></div>
	</div>

	<%@ include file="/WEB-INF/jsp/bo/boinclude/page_script.jspf"%>
	<script>
	window.BO_UPDATE_PAGE = true;
	var list = [], menus = [], canAct = false, kinds = { NEW: true, UI: true, FIX: true, PROC: true }, fbOnly = false, open = {}, shut = {}, sel = 'ALL', editing = null;
	var KIND = BO_FB.updKind, DAY = '일월화수목금토';

	// 내역의 화면 글(SCREENS)을 메뉴 이름과 맞춘다. 띄어쓰기는 무시, 메뉴 이름 말고도 이 낱말이 있으면 그 화면
	var ALIAS = {
		'모집/인터뷰 관리': ['모집'], '피드백 관리': ['피드백'], '업데이트 내역 관리': ['업데이트 내역'], '매출·매입 현황': ['매출·매입'],
		'연구소 관리': ['연구일지', '결재라인', '연구원', '연구과제', '연구팀'], '업체관리': ['거래처', '매출·매입처'],
		'구글클라우드 데이터 가져오기': ['신입면접', '면접 배치', '일정 가져오기', '캘린더 가져오기'],
		'급여관리': ['급여명세', '급여이체', '세무서 자료', '퇴직금'], '면접관리': ['면접'], '직원관리': ['인사카드', '수행이력'],
		'공통코드 관리': ['공통코드'], '퀵 발송 대장': ['퀵 발송'], '상여관리': ['인재추천']
	};
	// 메뉴가 아닌 관리자 홈은 따로 한 줄, 못 맞춘 것은 기타·공통
	var HOME_KEYS = ['관리자 홈', '홈 ›', '홈 >', '홈(', '홈 달력', '홈 일정', '홈 위젯'];

	$(function() {
		load(true);
		$('#ukSave').on('click', saveKind);
		$('#ulPrev, #ulNext').on('click', function() { var s = $('#ulRecent')[0]; s.scrollBy({ left: (this.id === 'ulNext' ? 1 : -1) * s.clientWidth, behavior: 'smooth' }); });
		$('#ulRecent').on('scroll', pos);
		$('#ulTreeBtn').on('click', function() { var o = !$('#ulSplit').hasClass('tree-open'); $('#ulSplit').toggleClass('tree-open', o); $(this).attr('aria-expanded', o); });
	});
	// 탭을 다시 열면 새로 불러온다(bo-tabs.js)
	window.addEventListener('bo-tab-shown', function() { load(false); });

	function load(first) {
		hrPost('/admin/update/listData.do', {}, function(res) {
			var r = res.result || {};
			list = r.list || [];
			menus = r.menus || [];
			canAct = !!r.canAct;
			list.forEach(function(u) { u._scr = ulMatch(u, menus); });
			// 이 화면을 열면 메뉴의 N 을 지운다(맨 위 창에서도)
			if (list.length) { BO_UPDATE_SEEN(list[0].UPD_SQ); try { window.top.$('aside .fb-new').remove(); } catch (e) {} }
			if (first && list.length) open[list[0].DEPLOY_DT] = true; // 처음엔 가장 최근 날짜만 펼친다
			render();
			var q = first && /[?&]UPD_SQ=(\d+)/.exec(location.search);
			if (q) BO_UPDATE(+q[1]);
		});
	}

	function norm(s) { return String(s || '').replace(/\s+/g, ''); }

	// 한 내역이 걸린 화면 코드들: 메뉴 끝 화면(하위 없는 메뉴) 이름·별칭이 화면 글에 있으면. 화면 글로 못 맞추면 제목으로 한 번 더
	function ulMatch(u, ms) {
		var parents = {};
		ms.forEach(function(m) { if (m.UP) parents[m.UP] = true; });
		var leaves = ms.filter(function(m) { return !parents[m.CD]; });
		function find(text) {
			var t = norm(text), hit = [];
			if (!t) return hit;
			leaves.forEach(function(m) { if ([m.NM].concat(ALIAS[m.NM] || []).some(function(k) { return t.indexOf(norm(k)) >= 0; })) hit.push(m.CD); });
			if (HOME_KEYS.some(function(k) { return t.indexOf(norm(k)) >= 0; })) hit.push('HOME');
			return hit;
		}
		var hit = find(u.SCREENS);
		if (!hit.length) hit = find(u.TITLE);
		return hit.length ? hit : ['ETC'];
	}

	function kindOf(u) { return KIND[u.KIND_CD] ? u.KIND_CD : 'UI'; }
	function byKind(a, b) { return boChipRank('#ulBar', kindOf(a)) - boChipRank('#ulBar', kindOf(b)); } // 분류 칩 순서(끌어 바꾼 순서)

	function render() {
		var base = list.filter(function(u) { return !fbOnly || u.FB_SQ; });
		boChips('#ulBar', Object.keys(KIND).map(function(k) {
			return { k: k, name: KIND[k][0], n: base.filter(function(u) { return kindOf(u) === k; }).length };
		}), kinds, render);
		$('#ulBar').append('<span class="ul-sep"></span>').append($('<label class="pl-chip">').toggleClass('on', fbOnly)
			.append($('<input type="checkbox">').prop('checked', fbOnly).on('change', function() { fbOnly = this.checked; render(); }))
			.append('<span>💬 피드백 반영만</span>').append($('<span class="cnt">').text(list.filter(function(u) { return u.FB_SQ; }).length)));
		var rows = base.filter(function(u) { return kinds[kindOf(u)]; });
		renderRecent(rows.filter(function(u) { return u.MAJOR_YN === 'Y'; }));
		renderTree(rows);
	}

	// ── 최근 업데이트(주요 변경, 최신순 한 줄) ──
	function renderRecent(major) {
		$('#ulRecentHead').empty().append('⭐ 최근 업데이트').append(major.length ? $('<span class="cnt">').text(major.length) : '').append($('<small>').text('주요 변경 최신 5개 · ‹ › 또는 옆으로 밀어 지난 것'));
		var $m = $('#ulRecent').empty();
		if (!major.length) $m.append($('<div class="cal-empty w-100">').text(list.length ? '고른 분류에 주요 변경이 없습니다.' : '아직 업데이트 내역이 없습니다. 다음 배포부터 쌓입니다.'));
		major.forEach(function(u) {
			$m.append($('<div class="ul-card" tabindex="0" role="button">').on('click keydown', go(u))
				.append($('<div class="ul-top">').append(BO_FB.updPill(kindOf(u))).append($('<span>').text(day(u.DEPLOY_DT)))
					.append(u.FB_SQ ? $('<span class="fb-pill warn">').text('💬 ' + (u.FB_EMPLY_NM || '요청')) : '').append(editBtn(u)))
				.append($('<div class="ul-t ul-cut">').text(u.TITLE))
				.append(u.SUMMARY ? $('<div class="ul-s ul-cut">').text(u.SUMMARY) : '')
				.append(u.SCREENS ? $('<div class="ul-scr ul-cut">').text(u.SCREENS) : ''));
		});
		$m[0].scrollLeft = 0;
		pos();
	}

	// 지금 보이는 카드 범위(1–5 / 58)와 ‹ › 켜고 끄기
	function pos() {
		var s = $('#ulRecent')[0], cards = $(s).children('.ul-card'), n = cards.length;
		if (!n) { $('#ulPos').text(''); $('#ulPrev, #ulNext').prop('disabled', true); return; }
		var w = cards[0].offsetWidth + 10, from = Math.round(s.scrollLeft / w) + 1, to = Math.min(n, from + Math.max(1, Math.floor((s.clientWidth + 10) / w)) - 1);
		$('#ulPos').text(from + (to > from ? '–' + to : '') + ' / ' + n);
		$('#ulPrev').prop('disabled', s.scrollLeft <= 2);
		$('#ulNext').prop('disabled', s.scrollLeft + s.clientWidth >= s.scrollWidth - 2);
	}

	// ── 화면별 업데이트(메뉴 트리 + 날짜별) ──
	function renderTree(rows) {
		var kids = {}, byCd = {};
		menus.forEach(function(m) { byCd[m.CD] = m; (kids[m.UP || ''] = kids[m.UP || ''] || []).push(m); });
		// 노드마다 걸린 내역(하위 화면 것 합침, 한 건은 한 번만)
		var memo = {};
		function items(cd) {
			if (memo[cd]) return memo[cd];
			var own = rows.filter(function(u) { return u._scr.indexOf(cd) >= 0; });
			(kids[cd] || []).forEach(function(c) { items(c.CD).forEach(function(u) { if (own.indexOf(u) < 0) own.push(u); }); });
			return (memo[cd] = own.sort(function(a, b) { return b.UPD_SQ - a.UPD_SQ; }));
		}
		var names = { ALL: '전체', HOME: '관리자 홈', ETC: '기타·공통' };
		function nameOf(cd) { return names[cd] || (byCd[cd] && byCd[cd].NM) || '전체'; }
		var $t = $('#ulTree').empty();
		function node(cd, depth, grp, cls) {
			var n = cd === 'ALL' ? rows.length : items(cd).length, closed = !!shut[cd];
			var $n = $('<div class="ul-node" tabindex="0" role="treeitem">').addClass(cls || '').toggleClass('grp', grp).toggleClass('on', sel === cd).attr('aria-selected', sel === cd)
				.css('padding-left', 12 + depth * 16).on('click keydown', function(e) {
					if (e.type === 'keydown' && e.key !== 'Enter') return;
					if ($(e.target).hasClass('ul-tg') && grp) { shut[cd] = !closed; render(); return; }
					pick(cd, items);
				});
			if (grp) $n.attr('aria-expanded', !closed);
			$t.append($n.append($('<span class="ul-tg">').text(grp ? (closed ? '▸' : '▾') : '')).append($('<span class="ul-nm">').text(nameOf(cd))).append($('<span class="ul-n">').text(n)));
			return closed;
		}
		function walk(up, depth) {
			(kids[up] || []).forEach(function(m) {
				if (!items(m.CD).length) return; // 업데이트가 있는 화면만
				var grp = !!(kids[m.CD] || []).length;
				if (!node(m.CD, depth, grp) && grp) walk(m.CD, depth + 1);
			});
		}
		node('ALL', 0, false);
		walk('', 0);
		if (items('HOME').length) node('HOME', 0, false);
		if (items('ETC').length) node('ETC', 0, false, 'etc');
		if (sel !== 'ALL' && !items(sel).length && sel !== 'HOME' && sel !== 'ETC') sel = 'ALL';
		var shown = sel === 'ALL' ? rows : items(sel);
		$('#ulTreeBtn').empty().append($('<span>').text('화면: ' + nameOf(sel) + ' ' + shown.length)).append($('<span class="ml-auto">').text('▾'));
		renderDays(nameOf(sel), shown);
	}

	function pick(cd, items) {
		sel = cd;
		open = {};
		var first = (cd === 'ALL' ? list : items(cd))[0];
		if (first) open[first.DEPLOY_DT] = true; // 고른 화면의 가장 최근 날짜만 펼친다
		$('#ulSplit').removeClass('tree-open');
		$('#ulTreeBtn').attr('aria-expanded', false);
		render();
	}

	function renderDays(title, rows) {
		var $r = $('#ulRight').empty().append($('<div class="ul-rt">').text(title).append(rows.length ? $('<span class="cnt">').text(rows.length) : '').append($('<small>').text('날짜를 누르면 펼쳐져요')));
		var days = [];
		rows.forEach(function(u) { if (days.indexOf(u.DEPLOY_DT) < 0) days.push(u.DEPLOY_DT); });
		if (!days.length) $r.append($('<div class="cal-empty">').text(list.length ? '고른 분류에 이 화면 업데이트가 없습니다.' : '아직 업데이트 내역이 없습니다.'));
		days.forEach(function(d) {
			var its = rows.filter(function(u) { return u.DEPLOY_DT === d; }).sort(byKind), on = !!open[d];
			var by = Object.keys(KIND).map(function(k) { var c = its.filter(function(u) { return kindOf(u) === k; }).length; return c ? KIND[k][0] + ' ' + c : ''; }).filter(Boolean).join(' · ');
			$r.append($('<div class="ul-day" tabindex="0" role="button">').attr('aria-expanded', on).on('click keydown', function(e) {
				if (e.type === 'keydown' && e.key !== 'Enter') return;
				open[d] = !on; render();
			}).append($('<span>').text(on ? '▾' : '▸')).append($('<span class="ul-d">').text(day(d))).append($('<span class="fb-pill">').text(its.length + '건'))
				.append($('<span class="ul-peek ul-cut">').text(by + (on ? '' : '  —  ' + its.map(function(u) { return u.TITLE; }).join(' / ')))));
			if (!on) return;
			var $t = $('<tbody>');
			its.forEach(function(u) {
				$t.append($('<tr tabindex="0">').on('click keydown', go(u))
					.append($('<td>').append(BO_FB.updPill(kindOf(u))))
					.append($('<td class="ul-wide">').append($('<div class="ul-cut">').text((u.MAJOR_YN === 'Y' ? '⭐ ' : '') + u.TITLE)))
					.append($('<td class="ul-scr">').append($('<div class="ul-cut">').text(u.SCREENS || '')))
					.append($('<td class="ul-cmt">').append(u.FB_SQ ? $('<span class="fb-pill warn">').text('💬 ' + (u.FB_EMPLY_NM || '요청')) : ''))
					.append($('<td>').append(editBtn(u))));
			});
			$r.append($('<div class="ul-body">').append($('<table class="ul-tbl">').append($t)));
		});
	}

	function day(d) { return d.substr(5).replace('-', '/') + ' (' + DAY.charAt(moment(d).day()) + ')'; }

	function go(u) {
		return function(e) { if (e.type === 'keydown' && e.key !== 'Enter') return; BO_UPDATE(u.UPD_SQ); };
	}

	// 분류 고치기: 슈퍼관리자·시스템 운영자에게만 ✎
	function editBtn(u) {
		if (!canAct) return '';
		return $('<button type="button" class="ul-edit" title="분류 고치기" aria-label="분류 고치기">✎</button>').on('click keydown', function(e) {
			e.stopPropagation();
			if (e.type === 'keydown') return;
			editing = u;
			$('#ukName').text(u.TITLE);
			$('#ukKinds').empty().append(Object.keys(KIND).map(function(k) {
				return $('<label class="pl-chip mr-1 mb-1">').toggleClass('on', kindOf(u) === k).append($('<input type="radio" name="ukKind">').val(k).prop('checked', kindOf(u) === k)
					.on('change', function() { $('#ukKinds .pl-chip').removeClass('on'); $(this).parent().addClass('on'); })).append($('<span>').text(KIND[k][0]));
			}));
			$('#ukMajor').prop('checked', u.MAJOR_YN === 'Y');
			$('#ukModal').modal('show');
		});
	}

	function saveKind() {
		var k = $('#ukKinds input:checked').val(), m = $('#ukMajor').prop('checked') ? 'Y' : 'N';
		hrPost('/admin/update/kindData.do', { UPD_SQ: editing.UPD_SQ, KIND_CD: k, MAJOR_YN: m }, function(res) {
			if (res.error) return;
			editing.KIND_CD = k; editing.MAJOR_YN = m;
			$('#ukModal').modal('hide');
			render();
		});
	}
	</script>
</body>
</html>
