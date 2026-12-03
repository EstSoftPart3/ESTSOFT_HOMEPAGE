<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_head.jspf"%>
<%@ include file="/WEB-INF/jsp/bo/deploy/deploy_common.jspf"%>
<style>
	#bList td { vertical-align: middle; }
	.bn-steps input, .bn-steps select { min-width: 0; }
	.bn-rule { padding: 10px 14px; font-size: 12.5px; margin-bottom: 12px; }
</style>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_open.jspf"%>
				<div class="card-header d-flex align-items-center">
					<h3 class="card-title bTitle"><b>상여관리</b></h3>
					<button type="button" class="btn btn-sm btn-primary ml-auto" id="btnNew">+ 상여 항목 등록</button>
				</div>
				<div class="card-body">
					<div class="cal-panel bn-rule">모든 상여는 <b>기준일</b>부터 <b>n개월</b>을 채우면(만근·근속 조건) <b>달성한 달의 익월 급여</b> 상여 칸에 자동으로 들어갑니다.
						<ol class="mb-0 mt-1 pl-3">
							<li>여기서 <b>조건</b>(기준일·단계·금액)을 정해요.</li>
							<li><b>누구에게</b>: 어디서든 직원 이름을 눌러 뜨는 팝업의 <b>「상여」 탭</b>에서 켜고 꺼요(직원관리 목록 칩도 그대로 됩니다). 적용 인원 숫자를 눌러도 명단에서 바로 열려요.</li>
							<li><b>지급 달이 되면</b> 투입현황 <a href="/admin/deploy/openDeployList.do?page=BONUS">「상여」</a> 탭(직원 팝업은 「확인사항」 탭)에 올라와요. 담당자는 <b>지급 · 다음 달로 · 지급 안 함</b> 중 하나만 고르면 돼요. <b>「지급」을 눌러야 그 달 급여에 들어가요</b>(매달 초 휴대폰 알림).</li>
						</ol></div>
					<div class="cal-panel">
						<div class="table-responsive">
							<table class="table table-sm cal-table mb-0">
								<thead><tr><th>사용</th><th>상여 항목</th><th>기준일</th><th>지급 단계 (n개월 → 금액)</th><th class="dp-num">합계</th><th>받는 사람</th><th>사람별 금액</th><th class="dp-num">적용 인원</th><th class="dp-num">이번 달 결정</th><th></th></tr></thead>
								<tbody id="bList"></tbody>
							</table>
						</div>
						<div class="small text-muted px-3 py-2">사용을 끄면 다음 계산부터 빠집니다(마감된 달은 그대로). 켠 직원이 있는 항목은 지울 수 없어 사용을 끕니다.</div>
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
							<div class="form-group col-md-6"><label for="bNm">상여 항목 이름</label><input id="bNm" class="form-control form-control-sm" maxlength="50" required></div>
							<div class="form-group col-md-6"><label for="bTarget">받는 사람</label>
								<select id="bTarget" class="form-control form-control-sm"></select></div>
							<div class="form-group col-md-6"><label for="bBase">기준일</label>
								<select id="bBase" class="form-control form-control-sm"></select></div>
							<div class="form-group col-md-6 d-flex align-items-end" style="gap:16px">
								<div class="custom-control custom-switch"><input type="checkbox" class="custom-control-input" id="bUse"><label class="custom-control-label" for="bUse">사용</label></div>
								<div class="form-check"><input type="checkbox" class="form-check-input" id="bPer"><label class="form-check-label" for="bPer">직원관리에서 사람마다 금액을 바꿀 수 있음</label></div>
							</div>
						</div>
						<div class="font-weight-bold mb-1">지급 단계 <span class="small text-muted font-weight-normal">· 달성한 달의 익월 급여</span></div>
						<table class="table table-sm table-bordered bn-steps mb-1">
							<thead><tr><th style="width:30%">기준일부터 (개월, 0 = 계약 시)</th><th style="width:30%">조건</th><th class="dp-num">금액</th><th style="width:44px"></th></tr></thead>
							<tbody id="bSteps"></tbody>
						</table>
						<div class="d-flex justify-content-between align-items-center"><button type="button" class="btn btn-sm btn-outline-secondary" id="btnStep">+ 단계 추가</button><b id="bSum"></b></div>
						<div class="small text-muted mt-2">만근 = 기준일부터 달성일 전날까지 매일 근무(투입 기간, 정규·수습은 재직 기간). 근속 = 달성일 전날 근무 중. 못 채우면 지급하지 않고 급여관리에 '만근미달' 칩이 뜹니다.</div>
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
	var items = [], applies = [], editing = null, due = null;

	$(function() {
		hrFillSelect('#bTarget', 'BONUS_TARGET');
		hrFillSelect('#bBase', 'BONUS_BASE');
		$('#btnNew').on('click', function() { edit(null); });
		$('#btnStep').on('click', function() { stepRow({ m: '', c: 'FULL', a: '' }); sum(); });
		$('#bSteps').on('input change', 'input, select', sum);
		$('#btnDel').on('click', del);
		load();
	});

	function load() {
		hrPost('/admin/bonus/bonusListData.do', {}, function(res) { items = res.result.items; applies = res.result.applies; render(); });
		$.post('/admin/pay/bonusDueData.do').done(function(res) { if (res && $.isArray(res.result)) { due = res.result; render(); } });
	}

	function render() {
		var $b = $('#bList').empty();
		if (!items.length) boEmpty($b, '상여 항목이 없습니다.');
		items.forEach(function(b) {
			var steps = dpSteps(b.STEPS), on = b.USE_YN === 'Y', id = 'use' + b.BONUS_SQ;
			var $sw = $('<div class="custom-control custom-switch">').append($('<input type="checkbox" class="custom-control-input">').attr('id', id).prop('checked', on).on('change', function() {
				var box = this;
				hrPost('/admin/bonus/useBonusData.do', { BONUS_SQ: b.BONUS_SQ, USE_YN: box.checked ? 'Y' : 'N' }, load, function() { box.checked = !box.checked; });
			})).append($('<label class="custom-control-label">').attr('for', id).append($('<span class="sr-only">').text(b.BONUS_NM + ' 사용')));
			var n = Number(b.APPLY_CNT || 0);
			$b.append($('<tr>').toggleClass('text-muted', !on).append($('<td>').append($sw)).append($('<td>').append($('<b>').text(b.BONUS_NM)))
				.append($('<td>').text(dpBaseText(b))).append($('<td>').text(steps.map(dpStepText).join(' · ')))
				.append($('<td class="dp-num">').text(dpWon(steps.reduce(function(s, x) { return s + x.a; }, 0))))
				.append($('<td>').append(b.TARGET_CD === 'REFERRER' ? $('<span class="dp-pill warn">').text(hrCodeMap('BONUS_TARGET').REFERRER || '추천인') : hrCodeMap('BONUS_TARGET')[b.TARGET_CD] || b.TARGET_CD))
				.append($('<td>').append(b.PER_AMT_YN === 'Y' ? $('<span class="dp-pill ok">').text('가능') : $('<span class="dp-mute">').text('—')))
				.append($('<td class="dp-num">').append($('<button type="button" class="btn btn-sm btn-link p-0">').text(n + '명').prop('disabled', !n).attr('aria-label', b.BONUS_NM + ' 적용 인원 ' + n + '명').on('click', function() { who(b); })))
				.append($('<td class="dp-num">').append(dueN(b)))
				.append($('<td>').append($('<button type="button" class="btn btn-sm btn-outline-secondary">수정</button>').on('click', function() { edit(b); }))));
		});
	}

	// 이번 달 결정 대기 건수(급여 권한이 없으면 칸이 빈다) → 투입현황 「확인사항」 탭
	function dueN(b) {
		if (!due) return '';
		var n = due.filter(function(d) { return String(d.BONUS_SQ) === String(b.BONUS_SQ); }).length;
		return n ? $('<a class="dp-pill bad">').attr('href', '/admin/deploy/openDeployList.do?page=BONUS').text(n + '건') : $('<span class="dp-mute">').text('—');
	}

	// 적용 인원 명단: 이름을 누르면 직원 팝업(상여 탭에서 켜고 끄기·회차 결정)
	function who(b) {
		var list = applies.filter(function(a) { return a.BONUS_SQ === b.BONUS_SQ; });
		var $t = $('<table class="table table-sm cal-table mb-0">').append('<thead><tr><th>이름</th><th>내용</th><th>켠 사람</th></tr></thead>'), $b = $('<tbody>').appendTo($t);
		list.forEach(function(a) {
			$b.append($('<tr>').append($('<td>').append($('<button type="button" class="btn btn-link btn-sm p-0 font-weight-bold">').text(a.STAFF_NM).on('click', function() { if (typeof boStaffPop === 'function') boStaffPop(a.STAFF_SQ, load); })),
				$('<td>').text([a.AMT !== null && a.AMT !== undefined ? dpWon(a.AMT) + '원' : '', a.REFERRER_NM ? '추천인 ' + a.REFERRER_NM : (b.TARGET_CD === 'REFERRER' ? '추천인 미지정' : '')].filter(Boolean).join(' · ') || '기본 금액'),
				$('<td class="small text-muted">').text((a.EMPLY_NM || a.EMPLY_ID) + ' · ' + a.REG_DT)));
		});
		bootbox.dialog({ title: b.BONUS_NM + ' · 적용 ' + list.length + '명', size: 'large', message: $('<div>').append($t, $('<div class="small text-muted mt-1">').text('이름을 누르면 그 사람 팝업이 열려요. 「상여」 탭에서 켜고 끄기 · 금액 · 회차 결정을 해요.')), buttons: { ok: { label: '닫기', className: 'btn-secondary' } } });
	}

	function edit(b) {
		editing = b;
		$('#bTitle').text(b ? '상여 항목 수정 · ' + b.BONUS_NM : '상여 항목 등록');
		$('#bNm').val(b ? b.BONUS_NM : '');
		$('#bBase').val(b ? b.BASE_CD : 'JOIN');
		$('#bTarget').val(b ? b.TARGET_CD : 'SELF');
		$('#bUse').prop('checked', b ? b.USE_YN === 'Y' : true);
		$('#bPer').prop('checked', !!b && b.PER_AMT_YN === 'Y');
		$('#bSteps').empty();
		(b ? dpSteps(b.STEPS) : [{ m: 3, c: 'FULL', a: '' }]).forEach(stepRow);
		$('#btnDel').toggle(!!b);
		sum();
		$('#bModal').modal('show');
	}

	function stepRow(s) {
		var $c = hrFillSelect('<select class="form-control form-control-sm" aria-label="조건">', 'BONUS_COND');
		$('#bSteps').append($('<tr>').append($('<td>').append($('<input type="number" class="form-control form-control-sm" min="0" max="120" required aria-label="개월">').val(s.m)))
			.append($('<td>').append($c.val(s.c)))
			.append($('<td>').append($('<input class="form-control form-control-sm text-right" inputmode="numeric" required aria-label="금액">').val(s.a === '' ? '' : Number(s.a).toLocaleString('ko-KR'))))
			.append($('<td>').append($('<button type="button" class="btn btn-sm btn-outline-secondary" aria-label="단계 빼기">−</button>').on('click', function() {
				if ($('#bSteps tr').length > 1) { $(this).closest('tr').remove(); sum(); }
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
		$('#bSum').text('합계 ' + dpWon(t));
	}

	function save() {
		hrPost('/admin/bonus/saveBonusData.do', { BONUS_SQ: editing ? editing.BONUS_SQ : '', BONUS_NM: $('#bNm').val(), BASE_CD: $('#bBase').val(), TARGET_CD: $('#bTarget').val(),
			STEPS: steps().join(','), PER_AMT_YN: $('#bPer').is(':checked') ? 'Y' : 'N', USE_YN: $('#bUse').is(':checked') ? 'Y' : 'N' }, function() { $('#bModal').modal('hide'); load(); });
	}

	function del() {
		bootbox.confirm(editing.BONUS_NM + ' 항목을 지울까요?', function(ok) {
			if (ok) hrPost('/admin/bonus/deleteBonusData.do', { BONUS_SQ: editing.BONUS_SQ }, function() { $('#bModal').modal('hide'); load(); });
		});
	}
	</script>
</body>
</html>
