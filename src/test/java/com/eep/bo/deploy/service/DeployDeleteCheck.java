package com.eep.bo.deploy.service;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.eep.bo.staff.service.BoStaffService;
import com.eep.bo.staff.service.StaffDriveService;
import com.eep.mapper.BoDeployMapper;

/** 투입 건 삭제와 직원 상태 바꾸기 확인(DB 없이): java -cp target/classes;target/test-classes;<lib> com.eep.bo.deploy.service.DeployDeleteCheck */
public class DeployDeleteCheck {
	private static final List<String> calls = new ArrayList<>();
	private static final Map<String, Object> staff = new HashMap<>();

	public static void main(String[] a) throws Exception {
		BoDeployService s = new BoDeployService();
		set(s, "mapper", Proxy.newProxyInstance(DeployDeleteCheck.class.getClassLoader(), new Class<?>[] { BoDeployMapper.class }, (p, m, args) -> {
			switch (m.getName()) {
				case "countDeployClosed": return 0;
				case "selectDeployOne": Map<String, Object> d = new HashMap<>(); d.put("DEPLOY_SQ", 1); d.put("STAFF_SQ", 7); return d;
				case "selectStaffAfterDelete": return staff;
				case "deleteDeploy": calls.add("DELETE"); return 1;
				default: return m.getReturnType() == int.class ? (Object) 1 : null;
			}
		}));
		set(s, "staffService", new BoStaffService() {
			@Override public void fieldSave(Map<String, Object> q) { calls.add(q.get("STAFF_SQ") + " " + q.get("FIELD") + "=" + q.get("VALUE")); }
		});
		set(s, "staffDrive", new StaffDriveService() {
			@Override public String statusChanged(Object sq, String before, String after) { return null; }
		});
		staff("WORK", 0, 1);
		check(s.deleteDeploy(p("", "")).isEmpty() && calls.toString().equals("[DELETE]"), "안 고르면 삭제만");
		check(s.deleteDeploy(p("LEFT", "2026-12-24")).contains("계약") && calls.toString().equals("[DELETE, 7 LEAVE_DT=2026-12-24, 7 STATUS_CD=LEFT]"), "퇴사 + 퇴사일 + 계약 안내");
		s.deleteDeploy(p("WAIT", ""));
		check(calls.toString().equals("[DELETE, 7 STATUS_CD=WAIT]"), "대기");
		refused(s, p("LEFT", ""), "퇴사일 없음");
		refused(s, p("LEFT", "2026-02-31"), "없는 날짜");
		refused(s, p("WORK", ""), "모르는 상태");
		staff("WORK", 1, 0);
		refused(s, p("LEFT", "2026-12-24"), "다른 투입이 남음");
		staff("LEFT", 0, 0);
		refused(s, p("WAIT", ""), "이미 재직이 아님");
		System.out.println("DeployDeleteCheck OK");
	}

	private static Map<String, Object> p(String to, String leave) {
		calls.clear();
		Map<String, Object> p = new HashMap<>();
		p.put("DEPLOY_SQ", 1); p.put("STAFF_TO", to); p.put("LEAVE_DT", leave); p.put("UPDT_EMPLY_ID", "test");
		return p;
	}

	private static void staff(String status, int live, int contract) {
		staff.put("STATUS_CD", status); staff.put("LIVE_CNT", live); staff.put("CONTRACT_CNT", contract); staff.put("EQP_CNT", 0);
	}

	/** 거절하면 투입 건도 지우지 않는다 */
	private static void refused(BoDeployService s, Map<String, Object> p, String what) {
		try {
			s.deleteDeploy(p);
		} catch (IllegalArgumentException e) {
			check(calls.isEmpty(), what + ": 지우면 안 됨");
			return;
		}
		throw new AssertionError(what + ": 막지 않음");
	}

	private static void set(Object o, String f, Object v) throws Exception {
		Field x = BoDeployService.class.getDeclaredField(f);
		x.setAccessible(true);
		x.set(o, v);
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what + " " + calls);
	}
}
