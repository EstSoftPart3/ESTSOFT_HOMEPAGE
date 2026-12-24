<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_head.jspf"%>
<%@ include file="/WEB-INF/jsp/bo/deploy/deploy_common.jspf"%>
<style>
	#bList td, #bPeople td { vertical-align: middle; }
	.bn-steps input, .bn-steps select { min-width: 0; }
	.bn-rule { padding: 10px 14px; font-size: 12.5px; margin-bottom: 12px; }
	.bn-chip { display: inline-block; padding: 0 7px; margin: 1px 2px 1px 0; border-radius: 10px; font-size: 11.5px; background: #e7f5ff; color: #1864ab; white-space: nowrap; }
	.bn-chip.rep { background: #f3f0ff; color: #5f3dc4; } .bn-chip.ref { background: #fff9db; color: #a07800; }
	.bn-types td { padding: 3px 6px; vertical-align: middle; }
</style>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_open.jspf"%>
				<div class="card-header d-flex align-items-center">
					<h3 class="card-title bTitle"><b>상여관리</b></h3>
					<button type="button" class="btn btn-sm btn-primary ml-auto" id="btnNew">+ 상여 항목 등록</button>
				</div>
				<div class="card-body">
					<div class="cal-panel bn-rule">탭 = 상여 <b>종류</b>(취업축하금 · 근속상여 · 연차수당 · 인재추천 …, 직원 팝업 「상여」 탭과 같음). 새 종류는 탭 끝 <b>「＋ 종류 추가」</b>. 항목마다 <b>지급 형태</b>: <b>한 번</b> = 기준일부터 n개월 채우면 · <b>반복</b> = 주기마다(정한 횟수 또는 퇴사까지) · <b>추천인에게</b> = 인재추천, 지급 방식 틀(4회차 나눠 지급 · 1회성 · 근속 유지 시 매월)을 추천 연결마다 골라요.
						<ol class="mb-0 mt-1 pl-3">
							<li>여기서 <b>종류 → 지급 형태 → 조건</b>(기준일·회차·금액·지급 시점) 순서로 정해요. <b>계약 형태별 기본</b>을 켜면 그 형태 직원에게 자동으로 켜져요.</li>
							<li><b>누구에게</b>: 직원 이름을 눌러 뜨는 팝업의 <b>「상여」 탭</b>에서 켜고 꺼요. 위 「사람별」 보기로 한 사람의 상여를 모아 볼 수 있어요.</li>
							<li><b>지급 달이 되면</b> 투입현황 <a href="/admin/deploy/openDeployList.do?page=BONUS">「상여」</a> 탭(직원 팝업은 「확인사항」 탭)에 올라와요. <b>지급 · 익월이관 · 미지급</b> 중 하나를 고르고, <b>「지급」을 눌러야 그 달 급여에 들어가요</b>. 정상 지급이 아니면 사유를 적어요.</li>
						</ol></div>
					<div class="d-flex align-items-center flex-wrap mb-2" style="gap:12px">
						<div class="btn-group btn-group-sm" role="group" aria-label="보기">
							<button type="button" class="btn btn-outline-primary" data-view="KIND">종류별</button>
							<button type="button" class="btn btn-outline-primary" data-view="PERSON">사람별</button>
						</div>
						<ul class="nav nav-tabs border-0" id="bKindTabs" role="tablist"></ul>
						<div id="bPersonTools" class="d-flex align-items-center" style="gap:10px">
							<input id="bWho" class="form-control form-control-sm" style="width:160px" placeholder="이름 검색" aria-label="이름 검색">
							<div class="form-check mb-0"><input type="checkbox" class="form-check-input" id="bDueOnly"><label class="form-check-label small" for="bDueOnly">지급 결정 필요 · 지급누락만</label></div>
						</div>
					</div>
					<div class="cal-panel" id="bKindView">
						<div class="table-responsive">
							<table class="table table-sm cal-table mb-0">
								<thead><tr><th>사용</th><th>상여 항목</th><th>종류</th><th>지급 형태</th><th>기준일</th><th>지급 조건</th><th>계약 형태별 기본</th><th>받는 사람</th><th>사람별 금액</th><th class="dp-num">적용 인원</th><th class="dp-num">이번 달 결정</th><th></th></tr></thead>
								<tbody id="bList"></tbody>
							</table>
						</div>
						<div class="small text-muted px-3 py-2">사용을 끄면 다음 계산부터 빠집니다(마감된 달은 그대로). 켠 직원이 있는 항목은 바로 지울 수 없고, 수정 창의 「삭제」를 누르면 누가 켜져 있는지 명단이 나옵니다.</div>
					</div>
					<div class="cal-panel" id="bPersonView" style="display:none">
						<div class="table-responsive">
							<table class="table table-sm cal-table mb-0">
								<thead><tr><th>이름</th><th>켠 상여</th><th>지난 지급</th><th>다음 회차</th><th class="dp-num">지급 결정 필요</th><th></th></tr></thead>
								<tbody id="bPeople"></tbody>
							</table>
						</div>
						<div class="small text-muted px-3 py-2">한 사람 줄 = 켠 상여 전부(인재추천은 추천받은 사람 줄에, 받는 사람은 추천인). 「회차」로 모든 회차·지급 달·상태를 펼쳐요. 이름을 누르면 직원 팝업.</div>
					</div>
				</div>
			<%@ include file="/WEB-INF/jsp/bo/boinclude/page_close.jspf"%>

	<div class="modal fade" id="bModal" tabindex="-1" role="dialog" aria-labelledby="bTitle" aria-hidden="true">
		<div class="modal-dialog modal-lg" role="document">
			<div class="modal-content">
				<div class="modal-header"><h5 class="modal-title" id="bTitle">상여 항목</h5><button type="button" class="close" data-dismiss="modal" aria-label="닫기"><span aria-hidden="true">&times;</span></button></div>
				<form id="bForm" onsubmit="save(); return false;">
					<div class="modal-body">
						<div class="form-row">
							<div class="form-group col-md-6"><label for="bGroupSel"><b>① 종류</b> <span class="small text-muted">· 목록 탭 · 직원 팝업 상여 탭</span></label><select id="bGroupSel" class="form-control form-control-sm"></select></div>
							<div class="form-group col-md-6" id="bGroupBox"><label for="bGroup" id="bGroupLab">새 종류 이름</label><input id="bGroup" class="form-control form-control-sm" maxlength="30"></div>
						</div>
						<div class="mb-3" id="bKindRow">
							<span class="font-weight-bold mr-2">② 지급 형태</span>
							<div class="btn-group btn-group-sm" role="group" aria-label="지급 형태" id="bKind">
								<button type="button" class="btn btn-outline-primary" data-kind="ONCE">한 번</button>
								<button type="button" class="btn btn-outline-primary" data-kind="REPEAT">반복</button>
							</div>
							<span class="small text-muted ml-2" id="bKindHelp"></span>
						</div>
						<div class="font-weight-bold mb-1">③ 조건</div>
						<div class="form-row">
							<div class="form-group col-md-4"><label for="bNm">상여 항목 이름</label><input id="bNm" class="form-control form-control-sm" maxlength="50" required></div>
							<div class="form-group col-md-4"><label for="bBase">기준일</label>
								<select id="bBase" class="form-control form-control-sm"></select></div>
							<div class="form-group col-md-4"><label for="bWhen">지급 시점</label>
								<select id="bWhen" class="form-control form-control-sm"><option value="NEXT">채운 다음 달 급여(익월)</option><option value="NEXT2">채운 다다음 달 급여(익익월)</option><option value="SAME">채운 달 급여</option></select></div>
							<div class="form-group col-md-12 d-flex align-items-end" style="gap:14px">
								<div class="custom-control custom-switch"><input type="checkbox" class="custom-control-input" id="bUse"><label class="custom-control-label" for="bUse">사용</label></div>
								<div class="form-check" id="bPerBox"><input type="checkbox" class="form-check-input" id="bPer"><label class="form-check-label" for="bPer">사람마다 금액</label></div>
							</div>
						</div>
						<div class="form-row" id="bRepeatBox">
							<div class="form-group col-md-4"><label for="bRepMode">반복 방식</label>
								<select id="bRepMode" class="form-control form-control-sm"><option value="CYCLE">주기마다(첫 회차를 되풀이)</option><option value="LIST">회차를 직접 나열</option></select></div>
							<div class="form-group col-md-4 bn-cycle"><label for="bCycle">주기(개월마다)</label><input id="bCycle" type="number" min="1" max="120" class="form-control form-control-sm"></div>
							<div class="form-group col-md-4 bn-cycle"><label for="bCnt">몇 번 줄까 <span class="small text-muted">· 비우면 퇴사할 때까지 계속</span></label><input id="bCnt" type="number" min="1" max="200" class="form-control form-control-sm" placeholder="퇴사까지"></div>
						</div>
						<%-- 12/24 사용자 「헷갈려」: 칸을 고치는 대로 실제로 언제 얼마를 주는지 한 줄로 --%>
						<div class="alert alert-info py-2 small mb-2 bn-cycle" id="bPlain" aria-live="polite"></div>
						<div class="font-weight-bold mb-1"><span id="bStepTitle">지급 단계</span> <span class="small text-muted font-weight-normal" id="bStepHelp"></span></div>
						<table class="table table-sm table-bordered bn-steps mb-1">
							<thead><tr><th style="width:30%">기준일부터 (개월, 0 = 계약 시)</th><th style="width:30%">조건</th><th class="dp-num">금액</th><th style="width:44px"></th></tr></thead>
							<tbody id="bSteps"></tbody>
						</table>
						<div class="d-flex justify-content-between align-items-center"><button type="button" class="btn btn-sm btn-outline-secondary" id="btnStep">+ 단계 추가</button><b id="bSum"></b></div>
						<div class="small text-muted mt-2">만근 = 기준일부터 달성일 전날까지 매일 근무(투입 기간, 정규·수습은 재직 기간). 근속 = 달성일 전날 근무 중. 못 채우면 지급하지 않고 급여관리에 '만근미달' 칩이 뜹니다.</div>
						<div id="bTypeBox" class="mt-3">
							<div class="font-weight-bold mb-1">④ 계약 형태별 기본 적용 <span class="small text-muted font-weight-normal">· 켠 형태의 직원은 자동으로 켜져요(직원 팝업에서 사람마다 끄거나 금액을 바꿀 수 있음). 지금 직원에게도 바로 적용 — 저장 전에 명단을 보여 드려요</span></div>
							<table class="table table-sm table-bordered bn-types mb-0" style="max-width:520px">
								<thead><tr><th>계약 형태</th><th>기본 적용</th><th class="dp-num">금액 <span class="small text-muted">(비우면 위 금액)</span></th></tr></thead>
								<tbody id="bTypes"></tbody>
							</table>
						</div>
					</div>
					<div class="modal-footer">
						<button type="button" class="btn btn-sm btn-outline-danger mr-auto" id="btnDel">삭제</button>
						<button type="button" class="btn btn-sm btn-outline-secondary" data-dismiss="modal">취소</button>
						<button type="submit" class="btn btn-sm btn-primary">저장</button>
					</div>
				</form>
			</div>
		</div>
	</div>

	<%@ include file="/WEB-INF/jsp/bo/boinclude/page_script.jspf"%>

	<script>
	var items = [], applies = [], editing = null, due = null, kind = 'ONCE', VIEW = localStorage.getItem('bonusView') || 'KIND', KTAB = 'ALL', PX = null, OPEN = {};

	$(function() {
		hrFillSelect('#bBase', 'BONUS_BASE');
		$('#btnNew').on('click', function() { edit(null); });
		$('#btnStep').on('click', function() { stepRow({ m: '', c: 'FULL', a: '' }); sum(); });
		$('#bSteps').on('input change', 'input, select', sum);
		$('#bCycle, #bCnt, #bWhen').on('input change', sum);
		$('#btnDel').on('click', del);
		$('#bKind').on('click', 'button', function() { setKind($(this).data('kind')); });
		$('#bGroupSel').on('change', onGroup);
		$('#bRepMode').on('change', function() { setKind(kind); });
		$('[data-view]').on('click', function() { VIEW = $(this).data('view'); localStorage.setItem('bonusView', VIEW); render(); });
		$('#bWho, #bDueOnly').on('input change', renderPeople);
		load();
	});

	function load() {
		hrPost('/admin/bonus/bonusListData.do', {}, function(res) { items = res.result.items; applies = res.result.applies; PX = null; render(); });
		$.post('/admin/pay/bonusDueData.do').done(function(res) { if (res && $.isArray(res.result)) { due = res.result; render(); } });
	}

	// 12/4 사용자: 탭 = 상여 종류 한 단계(취업축하금 · 근속상여 · 연차수당 · 인재추천 …), 지급 형태는 항목 속성. 인재추천 틀은 한 탭
	function tabOf(b) { return kindOf(b) === 'REFERRER' ? '인재추천' : dpBonusGroup(b); }
	function kindOf(b) { return b.TARGET_CD === 'REFERRER' ? 'REFERRER' : (b.KIND_CD === 'REPEAT' ? 'REPEAT' : 'ONCE'); }
	function appliesOf(b) { return applies.filter(function(a) { return String(a.BONUS_SQ) === String(b.BONUS_SQ); }); }

	function render() {
		$('[data-view]').each(function() { $(this).toggleClass('active', $(this).data('view') === VIEW); });
		$('#bKindView, #bKindTabs').toggle(VIEW === 'KIND');
		$('#bPersonView, #bPersonTools').toggle(VIEW === 'PERSON');
		if (VIEW === 'PERSON') return renderPeople();
		var tabs = ['ALL'];
		items.forEach(function(b) { if (tabs.indexOf(tabOf(b)) < 0) tabs.push(tabOf(b)); });
		if (tabs.indexOf(KTAB) < 0) KTAB = 'ALL';
		$('#bKindTabs').empty().append(tabs.map(function(t) {
			var n = t === 'ALL' ? items.length : items.filter(function(b) { return tabOf(b) === t; }).length;
			return $('<li class="nav-item">').append($('<a class="nav-link py-1" href="#" role="tab">').toggleClass('active', KTAB === t).attr('aria-selected', KTAB === t)
				.append(t === 'ALL' ? '전체' : t, ' ', $('<span class="badge badge-light">').text(n)).on('click', function(e) { e.preventDefault(); KTAB = t; render(); }));
		}), $('<li class="nav-item">').append($('<a class="nav-link py-1 text-success" href="#">').text('＋ 종류 추가').on('click', function(e) { e.preventDefault(); edit(null, '__NEW'); })));
		var $b = $('#bList').empty(), list = items.filter(function(b) { return KTAB === 'ALL' || tabOf(b) === KTAB; });
		if (!list.length) boEmpty($b, '상여 항목이 없습니다.');
		list.forEach(function(b) {
			var on = b.USE_YN === 'Y', id = 'use' + b.BONUS_SQ, k = kindOf(b);
			var $sw = $('<div class="custom-control custom-switch">').append($('<input type="checkbox" class="custom-control-input">').attr('id', id).prop('checked', on).on('change', function() {
				var box = this;
				hrPost('/admin/bonus/useBonusData.do', { BONUS_SQ: b.BONUS_SQ, USE_YN: box.checked ? 'Y' : 'N' }, load, function() { box.checked = !box.checked; });
			})).append($('<label class="custom-control-label">').attr('for', id).append($('<span class="sr-only">').text(b.BONUS_NM + ' 사용')));
			var n = appliesOf(b).length, defs = typeDefs(b.TYPE_DEF), tn = hrCodeMap('HR_EMP_TYPE');
			// 12/4 사용자: 회차가 여러 개인 항목(인재추천·연차수당 …)은 지급 한 건마다 한 줄 — 항목 공통 칸은 rowspan 으로 묶음
			var st = dpSteps(b.STEPS), split = st.length > 1 && !(b.KIND_CD === 'REPEAT' && b.CYCLE_M), rs = split ? st.length : 1;
			var nameTd = function(i) { return $('<td>').append($('<b>').text(b.BONUS_NM), split ? $('<span class="small text-muted ml-1">').text((i + 1) + '회차') : ''); };
			var ruleTd = function(i) { return $('<td>').text(split ? dpStepText(st[i]) + (b.PAY_WHEN === 'SAME' ? ' (채운 달 지급)' : b.PAY_WHEN === 'NEXT2' ? ' (익익월 지급)' : '') : dpBonusRuleText(b)); };
			var $tr = $('<tr>').toggleClass('text-muted', !on).append($('<td>').append($sw)).append(nameTd(0))
				.append($('<td>').text(k === 'REFERRER' ? '인재추천 · 틀 ' + (b.GROUP_NM || '기본') : dpBonusGroup(b)))
				.append($('<td>').append($('<span class="bn-chip">').addClass(k === 'REPEAT' ? 'rep' : k === 'REFERRER' ? 'ref' : '').text(dpBonusKindText(b))))
				.append($('<td>').text(dpBaseText(b))).append(ruleTd(0))
				.append($('<td>').append(k === 'REFERRER' ? $('<span class="dp-mute">').text('—') : $('<button type="button" class="btn btn-link btn-sm p-0 text-left bn-typebtn">').attr('aria-label', b.BONUS_NM + ' 계약 형태별 기본 고르기')
					.append(Object.keys(defs).length ? Object.keys(defs).map(function(t) { return $('<span class="bn-chip">').text((tn[t] || t) + (defs[t] ? ' ' + dpWon(defs[t]) : '')); }) : $('<span class="dp-mute">').text('없음'), ' ✎').on('click', function() { typePop(b); })))
				.append($('<td>').append(b.TARGET_CD === 'REFERRER' ? $('<span class="dp-pill warn">').text(hrCodeMap('BONUS_TARGET').REFERRER || '추천인') : hrCodeMap('BONUS_TARGET')[b.TARGET_CD] || b.TARGET_CD))
				.append($('<td>').append(b.PER_AMT_YN === 'Y' ? $('<span class="dp-pill ok">').text('가능') : $('<span class="dp-mute">').text('—')))
				.append($('<td class="dp-num">').append($('<button type="button" class="btn btn-sm btn-link p-0">').text(n + '명').prop('disabled', !n).attr('aria-label', b.BONUS_NM + ' 적용 인원 ' + n + '명').on('click', function() { who(b); })))
				.append($('<td class="dp-num">').append(dueN(b)))
				.append($('<td>').append($('<button type="button" class="btn btn-sm btn-outline-secondary">수정</button>').on('click', function() { edit(b); })));
			$b.append($tr);
			// 2회차부터: 칸 수는 같게(틀고정·칸 옮기기가 칸 위치로 동작) — 항목 공통 칸은 비우고 종류·분류·기준일만 옅게
			for (var i = 1; i < rs; i++) {
				var $s = $('<tr>').toggleClass('text-muted', !on);
				$tr.children().each(function(j) { $s.append(j === 1 ? nameTd(i) : j === 5 ? ruleTd(i) : j >= 2 && j <= 4 ? $(this).clone().addClass('text-muted') : $('<td>')); });
				$b.append($s);
			}
		});
	}

	// "REGULAR::2026-12,SPECIAL:300000:2026-12" → { REGULAR: '', SPECIAL: '300000' }
	function typeDefs(s) {
		var m = {};
		String(s || '').split(',').filter(Boolean).forEach(function(x) { var p = x.split(':'); if (p[0]) m[p[0]] = p[1] || ''; });
		return m;
	}

	// 이번 달 결정 대기 건수(급여 권한이 없으면 칸이 빈다) → 투입현황 「상여」 탭
	function dueN(b) {
		if (!due) return '';
		var n = due.filter(function(d) { return String(d.BONUS_SQ) === String(b.BONUS_SQ); }).length;
		return n ? $('<a class="dp-pill bad">').attr('href', '/admin/deploy/openDeployList.do?page=BONUS').text(n + '건') : $('<span class="dp-mute">').text('—');
	}

	// 적용 인원 명단: 이름을 누르면 직원 팝업(상여 탭에서 켜고 끄기·회차 결정)
	function who(b) {
		var list = appliesOf(b), tn = hrCodeMap('HR_EMP_TYPE');
		var $t = $('<table class="table table-sm cal-table mb-0">').append('<thead><tr><th>이름</th><th>내용</th><th>켠 사람</th></tr></thead>'), $b = $('<tbody>').appendTo($t);
		list.forEach(function(a) {
			$b.append($('<tr>').append($('<td>').append($('<button type="button" class="btn btn-link btn-sm p-0 font-weight-bold">').text(a.STAFF_NM).on('click', function() { if (typeof boStaffPop === 'function') boStaffPop(a.STAFF_SQ, load); })),
				$('<td>').text([a.AMT !== null && a.AMT !== undefined ? dpWon(a.AMT) + '원' : '', a.REFERRER_NM ? '추천인 ' + a.REFERRER_NM : (b.TARGET_CD === 'REFERRER' ? '추천인 미지정' : '')].filter(Boolean).join(' · ') || '기본 금액'),
				$('<td class="small text-muted">').text(a.DEF === 'Y' ? '계약 형태 기본(' + (tn[a.TYPE_CD] || a.TYPE_CD) + ')' : (a.EMPLY_NM || a.EMPLY_ID) + ' · ' + a.REG_DT)));
		});
		bootbox.dialog({ title: b.BONUS_NM + ' · 적용 ' + list.length + '명', size: 'large', message: $('<div>').append($t, $('<div class="small text-muted mt-1">').text('이름을 누르면 그 사람 팝업이 열려요. 「상여」 탭에서 켜고 끄기 · 금액 · 회차 결정을 해요.')), buttons: { ok: { label: '닫기', className: 'btn-secondary' } } });
	}

	// ── 사람별 보기: 한 사람의 모든 상여·회차·지급 달(직원 팝업 상여 탭과 같은 자료) ──
	function renderPeople() {
		if (VIEW !== 'PERSON') return;
		var $b = $('#bPeople');
		if (!PX) {
			$b.html('<tr><td colspan="6" class="text-muted">불러오는 중…</td></tr>');
			return hrPost('/admin/bonus/staffBonusData.do', {}, function(res) { PX = res.result; renderPeople(); });
		}
		var byB = {}, names = {}, rows = {}, now = moment().format('YYYY-MM'), q = $.trim($('#bWho').val()), dueOnly = $('#bDueOnly').is(':checked');
		PX.items.forEach(function(b) { byB[b.BONUS_SQ] = b; });
		(PX.staff || []).forEach(function(s) { names[s.STAFF_SQ] = s.STAFF_NM; });
		PX.applies.forEach(function(a) { names[a.STAFF_SQ] = names[a.STAFF_SQ] || a.STAFF_NM; var r = rows[a.STAFF_SQ] = rows[a.STAFF_SQ] || { sq: a.STAFF_SQ, bonus: {}, plans: [] }; if (byB[a.BONUS_SQ] && byB[a.BONUS_SQ].USE_YN === 'Y') r.bonus[a.BONUS_SQ] = a; });
		PX.plans.forEach(function(p) { var r = rows[p.PERSON_SQ] = rows[p.PERSON_SQ] || { sq: p.PERSON_SQ, bonus: {}, plans: [] }; r.plans.push(p); });
		var list = Object.keys(rows).map(function(k) { return rows[k]; }).filter(function(r) { return Object.keys(r.bonus).length || r.plans.length; });
		list.forEach(function(r) { r.nm = names[r.sq] || ''; r.due = (due || []).filter(function(d) { return String(d.PERSON_SQ) === String(r.sq); }); });
		list = list.filter(function(r) { return (!q || r.nm.indexOf(q) >= 0) && (!dueOnly || r.due.length); }).sort(function(a, b) { return b.due.length - a.due.length || a.nm.localeCompare(b.nm); });
		$b.empty();
		if (!list.length) return boEmpty($b, '보여 줄 사람이 없습니다.');
		list.forEach(function(r) {
			var ps = r.plans.slice().sort(function(a, b) { return (a.YM || '9999') < (b.YM || '9999') ? -1 : 1; });
			var last = ps.filter(function(p) { return p.YM && p.YM < now && dpPlanStatus(p, null).t === '지급완료'; }).pop(), next = ps.filter(function(p) { return p.YM && p.YM >= now && !p.STOP; })[0];
			var $chips = Object.keys(r.bonus).map(function(sq) { var b = byB[sq], a = r.bonus[sq], k = kindOf(b); return $('<span class="bn-chip">').addClass(k === 'REPEAT' ? 'rep' : k === 'REFERRER' ? 'ref' : '').text((k === 'REFERRER' ? '인재추천 · ' + (b.GROUP_NM || '기본') + (a.REFERRER_NM ? ' (' + a.REFERRER_NM + ' 받음)' : '') : b.BONUS_NM) + (a.DEF === 'Y' ? ' · 기본' : '')); });
			var txt = function(p) { return p ? dpYmLabel(p.YM) + ' ' + (byB[p.BONUS_SQ] ? byB[p.BONUS_SQ].BONUS_NM : '') + ' ' + (p.STEP || '') + ' ' + dpWon(p.AMT) : '—'; };
			var $tr = $('<tr>').toggleClass('table-warning', r.due.length > 0).append(
				$('<td>').append($('<button type="button" class="btn btn-link btn-sm p-0 font-weight-bold">').text(r.nm).on('click', function() { if (typeof boStaffPop === 'function') boStaffPop(r.sq, function() { PX = null; load(); }); })),
				$('<td>').append($chips), $('<td class="small">').text(txt(last)), $('<td class="small">').text(txt(next)),
				$('<td class="dp-num">').append(r.due.length ? $('<span class="dp-pill bad">').text(r.due.length) : $('<span class="dp-mute">').text('—')),
				$('<td class="text-right">').append($('<button type="button" class="btn btn-sm btn-outline-secondary py-0">').text(OPEN[r.sq] ? '회차 ▴' : '회차 ▾').prop('disabled', !ps.length).on('click', function() { OPEN[r.sq] = !OPEN[r.sq]; renderPeople(); })));
			$b.append($tr);
			if (!OPEN[r.sq]) return;
			var $t = $('<table class="table table-sm mb-0 bg-light">').append('<thead><tr><th>상여</th><th>회차</th><th class="dp-num">금액</th><th>지급 달</th><th>상태</th></tr></thead>');
			ps.forEach(function(p) {
				var d = r.due.filter(function(x) { return String(x.BONUS_SQ) === String(p.BONUS_SQ) && String(x.MONTHS) === String(p.MONTHS); })[0];
				$t.append($('<tr>').append($('<td>').text(byB[p.BONUS_SQ] ? byB[p.BONUS_SQ].BONUS_NM : ''), $('<td>').text(p.STEP || ''), $('<td class="dp-num">').text(dpWon(p.AMT)), $('<td>').text(p.YM ? dpYmLabel(p.YM) : '—'),
					$('<td>').append(dpPlanStatusCell(p, d, '/admin/bonus/bonusReasonData.do', function() { PX = null; load(); }))));
			});
			$b.append($('<tr>').append($('<td colspan="6" class="pl-4">').append($t)));
		});
	}

	// ── 등록·수정 창: 종류마다 설정 칸이 다르다 ──
	function setKind(k) {
		kind = k;
		$('#bKind button').each(function() { $(this).toggleClass('active', $(this).data('kind') === k); });
		var ref = k === 'REFERRER', rep = k === 'REPEAT', cyc = rep && $('#bRepMode').val() === 'CYCLE';
		$('#bKind').toggle(!ref);
		$('#bKindHelp').text(ref ? '추천인에게 — 받는 사람은 추천인, 틀은 추천 연결마다 골라요' : rep ? '주기마다 또는 나열한 회차마다' : '정한 때 한 번');
		$('#bRepeatBox').toggle(rep);
		$('.bn-cycle').toggle(cyc);
		$('#bTypeBox').toggle(!ref);
		$('#bPer').next('label').text(ref ? '추천 연결마다 금액(1회성·매월 틀)' : '사람마다 금액');
		$('#bStepTitle').text(ref ? '지급 단계' : cyc ? '첫 회차' : rep ? '회차' : '지급 조건');
		$('#bStepHelp').text(ref ? '· 비우면 「직접 지정」(연결마다 달·금액)' : cyc ? '· 이 회차를 주기마다 되풀이' : '');
		$('#btnStep').toggle(ref || (rep && !cyc));
		if ((k === 'ONCE' || cyc) && $('#bSteps tr').length > 1) $('#bSteps tr:gt(0)').remove();
		if (!ref && !$('#bSteps tr').length) stepRow({ m: 3, c: 'FULL', a: '' });
		sum();
	}

	// 등록 창 ① 종류: 지금 있는 종류 + 인재추천 + 새 종류
	function groupOpts() { var g = []; items.forEach(function(x) { var t = tabOf(x); if (g.indexOf(t) < 0) g.push(t); }); if (g.indexOf('인재추천') < 0) g.push('인재추천'); return g; }
	function onGroup() {
		var v = $('#bGroupSel').val(), ref = v === '인재추천';
		$('#bGroupBox').toggle(ref || v === '__NEW');
		$('#bGroupLab').text(ref ? '지급 방식 틀 이름 (추천인 탭에서 연결마다 고름)' : '새 종류 이름');
		$('#bGroup').attr('placeholder', ref ? '예: 4회차 나눠 지급, 1회성' : '예: 명절상여');
		setKind(ref ? 'REFERRER' : kind === 'REFERRER' ? 'ONCE' : kind);
	}

	function edit(b, preset) {
		editing = b;
		$('#bTitle').text(b ? '상여 항목 수정 · ' + b.BONUS_NM : '상여 항목 등록');
		$('#bNm').val(b ? b.BONUS_NM : '');
		$('#bGroupSel').empty().append(groupOpts().map(function(g) { return $('<option>').val(g).text(g); }), $('<option value="__NEW">').text('＋ 새 종류'));
		$('#bGroupSel').val(b ? tabOf(b) : preset || (KTAB !== 'ALL' ? KTAB : groupOpts()[0]));
		$('#bGroup').val(b && kindOf(b) === 'REFERRER' ? b.GROUP_NM || '' : '');
		$('#bBase').val(b ? b.BASE_CD : 'JOIN');
		$('#bWhen').val(b && (b.PAY_WHEN === 'SAME' || b.PAY_WHEN === 'NEXT2') ? b.PAY_WHEN : 'NEXT');
		$('#bUse').prop('checked', b ? b.USE_YN === 'Y' : true);
		$('#bPer').prop('checked', !!b && b.PER_AMT_YN === 'Y');
		$('#bRepMode').val(b && b.KIND_CD === 'REPEAT' && !b.CYCLE_M ? 'LIST' : 'CYCLE');
		$('#bCycle').val(b && b.CYCLE_M ? b.CYCLE_M : 12);
		$('#bCnt').val(b && b.REPEAT_CNT ? b.REPEAT_CNT : '');
		$('#bSteps').empty();
		(b ? dpSteps(b.STEPS) : [{ m: 3, c: 'FULL', a: '' }]).forEach(stepRow);
		typeRows($('#bTypes'), typeDefs(b && b.TYPE_DEF), 'bt');
		$('#btnDel').toggle(!!b);
		kind = b ? kindOf(b) : 'ONCE';
		onGroup();
		$('#bModal').modal('show');
		if (preset === '__NEW') $('#bModal').one('shown.bs.modal', function() { $('#bGroup').trigger('focus'); });
	}

	function stepRow(s) {
		var $c = hrFillSelect('<select class="form-control form-control-sm" aria-label="조건">', 'BONUS_COND');
		$('#bSteps').append($('<tr>').append($('<td>').append($('<input type="number" class="form-control form-control-sm" min="0" max="120" required aria-label="개월">').val(s.m)))
			.append($('<td>').append($c.val(s.c)))
			.append($('<td>').append($('<input class="form-control form-control-sm text-right" inputmode="numeric" required aria-label="금액">').val(s.a === '' ? '' : Number(s.a).toLocaleString('ko-KR'))))
			.append($('<td>').append($('<button type="button" class="btn btn-sm btn-outline-secondary" aria-label="단계 빼기">−</button>').on('click', function() {
				if ($('#bSteps tr').length > 1 || kind === 'REFERRER') { $(this).closest('tr').remove(); sum(); }
			}))));
	}

	function steps() {
		return $('#bSteps tr').map(function() {
			var $i = $(this).find('input, select');
			return $i.eq(0).val() + ':' + $i.eq(1).val() + ':' + String($i.eq(2).val()).replace(/[^0-9]/g, '');
		}).get();
	}

	function sum() {
		var t = 0;
		$('#bSteps tr').each(function() { t += Number(String($(this).find('input').eq(1).val()).replace(/[^0-9]/g, '')) || 0; });
		var cyc = kind === 'REPEAT' && $('#bRepMode').val() === 'CYCLE';
		$('#bSum').text(cyc ? '회당 ' + dpWon(t) : '합계 ' + dpWon(t));
		if (cyc) $('#bPlain').text(cyclePlain(Number($('#bSteps tr:first input').eq(0).val()), Number($('#bCycle').val()), Number($('#bCnt').val()), t, $('#bSteps tr:first select option:selected').text(), $('#bWhen option:selected').text()));
	}
	// 예) 기준일부터 3·6·9·12개월에 만근이면 회당 500,000 — 4번, 총 2,000,000 · 채운 다다음 달 급여(익익월)
	function cyclePlain(first, every, cnt, amt, cond, when) {
		if (!(every > 0)) return '주기(개월마다)를 넣어 주세요.';
		var ms = [];
		for (var i = 0; i < (cnt > 0 ? cnt : 4); i++) ms.push(first + i * every);
		return '📅 기준일부터 ' + ms.join('·') + (cnt > 0 ? '' : '·…') + '개월에 ' + (cond || '') + '이면 회당 ' + dpWon(amt)
			+ (cnt > 0 ? ' — ' + cnt + '번, 총 ' + dpWon(amt * cnt) : ' — 퇴사할 때까지 계속') + ' · ' + (when || '');
	}

	// 계약 형태 체크 표(등록 창과 목록 팝업이 같이 씀)
	function typeRows($tb, defs, pre) {
		return $tb.empty().append(hrAllCodes('HR_EMP_TYPE').map(function(c) {
			var on = defs.hasOwnProperty(c.CD), id = pre + c.CD;
			return $('<tr>').attr('data-type', c.CD).append($('<td>').append($('<label class="mb-0">').attr('for', id).text(c.NM)),
				$('<td>').append($('<input type="checkbox">').attr('id', id).prop('checked', on)),
				$('<td>').append($('<input class="form-control form-control-sm text-right" inputmode="numeric" style="width:130px">').attr('aria-label', c.NM + ' 기본 금액').val(on && defs[c.CD] ? Number(defs[c.CD]).toLocaleString('ko-KR') : '')));
		}));
	}

	function typeDefSent($tb) {
		return ($tb || $('#bTypes')).find('tr').filter(function() { return $(this).find('input[type=checkbox]').is(':checked'); }).map(function() {
			return $(this).data('type') + ':' + String($(this).find('input').eq(1).val()).replace(/[^0-9]/g, '');
		}).get().join(',');
	}

	function save() {
		var ref = kind === 'REFERRER', cyc = kind === 'REPEAT' && $('#bRepMode').val() === 'CYCLE', sent = ref ? '' : typeDefSent(), refRep = ref && !!editing && editing.KIND_CD === 'REPEAT';
		var sel = $('#bGroupSel').val(), grp = ref || sel === '__NEW' ? $.trim($('#bGroup').val()) : sel;
		if (sel === '__NEW' && !grp) return bootbox.alert('새 종류 이름을 적어 주세요.');
		if (sel === '__NEW' && grp === '인재추천') return bootbox.alert('인재추천은 위 목록에서 「인재추천」을 골라요.');
		var p = { BONUS_SQ: editing ? editing.BONUS_SQ : '', BONUS_NM: $('#bNm').val(), BASE_CD: $('#bBase').val(), TARGET_CD: ref ? 'REFERRER' : 'SELF',
			// shortcut: 인재추천 「매월」 틀(반복)은 화면에서 반복을 고를 수 없어 저장 때 원래 주기를 그대로 둔다. 인재추천 반복 틀을 화면에서 만들게 되면 kind 를 나눌 것
			KIND_CD: ref ? (refRep ? 'REPEAT' : 'ONCE') : kind, GROUP_NM: grp, CYCLE_M: cyc ? $('#bCycle').val() : refRep ? editing.CYCLE_M : '', REPEAT_CNT: cyc ? $('#bCnt').val() : refRep ? editing.REPEAT_CNT || '' : '', PAY_WHEN: $('#bWhen').val(), TYPE_DEF: sent,
			STEPS: steps().join(','), PER_AMT_YN: $('#bPer').is(':checked') ? 'Y' : 'N', USE_YN: $('#bUse').is(':checked') ? 'Y' : 'N' };
		confirmTypes(p, editing && editing.TYPE_DEF, function() { $('#bModal').modal('hide'); });
	}

	// 12/4 사용자: 목록의 「계약 형태별 기본」 칸에서 바로 — 계약 형태 여러 개 체크 → 저장(다른 설정은 그대로)
	function typePop(b) {
		var $tb = $('<tbody>');
		typeRows($tb, typeDefs(b.TYPE_DEF), 'tp' + b.BONUS_SQ + '_');
		var $all = $('<input type="checkbox" id="tpAll">').on('change', function() { $tb.find('input[type=checkbox]').prop('checked', this.checked); });
		var $m = $('<div>').append($('<p class="small text-muted">').text('체크한 계약 형태의 직원은 따로 켜지 않아도 이 상여가 적용돼요(지금 직원 포함, 이번 달부터). 금액을 비우면 상여 항목 금액이에요.'),
			$('<table class="table table-sm table-bordered bn-types mb-0">').append($('<thead>').append($('<tr>').append('<th>계약 형태</th>', $('<th>').append($all, ' ', $('<label class="mb-0" for="tpAll">').text('기본 적용')), '<th class="dp-num">금액</th>')), $tb));
		var dlg = bootbox.dialog({ title: b.BONUS_NM + ' · 계약 형태별 기본', message: $m, buttons: { cancel: { label: '취소', className: 'btn-secondary' }, ok: { label: '저장', className: 'btn-primary', callback: function() {
			var p = { BONUS_SQ: b.BONUS_SQ, BONUS_NM: b.BONUS_NM, BASE_CD: b.BASE_CD, TARGET_CD: b.TARGET_CD, KIND_CD: b.KIND_CD || 'ONCE', GROUP_NM: b.GROUP_NM || '', CYCLE_M: b.CYCLE_M || '', REPEAT_CNT: b.REPEAT_CNT || '',
				PAY_WHEN: b.PAY_WHEN || 'NEXT', TYPE_DEF: typeDefSent($tb), STEPS: b.STEPS || '', PER_AMT_YN: b.PER_AMT_YN, USE_YN: b.USE_YN };
			confirmTypes(p, b.TYPE_DEF, function() { dlg.modal('hide'); });
			return false;
		} } } });
	}

	// 저장: 계약 형태 기본이 바뀌었으면 새로 켜질·꺼질 명단을 먼저 확인
	function confirmTypes(p, oldDef, done) {
		var sent = p.TYPE_DEF, was = typeDefs(oldDef), now = typeDefs(sent), same = Object.keys(was).length === Object.keys(now).length && Object.keys(now).every(function(k) { return was.hasOwnProperty(k) && was[k] === now[k]; });
		var send = function() { hrPost('/admin/bonus/saveBonusData.do', p, function() { done(); load(); }); };
		if (same) return send();
		// 계약 형태 기본이 바뀌면 지금 직원에게도 바로 적용 → 새로 켜질·꺼질 명단을 먼저 보여 준다
		hrPost('/admin/bonus/bonusTypePreviewData.do', { BONUS_SQ: p.BONUS_SQ, TYPE_DEF: sent }, function(res) {
			var on = res.result.on || [], off = res.result.off || [];
			var $m = $('<div>').append($('<p>').html('계약 형태별 기본을 바꾸면 <b>지금 직원에게도 바로 적용</b>돼요. 새로 켜진 사람은 <b>이번 달부터</b>의 회차만 계산해요(지난 회차가 지급누락으로 쏟아지지 않게).'),
				$('<div class="mb-2">').append($('<b class="text-success">').text('새로 켜질 사람 ' + on.length + '명'), $('<div class="small">').text(on.join(', ') || '없음')),
				$('<div>').append($('<b class="text-danger">').text('꺼질 사람 ' + off.length + '명'), $('<div class="small">').text(off.join(', ') || '없음')));
			bootbox.confirm({ title: '계약 형태별 기본 적용 확인', message: $m, buttons: { confirm: { label: '저장', className: 'btn-primary' }, cancel: { label: '취소' } }, callback: function(ok) { if (ok) send(); } });
		});
	}

	function del() {
		var b = editing;
		hrPost('/admin/bonus/bonusHoldersData.do', { BONUS_SQ: b.BONUS_SQ }, function(res) {
			if (res.result.list.length || res.result.HIDDEN) return holders(b, res.result);
			bootbox.confirm(b.BONUS_NM + ' 항목을 지울까요?', function(ok) {
				if (ok) hrPost('/admin/bonus/deleteBonusData.do', { BONUS_SQ: b.BONUS_SQ }, function() { $('#bModal').modal('hide'); load(); });
			});
		});
	}

	// 삭제를 막는 직원 명단: 이름 → 직원 팝업, 닫으면 새로 읽고 비었으면 삭제를 다시 묻는다
	function holders(b, x) {
		var $b = $('<tbody>'), st = hrCodeMap('HR_STAFF_STATUS'), $d;
		x.list.forEach(function(a) {
			$b.append($('<tr>').append($('<td>').append($('<button type="button" class="btn btn-link btn-sm p-0 font-weight-bold">').text(a.STAFF_NM).on('click', function() { boStaffPop(a.STAFF_SQ, function() { load(); $d.one('hidden.bs.modal', del).modal('hide'); }); })),
				$('<td>').text(st[a.STATUS_CD] || a.STATUS_CD), $('<td class="dp-num">').text(a.OFF_YN === 'Y' ? '—' : a.AMT === null || a.AMT === undefined ? '기본 금액' : dpWon(a.AMT)),
				$('<td class="small text-muted">').append(a.OFF_YN === 'Y' ? $('<span class="badge badge-secondary mr-1">').text('끔 기록') : '', (a.EMPLY_NM || a.EMPLY_ID) + ' · ' + a.REG_DT)));
		});
		var tab = b.TARGET_CD === 'REFERRER' ? '「추천인」 탭에서 추천인을 지우면' : '「상여」 탭에서 끄면';
		$d = bootbox.dialog({ title: $('<i>').text(b.BONUS_NM).html() + ' · 아직 지울 수 없어요 (' + (x.list.length + x.HIDDEN) + '명)', size: 'large', onEscape: true, message: $('<div>').append(
			$('<p class="mb-2">').text('이름을 누르면 그 사람 팝업이 열려요. ' + tab + ' 명단에서 빠지고, 다 빠지면 지울 수 있어요.' + (b.USE_YN === 'Y' ? '' : ' 지금은 사용을 꺼 둔 항목이라 팝업에 안 보여요 — 먼저 「사용」을 켜 주세요.')),
			$('<table class="table table-sm cal-table mb-0">').append('<thead><tr><th>이름</th><th>재직 상태</th><th class="dp-num">금액</th><th>켠 사람</th></tr></thead>', $b),
			x.HIDDEN ? $('<div class="small text-danger mt-1">').text('이 계정으로 볼 수 없는 직원 ' + x.HIDDEN + '명이 더 있어요. 시크릿 계정에서 확인해 주세요.') : '',
			x.list.some(function(a) { return a.OFF_YN === 'Y'; }) ? $('<div class="small text-muted mt-1">').text('「끔 기록」은 계약 형태 기본에서 이 사람만 뺀 표시예요. 상여 탭에서 켠 뒤 「기본으로」(없으면 다시 끄기)를 누르면 지워져요.') : ''),
			buttons: { ok: { label: '닫기', className: 'btn-secondary' } } });
	}
	</script>
</body>
</html>
