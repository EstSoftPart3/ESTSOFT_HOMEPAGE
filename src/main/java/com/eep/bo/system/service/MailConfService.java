package com.eep.bo.system.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.regex.Pattern;

import javax.mail.AuthenticationFailedException;
import javax.mail.MessagingException;
import javax.mail.Transport;
import javax.mail.internet.AddressException;
import javax.mail.internet.MimeMessage;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import com.eep.mapper.BoMailMapper;

import common.util.RrnCipher;

/**
 * 홈페이지가 보내는 모든 메일의 보내는 계정과 받는 사람(시스템관리 › 메일 설정, plans/mail-conf-spec-3.html).
 * 메일을 보내는 곳은 create(메일 코드) 로 보내는 사람·답장·숨은참조가 채워진 메시지를 받아 받는 사람·제목·내용만 넣고 send 한다.
 * 1번 계정(기본)에 앱 비밀번호가 없으면 서버 설정 파일의 계정(mailSender 빈)으로 보낸다. 앱 비밀번호는 이 클래스 밖으로 내보내지 않는다.
 */
@Service
public class MailConfService {

	public static final String APPLY = "APPLY", CONSULT = "CONSULT", SIGNUP = "SIGNUP", GRANT_REQ = "GRANT_REQ", GRANT = "GRANT", PAYSLIP = "PAYSLIP", PAYSLIP_TEST = "PAYSLIP_TEST",
			TAX = "TAX", P4H = "P4H", LAB_REQ = "LAB_REQ", LAB_RESEND = "LAB_RESEND", LAB_CLOSE = "LAB_CLOSE", LAB_CEO = "LAB_CEO";

	/** 메일 목록: 코드, 묶음, 이름, 언제, 받는 사람(null 이면 화면에서 정한다) */
	static final String[][] USES = {
			{ APPLY, "홈페이지(외부)", "입사지원 알림", "입사지원 제출", null },
			{ CONSULT, "홈페이지(외부)", "컨설팅 문의 알림", "컨설팅 문의 제출", null },
			{ SIGNUP, "홈페이지(외부)", "가입 인증번호", "직원 가입", "가입하는 직원 회사 메일" },
			{ GRANT_REQ, "계정", "권한 발급 요청", "직원 가입 완료", "슈퍼관리자 전원" },
			{ GRANT, "계정", "권한 발급 안내", "권한 생김·계정 발급", "본인 회사 메일" },
			{ PAYSLIP, "급여", "급여명세서", "명세서 발송", "직원 인사카드 개인 메일" },
			{ PAYSLIP_TEST, "급여", "명세서 시험 발송", "급여 ⚙ 시험 발송", "내 계정 메일" },
			{ TAX, "급여", "세무서 급여 자료", "세무서 자료 발송", null },
			{ P4H, "급여", "P4H 원천세 자료", "P4H 원천세 발송", null },
			{ LAB_REQ, "연구일지", "승인 요청", "제출·단계 승인", "다음 결재자" },
			{ LAB_RESEND, "연구일지", "승인 요청 다시 보내기", "상세 버튼", "지금 결재자" },
			{ LAB_CLOSE, "연구일지", "마감 메일", "마감 후 드라이브 업로드", "그 달 연구원" },
			{ LAB_CEO, "연구일지", "대표 참조", "마감 메일과 함께", "결재라인 '대표' 단계" },
			{ "RECRUIT_INTV", "모집", "인터뷰 일정 안내", "인터뷰확정·변경·취소", "지원자 회사 메일" },
			{ "EQP_AUDIT", "장비", "전수조사 확인 요청", "전수조사 메일 보내기", "대여자 인사카드 개인 메일" },
			{ "QUICK_PAY", "복리후생", "퀵 결제 요청", "퀵 발송 등록(검토중)", null },
			{ "SELF_REQ", "인사", "정보 수정 요청", "정보 수정 요청 보내기·재요청", "직원 인사카드 개인 메일" } };
	private static final Pattern EMAIL = Pattern.compile("[^@\\s<>\",]+@[^@\\s<>\",]+\\.[^@\\s<>\",]+");
	private static final String DEFAULT_FROM_NM = "주식회사 이에스티소프트";

	@Autowired
	private BoMailMapper mapper;
	@Autowired
	private JavaMailSender serverSender;
	@Value("${mail.username}")
	private String serverAddr;

	// ── 보내기 ──

	/** 보낼 메시지. h 에 받는 사람·제목·내용·첨부를 넣고 send 에 넘긴다 */
	public static class Mail {
		public final MimeMessageHelper h;
		final JavaMailSender sender;
		final Object accSq;

		Mail(MimeMessageHelper h, JavaMailSender sender, Object accSq) {
			this.h = h;
			this.sender = sender;
			this.accSq = accSq;
		}
	}

	public Mail create(String use, boolean multipart) throws MessagingException {
		return create(account(use), multipart);
	}

	/** 보낼 때 계정을 고른 메일. 비었거나 이 메일의 계정이면 메일 설정대로, 다른 계정이면 고를 수 있는 사람인지 확인하고 그 계정 값으로 */
	public Mail create(String use, boolean multipart, String accSq, String loginId, boolean superUser) throws MessagingException {
		Map<String, Object> a = account(use);
		if (!str(accSq).isEmpty() && !accSq.equals(str(a.get("ACC_SQ")))) {
			Map<String, Object> my = mine(loginId);
			require(canPick(superUser, accSq, my == null ? "" : str(my.get("ACC_SQ"))), "본인 계정만 고를 수 있습니다.");
			a = null;
			for (Map<String, Object> x : mapper.selectAccounts()) if (accSq.equals(str(x.get("ACC_SQ")))) a = x;
			require(a != null, "보내는 계정을 골라 주세요.");
		}
		return create(a, multipart);
	}

	private Mail create(Map<String, Object> a, boolean multipart) throws MessagingException {
		JavaMailSender s = sender(a);
		MimeMessage message = s.createMimeMessage();
		MimeMessageHelper h = new MimeMessageHelper(message, multipart, "UTF-8");
		// 주소 형식 오류는 어느 칸인지 알려 준다(피드백 16: 「(AddressException)」만 보여 원인을 몰랐음)
		String from = fromAddr(a);
		try {
			h.setFrom(from, str(a.get("FROM_NM")).isEmpty() ? DEFAULT_FROM_NM : str(a.get("FROM_NM")));
		} catch (java.io.UnsupportedEncodingException e) {
			h.setFrom(from);
		} catch (AddressException e) {
			throw badAddr("보내는 주소", from, SET_FIX);
		}
		String reply = str(a.get("REPLY_TO")), cc = str(a.get("CC")), bcc = str(a.get("BCC"));
		try {
			if (!reply.isEmpty()) h.setReplyTo(reply);
		} catch (AddressException e) {
			throw badAddr("답장 주소", reply, SET_FIX);
		}
		try {
			if (!cc.isEmpty()) h.setCc(cc.split("\\s*,\\s*")); // 보내는 곳이 setCc 를 따로 부르면 그 값으로 바뀐다(세무서 메일)
		} catch (AddressException e) {
			throw badAddr("참조 주소", e.getRef() == null ? cc : e.getRef(), SET_FIX);
		}
		try {
			if (!bcc.isEmpty()) h.setBcc(bcc);
		} catch (AddressException e) {
			throw badAddr("숨은참조 주소", bcc, SET_FIX);
		}
		return new Mail(h, s, a.get("ACC_SQ"));
	}

	public static final String SET_FIX = "시스템 › 메일 설정에서 이 메일의 주소 칸을 고쳐 주세요.";
	public static final String CARD_FIX = "직원관리 › 인사카드의 개인 메일을 고쳐 주세요.";

	/** 어느 칸의 어떤 주소가 잘못됐는지 + 어떻게 고치나 한 줄 */
	public static IllegalArgumentException badAddr(String what, String addr, String fix) {
		return new IllegalArgumentException(what + " 「" + addr + "」 형식이 잘못됐습니다.\n→ 어떻게 고치나: " + fix);
	}

	/** 받는 주소 넣기. 형식이 틀리면 어느 주소인지 알려 준다 */
	public static void setTo(MimeMessageHelper h, String to, String what, String fix) throws MessagingException {
		try {
			h.setTo(to.split("\\s*,\\s*"));
		} catch (AddressException e) {
			throw badAddr(what, e.getRef() == null ? to : e.getRef(), fix);
		}
	}

	/** Gmail 로그인이 거부되면 그 계정의 연결 상태를 '실패'로 바꿔 메일 설정 화면에 보이게 한다 */
	public void send(Mail m) {
		try {
			m.sender.send(m.h.getMimeMessage());
		} catch (RuntimeException e) {
			if (authFailed(e)) markFailed(m.accSq, reason(e));
			throw e;
		}
	}

	/** 화면에서 정한 받는 사람(계정은 지금 계정 메일로 바꾼다). 없으면 빈 배열 */
	public String[] to(String use) {
		List<String> out = new ArrayList<>();
		for (Map<String, Object> t : resolve(toList(use))) {
			String addr = str(t.get("EMAIL"));
			if (!addr.isEmpty() && !out.contains(addr)) out.add(addr);
		}
		return out.toArray(new String[0]);
	}

	/** 화면에서 정한 받는 사람을 이름과 함께: [{V, ID, NM, EMAIL, MISSING}] */
	public List<Map<String, Object>> toInfo(String use) {
		return resolve(toList(use));
	}

	/** 그 메일이 쓰는 계정(앱 비밀번호 제외): ACC_NM, FROM_NM, FROM_ADDR, REPLY_TO, BCC, CONTACT, VERIFIED_YN, VERIFIED_DT, VERIFY_MSG */
	public Map<String, Object> accountInfo(String use) {
		Map<String, Object> a = account(use);
		Map<String, Object> out = new HashMap<>(a);
		out.remove("APP_PW_ENC");
		out.put("FROM_ADDR", fromAddr(a));
		return out;
	}

	private Map<String, Object> account(String use) {
		Map<String, Object> a = mapper.selectAccountOfUse(use);
		if (a == null) throw new IllegalArgumentException("메일 설정에 '" + use + "' 메일이 없습니다. 시스템관리 › 메일 설정을 확인해 주세요.");
		if (!str(a.get("USE_FROM_NM")).isEmpty()) a.put("FROM_NM", a.get("USE_FROM_NM")); // 보내는 이름은 메일마다, 비면 계정 값
		for (String k : SENDER_KEYS) if (a.get("USE_" + k) != null) a.put(k, a.get("USE_" + k)); // 답장·숨은 참조·연락처: NULL 이면 계정 값, '' 이면 없음
		return a;
	}

	// CC 는 계정에 칸이 없어 메일마다만 정한다(비면 참조 없음)
	private static final String[] SENDER_KEYS = { "REPLY_TO", "CC", "BCC", "CONTACT" };

	/** 1번 계정에 앱 비밀번호가 없으면 서버 설정 파일 계정 */
	private boolean server(Map<String, Object> a) {
		return "1".equals(str(a.get("ACC_SQ"))) && str(a.get("APP_PW_ENC")).isEmpty();
	}

	private String fromAddr(Map<String, Object> a) {
		return server(a) ? serverAddr : str(a.get("FROM_ADDR"));
	}

	private JavaMailSender sender(Map<String, Object> a) {
		if (server(a)) return serverSender;
		if (str(a.get("FROM_ADDR")).isEmpty() || str(a.get("APP_PW_ENC")).isEmpty()) {
			throw new IllegalArgumentException("'" + a.get("ACC_NM") + "' 계정의 Gmail 주소와 앱 비밀번호를 시스템관리 › 메일 설정에서 먼저 넣어 주세요.");
		}
		JavaMailSenderImpl s = new JavaMailSenderImpl();
		s.setHost("smtp.gmail.com");
		s.setPort(587);
		s.setUsername(str(a.get("FROM_ADDR")));
		s.setPassword(RrnCipher.decrypt(str(a.get("APP_PW_ENC"))));
		Properties p = new Properties();
		p.put("mail.transport.protocol", "smtp");
		p.put("mail.smtp.auth", "true");
		p.put("mail.smtp.starttls.enable", "true");
		p.put("mail.smtp.ssl.trust", "smtp.gmail.com");
		p.put("mail.smtp.ssl.protocols", "TLSv1.2");
		p.put("mail.smtp.connectiontimeout", "10000");
		p.put("mail.smtp.timeout", "20000");
		s.setJavaMailProperties(p);
		return s;
	}

	private static boolean authFailed(Throwable e) {
		for (Throwable t = e; t != null; t = t.getCause()) {
			if (t instanceof AuthenticationFailedException || t instanceof MailAuthenticationException) return true;
		}
		return false;
	}

	/** 메일 오류를 사람 말로 */
	public static String reason(Throwable e) {
		for (Throwable t = e; t != null; t = t.getCause()) {
			if (t instanceof AuthenticationFailedException || t instanceof MailAuthenticationException) {
				return "Gmail 로그인에 실패했습니다. 앱 비밀번호가 틀렸거나, 2단계 인증·앱 비밀번호가 설정되지 않았습니다.";
			}
			if (t instanceof java.net.UnknownHostException || t instanceof java.net.ConnectException || t instanceof java.net.SocketTimeoutException) {
				return "메일 서버에 연결할 수 없습니다. 잠시 뒤 다시 해 주세요.";
			}
			if (t instanceof javax.mail.SendFailedException) {
				javax.mail.Address[] bad = ((javax.mail.SendFailedException) t).getInvalidAddresses();
				String list = bad == null || bad.length == 0 ? "" : " 「" + java.util.Arrays.toString(bad).replaceAll("^\\[|\\]$", "") + "」";
				return "메일 서버가 받는 주소" + list + "를 거절했습니다(없는 주소이거나 오타).\n→ 어떻게 고치나: 받는 사람이면 " + CARD_FIX + " 참조 주소면 " + SET_FIX;
			}
			if (t instanceof AddressException) {
				String ref = ((AddressException) t).getRef();
				return "메일 주소" + (ref == null ? "" : " 「" + ref + "」") + " 형식이 잘못됐습니다.\n→ 어떻게 고치나: 받는 사람이면 " + CARD_FIX + " 보내는·참조 주소면 " + SET_FIX;
			}
			if (t instanceof IllegalArgumentException && t.getMessage() != null) return t.getMessage();
			String msg = t.getMessage() == null ? "" : t.getMessage();
			if (msg.contains("552") || msg.toLowerCase().contains("size")) {
				return "첨부 파일이 너무 커서 메일 서버가 거절했습니다.\n→ 어떻게 고치나: 첨부를 줄이거나 나눠서 보내 주세요.";
			}
			java.util.regex.Matcher smtp = java.util.regex.Pattern.compile("\\b(5\\d\\d)[ -]([^\\r\\n]{0,120})").matcher(msg);
			if (t instanceof javax.mail.MessagingException && smtp.find()) {
				return "메일 서버가 보내기를 거절했습니다(" + smtp.group(1) + " " + smtp.group(2).trim() + ").\n→ 어떻게 고치나: 잠시 뒤 다시 보내고, 계속되면 메일 설정의 계정 연결을 다시 확인해 주세요.";
			}
		}
		System.out.println("MAIL_ERROR " + e.getClass().getSimpleName());
		return "보내지 못했습니다. (" + e.getClass().getSimpleName() + ")\n→ 어떻게 고치나: 잠시 뒤 다시 보내고, 계속되면 시스템 › 메일 설정에서 계정 연결 확인을 눌러 보세요.";
	}

	private void markFailed(Object accSq, String msg) {
		try {
			Map<String, Object> q = new HashMap<>();
			q.put("ACC_SQ", accSq);
			q.put("VERIFIED_YN", "N");
			q.put("VERIFY_MSG", msg);
			mapper.updateVerified(q);
		} catch (RuntimeException ignore) {
			// 상태 기록 실패가 원래 오류를 가리지 않게
		}
	}

	// ── 화면 ──

	/** 메일 목록 + 계정 목록 + 이력 건수 */
	public Map<String, Object> screen() {
		Map<String, Map<String, Object>> accs = new LinkedHashMap<>();
		for (Map<String, Object> a : mapper.selectAccounts()) {
			Map<String, Object> v = new HashMap<>(a);
			v.put("HAS_PW", !str(v.remove("APP_PW_ENC")).isEmpty());
			v.put("SERVER", server(a));
			v.put("FROM_ADDR", fromAddr(a));
			v.put("USE_CNT", 0);
			accs.put(str(a.get("ACC_SQ")), v);
		}
		Map<String, Map<String, Object>> saved = new HashMap<>();
		for (Map<String, Object> u : mapper.selectUses()) saved.put(str(u.get("USE_CD")), u);
		List<Map<String, Object>> uses = new ArrayList<>();
		for (String[] d : USES) {
			Map<String, Object> u = saved.get(d[0]);
			if (u == null) continue;
			Map<String, Object> v = new LinkedHashMap<>();
			v.put("USE_CD", d[0]);
			v.put("GRP", d[1]);
			v.put("NM", d[2]);
			v.put("WHEN", d[3]);
			v.put("AUTO_TO", d[4]);
			v.put("ACC_SQ", u.get("ACC_SQ"));
			v.put("TO", d[4] == null ? resolve(str(u.get("TO_LIST"))) : null);
			Map<String, Object> a = accs.get(str(u.get("ACC_SQ")));
			String nm = str(u.get("FROM_NM")).isEmpty() && a != null ? str(a.get("FROM_NM")) : str(u.get("FROM_NM"));
			v.put("FROM_NM", nm.isEmpty() ? DEFAULT_FROM_NM : nm);
			if (a != null) a.put("USE_CNT", (Integer) a.get("USE_CNT") + 1);
			uses.add(v);
		}
		Map<String, Object> out = new HashMap<>();
		out.put("uses", uses);
		out.put("accounts", new ArrayList<>(accs.values()));
		out.put("histCnt", mapper.selectHist().size());
		return out;
	}

	public List<Map<String, Object>> users() {
		return mapper.selectUsers();
	}

	public List<Map<String, Object>> hist() {
		return mapper.selectHist();
	}

	private String toList(String use) {
		for (Map<String, Object> u : mapper.selectUses()) if (use.equals(u.get("USE_CD"))) return str(u.get("TO_LIST"));
		return "";
	}

	/** 저장된 받는 사람 → [{V: 저장값, ID, NM, EMAIL, MISSING}] (주소는 V=EMAIL, 계정은 지금 메일) */
	List<Map<String, Object>> resolve(String toList) {
		List<String> tokens = new ArrayList<>(), ids = new ArrayList<>();
		for (String t : str(toList).split("\\s*,\\s*")) {
			if (!t.isEmpty() && !tokens.contains(t)) {
				tokens.add(t);
				if (!t.contains("@")) ids.add(t);
			}
		}
		Map<String, Map<String, Object>> users = new HashMap<>();
		if (!ids.isEmpty()) for (Map<String, Object> u : mapper.selectUserMails(ids)) users.put(str(u.get("EMPLY_ID")), u);
		List<Map<String, Object>> out = new ArrayList<>();
		for (String t : tokens) {
			Map<String, Object> v = new HashMap<>();
			v.put("V", t);
			if (t.contains("@")) {
				v.put("EMAIL", t);
			} else {
				Map<String, Object> u = users.get(t);
				v.put("ID", t);
				v.put("NM", u == null ? t : u.get("EMPLY_NM"));
				v.put("EMAIL", u == null ? null : u.get("EMAIL"));
				v.put("MISSING", u == null ? "계정 없음" : u.get("EMAIL") == null ? "메일 없음" : null);
			}
			out.add(v);
		}
		return out;
	}

	/**
	 * 팝업 저장: 계정(ACC_SQ 가 NEW 면 새로 만든다)의 칸과, 그 메일의 보내는 계정·받는 사람.
	 * @return 저장된 ACC_SQ
	 */
	public Object save(Map<String, Object> p, String loginId) {
		String use = str(p.get("USE_CD"));
		String[] def = def(use);
		Object accSq = saveAccount(p, loginId);
		Map<String, Object> cur = null;
		for (Map<String, Object> u : mapper.selectUses()) if (use.equals(u.get("USE_CD"))) cur = u;
		require(cur != null, "메일을 찾지 못했습니다.");
		String to = def[4] == null ? cleanTo(str(p.get("TO_LIST"))) : null;
		if (def[4] == null) require(!to.isEmpty(), "받는 사람을 한 명 이상 넣어 주세요.");
		String name = str(p.get("FROM_NM")).trim();
		require(!name.isEmpty() && name.length() <= 100, "보내는 이름을 1~100자로 입력해 주세요.");
		List<String> changed = new ArrayList<>();
		if (!str(accSq).equals(str(cur.get("ACC_SQ")))) changed.add("보내는 계정 " + accName(cur.get("ACC_SQ")) + " → " + accName(accSq));
		if (!name.equals(str(cur.get("FROM_NM")))) changed.add("보내는 이름 " + (str(cur.get("FROM_NM")).isEmpty() ? "계정 값" : cur.get("FROM_NM")) + " → " + name);
		if (def[4] == null) {
			List<String> before = Arrays.asList(str(cur.get("TO_LIST")).split("\\s*,\\s*")), after = Arrays.asList(to.split(","));
			List<String> diff = new ArrayList<>();
			for (String t : after) if (!t.isEmpty() && !before.contains(t)) diff.add("+ " + t);
			for (String t : before) if (!t.isEmpty() && !after.contains(t)) diff.add("- " + t);
			if (!diff.isEmpty()) changed.add("받는 사람 " + String.join(", ", diff));
		}
		if (changed.isEmpty()) return accSq;
		Map<String, Object> q = new HashMap<>();
		q.put("USE_CD", use);
		q.put("ACC_SQ", accSq);
		q.put("FROM_NM", name);
		q.put("TO_LIST", to);
		q.put("EMPLY_ID", loginId);
		mapper.updateUse(q);
		hist(def[2], String.join(" · ", changed), loginId);
		return accSq;
	}

	/** 받는 사람만 바꾼다(급여관리 자료 메일 탭의 메일 설정). 화면에서 받는 사람을 정하는 메일만. 같으면 그대로 */
	public void saveTo(String use, String raw, String loginId) {
		String[] def = def(use);
		require(def[4] == null, "받는 사람을 정할 수 없는 메일입니다.");
		String to = cleanTo(str(raw)), before = toList(use);
		require(!to.isEmpty(), "받는 사람을 한 명 이상 넣어 주세요.");
		if (to.equals(before)) return;
		Map<String, Object> q = new HashMap<>();
		q.put("USE_CD", use);
		q.put("TO_LIST", to);
		q.put("EMPLY_ID", loginId);
		mapper.updateUseTo(q);
		hist(def[2], "받는 사람 " + (before.isEmpty() ? "없음" : before) + " → " + to, loginId);
	}

	/** 받는 사람 칸: 주소는 형식 확인, 계정 아이디는 있는지 확인. 1~10개 */
	String cleanTo(String raw) {
		List<String> out = new ArrayList<>(), ids = new ArrayList<>();
		for (String t : raw.split("[,;\\s]+")) {
			if (t.isEmpty() || out.contains(t)) continue;
			if (t.contains("@")) require(EMAIL.matcher(t).matches(), "받는 주소를 확인해 주세요: " + t);
			else ids.add(t);
			out.add(t);
		}
		require(out.size() <= 10, "받는 사람은 10명까지입니다.");
		if (!ids.isEmpty()) {
			List<Map<String, Object>> found = mapper.selectUserMails(ids);
			for (String id : ids) require(found.stream().anyMatch(u -> id.equals(u.get("EMPLY_ID")) && u.get("EMAIL") != null), "메일이 없는 계정입니다: " + id);
		}
		String joined = String.join(",", out);
		require(joined.length() <= 1000, "받는 사람이 너무 깁니다.");
		return joined;
	}

	private Object saveAccount(Map<String, Object> p, String loginId) {
		boolean isNew = "NEW".equals(str(p.get("ACC_SQ")));
		Map<String, Object> cur = null;
		if (!isNew) {
			for (Map<String, Object> a : mapper.selectAccounts()) if (str(a.get("ACC_SQ")).equals(str(p.get("ACC_SQ")))) cur = a;
			require(cur != null, "보내는 계정을 골라 주세요.");
		}
		// 보내는 이름은 메일마다 정한다(save). 계정 칸은 메일 값이 빌 때의 기본값으로만 남긴다
		String accNm = str(p.get("ACC_NM")).trim(), name = isNew || str(cur.get("FROM_NM")).isEmpty() ? DEFAULT_FROM_NM : str(cur.get("FROM_NM")), addr = str(p.get("FROM_ADDR")).trim(), reply = str(p.get("REPLY_TO")).trim(),
				bcc = str(p.get("BCC")).trim(), contact = str(p.get("CONTACT")).trim(), pw = str(p.get("APP_PW")).replaceAll("\\s", "");
		boolean first = !isNew && "1".equals(str(cur.get("ACC_SQ")));
		require(!accNm.isEmpty() && accNm.length() <= 50, "계정 이름을 1~50자로 입력해 주세요.");
		require(pw.isEmpty() || pw.matches("[A-Za-z]{16}"), "앱 비밀번호는 영문 16자리입니다(띄어쓰기는 빼도 됩니다). Google 계정 로그인 비밀번호가 아닙니다.");
		boolean hasPw = !pw.isEmpty() || (cur != null && !str(cur.get("APP_PW_ENC")).isEmpty());
		// 1번 계정은 앱 비밀번호 없이 서버 설정 파일 계정으로 보낼 수 있다(주소는 그 계정으로 고정)
		if (first && !hasPw) addr = "";
		else {
			require(EMAIL.matcher(addr).matches() && addr.length() <= 200, "보내는 Gmail 주소를 확인해 주세요.");
			require(hasPw, "앱 비밀번호를 입력해 주세요.");
		}
		require(reply.isEmpty() || EMAIL.matcher(reply).matches(), "답장 받을 주소를 확인해 주세요.");
		require(bcc.isEmpty() || EMAIL.matcher(bcc).matches(), "숨은 참조 주소를 확인해 주세요.");
		require(contact.length() <= 100, "담당자 연락처는 100자까지입니다.");
		for (Map<String, Object> a : mapper.selectAccounts()) {
			require(isNew ? !accNm.equals(a.get("ACC_NM")) : !accNm.equals(a.get("ACC_NM")) || str(a.get("ACC_SQ")).equals(str(cur.get("ACC_SQ"))), "같은 이름의 계정이 있습니다: " + accNm);
		}
		Map<String, Object> q = new HashMap<>();
		q.put("ACC_NM", accNm);
		q.put("FROM_NM", name);
		q.put("FROM_ADDR", addr);
		q.put("REPLY_TO", reply);
		q.put("BCC", bcc);
		q.put("CONTACT", contact);
		q.put("APP_PW_ENC", pw.isEmpty() ? null : RrnCipher.encrypt(pw));
		q.put("EMPLY_ID", loginId);
		if (isNew) {
			mapper.insertAccount(q);
			hist(accNm + " 계정", "새 계정 " + addr, loginId);
			return q.get("ACC_SQ");
		}
		List<String> changed = new ArrayList<>();
		if (!accNm.equals(str(cur.get("ACC_NM")))) changed.add("이름 " + cur.get("ACC_NM") + " → " + accNm);
		if (!addr.equals(str(cur.get("FROM_ADDR")))) changed.add("주소 " + (str(cur.get("FROM_ADDR")).isEmpty() ? "서버 설정" : cur.get("FROM_ADDR")) + " → " + (addr.isEmpty() ? "서버 설정" : addr));
		if (!pw.isEmpty()) changed.add("앱 비밀번호 변경");
		if (!reply.equals(str(cur.get("REPLY_TO"))) || !bcc.equals(str(cur.get("BCC"))) || !contact.equals(str(cur.get("CONTACT")))) changed.add("답장·숨은참조·연락처");
		if (changed.isEmpty()) return cur.get("ACC_SQ");
		q.put("ACC_SQ", cur.get("ACC_SQ"));
		q.put("RESET_VERIFIED", !pw.isEmpty() || !addr.equals(str(cur.get("FROM_ADDR")))); // 계정이 바뀌면 연결을 다시 확인해야 한다
		mapper.updateAccount(q);
		hist(accNm + " 계정", String.join(", ", changed), loginId);
		return cur.get("ACC_SQ");
	}

	// ── 각 화면의 ⚙ 보내는 메일 설정(plans/mail-conf-screen-spec.html). 화면 권한은 컨트롤러가 거른다 ──

	/** 보내는 계정을 고를 수 있는지: 슈퍼관리자는 모든 계정, 그 밖에는 본인 계정만 */
	static boolean canPick(boolean superUser, String accSq, String mineSq) {
		return superUser || (!mineSq.isEmpty() && mineSq.equals(accSq));
	}

	/** 본인 계정 = 보내는 주소가 로그인 계정의 회사 메일과 같은 계정. 없으면 null */
	private Map<String, Object> mine(String loginId) {
		String my = str(mapper.selectMyMail(loginId)).trim();
		if (my.isEmpty()) return null;
		for (Map<String, Object> a : mapper.selectAccounts()) if (my.equalsIgnoreCase(fromAddr(a).trim())) return a;
		return null;
	}

	private Map<String, Object> pickable(Map<String, Object> a) {
		Map<String, Object> v = new HashMap<>();
		for (String k : new String[] { "ACC_SQ", "ACC_NM", "REPLY_TO", "BCC", "CONTACT", "VERIFIED_YN" }) v.put(k, a.get(k));
		v.put("FROM_ADDR", fromAddr(a));
		return v;
	}

	/** 그 메일들의 지금 보내는 설정 + 고를 수 있는 계정 + 이 메일들의 설정 이력 */
	public Map<String, Object> senders(List<String> uses, String loginId, boolean superUser) {
		List<Map<String, Object>> list = new ArrayList<>();
		List<String> names = new ArrayList<>();
		for (String use : uses) {
			String[] d = def(use);
			Map<String, Object> v = accountInfo(use);
			v.keySet().removeIf(k -> k.startsWith("USE_"));
			v.put("USE_CD", d[0]);
			v.put("NM", d[2]);
			v.put("WHEN", d[3]);
			list.add(v);
			names.add(d[2]);
		}
		Map<String, Object> my = mine(loginId);
		List<Map<String, Object>> accs = new ArrayList<>();
		if (superUser) for (Map<String, Object> a : mapper.selectAccounts()) accs.add(pickable(a));
		else if (my != null) accs.add(pickable(my));
		List<Map<String, Object>> hist = new ArrayList<>();
		for (Map<String, Object> h : mapper.selectHist()) if (names.contains(str(h.get("TARGET")))) hist.add(h);
		Map<String, Object> out = new HashMap<>();
		out.put("uses", list);
		out.put("accounts", accs);
		out.put("mine", my == null ? null : my.get("ACC_SQ"));
		out.put("myMail", mapper.selectMyMail(loginId));
		out.put("superUser", superUser);
		out.put("hist", hist);
		return out;
	}

	/** 화면에서 저장: 그 메일의 계정·보내는 이름·답장·숨은 참조·연락처만. 받는 사람·앱 비밀번호는 시스템관리 › 메일 설정에서 */
	public void saveSender(Map<String, Object> p, String loginId, boolean superUser) {
		String use = str(p.get("USE_CD"));
		String[] def = def(use);
		String accSq = str(p.get("ACC_SQ"));
		Map<String, Object> acc = null;
		for (Map<String, Object> a : mapper.selectAccounts()) if (str(a.get("ACC_SQ")).equals(accSq)) acc = a;
		require(acc != null, "보내는 계정을 골라 주세요.");
		Map<String, Object> my = mine(loginId);
		require(canPick(superUser, accSq, my == null ? "" : str(my.get("ACC_SQ"))),
				my == null ? "내 회사 메일로 등록된 보내는 계정이 없어 바꿀 수 없습니다. 슈퍼관리자에게 등록을 요청해 주세요." : "본인 계정만 고를 수 있습니다.");
		String name = str(p.get("FROM_NM")).trim(), reply = str(p.get("REPLY_TO")).trim(), cc = ccList(str(p.get("CC"))), bcc = str(p.get("BCC")).trim(), contact = str(p.get("CONTACT")).trim();
		require(!name.isEmpty() && name.length() <= 100, "보내는 이름을 1~100자로 입력해 주세요.");
		require(reply.isEmpty() || EMAIL.matcher(reply).matches() && reply.length() <= 200, "답장 받을 주소를 확인해 주세요.");
		require(bcc.isEmpty() || EMAIL.matcher(bcc).matches() && bcc.length() <= 200, "숨은 참조 주소를 확인해 주세요.");
		require(contact.length() <= 100, "담당자 연락처는 100자까지입니다.");
		Map<String, Object> old = accountInfo(use);
		String[] now = { reply, cc, bcc, contact }, label = { "답장", "참조", "숨은 참조", "연락처" };
		List<String> changed = new ArrayList<>();
		if (!accSq.equals(str(old.get("ACC_SQ")))) changed.add("보내는 계정 " + old.get("ACC_NM") + " → " + acc.get("ACC_NM"));
		if (!name.equals(str(old.get("FROM_NM")))) changed.add("보내는 이름 " + or(old.get("FROM_NM")) + " → " + name);
		Map<String, Object> q = new HashMap<>();
		for (int i = 0; i < SENDER_KEYS.length; i++) {
			String k = SENDER_KEYS[i];
			if (!now[i].equals(str(old.get(k)))) changed.add(label[i] + " " + or(old.get(k)) + " → " + or(now[i]));
			q.put(k, now[i].equals(str(acc.get(k))) ? null : now[i]); // 계정 값과 같으면 계정을 따른다
		}
		if (changed.isEmpty()) return;
		q.put("USE_CD", use);
		q.put("ACC_SQ", acc.get("ACC_SQ"));
		q.put("FROM_NM", name);
		q.put("EMPLY_ID", loginId);
		mapper.updateUseSender(q);
		hist(def[2], "(화면) " + String.join(" · ", changed), loginId);
	}

	/** 참조 칸: 쉼표·띄어쓰기로 여러 주소, 형식 확인, 10개까지 → "a@x, b@y" */
	static String ccList(String raw) {
		List<String> out = new ArrayList<>();
		for (String t : raw.trim().split("[,;\\s]+")) {
			if (t.isEmpty() || out.contains(t)) continue;
			require(EMAIL.matcher(t).matches(), "참조 주소를 확인해 주세요: " + t);
			out.add(t);
		}
		require(out.size() <= 10, "참조는 10명까지입니다.");
		String joined = String.join(", ", out);
		require(joined.length() <= 1000, "참조가 너무 깁니다.");
		return joined;
	}

	private static String or(Object v) {
		return str(v).isEmpty() ? "없음" : str(v);
	}

	/** Gmail 에 로그인만 해 본다. 결과는 계정 연결 상태와 이력에 남기고, 실패면 이유를 오류로 돌려준다 */
	public void verify(Object accSq, String loginId) {
		Map<String, Object> a = null;
		for (Map<String, Object> x : mapper.selectAccounts()) if (str(x.get("ACC_SQ")).equals(str(accSq))) a = x;
		require(a != null, "계정을 찾지 못했습니다.");
		String error = null;
		try {
			JavaMailSender js = sender(a);
			JavaMailSenderImpl s = (JavaMailSenderImpl) js;
			Transport t = s.getSession().getTransport("smtp");
			try {
				t.connect(s.getHost(), s.getPort(), s.getUsername(), s.getPassword());
			} finally {
				t.close();
			}
		} catch (MessagingException | RuntimeException e) {
			error = reason(e);
		}
		Map<String, Object> q = new HashMap<>();
		q.put("ACC_SQ", a.get("ACC_SQ"));
		q.put("VERIFIED_YN", error == null ? "Y" : "N");
		q.put("VERIFY_MSG", error);
		mapper.updateVerified(q);
		hist(a.get("ACC_NM") + " 계정", error == null ? "연결 확인 성공" : "연결 확인 실패: " + error, loginId);
		require(error == null, error);
	}

	/** 전체 연결 확인. @return 실패한 계정 이름들 */
	public List<String> verifyAll(String loginId) {
		List<String> failed = new ArrayList<>();
		for (Map<String, Object> a : mapper.selectAccounts()) {
			try {
				verify(a.get("ACC_SQ"), loginId);
			} catch (IllegalArgumentException e) {
				failed.add(str(a.get("ACC_NM")));
			}
		}
		return failed;
	}

	/** 그 메일의 계정으로 내 계정 메일(없으면 보내는 주소 자신)에 시험 메일 1통. @return 받은 주소 */
	public String test(String use, String loginId) {
		String[] def = def(use);
		String mine = str(mapper.selectMyMail(loginId));
		try {
			Mail m = create(use, false);
			String to = EMAIL.matcher(mine).matches() ? mine : str(accountInfo(use).get("FROM_ADDR"));
			m.h.setTo(to);
			m.h.setSubject("[이에스티소프트] 메일 설정 시험 - " + def[2]);
			m.h.setText("메일 설정의 시험 메일입니다.\n\n메일: " + def[2] + "\n보내는 계정: " + accountInfo(use).get("ACC_NM") + " <" + accountInfo(use).get("FROM_ADDR") + ">\n\n이 메일이 왔으면 이 메일의 보내는 설정은 정상입니다.");
			send(m);
			hist(def[2], "시험 메일 → " + to, loginId);
			return to;
		} catch (IllegalArgumentException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalArgumentException(reason(e));
		}
	}

	private String accName(Object accSq) {
		for (Map<String, Object> a : mapper.selectAccounts()) if (str(a.get("ACC_SQ")).equals(str(accSq))) return str(a.get("ACC_NM"));
		return str(accSq);
	}

	private static String[] def(String use) {
		for (String[] d : USES) if (d[0].equals(use)) return d;
		throw new IllegalArgumentException("알 수 없는 메일입니다.");
	}

	private void hist(String target, String summary, String loginId) {
		Map<String, Object> q = new HashMap<>();
		q.put("TARGET", target.substring(0, Math.min(100, target.length())));
		q.put("SUMMARY", summary.substring(0, Math.min(500, summary.length())));
		q.put("EMPLY_ID", loginId);
		mapper.insertHist(q);
	}

	private static String str(Object v) {
		return Objects.toString(v, "");
	}

	private static void require(boolean ok, String message) {
		if (!ok) throw new IllegalArgumentException(message);
	}
}
