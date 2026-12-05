package com.uniwork.controller;

import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.service.PasswordResetService;
import com.uniwork.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit Test cho AuthController (Phân hệ Xác thực & Phân quyền)
 * 
 * @author Cao Trần Duy Minh - PC11166 (Trưởng nhóm / Lead Backend)
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Test cho AuthController (Phụ trách: Cao Trần Duy Minh - PC11166)")
class AuthControllerTest {

    @Mock
    private UserService userService;

    @Mock
    private PasswordResetService passwordResetService;

    @InjectMocks
    private AuthController authController;

    private User studentUser;
    private User employerUser;

    @BeforeEach
    void setUp() {
        studentUser = User.builder()
                .id(1L)
                .username("sinhvien_cantho")
                .password("123456")
                .fullName("Nguyễn Văn Sinh Viên")
                .email("sinhvien@fpt.edu.vn")
                .role(Role.STUDENT)
                .active(true)
                .build();

        employerUser = User.builder()
                .id(2L)
                .username("highlandscantho")
                .password("123456")
                .fullName("Highlands Ninh Kiều")
                .email("ninhkieu@highlandscoffee.com.vn")
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("Kiểm tra mở trang đăng nhập thành công")
    void should_ReturnLoginPage() {
        Model model = new ConcurrentModel();
        String view = authController.loginPage(null, null, model);
        assertEquals("login", view);
    }

    @Test
    @DisplayName("Kiểm tra mở trang đăng nhập kèm thông báo đã đăng ký hoặc đăng xuất")
    void should_SetAttributes_When_RegisteredOrLogoutParamProvided() {
        Model model1 = new ConcurrentModel();
        authController.loginPage("true", null, model1);
        assertTrue(model1.containsAttribute("success"));

        Model model2 = new ConcurrentModel();
        authController.loginPage(null, "true", model2);
        assertTrue(model2.containsAttribute("info"));
    }

    @Test
    @DisplayName("Kiểm tra đăng nhập thành công vai trò Sinh viên -> chuyển hướng thẳng sang Sàn việc làm (/jobs)")
    void should_RedirectToJobs_When_StudentLogsIn() {
        MockHttpSession session = new MockHttpSession();
        Model model = new ConcurrentModel();

        when(userService.authenticate("sinhvien_cantho", "123456")).thenReturn(true);
        when(userService.findByUsernameOrEmail("sinhvien_cantho")).thenReturn(Optional.of(studentUser));

        String view = authController.processLogin("sinhvien_cantho", "123456", session, model);

        assertEquals("redirect:/jobs", view);
        assertEquals(studentUser, session.getAttribute("currentUser"));
        assertEquals("STUDENT", session.getAttribute("userRole"));
    }

    @Test
    @DisplayName("Kiểm tra đăng nhập thành công vai trò Company Admin -> chuyển hướng sang Trang Tổng Quan (Dashboard)")
    void should_RedirectToEmployerPortal_When_EmployerLogsIn() {
        MockHttpSession session = new MockHttpSession();
        Model model = new ConcurrentModel();

        when(userService.authenticate("highlandscantho", "123456")).thenReturn(true);
        when(userService.findByUsernameOrEmail("highlandscantho")).thenReturn(Optional.of(employerUser));

        String view = authController.processLogin("highlandscantho", "123456", session, model);

        assertEquals("redirect:/employer/dashboard", view);
        assertEquals(employerUser, session.getAttribute("currentUser"));
        assertEquals("COMPANY_ADMIN", session.getAttribute("userRole"));
    }

    @Test
    @DisplayName("Kiểm tra đăng nhập với URL lưu sẵn từ interceptor -> chuyển hướng đến URL đã lưu")
    void should_RedirectToSavedUrl_When_RedirectAfterLoginPresent() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("redirectAfterLogin", "/employer/jobs/create");
        Model model = new ConcurrentModel();

        when(userService.authenticate("highlandscantho", "123456")).thenReturn(true);
        when(userService.findByUsernameOrEmail("highlandscantho")).thenReturn(Optional.of(employerUser));

        String view = authController.processLogin("highlandscantho", "123456", session, model);

        assertEquals("redirect:/employer/jobs/create", view);
        assertNull(session.getAttribute("redirectAfterLogin"));
    }

    @Test
    @DisplayName("Kiểm tra đăng nhập thất bại khi thông tin không chính xác")
    void should_ReturnLoginWithError_When_AuthenticationFails() {
        MockHttpSession session = new MockHttpSession();
        Model model = new ConcurrentModel();

        when(userService.authenticate("sai_user", "123456")).thenReturn(false);

        String view = authController.processLogin("sai_user", "123456", session, model);

        assertEquals("login", view);
        assertTrue(model.containsAttribute("error"));
        assertNull(session.getAttribute("currentUser"));
    }

    @Test
    @DisplayName("Kiểm tra đăng ký tài khoản ở /register luôn gán vai trò Sinh viên (STUDENT)")
    void should_RegisterStudent_Success() {
        Model model = new ConcurrentModel();

        when(userService.registerUser(any(User.class))).thenReturn(studentUser);

        String view = authController.processRegister(
                "Nguyễn Văn Sinh Viên", "sinhvien_cantho", "sinhvien@fpt.edu.vn",
                "0939123456", "123456", "123456", model);

        assertEquals("redirect:/login?registered=true", view);
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userService, times(1)).registerUser(userCaptor.capture());
        assertEquals(Role.STUDENT, userCaptor.getValue().getRole());
    }

    @Test
    @DisplayName("Kiểm tra đăng ký thất bại khi mật khẩu xác nhận không trùng khớp")
    void should_FailRegister_When_PasswordMismatch() {
        Model model = new ConcurrentModel();

        String view = authController.processRegister(
                "Tên", "username", "email@fpt.edu.vn",
                "0939123456", "123456", "654321", model);

        assertEquals("register", view);
        assertTrue(model.containsAttribute("error"));
        verify(userService, never()).registerUser(any());
    }

    @Test
    @DisplayName("Kiểm tra đăng ký thất bại khi mật khẩu quá ngắn (<6 ký tự)")
    void should_FailRegister_When_PasswordTooShort() {
        Model model = new ConcurrentModel();

        String view = authController.processRegister(
                "Tên", "username", "email@fpt.edu.vn",
                "0939123456", "123", "123", model);

        assertEquals("register", view);
        assertTrue(model.containsAttribute("error"));
        verify(userService, never()).registerUser(any());
    }

    @Test
    @DisplayName("Kiểm tra đăng xuất -> hủy phiên làm việc và chuyển về trang login")
    void should_InvalidateSessionAndRedirectToLogin_When_Logout() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("currentUser", studentUser);

        String view = authController.processLogout(session);

        assertEquals("redirect:/login?logout=true", view);
        assertTrue(session.isInvalid());
    }

    @Test
    @DisplayName("Kiểm tra mở trang từ chối truy cập (/access-denied)")
    void should_ReturnAccessDeniedPage() {
        assertEquals("access-denied", authController.accessDenied());
    }

    @Test
    @DisplayName("Kiểm tra tài khoản bị khóa đăng nhập đúng mật khẩu phải báo thông báo bị khóa")
    void should_ShowLockedMessage_When_LockedUserLogsInWithCorrectPassword() {
        User lockedUser = User.builder()
                .id(3L)
                .username("locked_user")
                .password("123456")
                .role(Role.STUDENT)
                .active(false)
                .build();
        MockHttpSession session = new MockHttpSession();
        Model model = new ConcurrentModel();

        when(userService.authenticate("locked_user", "123456")).thenReturn(false);
        when(userService.findByUsernameOrEmail("locked_user")).thenReturn(Optional.of(lockedUser));

        String view = authController.processLogin("locked_user", "123456", session, model);

        assertEquals("login", view);
        assertTrue(String.valueOf(model.getAttribute("error")).contains("tạm khóa"));
        assertNull(session.getAttribute("currentUser"));
    }

    @Test
    @DisplayName("Kiểm tra mở trang Quên mật khẩu (/forgot-password) bước 1 và bước 2")
    void should_ReturnForgotPasswordPage() {
        Model step1Model = new ConcurrentModel();
        assertEquals("forgot-password", authController.forgotPasswordPage(null, null, step1Model));
        assertEquals("request", step1Model.getAttribute("step"));

        when(passwordResetService.getRemainingOtpSeconds("sinhvien@fpt.edu.vn")).thenReturn(295L);
        Model step2Model = new ConcurrentModel();
        assertEquals("forgot-password", authController.forgotPasswordPage("verify", "sinhvien@fpt.edu.vn", step2Model));
        assertEquals("verify", step2Model.getAttribute("step"));
        assertEquals(295L, step2Model.getAttribute("remainingSeconds"));
    }

    @Test
    @DisplayName("Kiểm tra gửi mã OTP 6 số qua email thành công -> chuyển hướng sang bước nhập OTP")
    void should_SendOtpAndRedirectToVerifyStep_When_EmailValid() {
        Model model = new ConcurrentModel();
        RedirectAttributesModelMap redirectAttributes = new RedirectAttributesModelMap();

        String view = authController.sendForgotPasswordOtp("SinhVien@fpt.edu.vn", redirectAttributes, model);

        assertEquals("redirect:/forgot-password", view);
        assertEquals("verify", redirectAttributes.getAttribute("step"));
        assertEquals("sinhvien@fpt.edu.vn", redirectAttributes.getAttribute("email"));
        assertTrue(redirectAttributes.getFlashAttributes().containsKey("success"));
        verify(passwordResetService, times(1)).sendPasswordResetOtp("SinhVien@fpt.edu.vn");
    }

    @Test
    @DisplayName("Kiểm tra gửi OTP thất bại khi email không tồn tại hoặc chưa cấu hình SMTP")
    void should_ReturnRequestStepWithError_When_SendOtpFails() {
        Model model = new ConcurrentModel();
        doThrow(new IllegalArgumentException("Không tìm thấy tài khoản nào được đăng ký với email này!"))
                .when(passwordResetService).sendPasswordResetOtp("missing@fpt.edu.vn");

        String view = authController.sendForgotPasswordOtp(
                "missing@fpt.edu.vn", new RedirectAttributesModelMap(), model);

        assertEquals("forgot-password", view);
        assertEquals("request", model.getAttribute("step"));
        assertTrue(model.containsAttribute("error"));
    }

    @Test
    @DisplayName("Kiểm tra xác thực OTP 6 số đặt lại mật khẩu thành công -> chuyển hướng về /login")
    void should_ResetPasswordAndRedirectToLogin_When_OtpValid() {
        Model model = new ConcurrentModel();
        RedirectAttributesModelMap redirectAttributes = new RedirectAttributesModelMap();

        String view = authController.resetPasswordWithOtp(
                "sinhvien@fpt.edu.vn", "123456", "newpass123", "newpass123", redirectAttributes, model);

        assertEquals("redirect:/login", view);
        assertTrue(redirectAttributes.getFlashAttributes().containsKey("success"));
        verify(passwordResetService, times(1))
                .verifyOtpAndResetPassword("sinhvien@fpt.edu.vn", "123456", "newpass123");
    }

    @Test
    @DisplayName("Kiểm tra /forgot-password/reset báo lỗi khi xác nhận mật khẩu lệch hoặc OTP sai/hết hạn")
    void should_ReturnVerifyStepWithError_When_ConfirmMismatchOrOtpInvalid() {
        when(passwordResetService.getRemainingOtpSeconds("sinhvien@fpt.edu.vn")).thenReturn(180L);

        Model model1 = new ConcurrentModel();
        String view1 = authController.resetPasswordWithOtp(
                "sinhvien@fpt.edu.vn", "123456", "newpass123", "otherpass",
                new RedirectAttributesModelMap(), model1);
        assertEquals("forgot-password", view1);
        assertEquals("verify", model1.getAttribute("step"));
        assertEquals(180L, model1.getAttribute("remainingSeconds"));
        assertTrue(model1.containsAttribute("error"));
        verify(passwordResetService, never()).verifyOtpAndResetPassword(any(), any(), any());

        Model model2 = new ConcurrentModel();
        doThrow(new IllegalArgumentException("Mã OTP đã hết hạn sau 5 phút. Vui lòng yêu cầu gửi lại mã mới!"))
                .when(passwordResetService).verifyOtpAndResetPassword("sinhvien@fpt.edu.vn", "654321", "newpass123");

        String view2 = authController.resetPasswordWithOtp(
                "sinhvien@fpt.edu.vn", "654321", "newpass123", "newpass123",
                new RedirectAttributesModelMap(), model2);
        assertEquals("forgot-password", view2);
        assertEquals("verify", model2.getAttribute("step"));
        assertTrue(String.valueOf(model2.getAttribute("error")).contains("hết hạn"));
    }
}