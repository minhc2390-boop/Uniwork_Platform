package com.uniwork.controller;

import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.service.JobApplicationService;
import com.uniwork.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Test cho ProfileController (qua UserService)")
class ProfileControllerTest {

    @Mock
    private UserService userService;

    @Mock
    private JobApplicationService jobApplicationService;

    @InjectMocks
    private ProfileController profileController;

    private User studentUser;

    @BeforeEach
    void setUp() {
        studentUser = User.builder()
                .id(10L)
                .username("sv_ct_01")
                .password("OldPass123")
                .fullName("Nguyễn Minh Khôi")
                .email("khoi.nm@student.ctu.edu.vn")
                .phone("0939111222")
                .role(Role.STUDENT)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("Hiển thị trang /profile qua UserService và danh sách ứng tuyển")
    void should_ShowProfile_UsingUserService() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("currentUser", studentUser);
        Model model = new ConcurrentModel();

        when(userService.findById(10L)).thenReturn(Optional.of(studentUser));
        when(jobApplicationService.getApplicationsByStudent(10L)).thenReturn(List.of());

        String view = profileController.showProfile(session, model);

        assertEquals("profile", view);
        assertSame(studentUser, model.getAttribute("user"));
        verify(userService).findById(10L);
    }

    @Test
    @DisplayName("Cập nhật hồ sơ qua UserService.updateProfile và đồng bộ session")
    void should_UpdateProfileAndSession_When_Valid() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("currentUser", studentUser);
        RedirectAttributesModelMap redirectAttributes = new RedirectAttributesModelMap();

        User updatedUser = User.builder()
                .id(10L)
                .username("sv_ct_01")
                .password("OldPass123")
                .fullName("Nguyễn Minh Khôi Mới")
                .email("khoi.nm@student.ctu.edu.vn")
                .phone("0909000111")
                .role(Role.STUDENT)
                .active(true)
                .build();
        when(userService.updateProfile(10L, "Nguyễn Minh Khôi Mới", "0909000111")).thenReturn(updatedUser);

        String view = profileController.updateProfile("Nguyễn Minh Khôi Mới", "0909000111", session, redirectAttributes);

        assertEquals("redirect:/profile", view);
        assertSame(updatedUser, session.getAttribute("currentUser"));
        assertTrue(redirectAttributes.getFlashAttributes().containsKey("success"));
    }

    @Test
    @DisplayName("Đổi mật khẩu qua UserService.changePassword và báo lỗi khi xác nhận lệch hoặc sai mật khẩu cũ")
    void should_ChangePasswordViaUserService_AndHandleErrors() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("currentUser", studentUser);

        RedirectAttributesModelMap mismatchFlash = new RedirectAttributesModelMap();
        String view1 = profileController.changePassword("OldPass123", "NewPass1", "NewPass2", session, mismatchFlash);
        assertEquals("redirect:/profile", view1);
        assertTrue(mismatchFlash.getFlashAttributes().containsKey("pwdError"));
        verify(userService, never()).changePassword(any(), any(), any());

        RedirectAttributesModelMap wrongCurrentFlash = new RedirectAttributesModelMap();
        when(userService.changePassword(10L, "oldpass123", "NewPass123"))
                .thenThrow(new IllegalArgumentException("Mật khẩu hiện tại không chính xác!"));
        String view2 = profileController.changePassword("oldpass123", "NewPass123", "NewPass123", session, wrongCurrentFlash);
        assertEquals("redirect:/profile", view2);
        assertTrue(String.valueOf(wrongCurrentFlash.getFlashAttributes().get("pwdError")).contains("không chính xác"));

        User updatedUser = User.builder()
                .id(10L)
                .username("sv_ct_01")
                .password("NewPass123")
                .fullName("Nguyễn Minh Khôi")
                .email("khoi.nm@student.ctu.edu.vn")
                .role(Role.STUDENT)
                .active(true)
                .build();
        when(userService.changePassword(10L, "OldPass123", "NewPass123")).thenReturn(updatedUser);
        RedirectAttributesModelMap okFlash = new RedirectAttributesModelMap();
        String view3 = profileController.changePassword("OldPass123", "NewPass123", "NewPass123", session, okFlash);
        assertEquals("redirect:/profile", view3);
        assertSame(updatedUser, session.getAttribute("currentUser"));
        assertTrue(okFlash.getFlashAttributes().containsKey("pwdSuccess"));
    }
}
