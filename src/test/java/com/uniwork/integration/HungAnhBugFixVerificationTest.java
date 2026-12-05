package com.uniwork.integration;

import com.uniwork.dto.EmployerRegisterDTO;
import com.uniwork.entity.*;
import com.uniwork.repository.*;
import com.uniwork.service.CompanyReviewService;
import com.uniwork.service.EmployerService;
import com.uniwork.service.JobPostingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.jpa.open-in-view=false")
@AutoConfigureMockMvc
@Transactional
@DisplayName("Integration Test xác minh vá toàn bộ 7 lỗi báo cáo Hùng Anh (H2 + open-in-view=false)")
class HungAnhBugFixVerificationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private EmployerRepository employerRepository;
    @Autowired private JobCategoryRepository jobCategoryRepository;
    @Autowired private JobPostingRepository jobPostingRepository;
    @Autowired private CompanyReviewRepository companyReviewRepository;
    @Autowired private JobPostingService jobPostingService;
    @Autowired private CompanyReviewService companyReviewService;
    @Autowired private EmployerService employerService;

    private Employer approvedEmployer;
    private Employer pendingEmployer;
    private Employer lockedEmployer;
    private JobPosting activeApprovedJob;
    private JobPosting pendingJob;
    private JobPosting lockedCompanyJob;
    private JobCategory cat1;
    private JobCategory cat2;
    private User studentUser;
    private User companyAdminUser;

    @BeforeEach
    void setUp() {
        companyReviewRepository.deleteAll();
        jobPostingRepository.deleteAll();
        employerRepository.deleteAll();
        jobCategoryRepository.deleteAll();
        userRepository.deleteAll();

        cat1 = jobCategoryRepository.save(JobCategory.builder().name("F&B").code("FB").active(true).build());
        cat2 = jobCategoryRepository.save(JobCategory.builder().name("IT").code("IT").active(true).build());

        studentUser = userRepository.save(User.builder()
                .username("sv_test")
                .password("123456")
                .fullName("Sinh Viên Test")
                .email("sv@test.vn")
                .role(Role.STUDENT)
                .active(true)
                .build());

        companyAdminUser = createUser("comp_ok", "comp_ok@test.vn", Role.COMPANY_ADMIN);
        User pendingUser = createUser("comp_pend", "comp_pend@test.vn", Role.COMPANY_ADMIN);
        User lockedUser = createUser("comp_lock", "comp_lock@test.vn", Role.COMPANY_ADMIN);

        approvedEmployer = employerRepository.save(Employer.builder()
                .companyName("Approved Corp")
                .address("Ninh Kiều, Cần Thơ")
                .status("APPROVED")
                .user(companyAdminUser)
                .build());

        pendingEmployer = employerRepository.save(Employer.builder()
                .companyName("Pending Corp")
                .address("Cái Răng, Cần Thơ")
                .status("PENDING")
                .user(pendingUser)
                .build());

        lockedEmployer = employerRepository.save(Employer.builder()
                .companyName("Locked Corp")
                .address("Bình Thủy, Cần Thơ")
                .status("LOCKED")
                .user(lockedUser)
                .build());

        activeApprovedJob = jobPostingRepository.save(JobPosting.builder()
                .title("TEST_HA Barista")
                .description("Mô tả")
                .requirements("Sinh viên năm 1")
                .salaryRange("25.000đ/giờ")
                .location("Ninh Kiều, Cần Thơ")
                .jobType("Part-time")
                .status("ACTIVE")
                .deadline(LocalDate.now().plusDays(10))
                .employer(approvedEmployer)
                .category(cat1)
                .build());

        pendingJob = jobPostingRepository.save(JobPosting.builder()
                .title("Pending Job")
                .description("Mô tả")
                .location("Cái Răng, Cần Thơ")
                .jobType("Part-time")
                .status("PENDING")
                .employer(pendingEmployer)
                .category(cat1)
                .build());

        lockedCompanyJob = jobPostingRepository.save(JobPosting.builder()
                .title("Locked Company Active Job")
                .description("Mô tả")
                .location("Bình Thủy, Cần Thơ")
                .jobType("Part-time")
                .status("ACTIVE")
                .employer(lockedEmployer)
                .category(cat1)
                .build());
    }

    private User createUser(String username, String email, Role role) {
        return userRepository.save(User.builder()
                .username(username)
                .password("123456")
                .fullName(username)
                .email(email)
                .role(role)
                .active(true)
                .build());
    }

    @Test
    @DisplayName("Lỗi #1 & #6: Chặn lộ tin PENDING/LOCKED qua /api/jobs/{id} & /jobs/{id}; render /jobs/{id} không lỗi LAZY")
    void testJobDetailAccessAndNoLazyException() throws Exception {
        mockMvc.perform(get("/api/jobs/" + pendingJob.getId())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/jobs/" + lockedCompanyJob.getId())).andExpect(status().isNotFound());

        mockMvc.perform(get("/api/jobs/" + activeApprovedJob.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("TEST_HA Barista"));

        mockMvc.perform(get("/jobs/" + activeApprovedJob.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("jobs/detail"));
    }

    @Test
    @DisplayName("Lỗi #2: POST /api/jobs/search kết hợp đầy đủ keyword + categoryId + các điều kiện khác")
    void testCombinedSearchApi() throws Exception {
        String mismatchPayload = String.format("{"keyword":"TEST_HA","categoryId":%d}", cat2.getId());
        mockMvc.perform(post("/api/jobs/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mismatchPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());

        String matchPayload = String.format("{"keyword":"TEST_HA","categoryId":%d,"location":"Ninh Kiều"}", cat1.getId());
        mockMvc.perform(post("/api/jobs/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(matchPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    @DisplayName("Lỗi #3: extendJobDeadline không tự bật lại ACTIVE nếu công ty bị LOCKED")
    void testExtendDeadlineBlockedForLockedCompany() {
        JobPosting expiredLockedJob = jobPostingRepository.save(JobPosting.builder()
                .title("Expired Locked Job")
                .description("Mô tả")
                .location("Bình Thủy, Cần Thơ")
                .jobType("Part-time")
                .status("EXPIRED")
                .deadline(LocalDate.now().minusDays(2))
                .employer(lockedEmployer)
                .build());

        assertThrows(IllegalStateException.class,
                () -> jobPostingService.extendJobDeadline(expiredLockedJob.getId(), lockedEmployer.getId(), 15));
    }

    @Test
    @DisplayName("Lỗi #4: Chặn COMPANY_ADMIN gửi đánh giá doanh nghiệp")
    void testOnlyStudentCanSubmitReview() throws Exception {
        MockHttpSession companySession = new MockHttpSession();
        companySession.setAttribute("currentUser", companyAdminUser);

        mockMvc.perform(post("/companies/" + approvedEmployer.getId() + "/reviews")
                        .session(companySession)
                        .param("rating", "5")
                        .param("title", "Tự khen")
                        .param("content", "Nội dung"))
                .andExpect(status().is3xxRedirection());

        assertEquals(0, companyReviewRepository.countByEmployerId(approvedEmployer.getId()));
    }

    @Test
    @DisplayName("Lỗi #5: Trang chủ và /companies chỉ tính và mở doanh nghiệp APPROVED")
    void testPublicPagesOnlyShowApprovedEmployers() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalEmployers", 1));

        mockMvc.perform(get("/companies"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalCompanies", 1));
    }

    @Test
    @DisplayName("Lỗi #7: registerEmployer từ chối confirmPassword = null")
    void testRegisterEmployerRejectsNullConfirmPassword() {
        EmployerRegisterDTO dto = EmployerRegisterDTO.builder()
                .username("new_emp_null_confirm")
                .email("new_emp@test.vn")
                .password("123456")
                .confirmPassword(null)
                .companyName("New Corp")
                .address("Ninh Kiều, Cần Thơ")
                .build();

        assertThrows(IllegalArgumentException.class, () -> employerService.registerEmployer(dto));
    }
}
