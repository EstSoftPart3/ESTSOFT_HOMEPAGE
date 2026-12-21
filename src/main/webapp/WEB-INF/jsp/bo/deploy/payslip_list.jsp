<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_head.jspf"%>
<%@ include file="/WEB-INF/jsp/bo/deploy/deploy_common.jspf"%>
<style>
	#psHead th, #psBody td { white-space: nowrap; vertical-align: middle; }
	#psBody td.ps-prj { max-width: 260px; overflow: hidden; text-overflow: ellipsis; }
	.pl-chks { display: flex; flex-wrap: wrap; gap: 6px; align-items: center; padding: 10px 14px 4px; }
	.pl-sep { width: 1px; align-self: stretch; background: rgba(17,17,17,.15); margin: 0 4px; }
	.pl-scroll { max-height: 68vh; overflow: auto; }
	.pl-sort { background: none; border: 0; padding: 0 0 0 3px; color: #9aa4ac; font-size: 10px; cursor: pointer; }
	.pl-sort.on { color: #0b6e8a; }
	#psBody tr.ps-secret td { background-color: #f4effc; }
	.ps-bar { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; background: #eef9fc; border: 1px solid #b9dbe6; border-radius: 8px; padding: 7px 10px; margin: 4px 14px 8px; }
	.ps-note { margin: 0 14px 8px; padding: 7px 10px; border-radius: 8px; background: #fff5dc; color: #7a5600; font-weight: 600; font-size: 12.5px; }
	.ps-log { border: 0; cursor: pointer; }
	.ps-form { display: grid; grid-template-columns: 150px 1fr; gap: 8px 12px; align-items: center; }
	.ps-form > label { margin: 0; color: #5f6b75; font-weight: 400; }
	.ps-var { display: inline-block; border: 1px dashed #0b6e8a; color: #0b6e8a; background: #eef9fc; border-radius: 4px; padding: 0 6px; margin: 2px; font-size: 12px; cursor: pointer; }
	.ps-var:focus { outline: 2px solid #16d5ff; }
	.ps-two { display: grid; grid-template-columns: minmax(0, 1.25fr) minmax(0, 1fr); gap: 14px; align-items: start; }
	.ps-mail { border: 1px solid rgba(17,17,17,.12); border-radius: 8px; background: #fff; overflow: hidden; }
	.ps-mail .h { padding: 8px 12px; border-bottom: 1px solid rgba(17,17,17,.1); font-size: 12px; }
	.ps-mail .h b { display: inline-block; width: 64px; color: #5f6b75; font-weight: 400; }
	.ps-mail iframe { width: 100%; height: 330px; border: 0; display: block; }
	.ps-att { display: inline-flex; gap: 6px; align-items: center; border: 1px solid rgba(17,17,17,.12); border-radius: 6px; padding: 4px 10px; background: #fafbfc; font-size: 12px; margin: 8px 12px 12px; }
	#sendList td { white-space: nowrap; }
	/* 자료 메일 공통 틀(세무서 자료·P4H 원천세): 목록 칸 색, 메일 설정 카드 */
	.dm-list th, .dm-list td { white-space: nowrap; vertical-align: middle; }
	.dm-list td.dm-y { background: #fff3c4; }
	.dm-list td.dm-r { background: #e03131; color: #fff; }
	.dm-list td.dm-g { background: #d9d9d9; }
	.dm-card { border: 1px solid rgba(17,17,17,.12); border-radius: 8px; background: #fff; padding: 12px; }
	.dm-card-h { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; font-weight: 700; margin-bottom: 10px; }
	/* 급여관리 화면의 탭 안(?embed=1): 제목·달·화면 탭은 급여관리 쪽 것을 쓴다 */
	.ps-embed .bTitle, .ps-embed #prevYm, .ps-embed #ym, .ps-embed #nextYm, .ps-embed #pageTabs { display: none !important; }
	@media (max-width: 992px) { .ps-two { grid-template-columns: 1fr; } .ps-form { grid-template-columns: 1fr; } }
	.ps-err { color: #c92a2a; white-space: pre-line; font-size: 12px; line-height: 1.4; margin-top: 2px; min-width: 260px; max-width: 520px; }
	td:has(> .ps-err), .res:has(> .ps-err) { white-space: normal !important; }
	@media (max-width: 767px) { .ps-form[style] { grid-template-columns: 1fr !important; } } /* 62·147행 인라인 2열을 폰에서만 1열로 */
</style>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_open.jspf"%>
				<div class="card-header d-flex flex-wrap align-items-center" style="gap:8px">
					<h3 class="card-title bTitle"><b>급여명세서</b></h3>
					<span class="dp-pill" id="status"></span>
					<button type="button" class="btn btn-sm" id="btnSlipClose" hidden></button>
					<div class="ml-auto d-flex align-items-center flex-wrap" style="gap:6px">
						<button type="button" class="btn btn-sm btn-outline-secondary" id="btnConf">⚙ 보내는 메일 설정</button>
						<button type="button" class="btn btn-sm btn-outline-secondary" id="prevYm" aria-label="이전 달">◀</button>
						<input type="month" id="ym" class="form-control form-control-sm" style="width:150px" aria-label="급여 월">
						<button type="button" class="btn btn-sm btn-outline-secondary" id="nextYm" aria-label="다음 달">▶</button>
						<span class="small text-muted" id="payDt"></span>
					</div>
				</div>
				<div class="card-body">
					<%-- 검색필터 한 영역(bo-flt, 공통): 1줄 체크 칩(명세서 화면만), 2줄 화면 탭 --%>
					<div class="bo-flt">
						<div class="flt-row"><div class="pl-chks flt-chk" id="chks" role="group" aria-label="보기 구분"></div></div>
						<div class="flt-row"><div class="pl-chks flt-chk" id="sentChks" role="group" aria-label="발송 상태"></div></div>
						<div class="flt-row"><div class="cate-tabs flt-tabs" id="pageTabs" role="tablist" aria-label="화면 구분"></div></div>
					</div>
					<%-- 자료 메일 공통 틀(세무서 자료·P4H 원천세): 위 버튼 줄 + [목록 | 메일 설정 | 보낸 기록]. 종류마다 다른 것은 스크립트의 DOC 에만 적는다 --%>
					<div class="cal-panel" data-page="doc" hidden>
						<div class="ps-note" id="dmNote" hidden></div>
						<div class="ps-bar">
							<span class="dp-pill" id="dmSent"></span> <b id="dmTitle"></b>
							<span class="small text-muted" id="dmHint"></span>
							<div class="ml-auto d-flex" style="gap:6px">
								<span id="dmBtns" class="d-flex" style="gap:6px"></span>
								<button type="button" class="btn btn-sm btn-outline-secondary" id="btnDmXl">⬇ 엑셀 내려받기</button>
								<button type="button" class="btn btn-sm btn-outline-secondary xl-drive" id="btnDmDrive" title="이 엑셀을 구글 드라이브에 올리기 · 설정">☁ 드라이브</button>
								<button type="button" class="btn btn-sm btn-primary" id="btnDmSend">👁 미리보기 후 보내기</button>
							</div>
						</div>
						<div class="cate-tabs tab-main mx-3" id="dmTabs" role="tablist" aria-label="목록·메일 설정·보낸 기록"></div>
						<div class="px-3 pt-2 pb-3" data-dm="list">
							<div class="cate-tabs tab-sub mb-2" id="dmChips" role="tablist" aria-label="구분" hidden></div>
							<div class="bo-flt mb-2" id="taxChksRow" hidden><div class="flt-row"><div class="pl-chks flt-chk" id="taxChks" role="group" aria-label="세무서 자료 구역"></div></div></div>
							<div class="table-responsive pl-scroll">
								<table class="table table-sm table-bordered table-hover mb-0 dm-list">
									<thead class="thead-light text-center" id="dmHead"></thead>
									<tbody id="dmBody"></tbody>
								</table>
							</div>
						</div>
						<div class="px-3 pt-2 pb-3" data-dm="mail" hidden>
							<div class="ps-two">
								<div class="dm-card">
									<div class="dm-card-h">받는 곳 · 메일 내용
										<span class="ml-auto small text-muted font-weight-normal" id="dmSaved"></span>
										<button type="button" class="btn btn-sm btn-outline-secondary" id="btnDmDefault">기본 문구로</button>
										<button type="button" class="btn btn-sm btn-primary" id="btnDmSave">저장</button>
									</div>
									<div class="ps-form" style="grid-template-columns:80px 1fr">
										<label for="dmTo">받는 주소 *</label><input id="dmTo" class="form-control form-control-sm" maxlength="1000" placeholder="쉼표로 여러 주소 (10개까지)">
										<div id="dmX1" style="display:contents"></div>
										<label for="dmSubject">제목 *</label><input id="dmSubject" class="form-control form-control-sm" maxlength="300">
										<label>넣을 값</label><div id="dmVars"></div>
										<label for="dmBody2">내용 *</label><textarea id="dmBody2" class="form-control form-control-sm" rows="8"></textarea>
										<div id="dmX2" style="display:contents"></div>
									</div>
								</div>
								<div class="dm-card">
									<div class="dm-card-h">보내는 계정 · 답장 · 참조</div>
									<%-- 공통 조각 include_mail_sender.jspf 가 그린다(저장 버튼도 그 안에) --%>
									<div id="dmSender"></div>
								</div>
							</div>
						</div>
						<div class="px-3 pt-2 pb-3" data-dm="log" hidden>
							<div class="table-responsive pl-scroll" data-inner>
								<table class="table table-sm cal-table mb-0"><thead><tr><th>일시</th><th>누가</th><th>귀속월</th><th>받는 주소</th><th>결과</th></tr></thead><tbody id="dmLogs"></tbody></table>
							</div>
						</div>
					</div>
					<div class="cal-panel" data-page="slip">
						<div class="ps-note" id="note" hidden></div>
						<div class="ps-bar">
							<b id="pickCount">0명 선택</b>
							<span class="small text-muted">체크한 사람에게 암호(생년월일 8자리)가 걸린 PDF 명세서를 보냅니다</span>
							<span id="rsvInfo" hidden></span>
							<div class="ml-auto d-flex" style="gap:6px">
								<button type="button" class="btn btn-sm btn-primary" id="btnMail">📧 메일 보내기</button>
								<button type="button" class="btn btn-sm btn-outline-secondary" disabled title="문자 업체가 정해지면 추가됩니다">💬 문자 보내기 (준비 중)</button>
								<button type="button" class="btn btn-sm btn-outline-secondary" id="btnZip">⬇ PDF 내려받기(zip)</button>
								<button type="button" class="btn btn-sm btn-outline-secondary" id="btnSeal">직인 <span id="sealState"></span></button>
							</div>
						</div>
						<div class="pl-scroll">
							<table class="table table-sm cal-table mb-0">
								<thead id="psHead"></thead>
								<tbody id="psBody"></tbody>
							</table>
						</div>
						<div class="small text-muted px-3 py-2">금액은 급여관리의 값 그대로입니다. 마감된 달만 보내거나 내려받을 수 있고, 미리보기는 언제든 됩니다(미리보기에는 암호가 없습니다). 받는 주소는 인사카드의 개인 메일, 암호는 주민번호의 생년월일 8자리(예: 19900101)입니다.</div>
					</div>
				</div>
			<%@ include file="/WEB-INF/jsp/bo/boinclude/page_close.jspf"%>

	<div class="modal fade" id="sealModal" tabindex="-1" role="dialog" aria-labelledby="sealTitle" aria-hidden="true">
		<div class="modal-dialog" role="document">
			<div class="modal-content">
				<div class="modal-header"><h5 class="modal-title" id="sealTitle">회사 직인 등록</h5><button type="button" class="close" data-dismiss="modal" aria-label="닫기"><span aria-hidden="true">&times;</span></button></div>
				<div class="modal-body">
					<p class="small text-muted">급여명세서의 「(인)」 자리와 장비 대여증서에 같이 찍힙니다. 500KB 이하의 PNG 또는 JPG 파일을 올려 주세요(배경이 투명한 PNG 가 가장 깔끔합니다). 다시 올리면 바뀝니다.</p>
					<div id="sealNow" class="text-center mb-3 p-3" style="border:1px dashed #ccd3da;border-radius:8px;background:#fafbfc"></div>
					<label for="sealFile" class="small font-weight-bold mb-1">새로 올리기(지금 직인을 바꿈)</label><br>
					<input type="file" id="sealFile" accept="image/png,image/jpeg" aria-label="직인 이미지 파일">
				</div>
			</div>
		</div>
	</div>

	<form id="zipForm" method="post" action="/admin/pay/slip/zip.do" target="_blank" hidden><input type="hidden" name="YM"><input type="hidden" name="STAFF_SQ"></form>

	<div class="modal fade" id="sendModal" tabindex="-1" role="dialog" aria-labelledby="sendTitle" aria-hidden="true" data-backdrop="static">
		<div class="modal-dialog modal-lg" role="document">
			<div class="modal-content">
				<div class="modal-header"><h5 class="modal-title" id="sendTitle">급여명세서 보내기</h5><button type="button" class="close" data-dismiss="modal" aria-label="닫기"><span aria-hidden="true">&times;</span></button></div>
				<div class="modal-body">
					<div id="sendSummary" class="mb-2"></div>
					<div class="table-responsive" style="max-height:46vh">
						<table class="table table-sm cal-table mb-0"><thead><tr><th>성명</th><th>받는 메일</th><th>결과</th></tr></thead><tbody id="sendList"></tbody></table>
					</div>
				</div>
				<div class="modal-footer">
					<span class="small text-muted mr-auto" id="sendProgress" aria-live="polite"></span>
					<%-- 예약발송(12/14): 고른 시각에 1분 배치가 보낸다 --%>
					<input type="datetime-local" id="rsvAt" class="form-control form-control-sm" style="width:200px" aria-label="예약 발송 시각">
					<button type="button" class="btn btn-sm btn-outline-primary" id="rsvGo">⏰ 예약</button>
					<button type="button" class="btn btn-sm btn-outline-secondary" data-dismiss="modal" id="sendClose">취소</button>
					<button type="button" class="btn btn-sm btn-primary" id="sendGo"></button>
				</div>
			</div>
		</div>
	</div>

	<%-- 자료 메일 공통 미리보기 창(세무서 자료·P4H 원천세) --%>
	<div class="modal fade" id="dmModal" tabindex="-1" role="dialog" aria-labelledby="dmMTitle" aria-hidden="true">
		<div class="modal-dialog modal-xl" role="document">
			<div class="modal-content">
				<div class="modal-header"><h5 class="modal-title" id="dmMTitle"></h5><button type="button" class="close" data-dismiss="modal" aria-label="닫기"><span aria-hidden="true">&times;</span></button></div>
				<div class="modal-body">
					<div class="ps-note mx-0" id="dmWhy" hidden></div>
					<div class="ps-two" style="grid-template-columns:minmax(0,1fr) minmax(0,1.4fr)">
						<div>
							<div class="ps-form" style="grid-template-columns:64px 1fr" id="dmInfo"></div>
							<div class="ps-form mt-3" style="grid-template-columns:64px 1fr">
								<label for="dmTestTo">시험 발송</label>
								<div class="d-flex" style="gap:6px"><input type="email" id="dmTestTo" class="form-control form-control-sm" placeholder="받아 볼 메일 주소">
									<button type="button" class="btn btn-sm btn-outline-secondary text-nowrap" id="btnDmTest">✉ 시험 발송</button></div>
							</div>
							<div class="small text-muted mt-1">시험 발송은 적은 주소로만 같은 메일(제목 앞 [테스트], 첨부 포함)을 보내고, 받는 곳·참조로는 가지 않으며 보낸 기록에도 남지 않습니다. 마감 전에도 됩니다.</div>
						</div>
						<div class="ps-mail">
							<div class="h"><div><b>제목</b><span id="dmPvSubject"></span></div></div>
							<iframe id="dmPvBody" sandbox title="보낼 메일 미리보기" style="height:46vh"></iframe>
							<div class="ps-att">📎 <a href="#" id="dmPvFile" target="_blank" rel="noopener"></a></div>
						</div>
					</div>
				</div>
				<div class="modal-footer">
					<span class="small text-muted mr-auto">보이는 그대로 나갑니다. 고치려면 닫고 「메일 설정」 탭에서 바꾼 뒤 다시 여세요.</span>
					<button type="button" class="btn btn-sm btn-outline-secondary" data-dismiss="modal">닫기</button>
					<button type="button" class="btn btn-sm btn-primary" id="btnDmGo"></button>
				</div>
			</div>
		</div>
	</div>

	<div class="modal fade" id="confModal" tabindex="-1" role="dialog" aria-labelledby="confTitle" aria-hidden="true">
		<div class="modal-dialog modal-xl" role="document">
			<div class="modal-content">
				<div class="modal-header"><h5 class="modal-title" id="confTitle">⚙ 보내는 메일 설정</h5><button type="button" class="close" data-dismiss="modal" aria-label="닫기"><span aria-hidden="true">&times;</span></button></div>
				<div class="cate-tabs" id="confTabs" role="tablist" aria-label="설정 구분"></div>
				<div class="modal-body">
					<div data-pane="account">
						<%-- 공통 조각 include_mail_sender.jspf 가 그린다 --%>
						<div id="psSender"></div>
						<div class="small text-muted mt-3 mb-1">이 메일 설정 이력</div>
						<div id="psSenderHist"></div>
					</div>
					<div data-pane="body" hidden>
						<div class="ps-two">
							<div>
								<div class="bo-actions mb-2">
									<button type="button" class="btn btn-sm btn-outline-secondary mr-auto" id="btnDefault">기본 문구로 되돌리기</button>
									<button type="button" class="btn btn-sm btn-outline-secondary" id="btnTest">✉ 시험 발송 (내 메일로)</button>
									<button type="button" class="btn btn-sm btn-primary" id="btnBody">저장</button>
								</div>
								<div class="ps-form" style="grid-template-columns:60px 1fr;margin-bottom:8px"><label for="cSubject">제목</label><input id="cSubject" class="form-control form-control-sm" maxlength="300"></div>
								<div class="mb-1"><span class="small text-muted">넣을 수 있는 값 (누르면 커서 자리에 들어갑니다. 금액은 PDF 에만 넣을 수 있습니다)</span><div id="cVars"></div></div>
								<textarea id="psEditor" rows="14" style="width:100%" aria-label="메일 내용"></textarea>
							</div>
							<div>
								<div class="small text-muted mb-1">받는 모습 미리보기 (예시 직원 값)</div>
								<div class="ps-mail">
									<div class="h"><div><b>보낸 사람</b><span id="pvFrom"></span></div><div><b>받는 사람</b>김예시 &lt;kim@example.com&gt;</div><div><b>제목</b><span id="pvSubject"></span></div></div>
									<iframe id="pvBody" sandbox title="메일 내용 미리보기"></iframe>
									<div class="ps-att">📎 🔒 <span id="pvFile"></span></div>
								</div>
							</div>
						</div>
					</div>
					<div data-pane="hist" hidden>
						<div class="table-responsive" style="max-height:60vh">
							<table class="table table-sm cal-table mb-0"><thead><tr><th>일시</th><th>누가</th><th>무엇을</th><th></th></tr></thead><tbody id="histBody"></tbody></table>
						</div>
					</div>
				</div>
			</div>
		</div>
	</div>

	<%@ include file="/WEB-INF/jsp/bo/boinclude/page_script.jspf"%>
	<%@ include file="/WEB-INF/jsp/bo/boinclude/include_mail_sender.jspf"%>

	<script>
	// 실패 이유: 알약 옆에 붙여 잘리던 것을 아래 줄에 빨간 글씨로 다 보이게(서버가 「→ 어떻게 고치나」 줄을 붙인다)
	function psErr(msg) { return msg ? $('<div class="ps-err">').text(msg) : ''; }
	var TYPE_NM = { REGULAR: '정규', PROBATION: '수습', SPECIAL: '특고프리', FREE: '일반프리', FEE_FREE: '일반프리(수수료)',BIZ: '사업자프리', EMP_INS: '고용보험알바', ETC: '기타계약', ETC_P4H: 'P4H', EXTERNAL: '외부업체' };
	// 체크 칩: 고용형태 [키, 이름, 형태들] + 발송 상태
	var TYPES = [['REGULAR', '정규', ['REGULAR']], ['PROBATION', '수습', ['PROBATION']], ['SPECIAL', '특고프리', ['SPECIAL']], ['EMP_INS', '고용보험알바', ['EMP_INS']], ['FREE', '일반프리', ['FREE', 'FEE_FREE']], ['BIZ', '사업자프리', ['BIZ']], ['ETC_P4H', 'P4H', ['ETC_P4H']], ['ETC', '기타계약', ['ETC']], ['EXTERNAL', '외부업체', ['EXTERNAL']]];
	var SENT = [['NONE', '미발송'], ['OK', '보냄'], ['FAIL', '실패']];
	var ym = moment().subtract(1, 'months').format('YYYY-MM'), rows = [], monthClosed = false, slipClosed = false, ready = false, secretViewer = false, checked = { _SECRET: false }, picked = {}, sortKey = 'JOIN_DT', sortDir = 1; // 12/8 사용자: 기본 = 칩 순서 → 입사일 → 이름
	var conf = null, confTab = 'account', oEditors = [], editorReady = false, pvTimer = null, sending = false;
	// 12/8 사용자: 기본 = 우리가 급여 주는 형태(정규·수습·특고프리·고용보험알바) + 미발송만. 켜고 끈 칩·정렬은 이 브라우저에 바로 저장(🔒 시크릿은 늘 꺼진 채 시작)
	var VIEW_KEY = 'payslipView';
	TYPES.concat(SENT).forEach(function(c) { checked[c[0]] = ['REGULAR', 'PROBATION', 'SPECIAL', 'EMP_INS', 'NONE'].indexOf(c[0]) >= 0; });
	try {
		var sv = JSON.parse(localStorage.getItem(VIEW_KEY));
		if (sv) { Object.keys(sv.checked || {}).forEach(function(k) { if (k in checked && k !== '_SECRET') checked[k] = !!sv.checked[k]; }); if (sv.sortKey) { sortKey = sv.sortKey; sortDir = sv.sortDir === -1 ? -1 : 1; } }
	} catch (e) {}
	function saveView() { try { var c = $.extend({}, checked); delete c._SECRET; localStorage.setItem(VIEW_KEY, JSON.stringify({ checked: c, sortKey: sortKey, sortDir: sortDir })); } catch (e) {} }
	// 급여관리 화면의 탭으로 열릴 때: ?embed=1&page=slip|tax&ym=YYYY-MM
	var EMBED = /[?&]embed=1\b/.test(location.search), qPage = /[?&]page=(slip|tax|p4h)\b/.exec(location.search), qYm = /[?&]ym=(\d{4}-\d{2})\b/.exec(location.search);
	if (qYm) ym = qYm[1];
	if (EMBED) document.documentElement.className += ' ps-embed';

	$(function() {
		$('#ym').val(ym).on('change', function() { if (this.value) { ym = this.value; picked = {}; load(); if (DOC[page]) loadDoc(); } });
		$('#prevYm, #nextYm').on('click', function() { ym = moment(ym + '-01').add(this.id === 'prevYm' ? -1 : 1, 'months').format('YYYY-MM'); $('#ym').val(ym); picked = {}; load(); if (DOC[page]) loadDoc(); });
		$('#psHead').on('change', '#pickAll', function() { var on = this.checked; shown().forEach(function(r) { if (on) picked[r.STAFF_SQ] = true; else delete picked[r.STAFF_SQ]; }); render(); });
		$('#psBody').on('change', 'input.ps-chk', function() { if (this.checked) picked[this.value] = true; else delete picked[this.value]; paintBar(); });
		$('#btnMail').on('click', openSend);
		// 12/8 사용자: 달마다 「다 보냈다」 마감. 안 보내는 사람·수기 발송도 보낸 것으로 치고, 메일은 안 나간다
		$('#btnSlipClose').on('click', function() {
			var close = !slipClosed, left = rows.filter(function(r) { return !r.LAST || r.LAST.RESULT !== 'OK'; }).length;
			bootbox.confirm(close ? dpYmLabel(ym) + ' 명세서를 발송 마감할까요?' + (left ? '<br>시스템에서 안 보낸 ' + left + '명도 보낸 것으로 칩니다(메일은 보내지 않습니다).' : '')
				: dpYmLabel(ym) + ' 발송 마감을 풀까요? 다시 보낼 수 있게 됩니다.', function(ok) {
				if (ok) hrPost('/admin/pay/slip/closeData.do', { YM: ym, CLOSE: close ? 'Y' : 'N' }, load);
			});
		});
		// 회사 직인: 장비 관리와 같은 한 장을 여기서도 올린다
		// 12/8 사용자: 창에 지금 직인을 보이고, 버튼은 등록됨 초록 · 미등록 빨강
		function sealPaint(img) {
			$('#btnSeal').toggleClass('btn-outline-success', !!img).toggleClass('btn-outline-danger', !img).removeClass('btn-outline-secondary')
				.attr('title', img ? '직인 등록됨 — 눌러서 보기·바꾸기' : '직인이 없어 명세서에 「(인)」 글자만 찍힙니다 — 눌러서 올리기');
			$('#sealState').text(img ? '🟢 등록됨' : '🔴 미등록');
			$('#sealNow').empty().append(img ? [$('<div class="small text-success font-weight-bold mb-2">').text('지금 등록된 직인'), $('<img alt="등록된 회사 직인">').attr('src', img).css({ maxWidth: '160px', maxHeight: '160px' })]
				: $('<div class="small text-danger font-weight-bold">').text('등록된 직인이 없습니다'));
		}
		hrPost('/admin/pay/slip/sealData.do', {}, function(res) { sealPaint(res.result); });
		$('#btnSeal').on('click', function() { $('#sealFile').val(''); $('#sealModal').modal('show'); });
		$('#sealFile').on('change', function() {
			var file = this.files[0];
			if (!file) return;
			if (file.size > 500 * 1024) { bootbox.alert('500KB 이하 이미지를 올려 주세요.'); return; }
			var reader = new FileReader();
			reader.onload = function() {
				hrPost('/admin/pay/slip/saveSealData.do', { IMG: reader.result }, function() { $('#sealModal').modal('hide'); sealPaint(reader.result); bootbox.alert('직인을 등록했습니다. 미리보기로 명세서에 찍힌 모양을 확인해 보세요.'); });
			};
			reader.readAsDataURL(file);
		});
		$('#btnZip').on('click', function() {
			var sqs = pickedRows().filter(function(r) { return r.HAS_BIRTH; }).map(function(r) { return r.STAFF_SQ; });
			if (!sqs.length) { bootbox.alert('내려받을 사람이 없습니다. 주민번호(생년월일)가 있는 사람만 암호를 걸어 내려받을 수 있습니다.'); return; }
			$('#zipForm [name=YM]').val(ym); $('#zipForm [name=STAFF_SQ]').val(sqs.join(',')); $('#zipForm').submit();
		});
		$('#btnConf').on('click', openConf);
		$('#sendGo').on('click', runSend);
		$('#rsvGo').on('click', reserve);
		$('#sendModal').on('hide.bs.modal', function(e) { if (sending) e.preventDefault(); }).on('hidden.bs.modal', load);
		$('#confTabs').on('click', '.cate-tab', function() { showConfTab($(this).attr('data-tab')); });
		$('#btnBody').on('click', saveBody);
		$('#btnTest').on('click', testSend);
		$('#btnDefault').on('click', function() { bootbox.confirm('제목과 내용을 처음 기본 문구로 바꿀까요? 저장을 눌러야 반영됩니다.', function(ok) { if (ok) setBody(conf.DEFAULT_SUBJECT, conf.DEFAULT_BODY); }); });
		$('#cSubject').on('input', paintPreview);
		$('#confModal').on('hidden.bs.modal', function() { clearInterval(pvTimer); load(); });
		// ── 자료 메일 공통(세무서 자료·P4H 원천세) ──
		$('#btnDmXl').on('click', function() { location.href = DOC[page].xl + encodeURIComponent(ym); });
		$('#btnDmDrive').on('click', function() { xlDrive.open(xlDrive.specs[page](ym)); });
		$('#btnDmSave').on('click', saveDoc);
		$('#btnDmSend').on('click', openDoc);
		$('#btnDmGo').on('click', function() { sendDoc(''); });
		$('#btnDmTest').on('click', function() {
			var to = $.trim($('#dmTestTo').val());
			if (!to) { bootbox.alert('시험으로 받아 볼 메일 주소를 적어 주세요.'); return; }
			sendDoc(to);
		});
		$('#btnDmDefault').on('click', function() { $('#dmSubject').val(doc.DEFAULT_SUBJECT); $('#dmBody2').val(htmlText(doc.DEFAULT_BODY)); $('#dmSaved').text('저장을 눌러야 반영됩니다'); });
		$('#dmTabs').on('click', '.cate-tab', function() { docTab = $(this).attr('data-tab'); paintDocTabs(); });
		$('#dmLogs').on('click', '.dm-again', function() { ym = $(this).attr('data-ym'); $('#ym').val(ym); load(); loadDoc(openDoc); });
		$('#pageTabs').on('click', '.cate-tab', function() { showPage($(this).attr('data-tab')); });
		showPage(qPage ? qPage[1] : (function() { try { return localStorage.getItem('payslipPage'); } catch (e) { return null; } })() === 'tax' ? 'tax' : 'slip'); // P4H 원천세는 급여관리 탭(?page=p4h)으로만 연다
		load();
	});

	// ── 화면 탭: 급여명세서 / 세무서 자료 ──

	var page = 'slip';
	function showPage(key) {
		page = key;
		if (!EMBED) try { localStorage.setItem('payslipPage', key); } catch (e) {}
		$('#pageTabs').empty().append(hrTab('slip', '급여명세서', '', key === 'slip')).append(hrTab('tax', '세무서 자료', '', key === 'tax'));
		$('[data-page]').each(function() { $(this).prop('hidden', $(this).attr('data-page') !== (DOC[key] ? 'doc' : key)); });
		$('#btnConf').toggle(!DOC[key]); // 자료 메일 탭은 「메일 설정」 탭 안에서 고친다
		$('#chks, #sentChks').prop('hidden', key !== 'slip');
		$('#btnSlipClose').prop('hidden', key !== 'slip' || !monthClosed);
		$('#pageTabs').toggleClass('flt-keep', key !== 'slip'); // 칩이 없는 화면은 접혀도 탭을 남긴다
		if (DOC[key]) initDoc();
	}

	// ── 자료 메일 공통(세무서 자료·P4H 원천세): 위 버튼 줄 + [목록 | 메일 설정 | 보낸 기록] + 미리보기 창 ──
	// 화면·흐름은 여기 한 벌이고, 종류마다 다른 것만 DOC 에 적는다. 서버 답은 둘 다 { 문구·받는 곳·logs, preview: { 목록, 나갈 메일 } } 모양이다.
	//   load·save·send·xl 주소 / hint 버튼 줄 설명 / unit 세는 말 / list(pv) 목록 그리기 / attach(pv) 첨부 설명
	//   btns() 버튼 줄 추가 버튼 / form() 메일 설정의 추가 칸({ top, bottom }) / fill(d) 추가 칸 채우기 / data() 저장할 때 같이 보낼 값 / info(pv, row) 미리보기 정보 줄
	var DOC = {
		tax: { use: 'TAX', nm: '세무서 자료', dest: '세무서', unit: '줄', load: '/admin/pay/slip/taxConfData.do', save: '/admin/pay/slip/saveTaxConfData.do', send: '/admin/pay/slip/sendTaxData.do', xl: '/admin/pay/slip/taxExcel.do?YM=',
			hint: '전월과 달라진 칸은 노란색 · 퇴사자는 빨간색 · 급여 없는 줄은 회색 · 엑셀에는 주민번호 전체',
			list: taxList, form: taxForm, fill: taxFill, data: taxData, info: taxInfo,
			attach: function() { return ym.substring(0, 4) + '년 1월~' + Number(ym.substring(5)) + '월 시트 · 주민번호 전체 포함(본문 표에도 전체)'; } },
		p4h: { use: 'P4H', nm: 'P4H 원천세', dest: 'P4H', unit: '명', load: '/admin/pay/p4hTaxData.do', save: '/admin/pay/p4hMailSaveData.do', send: '/admin/pay/p4hMailSendData.do', xl: '/admin/pay/p4hTaxExcel.do?YM=',
			hint: '금액 0원은 빠짐 · 전월과 달라진 칸은 노란색 · 엑셀에는 주민번호·계좌 전체',
			list: p4hList, btns: p4hBtns,
			attach: function() { return Number(ym.substring(5)) + '월 시트 1장 · 주민번호·계좌 전체 포함'; } }
	};
	var doc = null, docTab = 'list';

	// 탭을 열 때 한 번: 종류별 버튼·추가 칸을 그리고, 보내는 계정 설정(공통 조각)을 메일 설정 탭 안에 넣는다
	function initDoc() {
		var k = DOC[page], x = k.form ? k.form() : {};
		doc = null; docTab = 'list';
		$('#dmBtns').empty().append(k.btns ? k.btns() : '');
		$('#dmX1').empty().append(x.top || '');
		$('#dmX2').empty().append(x.bottom || '');
		$('#dmHint').text(k.hint);
		$('#dmHead, #dmBody, #dmLogs').empty();
		$('#dmChips').prop('hidden', true).empty();
		$('#taxChksRow').prop('hidden', true);
		mailSender.render('#dmSender', [k.use], null, function() { loadDoc(); });
		paintDocTabs();
		loadDoc();
	}
	function paintDocTabs() {
		var pv = doc && doc.preview;
		$('#dmTabs').empty().append(hrTab('list', '목록', pv ? pv.COUNT : '', docTab === 'list')).append(hrTab('mail', '메일 설정', '', docTab === 'mail')).append(hrTab('log', '보낸 기록', doc ? doc.logs.length || '' : '', docTab === 'log'));
		$('[data-dm]').each(function() { $(this).prop('hidden', $(this).attr('data-dm') !== docTab); });
	}

	function loadDoc(after) {
		var k = DOC[page], want = ym, at = page;
		hrPost(k.load, { YM: want }, function(res) {
			if (want !== ym || at !== page) return; // 달·탭을 빨리 넘기면 늦게 온 답은 버린다
			doc = res.result;
			var pv = doc.preview, last = doc.logs.filter(function(x) { return x.PAY_YM === ym; })[0];
			$('#dmSent').attr('class', 'dp-pill ' + (!last ? (pv.CLOSED ? 'warn' : '') : last.RESULT === 'OK' ? 'ok' : 'bad'))
				.text(!last ? (pv.CLOSED ? '마감됨 · ' + k.dest + ' 미발송' : '작성중 · 미발송') : (last.RESULT === 'OK' ? '📧 보냄 ' : '📧 실패 ') + last.REG_DT);
			$('#dmTitle').text(dpYmLabel(ym) + ' ' + k.nm + ' ' + pv.COUNT + k.unit);
			var note = doc.error ? doc.error : !pv.CLOSED ? dpYmLabel(ym) + '은 아직 작성중이라 ' + k.dest + '(으)로 보낼 수 없습니다(내려받기·미리보기·시험 발송은 지금 값으로 됩니다).'
				: !doc.ready ? '보내는 계정의 연결 확인이 안 됐습니다. 「메일 설정」 탭의 연결 상태를 확인해 주세요.' : !doc.TO_ADDR ? '받는 주소가 없습니다. 「메일 설정」 탭에서 넣어 주세요.' : '';
			$('#dmNote').prop('hidden', !note).text(note);
			$('#btnDmXl, #btnDmDrive').prop('disabled', !pv.COUNT);
			$('#btnDmSend').prop('disabled', !pv.COUNT || !!doc.error); // 미리보기는 언제든. 보낼 수 있는지는 미리보기 창에서 막는다
			// 메일 설정
			$('#dmTo').val(doc.TO_ADDR || '');
			$('#dmSubject').val(doc.SUBJECT);
			$('#dmBody2').val(htmlText(doc.BODY));
			$('#dmSaved').text(doc.REG_DT ? '저장 ' + doc.REG_DT : '아직 저장 전 (기본 문구)');
			$('#dmVars').empty().append(doc.VARS.map(function(v) { return $('<button type="button" class="ps-var">').text('{' + v + '}').on('click', function() { insertAt($('#dmBody2')[0], '{' + v + '}'); }); }));
			if (k.fill) k.fill(doc);
			// 목록
			k.list(pv);
			// 보낸 기록
			var $l = $('#dmLogs').empty();
			doc.logs.forEach(function(x) {
				$l.append($('<tr>').append($('<td>').text(x.REG_DT)).append($('<td>').text(x.EMPLY_NM || '')).append($('<td>').text(dpYmLabel(x.PAY_YM))).append($('<td>').text(x.TO_ADDR || ''))
					.append($('<td>').append($('<span class="dp-pill">').addClass(x.RESULT === 'OK' ? 'ok' : 'bad').text(x.RESULT === 'OK' ? '보냄' : '실패')).append(psErr(x.ERROR_MSG))
						.append(x.RESULT === 'OK' ? '' : $('<button type="button" class="btn btn-sm btn-outline-secondary py-0 dm-again">↻ 다시 보내기</button>').attr('data-ym', x.PAY_YM))));
			});
			if (!doc.logs.length) boEmpty($l, '보낸 적이 없습니다.');
			paintDocTabs();
			if (typeof after === 'function') after();
		});
	}

	// 내용 칸은 글로 고치고, 저장할 때 HTML 로 바꾼다
	function htmlText(html) {
		return $('<div>').html(String(html || '').replace(/<br\s*\/?>/gi, '\n').replace(/<\/p>\s*/gi, '\n\n')).text().replace(/\n{3,}/g, '\n\n').trim();
	}
	function textHtml(t) {
		return t.trim().split(/\n{2,}/).map(function(p) { return '<p>' + dpEsc(p).replace(/\n/g, '<br>') + '</p>'; }).join('');
	}
	function insertAt(el, v) {
		var s = el.selectionStart === null ? el.value.length : el.selectionStart;
		el.value = el.value.substring(0, s) + v + el.value.substring(el.selectionEnd === null ? s : el.selectionEnd);
		el.focus(); el.setSelectionRange(s + v.length, s + v.length);
	}

	// 받는 주소·문구(+ 종류별 추가 칸)를 저장한다. 받는 주소 칸이 비어 있으면 받는 주소는 그대로 둔다
	function saveDoc(after, fail) {
		var k = DOC[page], p = $.extend({ SUBJECT: $('#dmSubject').val(), BODY: textHtml($('#dmBody2').val()) }, k.data ? k.data() : {});
		if ($.trim($('#dmTo').val())) p.TO = $('#dmTo').val();
		hrPost(k.save, p, function() {
			if (typeof after === 'function') after(); else { loadDoc(); bootbox.alert('저장했습니다.'); }
		}, typeof fail === 'function' ? fail : undefined);
	}

	// 미리보기 창: 지금 화면의 받는 주소·문구를 저장한 뒤, 실제로 나갈 메일을 그대로 보여 준다
	function openDoc() {
		saveDoc(function() {
			loadDoc(function() {
				var k = DOC[page], pv = doc.preview, $i = $('#dmInfo').empty();
				function row(key, $v) { $i.append($('<label>').text(key)).append($('<div>').append($v)); }
				$('#dmMTitle').text(dpYmLabel(ym) + ' ' + k.nm + ' · 미리보기');
				row('받는 곳', pv.TO ? document.createTextNode(pv.TO) : $('<span class="dp-pill bad">').text('없음'));
				row('참조', document.createTextNode(pv.CC || '없음'));
				row('대상', $('<b>').text(pv.COUNT + k.unit));
				if (k.info) k.info(pv, row);
				row('첨부', $('<span>').text(k.attach(pv)));
				$('#dmPvSubject').text(pv.SUBJECT);
				$('#dmPvFile').text(pv.FILE).attr('href', k.xl + ym);
				// 스크립트가 돌지 않는 틀 안에서만 그린다
				$('#dmPvBody').attr('srcdoc', '<!doctype html><meta charset="utf-8"><body style="font:13px/1.6 \'Malgun Gothic\',sans-serif;margin:14px;color:#15191d">' + pv.BODY + '</body>');
				var why = !pv.CLOSED ? dpYmLabel(ym) + '은 아직 작성중이라 ' + k.dest + '(으)로는 보낼 수 없습니다. 급여관리에서 마감한 뒤 보내세요(시험 발송은 됩니다).' : !doc.ready ? '보내는 계정의 연결 확인이 안 됐습니다. 「메일 설정」 탭의 연결 상태를 확인해 주세요.'
					: !pv.TO ? '받는 주소가 없습니다. 「메일 설정」 탭에서 넣어 주세요.' : pv.SENT ? '이 달은 이미 보냈습니다. 다시 보내면 제목 앞에 [정정] 이 붙습니다.' : '';
				$('#dmWhy').prop('hidden', !why).text(why);
				$('#btnDmGo').prop('disabled', !pv.CLOSED || !doc.ready || !pv.TO).text(pv.SENT ? '📧 다시 보내기(정정)' : '📧 ' + k.dest + '(으)로 보내기');
				$('#btnDmTest').prop('disabled', !doc.ready);
				$('#dmModal').modal('show');
			});
		});
	}

	// testTo 가 있으면 그 주소로만 시험 발송
	function sendDoc(testTo) {
		var $b = $(testTo ? '#btnDmTest' : '#btnDmGo'), label = $b.text();
		$b.prop('disabled', true).text('보내는 중…');
		function done() { $b.prop('disabled', false).text(label); }
		hrPost(DOC[page].send, { YM: ym, TEST_TO: testTo }, function(res) {
			done();
			if (testTo) { bootbox.alert(res.result + ' 로 시험 메일을 보냈습니다.'); return; }
			$('#dmModal').modal('hide');
			loadDoc();
			bootbox.alert(res.result + ' 로 보냈습니다.');
		}, function() { done(); if (!testTo) loadDoc(); });
	}

	// 목록 칸 색: Y 전월과 달라짐(노랑), R 퇴사(빨강)
	function dmCell(v, c, cls) {
		return $('<td>').addClass(cls || '').addClass(c === 'Y' ? 'dm-y' : c === 'R' ? 'dm-r' : c === 'G' ? 'dm-g' : '').text(typeof v === 'number' ? dpWon(v) : v === null || v === undefined ? '' : v);
	}

	// ── 세무서 자료만의 것 ──

	// 목록: 엑셀 그 달 시트와 같은 줄. 구역(정규직·프리랜서·일반 프리랜서·고용보험 아르바이트)은 체크 칩(다른 화면과 같은 boChips: 여러 개·전체선택·끌어서 순서)으로 켜고,
	// 켠 구역을 칩 순서대로 이어서 보여 준다. 구역마다 칸이 달라 머리줄을 구역마다 둔다. 시크릿은 급여명세서와 같은 켜짐 상태(checked._SECRET)로 따로, 켜면 구역 맨 위
	var taxChk = {};
	function taxList(pv) {
		var secs = pv.sections;
		secs.forEach(function(s) { if (!(s.SEC in taxChk)) taxChk[s.SEC] = true; });
		taxChk._SECRET = !!checked._SECRET;
		var vis = function(rs) { return rs.filter(function(r) { return !r.SECRET || taxChk._SECRET; }); };
		var nSecret = secs.reduce(function(a, s) { return a + s.ROWS.filter(function(r) { return r.SECRET; }).length; }, 0);
		// 시크릿 줄은 서버가 시크릿 계정에게만 준다
		var chips = secretViewer || nSecret ? [{ k: '_SECRET', name: '🔒 시크릿', cls: 'secret', n: nSecret }] : [];
		secs.forEach(function(s) { chips.push({ k: s.SEC, name: s.SEC, n: s.ROWS.filter(function(r) { return !r.SECRET; }).length }); });
		$('#dmChips').prop('hidden', true).empty();
		$('#taxChksRow').prop('hidden', false);
		boChips('#taxChks', chips, taxChk, function() { checked._SECRET = taxChk._SECRET; taxList(pv); });
		var on = secs.filter(function(s) { return taxChk[s.SEC]; }).sort(function(a, b) { return boChipRank('#taxChks', a.SEC) - boChipRank('#taxChks', b.SEC); });
		var $h = $('#dmHead').empty(), $b = $('#dmBody').empty(), cell = function(h) { return $('<th scope="col">').text(h); };
		if (!on.length) { $b.append($('<tr>').append($('<td class="text-center text-muted py-4">').text('보여 줄 구역을 칩에서 골라 주세요.'))); return; }
		on.forEach(function(s, k) {
			var rs = vis(s.ROWS).sort(function(a, b) { return (b.SECRET ? 1 : 0) - (a.SECRET ? 1 : 0); });
			// 첫 구역 머리줄은 표 머리에, 다음 구역부터는 구역 이름 줄 + 그 구역 머리줄
			if (k) $b.append($('<tr class="table-active">').append($('<th class="text-left">').attr('colspan', s.HEAD.length).text(s.SEC + ' ' + rs.length)), $('<tr class="thead-light text-center">').append(s.HEAD.map(cell)));
			else $h.append($('<tr>').append(s.HEAD.map(cell)));
			rs.forEach(function(r, n) {
				$b.append($('<tr>').toggleClass('ps-secret', !!r.SECRET).append(r.V.map(function(v, i) { return dmCell(i === 0 ? (r.SECRET ? '🔒 ' : '') + (n + 1) : v, r.C[i], typeof v === 'number' && i > 0 ? 'text-right' : i === 16 ? 'text-left' : 'text-center'); })));
			});
			if (!rs.length) $b.append($('<tr>').append($('<td class="text-center text-muted py-3">').attr('colspan', s.HEAD.length).text('이 달에 ' + s.SEC + ' 자료가 없습니다.')));
		});
	}
	// 메일 설정의 추가 칸: 참조(이 메일만의 참조 + 보내는 사람 본인), 달별 특이사항
	function taxForm() {
		var $note = $('<textarea id="tNote" class="form-control form-control-sm" rows="5" maxlength="5000" placeholder="한 줄에 하나씩. 메일의 {특이사항} 자리에 번호를 매겨 들어갑니다">').on('input', paintNoteHint);
		return {
			top: [$('<label for="tCc">참조</label>'), $('<div class="d-flex flex-wrap align-items-center" style="gap:8px">').append('<input id="tCc" class="form-control form-control-sm" style="flex:1 1 220px" maxlength="1000" placeholder="쉼표로 여러 주소 (비워도 됩니다)">')
				.append('<label class="mb-0"><input type="checkbox" id="tCcSelf"> 보내는 사람 본인 넣기</label>')],
			bottom: [$('<label for="tNote" id="tNoteLabel">특이사항</label>'), $('<div>').append($note).append($('<div class="d-flex flex-wrap align-items-center mt-1" style="gap:8px">')
				.append($('<button type="button" class="btn btn-sm btn-outline-secondary py-0">자동 후보로 다시 채우기</button>').on('click', function() { if (doc) { $('#tNote').val(doc.preview.AUTO_NOTE); paintNoteHint(); } }))
				.append('<span class="small text-muted" id="tNoteHint"></span>'))]
		};
	}
	// 특이사항은 달마다 따로. 손대지 않았으면 저장하지 않아, 저장 전에는 자동 후보가 계속 새로 채워진다
	var noteLoaded = '';
	function paintNoteHint() {
		var pv = doc && doc.preview, dirty = $('#tNote').val() !== noteLoaded;
		$('#tNoteHint').text(dirty ? '저장을 눌러야 반영됩니다' : pv && pv.NOTE !== pv.AUTO_NOTE ? '직접 고친 내용입니다' : '자동 후보(무급 휴가·출산휴가·휴직, 수습 종료, 기본급 변경)');
	}
	function taxFill(d) {
		$('#tCc').val(d.CC || '');
		$('#tCcSelf').prop('checked', d.CC_SELF === 'Y');
		$('#tNoteLabel').text(Number(ym.substring(5)) + '월 특이사항');
		$('#tNote').val(noteLoaded = d.preview.NOTE || '');
		paintNoteHint();
	}
	function taxData() {
		var p = { CC: $('#tCc').val(), CC_SELF: $('#tCcSelf').prop('checked') ? 'Y' : 'N' };
		if ($('#tNote').val() !== noteLoaded) { p.YM = ym; p.NOTE = $('#tNote').val(); }
		return p;
	}
	function taxInfo(pv, row) {
		row('구성', $('<span>').text('정규 ' + (pv.COUNT_REG || 0) + ' · 프리랜서 ' + (pv.COUNT_FREE || 0) + ' · 알바 ' + (pv.COUNT_ALBA || 0))
			.append(pv.EXCLUDED.length ? $('<div class="small text-muted">').text('업체 몫만 있어 빠진 사람 ' + pv.EXCLUDED.length + '명: ' + pv.EXCLUDED.join(', ')) : ''));
		row('입·퇴사', document.createTextNode('입사 ' + pv.IN_CNT + '명 · 퇴사 ' + pv.OUT_CNT + '명'));
	}

	// ── P4H 원천세만의 것 ──

	// 목록: 엑셀에 들어갈 줄(주민번호·계좌는 가린 값). 새로 들어온 사람(N)은 줄 전체, 아니면 달라진 칸(2 금액·3 계약기간·4 계좌)만 노란색
	function p4hList(pv) {
		var sum = 0, $b = $('#dmBody').empty();
		$('#dmChips').prop('hidden', true).empty();
		$('#dmHead').empty().append($('<tr>').append(['순번', '구분', '이름', '주민번호', '근무월', '금액', '예상 계약기간', '지급 계좌번호'].map(function(h) { return $('<th scope="col">').text(h); })));
		$b.append('<tr class="table-secondary text-center"><td></td><td>수수료</td><td colspan="3"></td><td class="text-right">' + dpWon(pv.FEE) + '</td><td colspan="2"></td></tr>');
		pv.rows.forEach(function(x, i) {
			sum += Number(x.AMT);
			var mk = String(x.MARK || ''), nw = mk === 'N', y = function(k) { return nw || mk.indexOf(k) >= 0 ? 'Y' : ''; };
			$b.append($('<tr>').attr('title', nw ? '전월에 없던 사람' : null).append(dmCell(String(i + 1), y('N'), 'text-center')).append(dmCell('원천세', y('N'), 'text-center')).append(dmCell(x.STAFF_NM, y('N'), 'text-center'))
				.append(dmCell(x.RRN, y('N'), 'text-center')).append(dmCell(pv.YYMM, y('N'), 'text-center')).append(dmCell(Number(x.AMT), y('2'), 'text-right')).append(dmCell(x.TERM, y('3'), 'text-center')).append(dmCell(x.ACCOUNT, y('4'), 'text-left')));
		});
		if (!pv.rows.length) $b.append('<tr><td colspan="8" class="text-center text-muted py-4">이 달에 P4H 계약으로 지급하는 사람이 없습니다.</td></tr>');
		else $b.append('<tr class="font-weight-bold text-center"><td colspan="5">합계 (수수료 포함 · 급여이체 P4H 금액과 같음)</td><td class="text-right">' + dpWon(sum + Number(pv.FEE || 0)) + '</td><td colspan="2"></td></tr>');
		// 급여관리 탭 줄의 인원 수
		if (EMBED) try { parent.p4hCnt = pv.rows.length; parent.$('#payTabs .cate-tab[data-tab=p4h] .cnt').text(pv.rows.length); } catch (e) {}
	}
	// 버튼 줄: 수수료 설정(표·엑셀의 수수료 줄 금액)
	function p4hBtns() {
		return $('<button type="button" class="btn btn-sm btn-outline-secondary">수수료 설정</button>').on('click', function() {
			bootbox.prompt({ title: 'P4H 수수료(월) — 표와 엑셀의 수수료 줄에 들어갑니다', inputType: 'number', value: doc ? doc.preview.FEE : '', callback: function(v) {
				if (v === null) return;
				if (!/^\d+$/.test($.trim(v))) { bootbox.alert('금액을 숫자로 적어 주세요.'); return false; }
				hrPost('/admin/pay/saveParamData.do', { PARAM_K: 'P4H_FEE', PARAM_V: $.trim(v) }, function() { loadDoc(); });
			} });
		});
	}

	function chipOf(type) { var c = TYPES.filter(function(c) { return c[2].indexOf(type) >= 0; })[0]; return c ? c[0] : 'ETC'; } // 모르는 형태는 기타계약 칩으로
	function typesOf(r) { var t = (r.TYPES || []).filter(Boolean); return t.length ? t : [r.EMP_TYPE_CD]; }
	function sentOf(r) { return r.LAST ? r.LAST.RESULT : slipClosed ? 'OK' : 'NONE'; } // 발송 마감한 달의 미발송 = 수기로 보냄(보낸 것으로 친다)
	function typeText(r) { var t = typesOf(r); return t.indexOf('REGULAR') >= 0 || t.indexOf('PROBATION') >= 0 ? '정규' + (t.length > 1 && t.some(function(x) { return x !== 'REGULAR' && x !== 'PROBATION'; }) ? ' 외' : '') : TYPE_NM[t[0]] || t[0] || ''; }

	function load() {
		hrPost('/admin/pay/slip/listData.do', { YM: ym }, function(res) {
			rows = res.result.rows; monthClosed = res.result.closed; slipClosed = !!res.result.slipClosed; ready = res.result.ready; secretViewer = res.result.secretViewer;
			$('#payDt').text('지급일자 ' + (res.result.PAY_DT || ''));
			render();
		});
	}

	function visible(r) {
		if (!checked[sentOf(r)]) return false;
		if (r.SECRET) return !!checked._SECRET; // 시크릿은 형태 칩과 따로: 시크릿 칩만으로 보임
		return typesOf(r).some(function(t) { return checked[chipOf(t)]; });
	}
	var SORT = { TYPE: typeText, HAS_BIRTH: function(r) { return r.HAS_BIRTH ? 1 : 0; }, LAST: function(r) { return r.LAST ? r.LAST.REG_DT : ''; } };
	function shown() {
		return rows.filter(visible).sort(function(a, b) {
			var x = SORT[sortKey] ? SORT[sortKey](a) : a[sortKey], y = SORT[sortKey] ? SORT[sortKey](b) : b[sortKey];
			x = x === undefined || x === null ? '' : x; y = y === undefined || y === null ? '' : y;
			// 형태 칩, 그다음 발송 상태 칩 순서대로 묶는다(끌어 바꾼 순서, 안 바꿨으면 기본 칩 순서)
			return (b.SECRET ? 1 : 0) - (a.SECRET ? 1 : 0) || boChipRank('#chks', chipOf(typesOf(a)[0])) - boChipRank('#chks', chipOf(typesOf(b)[0])) || boChipRank('#sentChks', sentOf(a)) - boChipRank('#sentChks', sentOf(b)) || sortDir * (typeof x === 'number' && typeof y === 'number' ? x - y : String(x).localeCompare(String(y), 'ko', { numeric: true }))
				|| String(a.JOIN_DT || '').localeCompare(String(b.JOIN_DT || '')) || String(a.STAFF_NM || '').localeCompare(String(b.STAFF_NM || ''), 'ko');
		});
	}
	function pickedRows() { return rows.filter(function(r) { return picked[r.STAFF_SQ] && visible(r); }); }

	function render() {
		saveView();
		$('#status').text(slipClosed ? '✔ 발송 마감' : monthClosed ? '마감 · 발송중' : '작성중').attr('class', 'dp-pill ' + (slipClosed || monthClosed ? 'ok' : 'warn'));
		$('#btnSlipClose').prop('hidden', !monthClosed || page !== 'slip').text(slipClosed ? '발송 마감 해제' : '✔ 발송 마감').attr('class', 'btn btn-sm ' + (slipClosed ? 'btn-outline-secondary' : 'btn-success'));
		var note = slipClosed ? dpYmLabel(ym) + ' 명세서는 발송 마감했습니다. 시스템에서 안 보낸 사람도 보낸 것으로 칩니다.' : !monthClosed ? dpYmLabel(ym) + '은 아직 작성중입니다. 급여관리에서 마감한 뒤 보낼 수 있습니다(미리보기는 됩니다).' : !ready ? '보내는 계정의 연결 확인이 안 됐습니다. 시스템관리 › 메일 설정에서 연결 확인을 해 주세요.' : '';
		$('#note').prop('hidden', !note).text(note);
		renderChips();
		var list = shown(), $h = $('<tr>').append($('<th>').append($('<input type="checkbox" id="pickAll">').attr('aria-label', '보이는 사람 전체 선택').prop('checked', list.length > 0 && list.every(function(r) { return picked[r.STAFF_SQ]; }))));
		[['성명', 'STAFF_NM'], ['형태', 'TYPE'], ['입사일', 'JOIN_DT'], ['프로젝트', 'PRJ'], ['지급계', 'PAY_TOTAL', 'dp-num'], ['공제계', 'DED_TOTAL', 'dp-num'], ['실지급', 'NET', 'dp-num'], ['생년월일(암호)', 'HAS_BIRTH'], ['받는 메일', 'EMAIL'], ['발송', 'LAST']].forEach(function(c) {
			var on = sortKey === c[1];
			$h.append($('<th>').addClass(c[2] || '').text(c[0]).append($('<button type="button" class="pl-sort">').toggleClass('on', on).attr('aria-label', c[0] + ' 정렬').text(on ? (sortDir > 0 ? '▲' : '▼') : '↕')
				.on('click', function() { if (sortKey === c[1]) sortDir = -sortDir; else { sortKey = c[1]; sortDir = 1; } render(); })));
		});
		$('#psHead').empty().append($h.append('<th>명세서</th>'));
		var $b = $('#psBody').empty();
		if (!list.length) boEmpty($b, '해당하는 급여가 없습니다. 체크나 달을 바꿔 보세요.');
		list.forEach(function(r) {
			$b.append($('<tr>').toggleClass('ps-secret', !!r.SECRET)
				.append($('<td>').append($('<input type="checkbox" class="ps-chk">').val(r.STAFF_SQ).prop('checked', !!picked[r.STAFF_SQ]).attr('aria-label', r.STAFF_NM + ' 선택')))
				.append($('<td>').append(r.SECRET ? $('<span title="시크릿">').text('🔒 ') : '').append($('<b>').text(r.STAFF_NM)))
				.append($('<td>').text(typeText(r))).append($('<td class="text-nowrap">').text(r.JOIN_DT || '')).append($('<td class="ps-prj">').text(r.PRJ || '').attr('title', r.PRJ || ''))
				.append($('<td class="dp-num">').text(dpWon(r.PAY_TOTAL))).append($('<td class="dp-num">').text(dpWon(r.DED_TOTAL))).append($('<td class="dp-num font-weight-bold">').text(dpWon(r.NET)))
				.append($('<td class="text-nowrap">').append(r.HAS_BIRTH ? [$('<span class="dp-pill ok ps-pw">').text('●●●●●●●● 있음'), $('<button type="button" class="btn btn-xs btn-outline-secondary py-0 ml-1">').attr({ 'aria-label': r.STAFF_NM + ' 암호 보기', title: '암호(생년월일 8자리)를 10초 보여 줍니다' }).text('👁').on('click', function() { showPw(r, $(this).closest('td')); })] : $('<span class="dp-pill bad" title="인사카드에 주민번호를 넣어야 암호를 걸 수 있습니다">').text('주민번호 없음')))
				.append($('<td>').append(r.EMAIL ? document.createTextNode(r.EMAIL) : $('<span class="dp-pill bad" title="인사카드의 개인 메일">').text('없음')))
				.append($('<td>').append(lastPill(r)).append(r.RSV ? $('<span class="dp-pill warn ml-1">').text('⏰ ' + r.RSV.substring(5)).attr('title', '예약 발송 ' + r.RSV) : ''))
				.append($('<td class="text-nowrap">').append($('<a class="btn btn-sm btn-outline-secondary py-0" target="_blank" rel="noopener">').attr({ href: '/admin/pay/slip/preview.do?YM=' + ym + '&STAFF_SQ=' + r.STAFF_SQ, 'aria-label': r.STAFF_NM + ' 명세서 미리보기' }).text('👁 미리보기'))
					.append(' ').append($('<button type="button" class="btn btn-sm btn-outline-secondary py-0">').attr('aria-label', r.STAFF_NM + ' 메일 미리보기').text('✉ 메일').on('click', function() { mailPreview(r); }))
					// 12/21 사용자: 암호 없는 PDF 를 바로 저장(미리보기와 같은 파일, 이름은 서버가 준 것)
					.append(' ').append($('<a class="btn btn-sm btn-outline-secondary py-0" download title="비밀번호 없는 PDF 로 저장합니다">').attr({ href: '/admin/pay/slip/preview.do?YM=' + ym + '&STAFF_SQ=' + r.STAFF_SQ, 'aria-label': r.STAFF_NM + ' 명세서 비밀번호 없이 다운로드' }).text('⬇ 다운로드'))));
		});
		paintBar();
		paintRsv();
	}

	function renderChips() {
		var chips = secretViewer ? [{ k: '_SECRET', name: '🔒 시크릿', cls: 'secret', n: rows.filter(function(r) { return r.SECRET; }).length }] : [];
		TYPES.forEach(function(c) { chips.push({ k: c[0], name: c[1], n: rows.filter(function(r) { return typesOf(r).some(function(t) { return chipOf(t) === c[0]; }); }).length }); });
		boChips('#chks', chips, checked, render);
		boChips('#sentChks', SENT.map(function(c) { return { k: c[0], name: c[1], n: rows.filter(function(r) { return sentOf(r) === c[0]; }).length }; }), checked, render);
	}

	function paintBar() {
		var n = pickedRows().length;
		$('#pickCount').text(n + '명 선택');
		$('#btnMail').prop('disabled', !n || !monthClosed || !ready || slipClosed).attr('title', !monthClosed ? '마감된 달만 보낼 수 있습니다' : slipClosed ? '발송 마감한 달입니다(해제하면 보낼 수 있습니다)' : !ready ? '보내는 계정 연결 확인이 필요합니다(메일 설정)' : '');
		$('#btnZip').prop('disabled', !n || !monthClosed).attr('title', monthClosed ? '' : '마감된 달만 내려받을 수 있습니다');
	}

	// 👁 암호 보기(피드백 18): 목록에 싣지 않고 누를 때 그 사람 것만 받아 10초 보여 준다. 전화로 알려 줄 때 📋 복사
	function showPw(r, $td) {
		hrPost('/admin/pay/slip/pwData.do', { STAFF_SQ: r.STAFF_SQ }, function(res) {
			var pw = res.result || '', $pill = $td.find('.ps-pw');
			if (!pw) { bootbox.alert('인사카드 주민번호에서 생년월일을 읽지 못했습니다.'); return; }
			clearTimeout($td.data('pwT'));
			$td.find('.ps-pw-copy').remove();
			$pill.text(pw).after($('<button type="button" class="btn btn-xs btn-outline-secondary py-0 ml-1 ps-pw-copy">').attr('aria-label', r.STAFF_NM + ' 암호 복사').text('📋').on('click', function() {
				var b = this, ok = function() { $(b).text('복사됨'); };
				if (navigator.clipboard && window.isSecureContext) navigator.clipboard.writeText(pw).then(ok, function() { bootbox.alert('복사하지 못했습니다: ' + pw); });
				else bootbox.alert('복사하지 못했습니다: ' + pw);
			}));
			$td.data('pwT', setTimeout(function() { $pill.text('●●●●●●●● 있음'); $td.find('.ps-pw-copy').remove(); }, 10000));
		});
	}

	// 12/10 사용자: 그 사람에게 실제로 나갈 메일(받는 곳·제목·본문·첨부 이름)을 보내지 않고 본다. 본문은 sandbox 틀 안에(화면 스타일과 안 섞이게)
	function mailPreview(r) {
		hrPost('/admin/pay/slip/mailPreviewData.do', { YM: ym, STAFF_SQ: r.STAFF_SQ }, function(res) {
			var m = res.result, $d = $('<div class="small">');
			[['보내는 사람', m.FROM], ['받는 메일', m.TO || '없음 (인사카드 개인 메일이 없어 보낼 수 없습니다)'], ['제목', m.SUBJECT], ['첨부', '📎 ' + m.FILE + ' (생년월일 8자리 암호)']].forEach(function(x) {
				$d.append($('<div class="mb-1">').append($('<b class="d-inline-block" style="width:80px">').text(x[0])).append(document.createTextNode(x[1] || '')));
			});
			var $f = $('<iframe sandbox title="메일 본문 미리보기" style="width:100%;height:360px;border:1px solid #dde1e5;border-radius:4px;background:#fff">').attr('srcdoc', '<meta charset="utf-8"><body style="font-family:Malgun Gothic,sans-serif;font-size:13px">' + (m.BODY || ''));
			bootbox.dialog({ title: r.STAFF_NM + ' · ' + dpYmLabel(ym) + ' 메일 미리보기', size: 'large', message: $d.append($f), buttons: { ok: { label: '닫기', className: 'btn-secondary' } } });
		});
	}

	// 발송 칸: 마지막 발송 결과. 누르면 그 사람의 발송 이력
	function lastPill(r) {
		var l = r.LAST, $p = $('<button type="button" class="dp-pill ps-log">').addClass(!l ? (slipClosed ? 'ok' : '') : l.RESULT === 'OK' ? 'ok' : 'bad').text(!l ? (slipClosed ? '✔ 마감(수기)' : '미발송') :(l.RESULT === 'OK' ? '📧 ' : '📧 실패 ') + l.REG_DT)
			.attr('aria-label', r.STAFF_NM + ' 발송 이력');
		return $p.on('click', function() {
			hrPost('/admin/pay/slip/logData.do', { YM: ym, STAFF_SQ: r.STAFF_SQ }, function(res) {
				var $t = $('<table class="table table-sm cal-table mb-0">').append('<thead><tr><th>일시</th><th>누가</th><th>받는 메일</th><th>결과</th></tr></thead>'), $b = $('<tbody>').appendTo($t);
				res.result.forEach(function(x) {
					$b.append($('<tr>').append($('<td>').text(x.REG_DT)).append($('<td>').text(x.EMPLY_NM || '')).append($('<td>').text(x.TO_ADDR || '—'))
						.append($('<td>').append($('<span class="dp-pill">').addClass(x.RESULT === 'OK' ? 'ok' : 'bad').text(x.RESULT === 'OK' ? '보냄' : '실패')).append(psErr(x.ERROR_MSG))));
				});
				if (!res.result.length) boEmpty($b, '보낸 적이 없습니다.');
				dpInfo(r.STAFF_NM + ' · ' + dpYmLabel(ym) + ' 명세서 발송 이력', $('<div class="table-responsive">').append($t));
			});
		});
	}

	// ── 보내기: 한 명씩 이어서 보내고 결과를 줄마다 보인다 ──

	var sendQueue = [];
	function openSend() {
		var all = pickedRows(), skip = [], again = 0;
		sendQueue = all.filter(function(r) {
			var why = !r.HAS_BIRTH ? '주민번호(생년월일) 없음' : !r.EMAIL ? '개인 메일 없음' : '';
			if (why) skip.push([r, why]); else if (sentOf(r) === 'OK') again++;
			return !why;
		});
		$('#sendTitle').text(dpYmLabel(ym) + ' 급여명세서 메일 보내기');
		$('#sendSummary').empty().append($('<div>').append($('<b>').text(sendQueue.length + '명')).append(' 에게 보냅니다. ').append(skip.length ? $('<span class="dp-pill bad">').text(skip.length + '명 빠짐') : '')
			.append(again ? $('<span class="dp-pill warn">').text('이미 보낸 사람 ' + again + '명 포함 (다시 보냄)') : ''))
			.append('<div class="small text-muted">첨부: 사람별 PDF 1개 · 여는 암호는 그 사람의 생년월일 8자리</div>');
		var $l = $('#sendList').empty();
		sendQueue.forEach(function(r) { $l.append($('<tr>').attr('data-sq', r.STAFF_SQ).append($('<td>').text(r.STAFF_NM)).append($('<td>').text(r.EMAIL)).append($('<td class="res">').append('<span class="dp-pill">대기</span>'))); });
		skip.forEach(function(x) { $l.append($('<tr class="text-muted">').append($('<td>').text(x[0].STAFF_NM)).append($('<td>').text(x[0].EMAIL || '—')).append($('<td>').append($('<span class="dp-pill bad">').text('빠짐 · ' + x[1])))); });
		$('#sendGo').text(sendQueue.length + '명에게 보내기').prop('disabled', !sendQueue.length).show();
		$('#rsvAt').val(moment().add(1, 'days').format('YYYY-MM-DD') + 'T09:00').show();
		$('#rsvGo').text('⏰ ' + sendQueue.length + '명 예약').prop('disabled', !sendQueue.length).show();
		$('#sendClose').text('취소');
		$('#sendProgress').text('');
		$('#sendModal').modal('show');
	}

	// 예약: 빠진 사람을 뺀 같은 명단을 고른 시각에. 같은 사람의 이 달 대기 예약은 새 시각으로 바뀐다
	function reserve() {
		var at = $('#rsvAt').val();
		if (!at) { bootbox.alert('보낼 날짜·시각을 골라 주세요.'); return; }
		$.ajax({ url: '/admin/pay/slip/reserveData.do', type: 'POST', traditional: true, data: { YM: ym, SEND_AT: at, STAFF_SQ: sendQueue.map(function(r) { return r.STAFF_SQ; }) } }).done(function(res) {
			if (!res || res.error) { bootbox.alert((res && res.error) || '예약하지 못했습니다.'); return; }
			$('#sendModal').modal('hide');
			hrToast(res.result + '명을 ' + at.replace('T', ' ') + ' 에 보내도록 예약했습니다.');
		}).fail(function() { bootbox.alert('서버에 연결하지 못했습니다.'); });
	}
	function paintRsv() {
		var rs = rows.filter(function(r) { return r.RSV; }), ats = rs.map(function(r) { return r.RSV; }).sort();
		$('#rsvInfo').prop('hidden', !rs.length).empty();
		if (!rs.length) return;
		$('#rsvInfo').append($('<span class="dp-pill warn">').text('⏰ 예약 ' + rs.length + '명 · ' + ats[0] + (ats[0] !== ats[ats.length - 1] ? ' ~ ' + ats[ats.length - 1] : '')))
			.append(' ').append($('<button type="button" class="btn btn-sm btn-outline-secondary py-0">').text('예약 취소').on('click', function() {
				bootbox.confirm(dpYmLabel(ym) + ' 명세서 예약 ' + rs.length + '명을 모두 취소할까요?', function(ok) {
					if (ok) hrPost('/admin/pay/slip/rsvCancelData.do', { YM: ym }, function(res) { hrToast('예약 ' + res.result + '건을 취소했습니다.'); load(); });
				});
			}));
	}

	function runSend() {
		var queue = sendQueue.slice(), ok = 0, fail = [], total = queue.length;
		sending = true;
		$('#sendGo, #sendClose, #rsvGo').prop('disabled', true);
		$('#rsvAt, #rsvGo').hide();
		function result(r, good, msg) {
			$('#sendList tr[data-sq=' + r.STAFF_SQ + '] .res').empty().append($('<span class="dp-pill">').addClass(good ? 'ok' : 'bad').text(good ? '보냄' : '실패')).append(good ? '' : psErr(msg));
			if (good) ok++; else fail.push(r);
		}
		function next() {
			var r = queue.shift();
			if (!r) {
				sending = false;
				sendQueue = fail;
				$('#sendProgress').text('끝 · 보냄 ' + ok + ' · 실패 ' + fail.length);
				$('#sendClose').prop('disabled', false).text('닫기');
				$('#sendGo').prop('disabled', !fail.length).text('실패한 ' + fail.length + '명 다시 보내기').toggle(fail.length > 0);
				return;
			}
			$('#sendProgress').text('보내는 중 ' + (total - queue.length) + ' / ' + total);
			$('#sendList tr[data-sq=' + r.STAFF_SQ + '] .res').html('<span class="dp-pill warn">보내는 중…</span>');
			$.post('/admin/pay/slip/sendData.do', { YM: ym, STAFF_SQ: r.STAFF_SQ }).done(function(res) {
				if (res && res.result) result(r, res.result.RESULT === 'OK', res.result.MSG); else result(r, false, (res && res.error) || '응답을 읽지 못했습니다');
				// 설정·마감 문제처럼 모두에게 같은 오류면 더 보내지 않는다
				if (res && res.error) { queue.forEach(function(x) { result(x, false, '보내지 않음'); }); queue = []; }
				next();
			}).fail(function() { result(r, false, '서버에 연결하지 못했습니다'); next(); });
		}
		next();
	}

	// ── 보내는 메일 설정 ──

	function openConf() {
		hrPost('/admin/pay/slip/confData.do', {}, function(res) {
			conf = res.result;
			$('#cVars').empty().append(conf.VARS.map(function(v) { return $('<button type="button" class="ps-var">').text('{' + v + '}').on('click', function() { insertVar('{' + v + '}'); }); }));
			$('#cSubject').val(conf.SUBJECT);
			paintConf();
			showConfTab('account');
			mailSender.render('#psSender', ['PAYSLIP', 'PAYSLIP_TEST'], '#psSenderHist', reloadConf);
			$('#confModal').modal('show');
		});
	}

	function paintConf() {
		var $h = $('#histBody').empty();
		conf.hist.forEach(function(h) {
			var $act = $('<td>');
			if (h.KIND_CD === 'BODY') $act.append($('<button type="button" class="btn btn-sm btn-outline-secondary py-0 mr-1">이 버전 보기</button>').on('click', function() { showVersion(h); }))
				.append($('<button type="button" class="btn btn-sm btn-outline-secondary py-0">이 버전으로 되돌리기</button>').on('click', function() {
					bootbox.confirm(h.REG_DT + ' 버전의 제목·내용으로 되돌릴까요?', function(ok) { if (ok) hrPost('/admin/pay/slip/revertBodyData.do', { HIST_SQ: h.HIST_SQ }, reloadConf); });
				}));
			$h.append($('<tr>').append($('<td>').text(h.REG_DT)).append($('<td>').text(h.EMPLY_NM || h.EMPLY_ID)).append($('<td>').text(h.SUMMARY)).append($act));
		});
		if (!conf.hist.length) boEmpty($h, '아직 바꾼 기록이 없습니다.');
		$('#confTabs').empty().append(hrTab('account', '보내는 계정',conf.VERIFIED_YN === 'Y' ? '' : '!', confTab === 'account')).append(hrTab('body', '메일 내용', '', confTab === 'body'))
			.append(hrTab('hist', '설정 이력', conf.hist.length || '', confTab === 'hist'));
	}

	function reloadConf(after) {
		hrPost('/admin/pay/slip/confData.do', {}, function(res) {
			var keep = confTab;
			conf = res.result;
			paintConf();
			if (keep === 'body') { $('#cSubject').val(conf.SUBJECT); setEditor(conf.BODY); }
			if (typeof after === 'function') after();
		});
	}

	function showConfTab(key) {
		confTab = key;
		$('#confModal [data-pane]').each(function() { $(this).prop('hidden', $(this).attr('data-pane') !== key); });
		$('#confTabs .cate-tab').each(function() { var on = $(this).attr('data-tab') === key; $(this).toggleClass('active', on).attr('aria-selected', on); });
		clearInterval(pvTimer);
		if (key !== 'body') return;
		// iframe 에디터는 보이는 상태에서 만들어야 크기가 맞는다
		if (oEditors.getById && oEditors.getById.psEditor) setEditor(conf.BODY);
		else nhn.husky.EZCreator.createInIFrame({ oAppRef: oEditors, elPlaceHolder: 'psEditor', sSkinURI: '/resources/navereditor/SmartEditor2Skin.html',
			htParams: { bUseToolbar: true, bUseVerticalResizer: true, bUseModeChanger: true, fOnBeforeUnload: function() {} },
			fOnAppLoad: function() { editorReady = true; setEditor(conf.BODY); }, fCreator: 'createSEditor2' });
		pvTimer = setInterval(paintPreview, 1000);
		paintPreview();
	}
	$('#confModal').on('shown.bs.modal', function() { if (confTab === 'body') showConfTab('body'); });

	function setEditor(html) { if (editorReady) oEditors.getById.psEditor.exec('SET_IR', [html || '']); }
	function editorHtml() { return editorReady ? oEditors.getById.psEditor.getIR() : (conf ? conf.BODY : ''); }
	function setBody(subject, body) { $('#cSubject').val(subject); setEditor(body); paintPreview(); }

	// 값 칩: 제목 칸에 커서가 있으면 제목에, 아니면 본문 커서 자리에 넣는다
	var lastFocus = 'body';
	$('#cSubject').on('focus', function() { lastFocus = 'subject'; });
	function insertVar(v) {
		if (lastFocus === 'subject') {
			var el = $('#cSubject')[0], s = el.selectionStart === null ? el.value.length : el.selectionStart;
			el.value = el.value.substring(0, s) + v + el.value.substring(el.selectionEnd === null ? s : el.selectionEnd);
			el.focus(); el.setSelectionRange(s + v.length, s + v.length);
			lastFocus = 'body'; // 다음 칩은 다시 본문으로. 제목에 또 넣으려면 제목 칸을 누른다
		} else if (editorReady) {
			oEditors.getById.psEditor.exec('PASTE_HTML', [v]);
		}
		paintPreview();
	}

	function sampleVars() {
		return { '성명': '김예시', '귀속월': dpYmLabel(ym), '지급일자': ($('#payDt').text().replace('지급일자 ', '') || ''), '부서': '개발팀', '직급': '선임', '회사명': '주식회사 이에스티소프트', '담당자 연락처': (conf && conf.CONTACT) || '' };
	}
	function fill(t, html) {
		var v = sampleVars();
		Object.keys(v).forEach(function(k) { t = t.split('{' + k + '}').join(html ? dpEsc(v[k]) : v[k]); });
		return t;
	}
	var pvLast = '';
	function paintPreview() {
		if (!conf) return;
		$('#pvFrom').text((conf.FROM_NM || '주식회사 이에스티소프트') + ' <' + (conf.FROM_ADDR || '보내는 주소 없음') + '>');
		$('#pvSubject').text(fill($('#cSubject').val() || '', false));
		$('#pvFile').text(Number(ym.substring(5)) + '월 이에스티_급여명세서_김예시.pdf');
		var html = fill(editorHtml() || '', true);
		if (html === pvLast) return;
		pvLast = html;
		// 스크립트가 돌지 않는 틀 안에서만 그린다
		$('#pvBody').attr('srcdoc', '<!doctype html><meta charset="utf-8"><body style="font:13px/1.6 \'Malgun Gothic\',sans-serif;margin:14px;color:#15191d">' + html + '</body>');
	}

	function saveBody() {
		hrPost('/admin/pay/slip/saveBodyData.do', { SUBJECT: $('#cSubject').val(), BODY: editorHtml() }, function() { reloadConf(function() { bootbox.alert('메일 내용을 저장했습니다.'); }); });
	}

	function testSend() {
		var $b = $('#btnTest').prop('disabled', true).text('보내는 중…');
		function done() { $b.prop('disabled', false).text('✉ 시험 발송 (내 메일로)'); }
		hrPost('/admin/pay/slip/testSendData.do', { SUBJECT: $('#cSubject').val(), BODY: editorHtml() }, function(res) {
			done();
			bootbox.alert(res.result + ' 로 시험 메일을 보냈습니다. 첨부 PDF 암호는 19900101 입니다(예시 값). 지금 화면의 문구로 보냈고, 저장은 따로 눌러야 합니다.');
		}, done);
	}

	function showVersion(h) {
		hrPost('/admin/pay/slip/bodyVersionData.do', { HIST_SQ: h.HIST_SQ }, function(res) {
			var $f = $('<iframe sandbox title="메일 내용" style="width:100%;height:50vh;border:1px solid rgba(17,17,17,.12);border-radius:6px">')
				.attr('srcdoc', '<!doctype html><meta charset="utf-8"><body style="font:13px/1.6 \'Malgun Gothic\',sans-serif;margin:14px">' + (res.result.BODY || '') + '</body>');
			dpInfo(h.REG_DT + ' 버전', $('<div>').append($('<div class="mb-2">').append('<b>제목</b> ').append(document.createTextNode(res.result.SUBJECT || ''))).append($f));
		});
	}
	</script>
</body>
</html>
