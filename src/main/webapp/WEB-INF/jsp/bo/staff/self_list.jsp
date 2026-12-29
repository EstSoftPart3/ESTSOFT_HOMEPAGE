<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_head.jspf"%>
<style>
	#srBody tr { cursor: pointer; }
	#srBody td { vertical-align: middle; }
	.sr-items { max-width: 260px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
	.sr-meta { display: flex; flex-wrap: wrap; gap: 4px 16px; background: #f4f6f9; border-radius: 8px; padding: 8px 12px; margin-bottom: 10px; font-size: 13px; }
	#rvTable td { vertical-align: top; white-space: pre-line; overflow-wrap: anywhere; font-size: 13px; }
	#rvTable th:first-child, #rvTable td:first-child { width: 40px; text-align: center; }
	#rvTable tr.rv-off td { background: #fffaf0; }
	#rvTable .rv-new { font-weight: 700; color: #0b6e8a; }
	#rvTable small { display: block; font-weight: 400; color: #7a5600; }
	.rv-eye { border: 0; background: none; padding: 0 4px; }
	.sr-log { font-size: 13px; } .sr-log li { margin-bottom: 3px; overflow-wrap: anywhere; }
</style>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_open.jspf"%>
				<div class="card-header d-flex align-items-center">
					<h3 class="card-title bTitle"><b>정보 수정 요청</b></h3>
					<div class="bo-actions">
						<button type="button" class="btn btn-sm btn-outline-secondary ms-gear" onclick="mailSender.open('정보 수정 요청', ['SELF_REQ']);">⚙ 보내는 메일 설정</button>
						<button type="button" class="btn btn-sm btn-outline-primary" id="btnAgain" disabled>선택한 0명에게 다시 보내기</button>
						<button type="button" class="btn btn-sm btn-primary" id="btnNew"><i class="fas fa-plus"></i> 새 요청</button>
					</div>
				</div>

				<div class="card-body">
					<div class="bo-flt">
						<div class="flt-row">
							<div class="flt-chk" id="chks" role="group" aria-label="상태로 거르기"></div>
							<input type="search" id="q" class="form-control form-control-sm flt-q" placeholder="이름·부서" aria-label="검색 (이름·부서)">
						</div>
					</div>
					<div class="cal-panel">
						<div class="table-responsive px-3">
							<table data-no-card class="table table-sm table-hover cal-table mb-0" id="srTable">
								<thead><tr><th><input type="checkbox" id="checkAll" aria-label="보이는 줄 모두 선택"></th><th>성명</th><th>부서</th><th>요청 항목</th><th>방법</th><th>보낸 사람</th><th>보낸 날</th><th>기한</th><th>제출</th><th>상태</th></tr></thead>
								<tbody id="srBody"></tbody>
							</table>
						</div>
						<div class="small text-muted px-3 py-2">「검토 필요」 줄을 누르면 비교·적용 창이, 다른 줄을 누르면 보낸 기록과 적용한 항목이 열립니다.</div>
					</div>
				</div>
			<%@ include file="/WEB-INF/jsp/bo/boinclude/page_close.jspf"%>

	<div class="modal fade" id="rvModal" tabindex="-1" role="dialog" aria-labelledby="rvTitle" aria-hidden="true">
		<div class="modal-dialog modal-xl" role="document">
			<div class="modal-content">
				<div class="modal-header"><h5 class="modal-title" id="rvTitle"></h5><button type="button" class="close" data-dismiss="modal" aria-label="닫기"><span aria-hidden="true">&times;</span></button></div>
				<div class="modal-body">
					<div class="sr-meta" id="rvMeta"></div>
					<div id="rvWork">
						<div class="table-responsive">
							<table class="table table-sm table-bordered mb-2" id="rvTable">
								<thead><tr><th><input type="checkbox" id="rvAll" aria-label="모두 적용"></th><th>항목</th><th>지금 값</th><th>제출한 값</th><th>적용하지 않는 사유</th></tr></thead>
								<tbody id="rvBody"></tbody>
							</table>
						</div>
						<label class="mb-2" id="rvReBox"><input type="checkbox" id="rvRe"> 적용하지 않은 항목은 사유와 함께 재요청 <span class="small text-muted">끄면 적용하지 않은 항목은 버리고 끝냅니다</span></label>
					</div>
					<div id="rvLogBox"><b class="small">기록</b><ul class="sr-log pl-3 mb-0" id="rvLog"></ul></div>
				</div>
				<div class="modal-footer"><button type="button" class="btn btn-sm btn-outline-secondary" data-dismiss="modal">닫기</button><button type="button" class="btn btn-sm self-go" id="rvGo"></button></div>
			</div>
		</div>
	</div>

	<%@ include file="/WEB-INF/jsp/bo/boinclude/page_script.jspf"%>
	<%@ include file="/WEB-INF/jsp/bo/boinclude/include_mail_sender.jspf"%>
	<%@ include file="/WEB-INF/jsp/bo/staff/self_send.jspf"%>

	<script>
	var ST = { SUBMIT: '검토 필요', SENT: '제출 대기', RE: '재요청', LATE: '기한 지남', DONE: '완료' }, TONE = { SUBMIT: 'warn', SENT: '', RE: 'warn', LATE: 'bad', DONE: 'ok' };
	var rows = [], shown = { SUBMIT: true, SENT: true, RE: true, LATE: true, DONE: false }, cur = null, busy = false;

	$(function() {
		$('#q').on('input', render);
		$('#btnNew').on('click', function() { selfSend.open([], load); });
		$('#btnAgain').on('click', again);
		$('#checkAll').on('change', function() { $('#srBody .sr-check').prop('checked', this.checked); picks(); });
		$('#srBody').on('change', '.sr-check', picks).on('click', 'tr', function(e) { if (!$(e.target).is('input') && $(this).data('row')) openReq($(this).data('row')); });
		$('#rvAll').on('change', function() { $('#rvBody .rv-check').prop('checked', this.checked); rvState(); });
		$('#rvBody').on('change', '.rv-check', rvState);
		$('#rvRe').on('change', rvState);
		$('#rvGo').on('click', apply);
		load();
	});

	function load() { hrPost('/admin/selfreq/selfReqListData.do', {}, function(res) { rows = res.result; render(); }); }
	function text(s) { return { message: $('<div style="white-space:pre-line">').text(s) }; }

	function render() {
		var q = $.trim($('#q').val()).toLowerCase(), n = {};
		rows.forEach(function(r) { n[r.STATUS_CD] = (n[r.STATUS_CD] || 0) + 1; });
		boChips('#chks', Object.keys(ST).map(function(k) { return { k: k, name: ST[k], n: n[k] || 0, cls: k === 'SUBMIT' && n[k] ? 'alert' : '' }; }), shown, render);
		var list = rows.filter(function(r) { return shown[r.STATUS_CD] && (!q || (r.STAFF_NM + ' ' + (r.DEPT_NM || '')).toLowerCase().indexOf(q) >= 0); })
			.map(function(r, i) { return { r: r, i: i }; }).sort(function(a, b) { return boChipRank('#chks', a.r.STATUS_CD) - boChipRank('#chks', b.r.STATUS_CD) || a.i - b.i; });
		var $b = $('#srBody').empty();
		$('#checkAll').prop('checked', false);
		if (!list.length) boEmpty($b, rows.length ? '조건에 맞는 요청이 없습니다.' : '보낸 요청이 없습니다. 「새 요청」이나 직원관리에서 보내세요.');
		list.forEach(function(x) {
			var r = x.r, can = r.STATUS_CD === 'SENT' || r.STATUS_CD === 'RE' || r.STATUS_CD === 'LATE', nms = r.ITEM_NMS.split(', ');
			$b.append($('<tr>').data('row', r)
				.append($('<td>').append(can ? $('<input type="checkbox" class="sr-check">').val(r.REQ_SQ).attr('aria-label', r.STAFF_NM + ' 선택') : ''))
				.append($('<td>').text((r.SECRET ? '🔒 ' : '') + r.STAFF_NM)).append($('<td>').text(r.DEPT_NM || ''))
				.append($('<td class="sr-items">').attr('title', r.ITEM_NMS).text(nms[0] + (nms.length > 1 ? ' 외 ' + (nms.length - 1) + '개' : '')))
				.append($('<td>').text('메일')).append($('<td>').text(r.SEND_NM || ''))
				.append(r.SEND_DT ? $('<td>').text(r.SEND_DT.substr(0, 10)) : $('<td>').append($('<span class="eq-pill bad">').text('메일 실패')))
				.append($('<td>').text(r.DUE_DT)).append($('<td>').text(r.SUBMIT_DT || '-'))
				.append($('<td>').append($('<span class="eq-pill">').addClass(TONE[r.STATUS_CD]).text(ST[r.STATUS_CD]), r.STATUS_CD === 'SUBMIT' ? $('<button type="button" class="btn btn-sm btn-primary py-0 ml-2">').text('검토하기') : '')));
		});
		picks();
	}

	// ── 다시 보내기 ──
	function picked() { return $('#srBody .sr-check:checked').map(function() { return this.value; }).get(); }
	function picks() { var n = picked().length; if (!busy) $('#btnAgain').text('선택한 ' + n + '명에게 다시 보내기').prop('disabled', !n); }
	function again() {
		var sq = picked(), ok = 0, bad = [];
		bootbox.confirm(sq.length + '명에게 새 링크를 메일로 다시 보낼까요? 예전 링크는 닫히고 기한은 오늘부터 7일이 됩니다.', function(yes) {
			if (!yes || busy) return;
			busy = true;
			(function next(i) {
				if (i === sq.length) { busy = false; bootbox.alert(text(ok + '명에게 다시 보냈습니다.' + (bad.length ? '\n\n' + bad.join('\n') : ''))); load(); return; }
				$('#btnAgain').prop('disabled', true).text('보내는 중 ' + (i + 1) + '/' + sq.length);
				$.post('/admin/selfreq/resendSelfReqData.do', { REQ_SQ: sq[i] }, function(r) { if (r.error) bad.push(r.error); else ok++; })
					.fail(function() { bad.push('서버에 연결하지 못했습니다.'); }).always(function() { next(i + 1); });
			})(0);
		});
	}

	// ── 검토·기록 ──
	function openReq(r) {
		hrPost('/admin/selfreq/reviewData.do', { REQ_SQ: r.REQ_SQ }, function(res) {
			var d = res.result, work = d.STATUS_CD === 'SUBMIT';
			cur = { sq: r.REQ_SQ, d: d };
			$('#rvTitle').text(d.STAFF_NM + (work ? ' 님이 제출한 정보 검토' : ' 님 요청 기록 (' + ST[r.STATUS_CD] + ')'));
			$('#rvMeta').empty().append(['요청 항목 ' + r.ITEM_NMS, d.SUBMIT_DT ? '제출 ' + d.SUBMIT_DT : '제출 전', work ? '본인 확인 ' + d.WAY : null, work ? '바뀐 항목 ' + d.CHG.length + '개' : null].filter(Boolean).map(function(t) { return $('<span>').text(t); }));
			$('#rvWork, #rvGo').toggle(work);
			$('#rvBody').empty().append(d.CHG.map(changeRow));
			$('#rvRe').prop('checked', true);
			var $l = $('#rvLog').empty();
			d.LOG.slice().reverse().forEach(function(l) { $l.append($('<li>').text(l.DT + ' · ' + l.BY + ' · ' + l.TXT)); });
			d.NOTES.forEach(function(x) { $l.append($('<li class="text-muted">').text('재요청 사유 · ' + x.LABEL + ': ' + x.WHY)); });
			if (!$l.children().length) $l.append($('<li>').text('기록이 없습니다.'));
			rvState();
			$('#rvModal').modal('show');
		});
	}

	function changeRow(c) {
		var bank = c.ITEM === 'BANK', $now = $('<td>').text(c.NOW), $new = $('<td class="rv-new">').text(c.NEW), id = 'rv' + c.ID;
		if (c.SECRET) { // 주민번호는 비어 있을 때만 받으므로 지금 값이 없다
			if (c.SECRET === 'ACCOUNT') $now.append(eye(c.ID, 'Y'));
			$new.append(eye(c.ID, 'N'));
		}
		if (c.FILE_SQ) $new.append(' ', $('<a target="_blank" rel="noopener">').attr('href', '/admin/selfreq/selfReqFile.do?REQ_SQ=' + cur.sq + '&FILE_SQ=' + c.FILE_SQ).text('열기'));
		return $('<tr>').append($('<td>').append($('<input type="checkbox" class="rv-check">').attr('id', id).val(c.ID).prop('checked', !bank)),
			$('<td>').append($('<label class="mb-0 font-weight-bold">').attr('for', id).text(c.LABEL), bank ? $('<small>').text('바뀌기 전 전화번호로 확인한 뒤 체크') : '', c.STALE ? $('<small>').text('⚠ 제출한 뒤에 인사카드가 바뀌었어요') : ''),
			$now, $new, $('<td>').append($('<input class="form-control form-control-sm rv-why" maxlength="200">').attr({ 'aria-label': c.LABEL + ' 적용하지 않는 사유', placeholder: '직원에게 보일 사유' })));
	}
	function eye(id, old) {
		return $('<button type="button" class="rv-eye" title="원문 보기" aria-label="원문 보기">').text('👁').on('click', function() {
			var $b = $(this);
			hrPost('/admin/selfreq/revealSelfReqData.do', { REQ_SQ: cur.sq, ID: id, OLD: old }, function(res) { $b.replaceWith($('<span>').text(' ' + (res.result || '(없음)'))); });
		});
	}
	function rvState() {
		var $c = $('#rvBody .rv-check'), on = $c.filter(':checked').length, off = $c.length - on, re = $('#rvRe').prop('checked');
		$('#rvAll').prop('checked', !off);
		$('#rvReBox').toggle(off > 0);
		$c.each(function() { $(this).closest('tr').toggleClass('rv-off', !this.checked).find('.rv-why').toggle(!this.checked && re); });
		$('#rvGo').prop('disabled', busy).text((on ? on + '개 적용하고 ' : '') + (off && re ? off + '개 재요청' : on ? '끝내기' : '적용하지 않고 끝내기'));
	}
	function apply() {
		var ids = [], whys = {}, miss = null, re = $('#rvRe').prop('checked');
		$('#rvBody tr').each(function() {
			var $c = $(this).find('.rv-check'), $w = $(this).find('.rv-why');
			if ($c.prop('checked')) ids.push($c.val());
			else { whys[$c.val()] = $.trim($w.val()); if (re && !whys[$c.val()] && !miss) miss = $w; }
		});
		if (miss) { bootbox.alert('적용하지 않는 항목의 사유를 적어 주세요.', function() { setTimeout(function() { miss.focus(); }, 300); }); return; }
		var go = function() {
			busy = true; rvState(); // 서류를 드라이브에 올리고 메일을 보내느라 몇 초 걸린다
			var off = function() { busy = false; rvState(); };
			hrPost('/admin/selfreq/applySelfReqData.do', { REQ_SQ: cur.sq, REV_NO: cur.d.REV_NO, IDS: ids.join(','), WHYS: JSON.stringify(whys), RE_YN: re ? 'Y' : 'N' }, function(res) {
				off(); $('#rvModal').modal('hide'); bootbox.alert(text(res.result)); load();
			}, off);
		};
		var drop = re ? 0 : Object.keys(whys).length;
		if (drop) bootbox.confirm('적용하지 않은 ' + drop + '개는 버려지고 다시 볼 수 없습니다. 끝낼까요?', function(yes) { if (yes) go(); }); else go();
	}
	</script>
</body>
</html>
