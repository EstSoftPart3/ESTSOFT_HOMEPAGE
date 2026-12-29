package com.eep.bo.staff.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.eep.mapper.BoStaffMapper;

import common.util.RrnCipher;

/**
 * 직원 수행이력(프로젝트 이력). 인사카드 수행이력 탭과 투입현황 프로젝트 이력이 같이 쓴다.
 * 고친 내용은 바로 저장되는 '작업 중' 이고, 「새 버전으로 저장」을 누를 때만 버전(전체 스냅샷)이 생긴다. 최신 버전과 같으면 버전을 만들지 않는다.
 * 사내 투입(TB_EEP_DEPLOY_R)은 자동으로 한 줄이 되고, 그 줄에 보탠 개발환경은 DEPLOY_SQ 가 붙은 수행이력 줄에 둔다.
 * 표 칸이 스냅샷·복원에서 동적으로 쓰여 매퍼 XML 대신 JdbcTemplate 으로 둔다.
 */
@Service
public class StaffCareerService {

	/** 화면·스냅샷·워드가 같이 쓰는 칸 순서 */
	public static final String[] COLS = { "PRJ_NM", "CLIENT_NM", "COMPANY_NM", "WORK_NM", "WORK_AREA", "ROLE_NM", "START_YM", "END_YM", "IND_NM", "APP_NM",
			"MACHINE_NM", "OS_NM", "LANG_NM", "DBMS_NM", "TOOL_NM", "FRAMEWORK_NM", "ETC_NM" };
	/** 쉼표로 여러 값을 담는 칸(칩으로 고른다) */
	public static final List<String> MULTI = Arrays.asList("ROLE_NM", "IND_NM", "APP_NM", "MACHINE_NM", "OS_NM", "LANG_NM", "DBMS_NM", "TOOL_NM", "FRAMEWORK_NM", "ETC_NM");
	private static final Map<String, String> LABEL = new LinkedHashMap<>();
	static {
		String[][] l = { { "PRJ_NM", "프로젝트명" }, { "CLIENT_NM", "고객사" }, { "COMPANY_NM", "근무회사" }, { "WORK_NM", "담당업무" }, { "WORK_AREA", "근무지" }, { "ROLE_NM", "역할" },
				{ "START_YM", "시작월" }, { "END_YM", "종료월" }, { "IND_NM", "산업" }, { "APP_NM", "응용" }, { "MACHINE_NM", "기종" }, { "OS_NM", "O.S" }, { "LANG_NM", "언어" },
				{ "DBMS_NM", "DBMS" }, { "TOOL_NM", "TOOL" }, { "FRAMEWORK_NM", "FRAMEWORK" }, { "ETC_NM", "기타" } };
		for (String[] x : l) LABEL.put(x[0], x[1]);
	}
	private static final List<String> DEFAULT_ROLES = Arrays.asList("PM", "PL", "분석", "설계", "개발", "운영");
	private static final String YM = "\\d{4}-(0[1-9]|1[0-2])";
	private static final ObjectMapper JSON = new ObjectMapper();
	private static final String SELECT_COLS = String.join(", ", COLS);

	private JdbcTemplate jdbc;
	private TransactionTemplate tx;
	@Autowired
	private BoStaffMapper staffMapper;

	@Autowired
	public void setDataSource(@Qualifier("dataSource") DataSource ds) { // dataSourceSpied 와 2개라 이름을 지정해야 기동된다
		jdbc = new JdbcTemplate(ds);
		tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
	}

	/** 버전 구분(순정 ORIG·가필 EDIT)과 가필의 기준 순정 버전·자동생성 설정 칸. 기존 버전은 모두 순정 */
	@javax.annotation.PostConstruct
	public void ensureSchema() {
		try {
			jdbc.execute("ALTER TABLE TB_EEP_HR_STAFF_PRJ_VER_H ADD COLUMN IF NOT EXISTS VER_KIND VARCHAR(10) NOT NULL DEFAULT 'ORIG' COMMENT '순정 ORIG, 가필 EDIT',"
					+ " ADD COLUMN IF NOT EXISTS BASE_VER INT NULL COMMENT '가필의 기준 순정 버전', ADD COLUMN IF NOT EXISTS GEN_CONF TEXT NULL COMMENT '프로필 자동생성 설정 JSON'");
		} catch (RuntimeException e) {
			System.out.println("STAFF_CAREER_SCHEMA_ERROR " + e.getClass().getSimpleName());
		}
	}

	// ── 조회 ──

	/** 지금(작업 중) 수행이력. 직접 입력한 줄 + 사내 투입에서 온 줄, 진행중 먼저·최근순 */
	public List<Map<String, Object>> items(Object staffSq) {
		List<Map<String, Object>> prjs = jdbc.queryForList("SELECT PRJ_SQ, DEPLOY_SQ, " + SELECT_COLS + " FROM TB_EEP_HR_STAFF_PRJ_R WHERE STAFF_SQ = ? ORDER BY PRJ_SQ", staffSq);
		List<Map<String, Object>> deps = jdbc.queryForList("SELECT DEPLOY_SQ, CLIENT_NM, PRJ_NM, WORK_AREA, DATE_FORMAT(START_DT, '%Y-%m-%d') AS START_DT, DATE_FORMAT(END_DT, '%Y-%m-%d') AS END_DT"
				+ " FROM TB_EEP_DEPLOY_R WHERE STAFF_SQ = ? AND START_DT IS NOT NULL ORDER BY START_DT, DEPLOY_SQ", staffSq);
		return merge(prjs, mergeDeploys(deps));
	}

	/** 같은 고객사·프로젝트에서 기간이 겹치거나 바로 이어지는 투입 건(수습→정규, 정규+외부 계약)은 한 프로젝트로 묶는다. SQS 는 묶인 투입 번호 */
	static List<Map<String, Object>> mergeDeploys(List<Map<String, Object>> deps) {
		List<Map<String, Object>> out = new ArrayList<>();
		for (Map<String, Object> d : deps) {
			String key = s(d.get("CLIENT_NM")) + "|" + s(d.get("PRJ_NM")), start = s(d.get("START_DT")), end = s(d.get("END_DT"));
			Map<String, Object> g = null;
			for (Map<String, Object> o : out) {
				String oe = s(o.get("END_DT"));
				if (key.equals(o.get("_KEY")) && (oe.isEmpty() || !LocalDate.parse(start).isAfter(LocalDate.parse(oe).plusDays(1)))) g = o;
			}
			if (g == null) {
				g = new HashMap<>(d);
				g.put("_KEY", key);
				g.put("SQS", new ArrayList<>(Collections.singletonList(s(d.get("DEPLOY_SQ")))));
				out.add(g);
				continue;
			}
			@SuppressWarnings("unchecked")
			List<String> sqs = (List<String>) g.get("SQS");
			sqs.add(s(d.get("DEPLOY_SQ")));
			String ge = s(g.get("END_DT"));
			g.put("END_DT", ge.isEmpty() || end.isEmpty() ? null : end.compareTo(ge) > 0 ? end : ge);
			if (s(g.get("WORK_AREA")).isEmpty()) g.put("WORK_AREA", d.get("WORK_AREA"));
		}
		return out;
	}

	/** 투입 묶음마다 한 줄. 그 묶음에 보탠 줄(DEPLOY_SQ)이 있으면 개발환경 등은 그 줄에서, 이름·고객사·기간은 투입현황에서 가져온다 */
	static List<Map<String, Object>> merge(List<Map<String, Object>> prjs, List<Map<String, Object>> groups) {
		List<Map<String, Object>> out = new ArrayList<>();
		Set<Object> used = new LinkedHashSet<>();
		for (Map<String, Object> g : groups) {
			@SuppressWarnings("unchecked")
			List<String> sqs = (List<String>) g.get("SQS");
			Map<String, Object> it = new LinkedHashMap<>();
			Map<String, Object> linked = null;
			for (Map<String, Object> p : prjs) if (linked == null && !s(p.get("DEPLOY_SQ")).isEmpty() && sqs.contains(s(p.get("DEPLOY_SQ")))) linked = p;
			if (linked != null) {
				it.putAll(linked);
				used.add(linked.get("PRJ_SQ"));
			}
			it.put("SRC", "DEPLOY");
			it.put("DEPLOY_SQ", sqs.get(0));
			it.put("PRJ_NM", g.get("PRJ_NM"));
			it.put("CLIENT_NM", g.get("CLIENT_NM"));
			if (s(it.get("WORK_AREA")).isEmpty()) it.put("WORK_AREA", g.get("WORK_AREA"));
			it.put("START_YM", s(g.get("START_DT")).substring(0, 7));
			it.put("END_YM", s(g.get("END_DT")).isEmpty() ? null : s(g.get("END_DT")).substring(0, 7));
			// 투입 건과 이어진 줄은 일자까지(화면 참여기간 아래 작게)
			it.put("START_DT", g.get("START_DT"));
			it.put("END_DT", s(g.get("END_DT")).isEmpty() ? null : g.get("END_DT"));
			out.add(it);
		}
		for (Map<String, Object> p : prjs) {
			if (used.contains(p.get("PRJ_SQ"))) continue;
			Map<String, Object> it = new LinkedHashMap<>(p);
			it.put("SRC", "PRJ");
			it.put("DEPLOY_SQ", null); // 투입 건이 지워졌으면 직접 입력한 줄로 본다
			out.add(it);
		}
		out.sort((a, b) -> {
			int open = Boolean.compare(s(b.get("END_YM")).isEmpty(), s(a.get("END_YM")).isEmpty());
			return open != 0 ? open : s(b.get("START_YM")).compareTo(s(a.get("START_YM")));
		});
		return out;
	}

	/** 인사카드 수행이력 탭 한 번에: 지금 내용, 최신 버전, 그 뒤 달라진 점, 최근 변경, 자주 쓰는 칩 */
	public Map<String, Object> state(Object staffSq) {
		List<Map<String, Object>> items = items(staffSq);
		Map<String, Object> out = new HashMap<>();
		out.put("items", items);
		Map<String, Object> ver = latest(staffSq);
		if (ver != null) {
			String snap = (String) ver.remove("SNAPSHOT");
			out.put("dirty", diff(parse(snap), items)); // 같으면 null
		} else {
			out.put("dirty", items.isEmpty() ? null : diff(Collections.<Map<String, Object>> emptyList(), items));
		}
		out.put("ver", ver);
		Map<String, Object> edit = latest(staffSq, "EDIT");
		if (edit != null) edit.remove("SNAPSHOT");
		out.put("edit", edit);
		out.put("logs", jdbc.queryForList("SELECT ACT_CD, PRJ_NM, DETAIL, REG_EMPLY_ID, DATE_FORMAT(REG_DT, '%m-%d %H:%i') AS REG_DT FROM TB_EEP_HR_STAFF_PRJ_LOG_H WHERE STAFF_SQ = ? ORDER BY LOG_SQ DESC LIMIT 30", staffSq));
		out.put("chips", chips(staffSq));
		out.put("codes", prjCodes()); // 자동생성 산업·역할 2단계 목록
		return out;
	}

	/** 칸마다 자주 쓰는 값. 이 사람이 쓴 것 먼저, 그다음 회사 전체에서 많이 쓴 순. 역할·산업·기술 칸은 suggest 로 정리한다 */
	public Map<String, List<String>> chips(Object staffSq) {
		List<Map<String, Object>> all = jdbc.queryForList("SELECT STAFF_SQ, CLIENT_NM, COMPANY_NM, " + String.join(", ", MULTI) + " FROM TB_EEP_HR_STAFF_PRJ_R");
		Map<String, List<String>> out = new LinkedHashMap<>();
		out.putAll(suggest(all, staffSq));
		for (String col : Arrays.asList("CLIENT_NM", "COMPANY_NM")) {
			Map<String, int[]> count = new LinkedHashMap<>(); // {회사 전체, 이 사람}
			for (Map<String, Object> row : all) {
				boolean mine = s(row.get("STAFF_SQ")).equals(s(staffSq));
				for (String t : new LinkedHashSet<>(tokens(s(row.get(col))))) {
					int[] c = count.computeIfAbsent(t, k -> new int[2]);
					c[0]++;
					if (mine) c[1]++;
				}
			}
			List<String> keys = new ArrayList<>(count.keySet());
			keys.sort((a, b) -> count.get(b)[1] != count.get(a)[1] ? count.get(b)[1] - count.get(a)[1] : count.get(b)[0] - count.get(a)[0]);
			out.put(col, keys.size() > 40 ? keys.subList(0, 40) : keys);
		}
		return out;
	}

	/**
	 * 추천·검색에 쓸 값. 저장된 값은 그대로 두고 보여 줄 목록만 정리한다:
	 * 표기만 다른 값(VSCODE·VS Code)은 많이 쓴 표기 하나로, 기호만 있는 값과 O·X 표시는 빼고, 기술은 가장 많이 쓰인 칸에만,
	 * 회사 전체에서 한 번뿐인 값(대개 오타)은 이 사람이 쓴 것만.
	 */
	static Map<String, List<String>> suggest(List<Map<String, Object>> rows, Object staffSq) {
		Map<String, Map<String, int[]>> counts = new LinkedHashMap<>(); // 칸 → 열쇠 → {회사 전체, 이 사람}
		Map<String, Map<String, Integer>> names = new HashMap<>(); // 칸|열쇠 → 표기별 수
		for (String col : MULTI) {
			Map<String, int[]> count = new LinkedHashMap<>();
			counts.put(col, count);
			for (Map<String, Object> row : rows) {
				boolean mine = s(row.get("STAFF_SQ")).equals(s(staffSq));
				Set<String> seen = new HashSet<>();
				for (String t : tokens(TECH_COLS.contains(col) ? canonTech(s(row.get(col))) : s(row.get(col)))) {
					String key = techKey(t);
					if (!key.matches(".*[\\p{L}\\p{N}].*") || key.matches("[ox]") || !seen.add(key)) continue;
					int[] c = count.computeIfAbsent(key, k -> new int[2]);
					c[0]++;
					if (mine) c[1]++;
					names.computeIfAbsent(col + "|" + key, k -> new LinkedHashMap<>()).merge(t, 1, (a, b) -> a + b);
				}
			}
		}
		Map<String, String> home = new HashMap<>(); // 기술 열쇠 → 가장 많이 쓰인 칸(같으면 TECH 앞 칸)
		for (String col : TECH) for (Map.Entry<String, int[]> e : counts.get(col).entrySet()) {
			String h = home.get(e.getKey());
			if (h == null || counts.get(h).get(e.getKey())[0] < e.getValue()[0]) home.put(e.getKey(), col);
		}
		Map<String, List<String>> out = new LinkedHashMap<>();
		for (String col : MULTI) {
			Map<String, int[]> count = counts.get(col);
			boolean role = "ROLE_NM".equals(col), tech = Arrays.asList(TECH).contains(col);
			List<String> keys = new ArrayList<>();
			for (Map.Entry<String, int[]> e : count.entrySet())
				if ((e.getValue()[0] > 1 || e.getValue()[1] > 0) && (!tech || col.equals(home.get(e.getKey())))) keys.add(e.getKey());
			keys.sort((a, b) -> count.get(b)[1] != count.get(a)[1] ? count.get(b)[1] - count.get(a)[1] : count.get(b)[0] - count.get(a)[0]);
			Map<String, String> list = new LinkedHashMap<>();
			for (String k : keys) {
				String best = null;
				Map<String, Integer> nm = names.get(col + "|" + k);
				for (String n : nm.keySet()) if (best == null || nm.get(n) > nm.get(best)) best = n;
				list.put(k, best);
			}
			if (role) for (String r : DEFAULT_ROLES) list.putIfAbsent(techKey(r), r);
			out.put(col, new ArrayList<>(list.values()));
		}
		return out;
	}

	// ── 고치기 (작업 중 내용. 버전은 saveVersion 때만) ──

	public void save(Map<String, Object> p, String loginId) {
		Map<String, Object> row = clean(p);
		Object staffSq = p.get("STAFF_SQ");
		String prjSq = s(p.get("PRJ_SQ")), deploySq = s(p.get("DEPLOY_SQ"));
		tx.execute(st -> {
			if (prjSq.isEmpty()) {
				List<Object> args = new ArrayList<>(Arrays.asList(staffSq, deploySq.isEmpty() ? null : deploySq));
				for (String c : COLS) args.add(row.get(c));
				args.add(loginId);
				jdbc.update("INSERT INTO TB_EEP_HR_STAFF_PRJ_R (STAFF_SQ, DEPLOY_SQ, " + SELECT_COLS + ", REG_EMPLY_ID, REG_DT) VALUES (?, ?" + repeat(", ?", COLS.length) + ", ?, NOW())", args.toArray());
				log(staffSq, deploySq.isEmpty() ? "ADD" : "EDIT", s(row.get("PRJ_NM")), deploySq.isEmpty() ? period(row) : "개발환경 입력", loginId);
			} else {
				List<Map<String, Object>> before = jdbc.queryForList("SELECT " + SELECT_COLS + " FROM TB_EEP_HR_STAFF_PRJ_R WHERE PRJ_SQ = ? AND STAFF_SQ = ?", prjSq, staffSq);
				if (before.isEmpty()) throw new IllegalArgumentException("수행이력을 찾지 못했습니다.");
				List<Object> args = new ArrayList<>();
				StringBuilder set = new StringBuilder();
				for (String c : COLS) {
					set.append(c).append(" = ?, ");
					args.add(row.get(c));
				}
				args.addAll(Arrays.asList(loginId, prjSq, staffSq));
				jdbc.update("UPDATE TB_EEP_HR_STAFF_PRJ_R SET " + set + "UPDT_EMPLY_ID = ?, UPDT_DT = NOW() WHERE PRJ_SQ = ? AND STAFF_SQ = ?", args.toArray());
				String changed = changes(before.get(0), row);
				if (!changed.isEmpty()) log(staffSq, "EDIT", s(row.get("PRJ_NM")), changed, loginId);
			}
			return null;
		});
	}

	public void delete(Object staffSq, List<String> prjSqs, String loginId) {
		tx.execute(st -> {
			for (String sq : prjSqs) {
				List<Map<String, Object>> b = jdbc.queryForList("SELECT " + SELECT_COLS + " FROM TB_EEP_HR_STAFF_PRJ_R WHERE PRJ_SQ = ? AND STAFF_SQ = ?", sq, staffSq);
				if (b.isEmpty()) continue;
				jdbc.update("DELETE FROM TB_EEP_HR_STAFF_PRJ_R WHERE PRJ_SQ = ? AND STAFF_SQ = ?", sq, staffSq);
				log(staffSq, "DEL", s(b.get(0).get("PRJ_NM")), period(b.get(0)), loginId);
			}
			return null;
		});
	}

	/** 고른 줄들의 한 칸에 값을 한 번에 보탠다(이미 있는 값은 건너뜀) */
	public void bulkAdd(Object staffSq, List<String> prjSqs, String field, String values, String loginId) {
		if (!MULTI.contains(field)) throw new IllegalArgumentException("한 번에 넣을 수 없는 항목입니다.");
		List<String> add = tokens(values);
		if (add.isEmpty() || prjSqs.isEmpty()) throw new IllegalArgumentException("넣을 값과 줄을 골라 주세요.");
		tx.execute(st -> {
			for (String sq : prjSqs) {
				List<Map<String, Object>> b = jdbc.queryForList("SELECT PRJ_NM, " + field + " FROM TB_EEP_HR_STAFF_PRJ_R WHERE PRJ_SQ = ? AND STAFF_SQ = ?", sq, staffSq);
				if (b.isEmpty()) continue;
				Set<String> now = new LinkedHashSet<>(tokens(s(b.get(0).get(field))));
				if (!now.addAll(add)) continue;
				jdbc.update("UPDATE TB_EEP_HR_STAFF_PRJ_R SET " + field + " = ?, UPDT_EMPLY_ID = ?, UPDT_DT = NOW() WHERE PRJ_SQ = ? AND STAFF_SQ = ?", String.join(", ", now), loginId, sq, staffSq);
				log(staffSq, "EDIT", s(b.get(0).get("PRJ_NM")), LABEL.get(field) + " +" + String.join(", +", add), loginId);
			}
			return null;
		});
	}

	// ── 버전 ──

	/** 최신 순정 버전과 다를 때만 새 순정 버전을 만든다. @return 새 버전 번호 */
	public int saveVersion(Object staffSq, String loginId) {
		return tx.execute(st -> {
			List<Map<String, Object>> items = items(staffSq);
			Map<String, Object> last = latest(staffSq);
			String summary = diff(last == null ? Collections.<Map<String, Object>> emptyList() : parse((String) last.get("SNAPSHOT")), items);
			if (summary == null) throw new IllegalArgumentException("바뀐 내용이 없습니다. 최신 버전과 같아 버전을 올리지 않았습니다.");
			int no = nextNo(staffSq);
			jdbc.update("INSERT INTO TB_EEP_HR_STAFF_PRJ_VER_H (STAFF_SQ, VER_NO, VER_KIND, SNAPSHOT, SUMMARY, PRJ_CNT, REG_EMPLY_ID, REG_DT) VALUES (?, ?, 'ORIG', ?, ?, ?, ?, NOW())",
					staffSq, no, json(snapshot(items)), cut(summary, 500), items.size(), loginId);
			log(staffSq, "VERSION", null, "v" + no + " 저장 · " + summary, loginId);
			return no;
		});
	}

	/** 버전 목록. 가필·샘플은 만들 때 설정(GEN_CONF), 모든 버전은 내용 요약(SPAN 기간, ROLES 역할, TECHS 많이 쓴 기술 5개)을 같이 준다 */
	public List<Map<String, Object>> versions(Object staffSq) {
		List<Map<String, Object>> list = jdbc.queryForList("SELECT VER_NO, VER_KIND, BASE_VER, SUMMARY, PRJ_CNT, GEN_CONF, SNAPSHOT, REG_EMPLY_ID, DATE_FORMAT(REG_DT, '%Y-%m-%d %H:%i') AS REG_DT FROM TB_EEP_HR_STAFF_PRJ_VER_H WHERE STAFF_SQ = ? ORDER BY VER_NO DESC", staffSq);
		for (Map<String, Object> v : list) {
			List<Map<String, Object>> items = parse((String) v.remove("SNAPSHOT"));
			String from = "", to = "";
			boolean ongoing = false;
			Map<String, Integer> roles = new LinkedHashMap<>(), techs = new LinkedHashMap<>(), inds = new LinkedHashMap<>();
			for (Map<String, Object> it : items) {
				String s = s(it.get("START_YM")), e = s(it.get("END_YM"));
				if (!s.isEmpty() && (from.isEmpty() || s.compareTo(from) < 0)) from = s;
				if (e.isEmpty()) ongoing = true;
				else if (e.compareTo(to) > 0) to = e;
				for (String r : tokens(s(it.get("ROLE_NM")))) roles.merge(r, 1, Integer::sum);
				for (String r : tokens(s(it.get("IND_NM")))) inds.merge(r, 1, Integer::sum);
				for (String c : TECH_COLS) for (String t : tokens(s(it.get(c)))) techs.merge(t, 1, Integer::sum);
			}
			v.put("SPAN", from.isEmpty() ? "" : from.replace('-', '.') + " ~ " + (ongoing ? "현재" : to.replace('-', '.')));
			v.put("ROLES", top(roles, 3));
			v.put("TECHS", top(techs, 5));
			v.put("INDS", top(inds, 3)); // 모집 지원 창의 프로필 요약
		}
		return list;
	}

	private static List<String> top(Map<String, Integer> count, int n) {
		List<String> keys = new ArrayList<>(count.keySet());
		keys.sort((a, b) -> count.get(b) - count.get(a));
		return keys.size() > n ? new ArrayList<>(keys.subList(0, n)) : keys;
	}

	/** 그 버전의 수행이력. verNo 가 비면 최신 순정 버전(버전이 없으면 지금 내용), EDIT 면 최신 가필 버전 */
	public List<Map<String, Object>> versionItems(Object staffSq, String verNo) {
		if ("EDIT".equals(verNo)) {
			Map<String, Object> e = latest(staffSq, "EDIT");
			if (e == null) throw new IllegalArgumentException("가필 버전이 없습니다. ✨ 프로필 자동생성에서 만들어 주세요.");
			return parse((String) e.get("SNAPSHOT"));
		}
		if (verNo == null || verNo.isEmpty()) {
			Map<String, Object> o = latest(staffSq);
			return o == null ? items(staffSq) : parse((String) o.get("SNAPSHOT"));
		}
		List<Map<String, Object>> v = jdbc.queryForList("SELECT SNAPSHOT FROM TB_EEP_HR_STAFF_PRJ_VER_H WHERE STAFF_SQ = ? AND VER_NO = ?", staffSq, verNo);
		if (v.isEmpty()) throw new IllegalArgumentException("버전을 찾지 못했습니다.");
		return parse((String) v.get(0).get("SNAPSHOT"));
	}

	// ── 프로필 자동생성(가필) ──

	/**
	 * 최신 순정 버전(없으면 지금 내용)의 실제 프로젝트로만 프로필을 짠다. 없는 프로젝트는 만들지 않고, 기간은 실제 참여 기간 안에서만 좁힌다.
	 * conf: skills[] 필수 기술, months 최근 N개월 안에 끝났거나 진행중(1~1200, 옛 설정 0·years 도 읽음), max 프로젝트 횟수(1~100, 옛 0 은 전체), sort match|recent,
	 * slots[{t: IND|ROLE, v: '금융 > 은행'}] 고른 순서대로 한 줄씩 그 산업·역할 프로젝트를 앞에 놓는다(같은 값 두 번이면 두 줄, 못 채우면 EMPTY 자리),
	 * pins[{key, pos, start, end}] 사람이 옮기거나 기간을 고친 줄(다음 계산에서도 그 자리·기간 유지), photo 워드에 증명사진.
	 * 옛 설정의 inds[]·roles[] 거르기, deploy·ext 포함 범위, show front|only 도 그대로 읽는다.
	 * 돌려주는 줄: 프로젝트 칸 + MATCH(기술 일치 수), SLOT(채운 자리 이름), PIN(Y), KEY, ORIG_START·ORIG_END(실제 기간), EMPTY(Y 면 못 채운 자리 — 저장·워드에는 빠진다)
	 */
	public List<Map<String, Object>> generate(Object staffSq, Map<String, Object> conf) {
		List<String> skills = new ArrayList<>(), inds = strs(conf.get("inds")), roles = strs(conf.get("roles"));
		for (String k : strs(conf.get("skills"))) skills.add(techKey(k)); // JAVA·Java 처럼 표기만 다른 값도 같은 기술로 센다
		int months = conf.containsKey("months") ? num(conf.get("months")) : num(conf.get("years")) * 12, max = Math.min(100, num(conf.get("max")));
		boolean deploy = !Boolean.FALSE.equals(conf.get("deploy")), ext = !Boolean.FALSE.equals(conf.get("ext")), only = "only".equals(conf.get("show"));
		String cutYm = months > 0 ? LocalDate.now().minusMonths(Math.min(1200, months)).toString().substring(0, 7) : "";
		List<Map<String, Object>> all = new ArrayList<>(), pool = new ArrayList<>();
		// sample: 면접 교육용 샘플 — 이 직원 이력 대신 다른 직원들의 실제 프로젝트에서 고른다(저장은 SAMPLE 버전, 워드에 샘플 표시)
		for (Map<String, Object> it : Boolean.TRUE.equals(conf.get("sample")) ? samplePool(staffSq) : versionItems(staffSq, "")) {
			Map<String, Object> m = new LinkedHashMap<>(it);
			int hit = 0;
			for (String c : TECH) {
				List<String> on = new ArrayList<>(), off = new ArrayList<>();
				for (String t : tokens(s(it.get(c)))) (skills.contains(techKey(t)) ? on : off).add(t);
				hit += on.size();
				if (!skills.isEmpty()) {
					if (!only) on.addAll(off);
					m.put(c, String.join(", ", on));
				}
			}
			m.put("MATCH", hit);
			m.put("KEY", key(it));
			m.put("ORIG_START", s(it.get("START_YM")));
			m.put("ORIG_END", s(it.get("END_YM")));
			all.add(m);
			boolean isDeploy = "DEPLOY".equals(it.get("SRC"));
			String end = s(it.get("END_YM"));
			if (isDeploy ? !deploy : !ext) continue;
			if (!cutYm.isEmpty() && !end.isEmpty() && end.compareTo(cutYm) < 0) continue;
			if (!inds.isEmpty() && Collections.disjoint(inds, tokens(s(it.get("IND_NM"))))) continue;
			if (!roles.isEmpty() && Collections.disjoint(roles, tokens(s(it.get("ROLE_NM"))))) continue;
			pool.add(m);
		}
		// 정렬은 안정 정렬이라 같은 일치 수 안에서는 원래 순서(진행중 먼저·최근순)를 지킨다
		// 🎲 다시 뽑기: seed 가 있으면 먼저 섞는다. 기술 일치순이면 같은 일치 수끼리만 섞이고, 최신순이면 순서 전체가 섞인다(같은 seed 면 같은 결과라 저장해도 그대로)
		long seed = conf.get("seed") instanceof Number ? ((Number) conf.get("seed")).longValue() : 0;
		if (seed != 0) Collections.shuffle(pool, new java.util.Random(seed));
		if ("match".equals(conf.get("sort"))) pool.sort((a, b) -> num(b.get("MATCH")) - num(a.get("MATCH")));
		return arrange(all, pool, conf, max);
	}

	// 샘플 재료: 다른 직원들의 지금 수행이력(사내 투입 포함)에서 프로젝트 칸만, 같은 프로젝트·시작월은 한 번. 5분 동안 재사용
	private volatile List<Map<String, Object>> samplePool;
	private volatile long sampleAt;

	private List<Map<String, Object>> samplePool(Object staffSq) {
		if (samplePool == null || System.currentTimeMillis() - sampleAt > 5 * 60 * 1000) {
			List<Map<String, Object>> out = new ArrayList<>();
			Set<String> seen = new java.util.HashSet<>();
			for (Object sq : jdbc.queryForList("SELECT STAFF_SQ FROM TB_EEP_HR_STAFF_PRJ_R UNION SELECT STAFF_SQ FROM TB_EEP_DEPLOY_R WHERE START_DT IS NOT NULL", Object.class)) {
				for (Map<String, Object> it : items(sq)) {
					if (!seen.add(key(it))) continue;
					Map<String, Object> m = new LinkedHashMap<>();
					for (String c : COLS) m.put(c, it.get(c));
					m.put("FROM_SQ", s(sq)); // 본인 줄은 빼려고만 쓰고 화면에 내보내지 않는다
					out.add(m);
				}
			}
			out.sort((a, b) -> s(b.get("START_YM")).compareTo(s(a.get("START_YM")))); // 최근 시작 먼저
			samplePool = out;
			sampleAt = System.currentTimeMillis();
		}
		List<Map<String, Object>> out = new ArrayList<>();
		for (Map<String, Object> m : samplePool) {
			if (s(staffSq).equals(m.get("FROM_SQ"))) continue;
			Map<String, Object> c = new LinkedHashMap<>(m);
			c.remove("FROM_SQ");
			out.add(c);
		}
		return out;
	}

	/** 그 워드가 면접 교육용 샘플인지: 자동생성 설정(gen)의 sample, 또는 고른 버전이 SAMPLE */
	public boolean isSample(Object staffSq, String verNo, String gen) {
		if (gen != null && !gen.isEmpty()) return Boolean.TRUE.equals(parseMap(gen).get("sample"));
		if (verNo == null || verNo.isEmpty() || "EDIT".equals(verNo)) return false;
		return jdbc.queryForObject("SELECT COUNT(*) FROM TB_EEP_HR_STAFF_PRJ_VER_H WHERE STAFF_SQ = ? AND VER_NO = ? AND VER_KIND = 'SAMPLE'", Integer.class, staffSq, verNo) > 0;
	}

	/** 줄 배치: 고정 줄은 그 자리에, 고른 자리는 순서대로 가장 잘 맞는 프로젝트로. 자리를 하나도 안 골랐을 때만 나머지를 pool 순서대로 max 줄까지(0 이면 전부). all·pool 의 줄은 KEY·ORIG_START·ORIG_END 를 가진다 */
	static List<Map<String, Object>> arrange(List<Map<String, Object>> all, List<Map<String, Object>> pool, Map<String, Object> conf, int max) {
		// 고정 줄: 기간 안에 없어도 사람이 고정했으면 남긴다. 기간은 실제 기간 안으로만 자른다
		Map<Integer, Map<String, Object>> pinned = new java.util.TreeMap<>();
		Set<String> used = new java.util.HashSet<>();
		if (conf.get("pins") instanceof List) {
			for (Object o : (List<?>) conf.get("pins")) {
				if (!(o instanceof Map)) continue;
				Map<?, ?> p = (Map<?, ?>) o;
				Map<String, Object> it = null;
				for (Map<String, Object> m : all) if (m.get("KEY").equals(s(p.get("key"))) && !used.contains(m.get("KEY"))) it = m;
				if (it == null) continue;
				used.add(s(it.get("KEY")));
				it.put("PIN", "Y");
				narrow(it, s(p.get("start")), s(p.get("end")));
				int pos = Math.max(0, num(p.get("pos")));
				while (pinned.containsKey(pos)) pos++;
				pinned.put(pos, it);
			}
		}
		// 고른 자리: 고른 순서대로 아직 안 쓴 프로젝트 중 가장 잘 맞는 것(전체 값·2단계 이름 > 1단계 이름)
		List<Map<String, Object>> picked = new ArrayList<>();
		if (conf.get("slots") instanceof List) {
			for (Object o : (List<?>) conf.get("slots")) {
				if (!(o instanceof Map)) continue;
				Map<?, ?> sl = (Map<?, ?>) o;
				String col = "ROLE".equals(sl.get("t")) ? "ROLE_NM" : "IND_NM", tag = s(sl.get("v"));
				Map<String, Object> best = null;
				int bestScore = 0;
				for (Map<String, Object> m : pool) {
					if (used.contains(m.get("KEY"))) continue;
					int sc = tagScore(tokens(s(m.get(col))), tag);
					if (sc > bestScore) { best = m; bestScore = sc; }
				}
				if (best == null) {
					Map<String, Object> e = new LinkedHashMap<>();
					e.put("EMPTY", "Y");
					e.put("SLOT", tag);
					picked.add(e);
					continue;
				}
				used.add(s(best.get("KEY")));
				best.put("SLOT", tag);
				picked.add(best);
			}
		}
		// 자리를 안 골랐으면 정렬 순서대로, 실제 줄 수가 프로젝트 횟수가 될 때까지
		int limit = max > 0 ? max : Integer.MAX_VALUE;
		int real = pinned.size();
		List<Map<String, Object>> body = new ArrayList<>();
		for (Map<String, Object> m : picked) {
			if (!"Y".equals(m.get("EMPTY"))) { if (real >= limit) continue; real++; }
			body.add(m);
		}
		for (Map<String, Object> m : picked.isEmpty() ? pool : Collections.<Map<String, Object>> emptyList()) { // 자리를 골랐으면 고른 자리(+고정 줄)만
			if (real >= limit) break;
			if (used.contains(m.get("KEY"))) continue;
			used.add(s(m.get("KEY")));
			body.add(m);
			real++;
		}
		for (Map.Entry<Integer, Map<String, Object>> e : pinned.entrySet()) body.add(Math.min(e.getKey(), body.size()), e.getValue());
		return body;
	}

	/** 고른 산업·역할(예: '금융 > 은행')과 프로젝트 값의 맞는 정도. 3 전체 값, 2 2단계 이름(은행), 1 1단계 이름(금융), 0 안 맞음 */
	static int tagScore(List<String> values, String tag) {
		String[] p = tag.split("\\s*>\\s*");
		int best = 0;
		for (String v : values) {
			String n = v.replaceAll("\\s*>\\s*", " > ").trim();
			if (n.equals(tag)) return 3;
			if (p.length > 1 && (n.equals(p[1]) || n.endsWith("> " + p[1]))) best = Math.max(best, 2);
			if (n.equals(p[0]) || n.startsWith(p[0] + " >")) best = Math.max(best, p.length > 1 ? 1 : 3);
		}
		return best;
	}

	/** 사람이 고친 기간을 실제 참여 기간 안으로만 받는다(진행중이면 끝은 이번 달까지). 형식이 틀리면 실제 기간 그대로 */
	static void narrow(Map<String, Object> it, String start, String end) {
		String os = s(it.get("ORIG_START")), oe = s(it.get("ORIG_END")), now = LocalDate.now().toString().substring(0, 7), hi = oe.isEmpty() ? now : oe;
		String ns = start.matches(YM) && start.compareTo(os) >= 0 && start.compareTo(hi) <= 0 ? start : os;
		String ne = end.isEmpty() ? oe : end.matches(YM) && end.compareTo(ns) >= 0 && end.compareTo(hi) <= 0 ? end : oe;
		it.put("START_YM", ns);
		it.put("END_YM", ne);
	}

	/** 못 채운 자리(EMPTY)는 빼고 실제 프로젝트만 */
	private static List<Map<String, Object>> real(List<Map<String, Object>> items) {
		List<Map<String, Object>> out = new ArrayList<>();
		for (Map<String, Object> m : items) if (!"Y".equals(m.get("EMPTY"))) out.add(m);
		return out;
	}

	// ── 자동생성 고르기 목록(공통코드). 산업·역할은 2단계('1단계' 또는 '1단계 > 2단계'), 기술 4칸은 한 단계 ──
	// 그룹이 아직 없으면 산업·역할은 기본 목록, 기술은 null(화면이 수행이력에서 모은 칩을 씀). 화면에서 처음 고칠 때 그룹을 만든다(기술은 화면이 보낸 지금 칩으로 채움)

	/** 구분 → 공통코드 그룹, 이름 */
	static final Map<String, String[]> PRJ_CODE_GROUP = new LinkedHashMap<>();
	static {
		PRJ_CODE_GROUP.put("IND", new String[] { "HR_PRJ_IND", "수행이력 산업(2단계)" });
		PRJ_CODE_GROUP.put("ROLE", new String[] { "HR_PRJ_ROLE", "수행이력 역할(2단계)" });
		PRJ_CODE_GROUP.put("LANG", new String[] { "HR_PRJ_LANG", "수행이력 기술 언어" });
		PRJ_CODE_GROUP.put("FW", new String[] { "HR_PRJ_FW", "수행이력 기술 프레임워크" });
		PRJ_CODE_GROUP.put("DBMS", new String[] { "HR_PRJ_DBMS", "수행이력 기술 DBMS" });
		PRJ_CODE_GROUP.put("TOOL", new String[] { "HR_PRJ_TOOL", "수행이력 기술 TOOL" });
	}
	static final Map<String, String[]> PRJ_CODE_DEFAULT = new LinkedHashMap<>();
	static {
		PRJ_CODE_DEFAULT.put("IND", new String[] { "금융", "금융 > 은행", "금융 > 증권", "금융 > 보험", "금융 > 카드", "금융 > 캐피탈", "공공", "공공 > 중앙부처", "공공 > 지자체", "공공 > 공기업",
				"공공 > 교육", "제조", "제조 > 전자", "제조 > 자동차", "제조 > 화학", "유통", "유통 > 이커머스", "유통 > 물류", "통신", "통신 > 통신사", "통신 > 방송", "의료", "의료 > 병원", "의료 > 제약",
				"서비스", "서비스 > 포털", "서비스 > 게임", "서비스 > 여행" });
		PRJ_CODE_DEFAULT.put("ROLE", new String[] { "관리", "관리 > PM", "관리 > PL", "분석·설계", "분석·설계 > 분석", "분석·설계 > 설계", "분석·설계 > 아키텍트", "개발", "개발 > 백엔드",
				"개발 > 프론트엔드", "개발 > 모바일", "개발 > DB", "운영", "운영 > 운영", "운영 > 유지보수", "품질", "품질 > 테스트", "품질 > QA" });
	}

	private static String codeGroup(String kind) {
		if (!PRJ_CODE_GROUP.containsKey(kind)) throw new IllegalArgumentException("목록 구분이 올바르지 않습니다.");
		return PRJ_CODE_GROUP.get(kind)[0];
	}

	private static boolean twoLevel(String kind) {
		return PRJ_CODE_DEFAULT.containsKey(kind);
	}

	/** {IND: [...], ROLE: [...], LANG·FW·DBMS·TOOL: [...] 또는 null} 이름 목록(산업·역할은 1단계 뒤에 그 2단계가 오게) */
	public Map<String, List<String>> prjCodes() {
		Map<String, List<String>> out = new LinkedHashMap<>();
		for (String kind : PRJ_CODE_GROUP.keySet()) {
			List<Map<String, Object>> g = jdbc.queryForList("SELECT COMN_CD_SQ FROM TB_EEP_COMN_CD_M WHERE COMN_CD = ? AND DEL_YN = 'N'", codeGroup(kind));
			if (g.isEmpty()) {
				out.put(kind, twoLevel(kind) ? tree(Arrays.asList(PRJ_CODE_DEFAULT.get(kind))) : null);
				continue;
			}
			List<String> names = jdbc.queryForList("SELECT COMN_DTL_CD_NM FROM TB_EEP_COMN_DTL_CD_S WHERE COMN_CD_SQ = ? AND DEL_YN = 'N' AND USE_YN = 'Y' ORDER BY COMN_DTL_CD_ORD, COMN_DTL_CD_SQ", String.class, g.get(0).get("COMN_CD_SQ"));
			out.put(kind, twoLevel(kind) ? tree(names) : names);
		}
		return out;
	}

	/** 1단계 순서대로, 각 1단계 바로 뒤에 그 2단계들 */
	private static List<String> tree(List<String> names) {
		List<String> out = new ArrayList<>();
		for (String n : names) if (!n.contains(">") && !out.contains(n)) {
			out.add(n);
			for (String c : names) if (c.startsWith(n + " >") && !out.contains(c)) out.add(c);
		}
		return out;
	}

	/** '금융>은행' 같은 입력을 '금융 > 은행' 으로. 2단계까지, 쉼표 불가(여러 값 칸의 구분자), 50자 */
	static String codeName(String raw) {
		String[] p = s(raw).split(">");
		if (p.length > 2) throw new IllegalArgumentException("2단계까지만 넣을 수 있습니다. 예) 금융 > 은행");
		List<String> parts = new ArrayList<>();
		for (String x : p) {
			String t = x.trim().replaceAll("\\s+", " ");
			if (t.isEmpty() || t.contains(",")) throw new IllegalArgumentException("이름이 비었거나 쉼표가 들어 있습니다.");
			parts.add(t);
		}
		String n = String.join(" > ", parts);
		if (n.length() > 50) throw new IllegalArgumentException("50자까지 넣을 수 있습니다.");
		return n;
	}

	/** 기술 이름: 앞뒤 공백 정리, 쉼표 불가(여러 값 칸의 구분자), 50자 */
	static String techName(String raw) {
		String n = s(raw).trim().replaceAll("\\s+", " ");
		if (n.isEmpty() || n.contains(",")) throw new IllegalArgumentException("이름이 비었거나 쉼표가 들어 있습니다.");
		if (n.length() > 50) throw new IllegalArgumentException("50자까지 넣을 수 있습니다.");
		return n;
	}

	private static String nameOf(String kind, String raw) {
		return twoLevel(kind) ? codeName(raw) : techName(raw);
	}

	/**
	 * 목록 고치기. act ADD(2단계면 1단계도 같이) · DEL(1단계면 그 2단계도, 공통코드는 DEL_YN 만) · EDIT(이름 바꾸기, 1단계면 그 2단계 앞부분도).
	 * seed: 그룹이 없을 때 기술 칸을 처음 채울 지금 칩들(산업·역할은 기본 목록을 쓴다). 수행이력에 이미 들어간 값은 바꾸지 않는다
	 */
	public Map<String, List<String>> savePrjCode(String kind, String act, String raw, String rawNew, List<String> seed) {
		String n = nameOf(kind, raw), nn = "EDIT".equals(act) ? nameOf(kind, rawNew) : null;
		tx.execute(st -> {
			int g = ensureCodeGroup(kind, seed);
			if ("DEL".equals(act)) {
				jdbc.update("UPDATE TB_EEP_COMN_DTL_CD_S SET DEL_YN = 'Y', UPDT_DT = NOW() WHERE COMN_CD_SQ = ? AND DEL_YN = 'N' AND (COMN_DTL_CD_NM = ? OR COMN_DTL_CD_NM LIKE ?)",
						g, n, twoLevel(kind) && !n.contains(">") ? n + " >%" : n);
			} else if ("EDIT".equals(act)) {
				if (n.equals(nn)) return null;
				if (jdbc.queryForObject("SELECT COUNT(*) FROM TB_EEP_COMN_DTL_CD_S WHERE COMN_CD_SQ = ? AND COMN_DTL_CD_NM = ? AND DEL_YN = 'N'", Integer.class, g, nn) > 0) {
					throw new IllegalArgumentException("「" + nn + "」 은 이미 목록에 있습니다.");
				}
				if (twoLevel(kind) && n.contains(">") != nn.contains(">")) throw new IllegalArgumentException("1단계는 1단계로, 2단계는 2단계로만 바꿀 수 있습니다.");
				jdbc.update("UPDATE TB_EEP_COMN_DTL_CD_S SET COMN_DTL_CD = ?, COMN_DTL_CD_NM = ?, UPDT_DT = NOW() WHERE COMN_CD_SQ = ? AND DEL_YN = 'N' AND COMN_DTL_CD_NM = ?", nn, nn, g, n);
				if (twoLevel(kind) && !n.contains(">")) {
					jdbc.update("UPDATE TB_EEP_COMN_DTL_CD_S SET COMN_DTL_CD = CONCAT(?, SUBSTRING(COMN_DTL_CD_NM, ?)), COMN_DTL_CD_NM = CONCAT(?, SUBSTRING(COMN_DTL_CD_NM, ?)), UPDT_DT = NOW()"
							+ " WHERE COMN_CD_SQ = ? AND DEL_YN = 'N' AND COMN_DTL_CD_NM LIKE ?", nn, n.length() + 1, nn, n.length() + 1, g, n + " >%");
				}
				if (twoLevel(kind) && nn.contains(">")) insertCode(g, nn.substring(0, nn.indexOf(" >"))); // 다른 1단계 아래로 옮겼으면 그 1단계도
			} else {
				if (twoLevel(kind) && n.contains(">")) insertCode(g, n.substring(0, n.indexOf(" >")));
				insertCode(g, n);
			}
			return null;
		});
		return prjCodes();
	}

	private int ensureCodeGroup(String kind, List<String> seed) {
		String grp = codeGroup(kind);
		List<Integer> g = jdbc.queryForList("SELECT COMN_CD_SQ FROM TB_EEP_COMN_CD_M WHERE COMN_CD = ? AND DEL_YN = 'N'", Integer.class, grp);
		if (!g.isEmpty()) return g.get(0);
		jdbc.update("INSERT INTO TB_EEP_COMN_CD_M (COMN_CD, COMN_CD_NM, NOTE, REG_DT, USE_YN, DEL_YN) VALUES (?, ?, ?, NOW(), 'Y', 'N')", grp, PRJ_CODE_GROUP.get(kind)[1], "직원관리 자동생성");
		int sq = jdbc.queryForObject("SELECT COMN_CD_SQ FROM TB_EEP_COMN_CD_M WHERE COMN_CD = ? AND DEL_YN = 'N'", Integer.class, grp);
		List<String> first = twoLevel(kind) ? Arrays.asList(PRJ_CODE_DEFAULT.get(kind)) : seed == null ? Collections.<String> emptyList() : seed;
		for (String n : first) {
			try {
				insertCode(sq, nameOf(kind, n));
			} catch (IllegalArgumentException e) {
				// 쉼표·50자 넘는 옛 값은 목록에 넣지 않는다
			}
		}
		return sq;
	}

	private void insertCode(int group, String name) {
		if (jdbc.queryForObject("SELECT COUNT(*) FROM TB_EEP_COMN_DTL_CD_S WHERE COMN_CD_SQ = ? AND COMN_DTL_CD_NM = ? AND DEL_YN = 'N'", Integer.class, group, name) > 0) return;
		jdbc.update("INSERT INTO TB_EEP_COMN_DTL_CD_S (COMN_CD_SQ, COMN_DTL_CD, COMN_DTL_CD_NM, COMN_DTL_CD_ORD, REG_DT, USE_YN, DEL_YN)"
				+ " SELECT ?, ?, ?, IFNULL(MAX(COMN_DTL_CD_ORD), 0) + 1, NOW(), 'Y', 'N' FROM TB_EEP_COMN_DTL_CD_S WHERE COMN_CD_SQ = ?", group, name, name, group);
	}

	/** 자동생성 결과를 가필 버전으로 남긴다(순정은 그대로). @return 새 버전 번호 */
	public int saveGenerated(Object staffSq, String confJson, String loginId) {
		Map<String, Object> conf = parseMap(confJson);
		return tx.execute(st -> {
			List<Map<String, Object>> items = real(generate(staffSq, conf));
			if (items.isEmpty()) throw new IllegalArgumentException("조건에 맞는 프로젝트가 없습니다. 기간을 늘리거나 고른 산업·역할을 줄여 주세요.");
			if (Boolean.TRUE.equals(conf.get("sample"))) {
				// 샘플은 순정·가필과 따로(기준 버전 없음). 되돌리기·지원 프로필·드라이브 저장에는 쓰이지 않는다
				int no = nextNo(staffSq);
				String summary = "면접 교육용 샘플 · 다른 직원 이력에서 " + items.size() + "건 (실제 경력 아님)";
				jdbc.update("INSERT INTO TB_EEP_HR_STAFF_PRJ_VER_H (STAFF_SQ, VER_NO, VER_KIND, GEN_CONF, SNAPSHOT, SUMMARY, PRJ_CNT, REG_EMPLY_ID, REG_DT) VALUES (?, ?, 'SAMPLE', ?, ?, ?, ?, ?, NOW())",
						staffSq, no, confJson, json(snapshot(items)), summary, items.size(), loginId);
				log(staffSq, "VERSION", null, "v" + no + " 샘플 저장 · " + summary, loginId);
				return no;
			}
			Map<String, Object> base = latest(staffSq);
			Object baseNo = base == null ? null : base.get("VER_NO");
			String d = diff(base == null ? items(staffSq) : parse((String) base.get("SNAPSHOT")), items);
			String summary = (baseNo == null ? "작업 중 내용" : "v" + baseNo) + " 기준 자동생성 · " + (d == null ? "순서만 바꿈" : d);
			int no = nextNo(staffSq);
			jdbc.update("INSERT INTO TB_EEP_HR_STAFF_PRJ_VER_H (STAFF_SQ, VER_NO, VER_KIND, BASE_VER, GEN_CONF, SNAPSHOT, SUMMARY, PRJ_CNT, REG_EMPLY_ID, REG_DT) VALUES (?, ?, 'EDIT', ?, ?, ?, ?, ?, ?, NOW())",
					staffSq, no, baseNo, confJson, json(snapshot(items)), cut(summary, 500), items.size(), loginId);
			log(staffSq, "VERSION", null, "v" + no + " 가필 저장 · " + summary, loginId);
			return no;
		});
	}

	/**
	 * 드라이브에 있던 가필 워드(제출용으로 고친 이력카드)를 가필 버전 하나로 남긴다. 순정·작업 중 수행이력은 건드리지 않는다.
	 * 같은 파일 이름으로 이미 남긴 가필이 있으면 0. 칸이 모자란 줄(프로젝트명·시작월 없음)은 뺀다. @return 새 버전 번호
	 */
	public int importGapil(Object staffSq, List<Map<String, Object>> rows, String fileName, String loginId) {
		String summary = cut("드라이브 가필 · " + fileName, 500);
		return tx.execute(st -> {
			if (jdbc.queryForObject("SELECT COUNT(*) FROM TB_EEP_HR_STAFF_PRJ_VER_H WHERE STAFF_SQ = ? AND VER_KIND = 'EDIT' AND SUMMARY = ?", Integer.class, staffSq, summary) > 0) return 0;
			List<Map<String, Object>> items = new ArrayList<>();
			for (Map<String, Object> r : rows) {
				Map<String, Object> p = new HashMap<>(r);
				if (s(p.get("END_YM")).isEmpty()) p.put("ONGOING_YN", "Y");
				try {
					Map<String, Object> row = clean(p);
					row.put("SRC", "PRJ");
					items.add(row);
				} catch (IllegalArgumentException e) {
					// 프로젝트명·기간이 없는 줄은 버전에 넣지 않는다
				}
			}
			if (items.isEmpty()) throw com.eep.bo.feedback.FormReport.unread("직원 수행이력 워드", "워드에서 넣을 수 있는 프로젝트를 찾지 못했습니다.");
			Map<String, Object> base = latest(staffSq);
			int no = nextNo(staffSq);
			jdbc.update("INSERT INTO TB_EEP_HR_STAFF_PRJ_VER_H (STAFF_SQ, VER_NO, VER_KIND, BASE_VER, SNAPSHOT, SUMMARY, PRJ_CNT, REG_EMPLY_ID, REG_DT) VALUES (?, ?, 'EDIT', ?, ?, ?, ?, ?, NOW())",
					staffSq, no, base == null ? null : base.get("VER_NO"), json(snapshot(items)), summary, items.size(), loginId);
			log(staffSq, "VERSION", null, "v" + no + " 가필 저장 · " + summary, loginId);
			return no;
		});
	}

	/** 자동생성 결과로 바로 워드 */
	public byte[] generatedWord(Object staffSq, String confJson, Object[] photo) {
		Map<String, Object> conf = parseMap(confJson);
		List<Map<String, Object>> items = real(generate(staffSq, conf));
		if (items.isEmpty()) throw new IllegalArgumentException("조건에 맞는 프로젝트가 없습니다.");
		return word(staffSq, items, photo, Boolean.TRUE.equals(conf.get("sample")));
	}

	/** 워드에 증명사진을 넣는지: 자동생성 설정(gen) 또는 그 가필 버전을 만들 때 고른 설정의 photo */
	public boolean wantsPhoto(Object staffSq, String verNo, String gen) {
		if (gen != null && !gen.isEmpty()) return Boolean.TRUE.equals(parseMap(gen).get("photo"));
		Map<String, Object> v = null;
		if ("EDIT".equals(verNo)) v = latest(staffSq, "EDIT");
		else if (verNo != null && !verNo.isEmpty()) {
			List<Map<String, Object>> l = jdbc.queryForList("SELECT GEN_CONF FROM TB_EEP_HR_STAFF_PRJ_VER_H WHERE STAFF_SQ = ? AND VER_NO = ? AND VER_KIND IN ('EDIT', 'SAMPLE')", staffSq, verNo);
			v = l.isEmpty() ? null : l.get(0);
		}
		return v != null && v.get("GEN_CONF") != null && Boolean.TRUE.equals(parseMap((String) v.get("GEN_CONF")).get("photo"));
	}

	/** 작업 중 내용을 그 순정 버전으로 바꾼다. 사내 투입에서 온 줄의 이름·기간은 투입현황을 따르므로 직접 입력한 줄과 보탠 개발환경만 되돌린다 */
	public void restore(Object staffSq, String verNo, String loginId) {
		if (jdbc.queryForObject("SELECT COUNT(*) FROM TB_EEP_HR_STAFF_PRJ_VER_H WHERE STAFF_SQ = ? AND VER_NO = ? AND VER_KIND IN ('EDIT', 'SAMPLE')", Integer.class, staffSq, verNo) > 0) {
			throw new IllegalArgumentException("가필·샘플 버전은 작업 중 내용으로 되돌릴 수 없습니다. 순정 버전을 골라 주세요.");
		}
		List<Map<String, Object>> snap = versionItems(staffSq, verNo == null || verNo.isEmpty() ? "0" : verNo);
		tx.execute(st -> {
			jdbc.update("DELETE FROM TB_EEP_HR_STAFF_PRJ_R WHERE STAFF_SQ = ?", staffSq);
			for (Map<String, Object> it : snap) {
				boolean deploy = "DEPLOY".equals(it.get("SRC"));
				if (deploy && !Boolean.TRUE.equals(it.get("LINKED"))) continue;
				List<Object> args = new ArrayList<>(Arrays.asList(staffSq, deploy ? it.get("DEPLOY_SQ") : null));
				for (String c : COLS) args.add(blankToNull(s(it.get(c))));
				args.add(loginId);
				jdbc.update("INSERT INTO TB_EEP_HR_STAFF_PRJ_R (STAFF_SQ, DEPLOY_SQ, " + SELECT_COLS + ", REG_EMPLY_ID, REG_DT) VALUES (?, ?" + repeat(", ?", COLS.length) + ", ?, NOW())", args.toArray());
			}
			log(staffSq, "RESTORE", null, "v" + verNo + " 내용으로 되돌림", loginId);
			return null;
		});
	}

	// ── 워드 가져오기 ──

	/** 읽은 줄마다 STATE: NEW(추가)·DIFF(다름)·SAME(같음). 같은 프로젝트는 프로젝트명+시작월로 본다 */
	public List<Map<String, Object>> importPreview(Object staffSq, List<Map<String, Object>> rows) {
		Map<String, Map<String, Object>> now = byKey(items(staffSq));
		for (Map<String, Object> r : rows) {
			r.remove(StaffCareerWord.DETAIL_TX);
			Map<String, Object> cur = now.get(key(r));
			String changed = cur == null ? "" : changes(cur, r, true);
			r.put("STATE", cur == null ? "NEW" : changed.isEmpty() ? "SAME" : "DIFF");
			r.put("CHANGED", changed);
		}
		return rows;
	}

	/** 고른 줄을 반영한다. 있는 프로젝트는 워드에 적힌 칸만 덮어쓴다. 처음 가져오는 것이면 바로 v1 로 남긴다 */
	public int importApply(Object staffSq, List<Map<String, Object>> rows, String fileName, String loginId) {
		if (rows.isEmpty()) throw new IllegalArgumentException("반영할 줄을 골라 주세요.");
		return tx.execute(st -> {
			boolean first = latest(staffSq) == null;
			Map<String, Map<String, Object>> now = byKey(items(staffSq));
			for (Map<String, Object> r : rows) {
				Map<String, Object> cur = now.get(key(r)), p = new HashMap<>();
				for (String c : COLS) {
					String v = s(r.get(c)).trim();
					p.put(c, v.isEmpty() && cur != null ? cur.get(c) : v);
				}
				p.put("STAFF_SQ", staffSq);
				if (s(p.get("END_YM")).isEmpty()) p.put("ONGOING_YN", "Y");
				if (cur != null) {
					p.put("PRJ_SQ", cur.get("PRJ_SQ"));
					if (s(cur.get("PRJ_SQ")).isEmpty()) p.put("DEPLOY_SQ", cur.get("DEPLOY_SQ")); // 사내 투입 줄이면 개발환경을 보탠다
				}
				saveQuiet(p, loginId);
			}
			log(staffSq, "IMPORT", null, "가져오기 " + rows.size() + "건 반영" + (fileName == null || fileName.isEmpty() ? "" : " (" + cut(fileName, 100) + ")"), loginId);
			if (first) saveVersion(staffSq, loginId);
			return rows.size();
		});
	}

	public void deleteAll(Object staffSq) {
		jdbc.update("DELETE FROM TB_EEP_HR_STAFF_PRJ_VER_H WHERE STAFF_SQ = ?", staffSq);
		jdbc.update("DELETE FROM TB_EEP_HR_STAFF_PRJ_LOG_H WHERE STAFF_SQ = ?", staffSq);
	}

	// ── 워드 만들기 ──

	/** 회사 양식 워드. verNo 가 비면 최신 버전(버전이 없으면 지금 내용). 주민번호는 가리고 전화·메일은 원본 양식처럼 넣지 않는다 */
	/** 지원 프로필(모집)·드라이브 저장용. 면접 교육용 샘플 버전은 밖으로 나가지 않게 막는다 */
	public byte[] word(Object staffSq, String verNo) {
		if (isSample(staffSq, verNo, null)) throw new IllegalArgumentException("면접 교육용 샘플 버전은 지원 프로필·드라이브 저장에 쓸 수 없습니다.");
		return word(staffSq, verNo, null);
	}

	/** 직원관리에서 내려받기. 샘플 버전이면 워드에 샘플 표시 */
	public byte[] word(Object staffSq, String verNo, Object[] photo) {
		return word(staffSq, versionItems(staffSq, verNo), photo, isSample(staffSq, verNo, null));
	}

	/** @param photo {확장자 jpeg|png, 바이트} 또는 null, sample 이면 제목 아래 「면접 교육용 샘플 · 실제 경력 아님」 */
	private byte[] word(Object staffSq, List<Map<String, Object>> items, Object[] photo, boolean sample) {
		Map<String, Object> q = new HashMap<>();
		q.put("STAFF_SQ", staffSq);
		Map<String, Object> st = staffMapper.selectStaffOne(q);
		if (st == null) throw new IllegalArgumentException("직원을 찾지 못했습니다.");
		List<Map<String, Object>> extra = staffMapper.selectStaffItemList(q);
		Map<String, String> info = new HashMap<>();
		info.put("성명", s(st.get("STAFF_NM")));
		if (sample) info.put(StaffCareerWord.SAMPLE, "Y");
		info.put("주민번호", RrnCipher.maskStored((String) st.get("RRN_ENC")));
		info.put("소속회사", "이에스티소프트");
		info.put("부서", s(st.get("DEPT_NM")));
		info.put("직위", s(st.get("POSITION_NM")));
		info.put("기술등급", s(st.get("GRADE_NM")));
		info.put("주소", s(st.get("ADDR")));
		String mil = s(st.get("MIL_EXEMPT"));
		info.put("병역", !mil.isEmpty() ? "면제 (" + mil + ")" : s(st.get("MIL_OUT_DT")).isEmpty() ? "" : "군필 (" + s(st.get("MIL_IN_DT")) + " ~ " + s(st.get("MIL_OUT_DT")) + ")");
		info.put("언어", skills(items, "LANG_NM"));
		info.put("DBMS", skills(items, "DBMS_NM"));
		info.put("TOOL", skills(items, "TOOL_NM"));
		List<String[]> schools = new ArrayList<>(), careers = new ArrayList<>(), trainings = new ArrayList<>();
		for (String p : new String[] { "UNIV", "HS" }) if (!s(st.get(p + "_NM")).isEmpty()) schools.add(new String[] { s(st.get(p + "_NM")), s(st.get(p + "_MAJOR")), s(st.get(p + "_GRAD")), "" });
		if (!s(st.get("EDU_NM")).isEmpty()) trainings.add(new String[] { s(st.get("EDU_NM")), s(st.get("EDU_START_DT")), s(st.get("EDU_END_DT")), s(st.get("EDU_ORG")) });
		for (Map<String, Object> e : extra) {
			if ("EDU".equals(e.get("ITEM_CD"))) schools.add(new String[] { s(e.get("C2")), s(e.get("C3")), s(e.get("C4")), "" });
			if ("TRAIN".equals(e.get("ITEM_CD"))) trainings.add(new String[] { s(e.get("C1")), s(e.get("C3")), s(e.get("C4")), s(e.get("C2")) });
		}
		if (!s(st.get("PREV_CAREER")).isEmpty()) careers.add(new String[] { s(st.get("PREV_CAREER")), "", "", "" });
		return StaffCareerWord.build(info, schools, careers, trainings, items, photo);
	}

	/** 내려받을 파일 이름: 성명_등급.docx */
	public String wordName(Object staffSq) {
		Map<String, Object> q = new HashMap<>();
		q.put("STAFF_SQ", staffSq);
		Map<String, Object> st = staffMapper.selectStaffOne(q);
		return s(st == null ? null : st.get("STAFF_NM")) + (st == null || s(st.get("GRADE_NM")).isEmpty() ? "" : "_" + s(st.get("GRADE_NM"))) + ".docx";
	}

	private static String skills(List<Map<String, Object>> items, String col) {
		Set<String> out = new LinkedHashSet<>();
		for (Map<String, Object> it : items) out.addAll(tokens(s(it.get(col))));
		return String.join(", ", out);
	}

	// ── 내부 ──

	/** save 와 같지만 건별 기록을 남기지 않는다(가져오기는 한 줄로 남김) */
	private void saveQuiet(Map<String, Object> p, String loginId) {
		Map<String, Object> row = clean(p);
		String prjSq = s(p.get("PRJ_SQ"));
		List<Object> args = new ArrayList<>();
		if (prjSq.isEmpty()) {
			args.addAll(Arrays.asList(p.get("STAFF_SQ"), blankToNull(s(p.get("DEPLOY_SQ")))));
			for (String c : COLS) args.add(row.get(c));
			args.add(loginId);
			jdbc.update("INSERT INTO TB_EEP_HR_STAFF_PRJ_R (STAFF_SQ, DEPLOY_SQ, " + SELECT_COLS + ", REG_EMPLY_ID, REG_DT) VALUES (?, ?" + repeat(", ?", COLS.length) + ", ?, NOW())", args.toArray());
			return;
		}
		StringBuilder set = new StringBuilder();
		for (String c : COLS) {
			set.append(c).append(" = ?, ");
			args.add(row.get(c));
		}
		args.addAll(Arrays.asList(loginId, prjSq, p.get("STAFF_SQ")));
		jdbc.update("UPDATE TB_EEP_HR_STAFF_PRJ_R SET " + set + "UPDT_EMPLY_ID = ?, UPDT_DT = NOW() WHERE PRJ_SQ = ? AND STAFF_SQ = ?", args.toArray());
	}

	/** 최신 순정 버전(작업 중 내용과 비교·새 버전 기준) */
	private Map<String, Object> latest(Object staffSq) {
		return latest(staffSq, "ORIG");
	}

	private Map<String, Object> latest(Object staffSq, String kind) {
		List<Map<String, Object>> v = jdbc.queryForList("SELECT VER_NO, BASE_VER, SNAPSHOT, PRJ_CNT, REG_EMPLY_ID, DATE_FORMAT(REG_DT, '%Y-%m-%d %H:%i') AS REG_DT FROM TB_EEP_HR_STAFF_PRJ_VER_H WHERE STAFF_SQ = ? AND VER_KIND = ? ORDER BY VER_NO DESC LIMIT 1", staffSq, kind);
		return v.isEmpty() ? null : v.get(0);
	}

	/** 버전 번호는 순정·가필이 같이 이어진다 */
	private int nextNo(Object staffSq) {
		Integer n = jdbc.queryForObject("SELECT MAX(VER_NO) FROM TB_EEP_HR_STAFF_PRJ_VER_H WHERE STAFF_SQ = ?", Integer.class, staffSq);
		return n == null ? 1 : n + 1;
	}

	/** 자동생성에서 고르는 기술 칸(개발환경) */
	static final String[] TECH = { "LANG_NM", "FRAMEWORK_NM", "DBMS_NM", "TOOL_NM", "OS_NM", "MACHINE_NM", "ETC_NM" };

	/** 설정 JSON 의 글자 목록(빈 값은 뺀다) */
	private static List<String> strs(Object o) {
		List<String> out = new ArrayList<>();
		if (o instanceof List) for (Object v : (List<?>) o) if (!s(v).trim().isEmpty()) out.add(s(v).trim());
		return out;
	}

	private static int num(Object o) {
		try {
			return o instanceof Number ? ((Number) o).intValue() : Integer.parseInt(s(o).trim());
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	public static Map<String, Object> parseMap(String json) {
		try {
			return JSON.readValue(json == null || json.isEmpty() ? "{}" : json, new TypeReference<Map<String, Object>>() { });
		} catch (java.io.IOException e) {
			throw new IllegalArgumentException("자동생성 설정을 읽지 못했습니다.");
		}
	}

	public static List<Object> parseList(String json) {
		try {
			return JSON.readValue(json, new TypeReference<List<Object>>() { });
		} catch (java.io.IOException e) {
			throw new IllegalArgumentException("목록을 읽지 못했습니다.");
		}
	}

	private void log(Object staffSq, String act, String prjNm, String detail, String loginId) {
		jdbc.update("INSERT INTO TB_EEP_HR_STAFF_PRJ_LOG_H (STAFF_SQ, ACT_CD, PRJ_NM, DETAIL, REG_EMPLY_ID, REG_DT) VALUES (?, ?, ?, ?, ?, NOW())", staffSq, act, prjNm, cut(detail, 1000), loginId);
	}

	/** 입력값을 확인하고 저장할 모양으로 다듬는다. 여러 값 칸은 "a, b" 로 맞춘다 */
	// ── 기술 이름 맞추기: 대소문자·띄어쓰기·하이픈·점만 다른 값은 한 이름으로(2026-11-20 사용자 확인한 표) ──
	static final Map<String, String> TECH_ALIAS = new HashMap<>();
	static {
		String[] names = { "Java", "JavaScript", "jQuery", "Thymeleaf", "HTML", "JSP", "PHP", "MyBatis", "iBatis", "Spring", "SpringBoot", "전자정부프레임워크", "ProFrame",
				"MiBuilder", "Vue.js", "MSSQL", "MySQL", "MariaDB", "Oracle", "Tibero", "DBeaver", "Eclipse", "IntelliJ", "SourceTree", "STS", "MySQL Workbench", "HeidiSQL",
				"MiPlatform", "Nexacro", "Toad", "SQL Developer", "Framework" };
		for (String n : names) TECH_ALIAS.put(techKey(n), n);
		String[][] alias = { { "전자정부", "전자정부프레임워크" }, { "전자정부프레임웍", "전자정부프레임워크" }, { "프레임웍", "전자정부프레임워크" }, { "MyBulider", "MiBuilder" },
				{ "DBever", "DBeaver" }, { "Workbench", "MySQL Workbench" } };
		for (String[] a : alias) TECH_ALIAS.put(techKey(a[0]), a[1]);
	}
	static final List<String> TECH_COLS = Arrays.asList("LANG_NM", "FRAMEWORK_NM", "DBMS_NM", "TOOL_NM");

	/** 비교용 열쇠: 소문자, 띄어쓰기·하이픈·점·밑줄 없앰 */
	static String techKey(String t) {
		return s(t).toLowerCase().replaceAll("[\\s._-]", "");
	}

	/** 쉼표 값들을 아는 이름으로 맞추고, 띄어쓰기로 붙은 값은 조각이 모두 아는 이름이면 나눈다. 열쇠가 같은 값은 처음 것 하나만 */
	static String canonTech(String v) {
		Map<String, String> out = new LinkedHashMap<>();
		for (String t : tokens(v)) {
			List<String> parts = new ArrayList<>();
			String whole = TECH_ALIAS.get(techKey(t));
			if (whole != null) parts.add(whole);
			else {
				for (String p : t.split("\\s+")) parts.add(TECH_ALIAS.get(techKey(p)));
				if (parts.size() < 2 || parts.contains(null)) parts = Collections.singletonList(t);
			}
			for (String p : parts) out.putIfAbsent(techKey(p), p);
		}
		return String.join(", ", out.values());
	}

	static Map<String, Object> clean(Map<String, Object> p) {
		Map<String, Object> row = new LinkedHashMap<>();
		for (String c : COLS) {
			String v = s(p.get(c)).trim();
			row.put(c, blankToNull(TECH_COLS.contains(c) ? canonTech(v) : MULTI.contains(c) ? String.join(", ", new LinkedHashSet<>(tokens(v))) : v));
		}
		if (row.get("PRJ_NM") == null) throw new IllegalArgumentException("프로젝트명을 입력해 주세요.");
		String start = s(row.get("START_YM")), end = s(row.get("END_YM"));
		if (!start.matches(YM)) throw new IllegalArgumentException("시작월을 골라 주세요.");
		if ("Y".equals(p.get("ONGOING_YN"))) {
			row.put("END_YM", null);
		} else {
			if (!end.matches(YM)) throw new IllegalArgumentException("종료월을 고르거나 진행중을 체크해 주세요.");
			if (end.compareTo(start) < 0) throw new IllegalArgumentException("종료월이 시작월보다 빠릅니다.");
		}
		return row;
	}

	/** 쉼표·줄바꿈으로 나눈 값. 빈 값은 뺀다 */
	public static List<String> tokens(String v) {
		List<String> out = new ArrayList<>();
		for (String t : s(v).split("[,\\n]")) if (!t.trim().isEmpty()) out.add(t.trim());
		return out;
	}

	/** 버전에 넣을 모양: 칸 값 + 출처. LINKED 는 사내 투입 줄에 보탠 줄이 있었는지(되돌릴 때 쓴다) */
	static List<Map<String, Object>> snapshot(List<Map<String, Object>> items) {
		List<Map<String, Object>> out = new ArrayList<>();
		for (Map<String, Object> it : items) {
			Map<String, Object> m = new LinkedHashMap<>();
			for (String c : COLS) m.put(c, s(it.get(c)));
			m.put("SRC", s(it.get("SRC")));
			m.put("DEPLOY_SQ", s(it.get("DEPLOY_SQ")));
			m.put("LINKED", "DEPLOY".equals(it.get("SRC")) && !s(it.get("PRJ_SQ")).isEmpty());
			out.add(m);
		}
		return out;
	}

	/** 두 수행이력이 같으면 null, 다르면 "추가 1 · 수정 2 · 삭제 1 (이름…)" */
	static String diff(List<Map<String, Object>> before, List<Map<String, Object>> after) {
		Map<String, Map<String, Object>> b = byKey(before), a = byKey(after);
		List<String> add = new ArrayList<>(), edit = new ArrayList<>(), del = new ArrayList<>();
		for (Map.Entry<String, Map<String, Object>> e : a.entrySet()) {
			Map<String, Object> old = b.get(e.getKey());
			if (old == null) add.add(s(e.getValue().get("PRJ_NM")));
			else if (!changes(old, e.getValue()).isEmpty()) edit.add(s(e.getValue().get("PRJ_NM")));
		}
		for (Map.Entry<String, Map<String, Object>> e : b.entrySet()) if (!a.containsKey(e.getKey())) del.add(s(e.getValue().get("PRJ_NM")));
		if (add.isEmpty() && edit.isEmpty() && del.isEmpty()) return null;
		List<String> parts = new ArrayList<>();
		if (!add.isEmpty()) parts.add("추가 " + add.size() + " (" + names(add) + ")");
		if (!edit.isEmpty()) parts.add("수정 " + edit.size() + " (" + names(edit) + ")");
		if (!del.isEmpty()) parts.add("삭제 " + del.size() + " (" + names(del) + ")");
		return String.join(" · ", parts);
	}

	private static String names(List<String> l) {
		return String.join(", ", l.subList(0, Math.min(3, l.size()))) + (l.size() > 3 ? " 외 " + (l.size() - 3) : "");
	}

	private static Map<String, Map<String, Object>> byKey(List<Map<String, Object>> items) {
		Map<String, Map<String, Object>> m = new LinkedHashMap<>();
		for (Map<String, Object> it : items) m.put(key(it), it);
		return m;
	}

	private static String key(Map<String, Object> it) {
		return s(it.get("PRJ_NM")).replaceAll("\\s", "") + "|" + s(it.get("START_YM"));
	}

	static String changes(Map<String, Object> before, Map<String, Object> after) {
		return changes(before, after, false);
	}

	/** 달라진 칸을 "역할 개발 → PL, 개발 · TOOL +Nexacro" 처럼. onlyFilled 면 새 값이 빈 칸은 건너뛴다(워드에 없는 칸) */
	static String changes(Map<String, Object> before, Map<String, Object> after, boolean onlyFilled) {
		List<String> out = new ArrayList<>();
		for (String c : COLS) {
			String o = s(before.get(c)).trim(), n = s(after.get(c)).trim();
			if (onlyFilled && n.isEmpty()) continue;
			if (MULTI.contains(c)) {
				List<String> ot = tokens(o), nt = tokens(n), d = new ArrayList<>();
				for (String t : nt) if (!ot.contains(t)) d.add("+" + t);
				for (String t : ot) if (!nt.contains(t)) d.add("-" + t);
				if (!d.isEmpty()) out.add(LABEL.get(c) + " " + String.join(", ", d));
			} else if (!o.equals(n)) {
				out.add(LABEL.get(c) + " " + (o.isEmpty() ? "(빈칸)" : o) + " → " + (n.isEmpty() ? "(빈칸)" : n));
			}
		}
		return String.join(" · ", out);
	}

	private static String period(Map<String, Object> row) {
		return s(row.get("START_YM")) + " ~ " + (s(row.get("END_YM")).isEmpty() ? "진행중" : s(row.get("END_YM"))) + (s(row.get("CLIENT_NM")).isEmpty() ? "" : ", " + s(row.get("CLIENT_NM")));
	}

	public static List<Map<String, Object>> parse(String json) {
		try {
			return JSON.readValue(json, new TypeReference<List<Map<String, Object>>>() { });
		} catch (java.io.IOException e) {
			throw new IllegalStateException("버전 내용을 읽지 못했습니다", e);
		}
	}

	static String json(Object o) {
		try {
			return JSON.writeValueAsString(o);
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private static String repeat(String s, int n) {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < n; i++) b.append(s);
		return b.toString();
	}

	private static String cut(String s, int n) {
		return s == null || s.length() <= n ? s : s.substring(0, n - 1) + "…";
	}

	private static String blankToNull(String v) {
		return v == null || v.trim().isEmpty() ? null : v.trim();
	}

	private static String s(Object o) {
		return o == null ? "" : o.toString();
	}
}
