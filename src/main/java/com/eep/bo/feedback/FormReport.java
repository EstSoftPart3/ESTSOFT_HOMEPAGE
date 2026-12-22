package com.eep.bo.feedback;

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
			r.save(doc, content(doc, why, url), url);
			return true;
		} catch (RuntimeException e) {
			log.warn("새 양식 피드백 등록 실패: {}", e.getClass().getSimpleName());
			return false;
		}
	}

	static String content(String doc, String why, String url) {
		return "[자동 등록] " + doc + " — 새로운 양식을 적용해야 합니다.\n- 못 읽은 것: " + why + "\n- 파일: "
				+ (url == null ? "올린 사람에게 받아야 합니다." : url + " 에서 볼 수 있습니다.");
	}

	/** 같은 내용이 아직 반영되지 않고 남아 있으면(보류·반려 포함) 또 넣지 않는다 */
	private synchronized void save(String doc, String content, String url) {
		String user = GoogleLinkService.currentUser();
		tx.execute(st -> jdbc.update("INSERT INTO TB_EEP_FEEDBACK_M (SCREEN_NM, SCREEN_URL, KIND_CD, CONTENT, EMPLY_ID) SELECT ?, ?, 'NEW', ?, ? FROM DUAL"
				+ " WHERE NOT EXISTS (SELECT 1 FROM TB_EEP_FEEDBACK_M F WHERE F.CONTENT = ? AND F.STATUS_CD <> 'DONE')", doc, url, content, user == null ? "BATCH" : user, content));
	}
}
