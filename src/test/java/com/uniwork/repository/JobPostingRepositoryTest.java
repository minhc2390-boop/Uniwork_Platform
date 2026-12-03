package com.uniwork.repository;

import com.uniwork.entity.Employer;
import com.uniwork.entity.JobCategory;
import com.uniwork.entity.JobPosting;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@DisplayName("JPA Test JobPostingRepository - Chỉ hiển thị tin của công ty APPROVED (Hùng Anh)")
class JobPostingRepositoryTest {

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private EmployerRepository employerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JobCategoryRepository jobCategoryRepository;

    private JobCategory category;

    @BeforeEach
    void setUp() {
        jobPostingRepository.deleteAll();
        employerRepository.deleteAll();
        userRepository.deleteAll();
        jobCategoryRepository.deleteAll();

        category = jobCategoryRepository.save(JobCategory.builder()
                .name("Pha chế")
                .code("CAFE")
                .active(true)
                .build());

        Employer approvedEmp = createEmployer("emp_ok", "emp_ok@test.vn", "Công Ty Đã Duyệt", "APPROVED");
        Employer pendingEmp = createEmployer("emp_pending", "emp_pending@test.vn", "Công Ty Chờ Duyệt", "PENDING");
        Employer lockedEmp = createEmployer("emp_locked", "emp_locked@test.vn", "Công Ty Bị Khóa", "LOCKED");

        jobPostingRepository.save(createActiveJob("Barista Approved", approvedEmp));
        jobPostingRepository.save(createActiveJob("Barista Pending Company", pendingEmp));
        jobPostingRepository.save(createActiveJob("Barista Locked Company", lockedEmp));
    }

    private Employer createEmployer(String username, String email, String companyName, String status) {
        User u = userRepository.save(User.builder()
                .username(username)
                .password("123456")
                .fullName(companyName)
                .email(email)
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build());
        return employerRepository.save(Employer.builder()
                .companyName(companyName)
                .address("Quận Ninh Kiều, TP. Cần Thơ")
                .status(status)
                .user(u)
                .build());
    }

    private JobPosting createActiveJob(String title, Employer employer) {
        return JobPosting.builder()
                .title(title)
                .description("Mô tả công việc")
                .requirements("Sinh viên Cần Thơ")
                .salaryRange("25.000đ/giờ")
                .location("Quận Ninh Kiều, TP. Cần Thơ")
                .jobType("Part-time")
                .shiftSchedule("Ca tối")
                .deadline(LocalDate.now().plusDays(10))
                .status("ACTIVE")
                .employer(employer)
                .category(category)
                .build();
    }

    @Test
    @DisplayName("Các query công khai chỉ trả về tin của công ty APPROVED")
    void should_OnlyReturnJobsOfApprovedEmployers_InPublicQueries() {
        List<JobPosting> active = jobPostingRepository.findByStatusOrderByCreatedAtDesc("ACTIVE");
        assertEquals(1, active.size());
        assertEquals("Barista Approved", active.get(0).getTitle());

        List<JobPosting> latest = jobPostingRepository.findTop6ByStatusOrderByCreatedAtDesc("ACTIVE");
        assertEquals(1, latest.size());
        assertEquals("Barista Approved", latest.get(0).getTitle());

        List<JobPosting> byCat = jobPostingRepository.findByCategoryIdAndStatus(category.getId(), "ACTIVE");
        assertEquals(1, byCat.size());

        List<JobPosting> byType = jobPostingRepository.findByJobTypeAndStatus("Part-time", "ACTIVE");
        assertEquals(1, byType.size());

        List<JobPosting> searched = jobPostingRepository.searchActiveJobs("Barista");
        assertEquals(1, searched.size());
        assertEquals("Barista Approved", searched.get(0).getTitle());

        Page<JobPosting> paged = jobPostingRepository.searchJobsPaged("Barista", null, null, PageRequest.of(0, 10));
        assertEquals(1, paged.getTotalElements());

        Page<JobPosting> adv = jobPostingRepository.searchJobsPagedAdvance(
                "Barista", null, null, null, null, null, null, null, PageRequest.of(0, 10));
        assertEquals(1, adv.getTotalElements());
    }
}
