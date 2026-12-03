/*
 * 엑셀 기준 화면 공통: 「⬇ 엑셀」 내려받기와 「☁ 드라이브」 올리기(창 안 [올리기 | 설정] 탭).
 * 화면은 spec 하나만 넘긴다: { screen: 'XL_PAY', title: '급여관리', ym: function() { 'YYYY-MM' }, card: function() { 카드 이름 }, file: function() { Promise<Blob> }, name: function() { 내려받을 이름(확장자 없이) } }
 * 드라이브 설정은 화면마다(서버 DriveConfService XL_*), 같은 이름이 있어도 서버가 올린 시각을 붙여 새 파일로 올린다.
 * 기댄 것: jQuery·bootbox·hrPost·hrTab·hrToast·hrDriveConfForm·hrDriveConfData(hr_script.jspf), boPathView·boGoogleErr(folder_pick.jspf)
 */
(function() {
	var XL = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';

	function val(f) { return typeof f === 'function' ? f() : (f || ''); }

	// 엑셀 주소를 받아 Blob 으로. 로그인이 풀리면 로그인 화면(HTML)이 오므로 엑셀인지 확인한다
	function fetchXl(url, body) {
		return fetch(url, { method: body ? 'POST' : 'GET', body: body, credentials: 'same-origin' }).then(function(r) {
			if (!r.ok || (r.headers.get('Content-Type') || '').indexOf('spreadsheet') < 0) throw new Error('엑셀을 받지 못했습니다.');
			return r.blob();
		});
	}

	// 표(시트 여러 장)를 서버에서 xlsx 로. sheets: [{ name, title, head: [], rows: [[]], sum: [칸 번호] }]. 숫자는 Number 로 넣어야 숫자 칸이 된다
	function grid(sheets, name) {
		var fd = new FormData();
		fd.append('data', JSON.stringify(sheets));
		fd.append('name', name || 'excel');
		return fetchXl('/admin/my/gridExcel.do', fd);
	}

	function save(blob, name) {
		var a = document.createElement('a');
		a.href = URL.createObjectURL(blob);
		a.download = /\.xlsx$/i.test(name) ? name : name + '.xlsx';
		document.body.appendChild(a); a.click(); a.remove();
		setTimeout(function() { URL.revokeObjectURL(a.href); }, 5000);
	}

	// 금액처럼 보이는 글자(1,234 · -5,000 · 12,000원 · 🧮 1,234)는 숫자로. 앞의 표시 기호(글자·숫자 아닌 것)만 떼고 본다
	function cellVal(s) {
		var m = /^[^0-9A-Za-z가-힣\-]*(-?[\d,]+)\s*원?$/.exec(s), t = m ? m[1] : '';
		if (/^-?\d{1,3}(,\d{3})+$|^-?\d+$/.test(t) && t.replace(/[^\d]/g, '').length < 16 && !/^-?0\d/.test(t)) return Number(t.replace(/,/g, ''));
		return s;
	}
	function cellText(el, drop) {
		var c = el.cloneNode(true);
		$(c).find(drop || 'button.pl-sort, .th-sum, .sr-only, input, select, script, style').remove();
		$(c).find('[hidden]').remove();
		return $.trim($(c).text().replace(/[↕▲▼]/g, '').replace(/\s+/g, ' '));
	}

	// 화면에 보이는 표를 그대로 시트로: 보이는 칸만, 머리글 안 합계(.th-sum)는 맨 아래 합계 줄로. opts.skip(tr) 이 true 면 그 줄 뺌
	function table(sel, opts) {
		opts = opts || {};
		var $t = $(sel), keep = [], head = [], sumTxt = [], rows = [];
		$t.find('thead tr').last().children().each(function(i) {
			if (!$(this).is(':visible') || $(this).attr('data-c') === '_ACT') return;
			keep.push(i);
			head.push(cellText(this));
			var s = $(this).find('.th-sum').first();
			sumTxt.push(s.length ? $.trim(s.text()) : '');
		});
		$t.find('tbody tr, tfoot tr').each(function() {
			if (!$(this).is(':visible') || (opts.skip && opts.skip(this))) return;
			var $c = $(this).children();
			if ($c.length === 1 && $c.attr('colspan')) return; // 묶음 머리줄·빈 목록 안내
			rows.push(keep.map(function(i) { return $c[i] ? cellVal(cellText($c[i])) : ''; }));
		});
		// 합계 줄: 화면 합계 글자를 그대로(사람·형태별로 한 번만 센 합계라 SUM 과 다를 수 있어서 화면 값을 쓴다)
		if (sumTxt.some(Boolean)) rows.push(sumTxt.map(function(s, i) { return i === 0 && !s ? '합계' : cellVal(s); }));
		return { head: head, rows: rows };
	}

	function download(spec) {
		return spec.file().then(function(b) { save(b, val(spec.name) || spec.title + (val(spec.ym) ? '_' + val(spec.ym) : '')); })
			.catch(function(e) { bootbox.alert((e && e.message) || '엑셀을 만들지 못했습니다. 화면을 새로 고친 뒤 다시 해 주세요.'); });
	}

	// 올리기: 엑셀을 만들어 서버로. done(result) / fail(res|Error)
	function upload(spec, done, fail) {
		spec.file().then(function(blob) {
			var fd = new FormData();
			fd.append('screen', spec.screen);
			fd.append('ym', val(spec.ym));
			fd.append('card', val(spec.card));
			fd.append('file', blob, 'excel.xlsx');
			$.ajax({ url: '/admin/my/xlDriveUploadData.do', type: 'POST', data: fd, processData: false, contentType: false, dataType: 'json' })
				.done(function(res) { if (res.result) done(res.result); else fail(res); })
				.fail(function() { fail({ error: '올리지 못했습니다. 다시 시도해 주세요.' }); });
		}).catch(function(e) { fail({ error: (e && e.message) || '엑셀을 만들지 못했습니다.' }); });
	}

	// 「☁ 드라이브」 창
	function open(spec, startTab) {
		var $tabs = $('<div class="cate-tabs tab-main mb-2" role="tablist">'), $up = $('<div>'), $conf = $('<div hidden>');
		var dlg = bootbox.dialog({ title: '☁ 드라이브 — ' + spec.title, message: $('<div>').append($tabs, $up, $conf), size: 'large', onEscape: true, backdrop: true });
		function tab(k) {
			$tabs.empty().append(hrTab('up', '올리기', '', k === 'up'), hrTab('conf', '설정', '', k === 'conf'));
			$up.prop('hidden', k !== 'up');
			$conf.prop('hidden', k !== 'conf');
			if (k === 'up') drawUp(); else drawConf();
		}
		$tabs.on('click', '[data-tab]', function() { tab($(this).attr('data-tab')); });
		function drawUp() {
			$up.empty().append('<p class="text-muted mb-0">불러오는 중…</p>');
			$.post('/admin/my/xlDriveInfoData.do', { screen: spec.screen, ym: val(spec.ym), card: val(spec.card) }, function(res) {
				$up.empty();
				if (res.error) return $up.append($('<div class="alert alert-warning">').text(res.error));
				if (res.googleError) return boGoogleErr($('<div class="ib-alert">').appendTo($up), res.googleError, drawUp);
				var r = res.result;
				if (!r.folderOk) {
					$up.append($('<div class="alert alert-warning">').text('아직 올릴 폴더를 고르지 않았습니다. 「설정」 탭에서 폴더를 먼저 고르세요.'));
					return tab('conf');
				}
				var $msg = $('<div class="mt-2">');
				$up.append($('<table class="table table-sm mb-2">').append(
					$('<tr>').append('<th class="text-nowrap" style="width:90px">파일</th>', $('<td>').append($('<b>').text(r.name))),
					$('<tr>').append('<th>위치</th>', $('<td>').append(boPathView($('<span>'), r.path))),
					$('<tr>').append('<th>마감 때</th>', $('<td>').text(r.auto ? '자동으로도 올림' : '누를 때만'))));
				$up.append($('<p class="small text-muted mb-2">').text('같은 이름이 있어도 덮어쓰지 않고 올린 시각을 붙여 새 파일로 올립니다. 주민번호·계좌가 든 양식은 그대로 들어가니 폴더 공유 범위를 확인하세요.'));
				var $go = $('<button type="button" class="btn btn-sm btn-primary">').text('☁ 지금 올리기').on('click', function() {
					$go.prop('disabled', true).text('올리는 중…');
					upload(spec, function(x) {
						$go.text('올렸습니다');
						$msg.empty().append($('<div class="alert alert-success mb-0">').append($('<div>').text(x.name + ' 을(를) 올렸습니다.'),
							x.link ? $('<a target="_blank" rel="noopener">').attr('href', x.link).text('드라이브에서 열기 ↗') : '', ' · ', $('<a target="_blank" rel="noopener">').attr('href', x.folder).text('폴더 열기 ↗')));
					}, function(e) {
						$go.prop('disabled', false).text('☁ 지금 올리기');
						if (e.noFolder) return tab('conf');
						if (e.googleError) return boGoogleErr($('<div class="ib-alert">').appendTo($msg.empty()), e.googleError);
						$msg.empty().append($('<div class="alert alert-danger mb-0">').text(e.error || '올리지 못했습니다.'));
					});
				});
				$up.append($go, $msg);
			}, 'json').fail(function() { $up.empty().append('<div class="alert alert-danger">불러오지 못했습니다.</div>'); });
		}
		function drawConf() {
			$conf.empty().append('<p class="text-muted mb-0">불러오는 중…</p>');
			hrPost('/admin/my/driveConfData.do', { screen: spec.screen }, function(res) {
				var $f = hrDriveConfForm(spec.screen, res.result);
				var $save = $('<button type="button" class="btn btn-sm btn-primary">').text('저장').on('click', function() {
					hrPost('/admin/my/saveDriveConfData.do', hrDriveConfData(spec.screen, $f), function() { hrToast(spec.title + ' 드라이브 설정을 저장했습니다.'); tab('up'); });
				});
				$conf.empty().append($('<p class="small text-muted">').text('이 화면(' + spec.title + ')만의 설정입니다. 회사 공통이라 누가 올려도 같은 폴더에 들어갑니다.'), $f, $('<div class="text-right mt-2">').append($save));
			});
		}
		dlg.on('shown.bs.modal', function() { tab(startTab || 'up'); });
	}

	// 머리줄 버튼 두 개. 반환: [⬇ 엑셀, ☁ 드라이브] (화면이 원하는 자리에 붙인다). opts.noDownload 면 ☁ 만
	function buttons(spec, opts) {
		var out = [];
		if (!(opts && opts.noDownload)) out.push($('<button type="button" class="btn btn-sm btn-outline-secondary xl-dl">').html('<i class="fas fa-file-excel" aria-hidden="true"></i> 엑셀').attr('title', spec.title + ' 엑셀 내려받기').on('click', function() { download(spec); }));
		out.push($('<button type="button" class="btn btn-sm btn-outline-secondary xl-drive">').text('☁ 드라이브').attr('title', spec.title + ' 엑셀을 구글 드라이브에 올리기 · 설정').on('click', function() { open(spec); }));
		return out;
	}

	// 마감 뒤 자동 올리기: 그 화면 설정이 「마감 때 자동」이고 폴더가 있을 때만. 결과는 알림으로만(마감은 이미 끝남)
	function auto(spec) {
		$.post('/admin/my/xlDriveInfoData.do', { screen: spec.screen, ym: val(spec.ym), card: val(spec.card) }, function(res) {
			if (!res.result || !res.result.auto) return;
			if (!res.result.folderOk) return hrToast(spec.title + ': 드라이브 폴더가 정해지지 않아 자동으로 올리지 못했습니다.');
			upload(spec, function(x) { hrToast('☁ ' + x.name + ' 을(를) 드라이브에 올렸습니다.'); },
				function(e) { hrToast(spec.title + ' 드라이브 자동 올리기 실패: ' + (e.error || (e.googleError && e.googleError.msg) || '다시 시도해 주세요')); });
		}, 'json');
	}

	// 서버 양식이 있는 화면(어느 화면에서 마감하든 같이 자동 올림)
	var SPECS = {
		tax: function(ym) { return { screen: 'XL_TAX', title: '세무서 자료', ym: ym, file: function() { return fetchXl('/admin/pay/slip/taxExcel.do?YM=' + encodeURIComponent(ym)); }, name: '이에스티_' + ym + '_세무서자료' }; },
		p4h: function(ym) { return { screen: 'XL_P4H', title: 'P4H 원천세', ym: ym, file: function() { return fetchXl('/admin/pay/p4hTaxExcel.do?YM=' + encodeURIComponent(ym)); }, name: '이에스티_' + ym + '_P4H원천세' }; },
		sale: function(ym) { return { screen: 'XL_SALE', title: '매출 계산서', ym: ym, file: function() { return fetchXl('/admin/trade/sale/excel.do?YM=' + encodeURIComponent(ym)); }, name: '이에스티_' + ym + '_매출_계산서' }; },
		buy: function(ym) { return { screen: 'XL_BUY', title: '매입 계산서', ym: ym, file: function() { return fetchXl('/admin/trade/buy/excel.do?YM=' + encodeURIComponent(ym)); }, name: '이에스티_' + ym + '_매입_계산서' }; }
	};
	// 급여 마감 뒤: 세무서 자료·P4H 원천세 / 매출·매입 마감 뒤: 매출·매입 계산서
	function payAuto(ym) { auto(SPECS.tax(ym)); auto(SPECS.p4h(ym)); }
	function tradeAuto(ym) { auto(SPECS.sale(ym)); auto(SPECS.buy(ym)); }

	window.xlDrive = { fetch: fetchXl, grid: grid, save: save, table: table, download: download, open: open, buttons: buttons, auto: auto, upload: upload, specs: SPECS, payAuto: payAuto, tradeAuto: tradeAuto };
})();
