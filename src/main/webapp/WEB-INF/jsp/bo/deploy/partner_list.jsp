<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_head.jspf"%>
<%@ include file="/WEB-INF/jsp/bo/deploy/deploy_common.jspf"%>
<style>
	.pt-drop { display: flex; align-items: center; gap: 8px; border: 1px dashed #16a0c4; border-radius: 4px; padding: 4px 10px; background: #f3fbfd; color: #3c4a55; font-size: 12.5px; cursor: pointer; }
	.pt-drop b { color: #0b6f8a; }
	.pt-drop.is-over { background: #d8f1f8; border-style: solid; }
	.pt-drop .btn-link { margin-left: auto; padding: 0; font-size: 12px; color: #6c757d; white-space: nowrap; }
	.pt-queue { font-size: 12px; margin-top: 2px; }
	.pt-q { display: grid; grid-template-columns: 16px minmax(0, 1fr) 120px 1.2fr; gap: 6px; align-items: center; padding: 1px 10px; line-height: 24px; }
	.pt-q .nm { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
	.pt-q select { height: 22px; padding: 0 4px; font-size: 12px; }
	.pt-q .ok { color: #17692f; } .pt-q .run { color: #0b6f8a; } .pt-q .wait { color: #6c757d; } .pt-q .warn { color: #b26a00; }
	.pt-tabs { margin-top: 12px; }
	.pt-tabs .nav-link { padding: 5px 14px; font-size: 13px; }
	.pt-tabs .badge { font-size: 10px; margin-left: 3px; background: #16a0c4; color: #fff; }
	.pt-pane { padding-top: 12px; }
	.pt-fold { display: flex; align-items: center; gap: 6px; width: 100%; margin-top: 10px; padding: 8px 0 4px; border: 0; border-top: 1px solid #dee2e6; background: none; font-weight: bold; font-size: 13px; text-align: left; }
	.pt-fold small { font-weight: normal; color: #6c757d; }
	.pt-chips { display: flex; flex-wrap: wrap; gap: 6px; padding-bottom: 4px; }
	.pt-chip { position: relative; display: inline-flex; align-items: center; gap: 6px; border: 1px solid #dee2e6; border-radius: 14px; padding: 2px 4px 2px 3px; font-size: 12px; background: #fff; }
	.pt-chip.off { border-style: dashed; color: #6c757d; padding: 3px 10px; }
	.pt-chip .ic { width: 22px; height: 22px; border-radius: 11px; background: #f1f3f5; object-fit: contain; display: inline-flex; align-items: center; justify-content: center; font-size: 11px; color: #6c757d; }
	.pt-chip .x { border: 0; background: none; color: #dc3545; font-weight: bold; padding: 0 4px; line-height: 1; }
	.pt-chip .big { display: none; position: absolute; left: 0; bottom: 30px; z-index: 5; max-width: 240px; max-height: 160px; padding: 4px; background: #fff; border: 1px solid #dee2e6; border-radius: 4px; box-shadow: 0 4px 12px rgba(0,0,0,.15); }
	.pt-chip:hover .big, .pt-chip:focus-within .big { display: block; }
	.pt-seg { display: flex; position: relative; }
	.pt-seg input { position: absolute; opacity: 0; width: 1px; height: 1px; }
	.pt-seg label { flex: 1; display: flex; align-items: center; justify-content: center; gap: 5px; height: calc(1.8125rem + 2px); margin: 0; border: 1px solid #ced4da; background: #fff; color: #495057; font-size: .875rem; font-weight: normal; cursor: pointer; user-select: none; }
	.pt-seg label:first-of-type { border-radius: .2rem 0 0 .2rem; }
	.pt-seg label:last-of-type { border-radius: 0 .2rem .2rem 0; border-left: 0; }
	.pt-seg label:hover { background: #f1f3f5; }
	.pt-seg input:checked + label { background: #007bff; border-color: #007bff; color: #fff; font-weight: bold; }
	.pt-seg input:checked + label::before { content: '✓'; }
	.pt-seg input:focus-visible + label { box-shadow: 0 0 0 .2rem rgba(0,123,255,.35); position: relative; }
	#partnerForm .pt-auto { background: #e3f6fb; border-color: #7fcde0; }
	/* 목록에서 바로 고치기·선택 */
	#body td.ed { cursor: text; }
	#body td.ed:hover { background: #f3fbfd; }
	#body td.ed:empty::after { content: '＋'; color: #adb5bd; }
	#body td.ed input { height: 24px; padding: 0 4px; font-size: 13px; min-width: 120px; }
	#body .dp-pill.pick-type { cursor: pointer; }
	#body .dp-pill.pick-type.off { background: #fff; color: #adb5bd; border: 1px dashed #ced4da; }
	#body .custom-switch { padding-left: 2.25rem; min-height: 1.2rem; display: inline-block; }
	.pt-num { border: 0; background: none; padding: 0; color: #0b6f8a; text-decoration: underline; }
	.pt-bulk { display: flex; align-items: center; gap: 8px; padding: 6px 10px; background: #fff8e6; border-bottom: 1px solid #f1e3bd; font-size: 13px; }
	@media (hover: none) { .pt-chip .big { display: none !important; } } /* 터치는 크게 보기 없이 */
	@media (max-width: 767px) {
		.pt-q select { height: 34px; }
		.pt-chip .x { min-width: 32px; min-height: 32px; }
	}
</style>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_open.jspf"%>
				<div class="card-header d-flex align-items-center">
					<h3 class="card-title bTitle"><b>매출/매입처 관리</b></h3>
					<button type="button" class="btn btn-sm btn-primary ml-auto" onclick="openForm(null);"><i class="fas fa-plus"></i> 등록</button>
				</div>
				<div class="card-body">
					<%-- 검색필터 한 영역(bo-flt, 공통): 구분 탭·검색 한 줄 --%>
					<div class="bo-flt">
						<div class="flt-row">
							<div class="flt-chk" id="chks" role="group" aria-label="구분으로 거르기"></div>
							<input type="search" id="keyword" class="form-control form-control-sm flt-q" placeholder="거래처명·사업자번호·담당자" aria-label="검색">
						</div>
					</div>
					<div class="cal-panel">
						<div class="pt-bulk" id="bulk" hidden>
							<b id="bulkCount"></b>
							<button type="button" class="btn btn-sm btn-outline-danger" id="bulkDelete">선택 삭제</button>
							<button type="button" class="btn btn-sm btn-link" id="bulkClear">선택 해제</button>
						</div>
						<div class="table-responsive">
							<table class="table table-sm cal-table mb-0" data-no-card>
								<thead><tr><th class="chk"><input type="checkbox" id="chkAll" aria-label="보이는 줄 전체 선택"></th><th>거래처명</th><th>사업자번호</th><th>대표자</th><th>구분</th><th>담당자</th><th>연락처</th><th>이메일</th><th class="dp-num">투입 기록</th><th>사용</th><th><span class="sr-only">작업</span></th></tr></thead>
								<tbody id="body"></tbody>
							</table>
						</div>
						<div class="small text-muted px-3 py-2">칸을 누르면 바로 고칩니다(Enter 저장 · Esc 취소). 투입 기록이 있는 거래처를 삭제하면 이 목록과 새 입력 목록에서 빠지고, 지난 투입·매출·세금계산서에는 이름이 그대로 남습니다.</div>
					</div>
				</div>
			<%@ include file="/WEB-INF/jsp/bo/boinclude/page_close.jspf"%>

	<div class="modal fade" id="formModal" tabindex="-1" role="dialog" aria-labelledby="formTitle" aria-hidden="true">
		<div class="modal-dialog modal-xl" role="document">
			<div class="modal-content">
				<div class="modal-header">
					<h5 class="modal-title" id="formTitle">거래처 등록</h5>
					<button type="button" class="close" data-dismiss="modal" aria-label="닫기"><span aria-hidden="true">&times;</span></button>
				</div>
				<form id="partnerForm" onsubmit="savePartner(); return false;">
					<input type="hidden" name="PARTNER_SQ">
					<div class="modal-body">
						<div class="pt-drop" id="drop" tabindex="0" role="button" aria-label="서류 파일 첨부">
							<i class="fas fa-paperclip" aria-hidden="true"></i>
							<span><b>서류 끌어 놓기·선택</b> (여러 개) — 사업자등록증·로고·직인·통장사본 · PDF·JPG·PNG 5MB</span>
							<button type="button" class="btn btn-link" id="qToggle" aria-controls="queue" hidden></button>
						</div>
						<input type="file" id="docFiles" accept=".pdf,.jpg,.jpeg,.png" multiple hidden>
						<div class="pt-queue" id="queue" aria-live="polite"></div>
						<ul class="nav nav-tabs pt-tabs" role="tablist">
							<li class="nav-item"><a class="nav-link active" href="#" role="tab" data-pane="biz">사업자 정보<span class="badge"></span></a></li>
							<li class="nav-item"><a class="nav-link" href="#" role="tab" data-pane="mgr">담당자<span class="badge"></span></a></li>
							<li class="nav-item"><a class="nav-link" href="#" role="tab" data-pane="bank">계좌 정보<span class="badge"></span></a></li>
						</ul>
						<div class="pt-pane" data-pane="biz" role="tabpanel">
							<div class="form-row" id="bizFields"></div>
							<div class="col-md-6 mb-2" id="typeField" role="group" aria-labelledby="typeLabel">
								<span class="d-block mb-2 font-weight-bold" id="typeLabel">구분 *</span>
								<div class="pt-seg">
									<input type="checkbox" id="f_SALE_YN" name="SALE_YN" value="Y"><label for="f_SALE_YN">매출처</label>
									<input type="checkbox" id="f_BUY_YN" name="BUY_YN" value="Y"><label for="f_BUY_YN">매입처</label>
								</div>
							</div>
						</div>
						<div class="pt-pane" data-pane="mgr" role="tabpanel" hidden><div class="form-row" id="mgrFields"></div></div>
						<div class="pt-pane" data-pane="bank" role="tabpanel" hidden><div class="form-row" id="bankFields"></div></div>
						<button type="button" class="pt-fold" id="chipFold" aria-controls="chips" aria-expanded="true"></button>
						<div class="pt-chips" id="chips"></div>
					</div>
					<div class="modal-footer">
						<button type="button" class="btn btn-sm btn-outline-danger mr-auto" id="btnDelete" onclick="deletePartner();">삭제</button>
						<button type="submit" class="btn btn-sm btn-primary">저장</button>
					</div>
				</form>
			</div>
		</div>
	</div>

	<div class="modal fade" id="depModal" tabindex="-1" role="dialog" aria-labelledby="depTitle" aria-hidden="true">
		<div class="modal-dialog modal-lg" role="document">
			<div class="modal-content">
				<div class="modal-header">
					<h5 class="modal-title" id="depTitle">투입 기록</h5>
					<button type="button" class="close" data-dismiss="modal" aria-label="닫기"><span aria-hidden="true">&times;</span></button>
				</div>
				<div class="modal-body p-0">
					<div class="table-responsive">
						<table class="table table-sm cal-table mb-0" data-no-card>
							<thead><tr><th>이름</th><th>형태</th><th>구분</th><th>고객사</th><th>프로젝트</th><th>기간</th></tr></thead>
							<tbody id="depBody"></tbody>
						</table>
					</div>
				</div>
			</div>
		</div>
	</div>

	<%@ include file="/WEB-INF/jsp/bo/boinclude/page_script.jspf"%>
	<script>$(function() { hrDriveGear('PARTNER'); }); // 드라이브 폴더·파일 이름 규칙 ⚙</script>

	<script>
	var BIZ = [['PARTNER_NM', '상호 *', 3], ['BIZ_NO', '사업자등록번호', 3], ['CEO_NM', '대표자', 3], ['OPEN_DT', '개업일', 3, 'date'], ['ADDR', '사업장 주소', 6], ['BIZ_TYPE', '업태', 3], ['BIZ_ITEM', '종목', 3], ['USE_YN', '사용', 3, { values: { Y: '사용', N: '사용 중지' } }]];
	var MGR = [['MGR_NM', '이름', 3], ['MGR_POS', '부서·직책', 3], ['MGR_TEL', '전화', 3], ['MGR_HP', '휴대폰', 3], ['MGR_EMAIL', '이메일', 6, 'email'], ['TAX_EMAIL', '세금계산서 메일', 6, 'email']];
	var BANK = [['BANK_NM', '은행', 3], ['ACCOUNT_NO', '계좌번호', 3], ['ACCOUNT_HOLDER', '예금주', 6]];
	var KINDS = [['LICENSE', '사업자등록증', 'FILE_NM'], ['LOGO', '로고', 'LOGO_NM'], ['SEAL', '직인', 'SEAL_NM'], ['BANK', '통장사본', 'BANK_FILE_NM']];
	var FOLD_KEY = 'partnerChipsFolded';
	var rows = [], editing = null, picked = {};
	var KIND = { SALE: '매출처', BUY: '매입처', STOP: '사용 중지', DEL: '삭제' }, shown = { SALE: true, BUY: true }; // 처음엔 매출처·매입처만
	var docs = {}, removes = {}, queue = [], busy = false, qOpen = true, qTimer = null, qSeq = 0;

	$(function() {
		hrBuildFields('#bizFields', BIZ);
		hrBuildFields('#mgrFields', MGR);
		hrBuildFields('#bankFields', BANK);
		$('#typeField').insertBefore($('#f_USE_YN').parent());
		$('#f_PARTNER_NM').prop('required', true);
		$('#f_BIZ_NO').attr({ pattern: '\\d{3}-\\d{2}-\\d{5}', placeholder: '000-00-00000' });
		$('#keyword').on('input', render);
		$('#body').on('change', '.pick', function() { picked[$(this).attr('data-sq')] = this.checked; $('#chkAll').prop('checked', !$('#body .pick:not(:checked)').length); renderBulk(); });
		$('#chkAll').on('change', function() { var on = this.checked; $('#body tr:not(.more-hide) .pick').each(function() { picked[$(this).attr('data-sq')] = on; this.checked = on; }); renderBulk(); });
		$('#bulkClear').on('click', function() { picked = {}; render(); });
		$('#bulkDelete').on('click', deletePicked);
		$('#drop').on('click', function(e) { if (!$(e.target).closest('#qToggle').length) $('#docFiles').click(); })
			.on('keydown', function(e) { if (e.target === this && (e.key === 'Enter' || e.key === ' ')) { e.preventDefault(); $('#docFiles').click(); } })
			.on('dragover', function(e) { e.preventDefault(); $(this).addClass('is-over'); })
			.on('dragleave', function() { $(this).removeClass('is-over'); })
			.on('drop', function(e) { e.preventDefault(); $(this).removeClass('is-over'); addFiles(e.originalEvent.dataTransfer.files); });
		$('#docFiles').on('change', function() { addFiles(this.files); this.value = ''; });
		$('#qToggle').on('click', function() { qOpen = !qOpen; renderQueue(); });
		$('.pt-tabs .nav-link').on('click', function(e) { e.preventDefault(); showPane($(this).attr('data-pane')); });
		$('#chipFold').on('click', function() { var open = $(this).attr('aria-expanded') !== 'true'; try { localStorage.setItem(FOLD_KEY, open ? '' : 'Y'); } catch (x) {} renderChips(); });
		// 필수 칸이 다른 탭에 숨어 있으면 그 탭을 먼저 연다
		$('#partnerForm [type=submit]').on('click', function() { var $bad = $('#partnerForm :invalid').first(); if ($bad.length) showPane($bad.closest('.pt-pane').attr('data-pane')); });
		$('#partnerForm input').on('input', function() { $(this).removeClass('pt-auto'); });
		load();
	});

	function showPane(p) {
		$('.pt-pane').each(function() { this.hidden = $(this).attr('data-pane') !== p; });
		$('.pt-tabs .nav-link').each(function() { var on = $(this).attr('data-pane') === p; $(this).toggleClass('active', on).attr('aria-selected', on); if (on) $(this).find('.badge').text(''); });
	}

	// ── 서류 올리기: 하나씩 차례로 읽는다 ──
	function addFiles(list) {
		$.each(list, function(i, f) { queue.push({ id: ++qSeq, file: f, kind: '', state: 'wait' }); });
		qOpen = true;
		renderQueue();
		pump();
	}

	function pump() {
		if (busy) return;
		var it = queue.filter(function(q) { return q.state === 'wait'; })[0];
		if (!it) { renderQueue(); return; }
		busy = true;
		it.state = 'run';
		renderQueue();
		var fd = new FormData();
		fd.append('file', it.file);
		if (it.kind) fd.append('KIND', it.kind);
		$.ajax({ url: '/admin/partner/readDocData.do', type: 'POST', data: fd, processData: false, contentType: false }).done(function(res) {
			if (res.error) { it.state = 'err'; it.msg = res.error; return; }
			var r = res.result;
			if (!r.kind) { it.state = 'ask'; it.msg = '종류를 모르겠습니다 — 골라 주세요'; return; }
			attach(it, r.kind);
			var n = fill(r.fields);
			it.state = 'ok';
			it.msg = (n ? n + '칸 채움' : it.kind === 'LOGO' || it.kind === 'SEAL' ? '첨부함' : '첨부만 함') + (r.warning ? ' · ' + r.warning : '');
		}).fail(function() { it.state = 'err'; it.msg = '읽지 못했습니다'; }).always(function() { busy = false; pump(); });
	}

	function attach(it, kind) {
		$.each(docs, function(k, d) { if (d === it.file) delete docs[k]; });
		it.kind = kind;
		docs[kind] = it.file;
		delete removes[kind];
		renderChips();
	}

	/** 칸을 채우고 보이지 않는 탭에는 채운 수를 표시한다 */
	function fill(fields) {
		var n = 0;
		$.each(fields || {}, function(k, v) {
			var $el = $('#partnerForm [name=' + k + ']');
			if (!$el.length) return;
			$el.val(v).addClass('pt-auto');
			n++;
			var pane = $el.closest('.pt-pane');
			if (pane.prop('hidden')) { var $b = $('.pt-tabs [data-pane=' + pane.attr('data-pane') + '] .badge'); $b.text(Number($b.text() || 0) + 1); }
		});
		return n;
	}

	function renderQueue() {
		var $q = $('#queue').empty(), done = queue.filter(function(q) { return q.state === 'ok'; }).length;
		var idle = !queue.some(function(q) { return q.state === 'wait' || q.state === 'run' || q.state === 'ask'; });
		clearTimeout(qTimer);
		if (idle && qOpen && queue.length) qTimer = setTimeout(function() { qOpen = false; renderQueue(); }, 3000);
		$('#qToggle').prop('hidden', !queue.length).attr('aria-expanded', qOpen)
			.text((idle ? '✓ ' + done + '/' + queue.length + ' 완료' : '진행 ' + done + '/' + queue.length) + (qOpen ? ' ▴ 접기' : ' ▾ 펴기'));
		if (!qOpen) return;
		queue.forEach(function(it) {
			var icon = { ok: '✓', run: '…', wait: '○', ask: '!', err: '!' }[it.state];
			var cls = { ok: 'ok', run: 'run', wait: 'wait', ask: 'warn', err: 'warn' }[it.state];
			var $sel = $('<select class="form-control form-control-sm" aria-label="서류 종류">').append($('<option value="">').text('종류 선택'))
				.append(KINDS.map(function(k) { return $('<option>').val(k[0]).text(k[1]); })).val(it.kind)
				.prop('disabled', it.state === 'run' || it.state === 'wait')
				.on('change', function() { if (!this.value) return; it.kind = this.value; it.state = 'wait'; qOpen = true; renderQueue(); pump(); });
			$q.append($('<div class="pt-q">').append($('<span>').addClass(cls).text(icon)).append($('<span class="nm">').text(it.file.name).attr('title', it.file.name))
				.append($sel).append($('<span>').addClass(cls).text(it.state === 'run' ? '읽는 중…' : it.state === 'wait' ? '대기' : it.msg || '')));
		});
	}

	// ── 첨부 서류 칩 ──
	function renderChips() {
		var folded = false;
		try { folded = localStorage.getItem(FOLD_KEY) === 'Y'; } catch (x) {}
		var $c = $('#chips').empty().prop('hidden', folded), n = 0;
		KINDS.forEach(function(k) {
			var f = docs[k[0]], saved = editing && editing[k[2]] && !removes[k[0]];
			if (!f && !saved) { $c.append($('<span class="pt-chip off">').text(k[1] + ' 없음')); return; }
			n++;
			var name = f ? f.name : editing[k[2]];
			var url = f ? URL.createObjectURL(f) : '/admin/partner/partnerFile.do?PARTNER_SQ=' + editing.PARTNER_SQ + '&KIND=' + k[0];
			var img = /\.(png|jpe?g)$/i.test(name);
			var $chip = $('<span class="pt-chip">').attr('title', name)
				.append(img ? $('<img class="ic" alt="">').attr('src', url) : $('<span class="ic" aria-hidden="true">').text('PDF'))
				.append($('<a target="_blank" rel="noopener">').attr('href', url).text(k[1]))
				.append($('<button type="button" class="x">').attr('aria-label', k[1] + ' 지우기').html('&times;').on('click', function() { delete docs[k[0]]; if (saved) removes[k[0]] = true; renderChips(); }));
			if (img) $chip.append($('<img class="big" alt="">').attr('src', url));
			$c.append($chip);
		});
		$('#chipFold').attr('aria-expanded', !folded).empty().append(folded ? '▸ ' : '▾ ').append('첨부 서류 ').append($('<small>').text(n + '/4'));
	}

	function load() { hrPost('/admin/partner/partnerListData.do', {}, function(res) { rows = res.list; render(); }); }

	// 줄의 구분: USE_YN D = 삭제(숨김), N = 사용 중지, 사용 중이면 매출처·매입처(둘 다일 수 있음)
	function kinds(r) { return r.USE_YN === 'D' ? ['DEL'] : r.USE_YN !== 'Y' ? ['STOP'] : (r.SALE_YN === 'Y' ? ['SALE'] : []).concat(r.BUY_YN === 'Y' ? ['BUY'] : []); }

	function render() {
		var n = {};
		rows.forEach(function(r) { kinds(r).forEach(function(k) { n[k] = (n[k] || 0) + 1; }); });
		boChips('#chks', Object.keys(KIND).map(function(k) { return { k: k, name: KIND[k], n: n[k] || 0 }; }), shown, render);
		var rank = function(r) { return Math.min.apply(null, kinds(r).map(function(k) { return boChipRank('#chks', k); }).concat([99])); };
		var kw = $.trim($('#keyword').val()).toLowerCase();
		var list = rows.filter(function(r) { return kinds(r).some(function(k) { return shown[k]; }) && (!kw || [r.PARTNER_NM, r.BIZ_NO, r.MGR_NM].some(function(v) { return v && v.toLowerCase().indexOf(kw) >= 0; })); })
			.sort(function(a, b) { return rank(a) - rank(b) || String(a.PARTNER_NM).localeCompare(b.PARTNER_NM); });
		var $b = $('#body').empty();
		if (!list.length) boEmpty($b, '해당하는 거래처가 없습니다.');
		list.forEach(function(r) {
			var sq = r.PARTNER_SQ, tel = r.MGR_TEL || !r.MGR_HP ? 'MGR_TEL' : 'MGR_HP', swId = 'use_' + sq;
			$b.append($('<tr>').toggleClass('text-muted', r.USE_YN !== 'Y')
				.append($('<td class="chk">').append($('<input type="checkbox" class="pick">').attr({ 'data-sq': sq, 'aria-label': r.PARTNER_NM + ' 선택' }).prop('checked', !!picked[sq])))
				.append(edCell(r, 'PARTNER_NM', '상호')).append(edCell(r, 'BIZ_NO', '사업자등록번호')).append(edCell(r, 'CEO_NM', '대표자'))
				.append($('<td class="text-nowrap">').append(typePill(r, 'SALE_YN', '매출', 'rent'), ' ', typePill(r, 'BUY_YN', '매입', 'warn'), function() {
					var miss = taxMiss(r);
					return miss.length ? [' ', $('<button type="button" class="dp-pill warn border-0">').text('⚠ 계산서 정보 부족').attr({ title: '비어 있음: ' + miss.join(', '), 'aria-label': r.PARTNER_NM + ' 세금계산서 정보 부족(' + miss.join(', ') + '), 수정 열기' }).on('click', function() { openForm(r); })] : [];
				}()))
				.append(edCell(r, 'MGR_NM', '담당자')).append(edCell(r, tel, tel === 'MGR_TEL' ? '전화' : '휴대폰')).append(edCell(r, 'MGR_EMAIL', '이메일'))
				.append($('<td class="dp-num">').append(Number(r.USE_CNT) ? $('<button type="button" class="pt-num">').text(r.USE_CNT).attr('aria-label', r.PARTNER_NM + ' 투입 기록 ' + r.USE_CNT + '건 보기').on('click', function() { openDeploys(r); }) : '0'))
				.append($('<td>').append($('<div class="custom-control custom-switch">')
					.append($('<input type="checkbox" class="custom-control-input">').attr({ id: swId, 'data-flag': 'use' }).prop('checked', r.USE_YN === 'Y')
						.on('change', function() { saveRow(r, { USE_YN: this.checked ? 'Y' : 'N' }); }))
					.append($('<label class="custom-control-label">').attr('for', swId).append($('<span class="sr-only">').text(r.PARTNER_NM + ' 사용')))))
				.append($('<td class="text-nowrap">').append($('<button type="button" class="btn btn-sm btn-outline-secondary">수정</button>').on('click', function() { openForm(r); }))
					.append(' ').append(r.USE_YN === 'D' ? $('<span class="small text-muted">').text('삭제됨 · 사용을 켜면 되살림') : $('<button type="button" class="btn btn-sm btn-outline-danger">삭제</button>').on('click', function() { editing = r; deletePartner(); }))));
		});
		$('#chkAll').prop('checked', list.length > 0 && list.every(function(r) { return picked[r.PARTNER_SQ]; }));
		renderBulk();
	}

	// ── 목록에서 바로 고치기: 칸을 누르면 입력칸, Enter·밖을 누르면 저장, Esc 취소 ──
	function edCell(r, key, label) {
		return $('<td class="ed" tabindex="0">').attr('aria-label', label + ' 고치기').text(r[key] || '').on('click keydown', function(e) {
			if (e.type === 'keydown' && e.key !== 'Enter') return;
			var $td = $(this);
			if ($td.find('input').length) return;
			var old = r[key] || '', done = false;
			var $in = $('<input class="form-control form-control-sm">').attr('aria-label', label).val(old);
			if (key === 'BIZ_NO') $in.attr('placeholder', '000-00-00000');
			$td.empty().append($in);
			$in.focus().select().on('keydown', function(ev) {
				if (ev.key === 'Enter') { ev.preventDefault(); this.blur(); }
				else if (ev.key === 'Escape') { done = true; render(); }
			}).on('blur', function() {
				if (done) return;
				done = true;
				var v = $.trim(this.value);
				if (v === old) { render(); return; }
				if (key === 'PARTNER_NM' && !v) { bootbox.alert('상호는 비울 수 없습니다.'); render(); return; }
				var ch = {}; ch[key] = v;
				saveRow(r, ch);
			});
		});
	}

	// 세금계산서(홈택스빌) 발급에 필요한데 빈 칸. 매출처로 쓰는 거래처만 본다
	function taxMiss(r) {
		if (r.SALE_YN !== 'Y' || r.USE_YN === 'D') return [];
		var miss = [];
		if (String(r.BIZ_NO || '').replace(/\D/g, '').length !== 10) miss.push('사업자번호');
		[['CEO_NM', '대표자'], ['ADDR', '주소'], ['BIZ_TYPE', '업태'], ['BIZ_ITEM', '종목']].forEach(function(f) { if (!$.trim(r[f[0]] || '')) miss.push(f[1]); });
		if (!$.trim(r.TAX_EMAIL || r.MGR_EMAIL || '')) miss.push('세금계산서 메일');
		return miss;
	}

	function typePill(r, key, text, cls) {
		var on = r[key] === 'Y';
		return $('<span class="dp-pill pick-type" role="button" tabindex="0">').addClass(on ? cls : 'off').text(text).attr({ 'aria-pressed': on, title: text + '처 ' + (on ? '빼기' : '넣기') })
			.on('click keydown', function(e) {
				if (e.type === 'keydown' && e.key !== 'Enter' && e.key !== ' ') return;
				e.preventDefault();
				var ch = {}; ch[key] = on ? 'N' : 'Y';
				if ((key === 'SALE_YN' ? ch.SALE_YN : r.SALE_YN) !== 'Y' && (key === 'BUY_YN' ? ch.BUY_YN : r.BUY_YN) !== 'Y') { bootbox.alert('매출처·매입처 중 하나는 남겨 주세요.'); return; }
				saveRow(r, ch);
			});
	}

	/** 한 줄 저장: 등록 창과 같은 저장을 쓰되 그 줄 값 전체에 바꾼 칸만 얹어 보낸다(서류는 보내지 않아 그대로 남음) */
	function saveRow(r, ch) {
		var fd = new FormData(), v = $.extend({}, r, ch);
		BIZ.concat(MGR, BANK).forEach(function(f) { fd.append(f[0], v[f[0]] == null ? '' : v[f[0]]); });
		fd.append('PARTNER_SQ', r.PARTNER_SQ);
		fd.append('SALE_YN', v.SALE_YN); fd.append('BUY_YN', v.BUY_YN);
		fd.append('REMOVE', '');
		$.ajax({ url: '/admin/partner/savePartnerData.do', type: 'POST', data: fd, processData: false, contentType: false }).done(function(res) {
			if (res.error) { bootbox.alert(res.error); render(); return; }
			$.extend(r, ch);
			render();
		}).fail(function() { bootbox.alert('저장하지 못했습니다. 다시 시도해 주세요.'); render(); });
	}

	// ── 선택 삭제 ──
	function pickedRows() { return rows.filter(function(r) { return picked[r.PARTNER_SQ]; }); }
	function renderBulk() { var n = pickedRows().length; $('#bulk').prop('hidden', !n); $('#bulkCount').text(n + '개 선택'); }

	function deletePicked() {
		var list = pickedRows(), used = list.filter(function(r) { return Number(r.USE_CNT) > 0; }).length;
		if (!list.length) return;
		var msg = list.length + '개 거래처를 삭제할까요?' + (used ? ' 그중 투입 기록이 있는 ' + used + '개는 지난 기록에 이름이 남고 목록·새 입력에서만 빠집니다.' : '') + (list.length - used ? ' 기록이 없는 ' + (list.length - used) + '개는 되돌릴 수 없습니다.' : '');
		bootbox.confirm($('<div>').text(msg).html(), function(ok) {
			if (!ok) return;
			var fail = [];
			(function next(i) {
				if (i >= list.length) {
					picked = {};
					if (fail.length) bootbox.alert($('<div>').text('삭제하지 못한 거래처: ' + fail.join(', ')).html());
					else hrToast(list.length + '개 거래처를 삭제했습니다');
					load();
					return;
				}
				$.post('/admin/partner/deletePartnerData.do', { PARTNER_SQ: list[i].PARTNER_SQ }, function(res) { if (res.error) fail.push(list[i].PARTNER_NM); })
					.fail(function() { fail.push(list[i].PARTNER_NM); }).always(function() { next(i + 1); });
			})(0);
		});
	}

	// ── 투입 기록 팝업 ──
	function openDeploys(r) {
		$('#depTitle').text(r.PARTNER_NM + ' · 투입 기록 ' + r.USE_CNT + '건');
		var $b = $('#depBody').empty().append('<tr><td colspan="6" class="text-muted">불러오는 중입니다.</td></tr>');
		$('#depModal').modal('show');
		hrPost('/admin/partner/partnerDeployData.do', { PARTNER_SQ: r.PARTNER_SQ }, function(res) {
			var tn = hrCodeMap('HR_EMP_TYPE');
			$b.empty();
			if (!res.list.length) boEmpty($b, '투입 기록이 없습니다.');
			res.list.forEach(function(d) {
				$b.append($('<tr>').append($('<td class="text-nowrap">').text(d.STAFF_NM), $('<td class="text-nowrap">').text(tn[d.EMP_TYPE_CD] || d.EMP_TYPE_CD || ''),
					$('<td class="text-nowrap">').append(Number(d.SALE) ? '<span class="dp-pill rent">매출</span> ' : '', Number(d.BUY) ? '<span class="dp-pill warn">매입</span>' : ''),
					$('<td>').text(d.CLIENT_NM || ''), $('<td>').text(d.PRJ_NM || ''), $('<td class="text-nowrap">').text(d.START_DT + ' ~ ' + (d.END_DT || ''))));
			});
		});
	}

	function openForm(r) {
		editing = r;
		docs = {}; removes = {}; queue = []; qOpen = true;
		$('#partnerForm')[0].reset();
		$('#partnerForm .pt-auto').removeClass('pt-auto');
		$('.pt-tabs .badge').text('');
		hrFillForm('#partnerForm', BIZ.concat(MGR, BANK), r || { USE_YN: 'Y' });
		$('[name=PARTNER_SQ]').val(r ? r.PARTNER_SQ : '');
		$('#f_SALE_YN').prop('checked', !!r && r.SALE_YN === 'Y');
		$('#f_BUY_YN').prop('checked', !!r && r.BUY_YN === 'Y');
		$('#formTitle').text(r ? '거래처 수정' : '거래처 등록');
		$('#btnDelete').toggle(!!r);
		showPane('biz');
		renderQueue();
		renderChips();
		$('#formModal').modal('show');
	}

	function savePartner() {
		if (!$('#f_SALE_YN').prop('checked') && !$('#f_BUY_YN').prop('checked')) { showPane('biz'); bootbox.alert('매출처·매입처 중 하나 이상 골라 주세요.'); return; }
		if (busy || queue.some(function(q) { return q.state === 'wait'; })) { bootbox.alert('서류를 읽는 중입니다. 끝난 뒤 저장해 주세요.'); return; }
		var fd = new FormData($('#partnerForm')[0]);
		$.each(docs, function(k, f) { fd.append(k, f); });
		fd.append('REMOVE', Object.keys(removes).join(','));
		$.ajax({ url: '/admin/partner/savePartnerData.do', type: 'POST', data: fd, processData: false, contentType: false }).done(function(res) {
			if (res.error) { bootbox.alert(res.error); return; }
			$('#formModal').modal('hide');
			load();
			var v = { SALE_YN: $('#f_SALE_YN').prop('checked') ? 'Y' : 'N' };
			$('#partnerForm').serializeArray().forEach(function(x) { if (x.name !== 'SALE_YN') v[x.name] = x.value; });
			var miss = taxMiss(v);
			if (miss.length) bootbox.alert('저장했어요. 세금계산서 발급에 필요한 정보가 비어 있어요: ' + miss.join(', ') + '\n목록의 「⚠ 계산서 정보 부족」을 눌러 채울 수 있어요.');
		});
	}

	function deletePartner() {
		if (!editing) return;
		var used = Number(editing.USE_CNT) > 0;
		bootbox.confirm($('<div>').text(editing.PARTNER_NM + ' 을(를) 삭제할까요? ' + (used ? '투입 기록 ' + editing.USE_CNT + '건에는 이름이 그대로 남고, 목록과 새 입력에서만 빠집니다.' : '되돌릴 수 없습니다.')).html(), function(ok) {
			if (!ok) return;
			hrPost('/admin/partner/deletePartnerData.do', { PARTNER_SQ: editing.PARTNER_SQ }, function() { $('#formModal').modal('hide'); load(); });
		});
	}
	</script>
</body>
</html>
