<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_head.jspf"%>
<style>
	.eq-no { font-family: Consolas, monospace; font-size: 12px; white-space: nowrap; }
	.au-layout { display: grid; grid-template-columns: 170px minmax(0, 1fr); gap: 14px; align-items: start; }
	.au-round { display: flex; justify-content: space-between; gap: 6px; width: 100%; padding: 6px 10px; border: 1px solid rgba(17,17,17,.12); border-radius: 6px; background: #fff; font-size: 13px; margin-bottom: 6px; }
	.au-round.active { border-color: #0b6e8a; font-weight: 700; }
	.au-bar { height: 8px; background: #eef1f4; border-radius: 4px; overflow: hidden; }
	.au-bar i { display: block; height: 100%; background: #0b6e8a; }
	#body select { width: 96px; height: 26px; padding: 0 4px; font-size: 12px; }
	.au-tools { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; }
	[data-view][aria-pressed="true"] { background: #0b6e8a; border-color: #0b6e8a; color: #fff; }
	.au-bulk { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; background: #e3f6fb; border: 1px solid #9fd3e3; border-radius: 6px; padding: 6px 10px; margin: 6px 0; font-size: 13px; }
	.au-note { display: block; font-size: 11px; color: #555; max-width: 260px; white-space: normal; }
	.au-chk-col { width: 34px; text-align: center; }
	.au-link { background: none; border: 0; padding: 0; color: #0b6e8a; text-decoration: underline; }
	.au-who { font-size: 12px; white-space: nowrap; }
	@media (max-width: 768px) { .au-layout { grid-template-columns: 1fr; } }
	.m-back { display: none; } @media (max-width: 767px) { .m-back { display: inline-block; } }
	/* 보고서 문서(화면·인쇄 같은 모양, PDF 는 서버가 같은 모델로 그린다) */
	.rp-doc { border: 1px solid #d5dbe0; border-radius: 8px; padding: 22px 28px; background: #fff; max-width: 860px; margin: 10px auto 0; color: #222; }
	.rp-doc h2 { text-align: center; font-size: 20px; font-weight: 700; margin: 0 0 6px; letter-spacing: 1px; }
	.rp-meta { display: flex; flex-wrap: wrap; justify-content: center; gap: 4px 18px; font-size: 12px; color: #555; border-bottom: 2px solid #222; padding-bottom: 10px; margin-bottom: 14px; }
	.rp-cards { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; margin-bottom: 6px; }
	.rp-card { border: 1px solid #e1e6ea; border-radius: 8px; padding: 10px 12px; text-align: center; }
	.rp-card span { font-size: 12px; color: #666; } .rp-card b { display: block; font-size: 22px; margin-top: 2px; }
	.rp-card.bad b { color: #c2410c; }
	.rp-sec { font-weight: 700; font-size: 14px; margin: 16px 0 6px; border-left: 4px solid #0b6e8a; padding-left: 8px; }
	.rp-doc table { border-collapse: collapse; width: 100%; font-size: 12.5px; }
	.rp-doc th, .rp-doc td { border: 1px solid #d5dbe0; padding: 5px 8px; text-align: center; }
	.rp-doc th { background: #f3f6f8; } .rp-doc tr.sum td { background: #f3f6f8; font-weight: 700; }
	.rp-doc td.l { text-align: left; } .rp-doc .bad { color: #b91c1c; font-weight: 700; } .rp-doc .muted { color: #888; }
	.rp-foot { font-size: 12px; color: #666; margin-top: 10px; }
	@media (max-width: 767px) { .rp-cards { grid-template-columns: repeat(2, 1fr); } .rp-doc { padding: 14px; } }
	@media print {
		body * { visibility: hidden; }
		#repDoc, #repDoc * { visibility: visible; }
		#repDoc { position: absolute; left: 0; top: 0; width: 100%; max-width: none; border: 0; margin: 0; }
	}
</style>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_open.jspf"%>
				<div class="card-header d-flex align-items-center">
					<h3 class="card-title bTitle"><b>전수조사</b></h3>
					<div class="bo-actions">
						<button type="button" class="btn btn-sm btn-outline-secondary ms-gear" onclick="mailSender.open('전수조사', ['EQP_AUDIT']);">⚙ 보내는 메일 설정</button>
						<label for="newYm" class="sr-only">조사 월</label>
						<%-- 새 회차를 만들 달(목록을 거르는 달이 아니라 월별 화면으로 보지 않는다) --%>
						<input type="month" id="newYm" class="form-control form-control-sm" style="width:160px;" data-notmonth>
						<button type="button" class="btn btn-sm btn-primary" onclick="createRound();"><i class="fas fa-plus"></i> 새 회차</button>
					</div>
				</div>

				<div class="card-body">
					<div class="au-layout">
						<div id="rounds" role="group" aria-label="조사 회차"></div>
						<div class="cal-panel">
							<div class="cal-panel-head">
								<button type="button" class="btn btn-sm btn-light m-back" onclick="document.getElementById('rounds').scrollIntoView({ behavior: 'smooth' });">← 목록</button>
								<span id="title">회차를 골라 주세요</span>
								<span class="au-tools">
									<button type="button" class="btn btn-sm btn-outline-secondary" onclick="downloadXl();">엑셀 내려받기</button>
									<button type="button" class="btn btn-sm btn-primary au-open" id="btnMail" onclick="sendMail(false);" hidden><i class="fas fa-envelope"></i> 메일 보내기</button>
									<button type="button" class="btn btn-sm btn-outline-primary au-open" id="btnRemind" onclick="sendMail(true);" hidden><i class="fas fa-envelope"></i> 미제출자 다시 보내기</button>
									<button type="button" class="btn btn-sm btn-outline-secondary au-open" id="btnTest" onclick="sendTest();" hidden><i class="fas fa-envelope"></i> 나에게 시험 보내기</button>
									<button type="button" class="btn btn-sm btn-primary" id="btnClose" onclick="closeRound();" hidden>회차 마감</button>
								</span>
							</div>
							<%-- 검색필터 한 영역(bo-flt, 공통): 응답상태 칩·검색·보기 한 줄 --%>
							<div class="bo-flt mx-3 mt-2">
								<div class="flt-row">
									<div class="flt-chk" id="auChks" role="group" aria-label="응답상태로 거르기"></div>
									<input type="search" id="q" class="form-control form-control-sm flt-q" placeholder="이름·장비번호 검색" aria-label="이름·장비번호 검색">
									<div class="flt-tool">
										<span class="btn-group btn-group-sm" role="group" aria-label="보기">
											<button type="button" class="btn btn-outline-secondary" data-view="person" aria-pressed="true">사람별</button>
											<button type="button" class="btn btn-outline-secondary" data-view="equipment" aria-pressed="false">장비별</button>
											<button type="button" class="btn btn-outline-secondary" data-view="report" aria-pressed="false">보고서</button>
										</span>
									</div>
								</div>
							</div>
							<div class="px-3"><div class="au-bar" role="img" id="barWrap" aria-label="진행률"><i id="bar" style="width:0"></i></div><div class="small text-muted my-1" id="summary"></div>
								<div class="au-bulk" id="bulk" hidden role="group" aria-label="선택한 장비 결과 바꾸기">
									<b id="bulkCnt"></b>
									<span>응답상태를</span>
									<button type="button" class="btn btn-sm btn-outline-primary" data-result="OK">확인</button>
									<button type="button" class="btn btn-sm btn-outline-danger" data-result="BAD">이상</button>
									<button type="button" class="btn btn-sm btn-outline-dark" data-result="LOST">분실</button>
									<button type="button" class="btn btn-sm btn-outline-secondary" data-result="NONE">미응답</button>
									<span>으로</span>
									<button type="button" class="btn btn-sm btn-link ml-auto" id="bulkClear">선택 해제</button>
								</div>
							</div>
							<%-- 보고서 보기: 결과(수량)와 특이사항을 나눠 보이고, 보고 글 복사·PDF 받기 --%>
							<div class="px-3" id="report" hidden>
								<div class="d-flex flex-wrap my-2" style="gap:6px;">
									<button type="button" class="btn btn-sm btn-primary" onclick="copyReport();"><i class="fas fa-copy"></i> 요약 복사</button>
									<button type="button" class="btn btn-sm btn-outline-secondary" onclick="reportPdf();"><i class="fas fa-file-pdf"></i> PDF 받기</button>
									<button type="button" class="btn btn-sm btn-outline-secondary" onclick="window.print();"><i class="fas fa-print"></i> 인쇄</button>
									<span class="small text-muted align-self-center">요약 복사는 메신저에 붙여 넣을 보고 글을 복사합니다.</span>
								</div>
								<div class="rp-doc" id="repDoc"></div>
							</div>
							<div class="table-responsive px-3" id="tableWrap">
								<table class="table table-sm cal-table mb-0">
									<thead><tr><th class="au-chk-col" id="chkHead"><input type="checkbox" id="chkAll" aria-label="보이는 장비 모두 선택"></th><th>사용자·위치</th><th>장비번호</th><th>구분</th><th>모델</th><th>응답상태</th><th>확인자</th><th>메모</th></tr></thead>
									<tbody id="body"></tbody>
								</table>
							</div>
							<div class="small text-muted px-3 py-2">대여자는 「메일 보내기」로 받은 본인 링크(로그인 없이)나 홈페이지 내 장비에서 응답합니다. 메일 주소가 없는 사람과 보관 장비는 담당자가 수기로 확인해 입력합니다.</div>
						</div>
					</div>
				</div>
			<%@ include file="/WEB-INF/jsp/bo/boinclude/page_close.jspf"%>

	<%@ include file="/WEB-INF/jsp/bo/boinclude/page_script.jspf"%>
	<%@ include file="/WEB-INF/jsp/bo/boinclude/include_mail_sender.jspf"%>

	<script>
	var TYPE = hrCodeMap('EQP_TYPE');
	var RESULT = { NONE: '미응답', OK: '확인', BAD: '이상', LOST: '분실' };
	var rounds = [], current = null, rows = [], view = 'person', picked = {}, shown = { OK: true, NONE: true, BAD: true, LOST: true };
	// 전수조사 권한만 있어도 열리는 주소(/admin/equipment/*udit*)로 장비대장과 같은 장비 메모를 쓴다
	var MEMO_API = hrMemoApi('/admin/equipment/', 'audit');

	$(function() {
		$('#newYm').val(moment().format('YYYY-MM'));
		$('[data-view]').on('click', function() { view = $(this).data('view'); render(); });
		$('#q').on('input', render);
		$('#chkAll').on('change', function() { var on = this.checked; visible().forEach(function(r) { if (on) picked[r.EQP_SQ] = true; else delete picked[r.EQP_SQ]; }); render(); });
		$('#body').on('change', '.au-chk', function() { if (this.checked) picked[this.value] = true; else delete picked[this.value]; paintBulk(); });
		$('#bulk [data-result]').on('click', function() { saveMany($(this).data('result')); });
		$('#bulkClear').on('click', function() { picked = {}; render(); });
		loadRounds();
	});

	/** 응답상태 탭·검색을 거친 지금 보이는 행 */
	function visible() {
		var q = $.trim($('#q').val()).toLowerCase();
		return rows.filter(function(r) {
			return shown[r.RESULT_CD] && (!q || [r.HOLDER_NM, r.EQP_NO, r.DEPT_NM, r.MODEL_NM].join(' ').toLowerCase().indexOf(q) >= 0);
		});
	}

	function pickedSqs() {
		return visible().filter(function(r) { return picked[r.EQP_SQ]; }).map(function(r) { return r.EQP_SQ; });
	}

	function paintBulk() {
		var open = current && current.STATUS_CD === 'OPEN', n = pickedSqs().length, vis = visible().length;
		$('#bulk').prop('hidden', !open || !n);
		$('#bulkCnt').text('선택 ' + n + '대');
		$('#chkAll').prop('checked', !!vis && n === vis).prop('indeterminate', n > 0 && n < vis);
	}

	function saveMany(result) {
		var sqs = pickedSqs();
		if (!sqs.length) return;
		$('#bulk button').prop('disabled', true);
		var done = function() { $('#bulk button').prop('disabled', false); };
		hrPost('/admin/equipment/saveAuditResultsData.do', $.param({ AUDIT_SQ: current.AUDIT_SQ, RESULT_CD: result, EQP_SQ: sqs }, true), function(res) {
			done();
			picked = {};
			hrToast(res.result + '대를 ' + RESULT[result] + '(으)로 바꿨습니다');
			loadDetail();
		}, done);
	}

	function hrToast(msg) {
		var $t = $('#auToast');
		if (!$t.length) $t = $('<div id="auToast" role="status" aria-live="polite" style="position:fixed;right:18px;bottom:18px;z-index:2000;background:#222;color:#fff;font-size:13px;padding:8px 14px;border-radius:6px;display:none;">').appendTo('body');
		$t.text(msg).stop(true, true).fadeIn(100).delay(1500).fadeOut(300);
	}

	function loadRounds(pick) {
		hrPost('/admin/equipment/auditListData.do', {}, function(res) {
			rounds = res.result || [];
			var $r = $('#rounds').empty();
			if (!rounds.length) $r.append('<div class="small text-muted">회차가 없습니다.</div>');
			var want = pick || (current && current.AUDIT_SQ) || (rounds[0] && rounds[0].AUDIT_SQ);
			rounds.forEach(function(x) {
				$r.append($('<button type="button" class="au-round">').toggleClass('active', x.AUDIT_SQ === want).attr('aria-pressed', x.AUDIT_SQ === want).append($('<span>').text(x.AUDIT_YM)).append($('<span class="eq-pill">').toggleClass('warn', x.STATUS_CD === 'OPEN').text(x.STATUS_CD === 'OPEN' ? '진행' : '마감'))
					.on('click', function() { loadRounds(x.AUDIT_SQ); if (matchMedia('(max-width: 767px)').matches) $('#title').closest('.cal-panel')[0].scrollIntoView({ behavior: 'smooth' }); }));
			});
			current = rounds.filter(function(x) { return x.AUDIT_SQ === want; })[0] || null;
			if (current) loadDetail();
		});
	}

	function loadDetail() {
		hrPost('/admin/equipment/auditDetailData.do', { AUDIT_SQ: current.AUDIT_SQ }, function(res) { rows = res.result || []; render(); });
	}

	function createRound() {
		var ym = $('#newYm').val();
		bootbox.confirm(ym + ' 회차를 만들까요? 지금의 대여 현황으로 조사 대상을 만듭니다.', function(ok) {
			if (ok) hrPost('/admin/equipment/createAuditData.do', { AUDIT_YM: ym }, function(res) { loadRounds(res.result); });
		});
	}

	function closeRound() {
		var none = rows.filter(function(r) { return r.RESULT_CD === 'NONE'; }).length;
		bootbox.confirm((none ? '미응답 ' + none + '대가 남아 있습니다. ' : '') + current.AUDIT_YM + ' 회차를 마감할까요? 마감하면 고칠 수 없습니다.', function(ok) {
			if (ok) hrPost('/admin/equipment/closeAuditData.do', { AUDIT_SQ: current.AUDIT_SQ }, function() { loadRounds(current.AUDIT_SQ); });
		});
	}

	/** 메일 링크를 받을 대여자(직원카드가 있는 사람) 별 발송·제출 */
	function people() {
		var p = {};
		rows.forEach(function(r) { if (r.STAFF_SQ) p[r.STAFF_SQ] = r; });
		return Object.keys(p).map(function(k) { return p[k]; });
	}

	function sendMail(again) {
		var list = people().filter(function(r) { return r.HAS_MAIL === 'Y' && !r.SUBMIT_DT && (again || !r.SEND_DT); });
		if (!list.length) { bootbox.alert(again ? '제출하지 않은 사람 중 메일을 보낼 사람이 없습니다.' : '아직 메일을 받지 않은 사람이 없습니다. 「미제출자 다시 보내기」를 써 주세요.'); return; }
		// 받는 사람(이름 · 주소)을 보여 주고 확인받는다
		var $to = $('<ol class="small mb-0 pl-4" style="max-height:260px;overflow:auto">').append(list.map(function(r) { return $('<li>').text(r.HOLDER_NM + ' · ' + r.MAIL_ADDR); }));
		var $msg = $('<div>').append($('<p class="mb-2">').text(list.length + '명에게 ' + current.AUDIT_YM + ' 전수조사 메일을 ' + (again ? '다시 ' : '') + '보낼까요?' + (again ? ' 새 링크로 보내 예전 메일의 링크는 끝납니다.' : '')))
			.append($('<b class="small">').text('받는 사람')).append($to);
		bootbox.confirm({ title: again ? '미제출자 다시 보내기' : '메일 보내기', message: $msg, locale: 'ko' }, function(ok) {
			if (!ok) return;
			$('.au-open').prop('disabled', true);
			var done = function() { $('.au-open').prop('disabled', false); };
			hrPost('/admin/equipment/sendAuditMailData.do', { AUDIT_SQ: current.AUDIT_SQ, AGAIN: again ? 'Y' : 'N' }, function(res) {
				done();
				var r = res.result || {}, fail = r.FAIL || [];
				var $m = $('<div>').append($('<p>').text(r.SENT + '명에게 보냈습니다.'));
				if (fail.length) $m.append($('<p class="text-danger mb-1">').text('못 보낸 사람 ' + fail.length + '명')).append($('<ul class="small mb-0">').append(fail.map(function(f) { return $('<li>').text(f); })));
				bootbox.alert({ message: $m });
				loadDetail();
			}, done);
		});
	}

	/** 고른 대여자에게 갈 메일을 내 메일로 [테스트]. 시험 링크는 제출해도 저장되지 않는다 */
	function sendTest() {
		var cnt = {};
		rows.forEach(function(r) { if (r.STAFF_SQ) cnt[r.STAFF_SQ] = (cnt[r.STAFF_SQ] || 0) + 1; });
		var ps = people();
		if (!ps.length) { bootbox.alert('이 회차에 대여자가 없습니다.'); return; }
		hrPost('/admin/equipment/auditTestMailData.do', {}, function(res) { pickTest(ps, cnt, res.result); });
	}

	function pickTest(ps, cnt, me) {
		bootbox.prompt({
			title: '나에게 시험 보내기',
			message: $('<div class="mb-2">').append($('<div>').append('받는 사람: ', $('<b>').text(me)))
				.append($('<div class="small text-muted">').text('고른 사람에게 갈 메일을 위 주소로 [테스트] 보냅니다. 시험 링크는 하루 동안 열리고, 제출해도 저장되지 않습니다.'))
				.append($('<div class="mt-2">').text('누구에게 가는 메일을 시험할까요?')),
			inputType: 'select', locale: 'ko',
			inputOptions: ps.map(function(r) { return { text: r.HOLDER_NM + ' · ' + cnt[r.STAFF_SQ] + '대 · 원래 받는 곳 ' + (r.MAIL_ADDR || '메일 없음'), value: String(r.STAFF_SQ) }; }),
			callback: function(sq) {
				if (!sq) return;
				$('.au-open').prop('disabled', true);
				var done = function() { $('.au-open').prop('disabled', false); };
				hrPost('/admin/equipment/sendAuditTestData.do', { AUDIT_SQ: current.AUDIT_SQ, STAFF_SQ: sq }, function(res) { done(); bootbox.alert($('<div>').text(res.result + ' 로 시험 메일을 보냈습니다.').html()); }, done); // jQuery 를 바로 넘기면 옵션으로 읽혀 오류가 나고 처리 중 표시가 남는다
			}
		});
	}

	/** 사람 칸 옆: 메일 발송·제출 상태 */
	function mailPill(r) {
		if (!r.STAFF_SQ) return null;
		if (r.SUBMIT_DT) return $('<span class="eq-pill">').text('제출 ' + r.SUBMIT_DT);
		if (r.SEND_DT) return $('<span class="eq-pill warn">').text('미제출 · 메일 ' + r.SEND_DT + (r.SEND_CNT > 1 ? ' (' + r.SEND_CNT + '번)' : ''));
		if (r.HAS_MAIL === 'N') return $('<span class="eq-pill warn">').text('메일 주소 없음');
		return null;
	}

	function render() {
		if (!current) return;
		var open = current.STATUS_CD === 'OPEN', n = { NONE: 0, OK: 0, BAD: 0, LOST: 0 };
		rows.forEach(function(r) { n[r.RESULT_CD]++; });
		var done = rows.length ? Math.round((rows.length - n.NONE) * 100 / rows.length) : 0;
		var ps = people(), sub = ps.filter(function(r) { return r.SUBMIT_DT; }).length, noMail = ps.filter(function(r) { return r.HAS_MAIL === 'N'; }).length;
		$('#title').text(current.AUDIT_YM + ' 전수조사');
		$('#summary').text('대상 ' + rows.length + '대 · 확인 ' + n.OK + ' · 이상 ' + n.BAD + ' · 분실 ' + n.LOST + ' · 미응답 ' + n.NONE + ' · 제출 ' + sub + ' / ' + ps.length + '명' + (noMail ? ' · 메일 주소 없음 ' + noMail + '명' : ''));
		$('#bar').css('width', done + '%');
		$('#barWrap').attr('aria-label', '진행률 ' + done + '퍼센트');
		$('#btnClose, .au-open').prop('hidden', !open);
		// 응답상태 칩(공통): 여러 개를 함께 켜고, 끌어서 순서를 바꾸면 장비별 보기가 그 순서로 묶인다
		boChips('#auChks', [{ k: 'OK', name: '확인', n: n.OK }, { k: 'NONE', name: '미응답', n: n.NONE }, { k: 'BAD', name: '이상', n: n.BAD }, { k: 'LOST', name: '분실', n: n.LOST }], shown, render);
		$('[data-view]').each(function() { $(this).attr('aria-pressed', $(this).data('view') === view); });
		$('#report').prop('hidden', view !== 'report');
		$('#tableWrap').prop('hidden', view === 'report');
		if (view === 'report') { $('#bulk').prop('hidden', true); renderReport(); return; }
		$('#chkHead').toggle(open);
		var list = visible(), byPerson = view === 'person';
		// 응답상태 칩 순서대로 묶는다. 장비별은 줄마다, 사람별은 그 사람 장비 중 가장 앞 칩 기준으로 사람째(사람 안 장비 순서는 그대로)
		var rk = function(r) { return boChipRank('#auChks', r.RESULT_CD); };
		if (!byPerson) list = list.slice().sort(function(a, b) { return rk(a) - rk(b) || a.EQP_NO.localeCompare(b.EQP_NO); });
		else {
			var best = {}, at = {};
			list.forEach(function(r, i) { var k = r.HOLDER_NM || '보관 장비'; best[k] = Math.min(best[k] === undefined ? 99 : best[k], rk(r)); if (at[k] === undefined) at[k] = i; });
			list = list.map(function(r, i) { return { r: r, i: i }; }).sort(function(a, b) { var x = a.r.HOLDER_NM || '보관 장비', y = b.r.HOLDER_NM || '보관 장비'; return best[x] - best[y] || at[x] - at[y] || a.i - b.i; }).map(function(o) { return o.r; });
		}
		var $b = $('#body').empty(), last = null;
		if (!list.length) boEmpty($b, '해당하는 장비가 없습니다.');
		list.forEach(function(r) {
			var key = r.HOLDER_NM || '보관 장비', $who = $('<td>');
			if (!byPerson || key !== last) {
				// 직원이면 이름을 눌러 인사카드를 새 탭에서 연다. 게스트·보관 장비는 글자만
				$who.append(r.STAFF_SQ ? $('<a target="_blank" rel="noopener" class="au-link font-weight-bold">').attr({ href: '/admin/staff/openStaffList.do?STAFF_SQ=' + r.STAFF_SQ, title: '인사카드 열기' }).text(key) : $('<b>').text(key));
				if (r.DEPT_NM) $who.append($('<span class="small text-muted">').text(' ' + r.DEPT_NM));
				// 메일이 있으면 계정 없는 사람도 링크로 응답한다. 수기 확인은 메일도 계정도 없는 대여자만
				if (r.STATUS_CD === 'RENT' && r.GUEST_YN === 'Y' && r.HAS_MAIL !== 'Y') $who.append(' <span class="eq-pill warn">수기 확인</span>');
				var pill = mailPill(r);
				if (pill) $who.append(' ', pill);
			}
			last = key;
			var $chk = open ? $('<td class="au-chk-col">').append($('<input type="checkbox" class="au-chk">').val(r.EQP_SQ).prop('checked', !!picked[r.EQP_SQ]).attr('aria-label', r.EQP_NO + ' 선택')) : null;
			$b.append($('<tr>').append($chk).append($who).append($('<td class="eq-no">').append($('<a target="_blank" rel="noopener" class="au-link">').attr({ href: '/admin/equipment/openEquipmentList.do?EQP_SQ=' + r.EQP_SQ, title: '장비카드 열기' }).text(r.EQP_NO))).append($('<td>').text(TYPE[r.TYPE_CD] || r.TYPE_CD)).append($('<td>').text(r.MODEL_NM || ''))
				.append($('<td>').append(resultControl(r, open))).append($('<td class="au-who">').text(checker(r)))
				.append($('<td>').append(memoCell(r))));
		});
		paintBulk();
	}

	/** 보고서: 월 장비 전수조사 보고 양식(총 수량 → 보관중 위치별 정상·고장 → 대여수량 → 특이사항). 수량은 모니터·노트북만 */
	function report() {
		var KINDS = [['MT', '모니터'], ['NB', '노트북']], short = function(no) { return String(no).replace(/^ESTSW[-_]EQPMNT[-_]/, ''); };
		var ym = current.AUDIT_YM.split('-'), cnt = function(list, t) { return list.filter(function(r) { return r.TYPE_CD === t; }).length; };
		var stock = rows.filter(function(r) { return r.STOCK_YN === 'Y'; }), rent = rows.filter(function(r) { return r.STOCK_YN !== 'Y'; });
		var L = ['[' + ym[0] + '년 ' + Number(ym[1]) + '월 장비 전수조사 보고]', ''];
		KINDS.forEach(function(k) { L.push(k[1] + ' 총 수량 : ' + cnt(rows, k[0]) + '개'); });
		L.push('', '1. 보관중');
		// 위치는 「장비실(고장품)」처럼 괄호를 떼고 묶는다. 괄호에 고장이 있거나 이번 결과가 이상이면 고장
		var locs = {};
		stock.forEach(function(r) { var b = String(r.HOLDER_NM).replace(/\s*\(.*\)\s*$/, ''); (locs[b] = locs[b] || []).push(r); });
		var order = Object.keys(locs).sort(function(a, b) { var p = function(x) { return x === '장비실' ? 0 : x === '교육실' ? 1 : 2; }; return p(a) - p(b) || a.localeCompare(b); });
		var no = 0, tbl = []; // tbl: 보고서 표 [{ loc, v: [모니터 정상, 모니터 고장, 노트북 정상, 노트북 고장] }]
		order.forEach(function(loc) {
			var lines = [], v = [];
			KINDS.forEach(function(k) {
				var list = locs[loc].filter(function(r) { return r.TYPE_CD === k[0]; }), bad = list.filter(function(r) { return /고장/.test(r.HOLDER_NM) || r.RESULT_CD === 'BAD'; }).length;
				if (list.length - bad) lines.push('- 정상 ' + k[1] + ' ' + (list.length - bad));
				if (bad) lines.push('- 고장 ' + k[1] + ' ' + bad);
				v.push(list.length - bad, bad);
			});
			if (lines.length) { L.push('1.' + (++no) + '. ' + loc + ' 잔여수량'); L.push.apply(L, lines); tbl.push({ loc: loc, v: v }); }
		});
		if (!no) L.push('- 없음');
		L.push('', '2. 대여수량', '- ' + KINDS.map(function(k) { return k[1] + ' ' + cnt(rent, k[0]); }).join(', '));
		var result = L.join('\n');
		// 특이사항: 이상·분실, 그리고 본인이 남긴 응답 메모
		var issue = function(list) { return list.filter(function(r) { return r.RESULT_CD === 'BAD' || r.RESULT_CD === 'LOST' || (r.RESPONSE_CD === 'SELF' && r.NOTE); }); };
		var line = function(r) { return short(r.EQP_NO) + ' ' + (TYPE[r.TYPE_CD] || r.TYPE_CD) + '(' + (r.HOLDER_NM || '') + ') ' + RESULT[r.RESULT_CD] + (r.NOTE ? ' - ' + r.NOTE : ''); };
		var is = { stock: issue(stock), rent: issue(rent) }, none = rows.filter(function(r) { return r.RESULT_CD === 'NONE'; }).length;
		var T = ['', '3. 장비 특이사항 :'];
		[['stock', '보관중'], ['rent', '대여중']].forEach(function(g) {
			if (!is[g[0]].length) T.push('- ' + g[1] + ' : 한달간 특이사항 없음');
			else { T.push('- ' + g[1] + ' :'); is[g[0]].forEach(function(r) { T.push('  · ' + line(r)); }); }
		});
		if (none) T.push('※ 미응답 ' + none + '대' + (current.STATUS_CD === 'OPEN' ? '(진행 중)' : ''));
		return { title: L[0].replace(/[\[\]]/g, ''), issues: is, none: none, tbl: tbl, short: short,
			tot: KINDS.map(function(k) { return cnt(rows, k[0]); }), rent: KINDS.map(function(k) { return cnt(rent, k[0]); }), stockN: KINDS.reduce(function(s, k) { return s + cnt(stock, k[0]); }, 0),
			text: result + '\n' + T.join('\n') };
	}

	/** 보고서 문서 모델: 화면·인쇄·PDF 가 같은 모델을 그린다. 칸은 글자 또는 { t, bad } */
	function reportModel() {
		var rp = report(), checks = rows.map(function(r) { return (r.CHECK_DT || '').substring(0, 10); }).filter(Boolean).sort();
		var bad = function(n) { return n ? { t: String(n), bad: true } : '0'; };
		var sum = [0, 0, 0, 0];
		var stockRows = rp.tbl.map(function(x) { x.v.forEach(function(n, i) { sum[i] += n; }); return [x.loc, String(x.v[0]), bad(x.v[1]), String(x.v[2]), bad(x.v[3]), String(x.v.reduce(function(a, b) { return a + b; }, 0))]; });
		if (stockRows.length) stockRows.push({ sum: true, cells: ['합계', String(sum[0]), bad(sum[1]), String(sum[2]), bad(sum[3]), String(sum.reduce(function(a, b) { return a + b; }, 0))] });
		var issueRows = [];
		[['stock', '보관중'], ['rent', '대여중']].forEach(function(g) {
			var list = rp.issues[g[0]];
			if (!list.length) issueRows.push([g[1], '-', '-', '-', { t: '한 달간 특이사항 없음', muted: true }]);
			list.forEach(function(r) { issueRows.push([g[1], rp.short(r.EQP_NO) + ' ' + (TYPE[r.TYPE_CD] || ''), r.HOLDER_NM || '', r.RESULT_CD === 'OK' ? '확인' : { t: RESULT[r.RESULT_CD], bad: true }, r.NOTE || '']); });
		});
		var badN = rows.filter(function(r) { return r.RESULT_CD === 'BAD' || r.RESULT_CD === 'LOST'; }).length;
		var foot = ['※ 수량은 이 회차 조사 대상 기준입니다(영구 대여 등 조사 제외 장비 빼고, 모니터·노트북만).'];
		if (rp.none) foot.push('※ 미응답 ' + rp.none + '대' + (current.STATUS_CD === 'OPEN' ? '(진행 중)' : ''));
		return {
			title: rp.title,
			meta: ['조사 대상 ' + rows.length + '대', checks.length ? '확인 ' + checks[0] + (checks[0] !== checks[checks.length - 1] ? ' ~ ' + checks[checks.length - 1] : '') : '확인 전', current.CLOSE_DT ? '마감 ' + current.CLOSE_DT : '진행 중'],
			cards: [['모니터', String(rp.tot[0])], ['노트북', String(rp.tot[1])], ['대여 / 보관', (rp.rent[0] + rp.rent[1]) + ' / ' + rp.stockN], ['이상 · 분실', String(badN), badN > 0]],
			sections: [
				{ title: '1. 보관 현황', head: ['위치', '모니터 정상', '모니터 고장', '노트북 정상', '노트북 고장', '계'], rows: stockRows.length ? stockRows : [['보관 장비 없음', '-', '-', '-', '-', '0']], left: [0] },
				{ title: '2. 대여 현황', head: ['구분', '모니터', '노트북', '계'], rows: [['대여', String(rp.rent[0]), String(rp.rent[1]), String(rp.rent[0] + rp.rent[1])]], left: [] },
				{ title: '3. 장비 특이사항', head: ['구분', '장비', '사용자·위치', '결과', '내용'], rows: issueRows, left: [4], widths: [1, 1.4, 1.4, 0.8, 3] }
			],
			foot: foot
		};
	}

	function renderReport() {
		var m = reportModel(), $d = $('#repDoc').empty();
		var cell = function(tag, c, left) { var o = typeof c === 'object' ? c : { t: c }; return $('<' + tag + '>').text(o.t).toggleClass('l', !!left).toggleClass('bad', !!o.bad).toggleClass('muted', !!o.muted); };
		$d.append($('<h2>').text(m.title)).append($('<div class="rp-meta">').append(m.meta.map(function(t) { return $('<span>').text(t); })));
		$d.append($('<div class="rp-cards">').append(m.cards.map(function(c) { return $('<div class="rp-card">').toggleClass('bad', !!c[2]).append($('<span>').text(c[0]), $('<b>').text(c[1])); })));
		m.sections.forEach(function(s) {
			var $t = $('<table>').append($('<tr>').append(s.head.map(function(h) { return $('<th>').text(h); })));
			s.rows.forEach(function(r) { var cs = r.cells || r; $t.append($('<tr>').toggleClass('sum', !!r.sum).append(cs.map(function(c, i) { return cell('td', c, s.left.indexOf(i) >= 0); }))); });
			$d.append($('<div class="rp-sec">').text(s.title), $t);
		});
		$d.append($('<div class="rp-foot">').append(m.foot.map(function(t) { return $('<div>').text(t); })));
	}

	function copyReport() {
		var text = report().text, ok = function() { hrToast('보고 요약을 복사했습니다'); };
		if (navigator.clipboard && window.isSecureContext) { navigator.clipboard.writeText(text).then(ok); return; }
		var $t = $('<textarea style="position:fixed;left:-9999px">').val(text).appendTo('body');
		$t[0].select(); document.execCommand('copy'); $t.remove(); ok();
	}

	function reportPdf() {
		var rp = reportModel(), fd = new FormData();
		fd.append('TITLE', rp.title); fd.append('MODEL', JSON.stringify(rp));
		fetch('/admin/equipment/auditReportPdf.do', { method: 'POST', body: fd, credentials: 'same-origin' }).then(function(r) {
			// 로그인이 풀리면 로그인 화면(HTML)이 오므로 PDF 인지 확인한다
			if (!r.ok || (r.headers.get('Content-Type') || '').indexOf('pdf') < 0) throw new Error();
			return r.blob();
		}).then(function(b) {
			var a = document.createElement('a');
			a.href = URL.createObjectURL(b); a.download = rp.title + '.pdf';
			document.body.appendChild(a); a.click(); a.remove();
			setTimeout(function() { URL.revokeObjectURL(a.href); }, 1000);
		}).catch(function() { bootbox.alert('PDF 를 만들지 못했습니다. 다시 로그인한 뒤 해 주세요.'); });
	}

	function resultControl(r, open) {
		if (!open) return document.createTextNode(RESULT[r.RESULT_CD]);
		var $s = $('<select class="form-control form-control-sm">').attr('aria-label', r.EQP_NO + ' 결과');
		$.each(RESULT, function(k, v) { $s.append($('<option>').val(k).text(v)); });
		return $s.val(r.RESULT_CD).on('change', function() { save(r, this.value, r.NOTE || ''); });
	}

	/** 확인자: 본인 응답이면 대여자명, 담당자 입력이면 담당자명. 뒤에 연월일시 */
	function checker(r) {
		return r.RESPONSE_CD ? (r.CHECKER_NM || '') + '(' + (r.CHECK_DT || '') + ')' : '';
	}

	function save(r, result, note) {
		hrPost('/admin/equipment/saveAuditResultData.do', { AUDIT_SQ: current.AUDIT_SQ, EQP_SQ: r.EQP_SQ, RESULT_CD: result, NOTE: note }, loadDetail, loadDetail);
	}

	/** 다른 목록과 같은 공통 메모(💬 건수 → 메모 창). 직원이 내 장비에서 응답하며 남긴 글은 아래에 그대로 보인다 */
	function memoCell(r) {
		var $c = $('<div>').append(hrMemoBtn(MEMO_API, r.EQP_SQ, r.MEMO_CNT, r.EQP_NO, loadDetail));
		if (r.NOTE) $c.append($('<span class="au-note">').text('응답 메모: ' + r.NOTE));
		return $c;
	}

	/** 공통 엑셀(xlDrive.grid): 1 조사 목록(보관·대여 묶음, 결과 색) 2 요약(보관 위치별·대여, 소계·합계) */
	function downloadXl() {
		if (!current) return;
		var rp = report(), m = reportModel(), LOOK = { BAD: { bg: '#fde2e2', fg: '#b91c1c', b: true }, LOST: { bg: '#fde2e2', fg: '#b91c1c', b: true }, NONE: { fg: '#b45309' } };
		var list = [];
		[['Y', '보관중'], ['N', '대여중']].forEach(function(g) {
			var rs = rows.filter(function(r) { return (r.STOCK_YN === 'Y' ? 'Y' : 'N') === g[0]; })
				.sort(function(a, b) { return String(a.HOLDER_NM || '').localeCompare(String(b.HOLDER_NM || '')) || String(a.EQP_NO).localeCompare(String(b.EQP_NO)); });
			if (!rs.length) return;
			list.push({ grp: g[1] + ' ' + rs.length + '대' });
			rs.forEach(function(r) {
				var lk = LOOK[r.RESULT_CD];
				list.push([r.HOLDER_NM || '', r.EQP_NO, TYPE[r.TYPE_CD] || '', r.MODEL_NM || '', lk ? $.extend({ v: RESULT[r.RESULT_CD] }, lk) : RESULT[r.RESULT_CD],
					r.RESPONSE_CD ? r.CHECKER_NM || '' : '', (r.CHECK_DT || '').substring(0, 16), r.NOTE || '', Number(r.MEMO_CNT) || 0]);
			});
		});
		var red = function(n) { return n ? { v: n, fg: '#b91c1c', b: true } : 0; };
		var sum = [];
		rp.tbl.forEach(function(x) { sum.push(['보관', x.loc, x.v[0], red(x.v[1]), x.v[2], red(x.v[3]), x.v[0] + x.v[1] + x.v[2] + x.v[3]]); });
		if (sum.length) { sum.unshift({ grp: '보관 현황' }); sum.push({ sub: '보관 소계' }); }
		sum.push({ grp: '대여 현황' }, ['대여', '대여 중', rp.rent[0], '', rp.rent[1], '', rp.rent[0] + rp.rent[1]], { sub: '대여 소계' });
		xlDrive.grid([
			{ name: '조사 목록', title: m.title + '  (' + m.meta.join(' · ') + ')', head: ['사용자·위치', '장비번호', '구분', '모델', '결과', '확인자', '확인일시', '응답 메모', '장비 메모'], rows: list, freeze: 2 },
			{ name: '요약', title: m.title + '  ' + m.cards.map(function(c) { return c[0] + ' ' + c[1]; }).join(' · '), head: ['구분', '위치', '모니터 정상', '모니터 고장', '노트북 정상', '노트북 고장', '계'], rows: sum, sum: [2, 3, 4, 5, 6] }
		], m.title).then(function(b) { xlDrive.save(b, m.title); }).catch(function() { bootbox.alert('엑셀을 만들지 못했습니다. 다시 로그인한 뒤 해 주세요.'); });
	}
	</script>
</body>
</html>
