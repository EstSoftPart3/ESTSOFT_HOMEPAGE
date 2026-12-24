<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_head.jspf"%>
<link rel="stylesheet" href="/resources/bo/plugins/fullcalendar/main.min.css">
<link rel="stylesheet" href="/resources/bo/plugins/fullcalendar-daygrid/main.min.css">
<link rel="stylesheet" href="/resources/bo/plugins/fullcalendar-timegrid/main.min.css">
<style>
	#calView { position: relative; padding: 0 14px 14px; }
	/* 일정: 연한 바탕 + 왼쪽 굵은 띠(결과 색), 진한 글씨 */
	#calView .fc-event { cursor: pointer; font-size: 13px; line-height: 1.4; color: #212529 !important; border-width: 0 0 0 4px !important; border-radius: 4px; box-shadow: 0 1px 2px rgba(0,0,0,.15); padding: 1px 3px; }
	#calView .fc-event .fc-time { color: #495057; font-weight: 600; font-size: 12px; }
	#calView .fc-event .ic-name { font-weight: 700; }
	#calView .fc-day-grid-event .fc-content { white-space: normal; }
	/* 이름 아래 작은 한 줄: 지원대상 · 지원방법 · 추천자. 칸 높이는 그대로 두고,
	   주별은 시간을 왼쪽 시간축이 보여 주므로 일정 안 시간은 빼고(툴팁에는 있음) 이름 1줄 + 작은 줄 1줄(넘치면 말줄임)이 1시간 일정에 들어가게 한다.
	   좁아져 줄어든 일정은 마우스를 올리면 그 일정만 넓게 펼쳐 다 보인다 */
	#calView .ic-sub { display: block; font-size: 11px; line-height: 15px; font-weight: 400; color: #495057; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
	#calView .ic-name { word-break: keep-all; }
	#calView .fc-time-grid-event .fc-content { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
	#calView .fc-time-grid-event .fc-time { display: none; }
	#calView .fc-time-grid-event:hover { z-index: 10 !important; bottom: auto !important; min-height: 44px; min-width: 170px; box-shadow: 0 4px 12px rgba(0,0,0,.3); }
	#calView .fc-time-grid-event:hover .fc-content, #calView .fc-time-grid-event:hover .ic-sub { white-space: normal; max-height: none; }
	#calView .fc-day-grid-event { position: relative; }
	/* 합격자 일정은 세 줄(이름 / 지원대상·경로·추천도·이전경력 / 인근역·지방가능)이라 1시간에 세 줄이 들어가게 30분 칸을 조금 키운다 */
	#calView .fc-time-grid .fc-slats td { height: 26px; }
	#calView .ic-copy { position: absolute; top: 1px; right: 2px; z-index: 2; display: none; padding: 0 3px; font-size: 11px; line-height: 15px; background: #fff; border: 1px solid #0d6efd; border-radius: 3px; cursor: pointer; }
	#calView .fc-event:hover .ic-copy, #calView .ic-copy:focus { display: block; }
	/* 스킬 줄은 마우스를 올려 일정이 펼쳐질 때만 */
	#calView .ic-sub.ic-skill { display: none; }
	#calView .fc-event:hover .ic-sub.ic-skill { display: block; white-space: normal; }
	/* 상세 창 맨 위 진행 상태(참석·결과·채용 진행) 상자 */
	.ed-top { background: #f1f6fb; border: 1px solid #dbe7f3; border-radius: 8px; padding: 6px 10px 0; margin: 0 0 10px; }
	#calView .fc-event.ic-cancel { background: #f8f9fa !important; border: 1px dashed #adb5bd !important; border-left-width: 4px !important; }
	#calView .fc-event.ic-cancel .ic-name { text-decoration: line-through; color: #6c757d; }
	.ic-badge, .ic-chip { display: inline-block; font-size: 11px; font-weight: 700; line-height: 16px; padding: 0 5px; margin-right: 3px; border-radius: 3px; color: #fff; vertical-align: 1px; white-space: nowrap; }
	.ic-chip { border-radius: 8px; margin: 0 0 0 3px; }
	.ic-NEW { background: #0d6efd; } .ic-EXP { background: #6f42c1; }
	.ic-ATTEND { background: #198754; } .ic-CANCEL, .ic-ABSENT { background: #6c757d; } .ic-CHANGE { background: #0dcaf0; color: #212529; }
	.ic-PASS { background: #198754; } .ic-FAIL { background: #dc3545; } .ic-HOLD { background: #fd7e14; }
	.ic-chip.ic-ATTEND { background: #fff; color: #198754; box-shadow: inset 0 0 0 1px #198754; }
	.ic-chip.ic-st { background: #fff; color: #6c757d; box-shadow: inset 0 0 0 1px currentColor; }
	.ic-st.t-good { color: #198754; } .ic-st.t-bad { color: #dc3545; } .ic-st.t-warn { color: #d9480f; } .ic-st.t-info { color: #0a7ea4; }
	#calView.is-file-over { outline: 2px dashed #28a745; outline-offset: -4px; }
	.ic-drop { position: absolute; z-index: 5; pointer-events: none; border: 2px dashed #28a745; background: rgba(40,167,69,.12); border-radius: 4px; color: #1e7e34; font-size: 12px; font-weight: 700; display: flex; align-items: center; justify-content: center; }
	#editForm .ic-auto { background: #e8f5e9; }
	/* 면접결과 기록(칩): 모집관리 인터뷰 기록과 같은 모양 */
	.in-rowsub { display: inline-block; max-width: 240px; margin-left: 6px; vertical-align: bottom; font-size: 11px; color: #868e96; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
	.in-kv { display: grid; grid-template-columns: 110px 1fr; gap: 8px 10px; align-items: start; }
	.in-kv > label { margin: 0; padding-top: 3px; font-size: 13px; font-weight: 700; }
	.in-help { grid-column: 1 / -1; font-size: 11.5px; color: #868e96; }
	.in-chip { border: 1px solid #ced4da; background: #fff; border-radius: 999px; padding: 2px 12px; font-size: 12.5px; }
	.in-chip[aria-pressed=true] { background: #0b6e8a; border-color: #0b6e8a; color: #fff; font-weight: 700; }
	.in-kv.editing .in-chip:not(.in-add) { border-color: #fa5252; color: #c92a2a; } .in-kv.editing .in-chip:not(.in-add)::after { content: ' ✕'; }
	@media (max-width: 575px) { .in-kv { grid-template-columns: 1fr; } .in-kv > label { padding-top: 6px; } }
	/* 면접자 창 탭 */
	.ed-tabs { display: flex; flex-wrap: wrap; gap: 2px; border-bottom: 2px solid #dee2e6; margin-bottom: 12px; }
	.ed-tab { border: 0; background: none; padding: 6px 14px; font-size: 13.5px; color: #495057; border-bottom: 3px solid transparent; margin-bottom: -2px; }
	.ed-tab.active { color: #0b6e8a; font-weight: 700; border-bottom-color: #0b6e8a; }
	.ed-tab .dot { display: inline-block; font-size: 11px; margin-left: 4px; color: #198754; } .ed-tab .dot.none { color: #adb5bd; }
	.ed-doc iframe { width: 100%; height: 70vh; border: 1px solid #dee2e6; border-radius: 4px; }
	.ed-doc .doc-html { max-height: 70vh; overflow: auto; border: 1px solid #dee2e6; border-radius: 4px; padding: 12px 16px; font-size: 13px; }
	.ed-doc .doc-html table { border-collapse: collapse; margin: 6px 0; width: 100%; word-break: keep-all; overflow-wrap: break-word; } .ed-doc .doc-html td { border: 1px solid #ced4da; padding: 3px 6px; vertical-align: top; }
	.ed-drop { border: 2px dashed #adb5bd; border-radius: 8px; padding: 48px 16px; text-align: center; color: #6c757d; }
	.ed-drop.over { border-color: #28a745; background: rgba(40,167,69,.08); color: #1e7e34; }
	.in-sec { grid-column: 1 / -1; font-size: 13px; font-weight: 700; color: #0b6e8a; border-top: 1px solid #e3edf2; padding-top: 10px; margin-top: 4px; }
	.in-sec:first-of-type { border-top: 0; margin-top: 0; }
	.in-auto, .in-auto .in-chip[aria-pressed=true] { box-shadow: 0 0 0 2px #8fd19e; } input.in-auto, textarea.in-auto { background: #e8f5e9; }
	/* 프로젝트 카드: 두 칸을 다 쓰고, 펼친 카드만 진하게 */
	.in-wide { grid-column: 1 / -1; }
	.in-prj { border: 1px solid #dee2e6; border-radius: 8px; margin-bottom: 6px; background: #fff; }
	.in-prj.open { border-color: #0b6e8a; box-shadow: 0 0 0 1px #0b6e8a; }
	.in-prj-head { display: flex; align-items: center; gap: 6px; padding: 7px 8px; }
	.in-prj-no { flex: none; min-width: 22px; height: 22px; line-height: 22px; border-radius: 11px; text-align: center; font-size: 12px; font-weight: 700; background: #e9ecef; color: #495057; }
	.in-prj.open .in-prj-no { background: #0b6e8a; color: #fff; }
	.in-prj-per { display: flex; align-items: center; gap: 4px; flex: none; } .in-prj-per input[type=month] { width: 138px; }
	.in-prj-sum { padding: 0 8px 7px 36px; font-size: 12px; line-height: 1.6; }
	.in-prj-body { border-top: 1px dashed #ced4da; padding: 8px; }
	/* 업무·포지션·기술 묶음: 왼쪽 색 띠 + 이름 */
	.in-grp { --g: #0b6e8a; display: grid; grid-template-columns: 62px 1fr; border: 1px solid #e3e8ec; border-left: 4px solid var(--g); border-radius: 6px; background: #fff; }
	.in-grp + .in-grp { margin-top: 6px; } .in-kv > .in-grp + .in-grp { margin-top: 0; }
	.in-grp-t { display: flex; align-items: center; justify-content: center; font-size: 13px; font-weight: 700; color: var(--g); background: #f8f9fa; border-radius: 0 0 0 2px; }
	.in-grp > .in-kv { padding: 8px 10px; grid-template-columns: 90px 1fr; }
	.g-edu { --g: #2b8a3e; } .g-cert { --g: #a61e4d; } .g-work { --g: #b35c00; } .g-pos { --g: #6f42c1; } .g-tech { --g: #0b6e8a; }
	/* 자격증: 고른 것마다 취득일 칸 */
	.in-certs { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 6px; }
	.in-cert { display: flex; align-items: center; gap: 6px; border: 1px solid #dee2e6; border-radius: 6px; background: #f8f9fa; padding: 4px 6px 4px 10px; font-size: 12.5px; }
	.in-cert input { width: 118px; }
	.in-sch { display: grid; grid-template-columns: 2fr 2fr 1fr 1fr; gap: 4px; } .in-sch-h { font-size: 11px; color: #868e96; padding-left: 2px; }
	@media (max-width: 575px) { .in-sch { grid-template-columns: 1fr 1fr; } .in-sch-h, .in-sch-l { display: none; } }
	/* 올려야 할 서류 안내 */
	.doc-need { display: flex; flex-wrap: wrap; align-items: center; gap: 6px 10px; border: 1px solid #ffc9c9; background: #fff5f5; color: #c92a2a; border-radius: 6px; padding: 7px 12px; margin-bottom: 12px; font-size: 13px; }
	.ed-tab .dot.need { color: #fff; background: #e03131; border-radius: 3px; padding: 0 5px; }
	.in-prj-sum .in-tag { flex: none; color: var(--g); font-weight: 700; margin-right: 6px; }
	@media (max-width: 767px) { .in-prj-head { flex-wrap: wrap; } .in-prj-head > input { flex: 1 1 70%; } }
	@media (max-width: 575px) { .in-grp, .in-grp > .in-kv { grid-template-columns: 1fr; } .in-grp-t { justify-content: flex-start; padding: 4px 10px; } .in-prj-sum { padding-left: 8px; } }
	.in-same { font-size: 11px; color: #868e96; font-weight: 400; display: block; }
	/* 기본 정보 탭 위 면접결과 요약 카드 */
	.nc { border: 1px solid #cfe3ea; background: #f5fafc; border-radius: 8px; padding: 8px 12px; margin-bottom: 12px; font-size: 12.5px; }
	.nc-head { display: flex; align-items: center; gap: 8px; margin-bottom: 4px; } .nc-head b { font-size: 13px; }
	.nc-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(230px, 1fr)); gap: 2px 14px; }
	.nc-grid span { color: #6c757d; margin-right: 4px; }
	/* 대시보드: 전체 칸(기존) 아래에 신입·경력 단계 막대와 지원방법별 표 */
	.dash-sec { font-size: 12px; font-weight: 700; color: #333; margin: 12px 0 6px; padding-top: 10px; border-top: 1px solid #eef2f5; }
	.dash-split { display: grid; grid-template-columns: repeat(auto-fit, minmax(260px, 1fr)); gap: 10px; }
	.dash-card { border: 1px solid #e3edf2; border-radius: 8px; padding: 10px 12px; }
	.dash-card-head { display: flex; align-items: baseline; gap: 8px; margin-bottom: 6px; }
	.dash-card-head b { font-size: 18px; }
	.dash-card-head .small { color: #666; }
	.dash-step { display: grid; grid-template-columns: 56px 1fr 92px; align-items: center; gap: 6px; font-size: 12px; margin: 4px 0; }
	.dash-bar { height: 10px; background: #eef3f6; border-radius: 5px; overflow: hidden; }
	.dash-bar > i { display: block; height: 100%; border-radius: 5px; }
	.dash-step .v { text-align: right; white-space: nowrap; } .dash-step .v small { color: #777; }
	.dash-route th, .dash-route td { font-size: 12px; text-align: right; white-space: nowrap; } .dash-route th:first-child, .dash-route td:first-child { text-align: left; }
	.dash-route tr.dash-total td { font-weight: 700; border-top: 2px solid #dee2e6; }
</style>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_open.jspf"%>
				<div class="card-header d-flex align-items-center">
					<h3 class="card-title bTitle"><b>면접 관리</b></h3>
					<%-- 대시보드는 팝업으로 연다 --%>
					<div class="bo-actions"><button type="button" class="btn btn-sm btn-outline-secondary mr-1" id="btnFillAll" title="올해 면접자 중 서류가 있는 사람의 면접결과 빈 칸과 빠진 기술을 채워 저장해요">📎 서류에서 전체 채우기</button><button type="button" class="btn btn-sm btn-outline-primary" id="btnDash"><i class="fas fa-chart-bar" aria-hidden="true"></i> 대시보드</button></div>
				</div>

				<div class="card-body">
					<%-- 검색필터 한 영역(bo-flt, 공통): 1줄 연·월·주차·결과 탭·검색·도구, 2줄 드롭다운 --%>
					<div class="bo-flt">
						<div class="flt-row">
							<select id="yearSel" class="form-control form-control-sm flt-keep" aria-label="연도"></select>
							<select id="monthSel" class="form-control form-control-sm hr-filter-input flt-keep" aria-label="월"></select>
							<select id="weekSel" class="form-control form-control-sm hr-filter-input flt-keep" aria-label="주차"></select>
							<div class="cate-tabs flt-tabs" id="tabs" role="tablist" aria-label="면접 결과"></div>
							<input type="search" id="keyword" class="form-control form-control-sm flt-q" placeholder="이름·연락처·메모(모든 연도)" aria-label="검색 (이름·연락처·메모, 모든 연도)">
							<div class="flt-tool">
								<div class="btn-group btn-group-sm" id="viewSwitch" role="group" aria-label="보기 전환">
									<button type="button" class="btn btn-outline-secondary" data-view="list"><i class="fas fa-list"></i> 목록</button>
									<button type="button" class="btn btn-outline-secondary" data-view="cal"><i class="far fa-calendar-alt"></i> 캘린더</button>
								</div>
								<button type="button" class="btn btn-sm btn-outline-secondary" onclick="resetFilters();"><i class="fas fa-undo"></i> 필터 초기화</button>
							</div>
						</div>
						<div class="flt-row">
							<select id="fHire" class="form-control form-control-sm hr-filter-input" aria-label="구분"></select>
							<select id="fRoute" class="form-control form-control-sm hr-filter-input" aria-label="경로"></select>
							<select id="fAttend" class="form-control form-control-sm hr-filter-input" aria-label="참석"></select>
							<select id="fNotice" class="form-control form-control-sm hr-filter-input" aria-label="통보"></select>
							<select id="fJoin" class="form-control form-control-sm hr-filter-input" aria-label="입사"></select>
						</div>
					</div>

					<div class="cal-panel">
						<div id="calView" style="display:none;">
							<div class="small text-muted mb-1" style="font-size:11.5px;">빈 시간을 누르면 새 면접자를, 이력서(PDF)·프로필(워드·PDF)을 시간 칸에 끌어 놓으면(함께 놓아도 돼요) 내용을 채워 새 면접자 창을 열어요. 일정을 끌면 면접일시가 바로 바뀌어요.</div>
							<div id="calendar"></div>
						</div>
						<div class="table-responsive" id="listView">
							<table data-no-card class="table table-sm table-hover cal-table mb-0">
								<thead id="listHead"></thead>
								<tbody id="listBody"></tbody>
							</table>
						</div>
					</div>
					<%-- 대시보드는 위 버튼 → 팝업. 내용은 숨긴 자리에서 계속 그려 두고 팝업에 옮겨 보인다 --%>
					<div id="dashBox" hidden>
						<div class="hr-dash-title" id="dashTitle"></div>
						<div class="hr-dash-cond" id="dashCond"></div>
						<div class="hr-dash" id="dashStats"></div>
						<div class="dash-sec">신입 · 경력</div>
						<div class="dash-split" id="dashSplit"></div>
						<div class="dash-sec">지원방법별</div>
						<div class="table-responsive"><table class="table table-sm dash-route mb-2"><thead><tr><th>지원방법</th><th>신입</th><th>경력</th><th>예정</th><th>참석</th><th>합격</th><th>출근확정</th><th>합격률</th></tr></thead><tbody id="dashRoute"></tbody></table></div>
						<div class="text-right">
							<button type="button" class="btn btn-sm btn-outline-primary" id="btnCopyDash" onclick="copyDash();"><i class="far fa-copy"></i> <span>보고 내용 복사</span></button>
						</div>
					</div>
				</div>
			<%@ include file="/WEB-INF/jsp/bo/boinclude/page_close.jspf"%>

	<div class="modal fade" id="editModal" tabindex="-1" role="dialog" aria-labelledby="editTitle" aria-hidden="true">
		<div class="modal-dialog modal-xl" role="document">
			<div class="modal-content">
				<div class="modal-header">
					<h5 class="modal-title" id="editTitle">면접자</h5>
					<input type="file" id="docFile" class="d-none" accept="application/pdf,.pdf" aria-label="파일 선택">
					<button type="button" class="close" data-dismiss="modal" aria-label="닫기"><span aria-hidden="true">&times;</span></button>
				</div>
				<form id="editForm" onsubmit="saveEdit(); return false;">
					<%-- 탭: 기본 정보 · 면접결과 · 이력서 · 프로필 · 포트폴리오. 서류 탭은 있으면 미리보기, 없으면 끌어 놓기·올리기 칸 --%>
					<div class="modal-body">
						<div class="ed-tabs" id="editTabs" role="tablist" aria-label="면접자 창">
							<button type="button" class="ed-tab active" role="tab" aria-selected="true" data-pane="info">기본 정보</button>
							<button type="button" class="ed-tab" role="tab" aria-selected="false" data-pane="note">📝 면접결과</button>
							<button type="button" class="ed-tab" role="tab" aria-selected="false" data-pane="RESUME">이력서</button>
							<button type="button" class="ed-tab" role="tab" aria-selected="false" data-pane="PROFILE">프로필</button>
							<button type="button" class="ed-tab" role="tab" aria-selected="false" data-pane="PORTFOLIO">포트폴리오</button>
						</div>
						<div class="doc-need" id="docNeed" role="status" hidden></div>
						<div class="ed-pane" data-pane="info"><div class="form-row ed-top" id="editTop"></div><div id="noteCard"></div><div class="form-row" id="editFields"></div></div>
						<div class="ed-pane" data-pane="note" hidden><div id="notePane"></div></div>
						<div class="ed-pane ed-doc" data-pane="RESUME" hidden></div>
						<div class="ed-pane ed-doc" data-pane="PROFILE" hidden></div>
						<div class="ed-pane ed-doc" data-pane="PORTFOLIO" hidden></div>
					</div>
					<div class="modal-footer">
						<button type="button" class="btn btn-sm btn-outline-danger mr-auto" id="btnDelete" onclick="deleteEdit();">삭제</button>
						<button type="button" class="btn btn-sm btn-outline-primary" id="btnTrainee" onclick="toTrainee();">교육생으로 등록</button>
					<button type="button" class="btn btn-sm btn-outline-primary" id="btnWait" onclick="toWait();">대기자로 등록</button>
					<span class="small text-muted align-self-center" id="waitDone" style="display:none;">대기자로 등록됨 (직원관리 대기 탭)</span>
						<button type="submit" class="btn btn-sm btn-primary">저장</button>
					</div>
				</form>
			</div>
		</div>
	</div>

	<%@ include file="/WEB-INF/jsp/bo/boinclude/page_script.jspf"%>
	<script src="/resources/bo/plugins/fullcalendar/main.min.js"></script>
	<script src="/resources/bo/plugins/fullcalendar/locales-all.min.js"></script>
	<script src="/resources/bo/plugins/fullcalendar-daygrid/main.min.js"></script>
	<script src="/resources/bo/plugins/fullcalendar-timegrid/main.min.js"></script>
	<script src="/resources/bo/plugins/fullcalendar-interaction/main.min.js"></script>

	<script>
	// 면접시간 선택지: 09:00 ~ 18:00, 30분 간격. 이전에 다른 값으로 넣은 시간은 hrControl·hrFillForm 이 선택지에 덧붙인다
	var TIME_VALUES = { '': '' };
	for (var m = 9 * 60; m <= 18 * 60; m += 30) {
		var hhmm = ('0' + Math.floor(m / 60)).slice(-2) + ':' + ('0' + (m % 60)).slice(-2);
		TIME_VALUES[hhmm] = hhmm;
	}
	var SECTIONS = [
		// 자주 고치는 진행 상태(참석·결과·채용 진행)는 맨 위에 따로
		['진행 상태', [
			['ATTEND_ST', '참석', 2, { code: 'HR_ATTEND' }], ['RESULT_ST', '결과', 2, { code: 'HR_RESULT' }],
			['NOTICE_ST', '합격통보', 3, { code: 'HR_NOTICE' }], ['JOIN_ST', '입사여부', 2, { code: 'HR_JOIN' }], ['JOIN_DT', '출근일자', 3, 'date']
		]],
		['기본정보', [
			['APLY_NM', '이름 *', 3], ['HIRE_CD', '구분', 2, { code: 'HR_HIRE' }], ['GENDER', '성별', 2, { code: 'HR_GENDER' }], ['AGE', '나이', 2], ['PHONE', '연락처', 3],
			['EDU', '최종학력', 3], ['EDU_MAJOR', '학과(전공)', 5], ['EDU_ENTR_YR', '입학년도', 2], ['EDU_GRAD_YR', '졸업년도', 2],
			['HOBBY', '취미', 6], ['SPECIALTY', '특기', 6],
			['LANG', '외국어', 12, { multi: 'HR_LANG' }], ['LANG_NOTE', '외국어 수준', 12],
			['ADDR', '주소지', 6], ['STATION', '인근 지하철역', 6],
			['CAREER', '이전경력', 12]
		]],
		['면접 정보', [
			['INTV_DT', '면접일자', 4, 'date'], ['INTV_TM', '면접시간', 4, { values: TIME_VALUES }], ['APLY_TARGET', '지원대상', 4],
			['APLY_ROUTE', '지원방법', 4, { code: 'HR_ROUTE' }], ['REFERRER', '추천자명', 4], ['LOCAL_YN', '지방 가능', 4, { code: 'HR_LOCAL' }],
			['SALARY', '계약 예정 급여 (만원)', 12]
		]]
	];
	// 비고는 메모로 옮겼다. 목록 💬 버튼과 상세 창 아래 메모 칸에서 쌓는다
	var MEMO_API = hrMemoApi('/admin/hr/', 'interview');
	var FIELDS = [].concat.apply([], SECTIONS.map(function(s) { return s[1]; }));
	var TABS = [
		['', '전체', function() { return true; }],
		['PASS', '합격', function(r) { return r.RESULT_ST === 'PASS'; }],
		['FAIL', '불합격', function(r) { return r.RESULT_ST === 'FAIL'; }],
		['HOLD', '보류', function(r) { return r.RESULT_ST === 'HOLD'; }],
		['JOIN', '입사', function(r) { return r.JOIN_ST === 'JOIN'; }]
	];
	function codeCol(title, width, key, grp, show) {
		return { t: title, w: width, sort: true, field: key, type: { code: grp }, v: function(r) { return hrCodeName(grp, r[key]); }, show: show };
	}
	function textCol(title, width, field, sort, type) {
		return { t: title, w: width, sort: sort, field: field, type: type, v: function(r) { return r[field]; } };
	}
	// 목록 칸. field: 바로 고칠 컬럼, type: 입력 종류, sort: 제목으로 정렬. v 는 정렬 값, show 는 화면 표시(없으면 v)
	var COLS = [
		textCol('면접일자', 135, 'INTV_DT', true, 'date'),
		textCol('시간', 95, 'INTV_TM', true, { values: TIME_VALUES }),
		codeCol('구분', 75, 'HIRE_CD', 'HR_HIRE'),
		{ t: '이름', w: 140, sort: true, field: 'APLY_NM', v: function(r) { return r.APLY_NM; },
			show: function(r) { return r.APLY_NM + (r.GENDER ? ' (' + hrCodeName('HR_GENDER', r.GENDER) + (r.AGE ? ', ' + r.AGE : '') + ')' : '') + (r.TRN_SQ ? ' · 교육생' : ''); } },
		textCol('연락처', 120, 'PHONE'),
		codeCol('경로', 130, 'APLY_ROUTE', 'HR_ROUTE', function(r) { return hrCodeName('HR_ROUTE', r.APLY_ROUTE) + (r.REFERRER ? ' (' + r.REFERRER + ')' : ''); }),
		codeCol('참석', 80, 'ATTEND_ST', 'HR_ATTEND'),
		codeCol('결과', 80, 'RESULT_ST', 'HR_RESULT'),
		codeCol('통보', 90, 'NOTICE_ST', 'HR_NOTICE'),
		codeCol('입사', 90, 'JOIN_ST', 'HR_JOIN'),
		textCol('출근일', 135, 'JOIN_DT', true, 'date'),
		{ t: '메모', w: 70, memo: true, v: function(r) { return r.MEMO_CNT; } }
	];
	var NONE = '__NONE';
	// 결과는 탭, 이름·연락처·메모는 검색, 날짜는 연도로 찾으므로 필터에서 뺀다
	var FILTERS = [['#fHire', 'HIRE_CD', 'HR_HIRE'], ['#fRoute', 'APLY_ROUTE', 'HR_ROUTE'], ['#fAttend', 'ATTEND_ST', 'HR_ATTEND'], ['#fNotice', 'NOTICE_ST', 'HR_NOTICE'], ['#fJoin', 'JOIN_ST', 'HR_JOIN']];
	// 목록 칸 색. 코드 없는 값은 색을 넣지 않는다
	var TONES = {
		ATTEND_ST: { ATTEND: 'good', CANCEL: 'mute', ABSENT: 'bad', CHANGE: 'warn' },
		RESULT_ST: { PASS: 'good', FAIL: 'bad', HOLD: 'warn', CANCEL: 'mute' },
		NOTICE_ST: { WAIT: 'mute', NOTIFIED: 'info', REPLY_WAIT: 'warn', CONFIRM: 'good', REJECT: 'bad' },
		JOIN_ST: { JOIN: 'good', REJECT: 'bad', JOIN_CANCEL: 'bad', NO_REPLY: 'warn', UNDECIDED: 'mute' },
		JOIN_DT: {}
	};
	// 쓸 필요 없는 칸은 회색, 써야 하는데 비어 있는 칸은 노란색
	function toneOf(r, field) {
		if (field !== 'ATTEND_ST') {
			if (r.ATTEND_ST !== 'ATTEND') return 'mute';
			if (field !== 'RESULT_ST') {
				if (r.RESULT_ST === 'HOLD') return 'warn';
				if (r.RESULT_ST !== 'PASS') return 'mute';
			}
		}
		if (field === 'JOIN_DT') return r.JOIN_DT ? 'good' : r.JOIN_ST === 'JOIN' ? 'warn' : 'mute';
		return r[field] ? TONES[field][r[field]] : 'warn';
	}
	function paintTones($tr, r) {
		COLS.forEach(function(c, i) {
			if (TONES[c.field]) $tr.children().eq(i).attr('data-tone', toneOf(r, c.field) || null);
		});
	}
	var rows = [], shown = [], current = '', editing = null, sortCol = 0, sortDir = -1;

	$(function() {
		load();
		$('#yearSel').on('change', function() { fillWeeks(); render(); });
		$('#monthSel').on('change', fillWeeks);
		$('#keyword').on('input', render);
	});

	// 월~일 한 주는 날짜가 더 많이 든 달의 주차다. 목요일이 든 달과 같다
	function monthWeeks(y, mon) {
		var thu = moment([y, mon - 1, 1]), weeks = [];
		thu.add((4 - thu.day() + 7) % 7, 'days');
		while (thu.month() === mon - 1) {
			weeks.push([thu.clone().subtract(3, 'days'), thu.clone().add(3, 'days')]);
			thu.add(7, 'days');
		}
		return weeks;
	}

	// 처음 보여 줄 주의 목요일(그 주가 속한 달을 정한다). 주말이면 지난주다
	function startThu() {
		var d = moment();
		if (d.isoWeekday() > 5) d.subtract(7, 'days');
		return d.isoWeekday(4);
	}

	// 주가 다른 달에 걸치면 달까지 적는다
	function weekRange(w) {
		var format = w[0].month() === w[1].month() ? 'D일' : 'M월 D일';
		return w[0].format(format) + '~' + w[1].format(format);
	}

	function fillWeeks() {
		var y = $('#yearSel').val(), mon = $('#monthSel').val();
		var $w = $('#weekSel').empty().append('<option value="">전체</option>').prop('disabled', !y || !mon);
		if (y && mon) monthWeeks(+y, +mon).forEach(function(w, i) {
			$w.append($('<option>').val(w[0].format('YYYY-MM-DD') + '|' + w[1].format('YYYY-MM-DD')).text((i + 1) + '주차(' + weekRange(w) + ')'));
		});
	}

	function inWeek(dt, week) {
		var w = week.split('|');
		return !!dt && dt >= w[0] && dt <= w[1];
	}

	// 보고 제목과 그 밖의 검색 조건. 검색어가 있으면 render 처럼 연도·월·주차를 보지 않는다
	function dashTitle() {
		var kw = $.trim($('#keyword').val()), y = $('#yearSel').val(), mon = $('#monthSel').val(), week = $('#weekSel').val();
		// 주차 옵션 "1주차(2일~8일)" 의 기간은 제목 끝으로 보낸다: 2026년 11월 1주차 신입 채용현황(2일~8일)
		var wk = (!kw && week ? $('#weekSel option:selected').text() : '').match(/^([^(]*)(\(.*\))?$/) || ['', '', ''];
		var title = kw ? '' : [y && y + '년', mon && +mon + '월', wk[1]].filter(Boolean).join(' ');
		var conds = kw ? ['검색어: ' + kw] : [];
		// 구분은 제목(신입/경력 채용현황)에 넣으므로 조건 줄에서는 뺀다
		var hire = { NEW: '신입 ', EXP: '경력 ' }[$('#fHire').val()] || '';
		FILTERS.forEach(function(f) {
			if (f[0] !== '#fHire' && $(f[0]).val()) conds.push($('label[for=' + f[0].substr(1) + ']').text() + ': ' + $(f[0]).find('option:selected').text());
		});
		return { title: (title || '전체 기간') + ' ' + hire + '채용현황' + (wk[2] || ''), conds: conds.join(' / ') };
	}

	// 코드별 인원. 코드가 없거나 지워진 값은 미입력으로 묶어 합계를 맞춘다
	function breakdown(list, field, grp) {
		if (!list.length) return '';
		var parts = [], counted = 0;
		(HR_CODES[grp] || []).forEach(function(o) {
			var n = list.filter(function(r) { return r[field] === o.CD; }).length;
			counted += n;
			if (n) parts.push(o.NM + n);
		});
		if (list.length > counted) parts.push('미입력' + (list.length - counted));
		return parts.join(', ');
	}

	// 메모(위가 첫 메모)의 첫 줄만 쓴다. 가져오기 때 붙은 [원본 …] 메모는 건너뛴다
	function rosterLine(r, i) {
		var who = [hrCodeName('HR_GENDER', r.GENDER), r.AGE].filter(Boolean).join(',');
		var info = [who, r.PHONE, hrCodeName('HR_ROUTE', r.APLY_ROUTE)].filter(Boolean).join(', ');
		var memo = (r.MEMO || '').split('\n').map(function(l) { return $.trim(l); }).filter(function(l) { return l && l.indexOf('[원본 ') !== 0; })[0];
		return (i + 1) + '. ' + r.APLY_NM + (info ? '(' + info + ')' : '') + '\n비고 : ' + (memo || '없음');
	}

	function dashCounts(list) {
		var pass = list.filter(function(r) { return r.RESULT_ST === 'PASS'; });
		var absent = list.filter(function(r) { return r.ATTEND_ST !== 'ATTEND'; });
		// 출근일이 있으면 출근확정이다
		var joined = list.filter(function(r) { return r.JOIN_DT; });
		var passJoined = pass.filter(function(r) { return r.JOIN_DT; }).length;
		return {
			total: list.length,
			attend: list.length - absent.length,
			attendDetail: breakdown(absent, 'ATTEND_ST', 'HR_ATTEND'),
			pass: pass.length,
			detail: [passJoined && '출근확정' + passJoined, breakdown(pass.filter(function(r) { return !r.JOIN_DT; }), 'JOIN_ST', 'HR_JOIN')].filter(Boolean).join(', '),
			hold: list.filter(function(r) { return r.RESULT_ST === 'HOLD'; }).length,
			join: joined.length,
			joinNames: joined.map(function(r) { return r.APLY_NM; }).join(', '),
			roster: joined.map(rosterLine).join('\n\n')
		};
	}

	function dashText(s, t) {
		function withDetail(n, detail) { return n + (detail ? '(' + detail + ')' : ''); }
		return [t.title].concat(t.conds ? ['(' + t.conds + ')'] : [], ['예정 : ' + s.total, '참석 : ' + withDetail(s.attend, s.attendDetail), '합격 : ' + withDetail(s.pass, s.detail), '보류 : ' + s.hold]).join('\n') + '\n\n' + (s.roster ? '출근확정 :\n' + s.roster : '출근확정 : 0');
	}

	// 보고 복사: 구분을 골랐으면 그 구분 하나, 아니면 신입·경력(구분 없는 사람이 있으면 '구분 없음'도) 블록을 차례로 — 블록마다 기존 문구 그대로, 제목만 「… 신입 채용현황」
	function dashReport(list, t) {
		if ($('#fHire').val()) return dashText(dashCounts(list), t);
		var codes = HR_CODES.HR_HIRE || [];
		var groups = codes.map(function(o) { return [o.NM, list.filter(function(r) { return r.HIRE_CD === o.CD; })]; });
		var noHire = list.filter(function(r) { return !codes.some(function(o) { return o.CD === r.HIRE_CD; }); });
		if (noHire.length) groups.push(['구분 없음', noHire]);
		return groups.map(function(g) { return dashText(dashCounts(g[1]), { title: t.title.replace('채용현황', g[0] + ' 채용현황'), conds: t.conds }); }).join('\n\n\n');
	}

	function pct(n, of) { return of ? Math.round(n * 100 / of) + '%' : '-'; }
	function withRate(rate, detail) { return [rate, detail].filter(Boolean).join(' · '); }

	// 예정 → 참석 → 합격 → 출근확정 막대. 비율은 바로 앞 단계 대비(참석률·합격률·확정률)
	function dashCard(name, list) {
		var s = dashCounts(list), $c = $('<div class="dash-card">');
		$('<div class="dash-card-head">').append($('<span>').text(name), $('<b>').text(s.total + '명'),
			$('<span class="small">').text('보류 ' + s.hold + (s.total ? ' · 최종 확정률 ' + pct(s.join, s.total) : ''))).appendTo($c);
		[['예정', s.total, '', '#6c8ebf'], ['참석', s.attend, pct(s.attend, s.total), '#0d6efd'], ['합격', s.pass, pct(s.pass, s.attend), '#198754'], ['출근확정', s.join, pct(s.join, s.pass), '#6f42c1']].forEach(function(st) {
			$('<div class="dash-step">').append($('<span>').text(st[0]),
				$('<div class="dash-bar">').append($('<i>').css({ width: (s.total ? st[1] * 100 / s.total : 0) + '%', background: st[3] })),
				$('<span class="v">').text(st[1] + ' ').append($('<small>').text(st[2]))).appendTo($c);
		});
		return $c;
	}

	function renderDash() {
		var s = dashCounts(shown), t = dashTitle(), $box = $('#dashStats').empty();
		$('#dashTitle').text(t.title);
		$('#dashCond').text(t.conds);
		[['예정', s.total], ['참석', s.attend, withRate(s.total && '참석률 ' + pct(s.attend, s.total), s.attendDetail)], ['합격', s.pass, withRate(s.attend && '합격률 ' + pct(s.pass, s.attend), s.detail)],
			['보류', s.hold], ['출근확정', s.join, withRate(s.pass && '확정률 ' + pct(s.join, s.pass), s.joinNames)]].forEach(function(t) {
			$('<div class="hr-dash-item">').append($('<div class="hr-dash-label">').text(t[0])).append($('<div class="hr-dash-num">').text(t[1]))
				.append($('<div class="hr-dash-sub">').text(t[2] || '')).appendTo($box);
		});
		// 신입·경력 나눠 보기. 구분이 비어 있는 면접자가 있으면 '구분 없음' 칸을 더한다
		var $split = $('#dashSplit').empty();
		(HR_CODES.HR_HIRE || []).forEach(function(o) { $split.append(dashCard(o.NM, shown.filter(function(r) { return r.HIRE_CD === o.CD; }))); });
		var noHire = shown.filter(function(r) { return !(HR_CODES.HR_HIRE || []).some(function(o) { return o.CD === r.HIRE_CD; }); });
		if (noHire.length) $split.append(dashCard('구분 없음', noHire));
		// 지원방법별: 인원이 있는 경로만, 맨 아래 합계
		var $route = $('#dashRoute').empty(), groups = (HR_CODES.HR_ROUTE || []).map(function(o) { return [o.NM, shown.filter(function(r) { return r.APLY_ROUTE === o.CD; })]; });
		groups.push(['미입력', shown.filter(function(r) { return !(HR_CODES.HR_ROUTE || []).some(function(o) { return o.CD === r.APLY_ROUTE; }); })]);
		groups.filter(function(g) { return g[1].length; }).concat(shown.length ? [['합계', shown, true]] : []).forEach(function(g) {
			var c = dashCounts(g[1]), hire = function(cd) { return g[1].filter(function(r) { return r.HIRE_CD === cd; }).length; };
			$('<tr>').toggleClass('dash-total', !!g[2]).append([g[0], hire('NEW'), hire('EXP'), c.total, c.attend, c.pass, c.join, pct(c.pass, c.attend)].map(function(v) { return $('<td>').text(v); })).appendTo($route);
		});
		if (!shown.length) $route.append('<tr><td colspan="8" class="text-center text-muted">검색 조건에 맞는 면접자가 없습니다</td></tr>');
	}

	$('#btnDash').on('click', function() {
		var $box = $('#dashBox'), $inner = $box.children().detach();
		bootbox.dialog({ title: '<i class="fas fa-chart-bar"></i> 대시보드 (검색 기준)', message: $inner, size: 'large', onEscape: true })
			.on('hidden.bs.modal', function() { $box.append($inner); });
	});

	// http 로 접속해도 되도록 clipboard API 대신 execCommand 를 쓴다
	function copyDash() {
		var $btn = $('#btnCopyDash'), $t = $('<textarea aria-hidden="true" style="position:fixed;top:0;left:-9999px;">').val(dashReport(shown, dashTitle())).appendTo($btn.closest('.modal-body')[0] || 'body'); // 팝업 안에서는 팝업이 초점을 붙잡아 body 칸은 고를 수 없다
		$t[0].select();
		var ok = false;
		try { ok = document.execCommand('copy'); } catch (e) {}
		$t.remove();
		$btn.focus();
		if (!ok) { bootbox.alert('복사하지 못했습니다. 대시보드 숫자를 직접 옮겨 주세요.'); return; }
		var $label = $btn.find('span').text('복사했습니다');
		setTimeout(function() { $label.text('보고 내용 복사'); }, 1200);
	}

	$(document).on('click', '.cate-tab', function() { current = $(this).data('tab'); render(); });

	function firstRoute() {
		return ((HR_CODES.HR_ROUTE || [])[0] || {}).CD || '';
	}

	function buildHead() {
		var $m = $('#monthSel').append('<option value="">전체</option>');
		for (var i = 1; i <= 12; i++) $m.append($('<option>').val(('0' + i).slice(-2)).text(i + '월'));
		$m.val(startThu().format('MM'));
		FILTERS.forEach(function(f) {
			var $s = $(f[0]).empty().append('<option value="">전체</option>').append($('<option>').val(NONE).text('값 없음'));
			(HR_CODES[f[2]] || []).forEach(function(o) { $s.append($('<option>').val(o.CD).text(o.NM)); });
		});
		var $title = $('<tr>'), $new = $('<tr class="hr-new">');
		COLS.forEach(function(c, i) {
			if (c.memo) { $new.append('<th></th>'); $title.append($('<th>').attr('data-col', i).text(c.t)); return; }
			var $add = hrControl(c.type === 'textarea' ? 'text' : c.type, c.field === 'INTV_DT' ? moment().format('YYYY-MM-DD') : c.field === 'APLY_ROUTE' ? firstRoute() : c.field === 'HIRE_CD' ? 'NEW' : '')
				.addClass('hr-new-input').attr({ name: c.field, 'aria-label': '새 면접자 ' + c.t });
			$new.append($('<th>').append($add));

			var $th = $('<th>').attr('data-col', i);
			if (c.w) $th.css('width', c.w + 'px');
			if (c.sort) $th.append($('<button type="button" class="hr-sort">').attr('data-col', i).text(c.t).append(' <span class="hr-sort-mark" aria-hidden="true"></span>'));
			else $th.text(c.t);
			$title.append($th);
		});
		$title.append('<th style="width:60px;"></th>');
		$new.append($('<th>').append('<button type="button" class="btn btn-xs btn-primary" onclick="addRow();">등록</button>'));
		$('#listHead').empty().append($title).append($new);
	}

	$(document).on('keydown', '.hr-new-input', function(e) { if (e.key === 'Enter') { e.preventDefault(); addRow(); } });

	function addRow() {
		var data = { APLY_TARGET: '이에스티' };
		$('.hr-new-input').each(function() { data[this.name] = $.trim($(this).val()); });
		hrPost('/admin/hr/saveInterviewData.do', data, function() {
			$('.hr-new-input').not('[name=INTV_DT]').val('');
			$('.hr-new-input[name=APLY_ROUTE]').val(firstRoute());
			$('.hr-new-input[name=HIRE_CD]').val('NEW');
			$('.hr-new-input[name=INTV_DT]').focus();
			load();
		});
	}

	$(document).on('click', '.hr-sort', function() {
		var col = $(this).data('col');
		sortDir = col === sortCol ? -sortDir : 1;
		sortCol = col;
		render();
	});

	$(document).on('change', '.hr-filter-input', render);

	function resetFilters() {
		sortCol = 0; sortDir = -1; current = '';
		$('.hr-filter-input').val('');
		$('#keyword').val('');
		fillWeeks();
		render();
	}

	function passFilters(r) {
		return FILTERS.every(function(f) {
			var val = $(f[0]).val();
			return !val || (val === NONE ? !r[f[1]] : r[f[1]] === val);
		});
	}

	// 값이 빈 행은 정렬 방향과 상관없이 맨 뒤로 보낸다
	function sortRows(list) {
		var c = COLS[sortCol];
		return list.slice().sort(function(a, b) {
			var x = String(c.v(a) || ''), y = String(c.v(b) || '');
			if (!x || !y) return x ? -1 : y ? 1 : 0;
			return sortDir * x.localeCompare(y, 'ko', { numeric: true });
		});
	}

	function markSort() {
		$('#listHead th[aria-sort]').removeAttr('aria-sort');
		$('.hr-sort-mark').text('');
		$('#listHead tr:first th[data-col=' + sortCol + ']').attr('aria-sort', sortDir > 0 ? 'ascending' : 'descending')
			.find('.hr-sort-mark').text(sortDir > 0 ? '▲' : '▼');
	}

	function toggleReferrer() {
		$('#f_REFERRER').closest('.mb-2').toggle($('#f_APLY_ROUTE').val() === 'REFERRAL');
	}

	function load() {
		$.post('/admin/hr/interviewListData.do', function(res) {
			rows = res.list || [];
			if (!HR_CODES) {
				hrSetCodes(res.codes);
				// 첫 묶음(진행 상태)은 요약 카드보다 위 #editTop 상자에
				SECTIONS.forEach(function(s, i) {
					var box = i === 0 ? '#editTop' : '#editFields';
					$('<div class="col-12 hr-section">').text(s[0]).appendTo(box);
					hrBuildFields(box, s[1]);
				});
				$('#f_APLY_ROUTE').on('change', toggleReferrer);
				buildHead();
			}
			var years = {}, sel = $('#yearSel').val(), thu = startThu(), thisYear = thu.format('YYYY');
			rows.forEach(function(r) { if (r.INTV_DT) years[r.INTV_DT.substr(0, 4)] = 1; });
			years[thisYear] = 1;
			var $y = $('#yearSel').empty().append('<option value="">전체</option>');
			Object.keys(years).sort().reverse().forEach(function(y) { $y.append($('<option>').val(y).text(y + '년')); });
			$y.val(sel === null ? thisYear : sel);
			if (sel === null) {
				fillWeeks();
				$('#weekSel').val(thu.clone().subtract(3, 'days').format('YYYY-MM-DD') + '|' + thu.clone().add(3, 'days').format('YYYY-MM-DD'));
			}
			render();
			// 관리자 홈 바로가기: ?INTV_SQ= 면 처음 한 번 그 사람 상세 창을 연다
			var linked = sel === null && /[?&]INTV_SQ=(\d+)/.exec(location.search);
			var row = linked && rows.filter(function(r) { return String(r.INTV_SQ) === linked[1]; })[0];
			if (row) openEdit(row);
		});
	}

	function render() {
		var year = $('#yearSel').val(), month = $('#monthSel').val(), week = $('#weekSel').val(), kw = $.trim($('#keyword').val()).toLowerCase();
		// 검색어가 있으면 연도·월과 상관없이 찾는다
		var base = rows.filter(function(r) {
			if (kw) return [r.APLY_NM, r.PHONE, r.MEMO].join(' ').toLowerCase().indexOf(kw) >= 0;
			// 주차는 앞뒤 달 날짜를 포함할 수 있어 연도·월 대신 기간으로 본다
			if (week) return inWeek(r.INTV_DT, week);
			return (!year || (r.INTV_DT || '').substr(0, 4) === year) && (!month || (r.INTV_DT || '').substr(5, 2) === month);
		}).filter(passFilters);
		shown = base;
		renderDash();
		markSort();
		var $tabs = $('#tabs').empty(), test = TABS[0][2];
		TABS.forEach(function(t) {
			if (t[0] === current) test = t[2];
			hrTab(t[0], t[1], base.filter(t[2]).length, t[0] === current).appendTo($tabs);
		});
		renderCal(test);
		var $body = $('#listBody').empty(), list = sortRows(base.filter(test));
		if (!list.length) { boEmpty($body, '조건에 맞는 면접자가 없습니다.'); return; }
		list.forEach(function(r) {
			var $tr = $('<tr>');
			COLS.forEach(function(c) {
				var $td = $('<td class="small">').appendTo($tr);
				if (c.memo) return $td.append(hrMemoBtn(MEMO_API, r.INTV_SQ, r.MEMO_CNT, r.APLY_NM, load));
				hrEditable($td, {
					url: '/admin/hr/saveInterviewFieldData.do', key: { INTV_SQ: r.INTV_SQ }, field: c.field, type: c.type, label: r.APLY_NM + ' ' + c.t,
					value: function() { return r[c.field]; },
					show: function() { return (c.show || c.v)(r); },
				// 이름 칸: 이름 뒤에 작은 회색 글씨로 추천도 · 이전경력 · 인근역 · 지방가능(한 줄 유지, 길면 …)
				// 마우스를 올리면 작은 글씨 전체와 주요 스킬셋이 말풍선으로
				paint: c.field === 'APLY_NM' ? function($td, t) {
					var s = rowSub(r), tip = [s, skillText(r) && '스킬 : ' + skillText(r)].filter(Boolean).join('\n');
					$td.text(t || '').attr('title', tip || null);
					if (s) $td.append($('<span class="in-rowsub">').text(s));
				} : undefined,
					saved: function(val) {
						r[c.field] = val;
						if (c.field === 'APLY_ROUTE' && val !== 'REFERRAL') r.REFERRER = null;
						paintTones($tr, r);
						renderDash();
					}
				});
			});
			var $act = $('<td class="text-nowrap">').append($('<button type="button" class="btn btn-xs btn-outline-secondary">상세</button>').on('click', function() { openEdit(r); })).appendTo($tr);
			if (r.ATTEND_ST === 'ATTEND' || !$.isEmptyObject(noteOf(r))) $act.append(' ', $('<button type="button" class="btn btn-xs btn-outline-primary" title="면접결과 요약 복사">📋</button>').attr('aria-label', r.APLY_NM + ' 면접결과 요약 복사').on('click', function() { copyRowSummary(r); }));
			paintTones($tr, r);
			$body.append($tr);
		});
	}

	function openEdit(row) {
		editing = row;
		pending = {};
		hrFillForm('#editForm', FIELDS, row);
		paintDocs();
		$('#editForm .ic-auto').removeClass('ic-auto');
		toggleReferrer();
		$('#editTitle').text('면접자 상세 · 순번 ' + (row.SEQ_NO || '-'));
		$('#btnDelete').show();
		// 경력직은 교육생 과정 없이 바로 직원관리 대기자로 간다. 신입은 교육생으로 보내거나 교육 없이 대기자로
		$('#btnTrainee').toggle(!row.TRN_SQ && !row.WAIT_STAFF_SQ && row.HIRE_CD !== 'EXP');
		$('#btnWait').toggle(!row.WAIT_STAFF_SQ && (row.HIRE_CD === 'EXP' || !row.TRN_SQ)).text(row.HIRE_CD === 'EXP' ? '대기자로 등록' : '교육 없이 대기자로');
		$('#waitDone').toggle(!!row.WAIT_STAFF_SQ);
		buildNote(row);
		showPane('info');
		if (!$('#editMemo').length) $('<div class="mt-2" id="editMemoBox"><div class="hr-section">메모</div><div id="editMemo"></div></div>').insertAfter('#editFields');
		$('#editMemoBox').show();
		hrMemoFeed($('#editMemo'), MEMO_API, row.INTV_SQ, load);
		$('#editModal').modal('show');
	}

	// 캘린더에서 새 면접자: 누른(놓은) 날짜·시간과 이력서에서 읽은 값을 채운 상세 창. 저장을 눌러야 등록된다
	// 새 면접자 창에서 고른 파일 { RESUME, PORTFOLIO }. 저장에 성공하면 그 면접자의 드라이브 폴더에 올린다
	var pending = {};
	// [이름, 목록 YN 칸, 확장자]. 프로필은 대기자로 등록할 때 수행이력(SKILL INVENTORY 표)을 읽는다
	var DOCS = { RESUME: ['이력서', 'RESUME_YN', 'pdf'], PORTFOLIO: ['포트폴리오', 'PORTFOLIO_YN', 'pdf'], PROFILE: ['프로필', 'PROFILE_YN', 'docx,pdf'] };
	function extRe(exts) { return new RegExp('\\.(' + exts.replace(/,/g, '|') + ')$', 'i'); }
	function extText(exts) { return exts.toUpperCase().replace(',', '·').replace('DOCX', '워드(DOCX)'); }

	// 꼭 있어야 하는 서류: 이력서, 경력직은 프로필도. 없으면 탭과 창 위에 올려 달라고 표시한다
	function needDocs() {
		var kinds = formEl('HIRE_CD').val() === 'EXP' ? ['RESUME', 'PROFILE'] : ['RESUME'];
		return kinds.filter(function(k) { return editing[DOCS[k][1]] !== 'Y' && !pending[k]; });
	}
	function paintDocNeed() {
		var need = needDocs(), $n = $('#docNeed').empty().prop('hidden', !need.length);
		$('#editTabs .dot').each(function() {
			var on = need.indexOf($(this).closest('.ed-tab').data('pane')) >= 0;
			if (on || $(this).hasClass('need')) $(this).toggleClass('need', on).toggleClass('none', !on).text(on ? '필요' : '+');
		});
		if (!need.length) return;
		$n.append($('<span>').append($('<b>').text('⚠ ' + need.map(function(k) { return DOCS[k][0]; }).join(' · ') + ' 파일이 없어요.'), ' 올리면 면접결과의 빈 칸을 자동으로 채워요.'));
		need.forEach(function(k) { $n.append($('<button type="button" class="btn btn-sm btn-danger py-0">').text(DOCS[k][0] + ' 올리기').on('click', function() { pickDoc(k); })); });
	}
	$(document).on('change', '#editForm [name=HIRE_CD]', function() { paintDocNeed(); });

	// 서류 탭 이름 옆 표시(✓ 있음 / 선택됨 / + 없음)와, 이미 그린 서류 칸을 지워 다음에 열 때 다시 그리게 한다
	function paintDocs() {
		$.each(DOCS, function(kind, d) {
			var has = editing[d[1]] === 'Y', picked = pending[kind];
			$('#editTabs [data-pane=' + kind + ']').attr('title', picked ? picked.name : '').html(esc(d[0]) + '<span class="dot' + (has || picked ? '' : ' none') + '">' + (has ? '✓' : picked ? '선택됨' : '+') + '</span>');
			$('.ed-doc[data-pane=' + kind + ']').empty();
		});
		paintDocNeed();
		if ($('.ed-doc:visible').length) paintDocPane($('.ed-doc:visible').data('pane'));
	}

	function showPane(p) {
		$('#editTabs .ed-tab').each(function() { var on = $(this).data('pane') === p; $(this).toggleClass('active', on).attr('aria-selected', on); });
		$('.ed-pane').each(function() { this.hidden = $(this).data('pane') !== p; });
		if (DOCS[p]) paintDocPane(p);
		if (p === 'note') autoDraft();
	}
	$(document).on('click', '#editTabs .ed-tab', function() { showPane($(this).data('pane')); });

	// 있으면 창 안 미리보기(PDF 는 그대로, 워드는 서버가 문단·표로 바꾼 것), 없으면 끌어 놓기·올리기 칸
	function paintDocPane(kind) {
		var $p = $('.ed-doc[data-pane=' + kind + ']'), d = DOCS[kind], url = '/admin/hr/interviewResumeFile.do?INTV_SQ=' + editing.INTV_SQ + '&KIND=' + kind;
		if ($p.children().length) return;
		if (editing[d[1]] !== 'Y') {
			var picked = pending[kind];
			$p.append($('<div class="ed-drop">').append($('<div class="mb-2">').text(picked ? '「' + picked.name + '」 선택됨 — 저장하면 드라이브에 올라가요.' : d[0] + ' ' + extText(d[2]) + ' 파일을 여기에 끌어 놓거나'))
				.append($('<button type="button" class="btn btn-sm btn-outline-primary">').html('<i class="fas fa-upload"></i> 파일 고르기').on('click', function() { pickDoc(kind); })));
			return;
		}
		var word = kind === 'PROFILE', $a = $('<a class="btn btn-sm btn-link" target="_blank" rel="noopener">').attr('href', url).text(word ? '파일 열기' : '새 창으로 보기');
		var $bar = $('<div class="d-flex justify-content-end mb-1" style="gap:6px;">').append($a)
			.append($('<button type="button" class="btn btn-sm btn-link">').text('다른 파일로 바꾸기').on('click', function() { pickDoc(kind); }));
		$p.append($bar);
		function frame() { $p.append($('<iframe>').attr({ src: url, title: d[0] + ' 미리보기' })); }
		if (!word) { frame(); return; }
		var $h = $('<div class="doc-html">').text('불러오는 중…').appendTo($p);
		hrPost('/admin/hr/interviewDocTextData.do', { INTV_SQ: editing.INTV_SQ, KIND: kind }, function(res) {
			$a.text(res.result.pdf ? '새 창으로 보기' : '워드 내려받기');
			$h.before(unreadBox(res.result.unread && [res.result.unread]));
			if (res.result.pdf) { $h.remove(); frame(); return; }
			$h.html(res.result.html || '<span class="text-muted">내용이 없어요.</span>'); // 서버에서 글자를 모두 이스케이프한 html
		}, function() { $h.text('미리보기를 불러오지 못했어요. 위 「파일 열기」로 열어 주세요.'); });
	}

	function pickDoc(kind) { $('#docFile').data('kind', kind).attr('accept', '.' + DOCS[kind][2].replace(',', ',.')).val('').click(); }
	function takeDoc(kind, file) {
		var ext = DOCS[kind][2];
		if (!file) return;
		if (!extRe(ext).test(file.name)) { bootbox.alert('<b>' + DOCS[kind][0] + '은(는) ' + extText(ext) + ' 파일만 올릴 수 있습니다</b>'); return; }
		// 이미 저장된 면접자는 바로 올리고, 새 면접자는 저장할 때 올린다
		if (editing.INTV_SQ) uploadDocs(editing.INTV_SQ, [[kind, file]], editing);
		else { pending[kind] = file; paintDocs(); }
	}
	$(document).on('change', '#docFile', function() { takeDoc($(this).data('kind'), this.files[0]); });
	$(document).on('dragover', '.ed-doc', function(e) { if (hasFiles(e)) { e.preventDefault(); $(this).find('.ed-drop').addClass('over'); } });
	$(document).on('dragleave', '.ed-doc', function() { $(this).find('.ed-drop').removeClass('over'); });
	$(document).on('drop', '.ed-doc', function(e) {
		if (!hasFiles(e)) return;
		e.preventDefault();
		$(this).find('.ed-drop').removeClass('over');
		takeDoc($(this).data('pane'), e.originalEvent.dataTransfer.files[0]);
	});

	// docs: 끌어 놓은 서류 { RESUME: 파일, PROFILE: 파일 }
	function openNew(dt, tm, fields, docs) {
		fields = fields || {};
		editing = {};
		pending = docs || {};
		hrFillForm('#editForm', FIELDS, $.extend({ APLY_TARGET: '이에스티', HIRE_CD: 'NEW', APLY_ROUTE: fields.APLY_ROUTE || (fields.APLY_NM ? '' : firstRoute()) }, fields, { INTV_DT: dt, INTV_TM: tm }));
		$('#editForm .ic-auto').removeClass('ic-auto');
		var auto = Object.keys(fields);
		auto.forEach(function(k) { $('#editForm [name=' + k + '], #editForm [data-multi=' + k + ']').addClass('ic-auto'); });
		toggleReferrer();
		$('#editTitle').text('새 면접자' + (auto.length ? ' · 서류에서 ' + auto.length + '칸 채움(초록 칸)' : ''));
		$('#btnDelete, #btnTrainee, #btnWait, #waitDone, #editMemoBox').hide();
		buildNote(editing);
		paintDocs();
		showPane('info');
		$('#editModal').modal('show');
	}

	// ── 캘린더 보기 ──
	var calendar = null, view = 'list';
	try { view = localStorage.getItem('hrIntvView') === 'cal' ? 'cal' : 'list'; } catch (e) {}

	$(document).on('click', '#viewSwitch button', function() {
		view = $(this).data('view');
		try { localStorage.setItem('hrIntvView', view); } catch (e) {}
		render();
	});

	// 결과가 정해지면 색으로, 취소·불참은 점선으로 보인다
	function eventClass(r) {
		if (r.ATTEND_ST === 'CANCEL' || r.ATTEND_ST === 'ABSENT') return 'ic-cancel';
		return '';
	}
	// [바탕, 왼쪽 띠] 결과별. 결과 전은 파랑
	function eventColor(r) {
		return { PASS: ['#e8f5ec', '#198754'], FAIL: ['#fbe9eb', '#dc3545'], HOLD: ['#fff3e6', '#fd7e14'] }[r.RESULT_ST] || ['#e7f1ff', '#0d6efd'];
	}
	function esc(s) { return $('<div>').text(s || '').html(); }
	// 이름 아래 줄: 지원대상, 지원방법, 추천자명(있을 때만, 지원방법이 이미 '추천·소개'라 앞말 없이). 빈 값은 빼다
	function eventSubs(r) {
		return [r.APLY_TARGET, hrCodeName('HR_ROUTE', r.APLY_ROUTE), r.REFERRER].map(function(s) { return $.trim(s || ''); }).filter(Boolean);
	}
	// 일정 안: [신입/경력 배지] 이름 (참석)(결과) — 코드마다 색이 다르다. 그 아래 작은 한 줄
	function eventHtml(r) {
		function chip(cls, grp, cd) { return cd ? '<span class="' + cls + ' ic-' + esc(cd) + '">' + esc(hrCodeName(grp, cd)) + '</span>' : ''; }
		// 합격자: 첫 줄 끝에 추천도 칩, 셋째 줄에 이전경력 합산 · 인근역 · 지방가능
		var parts = rowSubParts(r), subs = eventSubs(r);
		// 합격이면 뒤에 통보 상태·입사 답변을 테두리 칩으로(목록 칸과 같은 색 기준 TONES)
		function st(field, grp) { return r[field] ? '<span class="ic-chip ic-st t-' + (TONES[field][r[field]] || 'mute') + '">' + esc(hrCodeName(grp, r[field])) + '</span>' : ''; }
		return chip('ic-badge', 'HR_HIRE', r.HIRE_CD) + '<span class="ic-name">' + esc(r.APLY_NM + yearsText(r)) + '</span>' + chip('ic-chip', 'HR_ATTEND', r.ATTEND_ST) + chip('ic-chip', 'HR_RESULT', r.RESULT_ST)
			+ (r.RESULT_ST === 'PASS' ? st('NOTICE_ST', 'HR_NOTICE') + st('JOIN_ST', 'HR_JOIN') : '')
			+ parts[0].map(function(v) { return '<span class="ic-chip ic-st t-info">' + esc(v) + '</span>'; }).join('')
			+ (subs.length ? '<span class="ic-sub">' + esc(subs.join(' · ')) + '</span>' : '')
			+ (parts[1].length ? '<span class="ic-sub">' + esc(parts[1].join(' · ')) + '</span>' : '')
			+ (skillText(r) ? '<span class="ic-sub ic-skill">' + esc('스킬 : ' + skillText(r)) + '</span>' : '');
	}

	// 연도·월·주차를 바꾸면 캘린더가 그 주(주별)나 그 달(월별)로 간다. 값이 그대로면 사용자가 넘긴 화면을 둔다
	var calKey = null, phone = window.matchMedia && matchMedia('(max-width: 767px)').matches;
	function calGoto() {
		var y = $('#yearSel').val(), mon = $('#monthSel').val(), week = $('#weekSel').val(), key = [y, mon, week].join('|');
		if (key === calKey) return;
		calKey = key;
		if (week) {
			// 폰 일별: 고른 주에 오늘이 있으면 오늘부터(주 첫날 월요일이 아니라)
			var w = week.split('|'), today = moment().format('YYYY-MM-DD');
			calendar.changeView(phone ? 'timeGridDay' : 'timeGridWeek', phone && today >= w[0] && today <= (w[1] || w[0]) ? today : w[0]);
			return;
		}
		if (y && mon) calendar.changeView('dayGridMonth', y + '-' + mon + '-01');
		else if (y) calendar.changeView('dayGridMonth', y + '-' + (y === moment().format('YYYY') ? moment().format('MM') : '01') + '-01');
	}

	// 반대로 캘린더를 화살표·오늘·주별·월별로 넘기면 위의 연도·월·주차(와 통계)를 그 화면에 맞춘다
	function calSync(v) {
		if (calKey === null) return; // 처음 그릴 때는 위 필터가 캘린더를 정한다
		var y, mon, week = '';
		if (v.type === 'timeGridWeek' || v.type === 'timeGridDay') { // 폰 일별도 그 날이 든 주차로(아니면 주차가 풀려 월별로 튐)
			var thu = v.type === 'timeGridDay' ? moment(v.currentStart).isoWeekday(4) : moment(v.currentStart).add(3, 'days').isoWeekday(4); // 주차는 목요일이 든 달
			y = thu.format('YYYY'); mon = thu.format('MM');
			week = thu.clone().subtract(3, 'days').format('YYYY-MM-DD') + '|' + thu.clone().add(3, 'days').format('YYYY-MM-DD');
		} else {
			y = moment(v.currentStart).format('YYYY'); mon = moment(v.currentStart).format('MM');
		}
		var key = [y, mon, week].join('|');
		if (key === calKey) return;
		calKey = key;
		if (!$('#yearSel option').filter(function() { return this.value === y; }).length) $('#yearSel').append($('<option>').val(y).text(y + '년'));
		$('#yearSel').val(y);
		$('#monthSel').val(mon);
		fillWeeks();
		$('#weekSel').val(week);
		setTimeout(render, 0); // 캘린더가 날짜 칸을 다 그린 뒤 일정·목록·통계를 다시 그린다
	}

	// 캘린더 안 일정은 날짜 칸이 거르므로 검색어·필터·탭만 적용한다
	function renderCal(test) {
		var isCal = view === 'cal';
		$('#viewSwitch button').each(function() { $(this).toggleClass('active', $(this).data('view') === view).attr('aria-pressed', $(this).data('view') === view); });
		$('#calView').toggle(isCal);
		$('#listView').toggle(!isCal);
		if (!isCal) return;
		if (!calendar) calendar = makeCalendar();
		calGoto();
		var kw = $.trim($('#keyword').val()).toLowerCase();
		var list = rows.filter(function(r) { return r.INTV_DT && (!kw || [r.APLY_NM, r.PHONE, r.MEMO].join(' ').toLowerCase().indexOf(kw) >= 0); }).filter(passFilters).filter(test);
		calendar.batchRendering(function() {
			calendar.getEvents().forEach(function(e) { e.remove(); });
			list.forEach(function(r) {
				// [구분] 이름 · 참석 · 결과. 정해지지 않은 값은 뺀다
			var title = (r.HIRE_CD ? '[' + hrCodeName('HR_HIRE', r.HIRE_CD) + '] ' : '') + [r.APLY_NM + yearsText(r), hrCodeName('HR_ATTEND', r.ATTEND_ST), hrCodeName('HR_RESULT', r.RESULT_ST)].filter(Boolean).join(' · ');
			var color = eventColor(r);
			calendar.addEvent({ id: String(r.INTV_SQ), title: title, start: r.INTV_DT + (r.INTV_TM ? 'T' + r.INTV_TM : ''),
					allDay: !r.INTV_TM, backgroundColor: color[0], borderColor: color[1], textColor: '#212529', classNames: [eventClass(r)], extendedProps: { row: r } });
			});
		});
	}

	function makeCalendar() {
		// 폰: list 플러그인이 없어 하루 시간표로 시작(주별 5열은 375px 에서 안 읽힘), 툴바 짧게
		var c = new FullCalendar.Calendar(document.getElementById('calendar'), {
			plugins: ['dayGrid', 'timeGrid', 'interaction'],
			locale: 'ko',
			header: phone ? { left: 'prev,next today', center: 'title', right: 'timeGridDay,dayGridMonth' } : { left: 'prev,next today', center: 'title', right: 'timeGridWeek,dayGridMonth' },
			buttonText: { week: '주별', month: '월별', day: '일별' },
			defaultView: phone ? 'timeGridDay' : 'timeGridWeek',
			hiddenDays: [0, 6],
			minTime: '09:00:00', maxTime: '19:00:00', slotDuration: '00:30:00',
			defaultTimedEventDuration: '01:00',
			height: 'auto', nowIndicator: true,
			slotEventOverlap: false, // 같은 시간 일정은 겹치지 않고 나란히 — 작은 줄이 가려지지 않게
			editable: true, eventDurationEditable: false,
			datesRender: function(info) { calSync(info.view); },
			dateClick: function(info) { openNew(moment(info.date).format('YYYY-MM-DD'), info.allDay ? '' : moment(info.date).format('HH:mm')); },
			eventRender: function(info) {
				var r = info.event.extendedProps.row; // 말줄임으로 잘린 글은 마우스를 올리면 다 보인다
				$(info.el).attr('title', [(r.INTV_TM ? r.INTV_TM + ' ' : '') + info.event.title].concat(eventSubs(r), rowSub(r) ? [rowSub(r)] : [], skillText(r) ? ['스킬 : ' + skillText(r)] : []).join('\n')).find('.fc-title').html(eventHtml(r));
				// 📋 요약 복사: 목록과 같은 조건. 마우스를 올리면 오른쪽 위에 보이고, 눌러도 상세 창·끌기가 시작되지 않게 막는다
				if (r.ATTEND_ST === 'ATTEND' || !$.isEmptyObject(noteOf(r))) {
					$('<button type="button" class="ic-copy" title="면접결과 요약 복사">📋</button>').attr('aria-label', r.APLY_NM + ' 면접결과 요약 복사')
						.on('mousedown touchstart', function(e) { e.stopPropagation(); })
						.on('click', function(e) { e.preventDefault(); e.stopPropagation(); copyRowSummary(r); }).appendTo(info.el);
				}
			},
			eventClick: function(info) { openEdit(info.event.extendedProps.row); },
			eventDrop: function(info) { moveEvent(info); }
		});
		c.render();
		return c;
	}

	// 놓는 순간 면접일자·시간을 저장한다. 실패하면 제자리로 되돌린다
	function moveEvent(info) {
		var r = info.event.extendedProps.row, dt = moment(info.event.start).format('YYYY-MM-DD'), tm = info.event.allDay ? '' : moment(info.event.start).format('HH:mm');
		var url = '/admin/hr/saveInterviewFieldData.do';
		hrPost(url, { INTV_SQ: r.INTV_SQ, FIELD: 'INTV_DT', VALUE: dt }, function() {
			r.INTV_DT = dt;
			hrPost(url, { INTV_SQ: r.INTV_SQ, FIELD: 'INTV_TM', VALUE: tm }, function() { r.INTV_TM = tm; render(); }, function() { render(); });
		}, function() { info.revert(); });
	}

	// ── 이력서·프로필 끌어 놓기 ── 놓은 위치의 날짜 칸과 30분 칸을 찾는다(주간 보기만 시간까지)
	function slotAt(x, y) {
		function hit(el) { var b = el.getBoundingClientRect(); return x >= b.left && x <= b.right && y >= b.top && y <= b.bottom; }
		var day = $('#calendar td.fc-day[data-date]').filter(function() { return hit(this); })[0];
		if (!day) return null;
		var slat = $('#calendar .fc-slats tr[data-time]').filter(function() { return hit(this); })[0];
		return { day: day, slat: slat, date: day.getAttribute('data-date'), time: slat ? slat.getAttribute('data-time').substr(0, 5) : '' };
	}

	function showDrop(s) {
		var $box = $('#calView'), base = $box[0].getBoundingClientRect(), d = s.day.getBoundingClientRect();
		var top = s.slat ? s.slat.getBoundingClientRect().top : d.top, height = s.slat ? s.slat.getBoundingClientRect().height * 2 : d.height;
		var $mark = $box.find('.ic-drop');
		if (!$mark.length) $mark = $('<div class="ic-drop" aria-hidden="true">').appendTo($box);
		$mark.css({ left: d.left - base.left, width: d.width, top: top - base.top, height: height }).text((s.time || moment(s.date).format('M/D')) + '에 등록');
	}

	function hasFiles(e) { var t = e.originalEvent.dataTransfer && e.originalEvent.dataTransfer.types; return !!t && $.inArray('Files', t) >= 0; }

	$(document).on('dragover', '#calView', function(e) {
		if (!hasFiles(e)) return;
		e.preventDefault();
		var s = slotAt(e.originalEvent.clientX, e.originalEvent.clientY);
		$('#calView').addClass('is-file-over');
		if (s) showDrop(s); else $('#calView .ic-drop').remove();
	});
	$(document).on('dragleave', '#calView', function(e) {
		if (e.originalEvent.relatedTarget && $.contains(this, e.originalEvent.relatedTarget)) return;
		$('#calView').removeClass('is-file-over').find('.ic-drop').remove();
	});
	$(document).on('drop', '#calView', function(e) {
		if (!hasFiles(e)) return;
		e.preventDefault();
		$('#calView').removeClass('is-file-over').find('.ic-drop').remove();
		var s = slotAt(e.originalEvent.clientX, e.originalEvent.clientY), files = $.makeArray(e.originalEvent.dataTransfer.files);
		if (!s) { bootbox.alert('캘린더의 날짜·시간 칸 위에 놓아 주세요.'); return; }
		if (!files.length || files.some(function(f) { return !/\.(pdf|docx)$/i.test(f.name); })) { bootbox.alert('<b>PDF·워드(DOCX)만 올릴 수 있습니다</b><br>이력서(PDF)나 프로필(워드·PDF)을 끌어 놓아 주세요.'); return; }
		readDocs(files, function(fields, docs) { openNew(s.date, s.time, fields, docs); });
	});

	// 놓은 파일을 차례로 읽는다. 종류는 서버가 이름·내용으로 가리고, 같은 칸은 이력서 값이 먼저다
	function readDocs(files, done) {
		var docs = {}, got = {}, unread = [];
		(function next(i) {
			if (i >= files.length && unread.length) { var m = unread; unread = []; bootbox.alert($('<div>').append(unreadBox(m)).html(), function() { next(i); }); return; } // 못 읽은 것부터 알리고 창을 연다
			if (i >= files.length) { done($.extend({}, got.PORTFOLIO, got.PROFILE, got.RESUME, got.PROFILE ? { HIRE_CD: 'EXP' } : {}), docs); return; }
			var fd = new FormData();
			fd.append('file', files[i]);
			$.ajax({ url: '/admin/hr/readInterviewResumeData.do', type: 'POST', data: fd, processData: false, contentType: false }).done(function(res) {
				if (res.error) { bootbox.alert($('<div>').text(files[i].name + ' : ' + res.error).html()); return; }
				if (docs[res.kind]) { bootbox.alert($('<div>').text('「' + docs[res.kind].name + '」·「' + files[i].name + '」 둘 다 ' + DOCS[res.kind][0] + '(으)로 보여요. 한 사람의 서류를 종류마다 하나씩만 놓아 주세요.').html()); return; }
				docs[res.kind] = files[i]; got[res.kind] = res.fields;
				if (res.unread) unread.push(files[i].name + ' : ' + res.unread);
				next(i + 1);
			}).fail(function() { bootbox.alert('파일을 읽지 못했습니다. 다시 끌어 놓아 주세요.'); });
		})(0);
	}

	function saveEdit() {
		var data = hrFormData('#editForm'), f = {}, wasPass = editing.RESULT_ST === 'PASS';
		data.forEach(function(x) { f[x.name] = x.value; });
		if (editing.INTV_SQ) data.push({ name: 'INTV_SQ', value: editing.INTV_SQ });
		var files = $.map(pending, function(f, kind) { return [[kind, f]]; });
		hrPost('/admin/hr/saveInterviewData.do', data, function(res) {
			var sq = res.INTV_SQ || editing.INTV_SQ;
			// 경력직을 합격으로 바꿔 저장하면 대기자로 바로 등록할지 묻는다(이미 대기자면 묻지 않음)
			var askWait = !wasPass && f.RESULT_ST === 'PASS' && f.HIRE_CD === 'EXP' && !editing.WAIT_STAFF_SQ && sq;
			var waitRow = askWait && $.extend({}, editing, f, { INTV_SQ: sq, INTV_NOTE: noteJson() || editing.INTV_NOTE });
			function done() {
				$('#editModal').modal('hide');
				if (files.length && sq) uploadDocs(sq, files);
				load();
				if (askWait) bootbox.confirm($('<div>').text(waitRow.APLY_NM).html() + ' 님을 합격으로 저장했습니다.<br><b>대기자로 바로 등록하시겠습니까?</b><br><small class="text-muted">' + waitDocs(waitRow) + '</small>', function(ok) { if (ok) waitPost(waitRow); });
			}
			// 면접결과 탭을 고쳤으면 같은 저장 버튼으로 함께 저장한다
			if (noteDirty && sq) hrPost('/admin/hr/saveInterviewNoteData.do', { INTV_SQ: sq, INTV_NOTE: noteJson() }, done);
			else done();
		});
	}

	// 면접자는 이미 저장됐으므로 파일 올리기가 실패해도 안내만 한다. 같은 이름 폴더를 두 번 만들지 않게 하나씩 차례로 올린다.
	// row: 열려 있는 상세 창의 면접자(올린 뒤 버튼을 '보기'로 바꾼다)
	function uploadDocs(intvSq, files, row) {
		var msgs = [];
		(function next(i) {
			if (i >= files.length) {
				bootbox.alert(msgs.join('<br>')); load();
				if (row && editing === row) draftNote(false); // 막 올린 서류로 면접결과의 빈 칸을 채운다
				return;
			}
			var kind = files[i][0], label = DOCS[kind][0], fd = new FormData();
			fd.append('INTV_SQ', intvSq);
			fd.append('KIND', kind);
			fd.append('file', files[i][1]);
			$.ajax({ url: '/admin/hr/uploadInterviewResumeData.do', type: 'POST', data: fd, processData: false, contentType: false }).done(function(res) {
				msgs.push(res.error ? label + '를 드라이브에 올리지 못했습니다. ' + $('<div>').text(res.error).html() : label + '를 드라이브에 올렸습니다.');
				if (!res.error && row) { row[DOCS[kind][1]] = 'Y'; if (editing === row) paintDocs(); }
			}).fail(function() { msgs.push(label + '를 드라이브에 올리지 못했습니다.'); }).always(function() { next(i + 1); });
		})(0);
	}

	function deleteEdit() {
		bootbox.confirm($('<div>').text(editing.APLY_NM).html() + ' 면접자를 삭제할까요? 되돌릴 수 없습니다.<br><small class="text-muted">드라이브의 이력서 이름 폴더와 비게 되는 날짜 폴더는 휴지통으로 갑니다(30일 안에 되살릴 수 있음).</small>', function(ok) {
			if (ok) hrPost('/admin/hr/deleteInterviewData.do', { INTV_SQ: editing.INTV_SQ }, function() { $('#editModal').modal('hide'); load(); });
		});
	}

	function toTrainee() {
		bootbox.confirm(editing.APLY_NM + ' 님을 교육진행중 교육생으로 등록할까요?', function(ok) {
			if (ok) hrPost('/admin/hr/traineeFromInterviewData.do', { INTV_SQ: editing.INTV_SQ }, function() {
				$('#editModal').modal('hide');
				load();
				bootbox.alert('교육생으로 등록했습니다. 교육 시작일은 교육생 관리에서 확인해 주세요.');
			});
		});
	}

	// 교육생을 거치지 않고 직원관리 대기 탭에 소속 '경력직'·'신입' 카드로 들어간다
	// 면접결과 기록·이력서·프로필(워드 수행이력)로 대기 카드의 빈 칸을 서버가 채운다. 면접결과 보고 문구는 비고로 들어간다
	function toWait() {
		var row = editing, unsaved = noteDirty && noteJson(); // 면접결과를 고치고 저장하지 않았으면 먼저 저장해 그 내용으로 등록한다
		if (unsaved) row = $.extend({}, editing, { INTV_NOTE: unsaved });
		bootbox.confirm($('<div>').text(row.APLY_NM).html() + ' 님을 ' + (row.HIRE_CD === 'EXP' ? '' : '교육 없이 ') + '직원관리 대기자(소속: ' + (row.HIRE_CD === 'EXP' ? '경력직' : '신입') + ')로 등록할까요?<br><small class="text-muted">' + waitDocs(row) + '</small>', function(ok) {
			if (!ok) return;
			if (unsaved) hrPost('/admin/hr/saveInterviewNoteData.do', { INTV_SQ: row.INTV_SQ, INTV_NOTE: unsaved }, function() { waitPost(row); });
			else waitPost(row);
		});
	}
	function waitDocs(row) {
		var docs = [row.PROFILE_YN === 'Y' && '프로필', row.RESUME_YN === 'Y' && '이력서', !$.isEmptyObject(noteOf(row)) && '면접결과'].filter(Boolean), miss = noPeriod(noteOf(row));
		return docs.length ? docs.join(' · ') + '에서 읽은 값으로 대기 카드의 빈 칸과 수행이력(v1)을 자동으로 채워요.'
			+ (miss.length ? '<br><span class="text-danger">기간이 없어 수행이력에서 빠지는 프로젝트: ' + $('<div>').text(miss.join(', ')).html() + '</span>' : '') : '등록된 프로필·이력서·면접결과가 없어 이름·연락처만 들어가요.';
	}
	function waitPost(row, same) {
		var has = noteOf(row);
		hrPost('/admin/hr/waitFromInterviewData.do', { INTV_SQ: row.INTV_SQ, SAME_SQ: same || '', REPORT: $.isEmptyObject(has) ? '' : noteReport(row, has) }, function(res) {
			if (res.sameWait) { hrAskSameWait(row.APLY_NM, res.sameWait, function(v) { waitPost(row, v); }); return; }
			$('#editModal').modal('hide');
			load();
			bootbox.alert('대기자로 등록했습니다. 직원관리의 대기 탭에서 확인해 주세요.' + (res.driveNote ? '<br><small class="text-muted">' + $('<div>').text(res.driveNote).html() + '</small>' : ''));
		});
	}

	// ── 면접결과 탭(칩) ── 모집관리 인터뷰 기록과 같은 방식: 칩을 눌러 고르고(여러 개 항목은 여러 번), 없는 예시는 ＋ 로 추가
	// 항목: [키, 종류, 이름, 여러 개]. 종류: 공통코드(HR_INTV_…, ＋·✎ 로 고침), null(글 칸), 'F:칸'(기본 정보 칸 그 자체 — 중복 없이 같은 값을 보여 주고 고침)
	var MILITARY = 'MILITARY', MARRIED = 'MARRIED', COMMUTE = 'COMMUTE';
	// RANGE: 최소 ~ 최대 숫자 칸 두 개(만원, note.payMin·payMax) = 희망 단가. 장비는 메모에 적는다(예전 장비 값은 열 때 메모로 옮김)
	var RANGE = 'RANGE', PREV = 'PREV';
	// 자격증은 이름 목록(note.cert)과 취득일(note.certDts { 이름: '2020.05.15' })로 저장한다
	// SCHOOL: 학교명·학과·입학년월·졸업년월(note.hs·hsMajor·hsEntr·hsGrad, univ…). PREV: 직전 단가 연봉·월급여(만원, note.prevYear·prevMonth). PROJECTS: 프로젝트 여러 개(＋ 로 추가), 프로젝트마다 PRJ_KEYS 항목을 따로 고른다. [{ nm, score, domain: [], fe: [], … }] 로 저장(예전 글 한 칸은 첫 프로젝트 이름으로)
	var SCHOOL = 'SCHOOL', PROJECTS = 'PROJECTS';
	// 프로젝트 카드의 세 묶음
	var GROUPS = [['업무', 'g-work', ['workLv', 'domain', 'work']], ['포지션', 'g-pos', ['pos']], ['기술', 'g-tech', ['score', 'tech', 'fe', 'be', 'db', 'fw', 'sp']]];
	var PRJ_KEYS = [].concat.apply([], GROUPS.map(function(g) { return g[2]; }));
	var EDU_GROUPS = [['학력', 'g-edu', ['hs', 'univ']], ['자격증', 'g-cert', ['cert']]];
	function groupOf(key) { return GROUPS.concat(EDU_GROUPS).filter(function(g) { return g[2].indexOf(key) >= 0; })[0]; }
	var EDU_CATS = [['hs', SCHOOL, '고등학교'], ['univ', SCHOOL, '대학교'], ['cert', 'CERT', '자격증', true]];
	var PRICE = ['④ 단가', [['contract', 'CONTRACT', '희망 계약방식', true], ['prev', PREV, '직전 단가'], ['pay', RANGE, '희망 단가']]];
	var NOTE_EXP = [
		['① 기본정보', [['sched', 'SCHED', '일정'], ['ADDR', 'F:ADDR', '주소'], ['STATION', 'F:STATION', '인근역'], ['area', 'AREA', '희망 투입지역', true], ['areaNo', 'AREA', '불가 지역', true],
			['commute', COMMUTE, '출퇴근 최대'], ['LOCAL_YN', 'F:LOCAL_YN', '지방 가능'], ['military', MILITARY, '병역'], ['married', MARRIED, '결혼']
			].concat(EDU_CATS, [['etc', null, '기타']])],
		['② 인상 · 말투 · 성격', [['pers', 'PERS', '성격 · 말투', true], ['comm', 'COMM', '소통'], ['verdict', 'VERDICT', '추천도']]],
		['③ 프로젝트 · 등급', [['project', PROJECTS, '주요 프로젝트', true], ['grade', 'GRADE', '지원등급'], ['years', null, '연차']]],
		PRICE,
		['', [['auto', 'AUTO', '자동지원']]]]; // 제목 없는 묶음 = 메모 바로 위
	var NOTE_NEW = [
		['① 기본정보', [['sched', 'SCHED', '입사 가능'], ['ADDR', 'F:ADDR', '주소'], ['STATION', 'F:STATION', '인근역'], ['area', 'AREA', '희망 근무지역', true], ['areaNo', 'AREA', '불가 지역', true],
			['commute', COMMUTE, '출퇴근 최대'], ['LOCAL_YN', 'F:LOCAL_YN', '지방 가능'], ['military', MILITARY, '병역'], ['married', MARRIED, '결혼']
			].concat(EDU_CATS, [['major', 'MAJOR', '전공'], ['train', 'TRAIN', '교육 이수', true], ['etc', null, '기타']])],
		['② 인상 · 말투 · 성격', [['atti', 'ATTI', '태도', true], ['comm', 'COMM', '소통'], ['will', 'WILL', '입사 의지'], ['verdict', 'VERDICT', '추천도']]],
		['③ 프로젝트', [['project', PROJECTS, '교육 · 개인 프로젝트', true]]],
		PRICE];
	// 프로젝트마다 고르는 항목. 전체 값(note.domain·fe·score…)은 따로 고르지 않고 프로젝트에서 모은다(syncTop): 요약 복사·캘린더·대기자 카드가 읽는다
	var PRJ_EXP = [['workLv', 'WORKLV', '업무 이해도'], ['domain', 'DOMAIN', '업무 도메인', true], ['work', 'WORK', '업무 형태', true], ['pos', 'POS', '포지션', true], ['score', 'SCORE', '기술 이해도'],
		['fe', 'FE', '프론트', true], ['be', 'BE', '백엔드', true], ['db', 'DB', 'DB', true], ['fw', 'FW', '프레임워크', true], ['sp', 'SP', '특수', true]];
	var PRJ_NEW = [['workLv', 'WORKLV', '업무 이해도'], ['tech', 'TECH', '기술 이해도'], ['fe', 'FE', '프론트', true], ['be', 'BE', '백엔드', true], ['db', 'DB', 'DB', true], ['fw', 'FW', '프레임워크', true], ['sp', 'SP', '특수', true]];
	function prjCats(row) { return row.HIRE_CD === 'EXP' ? PRJ_EXP : PRJ_NEW; }
	// 첨부 서류 글에서 1차로 채우는 칩 항목(사실 확인용). 성격·점수·종합처럼 판단하는 항목은 채우지 않는다
	var AUTO_KEYS = ['fe', 'be', 'db', 'fw', 'sp', 'domain', 'pos', 'grade', 'cert', 'military', 'married'];
	var note = {}, noteAuto = {}, noteDirty = false, noteDrafted = false, noteEditCodes = false;

	function noteSecs(row) { return row.HIRE_CD === 'EXP' ? NOTE_EXP : NOTE_NEW; }
	function noteCats(row) { return [].concat.apply([], noteSecs(row).map(function(s) { return s[1]; })); }
	function noteOf(row) { try { return JSON.parse(row.INTV_NOTE || '{}') || {}; } catch (e) { return {}; } }
	function nv(x) { return $.isArray(x) ? x.join(', ') : (x || ''); }
	function chipList(c) { return $.isArray(c[1]) ? c[1].slice() : (HR_CODES['HR_INTV_' + c[1]] || []).map(function(x) { return x.NM; }); }
	function isField(c) { return typeof c[1] === 'string' && c[1].indexOf('F:') === 0; }
	function formEl(name) { return $('#editForm [name=' + name + ']'); }
	// 기본 정보 칸 값(코드면 이름)
	function fieldText(row, c) { var name = c[1].substr(2), v = row[name] || ''; return name === 'LOCAL_YN' ? hrCodeName('HR_LOCAL', v) : v; }
	function curRow() { var r = $.extend({}, editing); hrFormData('#editForm').forEach(function(x) { r[x.name] = x.value; }); return r; }
	function priceText(n) { return n.price || [n.priceMin, n.priceMax].filter(Boolean).join(' ~ '); }

	function rangeText(n) { return n.payMin || n.payMax ? (n.payMin && n.payMax ? n.payMin + ' ~ ' + n.payMax : n.payMin || '~ ' + n.payMax) + '만원' : ''; }

	function schoolText(n, k) {
		var a = n[k + 'Entr'], b = n[k + 'Grad'];
		return [n[k], n[k + 'Major'], a ? a + ' ~ ' + (b || '') : b].filter(Boolean).join(' · ');
	}
	// 프로젝트 기간은 from·to(yyyy-MM)·now('Y' 진행중). 예전 기록의 이름 뒤 「(2024.03 ~ 2025.02)」 도 기간 칸으로 옮겨 읽는다
	function projectList(v) {
		return ($.isArray(v) ? v : v ? [v] : []).map(function(x) {
			var p = typeof x === 'string' ? { nm: x } : $.extend(true, {}, x), m = !p.from && /^(.*\S)\s*\((\d{4})[.-](\d{2})\s*~\s*(?:(\d{4})[.-](\d{2})|[^()]*)\)$/.exec(p.nm || '');
			if (m) { p.nm = m[1]; p.from = m[2] + '-' + m[3]; if (m[4]) p.to = m[4] + '-' + m[5]; else p.now = 'Y'; }
			return p;
		});
	}
	function periodText(p) { return p.from || p.to ? '(' + (p.from || '').replace('-', '.') + ' ~ ' + (p.now ? '진행중' : (p.to || '').replace('-', '.')) + ')' : ''; }
	// 대기자로 등록할 때 수행이력에 못 들어가는(기간이 비거나 거꾸로인) 프로젝트 이름. 서버 IntvNoteCard.careers 와 같은 규칙
	function noPeriod(n) { return projectList(n.project).filter(function(p) { return p.nm && !(p.nm === '프로젝트 외 경험' && !p.from) && !(p.from && (p.now || p.to && p.to >= p.from)); }).map(function(p) { return p.nm; }); }
	function asList(v) { return $.isArray(v) ? v : v ? [v] : []; }
	// 「금융」 은 「금융 > 여신」 이 있으면 이미 든 것으로 본다
	function covers(vs, x) { return vs.some(function(v) { return v === x || v.indexOf(x + ' > ') === 0; }); }
	// 전체 값에는 있는데 어느 프로젝트에도 없는 것(예전 기록, 이력서에만 적힌 기술)은 「프로젝트 외 경험」 카드로 모아 보이고 고치게 한다
	function foldTop(n) {
		var prjs = projectList(n.project), extra = {};
		prjCats(editing).forEach(function(c) {
			var k = c[0], mine = [].concat.apply([], prjs.map(function(p) { return asList(p[k]); }));
			var left = c[3] ? asList(n[k]).filter(function(x) { return !covers(mine, x); }) : mine.length ? [] : asList(n[k]);
			if (left.length) extra[k] = c[3] ? left : left[0];
		});
		if ($.isEmptyObject(extra)) return;
		n.project = prjs.concat($.extend({ nm: '프로젝트 외 경험' }, extra));
	}
	// 프로젝트에서 고른 값을 전체 값으로 모은다. 이해도는 가장 높은 것(칩 순서가 앞인 것)
	function syncTop(n) {
		var prjs = projectList(n.project);
		prjCats(editing).forEach(function(c) {
			var k = c[0], all = [];
			prjs.forEach(function(p) { asList(p[k]).forEach(function(x) { if (all.indexOf(x) < 0) all.push(x); }); });
			if (c[3]) n[k] = all.filter(function(x) { return !all.some(function(y) { return y.indexOf(x + ' > ') === 0; }); });
			else { var order = chipList(c), rank = function(x) { var i = order.indexOf(x); return i < 0 ? 99 : i; }; n[k] = all.sort(function(a, b) { return rank(a) - rank(b); })[0] || ''; }
		});
	}
	function projectVals(p) { return PRJ_KEYS.map(function(k) { return nv(p[k]) && (k === 'workLv' ? '업무 이해도 ' : k === 'score' || k === 'tech' ? '기술 이해도 ' : '') + nv(p[k]); }).filter(Boolean).join(' / '); }
	// 여러 개면 한 줄에 하나씩: 「· 이름 [업무 이해도 상 / 금융 / 개발 / Java, Spring]」
	function projectText(v) {
		var L = projectList(v).map(function(p) { var x = projectVals(p); return [p.nm, periodText(p), x && '[' + x + ']'].filter(Boolean).join(' '); });
		return L.length > 1 ? L.map(function(x) { return '\n  · ' + x; }).join('') : L.join('');
	}

	function prevText(n) { return [n.prevMonth && '월급여 ' + n.prevMonth + '만원', n.prevYear && '연봉 ' + n.prevYear + '만원'].filter(Boolean).join(' · ') || n.pricePrev || ''; }

	// 보고 문구: 탭과 같은 ①~⑤ 묶음 순서로 「-이름 : 값」
	function noteReport(row, n) {
		var L = ['[' + row.APLY_NM + ' 면접결과]'];
		noteSecs(row).forEach(function(s) {
			L.push('');
			if (s[0]) L.push(s[0]);
			s[1].forEach(function(c) { L.push('-' + c[2] + ' : ' + (isField(c) ? fieldText(row, c) : c[1] === RANGE ? rangeText(n) : c[1] === PREV ? prevText(n) : c[1] === SCHOOL ? schoolText(n, c[0]) : c[1] === PROJECTS ? projectText(n[c[0]]) : c[0] === 'cert' ? certText(n) : nv(n[c[0]]))); });
		});
		if (n.memo) L.push('', '- 메모 :', n.memo);
		return L.join('\n');
	}

	// 예전 기록(거주지·가까운 역·출근지 메모·희망 단가 한 칸)을 지금 항목으로 옮긴다. 주소·역은 기본 정보 칸이 비었을 때만
	function upgradeNote(n) {
		if (n.addr && !$.trim(formEl('ADDR').val())) { formEl('ADDR').val(n.addr); noteDirty = true; }
		if (n.station && !$.trim(formEl('STATION').val())) { formEl('STATION').val(n.station); noteDirty = true; }
		if (n.areaNote) n.etc = [n.etc, '출근지: ' + n.areaNote].filter(Boolean).join(' / ');
		// 예전 노트북·모니터 칩 값은 장비 메모 앞에 글로 옮긴다
		if (n.laptop || n.monitor) { n.equipEtc = [n.laptop && '노트북 ' + n.laptop, n.monitor && '모니터 ' + n.monitor, n.equipEtc].filter(Boolean).join(' · '); delete n.laptop; delete n.monitor; noteDirty = true; }
		// ⑤장비 묶음은 없앴다: 장비 메모는 메모 앞으로
		if (n.equipEtc) n.memo = ['장비: ' + n.equipEtc, n.memo].filter(Boolean).join('\n');
		if (n.price && !n.priceMin && !n.priceMax) n.priceMin = n.price;
		// 예전 「급여」·「희망 연봉」 한 칸: 숫자면 희망 단가 최소로, 아니면 기타 뒤에
		if (n.pay) { var p = String(n.pay).replace(/[,\s]|만원?$/g, ''); if (/^\d+$/.test(p)) { if (!n.payMin) n.payMin = p; } else n.etc = [n.etc, '급여: ' + n.pay].filter(Boolean).join(' / '); }
		// 예전 「희망 단가 최소·최대」 글 칸은 희망 단가(payMin~payMax)와 하나로. 숫자가 아니거나 이미 값이 있으면 기타 뒤에 글로 남긴다
		if (n.priceMin || n.priceMax) {
			var d = function(x) { return String(x || '').replace(/[,\s]|만원?$/g, ''); }, a = d(n.priceMin), b = d(n.priceMax);
			if (!n.payMin && !n.payMax && /^\d*$/.test(a) && /^\d*$/.test(b)) { n.payMin = a; n.payMax = b; }
			else n.etc = [n.etc, '희망 단가: ' + [n.priceMin, n.priceMax].filter(Boolean).join(' ~ ')].filter(Boolean).join(' / ');
		}
		// 예전 「직전 단가」 글 한 칸: 숫자면 1000(만원) 이상은 연봉, 아니면 월급여로 보고 다른 쪽도 계산. 글이면 기타 뒤에
		if (n.pricePrev) {
			var pv = String(n.pricePrev).replace(/[,\s]|만원?$/g, '');
			if (/^\d+$/.test(pv) && !n.prevYear && !n.prevMonth) { n[+pv >= 1000 ? 'prevYear' : 'prevMonth'] = pv; prevCalc(n, +pv >= 1000 ? 'prevYear' : 'prevMonth'); }
			else n.etc = [n.etc, '직전 단가: ' + n.pricePrev].filter(Boolean).join(' / ');
		}
		// 예전 「자격증 취득년월」 한 칸: 자격증이 하나면 그 취득일로, 아니면 어느 것인지 몰라 기타 뒤에
		var one = $.isArray(n.cert) ? n.cert : n.cert ? [n.cert] : [];
		if (n.certDt && one.length === 1 && one[0] !== '없음') { n.certDts = {}; n.certDts[one[0]] = certDate(n.certDt); }
		else if (n.certDt) n.etc = [n.etc, '자격증 취득: ' + n.certDt].filter(Boolean).join(' / ');
		// 신입의 예전 「학교 · 전공」 한 칸은 대학교 학교명으로. 이미 값이 있으면 기타 뒤에
		if (n.school) { if (!n.univ) n.univ = n.school; else if (n.univ !== n.school) n.etc = [n.etc, '학교: ' + n.school].filter(Boolean).join(' / '); }
		['addr', 'station', 'areaNote', 'price', 'pay', 'equipEtc', 'priceMin', 'priceMax', 'school', 'pricePrev', 'certDt'].forEach(function(k) { if (n[k] != null) { delete n[k]; noteDirty = true; } });
		return n;
	}

	function buildNote(row) {
		note = $.extend({}, noteOf(row));
		noteAuto = {};
		(note._auto || []).forEach(function(k) { noteAuto[k] = true; });
		delete note._auto;
		noteDirty = false; noteDrafted = false; noteEditCodes = false;
		upgradeNote(note);
		foldTop(note);
		syncTop(note);
		var cats = noteCats(row), $k = $('<div class="in-kv">');
		var $edit = $('<button type="button" class="btn btn-sm btn-link p-0">✎ 예시 빼기</button>').on('click', function() { noteEditCodes = !noteEditCodes; $k.toggleClass('editing', noteEditCodes); $(this).text(noteEditCodes ? '✓ 다 뺐어요' : '✎ 예시 빼기'); });
		var $draft = $('<button type="button" class="btn btn-sm btn-link p-0 ml-2">📎 첨부에서 채우기</button>').on('click', function() { draftNote(true); });
		var $copy = $('<button type="button" class="btn btn-sm btn-outline-primary ml-auto">보고 내용 복사</button>').on('click', function() { copyNote(false); });
		var $share = $('<button type="button" class="btn btn-sm btn-outline-primary ml-1" id="btnNoteShare" title="보고 내용 + 이 면접자 창 바로 열기 주소">🔗 공유 복사</button>').on('click', function() { copyNote(true); });
		$k.append($('<div class="in-help d-flex align-items-center flex-wrap">').append($('<span>').text((row.HIRE_CD === 'EXP' ? '경력직' : '신입') + ' 면접 결과를 칩으로 골라요(다시 누르면 풀림). 초록 테두리는 첨부 서류에서 읽은 값이라 확인 후 고치면 확정돼요. ')).append($edit).append($draft).append($copy).append($share));
		noteSecs(row).forEach(function(s) {
			$k.append($('<div class="in-sec">').text(s[0]));
			var $box, last;
			s[1].forEach(function(c) {
				var g = groupOf(c[0]), $to = $k;
				if (g) { // 학력·자격증은 색 띠 묶음 안에
					if (g !== last) $box = $('<div class="in-kv">').appendTo($('<div class="in-wide in-grp">').addClass(g[1]).append($('<div class="in-grp-t">').text(g[0])).appendTo($k));
					$to = $box;
				}
				last = g;
				if (c[0] === 'hs') $to.append('<span class="in-sch-l"></span>', $('<div class="in-sch">').append(['학교명', '학과(전공)', '입학년월', '졸업년월'].map(function(x) { return $('<span class="in-sch-h">').text(x); })));
				$to.append(noteLabel(c).toggleClass('in-wide', c[1] === PROJECTS)).append(noteInput(c).attr('data-top', c[0]).toggleClass('in-wide', c[1] === PROJECTS));
			});
		});
		var $memo = $('<textarea rows="3" class="form-control form-control-sm" maxlength="3000" placeholder="그 밖에 (예: 약간 말투가 딱딱함, 단가 높음)">').val(note.memo || '')
			.on('input', function() { note.memo = $.trim(this.value); touched('memo'); });
		$k.append('<label>메모</label>').append($memo);
		$('#notePane').empty().append(unreadBox(row.unread), $k);
		paintNoteCard();
		paintDocNeed();
	}

	function noteLabel(c) {
		return $('<label>').text(c[2]).append(c[3] ? $('<small class="d-block text-muted font-weight-normal">').text('여러 개') : '').append(isField(c) ? $('<span class="in-same">').text('기본 정보와 같은 칸') : '');
	}

	function touched(key) { noteDirty = true; if (noteAuto[key]) { delete noteAuto[key]; $('#notePane [data-key=' + key + ']').removeClass('in-auto'); } paintNoteCard(); }

	function noteInput(c) {
		var key = c[0];
		if (isField(c)) {
			var name = c[1].substr(2), $f = formEl(name);
			if (name === 'LOCAL_YN') {
				var $lg = chipGroup(c, function() { return (HR_CODES.HR_LOCAL || []).map(function(x) { return x.NM; }); },
					function() { return hrCodeName('HR_LOCAL', $f.val()); },
					function(x, on) {
						var cd = ((HR_CODES.HR_LOCAL || []).filter(function(o) { return o.NM === x; })[0] || {}).CD || '';
						if (cd && !$f.find('option').filter(function() { return this.value === cd; }).length) $f.append($('<option>').val(cd).text(x)); // ＋ 로 막 추가한 값
						$f.val(on ? '' : cd); paintNoteCard();
					}, 'LOCAL');
				$f.off('change.note').on('change.note', function() { $lg.data('paint')(); paintNoteCard(); });
				return $lg;
			}
			// 같은 칸을 양쪽에서 고칠 수 있게 기본 정보 칸과 값을 주고받는다
			var $i = $('<input type="text" class="form-control form-control-sm">').val($f.val()).on('input', function() { if (name === 'SALARY') digitsOnly(this); $f.val(this.value).trigger('change'); paintNoteCard(); });
			if (name === 'SALARY') $i.attr({ inputmode: 'numeric', placeholder: '숫자만 (만원)' });
			$f.off('input.note change.note').on('input.note change.note', function() { if ($i.val() !== this.value) $i.val(this.value); });
			return $i;
		}
		if (c[1] === RANGE) {
			var $r = $('<span class="d-flex align-items-center" style="gap:4px">');
			['payMin', 'payMax'].forEach(function(k, i) {
				if (i) $r.append('<span>~</span>');
				$r.append($('<input type="text" inputmode="numeric" class="form-control form-control-sm" style="width:110px" maxlength="6">').attr({ placeholder: i ? '최대' : '최소', 'aria-label': c[2] + (i ? ' 최대' : ' 최소') }).val(note[k] || '')
					.on('input', function() { digitsOnly(this); note[k] = this.value; touched(k); }));
			});
			return $r.append('<span class="text-muted">만원</span>');
		}
		if (c[1] === PREV) return prevInput(c);
		if (c[1] === SCHOOL) return schoolInput(c);
		if (c[1] === PROJECTS) return projectInput(c);
		if (key === 'cert') return certInput(c);
		if (!c[1]) {
			return $('<input type="text" class="form-control form-control-sm" maxlength="300">').attr('data-key', key).toggleClass('in-auto', !!noteAuto[key]).val(note[key] || '')
				.on('input', function() { note[key] = $.trim(this.value); touched(key); });
		}
		if (c[3] && !$.isArray(note[key])) note[key] = note[key] ? [note[key]] : [];
		return chipGroup(c, function() { return chipList(c); }, function() { return note[key]; }, function(x, on) {
			if (c[3]) { var i = note[key].indexOf(x); if (i >= 0) note[key].splice(i, 1); else note[key].push(x); } else note[key] = on ? '' : x;
			touched(key);
		});
	}

	// 연봉 ↔ 월급여(12로 나눔, 만원 아래 반올림). from: 방금 적은 쪽
	function prevCalc(n, from) {
		var v = +n[from], year = from === 'prevYear';
		n[year ? 'prevMonth' : 'prevYear'] = v ? String(year ? Math.round(v / 12) : v * 12) : '';
	}
	function prevInput(c) {
		var $i = {}, $w = $('<span class="d-flex flex-wrap align-items-center" style="gap:4px">').attr('data-key', 'prevYear').toggleClass('in-auto', !!noteAuto.prevYear);
		[['prevMonth', '월급여'], ['prevYear', '연봉']].forEach(function(p, x) {
			$i[p[0]] = $('<input type="text" inputmode="numeric" class="form-control form-control-sm" style="width:90px" maxlength="6">').attr('aria-label', c[2] + ' ' + p[1]).val(note[p[0]] || '').on('input', function() {
				digitsOnly(this); note[p[0]] = this.value;
				prevCalc(note, p[0]);
				var o = p[0] === 'prevYear' ? 'prevMonth' : 'prevYear';
				$i[o].val(note[o]); touched('prevYear');
			});
			$w.append($('<span class="small">').toggleClass('ml-3', x > 0).text(p[1]), $i[p[0]], '<span class="text-muted small">만원</span>');
		});
		return $w.append('<span class="text-muted small ml-2">한쪽을 적으면 다른 쪽은 자동 계산(÷12)</span>');
	}

	// 20200515·2020-5-15 → 2020.05.15, 202005 → 2020.05. 날짜가 아니면 그대로
	function certDate(v) {
		var m = /^(\d{4})[-.\/ ]*(\d{1,2})(?:[-.\/ ]*(\d{1,2}))?\.?$/.exec($.trim(v || ''));
		if (!m || +m[2] < 1 || +m[2] > 12 || m[3] && (+m[3] < 1 || +m[3] > 31)) return $.trim(v || '');
		return [m[1], ('0' + +m[2]).slice(-2)].concat(m[3] ? ('0' + +m[3]).slice(-2) : []).join('.');
	}
	function certText(n) { return ($.isArray(n.cert) ? n.cert : n.cert ? [n.cert] : []).map(function(x) { var d = (n.certDts || {})[x]; return x + (d ? '(' + d + ')' : ''); }).join(', '); }

	// 자격증: 칩으로 고르면 아래에 그 자격증의 취득일 칸이 생긴다. 「없음」은 다른 자격증과 같이 못 고른다
	function certInput(c) {
		note.cert = $.isArray(note.cert) ? note.cert.slice() : note.cert ? [note.cert] : [];
		note.certDts = $.extend({}, note.certDts);
		var $rows = $('<div class="in-certs">');
		function pick(x, on) {
			note.cert = on ? note.cert.filter(function(v) { return v !== x; }) : note.cert.filter(function(v) { return (v === '없음') === (x === '없음'); }).concat(x);
			$.each(note.certDts, function(k) { if (note.cert.indexOf(k) < 0) delete note.certDts[k]; });
			touched('cert'); paintRows();
		}
		var $g = chipGroup(c, function() { return chipList(c); }, function() { return note.cert; }, pick);
		function paintRows() {
			$rows.empty();
			note.cert.forEach(function(x) {
				if (x === '없음') return;
				$rows.append($('<div class="in-cert">').append($('<b>').text(x), '<span class="text-muted">취득일</span>',
					$('<input type="text" class="form-control form-control-sm" inputmode="decimal" maxlength="20" placeholder="예: 2020.05.15">').attr('aria-label', x + ' 취득일').val(note.certDts[x] || '')
						.on('input', function() { var v = $.trim(this.value); if (v) note.certDts[x] = v; else delete note.certDts[x]; touched('cert'); })
						.on('change', function() { this.value = certDate(this.value); $(this).trigger('input'); }),
					$('<button type="button" class="btn btn-sm btn-link text-danger p-0 px-1">✕</button>').attr({ title: '빼기', 'aria-label': x + ' 빼기' }).on('click', function() { pick(x, true); $g.data('paint')(); })));
			});
			$rows.toggle($rows.children().length > 0);
		}
		paintRows();
		return $('<div style="min-width:0">').append($g, $rows);
	}

	function schoolInput(c) {
		var key = c[0], $s = $('<div class="in-sch">').attr('data-key', key).toggleClass('in-auto', !!noteAuto[key]);
		[['', '학교명', '', 150], ['Major', '학과(전공)', '', 100], ['Entr', '입학년월', '예: 2006.03', 30], ['Grad', '졸업년월', '예: 2010.02', 30]].forEach(function(p) {
			$('<input type="text" class="form-control form-control-sm">').attr({ maxlength: p[3], placeholder: p[2] || p[1], 'aria-label': c[2] + ' ' + p[1] }).val(note[key + p[0]] || '')
				.on('input', function() { note[key + p[0]] = $.trim(this.value); touched(key); })
				.on('change', function() { // 201002·2010-2 → 2010.02. 「재학중」 같은 글은 그대로
					var m = (p[0] === 'Entr' || p[0] === 'Grad') && /^(\d{4})[-.\/ ]*(\d{1,2})$/.exec($.trim(this.value));
					if (m && +m[2] >= 1 && +m[2] <= 12) { this.value = m[1] + '.' + ('0' + +m[2]).slice(-2); $(this).trigger('input'); }
				}).appendTo($s);
		});
		return $s;
	}

	function projectInput(c) {
		var key = c[0], items = [], $w = $('<div>'), $l = $('<div>').attr('data-key', key).toggleClass('in-auto', !!noteAuto[key]).appendTo($w);
		var cats = prjCats(editing);
		function sync() {
			note[key] = items.map(function(p) { var o = {}; $.each(p, function(k, v) { if ($.isArray(v) ? v.length : v) o[k] = $.isArray(v) ? v.slice() : v; }); return o; }).filter(function(o) { return !$.isEmptyObject(o); });
			syncTop(note);
			touched(key);
		}
				// 한 번에 하나만 펼친다. 접은 카드는 고른 값을 요약으로 보여 준다
		function show($row) { $l.children().each(function() { $(this).data('open')($row && this === $row[0]); }); }
		function add(p, open) {
			items.push(p);
			var $row = $('<div class="in-prj">').appendTo($l), $sum = $('<div class="in-prj-sum">'), $all = $('<div class="in-prj-body">');
			var $i = $('<input type="text" class="form-control form-control-sm" maxlength="300" placeholder="프로젝트명 · 맡은 일">').attr('aria-label', c[2]).val(p.nm || '').on('input', function() { p.nm = $.trim(this.value); sync(); });
			var $del = $('<button type="button" class="btn btn-sm btn-link text-danger p-0 px-1" title="이 프로젝트 빼기" aria-label="이 프로젝트 빼기">✕</button>').on('click', function() {
				items.splice(items.indexOf(p), 1); $row.remove();
				if (!items.length) add({});
				number(); sync();
			});
			function month(k, label) { return $('<input type="month" class="form-control form-control-sm">').attr('aria-label', label).val(p[k] || '').on('input change', function() { p[k] = this.value; sync(); }); }
			var $to = month('to', '종료월').prop('disabled', p.now === 'Y'), $now = $('<input type="checkbox" class="mr-1">').prop('checked', p.now === 'Y').on('change', function() {
				p.now = this.checked ? 'Y' : '';
				if (this.checked) { p.to = ''; $to.val(''); }
				$to.prop('disabled', this.checked); sync();
			});
			var $per = $('<div class="in-prj-per">').append(month('from', '시작월'), '~', $to, $('<label class="mb-0 small text-nowrap">').append($now, '진행중'));
			var $open = $('<button type="button" class="in-chip" style="flex:none">').on('click', function() { show($row.hasClass('open') ? null : $row); });
			function paintSum() {
				$sum.empty();
				GROUPS.forEach(function(g) {
					var v = {};
					g[2].forEach(function(k) { v[k] = p[k]; });
					v = projectVals(v);
					if (v) $('<div>').append($('<b class="in-tag">').addClass(g[1]).text(g[0]), document.createTextNode(v)).appendTo($sum);
				});
				$sum.toggle(!$row.hasClass('open') && $sum.children().length > 0);
			}
			$row.data('open', function(on) { $row.toggleClass('open', !!on); $all.toggle(!!on); $open.text(on ? '접기 ▴' : '항목 고르기 ▾').attr('aria-expanded', !!on); paintSum(); });
			var $in, lastG;
			cats.forEach(function(x) {
				var k = x[0], $g, grp = groupOf(k);
				if (grp !== lastG) $in = $('<div class="in-kv">').appendTo($('<div class="in-grp">').addClass(grp[1]).append($('<div class="in-grp-t">').text(grp[0])).appendTo($all));
				lastG = grp;
				if (k === 'domain') {
					if (!p.domain) p.domain = [];
					$g = domainInput(x, p, sync);
				} else $g = chipGroup(x, function() { return chipList(x); }, function() { return p[k] || (x[3] ? [] : ''); }, function(v, on) {
					if (x[3]) {
						var old = p[k] || [];
						p[k] = on ? old.filter(function(y) { return y !== v; }) : old.concat(v);
					} else p[k] = on ? '' : v;
					sync();
				});
				$g.add($g.find('[data-key]')).removeClass('in-auto').removeAttr('data-key'); // 초록(자동 값) 표시는 카드 묶음 바깥에만
				$in.append($('<label>').text(x[2]), $('<div style="min-width:0">').append($g));
			});
			$row.append($('<div class="in-prj-head">').append('<span class="in-prj-no"></span>', $i, $per, $open, $del), $sum, $all);
			number();
			if (open) show($row); else $row.data('open')(false);
			return $i;
		}
		function number() { $l.find('.in-prj-no').each(function(i) { $(this).text(i + 1); }); }
		var saved = projectList(note[key]);
		(saved.length ? saved : [{}]).forEach(function(p) { add(p); });
		return $w.append($('<button type="button" class="in-chip in-add">＋ 프로젝트 추가</button>').on('click', function() { add({}, true).focus(); }));
	}

	function digitsOnly(el) { var v = el.value.replace(/[^\d]/g, ''); if (v !== el.value) el.value = v; }
	// 계약 예정 급여: 고칠 때만 숫자로(예전 글 값은 그대로 보임)
	$(document).on('input', '#editForm [name=SALARY]', function() { digitsOnly(this); });

	// 업무 도메인 2단계: 위 칩(HR_INTV_DOMAIN)을 고르면 그 아래 세부 칩(HR_INTV_DOMAIN2 의 「금융 > 여신」)이 펼쳐진다. 값은 「금융」 또는 「금융 > 여신」
	function domainInput(c, o, done) {
		if (!$.isArray(o.domain)) o.domain = o.domain ? [o.domain] : [];
		var SEP = ' > ', $sub = $('<div class="w-100 d-flex flex-column" style="gap:4px;margin-top:4px">');
		function top(v) { return v.split(SEP)[0]; }
		function tops() { var r = []; o.domain.forEach(function(v) { if (r.indexOf(top(v)) < 0) r.push(top(v)); }); return r; }
		var $g = chipGroup(c, function() { return chipList(c); }, tops, function(x, on) {
			if (on) o.domain = o.domain.filter(function(v) { return top(v) !== x; }); else o.domain.push(x);
			done(); paintSub();
		});
		function paintSub() {
			$sub.empty();
			tops().forEach(function(t) {
				var pre = t + SEP, c2 = ['domain', 'DOMAIN2', t + ' 세부', true, pre];
				var $s = chipGroup(c2, function() {
					return (HR_CODES.HR_INTV_DOMAIN2 || []).map(function(x) { return x.NM; }).filter(function(n) { return n.indexOf(pre) === 0; }).map(function(n) { return n.substr(pre.length); });
				}, function() {
					return o.domain.filter(function(v) { return v.indexOf(pre) === 0; }).map(function(v) { return v.substr(pre.length); });
				}, function(y) {
					var i = o.domain.indexOf(pre + y);
					if (i >= 0) o.domain.splice(i, 1); else o.domain.push(pre + y);
					var subs = o.domain.filter(function(v) { return v.indexOf(pre) === 0; }).length, bare = o.domain.indexOf(t);
					if (subs && bare >= 0) o.domain.splice(bare, 1); // 세부를 고르면 「금융」 단독은 뺀다
					if (!subs && bare < 0) o.domain.push(t); // 세부를 다 풀어도 위 칩은 고른 채로
					done();
				});
				$sub.append($('<div class="d-flex align-items-center flex-wrap" style="gap:6px">').append($('<small class="text-muted">').text('└ ' + t)).append($s));
			});
		}
		paintSub();
		return $('<div class="d-flex flex-wrap">').append($g).append($sub);
	}

	// 칩 묶음. list(): 예시, cur(): 지금 값(문자 또는 배열), pick(x, 눌려 있었나), codeKind: 기본 정보 칸 칩의 ＋ 대상(LOCAL = 지방 가능). c[4]: 예시 이름 앞말(업무 도메인 세부 「금융 > 」)
	function chipGroup(c, list, cur, pick, codeKind) {
		var key = c[0], code = codeKind || (typeof c[1] === 'string' && !isField(c) ? c[1] : null);
		var $g = $('<span class="d-flex flex-wrap" style="gap:4px" role="group">').attr({ 'aria-label': c[2], 'data-key': key }).toggleClass('in-auto', !!noteAuto[key]);
		function paint() {
			var v = cur(), vs = $.isArray(v) ? v : v ? [v] : [], all = list();
			vs.forEach(function(x) { if (all.indexOf(x) < 0) all.push(x); }); // 목록에서 빠진 지난 값도 고른 채로
			$g.empty();
			all.forEach(function(x) {
				var on = vs.indexOf(x) >= 0;
				$g.append($('<button type="button" class="in-chip">').attr('aria-pressed', on).text(x).on('click', function() {
					if (noteEditCodes && code && code !== 'LOCAL') return bootbox.confirm('「' + x + '」 예시를 ' + c[2] + ' 목록에서 뺄까요? 이미 남긴 기록은 그대로예요.', function(ok) {
						if (ok) hrPost('/admin/hr/interviewCodeData.do', { KIND: code, ACT: 'DEL', NM: (c[4] || '') + x }, function(res) { hrSetCodes(res.result); paint(); });
					});
					pick(x, on);
					paint();
				}));
			});
			if (code) $g.append($('<button type="button" class="in-chip in-add" title="예시 추가">＋</button>').on('click', function() {
				bootbox.prompt({ title: c[2] + ' 예시 추가', callback: function(x) {
					x = $.trim(x || '');
					if (x) hrPost('/admin/hr/interviewCodeData.do', { KIND: code, ACT: 'ADD', NM: (c[4] || '') + x }, function(res) {
						hrSetCodes(res.result);
						var v2 = cur();
						if (!($.isArray(v2) ? v2.indexOf(x) >= 0 : v2 === x)) pick(x, false);
						paint();
					});
				} });
			}));
		}
		$g.data('paint', paint);
		paint();
		return $g;
	}

	function noteOut() {
		var out = {};
		$.each(note, function(k, x) { if ($.isArray(x) ? x.length : $.isPlainObject(x) ? !$.isEmptyObject(x) : x) out[k] = x; }); // 빈 칸은 저장하지 않는다
		return out;
	}
	function noteJson() {
		var out = noteOut(), auto = Object.keys(noteAuto).filter(function(k) { return out[k] != null; });
		if ($.isEmptyObject(out)) return '';
		if (auto.length) out._auto = auto; // 아직 확인 안 한(초록) 자동 값
		return JSON.stringify(out);
	}

	// share: 보고 내용 끝에 이 면접자 창 바로 열기 주소(받는 사람은 로그인 뒤 바로 열림, 면접 관리 권한 있는 사람만)
	function copyNote(share) {
		var text = noteReport(curRow(), noteOut());
		if (share) {
			if (!editing.INTV_SQ) return bootbox.alert('먼저 저장해야 공유 주소가 생겨요.');
			text += '\n\n▶ 면접자 창 바로 열기: ' + location.origin + '/admin/hr/openInterviewList.do?INTV_SQ=' + editing.INTV_SQ;
		}
		copyText(text, share ? '보고 내용과 바로 열기 주소를 복사했어요. 메신저에 붙여 넣어 공유하세요.' : '보고 내용을 복사했어요.');
	}
	// http 로 접속해도 되도록 clipboard API 대신 execCommand(팝업이 초점을 붙잡으므로 팝업 안에 임시 칸)
	function copyText(text, okMsg) {
		var $t = $('<textarea aria-hidden="true" style="position:fixed;top:0;left:-9999px;">').val(text).appendTo($('#editModal.show .modal-body')[0] || 'body'); // 목록 📋 는 창이 닫혀 있어 body 에
		$t[0].select();
		var ok = false;
		try { ok = document.execCommand('copy'); } catch (e) {}
		$t.remove();
		hrToast(ok ? okMsg : '복사하지 못했어요.');
	}

	// 간략 주소: 시·도 + 시·군·구까지(예: 경기 안양시 만안구 현충로… → 경기 안양시 만안구, 경기 화성시 동탄… → 경기 화성시)
	function shortAddr(a) {
		var t = $.trim(a || '').split(/\s+/).filter(Boolean), i;
		for (i = 1; i < t.length && i < 3; i++) if (/[구군]$/.test(t[i])) return t.slice(0, i + 1).join(' ');
		for (i = 1; i < t.length && i < 3; i++) if (/시$/.test(t[i])) return t.slice(0, i + 1).join(' ');
		return t.slice(0, 2).join(' ');
	}

	// 기본 정보 탭 위 요약 카드(면접결과가 있을 때만). 「요약 복사」는 인적 사항 + 카드 줄을 메신저용 글로
	// 요약 복사 글: 맨 위 면접일·합격결과·추천도, 그 아래 묶음(인적 사항·근무 조건·경력·스킬·인상). 묶음에 없는 새 카드 줄은 「기타」로
	var SUM_SECS = [['■ 근무 조건', ['희망 계약', '직전 단가', '희망 단가', '희망 지역', '출퇴근 · 지방', '일정']], ['■ 경력 · 스킬', ['등급 · 연차', '업무 이해도', '기술 이해도', '업무 도메인', '스킬']], ['■ 인상', ['성격 · 소통']]];
	function summaryText(r, n, items) {
		var m = {}, used = { '추천도': 1, '병역 · 결혼': 1 }, L = ['[' + r.APLY_NM + ' 면접결과 요약]'];
		items.forEach(function(x) { m[x[0]] = x[1]; });
		function sec(title, lines) { lines = lines.filter(Boolean); if (lines.length) L.push.apply(L, ['', title].concat(lines)); }
		function rows(keys) { return keys.map(function(k) { used[k] = 1; return m[k] && '-' + k + ' : ' + m[k]; }); }
		if (r.INTV_DT) L.push('면접일 : ' + r.INTV_DT + '(' + '일월화수목금토'.charAt(new Date(r.INTV_DT + 'T00:00:00').getDay()) + ')' + (r.INTV_TM ? ' ' + r.INTV_TM : ''));
		L.push('합격결과 : ' + (hrCodeName('HR_RESULT', r.RESULT_ST) || '미정') + ' · 추천도 : ' + (n.verdict || '미정'));
		var age = $.trim(r.AGE || '');
		sec('■ 인적 사항', [[r.APLY_NM, hrCodeName('HR_GENDER', r.GENDER), /^\d+$/.test(age) ? age + '세' : age, r.PHONE].filter(Boolean).join(' · '),
			[shortAddr(r.ADDR) && '주소 : ' + shortAddr(r.ADDR), r.STATION && '인근역 : ' + r.STATION].filter(Boolean).join(' / '), m['병역 · 결혼'] && '병역 · 결혼 : ' + m['병역 · 결혼']]);
		SUM_SECS.forEach(function(s) { sec(s[0], rows(s[1])); });
		sec('■ 기타', items.filter(function(x) { return !used[x[0]]; }).map(function(x) { return '-' + x[0] + ' : ' + x[1]; }));
		return L.join('\n');
	}

	function paintNoteCard() {
		var n = noteOut(), r = curRow(), $c = $('#noteCard').empty();
		if ($.isEmptyObject(n)) return;
		var items = noteItems(r, n);
		var $g = $('<div class="nc-grid">');
		items.forEach(function(x) { $g.append($('<div>').append($('<span>').text(x[0])).append(document.createTextNode(x[1]))); });
		var text = summaryText(r, n, items);
		$c.append($('<div class="nc">').append($('<div class="nc-head">').append('<b>📝 면접결과 요약</b>')
			.append($('<button type="button" class="btn btn-sm btn-outline-primary py-0 ml-auto">').text('📋 요약 복사').on('click', function() { copyText(text, '면접결과 요약을 복사했어요. 메신저에 붙여 넣어 공유하세요.'); }))
			.append($('<button type="button" class="btn btn-sm btn-link p-0 ml-2">').text('면접결과 탭에서 고치기').on('click', function() { showPane('note'); }))).append($g));
	}

	function rowSub(r) { var p = rowSubParts(r); return p[0].concat(p[1]).join(' · '); }
	// 합격자만 [[추천도], [이전경력 합산(경력직만), 인근역, 지방가능]]. 캘린더는 추천도를 첫 줄 칩으로, 나머지를 셋째 줄로
	function rowSubParts(r) {
		if (r.RESULT_ST !== 'PASS') return [[], []];
		var cs = r.HIRE_CD === 'EXP' && careerSum(r.CAREER);
		return [[noteOf(r).verdict].filter(Boolean), [cs && '이전경력 ' + cs, r.STATION, hrCodeName('HR_LOCAL', r.LOCAL_YN) === '가능' && '지방가능'].filter(Boolean)];
	}

	// 이전경력 글의 기간을 회사별로 더한다: 「뉴제이플러스 6개월, 컨넥트밸류 3개월」 → 9개월, 「A 2년 6개월, B 1년」 → 3년 6개월.
	// 기간 숫자가 없으면 글 앞부분(15자)을 그대로
	// 이력서에서 읽은 글은 「총 15년 2개월 · 회사…」 라 총 경력을 그대로 쓴다(겹친 기간·재직중 때문에 합과 다를 수 있다)
	function careerSum(t) {
		t = $.trim(t || '').replace(/^총 ([\d년개월 ]+) · .*/, '$1');
		var m = 0, hit = false, re = /(\d+)\s*년(?:\s*(\d+)\s*개?월)?|(\d+)\s*개?월/g, x;
		while ((x = re.exec(t))) { hit = true; m += x[1] ? +x[1] * 12 + +(x[2] || 0) : +x[3]; }
		if (!hit) return t.length > 15 ? t.slice(0, 15) + '…' : t;
		return m ? [Math.floor(m / 12) && Math.floor(m / 12) + '년', m % 12 && m % 12 + '개월'].filter(Boolean).join(' ') : '';
	}

	// 캘린더 이름 옆 「 (7년 10개월)」: 경력직만. 면접결과 연차가 먼저, 없으면 이전경력 기간의 합. 둘 다 없으면 빈 글
	function yearsText(r) {
		var v = r.HIRE_CD !== 'EXP' ? '' : $.trim(noteOf(r).years) || (/\d\s*(년|개?월)/.test(r.CAREER) ? careerSum(r.CAREER) : '');
		return v ? ' (' + v + ')' : '';
	}

	// 목록 줄의 📋: 저장된 기록으로 같은 요약 글을 만든다(참석했거나 기록이 있을 때만 버튼이 보인다)
	function copyRowSummary(r) {
		var n = noteOf(r);
		copyText(summaryText(r, n, noteItems(r, n)), r.APLY_NM + ' 면접결과 요약을 복사했어요. 메신저에 붙여 넣어 공유하세요.');
	}

	// 요약 카드·요약 복사의 줄 [이름, 값]. 값이 빈 줄은 뺀다
	// 주요 스킬셋: 프론트 / 백엔드 / DB / 프레임워크 / 특수(면접결과 기록)
	function skillsOf(n) { return [n.fe, n.be, n.db, n.fw, n.sp].map(nv).filter(Boolean).join(' / '); }
	function skillText(r) { return skillsOf(noteOf(r)); }

	function noteItems(r, n) {
		var skills = skillsOf(n);
		return [['추천도', n.verdict], ['등급 · 연차', [n.grade, n.years].filter(Boolean).join(' · ')], ['업무 이해도', n.workLv], ['기술 이해도', n.score || n.tech],
			['희망 계약', nv(n.contract)], ['직전 단가', prevText(n)], ['희망 단가', rangeText(n) || priceText(n)], ['희망 지역', nv(n.area) + (n.areaNo && n.areaNo.length ? ' / 불가 ' + nv(n.areaNo) : '')],
			['출퇴근 · 지방', [n.commute, hrCodeName('HR_LOCAL', r.LOCAL_YN)].filter(Boolean).join(' · ')], ['병역 · 결혼', [n.military, n.married].filter(Boolean).join(' · ')],
			['스킬', skills], ['업무 도메인', [nv(n.domain), nv(n.pos)].filter(Boolean).join(' / ')],
			['성격 · 소통', [nv(n.pers || n.atti), n.comm && '소통 ' + n.comm].filter(Boolean).join(' · ')], ['일정', n.sched]].filter(function(x) { return x[1]; });
	}

	// 서류에서 못 읽은 것 안내(글 목록). 없으면 빈 묶음
	function unreadBox(msgs) { return $((msgs || []).map(function(m) { return $('<div class="alert alert-warning py-2 px-3 mb-2 small" role="alert">').text('⚠ ' + m)[0]; })); }

	// 면접결과 탭을 처음 열 때, 기록이 비어 있고 서류가 있으면 한 번 자동으로 채운다
	function autoDraft() {
		if (noteDrafted || !editing.INTV_SQ) return;
		var empty = AUTO_KEYS.every(function(k) { return !nv(note[k]); });
		if (empty) draftNote(false);
	}

	// 올해 면접자 중 서류가 있는 사람을 한 명씩 읽어 빈 칸과 빠진 기술을 채워 저장한다. 서류를 하나라도 불러오지 못한 사람은 저장하지 않는다
	$('#btnFillAll').on('click', function() {
		var yr = String(new Date().getFullYear()), hasDoc = function(r) { return String(r.INTV_DT || '').slice(0, 4) === yr && Object.keys(DOCS).some(function(k) { return r[DOCS[k][1]] === 'Y'; }); };
		bootbox.confirm(yr + '년 면접자 중 서류가 있는 <b>' + rows.filter(hasDoc).length + '명</b>의 면접결과 빈 칸과 빠진 기술을 서류에서 읽어 채우고 <b>바로 저장</b>할까요?<br><small class="text-muted">직접 적은 값은 지우거나 바꾸지 않아요. 일부러 뺀 기술은 다시 들어올 수 있어요. 한 명에 몇 초씩 걸리니 끝날 때까지 이 화면을 열어 두세요. 양식이 달라 못 읽은 서류는 피드백에 등록돼요.</small>', function(ok) {
			if (ok) $.post('/admin/hr/interviewListData.do', function(res) { fillAll((res.list || []).filter(hasDoc)); }); // 그사이 바뀐 기록이 있을 수 있어 새로 받는다
		});
	});
	function fillAll(list) {
		var stop = false, running = true, R = { ok: [], none: 0, unread: [], fail: [] }, $msg = $('<div role="status" aria-live="polite">');
		var $dlg = bootbox.dialog({ title: '📎 서류에서 전체 채우기', message: $msg, closeButton: false, buttons: { stop: { label: '멈추기', className: 'btn-sm btn-outline-secondary fill-stop', callback: function() { if (running) { stop = true; return false; } } } } });
		function names(t, a) { return a.length ? $('<div class="mt-2">').append($('<b>').text(t + ' ' + a.length + '명'), $('<div class="small" style="max-height:180px;overflow:auto;white-space:pre-line">').text(a.join('\n'))) : ''; }
		function end(why) {
			running = false; editing = null; noteDirty = false;
			$msg.empty().append($('<div>').text((why || '끝났어요.') + ' 채워서 저장 ' + R.ok.length + '명 · 채울 빈 칸 없음 ' + R.none + '명'), names('채운 사람', R.ok), names('⚠ 저장하지 못한 사람', R.fail), names('⚠ 양식이 달라 못 읽은 것이 있는 사람', R.unread));
			$dlg.find('.fill-stop').text('닫기');
			load();
		}
		(function next(i) {
			if (stop || i >= list.length) return end(stop && i < list.length ? '멈췄어요(' + i + '/' + list.length + ').' : '');
			var row = editing = list[i], old = noteOf(row), who = row.APLY_NM + ' (' + row.INTV_DT + ')';
			$msg.text((i + 1) + ' / ' + list.length + ' · ' + row.APLY_NM + ' 님 서류를 읽는 중…');
			$.Deferred().resolve().then(function() {
				hrFillForm('#editForm', FIELDS, row);
				buildNote(row);
				return draftNote(false, true);
			}).then(function(n) {
				if (row.needLink) return;
				if (row.docFail) { R.fail.push(who + ' : ' + row.unread.join(' ')); return; }
				if (row.unread.length) R.unread.push(who + ' : ' + row.unread.join(' '));
				if (!n) { R.none++; return; }
				// 예전 기록의 주소·역은 창에서 저장할 때 기본 정보로 옮겨진다. 여기서는 기본 정보를 저장하지 않으니 기록에 그대로 남긴다
				if (old.addr && !$.trim(row.ADDR)) note.addr = old.addr;
				if (old.station && !$.trim(row.STATION)) note.station = old.station;
				return $.post('/admin/hr/saveInterviewNoteData.do', { INTV_SQ: row.INTV_SQ, INTV_NOTE: noteJson(), PREV: row.INTV_NOTE || '' }).then(function(res) {
					if (res && res.result) R.ok.push(who + ' : ' + n + '칸'); else R.fail.push(who + ' : ' + (res && res.error || '저장 실패'));
				});
			}).then(null, function() { R.fail.push(who + ' : 처리하지 못했어요'); return $.Deferred().resolve(); })
				.then(function() { if (row.needLink) end('구글 연동이 필요해 멈췄어요.'); else next(i + 1); });
		})(0);
	}

	// 첨부(이력서·프로필·포트폴리오) 글에서 비어 있는 사실 항목만 채운다(초록). 고치면 확정. 채운 칸 수를 돌려준다(그사이 다른 면접자를 열었으면 없음)
	// all: 직접 적은 기록에도 빠진 기술을 더한다(전체 채우기)
	function draftNote(manual, all) {
		noteDrafted = true;
		var kinds = Object.keys(DOCS).filter(function(k) { return editing[DOCS[k][1]] === 'Y'; });
		if (!kinds.length) { if (manual) bootbox.alert('첨부된 이력서·프로필·포트폴리오가 없어요. 서류 탭에서 먼저 올려 주세요.'); return $.Deferred().resolve(0); }
		var texts = [], cvs = {}, row = editing, unread = [];
		row.docFail = row.needLink = false;
		return $.when.apply($, kinds.map(function(k) {
			return $.post('/admin/hr/interviewDocTextData.do', { INTV_SQ: row.INTV_SQ, KIND: k }).then(function(res) {
				if (res && res.result) { texts.push(res.result.text || ''); cvs[k] = res.result.cv || {}; }
				if (!res || !res.result) row.docFail = true;
				if (res && res.error && res.error.indexOf('[연동 필요:') === 0) row.needLink = true;
				if (res && (res.error && res.error.indexOf('[연동 필요:') !== 0 || res.result && res.result.unread)) unread.push(res.error ? DOCS[k][0] + ': ' + res.error : res.result.unread);
			}, function() { row.docFail = true; unread.push(DOCS[k][0] + '을(를) 불러오지 못했어요. 잠시 뒤 「첨부에서 채우기」를 눌러 주세요.'); return $.Deferred().resolve(); });
		})).then(function() {
			if (editing !== row) return; // 그사이 다른 면접자를 열었으면 버린다
			row.unread = unread;
			$('#notePane > .alert').remove();
			$('#notePane').prepend(unreadBox(unread));
			return addChips(cvs, manual, all).then(function() {
				if (editing !== row) return;
				var n = fillFromText(texts.join('\n'), cvs, manual, all);
				if (manual) hrToast(n ? '첨부 서류에서 ' + n + '칸을 채웠어요(초록 테두리).' : '첨부 서류에서 채울 수 있는 빈 칸이 없어요.');
				return n;
			});
		});
	}

	// 글에 그 낱말이 있는지(영문은 낱말 단위라 Java 가 JavaScript 에 걸리지 않는다)
	function textHas(low, word) {
			var w = word.toLowerCase().replace(/[·\s]+/g, ' ').trim();
			if (!w || w.length < 2 && !/[가-힣]/.test(w)) return false;
			return w.split(' ').every(function(p) { return /^[a-z0-9.#+\/ -]+$/.test(p) ? new RegExp('(^|[^a-z0-9])' + p.replace(/[.*+?^$(){}|[\]\\\/]/g, '\\$&') + '($|[^a-z0-9])').test(low) : low.indexOf(p) >= 0; });
	}
	// 글에 있는 칩. 「교육」 업무단은 학력·교육 칸 때문에 늘 걸려서 뺀다
	function chipsIn(c, text) {
		var low = text.toLowerCase();
		return chipList(c).filter(function(x) { return x !== '없음' && x !== '해당 없음' && !(c[0] === 'domain' && x === '교육') && textHas(low, x); });
	}

	// ── 서류에는 있는데 선택지에 없는 기술·자격증: 선택지(공통코드)에 추가하고 고른다 ──
	var TECH_KEYS = ['fe', 'be', 'db', 'fw', 'sp'], FRONT = /^(html|css|scss|sass|typescript|angular|svelte|xplatform|miplatform|flutter|ajax|bootstrap|flex)/;
	// 같은 기술인지 견주는 이름: 대소문자·띄어쓰기·점, 흔한 줄임말, 끝의 js 를 맞춘다
	function techKey(s) {
		var k = s.toLowerCase().replace(/[\s._,\-·\/]+/g, '');
		if (/^(전자정[부보](표준)?(프레임워크|framework|fw)?|egov(frame(work)?)?)\d*$/.test(k)) return '전자정부';
		if (/^(win|windows?)(server)?\d*$/.test(k)) return 'windows';
		k = { js: 'javascript', ts: 'typescript', jdk: 'java', postgre: 'postgresql', sqlserver: 'mssql' }[k] || k;
		return k.length > 4 ? k.replace(/js$/, '') : k;
	}
	function noVer(s) { return s.replace(/\s*v?\d[\d.]*[a-z]?$/i, ''); }
	// 그 이름의 칩 [[항목, 칩]…]. 이름 그대로 먼저, 없으면 버전을 떼고(DB2 는 DB2, Java 17 은 Java)
	function techHit(nm) {
		return [nm, noVer(nm)].reduce(function(got, s) {
			var k = techKey(s), l = [];
			if (got.length || !k) return got;
			prjCats(editing).forEach(function(c) { if (TECH_KEYS.indexOf(c[0]) >= 0) chipList(c).forEach(function(x) { if (techKey(x) === k) l.push([c[0], x]); }); });
			return l;
		}, []);
	}
	// 적힌 글 하나를 기술 이름들로. 괄호 설명은 떼고, 이름이 아닌 것(「-」·「내부 프레임워크」·긴 글)은 버린다
	function techNames(s) {
		var nm = s.replace(/\([^()]*\)/g, ' ').replace(/^.*\(/, '').replace(/[)\[\]]/g, ' ').replace(/\s+(외|등)\s*$/, '').replace(/\s+/g, ' ').replace(/^[-•·*:\s]+|[,:;\s]+$/g, ''), ws = nm.split(' ');
		if (!nm || techHit(nm).length) return nm ? [nm] : [];
		if (ws.length > 1 && ws.every(function(x) { return techHit(x).length; })) return ws;
		if (nm.length > 30 || ws.length > 3 || !/[a-z가-힣]/i.test(nm) || /^[^cr]$/i.test(nm) || /^(pl|os|db|tool|etc|n\/?a|framework|프레임워크|없음)$/i.test(nm) || /(내부|자체|사내)|(함|개발|운영|사용|습니다)$/.test(nm)) return [];
		return [nm];
	}
	// 이력서 스킬 줄: 구분 기호나 두 칸 띄움으로 나누고, 없으면 아는 이름부터 묶어 낱말로 나눈다. 새 이름은 영문이 든 것만
	function skillNames(lines) {
		var out = [];
		(lines || []).forEach(function(line) {
			var parts = line.split(/[,\t•|;]|\s{2,}/).map($.trim).filter(Boolean);
			if (parts.length === 1 && !techHit(parts[0]).length) {
				var ws = parts[0].split(' '); parts = [];
				while (ws.length) {
					var n = Math.min(3, ws.length);
					while (n > 1 && !techHit(ws.slice(0, n).join(' ')).length) n--;
					parts.push(ws.splice(0, n).join(' '));
				}
			}
			parts.forEach(function(p) { (techHit(p).length ? [p] : p.split('/')).forEach(function(x) { out = out.concat(techNames(x)); }); });
		});
		return out.filter(function(x) { return /[a-z]/i.test(x) || techHit(x).length; });
	}
	// 프로젝트 하나의 기술 칸 → [[없을 때 넣을 항목, 이름]…]
	function techOf(x) {
		var out = [];
		$.each({ LANG: 'be', DB: 'db', FW: 'fw', SP: 'sp', OS: 'sp' }, function(col, key) {
			String((x.SK || {})[col] || '').split(',').forEach(function(s) { techNames(s).forEach(function(nm) { out.push([key === 'be' && FRONT.test(techKey(nm)) ? 'fe' : key, nm]); }); });
		});
		return out;
	}
	// 이름들을 카드에 고른다. 새로 고른 수를 돌려준다
	function pickTech(p, list) {
		var n = 0;
		list.forEach(function(t) { techHit(t[1]).forEach(function(h) { p[h[0]] = asList(p[h[0]]); if (p[h[0]].indexOf(h[1]) < 0) { p[h[0]].push(h[1]); n++; } }); });
		return n;
	}
	function outCard(p) { return p.nm === '프로젝트 외 경험'; }
	function firstOf(cvs, order, k) { return order.map(function(d) { return (cvs[d] || {})[k]; }).filter(function(v) { return v && v.length; }); }
	// 서류의 프로젝트를 어떻게 넣을지. fresh: 비었거나 자동으로 모은 기술 카드뿐이라 새로 읽는다. more: 있는 것 뒤에 더한다. tech: 있는 카드에 기술만 보탠다(아직 고치지 않은 자동 값이거나 전체 채우기 all)
	// 직접 적은 프로젝트가 있으면 버튼을 직접 누를 때(add)만 더한다. 이름이 하나라도 겹치면 이미 가져온 것이라 더하지 않는다(지운 것을 되살리지 않게)
	function prjMode(cvs, add, all) {
		var had = projectList(note.project), prjs = firstOf(cvs, ['PROFILE', 'RESUME', 'PORTFOLIO'], 'PRJS')[0] || [], fresh = had.every(function(p) { return noteAuto.project && outCard(p); });
		return { had: had, prjs: prjs, fresh: fresh, tech: (!!noteAuto.project || !!all) && !fresh,
			more: !fresh && prjs.length > 0 && (!!add || had.every(outCard)) && !had.some(function(p) { return prjs.some(function(x) { return x.NM === p.nm; }); }) };
	}
	// 카드에 없는 서류 프로젝트의 기술과 이력서 스킬: 「프로젝트 외 경험」 카드에 넣을 것. 전체 채우기가 아니면 이력서 스킬만(지운 프로젝트를 되살리지 않게)
	function looseTech(m, cvs, all) {
		var out = [];
		if (all && m.tech && !m.more) m.prjs.forEach(function(x) { if (!m.had.some(function(p) { return p.nm === x.NM; })) out = out.concat(techOf(x)); });
		return out.concat(skillNames((cvs.RESUME || {}).SKILLS).map(function(nm) { return [FRONT.test(techKey(nm)) ? 'fe' : 'sp', nm]; }));
	}
	// 고를 값 중 선택지에 없는 것을 먼저 추가한다. 추가하지 못해도 있는 선택지로 채운다
	function addChips(cvs, add, all) {
		var m = prjMode(cvs, add, all), want = [], seen = {}, kind = {};
		prjCats(editing).forEach(function(c) { kind[c[0]] = c[1]; });
		function need(k, nm) { var s = k + techKey(nm); if (!seen[s]) { seen[s] = 1; want.push(k + '\t' + nm); } }
		var tech = [];
		if (m.fresh || m.more) m.prjs.forEach(function(x) { tech = tech.concat(techOf(x)); });
		else if (m.tech) m.prjs.forEach(function(x) { if (m.had.some(function(p) { return p.nm === x.NM; })) tech = tech.concat(techOf(x)); });
		if (m.fresh || m.tech) tech = tech.concat(looseTech(m, cvs, all));
		tech.forEach(function(t) { if (!techHit(t[1]).length) need(kind[t[0]], t[1].replace(/\s+v?\d[\d.]*[a-z]?$/i, '')); });
		if (!nv(note.cert) || noteAuto.cert) {
			var certs = chipList(['cert', 'CERT']);
			firstOf(cvs, ['RESUME', 'PROFILE'], 'CERTS').forEach(function(l) { l.forEach(function(x) { if (certs.indexOf(x.NM) < 0) need('CERT', x.NM); }); });
		}
		if (!want.length) return $.Deferred().resolve();
		return $.post('/admin/hr/interviewCodeData.do', { KIND: 'ALL', ACT: 'AUTO', NM: want.join('\n') }).then(function(res) { if (res && res.result) hrSetCodes(res.result); }, function() { return $.Deferred().resolve(); });
	}

	// cvs: 서류마다 서버가 읽은 값 { RESUME, PROFILE, PORTFOLIO }. 학력·자격증은 이력서가, 프로젝트는 프로필(수행이력 표)이 먼저다
	function fillFromText(text, cvs, add, all) {
		var filled = 0, cats = noteCats(editing);
		var by = function(order, k) { return order.map(function(d) { return (cvs[d] || {})[k]; }).filter(function(v) { return v && (!$.isArray(v) || v.length); }); };
		function set(key, v) { note[key] = v; noteAuto[key] = true; filled++; }
		cats.forEach(function(c) {
			var key = c[0];
			if (AUTO_KEYS.indexOf(key) < 0 || key === 'cert' || nv(note[key])) return;
			var hit = chipsIn(c, text);
			if (key === 'military') hit = /군필|병역필|만기\s*전역|병장\s*제대/.test(text) ? ['군필'] : /미필/.test(text) ? ['미필'] : /면제/.test(text) ? ['면제'] : [];
			if (!hit.length) return;
			set(key, c[3] ? hit : hit[0]);
		});
		var years = (text.match(/경력\s*[:：]?\s*(?:총\s*)?(\d{1,2})\s*년(?:\s*(\d{1,2})\s*개월)?/) || []);
		if (years[1] && cats.some(function(c) { return c[0] === 'years'; }) && !note.years) set('years', years[1] + '년' + (years[2] ? ' ' + years[2] + '개월' : ''));
		var docs = ['RESUME', 'PROFILE', 'PORTFOLIO'], found = false;
		[['hs', 'HS'], ['univ', 'UNIV']].forEach(function(p) {
			var s = by(docs.slice(0, 2), p[1])[0];
			if (!s) return;
			found = true;
			if (note[p[0]] || note[p[0] + 'Major'] || note[p[0] + 'Entr'] || note[p[0] + 'Grad']) return;
			set(p[0], s.NM);
			note[p[0] + 'Major'] = s.MAJOR || ''; note[p[0] + 'Entr'] = s.ENTR || ''; note[p[0] + 'Grad'] = s.GRAD || '';
		});
		var edu = by(['RESUME'], 'EDU')[0], eduKey = /고등|고졸/.test(edu || '') ? 'hs' : 'univ';
		if (edu && !found && !note[eduKey]) set(eduKey, edu); // 학교 줄을 나누지 못한 양식은 한 줄 그대로
		if (!nv(note.cert)) {
			var dts = {}, names = [];
			by(docs.slice(0, 2), 'CERTS').forEach(function(l) { l.forEach(function(x) { if (names.indexOf(x.NM) < 0) names.push(x.NM); if (x.DT && !dts[x.NM]) dts[x.NM] = x.DT; }); });
			if (names.length) { set('cert', names); note.certDts = dts; }
		}
		if (editing.HIRE_CD === 'EXP' && !note.prevYear && !note.prevMonth && by(['RESUME'], 'PREV_YEAR')[0]) { set('prevYear', by(['RESUME'], 'PREV_YEAR')[0]); prevCalc(note, 'prevYear'); }
		var m = prjMode(cvs, add, all), had = m.had, fresh = m.fresh, pc = prjCats(editing), more = 0;
		if (fresh || m.more) {
			var read = m.prjs.map(function(x) {
				var p = $.extend({ nm: x.NM }, x.FROM && { from: x.FROM }, x.TO ? { to: x.TO } : x.FROM && { now: 'Y' });
				pc.forEach(function(c) {
					if (AUTO_KEYS.indexOf(c[0]) < 0) return;
					var hit = chipsIn(c, x.TEXT || '');
					if (hit.length) p[c[0]] = hit;
				});
				pickTech(p, techOf(x));
				return p;
			});
			note.project = fresh ? read : had.filter(function(p) { return !outCard(p); }).concat(read, had.filter(outCard));
			// 서류 전체 글에만 있는 기술은 「프로젝트 외 경험」 카드로
			if (fresh) pc.forEach(function(c) { if (AUTO_KEYS.indexOf(c[0]) >= 0) note[c[0]] = chipsIn(c, text); });
			foldTop(note); syncTop(note);
			if (note.project.length) more = 1;
		} else if (m.tech) m.prjs.forEach(function(x) { had.forEach(function(p) { if (p.nm === x.NM) more += pickTech(p, techOf(x)); }); note.project = had; });
		// 어느 프로젝트에도 없는 기술은 「프로젝트 외 경험」 카드로
		if (fresh || m.tech) {
			var card = note.project.filter(outCard)[0] || { nm: '프로젝트 외 경험' };
			looseTech(m, cvs, all).forEach(function(t0) {
				var nm = t0[1], h = techHit(nm);
				if (h.length && !note.project.some(function(p) { return h.some(function(t) { return asList(p[t[0]]).indexOf(t[1]) >= 0; }); })) more += pickTech(card, [['', nm]]);
				if (more && note.project.indexOf(card) < 0 && Object.keys(card).length > 1) note.project.push(card);
			});
		}
		// 직접 적은 기록에 기술만 보탠 것은 「자동 값」으로 바꾸지 않는다(다음에 다시 읽어 덮지 않게)
		if (more) { syncTop(note); if (fresh || m.more) noteAuto.project = true; filled++; }
		if (filled) { noteDirty = true; buildNoteKeep(); }
		return filled;
	}

	// 채운 값으로 탭을 다시 그린다(고른 값·초록 표시는 그대로)
	function buildNoteKeep() {
		var keep = $.extend(true, {}, note), auto = $.extend({}, noteAuto), dirty = noteDirty;
		var saved = editing.INTV_NOTE;
		editing.INTV_NOTE = JSON.stringify($.extend({}, keep, { _auto: Object.keys(auto) }));
		buildNote(editing);
		editing.INTV_NOTE = saved;
		noteDirty = dirty; noteDrafted = true;
	}

	</script>
</body>
</html>
