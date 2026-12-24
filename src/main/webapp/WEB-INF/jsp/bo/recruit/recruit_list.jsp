<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ include file="/WEB-INF/jsp/bo/boinclude/page_head.jspf"%>
<%-- 모집 관리(plans/deploy-recruit-split-spec.html). 모집 5가지 보기(달력이 처음). 대기자 패널은 모집 상세 팝업 오른쪽에 붙고, 대기자를 끌어 놓거나 누르면 그 모집에 지원 --%>
<style>
	.rc-top { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; margin-bottom: 10px; }
	.rc-views { display: inline-flex; gap: 4px; margin-left: auto; }
	.rc-views button { border: 1px solid rgba(17,17,17,.15); background: #fff; border-radius: 999px; padding: 3px 11px; font-size: 12.5px; font-weight: 700; color: #444; }
	.rc-views button[aria-pressed=true] { background: #111; border-color: #111; color: #fff; }
	.rc-main { min-height: 480px; overflow: auto; }
	/* 모집 상세 팝업: 왼쪽 모집 정보, 오른쪽 대기자 패널(#rcSide 를 평소엔 숨겨 두었다가 옮겨 붙임) */
	.rc-detail .modal-dialog { max-width: min(1640px, 96vw); }
	.rc-dwrap { display: flex; gap: 16px; align-items: flex-start; }
	.rc-dwrap > #rcDetail { flex: 1 1 0; min-width: 0; } /* 좌우 반반 */
	.rc-side { flex: 1 1 0; min-width: 0; position: sticky; top: 0; max-height: calc(100vh - 190px); overflow: auto; border-left: 1px solid #eef1f4; padding-left: 14px; }
	@media (max-width: 1199px) { .rc-dwrap { flex-direction: column; } .rc-side { width: auto; position: static; max-height: none; border-left: 0; padding-left: 0; border-top: 1px solid #eef1f4; padding-top: 10px; } }
	.rc-pf { display: flex; flex-wrap: wrap; gap: 4px; margin-bottom: 8px; }
	.rc-pf .form-control { height: 30px; font-size: 12.5px; flex: 1 1 120px; width: auto; }
	.rc-yr { font-weight: 700; } .rc-loc { display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden; font-size: 11.5px; color: #495057; overflow-wrap: anywhere; }
	#ppTable { table-layout: fixed; width: 100%; } #ppTable td { overflow-wrap: anywhere; white-space: normal !important; } /* BO 공통은 표 칸을 한 줄로 묶어 칩이 옆 칸으로 넘친다 */ #ppTable tr[draggable=true]:hover td { background: #eef9fc; }
	.rc-rel { margin-top: 3px; font-size: 11px; color: #5f3dc4; } .rc-rel b { letter-spacing: 1px; }
	.rc-tk.on { background: #5f3dc4; color: #fff; }
	.rc-prof-ok { display: inline-block; background: #d3f9d8; color: #2b8a3e; border-radius: 6px; padding: 0 6px; font-size: 11px; font-weight: 800; margin-right: 3px; }
	.rc-x { border: 1px solid #ced4da; background: #fff; border-radius: 999px; padding: 0 9px; font-size: 11.5px; font-weight: 700; color: #495057; }
	.rc-x.drop { border-color: #ffa8a8; color: #c92a2a; } .rc-x:hover, .rc-x:focus { background: #f1f3f5; }
	.rc-dropzone { display: flex; flex-direction: column; align-items: center; gap: 2px; border: 2px dashed #0b6e8a; background: #eef9fc; color: #0b6e8a; border-radius: 10px; padding: 14px 10px; margin-top: 8px; text-align: center; font-size: 13px; }
	.rc-dropzone span { font-size: 11.5px; color: #5f7f8a; }
	.rc-dropzone.one { padding: 3px 10px; font-size: 12px; margin-top: 4px; border-radius: 8px; } body.rc-dragging .rc-dropzone.one { padding: 14px 10px; }
	.rc-fold { margin: 0 0 8px; border: 1px solid #e9ecef; border-radius: 8px; padding: 4px 10px; } .rc-fold > summary { cursor: pointer; font-size: 12.5px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
	.rc-fold[open] > summary { margin-bottom: 6px; } .rc-fold-sum { color: #5f6b75; font-weight: 400; }
	body.rc-dragging .rc-dropzone { background: #d0f0fa; border-color: #087f9c; box-shadow: 0 0 0 4px rgba(11,110,138,.15); }
	.rc-dropzone.over { background: #b8e8f5 !important; outline: none !important; }
	.rc-tk { display: inline-block; background: #e7f5ff; color: #1864ab; border-radius: 4px; padding: 0 5px; margin: 1px 2px 1px 0; font-size: 11px; font-weight: 600; }
	.rc-noprof { border: 1px solid #fa5252; background: #fff5f5; color: #c92a2a; border-radius: 6px; padding: 1px 7px; font-size: 11.5px; font-weight: 800; white-space: nowrap; }
	button.rc-noprof:hover, button.rc-noprof:focus { background: #ffe3e3; }
	#ppTable tr.noprof td { background: #fffafa; }
	.rc-cal td { cursor: pointer; } .rc-cal td:hover { background: #f8fbfc; }
	.rc-day-add { float: right; border: 0; background: none; color: #0b6e8a; font-weight: 800; padding: 0 4px; line-height: 16px; opacity: 0; }
	.rc-cal td:hover .rc-day-add, .rc-day-add:focus { opacity: 1; }
	.rc-cal .ev-ap { display: block; padding: 0 4px 1px 10px; font-size: 10.5px; color: #495057; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; cursor: pointer; }
	.rc-side h3, .rc-main h3, #rcDetail h3 { font-size: 14px; font-weight: 800; margin: 0 0 8px; display: flex; gap: 6px; align-items: center; flex-wrap: wrap; }
	.rc-cards { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 10px; }
	.rc-card { border: 1px solid rgba(17,17,17,.12); border-radius: 10px; padding: 10px 12px; background: #fff; cursor: pointer; position: relative; }
	.rc-card:hover { border-color: #0b6e8a; }
	.rc-card.miss { border: 2px solid #ffc078; background: #fffaf0; }
	.rc-card.done { opacity: .62; }
	.rc-card.over, tr.over td, .rc-bcol.over { outline: 3px dashed #0b6e8a; outline-offset: -3px; background: #eef9fc; }
	.rc-card .cl { font-weight: 800; font-size: 15px; margin-top: 4px; }
	.rc-card .pj { color: #495057; font-size: 12.5px; margin-bottom: 6px; }
	.rc-card dl { display: grid; grid-template-columns: 62px 1fr; gap: 2px 6px; font-size: 12px; margin: 0; }
	.rc-card dt { color: #868e96; font-weight: 600; } .rc-card dd { margin: 0; }
	.rc-q { color: #e67700; font-weight: 700; }
	.rc-pill { display: inline-block; border-radius: 999px; padding: 0 8px; font-size: 11px; font-weight: 700; background: #f1f3f5; color: #495057; white-space: nowrap; }
	.rc-pill.OPEN { background: #e7f5ff; color: #1864ab; } .rc-pill.APPLY { background: #edf2ff; color: #4c3fd0; } .rc-pill.FILLED { background: #d3f9d8; color: #2b8a3e; } .rc-pill.CLOSED { background: #e9ecef; color: #495057; }
	.rc-pill.warn { background: #fff3bf; color: #e67700; } .rc-pill.bad { background: #ffe3e3; color: #c92a2a; }
	.rc-sk { display: inline-block; background: #f1f4f6; border-radius: 4px; padding: 0 5px; margin: 1px 2px 1px 0; font-size: 11px; }
	.rc-prog { height: 5px; background: #eef1f4; border-radius: 3px; margin-top: 8px; overflow: hidden; } .rc-prog i { display: block; height: 100%; background: #4c6ef5; }
	.rc-mini { display: flex; justify-content: space-between; font-size: 11.5px; color: #5f6b75; margin-top: 3px; }
	.rc-app { display: flex; gap: 6px; align-items: center; font-size: 12px; margin-top: 4px; }
	.rc-app b { min-width: 46px; }
	.rc-step { border: 0; border-radius: 999px; padding: 0 8px; font-size: 11px; font-weight: 700; background: #edf2ff; color: #364fc7; white-space: nowrap; }
	.rc-step.DOC { background: #f1f3f5; color: #495057; } .rc-step.INTV, .rc-step.INTV_WAIT { background: #fff4e6; color: #d9480f; } .rc-step.JOIN_WAIT { background: #e6fcf5; color: #087f5b; }
	.rc-step.INTV_SUB { background: #f3f0ff; color: #6741d9; } .rc-step.INTV_CHK { background: #fff3bf; color: #e67700; }
	.rc-step.JOIN { background: #d3f9d8; color: #2b8a3e; } .rc-step.DROP { background: #ffe3e3; color: #c92a2a; text-decoration: line-through; }
	.rc-stepper { display: inline-flex; border: 1px solid #dee2e6; border-radius: 999px; overflow: hidden; flex-wrap: wrap; }
	.rc-stepper button { border: 0; border-left: 1px solid #fff; background: #fff; padding: 2px 9px; font-size: 11.5px; color: #868e96; }
	.rc-stepper button:first-child { border-left: 0; } .rc-stepper button.past { background: #d3f9d8; color: #2b8a3e; font-weight: 700; } .rc-stepper button.now { background: #0b6e8a; color: #fff; font-weight: 800; }
	.rc-who { border: 0; background: none; padding: 0; color: inherit; text-align: left; cursor: pointer; }
	.rc-who:hover b, .rc-who:focus b { color: #0b6e8a; text-decoration: underline; }
	.rc-pop { position: fixed; top: 0; left: 0; width: 100%; height: 100%; border: 0; z-index: 1060; background: transparent; }
	.rc-pop-wait { position: fixed; inset: 0; z-index: 1059; background: rgba(0,0,0,.25); display: flex; align-items: center; justify-content: center; color: #fff; font-weight: 700; }
	.rc-menu { position: absolute; z-index: 1060; background: #fff; border: 1px solid #ccd3d9; border-radius: 8px; box-shadow: 0 6px 18px rgba(0,0,0,.15); padding: 4px; min-width: 150px; }
	.rc-menu button { display: block; width: 100%; text-align: left; border: 0; background: none; padding: 4px 10px; border-radius: 6px; font-size: 12.5px; }
	.rc-menu button:hover, .rc-menu button:focus { background: #f1f4f6; } .rc-menu button.cur { font-weight: 800; color: #0b6e8a; }
	.rc-board { display: grid; grid-template-columns: repeat(4, minmax(200px, 1fr)); gap: 10px; }
	.rc-bcol { background: #f8f9fa; border-radius: 10px; padding: 8px; min-height: 200px; }
	.rc-bcol .rc-card { margin-bottom: 8px; }
	.rc-cal { width: 100%; table-layout: fixed; border-collapse: collapse; font-size: 11.5px; }
	.rc-cal th { text-align: center; background: #f6f8fa; padding: 4px; } .rc-cal td { vertical-align: top; height: 82px; border: 1px solid #eef1f4; padding: 3px; }
	.rc-cal td.out { background: #fafbfc; color: #adb5bd; } .rc-cal td.today { background: #eef9fc; }
	/* 달력 70% + 오른쪽 모집·인터뷰 목록 30% */
	.rc-calwrap { display: flex; gap: 12px; align-items: flex-start; } .rc-calmain { flex: 0 0 70%; min-width: 0; }
	.rc-calside { flex: 1; min-width: 0; position: sticky; top: 8px; border: 1px solid #dfe4e8; border-radius: 10px; background: #fff; padding: 8px; }
	.rc-sidehd { font-size: 12px; font-weight: 700; color: #495057; margin-bottom: 4px; }
	.rc-sidelist { max-height: calc(100vh - 230px); overflow: auto; margin-top: 6px; }
	.rc-sideitem { display: block; width: 100%; text-align: left; background: #fff; border: 1px solid #eef1f4; border-left: 4px solid #e8590c; border-radius: 6px; padding: 5px 8px; margin-bottom: 5px; font-size: 12.5px; }
	.rc-sideitem:hover { background: #f8fbfc; } .rc-sideitem .sub { font-size: 11.5px; color: #6b7680; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
	.rc-sideitem.reg { border-left-color: currentColor; } .rc-sideitem.reg > div:first-child { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
	.rc-sideday { position: sticky; top: 0; z-index: 1; background: #f1f3f5; border-radius: 4px; padding: 2px 8px; margin: 6px 0 4px; font-size: 12px; font-weight: 800; color: #495057; } .rc-sideday.today { background: #e3f6fb; color: #0b6e8a; }
	.rc-sideclose { float: right; margin-left: 6px; border: 1px solid #ced4da; border-radius: 4px; padding: 0 6px; font-size: 11px; color: #495057; background: #fff; cursor: pointer; } .rc-sideclose:hover { border-color: #c92a2a; color: #c92a2a; } .rc-sideclose.done { cursor: default; color: #adb5bd; border-color: #e9ecef; }
	.rc-schedline { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; background: #f8f9fa; border: 1px solid #e9ecef; border-radius: 6px; padding: 4px 8px; font-size: 12.5px; }
	.rc-schedline > span { font-weight: 700; color: #343a40; margin-right: auto; }
	.rc-schededit { border: 1px solid #a5d8ff; background: #f8fbff; border-radius: 6px; padding: 8px 10px; }
	.rc-day-no { border: 0; background: none; padding: 0 5px; border-radius: 10px; font: inherit; color: inherit; min-width: 22px; } .rc-day-no:hover { background: #dbe4ea; }
	.rc-cal td.pick { box-shadow: inset 0 0 0 2px #0b6e8a; } .rc-cal td.pick .rc-day-no { background: #0b6e8a; color: #fff; }
	.rc-cal.m-week td { height: 420px; } .rc-cal.m-day td { height: 420px; font-size: 13px; } .rc-cal.m-day .ev { padding: 2px 8px; margin-top: 4px; }
	.rc-cal.m-week .ev, .rc-cal.m-day .ev, .rc-cal.m-week .ev-ap, .rc-cal.m-day .ev-ap { white-space: normal; }
	.rc-cal.m-week .rc-day-no:empty, .rc-cal.m-day .rc-day-no:empty { display: none; }
	@media (max-width: 991px) { .rc-calwrap { flex-direction: column; } .rc-calmain { flex-basis: auto; width: 100%; } .rc-calside { position: static; width: 100%; } }
	.rc-cal .ev { display: block; border-radius: 4px; padding: 0 4px; margin-top: 2px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; cursor: pointer; }
	.rc-cal .ev.intv, .rc-cal-legend .ev.intv { background: #fff; color: #c2410c; border: 1px solid #ffc9a8; border-left: 4px solid #e8590c; border-radius: 3px; }
	.rc-cal .ev.intv b, .rc-cal-legend .ev.intv b { font-weight: 800; } .rc-cal .ev.intv small { color: #868e96; }
	.rc-note-kv { grid-template-columns: 100px 1fr; gap: 8px 10px; } .rc-note-kv > label { align-self: start; padding-top: 3px; }
	.rc-ntabs { display: flex; gap: 2px; border-bottom: 2px solid #dfe4e8; position: sticky; top: 0; z-index: 3; background: #fff; }
	.rc-ntabs button { flex: 1; border: 0; background: none; padding: 7px 4px; font-weight: 800; color: #6b7680; border-radius: 6px 6px 0 0; }
	.rc-ntabs button[aria-selected=true] { color: #0b6e8a; background: #eef9fc; box-shadow: inset 0 -3px 0 #0b6e8a; }
	.rc-ncnt { margin-left: 4px; color: #0b6e8a; font-size: 11px; } .rc-ncnt:empty { display: none; }
	@media (max-width: 767px) { .rc-kv.rc-note-kv { grid-template-columns: minmax(0, 1fr); gap: 4px; } .rc-npane > label { padding-top: 6px; } .rc-npane .rc-wayb { padding: 6px 12px; font-size: 14px; } .rc-note-dlg .modal-footer { flex-wrap: wrap; gap: 4px; } .rc-note-dlg .modal-footer > * { margin: 0; } }
	.rc-note-kv.editing .rc-wayb:not(.rc-add-code) { border-color: #fa5252; color: #c92a2a; } .rc-note-kv.editing .rc-wayb:not(.rc-add-code)::after { content: ' ✕'; }
	.rc-add-code { border-style: dashed; color: #0b6e8a; }
	.rc-qa-row { display: grid; grid-template-columns: 1fr 1.4fr 20px; gap: 4px; margin-bottom: 4px; align-items: start; }
	.rc-qa-row textarea { font-size: 12.5px; }
	@media (max-width: 767px) { .rc-qa-row { grid-template-columns: 1fr 20px; } .rc-qa-row .a { grid-column: 1; } }
	.rc-linkbtn { border: 1px solid #0b6e8a; background: #eef9fc; color: #0b6e8a; border-radius: 999px; padding: 0 9px; font-size: 11.5px; font-weight: 700; }
	.rc-linkbtn.sent { border-style: dashed; background: #fff; } .rc-linkbtn:hover, .rc-linkbtn:focus { background: #d0f0fa; }
	.rc-when { display: flex; flex-wrap: wrap; align-items: center; gap: 4px; } .rc-when .form-control { width: auto; flex: 1 1 100px; padding: 2px 4px; } .rc-when #ivD { flex-basis: 112px; }
	.rc-talk { border: 1px solid #b2f2bb; background: #f4fcf6; border-radius: 10px; padding: 8px 10px; margin-top: 10px; font-size: 13px; } .rc-talk label { margin: 0; font-weight: 700; }
	.rc-talk table { font-size: 12.5px; margin: 6px 0 0; } .rc-talk td { white-space: nowrap; } @media (max-width: 767px) { .rc-talk td { padding: 6px 4px; } .rc-talk td:nth-child(3) { white-space: normal; } }
	.rc-ttabs { display: flex; gap: 4px; margin-bottom: 12px; } .rc-ttabs button { flex: 1; border: 1px solid #ced4da; background: #fff; border-radius: 8px; padding: 6px; font-size: 13px; font-weight: 700; color: #495057; } .rc-ttabs button[aria-selected=true] { background: #0b6e8a; border-color: #0b6e8a; color: #fff; }
	.rc-askbtn { border: 1px solid #0b6e8a; background: #eef9fc; color: #0b6e8a; border-radius: 999px; padding: 0 9px; font-size: 11.5px; font-weight: 700; }
	.rc-askbtn.wait { background: #fff3bf; border-color: #ffe066; color: #a35200; } .rc-askbtn.ok { background: #d3f9d8; border-color: #8ce99a; color: #2b8a3e; } .rc-askbtn.bad { background: #ffe3e3; border-color: #ffa8a8; color: #c92a2a; }
	@media (max-width: 575px) { .rc-ask .modal-footer { flex-direction: column-reverse; align-items: stretch; } .rc-ask .modal-footer .btn { min-height: 46px; font-size: 15px; margin: 2px 0; } .rc-ask input { font-size: 16px; } .rc-ask .table td { white-space: normal; padding: 8px 4px; } .rc-ask .table .btn { min-height: 40px; white-space: nowrap; } }
	.rc-chk { display: inline-flex; flex-wrap: wrap; gap: 3px; vertical-align: middle; font-size: 11px; }
	.rc-chk > * { border-radius: 999px; padding: 0 7px; background: #f1f3f5; color: #868e96; white-space: nowrap; }
	.rc-chk .on { background: #e3fafc; color: #0b7285; font-weight: 700; } .rc-chk .bad { background: #fff5f5; color: #c92a2a; } .rc-chk .none { background: none; padding: 0; }
	.rc-self { display: inline-block; border-radius: 999px; padding: 0 8px; font-size: 11px; font-weight: 800; background: #d3f9d8; color: #2b8a3e; } .rc-self.adm { background: #e7f5ff; color: #1864ab; } .rc-self.wait { background: #fff3bf; color: #e67700; }
	.rc-newdot { color: #e8590c; font-size: 12px; } .rc-selfev { color: #2b8a3e; font-size: 10px; }
	.rc-vchip { background: #eef9fc; color: #0b6e8a; border: 1px solid #b6e3ef; border-radius: 999px; padding: 0 9px; font-size: 12.5px; font-weight: 700; }
	.rc-qview { border: 1px solid #dfe4e8; border-radius: 10px; overflow: hidden; } .rc-qview > div { display: grid; grid-template-columns: 30px 1fr; gap: 6px; padding: 7px 10px; border-bottom: 1px solid #eef1f4; font-size: 13px; }
	.rc-qview > div:last-child { border-bottom: 0; } .rc-qview .n { color: #868e96; } .rc-qview .q { font-weight: 700; } .rc-qview .a { color: #495057; white-space: pre-wrap; }
	.rc-memo { background: #fafbfc; border: 1px solid #e9ecef; border-radius: 8px; padding: 6px 10px; font-size: 13px; white-space: pre-wrap; }
	.rc-calstat { background: #fafbfc; border: 1px solid #dfe4e8; border-radius: 8px; padding: 4px 10px; font-size: 12px; } .rc-calstat b { display: block; font-size: 16px; }
	.rc-calstat.bad { border-color: #ffa8a8; } .rc-calstat.bad b { color: #c92a2a; }
	.rc-fromcal { display: inline-block; border-radius: 999px; padding: 0 7px; font-size: 10.5px; font-weight: 800; background: #e7f5ff; color: #1864ab; }
	.rc-notebtn { border: 1px dashed #b197fc; background: #fff; color: #6741d9; border-radius: 999px; padding: 0 9px; font-size: 11.5px; font-weight: 700; max-width: 100%; white-space: normal; text-align: left; }
	.rc-notebtn.has { border-style: solid; background: #f3f0ff; } .rc-notebtn:hover, .rc-notebtn:focus { background: #e5dbff; }
	.ist { font-style: normal; font-size: 10px; font-weight: 800; border-radius: 4px; padding: 0 4px; background: #fff4e6; color: #d9480f; }
	.ist.ok { background: #d3f9d8; color: #2b8a3e; } .ist.sub { background: #f3f0ff; color: #6741d9; } .ist.wait { background: #fff3bf; color: #e67700; } .ist.x { background: #e9ecef; color: #868e96; }
	.rc-cal .ev.intv.x { border-left-color: #adb5bd; border-color: #dee2e6; color: #868e96; text-decoration: line-through; } .rc-cal .ev.intv.x .ist { text-decoration: none; }
	.rc-cal .ev.due { background: #ffe3e3; color: #c92a2a; } .rc-cal .ev.start { background: #d3f9d8; color: #2b8a3e; } .rc-cal .ev.reg { background: #e7f5ff; color: #1864ab; }
	/* 색은 뜻이 있을 때만: 모집은 회색 한 가지, 인터뷰는 왼쪽 선 색이 상태(예정 파랑·결과 대기 주황·결과 제출 보라·통과 초록·늦어요/못 가요 빨강) */
	/* 펼친 모집은 인터뷰처럼 한 건 = 카드 하나(테두리·간격), 안의 모집 줄은 바탕 없이 */
	.rc-cal .ev-card { background: #fff; border: 1px solid #dee2e6; border-left: 4px solid #495057; border-radius: 3px; margin-top: 3px; padding: 1px 0; }
	.rc-cal .ev-card .ev.reg { font-weight: 700; background: none; color: #212529; margin-top: 0; }
	.rc-cal .ev.fold { width: 100%; text-align: left; border: 1px solid #adb5bd; background: #f1f3f5; color: #212529; font-weight: 700; font-size: inherit; margin-top: 4px; }
	.rc-cal .ev.intv { color: #343a40; border: 1px solid #e9ecef; border-left: 4px solid #e8590c; } .rc-cal .ev.intv.plan { border-left-color: #1c7ed6; } .rc-cal .ev.intv.wait { border-left-color: #f08c00; }
	.rc-cal .ev.intv.sub { border-left-color: #7048e8; } .rc-cal .ev.intv.ok { border-left-color: #2b8a3e; } .rc-cal .ev.intv.bad { border-left-color: #c92a2a; background: #fff5f5; }
	.rc-cal td.today { box-shadow: inset 0 3px 0 #1c7ed6; }
	.rc-tl { display: grid; grid-template-columns: 160px 1fr; gap: 5px 8px; align-items: center; font-size: 12px; min-width: 640px; }
	.rc-tl .mon { display: grid; font-weight: 700; color: #868e96; } .rc-tl .trk { position: relative; height: 16px; background: #f1f3f5; border-radius: 4px; }
	.rc-tl .bar { position: absolute; top: 0; bottom: 0; background: #ffd8a8; border-radius: 4px; cursor: pointer; } .rc-tl .bar.open { border-right: 2px dashed #d9480f; }
	.rc-tl .bar.FILLED { background: #b2f2bb; } .rc-tl .bar.pp { top: 5px; bottom: 5px; background: #96f2d7; } .rc-tl .now { position: absolute; top: -2px; bottom: -2px; width: 2px; background: #0b6e8a; }
	#ppTable td { vertical-align: top; font-size: 12px; }
	#ppTable tr[draggable=true] td:first-child { cursor: grab; }
	#ppTable td:first-child b { white-space: nowrap; }
	#ppTable .sub { color: #868e96; font-size: 11px; }
	.rc-ver { display: inline-block; border: 1px solid #ced4da; border-radius: 6px; padding: 0 5px; font-size: 10.5px; margin: 1px 2px 1px 0; color: #495057; background: #fff; text-decoration: none !important; }
	.rc-ver.EDIT { border-color: #b197fc; color: #6741d9; background: #f3f0ff; }
	.rc-find { position: relative; margin-bottom: 8px; }
	.rc-find-list { position: absolute; left: 0; right: 0; top: 34px; z-index: 30; background: #fff; border: 1px solid #c9ced6; border-radius: 8px; box-shadow: 0 8px 20px rgba(0,0,0,.12); max-height: 320px; overflow: auto; }
	.rc-find-list .it { display: flex; gap: 6px; padding: 6px 10px; border-bottom: 1px solid #f1f3f5; font-size: 12px; cursor: grab; align-items: center; flex-wrap: wrap; }
	.rc-kv { display: grid; grid-template-columns: 96px minmax(0, 1fr); gap: 6px 10px; align-items: center; font-size: 13px; }
	.rc-kv > label { margin: 0; font-weight: 700; color: #495057; font-size: 12.5px; } .rc-kv > label.q { color: #e67700; }
	.rc-kv .form-control { height: 30px; font-size: 13px; }
	.rc-kv > .rc-sec { grid-column: 1 / -1; margin: 8px 0 0; }
	.rc-kv > .rc-sec:first-child { margin-top: 0; }
	.rc-kv4 { grid-template-columns: 72px minmax(0, 1fr) 72px minmax(0, 1fr); gap: 4px 8px; }
	.rc-kv4 > label { font-size: 12px; } .rc-kv4 .form-control { height: 28px; font-size: 12.5px; padding: 2px 8px; } .rc-kv4 textarea.form-control { height: auto; }
	.rc-kv4 > .wide { grid-column: span 3; }
	.rc-kv4 > .rc-sec { margin: 6px 0 0; padding-top: 6px; font-size: 12px; font-weight: 800; color: #868e96; }
	@media (max-width: 767px) { .rc-kv { grid-template-columns: 76px minmax(0, 1fr); } .rc-kv4 { grid-template-columns: 72px minmax(0, 1fr); } .rc-kv4 > .wide { grid-column: auto; } }
	.rc-rawbox { margin: 0 0 8px; border: 1px solid #e9ecef; border-radius: 8px; padding: 4px 10px; background: #fafbfc; }
	.rc-rawbox > summary { font-size: 12.5px; font-weight: 800; cursor: pointer; color: #495057; } .rc-rawbox[open] > summary { margin-bottom: 4px; }
	.rc-raw { font: 12px/1.7 ui-monospace, Consolas, monospace; white-space: pre-wrap; background: #fafbfc; border: 1px solid #e9ecef; border-radius: 8px; padding: 8px 10px; max-height: 240px; overflow: auto; }
	.rc-sec { border-top: 1px solid #eef1f4; padding-top: 10px; margin-top: 12px; } .rc-sec h4 { font-size: 13px; font-weight: 800; margin-bottom: 8px; display: flex; gap: 6px; align-items: center; }
	.rc-opt { display: flex; gap: 8px; align-items: center; border: 1px solid #dee2e6; border-radius: 8px; padding: 7px 10px; margin-bottom: 6px; cursor: pointer; font-size: 13px; }
	.rc-opt.on { border-color: #0b6e8a; background: #eef9fc; }
	.rc-opt { flex-wrap: wrap; } .rc-psum { flex-basis: 100%; display: flex; flex-wrap: wrap; gap: 3px 8px; align-items: center; font-size: 11.5px; color: #5f6b75; }
	.rc-note { font-size: 11.5px; color: #868e96; }
	.rc-chips .pl-chip { margin-bottom: 0; }
	.rc-fld { display: inline-flex; align-items: center; gap: 4px; font-size: 12px; color: #495057; white-space: nowrap; font-weight: 400 !important; }
	.rc-fld .form-control { width: 120px; } .rc-fld input[type=date] { width: 128px; }
	.rc-drop-hint { border: 1px dashed #c9ced6; border-radius: 8px; padding: 10px; text-align: center; color: #868e96; font-size: 12px; margin-top: 6px; }
	.rc-wayb { border: 1px solid #ced4da; background: #fff; border-radius: 999px; padding: 2px 12px; font-size: 12.5px; margin-right: 4px; }
	.rc-wayb[aria-pressed=true] { background: #0b6e8a; border-color: #0b6e8a; color: #fff; font-weight: 700; }
	.rc-join2 { background: #fff9db; border: 1px solid #ffe066; border-radius: 8px; padding: 10px; }
	.rc-add { border: 1px dashed #0b6e8a; background: #fff; color: #0b6e8a; border-radius: 999px; padding: 1px 10px; font-size: 11.5px; font-weight: 700; margin-top: 6px; }
	.rc-pick { display: flex; gap: 6px; align-items: center; flex-wrap: wrap; width: 100%; text-align: left; border: 1px solid #dee2e6; background: #fff; border-radius: 8px; padding: 8px 10px; margin-bottom: 6px; font-size: 13px; }
	.rc-pick:hover, .rc-pick:focus { border-color: #0b6e8a; background: #eef9fc; }
	@media (max-width: 767px) {
		.rc-views { flex-wrap: wrap; margin-left: 0; }
		.rc-add { padding: 6px 14px; font-size: 13px; }
		.rc-cal { font-size: 10px; } .rc-cal th { padding: 2px 0; } .rc-cal td { height: auto; min-height: 44px; padding: 1px; }
		.rc-cal .ev { font-size: 0; height: 6px; padding: 0; margin-top: 1px; } /* 폰: 일정은 색 띠만, 누르면 상세 */
		.rc-cal .ev-ap { display: none; } .rc-day-add { opacity: 1; }
		.rc-board-wrap::before, .rc-tl-wrap::before { content: '← 가로로 넘겨 보세요 →'; display: inline-block; position: sticky; left: 8px; font-size: 11px; color: #868e96; margin: 4px 0; }
	}
</style>
<%@ include file="/WEB-INF/jsp/bo/boinclude/page_open.jspf"%>
<div class="card-header d-flex align-items-center flex-wrap" style="gap:6px">
	<h3 class="card-title bTitle"><b>모집 관리</b></h3>
	<div class="bo-actions">
		<button type="button" class="btn btn-sm btn-outline-primary" id="calBtn" title="구글 캘린더(est.part2)의 모집·인터뷰 가져오기 — 1시간마다 자동">⚙ 배치 설정</button>
		<button type="button" class="btn btn-sm btn-outline-secondary ms-gear" onclick="mailSender.open('모집 관리', ['RECRUIT_INTV']);">⚙ 보내는 메일 설정</button>
		<button type="button" class="btn btn-sm btn-outline-secondary" id="talkBtn">⚙ 알림톡 설정</button>
		<button type="button" class="btn btn-sm btn-primary" id="addBtn">+ 모집 등록</button>
	</div>
</div>
<div class="card-body">
	<%-- 검색필터 한 영역(bo-flt, 공통): 상태 칩·검색 + 오른쪽 보기 전환 --%>
	<div class="bo-flt">
		<div class="flt-row">
			<div id="stChips" class="rc-chips flt-chk" role="group" aria-label="모집 상태"></div>
			<input type="search" id="rcFind" class="form-control form-control-sm flt-q" placeholder="고객사·사업명·기술 찾기" aria-label="모집 찾기">
			<div class="flt-tool">
				<div class="rc-views" role="group" aria-label="보기">
					<button type="button" data-view="cal" aria-pressed="true">📅 달력</button><button type="button" data-view="card" aria-pressed="false">▦ 카드</button><button type="button" data-view="table" aria-pressed="false">☰ 표</button><button type="button" data-view="board" aria-pressed="false">▥ 상태 보드</button><button type="button" data-view="tl" aria-pressed="false">▬ 타임라인</button>
				</div>
			</div>
		</div>
		<%-- 항목별 찾기: 접기·요약·건수는 공통(ui-table.js 필터 더보기)이 한다 --%>
		<div class="flt-row rc-det">
			<span class="rc-fld">등급 <span id="grChips" class="rc-chips d-inline-flex" style="gap:4px" role="group" aria-label="등급"></span></span>
			<label class="rc-fld">근무지 <input type="search" id="fArea" class="form-control form-control-sm" placeholder="강남, 판교" aria-label="근무지"></label>
			<label class="rc-fld">요구 기술 <input type="search" id="fSkill" class="form-control form-control-sm" placeholder="Java, React" aria-label="요구 기술"></label>
			<label class="rc-fld">우대 <input type="search" id="fPrefer" class="form-control form-control-sm" aria-label="우대"></label>
			<label class="rc-fld">매출처 <select id="fSale" class="form-control form-control-sm" aria-label="매출처"><option value="">전체</option></select></label>
			<label class="rc-fld">담당 <input type="search" id="fMgr" class="form-control form-control-sm" aria-label="담당"></label>
			<label class="rc-fld" id="fPriceBox" hidden>단가 <input type="search" id="fPrice" class="form-control form-control-sm" aria-label="단가"></label>
			<label class="rc-fld">메모 <input type="search" id="fMemo" class="form-control form-control-sm" aria-label="메모"></label>
		</div>
		<div class="flt-row rc-det">
			<span class="rc-fld">투입 시작 <input type="date" id="fStart1" class="form-control form-control-sm" aria-label="투입 시작 부터"> ~ <input type="date" id="fStart2" class="form-control form-control-sm" aria-label="투입 시작 까지"></span>
			<span class="rc-fld">지원 마감 <input type="date" id="fClose1" class="form-control form-control-sm" aria-label="지원 마감 부터"> ~ <input type="date" id="fClose2" class="form-control form-control-sm" aria-label="지원 마감 까지"></span>
			<span class="rc-fld">등록일 <input type="date" id="fReg1" class="form-control form-control-sm" aria-label="등록일 부터"> ~ <input type="date" id="fReg2" class="form-control form-control-sm" aria-label="등록일 까지"></span>
			<label class="rc-fld">지원자 <input type="search" id="fStaff" class="form-control form-control-sm" placeholder="이름" aria-label="지원자"></label>
			<label class="rc-fld">인터뷰 <select id="fIntv" class="form-control form-control-sm" aria-label="인터뷰 상태"><option value="">전체</option><option>예정</option><option>결과 대기</option><option>결과 제출</option><option>결과 확인중</option><option>통과</option><option>탈락</option></select></label>
			<button type="button" class="btn btn-sm btn-outline-secondary" id="fReset">초기화</button>
		</div>
	</div>
	<div class="rc-main" id="rcMain"><div class="text-muted p-3">불러오는 중…</div></div>
	<div id="rcSideHome" hidden>
		<div class="rc-side" id="rcSide">
			<h3>대기자 <span id="ppCnt" class="text-muted"></span>
				<span id="ppSort" class="ml-auto" role="group" aria-label="대기자 정렬" hidden><button type="button" class="rc-wayb" data-sort="rel" title="이 모집의 요구 기술·등급·근무지와 맞는 순">관련도순</button><button type="button" class="rc-wayb" data-sort="name">이름순</button></span></h3>
			<div id="ppChips" class="rc-chips d-flex flex-wrap align-items-center mb-2" style="gap:4px" role="group" aria-label="대기자 구분"></div>
			<div class="rc-pf" role="group" aria-label="대기자 거르기">
				<input type="search" id="pfLoc" class="form-control form-control-sm" placeholder="📍 지역 (예: 강남 판교)" aria-label="지역으로 거르기 (띄어 쓰면 하나라도 맞는 사람)" autocomplete="off">
				<select id="pfYear" class="form-control form-control-sm" aria-label="연차로 거르기">
					<option value="">연차 전체</option><option value="0-1">1년 미만</option><option value="1-3">1~3년</option><option value="3-5">3~5년</option><option value="5-10">5~10년</option><option value="10-99">10년 이상</option>
				</select>
				<input type="search" id="pfTech" class="form-control form-control-sm" list="pfTechList" placeholder="🛠 주요기술 (예: Java)" aria-label="주요기술로 거르기" autocomplete="off">
				<datalist id="pfTechList"></datalist>
			</div>
			<div class="rc-find">
				<input type="search" id="ppFind" class="form-control form-control-sm" placeholder="🔍 전체 직원에서 찾기 (투입 중 포함)" aria-label="전체 직원에서 찾기" autocomplete="off">
				<div class="rc-find-list" id="ppFindList" hidden></div>
			</div>
			<div class="tbl-scroll"><!-- 없으면 ui-table.js 가 .rc-side 를 스크롤 상자로 보고 그 앞(가로 flex)에 위 스크롤바를 끼워 넣어 가운데 빈 영역이 생긴다 -->
			<table class="table table-sm" id="ppTable" data-nopick><!-- 팝업 안으로 옮겨 다시 그리면 공통 체크 칸이 머리글에만 남아 칸이 어긋난다 -->
				<colgroup><col style="width:30%"><col style="width:14%"><col style="width:20%"><col style="width:18%"><col style="width:18%"></colgroup>
				<thead><tr><th scope="col">성명 · 프로필</th><th scope="col">연차</th><th scope="col">지역</th><th scope="col">주요기술</th><th scope="col">상태</th></tr></thead>
				<tbody id="ppBody"></tbody>
			</table>
			</div>
			<div class="rc-note">줄을 누르거나 왼쪽 모집 정보에 끌어 놓으면 이 모집 지원 창이 떠요. 프로필(수행이력 버전)이 없는 사람은 먼저 등록해야 해요.</div>
		</div>
	</div>
</div>
<%@ include file="/WEB-INF/jsp/bo/boinclude/page_close.jspf"%>
<%@ include file="/WEB-INF/jsp/bo/boinclude/page_script.jspf"%>
<%@ include file="/WEB-INF/jsp/bo/boinclude/include_mail_sender.jspf"%>
<script src="/resources/common/ask-slot.js?v=20261223a"></script>
<script>
var PATH = location.pathname, D = null, VIEW = 'cal', ST_CHK = { OPEN: true, APPLY: true, FILLED: true, CLOSED: false, MISS: false }, PP_CHK = { WAIT: true, FUTURE: true, SOON: true };
var STATUS = { OPEN: '모집중', APPLY: '지원 진행', FILLED: '충원 완료', CLOSED: '마감' };
// 결과 제출(INTV_SUB)은 본인이 링크로 기록을 내면, 확인중(INTV_CHK)은 관리자가 그 기록을 열어 보거나 직접 기록하면 자동으로(서버 autoStep)
var STEPS = [['DOC', '서류검토'], ['INTV_WAIT', '인터뷰대기'], ['INTV', '인터뷰확정'], ['INTV_SUB', '인터뷰 결과 제출'], ['INTV_CHK', '인터뷰 결과 확인중'], ['JOIN_WAIT', '투입대기'], ['JOIN', '투입확정']];
var STEP_NM = { DROP: '탈락' }; STEPS.forEach(function(s) { STEP_NM[s[0]] = s[1]; });
var WAY = { FACE: '대면', VIDEO: '화상', PHONE: '전화' };
var MISS = [['CLIENT_NM', '고객사'], ['PRJ_NM', '사업명'], ['GRADE_TXT', '등급·인원'], ['START_DT', '투입 시작'], ['WORK_AREA', '근무지'], ['SALE_PARTNER_SQ', '매출처'], ['PRICE_TXT', '단가']];
var FIELDS = [['CLIENT_NM', '고객사'], ['PRJ_NM', '사업명'], ['GRADE_TXT', '등급·인원', '예: 중급 2 · 고급 1'], ['HEAD_CNT', '정원(명)', '', 'number'], ['START_DT', '투입 시작', '', 'date'], ['END_DT', '투입 종료', '비우면 미정', 'date'],
	['PERIOD_TXT', '기간 원문'], ['WORK_AREA', '근무지'], ['PRICE_TXT', '단가 🔒'], ['SKILLS', '요구 기술', '쉼표로'], ['PREFER', '우대'], ['SALE_PARTNER_SQ', '매출처', '', 'partner'], ['MGR_NM', '담당'], ['CLOSE_DT', '지원 마감', '', 'date'], ['MEMO', '메모', '', 'textarea']];
// 상세 칸 묶음: 이 칸 앞에 섹션 제목을 넣는다
var SECTION_AT = { CLIENT_NM: '사업 정보', START_DT: '기간·근무지', PRICE_TXT: '조건', SALE_PARTNER_SQ: '거래처·마감' };
// 달력 기준 날짜(없으면 오늘), 보기(월·주·일, 기억), 오른쪽 목록에서 고른 날짜, 오른쪽 탭
var calDay = null, calMode = localStorage.getItem('rc:calMode') || 'month', calPick = null, calSide = 'intv', calOpen = {}; // calOpen: 모집을 접은 날짜(false)
// 등급 칩(끄면 그 등급만 있는 모집을 뺀다), 달력에 보일 것(기억)
var GRADES = { '초': '초급', '중': '중급', '고': '고급', '특': '특급', NONE: '등급 없음' }, GR_CHK = { '초': true, '중': true, '고': true, '특': true, NONE: true };
var CAL_CHK = { reg: localStorage.getItem('rc:calReg') !== 'N', intv: localStorage.getItem('rc:calIntv') !== 'N' };
var CUR_SQ = null, PP_SORT = 'rel'; // 대기자 패널이 붙은 모집(관련도 기준), 정렬

function today() { var d = new Date(); return d.getFullYear() + '-' + ('0' + (d.getMonth() + 1)).slice(-2) + '-' + ('0' + d.getDate()).slice(-2); }
function days(a, b) { return Math.round((new Date(b) - new Date(a)) / 86400000); }
function md(d) { return d ? d.substring(5, 10).replace('-', '/') : ''; }
function esc(s) { return $('<div>').text(s == null ? '' : s).html(); }
function notes(list) { if (list && list.length) bootbox.alert({ title: '알림', message: $('<ul class="mb-0 pl-3">').append(list.map(function(n) { return $('<li>').text(n); })) }); }

$(function() {
	// 열 때는 늘 달력부터(보기 버튼으로 바꾼 것은 이번 화면에서만)
	$('.rc-views').on('click', 'button', function() { VIEW = $(this).data('view'); render(); });
	$('#rcFind').on('input', render);
	$('.rc-det').on('input change', 'input:not(.pl-chk), select', render);
	$('#fReset').on('click', function() {
		$('#rcFind, .rc-det input:not(.pl-chk), .rc-det select').val('');
		Object.keys(GR_CHK).forEach(function(k) { GR_CHK[k] = true; });
		render();
	});
	$('#addBtn').on('click', function() { pasteDialog(); });
	$('#calBtn').on('click', calDialog);
	$('#talkBtn').on('click', talkConf);
	$('#pfLoc, #pfTech').on('input', people);
	$('#pfYear').on('change', people);
	$('#ppSort').on('click', 'button', function() { PP_SORT = $(this).data('sort'); people(); });
	findBox();
	hrDriveGear('RECRUIT');
	// 투입현황 대기 현황의 「지원 중 모집」 링크(?open=모집번호)는 그 모집 상세를 연다
	load(function() { var m = /[?&]open=(\d+)/.exec(location.search); if (m) detail(m[1]); });
});

function load(after) {
	hrPost('/admin/recruit/listData.do', {}, function(res) {
		D = res.result;
		hrSetCodes(D.codes);
		$('#fPriceBox').prop('hidden', !D.canPay);
		var names = {}, $sale = $('#fSale'), cur = $sale.val();
		D.recruits.forEach(function(r) { if (saleNm(r)) names[saleNm(r)] = 1; });
		$sale.children().slice(1).remove();
		$sale.append(Object.keys(names).sort().map(function(n) { return $('<option>').val(n).text(n); })).val(names[cur] ? cur : '');
		people();
		render();
		if (after) after();
	});
}

// ── 계산 ──
function appsOf(sq) { return D.applies.filter(function(a) { return String(a.RECRUIT_SQ) === String(sq); }); }
function profilesOf(staffSq) { return D.profiles.filter(function(p) { return String(p.STAFF_SQ) === String(staffSq); }); }
function staffOf(sq) { return D.staff.filter(function(s) { return String(s.STAFF_SQ) === String(sq); })[0]; }
function partnerName(sq) { var p = D.partners.filter(function(x) { return String(x.PARTNER_SQ) === String(sq); })[0]; return p ? p.PARTNER_NM : ''; }
function missing(r) {
	return MISS.filter(function(m) {
		var v = r[m[0]];
		if (m[0] === 'PRICE_TXT') return v !== '🔒' && (!v || /미정/.test(v));
		return v === null || v === undefined || v === '';
	});
}
// 사람 상태: FUTURE 투입 예정, SOON 철수 임박(30일 안), ACTIVE 투입 중, WAIT 대기
function personState(staffSq) {
	var rows = D.current.filter(function(c) { return String(c.STAFF_SQ) === String(staffSq); }), t = today();
	var fut = rows.filter(function(c) { return c.STATE === 'FUTURE'; })[0];
	if (fut) return { k: 'FUTURE', label: '투입 예정 D-' + days(t, fut.START_DT), row: fut };
	var act = rows.filter(function(c) { return c.STATE === 'ACTIVE'; }).sort(function(a, b) { return String(a.END_DT || '9').localeCompare(String(b.END_DT || '9')); })[0];
	if (act) {
		var left = act.END_DT ? days(t, act.END_DT) : null;
		return left !== null && left <= 30 ? { k: 'SOON', label: '철수 D-' + left, row: act } : { k: 'ACTIVE', label: '투입 중', row: act };
	}
	var last = rows[0], s = staffOf(staffSq), from = last && last.END_DT ? last.END_DT : s && s.JOIN_DT;
	return { k: 'WAIT', label: '대기' + (from ? ' ' + Math.max(0, days(from, t)) + '일' : ''), row: last };
}
function activeAppsOfStaff(staffSq) { return D.applies.filter(function(a) { return String(a.STAFF_SQ) === String(staffSq) && ['DOC', 'INTV_WAIT', 'INTV', 'INTV_SUB', 'INTV_CHK', 'JOIN_WAIT'].indexOf(a.STEP_CD) >= 0; }); }
function recruitOf(sq) { return D.recruits.filter(function(r) { return String(r.RECRUIT_SQ) === String(sq); })[0]; }

// ── 대기자 패널 ──
function verChips(staffSq) {
	var ps = profilesOf(staffSq);
	if (!ps.length) {
		if (!D.canStaff) return $('<span class="rc-noprof">프로필 없음</span>').attr('title', '인사카드 › 수행이력에서 버전을 저장해야 지원할 수 있어요');
		return $('<button type="button" class="rc-noprof">프로필 없음 · ＋ 등록</button>').attr('title', '인사카드 › 수행이력을 열어 「새 버전으로 저장」으로 등록해요')
			.on('click', function(e) { e.stopPropagation(); staffPop(staffSq, true); });
	}
	return $('<span>').append(ps.slice(0, 4).map(function(p) {
		return $('<a class="rc-ver">').addClass(p.VER_KIND).attr({ href: '/admin/recruit/profileWord.do?STAFF_SQ=' + staffSq + '&VER_NO=' + p.VER_NO, title: p.REG_DT + ' · 프로젝트 ' + (p.PRJ_CNT || 0) + '건 · 눌러서 워드 받기' })
			.text((p.VER_KIND === 'EDIT' ? '가필 v' : '순정 v') + p.VER_NO).on('click', function(e) { e.stopPropagation(); });
	}));
}
function people() {
	var cnt = { WAIT: 0, FUTURE: 0, SOON: 0 }, rows = [];
	var loc = $.trim($('#pfLoc').val()).split(/[\s,]+/).filter(Boolean), yr = ($('#pfYear').val() || '').split('-'), tk = techKey($('#pfTech').val());
	var techs = {}, exact = false;
	D.staff.forEach(function(s) { (s.TECHS || []).forEach(function(t) { techs[t] = 1; if (techKey(t) === tk) exact = true; }); });
	// 아는 기술 이름 그대로면(Java) 그 기술만, 아니면 들어간 글자로(spr → Spring) 찾는다
	function techOk(t) { return exact ? techKey(t) === tk : techKey(t).indexOf(tk) >= 0; }
	D.staff.forEach(function(s) {
		var st = personState(s.STAFF_SQ);
		if (cnt[st.k] !== undefined) cnt[st.k]++;
		if (!PP_CHK[st.k]) return;
		var where = String((s.WISH_LOC || '') + ' ' + (s.ADDR || '')).replace(/\s/g, ''), y = career(s).y;
		if (loc.length && !loc.some(function(w) { return where.indexOf(w) >= 0; })) return;
		if (yr[0] !== '' && (y === null || y < +yr[0] || y >= +yr[1])) return;
		if (tk && !(s.TECHS || []).some(techOk)) return;
		rows.push({ s: s, st: st, rel: relOf(s, st) });
	});
	boChips('#ppChips', [{ k: 'WAIT', name: '대기', n: cnt.WAIT }, { k: 'FUTURE', name: '투입 예정', n: cnt.FUTURE }, { k: 'SOON', name: '철수 임박', n: cnt.SOON }], PP_CHK, people);
	var $dl = $('#pfTechList');
	if ($dl.children().length !== Object.keys(techs).length) $dl.empty().append(Object.keys(techs).sort().map(function(t) { return $('<option>').val(t); }));
	var $b = $('#ppBody').empty();
	var byRel = PP_SORT === 'rel' && !!CUR_SQ;
	$('#ppSort button').each(function() { $(this).attr('aria-pressed', $(this).data('sort') === PP_SORT); });
	$('#ppSort').prop('hidden', !CUR_SQ);
	rows.sort(function(a, b) { return (byRel ? b.rel.score - a.rel.score : 0) || boChipRank('#ppChips', a.st.k) - boChipRank('#ppChips', b.st.k) || String(a.s.STAFF_NM).localeCompare(b.s.STAFF_NM); });
	rows.forEach(function(x) { $b.append(personRow(x.s, x.st, x.rel)); });
	if (!rows.length) boEmpty($b, '고른 조건에 해당하는 사람이 없습니다.');
	$('#ppCnt').text(rows.length);
}
// 관련도: 지금 열린 모집(CUR_SQ)과 얼마나 맞는지. 요구 기술 하나에 3, 등급 2, 근무지 2(「전지역·상관없음」은 1), 프로필 2, 대기 1·투입 예정 -1
function lv(t) { var o = {}; String(t || '').replace(/[초중고특]/g, function(c) { o[c] = 1; }); return o; }
function relOf(s, st) {
	var r = CUR_SQ && recruitOf(CUR_SQ), out = { score: 0, max: 1, why: [], tech: {} };
	if (!r) return out;
	var mine = (s.TECHS || []).map(techKey), need = String(r.SKILLS || '').split(/[,/·\s\-+&]+/).map(function(x) { return $.trim(x); }).filter(Boolean);
	// Spring·SpringBoot·Spring Framework, React·ReactJS 는 같은 기술로(Java 와 JavaScript 는 다름)
	function same(a, b) { var x = function(k) { return k.replace(/(boot|framework|mvc|js)$/, ''); }; return !!a && x(a) === x(b); }
	var hit = need.filter(function(n) { var k = techKey(n); return mine.some(function(m) { return same(m, k); }); });
	var names = (s.TECHS || []).filter(function(t) { var k = techKey(t); return hit.some(function(n) { return same(k, techKey(n)); }); });
	names.forEach(function(t) { out.tech[techKey(t)] = 1; });
	out.score += hit.length * 3; out.max = need.length * 3 + 2 + 2 + 2 + 1;
	if (hit.length) out.why.push('기술 ' + names.join('·'));
	var need2 = lv(r.GRADE_TXT), me2 = lv(s.GRADE_NM);
	if (Object.keys(me2).some(function(k) { return need2[k]; })) { out.score += 2; out.why.push('등급 ' + s.GRADE_NM); }
	var wish = String(s.WISH_LOC || '').replace(/\s/g, ''), area = String(r.WORK_AREA || '').split(/[\s,/·()]+/).map(function(w) { return w.replace(/(역|상주|근무|인근|부근)$/, ''); }).filter(function(w) { return w.length >= 2; });
	var place = area.filter(function(w) { return wish.indexOf(w) >= 0; })[0];
	if (place) { out.score += 2; out.why.push('지역 ' + place); }
	else if (/전지역|전체가능|상관없|어디든/.test(wish)) { out.score += 1; out.why.push('지역 무관'); }
	if (profilesOf(s.STAFF_SQ).length) out.score += 2;
	out.score += st.k === 'WAIT' ? 1 : st.k === 'FUTURE' ? -1 : 0;
	return out;
}
// JAVA·Java·Spring Boot·SpringBoot 처럼 표기만 다른 기술을 같게 본다(서버 StaffCareerService.techKey 와 같은 규칙)
function techKey(t) { return String(t || '').toLowerCase().replace(/[\s\-_.]/g, ''); }
// 연차: 실경력(예: 4년2개월, 신입)을 읽고, 없거나 못 읽으면 수행이력 첫 시작월부터 센다. y 는 년(소수), 못 정하면 null
function career(s) {
	var t = $.trim(s.REAL_CAREER || ''), m;
	if (/신입|없음/.test(t)) return { y: 0, label: '신입' };
	if ((m = /(\d+)\s*년(?:\s*(\d+)\s*개월)?|(\d+)\s*개월/.exec(t))) return { y: m[3] ? m[3] / 12 : +m[1] + (m[2] ? m[2] / 12 : 0), label: t };
	if (s.FIRST_YM) {
		var d = new Date(), mon = (d.getFullYear() - +s.FIRST_YM.substring(0, 4)) * 12 + d.getMonth() + 1 - +s.FIRST_YM.substring(5, 7);
		if (mon >= 0) return { y: mon / 12, label: '약 ' + (mon >= 12 ? Math.floor(mon / 12) + '년' : mon + '개월'), guess: true };
	}
	return { y: null, label: t };
}
function personRow(s, st, rel) {
	var has = profilesOf(s.STAFF_SQ).length > 0, apps = activeAppsOfStaff(s.STAFF_SQ), c = career(s), techs = s.TECHS || [];
	rel = rel || { score: 0, max: 1, why: [], tech: {} };
	var ps = profilesOf(s.STAFF_SQ);
	var $tr = $('<tr>').attr({ draggable: has, 'data-staff': s.STAFF_SQ }).toggleClass('noprof', !has);
	// 마우스를 올리면 잘린 정보까지 한 번에 보인다
	$tr.attr('title', [s.STAFF_NM + ' (' + [s.POSITION_NM, s.DEPT_NM, s.GRADE_NM].filter(Boolean).join(' · ') + ')', '연차: ' + (c.label || '-'), '지역: ' + (s.WISH_LOC || '-'), '주요기술: ' + (techs.join(', ') || '-'),
		'상태: ' + st.label + (st.row && st.k !== 'WAIT' ? ' · ' + (st.row.CLIENT_NM || '') : ''), '프로필: ' + (has ? ps.map(function(p) { return (p.VER_KIND === 'EDIT' ? '가필 v' : '순정 v') + p.VER_NO; }).join(', ') : '없음'),
		CUR_SQ ? '관련도: ' + (rel.why.join(' · ') || '맞는 항목 없음') : '', has ? '모집 상세에서 줄을 누르거나 왼쪽에 끌어 놓으면 지원' : '프로필이 없어 지원할 수 없어요'].filter(Boolean).join('\n'));
	var $nm = $('<td>').append(nameEl(s, has)).append($('<div class="sub">').text([s.POSITION_NM, s.DEPT_NM].filter(Boolean).join(' · ')))
		.append($('<div class="mt-1">').append(has ? $('<span class="rc-prof-ok">✓ 프로필</span>').add(verChips(s.STAFF_SQ)) : verChips(s.STAFF_SQ)));
	if (CUR_SQ) {
		var dots = Math.max(0, Math.min(4, Math.round(4 * rel.score / rel.max)));
		$nm.append($('<div class="rc-rel">').append($('<b>').text('관련 ' + '●●●●'.substring(0, dots) + '○○○○'.substring(dots))).append(rel.why.length ? $('<span>').text(' ' + rel.why.join(' · ')) : ''));
	}
	$tr.append($nm);
	$tr.append($('<td>').append($('<span class="rc-yr">').text(c.label || '-')).append(s.GRADE_NM ? $('<div class="sub">').text(s.GRADE_NM) : ''));
	$tr.append($('<td>').append(s.WISH_LOC ? $('<span class="rc-loc">').text(s.WISH_LOC) : $('<span class="sub">-</span>')));
	$tr.append($('<td>').append(techs.map(function(t) { return $('<span class="rc-tk">').toggleClass('on', !!rel.tech[techKey(t)]).text(t); })));
	var $st = $('<td>').append($('<span class="rc-pill">').addClass(st.k === 'SOON' ? 'warn' : st.k === 'FUTURE' ? 'FILLED' : '').text(st.label)).append(st.row && st.k !== 'WAIT' ? $('<div class="sub">').text(st.row.CLIENT_NM || '') : '');
	apps.forEach(function(a) {
		var r = recruitOf(a.RECRUIT_SQ);
		$st.append($('<div class="sub">').append($('<a href="#">').text('지원: ' + (r ? r.CLIENT_NM || '(고객사)' : '') + ' · ' + STEP_NM[a.STEP_CD] + (a.INTV_DT && a.STEP_CD === 'INTV' ? ' 🎤' + md(a.INTV_DT) : '')).on('click', function(e) { e.preventDefault(); e.stopPropagation(); detail(a.RECRUIT_SQ); })));
	});
	$tr.append($st);
	dragSource($tr, s.STAFF_SQ, has);
	return $tr;
}
// 이름을 누르면 인사카드를 이 화면 위에 띄운다(홈 일정 팝업과 같은 ?embed=1&popup=1 틀). 닫으면 다시 불러와 프로필을 새로 그린다
function nameEl(s, has) {
	var $b = $('<b>').text((has ? '⠿ ' : '') + s.STAFF_NM);
	if (!D.canStaff) return $b;
	return $('<button type="button" class="rc-who">').attr('title', has ? '인사카드 열기' : '인사카드 › 수행이력에서 프로필 등록').append($b)
		.on('click', function(e) { e.stopPropagation(); staffPop(s.STAFF_SQ, !has); });
}
function staffPop(sq, career) {
	var $wait = $('<div class="rc-pop-wait" role="status">인사카드 불러오는 중…</div>').appendTo('body');
	var $f = $('<iframe class="rc-pop" title="인사카드">').attr('src', '/admin/staff/openStaffList.do?STAFF_SQ=' + sq + (career ? '&TAB=CAREER' : '') + '&embed=1&popup=1').appendTo('body');
	function done() { $(window).off('message.rcpop'); $f.remove(); $wait.remove(); }
	$(window).off('message.rcpop').on('message.rcpop', function(m) {
		var d = m.originalEvent.data;
		if (!d || !d.boPopup || m.originalEvent.source !== $f[0].contentWindow) return;
		if (d.boPopup === 'open') { $wait.remove(); $f[0].focus(); }
		else if (d.boPopup === 'close') { done(); load(); }
		else if (d.boPopup === 'empty') { done(); bootbox.alert('인사카드를 열 수 없어요(퇴사자이거나 직원관리 권한이 없음).'); }
	});
}
function dragSource($el, staffSq, ok) {
	if (!ok && D.canStaff) { $el.on('click', function() { staffPop(staffSq, true); }); return; }
	if (!ok) { $el.on('click', function() { bootbox.alert('저장된 수행이력 프로필이 없어 지원할 수 없어요. 인사카드 › 수행이력에서 「새 버전으로 저장」을 먼저 해 주세요.'); }); return; }
	$el.attr('draggable', true).on('dragstart', function(e) { e.originalEvent.dataTransfer.setData('text/plain', 'staff:' + staffSq); e.originalEvent.dataTransfer.effectAllowed = 'copy'; $('body').addClass('rc-dragging'); })
		.on('dragend', function() { $('body').removeClass('rc-dragging'); })
		.on('click', function(e) { var sq = $('#rcDetail').data('sq'); if (sq && !$(e.target).closest('a, button').length) applyDialog(sq, staffSq); }); // 상세 팝업 안에서 줄을 누르면 그 모집에 지원
}
function dropTarget($el, recruitSq) {
	$el.on('dragover', function(e) { if (!dragKind(e)) return; e.preventDefault(); $el.addClass('over'); })
		.on('dragleave drop', function() { $el.removeClass('over'); })
		.on('drop', function(e) {
			var v = e.originalEvent.dataTransfer.getData('text/plain') || '';
			if (v.indexOf('staff:') !== 0) return;
			e.preventDefault();
			e.stopPropagation(); // 상세 팝업은 안쪽(지원자 칸)과 바깥(모집 정보 전체)이 둘 다 받으므로 한 번만
			$('body').removeClass('rc-dragging');
			$el.parents('.over').removeClass('over');
			applyDialog(recruitSq, v.substring(6));
		});
}
function dragKind(e) { var t = e.originalEvent.dataTransfer.types; return t && [].indexOf.call(t, 'text/plain') >= 0; }

// 전체 직원에서 찾기(투입 중 포함)
function findBox() {
	var $in = $('#ppFind'), $list = $('#ppFindList');
	$in.on('input focus', function() {
		var q = $.trim($in.val());
		$list.empty().prop('hidden', !q);
		if (!q || !D) return;
		D.staff.filter(function(s) { return String(s.STAFF_NM).indexOf(q) >= 0; }).slice(0, 30).forEach(function(s) {
			var st = personState(s.STAFF_SQ), has = profilesOf(s.STAFF_SQ).length > 0;
			var $it = $('<div class="it">').append(nameEl(s, has)).append($('<span class="rc-yr small">').text(career(s).label || '')).append($('<span class="rc-pill">').toggleClass('FILLED', st.k === 'ACTIVE').text(st.label))
				.append($('<span class="rc-note">').text(st.row && st.k !== 'WAIT' ? (st.row.CLIENT_NM || '') + (st.row.END_DT ? ' · ~' + st.row.END_DT : '') : '')).append($('<div style="width:100%">').append(verChips(s.STAFF_SQ)));
			dragSource($it, s.STAFF_SQ, has);
			$list.append($it);
		});
		if (!$list.children().length) $list.append('<div class="it text-muted">찾는 직원이 없습니다(재직·대기 직원만)</div>');
	});
	$(document).on('click', function(e) { if (!$(e.target).closest('.rc-find').length) $list.prop('hidden', true); });
	$in.on('keydown', function(e) { if (e.key === 'Escape') { $in.val(''); $list.prop('hidden', true); } });
}

// ── 모집 목록 ──
function saleNm(r) { return r.SALE_PARTNER_NM || r.SALE_PARTNER_TXT || ''; }
// 등급 글자 → 칩 값. 「초급~고급」은 사이(중급)도 든 것으로 본다
function gradesOf(t) {
	var order = '초중고특', has = Object.keys(lv(t)).map(function(c) { return order.indexOf(c); }).sort();
	if (!has.length) return ['NONE'];
	return order.split('').filter(function(c, i) { return has.indexOf(i) >= 0 || (/[~∼～]/.test(t) && i > has[0] && i < has[has.length - 1]); });
}
// 띄어쓰기·대소문자 없이 찾고, 쉼표로 나누면 하나라도 들어 있으면 된다
function hit(v, sel) {
	var ws = String($(sel).val() || '').split(',').map(techKey).filter(Boolean), k = techKey(v);
	return !ws.length || ws.some(function(w) { return k.indexOf(w) >= 0; });
}
function between(d, a, b) { a = $(a).val(); b = $(b).val(); return !(a || b) || (!!d && (!a || d >= a) && (!b || d <= b)); }
// 지원자 이름·인터뷰 상태에 맞는 지원인가(달력의 인터뷰도 이걸로 거른다)
function apOn() { return !!($.trim($('#fStaff').val()) || $('#fIntv').val()); }
function apHit(a) { var st = $('#fIntv').val(); return hit(a.STAFF_NM, '#fStaff') && (!st || (!!a.INTV_DT && intvState(a)[1] === st)); }
function detHit(r) {
	return gradesOf(r.GRADE_TXT).some(function(g) { return GR_CHK[g]; }) && hit(r.WORK_AREA, '#fArea') && hit(r.SKILLS, '#fSkill') && hit(r.PREFER, '#fPrefer') && hit(r.MGR_NM, '#fMgr') && hit(r.PRICE_TXT, '#fPrice') && hit(r.MEMO, '#fMemo')
		&& (!$('#fSale').val() || saleNm(r) === $('#fSale').val()) && between(r.START_DT, '#fStart1', '#fStart2') && between(r.CLOSE_DT, '#fClose1', '#fClose2') && between(r.REG_D, '#fReg1', '#fReg2')
		&& (!apOn() || appsOf(r.RECRUIT_SQ).some(apHit));
}
function filtered() {
	var q = $.trim($('#rcFind').val()).toLowerCase();
	return D.recruits.filter(function(r) {
		if (ST_CHK.MISS && !missing(r).length) return false;
		if (!ST_CHK[r.STATUS_CD] || !detHit(r)) return false;
		return !q || [r.CLIENT_NM, r.PRJ_NM, r.SKILLS, r.WORK_AREA, r.SALE_PARTNER_NM].join(' ').toLowerCase().indexOf(q) >= 0;
	}).sort(function(a, b) { return boChipRank('#stChips', a.STATUS_CD) - boChipRank('#stChips', b.STATUS_CD); }); // 상태 칩 순서대로(끌어 바꾼 순서, 안 바꿨으면 기본 칩 순서)
}
function render() {
	if (!D) return;
	var cnt = { MISS: 0 };
	D.recruits.forEach(function(r) { cnt[r.STATUS_CD] = (cnt[r.STATUS_CD] || 0) + 1; if (missing(r).length) cnt.MISS++; });
	boChips('#stChips', Object.keys(STATUS).map(function(k) { return { k: k, name: STATUS[k], n: cnt[k] || 0 }; }).concat(['<span class="mx-1 text-muted">|</span>', { k: 'MISS', name: '⚠ 확인 필요만', n: cnt.MISS, cls: 'alert' }]), ST_CHK, render);
	boChips('#grChips', Object.keys(GRADES).map(function(k) { return { k: k, name: GRADES[k] }; }), GR_CHK, render);
	$('.rc-views button').each(function() { $(this).attr('aria-pressed', $(this).data('view') === VIEW); });
	var list = filtered(), $m = $('#rcMain').empty();
	$m.append($('<h3>').text('모집 ' + list.length));
	if (!D.recruits.length) { $m.append('<div class="cal-empty p-4 text-center text-muted">모집이 없습니다. 「+ 모집 등록」에 고객사 요청 원문을 붙여 넣어 등록해 주세요.</div>'); return; }
	({ card: viewCards, table: viewTable, board: viewBoard, cal: viewCal, tl: viewTimeline })[VIEW]($m, list);
}

function gradeLine(r) { return (r.GRADE_TXT || (r.HEAD_CNT ? r.HEAD_CNT + '명' : '')); }
function period(r) { return r.START_DT ? r.START_DT + ' ~ ' + (r.END_DT || '(미정)') : (r.PERIOD_TXT || ''); }
function joinedCnt(r) { return appsOf(r.RECRUIT_SQ).filter(function(a) { return a.STEP_CD === 'JOIN'; }).length; }
function closeLeft(r) { return r.CLOSE_DT ? days(today(), r.CLOSE_DT) : null; }
function stepSummary(r) {
	var c = {};
	appsOf(r.RECRUIT_SQ).forEach(function(a) { if (a.STEP_CD !== 'DROP') c[a.STEP_CD] = (c[a.STEP_CD] || 0) + 1; });
	return STEPS.filter(function(s) { return c[s[0]]; }).map(function(s) { return s[1] + ' ' + c[s[0]]; }).join(' · ');
}
function q(v) { return v === null || v === undefined || v === '' ? $('<span class="rc-q">? 미입력</span>') : document.createTextNode(v); }

function card(r, compact) {
	var miss = missing(r), apps = appsOf(r.RECRUIT_SQ), head = Number(r.HEAD_CNT || 0), joined = joinedCnt(r), left = closeLeft(r);
	var $c = $('<div class="rc-card" tabindex="0" role="button">').attr('data-sq', r.RECRUIT_SQ).toggleClass('miss', miss.length > 0).toggleClass('done', r.STATUS_CD === 'FILLED' || r.STATUS_CD === 'CLOSED');
	var $top = $('<div class="d-flex align-items-center flex-wrap" style="gap:4px">').append($('<span class="rc-pill">').addClass(r.STATUS_CD).text(STATUS[r.STATUS_CD]));
	if (miss.length) $top.append($('<span class="rc-pill warn">').text('⚠ 확인 필요 ' + miss.length).attr('title', miss.map(function(m) { return m[1]; }).join(', ')));
	if (left !== null && r.STATUS_CD !== 'CLOSED') $top.append($('<span class="rc-pill">').toggleClass('bad', left <= 3).text(left >= 0 ? '마감 D-' + left : '마감 지남'));
	if (r.FROM_CAL === 'Y') $top.append($('<span class="rc-fromcal" title="구글 캘린더에서 가져온 모집">📅 캘린더</span>'));
	$top.append($('<span class="ml-auto rc-note">').text(md(r.REG_D)));
	$c.append($top).append($('<div class="cl">').append(q(r.CLIENT_NM))).append($('<div class="pj">').append(r.PRJ_NM ? document.createTextNode(r.PRJ_NM) : $('<span class="rc-q">사업명 — 못 읽음</span>')));
	if (!compact) {
		var $dl = $('<dl>');
		function row(k, v) { $dl.append($('<dt>').text(k)).append($('<dd>').append(v)); }
		row('등급·인원', $('<b>').append(q(gradeLine(r))));
		row('투입', q(period(r)));
		row('근무지', q(r.WORK_AREA));
		row('단가', r.PRICE_TXT === '🔒' ? '🔒 권한자만' : q(r.PRICE_TXT));
		if (r.SKILLS) row('기술', $('<span>').append(String(r.SKILLS).split(/[,/·]/).filter(function(s) { return $.trim(s); }).map(function(s) { return $('<span class="rc-sk">').text($.trim(s)); })));
		row('매출처', r.SALE_PARTNER_SQ ? document.createTextNode(r.SALE_PARTNER_NM || partnerName(r.SALE_PARTNER_SQ)) : $('<span class="rc-q">').text('? ' + (r.SALE_PARTNER_TXT ? '"' + r.SALE_PARTNER_TXT + '" — 거래처 목록에 없음' : '미입력')));
		if (Number(r.FILE_CNT)) row('첨부', '📎' + r.FILE_CNT);
		$c.append($dl);
	}
	$c.append($('<div class="rc-prog">').append($('<i>').css({ width: (head ? Math.min(100, joined * 100 / head) : 0) + '%', background: r.STATUS_CD === 'FILLED' ? '#2f9e44' : '' })));
	$c.append($('<div class="rc-mini">').append($('<span>').text('지원 ' + apps.filter(function(a) { return a.STEP_CD !== 'DROP'; }).length + ' · 충원 ' + joined + '/' + (head || '?'))).append($('<span>').text(stepSummary(r))));
	apps.filter(function(a) { return a.STEP_CD !== 'DROP'; }).forEach(function(a) {
		$c.append($('<div class="rc-app">').append($('<b>').text(a.STAFF_NM)).append(stepChip(a)));
	});
	$c.append(addBtn(r.RECRUIT_SQ));
	$c.on('click', function(e) { if (!$(e.target).closest('button, a').length) detail(r.RECRUIT_SQ); }).on('keydown', function(e) { if (e.key === 'Enter' && e.target === this) detail(r.RECRUIT_SQ); });
	dropTarget($c, r.RECRUIT_SQ);
	return $c;
}

function viewCards($m, list) {
	var $g = $('<div class="rc-cards">');
	list.forEach(function(r) { $g.append(card(r)); });
	$m.append($g);
	if (!list.length) $m.append('<div class="text-muted p-3">고른 조건에 맞는 모집이 없습니다.</div>');
}
function viewTable($m, list) {
	var $t = $('<table class="table table-sm table-hover" id="rcTable" data-no-card>').append('<thead><tr><th scope="col">상태</th><th scope="col">확인</th><th scope="col">고객사</th><th scope="col">사업명</th><th scope="col">등급·인원</th><th scope="col">투입</th><th scope="col">근무지</th><th scope="col">단가</th><th scope="col">기술</th><th scope="col">매출처</th><th scope="col">지원/충원</th><th scope="col">진행</th><th scope="col">마감</th><th scope="col">등록일</th></tr></thead>');
	var $b = $('<tbody>').appendTo($t);
	list.forEach(function(r) {
		var miss = missing(r), left = closeLeft(r), apps = appsOf(r.RECRUIT_SQ).filter(function(a) { return a.STEP_CD !== 'DROP'; });
		var $tr = $('<tr style="cursor:pointer">').on('click', function(e) { if (!$(e.target).closest('button, a').length) detail(r.RECRUIT_SQ); });
		$tr.append($('<td>').append($('<span class="rc-pill">').addClass(r.STATUS_CD).text(STATUS[r.STATUS_CD])));
		$tr.append($('<td>').append(miss.length ? $('<span class="rc-pill warn">').text('⚠ ' + miss.length) : ''));
		[r.CLIENT_NM, r.PRJ_NM, gradeLine(r), period(r), r.WORK_AREA, r.PRICE_TXT, r.SKILLS, r.SALE_PARTNER_NM || r.SALE_PARTNER_TXT].forEach(function(v) { $tr.append($('<td>').append(q(v))); });
		$tr.append($('<td>').text(apps.length + ' · ' + joinedCnt(r) + '/' + (r.HEAD_CNT || '?')));
		$tr.append($('<td>').append(apps.map(function(a) { return $('<div class="text-nowrap">').append(document.createTextNode(a.STAFF_NM + ' ')).append(stepChip(a)); })).append(addBtn(r.RECRUIT_SQ)));
		$tr.append($('<td>').text(left === null ? '' : left >= 0 ? 'D-' + left : '지남'));
		$tr.append($('<td>').text(r.REG_D || ''));
		dropTarget($tr, r.RECRUIT_SQ);
		$b.append($tr);
	});
	if (!list.length) boEmpty($b, '고른 조건에 맞는 모집이 없습니다.');
	$m.append($('<div class="table-responsive">').append($t));
}
// 상태 보드: 칸 사이로 끌면 모집 상태가 바뀐다
function viewBoard($m, list) {
	var $g = $('<div class="rc-board">');
	Object.keys(STATUS).forEach(function(k) {
		var items = list.filter(function(r) { return r.STATUS_CD === k; });
		var $col = $('<div class="rc-bcol">').append($('<div class="mb-2">').append($('<span class="rc-pill">').addClass(k).text(STATUS[k] + ' ' + items.length)));
		items.forEach(function(r) {
			var $c = card(r, true).attr('draggable', true).on('dragstart', function(e) { e.originalEvent.dataTransfer.setData('text/plain', 'recruit:' + r.RECRUIT_SQ); });
			$col.append($c);
		});
		$col.on('dragover', function(e) { e.preventDefault(); $col.addClass('over'); }).on('dragleave drop', function() { $col.removeClass('over'); }).on('drop', function(e) {
			var v = e.originalEvent.dataTransfer.getData('text/plain') || '';
			if (v.indexOf('recruit:') !== 0) return;
			e.preventDefault();
			hrPost('/admin/recruit/statusData.do', { RECRUIT_SQ: v.substring(8), STATUS_CD: k }, function() { load(); });
		});
		$g.append($col);
	});
	$m.append($('<div class="rc-note mb-2">').text('모집 카드를 옆 칸으로 끌면 상태가 바뀌어요. 지원자는 카드를 눌러 상세 팝업 오른쪽 대기자에서 추가해요.')).append($('<div class="rc-board-wrap" style="overflow:auto">').append($g));
}
// 달력: 인터뷰·모집 등록일
function ymdOf(d) { return d.getFullYear() + '-' + ('0' + (d.getMonth() + 1)).slice(-2) + '-' + ('0' + d.getDate()).slice(-2); }
function viewCal($m, list) {
	var base = calDay || today(), y = +base.substring(0, 4), mo = +base.substring(5, 7), bd = new Date(y, mo - 1, +base.substring(8, 10));
	var WD = ['일', '월', '화', '수', '목', '금', '토'];
	// 보이는 기간 [from, to] 과 달력 첫 칸(월요일)
	var first = calMode === 'month' ? new Date(y, mo - 1, 1) : bd, start = new Date(first);
	if (calMode !== 'day') start.setDate(start.getDate() - ((first.getDay() + 6) % 7));
	var from, to;
	if (calMode === 'month') { from = ymdOf(new Date(y, mo - 1, 1)); to = ymdOf(new Date(y, mo, 0)); }
	else { from = ymdOf(start); var e = new Date(start); e.setDate(e.getDate() + (calMode === 'week' ? 6 : 0)); to = ymdOf(e); }
	if (calPick && (calPick < from || calPick > to)) calPick = null;
	// 날짜마다 인터뷰(시간순, 위)와 모집(등록일에만 고객사 이름. 마감·투입 시작은 「즉시」가 1일로 들어가 몰려 보여 뺌)
	var ev = {};
	function day(d) { d = d.substring(0, 10); return ev[d] = ev[d] || { intv: [], order: [] }; }
	// 모집 일정 아래 지원자 한 줄(이름 단계, 탈락 제외)
	function apLine(sq) {
		var ap = appsOf(sq).filter(function(a) { return a.STEP_CD !== 'DROP'; });
		if (!ap.length) return null;
		var txt = '👤 ' + ap.map(function(a) { return a.STAFF_NM + ' ' + STEP_NM[a.STEP_CD]; }).join(' · ');
		return $('<span class="ev-ap">').text(txt).attr('title', txt).on('click', function(e) { e.stopPropagation(); detail(sq); });
	}
	list.forEach(function(r) {
		if (r.REG_D) day(r.REG_D).order.push(r.RECRUIT_SQ);
		appsOf(r.RECRUIT_SQ).forEach(function(a) { if (a.INTV_DT && apHit(a)) day(a.INTV_DT).intv.push({ a: a, r: r }); }); // 탈락한 인터뷰도 「탈락」으로 남긴다
	});
	// ‹ › 는 보기 단위만큼 이동
	function move(n) { var d = new Date(bd); if (calMode === 'month') { d = new Date(y, mo - 1 + n, 1); } else d.setDate(d.getDate() + n * (calMode === 'week' ? 7 : 1)); calDay = ymdOf(d); calPick = null; render(); }
	var title = calMode === 'month' ? y + '년 ' + mo + '월' : calMode === 'week' ? from.substring(5).replace('-', '/') + ' ~ ' + to.substring(5).replace('-', '/') : y + '년 ' + mo + '월 ' + bd.getDate() + '일 (' + WD[bd.getDay()] + ')';
	// 달력에 보일 것: 건수는 보이는 기간 것(꺼도 그대로 센다)
	var n = { reg: 0, intv: 0 }, $show = $('<div class="rc-chips d-flex ml-auto" id="calShow" style="gap:4px" role="group" aria-label="달력에 보일 것">');
	Object.keys(ev).forEach(function(k) { if (k >= from && k <= to) { n.reg += ev[k].order.length; n.intv += ev[k].intv.length; } });
	boChips($show, [{ k: 'reg', name: '📋 모집', n: n.reg }, { k: 'intv', name: '🎤 인터뷰', n: n.intv }], CAL_CHK, function() {
		localStorage.setItem('rc:calReg', CAL_CHK.reg ? 'Y' : 'N'); localStorage.setItem('rc:calIntv', CAL_CHK.intv ? 'Y' : 'N');
		render();
	}).find('.pl-all').remove(); // 칩이 둘뿐이라 전체 선택은 뺀다
	Object.keys(ev).forEach(function(k) { if (!CAL_CHK.reg) ev[k].order = []; if (!CAL_CHK.intv) ev[k].intv = []; });
	var $modes = $('<div class="btn-group btn-group-sm" role="group" aria-label="달력 보기">');
	[['month', '월'], ['week', '주'], ['day', '일']].forEach(function(x) {
		$modes.append($('<button type="button" class="btn">').addClass(calMode === x[0] ? 'btn-primary' : 'btn-outline-secondary').attr('aria-pressed', calMode === x[0]).text(x[1]).on('click', function() {
			calMode = x[0]; localStorage.setItem('rc:calMode', calMode);
			if (calPick) calDay = calPick; // 고른 날짜가 있으면 그 날짜 기준으로
			render();
		}));
	});
	var unit = { month: '달', week: '주', day: '날' }[calMode];
	var $nav = $('<div class="d-flex flex-wrap align-items-center mb-2" style="gap:6px">')
		.append($('<button type="button" class="btn btn-sm btn-outline-secondary">‹</button>').attr('aria-label', '이전 ' + unit).on('click', function() { move(-1); }))
		.append($('<b>').text(title))
		.append($('<button type="button" class="btn btn-sm btn-outline-secondary">›</button>').attr('aria-label', '다음 ' + unit).on('click', function() { move(1); }))
		.append($('<button type="button" class="btn btn-sm btn-link">').text(calMode === 'month' ? '이번 달' : calMode === 'week' ? '이번 주' : '오늘').on('click', function() { calDay = null; calPick = null; render(); }))
		.append($show).append($modes);
	var cols = calMode === 'day' ? 1 : 7, rows = calMode === 'month' ? 6 : 1;
	var $hr = $('<tr>');
	for (var h = 0; h < cols; h++) { var hd = new Date(start); hd.setDate(start.getDate() + h); $hr.append($('<th>').text(calMode === 'month' ? WD[hd.getDay()] : (hd.getMonth() + 1) + '/' + hd.getDate() + ' (' + WD[hd.getDay()] + ')')); }
	var $t = $('<table class="rc-cal">').addClass('m-' + calMode).append($('<thead>').append($hr)), $b = $('<tbody>').appendTo($t), t = today();
	for (var w = 0; w < rows; w++) {
		var $tr = $('<tr>');
		for (var i = 0; i < cols; i++) {
			var d = new Date(start); d.setDate(start.getDate() + w * 7 + i);
			var key = ymdOf(d);
			var label = (d.getMonth() + 1) + '월 ' + d.getDate() + '일';
			// 날짜 숫자를 누르면 오른쪽 목록이 그날로 좁혀지고(다시 누르면 풀림), 빈 곳은 지금처럼 그 날짜로 모집 등록
			var $td = $('<td>').toggleClass('out', calMode === 'month' && d.getMonth() !== mo - 1).toggleClass('today', key === t).toggleClass('pick', key === calPick).attr('title', label + ' · 날짜를 누르면 오른쪽 목록을 그날로 · 빈 곳을 누르면 이 날짜로 모집·인터뷰 등록')
				.append($('<div>').append($('<button type="button" class="rc-day-no">').text(calMode === 'month' ? d.getDate() : '').attr('aria-label', label + ' 목록 보기').attr('aria-pressed', key === calPick)).append($('<button type="button" class="rc-day-add">+</button>').attr('aria-label', label + ' 모집·인터뷰 등록')));
			(function(key) { $td.on('click', function(e) {
				if ($(e.target).closest('.rc-day-no').length) { calPick = calPick === key ? null : key; return render(); }
				if (!$(e.target).closest('.ev, .ev-ap, .ev-card').length) addDialog(key);
			}); })(key);
			var x = ev[key];
			if (x) {
				x.intv.sort(function(p, q) { return p.a.INTV_DT.localeCompare(q.a.INTV_DT); }).forEach(function(v) {
					var is = intvState(v.a), sum = noteSummary(noteOf(v.a)), tip = '🎤 인터뷰 ' + v.a.INTV_DT.substring(11, 16) + ' · ' + is[1] + ' · ' + v.a.STAFF_NM + ' · ' + (v.r.CLIENT_NM || '') + ' ' + (v.r.PRJ_NM || '') + (v.a.INTV_PLACE ? ' · ' + v.a.INTV_PLACE : '') + (sum ? '\n📝 ' + sum : '');
					var ck = chkOf(v.a);
					$td.append($('<span class="ev intv">').addClass(is[0]).toggleClass('bad', !!(ck.absent || ck.late)).attr('title', tip).append($('<b>').text(v.a.INTV_DT.substring(11, 16))).append(document.createTextNode(' 🎤 ' + v.a.STAFF_NM + ' ')).append($('<i class="ist">').addClass(is[0]).text(is[1])).append(' ').append($('<small>').text(v.r.CLIENT_NM || '')).append(v.a.LINK_SUBMIT_DT ? $('<b class="rc-selfev">').text(' 📝 제출' + (selfNew(v.a) ? ' ●' : '')) : '')
						.on('click', function() { noteDialog(v.a); })); // 달력 인터뷰는 바로 기록 창(본인 제출이면 보기)
				});
				// 모집은 「📋 모집 N건」 아래 카드로 펼쳐 두고, 누르면 그 날만 접는다(일 보기는 늘 펼침). 인터뷰가 먼저 눈에 들어오게
				var open = calMode === 'day' || calOpen[key] !== false; // 기본은 펼침, 접은 날짜만 false
				if (x.order.length) (function(key) { $td.append($('<button type="button" class="ev fold">').attr('aria-expanded', !!open).text('📋 모집 ' + x.order.length + '건 ' + (open ? '▴' : '▾')).on('click', function() { calOpen[key] = !open; render(); })); })(key);
				if (open) x.order.forEach(function(sq) {
					// 회사 이름만으로는 헷갈려 사업명(앞 18자)·등급을 붙인다. 마우스를 올리면 전체·기간·근무지
					var r = recruitOf(sq), pj = String(r.PRJ_NM || ''), txt = [r.CLIENT_NM || '모집', pj.length > 18 ? pj.substring(0, 18) + '…' : pj, gradeLine(r)].filter(Boolean).join(' · ');
					// 모집 한 건 = 인터뷰처럼 카드 하나(모집 줄 + 👤 지원자 줄)
					var $card = $('<div class="ev-card">').appendTo($td);
					$card.append($('<span class="ev reg">').text(txt).attr('title', ['모집 등록 · ' + (r.CLIENT_NM || '') + ' ' + pj, gradeLine(r), period(r) && '투입 ' + period(r), r.WORK_AREA && '근무지 ' + r.WORK_AREA].filter(Boolean).join('\n')).on('click', function() { detail(sq); }));
					$card.append(apLine(sq));
				});
			}
			$tr.append($td);
		}
		$b.append($tr);
		if (calMode === 'month' && d.getMonth() !== mo - 1 && w >= 4) break;
	}
	$m.append($('<div class="rc-calwrap">').append($('<div class="rc-calmain">').append($nav).append($t)).append(calSideList(ev, calPick ? [calPick, calPick] : [from, to])));
}
// 달력 오른쪽: 보이는 기간(또는 고른 날짜)의 모집·인터뷰를 탭으로 따로
function calSideList(ev, rg) {
	var days = Object.keys(ev).filter(function(k) { return k >= rg[0] && k <= rg[1]; }).sort(), ints = [], regs = [];
	days.forEach(function(k) {
		ev[k].intv.slice().sort(function(p, q) { return p.a.INTV_DT.localeCompare(q.a.INTV_DT); }).forEach(function(v) { ints.push(v); });
		ev[k].order.forEach(function(sq) { regs.push({ d: k, sq: sq }); });
	});
	var $p = $('<aside class="rc-calside">'), $tabs = $('<div class="rc-ntabs" role="tablist">'), $list = $('<div class="rc-sidelist">');
	$p.append($('<div class="rc-sidehd">').text(rg[0] === rg[1] ? md(rg[0]) + ' 하루' : md(rg[0]) + ' ~ ' + md(rg[1])).append(calPick ? $('<button type="button" class="btn btn-sm btn-link p-0 ml-2">날짜 풀기</button>').on('click', function() { calPick = null; render(); }) : ''));
	var side = CAL_CHK[calSide] ? calSide : calSide === 'intv' ? 'reg' : 'intv'; // 달력에서 끈 쪽 탭은 숨긴다
	[['intv', '인터뷰', ints.length], ['reg', '모집', regs.length]].forEach(function(x) {
		if (!CAL_CHK[x[0]]) return;
		$tabs.append($('<button type="button" role="tab">').attr('aria-selected', side === x[0]).append($('<span>').text(x[1])).append($('<b class="rc-ncnt">').text(x[2] || '')).on('click', function() { calSide = x[0]; render(); }));
	});
	$p.append($tabs).append($list);
	if (!CAL_CHK[side]) $list.append('<div class="rc-note p-2">위에서 「모집」이나 「인터뷰」를 켜 주세요.</div>');
	else if (side === 'intv') {
		if (!ints.length) $list.append('<div class="rc-note p-2">이 기간에 인터뷰가 없어요.</div>');
		var lastDay = '';
		ints.forEach(function(v) {
			var is = intvState(v.a), sum = noteSummary(noteOf(v.a)), dd = v.a.INTV_DT.substring(0, 10);
			// 날짜가 바뀔 때마다 「연-월-일 (요일)」 머리줄
			if (dd !== lastDay) { lastDay = dd; $list.append($('<div class="rc-sideday">').toggleClass('today', dd === today()).text(dd + ' (' + '일월화수목금토'.charAt(new Date(+dd.substring(0, 4), +dd.substring(5, 7) - 1, +dd.substring(8, 10)).getDay()) + ')')); }
			// 줄 오른쪽: 🔗 인터뷰 링크 복사, 취소(지원 기록 삭제, 투입확정은 서버가 막음)
			function act(label, title, fn) {
				return $('<span role="button" tabindex="0" class="rc-sideclose">').text(label).attr('title', title).on('click keydown', function(e) {
					if (e.type === 'keydown' && e.key !== 'Enter' && e.key !== ' ') return;
					e.stopPropagation(); e.preventDefault(); fn();
				});
			}
			var $acts = $('<span>').append(v.a.STEP_CD === 'JOIN' ? '' : act('취소', v.a.STAFF_NM + ' 지원 취소(기록을 지워 다시 지원 가능)', function() { cancelApply(v.a); })).append(act('🔗 링크', v.a.STAFF_NM + ' 님께 보낼 인터뷰 링크 복사(정보·진행 체크·기록)', function() { newLink(v.a, true); }));
			$list.append($('<button type="button" class="rc-sideitem intv">').on('click', function() { noteDialog(v.a); })
				.append($('<div>').append($acts).append($('<b>').text(v.a.INTV_DT.substring(11, 16))).append(' 🎤 ' ).append($('<b>').text(v.a.STAFF_NM)).append(' ').append($('<i class="ist">').addClass(is[0]).text(is[1])).append(v.a.LINK_SUBMIT_DT ? $('<b class="rc-selfev">').text(' 📝 제출' + (selfNew(v.a) ? ' ●' : '')) : ''))
				.append($('<div class="sub">').text([v.r.CLIENT_NM, v.r.PRJ_NM, v.a.INTV_PLACE].filter(Boolean).join(' · ')))
				.append(v.a.LINK_TOKEN && !v.a.LINK_SUBMIT_DT ? $('<div>').append(chkView(v.a, false)) : '')
				.append(sum ? $('<div class="sub">').text('📝 ' + sum) : ''));
		});
	} else {
		if (!regs.length) $list.append('<div class="rc-note p-2">이 기간에 등록된 모집이 없어요.</div>');
		regs.forEach(function(x) {
			var r = recruitOf(x.sq) || {}, ap = appsOf(x.sq).filter(function(a) { return a.STEP_CD !== 'DROP'; });
			// 「마감」은 상태만 마감으로(마감 칩이 꺼져 있으면 목록·달력에서 빠짐)
			var $close = r.STATUS_CD === 'CLOSED' ? $('<span class="rc-sideclose done">마감됨</span>') : $('<span role="button" tabindex="0" class="rc-sideclose">마감</span>').attr('aria-label', (r.CLIENT_NM || '') + ' 모집 마감').on('click keydown', function(e) {
				if (e.type === 'keydown' && e.key !== 'Enter' && e.key !== ' ') return;
				e.stopPropagation(); e.preventDefault();
				bootbox.confirm('「' + (r.CLIENT_NM || '') + ' · ' + (r.PRJ_NM || '') + '」 모집을 마감할까요?', function(ok) {
					if (ok) hrPost('/admin/recruit/statusData.do', { RECRUIT_SQ: x.sq, STATUS_CD: 'CLOSED' }, function() { hrToast('마감했어요.'); load(); });
				});
			});
			$list.append($('<button type="button" class="rc-sideitem reg">').on('click', function() { detail(x.sq); })
				.append($('<div>').append($close).append($('<b>').text(r.CLIENT_NM || '모집')).append(' · ' + (r.PRJ_NM || '')))
				.append($('<div class="sub">').text(['등록 ' + md(x.d), gradeLine(r), period(r) && '투입 ' + period(r), r.WORK_AREA].filter(Boolean).join(' · ')))
				.append(ap.length ? $('<div class="sub">').text('👤 ' + ap.map(function(a) { return a.STAFF_NM + ' ' + STEP_NM[a.STEP_CD]; }).join(' · ')) : ''));
		});
	}
	return $p;
}
// 인터뷰 상태 [클래스, 이름]: 탈락 / 통과(투입대기·확정) / 예정(앞으로) / 결과 대기(지났는데 인터뷰확정 그대로)
function intvState(a) {
	if (a.STEP_CD === 'DROP') return ['x', '탈락'];
	if (a.STEP_CD === 'JOIN_WAIT' || a.STEP_CD === 'JOIN') return ['ok', '통과'];
	if (a.STEP_CD === 'INTV_SUB') return ['sub', '결과 제출'];
	if (a.STEP_CD === 'INTV_CHK') return ['wait', '결과 확인중'];
	return a.INTV_DT.substring(0, 16) > nowYmdHm() ? ['plan', '예정'] : ['wait', '결과 대기'];
}
function nowYmdHm() { var d = new Date(); return today() + ' ' + ('0' + d.getHours()).slice(-2) + ':' + ('0' + d.getMinutes()).slice(-2); }
// 타임라인: 이번 달부터 6개월, 모집 투입 기간 막대 + 철수 임박 인원
function viewTimeline($m, list) {
	var t = today(), from = new Date(+t.substring(0, 4), +t.substring(5, 7) - 1, 1), to = new Date(from); to.setMonth(to.getMonth() + 6);
	var span = to - from;
	function pos(d) { return Math.max(0, Math.min(100, (new Date(d) - from) * 100 / span)); }
	var $g = $('<div class="rc-tl">'), $mon = $('<div class="mon">').css('grid-template-columns', 'repeat(6, 1fr)');
	for (var i = 0; i < 6; i++) { var d = new Date(from); d.setMonth(d.getMonth() + i); $mon.append($('<span>').text((d.getMonth() + 1) + '월')); }
	$g.append('<span></span>').append($mon);
	list.forEach(function(r) {
		var $trk = $('<span class="trk">').append($('<i class="now">').css('left', pos(t) + '%'));
		if (r.START_DT) {
			var l = pos(r.START_DT), rr = r.END_DT ? pos(r.END_DT) : 100;
			$trk.append($('<i class="bar">').addClass(r.STATUS_CD).toggleClass('open', !r.END_DT).css({ left: l + '%', width: Math.max(1, rr - l) + '%' }).attr('title', period(r)).on('click', function() { detail(r.RECRUIT_SQ); }));
		}
		var $nm = $('<b class="text-truncate">').text(r.CLIENT_NM || '(고객사)').attr('title', (r.CLIENT_NM || '') + ' ' + (r.PRJ_NM || '')).css('cursor', 'pointer').on('click', function() { detail(r.RECRUIT_SQ); });
		dropTarget($trk, r.RECRUIT_SQ);
		$g.append($nm).append($trk);
	});
	D.staff.forEach(function(s) {
		var st = personState(s.STAFF_SQ);
		if (st.k !== 'SOON' || !st.row || !st.row.END_DT) return;
		var $trk = $('<span class="trk" style="background:none">').append($('<i class="bar pp">').css({ left: 0, width: pos(st.row.END_DT) + '%' }).attr('title', s.STAFF_NM + ' 철수 ' + st.row.END_DT));
		$g.append($('<span class="text-success">').text(s.STAFF_NM + ' 철수')).append($trk);
	});
	$m.append($('<div class="rc-tl-wrap" style="overflow:auto">').append($g)).append('<div class="rc-note mt-2">주황 막대: 모집 투입 기간(점선 끝은 종료 미정) · 초록 얇은 막대: 30일 안에 철수하는 사람</div>');
}

// ── 지원 단계 ──
function stepChip(a) {
	var label = STEP_NM[a.STEP_CD] + (a.STEP_CD === 'INTV' && a.INTV_DT ? ' ' + md(a.INTV_DT) : '') + ' ▾';
	return $('<button type="button" class="rc-step">').addClass(a.STEP_CD).text(label).attr('aria-label', a.STAFF_NM + ' 진행 단계 ' + STEP_NM[a.STEP_CD] + ' 바꾸기').on('click', function(e) {
		e.stopPropagation();
		stepMenu($(this), a);
	});
}
function stepMenu($at, a) {
	$('.rc-menu').remove();
	var $menu = $('<div class="rc-menu" role="menu">');
	STEPS.concat([['DROP', '✕ 탈락']]).forEach(function(s) {
		$menu.append($('<button type="button" role="menuitem">').toggleClass('cur', s[0] === a.STEP_CD).text((s[0] === a.STEP_CD ? '● ' : '') + s[1]).on('click', function() { $menu.remove(); changeStep(a, s[0]); }));
	});
	if (a.STEP_CD !== 'JOIN') $menu.append($('<button type="button" role="menuitem">↺ 지원 취소 (기록 지움)</button>').on('click', function() { $menu.remove(); cancelApply(a); }));
	var o = $at.offset();
	$menu.css({ left: o.left, top: o.top + $at.outerHeight() + 2 }).appendTo('body');
	$menu.find('button').first().focus();
	setTimeout(function() { $(document).one('click', function() { $menu.remove(); }); });
	$menu.on('keydown', function(e) { if (e.key === 'Escape') { $menu.remove(); $at.focus(); } });
}
function stepper(a) {
	var idx = STEPS.map(function(s) { return s[0]; }).indexOf(a.STEP_CD);
	var $s = $('<span class="rc-stepper" role="group">').attr('aria-label', a.STAFF_NM + ' 진행 단계');
	STEPS.forEach(function(s, i) {
		$s.append($('<button type="button">').toggleClass('past', idx > i).toggleClass('now', idx === i).attr('aria-pressed', idx === i)
			.text((idx > i ? '✓ ' : idx === i ? '● ' : '') + s[1] + (s[0] === 'INTV' && a.INTV_DT && idx >= i ? ' ' + md(a.INTV_DT) + ' ' + a.INTV_DT.substring(11, 16) : ''))
			.on('click', function() { if (s[0] !== a.STEP_CD || s[0] === 'INTV' || s[0] === 'JOIN') changeStep(a, s[0]); }));
	});
	return $s;
}
function changeStep(a, step) {
	if (step === 'INTV') return interviewDialog(a);
	if (step === 'JOIN') return joinDialog(a);
	if (step === a.STEP_CD) return;
	function send(del, reason, why) {
		hrPost('/admin/recruit/stepData.do', $.extend({ APPLY_SQ: a.APPLY_SQ, STEP_CD: step, DEL_DEPLOY: del ? 'Y' : 'N', REASON: reason || '' }, why ? { WHY: why } : {}), function(res) { notes(res.result); reload(); });
	}
	function ask(del) {
		// 앞으로 잡힌 인터뷰를 접는 것이면 본인에게 취소 알림톡(사유)을 보낼지 같이 묻는다
		if (talkable(a) && (step === 'DROP' || step === 'DOC' || step === 'INTV_WAIT')) {
			var t = talkBox('본인에게 취소 알림톡 보내기', '취소 사유', WHY_CANCEL), $why = $('<input class="form-control form-control-sm" id="dropWhy" maxlength="500">'), $m = $('<div>');
			if (step === 'DROP') $m.append('<label for="dropWhy" class="small font-weight-bold mb-1">탈락 사유 (선택) <span class="rc-note">우리만 보는 기록</span></label>').append($why);
			else $m.append($('<div>').text('앞으로 잡힌 인터뷰(' + a.INTV_DT.substring(5) + ')가 취소돼요.'));
			var dlg = bootbox.dialog({ title: a.STAFF_NM + (step === 'DROP' ? ' 탈락' : ' → ' + STEP_NM[step]), message: $m.append(t.$el), onEscape: true, buttons: {
				no: { label: '닫기', className: 'btn-sm btn-outline-secondary' },
				ok: { label: step === 'DROP' ? '탈락' : '단계 바꾸기', className: 'btn-sm btn-primary', callback: function() { if (!t.ok()) return false; dlg.modal('hide'); send(del, $why.val(), t.why()); return false; } } } });
			return;
		}
		if (step !== 'DROP') return send(del);
		bootbox.prompt({ title: a.STAFF_NM + ' 탈락 사유 (선택)', inputType: 'text', callback: function(v) { if (v !== null) send(del, v); } });
	}
	if (a.STEP_CD === 'JOIN' && a.DEPLOY_SQ) {
		bootbox.dialog({ title: '투입확정을 되돌려요', message: '투입현황에 만든 「투입 예정」도 지울까요? 이미 투입일이 지나 투입 중이면 지우지 않아요.', onEscape: true, buttons: {
			cancel: { label: '취소', className: 'btn-sm btn-outline-secondary' },
			keep: { label: '남기고 바꾸기', className: 'btn-sm btn-outline-primary', callback: function() { ask(false); } },
			del: { label: '지우고 바꾸기', className: 'btn-sm btn-danger', callback: function() { ask(true); } } } });
		return;
	}
	ask(false);
}
// 지원 취소: 탈락과 달리 지원 기록을 지워 같은 사람을 다시 지원시킬 수 있다
function cancelApply(a) {
	var t = talkable(a) ? talkBox('본인에게 취소 알림톡 보내기', '취소 사유', WHY_CANCEL) : null;
	bootbox.confirm({ title: a.STAFF_NM + ' 지원 취소', message: $('<div>').html('이 지원 기록을 지워요. 나중에 다시 지원시킬 수 있고, 드라이브의 프로필 워드는 휴지통으로 가요' + (a.INTV_DT ? '. 앞으로 잡힌 인터뷰는 취소 메일이 가요' : '') + '.<br><span class="rc-note">떨어진 거라면 「탈락」을 쓰세요. 탈락은 기록이 남아요.</span>').append(t ? t.$el : ''),
		buttons: { confirm: { label: '지원 취소', className: 'btn-sm btn-danger' }, cancel: { label: '닫기', className: 'btn-sm btn-outline-secondary' } },
		callback: function(ok) { if (ok && t && !t.ok()) return false; if (ok) hrPost('/admin/recruit/cancelData.do', $.extend({ APPLY_SQ: a.APPLY_SQ }, t && t.why() ? { WHY: t.why() } : {}), function(res) { notes(res.result); hrToast(a.STAFF_NM + ' 지원을 취소했어요.'); reload(); }); } });
}
function reload() { var open = $('#rcDetail').data('sq'); load(function() { if (open) detail(open); }); }

// ── 모집 상세 ──
function detail(sq) {
	hrPost('/admin/recruit/detailData.do', { RECRUIT_SQ: sq }, function(res) {
		// 다시 열 때(저장 뒤 reload)는 애니메이션 없이 바꿔 끼운다: fade 를 빼면 동기로 닫혀 hidden 이 새 팝업보다 먼저 끝나 modal-open 이 지워지지 않는다
		var $old = $('#rcDetailModal'), swap = $old.hasClass('show'), top = $old.scrollTop();
		$('#rcSide').appendTo('#rcSideHome'); // 닫히는 팝업과 함께 지워지지 않게 먼저 빼 둔다
		if (swap) $old.removeClass('fade').modal('hide');
		bootbox.hideAll();
		var r = res.result.recruit, miss = missing(r), apps = appsOf(sq);
		var $f = $('<div id="rcDetail">').data('sq', sq);
		var $head = $('<div class="d-flex align-items-center flex-wrap mb-2" style="gap:6px">');
		var $st = $('<select class="form-control form-control-sm" style="width:auto" aria-label="모집 상태">');
		$.each(STATUS, function(k, v) { $st.append($('<option>').val(k).text(v)); });
		$st.val(r.STATUS_CD).on('change', function() { hrPost('/admin/recruit/statusData.do', { RECRUIT_SQ: sq, STATUS_CD: this.value }, reload); });
		$head.append($st);
		if (miss.length) $head.append($('<span class="rc-pill warn">').text('⚠ 확인 필요 ' + miss.length));
		$head.append($('<span class="rc-note">').text(r.REG_D + ' 등록 · ' + (r.REG_EMPLY_ID || '')));
		$f.append($head);
		// 원문(맨 위, 접고 펴기 — 펼친 상태는 이 브라우저에 기억). 글자를 끌어 선택하면 넣을 칸을 고른다
		var $raw = $('<div class="rc-raw" tabindex="0">').text(r.RAW_TEXT || '(원문 없음)'), rawOpen = false;
		try { rawOpen = localStorage.getItem('rc:rawOpen') === 'Y'; } catch (e) {}
		var $rawBox = $('<details class="rc-rawbox">').prop('open', rawOpen).append($('<summary>').text('📄 등록 원문 ' + (r.RAW_TEXT ? '(' + String(r.RAW_TEXT).split('\n').length + '줄)' : '(없음)')))
			.append($raw).append('<div class="rc-note mt-1">글자를 끌어 선택하면 넣을 칸을 고르는 메뉴가 떠요.</div>')
			.on('toggle', function() { try { localStorage.setItem('rc:rawOpen', this.open ? 'Y' : 'N'); } catch (e) {} });
		$f.append($rawBox);
		// 지원자
		var $ap = $('<div>');
		apps.forEach(function(a) { $ap.append(applyRow(a)); });
		if (!apps.length) $ap.append('<div class="rc-note">아직 지원자가 없어요. 오른쪽 대기자 줄을 누르거나 여기로 끌어 놓으면 지원 창이 떠요.</div>');
		var $apDrop = $('<div class="rc-dropzone one">').append('<b>⬇ 대기자를 여기에 끌어 놓거나 오른쪽 줄을 누르면 지원</b>'); // 평소엔 한 줄, 끄는 동안만 크게(CSS)
		dropTarget($apDrop, sq);
		$f.append($('<div class="rc-sec" style="border-top:0;margin-top:0;padding-top:0">').append($('<h4>').text('지원자 ' + apps.filter(function(a) { return a.STEP_CD !== 'DROP'; }).length)).append($ap).append($apDrop));
		var $form = fieldForm(r, miss);
		// 모집 정보 칸은 접어 두고 한 줄 요약(펼친 상태는 이 브라우저에 기억). 접혀 있어도 칸은 있어 저장·원문 고르기 그대로
		var infoOpen = false;
		try { infoOpen = localStorage.getItem('rc:infoOpen') === 'Y'; } catch (e) {}
		var sumTxt = [r.CLIENT_NM || '?', r.PRJ_NM, gradeLine(r), '투입 ' + (period(r) || '?'), '근무지 ' + (r.WORK_AREA || '?'), r.PRICE_TXT === '🔒' ? '단가 🔒' : '단가 ' + (r.PRICE_TXT || '?')].filter(Boolean).join(' · ');
		$f.append($('<details class="rc-fold">').prop('open', infoOpen).append($('<summary>').append('<b>모집 정보</b> ').append(miss.length ? $('<span class="rc-pill warn">').text('⚠ ' + miss.length) : '').append($('<span class="rc-fold-sum">').text(' ' + sumTxt)))
			.append($form).on('toggle', function() { try { localStorage.setItem('rc:infoOpen', this.open ? 'Y' : 'N'); } catch (e) {} }));
		rawPicker($raw, $form);
		// 드라이브 폴더
		var $fold = $('<div class="d-flex align-items-center" style="gap:6px">');
		if (r.FOLDER_ID) $fold.append('📁 ').append($('<a target="_blank" rel="noopener">').attr('href', 'https://drive.google.com/drive/folders/' + r.FOLDER_ID).text('드라이브에서 열기 ↗'));
		else $fold.append('<span class="text-warning">폴더 없음</span>').append($('<button type="button" class="btn btn-sm btn-outline-primary">폴더 만들기</button>').on('click', function() { hrPost('/admin/recruit/folderData.do', { RECRUIT_SQ: sq }, reload); }));
		// 폴더·첨부·이력은 한 줄로 접는다
		var $more = $('<details class="rc-fold">').append($('<summary>').append($('<b>').text((r.FOLDER_ID ? '📁 폴더' : '📁 폴더 없음') + ' · 첨부 ' + res.result.files.length + ' · 변경 이력 ' + res.result.logs.length)));
		$f.append($more);
		$more.append($('<div class="rc-sec">').append('<h4>드라이브 폴더</h4>').append($fold));
		// 첨부
		var $files = $('<table class="table table-sm mb-1">'), $fb = $('<tbody>').appendTo($files);
		res.result.files.forEach(function(x) {
			$fb.append($('<tr>').append($('<td>').append($('<a target="_blank" rel="noopener">').attr('href', x.FILE_URL || '#').text('📄 ' + x.FILE_NM)))
				.append($('<td class="rc-note">').text(Math.max(1, Math.round((x.FILE_SIZE || 0) / 1024)) + 'KB · ' + x.REG_DT + ' ' + (x.REG_EMPLY_ID || '')))
				.append($('<td class="text-right">').append($('<button type="button" class="btn btn-sm btn-link text-danger p-0" aria-label="첨부 지우기">🗑</button>').on('click', function() {
					bootbox.confirm(x.FILE_NM + ' 을(를) 지울까요? 드라이브에서는 휴지통으로 가요.', function(ok) { if (ok) hrPost('/admin/recruit/deleteFileData.do', { RECRUIT_SQ: sq, FILE_SQ: x.FILE_SQ }, reload); });
				}))));
		});
		var $up = $('<input type="file" multiple class="d-none">').on('change', function() { uploadFiles(sq, this.files, reload); });
		var $drop = $('<div class="rc-drop-hint" tabindex="0" role="button">📎 여기에 파일을 끌어 놓거나 눌러서 고르기</div>').on('click keydown', function(e) { if (e.type === 'click' || e.key === 'Enter') $up.click(); })
			.on('dragover', function(e) { e.preventDefault(); }).on('drop', function(e) { e.preventDefault(); uploadFiles(sq, e.originalEvent.dataTransfer.files, reload); });
		$more.append($('<div class="rc-sec">').append($('<h4>').text('첨부 ' + res.result.files.length)).append($files).append($drop).append($up));
		// 이력
		var $log = $('<details class="rc-sec">').append($('<summary class="small font-weight-bold">').text('변경 이력 ' + res.result.logs.length));
		res.result.logs.forEach(function(l) { $log.append($('<div class="small">').text(l.REG_DT + ' · ' + (l.EMPLY_ID || '') + ' · ' + l.SUMMARY)); });
		$more.append($log);
		dropTarget($f, sq); // 왼쪽 모집 정보 어디에 놓아도 지원
		CUR_SQ = sq;
		people(); // 이 모집 기준 관련도순으로 다시 그림
		var $dlg = bootbox.dialog({ title: (r.CLIENT_NM || '(고객사 미입력)') + ' · ' + (r.PRJ_NM || ''), message: $('<div class="rc-dwrap">').append($f).append($('#rcSide')), size: 'extra-large', className: 'rc-detail', onEscape: true, backdrop: true, animate: !swap, buttons: {
			del: { label: '모집 삭제', className: 'btn-sm btn-outline-danger mr-auto', callback: function() {
				bootbox.confirm('이 모집을 지울까요? 드라이브 폴더는 그대로 남아요.', function(ok) { if (ok) hrPost('/admin/recruit/deleteData.do', { RECRUIT_SQ: sq }, function() { bootbox.hideAll(); load(); }); });
				return false;
			} },
			close: { label: '닫기', className: 'btn-sm btn-outline-secondary' },
			save: { label: '저장', className: 'btn-sm btn-primary', callback: function() {
				var data = $.extend({ RECRUIT_SQ: sq }, formData($form));
				hrPost('/admin/recruit/saveData.do', data, function(res2) { notes(res2.result.notes); hrToast('저장했습니다.'); reload(); });
				return false;
			} } } }).attr('id', 'rcDetailModal').on('hide.bs.modal', function(e) { if (e.target === this) { $('#rcSide').appendTo('#rcSideHome'); CUR_SQ = null; } });
		if (swap) $dlg.scrollTop(top);
	});
}
function applyRow(a) {
	var $r = $('<div class="d-flex align-items-center flex-wrap mb-2" style="gap:8px">').toggleClass('text-muted', a.STEP_CD === 'DROP');
	$r.append($('<b style="min-width:56px">').text(a.STAFF_NM));
	$r.append($('<span class="rc-ver">').addClass(String(a.VER_LABEL || '').indexOf('가필') === 0 ? 'EDIT' : '').text(a.VER_LABEL || '-'));
	if (a.FROM_CAL === 'Y') $r.append($('<span class="rc-fromcal" title="캘린더 인터뷰 일정에서 가져옴">📅 캘린더</span>'));
	if (a.STEP_CD === 'DROP') $r.append($('<span class="rc-step DROP">').text('탈락')).append($('<span class="rc-note">').text(a.DROP_REASON || ''))
		.append($('<button type="button" class="btn btn-sm btn-link p-0">되살리기</button>').on('click', function() { changeStep(a, 'DOC'); }));
	else $r.append(stepper(a)).append($('<button type="button" class="rc-x drop" title="떨어짐 — 기록이 남아요">✕ 탈락</button>').on('click', function() { changeStep(a, 'DROP'); }));
	if (a.STEP_CD !== 'JOIN') $r.append($('<button type="button" class="rc-x" title="지원 기록을 지워요 — 다시 지원시킬 수 있어요">↺ 취소</button>').on('click', function() { cancelApply(a); }));
	if (a.FILE_ID) $r.append($('<a target="_blank" rel="noopener" title="모집 폴더에 저장된 프로필 워드">').attr('href', 'https://drive.google.com/file/d/' + a.FILE_ID + '/view').text('📄 ' + (a.FILE_NM || '워드')));
	else $r.append($('<button type="button" class="btn btn-sm btn-warning py-0 font-weight-bold" title="지원할 때 드라이브에 올리지 못했어요">⚠ 드라이브에 없음 · 다시 저장</button>').on('click', function() { hrPost('/admin/recruit/wordData.do', { APPLY_SQ: a.APPLY_SQ }, function() { hrToast('드라이브에 저장했어요.'); reload(); }); }));
	if (askable(a)) $r.append(askBtn(a));
	if (a.INTV_DT) { var is = intvState(a); $r.append($('<span class="rc-note">').text('🎤 ' + a.INTV_DT + ' · ' + (WAY[a.INTV_WAY] || '') + (a.INTV_PLACE ? ' · ' + a.INTV_PLACE : '') + ' ').append($('<i class="ist">').addClass(is[0]).text(is[1]))); }
	if (a.INTV_DT || a.INTV_NOTE) {
		var sum = noteSummary(noteOf(a));
		if (!a.LINK_SUBMIT_DT) $r.append(linkBtn(a)).append(chkView(a, true));
		$r.append($('<button type="button" class="rc-notebtn">').toggleClass('has', !!sum).attr('title', sum ? '인터뷰 기록 보기' : '인터뷰 기록 남기기').text(sum ? '📝 ' + sum : '📝 인터뷰 기록').on('click', function(e) { e.stopPropagation(); noteDialog(a); }));
		if (a.LINK_SUBMIT_DT) $r.append($('<span class="rc-self">').text('본인 제출 ' + md(a.LINK_SUBMIT_DT) + ' ' + a.LINK_SUBMIT_DT.substring(11))).append(selfNew(a) ? $('<span class="rc-newdot" title="새로 제출됨">●</span>') : '');
	}
	if (a.DEPLOY_SQ) $r.append($('<a href="/admin/deploy/openDeployList.do" target="_blank" rel="noopener">투입현황 보기 ↗</a>'));
	if (a.DRAFT && a.STEP_CD === 'JOIN_WAIT') $r.append($('<button type="button" class="btn btn-sm btn-link p-0">투입확정 임시 저장 이어서 ›</button>').on('click', function() { joinDialog(a); }));
	return $r;
}

// 칸 입력 폼(상세·등록 공통). 못 읽은 칸은 주황
function fieldForm(r, miss) {
	var missKeys = (miss || []).map(function(m) { return m[0]; }), $k = $('<div class="rc-kv rc-kv4">'); // 한 줄에 칸 두 쌍(rc-kv4)으로 높이를 줄인다
	FIELDS.forEach(function(f) {
		var id = 'rf_' + f[0], v = r[f[0]], $c;
		if (SECTION_AT[f[0]]) $k.append($('<div class="hr-section rc-sec">').text(SECTION_AT[f[0]]));
		if (f[0] === 'PRICE_TXT' && !D.canPay) { $k.append($('<label>').text('단가')).append($('<span class="text-muted">').text('🔒 급여 권한자만 보고 고쳐요')); return; }
		if (f[3] === 'partner') {
			$c = $('<select class="form-control form-control-sm">').append('<option value="">(고르기)</option>');
			D.partners.filter(function(p) { return p.USE_YN === 'Y' && p.SALE_YN !== 'N'; }).forEach(function(p) { $c.append($('<option>').val(p.PARTNER_SQ).text(p.PARTNER_NM)); });
			$c.val(v || '');
			var $wrap = $('<div class="d-flex align-items-center flex-wrap wide" style="gap:6px">').append($c.css('width', 'auto').attr({ id: id, name: f[0] }));
			if (r.SALE_PARTNER_TXT && !v) $wrap.append($('<span class="rc-q small">').text('원문: "' + r.SALE_PARTNER_TXT + '" — 목록에 없음'));
			$wrap.append('<a href="/admin/partner/openPartnerList.do" target="_blank" rel="noopener" class="small">+ 새 거래처로 등록 ↗</a>');
			$wrap.append($('<input type="hidden" name="SALE_PARTNER_TXT">').val(r.SALE_PARTNER_TXT || ''));
			$k.append($('<label>').attr('for', id).toggleClass('q', missKeys.indexOf(f[0]) >= 0).text(f[1])).append($wrap);
			return;
		}
		$c = f[3] === 'textarea' ? $('<textarea rows="2" class="form-control form-control-sm wide">') : $('<input class="form-control form-control-sm">').attr('type', f[3] || 'text');
		$c.attr({ id: id, name: f[0], placeholder: f[2] || '' }).val(v == null ? '' : v);
		$k.append($('<label>').attr('for', id).toggleClass('q', missKeys.indexOf(f[0]) >= 0).text(f[1])).append($c);
	});
	return $k;
}
function formData($form) {
	var d = {};
	$form.find('[name]').each(function() { d[this.name] = $.trim($(this).val()); });
	return d;
}
// 원문에서 고른 글자를 칸에 넣는 작은 메뉴
function rawPicker($raw, $form) {
	$raw.on('mouseup keyup', function() {
		var sel = window.getSelection ? String(window.getSelection()) : '';
		$('.rc-menu').remove();
		sel = $.trim(sel);
		if (!sel || sel.length > 300) return;
		var $menu = $('<div class="rc-menu" role="menu">').append($('<div class="rc-note px-2">').text('"' + sel.substring(0, 20) + '" 넣을 칸'));
		FIELDS.forEach(function(f) {
			var $in = $form.find('[name=' + f[0] + ']');
			if (!$in.length || $in.is('select') || $in.attr('type') === 'hidden') return;
			$menu.append($('<button type="button" role="menuitem">').text(f[1]).on('click', function() {
				var v = sel;
				if ($in.attr('type') === 'date') { var m = sel.match(/(\d{4})\D+(\d{1,2})\D+(\d{1,2})/); if (!m) { bootbox.alert('날짜 칸에는 2026-12-01 같은 날짜를 골라 주세요.'); return; } v = m[1] + '-' + ('0' + m[2]).slice(-2) + '-' + ('0' + m[3]).slice(-2); }
				$in.val(v).addClass('is-valid').closest('.rc-kv').find('label[for=' + $in.attr('id') + ']').removeClass('q');
				$menu.remove();
			}));
		});
		var rect = window.getSelection().getRangeAt(0).getBoundingClientRect();
		$menu.css({ left: rect.left + window.scrollX, top: rect.bottom + window.scrollY + 4 }).appendTo('body');
		setTimeout(function() { $(document).one('mousedown', function(e) { if (!$(e.target).closest('.rc-menu').length) $menu.remove(); }); });
	});
}
function uploadFiles(sq, files, done) {
	files = [].slice.call(files || []);
	(function next(i) {
		if (i >= files.length) { if (done) done(); return; }
		var fd = new FormData();
		fd.append('RECRUIT_SQ', sq);
		fd.append('file', files[i]);
		hrToast(files[i].name + ' 올리는 중…');
		$.ajax({ url: '/admin/recruit/uploadData.do', type: 'POST', data: fd, processData: false, contentType: false }).done(function(res) {
			if (res.error) { if (res.error.indexOf('[연동 필요:') !== 0) bootbox.alert(files[i].name + ': ' + res.error); }
			next(i + 1);
		}).fail(function() { next(i + 1); });
	})(0);
}

// ── 📅 캘린더 가져오기(plans/recruit-cal-import-spec.html): 설정·마지막 결과·못 맞춘 일정, 지금 가져오기 ──
function calDialog() {
	var CNT = [['NEW', '모집 새로'], ['SAME', '이미 있음'], ['INTV', '인터뷰 맞춤'], ['ADD', '지원자 추가'], ['WAIT', '대기자 등록'], ['DRY', '미리보기'], ['MISS', '못 맞춤'], ['DEL', '없어져 정리'], ['OTHER', '그 밖 일정']];
	var $f = $('<div>'), dlg;
	function paint(d) {
		var $id = $('<input class="form-control form-control-sm" style="max-width:280px">').val(d.CAL_ID);
		$f.empty().append($('<div class="d-flex align-items-center flex-wrap mb-2" style="gap:6px">').append('<b class="small">읽을 캘린더 ID</b>').append($id)
			.append($('<button type="button" class="btn btn-sm btn-outline-secondary">저장</button>').on('click', function() { post({ ACT: 'SAVE', CAL_ID: $id.val() }, '저장했어요.'); }))
			.append('<span class="rc-note">회사 공용 캘린더 연결(면접 배치와 같은)로 읽어요. 매일 09~18시 매시 정각 배치 때 최근 30일을 자동으로 가져와요.</span>'));
		$f.append($('<div class="d-flex align-items-center flex-wrap mb-2" style="gap:6px">').append($('<b class="small">').text('인사카드 없는 사람 대기자 등록'))
			.append($('<span class="badge">').addClass(d.WAIT_ON ? 'badge-success' : 'badge-secondary').text(d.WAIT_ON ? '자동 등록 켜짐' : '미리보기만'))
			.append($('<button type="button" class="btn btn-sm btn-outline-secondary">').text(d.WAIT_ON ? '자동 등록 끄기' : '자동 등록 켜기').on('click', function() {
				var act = d.WAIT_ON ? 'WAIT_OFF' : 'WAIT_ON';
				bootbox.confirm(d.WAIT_ON ? '인사카드 없는 사람은 다시 미리보기만 할까요?' : '「인터뷰 - 이름(사업명)」인데 인사카드가 없는 사람(이번 달 이후 인터뷰)을 대기자로 등록하고 지원자·인터뷰로 넣을까요? 아래 「미리보기」 목록이 다음 가져오기 때 들어가요.', function(ok) { if (ok) post({ ACT: act }, '바꿨어요.'); });
			}))
			.append('<span class="rc-note">켜기 전에는 무엇이 들어갈지만 보여 줘요. 모집을 못 찾거나 동명이인이면 넣지 않고 「못 맞춘 이유」에 남겨요.</span>'));
		var l = d.last;
		if (!l) { $f.append('<div class="rc-note mb-2">아직 가져온 적이 없어요. 처음엔 「처음부터 전체」로 2021년 1월부터 가져와 주세요.</div>'); return; }
		$f.append($('<div class="small mb-1">').text('마지막 가져오기 ' + l.AT + ' · ' + ({ AUTO: '배치', RUN: '최근 30일', ALL: '처음부터 전체' }[l.TRIGGER] || l.TRIGGER) + ' · ' + l.FROM + ' 부터 · ' + l.CAL_ID));
		if (l.OK === false) $f.append($('<div class="alert alert-danger py-1 px-2 small">').text('가져오지 못했어요: ' + (l.ERROR || '')));
		var $s = $('<div class="d-flex flex-wrap mb-2" style="gap:6px">');
		CNT.forEach(function(c) { $s.append($('<div class="rc-calstat">').toggleClass('bad', c[0] === 'MISS' && (l.CNT || {})[c[0]] > 0).append($('<b>').text((l.CNT || {})[c[0]] || 0)).append(document.createTextNode(c[1]))); });
		$f.append($s);
		var drl = l.DRY_LIST || [];
		if (drl.length) {
			var $dt = $('<table class="table table-sm mb-2" data-nopick>').append('<thead><tr><th>날짜</th><th>인터뷰 일정</th><th>켜면 할 일(미리보기)</th></tr></thead>'), $db = $('<tbody>').appendTo($dt);
			drl.forEach(function(m) { $db.append($('<tr>').append($('<td class="text-nowrap">').text(m.D)).append($('<td>').text(m.T)).append($('<td class="text-primary">').text(m.WHY))); });
			$f.append($dt);
		}
		var miss = l.MISS_LIST || [];
		if (miss.length) {
			var $t = $('<table class="table table-sm mb-1" data-nopick>').append('<thead><tr><th>날짜</th><th>일정</th><th>못 맞춘 이유</th></tr></thead>'), $b = $('<tbody>').appendTo($t);
			miss.forEach(function(m) { $b.append($('<tr>').append($('<td class="text-nowrap">').text(m.D)).append($('<td>').text(m.T)).append($('<td class="text-danger">').text(m.WHY))); });
			$f.append($t).append('<div class="rc-note">모집을 먼저 등록하거나 직원 이름을 맞춰 두면 다음 가져오기 때 자동으로 맞춰져요.</div>');
		}
	}
	function post(data, toast) {
		hrPost('/admin/recruit/calData.do', data, function(res) { paint(res.result); if (toast) hrToast(toast); if (data.ACT === 'RUN' || data.ACT === 'ALL') load(); });
	}
	dlg = bootbox.dialog({ title: '📅 모집 캘린더 가져오기', message: $f, size: 'large', onEscape: true, buttons: {
		all: { label: '처음부터 전체(2021-01~)', className: 'btn-sm btn-outline-secondary mr-auto', callback: function() {
			bootbox.confirm('2021년 1월부터 캘린더 전체를 가져올까요? 몇 분 걸릴 수 있어요. 이미 가져온 일정은 다시 넣지 않아요.', function(ok) { if (ok) post({ ACT: 'ALL' }, '가져왔어요.'); });
			return false;
		} },
		close: { label: '닫기', className: 'btn-sm btn-outline-secondary' },
		run: { label: '지금 가져오기(최근 30일)', className: 'btn-sm btn-primary', callback: function() { post({ ACT: 'RUN' }, '가져왔어요.'); return false; } } } });
	post({ ACT: 'VIEW' });
}

// ── + 모집 등록(원문 붙여 넣기). day: 달력에서 고른 날짜 → 투입 시작(또는 지원 마감)에 넣는다 ──
function pasteDialog(day) {
	var $f = $('<div>'), dayKey = 'START_DT', $ta = $('<textarea class="form-control" rows="7" aria-label="원문 붙여 넣기" placeholder="메일·카톡·문서 원문을 그대로 붙여 넣어 주세요.&#10;예) [모집] 신한금융그룹 책무이행시스템 초급 1명&#10;기간: 12월 초 ~ 6개월&#10;근무지: 을지로 상주">');
	var $res = $('<div class="mt-2 p-2" style="border:1px dashed #bac8ff;border-radius:8px;background:#f8f9ff">').append('<div class="rc-note">붙여 넣으면 바로 읽어서 아래에 채워요. 고쳐서 저장하면 돼요.</div>');
	var $files = $('<input type="file" multiple class="form-control-file form-control-sm" aria-label="첨부 파일">'), $form = null, timer;
	if (day) {
		var $sel = $('<select class="form-control form-control-sm d-inline-block mx-1" style="width:auto" aria-label="고른 날짜를 넣을 칸"><option value="START_DT">투입 시작</option><option value="CLOSE_DT">지원 마감</option></select>').on('change', function() {
			var old = dayKey;
			dayKey = this.value;
			if ($form) { if ($form.find('[name=' + old + ']').val() === day) $form.find('[name=' + old + ']').val(''); if (!$form.find('[name=' + dayKey + ']').val()) $form.find('[name=' + dayKey + ']').val(day); }
		});
		$f.append($('<div class="alert alert-info py-1 px-2 small mb-2">').append('📅 ' + (+day.substring(5, 7)) + '월 ' + (+day.substring(8, 10)) + '일을').append($sel).append('칸에 넣어요. 원문에 날짜가 있으면 원문 값이 먼저예요.'));
	}
	$f.append('<div class="small font-weight-bold mb-1">원문 붙여 넣기</div>').append($ta).append($res)
		.append($('<div class="mt-2 small">').append('<b>첨부</b> ').append($files).append('<div class="rc-note">저장한 뒤 모집 드라이브 폴더의 「첨부」에 올라가요.</div>'));
	function parse() {
		hrPost('/admin/recruit/parseData.do', { RAW_TEXT: $ta.val() }, function(res) {
			var r = res.result;
			if (day && !r[dayKey]) r[dayKey] = day;
			var miss = missing(r);
			$form = fieldForm(r, miss);
			$res.empty().append($('<div class="small font-weight-bold mb-2">').text('읽은 결과' + (miss.length ? ' · ⚠ 못 읽은 칸 ' + miss.length + ' (주황, 그대로 저장해도 돼요)' : ''))).append($form);
		});
	}
	$ta.on('input', function() { clearTimeout(timer); timer = setTimeout(parse, 400); });
	bootbox.dialog({ title: '+ 모집 등록' + (day ? ' · ' + md(day) : ''), message: $f, size: 'large', onEscape: true, buttons: {
		cancel: { label: '취소', className: 'btn-sm btn-outline-secondary' },
		ok: { label: '등록 · 드라이브 폴더 만들기', className: 'btn-sm btn-primary', callback: function() {
			if (!$.trim($ta.val())) { $ta.focus(); return false; }
			var data = $.extend({ RAW_TEXT: $ta.val() }, $form ? formData($form) : {});
			if (day && !data[dayKey]) data[dayKey] = day;
			hrPost('/admin/recruit/saveData.do', data, function(res) {
				var sq = res.result.RECRUIT_SQ, files = $files[0].files;
				bootbox.hideAll();
				notes(res.result.notes);
				uploadFiles(sq, files, function() { load(function() { detail(sq); }); });
			});
			return false;
		} } } }).on('shown.bs.modal', function() { $ta.focus(); });
}

// ── 달력 빈 칸: 모집 등록 / 인터뷰 등록(모집중 모집 › 사람 › 일정) ──
function addDialog(day) {
	// 큰 버튼 두 개만. 앞 창이 다 닫힌 뒤 다음 창을 열어야 스크롤이 안 깨진다
	var next = null, $m = $('<div class="d-flex" style="gap:10px">'), dlg = bootbox.dialog({ title: md(day) + ' 등록', message: $m, onEscape: true });
	[['📋', '모집 등록', 'btn-outline-primary', pasteDialog], ['🎤', '인터뷰 등록', 'btn-primary', pickRecruit]].forEach(function(b) {
		$m.append($('<button type="button" class="btn flex-fill py-4">').addClass(b[2]).append($('<div style="font-size:28px">').text(b[0])).append($('<b style="font-size:16px">').text(b[1]))
			.on('click', function() { next = b[3]; dlg.modal('hide'); }));
	});
	dlg.one('hidden.bs.modal', function() { if (next) next(day); });
}
function pickRecruit(day) {
	var $find = $('<input type="search" class="form-control form-control-sm mb-2" placeholder="고객사·사업명 찾기" aria-label="모집 찾기">'), $list = $('<div style="max-height:55vh;overflow:auto">');
	var dlg = bootbox.dialog({ title: '🎤 ' + md(day) + ' 인터뷰 · 모집 고르기', message: $('<div>').append($find).append($list).append('<div class="rc-note mt-1">모집중·지원 진행만, 최근 등록 순</div>'), onEscape: true, buttons: { cancel: { label: '닫기', className: 'btn-sm btn-secondary' } } });
	function paint() {
		var q = $.trim($find.val()).toLowerCase();
		var rows = D.recruits.filter(function(r) { return (r.STATUS_CD === 'OPEN' || r.STATUS_CD === 'APPLY') && (!q || ((r.CLIENT_NM || '') + ' ' + (r.PRJ_NM || '')).toLowerCase().indexOf(q) >= 0); })
			.sort(function(a, b) { return String(b.REG_D || '').localeCompare(String(a.REG_D || '')); });
		$list.empty();
		rows.slice(0, 50).forEach(function(r) {
			var n = appsOf(r.RECRUIT_SQ).filter(function(a) { return a.STEP_CD !== 'DROP'; }).length;
			$list.append($('<button type="button" class="rc-pick">').append($('<b>').text([r.CLIENT_NM, r.PRJ_NM].filter(Boolean).join(' · '))).append($('<span class="rc-note">').text([gradeLine(r), r.REG_D && md(r.REG_D), '지원 ' + n].filter(Boolean).join(' · ')))
				.on('click', function() { dlg.one('hidden.bs.modal', function() { pickApplicant(r.RECRUIT_SQ, day); }).modal('hide'); }));
		});
		if (!rows.length) $list.append('<div class="text-muted p-2">모집중인 모집이 없습니다.</div>');
	}
	$find.on('input', paint);
	paint();
	dlg.on('shown.bs.modal', function() { $find.focus(); });
}
// 인터뷰 일정 창을 그 날짜로(시각은 원래 값 또는 14:00)
function intvOnDay(a, day) { interviewDialog($.extend({}, a, { INTV_DT: day + ' ' + (a.INTV_DT ? a.INTV_DT.substring(11, 16) : '14:00'), INTV_END_DT: a.INTV_DT && a.INTV_DT.substring(0, 10) === day ? a.INTV_END_DT : '' })); }

// ── 「＋ 지원자 추가」: 끌어 놓기 대신 대기자 패널과 같은 사람 중에서 골라 applyDialog 로 ──
function addBtn(recruitSq) {
	return $('<button type="button" class="rc-add">＋ 지원자 추가</button>').on('click', function(e) { e.stopPropagation(); pickApplicant(recruitSq); });
}
function pickApplicant(recruitSq, day) { // day: 달력에서 인터뷰 등록(이미 지원한 사람은 일정만, 아니면 지원 뒤 일정)
	var mine = appsOf(recruitSq).filter(function(a) { return a.STEP_CD !== 'DROP'; }), applied = appsOf(recruitSq).map(function(a) { return String(a.STAFF_SQ); });
	var $find = $('<input type="search" class="form-control form-control-sm mb-2" placeholder="이름 찾기 (비우면 대기자만)" aria-label="지원자 이름 찾기">'), $list = $('<div style="max-height:55vh;overflow:auto">');
	var dlg = bootbox.dialog({ title: '지원자 고르기', message: $('<div>').append($find).append($list), onEscape: true, buttons: { cancel: { label: '닫기', className: 'btn-secondary' } } });
	function paint() {
		var q = $.trim($find.val());
		var rows = D.staff.filter(function(s) { return applied.indexOf(String(s.STAFF_SQ)) < 0 && (q ? String(s.STAFF_NM).indexOf(q) >= 0 : PP_CHK[personState(s.STAFF_SQ).k]); });
		$list.empty();
		if (day) mine.filter(function(a) { return !q || String(a.STAFF_NM).indexOf(q) >= 0; }).forEach(function(a) {
			$list.append($('<button type="button" class="rc-pick">').append($('<b>').text(a.STAFF_NM)).append($('<span class="rc-pill">').text('이미 지원 · ' + STEP_NM[a.STEP_CD]))
				.append($('<span class="rc-note">').text(a.INTV_DT ? '지금 일정 ' + a.INTV_DT.substring(5, 16) : '일정 없음'))
				.on('click', function() { dlg.one('hidden.bs.modal', function() { intvOnDay(a, day); }).modal('hide'); }));
		});
		rows.slice(0, 50).forEach(function(s) {
			var st = personState(s.STAFF_SQ), has = profilesOf(s.STAFF_SQ).length > 0;
			$list.append($('<button type="button" class="rc-pick">').prop('disabled', !has).append($('<b>').text(s.STAFF_NM))
				.append($('<span class="rc-pill">').addClass(st.k === 'SOON' ? 'warn' : st.k === 'FUTURE' ? 'FILLED' : '').text(st.label))
				.append($('<span class="rc-note">').text(has ? [s.POSITION_NM, s.DEPT_NM].filter(Boolean).join(' · ') : '프로필 없음'))
				.on('click', function() { /* 앞 창이 다 닫힌 뒤 열어야 body.modal-open 이 안 지워져 스크롤된다 */ dlg.one('hidden.bs.modal', function() { applyDialog(recruitSq, s.STAFF_SQ, day); }).modal('hide'); }));
		});
		if (!rows.length && !(day && mine.length)) $list.append('<div class="text-muted p-2">고를 사람이 없습니다.</div>');
	}
	$find.on('input', paint);
	paint();
}

// ── 지원 창 ──
function applyDialog(recruitSq, staffSq, day) { // day: 지원한 뒤 그 날짜로 인터뷰 일정 창
	var r = recruitOf(recruitSq), s = staffOf(staffSq), ps = profilesOf(staffSq), st = personState(staffSq);
	if (!r || !s) return;
	if (appsOf(recruitSq).some(function(a) { return String(a.STAFF_SQ) === String(staffSq); })) { bootbox.alert(s.STAFF_NM + ' 님은 이미 이 모집에 지원했어요.'); return; }
	if (!ps.length) { bootbox.alert('저장된 수행이력 프로필이 없어 지원할 수 없어요. 인사카드 › 수행이력에서 버전을 저장해 주세요.'); return; }
	var $f = $('<div>'), pick = String(ps[0].VER_NO);
	if (st.k === 'ACTIVE' || st.k === 'SOON') $f.append($('<div class="alert alert-warning py-1 px-2 small">').text('현재 ' + (st.row.CLIENT_NM || '') + ' 투입 중' + (st.row.END_DT ? '(~' + st.row.END_DT + ')' : '') + '이에요. 그래도 지원할까요?'));
	if (st.k === 'FUTURE') $f.append($('<div class="alert alert-info py-1 px-2 small">').text((st.row.CLIENT_NM || '') + ' 투입 예정(' + st.row.START_DT + ')인 사람이에요.'));
	$f.append('<div class="small mb-1">함께 보낼 수행이력 프로필</div>');
	function opt(val, html, sub, preview) {
		var $o = $('<div class="rc-opt" role="radio" tabindex="0">').attr({ 'aria-checked': pick === val, 'data-ver': val }).toggleClass('on', pick === val).append($('<b>').text(html)).append($('<span class="rc-note">').text(sub));
		if (preview) $o.append($('<a class="ml-auto small">').attr('href', preview).text('미리보기(워드)').on('click', function(e) { e.stopPropagation(); }));
		$o.on('click keydown', function(e) { if (e.type === 'keydown' && e.key !== 'Enter' && e.key !== ' ') return; e.preventDefault(); pick = val; $f.find('.rc-opt').removeClass('on').attr('aria-checked', false); $o.addClass('on').attr('aria-checked', true); paintName(); });
		return $o;
	}
	ps.forEach(function(p, i) { $f.append(opt(String(p.VER_NO), (p.VER_KIND === 'EDIT' ? '가필 v' : '순정 v') + p.VER_NO, p.REG_DT + ' · 프로젝트 ' + (p.PRJ_CNT || 0) + '건' + (i === 0 ? ' · 최신' : ''), '/admin/recruit/profileWord.do?STAFF_SQ=' + staffSq + '&VER_NO=' + p.VER_NO)); });
	$f.append(opt('GEN', '✨ 이 모집에 맞춰 가필 새로 생성', r.SKILLS ? '요구 기술(' + r.SKILLS + ') 순으로 정리해 새 가필 버전을 만들어요' : '요구 기술이 비어 있어 최근 순으로 만들어요'));
	var $name = $('<div class="rc-note mt-2">');
	function paintName() {
		var p = ps.filter(function(x) { return String(x.VER_NO) === pick; })[0];
		$name.text('📁 …/' + (r.CLIENT_NM || '') + '_' + (r.PRJ_NM || '') + ' / ' + s.STAFF_NM + '_수행이력_' + (pick === 'GEN' ? '가필v(새 번호)' : (p.VER_KIND === 'EDIT' ? '가필v' : '순정v') + p.VER_NO) + '.docx');
	}
	paintName();
	$f.append($name);
	// 프로필마다 기간·역할·산업·많이 쓴 기술(모집 요구 기술과 같은 것은 보라색)
	var want = String(r.SKILLS || '').split(/[,/·\s\-+&]+/).map(techKey).filter(Boolean);
	hrPost('/admin/recruit/versionsData.do', { STAFF_SQ: staffSq }, function(res) {
		(res.result || []).forEach(function(v) {
			var $s = $('<div class="rc-psum">');
			if (v.SPAN) $s.append($('<span>').text('📅 ' + v.SPAN));
			if ((v.ROLES || []).length) $s.append($('<span>').text('역할 ' + v.ROLES.join('·')));
			if ((v.INDS || []).length) $s.append($('<span>').text('산업 ' + v.INDS.join('·')));
			(v.TECHS || []).forEach(function(t) { $s.append($('<span class="rc-tk">').toggleClass('on', want.indexOf(techKey(t)) >= 0).text(t)); });
			$f.find('.rc-opt[data-ver="' + v.VER_NO + '"]').append($s);
		});
	});
	// 이 창만 닫고 reload: 상세 팝업이 열려 있으면 깜빡임 없이 그 자리에서 지원자가 늘어난다
	var dlg = bootbox.dialog({ title: s.STAFF_NM + ' → ' + (r.CLIENT_NM || '모집') + ' 지원', message: $f, onEscape: true, buttons: {
		cancel: { label: '취소', className: 'btn-sm btn-outline-secondary' },
		ok: { label: '지원 · 드라이브에 저장', className: 'btn-sm btn-primary', callback: function() {
			hrPost('/admin/recruit/applyData.do', { RECRUIT_SQ: recruitSq, STAFF_SQ: staffSq, VER: pick }, function(res) { dlg.modal('hide'); notes(res.result.notes); hrToast(s.STAFF_NM + ' 지원을 등록했어요.');
					if (!day) return reload();
					load(function() { var a = D.applies.filter(function(x) { return String(x.APPLY_SQ) === String(res.result.APPLY_SQ); })[0]; if (a) intvOnDay(a, day); }); });
			return false;
		} } } });
}

// ── 인터뷰 기록: 인터뷰를 본 사람과 통화하며 들은 내용. 칩은 공통코드(RC_INTV_*)라 ＋로 바로 추가, ✎ 로 빼기 ──
// [키, 이름, 여러 개?]. 질문·답변(여러 쌍, 모의 인터뷰 자료)과 메모만 글로 쓴다
var NOTE_CATS = [['mood', 'MOOD', '분위기'], ['who', 'WHO', '면접관', true], ['dur', 'DUR', '소요 시간'], ['flow', 'FLOW', '진행 흐름', true], ['askd', 'ASKD', '많이 받은 질문', true],
	['tech', 'TECH', '질문받은 기술', true], ['feel', 'FEEL', '본인 느낌'], ['cli', 'CLI', '고객 반응', null, '본인이 느낀'],
	['pinfra', 'PRJ_INFRA', '기술 · 인프라', true], ['pfront', 'PRJ_FRONT', '기술 · 프론트', true], ['pstack', 'PRJ_STACK', '기술 · 백엔드', true], ['ptool', 'PRJ_TOOL', '기술 · 툴', true], ['petc', 'PRJ_ETC', '기술 · 기타', true], ['ploc', 'PRJ_LOC', '근무 위치', true], ['pteam', 'PRJ_TEAM', '팀 구성', true], ['pwork', 'PRJ_WORK', '맡을 업무', true], ['penv', 'PRJ_ENV', '근무 환경', true],
	['etc', 'ETC', '특이사항', true], ['notice', 'NOTICE', '결과 안내']];
// 칸이 많아 탭 4개로 나눈다(휴대폰에서 주로 씀). 링크 페이지 intv_link.jsp 도 같은 묶음
var NOTE_TABS = ['분위기', '질문', '프로젝트', '특이사항'];
var NOTE_TAB = { mood: 0, who: 0, dur: 0, feel: 0, cli: 0, flow: 1, askd: 1, tech: 1, pinfra: 2, pfront: 2, pstack: 2, ptool: 2, petc: 2, ploc: 2, pteam: 2, pwork: 2, penv: 2, etc: 3, notice: 3 };
function noteOf(a) { try { return JSON.parse(a.INTV_NOTE || '{}') || {}; } catch (e) { return {}; } }
function noteSummary(n) {
	var qa = (n.qa || []).filter(function(x) { return x.q; }).length;
	var s = [n.mood, n.dur, n.feel && '느낌 ' + n.feel, n.cli && '고객 ' + n.cli].concat(n.etc || []).concat([n.notice && '안내 ' + n.notice]).filter(Boolean);
	if (!s.length && n.r) s = [n.r, n.cli && '고객 ' + n.cli].filter(Boolean); // 2026-11-20 첫 버전(평가형) 기록
	return s.join(' · ') + (qa ? ' · ❓' + qa : '') + (n.memo ? ' · 💬' : '');
}
// ── 인터뷰 기록 링크(계정 없이 본인이 제출, /intv.do?t=…) ──
function linkUrl(token) { return location.origin + '/intv.do?t=' + token; }
function copyText(t, done) {
	var ok = function() { hrToast(done); };
	if (navigator.clipboard && window.isSecureContext) return navigator.clipboard.writeText(t).then(ok, function() { bootbox.prompt({ title: '링크를 복사해 주세요', value: t, callback: function() {} }); });
	bootbox.prompt({ title: '링크를 복사해 주세요', value: t, callback: function() {} });
}
function linkLive(a) { return a.LINK_TOKEN && a.LINK_EXP_DT && a.LINK_EXP_DT > nowYmdHm(); }
// 인터뷰 링크: 당사자가 인터뷰 정보 확인 → 진행 체크 → 끝나면 기록 제출. 복사할 때 내 이름·연락처가 「늦거나 못 갈 때 연락처」로 같이 간다(인터뷰 담당자와 별개)
// 당사자에게 보이는 칸이 비면 복사하지 않고 입력부터(장소는 대면일 때만). edit: 일정 칸 펼치기(기본은 인터뷰 기록 창을 열어 펼침)
function newLink(a, keep, then, edit) {
	var miss = [!a.INTV_DT && '일시', a.INTV_WAY === 'FACE' && !$.trim(a.INTV_PLACE || '') && '장소', !$.trim(a.INTV_MGR_NM || '') && '인터뷰 담당자 이름', !$.trim(a.INTV_MGR_TEL || '') && '인터뷰 담당자 연락처'].filter(Boolean);
	if (miss.length) return bootbox.dialog({ title: '⚠ 비어 있는 항목이 있어요', message: $('<div>').append($('<p class="mb-1">').text(a.STAFF_NM + ' 님 링크에 보일 아래 항목을 먼저 입력하고 보내 주세요.'))
		.append($('<b class="text-danger">').text(miss.join(' · '))), onEscape: true, buttons: {
		no: { label: '닫기', className: 'btn-sm btn-outline-secondary' },
		ok: { label: '입력하기', className: 'btn-sm btn-primary', callback: function() { (edit || function() { noteDialog(a, true); })(); } } } });
	hrPost('/admin/recruit/linkData.do', { APPLY_SQ: a.APPLY_SQ, KEEP: keep ? 'Y' : 'N' }, function(res) {
		var x = res.result;
		$.extend(a, { LINK_TOKEN: x.TOKEN, LINK_EXP_DT: x.LINK_EXP_DT, LINK_CHK: x.LINK_CHK });
		var r = recruitOf(a.RECRUIT_SQ) || {}, me = chkOf(a); // me.sendNm·sendTel = 링크를 복사한 영업 담당(로그인 관리자)
		copyText(['[인터뷰 안내] ' + a.STAFF_NM + ' 님', '',
			'▪ 고객사 : ' + [r.CLIENT_NM, r.PRJ_NM].filter(Boolean).join(' / '),
			'▪ 일시 : ' + intvWhen(a),
			a.INTV_PLACE ? '▪ 장소 : ' + a.INTV_PLACE : '▪ 방식 : ' + (WAY[a.INTV_WAY] || '-'), '',
			'아래 링크에서',
			'1. 인터뷰 정보를 확인하고',
			'2. 단계마다 진행 체크를 눌러 주세요',
			'   (확인 → 참석 → 도착 → 시작 → 종료)',
			'3. 끝나면 인터뷰 기록을 남겨 주세요', '',
			'특이사항이 생기면 바로 연락주세요.',
			'☎ ' + ([me.sendNm, me.sendTel].filter(Boolean).join(' ') || '영업 담당자'), '',
			'👉 ' + linkUrl(a.LINK_TOKEN)].join('\n'),
			a.STAFF_NM + ' 님 인터뷰 링크를 복사했어요 · ' + md(a.LINK_EXP_DT) + ' 까지 열려요');
		if (then) then(); else reload();
	});
}
function linkBtn(a) {
	var live = linkLive(a);
	return $('<button type="button" class="rc-linkbtn">').toggleClass('sent', !!live).attr('title', '인터뷰 정보·진행 체크·기록 링크 복사')
		.text(live ? '🔗 링크 보냄 · ' + md(a.LINK_EXP_DT) + ' 만료' : '🔗 인터뷰 링크').on('click', function(e) { e.stopPropagation(); newLink(a, true); });
}
// ── 인터뷰 가능 시간 묻기(일정 잡기 전, /intvAsk.do?t=…): 묻기 → 본인 답 → 「이날로 확정」으로 일정 창 ──
function askable(a) { return a.STEP_CD === 'DOC' || a.STEP_CD === 'INTV_WAIT'; }
function askOf(a) { try { return JSON.parse(a.ASK_INFO || '{}') || {}; } catch (e) { return {}; } }
var ymd = AskSlot.ymd, mdw = AskSlot.mdw;
function askDays(k) { return k.days.map(function(d) { return mdw(d) + ' ' + AskSlot.label((k.slots || {})[d]); }).join(', '); } // 날짜와 고객사가 되는 시간
function askBtn(a) {
	var k = askOf(a), $b = $('<button type="button" class="rc-askbtn">');
	if (k.ansAt) $b.addClass('ok').text('🗓 답함 · 되는 날 ' + k.ans.filter(function(x) { return x.p !== 'NO'; }).length + '일').append(k.seen ? '' : ' <span class="rc-newdot" title="새 답">●</span>');
	else if (k.token) $b.addClass(k.due > nowYmdHm() ? 'wait' : 'bad').text(k.due > nowYmdHm() ? '🗓 답 기다림 · ' + mdw(k.due) + ' ' + k.due.substring(11) + '까지' : '🗓 답 없음 · 다시 보내기');
	else $b.text('🗓 가능 시간 묻기');
	return $b.on('click', function(e) { e.stopPropagation(); if (k.token) askState(a, k); else askDialog(a); });
}
function askCopy(a, k) { // k.old = 다시 조율(지운 기존 일시)
	var cli = (recruitOf(a.RECRUIT_SQ) || {}).CLIENT_NM || '고객사';
	copyText([k.old ? '[인터뷰 일정 재조율 요청]' : '[인터뷰 가능 시간 확인 요청]', '', a.STAFF_NM + ' 님, 안녕하십니까.',
		k.old ? cli + ' 인터뷰 일정이 고객사 사정으로 인하여 변경되어, 일정을 다시 조율하고자 합니다.\n양해 부탁드립니다.' : cli + ' 인터뷰 일정을 조율하고 있습니다.', '']
		.concat(k.why ? ['▪ 변경 사유 : ' + k.why] : [], k.old ? ['▪ 기존 일시 : ' + k.old] : [], [
		'▪ 확인하실 일정 : ' + askDays(k), '▪ 회신 기한 : ' + mdw(k.due) + ' ' + k.due.substring(11), '▪ 문의 : ' + ([k.nm, k.tel].filter(Boolean).join(' ') || '영업 담당자'), '',
		'아래 링크를 클릭하여 가능한 시간을 선택해 주시기 바랍니다.', '👉 ' + location.origin + '/intvAsk.do?t=' + k.token]).join('\n'), a.STAFF_NM + ' 님에게 보낼 글과 링크를 복사했어요');
}
// 기한 기본값: 이틀 뒤 18시, 물은 첫날보다 늦으면 그 전날 18시, 그것도 지났으면 두 시간 뒤
function askDue(first) {
	var d = new Date(), due, two = new Date(d.getTime() + 7200000);
	d.setDate(d.getDate() + 2); due = ymd(d);
	if (first && first <= due) { d = new Date(+first.substring(0, 4), +first.substring(5, 7) - 1, +first.substring(8, 10) - 1); due = ymd(d); }
	due += ' 18:00';
	return due > nowYmdHm() ? due : ymd(two) + ' ' + ('0' + two.getHours()).slice(-2) + ':' + ('0' + two.getMinutes()).slice(-2);
}
// 날짜·고객사 시간·회신 기한 고르는 칸(가능 시간 묻기와 다시 조율이 같이 씀). post(보낼 값 더하기, done(저장된 묻기))
function askForm(a) {
	var on = {}, touched = false, $rows = $('<div>'), $due = $('<input type="datetime-local" class="form-control form-control-sm d-inline-block" style="width:auto" aria-label="회신 기한">').on('input', function() { touched = true; });
	function days() { return Object.keys(on).sort(); }
	function flip(d) { if (d in on) delete on[d]; else on[d] = ''; rows(); if (!touched) $due.val(askDue(days()[0]).replace(' ', 'T')); }
	function rows() {
		$rows.empty().prop('hidden', !days().length).append('<div class="font-weight-bold mt-3">고객사가 되는 시간</div>');
		days().forEach(function(d) {
			$rows.append($('<div class="as-card">').append($('<div class="as-top">').append($('<b>').text(mdw(d))).append($('<button type="button" class="as-x">✕</button>').attr('aria-label', mdw(d) + ' 빼기').on('click', function() { flip(d); $week[0].repaint(); })))
				.append(AskSlot.cells({ d: d, value: on[d], change: function(v) { on[d] = v; } })));
		});
		$rows.append('<div class="rc-note mt-1">여러 개를 함께 고를 수 있어요. 아무것도 안 고르면 종일이에요.</div>');
	}
	var $week = AskSlot.week({ on: function(d) { return d in on; }, click: flip });
	rows();
	$due.val(askDue().replace(' ', 'T'));
	return { $el: $('<div>').append('<div class="font-weight-bold mb-2">물어볼 날짜를 누르세요</div>').append($week).append($rows).append($('<div class="mt-3">').text('회신 기한 ').append($due)),
		post: function(more, done) {
			if (!days().length) return bootbox.alert('물어볼 날짜를 하나 이상 눌러 주세요.');
			hrPost('/admin/recruit/askData.do', $.extend({ APPLY_SQ: a.APPLY_SQ, ACT: 'ASK', DAYS: days().join(','), SLOTS: JSON.stringify(on), DUE: ($due.val() || '').replace('T', ' ') }, more), function(res) { done(JSON.parse(res.result)); });
		} };
}
function askDialog(a) {
	var f = askForm(a), btn = { cancel: { label: '닫기', className: 'btn-sm btn-outline-secondary' } };
	btn.copy = { label: '🔗 링크 복사', className: 'btn-sm ' + (D.talkOn ? 'btn-outline-primary' : 'btn-primary'), callback: function() { f.post({}, function(k) { dlg.modal('hide'); askCopy(a, k); reload(); }); return false; } };
	if (D.talkOn) btn.ok = { label: '💬 알림톡 보내기', className: 'btn-sm btn-primary', callback: function() { f.post({ TALK: 'Y' }, function() { dlg.modal('hide'); hrToast(a.STAFF_NM + ' 님에게 알림톡을 보내요.'); reload(); }); return false; } };
	var dlg = bootbox.dialog({ title: '🗓 ' + a.STAFF_NM + ' · 가능 시간 묻기', className: 'rc-ask', message: f.$el, onEscape: true, buttons: btn });
}
// ── 알림톡(카카오, TalkService). 꺼져 있으면(D.talkOn 거짓) 보내는 칸은 나오지 않는다 ──
var WHY_CANCEL = ['고객사 내부 일정 변경', '채용 인원 마감', '프로젝트 일정 변경'], WHY_CHANGE = ['고객사 내부 일정 변경', '고객사 담당자 일정', '장소·방식 변경'];
function origOf(a) { return D.applies.filter(function(x) { return String(x.APPLY_SQ) === String(a.APPLY_SQ); })[0] || a; } // 일정 창은 날짜를 바꿔 넣은 사본을 받는다
function ahead(a) { return !!a.INTV_DT && a.INTV_DT > nowYmdHm(); }
function talkable(a) { return D.talkOn && a.STEP_CD !== 'DROP' && ahead(a); }
// 「본인에게 … 보내기」 체크 + 사유(본인에게 그대로 보임). 체크를 끄면 사유 없이 처리하고 보내지 않는다
function talkBox(title, label, chips) {
	var $c = $('<input type="checkbox" checked>'), $w = $('<input class="form-control form-control-sm" maxlength="50">').attr('aria-label', label), $in = $('<div class="mt-1">');
	$in.append($('<div>').append($('<b>').text(label + ' *')).append(' <span class="rc-note">본인에게 그대로 보여요(50자까지)</span>')).append($w).append($('<div class="mt-1">').append(chips.map(function(t) {
		return $('<button type="button" class="rc-wayb">').text(t).on('click', function() { $w.val(t).trigger('input').focus(); });
	})));
	$c.on('change', function() { $in.prop('hidden', !this.checked); });
	return { $el: $('<div class="rc-talk">').append($('<label>').append($c).append(document.createTextNode(' ' + title))).append($in),
		why: function() { return $c.prop('checked') ? $.trim($w.val()) : ''; },
		ok: function() { if (!$c.prop('checked') || $.trim($w.val())) return true; hrToast(label + '를 적어 주세요.'); $w.focus(); return false; } };
}
// 일정 칸의 💬 줄: 글마다 보낼 때·상태, 빼기·다시
function talkList(a) {
	var $b = $('<div class="rc-talk">');
	function act(name, key) { hrPost('/admin/recruit/talkData.do', { APPLY_SQ: a.APPLY_SQ, ACT: name, KEY: key || '' }, function(res) { paint(res.result); }); }
	function link(text, name, key) { return $('<button type="button" class="btn btn-sm btn-link p-0">').text(text).on('click', function() { if (name !== 'AGAIN') return act(name, key); bootbox.confirm('이 알림톡을 본인에게 다시 보낼까요?', function(ok) { if (ok) act(name, key); }); }); }
	function paint(d) {
		var $c = $('<input type="checkbox" data-flag>').prop('checked', d.talk).on('change', function() {
			var me = this, on = me.checked;
			bootbox.confirm(on ? '이 인터뷰에 알림톡을 보낼까요? 아직 안 보냈으면 확정 안내가 바로 가요.' : '이 인터뷰의 남은 알림톡을 보내지 않을까요?', function(ok) { if (ok) act(on ? 'ON' : 'OFF'); else me.checked = !on; });
		}), $t = $('<table class="table table-sm" data-nopick>');
		$b.empty().append($('<label>').append($c).append(' 💬 알림톡 보내기')).append($('<span class="rc-note ml-2">').text((d.tel || '⚠ 인사카드에 휴대폰 번호 없음') + (d.mgr ? ' · 영업 담당 ' + d.mgr : '')));
		d.rows.forEach(function(x) {
			var $td = $('<td class="text-right">');
			if (x.st === '예약') $td.append(link('빼기', 'SKIP', x.code));
			else if (x.st === '뺌') $td.append(link('되살리기', 'UNSKIP', x.code));
			else if (x.sq && /받음|보냄|실패/.test(x.st)) $td.append(link('다시', 'AGAIN', x.sq));
			$t.append($('<tr>').append($('<td>').text(x.label)).append($('<td>').text(x.at ? mdw(x.at) + ' ' + x.at.substring(11, 16) : '')).append($('<td>').toggleClass('text-danger', x.st === '실패').toggleClass('text-success', x.st === '받음').text(x.st + (x.err ? ' · ' + x.err : ''))).append($td));
		});
		if (d.rows.length) $b.append($t);
	}
	act('LIST');
	return $b;
}
// ⚙ 알림톡 설정: 켬/끔 · 키(다시 안 보임) · 보내는 때 · 최근 발송. 바꾸는 것은 시스템 관리자만
function talkConf() {
	var $m = $('<div>').text('불러오는 중…'), T;
	function post(data, toast) { hrPost('/admin/recruit/talkConfData.do', data, function(res) { paint(res.result); if (toast) hrToast(toast); }); }
	function chk(k, text) { return $('<label class="mb-0 mr-2">').append($('<input type="checkbox">').prop('checked', T[k] === 'Y').on('change', function() { T[k] = this.checked ? 'Y' : 'N'; })).append(document.createTextNode(' ' + text)); }
	function inp(k, type, label) { return $('<input class="form-control form-control-sm d-inline-block">').attr({ type: type, 'aria-label': label }).css('width', type === 'time' ? '120px' : '70px').val(T[k]).on('input', function() { T[k] = this.value; }); }
	function line(name) { var $d = $('<div class="d-flex align-items-center flex-wrap" style="gap:4px">'); [].slice.call(arguments, 1).forEach(function(x) { $d.append(x); }); return [$('<span>').text(name), $d]; }
	function paint(d) {
		T = d.times;
		if (D.talkOn !== d.on) { D.talkOn = d.on; }
		var $k = $('<div class="rc-kv">'), keys = {}, su = d.superUser;
		var $on = $('<span role="group" aria-label="발송">');
		[['OFF', '끔'], ['ON', '켬']].forEach(function(x) { $on.append($('<button type="button" class="rc-wayb">').attr('aria-pressed', d.on === (x[0] === 'ON')).text(x[1]).on('click', function() {
			if (d.on === (x[0] === 'ON')) return;
			bootbox.confirm(x[0] === 'ON' ? '알림톡을 켤까요? 인터뷰 링크가 있는 앞으로의 인터뷰에 정한 때마다 실제로 발송돼요(건당 요금).' : '알림톡을 끌까요? 예약된 글이 모두 멈춰요.', function(ok) { if (ok) post({ ACT: x[0] }, x[0] === 'ON' ? '켰어요.' : '껐어요.'); });
		})); });
		$k.append('<span>발송</span>').append($on);
		if (su) {
			[['APP', '앱 키'], ['SECRET', '비밀 키'], ['SENDER', '발신 키']].forEach(function(x) {
				keys[x[0]] = $('<input type="password" class="form-control form-control-sm" autocomplete="new-password">').attr({ id: 'tk' + x[0], placeholder: d.ready ? '저장됨(바꿀 때만 입력)' : 'NHN Cloud 콘솔에서 복사' });
				$k.append($('<label class="mb-0">').attr('for', 'tk' + x[0]).text(x[1])).append(keys[x[0]]);
			});
			$k.append('<span></span>').append($('<div>').append($('<button type="button" class="btn btn-sm btn-outline-primary">키 저장</button>').on('click', function() { post({ ACT: 'KEYS', APP: keys.APP.val(), SECRET: keys.SECRET.val(), SENDER: keys.SENDER.val() }, '키를 확인하고 저장했어요.'); })).append('<span class="rc-note ml-2">저장한 키는 다시 보이지 않아요.</span>'));
		} else $k.append('<span>키</span>').append($('<span>').text(d.ready ? '저장됨' : '아직 없음(시스템 관리자가 넣어요)'));
		[line('확정', chk('fix', '일정을 저장하면 바로')), line('전날', chk('day', '전날'), inp('dayTm', 'time', '전날 시각')), line('참석 확인', chk('att', '당일'), inp('attTm', 'time', '당일 시각'), '안 누르면', inp('attRep', 'number', '다시 보내는 간격'), '분마다 다시'),
			line('도착 확인', chk('arr', '시작'), inp('arrMin', 'number', '도착 확인 분'), '분 전'), line('시작 확인', chk('sta', '시작'), inp('staMin', 'number', '시작 확인 분'), '분 전'), line('종료·기록', chk('end', '시작'), inp('endMin', 'number', '종료 확인 분'), '분 뒤'),
			line('영업 담당자', chk('prog', '본인이 누르면 바로'), chk('miss', '안 열거나 안 누르면'))].forEach(function(l) { $k.append(l); });
		$m.empty().append($k);
		if (su) $m.append($('<div class="text-right mt-2">').append($('<button type="button" class="btn btn-sm btn-primary">보내는 때 저장</button>').on('click', function() { post({ ACT: 'TIMES', TIMES: JSON.stringify(T) }, '저장했어요.'); })));
		else $m.find('input, .rc-wayb').prop('disabled', true);
		$m.append('<div class="rc-note mt-1">인터뷰가 참석 확인 시각에서 1시간 안에 시작하면 참석 확인은 시작 2시간 전에 가요. 못 보내면 시스템 관리자 텔레그램으로 알려요.</div>');
		var $t = $('<table class="table table-sm mt-2 mb-0" data-nopick>').append('<thead><tr><th>최근 발송</th><th>글</th><th>받는 사람</th><th>결과</th></tr></thead>'), $b = $('<tbody>').appendTo($t);
		d.recent.forEach(function(x) { var bad = x.RESULT_CD === 'FAIL'; $b.append($('<tr>').append($('<td class="text-nowrap">').text(x.AT)).append($('<td>').text(x.LABEL)).append($('<td>').text(x.TO_NM || '')).append($('<td>').toggleClass('text-danger', bad).text(({ OK: '받음', SENT: '보냄', FAIL: '실패' }[x.RESULT_CD] || '보내는 중') + (x.ERR_MSG ? ' · ' + x.ERR_MSG : '')))); });
		if (!d.recent.length) $b.append('<tr><td colspan="4" class="text-muted">아직 보낸 것이 없어요.</td></tr>');
		$m.append($t);
	}
	bootbox.dialog({ title: '⚙ 알림톡 설정', message: $m, size: 'large', onEscape: true, buttons: { close: { label: '닫기', className: 'btn-sm btn-outline-secondary' } } });
	post({ ACT: 'VIEW' });
}
// 일정 창에 채울 시작 시각: 직접 입력한 시간 > 오전 10시 > 오후 2시 (t 는 예전 답의 「좋은 시간」)
function askStart(x) { return x.t || (/\d\d:\d\d(?=~)/.exec(x.p) || [])[0] || (x.p === 'PM' ? '14:00' : '10:00'); }
function askState(a, k) {
	var $m = $('<div>'), go = null, again = { label: '다시 묻기', className: 'btn-sm btn-outline-secondary', callback: function() { go = function() { askDialog(a); }; } }, btn = { close: { label: '닫기', className: 'btn-sm btn-outline-secondary' }, again: again };
	if (k.ansAt) {
		if (!k.seen) hrPost('/admin/recruit/askData.do', { APPLY_SQ: a.APPLY_SQ, ACT: 'SEEN' }, function() { k.seen = k.ansAt; a.ASK_INFO = JSON.stringify(k); });
		var yes = k.ans.filter(function(x) { return x.p !== 'NO'; }), $t = $('<table class="table table-sm mb-2">');
		k.ans.forEach(function(x) {
			var busy = D.applies.filter(function(b) { return String(b.STAFF_SQ) === String(a.STAFF_SQ) && b.STEP_CD !== 'DROP' && b.INTV_DT && b.INTV_DT.substring(0, 10) === x.d; })[0];
			$t.append($('<tr>').append($('<td>').text(mdw(x.d)).append(k.days.indexOf(x.d) < 0 ? '<div class="rc-note">본인이 추가</div>' : ''))
				.append($('<td>').append($('<b>').toggleClass('text-danger', x.p === 'NO').text(AskSlot.label(x.p))).append(document.createTextNode(x.t ? ' · ' + x.t + '이 좋음' : '')).append(busy ? $('<div class="text-danger small">').text('⚠ 그날 ' + busy.INTV_DT.substring(11) + ' 다른 인터뷰 있음') : ''))
				.append($('<td class="text-right">').append(x.p === 'NO' ? '' : $('<button type="button" class="btn btn-sm btn-primary py-0">이날로 확정</button>').on('click', function() {
					go = function() { interviewDialog($.extend({}, a, { INTV_DT: x.d + ' ' + askStart(x), INTV_END_DT: '' })); };
					dlg.modal('hide');
				}))));
		});
		var txt = ['[' + a.STAFF_NM + ' 님 인터뷰 가능 일정]'].concat(yes.map(function(x) { return '- ' + mdw(x.d) + ' ' + AskSlot.label(x.p) + (x.t ? ' (' + x.t + ' 선호)' : ''); })).join('\n');
		$m.append($('<div class="rc-note mb-1">').text(k.ansAt.substring(5) + ' 답함')).append($t).append($('<div class="rc-memo">').text(txt));
		btn.ok = { label: '📋 고객사에 보낼 글 복사', className: 'btn-sm btn-primary', callback: function() { copyText(txt, '고객사에 보낼 글을 복사했어요'); return false; } };
	} else {
		$m.append($('<div>').text('물은 일정: ' + askDays(k))).append($('<div>').text('회신 기한: ' + mdw(k.due) + ' ' + k.due.substring(11))).append($('<div class="rc-note mt-1">').text((k.at || '').substring(5) + ' ' + (k.nm || '') + ' 물음 · 아직 답이 없어요.'));
		btn.ok = { label: '🔗 링크 다시 복사', className: 'btn-sm btn-primary', callback: function() { askCopy(a, k); } };
	}
	var dlg = bootbox.dialog({ title: '🗓 ' + a.STAFF_NM + ' · ' + (k.ansAt ? '답한 시간' : '답 기다림'), className: 'rc-ask', message: $m, onEscape: true, buttons: btn });
	dlg.one('hidden.bs.modal', function() { if (go) go(); else if (k.ansAt) reload(); }); // 앞 창이 다 닫힌 뒤 열어야 스크롤이 안 깨진다
}
// 진행 체크(당사자가 링크에서 누름). full=false 면 가장 최근 것 하나만
var CHK_STEPS = [['open', '열어 봄'], ['read', '내용 확인'], ['attend', '참석'], ['arrive', '도착'], ['start', '시작'], ['end', '종료']];
function chkOf(a) { try { return JSON.parse(a.LINK_CHK || '{}') || {}; } catch (e) { return {}; } }
function chkHm(t) { return t ? md(t) + ' ' + t.substring(11, 16) : ''; }
function chkView(a, full) {
	var c = chkOf(a), $s = $('<span class="rc-chk">');
	if (!a.LINK_TOKEN) return $s;
	if (c.absent) return $s.append($('<b class="bad">').attr('title', chkHm(c.absent)).text('🚫 못 가요' + (c.why ? ' · ' + c.why : '')));
	if (c.late) $s.append($('<b class="bad">').attr('title', chkHm(c.late)).text('⏰ 늦어요' + (c.why ? ' · ' + c.why : '')));
	if (!c.open) return $s.append($('<span class="none">').text('링크 안 열어 봄'));
	if (!full) { var last = CHK_STEPS.filter(function(x) { return c[x[0]]; }).pop(); return $s.append($('<span class="on">').text('✓ ' + last[1] + ' ' + c[last[0]].substring(11, 16))); }
	CHK_STEPS.forEach(function(x) { $s.append($('<span>').toggleClass('on', !!c[x[0]]).attr('title', c[x[0]] ? chkHm(c[x[0]]) : '아직').text((c[x[0]] ? '✓ ' : '') + x[1] + (c[x[0]] ? ' ' + c[x[0]].substring(11, 16) : ''))); });
	return $s;
}
// 본인 제출 뒤 관리자가 아직 안 열어 봤으면 새 제출(●)
function selfNew(a) { var n = noteOf(a); return !!a.LINK_SUBMIT_DT && n.by === 'SELF' && (!n.seenAt || n.seenAt < (n.selfAt || a.LINK_SUBMIT_DT)); }
// 인터뷰 기록 창 하나로 등록·수정·질문 추가/삭제·기록 지우기. 본인이 링크로 낸 기록도 여기서 바로 고친다
function noteDialog(a, editNow) {
	var r = recruitOf(a.RECRUIT_SQ) || {}, n = $.extend({}, noteOf(a)), fromDetail = $('#rcDetail').length > 0, editing = false; // 달력에서 열면 「모집 상세 열기」를 보인다
	var wasNew = selfNew(a), done = false, canCheck = ['DOC', 'INTV_WAIT', 'INTV', 'INTV_SUB'].indexOf(a.STEP_CD) >= 0;
	if (wasNew) hrPost('/admin/recruit/noteSeenData.do', { APPLY_SQ: a.APPLY_SQ }, function() {}); // 새 제출 ● 끄기
	NOTE_CATS.forEach(function(c) { if (c[3]) n[c[0]] = $.isArray(n[c[0]]) ? n[c[0]] : []; else n[c[0]] = n[c[0]] || ''; });
	var skills = String(r.SKILLS || '').split(/[,/·]+/).map(function(x) { return $.trim(x); }).filter(Boolean);
	var $k = $('<div class="rc-kv rc-note-kv">');
	var $edit = $('<button type="button" class="btn btn-sm btn-link p-0">✎ 예시 빼기</button>').on('click', function() { editing = !editing; $k.toggleClass('editing', editing); $(this).text(editing ? '✓ 다 뺐어요' : '✎ 예시 빼기'); });
	// 제출 상태 + 본인에게 보낼 링크 복사(살아 있는 링크면 그대로, 없으면 새로 만듦)
	var live = linkLive(a), $state = $('<div class="d-flex flex-wrap align-items-center" style="grid-column:1/-1;gap:6px">');
	if (a.LINK_SUBMIT_DT) $state.append($('<span class="rc-self">').text('본인 제출 ' + md(a.LINK_SUBMIT_DT) + ' ' + a.LINK_SUBMIT_DT.substring(11)));
	else $state.append($('<span class="rc-self wait">').text('제출 전' + (live ? ' · 링크 보냄 ' + md(a.LINK_EXP_DT) + ' 만료' : '')));
	if (n.adminAt) $state.append($('<span class="rc-self adm">').text('관리자 수정 ' + n.adminAt));
	if (n.by === 'CAL') $state.append($('<span class="rc-fromcal">').text('📅 캘린더 보고에서 가져옴 ' + (n.calAt || '')));
	$state.append($('<span class="rc-step">').addClass(a.STEP_CD).text(STEP_NM[a.STEP_CD] || ''));
	if (linkLive(a) || a.LINK_SUBMIT_DT) $state.append($('<button type="button" class="btn btn-sm btn-link p-0">링크 다시 만들기</button>').attr('title', '지금 링크를 막고 새 링크를 복사').on('click', function() {
		bootbox.confirm('새 링크를 만들까요? 지금 링크는 바로 막히고 진행 체크도 처음부터예요.', function(ok) { if (ok) { done = true; dlg.modal('hide'); newLink(a); } });
	}));
	$k.append($state);
	// 일정·담당자 한 줄 + 그 자리에서 고치기(팝업 없이) + 인터뷰 링크 복사 + 당사자 진행 체크
	var $sched = $('<div class="rc-schedline" style="grid-column:1/-1">'), $schedEdit = $('<div style="grid-column:1/-1">'), $chkLine = $('<div style="grid-column:1/-1">');
	function openEdit() {
		if ($schedEdit.children().length) return $schedEdit.find('input:visible').filter(function() { return !this.value; }).first().focus();
		var f = intvForm(a);
		$schedEdit.append($('<div class="rc-schededit">').append(f.$k).append($('<div class="d-flex align-items-center mt-2" style="gap:6px">')
			.append($('<button type="button" class="btn btn-sm btn-primary">저장</button>').on('click', function() {
				f.save(function(v) { $.extend(a, v); $schedEdit.empty(); paintSched(); });
			}))
			.append($('<button type="button" class="btn btn-sm btn-outline-secondary">닫기</button>').on('click', function() { $schedEdit.empty(); paintSched(); }))));
		paintSched();
		setTimeout(function() { $schedEdit.find('input:visible').filter(function() { return !this.value; }).first().focus(); }, 400); // 빈 칸으로 바로
	}
	function paintSched() {
		$sched.empty().append($('<span>').text('📅 ' + (a.INTV_DT ? intvWhen(a) : '일정 없음') + ' · ' + (WAY[a.INTV_WAY] || '-') + (a.INTV_PLACE ? ' · ' + a.INTV_PLACE : '')
			+ ' · 인터뷰 담당 ' + ([a.INTV_MGR_NM, a.INTV_MGR_TEL].filter(Boolean).join(' ') || '없음')))
			.append($('<button type="button" class="btn btn-sm btn-outline-primary py-0">').text($schedEdit.children().length ? '✕ 고치기 닫기' : '✎ 일정·인터뷰 담당자 고치기').on('click', function() {
				if ($schedEdit.children().length) { $schedEdit.empty(); return paintSched(); }
				openEdit();
			}))
			.append(a.STEP_CD === 'INTV' && ahead(a) ? $('<button type="button" class="btn btn-sm btn-outline-secondary py-0">🗓 일정 다시 조율</button>').on('click', function() { done = true; dlg.one('hidden.bs.modal', function() { interviewDialog(a, null, true); }).modal('hide'); }) : '')
			.append($('<button type="button" class="btn btn-sm btn-outline-secondary py-0">🔗 인터뷰 링크 복사</button>').attr('title', '당사자가 인터뷰 정보 확인 · 진행 체크 · 끝나면 기록 제출하는 링크(내 연락처가 같이 감)').on('click', function() {
				newLink(a, true, function() { paintSched(); paintChk(); }, openEdit);
			}));
	}
	function paintChk() { $chkLine.empty().append(a.LINK_TOKEN ? $('<span class="rc-note">').text('당사자 진행 ') : '').append(chkView(a, true)); }
	paintSched(); paintChk();
	$k.append($sched).append($schedEdit).append($chkLine);
	if (editNow) openEdit();
	$k.append($('<div class="rc-note" style="grid-column:1/-1">').text('통화로 들은 내용을 칩으로 골라요. 없는 예시는 「＋」로 바로 추가하면 다음부터 고를 수 있어요. ').append($edit));
	// 탭 4개: 위에 탭(고른 개수), 아래 탭마다 칸 묶음
	var $tabs = $('<div class="rc-ntabs" role="tablist" style="grid-column:1/-1">'), $panes = NOTE_TABS.map(function() { return $('<div class="rc-kv rc-note-kv rc-npane" role="tabpanel" style="grid-column:1/-1">'); });
	NOTE_TABS.forEach(function(t, i) {
		$tabs.append($('<button type="button" role="tab">').attr('aria-selected', i === 0).append($('<span>').text(t)).append($('<b class="rc-ncnt">')).on('click', function() {
			$tabs.find('button').attr('aria-selected', false); $(this).attr('aria-selected', true);
			$panes.forEach(function($p, j) { $p.prop('hidden', j !== i); });
		}));
		$panes[i].prop('hidden', i !== 0);
	});
	$k.append($tabs).append($panes);
	function counts() {
		var c = [0, 0, 0, 0];
		NOTE_CATS.forEach(function(x) { c[NOTE_TAB[x[0]]] += x[3] ? n[x[0]].length : n[x[0]] ? 1 : 0; });
		c[1] += $qa ? $qa.find('.q').filter(function() { return $.trim(this.value); }).length : 0;
		c[3] += $memo && $.trim($memo.val()) ? 1 : 0;
		$tabs.find('.rc-ncnt').each(function(i) { $(this).text(c[i] || ''); });
	}
	var $qa = null, $memo = null;
	$k.on('click input', function() { setTimeout(counts); });
	NOTE_CATS.forEach(function(c) {
		var key = c[0], $g = $('<span class="d-flex flex-wrap" style="gap:4px" role="group">').attr('aria-label', c[2]);
		function opts() { var l = (D.intvCodes && D.intvCodes[c[1]]) || []; return (key === 'tech' ? skills.filter(function(x) { return l.indexOf(x) < 0; }) : []).concat(l); }
		function on(v) { return c[3] ? n[key].indexOf(v) >= 0 : n[key] === v; }
		function paint() {
			$g.empty();
			var list = opts();
			// 지난 기록에 있었는데 목록에서 빠진 값도 고른 채로 보인다
			(c[3] ? n[key] : n[key] ? [n[key]] : []).forEach(function(v) { if (list.indexOf(v) < 0) list.push(v); });
			list.forEach(function(v) {
				$g.append($('<button type="button" class="rc-wayb">').attr('aria-pressed', on(v)).text(v).on('click', function() {
					if (editing) {
						if ((D.intvCodes[c[1]] || []).indexOf(v) < 0) return; // 모집 요구 기술처럼 코드가 아닌 칩은 못 뺀다
						return bootbox.confirm('「' + v + '」 예시를 ' + c[2] + ' 목록에서 뺄까요? 이미 남긴 기록은 그대로예요.', function(ok) {
							if (ok) hrPost('/admin/recruit/intvCodeData.do', { KIND: c[1], ACT: 'DEL', NM: v }, function(res) { D.intvCodes = res.result; paint(); });
						});
					}
					if (c[3]) { var i = n[key].indexOf(v); if (i >= 0) n[key].splice(i, 1); else n[key].push(v); }
					else n[key] = n[key] === v ? '' : v; // 다시 누르면 풀기
					paint();
				}));
			});
			$g.append($('<button type="button" class="rc-wayb rc-add-code" title="예시 추가">＋</button>').on('click', function() {
				bootbox.prompt({ title: c[2] + ' 예시 추가', placeholder: '예) ' + (opts()[0] || ''), callback: function(v) {
					v = $.trim(v || '');
					if (!v) return;
					hrPost('/admin/recruit/intvCodeData.do', { KIND: c[1], ACT: 'ADD', NM: v }, function(res) {
						D.intvCodes = res.result;
						if (c[3]) { if (n[key].indexOf(v) < 0) n[key].push(v); } else n[key] = v; // 추가한 것은 바로 고른 상태로
						paint();
					});
				} });
			}));
		}
		paint();
		$panes[NOTE_TAB[key]].append($('<label>').text(c[2]).append(c[3] ? $('<small class="d-block text-muted font-weight-normal">').text('여러 개') : c[4] ? $('<small class="d-block text-muted font-weight-normal">').text(c[4]) : '')).append($g);
	});
	// 기억나는 질문과 답변(여러 쌍) — 나중에 모의 인터뷰 자료로 쓴다
	$qa = $('<div class="rc-qa">');
	function qaRow(x) {
		var $row = $('<div class="rc-qa-row">')
			.append($('<textarea rows="1" class="form-control form-control-sm q" maxlength="500" placeholder="질문 (예: Spring 트랜잭션 전파는 어떻게 썼나요?)">').val(x.q || ''))
			.append($('<textarea rows="2" class="form-control form-control-sm a" maxlength="2000" placeholder="뭐라고 답했는지 (기억나는 만큼)">').val(x.a || ''))
			.append($('<button type="button" class="btn btn-sm btn-link text-danger p-0" aria-label="이 질문 지우기">✕</button>').on('click', function() { $row.remove(); }));
		$qa.append($row);
		return $row;
	}
	(n.qa && n.qa.length ? n.qa : [{}]).forEach(qaRow);
	var $addQ = $('<button type="button" class="btn btn-sm btn-outline-primary mt-1">＋ 질문 추가</button>').on('click', function() { qaRow({}).find('.q').focus(); });
	$panes[1].append($('<label>').text('기억나는 질문').append($('<small class="d-block text-muted font-weight-normal">').text('질문 · 답변'))).append($('<div>').append($qa).append($addQ));
	$memo = $('<textarea rows="2" class="form-control form-control-sm" maxlength="1000" placeholder="그 밖에 들은 것 (선택)">').val(n.memo || '');
	$panes[3].append('<label>메모</label>').append($memo);
	counts();
	function collect() {
		n.qa = $qa.find('.rc-qa-row').map(function() { return { q: $.trim($(this).find('.q').val()), a: $.trim($(this).find('.a').val()) }; }).get().filter(function(x) { return x.q || x.a; });
		n.memo = $.trim($memo.val());
		delete n.r; delete n.comm; delete n.att; delete n.chk; delete n.ask; // 첫 버전(평가형) 칸은 새로 저장할 때 정리
		return n;
	}
	var before = JSON.stringify(collect());
	var dlg = bootbox.dialog({ title: '📝 ' + a.STAFF_NM + ' · ' + (r.CLIENT_NM || '') + ' 인터뷰 기록' + (a.INTV_DT ? ' (' + a.INTV_DT + ')' : ''), message: $k, size: 'large', className: 'rc-note-dlg', onEscape: true, buttons: {
		del: { label: '🗑 기록 지우기', className: 'btn-sm btn-outline-danger mr-1' + (a.INTV_NOTE ? '' : ' d-none'), callback: function() {
			bootbox.confirm('이 인터뷰 기록을 지울까요? 본인이 제출한 내용도 함께 지워져요(링크는 그대로).', function(ok) {
				if (ok) hrPost('/admin/recruit/noteData.do', { APPLY_SQ: a.APPLY_SQ, INTV_NOTE: '', SUMMARY: '' }, function() { done = true; dlg.modal('hide'); hrToast('인터뷰 기록을 지웠어요.'); reload(); });
			});
			return false;
		} },
		open: { label: '모집 상세 열기', className: 'btn-sm btn-outline-primary mr-auto' + (fromDetail ? ' d-none' : ''), callback: function() { done = true; dlg.one('hidden.bs.modal', function() { detail(a.RECRUIT_SQ); }); } },
		cancel: { label: '닫기', className: 'btn-sm btn-outline-secondary' },
		// 저장하면 인터뷰 결과 확인중(서버 note → autoStep). 본인 제출을 고쳤으면 관리자 수정 시각을 남긴다
		ok: { label: canCheck && a.LINK_SUBMIT_DT ? '✓ 확인 · 저장(결과 확인중으로)' : canCheck ? '저장(결과 확인중으로)' : '기록 저장', className: 'btn-sm ' + (canCheck && a.LINK_SUBMIT_DT ? 'btn-success' : 'btn-primary'), callback: function() {
			collect();
			if (n.by === 'SELF') { if (JSON.stringify(n) !== before) n.adminAt = nowYmdHm(); n.seenAt = nowYmdHm(); }
			hrPost('/admin/recruit/noteData.do', { APPLY_SQ: a.APPLY_SQ, INTV_NOTE: JSON.stringify(n), SUMMARY: noteSummary(n) }, function() {
				done = true;
				dlg.modal('hide');
				hrToast('인터뷰 기록을 저장했어요.');
				reload();
			});
			return false;
		} } } });
	if (wasNew) dlg.one('hidden.bs.modal', function() { if (!done) reload(); }); // 닫을 때 다시 불러와 ● 를 끈다
}

// ── 인터뷰 일정 ──
// 인터뷰 당사자에게 보낼 안내 글(카톡·문자에 붙여 넣기)
function intvWhen(a) {
	var d = a.INTV_DT || '';
	return d ? d.substring(0, 10) + ' (' + '일월화수목금토'.charAt(new Date(+d.substring(0, 4), +d.substring(5, 7) - 1, +d.substring(8, 10)).getDay()) + ') ' + d.substring(11, 16) + (a.INTV_END_DT ? ' ~ ' + a.INTV_END_DT.substring(11, 16) : '') : '(미정)';
}
// 일정 입력 칸(일정 창과 인터뷰 기록 창 안에서 같이 씀). save(done): 저장 뒤 done(보낸 값)
function intvForm(a) {
	var r = recruitOf(a.RECRUIT_SQ) || {}, cur = a.INTV_DT || '', way = a.INTV_WAY || 'FACE';
	var $d = $('<input type="date" class="form-control form-control-sm" id="ivD">').val(cur ? cur.substring(0, 10) : '');
	var $s = $('<input type="time" class="form-control form-control-sm" id="ivS" step="600">').val(cur ? cur.substring(11, 16) : '14:00');
	var $e = $('<input type="time" class="form-control form-control-sm" id="ivE" step="600" aria-label="끝 시각">').val(a.INTV_END_DT ? a.INTV_END_DT.substring(11, 16) : '');
	var $w = $('<span role="group" aria-label="방식">');
	$.each(WAY, function(k, v) { $w.append($('<button type="button" class="rc-wayb">').attr('aria-pressed', k === way).text(v).on('click', function() { way = k; $w.find('button').attr('aria-pressed', false); $(this).attr('aria-pressed', true); })); });
	var $p = $('<input class="form-control form-control-sm" id="ivP" maxlength="300">').val(a.INTV_PLACE || r.WORK_AREA || '');
	var $mn = $('<input class="form-control form-control-sm" id="ivMn" maxlength="100" placeholder="이름">').val(a.INTV_MGR_NM || ''), $mt = $('<input class="form-control form-control-sm" id="ivMt" maxlength="50" placeholder="연락처" inputmode="tel" aria-label="인터뷰 담당자 연락처">').val(a.INTV_MGR_TEL || '');
	var $g = $('<textarea class="form-control form-control-sm" id="ivG" rows="2" maxlength="500" placeholder="당사자에게 보일 안내 (예: 소속은 ○○로 하시면 됩니다)">').val(a.INTV_GUIDE || '');
	var $k = $('<div class="rc-kv">').append('<label for="ivD">일시</label>').append($('<div class="rc-when">').append($d).append($s).append('~').append($e))
		.append('<label>방식</label>').append($w).append('<label for="ivP">장소</label>').append($p)
		.append('<label for="ivMn">인터뷰 담당자</label>').append($('<div class="d-flex" style="gap:4px">').append($mn).append($mt))
		.append('<label for="ivG">안내</label>').append($g)
		.append('<label>알림</label>').append('<span class="small">✉ 저장하면 본인 회사 메일(없으면 개인 메일)로 자동 발송 · 바꾸거나 취소해도 다시 보내요(인터뷰 담당자·안내만 바꾸거나 지난 일정이면 안 보냄)</span>');
	// 알림톡: 처음 잡는 일정은 보낼지만, 잡힌 일정은 글마다 상태(지난 일정도 보낸 기록은 보임)
	var o = origOf(a), $talk = $('<input type="checkbox">').prop('checked', o.FROM_CAL !== 'Y'), chg = null, $chg = $('<div style="grid-column:1/-1">');
	if (!D.talkOn) $k.append('<label>알림톡</label>').append('<span class="rc-note">꺼져 있어요(⚙ 알림톡 설정)</span>');
	else if (!o.INTV_DT) $k.append($('<div style="grid-column:1/-1">').append($('<div class="rc-talk mt-0">').append($('<label>').append($talk).append(' 💬 본인에게 알림톡 보내기')).append('<div class="rc-note">저장하면 확정 안내가 바로 가고, 전날·당일·도착·시작·종료 때 자동으로 가요.</div>')));
	else $k.append($chg).append($('<div style="grid-column:1/-1">').append(talkList(o).addClass('mt-0')));
	// 잡힌 일정의 일시·방식·장소를 바꾸면 변경 알림톡(사유) 칸이 나온다
	function paintChg() {
		var at = $d.val() + ' ' + $s.val(), end = o.INTV_END_DT ? o.INTV_END_DT.substring(11, 16) : '';
		var diff = at !== o.INTV_DT || way !== o.INTV_WAY || $.trim($p.val()) !== (o.INTV_PLACE || '') || (!!$e.val() && $e.val() !== end);
		if (D.talkOn && o.INTV_DT && diff && at > nowYmdHm()) { if (!chg) { chg = talkBox('본인에게 변경 알림톡 보내기', '변경 사유', WHY_CHANGE); $chg.append(chg.$el.addClass('mt-0')); } }
		else { chg = null; $chg.empty(); }
	}
	$k.on('input change', '#ivD, #ivS, #ivE, #ivP', paintChg);
	$w.on('click', paintChg);
	paintChg();
	return { $k: $k, save: function(done) {
		if (!$d.val() || !$s.val()) return bootbox.alert('날짜와 시작 시각을 넣어 주세요.');
		if (chg && !chg.ok()) return;
		var sent = { APPLY_SQ: a.APPLY_SQ, INTV_DT: $d.val() + ' ' + $s.val(), INTV_END_DT: $e.val() ? $d.val() + ' ' + $e.val() : '', INTV_WAY: way, INTV_PLACE: $p.val(), INTV_MGR_NM: $mn.val(), INTV_MGR_TEL: $mt.val(), INTV_GUIDE: $g.val() }, more = !D.talkOn ? {} : !o.INTV_DT ? { TALK: $talk.prop('checked') ? 'Y' : 'N' } : chg && chg.why() ? { CHG_TALK: 'Y', WHY: chg.why() } : {};
		hrPost('/admin/recruit/interviewData.do', $.extend({}, sent, more), function(res) {
			// 끝 시각을 비우면 서버가 1시간 뒤로 잡는다
			if (!sent.INTV_END_DT) { var h = +$s.val().substring(0, 2) + 1; sent.INTV_END_DT = $d.val() + ' ' + (h > 23 ? '23:59' : ('0' + h).slice(-2) + $s.val().substring(2)); }
			notes(res.result); done(sent); reload();
		});
	} };
}
// 앞으로 잡힌 인터뷰면 위에서 「새 일정으로 변경 / 일정 다시 조율」을 고른다(re: 다시 조율부터). 다시 조율하면 기존 일정을 지우고 가능 시간을 묻는다
function interviewDialog(a, done, re) {
	var r = recruitOf(a.RECRUIT_SQ) || {}, o = origOf(a), f = intvForm(a), $m = $('<div>').append(f.$k), ask = null, t = null;
	if (o.STEP_CD === 'INTV' && ahead(o)) {
		ask = askForm(o);
		if (D.talkOn) t = talkBox('본인에게 재조율 알림톡 보내기', '변경 사유', WHY_CHANGE);
		var $re = $('<div class="rc-ask" hidden>').append(ask.$el).append(t ? t.$el : '').append($('<div class="alert alert-warning py-1 px-2 small mt-2 mb-0">').text('기존 일정 ' + mdw(o.INTV_DT) + ' ' + o.INTV_DT.substring(11, 16) + ' 은 지워지고 인터뷰대기로 돌아가요.'));
		var $tabs = $('<div class="rc-ttabs" role="tablist">');
		[['새 일정으로 변경', false], ['일정 다시 조율', true]].forEach(function(x) { $tabs.append($('<button type="button" role="tab">').text(x[0]).on('click', function() { show(x[1]); })); });
		$m.prepend($tabs).append($re);
	}
	function show(v) {
		re = v;
		$tabs.children().each(function(i) { $(this).attr('aria-selected', !!i === v); });
		f.$k.prop('hidden', v).toggleClass('d-none', v); $re.prop('hidden', !v);
		dlg.find('.modal-footer .btn-primary').text(v ? '다시 조율' : '일정 저장');
	}
	var dlg = bootbox.dialog({ title: '🎤 ' + a.STAFF_NM + ' · ' + (r.CLIENT_NM || '') + ' 인터뷰 일정', message: $m, onEscape: true, buttons: {
		later: { label: '나중에', className: 'btn-sm btn-outline-secondary', callback: function() {
			if (a.STEP_CD === 'DOC') hrPost('/admin/recruit/stepData.do', { APPLY_SQ: a.APPLY_SQ, STEP_CD: 'INTV_WAIT' }, reload); // 일정을 비우면 인터뷰대기에 머문다
		} },
		ok: { label: '일정 저장', className: 'btn-sm btn-primary', callback: function() {
			if (re) {
				if (t && !t.ok()) return false;
				var why = t ? t.why() : '';
				ask.post({ ACT: 'REASK', TALK: why ? 'Y' : 'N', WHY: why }, function(k) { dlg.modal('hide'); if (why) hrToast(o.STAFF_NM + ' 님에게 재조율 알림톡을 보내요.'); else askCopy(o, k); reload(); });
				return false;
			}
			f.save(function(sent) { dlg.modal('hide'); if (done) done(sent); });
			return false;
		} } } });
	if (ask) show(!!re);
}

// ── 투입확정(항상 확인·추가 입력) ──
function joinDialog(a) {
	var r = recruitOf(a.RECRUIT_SQ) || {}, draft = {};
	try { draft = JSON.parse(a.DRAFT || '{}') || {}; } catch (e) { draft = {}; }
	var st = personState(a.STAFF_SQ), last = st.row || {};
	var grade = hrAllCodes('HR_DEPLOY_GRADE').filter(function(c) { return String(r.GRADE_TXT || '').indexOf(c.NM) === 0; })[0];
	function v(k, def) { return draft[k] !== undefined && draft[k] !== '' ? draft[k] : def; }
	function partnerSel(name, val, kind) {
		var $s = $('<select class="form-control form-control-sm">').attr({ name: name, id: 'jn_' + name }).append('<option value=""></option>');
		D.partners.filter(function(p) { return p.USE_YN === 'Y' && p[kind] !== 'N'; }).forEach(function(p) { $s.append($('<option>').val(p.PARTNER_SQ).text(p.PARTNER_NM)); });
		return $s.val(val || '');
	}
	function inp(name, val, type) { return $('<input class="form-control form-control-sm">').attr({ name: name, id: 'jn_' + name, type: type || 'text' }).val(val == null ? '' : val); }
	var $k1 = $('<div class="rc-kv">')
		.append('<label for="jn_CLIENT_NM">고객사</label>').append(inp('CLIENT_NM', v('CLIENT_NM', r.CLIENT_NM)))
		.append('<label for="jn_PRJ_NM">프로젝트</label>').append(inp('PRJ_NM', v('PRJ_NM', r.PRJ_NM)))
		.append('<label for="jn_GRADE_CD">등급</label>').append(hrControl({ code: 'HR_DEPLOY_GRADE' }, v('GRADE_CD', grade ? grade.CD : '')).attr({ name: 'GRADE_CD', id: 'jn_GRADE_CD' }))
		.append('<label for="jn_SALE_PARTNER_SQ">매출처</label>').append(partnerSel('SALE_PARTNER_SQ', v('SALE_PARTNER_SQ', r.SALE_PARTNER_SQ), 'SALE_YN'))
		.append('<label for="jn_WORK_AREA">근무지역</label>').append(inp('WORK_AREA', v('WORK_AREA', r.WORK_AREA)))
		.append('<label for="jn_START_DT">투입일 *</label>').append($('<div class="d-flex align-items-center" style="gap:4px">').append(inp('START_DT', v('START_DT', r.START_DT), 'date')).append('~').append(inp('END_DT', v('END_DT', r.END_DT), 'date').attr('aria-label', '철수일')));
	var way = v('WORK_WAY', '상주'), $way = $('<span role="group" aria-label="근무 방식">');
	['상주', '재택', '혼합'].forEach(function(w) { $way.append($('<button type="button" class="rc-wayb">').attr('aria-pressed', w === way).text(w).on('click', function() { way = w; $way.find('button').attr('aria-pressed', false); $(this).attr('aria-pressed', true); })); });
	var $k2 = $('<div class="rc-kv">')
		.append('<label for="jn_EMP_TYPE_CD">형태 *</label>').append($('<div class="d-flex align-items-center" style="gap:6px">').append(hrControl({ code: 'HR_EMP_TYPE' }, v('EMP_TYPE_CD', last.EMP_TYPE_CD || '')).attr({ name: 'EMP_TYPE_CD', id: 'jn_EMP_TYPE_CD' }).css('width', 'auto')).append(last.EMP_TYPE_CD ? '<span class="rc-note">지난 투입 값 제안</span>' : ''))
		.append('<label for="jn_BUY_PARTNER_SQ">매입처</label>').append($('<div class="d-flex align-items-center" style="gap:6px">').append(partnerSel('BUY_PARTNER_SQ', v('BUY_PARTNER_SQ', last.BUY_PARTNER_SQ), 'BUY_YN').css('width', 'auto')).append('<span class="rc-note">프리·외주일 때</span>'));
	if (D.canPay) {
		$k2.append('<label for="jn_SALE_PRICE">매출단가 🔒</label>').append($('<div class="d-flex align-items-center" style="gap:6px">').append(inp('SALE_PRICE', v('SALE_PRICE', '')).attr('inputmode', 'numeric').css('width', '160px')).append($('<span class="rc-note">').text(r.PRICE_TXT ? "모집 단가 '" + r.PRICE_TXT + "' 참고" : '')))
			.append('<label for="jn_COST_PRICE">계약단가 🔒</label>').append($('<div class="d-flex align-items-center" style="gap:6px">').append(inp('COST_PRICE', v('COST_PRICE', '')).attr('inputmode', 'numeric').css('width', '160px')).append($('<span class="rc-note">').text(last.COST_PRICE ? '지난 투입 ' + Number(last.COST_PRICE).toLocaleString() : '')));
	}
	$k2.append('<label>근무 방식</label>').append($way).append('<label for="jn_MEMO">메모</label>').append(inp('MEMO', v('MEMO', '')).attr('placeholder', '계약 조건·특이사항'));
	var $f = $('<div>').append('<div class="small mb-2">투입현황에 <b>투입 예정</b>으로 등록하기 전에 확인·추가 입력을 받아요.</div>')
		.append('<div class="small font-weight-bold mb-1">① 모집에서 채운 값 <span class="rc-note font-weight-normal">— 확인만, 고쳐도 돼요</span></div>').append($k1)
		.append('<div class="small font-weight-bold mt-3 mb-1" style="color:#e67700">② 추가 입력 <span class="rc-note font-weight-normal">— 모집 정보로는 정해지지 않는 값</span></div>').append($('<div class="rc-join2">').append($k2))
		.append($('<div class="rc-note mt-1">').text('* 는 꼭 입력. ' + (D.canPay ? '🔒 단가는 급여 권한자에게만 보여요.' : '단가는 급여 권한자만 넣을 수 있어 비워 둔 채 등록돼요(투입현황에서 권한자가 넣어요).')));
	function data(draftYn) {
		var d = { APPLY_SQ: a.APPLY_SQ, DRAFT: draftYn ? 'Y' : 'N', WORK_WAY: way };
		$f.find('[name]').each(function() { d[this.name] = $.trim($(this).val()); });
		if (d.SALE_PRICE) d.SALE_PRICE = d.SALE_PRICE.replace(/[^\d]/g, '');
		if (d.COST_PRICE) d.COST_PRICE = d.COST_PRICE.replace(/[^\d]/g, '');
		return d;
	}
	var dlg = bootbox.dialog({ title: '✅ ' + a.STAFF_NM + ' 투입확정', message: $f, size: 'large', onEscape: true, buttons: {
		cancel: { label: '취소', className: 'btn-sm btn-outline-secondary' },
		draft: { label: '임시 저장', className: 'btn-sm btn-outline-primary', callback: function() { hrPost('/admin/recruit/joinData.do', data(true), function() { dlg.modal('hide'); hrToast('임시 저장했어요(투입대기).'); reload(); }); return false; } },
		ok: { label: '투입확정 · 투입 예정 등록', className: 'btn-sm btn-primary', callback: function() {
			var d = data(false);
			if (!d.EMP_TYPE_CD || !d.START_DT) { bootbox.alert('형태와 투입일을 넣어 주세요.'); return false; }
			hrPost('/admin/recruit/joinData.do', d, function(res) {
				dlg.modal('hide');
				hrToast(a.STAFF_NM + ' 투입확정 · 투입현황에 투입 예정으로 등록했어요.');
				var others = res.result.others || [];
				if (!others.length) return reload();
				bootbox.confirm({ title: '다른 모집 ' + others.length + '건 진행 중', message: $('<div>').append('<p class="mb-1">같은 사람이 다른 모집에서도 진행 중이에요. 모두 취소할까요?</p>').append($('<ul class="mb-0">').append(others.map(function(o) { return $('<li>').text((o.CLIENT_NM || '') + ' ' + (o.PRJ_NM || '') + ' · ' + STEP_NM[o.STEP_CD]); }))),
					buttons: { confirm: { label: '모두 탈락 처리', className: 'btn-sm btn-danger' }, cancel: { label: '그대로 두기', className: 'btn-sm btn-outline-secondary' } },
					callback: function(yes) {
						if (!yes) return reload();
						(function next(i) { if (i >= others.length) return reload(); hrPost('/admin/recruit/stepData.do', { APPLY_SQ: others[i].APPLY_SQ, STEP_CD: 'DROP', REASON: '다른 모집 투입확정' }, function() { next(i + 1); }, function() { next(i + 1); }); })(0);
					} });
			});
			return false;
		} } } });
}

</script>
</body>
</html>
