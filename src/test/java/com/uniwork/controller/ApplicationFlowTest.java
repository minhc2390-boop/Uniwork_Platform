package com.uniwork.controller;

import com.uniwork.dto.NotificationDTO;
import com.uniwork.entity.Employer;
import com.uniwork.entity.JobApplication;
import com.uniwork.entity.JobPosting;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.repository.CompanyReviewRepository;
import com.uniwork.repository.JobApplicationRepository;
import com.uniwork.repository.JobPostingRepository;
import com.uniwork.repository.UserRepository;
import com.uniwork.service.EmployerService;
import com.uniwork.service.JobCategoryService;
import com.uniwork.service.JobPostingService;
import com.uniwork.service.impl.JobApplicationServiceImpl;
import com.uniwork.service.impl.NotificationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Luồng nộp hồ sơ và thông báo realtime")
class ApplicationFlowTest {

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private JobPostingService jobPostingService;

    @Mock
    private EmployerService employerService;

    @Mock
    private JobCategoryService jobCategoryService;

    @Mock
    private CompanyReviewRepository companyReviewRepository;

    @TempDir
    Path tempDirectory;

    private final AtomicReference<JobApplication> storedApplication = new AtomicReference<>();

    private User student;
    private User employerUser;
    private Employer employer;
    private JobPosting jobPosting;
    private JobApplicationServiceImpl jobApplicationService;
    private NotificationServiceImpl notificationService;
    private ApplicationController applicationController;
    private CompanyJobController companyJobController;

    @BeforeEach
    void setUp() {
        student = User.builder()
                .id(1L)
                .username("vy_student")
                .fullName("Vy Student")
                .role(Role.STUDENT)
                .build();
        employerUser = User.builder()
                .id(2L)
                .username("vy_employer")
                .fullName("Vy Employer")
                .role(Role.COMPANY_ADMIN)
                .build();
        employer = Employer.builder()
                .id(20L)
                .companyName("UniWork Company")
                .status("APPROVED")
                .user(employerUser)
                .build();
        jobPosting = JobPosting.builder()
                .id(30L)
                .title("Thực tập Java")
                .status("ACTIVE")
                .deadline(LocalDate.now().plusDays(2))
                .employer(employer)
                .build();

        notificationService = new NotificationServiceImpl();
        jobApplicationService = new JobApplicationServiceImpl(
                jobApplicationRepository,
                jobPostingRepository,
                userRepository);
        applicationController = new ApplicationController(
                jobApplicationService,
                jobPostingService,
                notificationService);
        ReflectionTestUtils.setField(applicationController, "uploadDirectory", tempDirectory.toString());
        companyJobController = new CompanyJobController(
                jobPostingService,
                employerService,
                jobCategoryService,
                jobApplicationService,
                notificationService,
                companyReviewRepository);

        when(jobApplicationRepository.existsByStudentIdAndJobPostingId(student.getId(), jobPosting.getId()))
                .thenReturn(false);
        when(userRepository.findById(student.getId())).thenReturn(Optional.of(student));
        when(jobPostingRepository.findById(jobPosting.getId())).thenReturn(Optional.of(jobPosting));
        when(jobPostingService.getJobById(jobPosting.getId())).thenReturn(jobPosting);
        when(employerService.getOrCreateEmployerForUser(employerUser)).thenReturn(employer);
        when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(invocation -> {
            JobApplication application = invocation.getArgument(0);
            if (application.getId() == null) {
                application.setId(100L);
            }
            storedApplication.set(application);
            return application;
        });
        when(jobApplicationRepository.findById(100L))
                .thenAnswer(invocation -> Optional.ofNullable(storedApplication.get()));
    }

    @ParameterizedTest
    @CsvSource({"ACCEPTED,Nhận việc", "REJECTED,Từ chối"})
    @DisplayName("Sinh viên nộp CV, nhà tuyển dụng duyệt/từ chối và hai bên nhận thông báo realtime")
    void shouldCompleteApplicationFlowAndNotifyBothSides(String newStatus, String expectedLabel) throws Exception {
        notificationService.subscribe(student.getUsername());
        notificationService.subscribe(employerUser.getUsername());

        MockHttpSession studentSession = new MockHttpSession();
        studentSession.setAttribute("currentUser", student);
        MockMultipartFile cvFile = new MockMultipartFile(
                "cvFile",
                "Vy-CV.DOCX",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "sample CV".getBytes(StandardCharsets.UTF_8));
        RedirectAttributesModelMap applicationFlash = new RedirectAttributesModelMap();

        String applicationRedirect = applicationController.applyForJob(
                jobPosting.getId(),
                "Tôi muốn ứng tuyển",
                "Rảnh buổi tối",
                "",
                cvFile,
                studentSession,
                applicationFlash);

        assertEquals("redirect:/jobs/" + jobPosting.getId(), applicationRedirect);
        assertTrue(applicationFlash.getFlashAttributes().containsKey("success"));
        JobApplication application = storedApplication.get();
        assertEquals("/uploads/cv/", application.getCvUrl().substring(0, "/uploads/cv/".length()));
        assertTrue(application.getCvUrl().endsWith(".docx"));
        String uploadedFilename = application.getCvUrl().substring("/uploads/cv/".length());
        Path uploadedCv = tempDirectory.resolve("cv").resolve(uploadedFilename);
        assertTrue(Files.exists(uploadedCv));
        assertEquals("sample CV", Files.readString(uploadedCv));

        NotificationDTO employerNotification = notificationService.getRecentNotifications(employerUser.getUsername()).get(0);
        assertEquals("Có hồ sơ ứng tuyển mới!", employerNotification.getTitle());

        MockHttpSession employerSession = new MockHttpSession();
        employerSession.setAttribute("currentUser", employerUser);
        RedirectAttributesModelMap statusFlash = new RedirectAttributesModelMap();
        String statusRedirect = companyJobController.updateApplicationStatus(
                application.getId(),
                newStatus,
                employerSession,
                statusFlash);

        assertEquals("redirect:/employer/applications", statusRedirect);
        assertEquals(newStatus, application.getStatus());
        assertTrue(statusFlash.getFlashAttributes().containsKey("success"));
        NotificationDTO studentNotification = notificationService.getRecentNotifications(student.getUsername()).get(0);
        assertEquals("Cập nhật đơn ứng tuyển!", studentNotification.getTitle());
        assertTrue(studentNotification.getMessage().contains(expectedLabel));
        verify(jobApplicationRepository, times(2)).save(any(JobApplication.class));
    }
}
