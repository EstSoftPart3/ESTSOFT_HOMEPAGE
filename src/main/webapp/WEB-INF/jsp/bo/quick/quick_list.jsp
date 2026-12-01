<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_head.jspf"%>
<style>
	#qkBody tr { cursor: pointer; }
	#qkBody td, #mBody td { vertical-align: middle; }
	.qk-num { text-align: right; }
	.qk-memo { max-width: 220px; overflow: hidden; text-overflow: ellipsis; }
	.qk-warn { color: #a32020; font-weight: 700; }
	.qk-sum { margin-left: auto; font-weight: 700; font-size: 12.5px; white-space: nowrap; }
	.qk-sum small { color: #7a5600; font-weight: 600; }
	#mBody .qk-month { background: #f7f9fa; font-weight: 700; }
	#mBody .qk-sub td { color: #5f6b75; font-size: 12px; }
	#mBody .qk-total td { font-weight: 700; border-top: 2px solid #dfe5ea; }
	.qk-quick { display: flex; flex-wrap: wrap; gap: 4px; margin-top: 4px; }
	.qk-quick button { border: 1px dashed #9aa6af; background: #fff; border-radius: 999px; padding: 0 9px; font-size: 12px; color: #4a545c; }
</style>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_open.jspf"%>
				<div class="card-header d-flex align-items-center">
					<h3 class="card-title bTitle"><b>퀵 발송 대장</b></h3>
					<div class="bo-actions">
						<button type="button" class="btn btn-sm btn-outline-secondary" id="btnImport" hidden><i class="fas fa-file-import"></i> 엑셀 가져오기</button>
						<input type="file" id="importFile" accept=".xls,.xlsx" class="d-none">
						<button type="button" class="btn btn-sm btn-outline-secondary" id="btnCsv"><i class="fas fa-file-excel"></i> 엑셀 내려받기</button>
						<button type="button" class="btn btn-sm btn-primary" id="btnNew"><i class="fas fa-plus"></i> 발송 등록</button>
					</div>
				</div>

				<div class="card-body">
					<%-- 검색필터 한 영역(bo-flt, 공통): 1줄 결제상태 칩·검색·보기, 2줄 연도 탭 --%>
					<div class="bo-flt">
						<div class="flt-row">
							<div class="flt-chk" id="chks" role="group" aria-label="결제상태로 거르기"></div>
							<input type="search" id="q" class="form-control form-control-sm flt-q" placeholder="수령인·도착지·물품·비고" aria-label="검색 (수령인·도착지·물품·비고)">
							<div class="flt-tool">
								<span class="btn-group btn-group-sm" role="group" aria-label="보기">
									<button type="button" class="btn btn-outline-secondary" data-view="list">목록</button>
									<button type="button" class="btn btn-outline-secondary" data-view="month">월별 합계</button>
								</span>
							</div>
						</div>
						<div class="flt-row">
							<div class="cate-tabs flt-tabs" id="years" role="tablist" aria-label="연도"></div>
							<span class="qk-sum" id="sum"></span>
						</div>
					</div>

					<div class="cal-panel" id="listPanel">
						<div class="table-responsive px-3">
							<table data-no-card class="table table-sm table-hover cal-table mb-0" id="qkTable">
								<thead><tr><th><input type="checkbox" id="checkAll" aria-label="보이는 줄 모두 선택"></th><th>일시</th><th>수령인</th><th>출발지</th><th>도착지</th><th>배송 물품</th><th class="qk-num">비용</th><th>결제상태</th><th>결제일</th><th>비고</th></tr></thead>
								<tbody id="qkBody"></tbody>
							</table>
						</div>
						<div class="d-flex align-items-center px-3 py-2" style="gap:8px">
							<button type="button" class="btn btn-sm btn-outline-primary" id="btnPaid">선택 줄 결제 완료</button>
							<span class="small text-muted">줄을 누르면 수정 창이 열립니다. 최근 날짜가 위로 옵니다.</span>
						</div>
					</div>

					<div class="cal-panel" id="monthPanel" hidden>
						<div class="table-responsive px-3">
							<table data-no-card data-nosort data-nomore data-nopick class="table table-sm cal-table mb-0" id="mTable">
								<thead><tr><th>발송 월</th><th class="qk-num">건수</th><th class="qk-num">비용 합계</th><th class="qk-num">완료</th><th class="qk-num">검토중</th><th>세금계산서 대조</th></tr></thead>
								<tbody id="mBody"></tbody>
							</table>
						</div>
						<div class="small text-muted px-3 py-2">퀵 업체 세금계산서가 오면 그 달 합계와 맞춰 보고 「대조함」을 체크하세요. 달 줄을 누르면 그 달 건이 펼쳐집니다.</div>
					</div>
				</div>
			<%@ include file="/WEB-INF/jsp/bo/boinclude/page_close.jspf"%>

	<div class="modal fade" id="qkModal" tabindex="-1" role="dialog" aria-labelledby="qkTitle" aria-hidden="true">
		<div class="modal-dialog modal-lg" role="document">
			<div class="modal-content">
				<div class="modal-header"><h5 class="modal-title" id="qkTitle">퀵 발송 등록</h5><button type="button" class="close" data-dismiss="modal" aria-label="닫기"><span aria-hidden="true">&times;</span></button></div>
				<form id="qkForm" onsubmit="save(); return false;">
					<div class="modal-body">
						<div class="form-row">
							<div class="form-group col-md-6"><label for="fSend">일시</label><input type="date" id="fSend" class="form-control form-control-sm" required></div>
							<div class="form-group col-md-6"><label for="fFrom">출발지</label><input id="fFrom" class="form-control form-control-sm" maxlength="100" list="fromList"><datalist id="fromList"></datalist></div>
							<div class="form-group col-md-12"><label for="fRecv">수령인 <span class="small text-muted">직원 이름을 고르거나 그대로 입력, 여러 명은 쉼표로</span></label>
								<input id="fRecv" class="form-control form-control-sm" maxlength="100" list="staffList" required autocomplete="off"><datalist id="staffList"></datalist></div>
							<div class="form-group col-md-12"><label for="fTo">도착지</label><input id="fTo" class="form-control form-control-sm" maxlength="200"></div>
							<div class="form-group col-md-12"><label for="fItem">배송 물품</label><input id="fItem" class="form-control form-control-sm" maxlength="300" placeholder="예: 모니터1, 노트북1">
								<div class="qk-quick" id="quickItems" role="group" aria-label="물품 빠르게 넣기"></div></div>
							<div class="form-group col-md-4"><label for="fCost">비용(원)</label><input id="fCost" class="form-control form-control-sm text-right" inputmode="numeric" placeholder="모르면 비워 둠"></div>
							<div class="form-group col-md-4"><label for="fPay">결제상태</label><select id="fPay" class="form-control form-control-sm"></select></div>
							<div class="form-group col-md-4"><label for="fPayDt">결제일</label><input type="date" id="fPayDt" class="form-control form-control-sm"></div>
							<div class="form-group col-md-12 mb-0"><label for="fMemo">비고</label><input id="fMemo" class="form-control form-control-sm" maxlength="500" placeholder="예: 대리수령자, 장비 회수 사유"></div>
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

	<div class="modal fade" id="paidModal" tabindex="-1" role="dialog" aria-labelledby="paidTitle" aria-hidden="true">
		<div class="modal-dialog modal-sm" role="document">
			<div class="modal-content">
				<div class="modal-header"><h5 class="modal-title" id="paidTitle">결제 완료 처리</h5><button type="button" class="close" data-dismiss="modal" aria-label="닫기"><span aria-hidden="true">&times;</span></button></div>
				<form onsubmit="setPaid(); return false;">
					<div class="modal-body"><div id="paidInfo" class="mb-2 small"></div><label for="pDt">결제일</label><input type="date" id="pDt" class="form-control form-control-sm" required></div>
					<div class="modal-footer"><button type="button" class="btn btn-sm btn-outline-secondary" data-dismiss="modal">취소</button><button type="submit" class="btn btn-sm btn-primary">완료로 바꾸기</button></div>
				</form>
			</div>
		</div>
	</div>

	<%@ include file="/WEB-INF/jsp/bo/boinclude/page_script.jspf"%>

	<script>
	var PAY = $.extend({ WAIT: '검토중', DONE: '완료' }, hrCodeMap('EQP_QUICK_PAY'));
	var ITEMS = ['모니터', '노트북', '데스크탑', '키보드/마우스', '기타']; // 엑셀에 실제로 나온 물품
	var rows = [], checks = {}, year = null, view = 'list', shown = { WAIT: true, DONE: true }, editing = null, opened = {};

	$(function() {
		$('#fPay').empty();
		$.each(PAY, function(k, v) { $('#fPay').append($('<option>').val(k).text(v)); });
		ITEMS.forEach(function(n) { $('#quickItems').append($('<button type="button">').text('＋' + n).on('click', function() { addItem(n); })); });
		$('#fPay').on('change', payDtState);
		$('#q').on('input', render);
		$('#years').on('click', '.cate-tab', function() { year = $(this).attr('data-tab'); render(); }); // .data() 는 「2026」을 숫자로 바꾼다
		$('[data-view]').on('click', function() { view = $(this).data('view'); render(); });
		$('#checkAll').on('change', function() { $('#qkBody .qk-check').prop('checked', this.checked); });
		$('#qkBody').on('click', 'tr', function(e) {
			if ($(e.target).is('input, label') || !$(this).data('row')) return;
			edit($(this).data('row'));
		});
		$('#mBody').on('click', '.qk-month', function(e) { if ($(e.target).is('input, label')) return; var ym = $(this).data('ym'); opened[ym] = !opened[ym]; render(); });
		$('#mBody').on('change', '.qk-mark', function() { var box = this; hrPost('/admin/quick/markMonthData.do', { YM: $(box).data('ym'), ON: box.checked ? 'Y' : 'N' }, load, function() { box.checked = !box.checked; }); });
		$('#mBody').on('click', '.qk-sub', function() { edit($(this).data('row')); });
		$('#btnNew').on('click', function() { edit(null); });
		$('#btnDel').on('click', del);
		$('#btnPaid').on('click', openPaid);
		$('#btnCsv').on('click', downloadCsv);
		$('#btnImport').on('click', function() { $('#importFile').click(); });
		$('#importFile').on('change', function() { if (this.files[0]) importExcel(this.files[0]); this.value = ''; });
		load();
	});

	function load() {
		hrPost('/admin/quick/quickListData.do', {}, function(res) {
			rows = res.result.rows;
			checks = {};
			res.result.checks.forEach(function(c) { checks[c.YM] = c; });
			$('#staffList').empty();
			res.result.staff.forEach(function(n) { $('#staffList').append($('<option>').val(n)); });
			var froms = {};
			rows.forEach(function(r) { if (r.FROM_NM) froms[r.FROM_NM] = 1; });
			$('#fromList').empty();
			Object.keys(froms).forEach(function(n) { $('#fromList').append($('<option>').val(n)); });
			if (year === null) year = rows.some(function(r) { return r.SEND_DT.substr(0, 4) === thisYear(); }) ? thisYear() : 'ALL';
			$('#btnImport').prop('hidden', rows.length > 0);
			render();
		});
	}

	function thisYear() { return moment().format('YYYY'); }
	function won(n) { return Number(n || 0).toLocaleString('ko-KR'); }
	function payWarn(r) { return r.PAY_DT && r.PAY_DT < r.SEND_DT; }
	function inYear(r) { return year === 'ALL' || r.SEND_DT.substr(0, 4) === year; }

	function filtered() {
		var q = $.trim($('#q').val()).toLowerCase();
		return rows.filter(function(r) {
			return inYear(r) && shown[r.PAY_CD] && (!q || [r.RECV_NM, r.FROM_NM, r.TO_ADDR, r.ITEM_TXT, r.MEMO].join(' ').toLowerCase().indexOf(q) >= 0);
		}).sort(function(a, b) { return boChipRank('#chks', a.PAY_CD) - boChipRank('#chks', b.PAY_CD) || (a.SEND_DT < b.SEND_DT ? 1 : a.SEND_DT > b.SEND_DT ? -1 : b.QUICK_SQ - a.QUICK_SQ); });
	}

	function render() {
		// 연도 탭(건수는 그 해 전체)
		var years = {};
		rows.forEach(function(r) { var y = r.SEND_DT.substr(0, 4); years[y] = (years[y] || 0) + 1; });
		var $y = $('#years').empty().append(hrTab('ALL', '전체', rows.length, year === 'ALL'));
		Object.keys(years).sort().reverse().forEach(function(y) { $y.append(hrTab(y, y, years[y], year === y)); });
		// 결제상태 칩(건수는 고른 해 안에서)
		var n = { WAIT: 0, DONE: 0 };
		rows.forEach(function(r) { if (inYear(r)) n[r.PAY_CD] = (n[r.PAY_CD] || 0) + 1; });
		boChips('#chks', Object.keys(PAY).map(function(k) { return { k: k, name: PAY[k], n: n[k] || 0 }; }), shown, render);
		$('[data-view]').each(function() { $(this).toggleClass('active', $(this).data('view') === view).attr('aria-pressed', $(this).data('view') === view); });
		$('#listPanel').prop('hidden', view !== 'list');
		$('#monthPanel').prop('hidden', view !== 'month');

		var list = filtered(), total = 0, noAmt = 0;
		list.forEach(function(r) { if (r.COST_AMT == null) noAmt++; else total += Number(r.COST_AMT); });
		$('#sum').text(list.length + '건 · 비용 ' + won(total) + '원').append(noAmt ? $('<small>').text(' (금액 없음 ' + noAmt + '건)') : '');
		if (view === 'list') renderList(list); else renderMonth(list);
	}

	function renderList(list) {
		var $b = $('#qkBody').empty();
		$('#checkAll').prop('checked', false);
		if (!list.length) boEmpty($b, rows.length ? '조건에 맞는 퀵 발송 건이 없습니다.' : '퀵 발송 건이 없습니다. 「발송 등록」으로 넣거나, 처음이면 원본 엑셀을 「엑셀 가져오기」로 올리세요.');
		list.forEach(function(r) {
			var $pd = $('<td>').text(r.PAY_DT || '');
			if (payWarn(r)) $pd.addClass('qk-warn').attr('title', '결제일이 발송일보다 빠릅니다. 연도를 확인해 주세요.').prepend('⚠ ');
			$b.append($('<tr>').data('row', r)
				.append($('<td>').append($('<input type="checkbox" class="qk-check">').val(r.QUICK_SQ).attr('aria-label', r.SEND_DT + ' ' + r.RECV_NM + ' 선택')))
				.append($('<td>').text(r.SEND_DT)).append($('<td>').text(r.RECV_NM)).append($('<td>').text(r.FROM_NM || ''))
				.append($('<td>').text(r.TO_ADDR || '')).append($('<td>').text(r.ITEM_TXT || ''))
				.append($('<td class="qk-num">').text(r.COST_AMT == null ? '-' : won(r.COST_AMT)))
				.append($('<td>').append($('<span class="eq-pill">').addClass(r.PAY_CD === 'DONE' ? 'ok' : 'warn').text(PAY[r.PAY_CD] || r.PAY_CD)))
				.append($pd).append($('<td class="qk-memo">').attr('title', r.MEMO || '').text(r.MEMO || '')));
		});
	}

	// 월별 합계: 발송 월로 묶음. 대조함은 달마다 한 번(누가·언제)
	function renderMonth(list) {
		var by = {}, order = [], t = { n: 0, amt: 0, done: 0, wait: 0 };
		list.forEach(function(r) {
			var ym = r.SEND_DT.substr(0, 7);
			if (!by[ym]) { by[ym] = { n: 0, amt: 0, done: 0, wait: 0, noAmt: 0, rows: [] }; order.push(ym); }
			var m = by[ym];
			m.n++; m.amt += Number(r.COST_AMT || 0); m[r.PAY_CD === 'DONE' ? 'done' : 'wait']++; if (r.COST_AMT == null) m.noAmt++; m.rows.push(r);
		});
		order.sort().reverse();
		var $b = $('#mBody').empty();
		if (!order.length) boEmpty($b, '조건에 맞는 퀵 발송 건이 없습니다.');
		order.forEach(function(ym) {
			var m = by[ym], c = checks[ym], id = 'mk' + ym.replace('-', '');
			t.n += m.n; t.amt += m.amt; t.done += m.done; t.wait += m.wait;
			var $chk = $('<span>').append($('<input type="checkbox" class="qk-mark mr-1">').attr('id', id).data('ym', ym).prop('checked', !!c))
				.append($('<label class="mb-0 font-weight-normal">').attr('for', id).text(c ? '대조함 · ' + c.EMPLY_NM + ' ' + c.CHK_DT : '대조함'));
			if (m.noAmt) $chk.append(' ').append($('<span class="eq-pill warn">').text('금액 미입력 ' + m.noAmt + '건'));
			$b.append($('<tr class="qk-month">').data('ym', ym).attr('title', '눌러서 이 달 건 펼치기')
				.append($('<td>').text((opened[ym] ? '▾ ' : '▸ ') + ym)).append($('<td class="qk-num">').text(m.n)).append($('<td class="qk-num">').text(won(m.amt)))
				.append($('<td class="qk-num">').text(m.done)).append($('<td class="qk-num">').text(m.wait)).append($('<td>').append($chk)));
			if (opened[ym]) m.rows.forEach(function(r) {
				$b.append($('<tr class="qk-sub">').data('row', r).css('cursor', 'pointer')
					.append($('<td class="pl-4">').text(r.SEND_DT.substr(5) + ' ' + r.RECV_NM)).append($('<td>').text(r.ITEM_TXT || ''))
					.append($('<td class="qk-num">').text(r.COST_AMT == null ? '-' : won(r.COST_AMT))).append($('<td colspan="2">').text(PAY[r.PAY_CD] || ''))
					.append($('<td>').text(r.PAY_DT ? '결제 ' + r.PAY_DT : '')));
			});
		});
		if (order.length) $b.append($('<tr class="qk-total">').append($('<td>').text(year === 'ALL' ? '합계' : year + ' 합계')).append($('<td class="qk-num">').text(t.n))
			.append($('<td class="qk-num">').text(won(t.amt))).append($('<td class="qk-num">').text(t.done)).append($('<td class="qk-num">').text(t.wait)).append('<td>'));
	}

	function edit(r) {
		editing = r;
		$('#qkTitle').text(r ? '퀵 발송 수정 · ' + r.SEND_DT + ' ' + r.RECV_NM : '퀵 발송 등록');
		$('#fSend').val(r ? r.SEND_DT : moment().format('YYYY-MM-DD'));
		$('#fFrom').val(r ? r.FROM_NM : lastFrom());
		$('#fRecv').val(r ? r.RECV_NM : '');
		$('#fTo').val(r ? r.TO_ADDR : '');
		$('#fItem').val(r ? r.ITEM_TXT : '');
		$('#fCost').val(r && r.COST_AMT != null ? won(r.COST_AMT) : '');
		$('#fPay').val(r ? r.PAY_CD : 'WAIT');
		$('#fPayDt').val(r ? r.PAY_DT || '' : '');
		$('#fMemo').val(r ? r.MEMO : '');
		$('#btnDel').toggle(!!r);
		payDtState();
		$('#qkModal').modal('show');
	}

	function lastFrom() { return rows.length ? rows[0].FROM_NM || '' : ''; }

	function payDtState() {
		var done = $('#fPay').val() === 'DONE';
		$('#fPayDt').prop('disabled', !done).prop('required', done);
		if (done && !$('#fPayDt').val()) $('#fPayDt').val(moment().format('YYYY-MM-DD'));
	}

	// 「모니터」 누르면 「모니터1」, 또 누르면 「모니터2」
	function addItem(name) {
		var parts = $.trim($('#fItem').val()) ? $('#fItem').val().split(',').map($.trim) : [], hit = false;
		parts = parts.map(function(p) {
			var m = p.match(/^(.*?)(\d+)$/);
			if (!hit && m && m[1].trim() === name) { hit = true; return name + (Number(m[2]) + 1); }
			if (!hit && p === name) { hit = true; return name + '2'; }
			return p;
		});
		if (!hit) parts.push(name + '1');
		$('#fItem').val(parts.join(', '));
	}

	function save() {
		var send = $('#fSend').val(), pay = $('#fPay').val(), payDt = $('#fPayDt').val();
		var go = function() {
			hrPost('/admin/quick/saveQuickData.do', { QUICK_SQ: editing ? editing.QUICK_SQ : '', SEND_DT: send, FROM_NM: $('#fFrom').val(), RECV_NM: $('#fRecv').val(), TO_ADDR: $('#fTo').val(),
				ITEM_TXT: $('#fItem').val(), COST_AMT: $('#fCost').val(), PAY_CD: pay, PAY_DT: pay === 'DONE' ? payDt : '', MEMO: $('#fMemo').val() }, function() { $('#qkModal').modal('hide'); load(); });
		};
		if (pay === 'DONE' && payDt && payDt < send) bootbox.confirm('결제일(' + payDt + ')이 발송일(' + send + ')보다 빠릅니다. 이대로 저장할까요?', function(ok) { if (ok) go(); });
		else go();
	}

	function del() {
		bootbox.confirm(editing.SEND_DT + ' ' + editing.RECV_NM + ' 퀵 발송 건을 지울까요?', function(ok) {
			if (ok) hrPost('/admin/quick/deleteQuickData.do', { QUICK_SQ: editing.QUICK_SQ }, function() { $('#qkModal').modal('hide'); load(); });
		});
	}

	function picked() { return $('#qkBody .qk-check:checked').map(function() { return this.value; }).get(); }

	function openPaid() {
		var sq = picked();
		if (!sq.length) { bootbox.alert('결제 완료로 바꿀 줄을 체크해 주세요.'); return; }
		var amt = 0;
		rows.forEach(function(r) { if (sq.indexOf(String(r.QUICK_SQ)) >= 0) amt += Number(r.COST_AMT || 0); });
		$('#paidInfo').text(sq.length + '건 · 비용 ' + won(amt) + '원');
		$('#pDt').val(moment().format('YYYY-MM-DD'));
		$('#paidModal').modal('show');
	}

	function setPaid() {
		hrPost('/admin/quick/setPaidData.do', { SQS: picked().join(','), PAY_DT: $('#pDt').val() }, function() { $('#paidModal').modal('hide'); load(); });
	}

	function importExcel(file) {
		var fd = new FormData();
		fd.append('file', file);
		$.ajax({ url: '/admin/quick/importQuickData.do', type: 'POST', data: fd, processData: false, contentType: false }).done(function(res) {
			if (res.error) { bootbox.alert(res.error); return; }
			bootbox.alert(res.result + '건을 가져왔습니다. 결제일이 발송일보다 빠른 줄은 ⚠ 로 보입니다.');
			year = 'ALL';
			load();
		}).fail(function() { bootbox.alert('올리지 못했습니다. 다시 시도해 주세요.'); });
	}

	function csvCell(v) {
		var s = v === undefined || v === null ? '' : String(v);
		if (/^[=+\-@\t\r]/.test(s)) s = "'" + s; // 엑셀이 수식으로 실행하지 않게 한다
		return '"' + s.replace(/"/g, '""') + '"';
	}

	// 지금 보이는 줄을 원래 엑셀과 같은 칸 순서로
	function downloadCsv() {
		var head = ['일시', '수령인', '출발지', '도착지', '배송장비', '비용', '결제상태', '결제일', '비고'];
		var lines = [head.map(csvCell).join(',')].concat(filtered().map(function(r) {
			return [r.SEND_DT, r.RECV_NM, r.FROM_NM, r.TO_ADDR, r.ITEM_TXT, r.COST_AMT, PAY[r.PAY_CD], r.PAY_DT, r.MEMO].map(csvCell).join(',');
		}));
		var a = document.createElement('a');
		a.href = URL.createObjectURL(new Blob(['﻿' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8' }));
		a.download = '퀵발송대장_' + moment().format('YYYY-MM-DD') + '.csv';
		a.click();
		URL.revokeObjectURL(a.href);
	}
	</script>
</body>
</html>
