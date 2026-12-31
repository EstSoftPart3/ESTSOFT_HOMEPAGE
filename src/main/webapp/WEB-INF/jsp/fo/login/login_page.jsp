<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8">
  <meta http-equiv="X-UA-Compatible" content="IE=edge">
  <title>주식회사 이에스티소프트</title>
  <!-- Tell the browser to be responsive to screen width -->
  <meta name="viewport" content="width=device-width, initial-scale=1">
    <link rel="shortcut icon" href="/resources/img/favicon.ico">
  <link rel="icon" href="/resources/img/favicon.ico">

  <!-- Font Awesome -->
  <link rel="stylesheet" href="/resources/bo/plugins/fontawesome-free/css/all.min.css">
  <!-- Ionicons -->
  <link rel="stylesheet" href="https://code.ionicframework.com/ionicons/2.0.1/css/ionicons.min.css">
  <!-- icheck bootstrap -->
  <link rel="stylesheet" href="/resources/bo/plugins/icheck-bootstrap/icheck-bootstrap.min.css">
  <!-- Theme style -->
  <link rel="stylesheet" href="/resources/bo/dist/css/adminlte.min.css">
  <!-- Google Font: Source Sans Pro -->
  <link href="https://fonts.googleapis.com/css?family=Source+Sans+Pro:300,400,400i,700" rel="stylesheet">
  <link rel="stylesheet" href="https://cdn.jsdelivr.net/gh/orioncactus/pretendard@v1.3.9/dist/web/variable/pretendardvariable-dynamic-subset.min.css">
  <style>
    body, button, input { font-family: "Pretendard Variable", Pretendard, "Malgun Gothic", sans-serif; }
    .login-box .card { border: 0; border-radius: 14px; box-shadow: 0 8px 30px rgba(0,0,0,.08); }
    .login-logo b { font-weight: 700; color: #111; letter-spacing: -.3px; }
    .login-box .input-group .form-control { height: 42px; }
    .login-box .input-group-text { background: #fff; color: #8a949c; }
    .login-box .btn-primary { background: #0b6e8a; border-color: #0b6e8a; border-radius: 8px; height: 44px; font-weight: 700; margin-top: 10px; }
    .login-box .btn-primary:hover { background: #095a71; border-color: #095a71; }
    .login-type { border-radius: 8px !important; }
    .icheck-primary > input:first-child:checked + label::before { background-color: #0b6e8a !important; border-color: #0b6e8a !important; }
    .join-line { border-top:1px solid #dde4ea; margin:14px 0 0; padding-top:12px; text-align:center; font-size:14px; color:#5a6670; }
    .join-line a { color:#0b6e8a; font-weight:600; text-decoration:underline; text-underline-offset:2px; }
    .login-type { display:flex; border:1px solid #ced4da; border-radius:4px; overflow:hidden; margin-bottom:16px; }
    .login-type label { flex:1; margin:0; cursor:pointer; font-weight:400; }
    .login-type input { position:absolute; opacity:0; }
    .login-type span { display:block; padding:7px 0; text-align:center; font-size:14px; color:#5a6670; }
    .login-type input:checked + span { background:#0b6e8a; color:#fff; font-weight:600; }
    .login-type input:focus-visible + span { outline:2px solid #16d5ff; outline-offset:-2px; }
  </style>
</head>
<body class="hold-transition login-page">
<div class="login-box">
  <div class="login-logo">
  	<a href="/eep/mainPage.do" style="font-size: 20px;">
  		<img alt="" src="/resources/img/logo.png" style="width:100px; height:100px;"><br>
  		<b>주식회사&nbsp;이에스티소프트 직원 로그인</b>
    </a>
  </div>
  <!-- /.login-logo -->
  <div class="card">
    <div class="card-body login-card-body">
      <p class="login-box-msg"></p>

      <div class="login-type" role="radiogroup" aria-label="로그인 구분">
        <label><input type="radio" name="loginType" value="staff" ${param.type == 'admin' ? '' : 'checked'}><span>일반 직원</span></label>
        <label><input type="radio" name="loginType" value="admin" ${param.type == 'admin' ? 'checked' : ''}><span>관리자</span></label>
      </div>
      <form action="#" method="post" novalidate onsubmit="memberLogin(); return false;"><%-- novalidate: 아이디는 메일의 @ 앞부분이라 type=email 검사에 걸린다 --%>
        <div class="input-group mb-3">
          <input type="email" class="form-control" id="emplyId"  placeholder="아이디" aria-label="아이디" autocomplete="username" value="<c:out value='${savedId}'/>">
          <div class="input-group-append">
            <div class="input-group-text">
              <span class="fas fa-user"></span>
            </div>
          </div>
        </div>
        <div class="input-group mb-3">
          <input type="password" class="form-control" id="emplyPw" placeholder="비밀번호" aria-label="비밀번호" autocomplete="current-password">
          <div class="input-group-append">
            <div class="input-group-text">
              <span class="fas fa-lock"></span>
            </div>
          </div>
        </div>
        <div class="row">
          <div class="col-12 d-flex" style="gap: 16px;">
            <div class="icheck-primary">
              <input type="checkbox" id="saveId" ${empty savedId ? '' : 'checked'}>
              <label for="saveId" style="font-weight:normal; font-size:14px;">아이디 저장</label>
            </div>
            <div class="icheck-primary">
              <input type="checkbox" id="autoLogin" ${savedAutoCheck ? 'checked' : ''}>
              <label for="autoLogin" style="font-weight:normal; font-size:14px;">자동로그인 (7일)</label>
            </div>
          </div>
          <!-- /.col -->
          <div class="col-12">
            <button type="submit" class="btn btn-primary btn-block">로그인</button>
          </div>
          <!-- /.col -->
        </div>
      </form>

      <p class="join-line">직원이시면 <a href="/eep/signup/page.do">여기서 가입 신청</a>하세요.</p>

      <!-- /.social-auth-links -->

    </div>
    <!-- /.login-card-body -->
  </div>
</div>
<!-- /.login-box -->

<!-- jQuery -->
<script src="/resources/bo/plugins/jquery/jquery.min.js"></script>
<!-- Bootstrap 4 -->
<script src="/resources/bo/plugins/bootstrap/js/bootstrap.bundle.min.js"></script>
<!-- AdminLTE App -->
<script src="/resources/bo/dist/js/adminlte.min.js"></script>

 <script>

  var loggingIn = false;
  function memberLogin() {
	 if (loggingIn || $('.bootbox').length) return; // 처리 중이거나 안내 창이 떠 있으면 Enter 를 또 눌러도 다시 보내지 않는다
	 var emplyId = $("#emplyId").val();
	 var emplyPw = $("#emplyPw").val();

	 if(isEmpty(emplyId)) {
	  	bootbox.alert({
			message: "아이디를 입력해 주세요.",
			locale: 'kr',
			callback: function() {
				$("#emplyId").focus();
			} });
		return;
	 }

	 if(isEmpty(emplyPw)) {
		 bootbox.alert({
			message: "비밀번호를 입력해 주세요.",
			locale: 'kr',
			callback: function() {
				$("#emplyPw").focus();
			} });
		return;
	 }


	 loggingIn = true;
	 $.ajax({
         type: "post",
         complete: function() { loggingIn = false; },
         // 관리자는 관리자 로그인 처리(관리자 계정만 통과)를 그대로 쓴다
         url: isAdmin() ? "/admin/login/loginData.do" : "/eep/login/loginData.do",
         data: {
        	 emplyId : emplyId,
        	 emplyPw : emplyPw,
        	 saveId : $("#saveId").is(":checked") ? "Y" : "N",
        	 autoLogin : $("#autoLogin").is(":checked") ? "Y" : "N"
          },
         success: function(data) {

        	 console.log(data);
      	   	 var loginInfo = data.result.loginInfo;

      	 	if(loginInfo.length == 1 && loginInfo[0].pwInitYn == 'R') {

      	 		// 본인 가입 계정은 변경을 권고만 한다. 관리자 발급 계정(Y)은 인터셉터가 변경을 강제한다
      	 		bootbox.dialog({
      				title: "비밀번호를 변경해 주세요",
      				message: "아직 초기 비밀번호를 사용 중입니다. 계정 보호를 위해 변경을 권고합니다.",
      				closeButton: false,
      				onEscape: goAfterLogin, // 바깥 클릭·Esc 는 '다음에 하기'와 같다
      				buttons: {
      					later: { label: "다음에 하기", className: "btn-default", callback: goAfterLogin },
      					change: { label: "변경하러 가기", className: "btn-primary", callback: function() { location.href = '/eep/account/changePassword.do'; } }
      				} });

      	 	} else if(loginInfo.length == 1) {

      	 		bootbox.alert({
      				message: isAdmin() ? "로그인 성공했습니다. 관리자 화면으로 이동합니다." : "로그인 성공했습니다. 메인 페이지로 되돌아갑니다.",
      				locale: 'kr',
      				callback: goAfterLogin });

      	 	} else if (data.staffOnly) {
      	 		// 비밀번호는 맞지만 아직 관리자 권한이 없는 직원 계정: 일반 직원 탭으로 바꿔 둔다
      	 		bootbox.alert({
      				message: "아직 관리자 권한이 없는 계정입니다.<br>「일반 직원」으로 로그인해 주세요.<br>관리자 화면이 필요하면 관리자에게 권한 발급을 문의해 주세요.",
      				locale: 'kr',
      				callback: function() {
      					$('input[name="loginType"][value="staff"]').prop('checked', true).trigger('change');
      					$("#emplyPw").val('').focus();
      				} });
      	 	} else {
      	 		bootbox.alert({
      				message: isAdmin() ? "관리자 계정이 아니거나 아이디·비밀번호가 올바르지 않습니다." : "아이디 또는 비밀번호가 올바르지 않습니다.",
      				locale: 'kr',
      				callback: function() {
      					location.href = '/eep/login/loginPage.do';
      				} });
      	 	}



         },
         error: function(error) {
      	   var errorJson = JSON.stringify(error);
             console.log(errorJson);
         }
	})

  }

  // 장비 확인이나 증서 서명이 남아 있으면 내 장비로 보낸다. 조회가 실패해도 로그인은 막지 않는다
  function isAdmin() {
	  return $('input[name="loginType"]:checked').val() === 'admin';
  }

  function goAfterLogin() {
	  if (isAdmin()) { location.href = '/admin/home.do'; return; }
	  $.post('/eep/equipment/pendingData.do', function(res) {
		  location.href = res.count > 0 ? '/eep/equipment/myEquipment.do' : '/eep/mainPage.do';
	  }).fail(function() { location.href = '/eep/mainPage.do'; });
  }

//Input Box Null Check
  function isEmpty(str){

      if(typeof str == "undefined" || str == null || str == "")
          return true;
      else
          return false ;
  }

 </script>

<script src="/resources/bo/plugins/bootbox/bootbox.all.min.js"></script>
<script src="/resources/bo/plugins/bootbox/bootbox.locales.js"></script>
<script src="/resources/common/bootbox-close.js?v=20261221tab"></script>
<script>
var EG = { title: '로그인', tail: false, modals: {}, page: [
	['.login-type', '직원 / 관리자 고르기', '홈페이지(내 장비 등)를 쓰려면 일반 직원,\n관리자 화면으로 가려면 관리자를 골라요. 관리자 권한이 있는 계정만 관리자로 들어가요.'],
	['#emplyId', '아이디', '회사 메일(@gmail.com)의 @ 앞부분이 아이디예요.\n예: hong.gd@gmail.com 이면 hong.gd'],
	['#emplyPw', '비밀번호', '처음엔 가입하거나 발급받을 때 받은 초기 비밀번호를 넣어요.\n로그인 후 바꾸라는 안내가 나오면 바꿔 주세요.\n다 넣고 Enter 를 눌러도 로그인돼요.'],
	['label[for="saveId"]', '아이디 저장', '체크하면 다음에 들어올 때 아이디가 미리 채워져 있어요.'],
	['label[for="autoLogin"]', '자동로그인 (7일)', '체크하면 7일 동안 로그인이 유지돼요.\n여러 사람이 같이 쓰는 PC 에서는 체크하지 마세요.'],
	['.login-card-body .btn-primary', '로그인', '누르면 들어가요. 아이디나 비밀번호가 틀리면 다시 이 화면으로 와요.'],
	['.join-line a', '처음이면 가입 신청', '아직 계정이 없는 직원은 여기서 직접 가입해요.\n이름·입사일 등으로 본인 확인 후 회사 메일 인증만 하면 바로 계정이 생겨요.']
] };
</script>
<%@ include file="/WEB-INF/jsp/bo/boinclude/include_guide_core.jspf"%>
</body>
</html>
