package com.eep.bo.hr.controller;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.ModelAndView;

import com.common.upload.Upload;
import com.eep.bo.batch.service.ResumeParser;
import com.eep.bo.hr.service.BoHrService;

@Controller
public class BoHrController {

	@Autowired
	private BoHrService BoHrService;

	/**
	 * 업무툴 - 면접·교육생 관리 Controller
	 * 권한은 /admin/** 인터셉터(관리자만 통과)가 맡는다. 쓰기는 POST 만 받는다
	 *
	 * **/

	@RequestMapping("/admin/hr/openInterviewList.do")
	public ModelAndView openInterviewList() {
		return new ModelAndView("bo/hr/interview_list");
	}

	@RequestMapping("/admin/hr/openTraineeList.do")
	public ModelAndView openTraineeList() {
		return new ModelAndView("bo/hr/trainee_list");
	}

	// 면접자 전체. 건수가 적어 연도·상태·검색은 화면에서 거른다
	@RequestMapping(value = "/admin/hr/interviewListData.do", method = RequestMethod.POST)
	public ModelAndView interviewListData() {
		ModelAndView mv = json("list", BoHrService.IntvList());
		mv.addObject("codes", BoHrService.CodeList());
		return mv;
	}

	@RequestMapping(value = "/admin/hr/saveInterviewData.do", method = RequestMethod.POST)
	public ModelAndView saveInterviewData(@RequestParam Map<String, Object> param, HttpSession session) {
		try {
			param.put("UPDT_EMPLY_ID", loginId(session));
			BoHrService.IntvSave(param);
			ModelAndView mv = json("result", "OK");
			mv.addObject("INTV_SQ", param.get("INTV_SQ")); // 새로 넣었으면 만든 번호(캘린더 이력서 올리기에 쓴다)
			return withNote(mv, param);
		} catch (IllegalArgumentException e) {
			return json("error", e.getMessage());
		}
	}

	// 캘린더에 끌어 놓은 이력서·프로필을 읽기만 한다. kind 는 서류 종류(RESUME·PROFILE·PORTFOLIO). 주소는 면접관리 권한 패턴(/admin/hr/*nterview*)에 맞춘다
	@RequestMapping(value = "/admin/hr/readInterviewResumeData.do", method = RequestMethod.POST)
	public ModelAndView readInterviewResumeData(@RequestParam("file") MultipartFile file) {
		try {
			Upload.check(file, "pdf", "docx");
			Map<String, Object> fields = BoHrService.ReadResume(file.getBytes(), file.getOriginalFilename());
			Object kind = fields.remove("KIND");
			ModelAndView mv = json("fields", fields);
			mv.addObject("kind", kind);
			if (!fields.containsKey("APLY_NM") && !fields.containsKey("PHONE")) { // 이름도 연락처도 못 찾으면 양식이 다른 것
				mv.addObject("unread", "이름·연락처를 읽지 못했습니다. 직접 입력해 주세요." + (com.eep.bo.feedback.FormReport.report("면접 서류(캘린더에 놓은 파일)", "이름·연락처", null) ? com.eep.bo.feedback.FormReport.NOTE : ""));
			}
			return mv;
		} catch (IllegalArgumentException e) {
			return json("error", e.getMessage());
		} catch (java.io.IOException e) {
			return json("error", "파일을 받지 못했습니다. 다시 끌어 놓아 주세요.");
		}
	}

	// 캘린더에 끌어 놓은 이력서를 저장한 면접자의 드라이브 날짜·이름 폴더에 올린다
	@RequestMapping(value = "/admin/hr/uploadInterviewResumeData.do", method = RequestMethod.POST)
	public ModelAndView uploadInterviewResumeData(@RequestParam("INTV_SQ") int intvSq, @RequestParam(value = "KIND", required = false) String kind, @RequestParam("file") MultipartFile file) {
		try {
			String k = docKind(kind);
			Upload u = "PROFILE".equals(k) ? Upload.of(file, "docx", "pdf") : Upload.of(file, "pdf"); // 프로필은 수행이력(SKILL INVENTORY 표)을 읽는 워드나 PDF
			BoHrService.IntvResumeSave(intvSq, k, u.name, u.data);
			return Upload.noted(json("result", "OK"), u);
		} catch (IllegalArgumentException e) {
			return json("error", e.getMessage());
		} catch (Exception e) {
			return json("error", "드라이브에 올리지 못했습니다. 잠시 뒤 상세 창에서 다시 시도하거나 시스템 관리자에게 알려 주세요.");
		}
	}

	// 상세 창 「이력서 보기」: 회사 드라이브에서 받아 새 탭에 PDF 로 보여 준다(드라이브 권한이 없는 관리자도 볼 수 있게)
	@RequestMapping(value = "/admin/hr/interviewResumeFile.do", method = RequestMethod.GET)
	public void interviewResumeFile(@RequestParam("INTV_SQ") int intvSq, @RequestParam(value = "KIND", required = false) String kind, javax.servlet.http.HttpServletResponse response) throws java.io.IOException {
		byte[] pdf;
		String fail = null;
		String k;
		try {
			k = docKind(kind);
		} catch (IllegalArgumentException e) {
			k = "RESUME";
		}
		boolean portfolio = "PORTFOLIO".equals(k), profile = "PROFILE".equals(k);
		try {
			pdf = BoHrService.IntvResumeFile(intvSq, k);
			if (pdf == null) fail = portfolio ? "포트폴리오를 찾지 못했습니다. 상세 창에서 다시 등록해 주세요." : profile ? "프로필을 찾지 못했습니다. 상세 창에서 다시 등록해 주세요." : "이력서를 찾지 못했습니다. 드라이브의 면접일자·이름 폴더에 PDF 가 있는지 확인해 주세요.";
		} catch (IllegalArgumentException e) {
			pdf = null;
			fail = e.getMessage();
		} catch (Exception e) {
			pdf = null;
			fail = "드라이브에서 파일을 받지 못했습니다. 잠시 뒤 다시 시도해 주세요.";
		}
		response.setHeader("X-Content-Type-Options", "nosniff");
		if (pdf == null) {
			response.setContentType("text/plain; charset=UTF-8");
			response.setStatus(HttpServletResponse.SC_NOT_FOUND);
			response.getWriter().write(fail);
			return;
		}
		if (profile && !ResumeParser.isPdf(pdf)) { // 워드는 브라우저가 못 보여 주므로 내려받기
			response.setContentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
			response.setHeader("Content-Disposition", "attachment; filename=\"profile.docx\"");
		} else {
			response.setContentType("application/pdf");
			response.setHeader("Content-Disposition", "inline; filename=\"" + (portfolio ? "portfolio" : profile ? "profile" : "resume") + ".pdf\"");
		}
		response.setContentLength(pdf.length);
		response.getOutputStream().write(pdf);
	}

	// 면접자 창 서류 탭(프로필 미리보기)·면접결과 1차 자동 작성에 쓰는 서류 글. 주소는 면접관리 권한 패턴(/admin/hr/*nterview*)에 맞춘다
	@RequestMapping(value = "/admin/hr/interviewDocTextData.do", method = RequestMethod.POST)
	public ModelAndView interviewDocTextData(@RequestParam("INTV_SQ") int intvSq, @RequestParam("KIND") String kind) {
		try {
			return json("result", BoHrService.IntvDocText(intvSq, docKind(kind)));
		} catch (IllegalArgumentException e) {
			return json("error", e.getMessage());
		} catch (Exception e) {
			return json("error", "드라이브에서 파일을 받지 못했습니다. 잠시 뒤 다시 시도해 주세요.");
		}
	}

	private static String docKind(String kind) {
		if (kind == null || kind.isEmpty()) return "RESUME";
		if (!Arrays.asList("RESUME", "PORTFOLIO", "PROFILE").contains(kind)) throw new IllegalArgumentException("알 수 없는 서류입니다.");
		return kind;
	}

	// 면접결과 기록(칩). 주소는 면접관리 권한 패턴(/admin/hr/*nterview*)에 맞춘다
	@RequestMapping(value = "/admin/hr/saveInterviewNoteData.do", method = RequestMethod.POST)
	public ModelAndView saveInterviewNoteData(@RequestParam("INTV_SQ") int intvSq, @RequestParam(value = "INTV_NOTE", required = false) String note,
			@RequestParam(value = "PREV", required = false) String prev, HttpSession session) {
		try {
			BoHrService.IntvNoteSave(intvSq, note, prev, loginId(session));
			return json("result", "OK");
		} catch (IllegalArgumentException e) {
			return json("error", e.getMessage());
		}
	}

	// 면접결과 칩 예시 추가·빼기. 돌려준 코드 전체로 화면이 칩을 다시 그린다
	@RequestMapping(value = "/admin/hr/interviewCodeData.do", method = RequestMethod.POST)
	public ModelAndView interviewCodeData(@RequestParam("KIND") String kind, @RequestParam("ACT") String act, @RequestParam("NM") String nm) {
		try {
			return json("result", BoHrService.IntvCodeSave(kind, act, nm));
		} catch (IllegalArgumentException e) {
			return json("error", e.getMessage());
		}
	}

	@RequestMapping(value = "/admin/hr/deleteInterviewData.do", method = RequestMethod.POST)
	public ModelAndView deleteInterviewData(@RequestParam Map<String, Object> param) {
		BoHrService.IntvDelete(param);
		return withNote(json("result", "OK"), param);
	}

	@RequestMapping(value = "/admin/hr/traineeFromInterviewData.do", method = RequestMethod.POST)
	public ModelAndView traineeFromInterviewData(@RequestParam Map<String, Object> param, HttpSession session) {
		param.put("UPDT_EMPLY_ID", loginId(session));
		if (!BoHrService.TraineeFromIntv(param)) {
			return json("error", "이미 교육생·대기자로 등록됐거나 경력직인 면접자입니다. 경력직은 교육생으로 등록하지 않습니다.");
		}
		return withNote(json("result", "OK"), param);
	}

	// 면접자 → 직원관리 대기자(소속 경력직·신입). 같은 이름 대기자가 있으면 sameWait 목록을 돌려준다. 주소는 면접관리 권한 패턴(/admin/hr/*nterview*)에 맞춘다
	@RequestMapping(value = "/admin/hr/waitFromInterviewData.do", method = RequestMethod.POST)
	public ModelAndView waitFromInterviewData(@RequestParam Map<String, Object> param, HttpSession session) {
		param.put("UPDT_EMPLY_ID", loginId(session));
		try {
			if (!BoHrService.WaitFromIntv(param)) return json("error", "이미 대기자나 교육생으로 등록된 면접자입니다.");
			return withNote(json("result", "OK"), param);
		} catch (BoHrService.SameWait e) {
			return json("sameWait", e.rows);
		} catch (IllegalArgumentException e) {
			return json("error", e.getMessage());
		}
	}

	@RequestMapping(value = "/admin/hr/traineeListData.do", method = RequestMethod.POST)
	public ModelAndView traineeListData() {
		ModelAndView mv = json("list", BoHrService.TraineeList());
		mv.addObject("codes", BoHrService.CodeList());
		return mv;
	}

	@RequestMapping(value = "/admin/hr/saveTraineeData.do", method = RequestMethod.POST)
	public ModelAndView saveTraineeData(@RequestParam Map<String, Object> param, HttpSession session) {
		try {
			param.put("UPDT_EMPLY_ID", loginId(session));
			BoHrService.TraineeSave(param);
			return withNote(json("result", "OK"), param);
		} catch (BoHrService.AskWait e) {
			return json("askWait", true);
		} catch (BoHrService.NeedReturn e) {
			return json("needReturn", e.rents);
		} catch (IllegalArgumentException e) {
			return json("error", e.getMessage());
		}
	}

	@RequestMapping(value = "/admin/hr/saveTraineeFieldData.do", method = RequestMethod.POST)
	public ModelAndView saveTraineeFieldData(@RequestParam Map<String, Object> param, HttpSession session) {
		try {
			param.put("UPDT_EMPLY_ID", loginId(session));
			BoHrService.TraineeFieldSave(param);
			return withNote(json("result", "OK"), param);
		} catch (BoHrService.AskWait e) {
			return json("askWait", true);
		} catch (BoHrService.NeedReturn e) {
			return json("needReturn", e.rents);
		} catch (IllegalArgumentException e) {
			return json("error", e.getMessage());
		}
	}

	@RequestMapping(value = "/admin/hr/saveInterviewFieldData.do", method = RequestMethod.POST)
	public ModelAndView saveInterviewFieldData(@RequestParam Map<String, Object> param, HttpSession session) {
		try {
			param.put("UPDT_EMPLY_ID", loginId(session));
			BoHrService.IntvFieldSave(param);
			return withNote(json("result", "OK"), param); // 면접일을 바꾸면 드라이브 이력서 폴더를 옮긴 안내
		} catch (IllegalArgumentException e) {
			return json("error", e.getMessage());
		}
	}

	@RequestMapping(value = "/admin/hr/saveTraineeSkillData.do", method = RequestMethod.POST)
	public ModelAndView saveTraineeSkillData(@RequestParam Map<String, Object> param, HttpSession session) {
		try {
			param.put("UPDT_EMPLY_ID", loginId(session));
			BoHrService.TraineeSkillSave(param);
			return json("result", "OK");
		} catch (IllegalArgumentException e) {
			return json("error", e.getMessage());
		}
	}

	@RequestMapping(value = "/admin/hr/deleteTraineeData.do", method = RequestMethod.POST)
	public ModelAndView deleteTraineeData(@RequestParam Map<String, Object> param, HttpSession session) {
		try {
			param.put("UPDT_EMPLY_ID", loginId(session));
			BoHrService.TraineeDelete(param);
			return json("result", "OK");
		} catch (BoHrService.NeedReturn e) {
			return json("needReturn", e.rents);
		}
	}

	@SuppressWarnings("unchecked")
	private static String loginId(HttpSession session) {
		Map<String, Object> info = (Map<String, Object>) session.getAttribute("loginInfo");
		List<Map<String, Object>> list = (List<Map<String, Object>>) info.get("loginInfo");
		return (String) list.get(0).get("emplyId");
	}

	private static ModelAndView json(String key, Object value) {
		ModelAndView mv = new ModelAndView("jsonView");
		mv.addObject(key, value);
		return mv;
	}

	/** 드라이브 폴더 처리 안내(서비스가 param 의 DRIVE_NOTE 에 남긴 것). 화면은 hrPost 가 알림으로 보인다 */
	private static ModelAndView withNote(ModelAndView mv, Map<String, Object> param) {
		if (param.get("DRIVE_NOTE") != null) mv.addObject("driveNote", param.get("DRIVE_NOTE"));
		if (param.get("WAIT_STAFF_SQ") != null) mv.addObject("waitStaffSq", param.get("WAIT_STAFF_SQ")); // 교육종료로 대기자가 된 직원 카드
		return mv;
	}
}
