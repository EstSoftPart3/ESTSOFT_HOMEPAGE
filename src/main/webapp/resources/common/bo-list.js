/*
 * 관리자 목록 화면 공통 조각 (jQuery 뒤에 읽는다). 표 동작(정렬·틀고정·칸 이동·50줄)은 ui-table.js, 모양(.pl-chip·.cal-empty)은 include_top·calendar_style.
 */

// 체크 칩 줄: [☐ 전체 선택] + 칩(이름·건수).
// chips: [{ k: 값, name: 이름, n: 건수(빼면 안 보임), cls: 덧붙일 class(secret·alert), hide: true 면 그리지 않되 전체 선택에는 포함 }]. 칩 사이에 끼울 것(구분선)은 HTML 글자로 넣는다
// checked: 화면이 들고 있는 { 값: true } 를 그대로 고친다. changed: 바뀐 뒤 부른다(보통 render)
// 칩은 끌어 놓기(키보드: 칩에서 Alt+←/→)로 순서를 바꾼다. 구분선을 넘어 어디로든 옮길 수 있고(묶음이 섞이면 구분선은 빠짐), 순서는 화면·칩 줄마다 이 브라우저에 기억(chip:, 보기 저장 대상).
// 화면은 boChipRank(칩 줄, 값)으로 목록을 칩 순서대로 묶어 정렬한다. 순서를 바꾼 적 없으면 지금 그려진 칩 순서(기본 순서)를 쓴다.
// 칩을 그리기 전이면 0(정렬에 영향 없음)이라, 화면은 칩을 그린 뒤 정렬한다
var BO_CHIP_SEEN = {};
// BO_CHIP_PATH: 같은 칩 줄을 여러 주소가 쓰면(투입현황·급여관리) 한 주소로 묶어 순서를 같이 쓴다
function boChipKey(box) { var el = $(box)[0]; return 'chip:' + (window.BO_CHIP_PATH || location.pathname) + ':' + ((el && el.id) || String(box)); }
function boChipOrder(box) { try { return JSON.parse(localStorage.getItem(boChipKey(box))) || null; } catch (e) { return null; } }
function boChipRank(box, k) {
	var o = boChipOrder(box) || BO_CHIP_SEEN[boChipKey(box)];
	if (!o) return 0;
	var i = o.indexOf(k);
	return i < 0 ? o.length : i;
}
function boChips(box, chips, checked, changed) {
	var keys = chips.filter(function(c) { return c.k; }).map(function(c) { return c.k; }), all = keys.every(function(k) { return checked[k]; });
	var order = boChipOrder(box);
	if (order) {
		// 저장한 순서대로 칩 전체를 줄 세운다(처음 보는 값은 원래 자리 뒤). 묶음(구분선 사이)이 원래 순서대로 이어져 있으면 그 사이에 구분선을 다시 끼우고, 섞였으면 구분선은 뺀다
		var seps = [], segAt = {}, s0 = 0, keyed = [];
		chips.forEach(function(c, i) { if (c.k) { segAt[c.k] = s0; keyed.push({ c: c, i: i }); } else { seps.push(c); s0++; } });
		var rank = function(x) { var p = order.indexOf(x.c.k); return p < 0 ? 1e4 + x.i : p; };
		keyed.sort(function(a, b) { return rank(a) - rank(b); });
		var tidy = keyed.every(function(x, i) { return !i || segAt[x.c.k] >= segAt[keyed[i - 1].c.k]; }), out = [];
		keyed.forEach(function(x, i) { if (tidy && i) for (var g = segAt[keyed[i - 1].c.k]; g < segAt[x.c.k]; g++) out.push(seps[g]); out.push(x.c); });
		chips = out;
	}
	var $c = $(box).empty().append($('<button type="button" class="btn btn-sm btn-outline-secondary pl-all">').text(all ? '☑ 전체 해제' : '☐ 전체 선택').on('click', function() {
		keys.forEach(function(k) { checked[k] = !all; });
		changed();
	}));
	BO_CHIP_SEEN[boChipKey(box)] = chips.filter(function(c) { return c.k; }).map(function(c) { return c.k; }); // 기본 순서(숨긴 칩 포함)
	// 지금 그린 순서에서 from 을 to 앞(뒤)으로 옮겨 저장하고 다시 그린다
	function move(from, to, after) {
		if (from === to) return;
		var o = chips.filter(function(c) { return c.k; }).map(function(c) { return c.k; });
		o.splice(o.indexOf(from), 1);
		o.splice(o.indexOf(to) + (after ? 1 : 0), 0, from);
		try { localStorage.setItem(boChipKey(box), JSON.stringify(o)); } catch (e) {}
		changed();
		setTimeout(function() { $(box).find('.pl-chip[data-k="' + from + '"] input').trigger('focus'); }, 0);
	}
	var drag = null;
	chips.forEach(function(c) {
		if (!c.k) { $c.append(c); return; }
		if (c.hide) return;
		// class pl-chk: Shift+클릭 범위 선택(include_bottom)이 같은 class 끼리 묶는다
		$c.append($('<label class="pl-chip" draggable="true" title="끌어서 순서 바꾸기 (Alt+← →)">').attr('data-k', c.k).addClass(c.cls || '').toggleClass('on', !!checked[c.k])
			.append($('<input type="checkbox" class="pl-chk">').val(c.k).prop('checked', !!checked[c.k]).on('change', function() { checked[c.k] = this.checked; changed(); }))
			.append($('<span>').text(c.name)).append(c.n === undefined ? '' : $('<span class="cnt">').text(c.n))
			.on('dragstart', function(e) { drag = c.k; e.originalEvent.dataTransfer.effectAllowed = 'move'; e.originalEvent.dataTransfer.setData('text/plain', c.k); $(this).addClass('pl-drag'); })
			.on('dragend', function() { drag = null; $c.find('.pl-drag, .pl-drop-l, .pl-drop-r').removeClass('pl-drag pl-drop-l pl-drop-r'); })
			.on('dragover', function(e) {
				if (drag === null || drag === c.k) return;
				e.preventDefault();
				var r = this.getBoundingClientRect(), after = e.originalEvent.clientX > r.left + r.width / 2;
				$(this).toggleClass('pl-drop-r', after).toggleClass('pl-drop-l', !after);
			})
			.on('dragleave', function() { $(this).removeClass('pl-drop-l pl-drop-r'); })
			.on('drop', function(e) {
				e.preventDefault();
				var r = this.getBoundingClientRect(), f = drag;
				drag = null;
				if (f !== null) move(f, c.k, e.originalEvent.clientX > r.left + r.width / 2);
			})
			.on('keydown', function(e) {
				if (!e.altKey || (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight')) return;
				e.preventDefault();
				var sib = chips.filter(function(x) { return x.k && !x.hide; }), i = sib.indexOf(c), j = i + (e.key === 'ArrowLeft' ? -1 : 1);
				if (j >= 0 && j < sib.length) move(c.k, sib[j].k, j > i);
			}));
	});
	return $c;
}

// 목록이 비었을 때 안내 한 줄. 칸 수는 머리글에서 센다(머리글이 없으면 넉넉히 잡는다)
function boEmpty(tbody, msg) {
	var $b = $(tbody), n = 0;
	$b.closest('table').find('thead tr').first().children().each(function() { n += this.colSpan || 1; });
	return $b.append($('<tr>').append($('<td class="cal-empty">').attr('colspan', n || 99).text(msg)));
}
