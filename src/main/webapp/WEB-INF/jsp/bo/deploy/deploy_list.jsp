<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_head.jspf"%>
<style>
	#dpHead th, #dpBody td { white-space: nowrap; }
	#dpHead th[draggable] { cursor: grab; user-select: none; }
	#dpHead th.dragging { opacity: .4; }
	#dpHead th.drop-l { box-shadow: inset 3px 0 0 #0b6e8a; }
	#dpHead th.drop-r { box-shadow: inset -3px 0 0 #0b6e8a; }
	#dpHead th:focus { outline: 2px solid #16d5ff; outline-offset: -2px; }
	tr.dp-edit td { background: #fff8e3; padding: 4px; }
	tr.dp-edit td:last-child, #dpHead th:last-child { position: sticky; right: 0; background: #fff8e3; }
	#dpHead th:last-child { background: #fafbfc; }
	tr.dp-edit .form-control { height: 26px; padding: 0 4px; font-size: 12px; min-width: 84px; }
	tr.dp-edit input[type=date] { min-width: 125px; }
	tr.dp-edit .is-invalid { box-shadow: 0 0 0 2px #e2a5a5; }
	tr.dp-hist:hover td { background: #eef9fc; }
		tr.ctr-dup td { background: #f6f3fc; } tr.ctr-dup td[rowspan] { border-left: 3px solid #7b4bb7; vertical-align: middle; } tr.ctr-dup-next td { border-top: 1px dashed #d9cdef; }
		.ctr-dup-tag { display: inline-block; margin-top: 2px; font-size: 11px; font-weight: 700; color: #7b4bb7; background: #ece4f8; border-radius: 999px; padding: 0 8px; }
	.pl-changed { font-weight: 700; }
	.dp-gantt { min-width: 960px; }
	.dp-g-row { display: grid; grid-template-columns: 170px 1fr; border-bottom: 1px solid rgba(17,17,17,.06); align-items: center; min-height: 34px; }
	.dp-g-who { padding: 0 12px; display: flex; gap: 6px; align-items: center; }
	.dp-g-head { display: grid; grid-template-columns: repeat(12, 1fr); font-size: 11.5px; color: #444; font-weight: 700; }
	.dp-g-head span { padding: 6px 0 6px 5px; } .dp-g-head .now { color: #0b6e8a; }
	.dp-g-track { position: relative; height: 34px; background: repeating-linear-gradient(90deg, transparent 0, transparent calc(8.3333% - 1px), #eef1f4 calc(8.3333% - 1px), #eef1f4 8.3333%); }
	.dp-b { position: absolute; top: 7px; height: 20px; border-radius: 4px; background: #9fd8e8; color: #06323e; font-size: 11px; line-height: 20px; padding: 0 7px; overflow: hidden; white-space: nowrap; font-weight: 700; }
	.dp-b.soon { background: #f6d27c; color: #4f3800; } .dp-b.urgent { background: #eda3a3; color: #5a1010; } .dp-b.past { background: #d7dde2; color: #444; }
	.dp-b.open { background: linear-gradient(90deg, #9fd8e8 80%, rgba(159,216,232,.15)); }
	.dp-today { position: absolute; top: 0; bottom: 0; width: 2px; background: #0b6e8a; z-index: 2; }
	#views button.warn b { color: #7a5600; } #views button.bad b { color: #a32020; } /* 보기 탭 모양은 공통 .tab-main */
	.dp-prj { border: 1px solid #b9dbe6; background: #f3fbfd; color: #0b6e8a; border-radius: 10px; padding: 0 8px; font-size: 11.5px; font-weight: 700; }
	.dp-prj.zero { opacity: .45; }
	.prj-side .sc-stack { grid-template-columns: 1fr; }
	/* 프로젝트 이력: 왼쪽 요약 너비를 가운데 막대로 조절, ◀ 로 접기. 프로젝트명은 넓게 */
	.prj-wrap { display: flex; align-items: flex-start; gap: 0; }
	.prj-split { flex: 0 0 10px; align-self: stretch; cursor: col-resize; position: relative; margin: 0 4px; }
	.prj-split::before { content: ''; position: absolute; left: 4px; top: 0; bottom: 0; width: 2px; background: #e3e8ee; border-radius: 2px; }
	.prj-split:hover::before, .prj-split.on::before { background: #0b6e8a; width: 3px; }
	.prj-main .sc-nm { display: inline-block; min-width: 240px; max-width: 420px; font-size: 12.5px; }
	/* 투입 상세 프로젝트 이력은 얇게: 한 줄에 기간·일자·달 수를 나란히, 칸 여백 줄임 */
	.prj-main .sc-table td { padding: 3px 6px; line-height: 1.35; }
	.prj-main .sc-table .sc-yr td { padding: 2px 8px 2px 34px; font-size: 11.5px; }
	.prj-main .sc-per b { font-size: 12px; display: inline; } .prj-main .sc-per .sc-days, .prj-main .sc-per small { display: inline; margin-left: 6px; }
	.prj-main .sc-work > div, .prj-main .sc-work > small { display: inline; margin-right: 6px; }
	.prj-main .sc-pill { font-size: 10.5px; padding: 0 6px; line-height: 16px; }
	.prj-main .sc-rail::after { width: 8px; height: 8px; left: 9px; margin-top: -4px; }
	.prj-tog { border: 1px solid #ccd3db; background: #fff; border-radius: 6px; font-size: 12px; padding: 1px 8px; color: #44505c; margin-bottom: 6px; }
	@media (max-width: 767px) { .prj-wrap { flex-wrap: wrap; } .prj-split { display: none; } .prj-wrap > .prj-side { flex-basis: 100% !important; } }
	#dpInfo .modal-dialog.prj-wide { max-width: min(1400px, 96vw); }
	.dp-far { color: #7a5600; font-size: 11px; font-weight: 700; margin-left: 4px; }
	.dp-want { color: #0b6e8a; }
	/* 급여 칸 묶음(급여 권한만): 투입 칸과 구분되는 회색 바탕, 묶음 첫 칸 머리에 접기·펴기 */
	th.dp-pay-h { background: #eceef1 !important; color: #222; }
	td.dp-pay { background: #f7f8fa; }
	td.dp-pay.a { background: #eefaf8; } td.dp-pay.d { background: #fdf3ec; } td.dp-pay.p { background: #f6f1fc; }
	td.dp-pay.edit { text-decoration: underline dotted rgba(11,110,138,.6); text-underline-offset: 3px; cursor: pointer; }
	#payTog { margin-right: 6px; align-self: center; }
	.dp-adj { font-size: 10.5px; font-weight: 700; color: #a33; line-height: 1.2; }
	#dpBody td[data-c=REAL_SALE].edit { cursor: pointer; text-decoration: underline dotted rgba(23,105,47,.6); text-underline-offset: 3px; }
	.dp-part-sum { font-size: 10.5px; font-weight: 400; color: #6b7680; line-height: 1.2; }
	.dp-pay-tog { border: 0; background: #111; color: #fff; border-radius: 999px; padding: 1px 10px; font-size: 11.5px; font-weight: 700; white-space: nowrap; }
	.dp-pay-band { border: 0; border-radius: 8px; padding: 0 6px; font-size: 11px; font-weight: 700; color: #fff; margin-left: 4px; }
	.dp-pay-band.a { background: #0e7c86; } .dp-pay-band.d { background: #b4531a; } .dp-pay-band.p { background: #6b3fa0; }
	.dp-pay-x { border: 0; background: none; padding: 0 0 0 3px; color: inherit; font-size: 10px; }
	#altView td { white-space: nowrap; vertical-align: middle; }
	#altView tr.dp-child td { background: #f4fafc; font-size: 12px; }
	#altView tr.dp-child td:first-child { padding-left: 24px; color: #0b6e8a; font-weight: 700; }
	#altView .dp-lvact .btn { padding: 1px 6px; font-size: 12px; }
	#altView tr.dp-form td { background: #fff8e3; }
	#altView tr.dp-form .form-control { height: 26px; padding: 0 4px; font-size: 12px; display: inline-block; width: auto; min-width: 90px; margin: 2px 2px; }
	.prj-item { border: 1px solid rgba(17,17,17,.1); border-left: 4px solid #b9dbe6; border-radius: 8px; overflow: hidden; margin-bottom: 12px; }
	.prj-item.now { border-left-color: #0b6e8a; } .prj-item.plan { border-left-color: #e0a800; }
	.prj-head { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; padding: 8px 12px; background: #fafcfd; border-bottom: 1px solid rgba(17,17,17,.08); }
	.prj-head .t { font-weight: 700; font-size: 14px; }
	.prj-head .when { margin-left: auto; font-weight: 700; font-variant-numeric: tabular-nums; }
	.prj-head .when span { color: #8a949c; font-weight: 400; margin-left: 4px; }
	.prj-src { font-size: 10.5px; border: 1px solid #d5dbe0; color: #5f6b75; border-radius: 8px; padding: 0 6px; }
	.prj-meta { display: grid; grid-template-columns: 90px 1fr 90px 1fr; font-size: 12.5px; }
	@media (max-width: 767px) { .prj-meta { grid-template-columns: 90px 1fr; } }
	.prj-meta div { padding: 5px 12px; border-bottom: 1px solid rgba(17,17,17,.08); }
	.prj-meta .k { background: #f6f8fa; color: #5f6b75; font-weight: 700; font-size: 11.5px; }
	.prj-env { width: 100%; border-collapse: collapse; table-layout: fixed; font-size: 12px; }
	.prj-env th { background: #eef4f7; color: #33505c; font-size: 11px; padding: 4px; text-align: center; border-right: 1px solid #dbe6ec; border-bottom: 1px solid #dbe6ec; }
	.prj-env th.grp { background: #dfeef4; color: #0b6e8a; }
	.prj-env td { text-align: center; padding: 5px; border-right: 1px solid rgba(17,17,17,.08); white-space: normal; vertical-align: top; }
	.prj-env th:last-child, .prj-env td:last-child { border-right: 0; }
	.prj-tag { display: inline-block; background: #f1f4f6; border-radius: 4px; padding: 0 5px; margin: 1px; font-size: 11.5px; }
	.prj-sk { display: inline-flex; gap: 4px; align-items: center; border: 1px solid #d5dbe0; background: #fff; border-radius: 6px; padding: 1px 7px; font-size: 11.5px; margin: 1px; }
	.prj-sk em { font-style: normal; color: #8a949c; font-size: 10.5px; }
	.prj-pv { display: flex; flex-wrap: wrap; gap: 3px; align-items: center; padding: 4px 12px; }
	.prj-pv .k { width: 78px; color: #8a949c; font-size: 11px; font-weight: 700; }
	/* 급여관리와 같은 목록: 체크 칩, 고정 머리글, 위 스크롤, 정렬, 두 줄 */
	.pl-chks { display: flex; flex-wrap: wrap; gap: 6px; align-items: center; padding: 10px 14px; }
	/* 인재추천 탭: 추천한 사람마다 한 줄, 회차는 상태 색 칸 */
	/* 직원 팝업 상여 탭 카드(12/2) */
	.bn-card { border: 1px solid #e3e7eb; border-radius: 8px; padding: 8px 12px; margin-bottom: 8px; background: #fafbfc; }
	.bn-card.on { background: #fff; border-color: #9fd3b0; }
	.bn-head { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; margin-bottom: 4px; }
	.bn-steps-t td { vertical-align: middle; border-top: 1px solid #f0f2f4; }
	.bn-chip { display: inline-block; padding: 0 7px; border-radius: 10px; font-size: 11.5px; background: #e7f5ff; color: #1864ab; white-space: nowrap; }
	.bn-chip.rep { background: #f3f0ff; color: #5f3dc4; } .bn-chip.def { background: #ebfbee; color: #2b8a3e; }
	.rf-line { display: flex; flex-wrap: wrap; align-items: center; gap: 4px; padding: 1px 0; }
	.rf-pill { display: inline-block; border: 1px solid currentColor; border-radius: 10px; padding: 0 7px; font-size: 11.5px; line-height: 18px; white-space: nowrap; background: #fff; }
	.pl-scroll { max-height: calc(100vh - 140px); min-height: 320px; overflow: auto; }
	/* 칸별 합계: 머리글 칸 아랫줄(머리글과 같이 고정) */
	#dpHead .dp-sumv { margin: 3px -8px -4px; padding: 2px 8px; background: #eef5ff; color: #0b4a8a; font-size: 12px; font-weight: 700; white-space: nowrap; border-top: 1px solid #9cc1ea; }
	/* 투입 상세: 단가 상자, 지금 건 줄, 탭 */
	#detailFields .dp-money { background: #f8fafc; border: 1px solid #e5e9ee; border-radius: 6px; padding: 6px 4px 0; }
	#histBody tr.cur td { background: #f3f8ff; }
	#dpBody td.dp-days, #dpHead th[data-c=DEPLOY_DAYS], #dpHead th[data-c=P_EMP_DAYS] { text-align: center; padding-left: 2px !important; padding-right: 2px !important; min-width: 0; width: 1%; white-space: nowrap; }
	#dpBody td.dp-days.part { background: #fff3c4 !important; color: #8a5a00; font-weight: 700; }
	#dpBody tr.dp-sev > td { background: #fde2e1 !important; color: #a32020; }
	#dpBody td.dp-part-pay { background: #fff3c4 !important; color: #8a5a00; font-weight: 700; }
	/* 정규·수습 급여: 투입정보 급여 상자, 계약이력 흐름(최근이 왼쪽, 가로로 밀어 봄)·표, 연봉인상 탭 */
	.dp-sal { display: flex; gap: 18px; align-items: flex-end; flex-wrap: wrap; padding: 4px 6px 10px; }
	.dp-sal .k { font-size: 11px; color: #777; } .dp-sal .v { font-size: 19px; font-weight: 700; font-variant-numeric: tabular-nums; } .dp-sal .a { font-weight: 700; color: #444; }
	.dp-flow-wrap { position: relative; margin-bottom: 10px; }
	.dp-flow { display: flex; overflow-x: auto; scroll-snap-type: x mandatory; padding-bottom: 6px; -webkit-overflow-scrolling: touch; }
	.dp-flow .s { flex: 0 0 168px; scroll-snap-align: start; border: 1px solid #dee2e6; padding: 8px 10px; background: #fff; position: relative; margin-right: -1px; }
	.dp-flow .s.now { border: 2px solid #0b6e8a; background: #f0f9fc; z-index: 1; }
	.dp-flow .d { font-size: 11px; color: #777; } .dp-flow .m { font-size: 15px; font-weight: 700; font-variant-numeric: tabular-nums; } .dp-flow .an { font-size: 11px; color: #777; }
	.dp-flow .r { position: absolute; top: 6px; right: 8px; font-size: 11px; background: #e8f3ff; color: #0b5cad; border-radius: 9px; padding: 0 7px; font-weight: 700; }
	.dp-flow-more { position: absolute; top: 0; right: 0; bottom: 6px; width: 40px; background: linear-gradient(90deg, rgba(255,255,255,0), #fff); pointer-events: none; display: flex; align-items: center; justify-content: flex-end; color: #0b6e8a; font-weight: 700; }
	.dp-prob.yel { color: #b07a00; font-weight: 700; } .dp-prob.red { color: #c0392b; font-weight: 700; }
	#dpBody td.dp-in-month { background: #fff3c4 !important; color: #7a5600; font-weight: 700; }
	#dpBody td.dp-out-month { background: #fde2e1 !important; color: #a32020; font-weight: 700; }
	/* 기준월 퇴사자(인사카드 퇴사일이 그 달, 12/7 사용자): 투입 칸 전체 빨간 바탕(급여 칸은 그대로) */
	#dpBody td.dp-empty, #dpBody tr.dp-future > td { background: #dee2e6 !important; }
	#dpBody .dp-grip { cursor: grab; color: #adb5bd; margin-right: 4px; user-select: none; }
	#dpBody .dp-grip:hover { color: #0b6e8a; }
	#dpBody tr.dp-dragging { opacity: .4; }
	#dpBody tr.dp-drop-t > td { box-shadow: inset 0 3px 0 #0b6e8a; }
	#dpBody tr.dp-drop-b > td { box-shadow: inset 0 -3px 0 #0b6e8a; }
	#dpBody tr.dp-leaving > td:not(.dp-pay):not(.part):not(.dp-part-pay):not(.dp-empty) { background: #fde2e1 !important; } /* 일할 칸(투입일수·실매출) 노랑은 그대로 */
	.dp-chart { position: relative; margin-bottom: 10px; border: 1px solid #eef1f4; border-radius: 8px; padding: 4px 6px; background: #fff; }
	.dp-chart-tip { position: absolute; z-index: 5; min-width: 170px; background: #fff; border: 1px solid #dfe5ea; border-radius: 8px; box-shadow: 0 8px 24px rgba(0,0,0,.16); padding: 8px 10px; pointer-events: none; font-size: 12.5px; }
	.dp-up { color: #0a7f3f; font-weight: 700; font-size: 11.5px; } .dp-dn { color: #c0392b; font-weight: 700; font-size: 11.5px; }
	.dp-saltbl td.hl { background: #fff3c4; font-weight: 700; } .dp-saltbl tr.now td { background: #f0f9fc; }
	.dp-rz-line { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; font-size: 16px; }
	.dp-rz-line select, .dp-rz-line input { font-size: 16px; font-weight: 700; height: auto; padding: 6px 10px; width: auto; display: inline-block; }
	.dp-rz-line input { width: 120px; text-align: right; border: 2px solid #0b6e8a; }
	.dp-rz-card { display: grid; grid-template-columns: 1fr auto 1fr; gap: 10px; align-items: center; }
	.dp-rz-card .box { border: 1px solid #e5e9ee; border-radius: 8px; padding: 10px 12px; background: #fff; }
	.dp-rz-card .box.new { border: 2px solid #0b6e8a; background: #f0f9fc; }
	.dp-rz-step { font-size: 12px; color: #777; margin: 18px 0 6px; }
	.dp-rz-allow { display: grid; grid-template-columns: repeat(5, 1fr); gap: 8px; padding: 6px 12px 12px; }
	.dp-rz-allow small { color: #0b6e8a; } .dp-rz-allow .err { color: #c0392b; font-size: 11px; }
	@media (max-width: 700px) { .dp-rz-allow { grid-template-columns: 1fr 1fr; } .dp-rz-card { grid-template-columns: 1fr; } }
	/* 12/3 사용자: 탭이 두 줄로 나오지 않게 팝업을 넓히고 탭 줄은 한 줄(좁으면 옆으로 밀어 봄) */
	#detailModal .modal-dialog.modal-xl { max-width: min(1400px, 96vw); }
	.dp-dtabs { flex-wrap: nowrap; overflow-x: auto; overflow-y: hidden; white-space: nowrap; }
	.dp-dtabs .nav-link { font-weight: 700; color: #555; padding: 6px 12px; } .dp-dtabs .nav-link b { background: #eef1f4; border-radius: 9px; padding: 0 6px; margin-left: 3px; font-size: 11px; }
	.dp-office-sw .custom-control-label { color: #2f4a6d; }
	.dp-sevsheet { border: 1px solid #f0c9c9; border-radius: 10px; padding: 12px 14px; background: #fff; }
	.dp-sevsheet .hd { display: flex; align-items: center; gap: 10px; padding-bottom: 8px; border-bottom: 2px solid #c0392b; margin-bottom: 6px; }
	.dp-sevsheet .hd b { font-size: 16px; color: #a32020; display: block; } .dp-sevsheet .hd small { color: #6b7480; } .dp-sevsheet .hd .src { margin-left: auto; font-size: 12px; color: #6b7480; }
	.dp-sevsheet .sec { font-size: 12px; font-weight: 700; color: #a32020; margin: 10px 0 2px; }
	.dp-sevsheet table { width: 100%; font-size: 13px; } .dp-sevsheet th { font-weight: 400; color: #555; padding: 4px 0; width: 40%; } .dp-sevsheet td { padding: 4px 0; border-bottom: 1px dotted #eee; }
	.dp-sevsheet .net { display: flex; justify-content: space-between; align-items: baseline; margin-top: 10px; padding: 10px 12px; border-radius: 8px; background: #fde4e4; color: #a32020; }
	.dp-sevsheet .net b { font-size: 20px; }
	.dp-fsec { border: 1px solid #e3e7eb; border-radius: 10px; padding: 8px 12px 2px; margin-bottom: 10px; background: #fff; }
	.dp-fsec:nth-child(2) { background: #fbfcfe; } .dp-fsec:nth-child(3) { background: #fffdf7; }
	.dp-fsec-h { font-weight: 700; color: #2f4a6d; font-size: 13px; margin-bottom: 6px; padding-bottom: 4px; border-bottom: 1px dashed #e3e7eb; }
	.dp-cardbox iframe { width: 100%; height: 72vh; border: 0; border-radius: 8px; background: #fff; }
	/* 급여 모드(급여관리): 투입 전용 탭·추가·타임라인·프로젝트 필터는 숨긴다. 급여 상세 팝업은 투명 틀로 위에 */
	.pay-mode #views, .pay-mode #btnAdd, .pay-mode .dp-filter, .pay-mode .flt-tool .btn-group { display: none !important; }
	.dp-pop { position: fixed; top: 0; left: 0; width: 100%; height: 100%; border: 0; z-index: 1060; background: transparent; }
	.dp-pop-wait { position: fixed; top: 45%; left: 50%; transform: translateX(-50%); z-index: 1061; background: #111; color: #fff; border-radius: 8px; padding: 8px 16px; font-size: 13px; }
	.dp-chip-sep { width: 1px; height: 22px; background: #c9d1db; margin: 0 4px; }
	.pl-chip.dp-chip-st { border-color: #8aa2c0; }
	.dp-chip-grp { display: inline-flex; align-items: center; gap: 2px; }
	.dp-st { display: inline-block; border-radius: 8px; padding: 0 7px; font-size: 11px; font-weight: 700; margin-left: 4px; }
	.dp-st.o { background: #2f4a6d; color: #fff; } .dp-st.r { background: #e7f0ff; color: #1c4f9c; border: 1px solid #b6cdf3; margin-left: 0; } .dp-st.w { background: #fff3e0; color: #8a5a00; border: 1px solid #f3cf8d; margin-left: 0; }
	.dp-lv { border-radius: 9px; padding: 0 6px; font-size: 11px; font-weight: 700; margin-left: 6px; line-height: 18px; }
	.dp-lv.p { background: #fff1d6; border: 1px solid #f0c36d; color: #7a5600; } .dp-lv.u { background: #f1f3f5; border: 1px solid #c5ccd3; color: #495057; }
	.dp-sub .dp-headbar, .dp-sub #views { display: none !important; }
	#dpHead th { position: sticky; top: 0; z-index: 3; background: #fafbfc; box-shadow: 0 1px 0 rgba(17,17,17,.1); vertical-align: top; } /* 칸 이름은 늘 윗줄, 합계는 그 아래 */
	#dpHead th:last-child { right: 0; z-index: 4; }
	.pl-sort { background: none; border: 0; padding: 0 0 0 3px; color: #9aa4ac; font-size: 10px; cursor: pointer; }
	.pl-sort.on { color: #0b6e8a; }
	.pl-btn { border: 1px solid #b9dbe6; background: #f3fbfd; color: #0b6e8a; border-radius: 10px; padding: 0 7px; font-size: 11.5px; font-weight: 700; }
	.pl-btn.zero { opacity: .55; font-weight: 400; }
	#dpBody tr.dp-sub td { background: #fff8e8; font-size: 12px; }
	#dpBody tr.dp-sub td[data-c=EMP_TYPE_CD]::before { content: '└ '; color: #8a949c; }
	/* 단가 강조: 매출단가 연두, 계약단가 주황 */
	#dpHead th[data-c=SALE_PRICE], #dpBody td[data-c=SALE_PRICE] { background-color: #e7f6ec; color: #17692f; font-weight: 700; }
	#dpHead th[data-c=REAL_SALE], #dpBody td[data-c=REAL_SALE] { background-color: #f1faf3; color: #17692f; font-weight: 700; }
	#dpHead th[data-c=COST_PRICE], #dpBody td[data-c=COST_PRICE] { background-color: #fff1e2; color: #8a4b00; font-weight: 700; }
	#dpHead th[data-c=SALE_PRICE] { box-shadow: inset 0 3px 0 #2e9e57; } #dpHead th[data-c=COST_PRICE] { box-shadow: inset 0 3px 0 #d9822b; }
	/* 같은 달 다른 계약이 있는 사람: 왼쪽 주황 띠 + 성명 앞 작은 화살표 */
	#dpBody tr.dp-dup > td:first-child { box-shadow: inset 4px 0 0 #e0a800; }
	.pl-dup-arrow { border: 0; background: none; padding: 0 4px 0 0; color: #b07d00; font-size: 11px; cursor: pointer; }
	.pl-dup-arrow:focus { outline: 2px solid #16d5ff; border-radius: 3px; }
	.dp-sub-mark { color: #8a949c; }
	/* 퇴직금 줄(12/2): 급여 줄 아래 연한 빨강. 자동 계산(저장 전)은 점선 */
	#dpBody tr.dp-sev td { background: #fde4e4; color: #a12020; font-size: 12px; }
	#dpBody tr.dp-sev.auto td { background: #fff0f0; border-top: 1px dashed #e7a3a3; }
	.dp-sev-nm { color: #a12020 !important; font-weight: 700; }
	/* 출산휴가: 실지급 칸 안 나라·대장 칩, 계산법 창 */
	.dp-claim-chips { display: flex; gap: 3px; justify-content: flex-end; margin-top: 2px; }
	.dp-chip { border: 0; border-radius: 10px; padding: 0 6px; font-size: 11px; font-weight: 600; line-height: 17px; cursor: pointer; white-space: nowrap; }
	.dp-chip.gov { background: #d6e8fa; color: #1a5490; } .dp-chip.led { background: #dcefd2; color: #2e6b1a; }
	.dp-claim-pop .bar { display: flex; height: 26px; border-radius: 6px; overflow: hidden; font-size: 11px; color: #fff; font-weight: 700; margin: 6px 0 12px; }
	.dp-claim-pop .bar > div { display: flex; align-items: center; justify-content: center; white-space: nowrap; overflow: hidden; }
	.dp-claim-pop .bar .g { background: #3b82c4; } .dp-claim-pop .bar .l { background: #5a9e3c; }
	.dp-claim-pop table { width: 100%; font-size: 13px; } .dp-claim-pop td { padding: 5px 0; border-bottom: 1px dotted #e5e5e5; }
	.dp-claim-pop tr.tot td { font-weight: 700; border-top: 2px solid #333; border-bottom: 0; font-size: 14px; }
	.dp-claim-pop .how { margin-top: 10px; background: #f6f8fa; border-radius: 6px; padding: 8px 10px; color: #555; font-size: 12px; line-height: 1.6; }
	.sev-tbl td, .sev-tbl th { white-space: nowrap; vertical-align: middle; }
	.sev-tbl tr.pick { cursor: pointer; } .sev-tbl tr.pick:hover td { background: #fff5f5; }
	@media (max-width: 767px) {
		.dp-headbar, #ymBox { flex-wrap: wrap; row-gap: 6px; }
		.dp-gantt::before { content: '← 가로로 넘겨 보세요 →'; display: inline-block; position: sticky; left: 8px; font-size: 11px; color: #868e96; margin: 4px 0; }
		.dp-pay-tog, .dp-pay-band, .pl-btn, .dp-prj { padding: 6px 10px; font-size: 12.5px; }
		.dp-pay-x, .pl-sort, .pl-dup-arrow { min-width: 32px; min-height: 32px; font-size: 13px; padding: 0 6px; }
	}
</style>
<%@ include file="/WEB-INF/jsp/bo/deploy/deploy_common.jspf"%>
<%@ include file="/WEB-INF/jsp/bo/deploy/referral.jspf"%>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_open.jspf"%>
				<div class="card-header d-flex align-items-center dp-headbar">
					<h3 class="card-title bTitle"><b>${payMode ? '급여관리' : '투입현황'}</b></h3>
					<div class="ml-auto d-flex align-items-center" style="gap:6px" id="ymBox">
						<label class="mb-0 small text-muted" for="ym">${payMode ? '급여 월' : '기준월'}</label>
						<button type="button" class="btn btn-sm btn-outline-secondary" id="prevYm" aria-label="이전 달">◀</button>
						<input type="month" id="ym" class="form-control form-control-sm" style="width:150px">
						<button type="button" class="btn btn-sm btn-outline-secondary" id="nextYm" aria-label="다음 달">▶</button>
					</div>
					<c:if test="${payMode}">
					<%-- 급여 모드(급여관리): 지급일자·마감·공제 불러오기 --%>
					<div class="d-flex align-items-center flex-wrap ml-2" style="gap:6px">
						<label class="mb-0 small text-muted" for="payDt">지급일자</label>
						<input type="date" id="payDt" class="form-control form-control-sm" style="width:150px">
						<span class="dp-pill" id="payStatus"></span>
						<button type="button" class="btn btn-sm btn-outline-secondary" id="btnImport">공제 불러오기</button>
						<button type="button" class="btn btn-sm btn-outline-danger" id="btnSev">💼 퇴직금</button>
						<button type="button" class="btn btn-sm btn-primary" id="btnClose"></button>
					</div>
					</c:if>
					<c:if test="${!payMode}">
					<%-- 투입현황 마감(급여관리처럼): 마감된 달은 마감 때 값으로 고정 --%>
					<div class="d-flex align-items-center ml-2" style="gap:6px">
						<span class="dp-pill" id="depStatus"></span>
						<button type="button" class="btn btn-sm btn-primary" id="btnDepClose"></button>
					</div>
					</c:if>
					<span class="ml-2" style="display:inline-flex;gap:6px" id="xlBtns"></span>
					<button type="button" class="btn btn-sm btn-outline-success ml-2 dp-pay-only" id="btnOrigDed" title="원본 「직원 투입현황」 엑셀을 올리면 기준월 시트의 공제 칸만 이 화면 공제값으로 채운 파일을 받아요(원본은 저장하지 않아요)">원본에 공제 넣기</button>
					<input type="file" id="origDedFile" accept=".xlsx,.xlsm" class="d-none">

					<button type="button" class="btn btn-sm btn-primary ml-2" id="btnAdd"><i class="fas fa-plus"></i> 추가</button>
				</div>
				<div class="card-body">
					<c:if test="${payMode}">
					<%-- 급여 모드 화면 탭: 급여관리(이 표) · 급여명세서 · 세무서 자료(뒤 둘은 payslip_list.jsp 를 틀 안에 띄운다) --%>
					<div class="cate-tabs tab-main" id="payTabs" role="tablist" aria-label="급여 화면 구분"></div>
					<iframe id="payFrame" title="급여명세서·세무서 자료·P4H 원천세" style="display:none;width:100%;height:calc(100vh - 150px);min-height:480px;border:0"></iframe>
					</c:if>
					<div id="payMain">
					<%-- 보기 탭(목록 자체를 바꾸는 상위 선택, 12/2 사용자: 거르기 상자 밖 위로). 그 아래 검색필터(bo-flt, 공통): 1줄 체크 칩·검색·도구, 2줄 시크릿·드롭다운. dp-act 는 투입 현황 탭에서만 --%>
					<div class="tab-main" id="views" role="tablist" aria-label="보기"></div>
					<div class="bo-flt">
						<div class="flt-row">
							<div class="pl-chks flt-chk dp-act" id="chks" role="group" aria-label="고용형태"></div>
							<input type="search" id="keyword" class="form-control form-control-sm flt-q dp-act" placeholder="성명·프로젝트·고객사" aria-label="검색">
							<div class="flt-tool dp-act">
								<div class="btn-group btn-group-sm" role="group" aria-label="보기">
									<button type="button" class="btn btn-outline-secondary active" data-view="table">표</button>
									<button type="button" class="btn btn-outline-secondary" data-view="timeline">타임라인</button>
								</div>
								<button type="button" class="btn btn-sm btn-outline-secondary" id="btnManualSort" title="성명 앞 ⠿ 를 끌어 같은 묶음 안 순서를 바꿀 수 있어요(모든 관리자 공용). 머리글을 누르면 그 칸 정렬로 돌아가요">직접 순서</button>
								<button type="button" class="btn btn-sm btn-outline-secondary" id="btnResetCols">컬럼 순서 초기화</button>
							</div>
						</div>
						<div class="flt-row">
							<div id="secretBox" data-nosum hidden><label class="dp-secret-chip"><input type="checkbox" class="dp-secret-chk pl-chk" id="showSecret" value="SECRET" autocomplete="off"> 🔒 시크릿 <b id="secretCnt"></b></label></div>
							<select class="form-control form-control-sm dp-filter dp-act" data-field="CLIENT_NM" aria-label="고객사(메모)" title="알게 된 1차 업체 등을 적어 둔 메모예요. 등록된 거래처가 아니에요"></select>
							<select class="form-control form-control-sm dp-filter dp-act" data-field="SALE_PARTNER_NM" aria-label="매출처"></select>
							<select class="form-control form-control-sm dp-filter dp-act" data-field="WORK_AREA" aria-label="근무지역"></select>
							<select class="form-control form-control-sm dp-filter dp-act" data-field="GRADE_CD" aria-label="등급"></select>
						</div>
					</div>
					<div class="cal-panel" id="altPanel" style="display:none"><div class="table-responsive" id="altView"></div></div>
					<div class="cal-panel" id="mainPanel">
						<div id="tableView">
									<div class="pl-scroll" id="mainScroll">
								<table data-no-card class="table table-sm cal-table mb-0">
									<thead id="dpHead"></thead>
									<tbody id="dpBody"></tbody>
								</table>
							</div>
							<div class="small text-muted px-3 py-2">
								기준월에 걸친 투입 건을 보여 줍니다. 한 달에 두 건 이상이면 최근 건이 윗줄, 나머지는 └ 줄입니다. 칸을 누르면 바로 고치고 수정이력에 남습니다(되돌리기는 ✎ 이력에서).
								머리글을 좌우로 끌면 순서가 바뀌고 이 계정에 저장됩니다(머리글에서 Alt+←/→ 도 됩니다). <b>추가</b>를 누르면 맨 아래에 입력 행이 생깁니다: Tab 이동, Enter 저장 후 다음 행, Esc 취소.
								<span class="dp-pay-only">매출단가 옆 ⓘ 를 누르면 그 투입 건의 월별 단가·급여 이력이 보입니다.</span>
							</div>
						</div>
						<div id="timelineView" class="table-responsive" style="display:none"></div>
					</div>
					</div>
				</div>
			<%@ include file="/WEB-INF/jsp/bo/boinclude/page_close.jspf"%>

	<div class="modal fade" id="detailModal" tabindex="-1" role="dialog" aria-labelledby="detailTitle" aria-hidden="true">
		<div class="modal-dialog modal-xl" role="document">
			<div class="modal-content">
				<div class="modal-header">
					<h5 class="modal-title" id="detailTitle">투입 상세</h5>
					<span class="small text-muted ml-2 align-self-center" id="detailWho"></span>
					<div class="custom-control custom-switch ml-3 align-self-center dp-office-sw" title="이 사람의 오늘 진행 중인 투입 건이 모두 같이 바뀝니다"><input type="checkbox" class="custom-control-input" id="dOffice"><label class="custom-control-label font-weight-bold" for="dOffice">내근직</label></div>
					<button type="button" class="close" data-dismiss="modal" aria-label="닫기"><span aria-hidden="true">&times;</span></button>
				</div>
				<form id="detailForm" onsubmit="saveDetail(); return false;">
					<input type="hidden" name="DEPLOY_SQ"><input type="hidden" name="STAFF_SQ"><input type="hidden" name="STAFF_NM">
					<div class="modal-body">
						<div class="small text-muted text-right" style="margin:-4px 2px 2px" title="탭을 끌어다 놓으면 순서가 바뀌고, 계정마다 저장돼요">⇄ 탭은 끌어서 순서를 바꿀 수 있어요 · 계정마다 저장</div>
						<ul class="nav nav-tabs dp-dtabs" role="tablist">
							<li class="nav-item"><a class="nav-link" id="dTabCardBtn" data-toggle="tab" href="#dTabCard" role="tab" aria-controls="dTabCard" aria-selected="false">인사카드</a></li>
							<li class="nav-item"><a class="nav-link active" id="dTabInfoBtn" data-toggle="tab" href="#dTabInfo" role="tab" aria-controls="dTabInfo" aria-selected="true">투입정보</a></li>
							<li class="nav-item d-none" aria-hidden="true"><a class="nav-link" id="dTabHistBtn" data-toggle="tab" href="#dTabHist" role="tab" aria-controls="dTabHist" aria-selected="false">투입이력 <b id="histCnt"></b></a></li>
							<li class="nav-item"><a class="nav-link" id="dTabCtrBtn" data-toggle="tab" href="#dTabCtr" role="tab" aria-controls="dTabCtr" aria-selected="false">계약이력 <b id="ctrCnt"></b></a></li>
							<li class="nav-item dp-pay-only" id="dTabRaiseLi"><a class="nav-link" id="dTabRaiseBtn" data-toggle="tab" href="#dTabRaise" role="tab" aria-controls="dTabRaise" aria-selected="false">연봉인상 <b id="raiseCnt"></b></a></li>
							<li class="nav-item dp-pay-only"><a class="nav-link" id="dTabPayBtn" data-toggle="tab" href="#dTabPay" role="tab" aria-controls="dTabPay" aria-selected="false">급여이력 <b id="payCnt"></b></a></li>
							<li class="nav-item"><a class="nav-link" id="dTabMemoBtn" data-toggle="tab" href="#dTabMemo" role="tab" aria-controls="dTabMemo" aria-selected="false">메모 <b id="memoCnt"></b></a></li>
							<li class="nav-item"><a class="nav-link" id="dTabPrjBtn" data-toggle="tab" href="#dTabPrj" role="tab" aria-controls="dTabPrj" aria-selected="false">프로젝트 이력 <b id="prjCnt"></b></a></li>
							<li class="nav-item dp-pay-only"><a class="nav-link" id="dTabBonusBtn" data-toggle="tab" href="#dTabBonus" role="tab" aria-controls="dTabBonus" aria-selected="false">상여 <b id="bonusCnt"></b></a></li>
							<li class="nav-item dp-pay-only"><a class="nav-link" id="dTabChkBtn" data-toggle="tab" href="#dTabChk" role="tab" aria-controls="dTabChk" aria-selected="false">확인사항 <b id="chkCnt"></b></a></li>
							<li class="nav-item"><a class="nav-link" id="dTabRefBtn" data-toggle="tab" href="#dTabRef" role="tab" aria-controls="dTabRef" aria-selected="false">추천인 <b id="refCnt"></b></a></li>
							<li class="nav-item"><a class="nav-link" id="dTabChgBtn" data-toggle="tab" href="#dTabChg" role="tab" aria-controls="dTabChg" aria-selected="false">수정이력 <b id="chgCnt"></b></a></li>
							<li class="nav-item"><a class="nav-link" id="dTabVacBtn" data-toggle="tab" href="#dTabVac" role="tab" aria-controls="dTabVac" aria-selected="false">휴가 · 휴직 <b id="vacCnt"></b></a></li>
						</ul>
						<div class="tab-content pt-2">
							<div class="tab-pane fade show active" id="dTabInfo" role="tabpanel" aria-labelledby="dTabInfoBtn">
								<div class="form-row" id="detailFields"></div>
							</div>
							<div class="tab-pane fade" id="dTabHist" role="tabpanel" aria-labelledby="dTabHistBtn">
								<table class="table table-sm cal-table mb-0" data-nofrz data-nopick>
									<thead><tr><th>기간</th><th>형태</th><th>고객사 · 프로젝트</th><th>지역</th><th>등급</th><th></th></tr></thead>
									<tbody id="histBody"></tbody>
								</table>
								<div class="small text-muted mt-1">이 사람이 거쳐 온 투입 건이에요. 줄을 누르면 그 건의 투입정보로 바뀝니다.<span class="dp-pay-only"> 기간 옆 ⓘ 는 그 건의 월별 단가·급여.</span></div>
							</div>
							<div class="tab-pane fade" id="dTabCtr" role="tabpanel" aria-labelledby="dTabCtrBtn">
								<div id="ctrFlow" class="dp-pay-only"></div>
								<div class="d-flex flex-wrap align-items-center mb-2" id="ctrChips" style="gap:6px"></div>
								<table class="table table-sm cal-table mb-0" data-nofrz data-nopick>
									<thead><tr><th>기간</th><th>구분</th><th>형태</th><th>내용</th><th class="dp-num dp-pay-only">금액</th><th>메모</th></tr></thead>
									<tbody id="ctrBody"></tbody>
								</table>
								<div class="small text-muted mt-1">인사카드의 우리 계약(정규·수습·특고 등)과, 따로 맺은 P4H·외부·고객사 직접계약 건을 함께 보여요. 칩으로 골라 봅니다. 계약 고치기는 <a id="ctrLink" target="_blank" rel="noopener">인사카드 계약</a>에서.</div>
							</div>
							<div class="tab-pane fade" id="dTabRaise" role="tabpanel" aria-labelledby="dTabRaiseBtn"><div id="raiseBox"></div></div>
							<div class="tab-pane fade" id="dTabCard" role="tabpanel" aria-labelledby="dTabCardBtn"><div id="cardBox" class="dp-cardbox"></div></div>
							<div class="tab-pane fade" id="dTabPay" role="tabpanel" aria-labelledby="dTabPayBtn"><div id="payHistBox"></div></div>
							<div class="tab-pane fade" id="dTabMemo" role="tabpanel" aria-labelledby="dTabMemoBtn"><div id="memoBox"></div></div>
							<div class="tab-pane fade" id="dTabPrj" role="tabpanel" aria-labelledby="dTabPrjBtn"><div id="prjBox"></div></div>
							<div class="tab-pane fade" id="dTabChg" role="tabpanel" aria-labelledby="dTabChgBtn"><div id="chgBox"></div></div>
							<div class="tab-pane fade" id="dTabBonus" role="tabpanel" aria-labelledby="dTabBonusBtn"><div id="bonusBox"></div></div>
							<div class="tab-pane fade" id="dTabChk" role="tabpanel" aria-labelledby="dTabChkBtn"><div id="chkBox"></div></div>
							<div class="tab-pane fade" id="dTabRef" role="tabpanel" aria-labelledby="dTabRefBtn">
								<table class="table table-sm cal-table mb-0" data-nofrz data-nopick>
									<tbody><tr><th style="width:140px">추천인</th><td id="refBy"></td></tr><tr><th>추천인재 💰</th><td id="refPick"></td></tr></tbody>
								</table>
								<div class="d-flex flex-wrap mt-2" id="refCards" style="gap:10px"></div>
								<div class="small text-muted mt-1">추천인 = 이 사람을 추천한 사람, 추천인재 = 이 사람이 추천한 사람(추천비는 이 사람이 받음). 카드를 누르면 지급·지급중지, ＋ 로 넣어요.</div>
							</div>
							<div class="tab-pane fade" id="dTabVac" role="tabpanel" aria-labelledby="dTabVacBtn">
								<table class="table table-sm cal-table mb-0" data-nofrz data-nopick>
									<thead><tr><th>기간</th><th>종류</th><th>유급 · 무급</th><th class="dp-num">일수</th><th>메모</th><th></th></tr></thead>
									<tbody id="vacBody"></tbody>
								</table>
								<div class="d-flex flex-wrap align-items-center mt-2" style="gap:8px">
									<span class="small font-weight-bold" style="color:#a85a00" id="vacUnpaid"></span>
									<button type="button" class="btn btn-sm btn-primary ml-auto" id="vacAdd">＋ 휴가·휴직 등록</button>
								</div>
								<div class="small text-muted mt-1">무급이면 그 날수만큼 급여(기본급, 모자라면 식대·수당까지)에서 빠져요. 「유급·무급」을 누르면 바로 바뀌고, ✎ 로 기간·종류를 고치거나 지워요. 마감된 달은 그대로.</div>
							</div>
						</div>
					</div>
					<div class="modal-footer">
						<button type="button" class="btn btn-sm btn-outline-danger mr-auto" onclick="deleteDetail();">삭제</button>
						<button type="button" class="btn btn-sm btn-outline-primary" id="dExtend" onclick="extendDetail();">연장</button>
						<button type="button" class="btn btn-sm btn-outline-warning" onclick="leaveDeploy();">철수 처리</button>
						<button type="button" class="btn btn-sm btn-outline-secondary" onclick="nextDeploy();">철수 후 다음 투입 등록</button>
						<button type="submit" class="btn btn-sm btn-primary">저장</button>
					</div>
				</form>
			</div>
		</div>
	</div>

	<%@ include file="/WEB-INF/jsp/bo/boinclude/page_script.jspf"%>
	<script src="/resources/common/staff-career.js?v=20261201a"></script>
	<c:if test="${!payMode}">
	<%@ include file="/WEB-INF/jsp/bo/hr/hr_missing.jspf"%>
	<script>$(function() { hrMissingInit('/admin/deploy/', function($b) { $('#views').append($b); }, function() { load(); }); }); // ⚠ 미등록 합격자: 보기 탭 끝(renderViews 가 다시 그리면 다시 붙임)</script>
	</c:if>
	<script src="/resources/common/staff-vacation.js?v=20261201a"></script>

	<script>
	// 이 순서가 순정(기본) 칸 순서. 급여 칸 묶음은 기본으로 계약단가 뒤, 기본 정렬은 입사일 오름차순
	var COLS = [['STAFF_NM', '성명'], ['EMP_TYPE_CD', '형태'], ['SALE_PARTNER_NM', '매출처'], ['BUY_PARTNER_NM', '매입처'], ['PRJ_NM', '프로젝트'], ['GRADE_CD', '등급'], ['JOIN_DT', '입사일'], ['LEAVE_DT', '퇴사일'], ['START_DT', '투입일'],
		['END_DT', '철수일'], ['REMAIN', '남은 기간'], ['DEPLOY_DAYS', '투입일수'], ['SALE_PRICE', '매출단가', true], ['REAL_SALE', '실매출', true], ['COST_PRICE', '계약단가', true], ['MEMOS', '메모'], ['HIST', '이력'], ['REF_BY', '추천인'], ['REF_PICK', '추천인재 💰'], ['HOME_AREA', '거주지역'], ['WORK_AREA', '근무지역'],
		['CLIENT_NM', '고객사'], ['TENURE', '근속'], ['PRJ', '프로젝트 이력']];
	// 급여 모드(급여관리 메뉴): 같은 화면·같은 기능에서 프로젝트 칸만 빼고 급여 칸을 늘 펼친다. 투입 전용 탭·추가·타임라인은 없다
	var PAY_MODE = ${payMode eq true};
	// 체크 칩 순서는 투입현황·급여관리가 같이 쓴다(12/2 사용자: 하나 바꾸면 다른 쪽도)
	window.BO_CHIP_PATH = '/admin/deploy/openDeployList.do';
	var PAY_HIDE = ['SALE_PARTNER_NM', 'BUY_PARTNER_NM', 'PRJ_NM', 'GRADE_CD', 'START_DT', 'END_DT', 'REMAIN', 'HOME_AREA', 'WORK_AREA', 'CLIENT_NM', 'PRJ'];
	var data = null, order = [], view = 'table', drag = null, page = 'ACTIVE', prjCache = {};
	// 관리자 홈 바로가기: ?page=IDLE(대기 및 철수현황). ENDING 은 합치기 전 주소
	var pageParam = /[?&]page=(IDLE|ENDING|FUTURE|OFFICE|REST|LEAVE|REF|DUE|BONUS)\b/.exec(location.search);
	if (pageParam && !PAY_MODE) page = pageParam[1] === 'ENDING' ? 'IDLE' : pageParam[1];
	// 12/8 사용자: 급여관리 탭 틀(?embed=1&page=BONUS·REF) 안에서는 투입현황 머리(제목·버튼)와 보기 탭을 숨기고 그 화면만
	if (pageParam && !PAY_MODE && /[?&]embed=1\b/.test(location.search)) document.documentElement.classList.add('dp-sub');
	// 기준월과 체크 칩(급여관리와 같은 구분). [키, 이름, 고용형태들]
	// 기본 정렬(12/7 사용자): 직접 순서(끌어 둔 자리) + 자리 없는 사람은 입사일순
	var ym = moment().format('YYYY-MM'), sortKey = '_MANUAL', sortDir = 1;
	// 정렬은 이 브라우저에 기억(12/7 사용자: 줄을 끌면 「직접 순서」, 새로고침해도 마지막 방식으로)
	var SORT_LS = 'dpSort:' + location.pathname, sortSaved = /^([A-Z_][A-Z0-9_]*):(-?1)$/.exec(lsGet(SORT_LS) || '');
	if (sortSaved) { sortKey = sortSaved[1]; sortDir = Number(sortSaved[2]); }
	function setSort(k, d) { sortKey = k; sortDir = d; lsSet(SORT_LS, k + ':' + d); }
	// 급여 모드: ?ym=YYYY-MM 그 달로. ?open=직원(급여 상세)·tab·import 는 한 번 쓰고 주소에서 지운다(화면 탭이 주소를 기억해 팝업이 또 뜨지 않게)
	var payQuery = '';
	if (!PAY_MODE) ym = '${depYm}' || ym; // 처음 열 때: 마지막 마감 달의 다음 달(서버가 정해 준 달)
	if (PAY_MODE) {
		var ymParam = /[?&]ym=(\d{4}-\d{2})\b/.exec(location.search);
		// 처음 열 때: 지난달 급여 지급일자 전이면 지난달(서버가 정해 준 달)
		ym = ymParam ? ymParam[1] : '${payYm}' || ym;
		payQuery = location.search;
		var cleanQ = payQuery.replace(/([?&])(open|tab|import)=[^&]*/g, '$1').replace(/[?&]+$/, '').replace(/\?&+/, '?').replace(/&{2,}/g, '&');
		if (cleanQ !== payQuery) { history.replaceState(null, '', location.pathname + cleanQ + location.hash); window.dispatchEvent(new HashChangeEvent('hashchange')); }
	}
	// 고용형태 공통코드(HR_EMP_TYPE) 순서·이름대로 칩 하나씩. 코드에 없는 형태는 '코드 없음'
	var CHIPS = hrAllCodes('HR_EMP_TYPE').filter(function(c) { return hrCodeParent('HR_EMP_TYPE', c.CD) === c.CD; }).map(function(c) { return [c.CD, c.NM, [c.CD]]; }).concat([['_NONE', '코드 없음', []]]), checked = {};
	CHIPS.forEach(function(c) { checked[c[0]] = true; });
	// 급여 모드는 급여 받는 사람이 다 보이게 내근직·휴직중·대기중도 켠 채 시작
	if (PAY_MODE) checked._OFFICE = checked._REST = checked._IDLE = true;
	// 순정: 고용형태 칩은 모두 켬, 내근직·휴직중·대기중·투입예정 칩은 모두 끔. 바꾼 상태는 「보기」 저장으로 남긴다(새로고침하면 고른 보기대로)
	try { localStorage.removeItem('dpAway'); } catch (e) {}
	// 칩 묶기(12/2): 일반프리(수수료)(FEE_FREE, 개인 3.3%)는 일반프리 칩에, 외부수수료(사업자) 칩에는 업체 계산서 건만
	function chipOf(type) { type = hrCodeParent('HR_EMP_TYPE', type); var c = CHIPS.filter(function(c) { return c[2].indexOf(type) >= 0; })[0]; return c ? c[0] : '_NONE'; }
	// 칸 바로 수정: 화면 칸 → [저장 칸, 입력 종류]
	var EDIT = { EMP_TYPE_CD: ['EMP_TYPE_CD', { code: 'HR_EMP_TYPE' }], GRADE_CD: ['GRADE_CD', { code: 'HR_DEPLOY_GRADE' }], SALE_PARTNER_NM: ['SALE_PARTNER_SQ', 'SALE_YN'], BUY_PARTNER_NM: ['BUY_PARTNER_SQ', 'BUY_YN'],
		CLIENT_NM: ['CLIENT_NM'], PRJ_NM: ['PRJ_NM'], WORK_AREA: ['WORK_AREA'], START_DT: ['START_DT', 'date'], END_DT: ['END_DT', 'date'], SALE_PRICE: ['SALE_PRICE'], COST_PRICE: ['COST_PRICE'] };
	var FIELD_NM = { EMP_TYPE_CD: '형태', PAY_WAY_CD: '지급 방식',SALE_PARTNER_SQ: '매출처', BUY_PARTNER_SQ: '매입처', CLIENT_NM: '고객사', PRJ_NM: '프로젝트', WORK_AREA: '근무지역', GRADE_CD: '등급', START_DT: '투입일', END_DT: '철수일',
		PROB_END_DT: '수습해제일', SALE_PRICE: '매출단가', COST_PRICE: '계약단가', MEMO: '메모', OFFICE_YN: '내근직', REST_FROM_DT: '휴직 시작일', REST_TO_DT: '휴직 종료일', NEW: '등록', DELETE: '삭제', SALE_ADJ: '실매출 조정', BASE_ADJ: '기본급 조정', NOTE: '기록' };
	var today = moment().startOf('day'), YM = moment().format('YYYY-MM');
	var SIDO = { '서울특별시': '서울', '서울시': '서울', '부산광역시': '부산', '대구광역시': '대구', '인천광역시': '인천', '광주광역시': '광주', '대전광역시': '대전', '울산광역시': '울산', '세종특별자치시': '세종',
		'경기도': '경기', '강원도': '강원', '강원특별자치도': '강원', '충청북도': '충북', '충청남도': '충남', '전라북도': '전북', '전북특별자치도': '전북', '전라남도': '전남', '경상북도': '경북', '경상남도': '경남', '제주특별자치도': '제주' };

	$(function() {
		// 매출·매입 현황의 팝업에서 열 때: ?open=투입번호(상세) · ?add=1(투입 추가) · ?view=timeline
		load(function() {
			if (PAY_MODE) {
				// 매출·매입 현황 등에서 열 때: ?open=직원번호(급여 상세) · &tab=3 메모 · &tab=4 수정이력 · ?import=1(공제 불러오기)
				var po = /[?&]open=(\d+)\b/.exec(payQuery), pt = /[?&]tab=(\d)\b/.exec(payQuery);
				if (po) payPop(+po[1], pt ? +pt[1] : 0); else if (/[?&]import=1\b/.test(payQuery)) payPop(0, 0, true);
				return;
			}
			var q = location.search, o = /[?&]open=(\d+)\b/.exec(q), x = o && data.all.filter(function(d) { return d.DEPLOY_SQ === +o[1]; })[0];
			if (/[?&]view=timeline\b/.test(q)) $('[data-view=timeline]').click();
			// ?staff=직원번호: 다른 화면의 공통 직원 팝업(boStaffPop). 그 사람의 진행 중(없으면 마지막) 투입 건으로 열고, 투입 건이 없으면 인사카드만
			var so = /[?&]staff=(\d+)\b/.exec(q);
			if (so && !x) {
				var mine = data.all.filter(function(d) { return d.STAFF_SQ === +so[1]; }).sort(function(a, b) { return String(b.START_DT).localeCompare(String(a.START_DT)); });
				x = mine.filter(function(d) { return !moment(d.START_DT).isAfter(today) && (!d.END_DT || !moment(d.END_DT).isBefore(today)); })[0] || mine[0];
				if (!x) { location.replace('/admin/staff/openStaffList.do?STAFF_SQ=' + so[1] + '&embed=1&popup=1'); return; }
			}
			if (x) openDetail(x); else if (/[?&]add=1\b/.test(q)) $('#btnAdd').click();
		});
		if (PAY_MODE) payModeInit();
		$('#xlBtns').append(xlDrive.buttons(XL_MAIN));
		refLoad('/admin/deploy', function() {
			if (data) render();
			dueLoad();
			// 지급·지급 안 함 뒤 상세 팝업의 추천인 칸·카드·건수도 새로
			var d = window.dpCurDetail;
			if (d && $('#detailModal').is(':visible')) {
				refByCell($('#refBy').empty(), d.STAFF_SQ, d.STAFF_NM);
				refPickCell($('#refPick').empty(), d.STAFF_SQ, d.STAFF_NM);
				paintRefCards(d.STAFF_SQ);
				loadPay(render); // 상여(인재추천)가 빠지거나 다시 들어간 급여
			}
		});
		$('#views').on('click', 'button', function() { page = $(this).attr('data-page'); render(); });
		// 시크릿은 꺼진 채 시작(브라우저가 체크 상태를 되살려도 끈다). 켜고 「보기」 저장하면 그 보기를 쓸 때 켜진다(pl-chk, bo-view.js)
		$('#showSecret').prop('checked', false).on('change', function() { render(); });
		$('#keyword').on('input', render);
		$(document).on('change', '.dp-filter', render);
		$('[data-view]').on('click', function() { view = $(this).data('view'); $('[data-view]').removeClass('active'); $(this).addClass('active'); render(); });
		$('#btnDepClose').on('click', function() {
			var m = ym, again = function() { load(); };
			if (!DEP.closed) return bootbox.confirm(dpYmLabel(m) + ' 투입현황을 마감할까요?<div class="small text-muted mt-1">지금 그 달에 걸친 투입 건(사람·단가·날짜·업체)을 그대로 저장해 두고, 뒤에 투입 건을 고쳐도 이 달은 저장한 값으로 보입니다. 마감된 달은 목록에서 고칠 수 없습니다.</div>', function(ok) {
				if (ok) hrPost('/admin/deploy/closeData.do', { YM: m, CLOSE: true }, function() { load(function() { if (ym === m) xlDrive.auto(XL_MAIN); }); });
			});
			var hist = DEP.hist.slice(0, 5).map(function(h) { return dpEsc(h.REG_DT + ' ' + (h.EMPLY_NM || '') + ' ' + (h.ACT_CD === 'CLOSE' ? '마감' : '해제 — ' + (h.REASON || ''))); }).join('<br>');
			bootbox.prompt({ title: dpYmLabel(m) + ' 투입현황 마감 해제 — 해제 사유 (이력에 남습니다)', inputType: 'textarea', message: hist ? '<div class="small text-muted mb-2">' + hist + '</div>' : undefined, callback: function(why) {
				if (why === null) return;
				if (!$.trim(why)) { bootbox.alert('해제 사유를 적어 주세요.'); return false; }
				hrPost('/admin/deploy/closeData.do', { YM: m, CLOSE: false, REASON: why }, again);
			} });
		});
		$('#btnAdd').on('click', function() { if (view !== 'table') $('[data-view=table]').click(); addRow(true); });
		$('#btnManualSort').on('click', function() { setSort('_MANUAL', 1); render(); });
		$('#btnOrigDed').on('click', function() { $('#origDedFile').val('').click(); });
		$('#origDedFile').on('change', function() { if (this.files[0]) origDed(this.files[0]); });
		rowDrag();
		$('#btnResetCols').on('click', function() { saveOrder(''); order = defaultOrder(); setPayAt(null); try { localStorage.removeItem('dpPayOrder'); } catch (e) {} arrangeAll(); });
		$('#ym').val(ym).on('change', function() { if (this.value) { ym = this.value; loadPay(render); } });
		$('#prevYm, #nextYm').on('click', function() { ym = moment(ym + '-01').add(this.id === 'prevYm' ? -1 : 1, 'months').format('YYYY-MM'); $('#ym').val(ym); loadPay(render); });
	});

	// 원본에 공제 넣기(12/7 사용자): 화면 엑셀과 같은 공제값(XL_DED 13칸)을 줄마다 보내고, 서버가 올린 원본의 기준월 시트 공제 칸만 채워 돌려준다
	function origDedRows() {
		var out = [];
		monthGroups(true).forEach(function(g) {
			var ownFirst = g.rows.filter(function(x) { return PAY_OWN.indexOf(x.EMP_TYPE_CD) >= 0; })[0];
			g.rows.forEach(function(r, i) { // xlPay 와 같은 줄 고르기: 본인 계약 첫 줄 = 급여 행, 업체 몫 계약 줄 = 그 줄 값
				var pr = pay.by[r.STAFF_SQ];
				if (!pr) return;
				var m = payParts(r.STAFF_SQ), d = null, own = false;
				if (m) { if (PAY_OWN.indexOf(r.EMP_TYPE_CD) < 0) d = lineOf(r.STAFF_SQ, r); else own = r === ownFirst; }
				else own = i === 0;
				if (!own && !d) return;
				var o = own ? pr : d;
				out.push({ N: r.STAFF_NM, S: String(r.START_DT || '').substring(0, 10), V: XL_DED.map(function(x) { return Number(o[x[0]] || 0); }) });
			});
		});
		return out;
	}
	function origDed(file) {
		var rows = origDedRows();
		if (!rows.length) return bootbox.alert(dpYmLabel(ym) + ' 급여 자료가 없습니다.');
		var form = function() { var fd = new FormData(); fd.append('file', file); fd.append('YM', ym); fd.append('ROWS', JSON.stringify(rows)); return fd; };
		var $wait = bootbox.dialog({ message: '원본을 읽는 중…', closeButton: false });
		$.ajax({ url: '/admin/pay/origDedPreviewData.do', type: 'POST', data: form(), processData: false, contentType: false }).always(function() { $wait.modal('hide'); }).done(function(res) {
			if (res.error) return bootbox.alert(res.error);
			var r = res.result, won = function(v) { return v === null || v === undefined ? '(빈칸)' : dpWon(v); };
			var tbl = function(head, list, cell) { return list.length ? $('<table class="table table-sm table-bordered small mb-2">').append($('<tr>').append(head.map(function(h) { return $('<th>').text(h); })), list.map(function(x) { return $('<tr>').append(cell(x).map(function(v) { return $('<td>').text(v); })); })) : $('<div class="small text-muted mb-2">').text('없음'); };
			var $m = $('<div>').append(
				$('<p class="mb-2">').html('시트 <b></b> 의 공제 칸 <b>' + r.CHANGES.length + '칸</b>을 바꿉니다. 다른 칸·수식·서식은 그대로이고, 원본 파일은 저장하지 않아요.<br><span class="small text-muted">바뀐 칸에는 「[시스템 날짜] 지금 → 넣은 값」 메모를 남겨요. 사람이 쓴 메모가 있으면 그대로 두고 아래에 덧붙여요.</span>').find('b').first().text(r.SHEET).end().end(),
				$('<div class="font-weight-bold small">').text('바뀌는 칸'), $('<div style="max-height:40vh;overflow:auto">').append(tbl(['행', '이름', '칸', '지금', '넣을 값'], r.CHANGES, function(x) { return [x.ROW, x.NAME, x.COL, won(x.OLD), won(x.NEW)]; })),
				$('<div class="font-weight-bold small text-danger">').text('원본에만 있는 줄(시스템 짝 없음 — 그대로 둠)'), tbl(['행', '이름', '투입일'], r.UNMATCHED, function(x) { return [x.ROW, x.NAME, x.START]; }),
				$('<div class="font-weight-bold small text-danger">').text('시스템에만 있는 사람(원본에 줄 없음 — 안 넣음)'), tbl(['이름', '투입일'], r.SYS_ONLY, function(x) { return [x.NAME, x.START]; }),
				r.FORMULAS.length ? [$('<div class="font-weight-bold small text-danger">').text('수식이 있어 바꾸지 않은 칸'), tbl(['행', '이름', '칸'], r.FORMULAS, function(x) { return [x.ROW, x.NAME, x.COL]; })] : null,
				$.trim($('#keyword').val()) ? $('<div class="small text-danger">').text('검색어가 있어 찾은 사람만 넣어요.') : null);
			bootbox.dialog({ title: dpYmLabel(ym) + ' 원본에 공제 넣기 — ' + file.name, size: 'large', message: $m, buttons: {
				cancel: { label: '닫기', className: 'btn-secondary' },
				ok: { label: '채운 파일 받기', className: 'btn-success', callback: function() {
					if (!r.CHANGES.length) { bootbox.alert('바꿀 칸이 없습니다.'); return; }
					var x = new XMLHttpRequest();
					x.open('POST', '/admin/pay/origDedFile.do'); x.responseType = 'blob';
					x.onload = function() {
						if (x.status !== 200) return bootbox.alert('파일을 만들지 못했습니다.');
						var a = document.createElement('a'); a.href = URL.createObjectURL(x.response); a.download = file.name.replace(/(\.xls[xm])$/i, '_공제반영$1');
						document.body.appendChild(a); a.click(); setTimeout(function() { URL.revokeObjectURL(a.href); a.remove(); }, 1000);
					};
					x.send(form());
				} } } });
		}).fail(function() { bootbox.alert('원본을 읽지 못했습니다.'); });
	}

	// 줄 끌기(12/7 사용자): 성명 앞 ⠿ 를 같은 칩 묶음의 다른 사람 줄 위·아래에 놓으면 「직접 순서」로 바뀌고 모든 관리자가 같은 순서를 본다(엑셀도)
	function rowDrag() {
		var dragSq = null, dragChip = null;
		function clr() { $('#dpBody tr').removeClass('dp-drop-t dp-drop-b dp-dragging'); }
		$('#dpBody').on('dragstart', '.dp-grip', function(e) {
			var $tr = $(this).closest('tr'); dragSq = String($tr.attr('data-sq')); dragChip = $tr.attr('data-chip');
			e.originalEvent.dataTransfer.effectAllowed = 'move'; try { e.originalEvent.dataTransfer.setData('text/plain', dragSq); } catch (x) {}
			$tr.addClass('dp-dragging');
		}).on('dragend', '.dp-grip', function() { dragSq = null; clr(); })
		.on('dragover', 'tr[data-chip]', function(e) {
			if (!dragSq || $(this).attr('data-chip') !== dragChip || String($(this).attr('data-sq')) === dragSq) return;
			e.preventDefault(); $('#dpBody tr').removeClass('dp-drop-t dp-drop-b');
			var b = this.getBoundingClientRect(); $(this).addClass(e.originalEvent.clientY > b.top + b.height / 2 ? 'dp-drop-b' : 'dp-drop-t');
		}).on('drop', 'tr[data-chip]', function(e) {
			if (!dragSq || $(this).attr('data-chip') !== dragChip) return;
			e.preventDefault();
			var to = String($(this).attr('data-sq')), below = $(this).hasClass('dp-drop-b'), chip = dragChip, from = dragSq;
			dragSq = null; clr();
			if (to === from) return;
			// 보이는 사람(거르기 뒤) 순서를 바꾸고, 저장된 순서에서 그 사람들 자리에 차례로 채운다(가려진 사람 자리는 그대로)
			var vis = $('#dpBody tr[data-chip="' + chip + '"]').map(function() { return String($(this).attr('data-sq')); }).get().filter(function(s, i, a) { return a.indexOf(s) === i; });
			vis.splice(vis.indexOf(from), 1); vis.splice(vis.indexOf(to) + (below ? 1 : 0), 0, from);
			var full = ((data.rowOrders || {})[chip] || []).slice();
			vis.forEach(function(s) { if (full.indexOf(s) < 0) full.push(s); });
			var k = 0; full = full.map(function(s) { return vis.indexOf(s) >= 0 ? vis[k++] : s; });
			data.rowOrders = data.rowOrders || {}; data.rowOrders[chip] = full;
			setSort('_MANUAL', 1); render();
			$.post('/admin/deploy/saveRowOrderData.do', { CHIP: chip, ORDER: full.join(',') }).fail(function() { bootbox.alert('순서를 저장하지 못했습니다. 새로고침 후 다시 해 주세요.'); });
		});
	}

	// 「⬇ 엑셀」·「☁ 드라이브」: 지금 보이는 표(칸 순서·거르기·합계) 그대로. 투입 현황 탭의 표 보기에서만
	var XL_MAIN = { screen: PAY_MODE ? 'XL_PAY' : 'XL_DEPLOY', title: PAY_MODE ? '급여관리' : '투입현황', ym: function() { return ym; },
		name: function() { return '이에스티_' + ym.substring(0, 4) + '년_' + (PAY_MODE ? '급여관리' : '투입현황') + '_' + Number(ym.substring(5)) + '월'; },
		// 12/4 사용자: 계약 형태별 묶음 + 소계, 접힌 줄(다른 계약)·급여 칸·급여 칸 묶음은 모두 펼친 채로 받는다(받은 뒤 화면은 그대로)
		file: function() {
			if (!mainPage() || view !== 'table' || !$('#dpBody').is(':visible')) return Promise.reject(new Error('투입 현황 탭의 「표」 보기에서 받을 수 있습니다.'));
			var keep = { all: xlOpenAll, po: payOpen, pb: payBand }, t, st = [];
			xlOpenAll = true; payOpen = !!(data && data.canPay); payBand = {};
			payCols().forEach(function(c) { if (c[3]) payBand[c[3][0]] = true; });
			// 줄마다 정산 종류별 값(정산 칸에 실어 둔 것)도 같이 읽는다 — 표를 다시 그리면 사라지므로 표를 읽는 동안에
			// 12/4 사용자: 화면 글자·색을 긁지 않는다. 표에서는 칸 구성(보이는 칸·순서·합계 칸)만 읽고, 줄 값은 데이터(xlData)로 채운다
			var bgBy = {}, lv = [];
			try { render(); t = xlDrive.table($('#dpBody').closest('table'), { skip: function() { return true; } }); bgBy = xlBodyBg(t.cols); var xd = xlData(t.cols); t.rows = xd.rows; t.keys = xd.keys; st = xd.st; lv = xd.lv; }
			finally { xlOpenAll = keep.all; payOpen = keep.po; payBand = keep.pb; render(); }
			var ded = xlDedCols(t, st);
			// 계산 칸은 수식으로(서버 급여 계산과 같은 식: 실지급 = 지급계 − 공제계, 영업이익 = 실매출 − 지급계 − 기타 − 수수료 − 회사부담 − 퇴직적립). 화면 값과 다른 줄은 값 그대로 + 메모
			var P = function(list, sg) { return list.map(function(x) { return sg + 'P_' + x[0]; }); };
			xlDrive.formulas(t, { P_PAY_TOTAL: ['+P_BASE_AMT'].concat(P(PAY_ALLOW, '+')), P_DED_TOTAL: P(ded || PAY_DED, '+'), P_NET: ['+P_PAY_TOTAL', '-P_DED_TOTAL'],
				P_PROFIT: ['+P_REAL_SALE', '-P_PAY_TOTAL', '-P_BUY', '-P_FEE', '-P_COMPANY', '-P_RETIRE_ACC'] });
			// 묶음 순서 = 화면 체크 칩 줄 순서(끌어 바꾼 순서, 12/4 사용자), 칩에 없는 묶음은 기본 순서로 뒤에
			var order = [];
			$('#chks .pl-chip').map(function() { return $(this).children('span').first().text(); }).get()
				.concat(CHIPS.map(function(c) { return c[1]; }), ['내근직', '휴직중', '대기중', '투입예정', '퇴사자', '퇴직금'])
				.forEach(function(k) { if (k && order.indexOf(k) < 0) order.push(k); });
			// 12/4 사용자: 수당·공제·손익 칸 묶음마다 바탕색(머리글은 진하게), 대기중 사람 줄은 줄 전체 회색, 성명까지 틀고정
			var BAND = { a: ['#e7f5ff', '#a5d8ff'], d: ['#fff0f6', '#fcc2d7'], p: ['#ebfbee', '#b2f2bb'] }, bandOf = function(k) { var c = payCols().filter(function(c) { return c[0] === k; })[0]; return c && BAND[c[2]] ? BAND[c[2]] : /^P_\w+_SETTLE$/.test(k) ? BAND.d : null; };
			// 머리글 색: 화면 머리글 바탕 그대로(12/7 사용자: 화면 표와 똑같이), 화면에 색이 없는 급여 칸 묶음은 묶음 색
			var headBg = t.cols.map(function(k, i) { var b = bandOf(k); return (t.headBg && t.headBg[i]) || (b ? b[1] : ''); });
			// 칸 바탕: 화면 표 그 칸의 바탕색(12/7 사용자: 화면과 똑같이), 화면에 색이 없으면 급여 칸 묶음 색
			xlDrive.paint(t, t.cols.map(function(k) { var b = bandOf(k); return bgBy[k] || (/^P_\w+_SETTLE$/.test(k) && bgBy.P__SETTLE) || (b ? b[0] : null); }), function(i) { return t.keys[i] === '대기중' || t.keys[i] === '투입예정' ? '#dee2e6' : null; }); // 대기중·투입예정 줄은 줄 전체 회색
			// 기준월 퇴사자 줄: 화면처럼 투입 칸(급여 칸 빼고) 전체 빨간 바탕
			t.rows.forEach(function(r, i) { if (lv[i]) r.forEach(function(c, j) { if (/^P_/.test(t.cols[j]) || (c && (c.bg === XL_PART || c.bg === XL_EMPTY))) return; /* 일할 칸 노랑·빈 금액 칸 회색은 그대로 */ if (c === null || typeof c !== 'object') c = r[j] = { v: c }; c.bg = '#fde2e1'; }); });
			return xlDrive.grid([{ name: (PAY_MODE ? '급여 ' : '투입 ') + ym, title: moment(ym + '-01').format('YYYY년 M월') + ' ' + (PAY_MODE ? '급여관리' : '투입현황') + (pay.closed ? '' : ' (마감 전 값)'), head: t.head, headBg: headBg, freeze: t.cols.indexOf('STAFF_NM') + 1, rows: xlDrive.grouped(t, order), sum: t.sum }], XL_MAIN.name());
		} };
	var xlOpenAll = false; // 엑셀 받는 동안만 true: 모든 사람의 다른 계약 줄을 편다
	// 엑셀 공제 칸 순서(12/4 사용자: 세무 대장에 복사·붙여넣기하므로 이 순서 그대로). 정산은 종류별 칸. 국민연금·고용보험 정산은 그 달에 값이 있을 때만 맨 뒤에
	var XL_DED = [['NP_AMT', '국민연금'], ['HI_AMT', '건강보험'], ['EI_AMT', '고용보험'], ['LTC_AMT', '장기요양'], ['IT_AMT', '소득세'], ['LIT_AMT', '지방소득세'], ['HI_SETTLE', '건보정산'],
		['LTC_SETTLE', '장기요양정산'], ['ACC_AMT', '산재'], ['MUTUAL_AMT', '상조회비'], ['ETC_DED', '기타공제'], ['IT_SETTLE', '소득세정산'], ['LIT_SETTLE', '지방소득정산']];
	// 화면 표(t)의 공제 칸들을 XL_DED 순서로 바꿔 끼운다. st[줄] = 정산 종류별 값(정산 칸 없는 줄은 null → 빈 칸). 공제 칸이 안 보이면 그대로(null)
	function xlDedCols(t, st) {
		var dedKeys = PAY_DED.map(function(x) { return 'P_' + x[0]; }), at = t.cols.map(function(k, i) { return dedKeys.indexOf(k) >= 0 ? i : -1; }).filter(function(i) { return i >= 0; });
		if (t.cols.indexOf('P__SETTLE') < 0 || !at.length) return null;
		var list = XL_DED.concat([['NP_SETTLE', '국민연금정산'], ['EI_SETTLE', '고용보험정산']].filter(function(x) { return st.some(function(s) { return s && s[x[0]]; }); }));
		var spec = [];
		t.cols.forEach(function(k, i) {
			if (i === at[0]) list.forEach(function(x) { var oi = t.cols.indexOf('P_' + x[0]); spec.push(oi >= 0 ? { i: oi } : { k: x[0], nm: x[1] }); });
			if (dedKeys.indexOf(k) < 0) spec.push({ i: i });
		});
		var sum = spec.map(function(x, j) { return x.k || t.sum.indexOf(x.i) >= 0 ? j : -1; }).filter(function(j) { return j >= 0; });
		var stHb = (t.headBg || [])[t.cols.indexOf('P__SETTLE')] || '';
		t.headBg = spec.map(function(x) { return x.k ? stHb : (t.headBg || [])[x.i] || ''; }); // 새 정산 칸 머리글은 화면 정산 칸 색
		t.head = spec.map(function(x) { return x.k ? x.nm : t.head[x.i]; });
		t.cols = spec.map(function(x) { return x.k ? 'P_' + x.k : t.cols[x.i]; });
		t.rows = t.rows.map(function(r, ri) { return spec.map(function(x) { return x.k ? (st[ri] ? Number(st[ri][x.k] || 0) : '') : r[x.i]; }); });
		t.sum = sum;
		// 칸 이름은 주신 이름대로(화면 머리글과 다른 것: 건보정산 등)
		list.forEach(function(x) { var j = t.cols.indexOf('P_' + x[0]); if (j >= 0) t.head[j] = x[1]; });
		return list;
	}
	// 엑셀 묶음 이름: 계약 형태(형태 칩 이름), 내근·휴직·대기·투입예정 줄은 그 이름
	function xlRowGroup(r, g, xg) {
		var k = chipOf(effType(r)), c = CHIPS.filter(function(c) { return c[0] === k; })[0];
		return c && k !== chipOf(effType(g.top)) ? c[1] : xg;
	}
	// ── 엑셀 줄 값(12/4 사용자: 화면을 읽지 않고 데이터로) ──
	// 계약마다 한 줄 · 모든 줄에 이름. 급여는 본인 계약 첫 줄에, 업체 몫 계약 줄(P4H·외부)은 그 계약 값. 한 줄 안에서 실매출 − 지급계 − 기타 − 수수료 − 회사부담 − 퇴직적립 = 영업이익
	// 색은 칸 묶음 색(paint)만 + 음수 빨강 · 일할 노랑 · 합계 칸 굵게. cols = 표 머리글 칸 키(보이는 칸·순서)
	var XL_PART = '#fff3bf', XL_NEG = '#c0392b', XL_GREY = '#868e96', XL_EMPTY = '#dee2e6', /* 무채색 판정(plain) 밖이라 칸 묶음 색에 덮이지 않는다 */ XL_MONEY = ['SALE_PRICE', 'REAL_SALE', 'COST_PRICE'];
	// 화면 표 칸마다 칸 자체 바탕색(매출단가·실매출·계약단가·급여 칸 묶음). 칸 하나를 빈 시험 줄에 복사해 읽는다 —
	// 노랑(일할·확인 강조)·틀고정·줄 단위 색(퇴사자·퇴직금·선택) 같은 상태 색은 빼고 칸 색만(12/7 사용자: 노란색은 강조만)
	function xlBodyBg(cols) {
		var out = {}, $probe = $('<tr>').appendTo('#dpBody');
		cols.forEach(function(k) {
			var td = $('#dpBody td[data-c="' + k + '"]').get(0);
			if (!td) return;
			var $c = $('<td>').attr({ 'data-c': k, 'class': (td.className || '').split(/\s+/).filter(function(x) { return /^(dp-pay|dp-num|a|d|p)$/.test(x); }).join(' ') }).appendTo($probe);
			var m = /rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?/.exec(getComputedStyle($c[0]).backgroundColor);
			if (!m || m[4] === '0') return;
			var c = [m[1], m[2], m[3]].map(Number);
			if (Math.min.apply(null, c) > 240 && Math.max.apply(null, c) - Math.min.apply(null, c) < 8) return; // 흰·아주 옅은 회색
			out[k] = '#' + c.map(function(x) { return ('0' + x.toString(16)).slice(-2); }).join('');
		});
		$probe.remove();
		return out;
	}
	function xlData(cols) {
		var rows = [], keys = [], st = [], lv = [], sv = [], tp = [], cur = null;
		function push(vals, key, settle, leaving) {
			rows.push(cols.map(function(k) { return vals[k] === undefined ? '' : vals[k]; })); keys.push(key); st.push(settle || null); lv.push(!!leaving);
			sv.push(cur ? sortVal(cur) : ''); tp.push(cur ? cur.top : {});
		}
		sortGroups(monthGroups()).forEach(function(g) {
			var xg = xlGroupOf(g), ownFirst = g.rows.filter(function(x) { return PAY_OWN.indexOf(x.EMP_TYPE_CD) >= 0; })[0];
			g.rows.forEach(function(r, i) {
				var v = xlInfo(r, g, i > 0), p = g.kind === 'FUTURE' ? { v: {} } : xlPay(r, g, i, ownFirst), key = i ? xlRowGroup(r, g, xg) : xg;
				cur = key === xg ? g : $.extend({}, g, { top: r }); // 다른 묶음으로 간 줄(기타계약 등)은 그 줄 값으로 정렬
				push($.extend(v, p.v), key, p.st, leaveDt(r).substring(0, 7) === ym);
			});
			cur = g;
			if (g.kind !== 'FUTURE') sevOf(g.top.STAFF_SQ).forEach(function(s) { push(xlSev(s), xg); });
		});
		cur = null;
		var all = {}, q = $.trim($('#keyword').val() || '');
		monthGroups(true).forEach(function(g) { all[g.top.STAFF_SQ] = 1; });
		(pay.sev || []).filter(function(s) { return !all[s.STAFF_SQ] && (!q || String(s.STAFF_NM).indexOf(q) >= 0); }).forEach(function(s) { push(xlSev(s), '퇴직금'); });
		// 묶음 안은 화면 정렬(칸·방향)대로(12/7 사용자). 다른 묶음에서 옮겨 온 줄도 섞여 정렬된다. 같은 값이면 원래 순서(한 사람 줄은 붙어 있게)
		var first = {};
		keys.forEach(function(k, i) { if (!(k in first)) first[k] = i; });
		var idx = rows.map(function(x, i) { return i; }).sort(function(a, b) {
			if (keys[a] !== keys[b]) return first[keys[a]] - first[keys[b]];
			var x = sv[a], y = sv[b];
			return secretFirst(tp[a], tp[b]) || sortDir * (typeof x === 'number' && typeof y === 'number' ? x - y : String(x).localeCompare(String(y), 'ko', { numeric: true })) || a - b;
		});
		var pick = function(arr) { return idx.map(function(i) { return arr[i]; }); };
		return { rows: pick(rows), keys: pick(keys), st: pick(st), lv: pick(lv) };
	}
	// 퇴사일: 인사카드 퇴사일. 기준월에 아니면 계약직 끊김(12/7 사용자) — 정규·수습 아닌 투입이 기준월에 끝나고 다음 날 이어지는 투입이 없으면 끝난 날(재입사로 인사카드가 덮인 사람)
	function leaveDt(r) {
		if (r._NEWC) return '';
		var card = String(r.LEAVE_DT || staffOf(r.STAFF_SQ).LEAVE_DT || '').substring(0, 10);
		return card.substring(0, 7) === ym ? card : (gapLeave()[r.STAFF_SQ] || card);
	}
	var GAP = {};
	function gapLeave() {
		if (GAP.ym === ym && GAP.all === data.all && GAP.n === data.all.length) return GAP.m;
		var by = {}, m = {}, today = moment().format('YYYY-MM-DD');
		data.all.forEach(function(x) { if (!x.PSEUDO) (by[x.STAFF_SQ] = by[x.STAFF_SQ] || []).push(x); });
		Object.keys(by).forEach(function(sq) {
			by[sq].forEach(function(x) {
				var end = String(x.END_DT || '').substring(0, 10);
				if (end.substring(0, 7) !== ym || end >= today || /^(REGULAR|PROBATION)$/.test(x.EMP_TYPE_CD)) return; // 아직 안 끝난 계약(연말 갱신 전)은 퇴사로 안 봄
				var next = moment(end).add(1, 'days').format('YYYY-MM-DD');
				var goesOn = by[sq].some(function(y) { return y !== x && String(y.START_DT || '').substring(0, 10) <= next && (!y.END_DT || String(y.END_DT).substring(0, 10) >= next); });
				if (!goesOn && (!m[sq] || end > m[sq])) m[sq] = end;
			});
		});
		GAP = { ym: ym, all: data.all, n: data.all.length, m: m };
		return m;
	}
	function xlNum(v, opt) { var n = Number(v || 0), o = $.extend({ v: n }, opt || {}); if (n < 0) o.fg = XL_NEG; return o; }
	// 상태 글: 휴직중·대기중(statusCell 과 같은 글), 내근·휴가 표시(leaveMarks 와 같은 글)
	function xlStatus(g, r) {
		if (g.kind === 'REST') { var x = restOf(r.STAFF_SQ) || r; return '휴직중 ' + [x.REST_NM || x.PRJ_NM || '휴직', shortDt(x.REST_FROM_DT) + ' ~ ' + shortDt(x.REST_TO_DT)].join(' / '); }
		var o = g.idle;
		return '대기중 ' + (o.kind === 'FUTURE' ? shortDt(o.future.START_DT) + ' 투입 예정' : o.kind === 'WAIT' ? shortDt(moment(o.last.END_DT).add(1, 'days')) + ' ~' : '입사 후 투입 전');
	}
	function xlLeaves(g) { var $t = $('<td>'); leaveMarks($t, g); return $t.children().map(function() { return $.trim($(this).text().replace(/[🏖👶]/gu, '')); }).get().join(' · '); }
	// 투입 칸(사람·계약 정보)
	function xlInfo(r, g, child) {
		var o = {}, s = r.PSEUDO ? null : saleOf(r), p = probInfo(r), lv = child ? '' : xlLeaves(g), stt = !child && (g.kind === 'REST' || g.kind === 'IDLE') ? xlStatus(g, r) : '';
		o.STAFF_NM = r.STAFF_NM;
		o.EMP_TYPE_CD = (p ? typeName('REGULAR') + '(' + p.text + ')' : typeLabel(r)) + (r.EMP_TYPE_CD === 'EXTERNAL_MCS' && r.BUY_PARTNER_NM ? ' ' + r.BUY_PARTNER_NM : '') + (PAY_MODE && !child ? [stt, lv].filter(Boolean).map(function(x) { return ' ' + x; }).join('') : '');
		o.PRJ_NM = [stt || r.PRJ_NM || '', lv, g.kind === 'FUTURE' ? moment(r.START_DT).format('M/D') + ' 투입예정' : ''].filter(Boolean).join(' · ');
		o.SALE_PARTNER_NM = r.SALE_PARTNER_NM || ''; o.BUY_PARTNER_NM = r.BUY_PARTNER_NM || '';
		o.GRADE_CD = r.GRADE_CD ? hrCodeName('HR_DEPLOY_GRADE', r.GRADE_CD) : '';
		var ld = leaveDt(r);
		o.LEAVE_DT = ld && ld.substring(0, 7) === ym ? { v: ld, fg: '#c92a2a', b: true } : ld; // 화면처럼 기준월 퇴사는 빨강
		o.JOIN_DT = r.JOIN_DT || ''; o.START_DT = r.START_DT || ''; o.END_DT = r.END_DT || '';
		o.REMAIN = remain(r).text;
		var dn = r.PSEUDO ? 0 : deployDays(r), dt = moment(ym + '-01').daysInMonth();
		o.DEPLOY_DAYS = dn && dn < dt ? { v: dn + '/' + dt + '일', bg: XL_PART } : dn ? dn + '/' + dt + '일' : '';
		o.SALE_PRICE = s && s.net ? s.net : '';
		o.REAL_SALE = s && (s.net || s.adj) ? $.extend({ v: s.amt }, s.days < s.total ? { bg: XL_PART } : {}, s.adj ? { n: '실매출 조정 ' + (s.adj.amt > 0 ? '+' : '') + dpWon(s.adj.amt) + ' · ' + s.adj.why } : {}) : ''; // 일할 계산된 실매출은 노랑(12/7 사용자)
		// 화면처럼: 기준월 신규 투입은 성명·프로젝트·투입일 노랑, 기준월 철수는 철수일 빨강
		var IN = { bg: '#fff3c4', fg: '#7a5600', b: true };
		if (String(r.START_DT || '').substring(0, 7) === ym && !r.PSEUDO) { o.START_DT = $.extend({ v: o.START_DT }, IN); o.PRJ_NM = $.extend({ v: o.PRJ_NM }, IN); if (!child) o.STAFF_NM = $.extend({ v: o.STAFF_NM }, IN); }
		if (String(r.END_DT || '').substring(0, 7) === ym) o.END_DT = { v: o.END_DT, bg: '#fde2e1', fg: '#a32020', b: true };
		o.COST_PRICE = r.PSEUDO || !Number(r.COST_PRICE) ? '' : Number(r.COST_PRICE);
		o.CLIENT_NM = r.STATE === 'WAIT' ? '' : r.CLIENT_NM || '';
		o.WORK_AREA = (r.WORK_AREA || '') + (farFrom(r.HOME_ADDR, r.WORK_AREA) ? ' 원거리' : '');
		o.TENURE = tenure(r.JOIN_DT); o.HOME_AREA = area(r.HOME_ADDR);
		if (!child) { // 사람 단위 글은 첫 줄에만(두 번 세지 않게)
			var mc = Number(counts(data.memoCounts)[r.STAFF_SQ] || 0), hc = Number(counts(data.chgCounts)[r.STAFF_SQ] || 0);
			o.MEMOS = mc || ''; o.HIST = hc || ''; o.PRJ = prjCount(r.STAFF_SQ) || '';
			var by = REF.ready && REF.byPerson[r.STAFF_SQ];
			o.REF_BY = by && by.REFERRER_SQ ? by.REFERRER_NM || '' : '';
			o.REF_PICK = REF.ready ? (REF.byRef[r.STAFF_SQ] || []).map(function(l) { return l.STAFF_NM; }).join(', ') : '';
		}
		XL_MONEY.forEach(function(k) { if (o[k] === '') o[k] = { v: '', bg: XL_EMPTY }; }); // 12/7 사용자: 비어 있는 금액 칸은 회색(화면과 같게)
		return o;
	}
	// 급여 칸. 본인 계약 첫 줄(업체 몫 줄이 없으면 사람 첫 줄) = 사람 급여, 업체 몫 계약 줄 = 그 계약 값, 그 밖의 줄 = 빈 칸
	function xlPay(r, g, i, ownFirst) {
		var sq = r.STAFF_SQ, pr = pay.by[sq], out = { v: {} }, v = out.v;
		if (!pr) return out;
		var m = payParts(sq), d = null, own = false;
		if (m) { if (PAY_OWN.indexOf(r.EMP_TYPE_CD) < 0) d = lineOf(sq, r); else own = r === ownFirst; }
		else own = i === 0;
		if (!own && !d) return out;
		var o = own ? pr : d, num = function(x) { return Number(x || 0); };
		var dets = own ? (pr.DETAILS || []).filter(function(x) { return PAY_OWN.indexOf(x.DEPLOY_TYPE) >= 0; }) : [d];
		if (own && !dets.length) dets = pr.DETAILS || [];
		var n = own ? unionDays(dets, ym) : num(d.WORK_DAYS), tot = dets.length ? num(dets[0].TOTAL_DAYS) : 0, part = n && tot && n < tot;
		var dayTxt = function(n, tot, empty) { return n && tot && n < tot ? { v: n + '/' + tot + '일', bg: XL_PART } : n ? (tot ? n + '/' + tot + '일' : n + '일') : empty; };
		v.P_DAYS = dayTxt(n, tot, own ? '대기' : '');
		v.P_EMP_DAYS = own ? dayTxt(num(pr.EMP_DAYS), num(pr.TOTAL_DAYS), '') : v.P_DAYS; // 근무일수 = 급여 일할
		payCols().forEach(function(c) {
			var k = c[0], f = k.substring(2);
			if (v[k] !== undefined || /^P_(TOG|DAYS|EMP_DAYS)$/.test(k)) return;
			if (PAY_ALLOW.concat(PAY_DED).some(function(a) { return a[0] === f; }) && f !== '_SETTLE') v[k] = xlNum(o[f]);
		});
		var adj = own ? baseAdjOf(pr, !!m) : { amt: num(d.BASE_ADJ), why: d.BASE_ADJ_REASON || '' };
		var payPart = own ? num(pr.EMP_DAYS) && num(pr.TOTAL_DAYS) && num(pr.EMP_DAYS) < num(pr.TOTAL_DAYS) : part; // 화면처럼 급여 일할(근무일수)일 때만 노랑
		v.P_BASE_AMT = xlNum(o.BASE_AMT, $.extend(payPart ? { bg: XL_PART } : {}, adj.amt ? { n: '기본급 조정 ' + (adj.amt > 0 ? '+' : '') + dpWon(adj.amt) + (adj.why ? ' · ' + adj.why : '') } : {}));
		if (own && payPart && num(o.MEAL_AMT) && /^(REGULAR|PROBATION)$/.test(pr.EMP_TYPE_CD)) v.P_MEAL_AMT = xlNum(o.MEAL_AMT, { bg: XL_PART }); // 화면처럼 식대 일할도 노랑
		v.P__SETTLE = xlNum(dpSettleSum(o));
		out.st = DP_SETTLE.reduce(function(s, x) { s[x[0]] = num(o[x[0]]); return s; }, {});
		v.P_PAY_TOTAL = xlNum(o.PAY_TOTAL, { b: true }); v.P_DED_TOTAL = xlNum(o.DED_TOTAL, { b: true });
		if (own) {
			v.P_NET = xlNum(pr.NET, $.extend({ b: true }, pr.CLAIM_AMT ? { n: (/^배우자/.test(pr.CLAIM_HOW) ? '배우자 출산휴가' : '출산휴가') + ': 나라 지원금(대위신청) ' + dpWon(pr.CLAIM_AMT) + ' / 급여대장 차인지급 ' + dpWon(num(pr.NET) - num(pr.CLAIM_AMT)) } : {}));
			if (pr.DELTA_PCT !== undefined) v.P_DELTA = $.extend({ v: (pr.DELTA_PCT > 0 ? '+' : '') + pr.DELTA_PCT + '%' }, Math.abs(pr.DELTA_PCT) >= 10 ? { fg: XL_NEG } : {});
			v.P_REAL_SALE = xlNum(m ? pr.OWN_SALE : pr.REAL_SALE); v.P_BUY = xlNum(m ? pr.OWN_BUY : pr.BUY); v.P_FEE = xlNum(m ? pr.OWN_FEE : pr.FEE);
			v.P_COMPANY = xlNum(pr.COMPANY); v.P_RETIRE_ACC = xlNum(pr.RETIRE_ACC);
			v.P_PROFIT = pr.OFFICE ? { v: '내근 제외', fg: XL_GREY } : xlNum(m ? num(pr.OWN_SALE) - num(pr.PAY_TOTAL) - num(pr.COMPANY) - num(pr.RETIRE_ACC) - num(pr.OWN_BUY) - num(pr.OWN_FEE) : pr.PROFIT, { b: true });
			v.P_FLAG = (pr.FLAGS || []).map(function(f) { return f.L || f.K; }).join(', ');
			v.P_LINK = [num(pr.MEMO_CNT) ? '메모 ' + pr.MEMO_CNT : '', num(pr.CHG_CNT) ? '이력 ' + pr.CHG_CNT : ''].filter(Boolean).join(' · ');
		} else {
			var lp = d.PAY_TOTAL === undefined ? num(d.BASE_AMT) : num(d.PAY_TOTAL);
			v.P_NET = xlNum(d.NET === undefined ? lp : d.NET, { b: true });
			v.P_REAL_SALE = xlNum(d.REAL_SALE);
			v.P_PROFIT = xlNum(num(d.REAL_SALE) - lp, { b: true });
		}
		return out;
	}
	// 퇴직금 줄(sevRow 와 같은 값)
	function xlSev(s) {
		var ded = Number(s.IT_AMT || 0) + Number(s.LIT_AMT || 0);
		return { STAFF_NM: s.STAFF_NM, EMP_TYPE_CD: s.KIND_CD === 'MID' ? '중간정산' : '퇴직', JOIN_DT: s.START_DT + ' ~ ' + s.END_DT, PRJ_NM: sevKind(s) + (s.PAY_DT ? ' · 지급 ' + s.PAY_DT : '') + (s.MEMO ? ' · ' + s.MEMO : ''),
			P_EMP_DAYS: sevSpan(s), P_BASE_AMT: xlNum(s.AMT), P_PAY_TOTAL: xlNum(s.AMT, { b: true }), P_IT_AMT: xlNum(s.IT_AMT), P_LIT_AMT: xlNum(s.LIT_AMT), P_DED_TOTAL: xlNum(ded, { b: true }), P_NET: xlNum(s.NET, { b: true }),
			P_PROFIT: { v: '—', n: '퇴직금은 영업이익에서 빼지 않습니다(매달 퇴직적립으로 이미 뺐음)' } };
	}
	function xlGroupOf(g) {
		var k = { OFFICE: '내근직', REST: '휴직중', IDLE: '대기중', FUTURE: '투입예정', LEAVE: '퇴사자' }[g.kind];
		if (k) return k;
		var c = CHIPS.filter(function(c) { return c[0] === chipOf(effType(g.top)); })[0];
		return c ? c[1] : '기타';
	}

	function load(after) {
		hrPost('/admin/deploy/deployListData.do', {}, function(res) {
			data = res.data;
			DEP.live = null; // 새로 읽은 값이 지금 값
			hrSetCodes(data.codes);
			// 급여 모드의 칸 순서는 따로 저장한다(급여 달 자료와 같이 온다, loadPay)
			applyOrder(lsOrder() || (PAY_MODE ? payColumns || [] : data.columns || [])); // 보기에 담긴 칸 순서(이 브라우저 col: 값)가 먼저, 없으면 계정 저장값
			$('.dp-pay-only').toggle(!!data.canPay);
			if (window.dpCurDetail) $('#dTabRaiseLi').toggle(!!data.canPay && PAY_SAL(dpCurDetail.EMP_TYPE_CD));
			arrangeTabs(data.detailTabs || []);
			$('#staffList').remove();
			var $dl = $('<datalist id="staffList">').appendTo('body');
			data.staff.forEach(function(s) { $dl.append($('<option>').val(staffLabel(s))); });
			// 시크릿 계정에게만 서버가 secretViewer 와 시크릿 행(SECRET)을 준다
			$('#secretBox').prop('hidden', !data.secretViewer);
			$('#secretCnt').text(data.staff.filter(function(s) { return s.SECRET; }).length);
			loadPay(function() { render(); if (after) after(); });
		});
	}
	// 12/24: 다른 탭·공통 직원 팝업에서 저장·삭제하면(include_bottom 이 boChangedAt 을 남김) 이 화면도 다시 읽는다.
	// 팝업·확인창이 열려 있거나, 새 줄·칸을 고치는 중이거나, 화면이 가려져 있으면 끝날 때까지 기다린다(홈과 같은 방식)
	var stale = false;
	if (!document.documentElement.classList.contains('in-pop')) {
		window.addEventListener('storage', function(e) { if (e.key === 'boChangedAt') stale = true; });
		setInterval(function() {
			if (!stale || document.hidden || !window.innerWidth || $('.modal.show, tr.dp-edit').length || $(document.activeElement).is('input, select, textarea')) return;
			stale = false;
			load();
		}, 2000);
	}

	// ── 급여 칸 묶음: 기준월 급여(급여관리와 같은 데이터·같은 시크릿 규칙)를 사람 단위로 표 오른쪽에 붙인다. 급여 권한이 있을 때만 ──
	var pay = { by: {}, closed: false }, payOpen = false, payBand = {}, payColumns = null;
	try { payOpen = localStorage.getItem('dpPay') === 'on'; } catch (e) {}
	if (PAY_MODE) payOpen = true;
	// 저장된 칸 순서를 지금 보이는 칸에 맞춘다. 저장에 없는 새 칸은 기본 순서에서 바로 앞 칸 뒤에 끼운다
	function applyOrder(list) {
		order = list.filter(function(k) { return visibleCols().some(function(c) { return c[0] === k; }); });
		defaultOrder().forEach(function(k, i, all) { if (order.indexOf(k) < 0) order.splice(i ? order.indexOf(all[i - 1]) + 1 : 0, 0, k); });
	}
	// 급여관리와 같은 칸. 정산은 합계만(칸별 정산은 급여 상세에서)
	var PAY_ALLOW = [['MEAL_AMT', '식대'], ['RESEARCH_AMT', '연구비'], ['DRIVE_AMT', '운전보조'], ['CHILD_AMT', '자녀보육'], ['BONUS_AMT', '상여'], ['FUEL_AMT', '유류비']];
	var PAY_DED = [['NP_AMT', '국민연금'], ['HI_AMT', '건강보험'], ['LTC_AMT', '장기요양'], ['EI_AMT', '고용보험'], ['ACC_AMT', '산재'], ['IT_AMT', '소득세'], ['LIT_AMT', '지방소득세'], ['_SETTLE', '정산'], ['MUTUAL_AMT', '상조회비'], ['ETC_DED', '기타공제']];
	var PAY_PL = [['REAL_SALE', '실매출'], ['BUY', '기타'], ['FEE', '수수료'], ['COMPANY', '회사부담'], ['RETIRE_ACC', '퇴직적립']];
	var PAY_OWN = ['REGULAR', 'PROBATION', 'SPECIAL', 'FREE', 'FEE_FREE', 'REF_FREE', 'BIZ', 'EMP_INS'];
	// ── 투입현황 마감(12/7 사용자): 마감된 달은 마감 때 저장한 그 달 투입 건·월별 단가로 그린다(뒤에 투입 건을 고쳐도 그대로). 그 달은 고칠 수 없다 ──
	var DEP = { closed: false, live: null, info: null, hist: [] };
	function depSnap(want, next) {
		if (!DEP.live) DEP.live = { all: data.all, prices: data.prices };
		data.all = DEP.live.all; data.prices = DEP.live.prices; DEP.closed = false; DEP.info = null; DEP.hist = [];
		var info = (data.depClosed || {})[want];
		if (!info) return next();
		hrPost('/admin/deploy/closeSnapData.do', { YM: want }, function(res) {
			if (want !== ym) return;
			var s = res.result, ids = {}, f = moment(want + '-01'), l = f.clone().endOf('month');
			s.all.forEach(function(x) { ids[x.DEPLOY_SQ] = 1; });
			// 그 달에 걸친 건은 저장 값으로 바꾸고(마감 뒤 새로 넣거나 날짜가 바뀌어 걸치게 된 건은 뺀다), 다른 달 건은 지금 값 그대로
			data.all = DEP.live.all.filter(function(x) { return !ids[x.DEPLOY_SQ] && (moment(x.START_DT).isAfter(l) || (x.END_DT && moment(x.END_DT).isBefore(f))); }).concat(s.all);
			data.prices = $.extend({}, DEP.live.prices, s.prices);
			DEP.closed = true; DEP.info = info; DEP.hist = s.history || [];
			next();
		}, next);
	}
	function depHead() {
		if (PAY_MODE) return;
		$('#depStatus').text(DEP.closed ? '마감' : '작성중').attr('class', 'dp-pill ' + (DEP.closed ? 'ok' : 'warn')).attr('title', DEP.info ? DEP.info.CLOSE_DT + ' ' + (DEP.info.EMPLY_NM || '') + ' 마감' : '');
		$('#btnDepClose').text(DEP.closed ? '마감 해제' : '마감');
		$('#btnAdd').prop('disabled', DEP.closed).attr('title', DEP.closed ? '마감된 달입니다. 마감을 해제한 뒤 추가해 주세요.' : '');
	}
	function loadPay(done) {
		var want = ym;
		depSnap(want, function() { if (want === ym) { depHead(); loadPay0(done); } });
	}
	function loadPay0(done) {
		var want = ym;
		if (!data.canPay) return done();
		hrPost('/admin/pay/monthData.do', { YM: want }, function(res) {
			if (want !== ym) return; // 그사이 달을 또 바꿨으면 나중 응답이 그린다
			pay = { by: {}, closed: !!res.result.closed, sev: res.result.SEVERANCE || [] };
			res.result.rows.forEach(function(r) { pay.by[r.STAFF_SQ] = r; });
			if (PAY_MODE) {
				if (!payColumns) { payColumns = res.result.columns || []; applyOrder(lsOrder() || payColumns); }
				payHead(res.result);
			}
			done();
		}, function() { pay = { by: {}, closed: false }; done(); });
	}
	// ── 급여 모드(급여관리) 전용: 지급일자·마감·공제 불러오기·급여 상세 팝업(합계는 머리글 합계 줄로) ──
	function payModeInit() {
		$('body').addClass('pay-mode');
		$('#keyword').attr('placeholder', '성명');
		$('#payDt').on('change', function() { if (this.value) hrPost('/admin/pay/payDateData.do', { YM: ym, PAY_DT: this.value }, function() {}); });
		$('#btnClose').on('click', function() {
			// 그 달 상여·인재추천 결정 대기가 남았으면 마감 전에 알린다(결정 안 한 채 마감하면 계산대로 나간 것으로 남음)
			var undecided = DUE.list.filter(function(d) { return d.YM === ym; });
			if (!pay.closed) return bootbox.confirm(dpYmLabel(ym) + ' 급여를 마감할까요? 마감하면 금액을 고칠 수 없습니다.'
				+ (undecided.length ? '<div class="alert alert-warning mt-2 mb-0 small"><b>상여 · 인재추천 결정 대기 ' + undecided.length + '건</b>이 남았어요. 그대로 마감하면 이 건들은 <b>급여에서 빠진 채</b> 마감되고, 다음 달 「상여」 탭에 다시 올라와요.<br>' + undecided.slice(0, 6).map(function(d) { return dpEsc(d.RECIPIENT_NM + ' ' + d.BONUS_NM + ' ' + d.STEP + ' ' + dpWon(d.AMT)); }).join('<br>') + '</div>' : ''), function(ok) { if (ok) hrPost('/admin/pay/closeData.do', { YM: ym, CLOSE: true }, function() { var m = ym; loadPay(function() { render(); xlDrive.auto(XL_MAIN); xlDrive.payAuto(m); }); }); });
			bootbox.prompt({ title: dpYmLabel(ym) + ' 마감 해제 — 해제 사유 (이력에 남습니다)', inputType: 'textarea', callback: function(why) {
				if (why === null) return;
				if (!$.trim(why)) { bootbox.alert('해제 사유를 적어 주세요.'); return false; }
				hrPost('/admin/pay/closeData.do', { YM: ym, CLOSE: false, REASON: why }, function() { loadPay(render); });
			} });
		});
		$('#btnImport').on('click', function() { payPop(0, 0, true); });
		$('#btnSev').on('click', function() { sevList(); });
		$('#payTabs').on('click', '.cate-tab', function() { payTabGo($(this).attr('data-tab')); });
		// 달을 바꾸면 틀 안 화면도 그 달로(ym 이 바뀐 뒤에 돌게 한 박자 늦춘다)
		$('#ym, #prevYm, #nextYm').on('change click', function() { setTimeout(function() { payTabShow(payTab); }, 0); });
		payTabGo(/[?&]sub=(slip|tax|p4h|xfer|bonus|ref)\b/.test(payQuery) ? RegExp.$1 : 'main');
		// 메모·이력 버튼(예전에는 급여관리를 새 탭으로 열던 링크)은 이 화면 위 급여 상세 팝업으로
		$(document).on('click', '#dpBody a.pl-btn[href*="openPayList.do"]', function(e) {
			var o = /[?&]open=(\d+)/.exec(this.getAttribute('href')), t = /[?&]tab=(\d)/.exec(this.getAttribute('href'));
			if (o) { e.preventDefault(); payPop(+o[1], t ? +t[1] : 0); }
		});
	}
	// 화면 탭: 급여관리(이 표) / 급여명세서 / 세무서 자료. 뒤 둘은 같은 달로 틀 안에 띄우고, 표로 돌아오면 급여를 다시 읽는다(그사이 마감이 바뀌었을 수 있다)
	var payTab = 'main', payFrameSrc = '';
	// 12/10 사용자: 모든 탭이 위에서 고른 달 그대로(급여명세서도 「발송 안 한 가장 이른 달」로 옮기지 않는다)
	function payTabGo(key) { payTabShow(key); }
	function payTabShow(key) {
		var back = payTab !== 'main' && key === 'main', main = key === 'main';
		payTab = key;
		$('#payTabs').empty().append(hrTab('main', '급여관리', '', main)).append(hrTab('tax', '세무서 자료', '', key === 'tax')).append(hrTab('slip', '급여명세서', '', key === 'slip'))
			.append(hrTab('p4h', 'P4H 원천세', window.p4hCnt, key === 'p4h')).append(hrTab('xfer', '급여이체', window.xferCnt, key === 'xfer'))
			.append(hrTab('bonus', '상여 결정', '', key === 'bonus')).append(hrTab('ref', '인재추천', '', key === 'ref'));
		$('#payMain').toggle(main);
		$('#btnImport, #btnClose').toggle(main);
		$('#xlBtns').css('display', main ? 'inline-flex' : 'none');
		// 12/8 사용자: 상여 결정·인재추천은 투입현황의 같은 화면을 틀 안에 띄운다(결정하면 급여에 바로 반영, 표로 돌아오면 다시 읽음)
		var src = main ? '' : key === 'bonus' || key === 'ref' ? '/admin/deploy/openDeployList.do?embed=1&page=' + (key === 'bonus' ? 'BONUS' : 'REF') + '&ym=' + ym
			: key === 'xfer' ? '/admin/pay/transfer/openTransfer.do?embed=1&ym=' + ym
			: '/admin/pay/slip/openPayslipList.do?embed=1&page=' + key + '&ym=' + ym;
		if (src !== payFrameSrc) $('#payFrame').attr('src', (payFrameSrc = src) || 'about:blank');
		$('#payFrame').toggle(!main);
		if (back && data) loadPay(render);
	}
	// P4H 원천세 탭의 인원 수: 틀 안 화면(payslip_list.jsp)이 목록을 읽은 뒤 넣어 준다
	window.p4hCnt = '';
	// 그 달 마감 상태·지급일자
	function payHead(res) {
		$('#payDt').val(res.PAY_DT || '');
		$('#payStatus').text(pay.closed ? '마감' : '작성중').attr('class', 'dp-pill ' + (pay.closed ? 'ok' : 'warn'));
		$('#btnClose').text(pay.closed ? '마감 해제' : '마감');
		$('#btnImport').prop('disabled', pay.closed);
	}
	// 급여 상세 팝업(이번 달 명세·월별 내역·상여·메모·수정이력)·공제 불러오기: 예전 급여관리 화면의 팝업만 이 화면 위에 띄운다(홈·모집 관리와 같은 ?embed=1&popup=1 틀). 닫으면 급여를 다시 읽는다
	function payPop(sq, tab, imp) {
		var $wait = $('<div class="dp-pop-wait" role="status">불러오는 중…</div>').appendTo('body');
		var $f = $('<iframe class="dp-pop" title="급여 상세">').attr('src', '/admin/pay/openPayDetail.do?ym=' + ym + (imp ? '&import=1' : '&open=' + sq + (tab ? '&tab=' + tab : '')) + '&embed=1&popup=1').appendTo('body');
		function done() { $(window).off('message.paypop'); $f.remove(); $wait.remove(); }
		$(window).off('message.paypop').on('message.paypop', function(m) {
			var d = m.originalEvent.data;
			if (!d || !d.boPopup || m.originalEvent.source !== $f[0].contentWindow) return;
			if (d.boPopup === 'open') { $wait.remove(); $f[0].focus(); }
			else if (d.boPopup === 'close') { done(); loadPay(render); }
			else if (d.boPopup === 'empty') { done(); bootbox.alert('급여 상세를 열 수 없어요(그 달 급여가 없거나 볼 수 없는 사람).'); }
		});
	}

	// [칸 키, 머리글, 칸 색, 머리글 띠(수당·공제·손익 펼치기)]
	function payCols() {
		if (!data.canPay) return [];
		if (!payOpen) return [['P_TOG'], ['P_NET', 'Σ 실지급'], ['P_PROFIT', 'Σ 영업이익'], ['P_FLAG', '확인'], ['P_LINK', '메모·이력']];
		var c = [['P_TOG'], ['P_EMP_DAYS', '근무일수'], ['P_BASE_AMT', '기본']]; // 근무일수 = 급여 일할. 투입일수(매출 일할)는 매출 정보라 투입 칸 DEPLOY_DAYS(12/7 사용자)
		if (payBand.a) PAY_ALLOW.forEach(function(x) { c.push(['P_' + x[0], x[1], 'a']); });
		c.push(['P_PAY_TOTAL', 'Σ 지급계', 'a', ['a', '수당']]);
		if (payBand.d) PAY_DED.forEach(function(x) { c.push(['P_' + x[0], x[1], 'd']); });
		c.push(['P_DED_TOTAL', 'Σ 공제계', 'd', ['d', '공제']], ['P_NET', 'Σ 실지급'], ['P_DELTA', 'Σ 전월대비']);
		if (payBand.p) PAY_PL.forEach(function(x) { c.push(['P_' + x[0], x[1], 'p']); });
		return c.concat([['P_PROFIT', 'Σ 영업이익', 'p', ['p', '손익']], ['P_FLAG', '확인 사항'], ['P_LINK', '메모·이력']]);
	}
	// 급여 칸 묶음 자리: 묶음 바로 앞 투입 칸 키('' = 맨 앞, 저장 없으면 계약단가 뒤, 그 칸도 없으면 맨 뒤). 묶음째로만 옮기고 이 브라우저에 기억
	// 칸 순서·급여 묶음 자리는 이 브라우저의 col: 키에도 같이 둔다(12/2) — 「보기」(bo-view.js)가 col: 값을 담아 자동 저장하므로 보기마다 칸 순서가 따라온다
	var COL_KEY = 'col:' + location.pathname + ':dp', PAYAT_KEY = 'col:' + location.pathname + ':payAt';
	function lsGet(k) { try { return localStorage.getItem(k); } catch (e) { return null; } }
	function lsSet(k, v) { try { if (v === null) localStorage.removeItem(k); else localStorage.setItem(k, v); } catch (e) {} }
	function lsOrder() { var v = lsGet(COL_KEY); return v ? v.split(',') : null; }
	function colToast() { var $t = $('<div class="vw-toast" role="status">').text('칸 순서를 저장했어요 · 지금 보기에도 같이 저장돼요').appendTo(document.body); setTimeout(function() { $t.remove(); }, 2000); }
	var payAt = null;
	// 저장값은 앞에 '=' 를 붙인다('' = 맨 앞도 값이라 빈 글자와 구분). 예전 키(dpPayAt)는 처음 한 번 읽어 온다
	payAt = lsGet(PAYAT_KEY) !== null ? lsGet(PAYAT_KEY).substring(1) : lsGet('dpPayAt');
	function payKeys() { return payCols().map(function(c) { return c[0]; }); }
	function payPos() { var i = order.indexOf(payAt === null ? 'COST_PRICE' : payAt); return payAt === '' ? 0 : i < 0 ? order.length : i + 1; }
	function setPayAt(k) { payAt = k; lsSet(PAYAT_KEY, k === null ? null : '=' + k); lsSet('dpPayAt', k); }
	function payUrl(sq, tab) { return '/admin/pay/openPayList.do?ym=' + ym + '&open=' + sq + (tab ? '&tab=' + tab : ''); }
	function togText() { return '급여 · ' + Number(ym.substring(5)) + '월 ' + (pay.closed ? '마감' : '작성중') + (payOpen ? ' ▾ 숨기기' : ' ▸ 보이기'); }
	function payTogBtn() {
		return $('<button type="button" class="dp-pay-tog">').attr('aria-expanded', payOpen).text(togText())
			.on('click', function() { payOpen = !payOpen; try { localStorage.setItem('dpPay', payOpen ? 'on' : 'off'); } catch (e) {} dpHide(); render(); });
	}
	// 투입 목록 표는 접기·펴기 버튼을 표 위 틀고정 버튼 왼쪽에 둔다(머리글 높이를 줄이려고). 틀고정 바는 공통 스크립트가 조금 뒤에 만든다.
	// 버튼은 한 번 만들어 계속 쓴다(누른 뒤에도 포커스가 그대로 남게)
	var $payTog = $();
	function placeTog(n) {
		if (PAY_MODE || !data.canPay || !mainPage() || view !== 'table') return $payTog.detach();
		if (!$payTog.length) $payTog = payTogBtn().attr('id', 'payTog');
		else $payTog.attr('aria-expanded', payOpen).text(togText());
		var $bar = $('#mainScroll').prevAll('.frz-bar').first();
		if ($bar.length) { if (!$payTog.parent().is($bar)) $bar.find('.frz-btn').before($payTog); }
		else if ((n || 0) < 10) setTimeout(function() { placeTog((n || 0) + 1); }, 300);
	}
	function payHeads(main) {
		return payCols().map(function(c) {
			var $th = $('<th class="dp-pay-h">').attr('data-c', c[0]).toggleClass('dp-num', /^P_(?!DAYS|FLAG|LINK|TOG)/.test(c[0]));
			if (c[0] === 'P_TOG') return main ? $th.text('급여') : $th.append(payTogBtn());
			$th.text(c[1]);
			if (c[3]) $th.append($('<button type="button" class="dp-pay-band">').addClass(c[3][0]).attr('aria-expanded', !!payBand[c[3][0]])
				.text(c[3][1] + (payBand[c[3][0]] ? ' ▾' : ' ▸')).on('click', function() { payBand[c[3][0]] = !payBand[c[3][0]]; render(); $('#dpHead .dp-pay-band.' + c[3][0]).trigger('focus'); }));
			return $th;
		});
	}
	// 본인 계약(급여)과 업체 몫(기타계약·외부)이 같이 있는 사람: 계약 줄마다 실지급·영업이익을 나눈다(급여관리 계산과 같은 식).
	// 본인 몫 = 실지급 · 본인 건 매출 − 지급계 − 회사부담, 업체 몫 = 그 건 지급액 · 그 건 매출 − 지급액. 나눈 합 = 사람 영업이익
	// shortcut: 본인 계약이 한 달에 둘 이상이면 본인 몫을 첫 건에 모두 둔다, 그런 사람이 생기면 일수로 나눈다
	function payParts(sq) {
		var r = pay.by[sq];
		if (!r || r.OFFICE) return null;
		var ds = r.DETAILS || [], own = ds.filter(function(d) { return PAY_OWN.indexOf(d.DEPLOY_TYPE) >= 0; }), other = ds.filter(function(d) { return d.DEPLOY_TYPE && PAY_OWN.indexOf(d.DEPLOY_TYPE) < 0; });
		if (!own.length || !other.length) return null;
		var m = { by: {} }, num = function(v) { return Number(v || 0); };
		m.by[own[0].DEPLOY_SQ] = { NET: num(r.NET), PROFIT: own.reduce(function(s, d) { return s + num(d.REAL_SALE); }, 0) - num(r.PAY_TOTAL) - num(r.COMPANY) - num(r.RETIRE_ACC) - num(r.OWN_BUY) - num(r.OWN_FEE) };
		// 업체 몫 줄은 그 줄의 지급계·공제계로(서버가 LINE 줄에 PAY_TOTAL·NET 을 붙인다)
		other.forEach(function(d) { var lp = d.PAY_TOTAL === undefined ? num(d.BASE_AMT) : num(d.PAY_TOTAL); m.by[d.DEPLOY_SQ] = { NET: d.NET === undefined ? lp : num(d.NET), PROFIT: num(d.REAL_SALE) - lp }; });
		m.NET = num(r.NET) + other.reduce(function(s, d) { return s + m.by[d.DEPLOY_SQ].NET; }, 0);
		m.PROFIT = num(r.PROFIT);
		return m;
	}
	function partCell($td, v, total) {
		$td.addClass('dp-num font-weight-bold').toggleClass('text-danger', v < 0).text(dpWon(v));
		if (total !== undefined) $td.append($('<div class="dp-part-sum">').text('합계 ' + dpWon(total)));
		return $td;
	}
	// 업체 몫 계약 줄(본인 계약도 있는 사람의 P4H·외부): 급여는 계약마다 한 줄이라 이 줄의 기본·수당·공제·정산을 따로 보이고 눌러 고친다.
	// 저장은 급여관리와 같은 주소에 투입 건을 붙여 보낸다(그 계약 줄에 저장, 급여관리 「다른 계약」 줄·기타·수수료·영업이익에 바로 반영). sums = 아래 작게 보일 합계
	function lineOf(sq, x) { var r = pay.by[sq]; return r && (r.DETAILS || []).filter(function(d) { return String(d.DEPLOY_SQ) === String(x.DEPLOY_SQ); })[0]; }
	// 급여 칸 🧾: 마우스를 올리면 그 달 급여 명세(지급 항목·상여 줄·공제 항목·실지급·기본 계산 근거). 급여관리로 가는 버튼 대신(12/1)
	function payslipBtn(r) {
		var $b = $('<span class="pl-btn" tabindex="0" role="button">').text('🧾').attr('aria-label', r.STAFF_NM + ' ' + dpYmLabel(ym) + ' 급여 명세');
		dpHover($b, $b, function() { return payslipHtml(r); });
		return $b;
	}
	function payslipHtml(r) {
		var rows = '', ded = '';
		DP_PAY.forEach(function(p) {
			var v = Number(r[p[0]] || 0);
			if (!v) return;
			rows += dpLine(p[1], dpWon(v));
			if (p[0] === 'BONUS_AMT') {
				(r.BONUS_PLAN || []).filter(function(x) { return x.YM === ym && x.OK; }).forEach(function(x) { rows += dpLine('  · 🧮 ' + (x.LABEL || '규칙 상여'), dpWon(x.AMT), 's'); });
				(r.BONUS_ITEMS || []).forEach(function(x) { rows += dpLine('  · ' + x.KIND_NM, dpWon(x.AMT), 's'); });
			}
		});
		DP_DED.forEach(function(p) { var v = Number(r[p[0]] || 0); if (v) ded += dpLine(p[1], dpWon(v)); });
		var how = (r.BASE_HOW || []).map(function(h) { return '<div><span class="dp-mute" style="white-space:normal">' + dpEsc(h) + '</span><span></span></div>'; }).join('');
		return '<div class="dp-card"><div class="dp-card-top">' + dpEsc(r.STAFF_NM) + ' · ' + dpEsc(dpYmLabel(ym)) + ' 급여 명세<span>' + dpEsc(typeLabel(r)) + '</span></div>'
			+ '<div class="dp-two"><div class="dp-sec">' + (rows || dpLine('지급 없음', '')) + dpLine('지급계', dpWon(r.PAY_TOTAL || 0), 'big') + '</div>'
			+ '<div class="dp-sec">' + (ded || dpLine('공제 없음', '')) + dpLine('공제계', dpWon(r.DED_TOTAL || 0), 'big') + '</div></div>'
			+ (how ? '<div class="dp-sec">' + how + '</div>' : '')
			+ '<div class="dp-net' + (Number(r.NET) < 0 ? ' minus' : '') + '"><span>실지급</span><b>' + dpWon(r.NET || 0) + '</b></div></div>';
	}
	// 투입일수(매출 일할)·근무일수(급여 일할) 칸: 가운데, 한 달을 다 못 채우면 노랗게
	function daysCell($td, n, total, empty, sale) {
		return $td.addClass('dp-days').toggleClass('part', !!n && !!total && n < total).attr('title', n && total && n < total ? total + '일 중 ' + n + (sale ? '일 투입 — 매출 일할' : '일 근무 — 급여 일할') : '').text(n ? (total ? n + '/' + total + '일' : n + '일') : empty);
	}
	// 투입일수: 이 투입 건이 기준월에 걸친 날수(매출 일할, 서버 workDays 와 같은 식)
	function deployDays(r) { return r.START_DT ? unionDays([$.extend({}, r, { WORK_DAYS: 1 })], ym) : 0; }
	// 그 달에 건들이 걸친 날수(겹치면 한 번, 서버 coverDays 와 같은 식)
	function unionDays(ds, m) {
		var a = moment(m + '-01'), z = a.clone().endOf('month'), on = {};
		ds.forEach(function(x) {
			if (!Number(x.WORK_DAYS)) return;
			var s = moment.max(moment(x.START_DT), a), e = moment.min(x.END_DT ? moment(x.END_DT) : z, z);
			for (var d = s.clone(); !d.isAfter(e, 'day'); d.add(1, 'day')) on[d.date()] = 1;
		});
		return Object.keys(on).length;
	}
	function lineCells(sq, x, part, sums) {
		var r = pay.by[sq], d = lineOf(sq, x) || {}, key = { YM: ym, STAFF_SQ: sq, DEPLOY_SQ: x.DEPLOY_SQ }, who = r.STAFF_NM + ' ' + (x.PRJ_NM || typeName(x.EMP_TYPE_CD));
		sums = sums || {};
		return payCols().map(function(c) {
			var k = c[0], f = k.substring(2), $td = $('<td class="dp-pay">').attr('data-c', k).addClass(c[2] || '');
			if (k === 'P_NET' || k === 'P_PROFIT') return partCell($td, part[f], sums[f]);
			if (k === 'P_TOG') return $td.append(payslipBtn(r));
			if (k === 'P_EMP_DAYS') return daysCell($td, Number(d.WORK_DAYS) || 0, Number(d.TOTAL_DAYS) || 0, '');
			if (/^P_(FLAG|LINK|DELTA)$/.test(k)) return $td; // 확인 사항·메모·전월대비는 사람 단위라 본인 계약 줄에
			$td.addClass('dp-num');
			if (f === '_SETTLE') return dpSettleCell($td, d, key, who, pay.closed, function() { loadPay(render); });
			if (f === 'PAY_TOTAL' || f === 'DED_TOTAL') return $td.addClass('font-weight-bold').text(dpWon(d[f] || 0));
			if (f === 'REAL_SALE') return $td.text(dpWon(d.REAL_SALE || 0));
			var editable = f === 'BASE_AMT' || PAY_ALLOW.concat(PAY_DED).some(function(a) { return a[0] === f; });
			if (!editable) return $td; // 기타·수수료·회사부담·퇴직적립은 사람 손익 칸
			// 기본은 직접 고치지 않는다: 금액과 조정 합을 보이고 ± 조정 창으로만(마감 달은 표시만)
			if (f === 'BASE_AMT' && Number(d.WORK_DAYS) && Number(d.TOTAL_DAYS) && Number(d.WORK_DAYS) < Number(d.TOTAL_DAYS)) $td.addClass('dp-part-pay').attr('title', d.TOTAL_DAYS + '일 중 ' + d.WORK_DAYS + '일 근무 — 급여 일할');
			if (f === 'BASE_AMT') return dpBasePaint($td,dpWon(d[f] || 0), d.BASE_ADJ, d.BASE_ADJ_REASON, pay.closed ? null : function() { adjPopup(x, 'BASE'); });
			if (pay.closed) return $td.text(dpWon(d[f] || 0));
			return hrEditable($td.addClass('edit'), { url: '/admin/pay/saveFieldData.do', key: key, field: f, label: who + ' ' + (c[1] || f),
				show: function() { return dpWon(d[f] || 0); }, value: function() { return d[f] || 0; }, saved: function() { loadPay(render); } });
		});
	}
	// └ 줄(다른 계약)의 급여 칸: 업체 몫 계약이면 그 줄 급여 칸 전부, 같은 본인 계약의 다른 프로젝트 줄은 빈 칸
	function payChildCells(x) {
		var m = payParts(x.STAFF_SQ), p = m && m.by[x.DEPLOY_SQ];
		if (p && PAY_OWN.indexOf(x.EMP_TYPE_CD) < 0 && pay.by[x.STAFF_SQ]) return lineCells(x.STAFF_SQ, x, p);
		return payKeys().map(function(k) {
			var $td = $('<td class="dp-pay">').attr('data-c', k);
			return p && (k === 'P_NET' || k === 'P_PROFIT') ? partCell($td, p[k.substring(2)]) : $td;
		});
	}
	// 사람 한 명의 급여 칸들. 급여 행이 없는 사람(그 달 급여 없음)은 빈 칸. top 을 주면 매입이 둘 이상인 사람은 그 줄 몫 + 아래 작게 합계
	function payCells(sq, top, vis) {
		var r = pay.by[sq], m = top && payParts(sq), part = m && m.by[top.DEPLOY_SQ];
		// 합계는 지금 보이는(체크한) 줄의 몫이 둘 이상일 때만
		var shown = part ? (vis || []).filter(function(x) { return m.by[x.DEPLOY_SQ]; }) : [];
		if (shown.length > 1) m = { NET: shown.reduce(function(s, x) { return s + m.by[x.DEPLOY_SQ].NET; }, 0), PROFIT: shown.reduce(function(s, x) { return s + m.by[x.DEPLOY_SQ].PROFIT; }, 0) };
		else if (part) m = {};
		// 본인 계약도 있는 사람의 업체 몫 줄(P4H 칩만 켠 때 등): 그 계약 줄의 급여 칸(계약마다 한 줄)
		if (r && part && top && PAY_OWN.indexOf(top.EMP_TYPE_CD) < 0) return lineCells(sq, top, part, m);
		var lined = !!payParts(sq); // 업체 몫 계약 줄이 따로 있으면 이 줄의 실매출·기타·수수료는 본인 몫만(그 줄 금액은 그 줄 지급계로)
		return payCols().map(function(c) {
			var k = c[0], f = k.substring(2), $td = $('<td class="dp-pay">').attr('data-c', k).addClass(c[2] || '');
			if (!r) return $td;
			if (lined && (f === 'BUY' || f === 'FEE' || f === 'REAL_SALE')) return $td.addClass('dp-num').text(dpWon(r[f === 'REAL_SALE' ? 'OWN_SALE' : 'OWN_' + f]));
			if (part && (k === 'P_NET' || k === 'P_PROFIT')) return partCell($td, part[f], m[f]);
			if (k === 'P_TOG') return $td.append(payslipBtn(r));
			if (k === 'P_EMP_DAYS') return daysCell($td, Number(r.EMP_DAYS) || 0, Number(r.TOTAL_DAYS) || 0, '');
			if (k === 'P_DELTA') return $td.addClass('dp-num').text(r.DELTA_PCT === undefined ? '' : (r.DELTA_PCT > 0 ? '+' : '') + r.DELTA_PCT + '%').toggleClass('text-danger', Math.abs(r.DELTA_PCT || 0) >= 10);
			if (k === 'P_PROFIT') return r.OFFICE ? $td.addClass('dp-num text-muted').attr('title', '내근직은 영업이익에서 뺍니다').text('내근 제외') : $td.addClass('dp-num font-weight-bold').toggleClass('text-danger', Number(r.PROFIT) < 0).text(dpWon(r.PROFIT));
			if (k === 'P_FLAG') return payFlags($td, r);
			if (k === 'P_LINK') return $td.append($('<a class="pl-btn" target="_blank" rel="noopener">').toggleClass('zero', !Number(r.MEMO_CNT)).attr({ href: payUrl(sq, 3), 'aria-label': r.STAFF_NM + ' 급여 메모 ' + Number(r.MEMO_CNT || 0) + '건(새 탭)' }).text('💬' + (Number(r.MEMO_CNT) ? ' ' + r.MEMO_CNT : '')))
				.append(' ').append($('<a class="pl-btn" target="_blank" rel="noopener">').toggleClass('zero', !Number(r.CHG_CNT)).attr({ href: payUrl(sq, 4), 'aria-label': r.STAFF_NM + ' 급여 수정이력 ' + Number(r.CHG_CNT || 0) + '건(새 탭)' }).text('✎' + (Number(r.CHG_CNT) ? ' ' + r.CHG_CNT : '')));
			$td.addClass('dp-num');
			if (f === '_SETTLE') return dpSettleCell($td, r, { YM: ym, STAFF_SQ: sq }, r.STAFF_NM, pay.closed, function() { loadPay(render); });
			if (/TOTAL$|^NET$/.test(f)) $td.addClass('font-weight-bold');
			if (f === 'NET' && r.CLAIM_AMT) return claimCell($td, r);
			// 급여관리처럼 기본·수당·공제 칸은 눌러 바로 고친다(수정이력 저장). 마감된 달은 보기만
			var editable = !pay.closed && (f === 'BASE_AMT' || PAY_ALLOW.concat(PAY_DED).some(function(x) { return x[0] === f; }));
			// 기본 칸은 직접 고치지 않는다: 기본급 조정 합을 아래에 보이고 ± 조정 창(이 줄의 투입 건)으로만. 투입 건이 없는 급여 줄만 예외로 직접 고친다
			if (f === 'BASE_AMT' && (r.DETAILS || []).length) {
				var ba = baseAdjOf(r, !!payParts(sq)), tot = Number(r.TOTAL_DAYS) || 0, n = Number(r.EMP_DAYS) || 0;
				// 급여 일할된 달(근무일수 칸 노랑)은 급여 금액도 노랑
				if (n && tot && n < tot) $td.addClass('dp-part-pay').attr('title', tot + '일 중 ' + n + '일 근무 — 급여 일할');
				return dpBasePaint($td, dpWon(r[f]), ba.amt, ba.why, editable && top && top.DEPLOY_SQ ? function() { adjPopup(top, 'BASE'); } : null);
			}
			// 정규·수습 무급 휴가 달은 식대도 근무일수로 일할된다(입사·퇴사 달은 식대 0이라 빠짐)
			if (f === 'MEAL_AMT' && Number(r[f]) && /^(REGULAR|PROBATION)$/.test(r.EMP_TYPE_CD) && Number(r.EMP_DAYS) < Number(r.TOTAL_DAYS)) $td.addClass('dp-part-pay').attr('title', r.TOTAL_DAYS + '일 중 ' + r.EMP_DAYS + '일 — 식대 일할');
			// 상여: 건마다 「이름:금액」 꼬리표, ＋ 로 여러 건(공통 dpBonusCell)
			if (f === 'BONUS_AMT') return dpBonusCell($td, r, ym, r.STAFF_NM, pay.closed, function() { loadPay(render); });
			// 상조회비를 안 내는 정규·수습은 노란 칸(12/2 사용자)
			if (f === 'MUTUAL_AMT' && /^(REGULAR|PROBATION)$/.test(r.EMP_TYPE_CD) && !Number(r[f])) $td.addClass('dp-part-pay').attr('title', '상조회비를 내지 않는 사람');
			if (!editable) return $td.text(dpWon(r[f])).append(dpDedSrcTag(r, f));
			return hrEditable($td.addClass('edit'), { url: '/admin/pay/saveFieldData.do', key: { YM: ym, STAFF_SQ: sq }, field: f, label: r.STAFF_NM + ' ' + (c[1] || f),
				paint: function($c, v) { $c.text(v || '').append(dpDedSrcTag(r, f)); },
				show: function() { return dpWon(r[f]); }, value: function() { return r[f]; }, saved: function() { loadPay(render); } });
		});
	}
	// 확인 사항: 접으면 건수(올리면 목록), 펼치면 급여관리와 같은 칩과 ✕
	function payFlags($td, r) {
		if (!r.FLAGS.length) return $td;
		if (!payOpen) {
			var $n = $('<span class="dp-pill" tabindex="0">').addClass(r.FLAGS.some(function(f) { return DP_BAD_FLAG.test(f.K); }) ? 'bad' : 'warn').text(r.FLAGS.length).attr('aria-label', '확인 사항 ' + r.FLAGS.map(function(f) { return f.L || f.K; }).join(', '));
			dpHover($n, $n, function() { return '<div class="dp-card sm"><div class="dp-card-top">확인 사항 ' + r.FLAGS.length + '건</div><div class="dp-sec">' + r.FLAGS.map(function(f) { return dpLine(f.L || f.K, '') + '<div><span class="dp-mute" style="white-space:normal">' + dpEsc(f.D) + '</span><span></span></div>'; }).join('') + '</div></div>'; });
			return $td.append($n);
		}
		return $td.append(r.FLAGS.map(function(f) {
			var $p = dpFlag(f), bonus = f.K === '상여', what = bonus ? '이번 달 상여 제외' : '확인 완료(숨김)';
			if (!pay.closed) $p.append($('<button type="button" class="dp-pay-x">').attr({ title: what, 'aria-label': r.STAFF_NM + ' ' + f.K + ' ' + what }).text('✕').on('click', function(e) {
				e.stopPropagation(); dpHide();
				function send() { hrPost('/admin/pay/ackData.do', { YM: ym, STAFF_SQ: r.STAFF_SQ, FLAG_K: f.K }, function() { loadPay(render); }); }
				if (!bonus) return send();
				bootbox.confirm(r.STAFF_NM + '의 ' + dpYmLabel(ym) + ' 상여 ' + dpWon(r.BONUS_AMT) + '원을 뺄까요? 수정이력과 급여 상세의 상여 탭에 제외로 남습니다.', function(ok) { if (ok) send(); });
			}));
			return $p;
		}));
	}

	// ── 퇴직금·중간정산(12/2): 급여와 따로 저장, 그 달(귀속월) 급여 줄 아래 연한 빨간 줄. 공제는 퇴직소득세·지방세만(급여 공제와 따로).
	// 영업이익에서는 빼지 않는다(매달 퇴직적립으로 이미 뺐다). 🧮 줄 = 이 달 퇴사인데 아직 저장 안 된 자동 계산(눌러서 저장) ──
	function sevOf(sq) { return (pay.sev || []).filter(function(s) { return String(s.STAFF_SQ) === String(sq); }); }
	function sevKind(s) { return s.KIND_CD === 'MID' ? '중간정산' : '퇴직금'; }
	function sevSpan(s) { var a = moment(s.START_DT), z = moment(s.END_DT).add(1, 'day'), m = z.diff(a, 'months'); return '재직 ' + (m >= 12 ? Math.floor(m / 12) + '년 ' : '') + (m % 12 ? m % 12 + '개월' : ''); }
	var SEV_SRC = { USER: '수기', AUTO: '🧮 자동 계산', PDF: '📄 명세서', EXCEL: '엑셀 이관' };
	function sevRow(s) {
		var $tr = $('<tr class="dp-sev">').toggleClass('auto', !!s.AUTO), ded = Number(s.IT_AMT || 0) + Number(s.LIT_AMT || 0);
		var tip = s.STAFF_NM + ' ' + sevKind(s) + (s.AUTO ? ' — 이 달 퇴사, 법정 퇴직금 자동 계산(아직 저장 안 됨, 눌러서 저장)' : ' — ' + (SEV_SRC[s.SRC_CD] || ''));
		visibleCols().forEach(function(c) {
			var $td = $('<td>').attr('data-c', c[0]);
			if (c[0] === 'STAFF_NM') $td.append($('<button type="button" class="dp-name dp-sev-nm">').text('└ 💼 ' + sevKind(s) + (s.AUTO ? ' 🧮' : '')).attr({ title: tip, 'aria-label': tip }).on('click', function() { sevPopup(s); }));
			else if (c[0] === 'EMP_TYPE_CD') $td.text(s.KIND_CD === 'MID' ? '중간정산' : '퇴직');
			else if (c[0] === 'JOIN_DT') $td.text(s.START_DT + ' ~ ' + s.END_DT);
			else if (c[0] === 'PRJ_NM') $td.text((s.PAY_DT ? '지급 ' + s.PAY_DT : '') + (s.MEMO ? ' · ' + s.MEMO : ''));
			$tr.append($td);
		});
		$tr.append(payKeys().map(function(k) {
			var $td = $('<td class="dp-pay">').attr('data-c', k), f = k.substring(2);
			if (k === 'P_TOG') return s.FILE_SQ ? $td.append($('<a class="pl-btn" target="_blank" rel="noopener">').attr({ href: '/admin/pay/sevFile.do?FILE_SQ=' + s.FILE_SQ, 'aria-label': s.STAFF_NM + ' 퇴직금산정 명세서(새 탭)' }).text('📄')) : $td;
			if (k === 'P_EMP_DAYS') return $td.addClass('dp-days').text(sevSpan(s));
			var v = f === 'BASE_AMT' || f === 'PAY_TOTAL' ? s.AMT : f === 'IT_AMT' ? s.IT_AMT : f === 'LIT_AMT' ? s.LIT_AMT : f === 'DED_TOTAL' ? ded : f === 'NET' ? s.NET : null;
			if (k === 'P_PROFIT') return $td.addClass('dp-num').attr('title', '퇴직금은 영업이익에서 빼지 않습니다(매달 퇴직적립으로 이미 뺐음)').text('—');
			return v === null ? $td : $td.addClass('dp-num').toggleClass('font-weight-bold', /TOTAL$|^NET$/.test(f)).text(dpWon(v));
		}));
		return $tr.append($('<td data-c="_ACT">'));
	}
	// ── 출산휴가 나라 청구(12/4): 급여는 그대로 실지급. 실지급 칸 안에 🏛 나라 지원금(대위신청으로 돌려받음) + 📄 급여대장 차인지급 칩 두 개, 누르면 계산법 ──
	function claimCell($td, r) {
		var gov = Number(r.CLAIM_AMT), led = Number(r.NET || 0) - gov, open = function(e) { e.stopPropagation(); claimPopup(r); };
		var tip = '실지급 ' + dpWon(r.NET) + ' = 나라 지원금 ' + dpWon(gov) + ' + 급여대장 차인지급 ' + dpWon(led) + ' (누르면 계산법)';
		// 엑셀: 칩은 빼고(xl-drive) 이 숨은 글이 실지급 칸 메모로 간다
		var kind = /^배우자/.test(r.CLAIM_HOW) ? '배우자 출산휴가' : '출산휴가';
		return $td.addClass('dp-claim-cell').append(document.createTextNode(dpWon(r.NET)), $('<span style="display:none">').text(' ' + kind + ': 나라 지원금(대위신청) ' + dpWon(gov) + ' / 급여대장 차인지급 ' + dpWon(led)),$('<div class="dp-claim-chips">').append(
			$('<button type="button" class="dp-chip gov">').text('🏛 ' + dpWon(gov)).attr({ title: tip, 'aria-label': r.STAFF_NM + ' 나라 지원금 ' + dpWon(gov) + ' 계산법 보기' }).on('click', open),
			$('<button type="button" class="dp-chip led">').text('📄 ' + dpWon(led)).attr({ title: tip, 'aria-label': r.STAFF_NM + ' 급여대장 차인지급 ' + dpWon(led) + ' 계산법 보기' }).on('click', open)));
	}
	function claimPopup(r) {
		var kind = /^배우자/.test(r.CLAIM_HOW) ? '배우자 출산휴가' : '출산휴가', gov = Number(r.CLAIM_AMT), net = Number(r.NET || 0), led = net - gov, ded = Number(r.DED_TOTAL || 0);
		var pct = net > 0 ? Math.max(8, Math.min(92, Math.round(gov * 100 / net))) : 50;
		function line(chip, cls, what, v) { return $('<tr>').append($('<td>').append($('<span class="dp-chip">').addClass(cls).text(chip), ' ', $('<small class="text-muted">').text(what)), $('<td class="text-right">').text(dpWon(v))); }
		var $m = $('<div class="dp-claim-pop">').append(
			$('<div class="small text-muted">').text('실지급 ' + dpWon(net) + ' 은 이렇게 나뉘어요'),
			$('<div class="bar">').append($('<div class="g">').css('width', pct + '%').text('🏛 나라 ' + dpWon(gov)), $('<div class="l">').css('width', (100 - pct) + '%').text('📄 ' + dpWon(led))),
			$('<table>').append(line('🏛 나라 지원금', 'gov', '대위신청으로 돌려받음 · 비과세', gov),
				line('📄 급여대장 차인지급', 'led', '지급 ' + dpWon(Number(r.PAY_TOTAL || 0) - gov) + ' − 공제 ' + dpWon(ded), led),
				$('<tr class="tot">').append($('<td>').text('실지급(통장에 들어간 돈)'), $('<td class="text-right">').text(dpWon(net)))),
			$('<div class="how">').append($('<b>').text('나라 지원금 계산'), $('<div style="white-space:pre-line">').text(String(r.CLAIM_HOW).split('\n').filter(function(x) { return x.indexOf('회사 부담') !== 0; }).join('\n'))));
		bootbox.alert({ title: r.STAFF_NM + ' · ' + kind + ' · ' + dpYmLabel(ym), message: $m });
	}
	// 퇴직금 줄을 누르면: 정산서 모양으로 보기(정산 내역 · 원본 명세서 탭). 고치는 칸은 없고(첨부·자동 계산으로 채워짐) 자동 줄 저장·삭제·직접 고치기만
	function sevPopup(s, staff, after) {
		if (!s.SEV_SQ && !s.AUTO) return sevForm(s, staff, after); // 새로 등록
		var a = moment(s.START_DT), z = moment(s.END_DT), days = z.diff(a, 'days') + 1, mon = z.clone().add(1, 'day').diff(a, 'months');
		var ded = Number(s.IT_AMT || 0) + Number(s.LIT_AMT || 0), net = Number(s.AMT || 0) - ded;
		function row(k, v, cls) { return $('<tr>').append($('<th>').text(k), $('<td class="text-right">').addClass(cls || '').text(v)); }
		var $sheet = $('<div class="dp-sevsheet">').append(
			$('<div class="hd">').append($('<div>').append($('<b>').text(sevKind(s) + ' 정산서'), $('<small>').text(s.STAFF_NM + ' · 귀속 ' + dpYmLabel(s.PAY_YM || '') + (s.PAY_DT ? ' · 지급 ' + s.PAY_DT : ''))),
				$('<span class="src">').text(s.AUTO ? '🧮 자동 계산 · 저장 전' : SEV_SRC[s.SRC_CD] || '')),
			$('<div class="sec">').text('근속'),
			$('<table>').append(row('정산 기간', s.START_DT + ' ~ ' + s.END_DT), row('재직 일수', days.toLocaleString('ko-KR') + '일 (' + (mon >= 12 ? Math.floor(mon / 12) + '년 ' : '') + (mon % 12) + '개월)'),
				s.AVG_WAGE ? row('1일 평균임금', Number(s.AVG_WAGE).toLocaleString('ko-KR', { maximumFractionDigits: 2 }) + '원') : null,
				s.AVG_WAGE ? row('산식', '평균임금 × 30일 × 재직 ' + days.toLocaleString('ko-KR') + '일 ÷ 365', 'text-muted small') : null),
			$('<div class="sec">').text('지급 · 공제'),
			$('<table>').append(row('퇴직금', dpWon(s.AMT) + '원', 'font-weight-bold'), row('퇴직소득세', '− ' + dpWon(s.IT_AMT) + '원'), row('지방소득세', '− ' + dpWon(s.LIT_AMT) + '원'), row('공제 계', '− ' + dpWon(ded) + '원')),
			$('<div class="net">').append($('<span>').text('차인지급액'), $('<b>').text(dpWon(net) + '원')),
			s.MEMO ? $('<div class="small text-muted mt-2">').text('메모 · ' + s.MEMO) : null,
			$('<div class="small text-muted mt-2">').text('급여와 따로 지급(급여 행·명세서·4대보험 아님) · 영업이익에서 빼지 않음' + (s.UPDT_DT ? ' · ' + s.UPDT_DT + ' ' + (s.UPDT_EMPLY_ID || '') : '')));
		var $box = $('<div>'), hasFile = !!s.FILE_SQ;
		var $tabs = $('<ul class="nav nav-tabs mb-2">').append($('<li class="nav-item">').append($('<a class="nav-link active" href="#">').text('정산 내역')));
		if (hasFile) $tabs.append($('<li class="nav-item">').append($('<a class="nav-link" href="#">').text('📄 원본 명세서')));
		var $file = $('<div>').hide();
		$tabs.on('click', 'a', function(e) {
			e.preventDefault();
			var i = $(this).parent().index();
			$tabs.find('a').removeClass('active').eq(i).addClass('active');
			$sheet.toggle(i === 0); $file.toggle(i === 1);
			if (i === 1 && !$file.children().length) $file.append($('<iframe title="퇴직금산정 명세서">').attr('src', '/admin/pay/sevFile.do?FILE_SQ=' + s.FILE_SQ + (s.FILE_PAGE ? '#page=' + s.FILE_PAGE : '')).css({ width: '100%', height: '70vh', border: '1px solid #e3e7eb', borderRadius: 8 }),
				$('<a class="small" target="_blank" rel="noopener">').attr('href', '/admin/pay/sevFile.do?FILE_SQ=' + s.FILE_SQ).text('새 탭에서 열기'));
		});
		var $act = $('<div class="bo-actions mt-2">');
		if (s.SEV_SQ) $act.append($('<button type="button" class="btn btn-sm btn-outline-danger mr-auto">삭제</button>').on('click', function() {
			bootbox.confirm(s.STAFF_NM + ' ' + sevKind(s) + ' ' + dpWon(s.AMT) + '원을 지울까요? 수정이력에 남습니다.', function(ok) {
				if (ok) hrPost('/admin/pay/sevDeleteData.do', { SEV_SQ: s.SEV_SQ }, function() { $('#dpInfo').modal('hide'); loadPay(render); if (after) after(); });
			});
		}));
		$act.append($('<button type="button" class="btn btn-sm btn-link text-muted ml-auto">직접 고치기</button>').on('click', function() { $('#dpInfo').one('hidden.bs.modal', function() { sevForm(s, staff, after); }).modal('hide'); }));
		if (s.AUTO) $act.append($('<button type="button" class="btn btn-sm btn-primary">이대로 저장</button>').on('click', function() {
			hrPost('/admin/pay/sevSaveData.do', { SEV_SQ: '', STAFF_SQ: s.STAFF_SQ, KIND_CD: s.KIND_CD, PAY_YM: s.PAY_YM, START_DT: s.START_DT, END_DT: s.END_DT, PAY_DT: s.PAY_DT, AMT: s.AMT, IT_AMT: s.IT_AMT, LIT_AMT: s.LIT_AMT,
				TAX_AUTO: 'Y', MEMO: '', SRC_CD: 'AUTO', AVG_WAGE: s.AVG_WAGE || '', FILE_SQ: '', FILE_PAGE: '' }, function() { $('#dpInfo').modal('hide'); loadPay(render); if (after) after(); });
		}));
		$box.append($tabs, $sheet, $file, $act);
		var $dlg = $('#dpInfo .modal-dialog').css('max-width', hasFile ? '760px' : '520px');
		$('#dpInfo').one('hidden.bs.modal', function() { $dlg.css('max-width', ''); });
		dpInfo(s.STAFF_NM + ' · ' + sevKind(s), $box);
	}
	// 퇴직금 등록·수정 창(칸 입력). s = 저장된 줄·자동 줄·새로({STAFF_SQ} 만), staff = 고를 직원(새로 등록할 때), after = 저장·삭제 뒤
	function sevForm(s, staff, after) {
		var isNew = !s.SEV_SQ, pdf = s.SRC_CD === 'PDF', $box = $('<div>');
		function inp(id, v, type) { return $('<input class="form-control form-control-sm">').attr({ id: id, type: type || 'text' }).val(v === null || v === undefined ? '' : v); }
		function num(id, v) { return inp(id, v === null || v === undefined || v === '' ? '' : Number(v).toLocaleString('ko-KR')).addClass('text-right').attr('inputmode', 'numeric'); }
		function el(id) { return $box.find('#' + id); }
		function val(id) { return Number(String(el(id).val()).replace(/[^0-9]/g, '')) || 0; }
		var $who = staff ? $('<select class="form-control form-control-sm" id="sevStaff">').append('<option value="">직원 선택</option>').append(staff.map(function(x) {
			return $('<option>').val(x.STAFF_SQ).text(x.STAFF_NM + ' · 입사 ' + (x.JOIN_DT || '?') + (x.LEAVE_DT ? ' · 퇴사 ' + x.LEAVE_DT : ''));
		})).val(s.STAFF_SQ || '') : $('<div class="form-control-plaintext form-control-sm font-weight-bold">').text(s.STAFF_NM);
		var $kind = $('<select class="form-control form-control-sm" id="sevKind"><option value="RETIRE">퇴직</option><option value="MID">중간정산(퇴사 아님)</option></select>').val(s.KIND_CD || 'RETIRE');
		var $auto = $('<input type="checkbox" id="sevTaxAuto">').prop('checked', !pdf && (isNew || s.AUTO));
		var $net = $('<b>');
		function paint() { $box.find('#sevIt, #sevLit').prop('disabled', $auto.prop('checked')); $net.text(dpWon(val('sevAmt') - ($auto.prop('checked') ? 0 : val('sevIt') + val('sevLit'))) + ($auto.prop('checked') ? ' − 세금(저장 때 계산)' : '')); }
		var $g = $('<div class="form-row">');
		function cell(label, $c, w) { $g.append($('<div class="form-group mb-2">').addClass('col-' + (w || 6)).append($('<label class="small text-muted mb-0">').attr('for', $c.attr('id') || '').text(label)).append($c)); }
		cell('직원', $who, 12);
		cell('종류', $kind);
		cell('귀속월(급여관리에 보이는 달)', inp('sevYm', s.PAY_YM || (s.END_DT || '').substring(0, 7), 'month'));
		cell('정산 시작(입사일·지난 중간정산 다음 날)', inp('sevStart', s.START_DT, 'date'));
		cell('정산 끝(퇴사일)', inp('sevEnd', s.END_DT, 'date'));
		cell('지급일', inp('sevPayDt', s.PAY_DT, 'date'));
		cell('퇴직금', num('sevAmt', s.AMT));
		cell('퇴직소득세', num('sevIt', s.IT_AMT));
		cell('지방소득세', num('sevLit', s.LIT_AMT));
		$g.append($('<div class="col-12 small mb-2">').append($('<label class="mb-0">').append($auto).append(' 세금 자동 계산(퇴직소득세 = 근속연수공제·환산급여, 지방세 10%)')));
		cell('메모', inp('sevMemo', s.MEMO), 12);
		$box.append($g).append($('<div class="small p-2 mb-2" style="background:#fde4e4;border-radius:6px;color:#a12020">').append('실수령 ').append($net)
			.append(s.AVG_WAGE ? $('<span class="ml-2 text-muted">').text('· 1일 평균임금 ' + Number(s.AVG_WAGE).toLocaleString('ko-KR', { maximumFractionDigits: 2 })) : '')
			.append(s.FILE_SQ ? $('<a class="ml-2" target="_blank" rel="noopener">').attr('href', '/admin/pay/sevFile.do?FILE_SQ=' + s.FILE_SQ).text('📄 명세서 원본') : ''));
		$box.append($('<div class="small text-muted mb-2">').text('급여와 따로 저장합니다(급여 행·명세서·4대보험에 안 들어감). 영업이익에서는 빼지 않습니다. 저장·삭제는 급여 수정이력에 남습니다.' + (s.AUTO ? ' 지금 금액은 법정 퇴직금 자동 계산입니다.' : '')));
		var $act = $('<div class="bo-actions">');
		if (!isNew) $act.append($('<button type="button" class="btn btn-sm btn-outline-danger mr-auto">삭제</button>').on('click', function() {
			bootbox.confirm(s.STAFF_NM + ' ' + sevKind(s) + ' ' + dpWon(s.AMT) + '원을 지울까요? 수정이력에 남습니다.', function(ok) {
				if (ok) hrPost('/admin/pay/sevDeleteData.do', { SEV_SQ: s.SEV_SQ }, function() { $('#dpInfo').modal('hide'); loadPay(render); if (after) after(); });
			});
		}));
		$act.append($('<button type="button" class="btn btn-sm btn-primary ml-auto">저장</button>').on('click', function() {
			var sq = staff ? el('sevStaff').val() : s.STAFF_SQ;
			if (!sq) return el('sevStaff').focus();
			hrPost('/admin/pay/sevSaveData.do', { SEV_SQ: s.SEV_SQ || '', STAFF_SQ: sq, KIND_CD: $kind.val(), PAY_YM: el('sevYm').val(), START_DT: el('sevStart').val(), END_DT: el('sevEnd').val(), PAY_DT: el('sevPayDt').val(),
				AMT: val('sevAmt'), IT_AMT: val('sevIt'), LIT_AMT: val('sevLit'), TAX_AUTO: $auto.prop('checked') ? 'Y' : '', MEMO: el('sevMemo').val(), SRC_CD: s.SRC_CD || 'USER',
				AVG_WAGE: s.AVG_WAGE || '', FILE_SQ: s.FILE_SQ || '', FILE_PAGE: s.FILE_PAGE || '' }, function() { $('#dpInfo').modal('hide'); loadPay(render); if (after) after(); });
		}));
		$box.append($act);
		$box.on('input change', 'input', paint);
		paint();
		var $dlg = $('#dpInfo .modal-dialog').css('max-width', '560px');
		$('#dpInfo').one('hidden.bs.modal', function() { $dlg.css('max-width', ''); });
		dpInfo((s.STAFF_NM ? s.STAFF_NM + ' · ' : '') + (isNew ? '퇴직금 등록' : sevKind(s) + (s.AUTO ? ' (자동 계산, 저장 전)' : ' 수정')), $box);
	}
	// 「💼 퇴직금」 창: 전체 목록(연도 칩) · 등록 · 명세서(PDF) 올리기 → 읽은 결과 확인 표 → 체크한 줄 저장
	var sevYears = null;
	function sevList() {
		hrPost('/admin/pay/sevListData.do', {}, function(res) {
			var rows = res.result.rows, staff = res.result.staff, $box = $('<div>');
			var years = {}; rows.forEach(function(r) { years[r.PAY_YM.substring(0, 4)] = (years[r.PAY_YM.substring(0, 4)] || 0) + 1; });
			if (!sevYears) { sevYears = {}; Object.keys(years).forEach(function(y) { sevYears[y] = true; }); }
			var $file = $('<input type="file" accept=".pdf" class="d-none" id="sevPdf">').on('change', function() { if (this.files.length) sevRead(this.files[0], staff); this.value = ''; });
			var $top = $('<div class="d-flex flex-wrap align-items-center mb-2" style="gap:6px">');
			Object.keys(years).sort().reverse().forEach(function(y) {
				$top.append($('<button type="button" class="pl-chip">').toggleClass('on', !!sevYears[y]).attr('aria-pressed', !!sevYears[y]).text(y + '년 ' + years[y]).on('click', function() { sevYears[y] = !sevYears[y]; $('#dpInfo').modal('hide'); setTimeout(sevList, 300); }));
			});
			// 엑셀·드라이브: 지금 보이는(체크한 연도) 줄
			var sevSpec = { screen: 'XL_SEV', title: '퇴직금', ym: function() { return ym; },
				name: function() { return '이에스티_퇴직금_' + Object.keys(sevYears).filter(function(y) { return sevYears[y]; }).sort().join('·'); },
				file: function() {
					return xlDrive.grid([{ name: '퇴직금', head: ['성명', '종류', '정산 기간', '귀속월', '지급일', '퇴직금', '퇴직소득세', '지방세', '실수령', '출처', '메모'], sum: [5, 6, 7, 8],
						rows: shown.map(function(r) { return [r.STAFF_NM, sevKind(r), r.START_DT + ' ~ ' + r.END_DT, r.PAY_YM, r.PAY_DT || '', Number(r.AMT || 0), Number(r.IT_AMT || 0), Number(r.LIT_AMT || 0), Number(r.NET || 0), SEV_SRC[r.SRC_CD] || '', r.MEMO || '']; }) }], '퇴직금');
				} };
			$top.append($('<span class="mr-auto">')).append(xlDrive.buttons(sevSpec)).append($file)
				.append($('<button type="button" class="btn btn-sm btn-outline-secondary">📎 명세서(PDF) 올리기</button>').on('click', function() { $file.click(); }))
				.append($('<button type="button" class="btn btn-sm btn-primary">＋ 퇴직금 등록</button>').on('click', function() { sevPopup({ SRC_CD: 'USER' }, staff, sevList); }));
			var $t = $('<table class="table table-sm table-bordered mb-0 sev-tbl">').append('<thead class="thead-light"><tr><th>성명</th><th>종류</th><th>정산 기간</th><th>귀속월</th><th>지급일</th><th class="text-right">퇴직금</th><th class="text-right">퇴직소득세</th><th class="text-right">지방세</th><th class="text-right">실수령</th><th>출처</th><th>메모</th></tr></thead>');
			var $b = $('<tbody>').appendTo($t), shown = rows.filter(function(r) { return sevYears[r.PAY_YM.substring(0, 4)]; });
			shown.forEach(function(r) {
				$b.append($('<tr class="pick" tabindex="0">').append($('<td class="font-weight-bold">').text(r.STAFF_NM), $('<td>').text(sevKind(r)), $('<td>').text(r.START_DT + ' ~ ' + r.END_DT), $('<td>').text(r.PAY_YM), $('<td>').text(r.PAY_DT || ''),
					$('<td class="text-right">').text(dpWon(r.AMT)), $('<td class="text-right">').text(dpWon(r.IT_AMT)), $('<td class="text-right">').text(dpWon(r.LIT_AMT)), $('<td class="text-right font-weight-bold">').text(dpWon(r.NET)),
					$('<td>').append(SEV_SRC[r.SRC_CD] || '').append(r.FILE_SQ ? $('<a class="ml-1" target="_blank" rel="noopener">').attr({ href: '/admin/pay/sevFile.do?FILE_SQ=' + r.FILE_SQ, 'aria-label': '명세서 원본' }).text('📄').on('click', function(e) { e.stopPropagation(); }) : ''),
					$('<td>').text(r.MEMO || '')).on('click keydown', function(e) { if (e.type === 'keydown' && e.key !== 'Enter') return; $('#dpInfo').modal('hide'); setTimeout(function() { sevPopup(r, null, sevList); }, 300); }));
			});
			if (!shown.length) $b.append('<tr><td colspan="11" class="text-center text-muted py-4">' + (rows.length ? '체크한 연도에 퇴직금이 없습니다.' : '아직 등록한 퇴직금이 없습니다. 명세서(PDF)를 올리거나 ＋ 퇴직금 등록을 누르세요.') + '</td></tr>');
			$box.append($top).append($('<div class="table-responsive" style="max-height:60vh">').append($t))
				.append('<div class="small text-muted mt-2">줄을 누르면 고칩니다. 그 달 급여관리·투입현황에 급여 줄 아래 연한 빨간 줄로 보입니다. 중간정산은 퇴사가 아니라 다음 퇴직금을 정산 끝 다음 날부터 셉니다.</div>');
			var $dlg = $('#dpInfo .modal-dialog').css('max-width', '1100px');
			$('#dpInfo').one('hidden.bs.modal', function() { $dlg.css('max-width', ''); });
			dpInfo('💼 퇴직금 ' + rows.length + '건', $box);
		});
	}
	// 명세서 읽기 → 확인 표(직원 연결·종류를 고칠 수 있음) → 체크한 줄 저장(같은 사람·정산 끝이 있으면 덮어씀)
	function sevRead(file, staff) {
		var fd = new FormData();
		fd.append('file', file);
		$('#dpInfoBody').append('<div class="text-muted mt-2" id="sevReading">명세서 읽는 중…</div>');
		$.ajax({ url: '/admin/pay/sevReadData.do', type: 'POST', data: fd, processData: false, contentType: false }).done(function(res) {
			$('#sevReading').remove();
			if (res.error) return bootbox.alert(res.error);
			var rows = res.result.rows, $b = $('<tbody>');
			rows.forEach(function(r, i) {
				var $pick = $('<select class="form-control form-control-sm" style="min-width:170px">').attr('aria-label', r.NAME + ' 직원 연결').append('<option value="">직원 연결 필요</option>')
					.append(staff.map(function(x) { return $('<option>').val(x.STAFF_SQ).text(x.STAFF_NM + ' · 입사 ' + (x.JOIN_DT || '?')); })).val(r.STAFF_SQ ? String(r.STAFF_SQ) : '');
				var $kind = $('<select class="form-control form-control-sm"><option value="RETIRE">퇴직</option><option value="MID">중간정산</option></select>').val(r.KIND_CD).attr('aria-label', r.NAME + ' 종류');
				var st = !r.OK ? '<span class="dp-pill bad">금액 확인(지급−공제≠차인)</span>' : r.DUP_SQ ? '<span class="dp-pill warn">덮어씀</span>' : '<span class="dp-pill ok">새로</span>';
				$b.append($('<tr>').data('i', i).append($('<td>').append($('<input type="checkbox" class="sev-chk">').prop('checked', !!r.OK).attr('aria-label', r.NAME + ' 저장')), $('<td>').text(r.PAGE + '쪽'), $('<td class="font-weight-bold">').text(r.NAME),
					$('<td>').append($pick), $('<td>').append($kind), $('<td>').text(r.START_DT + ' ~ ' + r.END_DT + (r.EXCL_MONTHS ? ' (제외 ' + r.EXCL_MONTHS + '개월)' : '')), $('<td>').text(r.PAY_YM),
					$('<td class="text-right">').text(dpWon(r.AMT)), $('<td class="text-right">').text(dpWon(r.IT_AMT)), $('<td class="text-right">').text(dpWon(r.LIT_AMT)), $('<td class="text-right font-weight-bold">').text(dpWon(r.NET_PDF)), $('<td>').html(st)));
			});
			var $t = $('<table class="table table-sm table-bordered mb-2 sev-tbl">').append('<thead class="thead-light"><tr><th></th><th>쪽</th><th>명세서 성명</th><th>직원 연결</th><th>종류</th><th>정산 기간</th><th>귀속월</th><th class="text-right">퇴직금</th><th class="text-right">소득세</th><th class="text-right">지방세</th><th class="text-right">차인지급액</th><th>상태</th></tr></thead>').append($b);
			var $save = $('<button type="button" class="btn btn-sm btn-primary">체크한 줄 저장</button>').on('click', function() {
				var todo = $b.find('tr').filter(function() { return $(this).find('.sev-chk').prop('checked'); }).get();
				if (!todo.length) return bootbox.alert('저장할 줄을 체크하세요.');
				if (todo.some(function(tr) { return !$(tr).find('select').first().val(); })) return bootbox.alert('체크한 줄의 직원을 모두 연결해 주세요.');
				var n = 0;
				(function next() {
					if (!todo.length) { hrToast('퇴직금 ' + n + '건 저장'); $('#dpInfo').modal('hide'); loadPay(render); setTimeout(sevList, 300); return; }
					var $tr = $(todo.shift()), r = rows[$tr.data('i')], $s = $tr.find('select');
					hrPost('/admin/pay/sevSaveData.do', { STAFF_SQ: $s.eq(0).val(), KIND_CD: $s.eq(1).val(), PAY_YM: r.PAY_YM, START_DT: r.START_DT, END_DT: r.END_DT, PAY_DT: '', AMT: r.AMT, IT_AMT: r.IT_AMT, LIT_AMT: r.LIT_AMT,
						AVG_WAGE: r.AVG_WAGE || '', SRC_CD: 'PDF', FILE_SQ: r.FILE_SQ, FILE_PAGE: r.PAGE, MEMO: '' }, function() { n++; next(); });
				})();
			});
			$('#dpInfoBody').empty().append($('<div class="mb-2 font-weight-bold">').text('명세서 ' + rows.length + '명 읽음 — 확인 후 저장하세요')).append($('<div class="table-responsive" style="max-height:60vh">').append($t))
				.append($('<div class="d-flex" style="gap:6px">').append($('<span class="small text-muted mr-auto">').text('직원은 급여대장 사번 연결표 → 같은 이름 한 명으로 맞췄습니다. 정산 끝 뒤에도 재직 중이면 중간정산으로 골라 두었습니다. 원본 PDF 는 그 줄에 보관됩니다.'))
					.append($('<button type="button" class="btn btn-sm btn-outline-secondary">취소</button>').on('click', function() { $('#dpInfo').modal('hide'); setTimeout(sevList, 300); })).append($save));
		}).fail(function() { $('#sevReading').remove(); bootbox.alert('명세서를 읽지 못했습니다.'); });
	}

	function visibleCols() { return COLS.filter(function(c) { return (!c[2] || data.canPay) && !(PAY_MODE && PAY_HIDE.indexOf(c[0]) >= 0); }); }
	function defaultOrder() { return visibleCols().map(function(c) { return c[0]; }); }
	function colLabel(k) { var c = COLS.filter(function(x) { return x[0] === k; })[0]; return c[1] + (c[2] ? ' 🔒' : ''); }
	function staffLabel(s) { return s.STAFF_NM + (s.JOIN_DT ? ' (' + s.JOIN_DT + ')' : ''); }
	function typeName(cd) { return hrCodeName('HR_EMP_TYPE', cd); }

	function remain(r) {
		if (r.STATE === 'WAIT') return { text: '대기 ' + today.diff(moment(r.END_DT), 'days') + '일', tone: 'warn', days: -1 };
		if (r.STATE === 'FUTURE' || moment(r.START_DT).isAfter(today)) return { text: moment(r.START_DT).diff(today, 'days') + '일 뒤 투입', tone: 'rent', days: 9998 };
		if (!r.END_DT) return { text: '미정', tone: '', days: 9999 };
		if (moment(r.END_DT).isBefore(today)) return { text: moment(r.END_DT).format('M/D') + ' 철수', tone: '', days: -2 };
		var d = moment(r.END_DT).diff(today, 'days');
		return { text: 'D-' + d, tone: d <= 14 ? 'bad' : d <= 30 ? 'warn' : '', days: d };
	}

	function tenure(joinDt) {
		var from = moment(joinDt, 'YYYY-MM-DD', true);
		if (!from.isValid() || today.isBefore(from)) return '';
		var m = today.diff(from, 'months');
		return (m >= 12 ? Math.floor(m / 12) + '년 ' : '') + (m % 12) + '개월';
	}

	// 드롭다운에는 지금 표에 나온 줄(기준월·칩·검색)의 값만(피드백 83). 드롭다운끼리는 서로 거르지 않는다. 매출처는 업체관리에서 쓰는 업체만
	var fltSkip = false;
	function fillFilters() {
		var labels = { CLIENT_NM: '고객사(메모)', SALE_PARTNER_NM: '매출처', WORK_AREA: '지역', GRADE_CD: '등급' }, live = {}, kw = $.trim($('#keyword').val()).toLowerCase();
		data.partners.forEach(function(p) { if (p.USE_YN === 'Y') live[p.PARTNER_SQ] = 1; });
		fltSkip = true;
		var rows = view === 'timeline' ? filtered() : [].concat.apply([], monthGroups().map(function(g) {
			return (g.kind ? [g.top] : g.rows).filter(function(x) { return matches(x, kw, !!g.kind || page === 'LEAVE'); });
		}));
		if (view === 'timeline' && page === 'LEAVE') rows = rows.filter(leavingIn);
		fltSkip = false;
		$('.dp-filter').each(function() {
			var $s = $(this), f = $s.data('field'), keep = $s.val();
			// 고른 값은 표에서 사라져도 풀 때까지 남긴다. 시크릿을 꺼서 볼 수 없게 된 값은 푼다
			if (keep && !data.all.some(function(r) { return r[f] === keep && showSecret(r); })) keep = '';
			var vals = rows.filter(function(r) { return f !== 'SALE_PARTNER_NM' || live[r.SALE_PARTNER_SQ]; }).map(function(r) { return r[f]; }).concat(keep || [])
				.filter(function(v, i, a) { return v && !/^\s*-?\s*$/.test(v) && a.indexOf(v) === i; }).sort();
			$s.empty().append($('<option value="">').text(labels[f] + ' 전체'));
			vals.forEach(function(v) { $s.append($('<option>').val(v).text(v)); });
			$s.val(keep || '').prop('hidden', !vals.length);
		});
	}

	function showSecret(r) { return !r.SECRET || $('#showSecret').prop('checked'); }
	function secretFirst(a, b) { return (b.SECRET ? 1 : 0) - (a.SECRET ? 1 : 0); }

	function filtered() {
		var kw = $.trim($('#keyword').val()).toLowerCase();
		return data.current.filter(function(r) {
			if (r.STATE !== 'ACTIVE' || !showSecret(r) || away(r.STAFF_SQ)) return false;
			return matches(r, kw);
		}).sort(function(a, b) { return secretFirst(a, b) || remain(a).days - remain(b).days || String(a.STAFF_NM).localeCompare(String(b.STAFF_NM), 'ko'); });
	}

	function matches(r, kw, anyChip) {
		if (!anyChip && !checked[chipOf(effType(r))]) return false;
		var ok = true;
		if (!fltSkip) $('.dp-filter').each(function() { if ($(this).val() && r[$(this).data('field')] !== $(this).val()) ok = false; });
		return ok && (!kw || [r.STAFF_NM, r.PRJ_NM, r.CLIENT_NM].some(function(v) { return v && String(v).toLowerCase().indexOf(kw) >= 0; }));
	}

	// 기준월에 걸친 투입을 사람별로 묶는다. 최근 건이 윗줄(top), 나머지는 └ 줄
	function monthGroups(anyChip) {
		var first = moment(ym + '-01'), last = first.clone().endOf('month'), kw = $.trim($('#keyword').val()).toLowerCase(), by = {}, keys = [];
		// 내근직·휴직중은 칩을 켰을 때만 같은 표에 섞는다. 그 달 건이 없으면 마지막 내근·휴직 건 한 줄
		var kindOf = function(sq) { return restOf(sq) ? 'REST' : isOffice(sq) ? 'OFFICE' : ''; };
		function put(x) { if (!by[x.STAFF_SQ]) { by[x.STAFF_SQ] = []; keys.push(x.STAFF_SQ); } by[x.STAFF_SQ].push(x); }
		data.all.forEach(function(x) {
			if (moment(x.START_DT).isAfter(last) || (x.END_DT && moment(x.END_DT).isBefore(first)) || !showSecret(x)) return;
			var k = kindOf(x.STAFF_SQ);
			if (!k || checked['_' + k]) put(x);
		});
		if (checked._OFFICE) officeList().forEach(function(o) { if (!by[o.s.STAFF_SQ] && o.x) put(o.x); });
		if (checked._REST) restList().forEach(function(o) { if (!by[o.s.STAFF_SQ]) put(o.x); });
		// 기준일: 이번 달이면 오늘, 아니면 그 달 말일. 그날 진행 중인 건이 윗줄(급여 칸도 그 줄)
		var ref = ym === YM ? today : last;
		var groups = keys.map(function(k) {
			var rows = by[k].slice().sort(function(a, b) { return b.START_DT.localeCompare(a.START_DT); });
			// 체크 안 한 형태의 건(정규직의 기타계약·외부 몫 등)은 줄·합계에서 아예 뺀다. 내근·휴직 사람은 모두
			if (!anyChip && !kindOf(k)) rows = rows.filter(function(x) { return checked[chipOf(effType(x))]; });
			if (!rows.length) return null;
			// 수습도 정규직이다. 같은 달 수습·정규 건이 함께 있으면 정규 건 한 줄만 보인다(수습 D-n 은 형태 칸에)
			if (dpProbReg(rows.map(function(x) { return x.EMP_TYPE_CD; }))) rows = rows.filter(function(x) { return x.EMP_TYPE_CD !== 'PROBATION'; });
			// 휴가 건(대기-유급휴가 등)은 └ 줄이 아니라 윗줄 프로젝트 칸의 🏖 표시로
			var leaves = rows.filter(isLeave);
			if (leaves.length < rows.length) rows = rows.filter(function(x) { return !isLeave(x); }); else leaves = [];
			var now = rows.filter(function(x) { return !moment(x.START_DT).isAfter(ref) && (!x.END_DT || !moment(x.END_DT).isBefore(ref)); })[0];
			if (now) rows = [now].concat(rows.filter(function(x) { return x !== now; }));
			// 퇴직금 줄은 급여 줄 아래로(12/2 사용자, 줄 전체 빨강)
			var sev = rows.filter(isSevRow);
			if (sev.length && sev.length < rows.length) rows = rows.filter(function(x) { return !isSevRow(x); }).concat(sev);
			return { top: rows[0], rows: rows, leaves: leaves, kind: kindOf(k) };
		}).filter(Boolean);
		if (checked._IDLE) idleInMonth().forEach(function(o) {
			if (by[o.s.STAFF_SQ]) return;
			var last1 = o.last || {}, r = { STAFF_SQ: o.s.STAFF_SQ, STAFF_NM: o.s.STAFF_NM, SECRET: o.s.SECRET, JOIN_DT: o.s.JOIN_DT, HOME_ADDR: o.s.ADDR, EMP_TYPE_CD: last1.EMP_TYPE_CD, PSEUDO: true,
				STATE: o.kind === 'WAIT' ? 'WAIT' : o.kind === 'FUTURE' ? 'FUTURE' : '', END_DT: o.kind === 'WAIT' ? last1.END_DT : '', START_DT: o.kind === 'FUTURE' ? o.future.START_DT : '' };
			groups.push({ top: r, rows: [r], leaves: [], kind: 'IDLE', idle: o });
		});
		// 투입예정: 다음 달에 시작하는 투입 건 모두(12/30 사용자: 기준월에 투입 중인 사람의 다음 투입도 따로 한 줄). 합계에는 넣지 않는다
		if (checked._FUTURE) futureNew().forEach(function(x) { if (!by[x.STAFF_SQ]) by[x.STAFF_SQ] = [x]; groups.push({ top: x, rows: [x], leaves: [], kind: 'FUTURE' }); });
		// 급여 모드: 그 달 급여 줄은 있는데 걸친 투입 건이 없는 사람(추천비만 받는 사람 등)도 한 줄. 내근·휴직·대기는 위 칩이 정한다
		if (PAY_MODE) {
			var idleSq = {}; idleInMonth().forEach(function(o) { idleSq[o.s.STAFF_SQ] = 1; });
			Object.keys(pay.by).forEach(function(k) {
				var p = pay.by[k];
				// 퇴사한 추천인의 추천비 줄(인재추천)은 급여를 받는 사람이라 형태 칩과 상관없이 늘 보인다
				var refRow = hrCodeParent('HR_EMP_TYPE', p.EMP_TYPE_CD) === 'EXTERNAL_ETC';
				if (by[p.STAFF_SQ] || kindOf(p.STAFF_SQ) || idleSq[p.STAFF_SQ] || !showSecret(p) || (!anyChip && !refRow && !checked[chipOf(p.EMP_TYPE_CD)])) return;
				var r = { STAFF_SQ: p.STAFF_SQ, STAFF_NM: p.STAFF_NM, SECRET: p.SECRET, JOIN_DT: p.JOIN_DT, EMP_TYPE_CD: p.EMP_TYPE_CD, PSEUDO: true, STATE: '', START_DT: '', END_DT: '' };
				groups.push({ top: r, rows: [r], leaves: [], kind: 'PAYONLY' });
			});
		}
		// 퇴사자 탭(12/4 사용자, 칩에서 옮김): 인사카드 퇴사일이 기준월인 사람만 모아 본다. 그 달 투입이 없는(먼저 철수한) 사람은 마지막 투입 건 한 줄
		// 형태 칩(형태·내근·휴직)이 꺼져 있어도 그 달 퇴사자는 모두
		if (page === 'LEAVE' && !anyChip) {
			var lg = monthGroups(true).filter(function(g) { return leavingIn(g.top); }), has = {};
			lg.forEach(function(g) { has[g.top.STAFF_SQ] = 1; });
			leaversIn().forEach(function(x) { if (!has[x.STAFF_SQ] && matches(x, kw, true)) lg.push({ top: x, rows: [x], leaves: [], kind: 'LEAVE' }); });
			return lg;
		}
		return groups.filter(function(g) { return g.kind ? matches(g.top, kw, true) : g.rows.some(function(x) { return matches(x, kw, anyChip); }); });
	}
	function leavingIn(x) { return leaveDt(x).substring(0, 7) === ym; }
	// 인재추천 탭(12/2, 예전 외부기타): 추천비를 받는 추천인 모두 — 퇴사했거나 계약 중이 아니어도. { s 인사, x 진행 중(없으면 마지막) 투입, links 추천한 사람들, left 퇴사 }
	function refList() {
		return Object.keys(REF.byRef || {}).map(function(sq) {
			var s = (REF.staff || []).filter(function(x) { return String(x.STAFF_SQ) === sq; })[0] || {}, d = staffOf(+sq), mine = depsOf(+sq);
			var x = mine.filter(isActive)[0] || mine.slice().sort(function(a, b) { return String(b.START_DT).localeCompare(String(a.START_DT)); })[0] || null;
			return { sq: +sq, nm: s.STAFF_NM || (REF.byRef[sq][0] || {}).REFERRER_NM, secret: d.SECRET, x: x, now: !!(x && isActive(x)), left: s.STATUS_CD === 'LEFT', links: REF.byRef[sq],
				join: d.JOIN_DT || (x && x.JOIN_DT) || '', leave: String(s.LEAVE_DT || '').substring(0, 10) };
		}).filter(function(o) { return !o.secret || $('#showSecret').prop('checked'); })
			.sort(function(a, b) { return (a.left - b.left) || String(a.nm).localeCompare(String(b.nm), 'ko'); });
	}
	function renderRefTab(list) {
		var $t = $('<table class="table table-sm cal-table mb-0">').append('<thead><tr><th>추천인</th><th>구분</th><th>입사일</th><th>퇴사일</th><th>지금 형태</th><th>추천한 사람 · 회차</th><th class="dp-num">받음</th><th class="dp-num">남음</th><th>지급 방식</th></tr></thead>');
		var $b = $('<tbody>').appendTo($t);
		if (!list.length) boEmpty($b, '추천비를 받는 추천인이 없습니다. 추천인재 칸(💰)에서 추천인을 넣으면 여기에 모입니다.');
		// 회차 한 칸: 회차·지급 달·금액, 색 = 상태(초록 지급완료 · 파랑 이번/다음 · 주황 퇴사 후 지급 · 회색 그 뒤 · 빨강 중지/못 채움). 마우스를 올리면 상태 글
		function pill(s) {
			var st = refState(s), ic = refLate(s) ? '!' : refPending(s) ? '…' : { PAID: '✓', NOREC: '?', NOW: '●', NEXT: '→', LATER: '…', STOP: '✕', MISS: '✕' }[s.STATUS] || '';
			return $('<span class="rf-pill">').addClass(st[0]).attr('title', st[1]).text(ic + ' ' + s.STEP + (s.YM ? ' ' + refYm(s.YM) : '') + ' ' + dpWon(s.AMT));
		}
		list.forEach(function(o) {
			var got = 0, rest = 0;
			o.links.forEach(function(l) { var m = refSums(l); got += m.got; rest += m.rest; });
			var tag = o.left ? ['퇴사', 'r'] : o.now ? ['계약 중', 'o'] : ['계약 없음', 'w'];
			$b.append($('<tr>').toggleClass('dp-secret', !!o.secret)
				.append($('<td>').append(o.secret ? $('<span title="시크릿">').text('🔒 ') : '').append($('<button type="button" class="dp-name">').text(o.nm).on('click', function() { if (o.x && !o.left) openDetail(o.x); else refPopup(o.links[0]); })))
				.append($('<td>').append($('<span class="dp-st">').addClass(tag[1]).text(tag[0])))
				.append($('<td>').text(o.join)).append($('<td>').text(o.leave))
				.append($('<td>').text(o.left ? '—' : o.x ? typeLabel(o.x) : ''))
				.append($('<td>').append(o.links.map(function(l) {
					return $('<div class="rf-line">').append($('<button type="button" class="btn btn-link btn-sm p-0 mr-1 font-weight-bold">').text(l.STAFF_NM).on('click', function() { refPopup(l); }),
						l.steps.length ? l.steps.map(pill) : $('<span class="text-muted small">').text('회차 없음'));
				})))
				.append($('<td class="dp-num">').text(dpWon(got))).append($('<td class="dp-num">').text(dpWon(rest)))
				.append($('<td>').text(o.left ? refOutNm(o.links[0].REFERRER_WAY) : '상여')));
		});
		$('#altView').empty().append($('<div class="small text-muted mb-2">').html('추천비를 받는 사람만 모아 봅니다(퇴사한 추천인도). 회차: <span class="rf-ok">✓ 지급완료</span> · <span class="rf-next">● 이번 달 → 다음</span> · <span class="rf-out">퇴사 후 지급</span> · <span class="rf-mut">… 그 뒤</span> · <span class="rf-bad">! 예정 달 지났는데 미지급 · ? 지급 기록 없음 · ✕ 중지·못 채움</span>. 지급 방식은 추천한 사람 이름을 눌러 바꿔요.')).append($t);
	}
	// ── 결정할 것(12/2 사용자: 담당자는 의사결정만): 지급 달이 된 상여·인재추천 회차. 급여 권한이 있을 때만(주소가 막히면 탭이 안 생김) ──
	var DUE = { list: [], ready: false };
	function dueLoad(then) {
		$.post('/admin/pay/bonusDueData.do').done(function(res) {
			if (!res || res.error || !$.isArray(res.result)) return;
			DUE.list = res.result;
			DUE.ready = true;
			if (data) render();
			if (then) then();
		});
	}
	// how = PAY 지급 · NEXT 다음 달로 · STOP 지급 안 함(사유). 끝나면 결정 목록·추천·급여·열린 팝업 상여 탭을 새로
	function dueDecide(d, how, done) {
		function send(why) {
			hrPost('/admin/pay/bonusDecideData.do', { BONUS_SQ: d.BONUS_SQ, PERSON_SQ: d.PERSON_SQ, MONTHS: d.MONTHS, HOW: how, REASON: why || '' }, function() {
				dueLoad(function() { var c = window.dpCurDetail; if (c && $('#detailModal').is(':visible')) { chkTab(c); if (BNX) bonusTab(c, true); } });
				if (d.REFERRAL) refLoad(REF.base);
				if (data && data.canPay) loadPay(render);
				if (done) done();
			});
		}
		if (how === 'PAY') return send('');
		// 12/3 사용자: 정상 지급이 아니면(익월이관 · 미지급) 사유를 꼭 적는다
		bootbox.prompt({ title: d.RECIPIENT_NM + ' ' + d.BONUS_NM + ' ' + d.STEP + ' ' + (how === 'STOP' ? '미지급' : '익월이관') + ' — 사유(필수)', inputType: 'textarea', callback: function(v) {
			if (v === null) return;
			if (!$.trim(v)) { bootbox.alert('사유를 적어 주세요.'); return false; }
			send($.trim(v));
		} });
	}
	function dueButtons(d) {
		return $('<span class="text-nowrap">').append(
			$('<button type="button" class="btn btn-sm btn-success py-0">').text('지급').attr('title', '계산대로 ' + dpYmLabel(d.YM && d.YM >= moment().format('YYYY-MM') ? d.YM : moment().format('YYYY-MM')) + ' 급여에 나가요').on('click', function() { dueDecide(d, 'PAY'); }), ' ',
			$('<button type="button" class="btn btn-sm btn-outline-info py-0">').text('익월이관').attr('title', '사유를 적고 한 달 미뤄요(다음 달에 다시 물어요)').on('click', function() { dueDecide(d, 'NEXT'); }), ' ',
			$('<button type="button" class="btn btn-sm btn-outline-danger py-0">').text('미지급').attr('title', '사유를 적고 이 회차를 빼요(나중에 다시 지급으로 되돌릴 수 있어요)').on('click', function() { dueDecide(d, 'STOP'); }));
	}
	// 지급 조건(12/8 사용자: 한눈에): 초록 「✓ 6개월 만근」 + 기간, 못 채웠으면 빨강. 나머지 사실은 아래 작은 글씨
	function dueFacts(d) {
		var out = [];
		if (d.GOAL_TXT) out.push($('<div class="d-flex align-items-center flex-wrap" style="gap:6px">').append(
			$('<span class="badge">').addClass(d.GOAL_OK ? 'badge-success' : 'badge-danger').css({ fontSize: '12px', padding: '4px 8px' }).text((d.GOAL_OK ? '✓ ' : '✕ ') + d.GOAL_TXT + (d.GOAL_OK ? ' 달성' : ' 못 채움')),
			$('<span class="font-weight-bold">').text(d.GOAL_SPAN || '')));
		(d.FACTS || []).forEach(function(f) { out.push($('<div class="small">').addClass(f.bad ? 'text-danger font-weight-bold' : 'text-muted').text(f.t)); });
		return out;
	}
	// 이전 상여 전체보기(피드백 79): 마감된 달에 나간 상여. who 를 주면 그 이름으로 걸러 연다(카드가 나뉘어 있어도 이름이 같으면 같이 보임)
	function paidPopup(who) {
		hrPost('/admin/pay/bonusPaidData.do', {}, function(res) {
			var all = (res.result || []).filter(showSecret);
			var $q = $('<input type="search" class="form-control form-control-sm" id="bpKeyword" placeholder="이름 검색" aria-label="이름 검색" style="max-width:180px">').val(who || '');
			var $y = $('<select class="form-control form-control-sm" id="bpYear" aria-label="지급 연도" style="max-width:130px">').append('<option value="">전체 연도</option>');
			all.map(function(r) { return r.PAY_YM.substring(0, 4); }).filter(function(y, i, a) { return a.indexOf(y) === i; }).forEach(function(y) { $y.append($('<option>').val(y).text(y + '년')); });
			var $b = $('<tbody>'), $sum = $('<div class="font-weight-bold mt-2" id="bpSum" aria-live="polite">');
			var $t = $('<table class="table table-sm cal-table mb-0" id="bpList">').append('<thead><tr><th>지급 달</th><th>이름</th><th>종류</th><th class="dp-num">금액</th><th>그때 계약</th><th>메모</th></tr></thead>', $b);
			function draw() {
				var q = $.trim($q.val()), y = $y.val(), sum = 0;
				var list = all.filter(function(r) { return (!q || String(r.STAFF_NM).indexOf(q) >= 0) && (!y || r.PAY_YM.substring(0, 4) === y); });
				$b.empty();
				if (!list.length) boEmpty($b, '지급한 상여가 없어요.');
				list.forEach(function(r) {
					sum += Number(r.AMT);
					$b.append($('<tr>').append($('<td class="text-nowrap">').attr('data-sort', r.PAY_YM).text(dpYmLabel(r.PAY_YM)),
						$('<td class="text-nowrap">').text(r.STAFF_NM).append(r.LEFT_YN === 'Y' ? $('<span class="rf-left">').text('퇴사') : ''),
						$('<td class="text-nowrap">').text(r.KIND_NM), $('<td class="dp-num">').text(dpWon(r.AMT)), $('<td class="text-nowrap">').text(typeName(r.EMP_TYPE_CD)),
						$('<td class="small text-truncate" style="max-width:260px">').attr('title', r.MEMO || '').text(r.MEMO || '')));
				});
				$sum.text(list.length + '건 · 합계 ' + dpWon(sum) + '원');
			}
			$q.on('input', draw);
			$y.on('change', draw);
			draw();
			bootbox.dialog({ title: '이전 상여 전체보기', size: 'large', message: $('<div>').append(
				$('<div class="small text-muted mb-2">').text('마감한 달까지 실제로 나간 상여예요(업체 계약 · 퇴사한 사람 포함). 아직 마감하지 않은 달은 나오지 않아요.'),
				$('<div class="d-flex mb-2" style="gap:6px">').append($q, $y), $('<div class="table-responsive" style="max-height:60vh">').append($t), $sum), buttons: { ok: { label: '닫기', className: 'btn-secondary' } } });
		});
	}
	function renderDueTab() {
		var $t = $('<table class="table table-sm cal-table mb-0">').append('<thead><tr><th>받는 사람</th><th>상여 · 회차</th><th>대상</th><th class="dp-num">금액</th><th>지급 달</th><th>지급 조건</th><th>결정</th></tr></thead>');
		var $b = $('<tbody>').appendTo($t), sum = 0;
		if (!DUE.list.length) boEmpty($b, '이번 달 결정할 상여 · 인재추천이 없어요.');
		DUE.list.forEach(function(d) {
			sum += Number(d.AMT || 0);
			$b.append($('<tr>').toggleClass('table-warning', !!d.LATE)
				.append($('<td>').append($('<button type="button" class="dp-name">').text(d.RECIPIENT_NM || '').on('click', function() { if (typeof boStaffPop === 'function') boStaffPop(d.RECIPIENT_SQ, function() { load(); }); }), ' ',
					$('<button type="button" class="btn btn-sm btn-outline-secondary py-0 bp-one">').text('이전 상여').attr('title', '이 사람이 지금까지 받은 상여를 봐요').on('click', function() { paidPopup(d.RECIPIENT_NM); })))
				.append($('<td>').text(d.BONUS_NM + ' ' + d.STEP))
				.append($('<td>').text(d.REFERRAL ? '추천인재 ' + (d.PERSON_NM || '') : '본인'))
				.append($('<td class="dp-num">').text(dpWon(d.AMT)))
				.append($('<td>').text(d.YM ? dpYmLabel(d.YM) : '—').append(d.LATE ? $('<div>').append($('<span class="badge badge-danger">').text('지급누락')) : ''))
				.append($('<td style="white-space:normal;min-width:300px">').append(dueFacts(d)))
				.append($('<td>').append(dueButtons(d))));
		});
		var $all = $('<button type="button" class="btn btn-sm btn-success ml-auto">').text('사실에 빨간 줄 없는 것 모두 지급').prop('disabled', !DUE.list.some(dueClean)).on('click', function() {
			var ok = DUE.list.filter(dueClean);
			bootbox.confirm(ok.length + '건 · ' + dpWon(ok.reduce(function(s, d) { return s + Number(d.AMT || 0); }, 0)) + '원을 지급으로 정할까요?<div class="small text-muted mt-1">' + ok.map(function(d) { return dpEsc(d.RECIPIENT_NM + ' ' + d.BONUS_NM + ' ' + d.STEP); }).join(' · ') + '</div>', function(yes) {
				if (!yes) return;
				var i = 0;
				(function next() { if (i < ok.length) hrPost('/admin/pay/bonusDecideData.do', { BONUS_SQ: ok[i].BONUS_SQ, PERSON_SQ: ok[i].PERSON_SQ, MONTHS: ok[i].MONTHS, HOW: 'PAY' }, function() { i++; next(); }); else { dueLoad(); refLoad(REF.base); loadPay(render); } })();
			});
		});
		$('#altView').empty().append($('<h6 class="font-weight-bold mb-1">').text('💰 복지 · 상여 결정 ' + DUE.list.length + '건 ').append($('<button type="button" class="btn btn-sm btn-primary py-0 ml-1" id="btnBonusPaid">').text('이전 상여 전체보기').on('click', function() { paidPopup(); })))
			.append($('<div class="d-flex align-items-center flex-wrap mb-2" style="gap:8px">').append($('<div class="small text-muted">').html(
			'지급 달이 된 상여 · 인재추천이에요. 금액은 계산돼 있지만 <b>「지급」을 눌러야 그 달 급여에 들어가요</b>(그 전에는 빠져 있음). <b>지급</b> · <b>익월이관</b>(한 달 미룸, 사유) · <b>미지급</b>(사유) 중 하나만 고르면 돼요. 빨간 사실(퇴직 · 조건 못 채움 · 기록 없음)은 살펴보고 정해 주세요. 노란 줄 · <b>지급누락</b> = 지급 달이 지났는데 정하지 않아 급여에 안 들어간 것. 합계 ' + dpWon(sum) + '원. 급여의 이상한 것은 「확인사항」 탭에서.'), $all)).append($t);
	}
	// ── 확인사항 탭 아래 묶음(12/3 사용자): 기준월 급여 줄에 걸린 이상한 것·확인 사항을 사람별로 모아, 바로 「확인(문제 없음)」 또는 「수정」 ──
	// 상여·퇴사한 추천인 칩은 위 묶음(결정)과 인재추천 탭이 맡으므로 뺀다. 확인 = 급여 칸 ✕ 와 같은 저장(그 달에서 숨김)
	function oddList() {
		var out = [];
		Object.keys(pay.by || {}).forEach(function(k) {
			var r = pay.by[k];
			if (!showSecret(r)) return;
			(r.FLAGS || []).forEach(function(f) { if (f.K !== '상여' && f.K !== '퇴사한 추천인' && f.K !== '변동') out.push({ r: r, f: f }); });
		});
		// 빨간 것(꼭 봐야 하는 것) 먼저, 그다음 이름
		return out.sort(function(a, b) { return (DP_BAD_FLAG.test(b.f.K) - DP_BAD_FLAG.test(a.f.K)) || String(a.r.STAFF_NM).localeCompare(String(b.r.STAFF_NM), 'ko'); });
	}
	function oddAck(o, done) { hrPost('/admin/pay/ackData.do', { YM: ym, STAFF_SQ: o.r.STAFF_SQ, FLAG_K: o.f.K }, done); }
	// 확인 사항 한 줄: 확인(그 달에서 숨김) · 수정(직원 팝업). who = 성명·형태 칸까지(목록), 아니면 확인 사항부터(팝업 안)
	function oddTr(o, who) {
		var $act = $('<td class="text-nowrap">'), inPop = !who;
		if (!pay.closed) $act.append($('<button type="button" class="btn btn-sm btn-success py-0">').text('확인').attr('title', '문제 없음 — 이 달 확인 사항에서 숨겨요').on('click', function() { oddAck(o, function() { loadPay(function() { render(); if (inPop && window.dpCurDetail) chkTab(window.dpCurDetail); }); }); }), ' ');
		if (who) $act.append($('<button type="button" class="btn btn-sm btn-outline-primary py-0">').text('수정').attr('title', '이 사람 팝업을 열어 단가·업체·급여를 고쳐요').on('click', function() { if (typeof boStaffPop === 'function') boStaffPop(o.r.STAFF_SQ, function() { load(); loadPay(render); }); }));
		var $tr = $('<tr>').toggleClass('table-danger', DP_BAD_FLAG.test(o.f.K));
		if (who) $tr.append($('<td>').append($('<button type="button" class="dp-name">').text(o.r.STAFF_NM || '').on('click', function() { if (typeof boStaffPop === 'function') boStaffPop(o.r.STAFF_SQ, function() { load(); }); })), $('<td>').text(typeName(o.r.EMP_TYPE_CD)));
		return $tr.append($('<td>').append(dpFlag(o.f)), $('<td class="small" style="white-space:pre-line;min-width:280px">').text(o.f.D || ''), $act);
	}
	function renderOdd() {
		var list = oddList(), bad = list.filter(function(o) { return DP_BAD_FLAG.test(o.f.K); }).length;
		var $t = $('<table class="table table-sm cal-table mb-0">').append('<thead><tr><th>성명</th><th>형태</th><th>확인 사항</th><th>내용</th><th>처리</th></tr></thead>'), $b = $('<tbody>').appendTo($t);
		if (!list.length) boEmpty($b, dpYmLabel(ym) + ' 급여에 확인할 것이 없어요.');
		list.forEach(function(o) { $b.append(oddTr(o, true)); });
		// 노란 것(일할·수기·대기 등 알림성)은 한 번에 확인. 빨간 것은 하나씩 본다
		var soft = list.filter(function(o) { return !DP_BAD_FLAG.test(o.f.K); });
		var $all = $('<button type="button" class="btn btn-sm btn-outline-success ml-auto">').text('노란 것 ' + soft.length + '건 모두 확인').prop('disabled', !soft.length || !!pay.closed).on('click', function() {
			bootbox.confirm('일할 · 수기 · 대기 같은 알림 ' + soft.length + '건을 확인 완료로 숨길까요? 빨간 줄은 그대로 남아요.', function(yes) {
				if (!yes) return;
				var i = 0;
				(function next() { if (i < soft.length) oddAck(soft[i++], next); else loadPay(render); })();
			});
		});
		$('#altView').empty().append($('<h6 class="font-weight-bold mb-1">').text('🔎 이상한 것 · 확인 사항 — ' + dpYmLabel(ym) + ' 급여 ' + list.length + '건' + (bad ? ' (빨간 것 ' + bad + ')' : '')))
			.append($('<div class="d-flex align-items-center flex-wrap mb-2" style="gap:8px">').append($('<div class="small text-muted">').html(
				'위에서 고른 기준월 급여 줄에서 걸린 것이에요. 상여 · 인재추천 지급 결정은 「상여」 탭에서 해요. <b class="text-danger">빨간 줄</b> = 매출 0 · 영업이익 마이너스 · 업체/단가 빠짐 · 공제 없음 · 대장 차이. 살펴보고 맞으면 <b>확인</b>, 틀리면 <b>수정</b>으로 그 사람 팝업에서 고쳐요.' + (pay.closed ? ' 마감한 달이라 확인은 잠겨 있어요.' : '')), $all))
			.append($t);
	}
	// 빨간 사실이 하나도 없는 줄(일괄 지급 대상)
	function dueClean(d) { return !(d.FACTS || []).some(function(f) { return f.bad; }); }

	// ── 직원 팝업 「상여」 탭(12/2): 이 사람이 받을 상여를 켜고 끄고, 회차마다 언제 얼마 나가는지·결정 ──
	var BNX = null; // 상여관리 자료(항목·켠 것·회차). 상여관리 권한이 없으면 null
	var BNX_TAB = null; // 상여 탭 안에서 고른 분류 탭
	function bonusLoad(done) {
		$.post('/admin/bonus/staffBonusData.do').done(function(res) {
			BNX = res && res.result && res.result.items ? res.result : false;
			done();
		}).fail(function() { BNX = false; done(); });
	}
	function bonusTab(r, fresh) {
		var $box = $('#bonusBox');
		if (fresh || BNX === null) { $box.html('<div class="text-muted small">불러오는 중…</div>'); return bonusLoad(function() { bonusPaint(r); }); }
		bonusPaint(r);
	}
	function bonusPaint(r) {
		var $box = $('#bonusBox').empty(), sq = r.STAFF_SQ, now = moment().format('YYYY-MM');
		if (!BNX) return $box.append($('<div class="text-muted">').text('상여관리 권한이 있어야 볼 수 있어요.'));
		var items = BNX.items.filter(function(b) { return b.USE_YN === 'Y' && b.TARGET_CD !== 'REFERRER'; });
		var dueOf = DUE.list.filter(function(d) { return String(d.PERSON_SQ) === String(sq) && !d.REFERRAL; });
		var mine = function(b) { return BNX.applies.filter(function(x) { return x.BONUS_SQ === b.BONUS_SQ && String(x.STAFF_SQ) === String(sq); })[0]; };
		$('#bonusCnt').text(items.filter(mine).length);
		// 12/3 사용자: 분류(상여관리의 「분류」)마다 탭 — 일회성 · 근속상여 · 연차수당 … + 매달·N회 상여(급여관리 상여 줄)
		var MANUAL = '매달·N회 상여', groups = [];
		items.forEach(function(b) { var g = dpBonusGroup(b); if (groups.indexOf(g) < 0) groups.push(g); });
		groups.push(MANUAL);
		if (groups.indexOf(BNX_TAB) < 0) BNX_TAB = groups[0];
		var $pills = $('<ul class="nav nav-pills mb-2" role="tablist">').append(groups.map(function(g) {
			var gi = items.filter(function(b) { return dpBonusGroup(b) === g; }), late = dueOf.some(function(d) { return gi.some(function(b) { return b.BONUS_SQ === d.BONUS_SQ; }); });
			return $('<li class="nav-item">').append($('<a class="nav-link py-1" href="#" role="tab">').toggleClass('active', g === BNX_TAB).attr('aria-selected', g === BNX_TAB)
				.append(g, ' ', g === MANUAL ? '' : $('<span class="badge badge-light">').text(gi.filter(mine).length + '/' + gi.length), late ? $('<span class="text-danger ml-1" title="결정할 회차가 있어요">●</span>') : '')
				.on('click', function(e) { e.preventDefault(); BNX_TAB = g; bonusPaint(r); }));
		}));
		$box.append($pills);
		if (BNX_TAB === MANUAL) return bonusManual(r, $box);
		if (!items.length) return $box.append($('<div class="text-muted">').text('사용 중인 상여 항목이 없어요. 상여관리에서 만들어요.'));
		items.filter(function(b) { return dpBonusGroup(b) === BNX_TAB; }).forEach(function(b) {
			var a = mine(b), on = !!a, deflt = !!(a && a.DEF === 'Y');
			var plans = BNX.plans.filter(function(p) { return p.BONUS_SQ === b.BONUS_SQ && String(p.PERSON_SQ) === String(sq); });
			var $c = $('<div class="bn-card">').toggleClass('on', on);
			function send(extra) { hrPost('/admin/bonus/applyBonusData.do', $.extend({ BONUS_SQ: b.BONUS_SQ, STAFF_SQ: sq, ON: 'Y' }, extra), function() { bonusTab(r, true); dueLoad(); if (data && data.canPay) loadPay(render); }); }
			var id = 'bnSw' + b.BONUS_SQ;
			var $head = $('<div class="bn-head">').append(
				$('<div class="custom-control custom-switch">').append($('<input type="checkbox" class="custom-control-input">').attr('id', id).prop('checked', on).on('change', function() {
					var box = this;
					if (box.checked) return send({});
					bootbox.confirm(r.STAFF_NM + '의 ' + b.BONUS_NM + '을(를) 끌까요? 이미 마감한 달은 그대로이고, 앞으로 회차가 생기지 않아요.' + (deflt ? ' (계약 형태 기본으로 켜진 상여라 이 사람만 끔으로 남아요)' : ''), function(ok) { if (ok) send({ ON: 'N' }); else box.checked = true; });
				}), $('<label class="custom-control-label font-weight-bold">').attr('for', id).text(b.BONUS_NM)),
				$('<span class="bn-chip">').toggleClass('rep', b.KIND_CD === 'REPEAT').text(dpBonusKindText(b)),
				on && b.TYPE_DEF ? $('<span class="bn-chip">').toggleClass('def', deflt).text(deflt ? '계약 형태 기본' : '개별').attr('title', deflt ? '계약 형태별 기본으로 켜졌어요' : '이 사람만 따로 켜거나 금액을 바꿨어요') : '',
				on && b.TYPE_DEF && !deflt ? $('<button type="button" class="btn btn-link btn-sm p-0">').text('기본으로').on('click', function() { send({ RESET: 'Y' }); }) : '',
				$('<span class="small text-muted">').text(dpBaseText(b) + ' · ' + dpBonusRuleText(b)));
			if (on && (b.PER_AMT_YN === 'Y' || deflt)) $head.append($('<span class="ml-auto small d-flex align-items-center" style="gap:4px">').append('이 사람 금액',
				$('<input class="form-control form-control-sm text-right" inputmode="numeric" style="width:110px">').attr({ 'aria-label': r.STAFF_NM + ' ' + b.BONUS_NM + ' 금액', placeholder: dpSteps(b.STEPS).length ? dpWon(dpSteps(b.STEPS)[0].a) : '' })
					.val(a.AMT === null || a.AMT === undefined ? '' : Number(a.AMT).toLocaleString('ko-KR')).on('change', function() { send({ AMT: this.value }); })));
			$c.append($head);
			if (!on) $c.append($('<div class="small text-muted">').text('꺼져 있어요. 켜면 ' + dpBaseText(b) + '부터 세어 회차를 채우면 ' + (b.PAY_WHEN === 'SAME' ? '그 달' : b.PAY_WHEN === 'NEXT2' ? '다다음 달' : '다음 달') + ' 급여에 올라와요(「지급」을 눌러야 들어감).'));
			else if (!plans.length) $c.append($('<div class="small text-muted">').text(deflt ? '계약 형태 기본으로 켜진 달부터 회차를 세요. 아직 이번 달 이후 회차가 없어요.' : '기준일(입사일·투입 기록)이 없어 회차를 셀 수 없어요.'));
			else {
				$c.append($('<div class="small text-muted">').text('기준일 ' + moment(plans[0].BASE_DT).format('YY.M.D') + ' · ' + plans[0].BASE_WHY));
				var $t = $('<table class="table table-sm mb-0 bn-steps-t">');
				plans.forEach(function(p) {
					var d = dueOf.filter(function(x) { return x.BONUS_SQ === p.BONUS_SQ && String(x.MONTHS) === String(p.MONTHS); })[0];
					$t.append($('<tr>').toggleClass('table-warning', !!d).append($('<td style="width:90px">').text(p.STEP || p.LABEL), $('<td class="dp-num" style="width:90px">').text(dpWon(p.AMT)),
						$('<td style="width:110px">').text(p.YM ? dpYmLabel(p.YM) : '—'), $('<td>').append(dpPlanStatusCell(p, d, '/admin/bonus/bonusReasonData.do', function() { bonusTab(r, true); dueLoad(); })),
						$('<td class="text-right">').append(d ? $('<button type="button" class="btn btn-sm btn-outline-warning py-0">').text('확인사항에서 결정 →').on('click', function() { $('#dTabChkBtn').tab('show'); }) : '')));
				});
				$c.append($t);
			}
			$box.append($c);
		});
		$box.append($('<div class="small text-muted mt-1">').text('켜면 회차가 계산돼요. 지급 달이 되면 「확인사항」 탭에 올라오고, 「지급」을 눌러야 그 달 급여 상여에 들어가요. 정상 지급이 아니면(익월이관 · 미지급 · 지급누락) 사유를 남겨요. 인재추천은 「추천인」 탭에서.'));
	}

	// 「매달·N회 상여」 탭: 급여관리 상여 줄(사람이 넣는 상여)과 같은 자료. 넣기·고치기는 급여관리와 같은 창
	function bonusManual(r, $box) {
		var $list = $('<div class="text-muted small">불러오는 중…</div>');
		$box.append($list, $('<button type="button" class="btn btn-sm btn-outline-primary mt-2">').text('＋ 넣기 · 고치기').on('click', function() {
			dpBonusPopup({ r: r, ym: moment().format('YYYY-MM'), who: r.STAFF_NM, done: function() { bonusPaint(r); if (data && data.canPay) loadPay(render); } });
		}));
		$.post('/admin/pay/bonusItemListData.do', { STAFF_SQ: r.STAFF_SQ }).done(function(res) {
			var list = res && $.isArray(res.result) ? res.result : null;
			if (!list) return $list.text('급여 권한이 있어야 볼 수 있어요.');
			if (!list.length) return $list.text('넣은 상여 줄이 없어요. 체제비·등급수당처럼 매달 또는 N회 주는 상여를 넣어요.');
			var now = moment().format('YYYY-MM'), $t = $('<table class="table table-sm cal-table mb-0">').append('<thead><tr><th>종류</th><th>기간</th><th class="dp-num">금액</th><th>메모</th></tr></thead>');
			list.forEach(function(i) {
				var on = i.START_YM <= now && (!i.END_YM || i.END_YM >= now);
				$t.append($('<tr>').toggleClass('text-muted', !on).append($('<td>').append($('<b>').text(i.KIND_NM)), $('<td class="small">').text(i.END_YM === i.START_YM ? dpYmLabel(i.START_YM) + ' 한 번' : dpYmLabel(i.START_YM) + ' ~ ' + (i.END_YM ? dpYmLabel(i.END_YM) : '계속')),
					$('<td class="dp-num">').text(dpWon(i.AMT)), $('<td class="small">').text(i.MEMO || '')));
			});
			$list.replaceWith($t);
		}).fail(function() { $list.text('급여 권한이 있어야 볼 수 있어요.'); });
	}

	// 직원 팝업 「확인사항」 탭(12/3): 이 사람이 받을 상여·추천비 결정 + 기준월 급여의 확인 사항. 목록의 「상여」·「확인사항」 탭을 이 사람만 모은 것
	function chkTab(r) {
		var sq = String(r.STAFF_SQ), $box = $('#chkBox').empty();
		var dues = DUE.list.filter(function(d) { return String(d.RECIPIENT_SQ) === sq || String(d.PERSON_SQ) === sq; });
		var odds = oddList().filter(function(o) { return String(o.r.STAFF_SQ) === sq; });
		$('#chkCnt').text(dues.length + odds.length);
		var $d = $('<table class="table table-sm mb-2">').append('<thead><tr><th>상여 · 회차</th><th>받는 사람</th><th class="dp-num">금액</th><th>지급 달</th><th>지급 조건</th><th>결정</th></tr></thead>'), $db = $('<tbody>').appendTo($d);
		if (!dues.length) $db.append($('<tr>').append($('<td colspan="6" class="text-muted">').text('결정할 상여 · 인재추천이 없어요.')));
		dues.forEach(function(d) {
			$db.append($('<tr>').toggleClass('table-warning', !!d.LATE).append($('<td>').text(d.BONUS_NM + ' ' + d.STEP + (d.REFERRAL ? ' (' + (d.PERSON_NM || '') + ')' : '')),
				$('<td>').text(d.RECIPIENT_NM || ''), $('<td class="dp-num">').text(dpWon(d.AMT)), $('<td>').text(d.YM ? dpYmLabel(d.YM) : '—'),
				$('<td class="small" style="white-space:normal;min-width:200px">').append(dueFacts(d)), $('<td>').append(dueButtons(d))));
		});
		var $o = $('<table class="table table-sm mb-0">').append('<thead><tr><th>확인 사항</th><th>내용</th><th>처리</th></tr></thead>'), $ob = $('<tbody>').appendTo($o);
		if (!odds.length) $ob.append($('<tr>').append($('<td colspan="3" class="text-muted">').text(dpYmLabel(ym) + ' 급여에 확인할 것이 없어요.')));
		odds.forEach(function(o) { $ob.append(oddTr(o, false)); });
		$box.append($('<div class="font-weight-bold mb-1">').text('💰 상여 · 인재추천 결정 ' + dues.length + '건'), $('<div class="small text-muted mb-1">').text('「지급」을 눌러야 그 달 급여에 들어가요.'), $d,
			$('<div class="font-weight-bold mb-1 mt-3">').text('🔎 ' + dpYmLabel(ym) + ' 급여 확인 사항 ' + odds.length + '건'), $o);
	}

	// 퇴사일이 기준월인 사람마다 마지막 투입 건
	function leaversIn() {
		var seen = {};
		return data.all.filter(function(x) { return showSecret(x) && leavingIn(x) && String(x.START_DT || '').substring(0, 10) <= leaveDt(x); }) /* 재입사 투입 말고 끝난 투입 */.sort(function(a, b) { return String(b.START_DT).localeCompare(String(a.START_DT)); })
			.filter(function(x) { return seen[x.STAFF_SQ] ? false : (seen[x.STAFF_SQ] = 1); });
	}
	// 기준월 다음 달에 시작하는 투입 건(사람마다 첫 건). 12/30 사용자: 기준월에 투입 중인 사람의 다음 투입도 넣는다(투입예정 탭과 같게)
	function futureNew() {
		var nf = moment(ym + '-01').add(1, 'month'), nl = nf.clone().endOf('month'), seen = {};
		return data.all.filter(function(x) { return showSecret(x) && !moment(x.START_DT).isBefore(nf) && !moment(x.START_DT).isAfter(nl); })
			.sort(function(a, b) { return a.START_DT.localeCompare(b.START_DT); }).filter(function(x) { return seen[x.STAFF_SQ] ? false : (seen[x.STAFF_SQ] = 1); });
	}
	// 투입현황 표의 대기중: 마지막 투입이 정규·수습이고 입사일이 기준월 말일 이전이며, 그 달에 걸친 투입 건이 없는 사람만(대기 및 철수현황 탭은 모두)
	function idleInMonth() {
		var first = moment(ym + '-01'), last = first.clone().endOf('month');
		return idleList().filter(function(o) {
			return o.s.JOIN_DT && !moment(o.s.JOIN_DT).isAfter(last) && /^(REGULAR|PROBATION)$/.test((o.last || {}).EMP_TYPE_CD || '')
				&& !depsOf(o.s.STAFF_SQ).some(function(x) { return !moment(x.START_DT).isAfter(last) && (!x.END_DT || !moment(x.END_DT).isBefore(first)); });
		});
	}
	function isLeave(x) { return /휴가/.test(x.PRJ_NM || '') && !Number(x.SALE_PRICE); }

	function counts(list) { var m = {}; (list || []).forEach(function(c) { m[c.STAFF_SQ] = Number(c.CNT); }); return m; }

	var SORT = {
		REMAIN: function(g) { return remain(g.top).days; }, TENURE: function(g) { return g.top.JOIN_DT || ''; },
		HOME_AREA: function(g) { return area(g.top.HOME_ADDR); }, EMP_TYPE_CD: function(g) { return typeLabel(g.top); },
		MEMOS: function(g) { return counts(data.memoCounts)[g.top.STAFF_SQ] || 0; }, HIST: function(g) { return counts(data.chgCounts)[g.top.STAFF_SQ] || 0; },
		PRJ: function(g) { return staffOf(g.top.STAFF_SQ).PRJ_CNT || 0; }, REAL_SALE: function(g) { return g.top.PSEUDO ? 0 : saleOf(g.top).amt; },
		// 직접 순서: 칩 묶음별로 끌어 놓은 자리. 아직 자리가 없는 사람(새로 온 사람·안 끈 묶음)은 묶음 맨 뒤, 그 안은 입사일순(sortGroups)
		_MANUAL: function(g) { var l = (data.rowOrders || {})[groupChip(g)] || [], i = l.indexOf(String(g.top.STAFF_SQ)); return i < 0 ? 1e6 : i; }
	};
	function sortVal(g) { var v = SORT[sortKey] ? SORT[sortKey](g) : g.top[sortKey]; return v === undefined || v === null ? '' : v; }
	function groupChip(g) { return g.kind ? '_' + g.kind : chipOf(effType(g.top)); }
	function sortGroups(list) {
		return list.sort(function(a, b) {
			var x = sortVal(a), y = sortVal(b);
			// 체크 칩 순서대로 묶는다(끌어 바꾼 순서, 안 바꿨으면 기본 칩 순서)
			return secretFirst(a.top, b.top) || boChipRank('#chks', groupChip(a)) - boChipRank('#chks', groupChip(b)) || sortDir * (typeof x === 'number' && typeof y === 'number' ? x - y : String(x).localeCompare(String(y), 'ko', { numeric: true }))
				|| (sortKey === '_MANUAL' ? String(a.top.JOIN_DT || '').localeCompare(String(b.top.JOIN_DT || '')) : 0) // 직접 순서에 자리가 없는 사람은 입사일순
				|| String(a.top.STAFF_NM).localeCompare(String(b.top.STAFF_NM), 'ko');
		});
	}

	function renderChips(groups, office, rest, idle) {
		// 형태 칩은 두 묶음(12/2 사용자): 우리가 급여를 주는 형태 | 사업자·기타(계산서를 받거나 업체에 주는 형태). 투입현황·급여관리 같음
		var ours = function(c) { return c[0] !== 'BIZ' && PAY_OWN.indexOf(c[0]) >= 0; };
		var chip = function(c) {
			var n = groups.filter(function(g) { return !g.kind && g.rows.some(function(x) { return chipOf(effType(x)) === c[0]; }); }).length;
			return { k: c[0], name: c[1], n: n, hide: c[0] === '_NONE' && !n };
		};
		boChips('#chks', CHIPS.filter(ours).map(chip).concat([$('<span class="dp-chip-grp">').append('<span class="dp-chip-sep" aria-hidden="true"></span>').append($('<small class="text-muted">').text('사업자·기타'))])
			.concat(CHIPS.filter(function(c) { return !ours(c); }).map(chip)).concat([$('<span class="dp-chip-sep" aria-hidden="true">'),
			{ k: '_OFFICE', name: '내근직', n: office.length, cls: 'dp-chip-st' }, { k: '_REST', name: '휴직중', n: rest.length, cls: 'dp-chip-st' }, { k: '_IDLE', name: '대기중', n: idle.length, cls: 'dp-chip-st' }, { k: '_FUTURE', name: '투입예정', n: futureNew().length, cls: 'dp-chip-st' }]), checked, function() {
			render();
		});
	}

	// ── 탭: 투입 현황 · 대기 및 철수현황 ──

	function staffOf(sq) { return data.staff.filter(function(s) { return s.STAFF_SQ === sq; })[0] || {}; }
	function depsOf(sq) { return data.all.filter(function(x) { return x.STAFF_SQ === sq; }); }
	function isActive(x) { return !moment(x.START_DT).isAfter(today) && (!x.END_DT || !moment(x.END_DT).isBefore(today)); }

	// 내근직: 오늘 진행 중인 건 중 내근이 있는 사람. 진행 중인 건이 없으면 가장 최근 투입일의 건들(같은 날 여럿이면 그중 하나라도) 기준. 예전에만 내근이었으면 아님
	function isOffice(sq) {
		var d = depsOf(sq), act = d.filter(isActive);
		if (!act.length) { var lastDt = d.reduce(function(m, x) { return x.START_DT > m ? x.START_DT : m; }, ''); act = d.filter(function(x) { return x.START_DT === lastDt; }); }
		return act.some(function(x) { return x.OFFICE_YN === 'Y'; });
	}
	// 인사카드 휴가(직원관리). 종류 이름은 공통코드 HR_VAC_TYPE, 없으면 기본 이름
	var VAC_NM = { ANNUAL: '연차', HALF: '반차', SICK: '병가', FAMILY: '경조', PERSONAL: '개인사유', MATERNITY: '출산휴가', SPOUSE_BIRTH: '배우자 출산휴가', PARENTAL: '육아휴직', LEAVE: '무급휴직', ETC: '기타' };
	var REST_VAC = ['MATERNITY', 'PARENTAL', 'LEAVE']; // 휴직으로 보는 휴가 종류
	function vacName(v) { var c = (hrAllCodes('HR_VAC_TYPE') || []).filter(function(x) { return x.CD === v.VAC_CD; })[0]; return c ? c.NM : VAC_NM[v.VAC_CD] || v.VAC_CD; }
	function vacsOf(sq) { return (data.vacations || []).filter(function(v) { return v.STAFF_SQ === sq; }); }
	// 휴직: 인사카드에 끝나지 않은(예정 포함) 출산휴가·육아휴직·무급휴직이 있거나, 예전처럼 투입 건에 휴직 기간이 있는 사람. 다른 탭에서 빠지고 휴직 탭에 보인다
	function restOf(sq) {
		var v = vacsOf(sq).filter(function(v) { return REST_VAC.indexOf(v.VAC_CD) >= 0 && (!v.END_DT || !moment(v.END_DT).isBefore(today)); }).sort(function(a, b) { return a.START_DT.localeCompare(b.START_DT); })[0];
		if (v) { var d = depsOf(sq); return $.extend({ STAFF_SQ: sq, STAFF_NM: staffOf(sq).STAFF_NM }, d[d.length - 1] || {}, { REST_FROM_DT: v.START_DT, REST_TO_DT: v.END_DT, REST_NM: vacName(v) }); }
		return data.all.filter(function(x) { return x.STAFF_SQ === sq && x.REST_FROM_DT && (!x.REST_TO_DT || !moment(x.REST_TO_DT).isBefore(today)); }).pop();
	}
	function away(sq) { return isOffice(sq) || !!restOf(sq); }
	function restList() {
		return data.staff.filter(function(s) { return showSecret(s) && restOf(s.STAFF_SQ); }).map(function(s) { return { s: s, x: restOf(s.STAFF_SQ) }; })
			.sort(function(a, b) { return secretFirst(a.s, b.s) || String(a.x.REST_FROM_DT).localeCompare(String(b.x.REST_FROM_DT)); });
	}
	// 재직자 가운데 내근직. 기간이 끝난 건이어도 보인다. 시크릿 규칙(칩·맨 위 고정)은 다른 탭과 같다
	function officeList() {
		return data.staff.filter(function(s) { return showSecret(s) && isOffice(s.STAFF_SQ) && !restOf(s.STAFF_SQ); }).map(function(s) {
			return { s: s, x: depsOf(s.STAFF_SQ).filter(function(x) { return x.OFFICE_YN === 'Y'; }).pop() };
		}).sort(function(a, b) { return secretFirst(a.s, b.s) || String(a.s.STAFF_NM).localeCompare(String(b.s.STAFF_NM), 'ko'); });
	}

	// 재직인데 진행 중인 투입이 없는 사람. 철수일이 오늘인 건은 끝난 것으로 본다(철수 처리하면 바로 대기로). 외부업체·내근직은 뺀다
	function idleList() {
		function goingOn(x) { return !moment(x.START_DT).isAfter(today) && (!x.END_DT || moment(x.END_DT).isAfter(today)); }
		return data.staff.filter(function(s) { return showSecret(s) && !away(s.STAFF_SQ); }).map(function(s) {
			var deps = depsOf(s.STAFF_SQ);
			if (deps.some(goingOn)) return null;
			var last = deps[deps.length - 1];
			if (last && /^EXTERNAL/.test(last.EMP_TYPE_CD)) return null;
			var future = deps.filter(function(x) { return moment(x.START_DT).isAfter(today); })[0];
			var past = deps.filter(function(x) { return x.END_DT && !moment(x.END_DT).isAfter(today); }).pop();
			var kind = future ? 'FUTURE' : past ? 'WAIT' : 'NONE';
			var since = kind === 'WAIT' ? moment(past.END_DT).add(1, 'days') : moment(s.JOIN_DT, 'YYYY-MM-DD', true);
			return { s: s, kind: kind, future: future, past: past, last: past || last, days: since.isValid() ? today.diff(since, 'days') : 0 };
		}).filter(Boolean).sort(function(a, b) { return secretFirst(a.s, b.s) || (a.kind === 'FUTURE') - (b.kind === 'FUTURE') || b.days - a.days; });
	}

	// 철수일이 이번 달 또는 다음 달인 진행 중 투입
	function endingList() {
		var limit = moment().add(1, 'month').endOf('month');
		return data.all.filter(function(x) { return showSecret(x) && !away(x.STAFF_SQ) && isActive(x) && x.END_DT && !moment(x.END_DT).isAfter(limit); }).map(function(x) {
			var next = depsOf(x.STAFF_SQ).filter(function(y) { return y.DEPLOY_SQ !== x.DEPLOY_SQ && y.START_DT > x.END_DT; })[0];
			return { x: x, next: next };
		}).sort(function(a, b) { return secretFirst(a.x, b.x) || a.x.END_DT.localeCompare(b.x.END_DT); });
	}

	function area(addr) {
		var t = $.trim(addr || '').split(/\s+/);
		if (!t[0]) return '';
		return (SIDO[t[0]] || t[0].replace(/(특별시|광역시|특별자치시|특별자치도|도)$/, '')) + (t[1] ? ' ' + t[1].replace(/[,()]/g, '') : '');
	}
	function farFrom(home, work) {
		var h = area(home).split(' ')[0], w = $.trim(work || '').split(/\s+/)[0];
		w = SIDO[w] || w;
		var known = $.map(SIDO, function(v) { return v; });
		return h && known.indexOf(w) >= 0 && h !== w;
	}

	function renderViews(leaving, office, rest) {
		var active = data.current.filter(function(r) { return r.STATE === 'ACTIVE' && showSecret(r) && !away(r.STAFF_SQ); }).length;
		$('#views').empty().append([['ACTIVE', '투입 현황', active, ''], ['IDLE', '대기 및 철수현황', leaving.length, 'warn'], ['FUTURE', '투입 예정', futureList().length, ''], ['OFFICE', '내근직', office.length, ''], ['REST', '휴직', rest.length, ''], ['LEAVE', '퇴사자', leaversIn().length, ''], ['REF', '인재추천', refList().length, '']].concat(DUE.ready ? [['BONUS', '상여', DUE.list.length, DUE.list.length ? 'bad' : ''], ['DUE', '확인사항', oddList().length, oddList().length ? 'bad' : '']] : []).map(function(v) {
			return $('<button type="button" role="tab">').addClass(v[3]).attr({ 'data-page': v[0], 'aria-selected': page === v[0] }).text(v[1]).append($('<b>').text(v[2]));
		}));
		if (window.hrMissingPaint) hrMissingPaint(); // 투입현황(급여관리 아님)이면 ⚠ 미등록 합격자 알림을 탭 끝에 다시 붙인다
	}

	// 월별 단가: 투입 건 단가(처음 단가)를 기준월에 걸린 단가 줄로 바꿔 보인다(서버 DeployPriceService.apply 와 같은 식)
	function applyMonthPrices() {
		var pr = data.prices || {};
		(data.all || []).concat(data.current || []).forEach(function(r) {
			if (r._BASE_SALE === undefined) { r._BASE_SALE = r.SALE_PRICE; r._BASE_COST = r.COST_PRICE; }
			r.SALE_PRICE = r._BASE_SALE; r.COST_PRICE = r._BASE_COST;
			(pr[r.DEPLOY_SQ] || []).forEach(function(p) { if (p.FROM_YM <= ym) { r.SALE_PRICE = p.SALE_PRICE; r.COST_PRICE = p.COST_PRICE; } });
		});
	}
	// 투입 현황·퇴사자 탭은 같은 표(퇴사자 탭은 기준월 퇴사자만)
	function mainPage() { return page === 'ACTIVE' || page === 'LEAVE'; }
	// 12/30 사용자: 재입사한 사람(퇴직금 정산한 계약 SETTLE_YN=Y 가 있는 사람)은 기준월이 앞 재직 기간이면 입사·퇴사일을 그 기간으로.
	// 인사카드는 마지막 재직 기간이라, 새 계약은 시작한 달부터 카드 값. 기간 = 정산 계약부터 다음 정산 계약 전까지
	function rejoinPeriod(sq, d) {
		var ps = [];
		(data.rejoin || []).forEach(function(c) {
			if (String(c.STAFF_SQ) !== String(sq)) return;
			var p = ps[ps.length - 1];
			if (!p || c.SETTLE_YN === 'Y') ps.push({ join: c.START_DT, leave: c.END_DT || '' });
			else if (p.leave && (!c.END_DT || c.END_DT > p.leave)) p.leave = c.END_DT || '';
		});
		return ps.slice(0, -1).filter(function(p) { return p.join <= d && (!p.leave || d <= p.leave); })[0] || null;
	}
	function applyRejoin() {
		var d = moment(ym + '-01').endOf('month').format('YYYY-MM-DD'), has = {};
		(data.rejoin || []).forEach(function(c) { has[c.STAFF_SQ] = 1; });
		[data.all, data.staff].forEach(function(list) {
			(list || []).forEach(function(r) {
				var fut = list === data.all && r.START_DT > d && newContract(r);
				if (!has[r.STAFF_SQ] && !fut && !('_J0' in r)) return;
				if (!('_J0' in r)) { r._J0 = r.JOIN_DT; r._L0 = r.LEAVE_DT; }
				var p = rejoinPeriod(r.STAFF_SQ, d);
				r.JOIN_DT = p ? p.join : r._J0; r.LEAVE_DT = p ? p.leave : r._L0; r._NEWC = false;
				// 12/30 사용자: 기준월 뒤에 시작하는 투입 건(투입예정 줄)이 새 계약이면 입사일 = 그 투입 시작일, 퇴사일 없음(앞 계약 퇴사일을 끌어오지 않게)
				if (fut) { r.JOIN_DT = r.START_DT; r.LEAVE_DT = ''; r._NEWC = true; }
			});
		});
	}
	// 새 계약 = 같은 형태의 투입이 그 전날까지 이어지지 않음(형태가 바뀌었거나 공백이 있음)
	function newContract(r) {
		var prev = moment(r.START_DT).subtract(1, 'days').format('YYYY-MM-DD');
		return !data.all.some(function(x) { return x !== r && x.STAFF_SQ === r.STAFF_SQ && x.EMP_TYPE_CD === r.EMP_TYPE_CD && x.START_DT < r.START_DT && (!x.END_DT || x.END_DT >= prev); });
	}
	function render() {
		applyRejoin();
		GAP = {}; // 칸 고침(철수일 등)이 같은 배열 안에서 바뀌므로 그릴 때마다 다시 계산
		if (data && data.canPay) applyMonthPrices();
		var leaving = leavingList(idleList()), office = officeList(), rest = restList(), showYm = (mainPage() && view === 'table') || page === 'DUE'; // 확인사항 탭의 이상한 것은 기준월 급여 기준
		renderViews(leaving, office, rest);
		$('#ymBox').toggleClass('d-flex', showYm).toggleClass('d-none', !showYm);
		$('#mainPanel, .dp-act').toggle(mainPage());
		$('#altPanel').toggle(!mainPage());
		$('#btnAdd').toggle(page === 'ACTIVE');
		if (page === 'IDLE') return renderLeaving(leaving);
		if (page === 'REF') return renderRefTab(refList());
		if (page === 'BONUS') return renderDueTab();
		if (page === 'DUE') return renderOdd();
		if (page === 'FUTURE') return renderFuture(futureList());
		if (page === 'OFFICE') return renderOffice(office);
		if (page === 'REST') return renderRest(rest);
		if (!PAY_MODE) fillFilters();
		renderChips(monthGroups(true), office, rest, idleInMonth());
		$('#tableView').toggle(view === 'table');
		$('#timelineView').toggle(view === 'timeline');
		if (view === 'timeline') renderTimeline(page === 'LEAVE' ? filtered().filter(leavingIn) : filtered()); else renderTable(sortGroups(monthGroups()));
		placeTog();
	}

	// ── 표 ──

	function renderTable(groups) {
		var $h = $('<tr>');
		visibleCols().forEach(function(c) {
			var on = sortKey === c[0];
			var $th = $('<th>').attr('data-c', c[0]).toggleClass('dp-num', !!c[2]).text(colLabel(c[0]))
				.append($('<button type="button" class="pl-sort">').toggleClass('on', on).attr('aria-label', c[1] + ' 정렬').text(on ? (sortDir > 0 ? '▲' : '▼') : '↕')
					.on('click', function(e) { e.stopPropagation(); setSort(c[0], sortKey === c[0] ? -sortDir : 1); render(); }));
			$h.append($th);
		});
		$h.append(payHeads(true)).append($('<th data-c="_ACT">').append('<span class="sr-only">작업</span>'));
		$('#btnManualSort').toggleClass('active', sortKey === '_MANUAL').attr('aria-pressed', sortKey === '_MANUAL');
		putSums($h, groups);
		$('#dpHead').empty().append($h);
		bindDrag();
		var $b = $('#dpBody').empty();
		if (!groups.length) boEmpty($b, moment(ym + '-01').format('YYYY년 M월') + '에 걸친 투입이 없습니다. 체크나 기준월을 바꿔 보세요.');
		groups.forEach(function(g) {
			var open = isOpen(g);
			var xg = xlGroupOf(g);
			// 엑셀 묶음: └ 줄(다른 계약)은 자기 계약 형태 묶음으로(12/4 사용자: 외부수수료·기타계약도 다 분류). 같은 형태면 사람 묶음 그대로
			g.rows.forEach(function(r, i) { if (!i || open) $b.append(viewRow(r, g, i > 0).toggleClass('dp-dup', g.rows.length > 1).attr('data-xg', i ? xlRowGroup(r, g, xg) : xg)); });
			if (g.kind !== 'FUTURE') sevOf(g.top.STAFF_SQ).forEach(function(s) { $b.append(sevRow(s).attr('data-xg', xg)); });
		});
		// 이 달 투입이 아예 없는 사람의 퇴직금(급여 줄 없이 퇴직금만)은 맨 아래에. 검색어는 이름으로
		var all = {}, q = $.trim($('#keyword').val() || '');
		monthGroups(true).forEach(function(g) { all[g.top.STAFF_SQ] = 1; });
		(pay.sev || []).filter(function(s) { return !all[s.STAFF_SQ] && (!q || String(s.STAFF_NM).indexOf(q) >= 0); }).forEach(function(s) { $b.append(sevRow(s).attr('data-xg', '퇴직금')); });
		arrangeAll();
		fitScroll();
	}

	// 칸별 합계: 머리글 칸 안 아랫줄에 넣는다(머리글이 한 줄이어야 공통 틀고정이 동작해서 줄을 따로 만들지 않음).
	// 지금 걸러진 목록 기준. 단가는 계약 줄마다(휴가 건 빼고), 급여는 사람마다 한 번
	function putSums($h, groups) {
		// 체크한 형태의 줄만(내근·휴직 사람은 그 사람 줄 모두). 건수는 사람·형태별 한 건(같은 정규직에서 프로젝트만 바뀐 줄은 한 건)
		// 휴가 건(대기-유급휴가 등, 줄 대신 🏖 로 보이는 건)도 투입 건이라 합계에 넣는다(엑셀처럼 계약단가 포함)
		// 12/30 사용자: 켠 칩의 줄은 투입예정(다음 달 건)도 단가·건수 합계에 넣는다. 급여는 이 달 것이라 투입예정 줄은 빼고(같은 사람 급여가 두 번 더해지지 않게)
		var all = groups, fut = {};
		groups.forEach(function(g) { if (g.kind === 'FUTURE') g.rows.forEach(function(x) { fut[x.DEPLOY_SQ] = 1; }); });
		groups = groups.filter(function(g) { return g.kind !== 'FUTURE'; });
		var rows = [].concat.apply([], all.map(function(g) { return g.rows.concat(g.leaves || []).filter(function(x) { return !x.PSEUDO && (g.kind || checked[chipOf(effType(x))]); }); }));
		var nowRows = rows.filter(function(x) { return !fut[x.DEPLOY_SQ]; }); // 급여 칸 합계는 이 달 줄만
		var key = function(x) { return (fut[x.DEPLOY_SQ] ? 'F' : '') + x.STAFF_SQ + '|' + chipOf(effType(x)); };
		var cnt = {}; rows.forEach(function(x) { cnt[key(x)] = 1; });
		var ps = groups.map(function(g) { return pay.by[g.top.STAFF_SQ]; }).filter(Boolean);
		function sum(list, f) { return list.reduce(function(s, x) { return s + Number(x[f] || 0); }, 0); }
		function put(k, txt) { $h.children('[data-c="' + k + '"]').append($('<div class="dp-sumv th-sum">').text(txt)); }
		var people = {}; all.forEach(function(g) { people[g.top.STAFF_SQ] = 1; });
		put('STAFF_NM', '합계 ' + Object.keys(people).length + '명 · ' + Object.keys(cnt).length + '건');
		// 매출단가는 고객사 직접계약을 뺀 우리 매출(엑셀 월매출과 같은 기준)
		visibleCols().forEach(function(c) { if (c[2]) put(c[0], dpWon(c[0] === 'SALE_PRICE' ? sum(rows, 'SALE_PRICE') - sum(rows, 'CLIENT_DIRECT_AMT') : c[0] === 'REAL_SALE' ? rows.reduce(function(s, x) { return s + saleOf(x).amt; }, 0) : c[0] === 'COST_PRICE' ? costOnce() : sum(rows, c[0]))); });
		// 계약단가는 사람·형태마다 한 번(윗줄 단가). 같은 정규직에서 프로젝트만 바뀐 줄·휴가 건은 같은 계약이라 다시 더하지 않는다(엑셀 계약단가와 같은 기준)
		function costOnce() { var seen = {}; return rows.reduce(function(s, x) { var k = key(x); if (seen[k]) return s; seen[k] = 1; return s + Number(x.COST_PRICE || 0); }, 0); }
		// 실지급·영업이익: 계약 줄마다 나눈 사람은 합계에 넣은 줄의 몫만(체크 안 한 기타계약·외부 몫은 빼고)
		function partSum(f) {
			return groups.reduce(function(s, g) {
				var sq = g.top.STAFF_SQ, m = payParts(sq), r = pay.by[sq];
				if (!m) return s + (r ? Number(r[f] || 0) : 0);
				return s + nowRows.filter(function(x) { return x.STAFF_SQ === sq && m.by[x.DEPLOY_SQ]; }).reduce(function(t, x) { return t + m.by[x.DEPLOY_SQ][f]; }, 0);
			}, 0);
		}
		payCols().forEach(function(c) {
			var f = c[0].substring(2);
			if (c[0] === 'P_NET' || c[0] === 'P_PROFIT') return put(c[0], dpWon(partSum(f)));
			if (/^P_(?!DAYS|FLAG|LINK|TOG|DELTA)/.test(c[0])) put(c[0], dpWon(paySum(f)));
		});
		// 급여 칸 합계 = 보이는 줄의 칸을 더한 값. 본인 계약 줄이 보이면 그 사람 급여, 업체 몫 계약 줄이 보이면 그 줄 값을 더한다(계약마다 한 줄)
		function paySum(f) {
			var lineField = f === 'BASE_AMT' || f === 'PAY_TOTAL' || f === 'DED_TOTAL' || f === '_SETTLE' || PAY_ALLOW.concat(PAY_DED).some(function(a) { return a[0] === f; });
			function val(o) { return f === '_SETTLE' ? dpSettleSum(o) : Number(o[f] || 0); }
			return groups.reduce(function(s, g) {
				var sq = g.top.STAFF_SQ, r = pay.by[sq], m = payParts(sq);
				if (!r) return s;
				if (!m) return s + val(r);
				var vis = nowRows.filter(function(x) { return x.STAFF_SQ === sq; }), own = vis.some(function(x) { return PAY_OWN.indexOf(x.EMP_TYPE_CD) >= 0; }) || !vis.length;
				var lines = vis.filter(function(x) { return PAY_OWN.indexOf(x.EMP_TYPE_CD) < 0; }).map(function(x) { return lineOf(sq, x); }).filter(Boolean);
				if (lineField) return s + (own ? val(r) : 0) + lines.reduce(function(t, d) { return t + val(d); }, 0);
				// 손익 칸(실매출·기타·수수료·회사부담·퇴직적립)은 사람 단위. 업체 몫 줄만 보이면 그 줄 실매출만
				// 실매출은 보이는 줄 몫끼리(본인 + 업체 몫 줄), 기타·수수료는 본인 몫만(업체 몫 금액은 그 줄 지급계에 들어 있음)
				var ownV = f === 'REAL_SALE' ? Number(r.OWN_SALE || 0) : f === 'BUY' || f === 'FEE' ? Number(r['OWN_' + f] || 0) : val(r);
				return s + (own ? ownV : 0) + (f === 'REAL_SALE' ? lines.reduce(function(t, d) { return t + Number(d.REAL_SALE || 0); }, 0) : 0);
			}, 0);
		}
	}

	// 목록은 높이 제한 없이 모든 줄을 펼친다(페이지가 스크롤). 예전에 손잡이로 정해 둔 높이는 지운다
	try { localStorage.removeItem('dpScrollH'); } catch (e) {}
	function fitScroll() {
		var el = document.getElementById('mainScroll');
		if (el) el.style.maxHeight = 'none';
	}

	// 프로젝트 칸 앞뒤 표시: 휴직중·대기중(프로젝트 대신), 내근, 🏖 휴가(유급·무급만, 자세한 건 마우스를 올리면)
	function shortDt(d) { return d ? moment(d).format('YY.M.D') : ''; }
	function statusCell($td, g, r) {
		if (g.kind === 'REST') r = restOf(r.STAFF_SQ) || r;
		if (g.kind === 'REST') return $td.append($('<span class="dp-st r">').text('휴직중')).append(' ' + [r.REST_NM || r.PRJ_NM || '휴직', shortDt(r.REST_FROM_DT) + ' ~ ' + shortDt(r.REST_TO_DT)].join(' / '));
		var o = g.idle;
		return $td.append($('<span class="dp-st w">').text('대기중')).append(' ' + (o.kind === 'FUTURE' ? shortDt(o.future.START_DT) + ' 투입 예정' : o.kind === 'WAIT' ? shortDt(moment(o.last.END_DT).add(1, 'days')) + ' ~' : '입사 후 투입 전'));
	}
	function leaveMarks($td, g) {
		if (g.kind === 'OFFICE') $td.append($('<span class="dp-st o">').text('내근'));
		// 기준월에 걸친 인사카드 휴가(휴직 종류 빼고) + 그와 시작일이 다른 투입 건 휴가(대기-유급휴가 등)
		var first = ym + '-01', last = moment(first).endOf('month').format('YYYY-MM-DD');
		// 출산휴가(본인·배우자)는 휴직 글에 이미 나온 것만 빼고 그 달에 걸치면 이름·기간 칩으로(12/4 사용자: 11월 육아휴직 옆에 배우자 출산휴가도)
		var shownRest = g.kind === 'REST' && restOf(g.top.STAFF_SQ), BIRTH = ['MATERNITY', 'SPOUSE_BIRTH'];
		var vacs = vacsOf(g.top.STAFF_SQ).filter(function(v) {
			var birth = BIRTH.indexOf(v.VAC_CD) >= 0;
			return (REST_VAC.indexOf(v.VAC_CD) < 0 || birth && !(shownRest && shownRest.REST_FROM_DT === v.START_DT)) && v.START_DT <= last && (!v.END_DT || v.END_DT >= first);
		});
		vacs.forEach(function(v) {
			var tip = vacName(v) + ' · ' + v.START_DT + ' ~ ' + (v.END_DT || '미정') + ' (' + v.DAYS + '일)' + (v.MEMO ? '\n' + v.MEMO : '');
			mark(v.PAID_YN === 'Y', tip, function() { window.open('/admin/staff/openStaffList.do?STAFF_SQ=' + v.STAFF_SQ, '_blank', 'noopener'); },
				BIRTH.indexOf(v.VAC_CD) >= 0 ? '👶 ' + vacName(v) + ' ' + moment(v.START_DT).format('M.D') + '~' + (v.END_DT ? moment(v.END_DT).format('M.D') : '') : null);
		});
		g.leaves.filter(function(x) { return !vacs.some(function(v) { return v.START_DT === x.START_DT; }); }).forEach(function(x) {
			var days = x.END_DT ? moment(x.END_DT).diff(moment(x.START_DT), 'days') + 1 : '';
			mark(!/무급/.test(x.PRJ_NM), (x.PRJ_NM || '휴가') + ' · ' + x.START_DT + ' ~ ' + (x.END_DT || '') + (days ? ' (' + days + '일)' : '') + (x.MEMO ? '\n' + x.MEMO : ''), function() { openDetail(x); });
		});
		function mark(paid, tip, open, label) {
			$td.append($('<button type="button" class="dp-lv">').addClass(paid ? 'p' : 'u').text(label || '🏖 ' + (paid ? '유급' : '무급')).attr({ title: tip, 'aria-label': tip })
				.on('click', function(e) { e.stopPropagation(); open(); }));
		}
	}

	// 사람 단위 칸(성명·근속·거주지역·이력 등)은 윗줄에만, 계약 단위 칸은 줄마다
	var PERSON = ['STAFF_NM', 'JOIN_DT', 'LEAVE_DT', 'TENURE', 'HOME_AREA', 'PRJ', 'MEMOS', 'HIST', 'REF_BY', 'REF_PICK'];

	// 수습 마지막 날(만 3개월): 수습해제일 칸(= 수습 마지막 날)이 있으면 그 날, 없으면 입사일 + 3개월 − 1일. 예) 7/20 입사 → 10/19 까지 수습, 10/20 해제
	function probLast(r) {
		if (r.PROB_END_DT) return moment(r.PROB_END_DT, 'YYYY-MM-DD');
		var j = moment(r.JOIN_DT, 'YYYY-MM-DD', true);
		return j.isValid() ? j.add(3, 'months').subtract(1, 'day') : null;
	}
	// 기준월이 수습해제 달 이후면 정규(급여 계산 PayCalc.released 와 같게: 수습해제일 칸 다음 날이 든 달부터, 일할 없이). 칸이 비면 「수습해제」 버튼 전까지 수습
	function probReleased(x) {
		return !!x.PROB_END_DT && moment(x.PROB_END_DT, 'YYYY-MM-DD').add(1, 'day').format('YYYY-MM') <= ym;
	}
	function effType(x) {
		if (!x || x.EMP_TYPE_CD !== 'PROBATION') return x ? x.EMP_TYPE_CD : '';
		return probReleased(x) ? 'REGULAR' : 'PROBATION';
	}
	// 수습 중이면 '정규(수습 ~26/10/19)'(칸이 비면 입사 + 만 3개월 예정일). tone: 예정 해제 달이 기준월이거나 지남 = 빨강, 한 달 안 = 노랑
	function probInfo(r) {
		if (r.EMP_TYPE_CD !== 'PROBATION' || probReleased(r)) return null;
		var l = probLast(r);
		if (!l) return { text: '수습', tone: '', rel: null };
		var rel = l.clone().add(1, 'day');
		// 이미 해제된 사람의 지난 달 장부(송화진 11월 해제 → 10월 화면): 버튼 없이 해제일만
		if (r.PROB_END_DT && rel.format('YYYY-MM') <= moment().format('YYYY-MM')) return { text: '수습 ~' + l.format('YY/MM/DD') + ' · ' + rel.format('M') + '월 해제', tone: '', rel: rel, done: true };
		var tone = rel.format('YYYY-MM') <= ym ? 'red' : !rel.isAfter(moment().add(1, 'month')) ? 'yel' : '';
		return { text: '수습 ~' + l.format('YY/MM/DD'), tone: tone, rel: rel };
	}
	// 「수습해제」: 기준월부터 정규 급여(수습해제일 칸 = 전달 말일)
	function probReleaseBtn(r) {
		if (typeof pay !== 'undefined' && pay && pay.closed) return null;
		var last = moment(ym + '-01').subtract(1, 'day').format('YYYY-MM-DD');
		return $('<button type="button" class="btn btn-outline-primary btn-sm py-0 px-1 ml-1" style="font-size:11px;line-height:1.4">').text('수습해제')
			.attr({ title: ym.replace('-', '년 ') + '월부터 정규 급여(일할 없음)', 'aria-label': r.STAFF_NM + ' 수습해제' })
			.on('click', function(e) {
				e.stopPropagation();
				bootbox.confirm(r.STAFF_NM + ' — ' + ym.replace('-', '년 ') + '월부터 수습을 풀고 정규 급여로 계산할까요?<br><small class="text-muted">수습해제일 칸에 ' + last + '(수습 마지막 날)이 들어갑니다. 이 달은 일할 없이 정규 급여입니다.</small>', function(ok) {
					if (!ok) return;
					if (window.BO_EDIT) BO_EDIT.note({ target: r.STAFF_NM + (r.PRJ_NM ? ' · ' + r.PRJ_NM : ''), lines: [BO_EDIT.line('수습해제일', r.PROB_END_DT, last)] });
					hrPost('/admin/deploy/saveFieldData.do', { DEPLOY_SQ: r.DEPLOY_SQ, FIELD: 'PROB_END_DT', VALUE: last }, function() { load(); });
				});
			});
	}
	function typeLabel(r) {
		var t = r.EMP_TYPE_CD;
		if (t !== 'REGULAR' && t !== 'PROBATION') return typeName(t);
		var p = probInfo(r);
		return typeName('REGULAR') + (p ? '(' + p.text + ')' : '');
	}
	// 형태 칸 그리기: 수습 부분만 색(기준월 해제 빨강, 한 달 안 노랑)
	function paintType($c, r) {
		var p = probInfo(r);
		$c.empty();
		if (!p) return $c.text(typeLabel(r));
		return $c.append(document.createTextNode(typeName('REGULAR')), $('<span class="dp-prob">').addClass(p.tone).attr('title', p.rel ? p.rel.format('YYYY-MM-DD') + ' 수습 만 3개월 — 「수습해제」를 눌러야 정규 급여' : '').text('(' + p.text + ')'), p.done ? null : probReleaseBtn(r));
	}

	// 퇴직금 투입 건(프로젝트명 「퇴직금」, 엑셀에서 옮긴 퇴직금 지급 줄)
	function isSevRow(x) { return /퇴직금/.test(String(x.PRJ_NM || '')); }
	function viewRow(r, g, child) {
		var $tr = $('<tr>').toggleClass('dp-secret', !!r.SECRET).toggleClass('dp-sub', !!child).toggleClass('dp-sev', isSevRow(r)), rm = remain(r);
		$tr.toggleClass('dp-leaving', g.kind !== 'FUTURE' && leavingIn(r)); // 기준월 퇴사자 줄(투입예정 줄은 회색 그대로)
		$tr.toggleClass('dp-future', g.kind === 'FUTURE'); // 12/7 사용자: 투입예정(아직 투입 전) 줄은 줄 전체 회색
		if (!child) $tr.attr({ 'data-sq': g.top.STAFF_SQ, 'data-chip': groupChip(g) }); // 줄 끌기(같은 칩 묶음 안에서만)
		// 매출이 있는 줄이 둘 이상(같은 정규직에서 프로젝트만 바뀐 사람 등)이면 윗줄 매출단가 아래에 작게 그 달 매출 합계
		if (!child) {
			var sales = g.rows.filter(function(x) { return !x.PSEUDO && Number(x.SALE_PRICE); }).map(function(x) { return saleOf(x).amt; });
			if (sales.length > 1) r._saleSum = sales.reduce(function(s, v) { return s + v; }, 0); else delete r._saleSum;
		}
		// 사람 단위 칸은 윗줄에만, └ 줄은 빈 칸(줄을 합치면 공통 틀고정이 꺼져서 rowspan 을 쓰지 않는다)
		visibleCols().forEach(function(c) {
			var $td = $('<td>').attr('data-c', c[0]), v = r[c[0]];
			if (PERSON.indexOf(c[0]) >= 0 && child) { $tr.append(xlOpenAll && c[0] === 'STAFF_NM' ? $td.text(r.STAFF_NM) : $td); return; } // 엑셀은 └ 줄이 다른 묶음으로 가므로 이름을 채운다
			if (c[0] === 'PRJ_NM' && !child && (g.kind === 'REST' || g.kind === 'IDLE')) statusCell($td, g, r);
			else if (r.PSEUDO && (EDIT[c[0]] || c[0] === 'REAL_SALE')) $td.text(''); // 대기중 사람: 그 달 투입 건이 없으니 고칠 칸도 없다
			else if (c[0] === 'REAL_SALE') realSaleCell($td, r);
			else if (c[0] === 'REMAIN' && child) $td.append($('<span class="dp-pill">').addClass(rm.tone).text(rm.text)).append(dpInfoBtn(r.STAFF_NM + ' 투입 상세', function() { openDetail(r); }));
			// 급여 모드에서 성명을 누르면 급여 상세(명세·월별 내역·상여·메모·수정이력), 투입현황에서는 투입 상세
			else if (c[0] === 'STAFF_NM') $td.append(child ? null : $('<span class="dp-grip" draggable="true" aria-hidden="true">').attr('title', '끌어서 같은 묶음 안에서 순서 바꾸기(모든 관리자 공용)').text('⠿')).append(dupArrow(g)).append(r.SECRET ? $('<span title="시크릿">').text('🔒 ') : '').append(PAY_MODE && pay.by[r.STAFF_SQ] ? $('<button type="button" class="dp-name">').text(r.STAFF_NM).on('click', function() { payPop(r.STAFF_SQ); })
				: r.PSEUDO ? $('<span class="font-weight-bold">').text(r.STAFF_NM) : $('<button type="button" class="dp-name">').text(r.STAFF_NM).on('click', function() { openDetail(r); }));
			else if (c[0] === 'MEMOS') $td.append(countBtn('💬', counts(data.memoCounts)[r.STAFF_SQ], r.STAFF_NM + ' 메모', function() { memoPopup(r); }));
			else if (c[0] === 'HIST') $td.append(countBtn('✎', counts(data.chgCounts)[r.STAFF_SQ], r.STAFF_NM + ' 수정이력', function() { historyPopup(r); }));
			else if (c[0] === 'REF_BY') refByCell($td, r.STAFF_SQ, r.STAFF_NM);
			else if (c[0] === 'REF_PICK') refPickCell($td, r.STAFF_SQ, r.STAFF_NM);
			else if (EDIT[c[0]] && !DEP.closed) editCell($td, r, c); // 마감된 달은 보기만
			else if (c[0] === 'EMP_TYPE_CD') $td.text(typeName(v));
			else if (c[2]) $td.addClass('dp-num').text(v ? dpWon(v) : '').append(c[0] === 'SALE_PRICE' && !r.PSEUDO ? dpInfoBtn(r.STAFF_NM + ' 단가·급여 이력', function() { payHistory(r); }) : '');
			else if (c[0] === 'REMAIN') $td.append($('<span class="dp-pill">').addClass(rm.tone).text(rm.text));
			else if (c[0] === 'DEPLOY_DAYS') daysCell($td, r.PSEUDO ? 0 : deployDays(r), moment(ym + '-01').daysInMonth(), '', true);
			else if (c[0] === 'TENURE') $td.text(tenure(r.JOIN_DT));
			// 퇴사일(12/7 사용자): 인사카드 퇴사일. 기준월에 퇴사하면 빨갛게
			else if (c[0] === 'LEAVE_DT') { var lv = leaveDt(r); $td.text(lv).toggleClass('text-danger font-weight-bold', !!lv && lv.substring(0, 7) === ym); }
			else if (c[0] === 'HOME_AREA') $td.text(area(r.HOME_ADDR));
			else if (c[0] === 'WORK_AREA') $td.text(v || '').append(farFrom(r.HOME_ADDR, v) ? $('<span class="dp-far">원거리</span>') : '');
			else if (c[0] === 'PRJ') $td.append(prjBtn(r.STAFF_SQ, r.STAFF_NM));
			else if (c[0] === 'CLIENT_NM' && r.STATE === 'WAIT') $td.addClass('dp-mute').text('—');
			else if (c[0] === 'GRADE_CD') $td.text(v ? hrCodeName('HR_DEPLOY_GRADE', v) : ''); // 마감된 달(고치는 칸 아님)
			else $td.text(v || '');
			// 12/7 사용자: 비어 있는 금액 칸(매출단가·실매출·계약단가)은 회색
			if (XL_MONEY.indexOf(c[0]) >= 0 && (r.PSEUDO || (c[0] === 'REAL_SALE' ? !$td.text() : !Number(v)))) $td.addClass('dp-empty');
			// 급여 모드는 프로젝트 칸이 없어 휴직중·대기중·내근·🏖 표시를 형태 칸 뒤에 붙인다
			if (PAY_MODE && c[0] === 'EMP_TYPE_CD' && !child) {
				if (g.kind === 'REST' || g.kind === 'IDLE') statusCell($td.append(' '), g, r);
				leaveMarks($td, g);
			}
			if (c[0] === 'PRJ_NM' && !child) leaveMarks($td, g);
			if (c[0] === 'PRJ_NM' && g.kind === 'FUTURE') $td.append($('<span class="dp-st w ml-1">').text(moment(r.START_DT).format('M/D') + ' 투입예정'));
			// 기준월에 투입하면 투입일 노랑, 기준월에 철수하면 철수일 빨강
			if (c[0] === 'START_DT' && String(r.START_DT || '').substring(0, 7) === ym) $td.addClass('dp-in-month').attr('title', dpYmLabel(ym) + ' 투입');
			// 기준월에 새로 투입한 줄은 성명·프로젝트명도 노랑
			if ((c[0] === 'PRJ_NM' || (c[0] === 'STAFF_NM' && !child)) && String(r.START_DT || '').substring(0, 7) === ym) $td.addClass('dp-in-month');
			if (c[0] === 'END_DT' && String(r.END_DT || '').substring(0, 7) === ym) $td.addClass('dp-out-month').attr('title', dpYmLabel(ym) + ' 철수');
			$tr.append($td);
		});
		// 급여는 사람 단위: 윗줄에만, └ 줄은 빈 칸
		// 투입예정 줄은 그 달 급여가 아님(12월에 투입 중인 사람의 1월 건이면 12월 급여가 두 번 보이지 않게 빈 칸)
		$tr.append(g.kind === 'FUTURE' ? payKeys().map(function(k) { return $('<td class="dp-pay">').attr('data-c', k); }) : child ? payChildCells(r) : payCells(r.STAFF_SQ, r.PSEUDO ? null : r, g.rows));
		$tr.append($('<td data-c="_ACT">'));
		return $tr;
	}

	// 고객사 직접계약 입력·수정 팝업: 종류(공통코드 HR_CLIENT_DIRECT)와 금액, 우리 매출 계산 줄
	function directPopup(r) {
		var sale = Number(r.SALE_PRICE || 0), $cd = $('<select class="form-control form-control-sm" id="dirCd">').append('<option value="">종류 선택</option>');
		hrAllCodes('HR_CLIENT_DIRECT').forEach(function(c) { $cd.append($('<option>').val(c.CD).text(c.NM)); });
		var $amt = $('<input class="form-control form-control-sm text-right" id="dirAmt" inputmode="numeric">').val(r.CLIENT_DIRECT_AMT ? Number(r.CLIENT_DIRECT_AMT).toLocaleString('ko-KR') : '');
		var $calc = $('<div class="small p-2 mt-2" style="background:#f6f8fa;border-radius:6px">');
		function amt() { return Number(String($amt.val()).replace(/[^0-9]/g, '')) || 0; }
		function paint() { $calc.html('매출단가 ' + dpWon(sale) + ' − 직접계약 ' + dpWon(amt()) + ' = <b>우리 매출 ' + dpWon(sale - amt()) + '</b>'); }
		$cd.val(r.CLIENT_DIRECT_CD || '');
		$amt.on('input', paint);
		function send(cd, a) { hrPost('/admin/deploy/saveDirectData.do', { DEPLOY_SQ: r.DEPLOY_SQ, CLIENT_DIRECT_CD: cd, CLIENT_DIRECT_AMT: a }, function() { $('#dpInfo').modal('hide'); load(); }); }
		var $box = $('<div>').append($('<label class="small text-muted mb-1" for="dirCd">').text('종류')).append($cd)
			.append($('<label class="small text-muted mb-1 mt-2" for="dirAmt">').text('금액')).append($amt).append($calc)
			.prepend($('<div class="bo-actions mb-2">')
				.append(r.CLIENT_DIRECT_AMT ? $('<button type="button" class="btn btn-sm btn-outline-danger mr-auto">직접계약 없음으로</button>').on('click', function() { send('', ''); }) : $('<span class="mr-auto">'))
				.append($('<button type="button" class="btn btn-sm btn-primary">저장</button>').on('click', function() {
					if (!$cd.val()) { $cd.focus(); return; }
					send($cd.val(), amt());
				})));
		paint();
		$('#dpInfo').one('shown.bs.modal', function() { ($cd.val() ? $amt : $cd).focus(); });
		// 공통 팝업을 이 팝업만 좁게 쓰고, 닫으면 원래 너비로
		var $dlg = $('#dpInfo .modal-dialog').css('max-width', '420px');
		$('#dpInfo').one('hidden.bs.modal', function() { $dlg.css('max-width', ''); });
		dpInfo(r.STAFF_NM + ' · 고객사 직접계약', $box);
	}

	// 칸 하나 바로 수정. 저장되면 다시 불러온다(이력 건수·두 줄 묶음이 바뀔 수 있어서)
	// 기준월 우리 매출(고객사 직접계약 뺀 값): 일부만 근무하면 일할
	function saleOf(r, v) {
		var net = Number((v === undefined ? r.SALE_PRICE : v) || 0) - Number(r.CLIENT_DIRECT_AMT || 0), m = moment(ym + '-01'), last = m.clone().endOf('month').startOf('day'), total = last.date(); // 말일 0시: 23:59 이면 다음 달 1일 투입도 1일로 셌다
		var from = moment.max(moment(r.START_DT), m), to = r.END_DT ? moment.min(moment(r.END_DT), last) : last, days = Math.max(0, to.diff(from, 'days') + 1);
		// shortcut: 일할 버림 단위를 1,000원으로 본다(급여관리 기준값 기본), 기준값을 바꾸면 이 화면 일할 금액만 천 원 단위로 보인다
		var adj = adjOf(r);
		return { net: net, days: days, total: total, base: days >= total ? net : Math.floor(net * days / total / 1000) * 1000, adj: adj, amt: (days >= total ? net : Math.floor(net * days / total / 1000) * 1000) + (adj ? adj.amt : 0) };
	}
	// 그 달 이 투입 건의 실매출 조정(급여 대장 건별 줄에 함께 온다)
	function adjOf(r) {
		var p = pay.by[r.STAFF_SQ], d = p && (p.DETAILS || []).filter(function(x) { return String(x.DEPLOY_SQ) === String(r.DEPLOY_SQ); })[0];
		return d && Number(d.SALE_ADJ) ? { amt: Number(d.SALE_ADJ), why: d.SALE_ADJ_REASON || '' } : null;
	}
	// 조정 창(kind: SALE 실매출 · BASE 기본급): 공통 dpAdjPopup(목록·＋ 추가·삭제). 바뀌면 급여를 다시 읽어 그린다
	function adjPopup(r, kind) {
		kind = kind || 'SALE';
		dpAdjPopup({ ym: ym, deploySq: r.DEPLOY_SQ, kind: kind, who: r.STAFF_NM + ' · ' + (r.PRJ_NM || ''), done: function() { loadPay(render); },
			hint: kind === 'SALE' ? '계산 실매출 ' + dpWon(saleOf(r).base) + ' 에 조정 합계를 더한 값이 급여 영업이익·매출 현황에 쓰입니다.' : DP_BASE_HINT });
	}
	// 급여 행(본인 계약 줄)에 들어간 기본급 조정 합과 사유: 업체 몫 줄이 따로 있는 사람은 본인 계약 건만
	function baseAdjOf(r, mixed) {
		var ds = (r.DETAILS || []).filter(function(d) { return Number(d.BASE_ADJ) && (!mixed || PAY_OWN.indexOf(d.DEPLOY_TYPE) >= 0); });
		return { amt: ds.reduce(function(s, d) { return s + Number(d.BASE_ADJ); }, 0), why: ds.map(function(d) { return d.BASE_ADJ_REASON; }).filter(Boolean).join(' / ') };
	}
	// 실매출: 기준월에 일한 날만큼 일할(엑셀 실매출과 같은 값). 일부만 근무하면 마우스를 올려 계산식
	function realSaleCell($td, r) {
		var s = saleOf(r), edit = data.canPay && !pay.closed && !DEP.closed && r.DEPLOY_SQ;
		$td.addClass('dp-num');
		if (!s.net && !s.adj) return edit ? $td.addClass('edit').attr('title', '눌러서 실매출 조정(사유와 함께 더하거나 빼기)').on('click', function() { adjPopup(r); }) : $td;
		$td.text(dpWon(s.amt)).toggleClass('dp-part-pay', s.days < s.total); // 일할 계산된 실매출은 노랑(12/7 사용자)
		var tip = s.days < s.total ? '(매출단가 ' + dpWon(s.net) + ' ÷ ' + s.total + '일) × ' + s.days + '일 = ' + dpWon(s.base) : '';
		if (s.adj) {
			$td.append($('<div class="dp-adj">').text((s.adj.amt > 0 ? '+' : '') + dpWon(s.adj.amt) + ' 조정'));
			tip = (tip ? tip + '\n' : '계산 ' + dpWon(s.base) + '\n') + '조정 ' + (s.adj.amt > 0 ? '+' : '') + dpWon(s.adj.amt) + ' · ' + s.adj.why;
		}
		if (edit) { $td.addClass('edit').on('click', function() { adjPopup(r); }); tip += (tip ? '\n' : '') + '눌러서 실매출 조정'; }
		if (tip) $td.attr('title', tip);
		if (r._saleSum !== undefined) $td.append($('<div class="dp-part-sum">').text('합계 ' + dpWon(r._saleSum)));
		return $td;
	}
	// 외부수수료(사업자) 업체 고르기(목록 형태 칸에서 바로, 12/2 사용자: 지급 방식은 없애고 업체만). 업체 = 매입처(계산서 끊는 곳)
	function extPartnerDialog(r, fresh) {
		var $b = hrControl(partnerOptions('BUY_YN', r.BUY_PARTNER_SQ), r.BUY_PARTNER_SQ || '');
		bootbox.dialog({ title: r.STAFF_NM + ' · 외부수수료(사업자) 업체', message: $('<div>').append(
			$('<label class="small mb-1">').text('업체(매입처)'), $b,
			$('<div class="small text-muted mt-2">').text('업체가 우리에게 계산서를 끊는 수수료예요. 목록에 없는 업체는 매출·매입처 화면에서 「매입」을 켜면 나와요. 개인에게 3.3% 떼고 주는 수수료는 형태를 「일반프리(수수료)」로 고르세요.')),
			buttons: { cancel: { label: fresh ? '나중에' : '취소', className: 'btn-secondary' }, ok: { label: '저장', className: 'btn-primary', callback: function() {
				var b = $b.val();
				if (!b) { bootbox.alert('업체(매입처)를 골라 주세요.'); return false; }
				if (String(b) === String(r.BUY_PARTNER_SQ || '')) return;
				hrPost('/admin/deploy/saveFieldData.do', { DEPLOY_SQ: r.DEPLOY_SQ, FIELD: 'BUY_PARTNER_SQ', VALUE: b }, function() { load(); });
			} } } }).on('shown.bs.modal', function() { $b.trigger('focus'); });
	}

	function editCell($td, r, c) {
		var e = EDIT[c[0]], field = e[0], type = e[1] === 'SALE_YN' || e[1] === 'BUY_YN' ? partnerOptions(e[1], r[field]) : e[1];
		if (c[2]) $td.addClass('dp-num');
		// 단가: 투입 시작 달보다 뒤 달에서 고치면 그 달부터만(앞 달은 그대로). 투입 전체는 상세 팝업에서
		var fromYm = (field === 'SALE_PRICE' || field === 'COST_PRICE') && ym > String(r.START_DT || '').substring(0, 7) ? ym : '';
		hrEditable($td, { url: '/admin/deploy/saveFieldData.do', key: fromYm ? { DEPLOY_SQ: r.DEPLOY_SQ, FROM_YM: fromYm } : { DEPLOY_SQ: r.DEPLOY_SQ }, field: field, type: type,
			label: r.STAFF_NM + ' ' + c[1] + (fromYm ? ' (' + dpYmLabel(fromYm) + '부터 · 앞 달은 그대로)' : ''), target: r.STAFF_NM + (r.PRJ_NM ? ' · ' + r.PRJ_NM : ''),
			show: function() { return r[c[0]]; }, value: function() { return r[field]; },
			// 형태를 외부수수료(사업자)로 바꾸면 업체를 바로 고른다(12/2)
			saved: function(v) { load(); if (field === 'EMP_TYPE_CD' && v === 'EXTERNAL_MCS' && r.EMP_TYPE_CD !== 'EXTERNAL_MCS') extPartnerDialog(r, true); },
			paint: function($c, v) {
				if (c[0] === 'EMP_TYPE_CD') {
					paintType($c, r);
					// 외부수수료(사업자): 형태 옆에 업체 이름(누르면 업체 고르기)
					if (r.EMP_TYPE_CD === 'EXTERNAL_MCS') $c.append($('<button type="button" class="btn btn-link btn-sm p-0 ml-1" title="업체(매입처) 고르기">').text('🏢 ' + (r.BUY_PARTNER_NM || '업체 고르기'))
						.on('click', function(e) { e.stopPropagation(); extPartnerDialog(r); }));
				}
				else if (c[0] === 'SALE_PRICE') {
					// 급여관리와 같은 모양: 기준월에 일부만 근무하면 일할(월 금액 취소선 + 일할 금액), 직접계약은 🤝 에만
					// 매출단가 칸은 월 단가 그대로(직접계약 뺀 우리 매출), 일할은 옆 실매출 칸에
					var s = saleOf(r, v);
					dpSaleFill($c, r, s.net, s.total, s.total, s.net, function() { directPopup(r); }).append(dpInfoBtn(r.STAFF_NM + ' 단가·급여 이력', function() { payHistory(r); }));
				}
				else if (c[2]) $c.text(v ? dpWon(v) : '');
				else if (c[0] === 'WORK_AREA') $c.text(v || '').append(farFrom(r.HOME_ADDR, v) ? $('<span class="dp-far">원거리</span>') : '');
				else $c.text(v || '');
			} });
	}

	// 같은 달 다른 계약 줄은 기본으로 접고, 성명 앞 작은 화살표로 사람별로 편다
	var openDup = {};
	function isOpen(g) { return xlOpenAll || !!openDup[g.top.STAFF_SQ]; }

	// 다른 계약이 있으면 성명 앞에 ▸/▾. 마우스를 올리면 건별 기간과 사이 공백일
	function dupArrow(g) {
		if (g.rows.length < 2) return '';
		var open = isOpen(g);
		var $p = $('<button type="button" class="pl-dup-arrow">').attr({ 'aria-expanded': open, 'aria-label': g.top.STAFF_NM + ' 다른 계약 ' + (g.rows.length - 1) + '건 ' + (open ? '접기' : '펼치기') }).text(open ? '▾' : '▸')
			.attr('data-sq', g.top.STAFF_SQ)
			.on('click', function() { openDup[g.top.STAFF_SQ] = !open; dpHide(); render(); $('#dpBody .pl-dup-arrow[data-sq="' + g.top.STAFF_SQ + '"]').trigger('focus'); });
		dpHover($p, $p, function() {
			var asc = g.rows.slice().reverse(), lines = [];
			asc.forEach(function(x, i) {
				lines.push(dpLine(typeName(x.EMP_TYPE_CD) + ' · ' + [x.CLIENT_NM, x.PRJ_NM].filter(Boolean).join(' '), x.START_DT + ' ~ ' + (x.END_DT || '미정')));
				var next = asc[i + 1];
				if (next && x.END_DT) {
					var gap = moment(next.START_DT).diff(moment(x.END_DT), 'days') - 1;
					if (gap > 0) lines.push('<div><span class="dp-mute">공백 ' + moment(x.END_DT).add(1, 'days').format('M/D') + '~' + moment(next.START_DT).subtract(1, 'days').format('M/D') + ' ' + gap + '일</span><span></span></div>');
				}
			});
			return '<div class="dp-card sm"><div class="dp-card-top">' + dpEsc(g.top.STAFF_NM) + ' · ' + dpEsc(moment(ym + '-01').format('M월')) + ' 투입 ' + g.rows.length + '건</div><div class="dp-sec">' + lines.join('') + '</div></div>';
		});
		return $p;
	}

	function countBtn(icon, n, label, open) {
		n = Number(n || 0);
		return $('<button type="button" class="pl-btn">').toggleClass('zero', !n).attr('aria-label', label + ' ' + n + '건').text(icon + (n ? ' ' + n : '')).on('click', open);
	}

	// ── 메모 (쌓기만, 본인 것만 삭제) · 수정이력 (되돌리기는 여기서만) ──

	var MEMO_API = { list: '/admin/deploy/memoListData.do', save: '/admin/deploy/saveMemoData.do', del: '/admin/deploy/deleteMemoData.do', max: 1000 };
	function memoPopup(r) {
		var $box = $('<div>');
		$('#dpInfo').one('shown.bs.modal', function() { $box.find('textarea').focus(); });
		dpInfo(r.STAFF_NM + ' 투입 메모', $box);
		hrMemoFeed($box, MEMO_API, { STAFF_SQ: r.STAFF_SQ }, load);
	}

	function histVal(field, v) {
		if (v === null || v === undefined || v === '') return '—';
		if (field === 'SALE_PRICE' || field === 'COST_PRICE') return dpWon(v);
		if (field === 'EMP_TYPE_CD') return typeName(v);
		if (field === 'SALE_PARTNER_SQ' || field === 'BUY_PARTNER_SQ') { var p = data.partners.filter(function(x) { return String(x.PARTNER_SQ) === String(v); })[0]; return p ? p.PARTNER_NM : '#' + v; }
		return v;
	}

	// $into 가 있으면 그 칸(투입 상세 「수정이력」 탭)에 그리고, 없으면 팝업으로 연다
	function historyPopup(r, $into) {
		var $box = $into || $('<div>');
		function draw(first) {
			hrPost('/admin/deploy/changeListData.do', { STAFF_SQ: r.STAFF_SQ }, function(res) {
				var $t = $('<table class="table table-sm cal-table mb-0">').append('<thead><tr><th>일시</th><th>누가</th><th>칸</th><th>전 → 후</th><th>사유</th><th></th></tr></thead>');
				var $b = $('<tbody>').appendTo($t);
				res.result.forEach(function(h) {
					var $act = $('<td>');
					if (h.REVERTED_YN === 'Y') $act.append('<span class="dp-pill">되돌림됨</span>');
					else if (h.FIELD_NM !== 'NEW' && h.FIELD_NM !== 'DELETE' && h.FIELD_NM !== 'SALE_ADJ' && h.FIELD_NM !== 'BASE_ADJ' && h.FIELD_NM !== 'NOTE' && h.DEPLOY_NM != null) $act.append($('<button type="button" class="btn btn-sm btn-outline-secondary">↶ 되돌리기</button>').on('click', function() {
						bootbox.confirm((FIELD_NM[h.FIELD_NM] || h.FIELD_NM) + ' 을(를) ' + histVal(h.FIELD_NM, h.BEFORE_VAL) + ' 으로 되돌릴까요?', function(ok) {
							if (ok) hrPost('/admin/deploy/revertData.do', { CHG_SQ: h.CHG_SQ, STAFF_SQ: r.STAFF_SQ }, function() { draw(); load(); });
						});
					}));
					$b.append($('<tr>').toggleClass('text-muted', h.REVERTED_YN === 'Y').append($('<td>').text(h.REG_DT)).append($('<td>').text(h.EMPLY_NM || h.EMPLY_ID || ''))
						.append($('<td>').text(FIELD_NM[h.FIELD_NM] || h.FIELD_NM))
						.append($('<td>').text(h.FIELD_NM === 'NEW' || h.FIELD_NM === 'NOTE' ? histVal('', h.AFTER_VAL) : h.FIELD_NM === 'DELETE' ? histVal('', h.BEFORE_VAL) : histVal(h.FIELD_NM, h.BEFORE_VAL) + ' → ' + histVal(h.FIELD_NM, h.AFTER_VAL)))
						.append($('<td>').text(h.REASON || '')).append($act));
				});
				if (!res.result.length) boEmpty($b, '수정이력이 없습니다.');
				$box.empty().append($('<div class="table-responsive" style="max-height:60vh">').append($t));
				if (first && !$into) dpInfo(r.STAFF_NM + ' 투입 수정이력', $box);
			});
		}
		draw(true);
	}

	function arrange($tr) {
		var at = payPos();
		order.slice(0, at).concat(payKeys(), order.slice(at), ['_ACT']).forEach(function(k) { var $c = $tr.children('[data-c="' + k + '"]'); if ($c.length) $tr.append($c); });
	}
	function arrangeAll() { $('#dpHead tr, #dpBody tr').each(function() { arrange($(this)); }); }

	function saveOrder(val) {
		if (PAY_MODE) payColumns = val ? val.split(',') : [];
		lsSet(COL_KEY, val || null);
		$.post(PAY_MODE ? '/admin/pay/saveColumnsData.do' : '/admin/deploy/saveColumnsData.do', { ORDER: val }).done(colToast);
	}

	// 투입 칸은 한 칸씩(순서는 계정에), 급여 칸은 어느 칸을 끌어도 묶음째로(자리는 이 브라우저에) 옮긴다
	function move(from, to, after) {
		var fp = /^P_/.test(from), tp = /^P_/.test(to), i = order.indexOf(to);
		if (fp && tp) return;
		if (fp) { setPayAt(after ? to : i > 0 ? order[i - 1] : ''); colToast(); return arrangeAll(); }
		// 묶음 바로 앞 칸을 빼면 묶음은 그 앞 칸 뒤에 그대로 남는다
		if (from === (payAt === null ? 'COST_PRICE' : payAt)) { var j = order.indexOf(from); setPayAt(j > 0 ? order[j - 1] : ''); }
		order.splice(order.indexOf(from), 1);
		if (tp) { order.splice(payPos(), 0, from); if (!after) setPayAt(from); }
		else order.splice(order.indexOf(to) + (after ? 1 : 0), 0, from);
		arrangeAll();
		saveOrder(order.join(','));
	}

	function bindDrag() {
		$('#dpHead tr').first().children('th').each(function() {
			var th = this, c = $(th).attr('data-c');
			if (c === '_ACT') return;
			$(th).attr({ draggable: true, tabindex: 0, title: /^P_/.test(c) ? '끌면 급여 칸 묶음째 옮겨요 (Alt+←/→)' : '끌어서 순서 변경 (Alt+←/→)' });
			function after(e) { var r = th.getBoundingClientRect(); return e.originalEvent.clientX > r.left + r.width / 2; }
			function clear() { $('#dpHead th').removeClass('drop-l drop-r dragging'); }
			$(th).on('dragstart', function(e) { drag = c; e.originalEvent.dataTransfer.setData('text/plain', c); e.originalEvent.dataTransfer.effectAllowed = 'move'; $(th).addClass('dragging'); })
				.on('dragover', function(e) { if (!drag || drag === c) return; e.preventDefault(); clear(); $(th).addClass(after(e) ? 'drop-r' : 'drop-l'); })
				.on('drop', function(e) { e.preventDefault(); if (drag && drag !== c) move(drag, c, after(e)); clear(); })
				.on('dragend', function() { drag = null; clear(); })
				.on('keydown', function(e) {
					if (!e.altKey || (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight')) return;
					e.preventDefault();
					// 급여 묶음은 한 칸('P')으로 보고 옆 칸과 자리를 바꾼다
					var seq = order.slice(); if (data.canPay) seq.splice(payPos(), 0, 'P');
					var next = seq[seq.indexOf(/^P_/.test(c) ? 'P' : c) + (e.key === 'ArrowRight' ? 1 : -1)];
					if (next) { move(c, next === 'P' ? 'P_TOG' : next, e.key === 'ArrowRight'); th.focus(); }
				});
		});
	}

	// ── 맨 아래 입력 행 ──

	function partnerOptions(kind, keep) {
		return { list: [['', kind === 'SALE_YN' ? '매출처' : '매입처']].concat(data.partners.filter(function(p) { return p[kind] === 'Y' && (p.USE_YN === 'Y' || String(p.PARTNER_SQ) === String(keep)); })
			.map(function(p) { return [String(p.PARTNER_SQ), p.PARTNER_NM]; })) };
	}

	function addRow(focus, preset) {
		preset = preset || {};
		var $tr = $('<tr class="dp-edit">'), inputs = {};
		function put(k, $c) { inputs[k] = $c.attr('aria-label', colLabel(k)); return $c; }
		visibleCols().forEach(function(c) {
			var $td = $('<td>').attr('data-c', c[0]), k = c[0];
			if (k === 'STAFF_NM') $td.append(put(k, $('<input class="form-control" list="staffList" placeholder="성명 검색" autocomplete="off">').val(preset.STAFF_LABEL || '')));
			else if (k === 'EMP_TYPE_CD') $td.append(put(k, hrControl({ code: 'HR_EMP_TYPE' }, preset.EMP_TYPE_CD)));
			else if (k === 'GRADE_CD') $td.append(put(k, hrControl({ code: 'HR_DEPLOY_GRADE' }, preset.GRADE_CD)));
			else if (k === 'SALE_PARTNER_NM') $td.append(put(k, hrControl(partnerOptions('SALE_YN'), '')));
			else if (k === 'BUY_PARTNER_NM') $td.append(put(k, hrControl(partnerOptions('BUY_YN'), '')));
			else if (k === 'REAL_SALE') $td.append('<span class="dp-mute">자동</span>');
			else if (c[2]) $td.append(put(k, $('<input class="form-control dp-num" inputmode="numeric" placeholder="0">')));
			else if (k === 'START_DT' || k === 'END_DT') $td.append(put(k, $('<input class="form-control" type="date">')));
			else if (k === 'REMAIN' || k === 'TENURE' || k === 'HOME_AREA' || k === 'PRJ' || k === 'JOIN_DT') $td.append('<span class="dp-mute">자동</span>');
			else $td.append(put(k, $('<input class="form-control">')));
			$tr.append($td);
		});
		var $act = $('<td data-c="_ACT" class="text-nowrap">')
			.append($('<button type="button" class="btn btn-sm btn-primary">저장</button>').on('click', function() { save(false); }))
			.append(' ').append($('<button type="button" class="btn btn-sm btn-outline-secondary">취소</button>').on('click', function() { $tr.remove(); }));
		$tr.append($act).find('select').addClass('form-control');
		function staffSq() {
			var v = $.trim(inputs.STAFF_NM.val());
			var hit = data.staff.filter(function(s) { return staffLabel(s) === v; });
			if (!hit.length) hit = data.staff.filter(function(s) { return s.STAFF_NM === v; });
			return hit.length === 1 ? hit[0].STAFF_SQ : null;
		}
		function save(next) {
			$tr.find('.is-invalid').removeClass('is-invalid');
			var sq = staffSq();
			if (!sq) { inputs.STAFF_NM.addClass('is-invalid').focus(); bootbox.alert('성명은 목록에서 골라 주세요. 같은 이름이 있으면 입사일이 붙은 항목을 고릅니다.'); return; }
			var p = { STAFF_SQ: sq, EMP_TYPE_CD: inputs.EMP_TYPE_CD.val(), GRADE_CD: inputs.GRADE_CD.val(), SALE_PARTNER_SQ: inputs.SALE_PARTNER_NM.val(), BUY_PARTNER_SQ: inputs.BUY_PARTNER_NM.val(),
				CLIENT_NM: inputs.CLIENT_NM.val(), PRJ_NM: inputs.PRJ_NM.val(), WORK_AREA: inputs.WORK_AREA.val(), START_DT: inputs.START_DT.val(), END_DT: inputs.END_DT.val() };
			if (data.canPay) { p.SALE_PRICE = inputs.SALE_PRICE.val(); p.COST_PRICE = inputs.COST_PRICE.val(); }
			if (!p.EMP_TYPE_CD) { inputs.EMP_TYPE_CD.addClass('is-invalid').focus(); return; }
			if (!p.START_DT) { inputs.START_DT.addClass('is-invalid').focus(); return; }
			if (p.END_DT && p.END_DT < p.START_DT) { inputs.END_DT.addClass('is-invalid').focus(); return; }
			hrPost('/admin/deploy/saveDeployData.do', p, function() {
				load(function() { if (next) addRow(true); });
			});
		}
		$tr.on('keydown', function(e) {
			if (e.key === 'Escape') $tr.remove();
			else if (e.key === 'Enter' && e.target.tagName !== 'BUTTON') { e.preventDefault(); save(true); }
		});
		$('#dpBody').append($tr);
		arrange($tr);
		if (focus) inputs.STAFF_NM.focus();
	}

	// ── 상세 팝업 ──

	function detailFields() {
		return [].concat.apply([], detailSections().map(function(s) { return s[1]; }));
	}
	// 상세 팝업 칸 묶음: [섹션 제목, 칸들]
	// 칸은 4칸 격자 한 묶음으로 모으고, 단가는 색 상자 하나, 메모는 한 줄 전체
	function detailSections() {
		// 종류별로 상자를 나눈다(12/2 사용자: 나란히 있어 헷갈림). [제목, 칸들, 아이콘]
		var s = [['계약 · 거래처', [['EMP_TYPE_CD', '고용형태', 3, { code: 'HR_EMP_TYPE' }], ['SALE_PARTNER_SQ', '매출처', 3, { values: {} }], ['BUY_PARTNER_SQ', '매입처', 3, { values: {} }], ['GRADE_CD', '투입등급', 3, { code: 'HR_DEPLOY_GRADE' }]], '🤝'],
			['프로젝트', [['CLIENT_NM', '고객사', 4], ['PRJ_NM', '프로젝트', 4], ['WORK_AREA', '근무지역', 4]], '💼'],
			['기간', [['START_DT', '투입일', 3, 'date'], ['END_DT', '철수일', 3, 'date'], ['PROB_END_DT', '수습해제일', 3, 'date'], ['LEAVE_DT', '퇴사일(인사카드)', 3, 'date']], '📅']];
		if (data.canPay) s.push(['단가 🔒', [['SALE_PRICE', '월 매출단가(투입 전체)', 3], ['COST_PRICE', '월 계약단가(투입 전체)', 3]], '💰']);
		return s;
	}

	// 12/30 사용자: 일반프리(수수료)는 우리가 급여로 주므로 매입처는 우리 회사(이에스티) 고정(서버도 같게)
	function payWayInit(r) {
		var $t = $('#detailForm [name=EMP_TYPE_CD]'), $b = $('#detailForm [name=BUY_PARTNER_SQ]');
		function show() {
			var person = $t.val() === 'FEE_FREE';
			$b.prop('disabled', person).attr('title', person ? '일반프리(수수료)는 우리가 급여로 3.3% 떼고 주므로 매입처는 이에스티로 고정이에요' : '');
			if (person) $b.val($b.find('option').filter(function() { return $.trim($(this).text()) === '이에스티'; }).val() || '');
		}
		$t.off('change.way').on('change.way', show);
		show();
	}

	function openDetail(r) {
		// 마감된 달의 줄은 저장 값이라, 상세(고치는 창)는 지금 값으로 연다(옛 값으로 덮어쓰지 않게)
		if (DEP.closed && DEP.live && r.DEPLOY_SQ) r = DEP.live.all.filter(function(x) { return x.DEPLOY_SQ === r.DEPLOY_SQ; })[0] || r;
		$('#detailFields').empty();
		detailSections().forEach(function(s, i) {
			var $sec = $('<div class="col-12 dp-fsec">').appendTo('#detailFields');
			$('<div class="dp-fsec-h">').text((s[2] ? s[2] + ' ' : '') + s[0]).append(i ? '' : $('<span class="dp-st ml-2" id="detailState">')).appendTo($sec);
			var $box = $('<div class="form-row">').addClass(s[0] === '단가 🔒' ? 'dp-money mx-0' : '').appendTo($sec);
			hrBuildFields($box, s[1]);
		});
		[['SALE_PARTNER_SQ', 'SALE_YN'], ['BUY_PARTNER_SQ', 'BUY_YN']].forEach(function(x) {
			var $s = $('#detailForm [name=' + x[0] + ']').empty();
			partnerOptions(x[1], r[x[0]]).list.forEach(function(o) { $s.append($('<option>').val(o[0]).text(o[1])); });
		});
		// 상세 팝업의 단가는 투입 전체 단가(처음 단가) — 달별로 바꾼 단가는 목록 칸에서
		hrFillForm('#detailForm', detailFields(), r._BASE_SALE === undefined ? r : $.extend({}, r, { SALE_PRICE: r._BASE_SALE, COST_PRICE: r._BASE_COST }));
		payWayInit(r);
		salaryInfoBox(r);
		$('#detailForm [name=DEPLOY_SQ]').val(r.DEPLOY_SQ);
		$('#detailForm [name=STAFF_SQ]').val(r.STAFF_SQ);
		$('#detailForm [name=STAFF_NM]').val(r.STAFF_NM);
		var s = staffOf(r.STAFF_SQ);
		$('#detailTitle').text(r.STAFF_NM);
		$('#detailWho').text([typeLabel(r), s.JOIN_DT || r.JOIN_DT ? '입사 ' + (s.JOIN_DT || r.JOIN_DT) : '', tenure(s.JOIN_DT || r.JOIN_DT) ? '근속 ' + tenure(s.JOIN_DT || r.JOIN_DT) : ''].filter(Boolean).join(' · '));
		// 내근직은 사람 기준 한 값(목록 탭·칩과 같은 판단)
		$('#dOffice').prop('checked', isOffice(r.STAFF_SQ));
		var st = isActive(r) ? ['진행 중', 'o'] : moment(r.START_DT).isAfter(today) ? ['투입 예정', 'w'] : ['지난 건', ''];
		$('#detailState').attr('class', 'dp-st ml-2 ' + st[1]).text(st[0] + ' · ' + r.START_DT + ' ~ ' + (r.END_DT || '미정'));
		var deps = data.all.filter(function(x) { return x.STAFF_SQ === r.STAFF_SQ; }).slice().reverse(), $hb = $('#histBody').empty();
		deps.forEach(function(x) {
			var $tr = $('<tr class="dp-hist" tabindex="0">').toggleClass('font-weight-bold cur', x.DEPLOY_SQ === r.DEPLOY_SQ)
				.append($('<td>').text(x.START_DT + ' ~ ' + (x.END_DT || '미정')).append(data.canPay ? dpInfoBtn('단가·급여 이력', function() { payHistory(x); }) : ''))
				.append($('<td>').text(typeName(x.EMP_TYPE_CD)))
				.append($('<td>').text([x.CLIENT_NM, x.PRJ_NM].filter(Boolean).join(' · '))).append($('<td>').text(x.WORK_AREA || '')).append($('<td>').text(x.GRADE_CD || ''))
				.append($('<td>').append(x.OFFICE_YN === 'Y' ? $('<span class="dp-st o">').text('내근') : ''))
				.on('click', function() { openDetail(x); });
			$hb.append($tr);
		});
		$('#histCnt').text(deps.length);
		detailTabs(r, deps);
		$('#dTabInfoBtn').tab('show');
		vacPaint(r);
		$('#detailModal').modal('show');
	}

	// 휴가·휴직 탭: 유급·무급이 곧 급여 처리(무급이면 그 날수만큼 급여에서 빠짐, 마감 전 달). 등록·고치기는 인사카드와 같은 공통 창(staff-vacation.js)
	function vacPaint(r) {
		var vacs = vacsOf(r.STAFF_SQ).slice().sort(function(a, b) { return b.START_DT.localeCompare(a.START_DT); }), $vb = $('#vacBody').empty();
		var staff = { STAFF_SQ: r.STAFF_SQ, STAFF_NM: r.STAFF_NM };
		function reload() { load(function() { vacPaint(r); }); }
		if (!vacs.length) boEmpty($vb, '등록된 휴가·휴직이 없습니다. 아래 「＋ 휴가·휴직 등록」으로 넣어요.');
		vacs.forEach(function(v) {
			var rest = REST_VAC.indexOf(v.VAC_CD) >= 0, paid = v.PAID_YN === 'Y';
			// 유급·무급 꼬리표를 누르면 바로 바꿈(급여가 다시 계산됨)
			var $pill = $('<button type="button" class="dp-lv border-0">').addClass(paid ? 'p' : 'u').css('margin-left', 0).attr('title', '눌러서 ' + (paid ? '무급' : '유급') + '으로 바꾸기')
				.text(paid ? '유급' : '무급').on('click', function() {
					$.post('/admin/staff/saveVacationData.do', { STAFF_SQ: v.STAFF_SQ, VAC_SQ: v.VAC_SQ, START_DT: v.START_DT, END_DT: v.END_DT || '', HALF_CD: v.HALF_CD || '', VAC_CD: v.VAC_CD, PAID_YN: paid ? 'N' : 'Y', MEMO: v.MEMO || '', FORCE: 'Y' })
						.done(function(res) { if (res && res.error) bootbox.alert(res.error); else reload(); }).fail(function() { bootbox.alert('바꾸지 못했습니다(인사카드 권한이 필요할 수 있어요).'); });
				});
			$vb.append($('<tr>').append($('<td>').text(v.HALF_CD ? v.START_DT + (v.HALF_CD === 'AM' ? ' 오전' : ' 오후') : v.START_DT + ' ~ ' + (v.END_DT || '미정')))
				.append($('<td>').text(vacName(v)).append(rest ? $('<span class="dp-st r ml-1">').text('휴직') : ''))
				.append($('<td>').append($pill))
				.append($('<td class="dp-num">').text(v.DAYS)).append($('<td>').text((v.SRC_CD === 'EXCEL' ? '[엑셀] ' : '') + (v.MEMO || '')))
				.append($('<td class="text-nowrap">').append($('<button type="button" class="btn btn-link btn-sm p-0" title="고치기·지우기">').attr('aria-label', '휴가 고치기').html('<i class="fas fa-pen"></i>')
					.on('click', function() { vacForm({ staff: staff, vac: v, saved: reload }); }))));
		});
		// 달마다 무급 날수(이번 달부터): 급여에서 그만큼 빠짐
		var months = [], m0 = moment().startOf('month');
		for (var i = -1; i < 3; i++) {
			var a = m0.clone().add(i, 'month'), first = a.format('YYYY-MM-DD'), last = a.clone().endOf('month').format('YYYY-MM-DD'), n = 0;
			vacs.forEach(function(v) {
				if (v.PAID_YN !== 'N' || v.START_DT > last || (v.END_DT && v.END_DT < first)) return;
				if (v.HALF_CD) { n += 0.5; return; }
				var s = moment.max(moment(v.START_DT), moment(first)), e = moment.min(moment(v.END_DT || last), moment(last));
				n += e.diff(s, 'days') + 1;
			});
			if (n) months.push(a.format('M') + '월 ' + n + '일' + (n >= a.daysInMonth() ? '(한 달 내내 → 0원)' : ''));
		}
		$('#vacUnpaid').text(months.length ? '급여에서 빠지는 무급 날수: ' + months.join(' · ') : '');
		$('#vacAdd').off('click').on('click', function() { vacForm({ staff: staff, saved: reload }); });
		$('#vacCnt').text(vacs.length);
	}

	// ── 투입 상세 아래 탭: 계약이력·급여이력·메모·프로젝트 이력·추천인. 무거운 탭은 처음 열 때 읽는다 ──
	// 투입 상세 탭 순서: 탭을 끌어 옮기면 계정마다 저장(서버 DEPLOY_DETAIL_TABS). 키는 버튼 id 의 가운데(dTabInfoBtn → INFO)
	function tabKey(li) { var m = /^dTab(\w+)Btn$/.exec($(li).children('a').attr('id') || ''); return m ? m[1].toUpperCase() : ''; }
	function arrangeTabs(saved) {
		var $ul = $('.dp-dtabs'), lis = $ul.children('li').get();
		// 저장한 순서에 없는 탭은 뒤로, 새로 생긴 인사카드 탭(12/2)은 맨 앞으로
		function at(li, i) { return i >= 0 ? i : tabKey(li) === 'CARD' ? -1 : 99 + lis.indexOf(li); }
		if (saved.length) lis.sort(function(a, b) { return at(a, saved.indexOf(tabKey(a))) - at(b, saved.indexOf(tabKey(b))); });
		lis.forEach(function(li) { $ul.append(li); });
		if ($ul.data('dragOn')) return;
		$ul.data('dragOn', 1);
		var drag = null;
		$ul.children('li').attr('draggable', true).attr('title', '끌어서 탭 순서를 바꿀 수 있어요(계정마다 저장)');
		$ul.on('dragstart', 'li', function(e) { drag = this; $(this).css('opacity', .4); e.originalEvent.dataTransfer.effectAllowed = 'move'; try { e.originalEvent.dataTransfer.setData('text/plain', tabKey(this)); } catch (x) {} })
			.on('dragend', 'li', function() { $(this).css('opacity', ''); $ul.children('li').css('box-shadow', ''); drag = null; })
			.on('dragover', 'li', function(e) { if (!drag || drag === this) return; e.preventDefault(); var r = this.getBoundingClientRect(), after = e.originalEvent.clientX > r.left + r.width / 2; $ul.children('li').css('box-shadow', ''); $(this).css('box-shadow', after ? 'inset -3px 0 0 #0b6e8a' : 'inset 3px 0 0 #0b6e8a'); })
			.on('drop', 'li', function(e) {
				if (!drag || drag === this) return;
				e.preventDefault();
				var r = this.getBoundingClientRect();
				if (e.originalEvent.clientX > r.left + r.width / 2) $(this).after(drag); else $(this).before(drag);
				$ul.children('li').css('box-shadow', '');
				var order = $ul.children('li').get().map(tabKey).filter(Boolean);
				data.detailTabs = order;
				$.post('/admin/deploy/saveDetailTabsData.do', { ORDER: order.join(',') });
			});
	}
	// 추천인 탭 카드: 마우스 올림 없이 회차별 진행·지급 결정(12/2 사용자, referral.jspf refBoard)
	function paintRefCards(sq) {
		var $cards = $('#refCards').empty();
		if (typeof REF === 'undefined' || !REF.ready) return;
		var mine = REF.byPerson[sq];
		if (mine && mine.REFERRER_SQ) $cards.append(refBoard(mine, 'by'));
		(REF.byRef[sq] || []).forEach(function(l) { $cards.append(refBoard(l, 'pick')); });
	}
	function detailTabs(r, deps) {
		window.dpCurDetail = r;
		var sq = r.STAFF_SQ, s = staffOf(sq);
		// 탭 건수는 없으면 0(12/2 사용자). 계약이력은 열기 전에도 건수를 미리 센다
		$('#memoCnt').text(Number(counts(data.memoCounts)[sq] || 0));
		$('#prjCnt').text(prjCount(sq) || 0);
		$('#ctrCnt, #raiseCnt').text('…');
		// 연봉인상 = 정규·수습 계약의 급여 변경 줄 수
		ctrLoad(sq).done(function(cs) {
			$('#ctrCnt').text(ctrRows(cs, deps).length);
			$('#raiseCnt').text(salContracts(cs).reduce(function(n, c) { return n + (c.CHANGES || []).length; }, 0));
		}).fail(function() { $('#ctrCnt, #raiseCnt').text(0); });
		$('#payCnt').text(Number(counts(data.payCounts)[sq] || 0)); // 급여 달 수
		$('#refCnt').text(typeof REF !== 'undefined' && REF.ready ? ((REF.byPerson[sq] || {}).REFERRER_SQ ? 1 : 0) + (REF.byRef[sq] || []).length : 0); // 추천인 + 추천한 사람
		$('#ctrLink').attr('href', '/admin/staff/openStaffList.do?STAFF_SQ=' + sq);
		$('#ctrBody, #ctrChips, #ctrFlow, #raiseBox, #payHistBox, #memoBox, #prjBox, #chgBox').empty();
		ctrCache = {};
		raiseEdit = null;
		$('#dTabRaiseLi').toggle(!!data.canPay && PAY_SAL(r.EMP_TYPE_CD));
		$('#dTabRaiseBtn').off('shown.bs.tab.dt').on('shown.bs.tab.dt', function() { raiseTab(r); });
		$('#chgCnt').text(Number(counts(data.chgCounts)[sq] || 0));
		refByCell($('#refBy').empty(), sq, r.STAFF_NM);
		refPickCell($('#refPick').empty(), sq, r.STAFF_NM);
		paintRefCards(sq);
		var once = {};
		// 인사카드 탭: 직원관리 인사카드를 이 탭 안에 띄운다(같은 화면이라 고치면 직원관리와 같이 반영). 닫으면 다시 연다
		$('#cardBox').empty();
		$(window).off('message.dpcard');
		lazy('#dTabCardBtn', function() {
			var $f = $('<iframe title="인사카드">').attr('src', '/admin/staff/openStaffList.do?STAFF_SQ=' + sq + '&embed=1&popup=1&inline=1').appendTo($('#cardBox').empty());
			$(window).on('message.dpcard', function(m) {
				var d = m.originalEvent.data;
				if (!d || !d.boPopup || m.originalEvent.source !== $f[0].contentWindow) return;
				if (d.boPopup === 'close') $f.attr('src', $f.attr('src'));
				else if (d.boPopup === 'empty') $('#cardBox').html('<div class="text-muted p-3">인사카드를 열 수 없어요(직원관리 권한이 없거나 목록에 없는 직원).</div>');
			});
		});
		function lazy(btn, fn) { $(btn).off('shown.bs.tab.dt').on('shown.bs.tab.dt', function() { if (!once[btn]) { once[btn] = 1; fn(); } }); }
		lazy('#dTabCtrBtn', function() { contractTab(r, deps); });
		lazy('#dTabPayBtn', function() { payYearTab(sq, moment().format('YYYY'), String(s.JOIN_DT || r.JOIN_DT || r.START_DT || '').substring(0, 4)); });
		lazy('#dTabChgBtn', function() { historyPopup(r, $('#chgBox')); });
		lazy('#dTabMemoBtn', function() { hrMemoFeed($('#memoBox'), MEMO_API, { STAFF_SQ: sq }, load); });
		lazy('#dTabPrjBtn', function() { prjLoad(sq).then(function(items) { $('#prjBox').empty().append(prjView(sq, items)); }); });
		// 상여 탭: 켠 상여 수는 미리 세고, 내용은 열 때 새로 읽는다
		$('#bonusCnt').text('');
		if (data.canPay) { if (BNX === null) bonusLoad(function() { if (BNX && window.dpCurDetail === r) bonusPaint(r); }); else if (BNX) bonusPaint(r); }
		$('#dTabBonusBtn').off('shown.bs.tab.dt').on('shown.bs.tab.dt', function() { bonusTab(r, true); });
		if (data.canPay) chkTab(r); // 건수를 미리 세고, 열 때 새로
		$('#dTabChkBtn').off('shown.bs.tab.dt').on('shown.bs.tab.dt', function() { chkTab(r); });
		$('#dTabRefBtn').off('shown.bs.tab.dt').on('shown.bs.tab.dt', function() { refByCell($('#refBy').empty(), sq, r.STAFF_NM); refPickCell($('#refPick').empty(), sq, r.STAFF_NM); });
	}

	// 계약이력: 인사카드 계약 + 인사카드에 없는 P4H·외부 투입 건 + 고객사 직접계약 건. 칩으로 골라 본다
	var CTR_SIDE = ['ETC_P4H', 'EXTERNAL_MCS', 'EXTERNAL_ETC'];
	// 인사카드 계약은 팝업을 열 때마다 한 번 읽어 투입정보 급여 상자·계약이력·연봉인상 탭이 같이 쓴다(저장하면 다시 읽음)
	var ctrCache = {};
	function ctrLoad(sq, fresh) {
		if (fresh || !ctrCache[sq]) ctrCache[sq] = $.post('/admin/staff/contractData.do', { STAFF_SQ: sq }).then(function(res) { return (res && (res.list || res.result)) || []; });
		return ctrCache[sq];
	}
	var SAL_ALLOW = [['MEAL_AMT', '식대'], ['RESEARCH_AMT', '연구개발'], ['DRIVE_AMT', '운전보조'], ['CHILD_AMT', '자녀보육'], ['FUEL_AMT', '유류비']], SAL_MAX = 200000;
	// 정규·수습 계약의 급여 구간(오래된 것부터): 계약 시작 + 변경 줄. 빈 금액·구성은 앞 값을 잇는다. now = 오늘 걸린 구간
	function salFlow(c) {
		var chs = (c.CHANGES || []).slice().sort(function(a, b) { return String(a.APPLY_DT).localeCompare(String(b.APPLY_DT)) || a.CHG_SQ - b.CHG_SQ; });
		var out = [], month = null, annual = null, al = SAL_ALLOW.map(function() { return null; });
		[c].concat(chs).forEach(function(g, i) {
			if (g.MONTH_AMT != null) { month = Number(g.MONTH_AMT); annual = g.ANNUAL_AMT != null ? Number(g.ANNUAL_AMT) : month * 12; }
			else if (g.ANNUAL_AMT != null) annual = Number(g.ANNUAL_AMT);
			SAL_ALLOW.forEach(function(a, j) { if (g[a[0]] != null) al[j] = Number(g[a[0]]); });
			var known = al.some(function(v) { return v != null; });
			// 구성을 안 넣은 계약은 급여 계산처럼 식대 기본값(PayCalc.MEAL 200,000, 수습 계약은 0)으로 보인다
			var shown = known ? al.slice() : SAL_ALLOW.map(function(a, j) { return j === 0 && c.EMP_TYPE_CD !== 'PROBATION' ? SAL_MAX : 0; });
			var sum = shown.reduce(function(s, v) { return s + (v || 0); }, 0);
			out.push({ at: i ? g.APPLY_DT : c.START_DT, reason: i ? g.REASON || '변경' : '계약 시작', month: month, annual: annual, al: shown, known: known, dflt: !known,
				base: month == null ? null : month - sum, memo: i ? [g.BONUS_NOTE, g.MEMO].filter(Boolean).join(' · ') : '', chg: i ? g : null });
		});
		var t = moment().format('YYYY-MM-DD'), now = out[0];
		out.forEach(function(o) { if (o.at <= t) now = o; });
		out.forEach(function(o, i) { o.to = out[i + 1] ? moment(out[i + 1].at).subtract(1, 'day').format('YYYY-MM-DD') : c.END_DT || ''; o.isNow = o === now; o.prev = out[i - 1] || null; });
		return out;
	}
	function salContracts(cs) { return cs.filter(function(c) { return c.EMP_TYPE_CD === 'REGULAR' || c.EMP_TYPE_CD === 'PROBATION'; }); }
	function salAllowText(o) { return o.known || o.dflt ? SAL_ALLOW.filter(function(a, j) { return o.al[j]; }).map(function(a) { return a[1] + ' ' + dpWon(o.al[SAL_ALLOW.indexOf(a)]); }).join(' + ') : ''; }
	function pctText(now, prev) { return prev ? ' · ' + (Math.round((now - prev) / prev * 1000) / 10).toFixed(1) + '%' : ''; }

	// 급여 흐름 그래프(계단): 가로 = 날짜, 세로 = 월 급여. 바뀐 날마다 점, 지금 구간은 진하게. 점·구간에 마우스를 올리면 기간·사유·월 급여·연봉·오른 폭
	function salChart(fl) {
		var pts = fl.filter(function(o) { return o.month != null; });
		var W = 1000, H = 190, L = 70, R = 20, T = 18, B = 30, NS = 'http://www.w3.org/2000/svg';
		var t = function(d) { return moment(d).valueOf(); }, t0 = t(pts[0].at), last = pts[pts.length - 1];
		var t1 = Math.max(t(last.to || moment().format('YYYY-MM-DD')), t(moment().format('YYYY-MM-DD')), t0 + 864e5 * 30);
		var vs = pts.map(function(o) { return o.month; }), lo = Math.min.apply(null, vs), hi = Math.max.apply(null, vs), pad = Math.max((hi - lo) * 0.15, hi * 0.05);
		lo = Math.max(0, lo - pad); hi = hi + pad;
		var x = function(ms) { return L + (ms - t0) / (t1 - t0) * (W - L - R); }, y = function(v) { return T + (1 - (v - lo) / (hi - lo)) * (H - T - B); };
		function el(n, a) { var e = document.createElementNS(NS, n); Object.keys(a).forEach(function(k) { e.setAttribute(k, a[k]); }); return e; }
		var svg = el('svg', { viewBox: '0 0 ' + W + ' ' + H, width: '100%', role: 'img', 'aria-label': '월 급여 흐름 그래프', style: 'display:block;max-height:220px' });
		for (var i = 0; i <= 3; i++) {
			var v = lo + (hi - lo) * i / 3, yy = y(v);
			svg.appendChild(el('line', { x1: L, x2: W - R, y1: yy, y2: yy, stroke: '#eef1f4' }));
			var tx = el('text', { x: L - 8, y: yy + 4, 'text-anchor': 'end', 'font-size': 11, fill: '#8a949c' }); tx.textContent = Math.round(v / 10000).toLocaleString() + '만'; svg.appendChild(tx);
		}
		// 해마다 눈금
		for (var yr = moment(t0).year() + 1; yr <= moment(t1).year(); yr++) {
			var xx = x(t(yr + '-01-01'));
			svg.appendChild(el('line', { x1: xx, x2: xx, y1: T, y2: H - B, stroke: '#f1f3f5' }));
			var lb = el('text', { x: xx, y: H - B + 16, 'text-anchor': 'middle', 'font-size': 11, fill: '#8a949c' }); lb.textContent = yr; svg.appendChild(lb);
		}
		var d = '', area = '';
		pts.forEach(function(o, i) {
			var x0 = x(t(o.at)), x1 = x(i < pts.length - 1 ? t(pts[i + 1].at) : t1), yy = y(o.month);
			d += (i ? ' V' + yy : 'M' + x0 + ' ' + yy) + ' H' + x1;
		});
		area = d + ' V' + (H - B) + ' H' + x(t0) + ' Z';
		svg.appendChild(el('path', { d: area, fill: '#e8f3fa' }));
		svg.appendChild(el('path', { d: d, fill: 'none', stroke: '#0b6e8a', 'stroke-width': 2.5 }));
		var $tip = $('<div class="dp-chart-tip">').hide(), $wrap = $('<div class="dp-chart">').append(svg, $tip);
		pts.forEach(function(o, i) {
			var x0 = x(t(o.at)), x1 = x(i < pts.length - 1 ? t(pts[i + 1].at) : t1), yy = y(o.month), dd = o.prev && o.prev.month != null ? o.month - o.prev.month : 0;
			if (o.isNow) svg.appendChild(el('path', { d: 'M' + x0 + ' ' + yy + ' H' + x1, stroke: '#0b6e8a', 'stroke-width': 6, 'stroke-linecap': 'round', opacity: .35 }));
			var lab = el('text', { x: x0 + 4, y: yy - 7, 'font-size': 11, fill: o.isNow ? '#0b6e8a' : '#5f6b75', 'font-weight': o.isNow ? 700 : 400 }); lab.textContent = (o.month / 10000).toLocaleString() + '만'; svg.appendChild(lab);
			svg.appendChild(el('circle', { cx: x0, cy: yy, r: o.isNow ? 6 : 4.5, fill: o.isNow ? '#0b6e8a' : '#fff', stroke: '#0b6e8a', 'stroke-width': 2 }));
			var hit = el('rect', { x: x0 - 6, y: T, width: Math.max(12, x1 - x0 + 6), height: H - T - B, fill: 'transparent', style: 'cursor:pointer', tabindex: 0 });
			hit.setAttribute('aria-label', o.at + ' ' + o.reason + ' 월 ' + dpWon(o.month));
			$(hit).on('mouseenter focus', function(e) {
				$tip.empty().append($('<div class="d-flex justify-content-between" style="gap:10px">').append($('<b>').text(o.reason), $('<small class="text-muted">').text(o.at.substring(2).replace(/-/g, '.') + ' ~ ' + (o.isNow ? '지금' : o.to ? o.to.substring(2).replace(/-/g, '.') : ''))),
					$('<div style="font-size:16px;font-weight:700">').text('월 ' + dpWon(o.month)), $('<div class="small text-muted">').text(o.annual == null ? '' : '연 ' + dpWon(o.annual)),
					dd ? $('<div>').addClass(dd > 0 ? 'dp-up' : 'dp-dn').text((dd > 0 ? '▲ ' : '▼ ') + dpWon(Math.abs(dd)) + pctText(o.month, o.prev.month)) : '').show();
				var bw = $wrap.width(), px = (x0 + x1) / 2 / W * bw;
				$tip.css({ left: Math.max(0, Math.min(bw - $tip.outerWidth(), px - $tip.outerWidth() / 2)), top: Math.max(0, yy / H * $wrap.find('svg').height() - $tip.outerHeight() - 12) });
			}).on('mouseleave blur', function() { $tip.hide(); });
			svg.appendChild(hit);
		});
		return $wrap;
	}

	// 계약이력 위쪽: 급여 흐름 그래프 + 연봉·월 급여·구성 표
	function salaryFlowBox(r, cs) {
		var $box = $('#ctrFlow').empty();
		if (!data.canPay) return;
		salContracts(cs).forEach(function(c) {
			var fl = salFlow(c);
			if (!fl.length || fl[fl.length - 1].month == null) return;
			$box.append($('<div class="font-weight-bold mb-1">').text(typeName(c.EMP_TYPE_CD) + ' 계약 ' + c.START_DT + ' ~ ' + (c.END_DT || '계속') + ' · 급여 흐름').append($('<small class="text-muted font-weight-normal ml-2">').text('점에 마우스를 올리면 그 구간 금액·연봉·오른 폭')));
			$box.append(salChart(fl));
			var $t = $('<tbody>');
			fl.slice().reverse().forEach(function(o) {
				var p = o.prev, $tr = $('<tr>').toggleClass('now', o.isNow);
				function cell(v, pv, txt) { return $('<td class="dp-num">').toggleClass('hl', !!p && v !== pv).text(txt != null ? txt : v == null ? '—' : dpWon(v)); }
				$tr.append($('<td>').text(o.at).append(o.isNow ? $('<span class="dp-st o ml-1">').text('지금') : ''), $('<td>').text(o.reason),
					cell(o.annual, p && p.annual), cell(o.month, p && p.month), cell(o.base, p && p.base).attr('title', o.dflt ? '수당 구성을 안 넣어 식대 기본값으로 계산' : null));
				SAL_ALLOW.forEach(function(a, j) { $tr.append(cell(o.al[j], p && p.al[j], o.al[j] ? null : '').toggleClass('text-muted', !!o.dflt)); });
				$tr.append($('<td class="small text-muted">').text(o.memo));
				$tr.append($('<td>').append(o.chg ? $('<button type="button" class="btn btn-xs btn-outline-secondary py-0">수정</button>').on('click', function() { raiseOpen(r, o); }) : ''));
				$t.append($tr);
			});
			$box.append($('<div class="table-responsive mb-2">').append($('<table class="table table-sm cal-table mb-0 dp-saltbl" data-nofrz data-nopick>')
				.append($('<thead>').append($('<tr>').append(['적용일', '사유', '연봉', '월 급여', '기본급'].concat(SAL_ALLOW.map(function(a) { return a[1]; })).concat(['메모', '']).map(function(h, i) { return $('<th>').toggleClass('dp-num', i >= 2 && i <= 9).text(h); }))))
				.append($t)));
			$box.append($('<div class="mb-3">').append($('<button type="button" class="btn btn-sm btn-primary">＋ 연봉인상</button>').on('click', function() { raiseOpen(r); }))
				.append($('<small class="text-muted ml-2">').text('바로 위(예전) 줄과 달라진 칸만 노랗게')));
		});
	}

	// 투입정보 탭: 정규·수습은 계약단가 칸 대신 인사카드 계약의 지금 월 급여·연봉·구성
	function salaryInfoBox(r) {
		var $in = $('#detailForm [name=COST_PRICE]'), $col = $in.closest('[class*="col-"]');
		$('#dpSalBox').remove();
		$col.show();
		if (!data.canPay || !PAY_SAL(r.EMP_TYPE_CD)) return;
		$col.hide();
		var $b = $('<div id="dpSalBox" class="col-12 col-md-8">').insertAfter($col).append($('<div class="small text-muted px-2">').text('인사카드 계약 읽는 중…'));
		ctrLoad(r.STAFF_SQ).done(function(cs) {
			var c = salContracts(cs)[0], fl = c ? salFlow(c) : [], o = fl.filter(function(x) { return x.isNow; })[0];
			$b.empty();
			if (!o || o.month == null) {
				$b.append($('<div class="small text-muted px-2 pb-2">').text('인사카드에 정규·수습 계약 급여가 없어 투입 계약단가(' + dpWon(r.COST_PRICE) + ')로 계산합니다. ').append($('<a href="#">연봉인상에서 넣기</a>').on('click', function(e) { e.preventDefault(); raiseOpen(r); })));
				return;
			}
			$b.append($('<div class="dp-sal">').append($('<div>').append($('<div class="k">').text('월 급여 (' + o.at.substring(2, 7).replace('-', '.') + '부터)'), $('<div class="v">').text(dpWon(o.month))))
				.append($('<div>').append($('<div class="k">').text('연봉'), $('<div class="a">').text(o.annual == null ? '—' : dpWon(o.annual))))
				.append($('<div class="small text-muted">').text('기본 ' + dpWon(o.base) + (salAllowText(o) ? ' + ' + salAllowText(o) : '') + (o.dflt ? ' (구성 미지정 — 식대 기본값, 연봉인상 탭에서 바꿀 수 있어요)' : '')))
				.append($('<button type="button" class="btn btn-sm btn-primary ml-auto">급여 변경</button>').on('click', function() { raiseOpen(r); })));
		});
	}
	function PAY_SAL(t) { return t === 'REGULAR' || t === 'PROBATION'; }

	function raiseOpen(r, edit) { raiseEdit = edit || null; if ($('#dTabRaise').hasClass('active')) raiseTab(r); else $('#dTabRaiseBtn').tab('show'); }
	var raiseEdit = null;
	// 연봉인상 탭: ① 한 문장(연봉/월 급여를 N %/원 올리기) ② 결과 카드 ③ 적용일·사유·메모·비과세 수당(접힘)
	function raiseTab(r) {
		var $box = $('#raiseBox').empty().append($('<div class="text-muted small">').text('읽는 중…'));
		ctrLoad(r.STAFF_SQ).done(function(cs) {
			$box.empty();
			var c = salContracts(cs)[0];
			if (!c) { $box.append($('<div class="text-muted">').text('인사카드에 정규·수습 계약이 없습니다. ').append($('<a target="_blank" rel="noopener">인사카드 계약</a>').attr('href', '/admin/staff/openStaffList.do?STAFF_SQ=' + r.STAFF_SQ)).append('에서 먼저 계약을 넣어 주세요.')); return; }
			var fl = salFlow(c), ed = raiseEdit, idx = ed ? fl.map(function(o) { return o.chg && o.chg.CHG_SQ; }).indexOf(ed.chg.CHG_SQ) : -1;
			var cur = ed ? (fl[idx - 1] || fl[0]) : fl.filter(function(o) { return o.isNow; })[0] || fl[fl.length - 1];
			var curMonth = cur.month || 0, curAnnual = cur.annual || curMonth * 12;
			if (ed) $box.append($('<div class="alert alert-warning py-1 px-2 small">').text(ed.at + ' 「' + ed.reason + '」 줄을 고치는 중이에요. 직전 구간(' + cur.at + ' 월 ' + dpWon(curMonth) + ') 기준입니다. ').append($('<a href="#">새로 넣기로</a>').on('click', function(e) { e.preventDefault(); raiseOpen(r); })));
			var $basis = $('<select class="form-control" aria-label="기준"><option value="A">연봉</option><option value="M">월 급여</option></select>');
			var $val = $('<input class="form-control" inputmode="decimal" aria-label="올릴 값">');
			var $unit = $('<select class="form-control" aria-label="단위"><option value="P">%</option><option value="W">원</option></select>');
			$box.append($('<div class="dp-rz-step">').text('① 얼마나 올릴까요?'))
				.append($('<div class="dp-rz-line">').append($basis, '을', $val, $unit, '올리기'));
			var $quick = $('<div class="mt-2 d-flex flex-wrap" style="gap:6px">');
			[['+3%', 'P', 3], ['+5%', 'P', 5], ['+10%', 'P', 10], ['+100만', 'W', 1000000], ['+300만', 'W', 3000000]].forEach(function(q) {
				$quick.append($('<button type="button" class="btn btn-sm btn-outline-primary py-0">').text(q[0]).on('click', function() { $unit.val(q[1]); $val.val(q[2]); calc(); }));
			});
			$box.append($quick.append($('<small class="text-muted align-self-center">').text('− 를 넣으면 내림. 원은 고른 기준(연봉/월 급여)에 더할 금액')));
			var $res = $('<div class="dp-rz-card">'), $baseLine = $('<div class="mt-2 text-secondary">');
			$box.append($('<div class="dp-rz-step">').text('② 이렇게 바뀝니다'), $res, $baseLine);
			// ③ 세부
			var $at = $('<input type="date" class="form-control form-control-sm d-inline-block" style="width:auto">').val(ed ? ed.at : moment().add(1, 'month').startOf('month').format('YYYY-MM-DD'));
			var $why = $('<select class="form-control form-control-sm d-inline-block" style="width:auto">');
			['연봉 인상', '연봉 조정', '수습 종료', '기타'].concat(ed && ['연봉 인상', '연봉 조정', '수습 종료', '기타'].indexOf(ed.reason) < 0 ? [ed.reason] : []).forEach(function(v) { $why.append($('<option>').val(v).text(v)); });
			$why.val(ed ? ed.reason : '연봉 인상');
			var $memo = $('<input class="form-control form-control-sm d-inline-block" style="width:260px" maxlength="500" placeholder="예: 27년 연봉 계약서">').val(ed ? ed.chg.MEMO || '' : '');
			var src = ed || cur, inputs = {};
			var $allow = $('<div class="dp-rz-allow">');
			SAL_ALLOW.forEach(function(a, j) {
				var $i = $('<input class="form-control form-control-sm" inputmode="numeric">').attr('aria-label', a[1]).val(src.al[j] == null ? '' : String(src.al[j]));
				var $err = $('<div class="err">');
				inputs[a[0]] = $i;
				$allow.append($('<div>').append($('<label class="mb-0 small">').text(a[1]), $i, $('<small>').text(a[0] === 'FUEL_AMT' ? '운전보조와 합쳐 ' + dpWon(SAL_MAX) : '최대 ' + dpWon(SAL_MAX)), $err));
				$i.on('input change', function() { clamp(); calc(); });
			});
			var open = !cur.known;
			var $tog = $('<a href="#" class="font-weight-bold d-block px-3 py-2" style="border-top:1px solid #dee2e6">').on('click', function(e) { e.preventDefault(); open = !open; $allow.toggle(open); paintTog(); });
			function paintTog() { $tog.text((open ? '▾ ' : '▸ ') + '비과세 수당 바꾸기').append($('<small class="text-muted font-weight-normal ml-2">').text(allowSum().text || '없음')); }
			$box.append($('<div class="dp-rz-step">').text('③ 필요할 때만'))
				.append($('<div style="border:1px solid #dee2e6;border-radius:8px">')
					.append($('<div class="px-3 py-2 d-flex flex-wrap align-items-center" style="gap:14px">').append($('<span>').append('적용 ', $at), $('<span>').append('사유 ', $why), $('<span>').append('메모 ', $memo)))
					.append($tog).append($allow.toggle(open)));
			var $save = $('<button type="button" class="btn btn-primary px-4">'), $del = ed ? $('<button type="button" class="btn btn-outline-danger mr-auto">이 줄 지우기</button>') : $();
			$box.append($('<div class="d-flex mt-3">').append($del, $('<div class="ml-auto">').append($save)));
			$box.append($('<div class="small text-muted mt-1">').text('저장하면 계약이력 흐름에 새 구간이 생기고, 적용일이 든 달부터 급여 계산(기본급·수당)에 들어갑니다. 달 중간이면 그 달은 날짜로 나눠 셉니다. 마감된 달은 바뀌지 않아요.'));
			function num(v) { var s = String(v == null ? '' : v).replace(/[^0-9.\-]/g, ''); return s === '' || s === '-' ? null : Number(s); }
			function allowSum() {
				var sum = 0, parts = [], any = false;
				SAL_ALLOW.forEach(function(a) { var v = num(inputs[a[0]].val()); if (v != null) { any = true; sum += v; if (v) parts.push(a[1] + ' ' + dpWon(v)); } });
				return { sum: sum, any: any, text: parts.join(' · ') };
			}
			function clamp() {
				SAL_ALLOW.forEach(function(a) {
					var $i = inputs[a[0]], v = num($i.val()), $e = $i.siblings('.err').text('');
					if (v != null && v > SAL_MAX) { $i.val(SAL_MAX); $e.text('한도 ' + dpWon(SAL_MAX) + ' 을 넘을 수 없어 맞췄어요'); }
					if (v != null && v < 0) $i.val(0);
				});
				var d = num(inputs.DRIVE_AMT.val()) || 0, f = num(inputs.FUEL_AMT.val()) || 0;
				if (d + f > SAL_MAX) { inputs.FUEL_AMT.val(Math.max(0, SAL_MAX - d)); inputs.FUEL_AMT.siblings('.err').text('운전보조와 합쳐 ' + dpWon(SAL_MAX) + ' 까지라 맞췄어요'); }
				paintTog();
			}
			var next = null;
			function calc() {
				var v = num($val.val()), basis = $basis.val(), unit = $unit.val(), nm, na;
				if (v == null) v = 0;
				if (basis === 'A') { na = unit === 'P' ? Math.floor(curAnnual * (1 + v / 100) / 10) * 10 : curAnnual + v; nm = Math.floor(na / 12 / 10) * 10; }
				else { nm = unit === 'P' ? Math.floor(curMonth * (1 + v / 100) / 10) * 10 : curMonth + v; na = nm * 12; }
				// 새로 넣을 때는 금액이나 수당이 바뀌어야 저장(같은 값 줄이 쌓이지 않게)
				var al = allowSum(), same = !ed && nm === curMonth && SAL_ALLOW.every(function(a, j) { return (num(inputs[a[0]].val()) || 0) === (cur.al[j] || 0); });
				var ok = nm > 0 && al.sum <= nm && !same;
				next = { month: nm, annual: na, ok: ok };
				var dm = nm - curMonth, da = na - curAnnual;
				function diff(d) { return d ? $('<span class="ml-1">').addClass(d > 0 ? 'dp-up' : 'dp-dn').text((d > 0 ? '▲ ' : '▼ ') + dpWon(Math.abs(d))) : ''; }
				$res.empty().append($('<div class="box">').append($('<div class="small text-muted">').text(ed ? '직전 구간' : '지금'), $('<div>').text('연 ' + dpWon(curAnnual)), $('<div class="text-secondary">').text('월 ' + dpWon(curMonth))))
					.append($('<div style="font-size:22px;color:#0b6e8a">').text('→'))
					.append($('<div class="box new">').append($('<div class="small" style="color:#0b6e8a">').text(($at.val() || '').substring(0, 7) + ' 부터'),
						$('<div style="font-size:18px;font-weight:700">').text('연 ' + dpWon(na)).append(diff(da)), $('<div class="font-weight-bold">').text('월 ' + dpWon(nm)).append(diff(dm))));
				var oldBase = cur.base, newBase = nm - al.sum;
				$baseLine.text(al.sum > nm ? '수당 합이 월 급여보다 커요.' : (al.any ? '수당 ' + dpWon(al.sum) + ' 빼고 → ' : '수당 없음 → ') + '기본급 ' + (oldBase == null ? '' : dpWon(oldBase) + ' → ') + dpWon(newBase));
				$save.prop('disabled', !ok || !$at.val()).text((ed ? '이 줄을 ' : '') + ($basis.val() === 'A' ? '연 ' + dpWon(na) : '월 ' + dpWon(nm)) + (ed ? ' 으로 고치기' : ' 으로 ' + ($why.val() === '연봉 인상' ? '인상' : '변경')));
			}
			if (ed) { $basis.val('M'); $unit.val('W'); $val.val(String((ed.month || 0) - curMonth)); }
			$basis.add($unit).add($val).add($at).add($why).on('input change', calc);
			clamp(); calc();
			setTimeout(function() { $val.focus(); }, 50);
			$save.on('click', function() {
				calc();
				if (!next.ok) return;
				var p = { STAFF_SQ: r.STAFF_SQ, CONTRACT_SQ: c.CONTRACT_SQ, APPLY_DT: $at.val(), REASON: $why.val(), MONTH_AMT: next.month, ANNUAL_AMT: next.annual, MEMO: $memo.val(), ALLOW_YN: 'Y' };
				if (ed) { p.CHG_SQ = ed.chg.CHG_SQ; p.BONUS_NOTE = ed.chg.BONUS_NOTE || ''; }
				SAL_ALLOW.forEach(function(a) { p[a[0]] = $.trim(inputs[a[0]].val()).replace(/[^0-9]/g, ''); });
				hrPost('/admin/staff/saveContractChgData.do', p, function() { raiseDone(r, ed ? '고쳤어요.' : '저장했어요.'); });
			});
			$del.on('click', function() {
				bootbox.confirm(ed.at + ' 「' + ed.reason + '」 줄을 지울까요? 그 달부터 급여가 직전 구간 금액으로 계산됩니다.', function(ok) {
					if (ok) hrPost('/admin/staff/deleteContractChgData.do', { STAFF_SQ: r.STAFF_SQ, CONTRACT_SQ: c.CONTRACT_SQ, CHG_SQ: ed.chg.CHG_SQ }, function() { raiseDone(r, '지웠어요.'); });
				});
			});
		}).fail(function() { $box.empty().append($('<div class="text-muted">').text('계약을 읽지 못했습니다(인사카드 권한이 필요할 수 있어요).')); });
	}
	// 저장·삭제 뒤: 계약 다시 읽고 계약이력으로, 급여 다시 계산(목록 다시 읽기)
	function raiseDone(r, msg) {
		raiseEdit = null;
		ctrLoad(r.STAFF_SQ, true);
		salaryInfoBox(r);
		contractTab(r, data.all.filter(function(x) { return x.STAFF_SQ === r.STAFF_SQ; }).slice().reverse());
		$('#dTabCtrBtn').tab('show');
		if (typeof toastr !== 'undefined') toastr.success(msg);
		load();
	}

	function contractTab(r, deps) {
		ctrLoad(r.STAFF_SQ).done(function(cs) {
			salaryFlowBox(r, cs);
			var rows = ctrRows(cs, deps);
			var kinds = [], chk = {};
			rows.forEach(function(o) { if (kinds.indexOf(o.k) < 0) { kinds.push(o.k); chk[o.k] = true; } });
			$('#ctrCnt').text(rows.length);
			ctrPaint(rows, kinds, chk);
		}).fail(function() { boEmpty($('#ctrBody').empty(), '계약을 읽지 못했습니다(인사카드 권한이 필요할 수 있어요).'); });
	}
	// 계약이력 줄: 인사카드 계약 + 고객사 직접계약·업체 몫 투입 건 + 달별 단가 변경(최신 순). 탭 건수에도 쓴다
	function ctrRows(cs, deps) {
			var rows = [];
			// 계약 한 줄(금액은 지금 월 급여). 급여 변경 흐름은 위 상자에서
			cs.forEach(function(c) {
				var fl = salFlow(c), last = fl.filter(function(o) { return o.isNow; })[0] || fl[fl.length - 1], now = last ? last.month : c.MONTH_AMT;
				rows.push({ k: c.EMP_TYPE_CD || '_NONE', from: c.START_DT, to: c.END_DT, src: '계약', type: typeName(c.EMP_TYPE_CD),
					desc: [c.PROB_END_DT ? '수습 ~' + c.PROB_END_DT : '', (c.CHANGES || []).length ? '급여 변경 ' + c.CHANGES.length + '번' : '', c.BONUS_NOTE || '', c.SETTLE_YN === 'Y' ? '재입사 퇴직금 정산' : ''].filter(Boolean).join(' · '),
					amt: now == null ? null : '월 ' + dpWon(now), memo: c.MEMO || '' });
			});
			var mine = cs.map(function(c) { return c.EMP_TYPE_CD; });
			deps.forEach(function(x) {
				var direct = Number(x.CLIENT_DIRECT_AMT) > 0 || !!x.CLIENT_DIRECT_CD;
				if (direct) rows.push({ k: '_DIRECT', from: x.START_DT, to: x.END_DT, src: '투입 건', type: '고객사 직접계약 ' + (hrAllCodes('HR_CLIENT_DIRECT').filter(function(c) { return c.CD === x.CLIENT_DIRECT_CD; }).map(function(c) { return c.NM; })[0] || ''),
					desc: [x.CLIENT_NM, x.PRJ_NM].filter(Boolean).join(' · '), amt: dpWon(x.CLIENT_DIRECT_AMT), memo: '', x: x });
				if (CTR_SIDE.indexOf(x.EMP_TYPE_CD) >= 0 && mine.indexOf(x.EMP_TYPE_CD) < 0) rows.push({ k: x.EMP_TYPE_CD, from: x.START_DT, to: x.END_DT, src: '투입 건', type: typeName(x.EMP_TYPE_CD),
					desc: [x.BUY_PARTNER_NM, x.CLIENT_NM, x.PRJ_NM].filter(Boolean).join(' · '), amt: dpWon(x._BASE_COST !== undefined ? x._BASE_COST : x.COST_PRICE), memo: '', x: x });
				// 달별 단가 변경(투입현황에서 그 달부터 바꾼 단가): 변경 달 ~ 다음 변경 전 달(없으면 철수일)
				var prs = (data.prices || {})[x.DEPLOY_SQ] || [];
				prs.forEach(function(p, i) {
					var next = prs[i + 1], to = next ? moment(next.FROM_YM + '-01').subtract(1, 'day').format('YYYY-MM-DD') : x.END_DT;
					rows.push({ k: x.EMP_TYPE_CD, from: p.FROM_YM + '-01', to: to, src: '단가 변경', type: typeName(x.EMP_TYPE_CD),
						desc: [x.PRJ_NM, '매출단가 ' + dpWon(p.SALE_PRICE)].filter(Boolean).join(' · '), amt: '월 ' + dpWon(p.COST_PRICE), memo: dpYmLabel(p.FROM_YM) + '부터 계약단가 변경', x: x });
				});
			});
			// 같은 기간끼리 붙도록 끝날짜·계약 먼저로 한 번 더 정렬(그리는 쪽에서 한 묶음으로)
			rows.sort(function(a, b) { return String(b.from).localeCompare(String(a.from)) || String(b.to || '9').localeCompare(String(a.to || '9')) || (a.src === '계약' ? -1 : b.src === '계약' ? 1 : 0); });
			return rows;
	}
	function ctrPaint(rows, kinds, chk) {
			(function paint() {
				boChips('#ctrChips', kinds.map(function(k) {
					return { k: k, name: k === '_DIRECT' ? '고객사 직계약' : k === '_NONE' ? '코드 없음' : typeName(k), n: rows.filter(function(o) { return o.k === k; }).length, cls: k === '_DIRECT' ? 'dp-chip-st' : '' };
				}), chk, paint);
				var $b = $('#ctrBody').empty(), shown = rows.filter(function(o) { return chk[o.k]; });
				shown.forEach(function(o, i) {
					// 같은 기간 줄(계약 + 투입 건 등 이중 계약)은 기간 칸 하나로 묶고 배경을 같이 칠함
					var key = o.from + '|' + (o.to || ''), prevSame = i > 0 && shown[i - 1].from + '|' + (shown[i - 1].to || '') === key, n = 0;
					for (var j = i; j < shown.length && shown[j].from + '|' + (shown[j].to || '') === key; j++) n++;
					var $tr = $('<tr>').toggleClass('ctr-dup', prevSame || n > 1).toggleClass('ctr-dup-next', prevSame);
					if (!prevSame) $tr.append($('<td>').attr('rowspan', n).text(o.from + ' ~ ' + (o.to || '미정')).append(n > 1 ? $('<div class="ctr-dup-tag">').text('이중 계약 ' + n + '건') : ''));
					$tr.append($('<td>').append($('<span class="dp-st">').addClass(o.src === '계약' ? 'o' : o.src === '단가 변경' ? 'r' : 'w').text(o.src)))
						.append($('<td>').text(o.type)).append($('<td>').text(o.desc));
					if (data.canPay) $tr.append($('<td class="dp-num">').text(o.amt || '—'));
					$tr.append($('<td>').text(o.memo));
					if (o.x) $tr.addClass('dp-hist').attr('tabindex', 0).on('click', function() { openDetail(o.x); });
					$b.append($tr);
				});
				if (!shown.length) boEmpty($b, rows.length ? '고른 칩에 해당하는 계약이 없습니다.' : '계약 이력이 없습니다. 인사카드 계약에서 넣을 수 있습니다.');
			})();
	}

	// 급여이력: 연도별 월 지급·공제·실지급·회사부담·영업이익
	function payYearTab(sq, year, from) {
		var $box = $('#payHistBox').empty(), y = Number(year), min = Number(from) || y;
		var $nav = $('<div class="d-flex align-items-center mb-2" style="gap:6px">').appendTo($box);
		$nav.append($('<button type="button" class="btn btn-sm btn-outline-secondary" aria-label="이전 해">◀</button>').prop('disabled', y <= min).on('click', function() { payYearTab(sq, y - 1, from); }))
			.append($('<b>').text(y + '년')).append($('<button type="button" class="btn btn-sm btn-outline-secondary" aria-label="다음 해">▶</button>').prop('disabled', y >= Number(moment().format('YYYY'))).on('click', function() { payYearTab(sq, y + 1, from); }));
		hrPost('/admin/pay/staffYearData.do', { STAFF_SQ: sq, YEAR: String(y) }, function(res) {
			var ms = (res.result || []).slice().sort(function(a, b) { return String(b.PAY_YM).localeCompare(String(a.PAY_YM)); });
			var cols = [['PAY_YM', '월'], ['REAL_SALE', '실매출'], ['PAY_TOTAL', '지급계'], ['DED_TOTAL', '공제계'], ['NET', '실지급'], ['COMPANY', '회사부담'], ['PROFIT', '영업이익']];
			var $t = $('<table class="table table-sm cal-table mb-0" data-nofrz data-nopick>').append($('<thead>').append($('<tr>').append(cols.map(function(c) { return $('<th>').toggleClass('dp-num', c[0] !== 'PAY_YM').text(c[1]); }))));
			var $b = $('<tbody>').appendTo($t), tot = {};
			ms.forEach(function(m) {
				$b.append($('<tr>').append(cols.map(function(c) {
					if (c[0] === 'PAY_YM') return $('<td>').text(m.PAY_YM);
					tot[c[0]] = (tot[c[0]] || 0) + Number(m[c[0]] || 0);
					return $('<td class="dp-num">').toggleClass('text-danger', c[0] === 'PROFIT' && m.PROFIT < 0).text(dpWon(m[c[0]] || 0));
				})));
			});
			if (!ms.length) boEmpty($b, y + '년 급여 기록이 없습니다.');
			else $b.append($('<tr class="font-weight-bold" style="background:#f6f8fa">').append(cols.map(function(c) { return c[0] === 'PAY_YM' ? $('<td>').text('합계') : $('<td class="dp-num">').text(dpWon(tot[c[0]])); })));
			$box.append($('<div class="table-responsive">').append($t));
		});
	}

	// 투입 건 하나의 월별 단가·급여 이력 표
	function payHistory(x) {
		var title = x.STAFF_NM ? x.STAFF_NM + ' · ' : '';
		title += [x.CLIENT_NM, x.PRJ_NM].filter(Boolean).join(' · ') || '투입';
		hrPost('/admin/pay/deployHistoryData.do', { STAFF_SQ: x.STAFF_SQ, DEPLOY_SQ: x.DEPLOY_SQ }, function(res) {
			var h = res.result, months = (h.MONTHS || []).slice().reverse(), shared = months.some(function(m) { return m.SHARED; });
			var $box = $('<div>').append($('<div class="small text-muted mb-2">').text('투입 ' + x.START_DT + ' ~ ' + (x.END_DT || '미정') + ' · 현재 단가 ' + dpWon(x.SALE_PRICE) + ' / ' + dpWon(x.COST_PRICE)));
			if (!months.length) {
				$box.append('<div class="text-muted py-3">급여 기록이 없습니다. 급여관리에서 그 달을 열면 만들어집니다.</div>');
			} else {
				var cols = [['PAY_YM', '월'], ['_DAYS', '근무일'], ['SALE_PRICE', '매출단가'], ['COST_PRICE', '계약단가'], ['REAL_SALE', '실매출'], ['PAY', '지급계'], ['DED', '공제계'], ['NET', '실지급'], ['PROFIT', '영업이익']];
				var $t = $('<table class="table table-sm cal-table mb-0">').append($('<thead>').append($('<tr>').append(cols.map(function(c) { return $('<th>').toggleClass('dp-num', c[0] !== 'PAY_YM').text(c[1]); }))));
				var $b = $('<tbody>').appendTo($t);
				months.forEach(function(m, i) {
					var prev = months[i + 1], changed = prev && (prev.SALE_PRICE !== m.SALE_PRICE || prev.COST_PRICE !== m.COST_PRICE);
					$b.append($('<tr>').append(cols.map(function(c) {
						if (c[0] === 'PAY_YM') return $('<td>').text(m.PAY_YM + (m.SHARED ? ' *' : ''));
						if (c[0] === '_DAYS') return $('<td class="dp-num">').text(m.WORK_DAYS + '/' + m.TOTAL_DAYS);
						return $('<td class="dp-num">').toggleClass('font-weight-bold', c[0] === 'PROFIT').toggleClass('text-danger', c[0] === 'PROFIT' && m.PROFIT < 0)
							.toggleClass('pl-changed', changed && /PRICE/.test(c[0])).text(m[c[0]] === null || m[c[0]] === undefined ? '—' : dpWon(m[c[0]]));
					})));
				});
				$b.append($('<tr class="font-weight-bold" style="background:#f6f8fa">').append('<td>누적</td><td></td><td></td><td></td>')
					.append($('<td class="dp-num">').text(dpWon(h.SALE))).append($('<td class="dp-num">').text(dpWon(h.PAY))).append('<td></td><td></td>')
					.append($('<td class="dp-num">').toggleClass('text-danger', h.PROFIT < 0).text(dpWon(h.PROFIT))));
				$box.append($('<div class="table-responsive" style="max-height:60vh">').append($t));
				$box.append($('<div class="small text-muted mt-2">').text('굵은 단가는 전달과 달라진 달입니다.' + (shared ? ' * 표시는 같은 달에 다른 투입 건이 함께 있어 이 건의 기본만 보입니다(공제는 사람 단위).' : '')));
			}
			dpInfo(title, $box);
		});
	}

	function saveDetail() {
		var p = {};
		$('#detailForm').serializeArray().forEach(function(x) { p[x.name] = x.value; });
		delete p.STAFF_NM; // 내근직·휴직 기간은 보내지 않아 서버가 지금 값을 지킨다(내근직은 맨 위 토글, 휴직은 인사카드 휴가)
		// 퇴사일은 인사카드 칸: 바뀌었으면 인사카드에 먼저 저장(급여·상여·세무 자료가 같은 값을 씀)
		var leave = p.LEAVE_DT || '', cur = window.dpCurDetail ? String(dpCurDetail.LEAVE_DT || '').substring(0, 10) : leave;
		delete p.LEAVE_DT;
		function deploy() { hrPost('/admin/deploy/saveDeployData.do', p, function() { $('#detailModal').modal('hide'); load(); }); }
		if (leave !== cur) hrPost('/admin/staff/saveStaffFieldData.do', { STAFF_SQ: p.STAFF_SQ, FIELD: 'LEAVE_DT', VALUE: leave }, deploy);
		else deploy();
	}

	// 철수 처리: 철수일(기본 오늘)을 넣고 대기 및 철수현황 탭으로 옮겨 보여 준다. 철수일이 오늘이면 그날부터 대기로 본다
	function leaveDeploy() {
		var sq = $('#detailForm [name=DEPLOY_SQ]').val(), name = $('#detailForm [name=STAFF_NM]').val();
		bootbox.prompt({ title: name + ' 철수 처리 · 철수일', inputType: 'date', value: today.format('YYYY-MM-DD'), callback: function(v) {
			if (!v) return;
			var was = data.all.filter(function(d) { return String(d.DEPLOY_SQ) === String(sq); })[0] || {};
			if (window.BO_EDIT) BO_EDIT.note({ target: name + (was.PRJ_NM ? ' · ' + was.PRJ_NM : ''), lines: [BO_EDIT.line('철수일', was.END_DT, v)] });
			hrPost('/admin/deploy/saveFieldData.do', { DEPLOY_SQ: sq, FIELD: 'END_DT', VALUE: v }, function() {
				$('#detailModal').modal('hide');
				if (!moment(v).isAfter(today)) page = 'IDLE';
				load();
			});
		} });
	}

	// 연장: 대기 및 철수현황의 연장등록과 같은 저장(같은 건의 철수일을 늘리고, 단가는 급여 권한자가 넣었을 때만 바꿈)
	function extendDetail() {
		var sq = Number($('#detailForm [name=DEPLOY_SQ]').val()), x = data.all.filter(function(d) { return d.DEPLOY_SQ === sq; })[0];
		if (!x) return;
		if (!x.END_DT) { bootbox.alert('철수일이 미정인 건은 연장할 필요가 없습니다. 철수일 칸을 넣고 저장하세요.'); return; }
		var $end = $('<input class="form-control form-control-sm" type="date" id="extEnd">').attr('min', moment(x.END_DT).add(1, 'days').format('YYYY-MM-DD'));
		var $box = $('<div>').append($('<label class="small text-muted mb-1" for="extEnd">').text('새 철수일 (지금 ' + x.END_DT + ')')).append($end);
		var $sale, $cost;
		if (data.canPay) {
			$sale = $('<input class="form-control form-control-sm" inputmode="numeric" id="extSale">').attr('placeholder', '비우면 그대로 ' + dpWon(x.SALE_PRICE));
			$cost = $('<input class="form-control form-control-sm" inputmode="numeric" id="extCost">').attr('placeholder', '비우면 그대로 ' + dpWon(x.COST_PRICE));
			$box.append($('<label class="small text-muted mb-1 mt-2" for="extSale">').text('월 매출단가 🔒')).append($sale)
				.append($('<label class="small text-muted mb-1 mt-2" for="extCost">').text('월 계약단가 🔒')).append($cost);
		}
		var $memo = $('<input class="form-control form-control-sm" id="extMemo" placeholder="선택 · 메모 끝에 [연장 날짜]로 덧붙습니다">');
		$box.append($('<label class="small text-muted mb-1 mt-2" for="extMemo">').text('메모')).append($memo);
		function save() {
			if (!$end.val() || $end.val() <= x.END_DT) { $end.focus(); bootbox.alert('새 철수일은 지금 철수일(' + x.END_DT + ') 뒤여야 합니다.'); return; }
			hrPost('/admin/deploy/extendDeployData.do', { DEPLOY_SQ: x.DEPLOY_SQ, END_DT: $end.val(), SALE_PRICE: $sale ? $sale.val() : '', COST_PRICE: $cost ? $cost.val() : '', MEMO: $memo.val() }, function() {
				$('#dpInfo').modal('hide'); $('#detailModal').modal('hide'); load();
			});
		}
		$box.prepend($('<div class="bo-actions mb-2">').append($('<span class="mr-auto">')).append($('<button type="button" class="btn btn-sm btn-primary">연장 저장</button>').on('click', save)));
		$box.on('keydown', 'input', function(e) { if (e.key === 'Enter' && !e.originalEvent.isComposing) { e.preventDefault(); save(); } });
		$('#dpInfo').one('shown.bs.modal', function() { $end.focus(); });
		var $dlg = $('#dpInfo .modal-dialog').css('max-width', '420px');
		$('#dpInfo').one('hidden.bs.modal', function() { $dlg.css('max-width', ''); });
		dpInfo(x.STAFF_NM + ' · 연장', $box);
	}

	// ── 휴직 ──

	// 내근직 토글: 사람 기준. 오늘 진행 중인 그 사람 투입 건을 모두 같이 바꾼다(진행 중인 건이 없으면 열어 본 건). 지난 건은 그대로
	$(document).on('change', '#dOffice', function() {
		var sq = Number($('#detailForm [name=STAFF_SQ]').val()), cur = Number($('#detailForm [name=DEPLOY_SQ]').val()), on = this.checked ? 'Y' : 'N';
		var targets = depsOf(sq).filter(isActive);
		if (!targets.length) targets = data.all.filter(function(x) { return x.DEPLOY_SQ === cur; });
		targets = targets.filter(function(x) { return (x.OFFICE_YN === 'Y' ? 'Y' : 'N') !== on; });
		(function next(i) {
			if (i >= targets.length) return load(function() { var x = data.all.filter(function(d) { return d.DEPLOY_SQ === cur; })[0]; if (x) openDetail(x); });
			hrPost('/admin/deploy/saveFieldData.do', { DEPLOY_SQ: targets[i].DEPLOY_SQ, FIELD: 'OFFICE_YN', VALUE: on }, function() { next(i + 1); });
		})(0);
	});

	function renderRest(list) {
		var $t = $('<table class="table table-sm cal-table mb-0">').append('<thead><tr><th>성명</th><th>형태</th><th>직급·소속</th><th>휴직 기간</th><th>복귀</th><th>프로젝트</th><th>근속</th><th>프로젝트 이력</th></tr></thead>');
		var $b = $('<tbody>').appendTo($t);
		if (!list.length) boEmpty($b, '휴직 중인 사람이 없습니다. 인사카드 휴가 탭에서 출산휴가·육아휴직·무급휴직을 등록하면 여기에 보입니다.');
		list.forEach(function(it) {
			var s = it.s, x = it.x, back = x.REST_TO_DT ? moment(x.REST_TO_DT).add(1, 'days') : null;
			var left = back ? back.diff(today, 'days') : null, plan = moment(x.REST_FROM_DT).isAfter(today);
			$b.append($('<tr>').toggleClass('dp-secret', !!s.SECRET)
				.append($('<td>').append(s.SECRET ? $('<span title="시크릿">').text('🔒 ') : '').append(x.DEPLOY_SQ ? $('<button type="button" class="dp-name">').text(s.STAFF_NM).on('click', function() { openDetail(x); }) : $('<span class="font-weight-bold">').text(s.STAFF_NM)))
				.append($('<td>').text(typeLabel(x))).append($('<td>').text([s.POSITION_NM, s.DEPT_NM || s.ORG_NM].filter(Boolean).join(' · ')))
				.append($('<td>').text((x.REST_NM ? x.REST_NM + ' · ' : '') + x.REST_FROM_DT + ' ~ ' + (x.REST_TO_DT || '미정')).append(plan ? $('<span class="dp-pill rent ml-1">').text('예정') : ''))
				.append($('<td>').append($('<span class="dp-pill">').addClass(left !== null && left <= 14 ? 'warn' : '').text(back ? back.format('YYYY-MM-DD') + ' (D-' + left + ')' : '미정')))
				.append($('<td>').text([x.CLIENT_NM, x.PRJ_NM].filter(Boolean).join(' '))).append($('<td>').text(tenure(s.JOIN_DT))).append($('<td>').append(prjBtn(s.STAFF_SQ, s.STAFF_NM))).append(payCells(s.STAFF_SQ)));
		});
		$('#altView').empty().append(withPay($t));
	}

	// ── 내근직 ──

	function renderOffice(list) {
		var $t = $('<table class="table table-sm cal-table mb-0">').append('<thead><tr><th>성명</th><th>형태</th><th>직급·소속</th><th>업무</th><th>근무지역</th><th>시작일</th><th>근속</th><th>프로젝트 이력</th></tr></thead>');
		var $b = $('<tbody>').appendTo($t);
		if (!list.length) boEmpty($b, '내근직이 없습니다. 투입 상세 팝업에서 내근직을 켜면 여기에만 보입니다.');
		list.forEach(function(it) {
			var s = it.s, x = it.x;
			$b.append($('<tr>').toggleClass('dp-secret', !!s.SECRET)
				.append($('<td>').append(s.SECRET ? $('<span title="시크릿">').text('🔒 ') : '').append($('<button type="button" class="dp-name">').text(s.STAFF_NM).on('click', function() { openDetail(x); })))
				.append($('<td>').text(typeLabel(x))).append($('<td>').text([s.POSITION_NM, s.DEPT_NM || s.ORG_NM].filter(Boolean).join(' · ')))
				.append($('<td>').text([x.CLIENT_NM, x.PRJ_NM].filter(Boolean).join(' '))).append($('<td>').text(x.WORK_AREA || ''))
				.append($('<td>').text(x.START_DT || '')).append($('<td>').text(tenure(s.JOIN_DT))).append($('<td>').append(prjBtn(s.STAFF_SQ, s.STAFF_NM))).append(payCells(s.STAFF_SQ)));
		});
		$('#altView').empty().append(withPay($t));
	}

	// 내근직·휴직 표에도 같은 급여 칸 묶음(머리글)
	function withPay($t) { $t.find('thead tr').first().append(payHeads()); return $t; }

	function deleteDetail() {
		var dep = Number($('#detailForm [name=DEPLOY_SQ]').val()), sq = Number($('#detailForm [name=STAFF_SQ]').val()), s = data.staff.filter(function(x) { return x.STAFF_SQ === sq; })[0];
		// 이 건을 지우면 진행·예정 투입이 없는 재직자는 직원 상태도 여기서 고른다(피드백 77)
		var rest = data.all.some(function(x) { return x.STAFF_SQ === sq && x.DEPLOY_SQ !== dep && !x.PSEUDO && (!x.END_DT || !moment(x.END_DT).isBefore(today)); });
		var ask = data.canStaff && s && s.STATUS_CD === 'WORK' && !rest;
		var $to = $('<select class="form-control form-control-sm" id="delStaffTo"><option value="">그대로 재직</option><option value="WAIT">대기로</option><option value="LEFT">퇴사로</option></select>');
		var $day = $('<input type="date" class="form-control form-control-sm" id="delLeaveDt">').val(today.format('YYYY-MM-DD'));
		var $dayBox = $('<div class="mt-2" hidden>').append('<label class="small text-muted mb-1" for="delLeaveDt">퇴사일</label>', $day);
		$to.on('change', function() { $dayBox.prop('hidden', $to.val() !== 'LEFT'); });
		var $msg = $('<div>').append($('<div>').text('이 투입 건을 삭제할까요? 마감 전 달의 급여에서도 빠집니다.'));
		if (ask) $msg.append($('<div class="mt-3 p-2 border rounded">').append($('<div class="small mb-2">').text('삭제하면 ' + s.STAFF_NM + ' 님은 진행 중이거나 예정인 투입이 없어요.'), '<label class="small text-muted mb-1" for="delStaffTo">직원 상태</label>', $to, $dayBox));
		bootbox.confirm({ message: $msg, callback: function(ok) {
			if (!ok) return;
			var to = ask ? $to.val() : '';
			if (to === 'LEFT' && !$day.val()) { $day.focus(); return false; }
			var done = function(res) { $('#detailModal').modal('hide'); load(); if (res && res.result) bootbox.alert($('<div>').text(res.result).html().replace(/\n/g, '<br>')); }; // 실패(이미 지워진 건)여도 닫고 새로 읽는다
			hrPost('/admin/deploy/deleteDeployData.do', { DEPLOY_SQ: dep, STAFF_TO: to, LEAVE_DT: to === 'LEFT' ? $day.val() : '' }, done, done);
		} });
	}

	function nextDeploy() {
		var sq = Number($('#detailForm [name=STAFF_SQ]').val()), s = data.staff.filter(function(x) { return x.STAFF_SQ === sq; })[0];
		$('#detailModal').modal('hide');
		if (view !== 'table') $('[data-view=table]').click();
		addRow(true, { STAFF_LABEL: s ? staffLabel(s) : '', EMP_TYPE_CD: $('#detailForm [name=EMP_TYPE_CD]').val(), GRADE_CD: $('#detailForm [name=GRADE_CD]').val() });
	}

	function regionCell(addr) { return $('<td>').text(area(addr)); }
	function wantCell(s) { return $('<td class="dp-want">').text(s.WISH_LOC || ''); }

	// 예정·다음 투입을 한 줄로
	function childRow(label, x, span, badge) {
		var bits = [['형태', typeName(x.EMP_TYPE_CD)], ['매출처', x.SALE_PARTNER_NM], ['근무지역', x.WORK_AREA], ['기간', x.START_DT + ' ~ ' + (x.END_DT || '미정')], ['등급', x.GRADE_CD]];
		var $td = $('<td>').attr('colspan', span - 1).append($('<span class="dp-pill rent">').text(badge)).append(' ')
			.append($('<b>').text([x.CLIENT_NM, x.PRJ_NM].filter(Boolean).join(' · ') || '투입'));
		bits.forEach(function(b) { if (b[1]) $td.append($('<span class="dp-mute">').text(' · ' + b[0] + ' ')).append(document.createTextNode(b[1])); });
		return $('<tr class="dp-child">').append($('<td>').text(label)).append($td);
	}

	// 그 줄 아래 투입 등록 입력 줄. 마지막 투입 값으로 미리 채운다
	function regForm($after, s, last, span, startDt) {
		$after.nextAll('tr.dp-form').first().filter(function() { return $(this).data('for') === s.STAFF_SQ; }).remove();
		last = last || {};
		var f = {
			EMP_TYPE_CD: hrControl({ code: 'HR_EMP_TYPE' }, last.EMP_TYPE_CD).attr('aria-label', '형태'),
			SALE_PARTNER_SQ: hrControl(partnerOptions('SALE_YN'), last.SALE_PARTNER_SQ ? String(last.SALE_PARTNER_SQ) : '').attr('aria-label', '매출처'),
			BUY_PARTNER_SQ: hrControl(partnerOptions('BUY_YN'), last.BUY_PARTNER_SQ ? String(last.BUY_PARTNER_SQ) : '').attr('aria-label', '매입처'),
			CLIENT_NM: $('<input class="form-control" placeholder="고객사" aria-label="고객사">'),
			PRJ_NM: $('<input class="form-control" placeholder="프로젝트" aria-label="프로젝트">'),
			WORK_AREA: $('<input class="form-control" placeholder="근무지역" aria-label="근무지역">'),
			GRADE_CD: hrControl({ code: 'HR_DEPLOY_GRADE' }, last.GRADE_CD).attr('aria-label', '등급'),
			START_DT: $('<input class="form-control" type="date" aria-label="투입일">').val(startDt || ''),
			END_DT: $('<input class="form-control" type="date" aria-label="철수일">')
		};
		if (data.canPay) {
			f.SALE_PRICE = $('<input class="form-control" inputmode="numeric" placeholder="매출단가" aria-label="매출단가">');
			f.COST_PRICE = $('<input class="form-control" inputmode="numeric" placeholder="계약단가" aria-label="계약단가">');
		}
		var $td = $('<td>').attr('colspan', span).append($('<b class="mr-2">').text(s.STAFF_NM + ' 투입 등록'));
		$.each(f, function(k, $c) { $td.append($c.addClass('form-control')); });
		var $tr = $('<tr class="dp-form">').data('for', s.STAFF_SQ).append($td);
		function save() {
			var p = { STAFF_SQ: s.STAFF_SQ };
			$.each(f, function(k, $c) { p[k] = $c.val(); });
			if (!p.EMP_TYPE_CD) { f.EMP_TYPE_CD.focus(); return; }
			if (!p.START_DT) { f.START_DT.focus(); return; }
			hrPost('/admin/deploy/saveDeployData.do', p, function() { load(); });
		}
		$td.append($('<button type="button" class="btn btn-sm btn-primary ml-1">저장</button>').on('click', save))
			.append($('<button type="button" class="btn btn-sm btn-outline-secondary ml-1">취소</button>').on('click', function() { $tr.remove(); }));
		$tr.on('keydown', function(e) { if (e.key === 'Escape') $tr.remove(); else if (e.key === 'Enter' && e.target.tagName !== 'BUTTON') { e.preventDefault(); save(); } });
		$after.after($tr);
		f.EMP_TYPE_CD.focus();
	}

	// ── 대기 및 철수현황(피드백 84): 철수 임박 + 대기, 한 사람 한 줄 ──

	// 철수 임박이 위, 대기가 아래. xs = 끝나는(끝난) 투입 건들(철수일 순), next = 이미 등록된 다음 투입
	function leavingList(idle) {
		var by = {}, out = [];
		endingList().forEach(function(o) {
			var sq = o.x.STAFF_SQ;
			if (o.x.STATUS_CD === 'LEFT') return;
			if (by[sq]) { by[sq].xs.push(o.x); by[sq].next = o.next; return; }
			out.push(by[sq] = { s: staffOf(sq), kind: 'END', xs: [o.x], next: o.next });
		});
		return out.concat(idle.filter(function(o) { return !by[o.s.STAFF_SQ]; }).map(function(o) {
			return { s: o.s, kind: o.kind, xs: o.past ? depsOf(o.s.STAFF_SQ).filter(function(x) { return x.END_DT === o.past.END_DT; }) : [], next: o.future, days: o.days };
		}));
	}
	// 이번 재직 기간의 인사카드 퇴사일. 재입사 전 퇴사일이나 그 뒤에 새로 투입된 옛 퇴사일은 뺀다
	function cardLeave(it) {
		var s = it.s, d = String(s.CARD_LEAVE_DT || '').substring(0, 10);
		return d && d >= String(('_J0' in s ? s._J0 : s.JOIN_DT) || '') && (d >= today.format('YYYY-MM-DD') || !it.xs.concat(it.next || []).some(function(x) { return x.START_DT > d; })) ? d : '';
	}

	function renderLeaving(list) {
		var thisM = moment().format('YYYY-MM'), now = today.format('YYYY-MM-DD');
		var $t = $('<table class="table table-sm cal-table mb-0">').append('<thead><tr><th>성명</th><th>형태</th><th>거주지역</th><th>근무지역</th><th>희망지역</th><th>고객사 · 프로젝트</th><th>철수일</th><th>남은 기간</th><th>프로젝트 이력</th><th><span class="sr-only">작업</span></th></tr></thead>');
		var $b = $('<tbody>').appendTo($t);
		if (!list.length) boEmpty($b, '대기 중이거나 이번 달·다음 달에 철수하는 사람이 없습니다.');
		list.forEach(function(it) {
			var s = it.s, x = it.xs[0], last = it.xs[it.xs.length - 1], info = x || it.next || {}, end = it.kind === 'END', leave = cardLeave(it);
			var types = (it.xs.length ? it.xs : [info]).map(function(o) { return typeName(o.EMP_TYPE_CD); }).filter(function(v, i, a) { return v && a.indexOf(v) === i; });
			var days = end ? moment(x.END_DT).diff(today, 'days') : it.kind === 'FUTURE' ? moment(it.next.START_DT).diff(today, 'days') : it.days;
			var $tr = $('<tr>').toggleClass('dp-secret', !!s.SECRET)
				.append($('<td>').append($('<button type="button" class="dp-name">').text(s.STAFF_NM).on('click', function() {
					var d = it.kind === 'FUTURE' ? it.next : x;
					if (d) openDetail(d); else if (typeof boStaffPop === 'function') boStaffPop(s.STAFF_SQ, function() { load(); }); // 투입 건이 없는 사람은 인사카드 팝업
				})).append(leave && leave >= now ? $('<span class="dp-pill bad ml-1">').text('퇴사 예정 ' + leave) : ''))
				.append($('<td>').text(types.join(' · '))).append(regionCell(s.ADDR))
				.append($('<td>').text(info.WORK_AREA || '').append(farFrom(s.ADDR, info.WORK_AREA) ? $('<span class="dp-far">원거리</span>') : ''))
				.append(wantCell(s)).append($('<td>').text([info.CLIENT_NM, info.PRJ_NM].filter(Boolean).join(' · ')))
				.append($('<td>').text(x ? x.END_DT : '').append(!end ? '' : x.END_DT.substring(0, 7) === thisM ? ' <span class="dp-pill bad">이번 달</span>' : ' <span class="dp-pill warn">다음 달</span>'))
				.append($('<td>').append($('<span class="dp-pill">').addClass(it.kind === 'FUTURE' ? 'rent' : (end ? days <= 14 : days > 14) ? 'bad' : 'warn')
					.text(end ? 'D-' + days : it.kind === 'FUTURE' ? days + '일 뒤 투입' : '대기 ' + days + '일')))
				.append($('<td>').append(prjBtn(s.STAFF_SQ, s.STAFF_NM)));
			var $act = $('<td class="text-nowrap dp-lvact">');
			if (data.canStaff) $act.append($('<button type="button" class="btn btn-sm mr-1">').addClass(leave && leave < now ? 'btn-danger' : 'btn-outline-danger').text(leave && leave < now ? '퇴사 확정' : '퇴사처리').on('click', function() { leaveStaff(it, leave); }));
			$act.append($('<button type="button" class="btn btn-sm btn-outline-secondary mr-1">연장등록</button>').prop('disabled', !x).attr('title', x ? null : '연장할 투입 건이 없어요').on('click', function() {
				$tr.nextUntil(':not(.dp-form)').remove();
				it.xs.reduce(extendForm, $tr); // 계약이 둘이면 건마다 한 줄
			}));
			$act.append(it.next ? $('<button type="button" class="btn btn-sm btn-outline-secondary">다음투입수정</button>').on('click', function() { openDetail(it.next); })
				: $('<button type="button" class="btn btn-sm btn-primary">다음투입등록</button>').on('click', function() { regForm($tr, s, last, 10, end ? moment(last.END_DT).add(1, 'days').format('YYYY-MM-DD') : ''); }));
			$b.append($tr.append($act));
			if (it.next) $b.append(childRow(end ? '└ 다음 투입' : '└ 투입 예정', it.next, 10, end ? moment(it.next.START_DT).format('M/D') + ' 시작 · 공백 ' + Math.max(0, moment(it.next.START_DT).diff(moment(last.END_DT), 'days') - 1) + '일' : 'D-' + days));
		});
		$('#altView').empty().append($t);
	}

	// 퇴사처리: 인사카드 퇴사일을 저장하고, 그날이 지났으면 퇴사로 옮긴다. 아직이면 날짜만(「퇴사 예정」)
	function leaveStaff(it, leave) {
		var s = it.s, now = today.format('YYYY-MM-DD'), last = it.xs[it.xs.length - 1];
		function open(eqp) {
			var $day = $('<input type="date" class="form-control form-control-sm" id="leaveDay">').val(leave || (last ? last.END_DT : now)), $note = $('<div class="small mt-2" style="white-space:pre-line">');
			function paint() {
				var v = $day.val(), after = v ? depsOf(s.STAFF_SQ).filter(function(x) { return !x.END_DT || x.END_DT > v; }).length : 0;
				$note.text([v >= now ? '퇴사일이 아직 지나지 않아 날짜만 저장하고 「퇴사 예정」으로 보여요. 그날이 지나면 「퇴사 확정」을 눌러 마무리해 주세요.' : '인사카드에 퇴사일을 저장하고 직원관리에서 퇴사로 옮겨요.',
					!eqp ? '⚠ 보유 장비를 확인하지 못했어요. 직원관리에서 확인해 주세요.' : eqp.length ? '⚠ 반납하지 않은 장비가 ' + eqp.length + '대 있어요.' : '',
					after ? '⚠ 퇴사일 뒤까지 잡힌 투입이 ' + after + '건 있어요. 철수일은 따로 고쳐 주세요.' : ''].filter(Boolean).join('\n'));
			}
			$day.on('change', paint);
			paint();
			bootbox.confirm({ title: $('<div>').text(s.STAFF_NM + ' · 퇴사처리').html(), message: $('<div>').append('<label class="small text-muted mb-1" for="leaveDay">퇴사일</label>', $day, $note),
				buttons: { cancel: { label: '취소', className: 'btn-sm btn-outline-secondary' }, confirm: { label: '퇴사 확정', className: 'btn-sm btn-primary' } }, callback: function(ok) {
					if (!ok) return;
					var v = $day.val();
					if (!v) { $day.focus(); return false; }
					if (window.BO_EDIT) BO_EDIT.note({ target: s.STAFF_NM, lines: [BO_EDIT.line('퇴사일', leave, v)] });
					hrPost('/admin/staff/saveStaffFieldData.do', { STAFF_SQ: s.STAFF_SQ, FIELD: 'LEAVE_DT', VALUE: v }, function() {
						if (v >= now) return load();
						hrPost('/admin/staff/saveStaffFieldData.do', { STAFF_SQ: s.STAFF_SQ, FIELD: 'STATUS_CD', VALUE: 'LEFT' }, function() { load(); }, function() { load(); });
					});
				} });
		}
		hrPost('/admin/equipment/staffEquipmentData.do', { STAFF_SQ: s.STAFF_SQ }, function(res) { open(res.result || []); }, function() { open(null); });
	}

	// 투입 예정 탭: 오늘 기준 다음 달에 시작하는 투입 건 모두(지금 진행 중인 사람의 다음 투입 포함)
	function futureList() {
		var nf = moment().add(1, 'month').startOf('month'), nl = nf.clone().endOf('month');
		return data.all.filter(function(x) { return showSecret(x) && !moment(x.START_DT).isBefore(nf) && !moment(x.START_DT).isAfter(nl); })
			.sort(function(a, b) { return secretFirst(a, b) || a.START_DT.localeCompare(b.START_DT) || String(a.STAFF_NM).localeCompare(String(b.STAFF_NM), 'ko'); });
	}
	var futKw = '';
	function renderFuture(list) {
		var cp = data.canPay, $kw = $('<input type="search" class="form-control form-control-sm mb-2" style="width:220px" placeholder="성명·프로젝트·고객사·매출처" aria-label="투입 예정 검색">').val(futKw);
		var $t = $('<table class="table table-sm cal-table mb-0">').append('<thead><tr><th>성명</th><th>형태</th><th>매출처</th><th>고객사 · 프로젝트</th><th>근무지역</th><th>투입일</th><th>철수일</th>' + (cp ? '<th class="dp-num">매출단가 🔒</th><th class="dp-num">계약단가 🔒</th>' : '') + '<th>지금</th></tr></thead>');
		var $b = $('<tbody>').appendTo($t);
		if (!list.length) boEmpty($b, moment().add(1, 'month').format('YYYY년 M월') + '에 시작하는 투입이 없습니다.');
		list.forEach(function(x) {
			var now = depsOf(x.STAFF_SQ).filter(isActive)[0], s = staffOf(x.STAFF_SQ);
			$b.append($('<tr>').toggleClass('dp-secret', !!x.SECRET).attr('data-q', [x.STAFF_NM, x.CLIENT_NM, x.PRJ_NM, x.SALE_PARTNER_NM, x.WORK_AREA].join(' ').toLowerCase())
				.append($('<td>').append($('<button type="button" class="dp-name">').text(x.STAFF_NM).on('click', function() { openDetail(x); })))
				.append($('<td>').text(typeName(x.EMP_TYPE_CD))).append($('<td>').text(x.SALE_PARTNER_NM || ''))
				.append($('<td>').text([x.CLIENT_NM, x.PRJ_NM].filter(Boolean).join(' · '))).append($('<td>').text(x.WORK_AREA || ''))
				.append($('<td>').text(x.START_DT).append(' <span class="dp-pill">D-' + Math.max(0, moment(x.START_DT).diff(today, 'days')) + '</span>'))
				.append($('<td>').text(x.END_DT || '미정'))
				.append(cp ? [$('<td class="dp-num">').text(dpWon(Number(x.SALE_PRICE || 0) - Number(x.CLIENT_DIRECT_AMT || 0))), $('<td class="dp-num">').text(x.COST_PRICE ? dpWon(x.COST_PRICE) : '미정')] : [])
				.append($('<td>').text(now ? '진행 중 · ' + (now.PRJ_NM || '') : s.STATUS_CD === 'WAIT' ? '입사 예정' : '대기')));
		});
		function filter() { var q = $.trim($kw.val()).toLowerCase(); futKw = $kw.val(); $b.children('tr[data-q]').each(function() { this.hidden = !!q && this.getAttribute('data-q').indexOf(q) < 0; }); }
		$kw.on('input', filter);
		$('#altView').empty().append($kw).append($t);
		filter();
	}

	function extendForm($after, x) {
		var $end = $('<input class="form-control" type="date" aria-label="새 철수일">').attr('min', x.END_DT);
		var $memo = $('<input class="form-control" placeholder="메모(선택)" aria-label="연장 메모" style="min-width:220px">');
		var $td = $('<td colspan="10">').append($('<b class="mr-2">').text(x.STAFF_NM + ' 연장')).append($('<span class="dp-mute">').text('철수일 ' + x.END_DT + ' → ')).append($end);
		var $sale, $cost;
		if (data.canPay) {
			$sale = $('<input class="form-control" inputmode="numeric" aria-label="연장 매출단가">').attr('placeholder', '매출단가 ' + dpWon(x.SALE_PRICE));
			$cost = $('<input class="form-control" inputmode="numeric" aria-label="연장 계약단가">').attr('placeholder', '계약단가 ' + dpWon(x.COST_PRICE));
			$td.append($sale).append($cost);
		}
		$td.append($memo);
		$memo.on('keydown', function(e) { if (e.key === 'Enter' && !e.originalEvent.isComposing) { e.preventDefault(); save(); } });
		var $tr = $('<tr class="dp-form">');
		function save() {
			if (!$end.val() || $end.val() <= x.END_DT) { $end.focus(); bootbox.alert('새 철수일은 지금 철수일(' + x.END_DT + ') 뒤여야 합니다.'); return; }
			hrPost('/admin/deploy/extendDeployData.do', { DEPLOY_SQ: x.DEPLOY_SQ, END_DT: $end.val(), SALE_PRICE: $sale ? $sale.val() : '', COST_PRICE: $cost ? $cost.val() : '', MEMO: $memo.val() }, function() { load(); });
		}
		$td.append($('<button type="button" class="btn btn-sm btn-primary ml-1">연장 저장</button>').on('click', save))
			.append($('<button type="button" class="btn btn-sm btn-outline-secondary ml-1">취소</button>').on('click', function() { $tr.remove(); }))
			.append($('<span class="dp-mute small ml-2">').text('다음 달 이후로 연장하면 투입 현황으로 옮겨집니다'));
		$tr.append($td).on('keydown', function(e) { if (e.key === 'Escape') $tr.remove(); else if (e.key === 'Enter' && e.target.tagName !== 'BUTTON') { e.preventDefault(); save(); } });
		$after.after($tr);
		$end.focus();
		return $tr;
	}

	// ── 프로젝트 이력: 📂 숫자, 마우스 올리면 많이 쓴 기술 미리보기, 클릭하면 팝업 ──

	var SKILL_COLS = [['LANG_NM', '언어'], ['FRAMEWORK_NM', 'FRAMEWORK'], ['DBMS_NM', 'DBMS'], ['IND_NM', '산업']];
	var ENV_COLS = [['IND_NM', '산업'], ['APP_NM', '응용'], ['MACHINE_NM', '기종'], ['OS_NM', 'O.S'], ['LANG_NM', '언어'], ['DBMS_NM', 'DBMS'], ['TOOL_NM', 'TOOL'], ['FRAMEWORK_NM', 'FRAMEWORK'], ['ETC_NM', '기타']];

	// 같은 고객사·프로젝트에서 기간이 겹치거나 바로 이어지는 투입 건(정규+외부 계약, 수습→정규)은 한 프로젝트로 묶는다. s·e 는 시작·종료 칸 이름
	function mergeDeps(list, s, e) {
		var out = [];
		list.slice().sort(function(a, b) { return String(a[s]).localeCompare(String(b[s])); }).forEach(function(x) {
			var key = (x.CLIENT_NM || '') + '|' + (x.PRJ_NM || '');
			var g = out.filter(function(o) { return o._key === key && (!o[e] || !moment(x[s]).isAfter(moment(o[e]).add(1, 'days'))); })[0];
			if (!g) { out.push($.extend({ _key: key, TYPES: [x.EMP_TYPE_CD] }, x)); return; }
			if (g.TYPES.indexOf(x.EMP_TYPE_CD) < 0) g.TYPES.push(x.EMP_TYPE_CD);
			g[e] = !g[e] || !x[e] ? null : x[e] > g[e] ? x[e] : g[e];
		});
		return out;
	}
	// 수습은 정규로 보고 겹치는 형태 이름은 한 번만
	function typesText(types) { return types.map(function(t) { return typeName(t === 'PROBATION' ? 'REGULAR' : t); }).filter(function(v, i, a) { return a.indexOf(v) === i; }).join('·'); }
	function prjCount(sq) { return Number(staffOf(sq).PRJ_CNT || 0) + mergeDeps(depsOf(sq), 'START_DT', 'END_DT').length; }
	// 서버가 직접 입력한 이력과 사내 투입을 합쳐 최근순으로 준다(직원관리 수행이력 탭과 같은 내용)
	function prjLoad(sq) {
		if (!prjCache[sq]) prjCache[sq] = $.post('/admin/deploy/projectHistoryData.do', { STAFF_SQ: sq }).then(function(res) { return res.result || []; });
		return prjCache[sq];
	}
	function tokens(v) { return String(v || '').split(/[,/·\n]+/).map(function(t) { return $.trim(t); }).filter(Boolean); }
	// 칸마다 기술별 프로젝트 수
	function skillCount(items, col) {
		var c = {};
		items.forEach(function(it) { tokens(it[col]).filter(function(t, i, a) { return a.indexOf(t) === i; }).forEach(function(t) { c[t] = (c[t] || 0) + 1; }); });
		return Object.keys(c).sort(function(a, b) { return c[b] - c[a]; }).map(function(k) { return [k, c[k]]; });
	}
	function ymDot(v) { return v ? String(v).substring(0, 7).replace('-', '.') : ''; }
	function career(items) { var c = scCareer(items); return c ? '경력 ' + c : ''; }

	function prjBtn(sq, name) {
		var n = prjCount(sq), $b = $('<button type="button" class="dp-prj">').toggleClass('zero', !n).attr('aria-label', name + ' 프로젝트 이력 ' + n + '건').text('📂 ' + n);
		if (!n) return $b.prop('disabled', true);
		$b.on('click', function(e) { e.stopPropagation(); dpHide(); prjPopup(sq, name); });
		dpHover($b, $b, function() {
			return prjLoad(sq).then(function(items) {
				var rows = SKILL_COLS.map(function(c) {
					var top = skillCount(items, c[0]).slice(0, 3);
					return top.length ? '<div class="prj-pv"><span class="k">' + c[1] + '</span>' + top.map(function(t) { return '<span class="prj-sk">' + dpEsc(t[0]) + ' <em>' + t[1] + '</em></span>'; }).join('') + '</div>' : '';
				}).join('');
				var recent = items[0];
				return '<div class="dp-card sm"><div class="dp-card-top">많이 쓴 기술<span>프로젝트 ' + items.length + '건 · ' + dpEsc(career(items)) + '</span></div>'
					+ (rows || '<div class="dp-sec"><div><span class="dp-mute">수행이력에 입력된 기술이 없습니다</span></div></div>')
					+ (recent ? '<div class="dp-sec"><div><span class="dp-mute">최근 ' + dpEsc([recent.CLIENT_NM, recent.PRJ_NM].filter(Boolean).join(' ')) + ' (' + ymDot(recent.START_YM) + '~' + (ymDot(recent.END_YM) || '진행중') + ') · 클릭하면 전체</span></div></div>' : '') + '</div>';
			});
		});
		return $b;
	}

	// 왼쪽 요약(기술·환경), 오른쪽 이력 목록. 좁은 화면이면 위아래로 쌓는다(팝업·투입 상세 탭 공통)
	function prjView(sq, items) {
		// 왼쪽 요약 너비·접힘은 이 브라우저에 기억(가운데 막대를 끌어 조절, ◀ 로 접기)
		var w = 340, off = false;
		try { w = Math.max(200, Math.min(900, +localStorage.getItem('dpPrjSide') || 340)); off = localStorage.getItem('dpPrjSideOff') === '1'; } catch (e) {}
		var $box = $('<div class="prj-wrap">');
		var $l = $('<div class="prj-side">').css({ flex: '0 0 ' + w + 'px', maxWidth: '100%', minWidth: 0 }).appendTo($box);
		var $sp = $('<div class="prj-split" role="separator" aria-orientation="vertical" title="끌어서 왼쪽·오른쪽 너비 조절">').appendTo($box);
		var $r = $('<div class="prj-main" style="flex:1 1 480px;min-width:0;overflow-x:auto">').appendTo($box);
		var $tog = $('<button type="button" class="prj-tog">');
		function paintOff() { $l.toggle(!off); $sp.toggle(!off); $tog.text(off ? '▶ 요약 펴기' : '◀ 요약 접기').attr('aria-expanded', !off); }
		$tog.on('click', function() { off = !off; try { localStorage.setItem('dpPrjSideOff', off ? '1' : '0'); } catch (e) {} paintOff(); });
		$sp.on('mousedown', function(e) {
			e.preventDefault();
			var x0 = e.clientX, w0 = $l.outerWidth(), max = Math.max(260, $box.width() * 0.7);
			$sp.addClass('on');
			$(document).on('mousemove.prjsp', function(ev) { w = Math.round(Math.max(200, Math.min(max, w0 + ev.clientX - x0))); $l.css('flex-basis', w + 'px'); })
				.on('mouseup.prjsp', function() { $(document).off('.prjsp'); $sp.removeClass('on'); try { localStorage.setItem('dpPrjSide', w); } catch (x) {} });
		});
		if (items.length) { scStack($l, items); $r.append($tog); paintOff(); } else { $l.remove(); $sp.remove(); }
		scTable($r, items, { empty: '프로젝트 이력이 없습니다. 직원관리 인사카드의 수행이력 탭에서 입력할 수 있습니다.' });
		$r.append($('<div class="small mt-2">').append($('<a target="_blank" rel="noopener">').attr('href', '/admin/staff/openStaffList.do?STAFF_SQ=' + sq).text('인사카드에서 수행이력 고치기')));
		return $box;
	}
	function prjPopup(sq, name) {
		prjLoad(sq).then(function(items) {
			var $box = prjView(sq, items);
			$('#dpInfo .modal-dialog').addClass('prj-wide');
			$('#dpInfo').one('hidden.bs.modal', function() { $(this).find('.modal-dialog').removeClass('prj-wide'); });
			dpInfo(name + ' · 프로젝트 이력 ' + items.length + '건' + (career(items) ? ' · ' + career(items) : ''), $box);
		});
	}
	// ── 타임라인: 지난 5달 ~ 앞으로 6달 ──

	function renderTimeline(list) {
		var start = moment().startOf('month').subtract(5, 'months'), end = start.clone().add(12, 'months'), span = end.diff(start, 'days');
		function pct(d) { return Math.max(0, Math.min(100, d.diff(start, 'days') / span * 100)); }
		var $g = $('<div class="dp-gantt">'), $head = $('<div class="dp-g-head">');
		for (var i = 0; i < 12; i++) {
			var m = start.clone().add(i, 'months');
			$head.append($('<span>').toggleClass('now', m.isSame(today, 'month')).text((m.month() === 0 || i === 0 ? m.format('YY.') : '') + (m.month() + 1) + '월'));
		}
		$g.append($('<div class="dp-g-row">').append('<div class="dp-g-who dp-mute">성명</div>').append($head));
		var seen = {};
		list.forEach(function(r) {
			if (seen[r.STAFF_SQ]) return;
			seen[r.STAFF_SQ] = 1;
			var $track = $('<div class="dp-g-track">').append($('<i class="dp-today">').css('left', pct(today) + '%'));
			data.all.filter(function(x) { return x.STAFF_SQ === r.STAFF_SQ; }).forEach(function(x) {
				var s = moment(x.START_DT), e = x.END_DT ? moment(x.END_DT).add(1, 'days') : end.clone();
				if (!e.isAfter(start) || !s.isBefore(end)) return;
				var d = x.END_DT ? moment(x.END_DT).diff(today, 'days') : 9999;
				var cls = x.END_DT && d < 0 ? 'past' : d <= 14 ? 'urgent' : d <= 30 ? 'soon' : x.END_DT ? '' : 'open';
				$track.append($('<div class="dp-b">').addClass(cls).css({ left: pct(s) + '%', width: (pct(e) - pct(s)) + '%' })
					.attr('title', (x.CLIENT_NM || '') + ' ' + (x.PRJ_NM || '') + ' ' + x.START_DT + ' ~ ' + (x.END_DT || '미정'))
					.text((x.CLIENT_NM || '') + (x.PRJ_NM ? ' · ' + x.PRJ_NM : '') + (x.END_DT ? '' : ' (철수일 미정)')));
			});
			$g.append($('<div class="dp-g-row">').append($('<div class="dp-g-who">').append($('<button type="button" class="dp-name">').text(r.STAFF_NM).on('click', function() { openDetail(r); }))
				.append($('<span class="dp-pill">').text(typeName(r.EMP_TYPE_CD)))).append($track));
		});
		if (!list.length) $g.append('<div class="text-center text-muted py-4">해당하는 투입이 없습니다.</div>');
		$('#timelineView').empty().append($g);
	}
	</script>
</body>
</html>
