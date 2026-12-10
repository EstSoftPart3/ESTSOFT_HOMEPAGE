<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_head.jspf"%>
<style>
	.eq-no { font-family: Consolas, monospace; font-size: 12px; white-space: nowrap; }
	.au-bar { height: 8px; background: #eef1f4; border-radius: 4px; overflow: hidden; }
	.au-bar i { display: block; height: 100%; background: #0b6e8a; }
	/* 응답상태 버튼(이상 없음 초록, 이상·분실 빨강, 고른 것만 칠함) */
	.au-res { display: inline-flex; gap: 4px; flex-wrap: nowrap; }
	.au-rb { border: 1px solid #cfd6dc; background: #fff; color: #444; border-radius: 6px; padding: 2px 10px; font-size: 12px; line-height: 20px; white-space: nowrap; }
	.au-rb:hover { border-color: #0b6e8a; }
	.au-rb.rb-OK.on { background: #1f8a4c; border-color: #1f8a4c; color: #fff; }
	.au-rb.rb-BAD.on, .au-rb.rb-LOST.on { background: #c62828; border-color: #c62828; color: #fff; }
	/* 휴대폰: 표 대신 장비마다 카드(첫 줄 체크·장비번호·구분·모델, 둘째 줄 큰 버튼, 아래 확인자·메모) */
	@media (max-width: 767px) {
		.au-table thead { display: none; }
		.au-table, .au-table tbody { display: block; width: 100%; }
		.au-table tr.au-grp { display: block; }
		.au-table tr.au-grp td { display: block; padding: 10px 8px; font-size: 14px; }
		.au-table tr.au-row { display: flex; flex-wrap: wrap; align-items: center; gap: 2px 8px; padding: 10px 8px 6px; border-top: 1px solid #e3e8ec; }
		.au-table tr.au-row td { display: block; border: 0; padding: 0; }
		.au-table td.c-empty { display: none !important; }
		.au-table td.c-who { flex: 1 1 100%; font-size: 12px; color: #555; }
		.au-table td.c-no { font-size: 13px; font-weight: 700; }
		.au-table td.c-type { font-size: 12px; color: #555; }
		.au-table td.c-model { font-size: 12px; color: #777; flex: 1 1 auto; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
		.au-table td.c-use { font-size: 12px; color: #777; }
		.au-table td.c-use:empty { display: none; }
		.au-table td.c-res { flex: 1 1 100%; margin-top: 6px; }
		.au-res { display: flex; width: 100%; gap: 6px; }
		.au-rb { flex: 1 1 0; min-height: 40px; font-size: 14px; border-radius: 8px; }
		.au-table td.c-chk { flex: 1 1 auto; font-size: 11px; color: #888; white-space: normal; }
		.au-table td.c-memo { margin-left: auto; }
		.au-table tr.au-note-row { display: block; padding: 0 8px 8px; }
		.au-table tr.au-note-row td { display: inline; border: 0; padding: 0; }
		.bo-flt .flt-tool { flex-wrap: wrap; gap: 4px; }
		#auTabs { overflow-x: auto; white-space: nowrap; }
		/* 12/10 휴대폰 다듬기: ① 위 버튼은 메일 보내기 + 더보기 */
		.cal-panel-head { flex-wrap: wrap; gap: 6px; }
		#roundTools { position: relative; width: 100%; flex-wrap: nowrap; }
		#roundTools > .btn:not(#btnMail):not(#btnMore) { display: none !important; }
		#btnMail { flex: 1 1 auto; min-height: 38px; }
		#btnMore { display: inline-block !important; min-height: 38px; }
		/* ③ 장비 목록 높이 제한(공통 80vh) 풀어 화면 전체로 스크롤 ④ 화면보다 넓어지지 않게 */
		#tableWrap, #exclWrap { max-height: none !important; overflow: visible !important; padding-left: 4px !important; padding-right: 4px !important; }
		#tableWrap .frz-bar, #tableWrap + .tbl-top, .tbl-top { display: none !important; }
		.au-table td, .au-table tr.au-grp td, .au-cnt { white-space: normal !important; overflow-wrap: anywhere; position: static !important; transform: none !important; }
		.au-cnt { display: block; margin: 2px 0 0 16px; }
		.content-wrapper, .card, .card-body, .cal-panel { max-width: 100vw; overflow-x: hidden; }
		.px-3 { padding-left: 8px !important; padding-right: 8px !important; }
		/* 12/10 2차: 위를 한 줄로 — 「12월 전수조사 진행 중 ◀ ▶ ✉ ⋯」(제목·버튼은 스크립트가 머리줄로 옮김) */
		.card-header { flex-wrap: nowrap; padding: 6px 8px; gap: 4px; }
		.card-header .bTitle, .card-header .bo-edit-hist, .card-header .ms-gear, .card-header label[for=ym], #ym, .cal-panel-head { display: none !important; }
		.au-mtitle { flex: 1 1 auto; min-width: 0; font-weight: 700; font-size: 13px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
		.card-header .bo-actions { flex-wrap: nowrap; gap: 4px; margin-left: auto; flex: 0 0 auto; }
		.card-header #roundTools { width: auto; }
		#btnMail, #btnMore { flex: 0 0 auto; min-height: 34px; min-width: 38px; }
		#btnMail { font-size: 0; } #btnMail i { font-size: 15px; }
		.card-body { padding: 0 !important; }
		#auTabs { margin: 4px 8px 0 !important; }
		#auTabs > * { padding-top: 4px !important; padding-bottom: 4px !important; }
		/* 거르기 상자는 「🔍 검색·거르기」 한 줄로 접고 누르면 펼침, 진행률 글은 그 옆에 짧게 */
		.au-mflt { display: flex !important; align-items: center; gap: 6px; margin: 4px 8px; }
		.au-mflt .btn { flex: 1 1 auto; text-align: left; min-height: 32px; }
		.au-msum { flex: 0 0 auto; font-size: 11px; color: #666; }
		.bo-flt:not(.m-open) { display: none !important; }
		.bo-flt { margin: 0 8px 4px !important; }
		#summary { display: none; }
		.au-bar { height: 3px !important; margin: 0 !important; }
		/* 좌우 고정: 페이지가 화면보다 넓어지지 않게(넘치는 것은 잘라 옆으로 밀리지 않음) */
		html, body, .wrapper { overflow-x: hidden; overflow-x: clip; max-width: 100%; }
	}
	.au-mflt { display: none; }
	/* 더보기 메뉴(PC 에서는 버튼째 숨김) */
	#btnMore { display: none; }
	.au-menu { position: absolute; right: 0; top: 42px; z-index: 30; min-width: 190px; background: #fff; border: 1px solid #cfd6dc; border-radius: 8px; box-shadow: 0 6px 18px rgba(0,0,0,.18); padding: 4px 0; }
	.au-menu button { display: block; width: 100%; text-align: left; border: 0; background: none; padding: 10px 14px; font-size: 14px; }
	.au-menu button:active { background: #eef4f7; }
	.au-menu button.danger { color: #c62828; }
	.au-tools { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; }
	[data-view][aria-pressed="true"] { background: #0b6e8a; border-color: #0b6e8a; color: #fff; }
	.au-bulk { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; background: #e3f6fb; border: 1px solid #9fd3e3; border-radius: 6px; padding: 6px 10px; margin: 6px 0; font-size: 13px; }
	/* 사람·구분 묶음 머리줄(눌러서 접고 펴기)과 특이사항 줄 */
	tr.au-grp td { background: #f3f7f9; border-top: 2px solid #d5e3ea; cursor: pointer; padding: 6px 10px; }
	tr.au-grp:hover td { background: #e8f1f5; }
	.au-caret { display: inline-block; width: 16px; color: #0b6e8a; }
	.au-cnt { margin-left: 10px; font-size: 12px; color: #555; } .au-cnt.bad { color: #b91c1c; font-weight: 600; }
	tr.au-note-row td { border-top: 0; padding-top: 0; font-size: 12.5px; color: #333; white-space: normal; }
	tr.au-note-row td.bad { color: #b91c1c; }
	.au-note-tag { display: inline-block; font-size: 11px; background: #fff4d6; color: #8a5a00; border-radius: 3px; padding: 0 6px; margin-right: 6px; }
	.au-chk-col { width: 34px; text-align: center; }
	.au-link { background: none; border: 0; padding: 0; color: #0b6e8a; text-decoration: underline; }
	.au-who { font-size: 12px; white-space: nowrap; }
	/* 보고서 대시보드(화면 너비를 다 씀). PDF 는 서버가 같은 모델로 문서 모양으로 그린다 */
	.rp-doc { margin: 8px 0 0; color: #222; }
	.rp-doc h2 { display: inline; font-size: 18px; font-weight: 700; margin: 0 12px 0 0; }
	.rp-meta { display: inline-flex; flex-wrap: wrap; gap: 4px 14px; font-size: 12px; color: #666; }
	.rp-head { margin-bottom: 10px; }
	.rp-cards { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; margin-bottom: 12px; }
	.rp-card { border: 1px solid #e1e6ea; border-left: 4px solid #0b6e8a; border-radius: 8px; padding: 12px 16px; background: #fff; }
	.rp-card span { font-size: 12px; color: #666; } .rp-card b { display: block; font-size: 28px; line-height: 1.2; }
	.rp-card.bad { border-left-color: #c2410c; } .rp-card.bad b { color: #c2410c; }
	.rp-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin-bottom: 12px; }
	.rp-box { border: 1px solid #e1e6ea; border-radius: 8px; padding: 12px 14px; background: #fff; min-width: 0; }
	.rp-sec { font-weight: 700; font-size: 14px; margin: 0 0 8px; border-left: 4px solid #0b6e8a; padding-left: 8px; }
	.rp-bars { margin-bottom: 12px; font-size: 12px; }
	.rp-bar { display: grid; grid-template-columns: 70px 1fr 120px; align-items: center; gap: 8px; margin: 4px 0; }
	.rp-bar .tr { display: flex; height: 16px; background: #f1f4f6; border-radius: 3px; overflow: hidden; }
	.rp-bar .tr i { display: block; height: 100%; }
	.rp-bar .n { color: #555; white-space: nowrap; }
	.rp-leg { display: flex; gap: 12px; font-size: 11.5px; color: #555; margin-bottom: 4px; }
	.rp-leg i { display: inline-block; width: 10px; height: 10px; border-radius: 2px; margin-right: 4px; vertical-align: -1px; }
	.rp-doc table { border-collapse: collapse; width: 100%; font-size: 12.5px; }
	.rp-doc th, .rp-doc td { border: 1px solid #d5dbe0; padding: 5px 8px; text-align: center; }
	.rp-doc th { background: #f3f6f8; } .rp-doc tr.sum td { background: #f3f6f8; font-weight: 700; }
	.rp-doc td.l { text-align: left; } .rp-doc .bad { color: #b91c1c; font-weight: 700; } .rp-doc .muted { color: #888; }
	.rp-foot { font-size: 12px; color: #666; margin-top: 10px; }
	@media (max-width: 991px) { .rp-grid { grid-template-columns: 1fr; } }
	@media (max-width: 767px) { .rp-cards { grid-template-columns: repeat(2, 1fr); } }
	@media print {
		body * { visibility: hidden; }
		#repDoc, #repDoc * { visibility: visible; }
		#repDoc { position: absolute; left: 0; top: 0; width: 100%; max-width: none; border: 0; margin: 0; }
		.rp-grid { grid-template-columns: 1fr; }
	}
</style>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_open.jspf"%>
				<div class="card-header d-flex align-items-center">
					<h3 class="card-title bTitle"><b>전수조사</b></h3>
					<div class="bo-actions">
						<button type="button" class="btn btn-sm btn-outline-secondary ms-gear" onclick="mailSender.open('전수조사', ['EQP_AUDIT']);">⚙ 보내는 메일 설정</button>
						<%-- 다른 월별 화면(투입현황·급여관리)처럼 위에서 달을 고르면 그 달 회차를 보인다. 회차가 없으면 만들기 --%>
						<label for="ym" class="mb-0 small text-muted">조사 월</label>
						<button type="button" class="btn btn-sm btn-outline-secondary" onclick="moveYm(-1);" aria-label="이전 달">◀</button>
						<input type="month" id="ym" class="form-control form-control-sm" style="width:150px;">
						<button type="button" class="btn btn-sm btn-outline-secondary" onclick="moveYm(1);" aria-label="다음 달">▶</button>
					</div>
				</div>

				<div class="card-body">
					<div>
						<div class="cal-panel">
							<div class="cal-panel-head">
								<span id="title"></span>
								<span class="au-tools" id="roundTools">
									<button type="button" class="btn btn-sm btn-outline-secondary" onclick="downloadXl();">엑셀 내려받기</button>
									<button type="button" class="btn btn-sm btn-primary au-open" id="btnMail" onclick="sendMail(false);" hidden><i class="fas fa-envelope"></i> 메일 보내기</button>
									<button type="button" class="btn btn-sm btn-outline-primary au-open" id="btnRemind" onclick="sendMail(true);" hidden><i class="fas fa-envelope"></i> 미제출자 다시 보내기</button>
									<button type="button" class="btn btn-sm btn-outline-secondary au-open" id="btnTest" onclick="sendTest();" hidden><i class="fas fa-envelope"></i> 나에게 시험 보내기</button>
									<button type="button" class="btn btn-sm btn-primary" id="btnClose" onclick="closeRound();" hidden>회차 마감</button>
									<%-- 12/10 휴대폰: 메일 보내기만 두고 나머지는 「⋯ 더보기」 메뉴로(PC 에서는 안 보임) --%>
									<button type="button" class="btn btn-sm btn-outline-secondary au-more" id="btnMore" aria-haspopup="true" aria-expanded="false" onclick="toggleMore(event);" aria-label="더보기">⋯</button>
									<span class="au-menu" id="moreMenu" role="menu" hidden></span>
								</span>
							</div>
							<div class="text-center text-muted py-5" id="noRound" hidden>
								<div class="mb-2" id="noRoundMsg"></div>
								<button type="button" class="btn btn-sm btn-primary" onclick="createRound();"><i class="fas fa-plus"></i> 이 달 회차 만들기</button>
							</div>
							<div id="roundBody">
							<%-- 검색필터 한 영역(bo-flt, 공통): 응답상태 칩·검색·보기 한 줄 --%>
							<%-- 12/9 사용자: 칩 위 상위 탭(12/10 이름: 발송 전 · 검수 대기 · 검수 완료). 검수 완료 안에서만 이상 없음·고장·분실 칩 --%>
							<div class="cate-tabs tab-main mx-3 mt-2" id="auTabs" role="tablist" aria-label="응답 단계"></div>
							<div class="au-mflt"><button type="button" class="btn btn-sm btn-outline-secondary" id="fltMob" aria-expanded="false" onclick="toggleMobFlt();">🔍 검색·거르기 ▾</button><span class="au-msum" id="mSum"></span></div>
							<div class="bo-flt mx-3 mt-2">
								<div class="flt-row">
									<div class="flt-chk" id="auChks" role="group" aria-label="응답상태로 거르기"></div>
									<div class="flt-chk" id="wayChks" role="group" aria-label="응답 방법으로 거르기"></div>
									<input type="search" id="q" class="form-control form-control-sm flt-q" placeholder="이름·장비번호 검색" aria-label="이름·장비번호 검색">
									<div class="flt-tool">
										<span class="btn-group btn-group-sm mr-1" role="group" aria-label="묶음 접고 펴기" id="foldTools"><button type="button" class="btn btn-outline-secondary" onclick="foldAll(false);">▾ 모두 펼치기</button><button type="button" class="btn btn-outline-secondary" onclick="foldAll(true);">▸ 모두 접기</button></span>
										<span class="btn-group btn-group-sm" role="group" aria-label="보기">
											<button type="button" class="btn btn-outline-secondary" data-view="person" aria-pressed="true">사람별</button>
											<button type="button" class="btn btn-outline-secondary" data-view="equipment" aria-pressed="false">장비별</button>
											<button type="button" class="btn btn-outline-secondary" data-view="report" aria-pressed="false">보고서</button>
											<button type="button" class="btn btn-outline-secondary" data-view="excl" aria-pressed="false" id="exclBtn">조사 제외</button>
										</span>
									</div>
								</div>
							</div>
							<div class="px-3"><div class="au-bar" role="img" id="barWrap" aria-label="진행률"><i id="bar" style="width:0"></i></div><div class="small text-muted my-1" id="summary"></div>
								<div class="au-bulk" id="bulk" hidden role="group" aria-label="선택한 장비 결과 바꾸기">
									<b id="bulkCnt"></b>
									<span>응답상태를</span>
									<button type="button" class="btn btn-sm btn-outline-primary" data-result="OK">이상 없음</button>
									<button type="button" class="btn btn-sm btn-outline-danger" data-result="BAD">고장</button>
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
							<%-- 조사 제외 장비(장비대장 「조사」 칸이 제외인 것, 지금 기준). 회차에 안 들어가므로 보기만 --%>
							<div class="table-responsive px-3" id="exclWrap" hidden>
								<div class="small text-muted my-1">영구 대여 등으로 조사에서 빼 둔 장비입니다(지금 기준). 대상으로 바꾸려면 장비대장 목록의 「조사」 칸을 누르세요. 바꾸면 다음 회차부터 들어갑니다.</div>
								<table class="table table-sm cal-table mb-0"><thead><tr><th>사용자·위치</th><th>장비번호</th><th>구분</th><th>모델</th><th>상태</th><th>대여일</th><th>용도</th></tr></thead><tbody id="exclBody"></tbody></table>
							</div>
							<%-- 사람별·장비별 목록(보고서·조사 제외 보기에서는 숨김) --%>
							<div class="table-responsive px-3" id="tableWrap">
								<table class="table table-sm cal-table mb-0 au-table" data-no-card>
									<thead><tr><th class="au-chk-col" id="chkHead"><input type="checkbox" id="chkAll" aria-label="보이는 장비 모두 선택"></th><th>사용자·위치</th><th>장비번호</th><th>구분</th><th>모델</th><th>용도</th><th>응답상태</th><th>확인자</th><th>메모</th></tr></thead>
									<tbody id="body"></tbody>
								</table>
							</div>
							<div class="small text-muted px-3 py-2">대여자는 「메일 보내기」로 받은 본인 링크(로그인 없이)나 홈페이지 내 장비에서 응답합니다. 메일 주소가 없는 사람과 보관 장비는 담당자가 수기로 확인해 입력합니다.</div>
							</div>
						</div>
					</div>
				</div>
			<%@ include file="/WEB-INF/jsp/bo/boinclude/page_close.jspf"%>

	<%@ include file="/WEB-INF/jsp/bo/boinclude/page_script.jspf"%>
	<%@ include file="/WEB-INF/jsp/bo/boinclude/include_mail_sender.jspf"%>

	<script>
	var TYPE = hrCodeMap('EQP_TYPE');
	var RESULT = { NONE: '미응답', OK: '이상 없음', BAD: '고장', LOST: '분실' };
	var rounds = [], current = null, rows = [], excl = [], fold = {}, view = 'person', picked = {}, shown = { OK: true, NONE: true, BAD: true, LOST: true }, ways = { RENT: true, STOCK: true };
	// 전수조사 권한만 있어도 열리는 주소(/admin/equipment/*udit*)로 장비대장과 같은 장비 메모를 쓴다
	var MEMO_API = hrMemoApi('/admin/equipment/', 'audit');

	$(function() {
		$('#ym').val(moment().format('YYYY-MM')).on('change', pickYm);
		$('[data-view]').on('click', function() { view = $(this).data('view'); render(); });
		$('#q').on('input', render);
		$('#auTabs').on('click', '.cate-tab', function() { auTab = $(this).data('tab'); picked = {}; sticky = {}; render(); });
		$('#chkAll').on('change', function() { var on = this.checked; visible().forEach(function(r) { if (on) picked[r.EQP_SQ] = true; else delete picked[r.EQP_SQ]; }); render(); });
		$('#body').on('change', '.au-chk', function() { if (this.checked) picked[this.value] = true; else delete picked[this.value]; paintBulk(); });
		$('#bulk [data-result]').on('click', function() { saveMany($(this).data('result')); });
		$('#bulkClear').on('click', function() { picked = {}; render(); });
		loadRounds();
	});

	/** 휴대폰 「⋯ 더보기」: 지금 보이는 위 버튼(메일 보내기 빼고)과 보내는 메일 설정을 메뉴로. 누르면 원래 버튼을 누른 것과 같다 */
	function toggleMore(e) {
		e.stopPropagation();
		var $m = $('#moreMenu');
		if (!$m.prop('hidden')) { closeMore(); return; }
		$m.empty();
		$('#roundTools > .btn').not('#btnMail, #btnMore').filter(function() { return !this.hidden; }).each(function() {
			var b = this;
			$m.append($('<button type="button" role="menuitem">').text($(b).text().trim()).toggleClass('danger', b.id === 'btnClose').on('click', function() { closeMore(); b.click(); }));
		});
		$m.append($('<button type="button" role="menuitem">').text('⚙ 보내는 메일 설정').on('click', function() { closeMore(); $('.ms-gear').first().click(); }));
		if ($('.bo-edit-hist').length) $m.append($('<button type="button" role="menuitem">').text('🕘 수정 이력').on('click', function() { closeMore(); $('.bo-edit-hist').first().click(); }));
		$m.prop('hidden', false); $('#btnMore').attr('aria-expanded', true);
		$(document).one('click', closeMore);
	}
	function closeMore() { $('#moreMenu').prop('hidden', true); $('#btnMore').attr('aria-expanded', false); }
	function toggleMobFlt() {
		var on = $('.bo-flt').toggleClass('m-open').hasClass('m-open');
		$('#fltMob').attr('aria-expanded', on).text(on ? '🔍 검색·거르기 ▴' : '🔍 검색·거르기 ▾' + ($('#q').val() ? ' · ' + $('#q').val() : ''));
	}
	// 휴대폰: 회차 제목과 버튼을 머리줄(조사 월 ◀ ▶ 옆)로 옮겨 위를 한 줄로
	$(function() {
		if (!window.matchMedia('(max-width: 767px)').matches) return;
		$('.card-header').prepend($('#title').addClass('au-mtitle'));
		$('.card-header .bo-actions').append($('#roundTools'));
	});

	/** 응답 방법(12/9 사용자): 대여 중이 아닌 것(장비실·교육실 등 회사에 있는 것)과 메일도 계정도 없는 대여 장비는 담당자가 입력하는 수기 확인(HAND), 나머지는 본인 응답(MAIL) */
	function way(r) { return r.STOCK_YN === 'Y' || r.STATUS_CD !== 'RENT' || r.GUEST_YN === 'Y' && r.HAS_MAIL !== 'Y' ? 'HAND' : 'MAIL'; }

	/** 장비 구분 칩(12/10 사용자): 대여 중인 것은 대여 장비, 아니면(장비실·교육실 등) 보관 장비 */
	function kind(r) { return r.STOCK_YN === 'Y' || r.STATUS_CD !== 'RENT' ? 'STOCK' : 'RENT'; }

	/** 응답 단계(상위 탭): 응답 완료(DONE) / 메일 응답인데 아직 안 보낸 것(PRE) / 나머지 미응답(WAIT, 메일 보냈거나 수기 확인) */
	var auTab = null, sticky = {};
	function stage(r) { return r.RESULT_CD !== 'NONE' ? 'DONE' : way(r) === 'MAIL' && !r.SEND_DT ? 'PRE' : 'WAIT'; }

	/** 응답 단계 탭·칩·검색을 거친 지금 보이는 행 */
	function visible() {
		var q = $.trim($('#q').val()).toLowerCase();
		return rows.filter(function(r) {
			return (stage(r) === auTab || sticky[r.EQP_SQ] === auTab) && (auTab !== 'DONE' || shown[r.RESULT_CD]) && ways[kind(r)] && (!q || [r.HOLDER_NM, r.EQP_NO, r.DEPT_NM, r.MODEL_NM].join(' ').toLowerCase().indexOf(q) >= 0);
		});
	}

	function pickedSqs() {
		return visible().filter(function(r) { return picked[r.EQP_SQ]; }).map(function(r) { return r.EQP_SQ; });
	}

	function paintBulk() {
		var open = current && current.STATUS_CD === 'OPEN', n = pickedSqs().length, vis = visible().length;
		$('#bulk').prop('hidden', !open || !n);
		$('#bulkCnt').text('선택 ' + n + '대');
		var ps = pickedStaff().length;
		$('#btnMail').html('<i class="fas fa-envelope"></i> ' + (ps ? '선택한 ' + ps + '명에게 메일' : '메일 보내기'));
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

	function ymText(ym) { var p = String(ym).split('-'); return p[0] + '년 ' + Number(p[1]) + '월'; }

	function loadRounds() {
		hrPost('/admin/equipment/auditListData.do', {}, function(res) { rounds = res.result || []; pickYm(); });
	}

	function moveYm(d) {
		$('#ym').val(moment($('#ym').val() + '-01').add(d, 'month').format('YYYY-MM'));
		pickYm();
	}

	/** 위에서 고른 달의 회차. 없으면 「이 달 회차 만들기」 */
	function pickYm() {
		var ym = $('#ym').val();
		current = rounds.filter(function(x) { return x.AUDIT_YM === ym; })[0] || null;
		rows = []; picked = {}; auTab = null; sticky = {};
		$('#noRound').prop('hidden', !!current);
		$('#roundBody, #roundTools').prop('hidden', !current);
		if (current) { loadDetail(); return; }
		$('#title').text(ymText(ym) + ' 전수조사');
		$('#noRoundMsg').text(ymText(ym) + ' 회차가 없습니다. 만들면 지금의 대여 현황으로 조사 대상을 만듭니다.');
	}

	function loadDetail() {
		hrPost('/admin/equipment/auditDetailData.do', { AUDIT_SQ: current.AUDIT_SQ }, function(res) { rows = res.result || []; render(); });
		hrPost('/admin/equipment/auditExclData.do', {}, function(res) { excl = res.result || []; render(); });
	}

	function createRound() {
		var ym = $('#ym').val();
		bootbox.confirm(ymText(ym) + ' 회차를 만들까요? 지금의 대여 현황으로 조사 대상을 만듭니다.', function(ok) {
			if (ok) hrPost('/admin/equipment/createAuditData.do', { AUDIT_YM: ym }, function() { loadRounds(); });
		});
	}

	function closeRound() {
		var none = rows.filter(function(r) { return r.RESULT_CD === 'NONE'; }).length;
		bootbox.confirm((none ? '미응답 ' + none + '대가 남아 있습니다. ' : '') + ymText(current.AUDIT_YM) + ' 회차를 마감할까요? 마감하면 고칠 수 없습니다.', function(ok) {
			if (ok) hrPost('/admin/equipment/closeAuditData.do', { AUDIT_SQ: current.AUDIT_SQ }, function() { loadRounds(); });
		});
	}

	/** 메일 링크를 받을 대여자(직원카드가 있는 사람) 별 발송·제출 */
	function people() {
		var p = {};
		rows.forEach(function(r) { if (r.STAFF_SQ) p[r.STAFF_SQ] = r; });
		return Object.keys(p).map(function(k) { return p[k]; });
	}

	/** 체크한 장비의 대여자(직원카드 있는 사람) */
	function pickedStaff() {
		var sqs = pickedSqs(), s = {};
		rows.forEach(function(r) { if (r.STAFF_SQ && sqs.indexOf(r.EQP_SQ) >= 0) s[r.STAFF_SQ] = true; });
		return Object.keys(s);
	}

	function sendMail(again) {
		// 장비를 체크해 두면 그 대여자에게만(이미 받았어도 새 링크로), 아니면 전체
		var only = again ? [] : pickedStaff();
		var list = people().filter(function(r) { return r.HAS_MAIL === 'Y' && !r.SUBMIT_DT && (only.length ? only.indexOf(String(r.STAFF_SQ)) >= 0 : again || !r.SEND_DT); });
		if (!list.length) { bootbox.alert(only.length ? '체크한 장비의 대여자 중 메일을 보낼 사람이 없습니다(이미 제출했거나 메일 주소 없음).' : again ? '제출하지 않은 사람 중 메일을 보낼 사람이 없습니다.' : '아직 메일을 받지 않은 사람이 없습니다. 「미제출자 다시 보내기」를 써 주세요.'); return; }
		// 받는 사람(이름 · 주소)을 보여 주고 확인받는다
		var $to = $('<ol class="small mb-0 pl-4" style="max-height:260px;overflow:auto">').append(list.map(function(r) { return $('<li>').text(r.HOLDER_NM + ' · ' + r.MAIL_ADDR); }));
		var resend = again || list.some(function(r) { return r.SEND_DT; });
		var $msg = $('<div>').append($('<p class="mb-2">').text(list.length + '명에게 ' + ymText(current.AUDIT_YM) + ' 전수조사 메일을 ' + (again ? '다시 ' : '') + '보낼까요?' + (resend ? ' 이미 받은 사람은 새 링크로 보내 예전 메일의 링크는 끝납니다.' : '')))
			.append($('<b class="small">').text('받는 사람')).append($to);
		// 옵션 객체로 부를 땐 callback 도 옵션 안에(두 번째 인자로 주면 bootbox 5 가 객체를 메시지로 읽어 빈 창이 뜬다)
		bootbox.confirm({ title: again ? '미제출자 다시 보내기' : only.length ? '선택한 사람에게 메일 보내기' : '메일 보내기', message: $msg.prop('outerHTML'), locale: 'ko', callback: function(ok) {
			if (!ok) return;
			$('.au-open').prop('disabled', true);
			var done = function() { $('.au-open').prop('disabled', false); };
			hrPost('/admin/equipment/sendAuditMailData.do', { AUDIT_SQ: current.AUDIT_SQ, AGAIN: again ? 'Y' : 'N', STAFF: list.map(function(r) { return r.STAFF_SQ; }).join(',') }, function(res) {
				done();
				var r = res.result || {}, fail = r.FAIL || [];
				var $m = $('<div>').append($('<p>').text(r.SENT + '명에게 보냈습니다.'));
				if (fail.length) $m.append($('<p class="text-danger mb-1">').text('못 보낸 사람 ' + fail.length + '명')).append($('<ul class="small mb-0">').append(fail.map(function(f) { return $('<li>').text(f); })));
				bootbox.alert({ message: $m.prop('outerHTML') });
				loadDetail();
			}, done);
		} });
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
		$('#title').text(ymText(current.AUDIT_YM) + ' 전수조사 ').append($('<span class="eq-pill">').toggleClass('warn', open).text(open ? '진행 중' : '마감 ' + (current.CLOSE_DT || '')));
		// 확인·이상·분실·미응답 건수는 위 응답상태 칩에 있으므로 여기선 칩에 없는 것만
		$('#summary').text('대상 ' + rows.length + '대 · 진행률 ' + done + '% · 제출 ' + sub + ' / ' + ps.length + '명' + (noMail ? ' · 메일 주소 없음 ' + noMail + '명' : ''));
		$('#mSum').text(done + '% · 제출 ' + sub + '/' + ps.length + '명' + (noMail ? ' · 메일 없음 ' + noMail : ''));
		$('#bar').css('width', done + '%');
		$('#barWrap').attr('aria-label', '진행률 ' + done + '퍼센트');
		$('#btnClose, .au-open').prop('hidden', !open);
		// 응답상태 칩(공통): 여러 개를 함께 켜고, 끌어서 순서를 바꾸면 장비별 보기가 그 순서로 묶인다
		// 12/9 사용자: 상위 탭 발송 전 · 미응답 · 응답 완료(처음엔 발송 전이 있으면 발송 전, 없으면 미응답)
		var st = { PRE: 0, WAIT: 0, DONE: 0 };
		rows.forEach(function(r) { st[stage(r)]++; });
		if (!auTab) auTab = st.PRE ? 'PRE' : 'WAIT';
		$('#auTabs').empty().append(hrTab('PRE', '발송 전', st.PRE, auTab === 'PRE'), hrTab('WAIT', '검수 대기', st.WAIT, auTab === 'WAIT'), hrTab('DONE', '검수 완료', st.DONE, auTab === 'DONE')).toggle(view !== 'report' && view !== 'excl');
		var w = { RENT: 0, STOCK: 0 };
		rows.forEach(function(r) { if (stage(r) === auTab) w[kind(r)]++; });
		// 12/9 사용자: 수기 확인은 응답상태와 따로 칩으로
		boChips('#wayChks', [{ k: 'RENT', name: '대여 장비', n: w.RENT }, { k: 'STOCK', name: '보관 장비', n: w.STOCK }], ways, render);
		// 응답 완료 탭에서만 이상 없음·이상·분실 칩
		if (auTab === 'DONE') boChips('#auChks', [{ k: 'OK', name: '이상 없음', n: n.OK }, { k: 'BAD', name: '고장', n: n.BAD }, { k: 'LOST', name: '분실', n: n.LOST }], shown, render);
		else $('#auChks').empty();
		$('#auChks').toggle(auTab === 'DONE');
		$('[data-view]').each(function() { $(this).attr('aria-pressed', $(this).data('view') === view); });
		$('#report').prop('hidden', view !== 'report');
		$('#exclBtn').text('조사 제외 ' + excl.length);
		$('#foldTools').toggle(view === 'person' || view === 'equipment');
		$('#tableWrap').prop('hidden', view === 'report' || view === 'excl');
		$('#exclWrap').prop('hidden', view !== 'excl');
		if (view === 'excl') { $('#bulk').prop('hidden', true); renderExcl(); return; }
		if (view === 'report') { $('#bulk').prop('hidden', true); renderReport(); return; }
		$('#chkHead').toggle(open);
		var list = visible(), byPerson = view === 'person';
		// 응답상태 칩 순서대로 묶는다. 장비별은 줄마다, 사람별은 그 사람 장비 중 가장 앞 칩 기준으로 사람째(사람 안 장비 순서는 그대로)
		var rk = function(r) { return boChipRank('#auChks', r.RESULT_CD); };
		// 12/9 사용자: 장비별은 장비 구분(공통코드 순서)으로 묶어 접고 편다. 구분 안에서는 칩 순서 → 장비번호
		var tk = Object.keys(TYPE);
		var tr = function(r) { var i = tk.indexOf(r.TYPE_CD); return i < 0 ? 999 : i; };
		if (!byPerson) list = list.slice().sort(function(a, b) { return tr(a) - tr(b) || rk(a) - rk(b) || a.EQP_NO.localeCompare(b.EQP_NO); });
		else {
			var best = {}, at = {};
			list.forEach(function(r, i) { var k = r.HOLDER_NM || '보관 장비'; best[k] = Math.min(best[k] === undefined ? 99 : best[k], rk(r)); if (at[k] === undefined) at[k] = i; });
			list = list.map(function(r, i) { return { r: r, i: i }; }).sort(function(a, b) { var x = a.r.HOLDER_NM || '보관 장비', y = b.r.HOLDER_NM || '보관 장비'; return best[x] - best[y] || at[x] - at[y] || a.i - b.i; }).map(function(o) { return o.r; });
		}
		var $b = $('#body').empty(), cols = open ? 9 : 8;
		if (!list.length) boEmpty($b, '해당하는 장비가 없습니다.');
		// 12/9 사용자: 사람별은 사람마다, 장비별은 구분마다 머리줄을 두고 눌러서 접고 편다. 특이사항은 장비 줄 아래 한 줄로
		var groups = [], byKey = {};
		list.forEach(function(r) {
			var k = byPerson ? (r.HOLDER_NM || '보관 장비') : (TYPE[r.TYPE_CD] || r.TYPE_CD || '구분 없음');
			if (!byKey[k]) groups.push(byKey[k] = { k: k, rows: [] });
			byKey[k].rows.push(r);
		});
		groups.forEach(function(g) {
			var fk = view + ':' + g.k, folded = !!fold[fk], r0 = g.rows[0], c = { OK: 0, BAD: 0, LOST: 0, NONE: 0 };
			g.rows.forEach(function(r) { c[r.RESULT_CD]++; });
			var $h = $('<td class="au-grp-h">').attr('colspan', cols).append($('<span class="au-caret">').text(folded ? '▸' : '▾'));
			if (byPerson) {
				// 직원이면 이름을 눌러 인사카드를 새 탭에서 연다. 게스트·보관 장비는 글자만
				$h.append(r0.STAFF_SQ ? $('<a target="_blank" rel="noopener" class="au-link font-weight-bold">').attr({ href: '/admin/staff/openStaffList.do?STAFF_SQ=' + r0.STAFF_SQ, title: '인사카드 열기' }).text(g.k).on('click', function(e) { e.stopPropagation(); }) : $('<b>').text(g.k));
				if (r0.DEPT_NM) $h.append($('<span class="small text-muted">').text(' ' + r0.DEPT_NM));
				// 메일이 있으면 계정 없는 사람도 링크로 응답한다. 수기 확인은 회사에 있는 장비와 메일도 계정도 없는 대여자(way)
				if (way(r0) === 'HAND') $h.append(' <span class="eq-pill warn">수기 확인</span>');
				var pill = mailPill(r0);
				if (pill) $h.append(' ', pill);
			} else $h.append($('<b>').text(g.k));
			var notes = g.rows.filter(function(r) { return r.NOTE; }).length;
			$h.append($('<span class="au-cnt">').text(g.rows.length + '대 · 이상 없음 ' + c.OK + (c.BAD ? ' · 고장 ' + c.BAD : '') + (c.LOST ? ' · 분실 ' + c.LOST : '') + (c.NONE ? ' · 미응답 ' + c.NONE : '') + (notes ? ' · 특이사항 ' + notes : '')).toggleClass('bad', !!(c.BAD + c.LOST)));
			$b.append($('<tr class="au-grp">').attr({ tabindex: 0, 'aria-expanded': !folded, title: folded ? '눌러서 펼치기' : '눌러서 접기' }).append($h).on('click keydown', function(e) {
				if (e.type === 'keydown' && e.key !== 'Enter' && e.key !== ' ') return;
				e.preventDefault(); fold[fk] = !folded; render();
			}));
			if (folded) return;
			g.rows.forEach(function(r) {
				var $who = $('<td class="c-who">').toggleClass('c-empty', byPerson);
				if (!byPerson) $who.text(r.HOLDER_NM || '');
				var $chk = open ? $('<td class="au-chk-col">').append($('<input type="checkbox" class="au-chk">').val(r.EQP_SQ).prop('checked', !!picked[r.EQP_SQ]).attr('aria-label', r.EQP_NO + ' 선택')) : null;
				// 칸 class(c-*)는 휴대폰 카드 모양용
				$b.append($('<tr class="au-row">').append($chk).append($who).append($('<td class="eq-no c-no">').append($('<a target="_blank" rel="noopener" class="au-link">').attr({ href: '/admin/equipment/openEquipmentList.do?EQP_SQ=' + r.EQP_SQ, title: '장비카드 열기' }).text(r.EQP_NO))).append($('<td class="c-type">').text(TYPE[r.TYPE_CD] || r.TYPE_CD)).append($('<td class="c-model">').text(r.MODEL_NM || '')).append($('<td class="c-use">').text(r.PURPOSE_NM || ''))
					.append($('<td class="c-res">').append(resultControl(r, open))).append($('<td class="au-who c-chk">').text(checker(r)).toggleClass('c-empty', !r.RESPONSE_CD))
					.append($('<td class="c-memo">').append(memoCell(r))));
				if (r.NOTE) $b.append($('<tr class="au-note-row">').append(open ? $('<td>') : null, $('<td>'), $('<td>').attr('colspan', 7).append($('<span class="au-note-tag">').text('특이사항'), $('<span>').text(r.NOTE)).toggleClass('bad', r.RESULT_CD === 'BAD' || r.RESULT_CD === 'LOST')));
			});
		});
		paintBulk();
	}

	/** 모두 접기·펼치기(지금 보기의 묶음 전부) */
	function foldAll(on) {
		var byPerson = view === 'person';
		visible().forEach(function(r) { fold[view + ':' + (byPerson ? (r.HOLDER_NM || '보관 장비') : (TYPE[r.TYPE_CD] || r.TYPE_CD || '구분 없음'))] = on; });
		render();
	}

	/** 보고서: 월 장비 전수조사 보고 양식(총 수량 → 보관중 위치별 정상·고장 → 대여수량 → 특이사항). 수량은 이 회차에 있는 구분 전부 */
	function report() {
		// 12/8 사용자: 모니터·노트북만이 아니라 이 회차에 있는 구분 전부(공통코드 순서)
		var KINDS = Object.keys(TYPE).concat(rows.map(function(r) { return r.TYPE_CD; })).filter(function(k, i, a) { return k && a.indexOf(k) === i && rows.some(function(r) { return r.TYPE_CD === k; }); }).map(function(k) { return [k, TYPE[k] || k]; });
		var short = function(no) { return String(no).replace(/^ESTSW[-_]EQPMNT[-_]/, ''); };
		var ym = current.AUDIT_YM.split('-'), cnt = function(list, t) { return list.filter(function(r) { return r.TYPE_CD === t; }).length; };
		var stock = rows.filter(function(r) { return r.STOCK_YN === 'Y'; }), rent = rows.filter(function(r) { return r.STOCK_YN !== 'Y'; });
		var L = ['[' + ym[0] + '년 ' + Number(ym[1]) + '월 장비 전수조사 보고]', ''];
		KINDS.forEach(function(k) { L.push(k[1] + ' 총 수량 : ' + cnt(rows, k[0]) + '개'); });
		L.push('', '1. 보관중');
		// 위치는 「장비실(고장품)」처럼 괄호를 떼고 묶는다. 괄호에 고장이 있거나 이번 결과가 이상이면 고장
		var locs = {};
		stock.forEach(function(r) { var b = String(r.HOLDER_NM).replace(/\s*\(.*\)\s*$/, ''); (locs[b] = locs[b] || []).push(r); });
		var order = Object.keys(locs).sort(function(a, b) { var p = function(x) { return x === '장비실' ? 0 : x === '교육실' ? 1 : 2; }; return p(a) - p(b) || a.localeCompare(b); });
		var no = 0, tbl = []; // tbl: 보고서 표 [{ loc, v: [구분마다 정상, 고장 …] }]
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
		return { title: L[0].replace(/[\[\]]/g, ''), issues: is, none: none, tbl: tbl, short: short, kinds: KINDS,
			tot: KINDS.map(function(k) { return cnt(rows, k[0]); }), rent: KINDS.map(function(k) { return cnt(rent, k[0]); }), stockN: KINDS.reduce(function(s, k) { return s + cnt(stock, k[0]); }, 0),
			text: result + '\n' + T.join('\n') };
	}

	/** 보고서 문서 모델: 화면·인쇄·PDF·엑셀이 같은 모델을 쓴다(PDF 는 모양만 따로). 칸은 글자 또는 { t, bad, muted }. chart: 종류별 [이름, 대여, 보관 정상, 보관 고장] */
	function reportModel() {
		var rp = report(), K = rp.kinds, checks = rows.map(function(r) { return (r.CHECK_DT || '').substring(0, 10); }).filter(Boolean).sort();
		var bad = function(n) { return n ? { t: String(n), bad: true } : '0'; };
		var isBad = function(r) { return r.RESULT_CD === 'BAD' || r.RESULT_CD === 'LOST'; };
		var ok = function(i) { return rp.tbl.reduce(function(s, x) { return s + x.v[2 * i]; }, 0); }, broken = function(i) { return rp.tbl.reduce(function(s, x) { return s + x.v[2 * i + 1]; }, 0); };
		// 1. 종류별: 전체·대여·보관 정상·보관 고장·이상·분실
		var tot = [0, 0, 0, 0, 0], chart = [];
		var kindRows = K.map(function(k, i) {
			var v = [rp.tot[i], rp.rent[i], ok(i), broken(i), rows.filter(function(r) { return r.TYPE_CD === k[0] && isBad(r); }).length];
			v.forEach(function(n, j) { tot[j] += n; });
			chart.push([k[1], v[1], v[2], v[3]]);
			return [k[1], String(v[0]), String(v[1]), String(v[2]), bad(v[3]), bad(v[4])];
		});
		kindRows.push({ sum: true, cells: ['합계', String(tot[0]), String(tot[1]), String(tot[2]), bad(tot[3]), bad(tot[4])] });
		// 2. 보관 위치별: 칸마다 수량, 고장이 있으면 「6 (고장 3)」
		var colSum = K.map(function() { return [0, 0]; });
		var cell = function(o, b) { return o + b === 0 ? { t: '-', muted: true } : b ? { t: (o + b) + ' (고장 ' + b + ')', bad: true } : String(o); };
		var stockRows = rp.tbl.map(function(x) {
			return [x.loc].concat(K.map(function(k, i) { colSum[i][0] += x.v[2 * i]; colSum[i][1] += x.v[2 * i + 1]; return cell(x.v[2 * i], x.v[2 * i + 1]); }), String(x.v.reduce(function(a, b) { return a + b; }, 0)));
		});
		if (stockRows.length) stockRows.push({ sum: true, cells: ['합계'].concat(colSum.map(function(c) { return cell(c[0], c[1]); }), String(rp.stockN)) });
		var issueRows = [];
		[['stock', '보관중'], ['rent', '대여중']].forEach(function(g) {
			var list = rp.issues[g[0]];
			if (!list.length) issueRows.push([g[1], '-', '-', '-', { t: '한 달간 특이사항 없음', muted: true }]);
			list.forEach(function(r) { issueRows.push([g[1], rp.short(r.EQP_NO) + ' ' + (TYPE[r.TYPE_CD] || ''), r.HOLDER_NM || '', r.RESULT_CD === 'OK' ? '이상 없음' : { t: RESULT[r.RESULT_CD], bad: true }, r.NOTE || '']); });
		});
		var foot = ['※ 수량은 이 회차 조사 대상 기준입니다(영구 대여 등 조사 제외 장비는 빠짐).', '※ 보관 고장: 보관 위치에 「고장」이 붙었거나 이번 결과가 고장인 장비.'];
		if (rp.none) foot.push('※ 미응답 ' + rp.none + '대' + (current.STATUS_CD === 'OPEN' ? '(진행 중)' : ''));
		return {
			title: rp.title,
			meta: ['조사 대상 ' + rows.length + '대', checks.length ? '확인 ' + checks[0] + (checks[0] !== checks[checks.length - 1] ? ' ~ ' + checks[checks.length - 1] : '') : '확인 전', current.CLOSE_DT ? '마감 ' + current.CLOSE_DT : '진행 중'],
			cards: [['전체 장비', String(rows.length)], ['대여', String(tot[1])], ['보관', String(rp.stockN)], ['고장 · 분실', String(tot[4]), tot[4] > 0]],
			chart: chart,
			sections: [
				{ title: '1. 종류별 현황', head: ['구분', '전체', '대여', '보관 정상', '보관 고장', '고장·분실'], rows: kindRows, left: [0] },
				{ title: '2. 보관 위치별', head: ['위치'].concat(K.map(function(k) { return k[1]; }), '계'), rows: stockRows.length ? stockRows : [['보관 장비 없음'].concat(K.map(function() { return '-'; }), '0')], left: [0], widths: [1.4].concat(K.map(function() { return 1; }), 0.7) },
				{ title: '3. 장비 특이사항', head: ['구분', '장비', '사용자·위치', '결과', '내용'], rows: issueRows, left: [4], widths: [0.9, 1.3, 1.8, 0.7, 3] }
			],
			foot: foot
		};
	}
	function renderExcl() {
		var q = $.trim($('#q').val()).toLowerCase(), $b = $('#exclBody').empty();
		var list = excl.filter(function(r) { return !q || [r.HOLDER_NM, r.EQP_NO, r.MODEL_NM].join(' ').toLowerCase().indexOf(q) >= 0; });
		if (!list.length) { boEmpty($b, '조사 제외 장비가 없습니다.'); return; }
		list.forEach(function(r) {
			$b.append($('<tr>').append($('<td>').text(r.HOLDER_NM || ''), $('<td>').text(r.EQP_NO), $('<td>').text(TYPE[r.TYPE_CD] || r.TYPE_CD), $('<td>').text([r.BRAND_NM, r.MODEL_NM].filter(Boolean).join(' ')),
				$('<td>').text(r.STATUS_CD === 'RENT' ? '대여' : '보관'), $('<td>').text(r.START_DT || ''), $('<td>').text(r.PURPOSE_NM || '')));
		});
	}

	function renderReport() {
		var m = reportModel(), $d = $('#repDoc').empty();
		var cell = function(tag, c, left) { var o = typeof c === 'object' ? c : { t: c }; return $('<' + tag + '>').text(o.t).toggleClass('l', !!left).toggleClass('bad', !!o.bad).toggleClass('muted', !!o.muted); };
		$d.append($('<div class="rp-head">').append($('<h2>').text(m.title), $('<div class="rp-meta">').append(m.meta.map(function(t) { return $('<span>').text(t); }))));
		$d.append($('<div class="rp-cards">').append(m.cards.map(function(c) { return $('<div class="rp-card">').toggleClass('bad', !!c[2]).append($('<span>').text(c[0]), $('<b>').text(c[1])); })));
		// 대시보드: 위 두 칸(종류별 막대+표 | 보관 위치별), 아래 전체 너비(특이사항)
		var box = function(s) {
			var $t = $('<table>').append($('<tr>').append(s.head.map(function(h) { return $('<th>').text(h); })));
			s.rows.forEach(function(r) { var cs = r.cells || r; $t.append($('<tr>').toggleClass('sum', !!r.sum).append(cs.map(function(c, i) { return cell('td', c, s.left.indexOf(i) >= 0); }))); });
			return $('<div class="rp-box">').append($('<div class="rp-sec">').text(s.title), $('<div class="table-responsive">').append($t));
		};
		var C = ['#0b6e8a', '#8cc8d8', '#f4a3a3'], max = Math.max.apply(null, m.chart.map(function(c) { return c[1] + c[2] + c[3]; }).concat(1));
		var $bars = $('<div class="rp-bars">').append($('<div class="rp-leg">').append(['대여', '보관 정상', '보관 고장'].map(function(t, i) { return $('<span>').append($('<i>').css('background', C[i]), t); })));
		m.chart.forEach(function(c) {
			var $tr = $('<div class="tr">');
			[c[1], c[2], c[3]].forEach(function(n, i) { if (n) $tr.append($('<i>').css({ width: (n * 100 / max) + '%', background: C[i] }).attr('title', n)); });
			$bars.append($('<div class="rp-bar">').append($('<span>').text(c[0]), $tr, $('<span class="n">').text((c[1] + c[2] + c[3]) + '대 · 대여 ' + c[1] + ' · 보관 ' + (c[2] + c[3]))));
		});
		var b1 = box(m.sections[0]); b1.find('.rp-sec').after($bars);
		$d.append($('<div class="rp-grid">').append(b1, box(m.sections[1])), box(m.sections[2]));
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
		// 12/10 사용자: 셀렉트 대신 버튼(휴대폰에서도 바로 누르며 확인). 고른 버튼을 다시 누르면 미응답
		var $g = $('<div class="au-res" role="group">').attr('aria-label', r.EQP_NO + ' 응답상태');
		['OK', 'BAD', 'LOST'].forEach(function(k) {
			var on = r.RESULT_CD === k;
			$g.append($('<button type="button" class="au-rb">').addClass('rb-' + k).toggleClass('on', on).attr('aria-pressed', on).text(RESULT[k]).on('click', function() {
				var to = on ? 'NONE' : k;
				sticky[r.EQP_SQ] = sticky[r.EQP_SQ] || auTab; // 누른 줄은 이 탭에 남겨 연달아 누를 수 있게(탭을 바꾸면 정리)
				r.RESULT_CD = to; render(); // 바로 칠하고 저장 뒤 다시 읽음
				save(r, to, r.NOTE || '');
			}));
		});
		return $g;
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
		return $c; // 응답 특이사항(NOTE)은 줄 아래 따로(render)
	}

	/** 공통 엑셀(xlDrive.grid): 조사 목록(보관·대여 묶음, 결과 색) + 보고서 표마다 시트(종류별·보관 위치별·특이사항) */
	function downloadXl() {
		if (!current) return;
		var m = reportModel(), LOOK = { BAD: { bg: '#fde2e2', fg: '#b91c1c', b: true }, LOST: { bg: '#fde2e2', fg: '#b91c1c', b: true }, NONE: { fg: '#b45309' } };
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
		// 보고서 표(종류별·보관 위치별·특이사항)를 시트로. 숫자 글자는 숫자 칸, 이상·고장은 빨강, 합계 줄은 굵게
		var xc = function(c, sum) {
			var o = typeof c === 'object' ? c : { t: c }, v = /^\d+$/.test(o.t) ? Number(o.t) : o.t;
			return o.bad ? { v: v, fg: '#b91c1c', b: true } : sum ? { v: v, b: true } : o.muted ? { v: v, fg: '#888888' } : v;
		};
		var secs = m.sections.map(function(s) {
			return { name: s.title.replace(/^\d+\.\s*/, ''), title: m.title + ' · ' + s.title.replace(/^\d+\.\s*/, ''), head: s.head, rows: s.rows.map(function(r) { var cs = r.cells || r; return cs.map(function(c) { return xc(c, !!r.sum); }); }) };
		});
		xlDrive.grid([
			{ name: '조사 목록', title: m.title + '  (' + m.meta.join(' · ') + ')', head: ['사용자·위치', '장비번호', '구분', '모델', '결과', '확인자', '확인일시', '응답 메모', '장비 메모'], rows: list, freeze: 2 }
		].concat(secs), m.title).then(function(b) { xlDrive.save(b, m.title); }).catch(function() { bootbox.alert('엑셀을 만들지 못했습니다. 다시 로그인한 뒤 해 주세요.'); });
	}
	</script>
</body>
</html>
