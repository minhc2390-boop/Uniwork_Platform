package com.uniwork.controller;

import com.uniwork.dto.JobApplicationDTO;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.service.JobApplicationService;
import com.uniwork.service.JobPostingService;
import com.uniwork.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Kiểm tra upload CV khi nộp hồ sơ")
class ApplicationControllerTest {

    @Mock
    private JobApplicationService jobApplicationService;

    @Mock
    private JobPostingService jobPostingService;

    @Mock
    private NotificationService notificationService;

    @TempDir
    Path tempDirectory;

    private ApplicationController applicationController;
    private MockHttpSession studentSession;

    @BeforeEach
    void setUp() {
        applicationController = new ApplicationController(
                jobApplicationService,
                jobPostingService,
                notificationService);
        ReflectionTestUtils.setField(applicationController, "uploadDirectory", tempDirectory.toString());

        User student = User.builder()
                .id(1L)
                .username("vy_student")
                .fullName("Vy Student")
                .role(Role.STUDENT)
                .build();
        studentSession = new MockHttpSession();
        studentSession.setAttribute("currentUser", student);
    }

    @Test
    @DisplayName("Từ chối file không thuộc danh sách định dạng CV")
    void shouldShowErrorAndNotApply_WhenCvExtensionIsNotAllowed() {
        MockMultipartFile invalidCv = new MockMultipartFile(
                "cvFile",
                "portfolio.png",
                "image/png",
                "image".getBytes(StandardCharsets.UTF_8));
        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        String redirect = applicationController.applyForJob(
                9L, "", "", "", invalidCv, studentSession, flash);

        assertEquals("redirect:/jobs/9", redirect);
        assertTrue(((String) flash.getFlashAttributes().get("error")).contains(".pdf, .doc hoặc .docx"));
        verify(jobApplicationService, never()).applyForJob(any());
    }

    @Test
    @DisplayName("Lưu được CV DOC và gắn đúng đường dẫn vào đơn")
    void shouldSaveDocCvAndApply_WhenExtensionIsAllowed() throws Exception {
        MockMultipartFile validCv = new MockMultipartFile(
                "cvFile",
                "vy-cv.doc",
                "application/msword",
                "sample DOC".getBytes(StandardCharsets.UTF_8));
        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        String redirect = applicationController.applyForJob(
                9L, "", "", "", validCv, studentSession, flash);

        assertEquals("redirect:/jobs/9", redirect);
        assertTrue(flash.getFlashAttributes().containsKey("success"));
        org.mockito.ArgumentCaptor<JobApplicationDTO> dtoCaptor =
                org.mockito.ArgumentCaptor.forClass(JobApplicationDTO.class);
        verify(jobApplicationService).applyForJob(dtoCaptor.capture());
        String cvUrl = dtoCaptor.getValue().getCvUrl();
        assertTrue(cvUrl.endsWith(".doc"));
        assertTrue(Files.exists(tempDirectory.resolve("cv").resolve(cvUrl.substring("/uploads/cv/".length()))));
    }

    @Test
    @DisplayName("Hiển thị lỗi và không tạo đơn nếu không lưu được CV")
    void shouldShowErrorAndNotApply_WhenCvCannotBeSaved() throws Exception {
        Path fileInsteadOfDirectory = tempDirectory.resolve("not-a-directory");
        Files.writeString(fileInsteadOfDirectory, "block upload folder");
        ReflectionTestUtils.setField(applicationController, "uploadDirectory", fileInsteadOfDirectory.toString());

        MockMultipartFile validCv = new MockMultipartFile(
                "cvFile",
                "vy-cv.pdf",
                "application/pdf",
                "sample CV".getBytes(StandardCharsets.UTF_8));
        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        String redirect = applicationController.applyForJob(
                9L, "", "", "", validCv, studentSession, flash);

        assertEquals("redirect:/jobs/9", redirect);
        assertTrue(((String) flash.getFlashAttributes().get("error")).contains("Đơn ứng tuyển chưa được gửi"));
        verify(jobApplicationService, never()).applyForJob(any());
        verify(notificationService, never()).sendToUser(any(), any());
    }

    @Test
    @DisplayName("Dọn CV đã tải lên nếu backend từ chối đơn ứng tuyển")
    void shouldDeleteUploadedCv_WhenApplicationIsRejected() throws Exception {
        when(jobApplicationService.applyForJob(any()))
                .thenThrow(new IllegalStateException("Tin tuyển dụng đã quá hạn nộp hồ sơ."));
        MockMultipartFile validCv = new MockMultipartFile(
                "cvFile",
                "vy-cv.pdf",
                "application/pdf",
                "sample CV".getBytes(StandardCharsets.UTF_8));
        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        String redirect = applicationController.applyForJob(
                9L, "", "", "", validCv, studentSession, flash);

        assertEquals("redirect:/jobs/9", redirect);
        assertTrue(((String) flash.getFlashAttributes().get("error")).contains("đã quá hạn"));
        Path cvDirectory = tempDirectory.resolve("cv");
        try (var savedFiles = Files.list(cvDirectory)) {
            assertEquals(0L, savedFiles.count());
        }
        verify(notificationService, never()).sendToUser(any(), any());
    }
}
