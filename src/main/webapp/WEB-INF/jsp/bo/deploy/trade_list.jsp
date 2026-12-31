<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_head.jspf"%>
<%@ include file="/WEB-INF/jsp/bo/deploy/deploy_common.jspf"%>
<style>
	.tr-table td, .tr-table th { white-space: nowrap; }
	.tr-table td.item { max-width: 420px; overflow: hidden; text-overflow: ellipsis; }
	.tr-amt { background: none; border: 0; padding: 0; color: inherit; border-bottom: 1px dotted #8a949c; font-variant-numeric: tabular-nums; }
	.tr-partner { margin-bottom: 18px; }
	.tr-partner > h5 { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; font-size: 16px; font-weight: 700; margin: 0 0 8px; }
	.tr-partner > h5 small { color: #495057; font-weight: 400; }
	.tr-inv { border: 1px solid #ced4da; border-radius: 8px; margin-bottom: 8px; background: #fff; overflow: hidden; }
	.tr-inv.issued { border-color: #17692f; background: #f6fbf7; }
	.tr-inv.over, .tr-new.over { outline: 2px dashed #0b6e8a; outline-offset: -2px; background: #e3f6fb; }
	.tr-inv-h { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; padding: 6px 10px; background: #f3f6f8; font-size: 13px; }
	.tr-inv.issued .tr-inv-h { background: #e6f6ea; }
	.tr-inv-h .act { margin-left: auto; white-space: nowrap; }
	.tr-inv-h .act > * { margin-left: 4px; }
	.tr-inv-h .sum { flex: 0 0 100%; text-align: right; font-variant-numeric: tabular-nums; }
	/* 미리보기: 홈택스 전자세금계산서 모양(공급자 빨강, 공급받는자 파랑) */
	.iv-doc { min-width: 860px; font-size: 13px; color: #222; }
	.iv { width: 100%; table-layout: fixed; border-collapse: collapse; background: #fff; }
	.iv th, .iv td { border: 1px solid var(--iv); padding: 5px 7px; vertical-align: middle; word-break: break-all; }
	.iv th { background: var(--ivb); color: var(--ivt); font-weight: 500; text-align: center; word-break: keep-all; padding: 5px 2px; }
	.iv.red { --iv: #f08080; --ivb: #fff3f3; --ivt: #c62828; border: 2px solid #f08080; }
	.iv.blue { --iv: #7aa7dc; --ivb: #f3f7fd; --ivt: #1f55b5; border: 2px solid #5b93d3; }
	.iv .side { font-weight: 700; background: var(--ivs); }
	.iv.red .side { --ivs: #ffdcdc; } .iv.blue .side { --ivs: #cfe0f7; }
	.iv .c { text-align: center; } .iv .r { text-align: right; font-variant-numeric: tabular-nums; }
	.iv-title { text-align: center; font-size: 22px; font-weight: 700; background: #f6f6f6; }
	.iv-two { display: flex; } .iv-two > .iv { width: 50%; height: auto; }
	.tr-inv-h .sum b { font-size: 14px; }
	.tr-inv table { margin: 0; }
	.tr-inv td { padding: 3px 8px; vertical-align: middle; white-space: nowrap; border-top: 1px solid #eef1f4; }
	/* 품목 한 줄: 이동 | 거래처·품목(아래 꼬리표) | 기간·금액·버튼. 폭이 모자라면 기간부터 다음 줄로 */
	tr.tr-line { display: flex; flex-wrap: wrap; align-items: center; border-top: 1px solid #eef1f4; padding: 3px 0; }
	tr.tr-line > td { display: block; border: 0; background: none !important; }
	tr.tr-line > td.item { flex: 1 1 260px; min-width: 0; white-space: normal; word-break: keep-all; overflow-wrap: anywhere; }
	tr.tr-line .tags { display: block; line-height: 1.5; }
	tr.tr-line > td.fx { display: flex; align-items: center; margin-left: auto; font-variant-numeric: tabular-nums; }
	tr.tr-line .fx > .amt { min-width: 104px; text-align: right; }
	tr.tr-line .fx > .do { min-width: 58px; margin-left: 8px; text-align: right; }
	tr.tr-line.tr-part { background: #fff3b0; }
	.tr-inv tr.dragging { opacity: .4; }
	.tr-inv tr.over { box-shadow: inset 0 2px 0 #0b6e8a; }
	.tr-move button { background: none; border: 0; color: #495057; min-width: 26px; min-height: 26px; padding: 0 4px; }
	.tr-move .hdl { cursor: grab; letter-spacing: -3px; font-size: 16px; }
	.tr-cut { background: none; border: 1px dashed #adb5bd; border-radius: 4px; color: #495057; font-size: 11px; padding: 0 6px; }
	.tr-new { border: 1px dashed #adb5bd; border-radius: 8px; padding: 8px; text-align: center; color: #6c757d; font-size: 12.5px; }
	.tr-cp { background: none; border: 0; padding: 0 3px; margin-left: 2px; color: #8a949c; font-size: 12px; line-height: 1; min-width: 20px; min-height: 20px; }
	.tr-newtag { background: #0b6efd; color: #fff; margin-right: 4px; }
	.tr-chgtag { background: #fff0e0; color: #b34700; border: 1px solid #fdba74; margin-right: 4px; }
	.tr-ptag { background: #495057; color: #fff; }
	.cate-tab[draggable] { cursor: grab; }
	.tr-cp:hover, .tr-cp:focus { color: #0b6e8a; outline: 2px solid #16d5ff; border-radius: 3px; }
	/* 세금계산서: 왼쪽 계산서 | 손잡이 | 오른쪽 새 건. 폭은 --trw */
	.tr-split { display: flex; align-items: flex-start; }
	.tr-split > .tr-left { flex: 0 0 var(--trw, 50%); min-width: 0; }
	.tr-split > .tr-right { flex: 1 1 0; min-width: 0; position: sticky; top: calc(var(--tbl-top, 0px) + 8px); max-height: calc(100vh - var(--tbl-top, 0px) - 16px); /* --tbl-top: 위 머리·붙은 필터 줄 아래(ui-table.js) */ overflow: auto; border: 1px solid #ced4da; border-radius: 8px; padding: 8px; background: #fbfcfd; }
	.tr-grip { flex: 0 0 12px; align-self: stretch; cursor: col-resize; position: relative; }
	.tr-grip::after { content: ''; position: absolute; left: 5px; top: 0; bottom: 0; width: 2px; background: #ced4da; }
	.tr-grip:hover::after, .tr-grip:focus::after { background: #0b6e8a; width: 3px; }
	.tr-grip:focus { outline: none; }
	.tr-right h6 { font-size: 14px; font-weight: 700; margin: 0 0 8px; }
	.tr-right h6 small { color: #6c757d; font-weight: 400; }
	.tr-right td { padding: 3px 6px; vertical-align: middle; white-space: nowrap; border-top: 1px solid #eef1f4; }
	.tr-right tr:not(.tr-line) td.item { white-space: normal; width: 100%; }
	.tr-right tr[draggable] { cursor: grab; }
	.tr-right select { width: auto; }
	@media (max-width: 767px) { .tr-cp { min-width: 32px; min-height: 32px; font-size: 14px; } }
	@media (max-width: 767px) { .tr-split { flex-direction: column; } .tr-split > .tr-left, .tr-split > .tr-right { flex-basis: auto; width: 100%; } .tr-split > .tr-right { position: static; max-height: none; } .tr-grip { display: none; } }
	#trToast { position: fixed; right: 18px; bottom: 18px; z-index: 2000; background: #222; color: #fff; font-size: 13px; padding: 8px 14px; border-radius: 6px; display: none; }
</style>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_open.jspf"%>
				<div class="card-header d-flex align-items-center">
					<h3 class="card-title bTitle"><b id="pageTitle"></b></h3>
					<span class="ml-auto d-flex" style="gap:6px;">
						<button type="button" class="btn btn-sm btn-outline-secondary" id="btnExcel" style="display:none;"><i class="fas fa-file-excel"></i> 엑셀 다운로드</button>
						<button type="button" class="btn btn-sm btn-outline-secondary" id="btnXlDrive" title="그 달 계산서 엑셀을 구글 드라이브에 올리기 · 설정">☁ 드라이브</button>
						<button type="button" class="btn btn-sm btn-success only-inv" id="btnHometax" style="display:none;" onclick="hometax();"><i class="fas fa-file-excel"></i> 홈택스 일괄발급 엑셀</button>
						<button type="button" class="btn btn-sm btn-outline-secondary only-inv" id="btnIssueList" style="display:none;" onclick="openIssueList();" aria-label="홈택스빌 발급 내역 조회">🧾 발급 내역</button>
						<button type="button" class="btn btn-sm btn-outline-secondary only-inv" id="btnInvConf" style="display:none;" onclick="openInvConf();" aria-label="발급 설정(공급자 정보·양식)"><i class="fas fa-cog"></i> 발급 설정</button>
						<button type="button" class="btn btn-sm btn-primary" id="btnAdd" onclick="openForm(null);"><i class="fas fa-plus"></i> <span id="btnAddText">일반 건 등록</span></button>
					</span>
				</div>
				<div class="card-body">
					<div class="dp-kpis" id="kpis"></div>
					<div class="cal-panel">
						<%-- 검색필터 한 영역(bo-flt, 공통): 1줄 기준월·체크 칩·검색, 2줄 탭, 3줄 거래처 --%>
						<div class="bo-flt">
							<div class="flt-row">
								<div class="flt-keep d-flex" style="gap:4px">
									<button type="button" class="btn btn-sm btn-outline-secondary" onclick="moveMonth(-1);" aria-label="이전 달">&#9664;</button>
									<label for="ym" class="sr-only">기준월</label><input type="month" id="ym" class="form-control form-control-sm" style="width:140px">
									<button type="button" class="btn btn-sm btn-outline-secondary" onclick="moveMonth(1);" aria-label="다음 달">&#9654;</button>
								</div>
								<span id="chips" class="flt-chk"></span>
								<input type="search" id="keyword" class="form-control form-control-sm flt-q" placeholder="품목·거래처" aria-label="검색">
							</div>
							<div class="flt-row"><div class="cate-tabs flt-tabs" id="tabs" role="tablist" aria-label="보기"></div></div>
							<div class="flt-row"><label for="fPartner" class="sr-only">거래처</label><select id="fPartner" class="form-control form-control-sm" style="width:170px" aria-label="거래처"></select></div>
						</div>

						<div id="paneList">
							<div class="table-responsive">
								<table data-no-card class="table table-sm table-hover cal-table tr-table mb-0">
									<thead><tr><th>구분</th><th>거래처</th><th>품목</th><th>기간</th><th class="dp-num">공급가액</th><th class="dp-num">세액</th><th class="dp-num">합계금액</th><th class="only-sale">세금계산서</th><th>메모</th><th><span class="sr-only">작업</span></th></tr></thead>
									<tbody id="listBody"></tbody>
									<tfoot id="listFoot"></tfoot>
								</table>
							</div>
							<div class="small text-muted px-3 py-2">투입 건은 투입현황에서 자동으로 나옵니다(마감한 달은 급여관리 금액, 아니면 단가 일할). 금액을 누르면 이 달 금액만 고칠 수 있습니다. 일반 건은 품목을 눌러 고칩니다.</div>
						</div>

						<div id="paneInv" style="display:none;" class="px-3 pb-3">
							<div class="dp-bar px-0">
								<label for="sortKey" class="mb-0">정렬</label>
								<select id="sortKey" class="form-control form-control-sm" style="width:150px">
									<option value="">지금 순서 그대로</option><option value="ITEM_NM">품목 이름순</option><option value="STAFF_NM">성명순</option><option value="AMT">금액 큰 순</option><option value="START_DT">시작일순</option>
								</select>
								<label for="perInv" class="mb-0">한 장에</label>
								<input type="number" id="perInv" class="form-control form-control-sm" style="width:70px" min="1" max="99" value="4"><span>행씩</span>
								<button type="button" class="btn btn-sm btn-outline-danger" id="btnResetInv" onclick="resetInv();">초기화</button>								<span class="small text-muted">이 달에 묶은 적 없는 거래처는 전달 묶음대로 자동으로 묶고, 전달에 없던 건과 「초기화」로 푼 건은 오른쪽 대기 건에 모읍니다. 「다시 묶기」를 누르면 이 설정으로 대기 건까지 묶습니다. 묶은 뒤에는 행을 끌거나 ▲▼, 「나누기」「위와 합치기」로 장마다 행 수를 바꿉니다. 바꾸면 바로 저장됩니다.</span>
							</div>
							<div class="tr-split" id="invSplit">
								<div class="tr-left"><div id="invBody"></div></div>
								<div class="tr-grip" id="invGrip" role="separator" aria-orientation="vertical" aria-valuemin="25" aria-valuemax="80" aria-label="계산서·대기 건 폭 조절 (← → 키, 두 번 누르면 반반)" tabindex="0" title="끌어서 폭 조절 · 두 번 누르면 반반"></div>
								<div class="tr-right bo-sticky" id="newBody" aria-label="대기 건"></div>
							</div>
						</div>
					</div>
				</div>
			<%@ include file="/WEB-INF/jsp/bo/boinclude/page_close.jspf"%>

	<div class="modal fade" id="formModal" tabindex="-1" role="dialog" aria-labelledby="formTitle" aria-hidden="true">
		<div class="modal-dialog" role="document">
			<form class="modal-content" onsubmit="saveForm(); return false;">
				<div class="modal-header">
					<h5 class="modal-title" id="formTitle">일반 건 등록</h5>
					<button type="button" class="close" data-dismiss="modal" aria-label="닫기"><span aria-hidden="true">&times;</span></button>
				</div>
				<div class="modal-body">
					<input type="hidden" id="TRADE_SQ">
					<div class="form-row">
						<div class="form-group col-12 col-md-7"><label for="PARTNER_SQ">거래처</label><select id="PARTNER_SQ" class="form-control form-control-sm" required></select>
							<label for="PARTNER_NM" class="sr-only">거래처 이름 직접 입력</label><input id="PARTNER_NM" class="form-control form-control-sm mt-1" maxlength="200" placeholder="거래처 이름 직접 입력" style="display:none;"></div>
						<div class="form-group col-12 col-md-5"><label for="TYPE_NM">구분</label><input id="TYPE_NM" class="form-control form-control-sm" maxlength="50" list="typeList" required placeholder="임대료, 장비, 용역…"><datalist id="typeList"></datalist></div>
					</div>
					<div class="form-group"><label for="ITEM_NM">품목</label><input id="ITEM_NM" class="form-control form-control-sm" maxlength="300" required></div>
					<div class="form-row">
						<div class="form-group col-12 col-md-4"><label for="START_DT">시작일</label><input type="date" id="START_DT" class="form-control form-control-sm"></div>
						<div class="form-group col-12 col-md-4"><label for="END_DT">종료일</label><input type="date" id="END_DT" class="form-control form-control-sm"></div>
						<div class="form-group col-12 col-md-4"><label for="AMT">공급가액</label><input id="AMT" class="form-control form-control-sm text-right" inputmode="numeric" required></div>
					</div>
					<div class="form-group mb-0"><label for="MEMO">메모</label><input id="MEMO" class="form-control form-control-sm" maxlength="500"></div>
				</div>
				<div class="modal-footer">
					<button type="button" class="btn btn-sm btn-outline-danger mr-auto" id="btnDelete" onclick="deleteForm();">삭제</button>
					<button type="button" class="btn btn-sm btn-outline-secondary" data-dismiss="modal">취소</button>
					<button type="submit" class="btn btn-sm btn-primary">저장</button>
				</div>
			</form>
		</div>
	</div>

	<div class="modal fade" id="invConfModal" tabindex="-1" role="dialog" aria-labelledby="invConfTitle" aria-hidden="true">
		<div class="modal-dialog" role="document">
			<form class="modal-content" onsubmit="saveSupplier(); return false;">
				<div class="modal-header">
					<h5 class="modal-title" id="invConfTitle">발급 설정</h5>
					<button type="button" class="close" data-dismiss="modal" aria-label="닫기"><span aria-hidden="true">&times;</span></button>
				</div>
				<div class="modal-body">
					<h6 class="font-weight-bold d-flex align-items-center flex-wrap" style="gap:6px;">우리 회사(공급자) 정보
						<label for="licFile" class="btn btn-sm btn-outline-primary mb-0 ml-auto"><i class="fas fa-id-card"></i> 사업자등록증으로 채우기</label>
						<input type="file" id="licFile" accept=".pdf,.jpg,.jpeg,.png" class="sr-only" onchange="readLicense(this);"></h6>
					<div class="form-row">
						<div class="form-group col-6"><label for="SUP_BIZ_NO">사업자번호</label><input id="SUP_BIZ_NO" class="form-control form-control-sm" inputmode="numeric" maxlength="12" placeholder="000-00-00000" required></div>
						<div class="form-group col-6"><label for="SUP_NM">상호</label><input id="SUP_NM" class="form-control form-control-sm" maxlength="70" required></div>
						<div class="form-group col-6"><label for="SUP_CEO">대표자</label><input id="SUP_CEO" class="form-control form-control-sm" maxlength="30" required></div>
						<div class="form-group col-6"><label for="SUP_EMAIL">담당 이메일</label><input type="email" id="SUP_EMAIL" class="form-control form-control-sm" maxlength="40"></div>
						<div class="form-group col-12"><label for="SUP_ADDR">사업장 주소</label><input id="SUP_ADDR" class="form-control form-control-sm" maxlength="150"></div>
						<div class="form-group col-6"><label for="SUP_TYPE">업태</label><input id="SUP_TYPE" class="form-control form-control-sm" maxlength="40"></div>
						<div class="form-group col-6"><label for="SUP_ITEM">종목</label><input id="SUP_ITEM" class="form-control form-control-sm" maxlength="60"></div>
					</div>
					<div class="text-right"><button type="submit" class="btn btn-sm btn-primary">공급자 정보 저장</button></div>
					<hr>
					<h6 class="font-weight-bold">홈택스빌 연동 <small class="text-muted">미리보기 후 국세청 발급(건당 30원)</small></h6>
					<div class="form-row">
						<div class="form-group col-6"><label for="HTB_ID">회사 ID</label><input id="HTB_ID" class="form-control form-control-sm" maxlength="50" autocomplete="off"></div>
						<div class="form-group col-6"><label for="HTB_ENV">환경</label><select id="HTB_ENV" class="form-control form-control-sm"><option value="TEST">테스트 서버(국세청 전송 여부 홈택스빌 확인 중)</option><option value="PROD">운영(실제 국세청 발급)</option></select></div>
						<div class="form-group col-6"><label for="HTB_PASS">비밀번호</label><input type="password" id="HTB_PASS" class="form-control form-control-sm" autocomplete="new-password" placeholder=""></div>
						<div class="form-group col-6"><label for="HTB_KEY">인증키</label><input type="password" id="HTB_KEY" class="form-control form-control-sm" autocomplete="new-password" placeholder=""></div>
					</div>
					<div class="d-flex flex-wrap align-items-center" style="gap:6px;">
						<button type="button" class="btn btn-sm btn-primary" onclick="saveHtb();">연동 정보 저장</button>
						<button type="button" class="btn btn-sm btn-outline-secondary" onclick="testHtb();">연결 확인</button>
						<span class="small text-muted" id="htbMsg"></span>
					</div>
					<p class="small text-muted mt-1 mb-0">비밀번호·인증키는 암호화해 저장하고 다시 보여 주지 않습니다. 바꿀 때만 새로 넣으세요.</p>
					<hr>
					<h6 class="font-weight-bold">홈택스 양식</h6>
					<div class="small mb-1"><b id="formNm"></b> <span class="text-muted" id="formDt"></span></div>
					<div class="small text-muted mb-2" id="formSummary"></div>
					<div class="d-flex flex-wrap align-items-center" style="gap:6px;">
						<label for="formFile" class="btn btn-sm btn-outline-primary mb-0"><i class="fas fa-upload"></i> 새 양식 올리기</label>
						<input type="file" id="formFile" accept=".xls,.xlsx" class="sr-only" onchange="uploadForm(this);">
						<button type="button" class="btn btn-sm btn-outline-secondary" id="btnFormReset" onclick="resetForm();">기본 양식으로 되돌리기</button>
					</div>
					<p class="small text-muted mt-2 mb-0">홈택스 › 전자(세금)계산서 일괄발급 화면에서 양식이 바뀌면 새로 내려받아 올려 주세요. 칸은 머리글 이름으로 찾으므로 순서가 바뀌어도 됩니다. 작성일자는 그 달 마지막 평일, 영수/청구는 청구로 넣습니다.</p>
				</div>
			</form>
		</div>
	</div>

	<div id="trToast" role="status" aria-live="polite"></div>

	<%@ include file="/WEB-INF/jsp/bo/boinclude/page_script.jspf"%>
	<script>
	var KIND = '${kind}', SALE = KIND === 'SALE', BASE = '/admin/trade/' + KIND.toLowerCase() + '/';
	// 세금계산서 메뉴: 매출 건의 묶음만 보인다(내역·등록은 매출·매입 현황에서)
	var INV_ONLY = '${invoiceOnly}' === 'true', invOff = {};
	var lines = [], partners = [], tab = INV_ONLY ? 1 : 0, typeOff = {}, inv = {}, drag = null;
	// pend[거래처] = 아직 계산서에 넣지 않은 새 건(오른쪽), pnm[거래처] = 거래처 이름
	var pend = {}, pnm = {}, pickOff = {};

	function toast(msg) { $('#trToast').text(msg).stop(true, true).fadeIn(100).delay(1500).fadeOut(300); }
	function ymNow() { return $('#ym').val(); }
	function vat(a) { return a < 0 ? -Math.floor(-a / 10) : Math.floor(a / 10); }
	// 줄의 부가세: 인재추천(개인 지급)은 없음
	function lineVat(l) { return l.NO_VAT ? 0 : vat(Number(l.AMT || 0)); }
	function md(d) { return d ? Number(d.substring(5, 7)) + '/' + Number(d.substring(8, 10)) : ''; }
	function period(l) { return l.START_DT || l.END_DT ? md(l.START_DT) + '-' + md(l.END_DT) : ''; }
	// 등록된 거래처는 번호, 직접 입력한 곳은 이름으로 묶는다
	function pKey(l) { return l.PARTNER_SQ ? String(l.PARTNER_SQ) : 'n:' + (l.PARTNER_NM || ''); }
	// 누르면 그 값만 복사한다(홈택스에 붙여 넣기용). 금액은 쉼표 없는 숫자
	function cp(v, label) {
		return $('<button type="button" class="tr-cp" title="복사">&#10697;</button>').attr('aria-label', label + ' ' + v + ' 복사').click(function(e) { e.stopPropagation(); copyText(String(v), label + ' 복사: ' + v); });
	}
	function pName(l) { return l.PARTNER_NM || (SALE ? '매출처 미지정' : '매입처 미지정'); }

	// 세금계산서: 업체별 탭(전체 + 업체마다 건 수). 고른 탭은 숨긴 거래처 선택 칸에 둬서 기존 거르기를 그대로 쓴다
	// 업체 순서: 저장된 탭 순서(모두 같음), 없는 업체는 뒤에 이름순. 탭·계산서·대기 건 모두 이 순서
	var tabOrder = [], tabDrag = null;
	function pOrder(a, b) {
		var i = tabOrder.indexOf(a), j = tabOrder.indexOf(b);
		return (i < 0 ? 1e9 : i) - (j < 0 ? 1e9 : j) || pnm[a].localeCompare(pnm[b], 'ko');
	}
	// from 탭을 to 탭 자리로 옮기고 저장(이 달에 없는 업체는 기존 순서 그대로 뒤에)
	function moveTab(from, to) {
		var shown = Object.keys(pnm).sort(pOrder), right = shown.indexOf(from) < shown.indexOf(to);
		shown.splice(shown.indexOf(from), 1);
		shown.splice(shown.indexOf(to) + (right ? 1 : 0), 0, from); // 오른쪽으로 옮기면 놓은 탭 뒤, 왼쪽이면 앞
		tabOrder = shown.concat(tabOrder.filter(function(k) { return shown.indexOf(k) < 0; }));
		draw();
		hrPost('/admin/trade/sale/tabOrderData.do', $.param({ KEY: tabOrder }, true), function() { toast('탭 순서를 저장했습니다'); });
	}
	function drawPartnerTabs() {
		var cnt = {}, cur = $('#fPartner').val() || '', $t = $('#tabs').empty().show();
		lines.forEach(function(l) { cnt[pKey(l)] = (cnt[pKey(l)] || 0) + 1; });
		var keys = Object.keys(cnt).sort(pOrder);
		[['', '전체', lines.length]].concat(keys.map(function(k) { return [k, pnm[k], cnt[k]]; })).forEach(function(x) {
			var $b = $('<button type="button" class="cate-tab" role="tab">').toggleClass('active', x[0] === cur).attr('aria-selected', x[0] === cur ? 'true' : 'false').text(x[1] + '(' + x[2] + ')')
				.click(function() { $('#fPartner').val(x[0]); draw(); }).appendTo($t);
			if (!x[0]) return;
			// 업체 탭은 끌어서 순서 바꾸기(키보드: Alt+← →)
			$b.attr({ draggable: 'true', title: '끌어서 순서 바꾸기 (Alt+← →)' })
				.on('dragstart', function(e) { tabDrag = x[0]; e.originalEvent.dataTransfer.setData('text/plain', x[0]); })
				.on('dragover', function(e) { if (tabDrag !== null && tabDrag !== x[0]) e.preventDefault(); })
				.on('drop', function(e) { e.preventDefault(); var f = tabDrag; tabDrag = null; if (f !== null && f !== x[0]) moveTab(f, x[0]); })
				.on('dragend', function() { tabDrag = null; })
				.on('keydown', function(e) {
					if (!e.altKey || (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight')) return;
					e.preventDefault();
					var i = keys.indexOf(x[0]), j = e.key === 'ArrowLeft' ? i - 1 : i + 1;
					if (j < 0 || j >= keys.length) return;
					moveTab(x[0], keys[j]);
					$('#tabs .cate-tab').filter(function() { return $(this).text().indexOf(pnm[x[0]] + '(') === 0; }).focus();
				});
		});
	}
	function sum(list) { return list.reduce(function(a, l) { return a + Number(l.AMT || 0); }, 0); }
	function issued(g) { return g.length > 0 && g.every(function(l) { return !!l.ISSUE_DT; }); }
	// 품목 줄 맨 앞 업체 꼬리표(세금계산서 화면)
	function pTag(l) { return $('<span class="dp-pill tr-ptag mr-1">').text(pName(l)); }
	// 그 달에 새로 들어온 건은 '신규', 전달과 달라진 건은 '변동 · 품목 · 단가 · 날짜 · 금액' 하나로(화면만, 엑셀엔 안 씀). 마우스를 올리면 전달 값
	var CHG_NM = { ITEM: '품목', UNIT: '단가', DATE: '날짜', AMT: '금액' };
	function chgTip(l, c) {
		return '전달 ' + (c === 'ITEM' ? l.PREV_ITEM : c === 'UNIT' ? dpWon(l.PREV_UNIT) + ' → ' + dpWon(l.MONTHLY) : c === 'DATE' ? l.PREV_DAYS : dpWon(l.PREV_AMT) + ' → ' + dpWon(l.AMT));
	}
	function typePill(l, inv) { // inv: 세금계산서 줄. 거의 모두 투입이라 투입 꼬리표는 뺀다
		var out = [l.NEW ? $('<span class="dp-pill tr-newtag">신규</span>') : ''];
		if (l.CHG && l.CHG.length) out.push($('<span class="dp-pill tr-chgtag">').text(['변동'].concat(l.CHG.map(function(c) { return CHG_NM[c]; })).join(' · ')).attr('title', l.CHG.map(function(c) { return CHG_NM[c] + ': ' + chgTip(l, c); }).join('\n')));
		if (inv && l.SRC_CD === 'D') return out;
		return out.concat($('<span class="dp-pill">').addClass(l.SRC_CD === 'D' ? 'rent' : '').text(l.TYPE_NM));
	}
	// 세금계산서 품목 칸: 거래처 + 품목, 그 아래 꼬리표(없으면 줄도 없음)
	function itemCell(l, copy) {
		var tags = typePill(l, true).filter(Boolean);
		return $('<td class="item">').append(pTag(l), document.createTextNode(l.ITEM_NM || ''), copy ? cp(l.ITEM_NM, '품목') : '', tags.length ? $('<span class="tags">').append(tags) : '');
	}
	function fxCell(l, copy, act) {
		var pd = period(l);
		return $('<td class="fx">').append($('<span>').text(pd).append(copy && pd ? cp(pd, '기간') : ''), $('<span class="amt">').text(dpWon(l.AMT)).append(copy ? cp(l.AMT, '공급가액') : ''), $('<span class="do">').append(act));
	}
	// 기간이 그 달 1일~말일이 아니면 일할 계산
	function partial(l) {
		if (!l.START_DT || !l.END_DT) return false;
		return l.START_DT.substring(8, 10) !== '01' || l.END_DT !== moment(l.START_DT.substring(0, 7) + '-01').endOf('month').format('YYYY-MM-DD');
	}

	function shown() {
		var p = $('#fPartner').val(), q = $('#keyword').val().trim().toLowerCase();
		return lines.filter(function(l) {
			return !typeOff[l.TYPE_NM] && (!p || pKey(l) === p) && (!q || ((l.ITEM_NM || '') + ' ' + pName(l)).toLowerCase().indexOf(q) >= 0);
		});
	}

	// ── 불러오기 ──
	var firstOpen = true, dropped = [], folded = {};
	function shownGroups() { var out = []; invKeys().forEach(function(p) { inv[p].forEach(function(g) { if (g.length) out.push(g[0].KEY); }); }); return out; }
	function allFolded() { var k = shownGroups(); return k.length > 0 && k.every(function(x) { return folded[x]; }); }
	function foldAll() { var on = !allFolded(); shownGroups().forEach(function(x) { folded[x] = on; }); drawInv(); }
	// 노란 줄: 일할 계산했거나 전달과 달라진(변동)·새로 들어온(신규) 건
	function marked(l) { return partial(l) || !!l.NEW || !!(l.CHG && l.CHG.length); }
	function load(keepTab) {
		hrPost(BASE + 'listData.do', { YM: ymNow() }, function(res) {
			lines = res.result.lines;
			dropped = res.result.dropped || [];
			htbByKey = { PROD: {}, TEST: {} };
			(res.result.issues || []).forEach(function(h) { if (h.MOD_CD && htbFailed(h)) return; h.KEYS_TXT.split(',').forEach(function(k) { (htbByKey[h.ENV_CD] || {})[k] = h; }); }); // 보낸 순서대로라 뒤의 것이 최신
			tabOrder = (res.result.tabOrder || '').split('|').filter(Boolean);
			partners = res.result.partners;
			$('#typeList').empty().append(res.result.types.map(function(t) { return $('<option>').val(t); }));
			var cur = $('#fPartner').val(), seen = {};
			$('#fPartner').empty().append('<option value="">거래처 전체</option>');
			lines.slice().sort(function(a, b) { return pName(a).localeCompare(pName(b), 'ko'); }).forEach(function(l) {
				if (!seen[pKey(l)]) { seen[pKey(l)] = 1; $('#fPartner').append($('<option>').val(pKey(l)).text(pName(l))); }
			});
			$('#fPartner').val(seen[cur] ? cur : '');
			buildInv();
			// 처음 열 때 지난달이 모두 발급 완료면 다음 달(미발급)을 연다. 이번 달보다 뒤로는 안 감
			if (firstOpen && INV_ONLY) {
				firstOpen = false;
				// 발급 완료 = 묶은 계산서가 있고 모두 발급(묶지 않은 대기 건은 보지 않음)
				var grouped = lines.filter(has);
				if (grouped.length && grouped.every(function(l) { return !!l.ISSUE_DT; }) && ymNow() < moment().format('YYYY-MM')) { moveMonth(1); return; }
			}
			draw();
		});
	}

	function moveMonth(d) {
		var m = moment(ymNow() + '-01').add(d, 'months');
		$('#ym').val(m.format('YYYY-MM'));
		load();
	}

	function draw() {
		var list = shown(), groups = [], done = 0;
		Object.keys(inv).forEach(function(p) { inv[p].forEach(function(g) { groups.push(g); if (issued(g)) done++; }); });
		var s = sum(list);
		$('#kpis').empty().append(kpi('건수', list.length + '건'), kpi('공급가액', dpWon(s)), kpi('세액', dpWon(vat(s))), kpi('합계금액', dpWon(s + vat(s))),
			SALE ? kpi('세금계산서', groups.length + '장 · 발급 ' + done + '장', done < groups.length ? 'warn' : '') : '');
		$('.only-inv').toggle(INV_ONLY || (SALE && tab === 1));
		if (INV_ONLY) {
			// 미발급·발급 완료 칩(공통)으로 계산서를 거르고, 거래처 안 계산서는 칩 순서대로 보인다(번호는 그대로)
			var ion = { todo: !invOff.todo, done: !invOff.done };
			boChips('#chips', [{ k: 'todo', name: '미발급', n: groups.length - done }, { k: 'done', name: '발급 완료', n: done }], ion, function() { invOff.todo = !ion.todo; invOff.done = !ion.done; draw(); });
			$('#paneList, #fPartner').hide();
			drawPartnerTabs();
			$('#paneInv').show();
			drawInv();
			return;
		}
		drawChips();
		// 매입관리는 매입 건을 한눈에 보는 목록만 둔다(세금계산서 묶음은 매출관리에만)
		if (!SALE) { $('#tabs, .only-sale').hide(); drawList(list); return; }
		var $t = $('#tabs').empty(), left = groups.length - done;
		[['내역', lines.length ? '(' + lines.length + ')' : ''], ['세금계산서', left ? '(미발급 ' + left + ')' : '']].forEach(function(x, i) {
			$('<button type="button" class="cate-tab" role="tab">').toggleClass('active', i === tab).attr('aria-selected', i === tab ? 'true' : 'false').text(x[0] + x[1]).click(function() { tab = i; draw(); }).appendTo($t);
		});
		$('#paneList').toggle(tab === 0);
		$('#paneInv').toggle(tab === 1);
		if (tab === 0) drawList(list); else drawInv();
	}

	function kpi(k, v, cls) { return $('<div class="dp-kpi">').addClass(cls || '').append($('<span>').text(k), $('<b>').text(v)); }

	// 구분 칩: 투입 + 일반 건의 구분들. 맨 앞은 전체 선택/해제
	function drawChips() {
		var cnt = {}, names = [];
		lines.forEach(function(l) { if (!cnt[l.TYPE_NM]) { cnt[l.TYPE_NM] = 0; names.push(l.TYPE_NM); } cnt[l.TYPE_NM]++; });
		names.sort(function(a, b) { return (b === '투입') - (a === '투입') || a.localeCompare(b, 'ko'); });
		// 공통 체크 칩(끌어서 순서 바꾸기, 목록은 그 순서로 묶임). 켜짐 상태는 typeOff 로 들고 있다
		var on = {};
		names.forEach(function(n) { on[n] = !typeOff[n]; });
		boChips('#chips', names.map(function(n) { return { k: n, name: n, n: cnt[n] }; }), on, function() { names.forEach(function(n) { typeOff[n] = !on[n]; }); draw(); });
	}

	// ── 내역 ──
	function invLabel(l) {
		if (l.INV_NO === null || l.INV_NO === undefined) return $('<span class="dp-mute">').text('묶기 전');
		return $('<span class="dp-pill">').addClass(l.ISSUE_DT ? 'ok' : 'warn').text('#' + l.INV_NO + (l.ISSUE_DT ? ' 발급 ' + md(l.ISSUE_DT) : ' 미발급'));
	}

	function drawList(list) {
		var $b = $('#listBody').empty();
		if (!list.length) boEmpty($b, '이 달에 해당하는 건이 없습니다.');
		list.slice().sort(function(a, b) { return boChipRank('#chips', a.TYPE_NM) - boChipRank('#chips', b.TYPE_NM) || pName(a).localeCompare(pName(b), 'ko') || String(a.ITEM_NM).localeCompare(String(b.ITEM_NM), 'ko'); }).forEach(function(l) {
			var a = Number(l.AMT || 0), $amt = $('<td class="dp-num">'), $item = $('<td class="item">').attr('title', l.ITEM_NM);
			if (l.SRC_CD === 'D') {
				$item.text(l.ITEM_NM);
				if (l.AMT_FIXED !== null && l.AMT_FIXED !== undefined) $amt.append($('<span class="dp-was">').text(dpWon(l.CALC_AMT)));
				$amt.append($('<button type="button" class="tr-amt">').text(dpWon(a)).attr({ title: l.HOW, 'aria-label': l.ITEM_NM + ' 금액 ' + dpWon(a) + ' 고치기' }).click(function() { editAmount(l); }));
			} else {
				$item.append($('<button type="button" class="dp-name">').text(l.ITEM_NM).click(function() { openForm(l); }));
				$amt.text(dpWon(a));
			}
			$('<tr>').toggleClass('dp-secret', !!l.SECRET).append($('<td>').append(typePill(l)), $('<td>').text(pName(l)), $item, $('<td>').text(period(l)), $amt,
				$('<td class="dp-num">').text(dpWon(lineVat(l))), $('<td class="dp-num">').text(dpWon(a + lineVat(l))), SALE ? $('<td>').append(invLabel(l)) : '', $('<td>').text(l.MEMO || (l.SRC_CD === 'B' ? l.HOW : '')),
				$('<td>').append(l.SRC_CD === 'M' ? $('<button type="button" class="btn btn-sm btn-outline-danger py-0">삭제</button>').attr('aria-label', l.ITEM_NM + ' 삭제').click(function() { deleteTrade(l.SRC_SQ, l.ITEM_NM); }) : '')).appendTo($b);
		});
		var s = sum(list), sv = list.some(function(l) { return l.NO_VAT; }) ? list.reduce(function(t, l) { return t + lineVat(l); }, 0) : vat(s);
		$('#listFoot').empty().append(list.length ? $('<tr class="font-weight-bold">').append('<td colspan="4">합계</td>', $('<td class="dp-num">').text(dpWon(s)), $('<td class="dp-num">').text(dpWon(sv)), $('<td class="dp-num">').text(dpWon(s + sv)), '<td colspan="3"></td>') : '');
	}

	function editAmount(l) {
		bootbox.prompt({ title: l.ITEM_NM + ' · 이 달 공급가액 (비우면 계산 금액 ' + dpWon(l.CALC_AMT) + ' 으로 돌아갑니다)', value: String(l.AMT), callback: function(v) {
			if (v === null) return;
			hrPost(BASE + 'amountData.do', { YM: ymNow(), KEY: l.KEY, AMT: v }, function() { toast('금액을 저장했습니다'); load(); });
		} });
	}

	// ── 일반 건 팝업 ──
	function openForm(l) {
		$('#formTitle').text((l ? '일반 건 수정' : '일반 건 등록') + ' · ' + dpYmLabel(ymNow()));
		var $p = $('#PARTNER_SQ').empty().append('<option value=""></option>');
		partners.filter(function(p) { return (l && String(p.PARTNER_SQ) === pKey(l)) || (p.USE_YN === 'Y' && (SALE ? p.SALE_YN : p.BUY_YN) === 'Y'); })
			.forEach(function(p) { $p.append($('<option>').val(p.PARTNER_SQ).text(p.PARTNER_NM)); });
		$p.append('<option value="__new">직접 입력… (거래처로 등록하지 않은 곳)</option>');
		$('#TRADE_SQ').val(l ? l.SRC_SQ : '');
		var typed = l && !l.PARTNER_SQ, f = $('#fPartner').val();
		$p.val(typed ? '__new' : l ? pKey(l) : (/^\d+$/.test(f) ? f : ''));
		$('#PARTNER_NM').val(typed ? l.PARTNER_NM : '');
		$p.trigger('change');
		$('#TYPE_NM').val(l ? l.TYPE_NM : '');
		$('#ITEM_NM').val(l ? l.ITEM_NM : '');
		$('#START_DT').val(l && l.START_DT || '');
		$('#END_DT').val(l && l.END_DT || '');
		$('#AMT').val(l ? l.AMT : '');
		$('#MEMO').val(l && l.MEMO || '');
		$('#btnDelete').toggle(!!l);
		$('#formModal').modal('show');
	}

	function saveForm() {
		var data = { YM: ymNow() };
		['TRADE_SQ', 'PARTNER_SQ', 'PARTNER_NM', 'TYPE_NM', 'ITEM_NM', 'START_DT', 'END_DT', 'AMT', 'MEMO'].forEach(function(f) { data[f] = $('#' + f).val(); });
		if (data.PARTNER_SQ === '__new') data.PARTNER_SQ = ''; else data.PARTNER_NM = '';
		hrPost(BASE + 'saveData.do', data, function() { $('#formModal').modal('hide'); toast('저장했습니다'); load(); });
	}

	function deleteForm() { deleteTrade($('#TRADE_SQ').val(), $('#ITEM_NM').val()); }

	function deleteTrade(sq, name) {
		bootbox.confirm($('<div>').text('「' + name + '」 건을 삭제할까요? 되돌릴 수 없습니다.').html(), function(ok) {
			if (ok) hrPost(BASE + 'deleteData.do', { TRADE_SQ: sq }, function() { $('#formModal').modal('hide'); toast('삭제했습니다'); load(); });
		});
	}

	// ── 세금계산서 묶음: inv[거래처] = [[건, 건], [건]] ──
	function chunk(list, n) { var out = []; for (var i = 0; i < list.length; i += n) out.push(list.slice(i, i + n)); return out; }
	function perInv() { return Math.max(1, Math.min(99, parseInt($('#perInv').val(), 10) || 4)); }
	function byKey(k) {
		return function(a, b) {
			if (k === 'AMT') return Number(b.AMT) - Number(a.AMT);
			return String(a[k] || '').localeCompare(String(b[k] || ''), 'ko') || String(a.ITEM_NM).localeCompare(String(b.ITEM_NM), 'ko');
		};
	}

	function has(l) { return l.INV_NO !== null && l.INV_NO !== undefined; }
	function hasPrev(l) { return l.PREV_INV !== null && l.PREV_INV !== undefined; }

	// 저장된 묶음 그대로. 이 달에 묶은 적 없으면 전달 묶음(같은 장·같은 순서, 저장 전)으로, 그 밖의 새 건은 오른쪽 대기 건으로
	function buildInv() {
		inv = {}; pend = {}; pnm = {};
		var by = {};
		lines.forEach(function(l) { (by[pKey(l)] = by[pKey(l)] || []).push(l); });
		Object.keys(by).forEach(function(p) {
			// WAIT = 초기화해 대기 건으로 둔 것(자동으로 다시 묶지 않는다)
			var saved = by[p].filter(has), wait = by[p].filter(function(l) { return l.WAIT; }), fresh = by[p].filter(function(l) { return !has(l) && !l.WAIT; }).sort(byKey('ITEM_NM'));
			var base = saved.length ? saved : fresh.filter(hasPrev), no = saved.length ? 'INV_NO' : 'PREV_INV', so = saved.length ? 'SORT_NO' : 'PREV_SORT', list = [], last = null;
			pnm[p] = pName(by[p][0]);
			// 저번 달 묶음이 없으면 자동으로 묶지 않고 모두 대기 건으로(직접 묶거나 「다시 묶기」)
			if (!base.length) { inv[p] = []; pend[p] = wait.concat(fresh); return; }
			base.sort(function(a, b) { return a[no] - b[no] || a[so] - b[so]; });
			base.forEach(function(l) { if (l[no] !== last) { list.push([]); last = l[no]; } list[list.length - 1].push(l); });
			inv[p] = list;
			pend[p] = wait.concat(fresh.filter(function(l) { return base.indexOf(l) < 0; }));
		});
	}

	function savePartner(p, msg, then) {
		inv[p] = inv[p].filter(function(g) { return g.length; });
		var items = [];
		inv[p].forEach(function(g, i) { g.forEach(function(l, j) { items.push(l.KEY + ':' + (i + 1) + ':' + j); }); });
		drawInv();
		hrPost(BASE + 'layoutData.do', $.param({ YM: ymNow(), ITEM: items }, true), function() {
			inv[p].forEach(function(g, i) { g.forEach(function(l, j) { l.INV_NO = i + 1; l.SORT_NO = j; l.WAIT = false; }); });
			if (msg) toast(msg);
			if (then) then(); else draw();
		}, load);
	}

	function regroup(p) {
		var locked = inv[p].filter(issued), free = [].concat.apply([], inv[p].filter(function(g) { return !issued(g); })).concat(pend[p]), k = $('#sortKey').val();
		pend[p] = [];
		if (k) free.sort(byKey(k));
		inv[p] = locked.concat(chunk(free, perInv()));
		savePartner(p, perInv() + '행씩 다시 묶었습니다');
	}

	function locate(p, l) { for (var i = 0; i < inv[p].length; i++) { var j = inv[p][i].indexOf(l); if (j >= 0) return [i, j]; } return null; }

	// ▲▼: 장 안에서는 자리 바꾸기, 장의 끝에서는 이웃 장으로 넘어간다
	function moveBy(p, l, d) {
		var at = locate(p, l), g = inv[p][at[0]], j = at[1], n = inv[p][at[0] + d];
		if (j + d >= 0 && j + d < g.length) { g[j] = g[j + d]; g[j + d] = l; }
		else if (n && !issued(n)) { g.splice(j, 1); if (d < 0) n.push(l); else n.unshift(l); }
		else return;
		savePartner(p, '순서를 저장했습니다', function() { draw(); $('[data-key="' + l.KEY + '"] .' + (d < 0 ? 'up' : 'down')).focus(); });
	}

	// 끌어다 놓기: target 은 장(배열) 또는 null(새 장), tj 는 그 장 안에서 끼워 넣을 자리. 오른쪽 새 건이면 목록에서 빠진다
	function dropTo(p, target, tj) {
		if (!drag || drag.p !== p || (target && issued(target))) return;
		var l = drag.l, at = locate(p, l), src = at ? inv[p][at[0]] : null;
		if (at) src.splice(at[1], 1); else pend[p].splice(pend[p].indexOf(l), 1);
		if (!target) inv[p].push([l]);
		else target.splice(src === target && at[1] < tj ? tj - 1 : tj, 0, l);
		drag = null;
		savePartner(p, '묶음을 저장했습니다');
	}

	function copyText(text, msg) {
		function fallback() { var $t = $('<textarea style="position:fixed;top:-1000px;">').val(text).appendTo('body'); $t[0].select(); document.execCommand('copy'); $t.remove(); toast(msg); }
		if (navigator.clipboard && window.isSecureContext) navigator.clipboard.writeText(text).then(function() { toast(msg); }, fallback);
		else fallback();
	}

	// 홈택스에서 직접 끊은 장의 「발급 완료」 표시를 되돌린다(표시는 홈택스 엑셀을 내려받은 뒤 묻는 창에서)
	function undoIssue(g) {
		bootbox.confirm('발급 완료 표시를 취소할까요? 화면의 표시만 풀리고, 홈택스에 발급된 계산서는 그대로입니다.', function(ok) {
			if (ok) hrPost(BASE + 'issueData.do', $.param({ YM: ymNow(), KEY: g.map(function(l) { return l.KEY; }), ON: 'N' }, true), function() { toast('발급 완료 표시를 취소했습니다'); load(); });
		});
	}	// 지금 탭에 보이는 거래처(거래처 필터 적용), 화면과 같은 순서
	function invKeys() {
		var f = $('#fPartner').val();
		return Object.keys(inv).filter(function(p) { return !f || p === f; }).sort(pOrder);
	}

	// 보이는 계산서 전체를 한 번에 복사한다. 제목 → [거래처] → 장마다 '번호. 금액' 한 줄, 빈 줄, 품목·기간·공급가액(탭 구분)
	function copyAll() {
		var out = [dpYmLabel(ymNow()) + ' 세금계산서 발급 건'], n = 0;
		invKeys().forEach(function(p) {
			if (!inv[p].length) return;
			out.push('', '[' + pnm[p] + ']');
			inv[p].forEach(function(g, i) {
				var s = sum(g);
				n++;
				out.push('', (i + 1) + '. 공급가액 ' + dpWon(s) + ' · 세액 ' + dpWon(vat(s)) + ' · 합계 ' + dpWon(s + vat(s)) + (issued(g) ? ' · 발급 완료 ' + g[0].ISSUE_DT : ''), '');
				g.forEach(function(l) { out.push(l.ITEM_NM + '\t' + period(l) + '\t' + l.AMT); });
			});
		});
		if (!n) { toast('복사할 계산서가 없습니다'); return; }
		copyText(out.join('\n'), '계산서 ' + n + '장을 복사했습니다');
	}

	// 계산서 칩 순서(미발급·발급 완료). 세금계산서만 보는 화면에만 칩이 있어 다른 화면은 0
	function invRank(g) { return INV_ONLY ? boChipRank('#chips', issued(g) ? 'done' : 'todo') : 0; }
	function drawInv() {
		var $b = $('#invBody').empty(), keys = invKeys();
		if (!keys.length) $b.append('<p class="text-muted">이 달에 해당하는 건이 없습니다.</p>');
		keys.forEach(function(p) {
			var groups = inv[p], all = [].concat.apply([], groups), s = sum(all), done = groups.filter(issued).length;
			function hidden(g) { return invOff[issued(g) ? 'done' : 'todo']; }
			if (groups.every(hidden) && !pend[p].length) return;
			var unsaved = all.filter(function(l) { return !has(l); }), auto = unsaved.length && unsaved.every(hasPrev);
			var $p = $('<div class="tr-partner">').appendTo($b);
			$p.append($('<h5>').append($('<span>').text(pnm[p]),
				$('<small>').text('계산서 ' + groups.length + '장 · ' + all.length + '행 · 공급가액 ' + dpWon(s) + ' · 발급 ' + done + '/' + groups.length + (pend[p].length ? ' · 대기 건 ' + pend[p].length : '')),
				unsaved.length ? $('<span class="dp-pill warn">').text(auto ? '전달 기준 자동 묶음(저장 전)' : '자동 묶음(저장 전)') : '',
				unsaved.length ? $('<button type="button" class="btn btn-sm btn-outline-primary tr-save">저장</button>').attr('aria-label', pnm[p] + ' 묶음 저장').click(function() { savePartner(p, '묶음을 저장했습니다'); }) : '',
				// 어느 거래처에서 눌러도 지금 보이는 계산서 전체를 복사한다
				// 보이는 계산서 전체 접기·펴기(하나라도 펼쳐져 있으면 모두 접기)
				$('<button type="button" class="btn btn-sm btn-outline-secondary ml-auto">').text(allFolded() ? '전체 펴기' : '전체 접기').click(foldAll),
				$('<button type="button" class="btn btn-sm btn-primary">전체 복사</button>').attr('aria-label', '보이는 계산서 전체 복사').click(copyAll),
				$('<button type="button" class="btn btn-sm btn-outline-secondary">다시 묶기</button>').attr('aria-label', pnm[p] + ' 다시 묶기').click(function() {
					bootbox.confirm('발급 전인 ' + pnm[p] + ' 건을 ' + ($('#sortKey').val() ? $('#sortKey option:selected').text() + '으로 정렬해 ' : '') + perInv() + '행씩 다시 묶을까요? 손으로 맞춘 묶음은 바뀝니다.', function(ok) { if (ok) regroup(p); });
				})));
			groups.map(function(g, i) { return { g: g, i: i }; }).sort(function(a, b) { return invRank(a.g) - invRank(b.g) || a.i - b.i; })
				.forEach(function(x) { if (!hidden(x.g)) $p.append(invCard(p, x.g, x.i)); });
			var $new = $('<div class="tr-new">끌어온 행을 여기에 놓으면 새 계산서 한 장이 됩니다</div>').appendTo($p);
			$new.on('dragover', function(e) { if (drag && drag.p === p) { e.preventDefault(); $new.addClass('over'); } }).on('dragleave', function() { $new.removeClass('over'); })
				.on('drop', function(e) { e.preventDefault(); dropTo(p, null, 0); });
		});
		drawNew();
	}

	// 오른쪽: 대기 건(전달에 없던 건 + 초기화한 건, 거래처별). 끌어서 왼쪽 계산서에 놓거나 '→ 계산서 n', 또는 체크해 「선택 묶기」
	var waitSort = '', waitOn = {};
	function drawNew() {
		var $b = $('#newBody').empty(), n = 0;
		var $sort = $('<select id="waitSort" class="form-control form-control-sm d-inline-block ml-2" style="width:auto" aria-label="대기 건 정렬">').append(
			[['', '지금 순서'], ['ITEM_NM', '품목 이름순'], ['STAFF_NM', '성명순'], ['AMT', '금액 큰 순'], ['START_DT', '시작일순']].map(function(x) { return $('<option>').val(x[0]).text(x[1]); })).val(waitSort)
			.on('change', function() { waitSort = this.value; drawNew(); });
		$b.append($('<h6>').append('대기 건 ', $('<small>').text('체크해 「선택 묶기」 또는 왼쪽 계산서로 끌어 놓기'), $sort));
		invKeys().forEach(function(p) {
			if (!pend[p].length) return;
			n += pend[p].length;
			if (waitSort) pend[p].sort(byKey(waitSort));
			var $t = $('<tbody>'), on = pend[p].filter(function(l) { return waitOn[l.KEY]; });
			var $all = $('<input type="checkbox" class="tr-wait-all">').prop('checked', on.length === pend[p].length).attr('aria-label', pnm[p] + ' 대기 건 전체 선택')
				.on('change', function() { var c = this.checked; pend[p].forEach(function(l) { waitOn[l.KEY] = c; }); drawNew(); });
			pend[p].forEach(function(l) {
				var $sel = $('<select class="form-control form-control-sm">').attr('aria-label', l.ITEM_NM + ' 넣을 계산서').append('<option value="">계산서 고르기</option>');
				inv[p].forEach(function(g, i) { if (!issued(g)) $sel.append($('<option>').val(i).text('→ 계산서 ' + (i + 1))); });
				$sel.append('<option value="new">→ 새 계산서</option>').on('change', function() {
					if (!this.value) return;
					var g = this.value === 'new' ? null : inv[p][Number(this.value)];
					drag = { p: p, l: l };
					dropTo(p, g, g ? g.length : 0);
				});
				var $r = $('<tr class="tr-line">').attr('data-key', l.KEY);
				$r.on('mousedown touchstart', function(e) { if (!$(e.target).is('select, option')) $r.attr('draggable', 'true'); })
					.on('dragstart', function(e) { drag = { p: p, l: l }; e.originalEvent.dataTransfer.setData('text/plain', l.KEY); $r.addClass('dragging'); })
					.on('dragend', function() { drag = null; $r.removeClass('dragging').removeAttr('draggable'); $('.tr-inv .over, .tr-inv.over, .tr-new.over').removeClass('over'); });
				var $ck = $('<input type="checkbox" class="tr-wait-chk">').prop('checked', !!waitOn[l.KEY]).attr('aria-label', l.ITEM_NM + ' 선택')
					.on('change', function() { waitOn[l.KEY] = this.checked; $all.prop('checked', pend[p].every(function(x) { return waitOn[x.KEY]; })); });
				$r.append($('<td>').append($ck), $('<td class="tr-move"><span class="hdl" aria-hidden="true">&#8942;&#8942;</span></td>'), itemCell(l), fxCell(l, false, $sel)).toggleClass('tr-part', marked(l)).appendTo($t);
			});
			var $pack = $('<button type="button" class="btn btn-sm btn-primary py-0 ml-2">선택 묶기</button>').attr('aria-label', pnm[p] + ' 체크한 대기 건을 새 계산서로').click(function() { packWait(p); });
			$b.append($('<div class="mb-2">').append($('<label class="mb-1">').append($all, ' ', $('<b>').text(pnm[p] + ' · ' + pend[p].length + '건')), $pack, $('<table class="table table-sm mb-0">').append($t)));
		});
		if (!n) $b.append('<p class="text-muted small mb-0">대기 건 없음</p>');
		drawDropped($b);
	}

	// 대기 건 아래: 전달 계산서에 있었는데 이번 달엔 없는 건(보기만). 고른 탭 업체만
	function drawDropped($b) {
		var f = $('#fPartner').val(), by = {}, nm = {}, n = 0;
		dropped.forEach(function(d) { if (f && d.PKEY !== f) return; (by[d.PKEY] = by[d.PKEY] || []).push(d); nm[d.PKEY] = d.PARTNER_NM || ''; n++; });
		$b.append($('<h6 class="mt-3">').append('전달에서 빠진 건 ', $('<small>').text(n ? '지난달 계산서에 있었는데 이번 달엔 없는 건 ' + n + '건' : '없음')));
		Object.keys(by).sort(function(a, b) { return pOrder2(a, b, nm); }).forEach(function(p) {
			var $t = $('<tbody>');
			by[p].forEach(function(d) {
				$('<tr class="text-muted">').append($('<td>').text('#' + d.INV_NO), $('<td class="item">').text(d.ITEM_NM || ''), $('<td class="dp-num">').text(d.AMT === null || d.AMT === undefined ? '-' : dpWon(d.AMT))).appendTo($t);
			});
			$b.append($('<div class="mb-2">').append($('<b class="small">').text(nm[p] + ' · ' + by[p].length + '건'), $('<table class="table table-sm mb-0">').append($t)));
		});
	}
	// 이번 달에 없는 업체도 저장된 탭 순서를 따른다
	function pOrder2(a, b, nm) {
		var i = tabOrder.indexOf(a), j = tabOrder.indexOf(b);
		return (i < 0 ? 1e9 : i) - (j < 0 ? 1e9 : j) || String(nm[a]).localeCompare(String(nm[b]), 'ko');
	}

	// 체크한 대기 건을 지금 보이는 순서대로 새 계산서 한 장으로
	function packWait(p) {
		var pick = pend[p].filter(function(l) { return waitOn[l.KEY]; });
		if (!pick.length) { toast('묶을 건을 체크해 주세요'); return; }
		pend[p] = pend[p].filter(function(l) { return pick.indexOf(l) < 0; });
		inv[p].push(pick);
		savePartner(p, pick.length + '건을 새 계산서로 묶었습니다');
	}

	// 초기화: 지금 탭(업체 하나 또는 전체)의 미발급 계산서를 풀어 대기 건으로(계산서 번호 0 = 대기, 전달 기준 자동 묶음도 안 함)
	function resetInv() {
		var items = [], n = 0, f = $('#fPartner').val();
		invKeys().forEach(function(p) { inv[p].forEach(function(g) { if (issued(g)) return; n++; g.forEach(function(l) { items.push(l.KEY + ':0:0'); }); }); });
		if (!items.length) { toast('풀 미발급 계산서가 없습니다'); return; }
		bootbox.confirm($('<div>').text((f ? pnm[f] : '전체') + ' 미발급 계산서 ' + n + '장(' + items.length + '건)을 풀어 대기 건으로 옮길까요? 발급 완료 장은 그대로 둡니다.').html(), function(ok) {
			if (ok) hrPost(BASE + 'layoutData.do', $.param({ YM: ymNow(), ITEM: items }, true), function() { toast(n + '장을 풀었습니다'); load(); });
		});
	}

	// 계산서 | 새 건 폭(왼쪽 %): 손잡이 끌기·← → 키·두 번 누르면 반반, 이 브라우저에 저장
	function setSplit(v, keep) {
		v = Math.max(25, Math.min(80, Math.round(v)));
		document.getElementById('invSplit').style.setProperty('--trw', v + '%');
		$('#invGrip').attr('aria-valuenow', v);
		if (keep) try { localStorage.setItem('tradeInvSplit', v); } catch (e) {}
	}

	function invCard(p, g, i) {
		var lock = issued(g), s = sum(g), prev = inv[p][i - 1];
		var $c = $('<div class="tr-inv">').toggleClass('issued', lock), $h = $('<div class="tr-inv-h">').appendTo($c);
		// 홈택스 일괄발급 엑셀에 넣을 장(미발급만, 기본 체크)
		if (!lock) $h.append($('<input type="checkbox" class="tr-pick">').prop('checked', !pickOff[g[0].KEY]).attr('aria-label', pnm[p] + ' 계산서 ' + (i + 1) + ' 홈택스 엑셀에 넣기')
			.on('change', function() { pickOff[g[0].KEY] = !this.checked; }));
		// 접기·펴기(장 첫 건으로 기억, 새로 고치면 다시 펼침)
		var fk = g[0].KEY;
		$h.prepend($('<button type="button" class="btn btn-sm btn-link p-0 tr-fold">').text(folded[fk] ? '▸' : '▾').attr({ 'aria-expanded': folded[fk] ? 'false' : 'true', 'aria-label': pnm[p] + ' 계산서 ' + (i + 1) + (folded[fk] ? ' 펼치기' : ' 접기') })
			.click(function() { folded[fk] = !folded[fk]; drawInv(); }));
		$h.append($('<span class="dp-pill tr-ptag">').text(pnm[p]), $('<b>').text('계산서 ' + (i + 1)), $('<span class="dp-mute">').text(g.length + '행'));
		// 상태는 보낸 뒤에만 하나: 운영 결과(전송대기 → 발급완료·승인번호 / 실패) 또는 직접 끊은 장. 테스트 결과는 흐린 🧪 로만
		var hb = SALE ? htbOf(g) : null, ht = SALE ? htbOf(g, 'TEST') : null, sent = hb && !htbFailed(hb);
		if (hb && (sent || !lock)) $h.append(htbPill(hb));
		else if (lock) $h.append($('<span class="dp-pill ok">').text('발급 완료 ' + g[0].ISSUE_DT));
		if (ht) $h.append(htbPill(ht));
		var $act = $('<span class="act">').appendTo($h);
		if (SALE && !lock) $act.append($('<button type="button" class="btn btn-sm btn-success py-0">👁 미리보기·발급</button>').attr('aria-label', pnm[p] + ' 계산서 ' + (i + 1) + ' 미리보기 후 홈택스빌 발급').click(function() {
			if (g.some(function(l) { return !has(l); })) savePartner(p, null, function() { draw(); htbPreview(p, g); }); else htbPreview(p, g);
		}));
		var $menu = $('<div class="dropdown-menu dropdown-menu-right">');
		var menu = function(name, fn) { $menu.append($('<button type="button" class="dropdown-item small">').text(name).click(fn)); };
		menu('품목 복사', function() { copyText(g.map(function(l) { return l.ITEM_NM + '\t' + period(l) + '\t' + l.AMT; }).join('\n'), '품목·기간·공급가액을 복사했습니다'); });
		if (!lock && prev && !issued(prev)) menu('위 계산서와 합치기', function() {
			inv[p][i - 1] = prev.concat(g);
			inv[p].splice(i, 1);
			savePartner(p, '두 장을 합쳤습니다');
		});
		// 홈택스빌로 보낸 장은 국세청과 어긋나지 않게 취소를 두지 않는다
		if (lock && !sent) menu('발급 완료 표시 취소', function() { undoIssue(g); });
		var $more = $('<button type="button" class="btn btn-sm btn-outline-secondary py-0" data-toggle="dropdown" aria-haspopup="true" aria-expanded="false">⋯</button>').attr('aria-label', pnm[p] + ' 계산서 ' + (i + 1) + ' 더 보기');
		$act.append($('<span class="dropdown">').append($more, $menu));
		$more.dropdown({ boundary: 'window', popperConfig: { positionFixed: true } }); // 카드·스크롤 영역에 잘리지 않게
		$h.append($('<span class="sum">').append('공급가액 ', $('<b>').text(dpWon(s)), cp(s, '공급가액'), ' · 세액 ' + dpWon(vat(s)), cp(vat(s), '세액'), ' · 합계 ', $('<b>').text(dpWon(s + vat(s))), cp(s + vat(s), '합계금액')));		var $t = $('<tbody>');
		g.forEach(function(l, j) {
			var $r = $('<tr class="tr-line">').attr('data-key', l.KEY).toggleClass('tr-part', marked(l)), $mv = $('<td class="tr-move">');
			if (!lock) {
				var $hdl = $('<button type="button" class="hdl" title="끌어서 옮기기" tabindex="-1" aria-hidden="true">&#8942;&#8942;</button>').on('mousedown touchstart', function() { $r.attr('draggable', 'true'); });
				$mv.append($hdl, $('<button type="button" class="up">&#9650;</button>').attr('aria-label', l.ITEM_NM + ' 위로').click(function() { moveBy(p, l, -1); }),
					$('<button type="button" class="down">&#9660;</button>').attr('aria-label', l.ITEM_NM + ' 아래로').click(function() { moveBy(p, l, 1); }));
				$r.on('dragstart', function(e) { drag = { p: p, l: l }; e.originalEvent.dataTransfer.setData('text/plain', l.KEY); $r.addClass('dragging'); })
					.on('dragend', function() { drag = null; $r.removeClass('dragging').removeAttr('draggable'); $('.tr-inv .over, .tr-new.over').removeClass('over'); })
					.on('dragover', function(e) { if (drag && drag.p === p) { e.preventDefault(); $('.tr-inv tr.over').removeClass('over'); $r.addClass('over'); } })
					.on('drop', function(e) { e.preventDefault(); e.stopPropagation(); dropTo(p, g, j); });
			}
			$r.append($mv, itemCell(l, true), fxCell(l, true, !lock && j > 0 ? $('<button type="button" class="tr-cut">나누기</button>').attr({ title: '이 행부터 새 계산서로', 'aria-label': l.ITEM_NM + ' 부터 새 계산서로 나누기' }).click(function() {
					inv[p].splice(i, 1, g.slice(0, j), g.slice(j));
					savePartner(p, '계산서를 나눴습니다');
				}) : ''));
			$t.append($r);
		});
		$c.append($('<table class="table table-sm">').toggle(!folded[fk]).append($t));
		// 장의 빈 곳에 놓으면 그 장 맨 끝으로
		if (!lock) $c.on('dragover', function(e) { if (drag && drag.p === p) { e.preventDefault(); } }).on('drop', function(e) { e.preventDefault(); dropTo(p, g, g.length); });
		return $c;
	}

	// ── 홈택스 일괄발급 엑셀: 보이는 미발급 계산서 중 체크한 장 → 확인 → 내려받기 → 발급 완료 표시를 묻는다 ──
	function hometax() {
		var keys = [], unsaved = [];
		invKeys().forEach(function(p) {
			inv[p].forEach(function(g) {
				if (issued(g) || invOff.todo || pickOff[g[0].KEY]) return;
				if (g.some(function(l) { return !has(l); })) { if (unsaved.indexOf(pnm[p]) < 0) unsaved.push(pnm[p]); return; }
				g.forEach(function(l) { keys.push(l.KEY); });
			});
		});
		if (unsaved.length) { bootbox.alert($('<div>').text('묶음을 저장하지 않은 거래처가 있습니다: ' + unsaved.join(', ') + '. 「저장」을 누른 뒤 다시 내려받아 주세요.').html()); return; }
		if (!keys.length) { toast('넣을 미발급 계산서가 없습니다'); return; }
		var data = $.param({ YM: ymNow(), KEY: keys }, true);
		hrPost('/admin/trade/sale/hometaxCheckData.do', data, function(res) {
			var r = res.result, $m = $('<div>');
			$m.append($('<p>').text(dpYmLabel(ymNow()) + ' 계산서 ' + r.count + '장을 홈택스 일괄발급 엑셀로 내려받습니다. 작성일자 ' + r.writeDt + ' · 청구'));
			if (r.skipped.length) $m.append($('<p class="text-danger mb-1">').text('빠지는 장 ' + r.skipped.length + '개'), $('<ul class="small text-danger">').append(r.skipped.map(function(s) { return $('<li>').text(s); })));
			if (!r.count) { bootbox.alert($m.html()); return; }
			bootbox.confirm({ title: '홈택스 일괄발급 엑셀', message: $m.html(), callback: function(ok) { if (ok) downloadHometax(data, r); } });
		});
	}

	function downloadHometax(data, r) {
		fetch('/admin/trade/sale/hometax.do', { method: 'POST', body: new URLSearchParams(data), credentials: 'same-origin' }).then(function(res) {
			// 로그인이 풀리면 로그인 화면(HTML)이 오므로 엑셀인지 확인한다
			if (!res.ok || (res.headers.get('Content-Type') || '').indexOf('excel') < 0 && (res.headers.get('Content-Type') || '').indexOf('spreadsheet') < 0) throw new Error();
			var m = /filename\*=UTF-8''([^;]+)/.exec(res.headers.get('Content-Disposition') || '');
			return res.blob().then(function(b) { return { blob: b, name: m ? decodeURIComponent(m[1]) : '세금계산서_일괄발급.xls' }; });
		}).then(function(f) {
			var a = document.createElement('a');
			a.href = URL.createObjectURL(f.blob);
			a.download = f.name;
			document.body.appendChild(a);
			a.click();
			setTimeout(function() { URL.revokeObjectURL(a.href); a.remove(); }, 1000);
			bootbox.confirm('홈택스에 올려 발급했으면, 방금 내려받은 ' + r.count + '장을 발급 완료로 표시할까요? (잘못 표시하면 계산서의 ⋯ 에서 취소할 수 있습니다)', function(ok) {
				if (ok) hrPost(BASE + 'issueData.do', $.param({ YM: ymNow(), KEY: r.keys, ON: 'Y' }, true), function() { toast(r.count + '장을 발급 완료로 표시했습니다'); load(); });
			});
		}).catch(function() { bootbox.alert('엑셀을 만들지 못했습니다. 화면을 새로 고친 뒤 다시 해 주세요.'); });
	}

	// ── 홈택스빌: 설정·연결 확인 ──
	// 저장이든 연결 확인이든 운영으로 저장되기 전에 꼭 묻는다
	function htbAsk(go) {
		if ($('#HTB_ENV').val() === 'PROD') bootbox.confirm('운영으로 저장하면 이제부터 「발급」이 실제 국세청으로 나갑니다(건당 30원). 계속할까요?', function(ok) { if (ok) go(); });
		else go();
	}
	function saveHtb() {
		htbAsk(function() {
			hrPost('/admin/trade/sale/htbSaveData.do', { ID: $('#HTB_ID').val(), PASS: $('#HTB_PASS').val(), KEY: $('#HTB_KEY').val(), ENV: $('#HTB_ENV').val() }, function() {
				$('#HTB_PASS, #HTB_KEY').val('');
				toast('홈택스빌 연동 정보를 저장했습니다');
				$('#invConfModal').modal('hide');
				openInvConf();
			});
		});
	}
	// 입력한 값을 먼저 저장하고 그 값으로 확인(저장 안 하고 누르면 헷갈림)
	function testHtb() {
		htbAsk(function() {
			$('#htbMsg').text('저장하고 확인 중…');
			var fail = function() { $('#htbMsg').text(''); };
			hrPost('/admin/trade/sale/htbSaveData.do', { ID: $('#HTB_ID').val(), PASS: $('#HTB_PASS').val(), KEY: $('#HTB_KEY').val(), ENV: $('#HTB_ENV').val() }, function() {
				if ($('#HTB_PASS').val()) $('#HTB_PASS').val('').attr('placeholder', '저장됨(바꿀 때만 입력)');
				if ($('#HTB_KEY').val()) $('#HTB_KEY').val('').attr('placeholder', '저장됨(바꿀 때만 입력)');
				hrPost('/admin/trade/sale/htbTestData.do', {}, function(res) { $('#htbMsg').text(res.result); }, fail);
			}, fail);
		});
	}

	// ── 홈택스빌: 장마다 미리보기 → 발급. 결과는 5분마다 서버가 조회하고, 화면은 불러올 때 꼬리표로 ──
	// 상태 코드: [꼬리표 색, 이름, 풀이]
	var HTB_ST = { WAIT: ['wait', '접수 확인 중', '홈택스빌 응답을 받지 못해 접수됐는지 확인하고 있어요. 다시 보내지 마세요.'], SENT: ['wait', '접수됨', '홈택스빌이 받았어요. 상태는 곧 확인돼요.'],
		'01': ['wait', '작성만 됨', '홈택스빌에 저장만 되고 아직 보내지 않았어요.'], '10': ['wait', '전송대기', '홈택스빌이 받았고, 국세청에는 아직 보내지 않았어요.'],
		'03': ['wait', '국세청 전송 중', '국세청으로 보내는 중이에요.'], '04': ['wait', '결과 대기', '국세청에 보냈고 결과를 기다리고 있어요.'],
		'05': ['wait', '재전송 예정', '보내기 전에 오류가 나서 홈택스빌이 다시 처리해요.'], '06': ['wait', '재전송 예정', '국세청으로 보내다 오류가 나서 홈택스빌이 다시 보내요.'],
		'08': ['ok', '발급완료', '국세청이 정상으로 받았어요.'], '09': ['warn', '발급실패', '국세청이 받지 않았어요. 사유를 고친 뒤 다시 발급하세요.'],
		'99': ['warn', '인증서 오류', '홈택스빌에 등록한 인증서를 확인한 뒤 다시 발급하세요.'], REJ: ['warn', '접수 안 됨', '홈택스빌이 받지 않아 발급되지 않았어요.'] };
	function htbSt(h) { return HTB_ST[h.STATUS_CD] || ['wait', h.STATUS_CD, '']; }
	var htbByKey = { PROD: {}, TEST: {} };
	function htbOf(g, env) { return htbByKey[env || 'PROD'][g[0].KEY]; }
	function htbFailed(h) { return h && ['09', '99', 'REJ'].indexOf(h.STATUS_CD) >= 0; }
	// 수정발급으로 나간 장의 이름
	function modName(h) { return h.MOD_CD === '04' ? '계약해제 취소' : h.MOD_CD ? (+h.SUPPLY_AMT < 0 ? '수정 취소분' : '수정발급') : ''; }
	function htbPill(h) {
		var st = htbSt(h);
		return $('<span class="dp-pill">').addClass(h.ENV_CD === 'TEST' ? 'off' : st[0]).attr('title', st[2] + ' · ' + h.REQ_DT + ' 보냄').text((h.ENV_CD === 'TEST' ? '🧪 테스트 ' : '') + (modName(h) ? modName(h) + ' · ' : '') + st[1] + (h.ISSUE_ID ? ' · 승인번호 ' + h.ISSUE_ID : '') + (htbFailed(h) && h.MSG ? ' · ' + h.MSG : ''));
	}

	function ivEsc(v) { return $('<div>').text(v == null ? '' : String(v)).html(); }
	// 홈택스 계산서와 같은 표(미리보기와 발급 내역이 같이 쓴다). v.no·mail·wd·purpose 는 HTML, 나머지는 값
	var MOD_NM = { '01': '기재사항 착오정정', '04': '계약의 해제' };
	function ivDoc(v) {
		var esc = ivEsc, S = v.S, P = v.P;
		var biz = function(n) { return esc(n).replace(/^(\d{3})(\d{2})(\d{5})$/, '$1-$2-$3'); };
		var party = function(cls, name, no, nm, ceo, addr, type, item, mail) {
			return '<table class="iv ' + cls + '"><colgroup><col style="width:26px"><col style="width:74px"><col><col style="width:58px"><col style="width:32%"></colgroup>'
				+ '<tr><th rowspan="5" class="side">' + name.split('').join('<br>') + '</th><th>등록번호</th><td>' + biz(no) + '</td><th>종사업장</th><td></td></tr>'
				+ '<tr><th>상호<br>(법인명)</th><td>' + esc(nm) + '</td><th>성명</th><td>' + esc(ceo) + '</td></tr>'
				+ '<tr><th>주소</th><td colspan="3">' + esc(addr) + '</td></tr>'
				+ '<tr><th>업태</th><td>' + esc(type) + '</td><th>종목</th><td>' + esc(item) + '</td></tr>'
				+ '<tr><th>이메일</th><td colspan="3">' + mail + '</td></tr></table>';
		};
		var rows = v.ITEMS.map(function(it) {
			var ymd = it.YMD || '';
			return '<tr><td class="c iv-m">' + esc(ymd.slice(4, 6)) + '</td><td class="c iv-d">' + esc(ymd.slice(6, 8)) + '</td><td>' + esc(it.ITEM_NM) + '</td><td class="c">' + esc(it.PERIOD) + '</td><td class="r">' + esc(it.QTY) + '</td><td class="r">' + esc(it.PRICE) + '</td><td class="r">' + dpWon(it.AMT) + '</td><td class="r">' + dpWon(it.TAX) + '</td><td></td></tr>';
		});
		while (rows.length < 4) rows.push('<tr>' + '<td>&nbsp;</td>'.repeat(9) + '</tr>');
		return '<div class="table-responsive" style="max-height:none"><div class="iv-doc">'
			+ '<table class="iv red"><colgroup><col><col style="width:110px"><col style="width:36%"></colgroup><tr><td class="iv-title">' + (v.MOD_CD ? '수 정 ' : '') + '전 자 세 금 계 산 서</td><th>승인번호</th><td class="c">' + v.no + '</td></tr></table>'
			+ '<div class="iv-two">' + party('red', '공급자', S.BIZ_NO, S.NM, S.CEO, S.ADDR, S.TYPE, S.ITEM, esc(S.EMAIL))
			+ party('blue', '공급받는자', P.BIZ_NO, P.PARTNER_NM, P.CEO_NM, P.ADDR, P.BIZ_TYPE, P.BIZ_ITEM, v.mail) + '</div>'
			+ '<table class="iv blue"><colgroup><col style="width:150px"><col style="width:19%"><col style="width:19%"><col><col></colgroup><tr><th>작성일자</th><th>공급가액</th><th>세액</th><th>수정사유</th><th>비고</th></tr>'
			+ '<tr><td class="c">' + v.wd + '</td><td class="r">' + dpWon(v.SUPPLY) + '</td><td class="r">' + dpWon(v.TAX) + '</td><td class="c">' + esc(MOD_NM[v.MOD_CD] || '') + '</td><td>' + esc(v.NOTE) + '</td></tr></table>'
			+ '<table class="iv blue"><colgroup><col style="width:34px"><col style="width:34px"><col><col style="width:100px"><col style="width:44px"><col style="width:70px"><col style="width:110px"><col style="width:100px"><col style="width:70px"></colgroup>'
			+ '<tr><th>월</th><th>일</th><th>품목</th><th>규격</th><th>수량</th><th>단가</th><th>공급가액</th><th>세액</th><th>비고</th></tr>' + rows.join('') + '</table>'
			+ '<table class="iv blue"><colgroup><col span="5" style="width:15%"><col></colgroup><tr><th>합계금액</th><th>현금</th><th>수표</th><th>어음</th><th>외상미수금</th>'
			+ '<td rowspan="2" class="c">이 금액을 ' + v.purpose + ' 함</td></tr>'
			+ '<tr><td class="r"><b>' + dpWon(v.TOTAL) + '</b></td><td class="r iv-cash">' + (+v.CASH ? dpWon(v.CASH) : '&nbsp;') + '</td><td></td><td></td><td class="r iv-due">' + (+v.DUE ? dpWon(v.DUE) : '') + '</td></tr></table></div></div>';
	}
	function htbPreview(p, g) {
		var keys = g.map(function(l) { return l.KEY; });
		hrPost('/admin/trade/sale/htbPreviewData.do', $.param({ YM: ymNow(), KEY: keys }, true), function(res) {
			var r = res.result, S = r.SUPPLIER, P = r.PARTNER || {}, prod = r.ENV === 'PROD';
			var esc = ivEsc;
			var block = r.CHECKS.some(function(c) { return c.BLOCK && !c.OK; });
			var bad = r.CHECKS.filter(function(c) { return !c.OK; });
			// 보내는 값 그대로 보이고, 이메일·작성일자·영수/청구만 그 자리에서 고친다
			var mon = +ymNow().slice(5, 7) + '월', lock = !r.CLOSED ? '마감 전' : !prod ? '테스트 설정' : '';
			var h = (!lock ? '' : '<div class="alert alert-danger py-2 mb-2" role="status"><b style="font-size:16px">🔒 ' + (r.CLOSED ? '발급 설정이 「테스트」라 발급할 수 없습니다' : mon + ' 투입현황 마감 전이라 발급할 수 없습니다') + '</b><div class="small">'
				+ (r.CLOSED ? '' : '투입현황에서 ' + mon + '을 마감한 뒤 발급해 주세요. ') + (prod ? '' : '⚙ 발급 설정에서 환경을 운영으로 바꿔야 해요. 지금은 「테스트 발급」만 할 수 있어요.') + '</div></div>')
				+ '<div id="htbNoMail" class="alert alert-danger py-2 mb-2 d-none" role="status"><b style="font-size:16px"></b><div class="small">아래 공급받는자의 이메일 칸에 받을 주소를 넣으면 바로 풀려요.</div></div>'
				+ ivDoc({ no: '<span class="text-muted">발급 후 표시</span>', S: S, P: $.extend({ PARTNER_NM: r.PARTNER_NM }, P), SUPPLY: r.SUPPLY, TAX: r.TAX, TOTAL: r.SUPPLY + r.TAX,
				ITEMS: r.ITEMS.map(function(it) { return $.extend({ QTY: r.QTY, PRICE: r.PRICE }, it); }),
				mail: '<input id="htbMail" class="form-control form-control-sm" maxlength="40" aria-label="세금계산서 이메일" placeholder="세금계산서 이메일" value="' + esc(P.TAX_EMAIL).replace(/"/g, '&quot;') + '">'
					+ '<label class="mb-0 small"><input type="checkbox" id="htbSaveMail" checked> 거래처에도 저장</label>',
				wd: '<input type="date" id="htbWd" class="form-control form-control-sm" aria-label="작성일자" value="' + r.WRITE_DT + '" max="' + r.TODAY + '">',
				purpose: '<select id="htbPurpose" class="form-control form-control-sm d-inline-block" style="width:auto" aria-label="영수/청구"><option value="02">청구</option><option value="01">영수</option></select>' })
				+ (bad.length ? '<ul class="list-unstyled mt-2 mb-0">' + bad.map(function(c) { return '<li class="' + (c.BLOCK ? 'text-danger font-weight-bold' : 'text-warning') + '">' + (c.BLOCK ? '❌ ' : '⚠ ') + esc(c.TEXT) + '</li>'; }).join('') + '</ul>'
					: '<div class="text-success small mt-2 htb-pass">✅ 발급 전 점검 ' + r.CHECKS.length + '가지를 모두 통과했습니다</div>');
			var send = function() {
				if (block) { bootbox.alert('❌ 항목을 먼저 해결해 주세요.'); return false; }
				var data = { YM: ymNow(), KEY: keys, WRITE_DT: $('#htbWd').val(), PURPOSE: $('#htbPurpose').val(), EMAIL: $('#htbMail').val(), SAVE_EMAIL: $('#htbSaveMail').prop('checked') ? 'Y' : 'N', ENV: r.ENV };
				bootbox.confirm((prod ? '국세청에 실제로 발급합니다. 발급한 계산서는 지울 수 없습니다(고치려면 수정발행). ' : '테스트로 보냅니다. ') + '보낼까요?', function(ok) {
					if (!ok) return;
					// 답이 올 때까지 두 번 누르지 못하게
					var $btn = d.find('.modal-footer .btn-success, .modal-footer .btn-danger').filter(':enabled').prop('disabled', true).text('보내는 중…');
						$('#htbMail').prop('disabled', true);
					hrPost('/admin/trade/sale/htbIssueData.do', $.param(data, true), function(res) {
						d.modal('hide');
						load();
						if (res.result.STATUS_CD === 'WAIT') bootbox.alert('홈택스빌 응답이 늦어 접수됐는지 확인하고 있습니다. 다시 보내지 말고 「🧾 발급 내역」에서 결과를 확인해 주세요. 15분 안에 접수 여부가 표시됩니다.');
						else toast('보냈습니다. 결과는 몇 분 안에 꼬리표로 보입니다');
					}, function() { $btn.text('테스트 발급'); $('#htbMail').prop('disabled', false); mailSync(); load(); });
				});
				return false;
			};
			var d = bootbox.dialog({ title: esc(pnm[p]) + ' · 계산서 ' + r.INV_NO + ' 미리보기', message: h, size: 'xl', buttons: {
				cancel: { label: '취소', className: 'btn-outline-secondary' },
				test: { label: '테스트 발급', className: 'btn-success', callback: send },
				ok: { label: '발급', className: 'btn-danger', callback: send } } });
			// 이메일이 없거나 틀리면 운영·테스트 모두 잠그고, 고치면 바로 푼다
			var $test = d.find('.modal-footer .btn-success'), $ok = d.find('.modal-footer').find('.btn-secondary, .btn-danger');
			var mailSync = function() {
				var v = $.trim($('#htbMail').val()), no = !v ? '이메일 없음' : /^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(v) ? '' : '이메일 확인', why = lock || no;
				$('#htbNoMail').toggleClass('d-none', !no).find('b').text('🔒 공급받는자 ' + (v ? '이메일 형식이 맞지 않아' : '이메일이 없어') + ' 발급할 수 없습니다');
				$('#htbMail').css('border-color', no ? '#c62828' : '');
				d.find('.htb-pass').toggleClass('d-none', !!no);
				$test.prop('disabled', prod || !!no);
				$ok.prop('disabled', !!why).text(why ? '🔒 발급 불가 · ' + why : '발급').toggleClass('btn-secondary', !!why).toggleClass('btn-danger', !why).css('cursor', why ? 'not-allowed' : '');
			};
			d.on('input change', '#htbMail', mailSync);
			mailSync();
			var sync = function() {
				var dt = ($('#htbWd').val() || '').split('-'), due = $('#htbPurpose').val() === '02', t = dpWon(r.SUPPLY + r.TAX);
				d.find('.iv-m').text(dt[1] || ''); d.find('.iv-d').text(dt[2] || '');
				d.find('.iv-due').text(due ? t : ''); d.find('.iv-cash').text(due ? '' : t);
			};
			d.on('change', '#htbWd, #htbPurpose', sync);
			sync();
		});
	}

	// ── 홈택스빌 발급 내역: 작성일자 달마다. 열거나 달을 옮기면 저장된 기록을 먼저 보이고, 홈택스빌에 지금 상태를 물어 다시 그린다 ──
	var IL_GROUP = { DONE: '발급완료', WAIT: '진행 중', FAIL: '실패' }, ilShown = { DONE: true, WAIT: true, FAIL: true }, ilRows = [], ilEnv = 'PROD';
	function ilGroup(h) { return h.STATUS_CD === '08' ? 'DONE' : htbFailed(h) ? 'FAIL' : 'WAIT'; }
	function openIssueList() {
		ilEnv = 'PROD'; // 열 때마다 운영 탭부터(12/24 사용자)
		var dlg = bootbox.dialog({ title: '🧾 홈택스빌 발급 내역', size: 'xl', message:
			'<div class="d-flex flex-wrap align-items-center mb-2" style="gap:6px"><span class="small font-weight-bold">작성일자</span>'
			+ '<button type="button" class="btn btn-sm btn-outline-secondary il-mv" data-n="-1" aria-label="이전 달">&#9664;</button>'
			+ '<input type="month" id="ilYm" data-flag class="form-control form-control-sm" style="width:auto" aria-label="작성일자 달" value="' + ymNow() + '">'
			+ '<button type="button" class="btn btn-sm btn-outline-secondary il-mv" data-n="1" aria-label="다음 달">&#9654;</button>'
			+ '<button type="button" class="btn btn-sm btn-outline-secondary" id="ilRefresh">↻ 상태 다시 확인</button><span class="small text-muted" id="ilChk" role="status"></span>'
			+ '<span class="small text-muted ml-auto" id="ilSum"></span></div>'
			+ '<ul class="nav nav-tabs mb-2" id="ilTabs" role="tablist"></ul><div id="ilChips" class="mb-2"></div><div class="table-responsive" style="max-height:60vh"><table class="table table-sm table-hover mb-0 text-nowrap"><thead class="table-light"><tr>'
			+ '<th>보낸 때</th><th>작성일자</th><th>거래처</th><th class="text-right">품목</th><th class="text-right">합계</th><th>상태</th><th>승인번호</th><th>보낸 사람</th></tr></thead><tbody id="ilBody"></tbody></table></div>'
			+ '<div class="small text-muted mt-1">줄을 누르면 홈택스빌에 저장된 계산서가 열려요.</div>',
			buttons: { close: { label: '닫기', className: 'btn-outline-secondary' } } });
		var seq = 0, list = function(n, next) {
			var ym = $('#ilYm').val();
			hrPost('/admin/trade/sale/htbIssueListData.do', { FROM: ym + '-01', TO: ym + '-' + new Date(+ym.slice(0, 4), +ym.slice(5, 7), 0).getDate() }, function(res) {
				if (n !== seq) return; // 그 사이 달을 옮겼으면 버린다
				ilRows = res.result; drawIssueList(); if (next) next();
			});
		};
		var open = function() {
			var n = ++seq, ym = $('#ilYm').val(), say = function(t) { if (n === seq) $('#ilChk').text(t); };
			if (!ym) return;
			say('');
			list(n, function() {
				if (!ilRows.some(function(h) { return ilGroup(h) === 'WAIT'; })) return;
				say('홈택스빌에서 상태 확인 중…');
				hrPost('/admin/trade/sale/htbRefreshData.do', { YM: ym }, function() { say('방금 확인했어요'); list(n); }, function() { say('상태를 확인하지 못했어요. 마지막으로 확인한 상태예요'); });
			});
		};
		dlg.on('shown.bs.modal', function(e) { if (e.target === dlg[0]) open(); });
		dlg.on('change', '#ilYm', open).on('click', '#ilRefresh', open);
		dlg.on('click', '.il-mv', function() {
			var v = $('#ilYm').val() || ymNow(), d = new Date(+v.slice(0, 4), +v.slice(5, 7) - 1 + +$(this).data('n'), 1);
			$('#ilYm').val(d.getFullYear() + '-' + ('0' + (d.getMonth() + 1)).slice(-2));
			open();
		});
	}
	// 홈택스빌에 저장된(또는 보낼) 내용으로 계산서를 그린다
	function ivStored(D, no, mail, wd) {
		return ivDoc({ no: no, S: D.SUPPLIER, P: D.PARTNER, SUPPLY: D.SUPPLY, TAX: D.TAX, TOTAL: D.TOTAL, CASH: D.CASH, DUE: D.DUE, mail: mail, MOD_CD: D.MOD_CD, NOTE: D.NOTE,
			wd: wd || ivEsc(D.WRITE_DT.replace(/^(\d{4})(\d{2})(\d{2})$/, '$1-$2-$3')), purpose: D.PURPOSE === '01' ? '<b>영수</b>' : '<b>청구</b>',
			ITEMS: D.ITEMS.map(function(it) { return $.extend({}, it, { QTY: it.QTY === '' ? '' : +it.QTY }); }) });
	}
	// 한 장: 홈택스빌에 저장된 그대로
	function openIssueDoc(id) {
		hrPost('/admin/trade/sale/htbIssueDetailData.do', { MUNSEO_ID: id }, function(res) {
			var h = res.result.REC, D = res.result.DOC, st = htbSt(h), esc = ivEsc;
			ilRows = ilRows.map(function(x) { return x.MUNSEO_ID === id ? h : x; });
			if ($('#ilBody').length) drawIssueList();
			var info = '<div class="mb-2"><span class="dp-pill ' + st[0] + '">' + esc(st[1]) + '</span> ' + esc(st[2]) + (htbFailed(h) && h.MSG ? '<div class="text-danger">사유: ' + esc(h.MSG) + '</div>' : '')
				+ '<div class="small text-muted mt-1">보낸 때 ' + esc(h.REQ_DT) + ' (' + esc(h.REQ_NM) + ') · 국세청 전송 ' + (D && D.SEND_DT ? esc(D.SEND_DT.slice(0, 16)) : '아직 없음') + (h.CHK_DT ? ' · 상태 확인 ' + esc(h.CHK_DT) : '') + '</div>'
				+ (D && (+D.SUPPLY !== +h.SUPPLY_AMT || +D.TAX !== +h.TAX_AMT) ? '<div class="text-danger font-weight-bold">⚠ 우리가 보낸 금액(공급가액 ' + dpWon(h.SUPPLY_AMT) + ' · 세액 ' + dpWon(h.TAX_AMT) + ')과 다릅니다. 홈택스빌에 확인해 주세요.</div>' : '') + '</div>';
			// 수정발급: 승인까지 끝난 장만. 착오정정에서 한쪽이 실패했으면 그쪽만 이어서 보낸다
			var am = res.result.AMENDS, part = am.length === 1 && am[0].MOD_CD === '01', btns = { close: { label: '닫기', className: 'btn-outline-secondary' } };
			if (am.length) info += '<div class="alert alert-' + (part ? 'danger' : 'secondary') + ' py-2 mb-2">' + (part ? '⚠ 수정발급이 한쪽만 나갔습니다. 「이어서 보내기」로 나머지를 보내 주세요.' : '이 계산서는 수정발급했습니다.')
				+ am.map(function(c) { return '<div class="small">' + esc(modName(c) + ' ' + dpWon(c.SUPPLY_AMT) + ' · ' + htbSt(c)[1] + (c.ISSUE_ID ? ' · 승인번호 ' + c.ISSUE_ID : '')) + '</div>'; }).join('') + '</div>';
			if (D && h.STATUS_CD === '08' && h.ISSUE_ID && +h.SUPPLY_AMT > 0 && (!am.length || part)) btns = { amend: { label: part ? '✎ 이어서 보내기' : '✎ 수정발급', className: 'btn-warning', callback: function() { openAmend(id, '01', part); } }, close: btns.close };
			bootbox.dialog({ title: (h.ENV_CD === 'TEST' ? '🧪 테스트 · ' : '') + (modName(h) ? '✎ ' + modName(h) + ' · ' : '') + esc(h.PARTNER_NM || '(삭제된 거래처)') + ' · 계산서 ' + h.INV_NO, size: 'xl', message: info + (D ? ivStored(D, esc(h.ISSUE_ID || '아직 없음'), esc(D.PARTNER.TAX_EMAIL)) : '<div class="text-muted py-4 text-center">홈택스빌에 저장된 계산서가 없습니다.</div>'),
				buttons: btns });
		});
	}
	// 수정발급: 보낼 장(취소분·새 계산서)을 그대로 보이고, 이메일과 계약 해제일만 고친다
	function openAmend(id, code, part) {
		hrPost('/admin/trade/sale/htbAmendPreviewData.do', { MUNSEO_ID: id, MOD_CD: code }, function(res) {
			var r = res.result, h = r.REC, esc = ivEsc, two = r.DOCS.length > 1;
			var NM = { N: '취소분(마이너스) — 당초 계산서를 없던 것으로 합니다', R: '새 계산서 — 지금 저장된 업체 정보로 나갑니다' };
			var msg = '<div id="amNo" class="alert alert-danger py-2 mb-2 d-none" role="status"></div><div class="d-flex flex-wrap align-items-end mb-2" style="gap:12px">'
				+ '<div><label for="amCode" class="mb-0 small font-weight-bold">수정 사유</label><select id="amCode" class="form-control form-control-sm"' + (part ? ' disabled' : '') + '><option value="01">기재사항 착오정정 (취소분 + 새 계산서)</option><option value="04">계약의 해제 (취소분만)</option></select></div>'
				+ (code === '04' ? '<div><label for="amWd" class="mb-0 small font-weight-bold">계약 해제일</label><input type="date" id="amWd" class="form-control form-control-sm" value="' + r.WRITE_DT + '" min="' + r.FIRST_DT + '" max="' + r.TODAY + '"></div>' : '')
				+ '<div style="flex:1;min-width:220px"><label for="amMail" class="mb-0 small font-weight-bold">받는 이메일</label><input id="amMail" class="form-control form-control-sm" maxlength="40" value="' + esc(r.EMAIL).replace(/"/g, '&quot;') + '"></div>'
				+ '<label class="mb-1 small"><input type="checkbox" id="amSave" checked> 거래처에도 저장</label></div>'
				+ '<div class="small text-muted mb-2">당초 승인번호 ' + esc(h.ISSUE_ID) + ' · 작성일자 ' + esc(r.FIRST_DT) + '. ' + (code === '01' ? '금액·품목은 당초와 같게 나갑니다. 이메일·상호·주소 같은 업체 정보를 고칠 때 쓰세요.' : '취소가 국세청까지 끝나면 이 장의 잠금이 풀려 품목을 다시 묶어 발급할 수 있습니다.') + '</div>'
				+ r.WARN.map(function(c) { return '<div class="text-warning">⚠ ' + esc(c.TEXT) + '</div>'; }).join('')
				+ r.DOCS.map(function(D, i) { return '<h6 class="mt-3 font-weight-bold">' + (two ? '①②'.charAt(i) + ' ' : '') + NM[D.KIND] + '</h6>' + ivStored(D, '<span class="text-muted">발급 후 표시</span>', '<span class="am-mail"></span>', '<span class="am-wd"></span>'); }).join('');
			var d = bootbox.dialog({ title: '✎ 수정발급 · ' + esc(h.PARTNER_NM || '') + ' · 계산서 ' + h.INV_NO, size: 'xl', message: msg, buttons: {
				cancel: { label: '취소', className: 'btn-outline-secondary' },
				ok: { label: '수정발급', className: 'btn-danger', callback: function() {
					var data = { MUNSEO_ID: id, MOD_CD: code, EMAIL: $('#amMail').val(), WRITE_DT: $('#amWd').val() || '', SAVE_EMAIL: $('#amSave').prop('checked') ? 'Y' : 'N', ENV: h.ENV_CD };
					bootbox.confirm((h.ENV_CD === 'TEST' ? '테스트로 ' : '국세청에 실제로 ') + r.DOCS.length + '장을 보냅니다(' + (two ? '취소분과 새 계산서' : r.DOCS[0].KIND === 'N' ? '취소분' : '새 계산서') + '). 보낸 계산서는 지울 수 없습니다. 보낼까요?', function(ok) {
						if (!ok) return;
						var $in = d.find('.modal-footer .btn-danger, #amCode, #amMail, #amWd').prop('disabled', true);
						hrPost('/admin/trade/sale/htbAmendData.do', data, function(res) {
							d.modal('hide');
							if ($('#ilBody').length) $('#ilRefresh').click();
							load();
							if (res.result.STATUS_CD === 'SENT') toast('수정발급을 보냈습니다. 결과는 몇 분 안에 발급 내역에 보입니다');
							else bootbox.alert(ivEsc(res.result.STATUS_CD === 'WAIT' ? '홈택스빌 응답이 늦어 접수됐는지 확인하고 있습니다. 15분 안에 「발급 내역」에서 결과를 보고, 빠진 장이 있으면 당초 계산서에서 이어서 보내 주세요.'
								: '취소분은 나갔지만 새 계산서는 나가지 않았습니다. ' + res.result.MSG + ' 당초 계산서를 열어 「이어서 보내기」를 눌러 주세요.'));
						}, function() { $in.prop('disabled', false); if (part) $('#amCode').prop('disabled', true); sync(); if ($('#ilBody').length) $('#ilRefresh').click(); });
					});
					return false;
				} } } });
			var sync = function() {
				var m = $.trim($('#amMail').val()), wd = $('#amWd').length ? $('#amWd').val() : r.WRITE_DT, p = (wd || '').split('-');
				var no = !m ? '받는 이메일이 없어' : !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(m) ? '이메일 형식이 맞지 않아' : !wd ? '계약 해제일이 없어' : '';
				$('#amNo').toggleClass('d-none', !no).text('🔒 ' + no + ' 수정발급할 수 없습니다');
				d.find('.am-mail').text(m); d.find('.am-wd').text(wd); d.find('.iv-m').text(p[1] || ''); d.find('.iv-d').text(p[2] || '');
				d.find('.modal-footer .btn-danger').prop('disabled', !!no);
			};
			$('#amCode').val(code).on('change', function() { var c = this.value; d.one('hidden.bs.modal', function() { openAmend(id, c, false); }).modal('hide'); });
			d.on('input change', '#amMail, #amWd', sync);
			sync();
		});
	}
	function drawIssueList() {
		// 운영·테스트 탭
		var envN = { PROD: 0, TEST: 0 };
		ilRows.forEach(function(h) { envN[h.ENV_CD] = (envN[h.ENV_CD] || 0) + 1; });
		var $tabs = $('#ilTabs').empty();
		[['PROD', '운영'], ['TEST', '🧪 테스트']].forEach(function(t) {
			$tabs.append($('<li class="nav-item">').append($('<a href="#" class="nav-link" role="tab">').toggleClass('active', ilEnv === t[0]).attr('aria-selected', ilEnv === t[0])
				.append(t[1] + ' ', $('<span class="badge badge-light">').text(envN[t[0]] || 0)).on('click', function(e) { e.preventDefault(); ilEnv = t[0]; drawIssueList(); })));
		});
		var rows = ilRows.filter(function(h) { return h.ENV_CD === ilEnv; }), n = {};
		rows.forEach(function(h) { var g = ilGroup(h); n[g] = (n[g] || 0) + 1; });
		boChips('#ilChips', Object.keys(IL_GROUP).map(function(k) { return { k: k, name: IL_GROUP[k], n: n[k] || 0 }; }), ilShown, drawIssueList);
		$('#ilChips :input').attr('data-flag', ''); // 거르기만 하는 칩이라 닫을 때 묻지 않게
		var list = rows.filter(function(h) { return ilShown[ilGroup(h)]; }), $b = $('#ilBody').empty(), sup = 0, tax = 0;
		if (!list.length) $b.append('<tr><td colspan="8" class="text-center text-muted py-4">보낸 계산서가 없습니다.</td></tr>');
		list.forEach(function(h) {
			sup += +h.SUPPLY_AMT; tax += +h.TAX_AMT;
			var st = htbSt(h), nm = (h.PARTNER_NM || '(삭제된 거래처)') + ' · 계산서 ' + h.INV_NO;
			$b.append($('<tr style="cursor:pointer">').on('click', function() { openIssueDoc(h.MUNSEO_ID); }).append($('<td>').text(h.REQ_DT), $('<td>').text(h.WRITE_DT),
				$('<td>').append($('<button type="button" class="btn btn-sm btn-link p-0">').text(nm).attr('title', h.YM + ' 계산서 열기'), modName(h) ? $('<span class="dp-pill off ml-1">').text('✎ ' + modName(h)) : '', h.AMEND_CD ? $('<span class="dp-pill off ml-1">').text(h.AMEND_CD === '04' ? '해제됨' : '수정발급됨') : ''),
				$('<td class="text-right">').text(h.ITEM_CNT + '줄'), $('<td class="text-right font-weight-bold">').text(dpWon(+h.SUPPLY_AMT + +h.TAX_AMT)).attr('title', '공급가액 ' + dpWon(h.SUPPLY_AMT) + ' · 세액 ' + dpWon(h.TAX_AMT)),
				$('<td>').append($('<span class="dp-pill">').addClass(st[0]).text(st[1]).attr('title', st[2]), htbFailed(h) && h.MSG ? $('<div class="small text-danger text-truncate" style="max-width:260px">').text(h.MSG).attr('title', h.MSG) : ''),
				$('<td>').text(h.ISSUE_ID || '—'), $('<td>').text(h.REQ_NM || '')));
		});
		$('#ilSum').text(list.length + '건 · 공급가액 ' + dpWon(sup) + ' · 세액 ' + dpWon(tax) + ' · 합계 ' + dpWon(sup + tax));
	}

	var SUP_KEYS = ['BIZ_NO', 'NM', 'CEO', 'ADDR', 'TYPE', 'ITEM', 'EMAIL'];
	function openInvConf() {
		hrPost('/admin/trade/sale/invoiceConfData.do', {}, function(res) {
			var r = res.result;
			SUP_KEYS.forEach(function(k) { $('#SUP_' + k).val(r.supplier[k] || ''); });
			$('#formNm').text(r.formNm);
			$('#formDt').text(r.formDt ? '· ' + r.formDt + ' 올림' : '');
			$('#formSummary').text(r.formSummary);
			$('#btnFormReset').toggle(!!r.formCustom);
			$('#invConfModal').modal('show');
			hrPost('/admin/trade/sale/htbConfData.do', {}, function(h) {
				var c = h.result;
				$('#HTB_ID').val(c.ID); $('#HTB_ENV').val(c.ENV); $('#HTB_PASS, #HTB_KEY').val('');
				$('#HTB_PASS').attr('placeholder', c.HAS_PASS ? '저장됨(바꿀 때만 입력)' : '홈택스빌 비밀번호');
				$('#HTB_KEY').attr('placeholder', c.HAS_KEY ? '저장됨(바꿀 때만 입력)' : '홈택스빌 인증키');
				$('#htbMsg').text('');
			});
		});
	}

	function saveSupplier() {
		var d = {};
		SUP_KEYS.forEach(function(k) { d[k] = $('#SUP_' + k).val(); });
		hrPost('/admin/trade/sale/supplierData.do', d, function() { toast('공급자 정보를 저장했습니다'); });
	}

	// 사업자등록증을 읽어 빈칸·기존 값을 채운다(저장은 「공급자 정보 저장」으로)
	function readLicense(input) {
		var f = input.files[0];
		input.value = '';
		if (!f) return;
		var fd = new FormData();
		fd.append('file', f);
		toast('사업자등록증을 읽는 중입니다');
		$.ajax({ url: '/admin/trade/sale/readLicenseData.do', type: 'POST', data: fd, processData: false, contentType: false }).done(function(res) {
			if (res.error) { bootbox.alert(res.error); return; }
			var v = res.result.fields || {}, map = { BIZ_NO: 'BIZ_NO', PARTNER_NM: 'NM', CEO_NM: 'CEO', ADDR: 'ADDR', BIZ_TYPE: 'TYPE', BIZ_ITEM: 'ITEM' }, n = 0;
			Object.keys(map).forEach(function(k) { if (v[k]) { $('#SUP_' + map[k]).val(v[k]); n++; } });
			if (res.result.warning) bootbox.alert(res.result.warning);
			else toast(n ? n + '칸을 채웠습니다. 확인 후 「공급자 정보 저장」을 눌러 주세요' : '읽은 칸이 없습니다. 직접 입력해 주세요');
		}).fail(function() { bootbox.alert('읽지 못했습니다.'); });
	}

	function uploadForm(input) {
		var f = input.files[0];
		input.value = '';
		if (!f) return;
		var fd = new FormData();
		fd.append('file', f);
		$.ajax({ url: '/admin/trade/sale/formData.do', type: 'POST', data: fd, processData: false, contentType: false }).done(function(res) {
			if (res.error) { bootbox.alert(res.error); return; }
			toast('새 양식을 등록했습니다: ' + res.result);
			$('#invConfModal').modal('hide');
			openInvConf();
		}).fail(function() { bootbox.alert('올리지 못했습니다.'); });
	}

	function resetForm() {
		bootbox.confirm('올린 양식을 지우고 기본 양식으로 되돌릴까요?', function(ok) {
			if (ok) hrPost('/admin/trade/sale/formResetData.do', {}, function() { toast('기본 양식으로 되돌렸습니다'); $('#invConfModal').modal('hide'); openInvConf(); });
		});
	}

	$('#pageTitle').text(INV_ONLY ? '세금계산서' : SALE ? '매출관리' : '매입관리');
	if (INV_ONLY) $('#btnAdd, #keyword').hide();
	$('#btnAddText').text(SALE ? '일반 건 등록' : '매입 건 등록');
	// 드라이브에는 그 달 전체(세금계산서 업체 탭으로 거른 것과 상관없이)
	$('#btnXlDrive').click(function() { if (ymNow()) xlDrive.open(xlDrive.specs[SALE ? 'sale' : 'buy'](ymNow())); });
	$('#btnExcel').toggle(true).click(function() { if (ymNow()) location.href = BASE + 'excel.do?YM=' + encodeURIComponent(ymNow()) + (INV_ONLY && $('#fPartner').val() ? '&P=' + encodeURIComponent($('#fPartner').val()) : ''); });
	$('#PARTNER_SQ').on('change', function() { var typed = this.value === '__new'; $('#PARTNER_NM').toggle(typed).prop('required', typed); if (typed) $('#PARTNER_NM').focus(); });
	try { if (localStorage.getItem('tradePerInv')) $('#perInv').val(localStorage.getItem('tradePerInv')); } catch (e) {}
	$('#perInv').on('change', function() { try { localStorage.setItem('tradePerInv', perInv()); } catch (e) {} });
	// 대기 건이 고정된 상단 메뉴줄 바로 아래 붙게 메뉴줄 높이를 넘긴다(팝업 안에선 메뉴줄 없음 → 0)
	var splitW = 50;
	try { splitW = Number(localStorage.getItem('tradeInvSplit')) || 50; } catch (e) {}
	setSplit(splitW);
	$('#invGrip').on('mousedown', function(e) {
		e.preventDefault();
		var r = document.getElementById('invSplit').getBoundingClientRect(), at = function(ev) { return (ev.clientX - r.left) / r.width * 100; };
		$(document).on('mousemove.trs', function(ev) { setSplit(at(ev)); }).on('mouseup.trs', function(ev) { $(document).off('.trs'); setSplit(at(ev), true); });
	}).on('keydown', function(e) {
		var d = e.key === 'ArrowLeft' ? -2 : e.key === 'ArrowRight' ? 2 : 0;
		if (d) { e.preventDefault(); setSplit(Number($(this).attr('aria-valuenow')) + d, true); }
	}).on('dblclick', function() { setSplit(50, true); });
	// 계산서는 지난달 것을 끊으므로 지난달부터 연다
	$('#ym').val(moment().subtract(1, 'months').format('YYYY-MM')).on('change', function() { if (ymNow()) load(); });
	$('#fPartner').on('change', draw);
	$('#keyword').on('input', draw);
	load();
	</script>
</body>
</html>
