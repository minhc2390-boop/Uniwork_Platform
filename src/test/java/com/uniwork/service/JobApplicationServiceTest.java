package com.uniwork.service;

import com.uniwork.dto.JobApplicationDTO;
import com.uniwork.entity.Employer;
import com.uniwork.entity.JobApplication;
import com.uniwork.entity.JobPosting;
import com.uniwork.entity.User;
import com.uniwork.repository.JobApplicationRepository;
import com.uniwork.repository.JobPostingRepository;
import com.uniwork.repository.UserRepository;
import com.uniwork.service.impl.JobApplicationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Test cho JobApplicationService")
class JobApplicationServiceTest {

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private JobApplicationServiceImpl jobApplicationService;

    private JobApplicationDTO applicationDTO;
    private User student;
    private Employer employer;
    private JobPosting jobPosting;

    @BeforeEach
    void setUp() {
        student = User.builder()
                .id(1L)
                .username("vy_student")
                .build();
        employer = Employer.builder()
                .id(2L)
                .companyName("UniWork Employer")
                .status("APPROVED")
                .build();
        jobPosting = JobPosting.builder()
                .id(3L)
                .title("Thực tập Java")
                .status("ACTIVE")
                .deadline(LocalDate.now())
                .employer(employer)
                .build();
        applicationDTO = JobApplicationDTO.builder()
                .studentId(student.getId())
                .jobPostingId(jobPosting.getId())
                .cvUrl("/uploads/cv/vy-cv.pdf")
                .build();
    }

    @Test
    @DisplayName("Cho phép nộp đơn khi tin còn hạn đến hết hôm nay")
    void should_SaveApplication_When_JobIsActiveApprovedAndDeadlineIsToday() {
        arrangeAvailableApplication();
        when(jobApplicationRepository.save(any(JobApplication.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        JobApplication saved = jobApplicationService.applyForJob(applicationDTO);

        assertNotNull(saved);
        assertEquals("PENDING", saved.getStatus());
        assertEquals(student, saved.getStudent());
        assertEquals(jobPosting, saved.getJobPosting());
        assertEquals("/uploads/cv/vy-cv.pdf", saved.getCvUrl());
        verify(jobApplicationRepository).save(any(JobApplication.class));
    }

    @Test
    @DisplayName("Cho phép nộp đơn cho tin không đặt hạn")
    void should_SaveApplication_When_JobHasNoDeadline() {
        jobPosting.setDeadline(null);
        arrangeAvailableApplication();
        when(jobApplicationRepository.save(any(JobApplication.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        JobApplication saved = jobApplicationService.applyForJob(applicationDTO);

        assertNotNull(saved);
        verify(jobApplicationRepository).save(any(JobApplication.class));
    }

    @Test
    @DisplayName("Từ chối nộp đơn cho tin không còn hoạt động")
    void should_RejectApplication_When_JobIsNotActive() {
        jobPosting.setStatus("HIDDEN");
        arrangeAvailableApplication();

        assertThrows(IllegalStateException.class, () -> jobApplicationService.applyForJob(applicationDTO));

        verify(jobApplicationRepository, never()).save(any(JobApplication.class));
    }

    @Test
    @DisplayName("Từ chối nộp đơn nếu nhà tuyển dụng chưa được duyệt")
    void should_RejectApplication_When_EmployerIsNotApproved() {
        employer.setStatus("PENDING");
        arrangeAvailableApplication();

        assertThrows(IllegalStateException.class, () -> jobApplicationService.applyForJob(applicationDTO));

        verify(jobApplicationRepository, never()).save(any(JobApplication.class));
    }

    @Test
    @DisplayName("Từ chối nộp đơn khi hạn tuyển dụng đã qua")
    void should_RejectApplication_When_DeadlineHasPassed() {
        jobPosting.setDeadline(LocalDate.now().minusDays(1));
        arrangeAvailableApplication();

        assertThrows(IllegalStateException.class, () -> jobApplicationService.applyForJob(applicationDTO));

        verify(jobApplicationRepository, never()).save(any(JobApplication.class));
    }

    @Test
    @DisplayName("Không cho phép sinh viên nộp trùng đơn")
    void should_RejectApplication_When_StudentAlreadyApplied() {
        when(jobApplicationRepository.existsByStudentIdAndJobPostingId(student.getId(), jobPosting.getId()))
                .thenReturn(true);

        assertThrows(IllegalStateException.class, () -> jobApplicationService.applyForJob(applicationDTO));

        verify(userRepository, never()).findById(student.getId());
        verify(jobPostingRepository, never()).findById(jobPosting.getId());
        verify(jobApplicationRepository, never()).save(any(JobApplication.class));
    }

    private void arrangeAvailableApplication() {
        when(jobApplicationRepository.existsByStudentIdAndJobPostingId(student.getId(), jobPosting.getId()))
                .thenReturn(false);
        when(userRepository.findById(student.getId())).thenReturn(Optional.of(student));
        when(jobPostingRepository.findById(jobPosting.getId())).thenReturn(Optional.of(jobPosting));
    }
}
