package com.eep.bo.feedback;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.eep.bo.my.GoogleLinkService;

/**
 * 올린 문서의 양식이 달라 자동입력을 못 하면 피드백에 「새 양식 적용 필요」 를 자동으로 등록한다. 문서를 읽는 기능은 모두 이것을 쓴다.
 * 못 읽어서 멈추는 곳은 throw FormReport.unread(...), 일부만 못 읽고 계속하는 곳은 report(...) 뒤 화면에 표시한다.
 * 피드백은 모든 관리자가 보므로 이름·파일 이름·문서 내용은 넣지 않는다. 파일이 깨졌거나 암호가 걸린 것은 양식 문제가 아니라 등록하지 않는다
 */
@Service
public class FormReport {

	public static final String NOTE = " 새 양식이면 읽을 수 있게 피드백에 자동으로 등록했습니다.";
	private static final Logger log = LoggerFactory.getLogger(FormReport.class);
	private static volatile FormReport me; // 문서를 읽는 코드가 대부분 static 이라 여기로 부른다. 검사(main)에서는 비어 있어 등록하지 않는다

	private JdbcTemplate jdbc;
	private TransactionTemplate tx;

	@Autowired
	public void setDataSource(@Qualifier("dataSource") DataSource ds) {
		jdbc = new JdbcTemplate(ds);
		tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
		tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW); // 부른 쪽이 되돌려져도 남긴다
		me = this;
	}

	/** 등록하고, 화면에 보일 예외를 돌려준다. why 는 사용자에게 보이는 안내 글 */
	public static IllegalArgumentException unread(String doc, String why) {
		return new IllegalArgumentException(why + (report(doc, why, null) ? NOTE : ""));
	}

	/**
	 * @param doc 문서 종류(예: 면접 이력서) @param why 못 읽은 것 @param url 파일을 다시 볼 수 있는 화면 주소(없으면 null)
	 * @return 등록했거나 같은 것이 이미 있으면 true. 실패해도 원래 하던 일은 막지 않는다
	 */
	public static boolean report(String doc, String why, String url) {
		FormReport r = me;
		if (r == null) return false;
		try {
			r.save(doc, head(doc, why), url);
			return true;
		} catch (RuntimeException e) {
			log.warn("새 양식 피드백 등록 실패: {}", e.getClass().getSimpleName());
			return false;
		}
	}

	static String head(String doc, String why) {
		return "[자동 등록] " + doc + " — 새로운 양식을 적용해야 합니다.\n- 못 읽은 것: " + why + "\n- 파일: ";
	}

	/** old 는 같은 이유로 남아 있는 피드백 글(없으면 null). 새로 저장할 글을 돌려주고, 바꿀 것이 없으면 null */
	static String merge(String old, String head, String url) {
		if (old == null) return head + (url == null ? "올린 사람에게 받아야 합니다." : "\n" + url);
		return url == null || Pattern.compile(Pattern.quote(url) + "(?!\\d)").matcher(old).find() ? null : old + "\n" + url;
	}

	/** 이유마다 1건. 같은 이유의 글이 아직 반영되지 않고 남아 있으면(보류·반려 포함) 새로 넣지 않고 파일 주소만 이어 붙인다 */
	private synchronized void save(String doc, String head, String url) {
		String user = GoogleLinkService.currentUser();
		tx.execute(st -> {
			List<Map<String, Object>> l = jdbc.queryForList("SELECT FB_SQ, CONTENT FROM TB_EEP_FEEDBACK_M WHERE LEFT(CONTENT, CHAR_LENGTH(?)) = ? AND STATUS_CD <> 'DONE' ORDER BY FB_SQ DESC LIMIT 1", head, head);
			String content = merge(l.isEmpty() ? null : (String) l.get(0).get("CONTENT"), head, url);
			if (content == null) return 0;
			if (!l.isEmpty()) return jdbc.update("UPDATE TB_EEP_FEEDBACK_M SET CONTENT = ? WHERE FB_SQ = ?", content, l.get(0).get("FB_SQ"));
			return jdbc.update("INSERT INTO TB_EEP_FEEDBACK_M (SCREEN_NM, SCREEN_URL, KIND_CD, CONTENT, EMPLY_ID) VALUES (?, ?, 'NEW', ?, ?)", doc, url, content, user == null ? "BATCH" : user);
		});
	}
}
