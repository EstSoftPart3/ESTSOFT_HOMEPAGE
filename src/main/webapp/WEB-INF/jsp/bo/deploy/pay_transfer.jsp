<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_head.jspf"%>
<%@ include file="/WEB-INF/jsp/bo/deploy/deploy_common.jspf"%>
<style>
	#tfHead th, #tfBody td { white-space: nowrap; vertical-align: middle; }
	#tfBody td.n, #tfHead th.n { text-align: right; font-variant-numeric: tabular-nums; }
	#tfBody tr.ps-secret td { background-color: #f4effc; }
	#tfBody tr.tf-bad td { background: #fff5f5; color: #c92a2a; }
	#tfBody tr.tf-off td { color: #9aa4ac; }
	.pl-scroll { max-height: 68vh; overflow: auto; }
	.ps-bar { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; background: #eef9fc; border: 1px solid #b9dbe6; border-radius: 8px; padding: 7px 10px; margin: 4px 0 8px; }
	.tf-sum b { font-variant-numeric: tabular-nums; }
	#tfBody td.tf-ed { cursor: pointer; }
	#tfBody td.tf-ed:hover { background: #eef6ff; }
	/* 급여관리 화면의 탭 안(?embed=1): 제목·달은 급여관리 쪽 것을 쓴다 */
	.ps-embed .bTitle, .ps-embed #ymBox { display: none !important; }
</style>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_open.jspf"%>
				<div class="card-header d-flex flex-wrap align-items-center" style="gap:8px">
					<h3 class="card-title bTitle"><b>급여이체</b></h3>
					<div class="ml-auto d-flex align-items-center flex-wrap" style="gap:6px" id="ymBox">
						<button type="button" class="btn btn-sm btn-outline-secondary" id="prevYm" aria-label="이전 달">◀</button>
						<input type="month" id="ym" class="form-control form-control-sm" style="width:150px" aria-label="급여 월">
						<button type="button" class="btn btn-sm btn-outline-secondary" id="nextYm" aria-label="다음 달">▶</button>
					</div>
				</div>
				<div class="card-body">
					<%-- 검색필터 한 상자(급여명세서와 같게): 1줄 형태 체크 칩, 2줄 급여·사업소득 탭 --%>
					<div class="bo-flt">
						<div class="flt-row"><div class="pl-chks flt-chk" id="chks" role="group" aria-label="형태"></div></div>
						<div class="flt-row"><div class="cate-tabs flt-tabs" id="tfTabs" role="tablist" aria-label="급여·사업소득"></div></div>
					</div>
					<div class="ps-bar">
						<span class="tf-sum" id="tfSum"></span>
						<span class="small text-muted" id="tfHint"></span>
						<div class="ml-auto d-flex" style="gap:6px">
							<button type="button" class="btn btn-sm btn-outline-success" id="btnXl">⬇ 엑셀</button>
						</div>
					</div>
					<div class="pl-scroll">
						<table class="table table-sm cal-table mb-0">
							<thead id="tfHead"></thead>
							<tbody id="tfBody"></tbody>
						</table>
					</div>
				</div>
			<%@ include file="/WEB-INF/jsp/bo/boinclude/page_close.jspf"%>

	<%@ include file="/WEB-INF/jsp/bo/boinclude/page_script.jspf"%>

	<script>
	// 형태 칩 [키, 이름, 탭]. 모르는 형태는 「기타」
	var TYPES = [['REGULAR', '정규', 'PAY'], ['PROBATION', '수습', 'PAY'], ['SPECIAL', '특고프리', 'PAY'], ['EMP_INS', '고용보험알바', 'PAY'], ['FREE', '일반프리', 'PAY'], ['FEE_FREE', '일반프리(수수료)', 'PAY'], ['ETC', '기타', 'PAY'], ['_OFFICE', '내근직', 'PAY'], ['_REST', '휴직중', 'PAY'],
		['BIZ', '사업자프리', 'BIZ'], ['VENDOR', '업체', 'BIZ']];
	var TYPE_NM = {}; TYPES.forEach(function(t) { TYPE_NM[t[0]] = t[1]; });
	var EMBED = /[?&]embed=1\b/.test(location.search), qYm = /[?&]ym=(\d{4}-\d{2})\b/.exec(location.search);
	if (EMBED) document.documentElement.className += ' ps-embed';
	var ym = qYm ? qYm[1] : moment().subtract(1, 'months').format('YYYY-MM'), tab = 'PAY', data = null, checked = {}, off = {}, noVat = {};
	TYPES.forEach(function(t) { checked[t[0]] = true; });
	// 사업소득은 부가세 10% 가 기본(12/10 사용자). 끈 줄(사람·업체)만 이 브라우저에 기억해 다음 달에도 그대로
	try { noVat = JSON.parse(localStorage.getItem('payTransferNoVat')) || {}; } catch (e) {}
	function saveVat() { try { localStorage.setItem('payTransferNoVat', JSON.stringify(noVat)); } catch (e) {} }

	$(function() {
		$('#ym').val(ym).on('change', function() { if (this.value) { ym = this.value; load(); } });
		$('#prevYm, #nextYm').on('click', function() { ym = moment(ym + '-01').add(this.id === 'prevYm' ? -1 : 1, 'months').format('YYYY-MM'); $('#ym').val(ym); load(); });
		$('#tfTabs').on('click', '.cate-tab', function() { tab = $(this).attr('data-tab'); render(); });
		$('#tfHead').on('change', '#pickAll', function() { var on = this.checked; shown().forEach(function(r) { if (on) delete off[r.KEY]; else off[r.KEY] = true; }); render(); });
		$('#tfBody').on('change', 'input.tf-pick', function() { if (this.checked) delete off[this.value]; else off[this.value] = true; render(); })
			.on('change', 'input.tf-vat', function() { if (this.checked) delete noVat[this.value]; else noVat[this.value] = true; saveVat(); render(); });
		$('#btnXl').on('click', download);
		load();
	});

	function load() {
		off = {};
		hrPost('/admin/pay/transfer/listData.do', { YM: ym }, function(res) { data = res.result; render(); });
	}
	// 내근직·휴직중은 급여관리처럼 고용형태 칩 대신 그 칩에만 센다
	function typeOf(r) { return r.STATE ? '_' + r.STATE : TYPE_NM[r.TYPE] ? r.TYPE : (r.TAB === 'BIZ' ? 'VENDOR' : 'ETC'); }
	function inTab(t) { return (data ? data.rows : []).filter(function(r) { return r.TAB === t; }); }
	// 시크릿은 급여명세서처럼 형태 칩과 따로: 「🔒 시크릿」 칩(처음엔 꺼짐)으로만 보이고 맨 위로
	function shown() { return inTab(tab).filter(function(r) { return r.SECRET ? !!checked._SECRET : checked[typeOf(r)]; }).sort(function(a, b) { return (b.SECRET ? 1 : 0) - (a.SECRET ? 1 : 0); }); }
	function picked() { return shown().filter(function(r) { return !r.PROBLEM && !off[r.KEY]; }); }
	function vatOf(r) { return tab === 'BIZ' && !noVat[r.KEY] ? Math.floor(Number(r.AMT) / 10) : 0; }

	function render() {
		if (!data) return;
		var pay = inTab('PAY').length, biz = inTab('BIZ').length;
		$('#tfTabs').empty().append(hrTab('PAY', '급여', pay, tab === 'PAY')).append(hrTab('BIZ', '사업소득', biz, tab === 'BIZ'));
		if (EMBED) try { parent.xferCnt = pay + biz; parent.$('#payTabs .cate-tab[data-tab=xfer] .cnt').text(pay + biz); } catch (e) {}
		var mine = TYPES.filter(function(t) { return t[2] === tab; }), all = inTab(tab);
		var chips = data.secretViewer ? [{ k: '_SECRET', name: '🔒 시크릿', cls: 'secret', n: all.filter(function(r) { return r.SECRET; }).length }] : [];
		mine.forEach(function(t) { chips.push({ k: t[0], name: t[1], n: all.filter(function(r) { return !r.SECRET && typeOf(r) === t[0]; }).length }); });
		boChips('#chks', chips, checked, render);
		var biz2 = tab === 'BIZ', list = shown(), sel = picked();
		var $h = $('<tr>').append($('<th>').append($('<input type="checkbox" id="pickAll" aria-label="보이는 줄 전체 선택">').prop('checked', sel.length > 0 && sel.length === list.filter(function(r) { return !r.PROBLEM; }).length)))
			.append($('<th>').text(biz2 ? '받는 곳' : '성명')).append($('<th>').text('형태')).append($('<th>').text('은행')).append($('<th>').text('계좌'));
		if (biz2) $h.append($('<th>').text('예금주')).append($('<th class="n">').text('원금')).append($('<th>').text('부가세 10%')).append($('<th class="n">').text('부가세')).append($('<th class="n">').text('총액'));
		else $h.append($('<th class="n">').text('금액'));
		$('#tfHead').empty().append($h.append($('<th>').text('비고')));
		var $b = $('#tfBody').empty();
		if (!list.length) $b.append($('<tr>').append($('<td class="cal-empty">').attr('colspan', biz2 ? 11 : 7).text('이 달에 이체할 줄이 없습니다')));
		list.forEach(function(r) {
			var bad = !!r.PROBLEM, on = !bad && !off[r.KEY], v = vatOf(r);
			// ✎ 수정: 직원 줄·거래처가 있는 업체 줄만(거래처 관리에 없는 업체는 거래처 관리에서 먼저 등록). 은행·계좌·예금주 칸 어디를 눌러도 같은 팝업(피드백 15)
			var edit = /^S\d+$/.test(r.KEY) || !!r.PARTNER, ed = function($td) { return edit ? $td.addClass('tf-ed').attr('title', '눌러서 은행·계좌' + (r.PARTNER ? '·예금주' : '') + ' 수정').on('click', function(e) { if (!$(e.target).is('button')) accPopup(r); }) : $td; };
			var $tr = $('<tr>').toggleClass('ps-secret', !!r.SECRET).toggleClass('tf-bad', bad).toggleClass('tf-off', !bad && !on)
				.append($('<td>').append($('<input type="checkbox" class="tf-pick pl-chk">').val(r.KEY).prop({ checked: on, disabled: bad }).attr('aria-label', r.NAME + ' 엑셀에 넣기')))
				.append($('<td>').append(r.SECRET ? $('<span title="시크릿">').text('🔒 ') : '').append(document.createTextNode(r.NAME))).append($('<td>').text((TYPE_NM[r.TYPE] || TYPE_NM[typeOf(r)]) + (r.STATE ? ' · ' + TYPE_NM['_' + r.STATE] : '')))
				.append(ed($('<td>').text((r.BANK_CD ? r.BANK_CD + ' ' : '') + (r.BANK_NM || '—'))))
				.append(ed($('<td class="text-nowrap">').text(r.ACCOUNT || '—').append(edit ? $('<button type="button" class="btn btn-xs btn-outline-secondary ml-2 py-0">').text('✎ 수정').attr('aria-label', r.NAME + ' 은행·계좌 수정').on('click', function() { accPopup(r); }) : '')));
			if (biz2) $tr.append(ed($('<td>').text(r.HOLDER || ''))).append($('<td class="n">').text(dpWon(r.AMT)))
				.append($('<td class="text-center">').append($('<input type="checkbox" class="tf-vat">').val(r.KEY).prop('checked', !noVat[r.KEY]).attr('aria-label', r.NAME + ' 부가세 10% 더하기')))
				.append($('<td class="n">').text(v ? dpWon(v) : '')).append($('<td class="n font-weight-bold">').text(dpWon(Number(r.AMT) + v)));
			else $tr.append($('<td class="n font-weight-bold">').text(dpWon(r.AMT)));
			var noteD = r.NOTE_D || '';
			var note = [r.PROBLEM ? '⚠ ' + r.PROBLEM : '', r.NOTE || '', r.WHO ? r.WHO.length + '명(' + r.WHO.join(', ') + ')' : ''].filter(Boolean).join(' · ');
			// 비고는 한 줄로, 마우스를 올리면 급여관리 꼬리표 설명 전체
			$b.append($tr.append($('<td class="text-truncate" style="max-width:520px">').text(note).attr('title', [note, noteD].filter(Boolean).join('\n\n') || null)));
		});
		var amt = sel.reduce(function(s, r) { return s + Number(r.AMT); }, 0), vs = sel.reduce(function(s, r) { return s + vatOf(r); }, 0), bad = list.filter(function(r) { return r.PROBLEM; }).length;
		$('#tfSum').empty().append($('<b>').text(sel.length + (biz2 ? '건' : '명') + ' 선택'))
			.append(biz2 ? ' · 원금 <b>' + dpWon(amt) + '</b> · 부가세 <b>' + dpWon(vs) + '</b> · 총액 <b>' + dpWon(amt + vs) + '</b>원' : ' · 합계 <b>' + dpWon(amt) + '</b>원');
		$('#tfHint').text('지급일 ' + (data.PAY_DT || '') + (data.closed ? '' : ' · 마감 전(바뀔 수 있음)') + (bad ? ' · ⚠ 빨간 줄 ' + bad + '건은 엑셀에서 빠짐' : '') + ' · 엑셀은 이름 → 금액 순');
		$('#btnXl').text('⬇ 엑셀 (' + (biz2 ? data.FILE_BIZ : data.FILE_PAY) + ')').prop('disabled', !sel.length);
	}

	// [이름, 코드] — 이름은 서버 PayTransferService.bankCode 가 같은 코드로 읽는 것만
	var BANK_NMS = [['기업은행', '003'], ['국민은행', '004'], ['농협은행', '011'], ['우리은행', '020'], ['신한은행', '088'], ['하나은행', '081'], ['카카오뱅크', '090'], ['토스뱅크', '092'], ['케이뱅크', '089'],
		['SC제일은행', '023'], ['iM뱅크(대구)', '031'], ['부산은행', '032'], ['경남은행', '039'], ['광주은행', '034'], ['전북은행', '037'], ['제주은행', '035'], ['새마을금고', '045'], ['신협', '048'],
		['우체국', '071'], ['수협은행', '007'], ['KDB산업은행', '002'], ['씨티은행', '027'], ['저축은행', '050']];
	function codeOf(bank) { var b = BANK_NMS.filter(function(x) { return x[0] === bank; })[0]; return b ? b[1] : ''; }
	// 숫자만 적은 계좌번호에 은행별 - 넣기. 표는 서버(PayTransferService.ACC_FMT)가 준다: [은행코드, 자릿수, '끊는 길이,...']. 모르는 은행·자릿수는 적은 그대로
	function accFmt(code, v) {
		var a = String(v || '').trim(), d = a.replace(/\D/g, ''), f = ((data && data.ACC_FMT) || []).filter(function(x) { return x[0] === code && Number(x[1]) === d.length; })[0];
		if (!f || /-/.test(a)) return a;
		var out = [], i = 0;
		f[2].split(',').forEach(function(n) { out.push(d.substr(i, Number(n))); i += Number(n); });
		return out.join('-');
	}
	function staffOf(r) { return /^[SB]\d+$/.test(r.KEY) ? r.KEY.substring(1) : null; }
	// ✎ 수정: 은행·계좌 팝업. 직원 줄은 인사카드에, 업체 줄(거래처)은 거래처 관리에 저장하고 목록을 다시 읽는다
	function accPopup(r) {
		var $s = $('<select class="form-control form-control-sm">').append($('<option value="">').text('은행 선택'));
		BANK_NMS.forEach(function(b) { $s.append($('<option>').val(b[0]).text(b[1] + ' ' + b[0])); });
		var cur = BANK_NMS.filter(function(b) { return b[1] === r.BANK_CD; })[0];
		if (cur) $s.val(cur[0]);
		var $i = $('<input type="text" class="form-control form-control-sm" inputmode="numeric" maxlength="30" placeholder="숫자만 적어도 은행에 맞게 - 가 들어갑니다">');
		var $hint = $('<div class="small text-muted mt-1">');
		var fmt = function() { $hint.text($i.val() ? '저장될 계좌: ' + accFmt(codeOf($s.val()), $i.val()) : ''); };
		$i.on('input', fmt).on('blur', function() { this.value = accFmt(codeOf($s.val()), this.value); fmt(); });
		$s.on('change', function() { $i.val(accFmt(codeOf($s.val()), $i.val().replace(/-/g, ''))); fmt(); }); // 은행을 바꾸면 - 자리도 다시
		var where = r.PARTNER ? '거래처 관리(' + r.PARTNER + ')' : '인사카드';
		// 예금주는 업체 줄만(비우면 거래처 이름이 예금주로 나감). 엑셀 사업소득 D·E 칸에 들어가는 값
		var $h = r.PARTNER ? $('<input type="text" class="form-control form-control-sm" maxlength="200" placeholder="비우면 거래처 이름(' + r.PARTNER + ')">').val(r.HOLDER === r.PARTNER ? '' : (r.HOLDER || '')) : null;
		bootbox.dialog({ title: r.NAME + ' 은행·계좌' + (r.PARTNER ? '·예금주' : '') + ' 수정', message: $('<div>')
				.append($('<div class="small text-muted mb-2">').text('지금: ' + (r.BANK_NM || '은행 없음') + ' ' + (r.ACCOUNT || '계좌 없음') + (r.PARTNER ? ' · 예금주 ' + (r.HOLDER || '') : '') + ' · 저장하면 ' + where + '도 같이 바뀝니다.'))
				.append($('<label class="small mb-1">').text('은행'), $s, $('<label class="small mb-1 mt-2">').text(r.PARTNER ? '새 계좌번호 (비우면 은행·계좌는 그대로)' : '새 계좌번호'), $i, $hint)
				.append($h ? [$('<label class="small mb-1 mt-2">').text('예금주'), $h] : []),
			buttons: { cancel: { label: '취소', className: 'btn-outline-secondary' }, ok: { label: '저장', className: 'btn-primary', callback: function() {
				var bank = $s.val(), acc = accFmt(codeOf(bank), $i.val());
				if (!bank && (acc || !$h)) { bootbox.alert('은행을 골라 주세요.'); return false; }
				// 업체 줄은 계좌를 비우면 예금주만 바꿈(계좌는 가려져 있어 다시 채울 수 없음)
				if (!acc && !$h) { bootbox.alert('계좌번호를 적어 주세요.'); return false; }
				var p = { BANK_NM: bank, ACCOUNT: acc };
				if (staffOf(r)) p.STAFF_SQ = staffOf(r);
				if (r.PARTNER) { p.PARTNER_NM = r.PARTNER; p.HOLDER = $.trim($h.val()); }
				hrPost('/admin/pay/transfer/saveAccountData.do', p, function() { hrToast(r.NAME + ' 계좌를 ' + where + '에 저장했습니다.'); load(); });
			} } } });
		setTimeout(function() { $i.trigger('focus'); }, 300);
	}

	// 고른 줄·부가세를 보내 엑셀을 받는다(오류는 글로 돌아온다)
	function download() {
		var sel = picked(), p = new URLSearchParams();
		p.append('YM', ym); p.append('KIND', tab);
		sel.forEach(function(r) { p.append('KEY', r.KEY); if (vatOf(r)) p.append('VAT', r.KEY); });
		fetch('/admin/pay/transfer/excel.do', { method: 'POST', body: p, credentials: 'same-origin' }).then(function(res) {
			if (!res.ok) return res.text().then(function(t) { bootbox.alert(t || '내려받지 못했습니다.'); });
			// 로그인이 풀리면 로그인 화면(HTML)이 200 으로 온다
			if ((res.headers.get('Content-Type') || '').indexOf('excel') < 0) { bootbox.alert('로그인이 풀렸거나 권한이 없습니다. 새로고침 후 다시 해 주세요.'); return; }
			return res.blob().then(function(b) {
				var a = document.createElement('a');
				a.href = URL.createObjectURL(b); a.download = tab === 'BIZ' ? data.FILE_BIZ : data.FILE_PAY;
				document.body.appendChild(a); a.click(); a.remove();
				setTimeout(function() { URL.revokeObjectURL(a.href); }, 1000);
			});
		}).catch(function() { bootbox.alert('내려받지 못했습니다.'); });
	}
	</script>
</body>
</html>
