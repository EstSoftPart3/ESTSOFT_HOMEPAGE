<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>

<%@ include file="/WEB-INF/jsp/bo/boinclude/page_head.jspf"%>
<%@ include file="/WEB-INF/jsp/bo/deploy/deploy_common.jspf"%>
<style>
	#tfHead th, #tfBody td { white-space: nowrap; vertical-align: middle; }
	#tfBody td.n, #tfHead th.n { text-align: right; font-variant-numeric: tabular-nums; }
	#tfBody tr.tf-bad td { background: #fff5f5; color: #c92a2a; }
	#tfBody tr.tf-off td { color: #9aa4ac; }
	.pl-scroll { max-height: 68vh; overflow: auto; }
	.ps-bar { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; background: #eef9fc; border: 1px solid #b9dbe6; border-radius: 8px; padding: 7px 10px; margin: 4px 0 8px; }
	.tf-sum b { font-variant-numeric: tabular-nums; }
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
					<div class="cate-tabs tab-main" id="tfTabs" role="tablist" aria-label="급여·사업소득"></div>
					<div class="bo-flt">
						<div class="flt-row"><div class="pl-chks flt-chk" id="chks" role="group" aria-label="형태"></div></div>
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
	var TYPES = [['REGULAR', '정규', 'PAY'], ['PROBATION', '수습', 'PAY'], ['SPECIAL', '특고프리', 'PAY'], ['EMP_INS', '고용보험알바', 'PAY'], ['BIZ', '사업자프리', 'PAY'], ['ETC', '기타', 'PAY'],
		['FREE', '일반프리', 'BIZ'], ['FEE_FREE', '외부수수료', 'BIZ'], ['REF_FREE', '인재추천', 'BIZ'], ['VENDOR', '업체', 'BIZ']];
	var TYPE_NM = {}; TYPES.forEach(function(t) { TYPE_NM[t[0]] = t[1]; });
	var EMBED = /[?&]embed=1\b/.test(location.search), qYm = /[?&]ym=(\d{4}-\d{2})\b/.exec(location.search);
	if (EMBED) document.documentElement.className += ' ps-embed';
	var ym = qYm ? qYm[1] : moment().subtract(1, 'months').format('YYYY-MM'), tab = 'PAY', data = null, checked = {}, off = {}, vat = {};
	TYPES.forEach(function(t) { checked[t[0]] = true; });
	// 부가세 체크는 줄(사람·업체)마다 이 브라우저에 기억해 다음 달에도 그대로
	try { vat = JSON.parse(localStorage.getItem('payTransferVat')) || {}; } catch (e) {}
	function saveVat() { try { localStorage.setItem('payTransferVat', JSON.stringify(vat)); } catch (e) {} }

	$(function() {
		$('#ym').val(ym).on('change', function() { if (this.value) { ym = this.value; load(); } });
		$('#prevYm, #nextYm').on('click', function() { ym = moment(ym + '-01').add(this.id === 'prevYm' ? -1 : 1, 'months').format('YYYY-MM'); $('#ym').val(ym); load(); });
		$('#tfTabs').on('click', '.cate-tab', function() { tab = $(this).attr('data-tab'); render(); });
		$('#tfHead').on('change', '#pickAll', function() { var on = this.checked; shown().forEach(function(r) { if (on) delete off[r.KEY]; else off[r.KEY] = true; }); render(); });
		$('#tfBody').on('change', 'input.tf-pick', function() { if (this.checked) delete off[this.value]; else off[this.value] = true; render(); })
			.on('change', 'input.tf-vat', function() { if (this.checked) vat[this.value] = true; else delete vat[this.value]; saveVat(); render(); });
		$('#btnXl').on('click', download);
		load();
	});

	function load() {
		off = {};
		hrPost('/admin/pay/transfer/listData.do', { YM: ym }, function(res) { data = res.result; render(); });
	}
	function typeOf(r) { return TYPE_NM[r.TYPE] ? r.TYPE : (r.TAB === 'BIZ' ? 'VENDOR' : 'ETC'); }
	function inTab(t) { return (data ? data.rows : []).filter(function(r) { return r.TAB === t; }); }
	function shown() { return inTab(tab).filter(function(r) { return checked[typeOf(r)]; }); }
	function picked() { return shown().filter(function(r) { return !r.PROBLEM && !off[r.KEY]; }); }
	function vatOf(r) { return tab === 'BIZ' && vat[r.KEY] ? Math.floor(Number(r.AMT) / 10) : 0; }

	function render() {
		if (!data) return;
		var pay = inTab('PAY').length, biz = inTab('BIZ').length;
		$('#tfTabs').empty().append(hrTab('PAY', '급여', pay, tab === 'PAY')).append(hrTab('BIZ', '사업소득', biz, tab === 'BIZ'));
		if (EMBED) try { parent.xferCnt = pay + biz; parent.$('#payTabs .cate-tab[data-tab=xfer] .cnt').text(pay + biz); } catch (e) {}
		var mine = TYPES.filter(function(t) { return t[2] === tab; }), all = inTab(tab);
		boChips('#chks', mine.map(function(t) { return { k: t[0], name: t[1], n: all.filter(function(r) { return typeOf(r) === t[0]; }).length }; }), checked, render);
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
			var $tr = $('<tr>').toggleClass('tf-bad', bad).toggleClass('tf-off', !bad && !on)
				.append($('<td>').append($('<input type="checkbox" class="tf-pick pl-chk">').val(r.KEY).prop({ checked: on, disabled: bad }).attr('aria-label', r.NAME + ' 엑셀에 넣기')))
				.append($('<td>').text(r.NAME)).append($('<td>').text(TYPE_NM[typeOf(r)]))
				.append($('<td>').text((r.BANK_CD ? r.BANK_CD + ' ' : '') + (r.BANK_NM || '—')))
				.append($('<td>').text(r.ACCOUNT || '—'));
			if (biz2) $tr.append($('<td>').text(r.HOLDER || '')).append($('<td class="n">').text(dpWon(r.AMT)))
				.append($('<td class="text-center">').append($('<input type="checkbox" class="tf-vat">').val(r.KEY).prop('checked', !!vat[r.KEY]).attr('aria-label', r.NAME + ' 부가세 10% 더하기')))
				.append($('<td class="n">').text(v ? dpWon(v) : '')).append($('<td class="n font-weight-bold">').text(dpWon(Number(r.AMT) + v)));
			else $tr.append($('<td class="n font-weight-bold">').text(dpWon(r.AMT)));
			var note = [r.PROBLEM ? '⚠ ' + r.PROBLEM : '', r.NOTE || '', r.WHO ? r.WHO.length + '명(' + r.WHO.join(', ') + ')' : ''].filter(Boolean).join(' · ');
			$b.append($tr.append($('<td>').text(note)));
		});
		var amt = sel.reduce(function(s, r) { return s + Number(r.AMT); }, 0), vs = sel.reduce(function(s, r) { return s + vatOf(r); }, 0), bad = list.filter(function(r) { return r.PROBLEM; }).length;
		$('#tfSum').empty().append($('<b>').text(sel.length + (biz2 ? '건' : '명') + ' 선택'))
			.append(biz2 ? ' · 원금 <b>' + dpWon(amt) + '</b> · 부가세 <b>' + dpWon(vs) + '</b> · 총액 <b>' + dpWon(amt + vs) + '</b>원' : ' · 합계 <b>' + dpWon(amt) + '</b>원');
		$('#tfHint').text('지급일 ' + (data.PAY_DT || '') + (data.closed ? '' : ' · 마감 전(바뀔 수 있음)') + (bad ? ' · ⚠ 빨간 줄 ' + bad + '건은 엑셀에서 빠짐' : '') + ' · 엑셀은 이름 → 금액 순');
		$('#btnXl').text('⬇ 엑셀 (' + (biz2 ? data.FILE_BIZ : data.FILE_PAY) + ')').prop('disabled', !sel.length);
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
