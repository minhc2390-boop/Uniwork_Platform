package com.uniwork.controller;

import com.uniwork.dto.JobPostingDTO;
import com.uniwork.entity.Employer;
import com.uniwork.entity.JobPosting;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.service.CompanyReviewService;
import com.uniwork.service.EmployerService;
import com.uniwork.service.JobApplicationService;
import com.uniwork.service.JobCategoryService;
import com.uniwork.service.JobPostingService;
import com.uniwork.service.NotificationService;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Test CompanyJobController - Kiểm tra luồng duyệt trạng thái Employer (Hùng Anh)")
class CompanyJobControllerTest {

    @Mock private JobPostingService jobPostingService;
    @Mock private EmployerService employerService;
    @Mock private JobCategoryService jobCategoryService;
    @Mock private JobApplicationService jobApplicationService;
    @Mock private NotificationService notificationService;
    @Mock private CompanyReviewService companyReviewService;

    @InjectMocks
    private CompanyJobController companyJobController;

    private User companyAdmin;
    private MockHttpSession session;
    private JobPostingDTO jobDTO;

    @BeforeEach
    void setUp() {
        companyAdmin = User.builder()
                .id(1L)
                .username("company_admin")
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build();
        session = new MockHttpSession();
        session.setAttribute("currentUser", companyAdmin);

        jobDTO = JobPostingDTO.builder()
                .title("Nhân viên pha chế ca tối")
                .description("Pha chế đồ uống cho quán")
                .district("Quận Ninh Kiều")
                .status("ACTIVE")
                .build();
    }

    @Test
    @DisplayName("Chặn đăng tin khi doanh nghiệp đang ở trạng thái LOCKED")
    void should_BlockCreateJob_When_EmployerLocked() {
        Employer lockedEmployer = Employer.builder().id(10L).companyName("Công ty vi phạm").status("LOCKED").build();
        when(employerService.getOrCreateEmployerForUser(companyAdmin)).thenReturn(lockedEmployer);

        RedirectAttributesModelMap redirectAttributes = new RedirectAttributesModelMap();
        String view = companyJobController.processCreateJob(jobDTO, session, redirectAttributes, new ConcurrentModel());

        assertEquals("redirect:/employer/jobs", view);
        assertTrue(redirectAttributes.getFlashAttributes().containsKey("error"));
        verify(jobPostingService, never()).saveJob(any());
        verify(notificationService, never()).broadcast(any());
    }

    @Test
    @DisplayName("Doanh nghiệp PENDING đăng tin thì lưu trạng thái PENDING và không bắn thông báo")
    void should_SaveJobAsPendingWithoutNotification_When_EmployerPending() {
        Employer pendingEmployer = Employer.builder().id(11L).companyName("TocoToco").status("PENDING").build();
        when(employerService.getOrCreateEmployerForUser(companyAdmin)).thenReturn(pendingEmployer);
        when(jobPostingService.saveJob(any(JobPosting.class))).thenAnswer(inv -> {
            JobPosting j = inv.getArgument(0);
            j.setId(99L);
            return j;
        });

        RedirectAttributesModelMap redirectAttributes = new RedirectAttributesModelMap();
        String view = companyJobController.processCreateJob(jobDTO, session, redirectAttributes, new ConcurrentModel());

        assertEquals("redirect:/employer/jobs", view);
        assertTrue(redirectAttributes.getFlashAttributes().containsKey("info"));

        ArgumentCaptor<JobPosting> captor = ArgumentCaptor.forClass(JobPosting.class);
        verify(jobPostingService, times(1)).saveJob(captor.capture());
        assertEquals("PENDING", captor.getValue().getStatus());
        verify(notificationService, never()).broadcast(any());
    }

    @Test
    @DisplayName("Doanh nghiệp APPROVED đăng tin ACTIVE thì lưu ACTIVE và phát thông báo")
    void should_SaveJobAsActiveAndBroadcast_When_EmployerApproved() {
        Employer approvedEmployer = Employer.builder().id(12L).companyName("Highlands").status("APPROVED").build();
        when(employerService.getOrCreateEmployerForUser(companyAdmin)).thenReturn(approvedEmployer);
        when(jobPostingService.saveJob(any(JobPosting.class))).thenAnswer(inv -> {
            JobPosting j = inv.getArgument(0);
            j.setId(100L);
            return j;
        });

        RedirectAttributesModelMap redirectAttributes = new RedirectAttributesModelMap();
        String view = companyJobController.processCreateJob(jobDTO, session, redirectAttributes, new ConcurrentModel());

        assertEquals("redirect:/employer/jobs", view);
        assertTrue(redirectAttributes.getFlashAttributes().containsKey("success"));

        ArgumentCaptor<JobPosting> captor = ArgumentCaptor.forClass(JobPosting.class);
        verify(jobPostingService, times(1)).saveJob(captor.capture());
        assertEquals("ACTIVE", captor.getValue().getStatus());
        verify(notificationService, times(1)).broadcast(any());
    }
}
