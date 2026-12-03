package com.uniwork.service;

import com.uniwork.dto.EmployerRegisterDTO;
import com.uniwork.entity.Employer;
import com.uniwork.entity.JobCategory;
import com.uniwork.entity.JobPosting;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.repository.EmployerRepository;
import com.uniwork.repository.JobCategoryRepository;
import com.uniwork.repository.JobPostingRepository;
import com.uniwork.service.impl.EmployerServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Test EmployerService - Đăng ký & Duyệt doanh nghiệp (Hùng Anh)")
class EmployerServiceTest {

    @Mock
    private EmployerRepository employerRepository;

    @Mock
    private UserService userService;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private JobCategoryRepository jobCategoryRepository;

    @InjectMocks
    private EmployerServiceImpl employerService;

    @Test
    @DisplayName("Đăng ký doanh nghiệp từ DTO tạo User COMPANY_ADMIN, Employer PENDING và tin đầu tiên PENDING")
    void should_RegisterEmployerWithPendingStatusAndFirstJob_When_JobTitleProvided() {
        EmployerRegisterDTO dto = EmployerRegisterDTO.builder()
                .fullName("Nguyễn Văn Chủ Quán")
                .username("cafe_ninhkieu")
                .email("HR@CafeNinhKieu.vn")
                .phone("0909123456")
                .password("123456")
                .confirmPassword("123456")
                .companyName("Cafe Bờ Kè Ninh Kiều")
                .address("12 Hai Bà Trưng, Quận Ninh Kiều, TP. Cần Thơ")
                .website("https://cafeninhkieu.vn")
                .description("Quán cafe sinh viên")
                .jobTitle("Nhân viên phục vụ ca tối")
                .jobDescription("Phục vụ khách hàng và dọn bàn")
                .salaryRange("25.000đ / giờ")
                .district("Quận Ninh Kiều")
                .detailAddress("12 Hai Bà Trưng")
                .jobType("Part-time (Bán thời gian)")
                .shiftSchedule("Ca tối (17:30 - 22:30)")
                .deadline(LocalDate.now().plusDays(15))
                .categoryId(1L)
                .build();

        JobCategory category = JobCategory.builder().id(1L).name("Phục vụ").code("CAFE").build();

        when(userService.registerUser(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(100L);
            return u;
        });
        when(employerRepository.save(any(Employer.class))).thenAnswer(inv -> {
            Employer e = inv.getArgument(0);
            e.setId(200L);
            return e;
        });
        when(jobCategoryRepository.findById(1L)).thenReturn(Optional.of(category));
        when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> {
            JobPosting j = inv.getArgument(0);
            j.setId(300L);
            return j;
        });

        Employer result = employerService.registerEmployer(dto);

        assertNotNull(result);
        assertEquals("PENDING", result.getStatus());
        assertEquals("Cafe Bờ Kè Ninh Kiều", result.getCompanyName());
        assertEquals("12 Hai Bà Trưng, Quận Ninh Kiều, TP. Cần Thơ", result.getAddress());
        assertNotNull(result.getUser());
        assertEquals(Role.COMPANY_ADMIN, result.getUser().getRole());
        assertEquals("hr@cafeninhkieu.vn", result.getUser().getEmail());

        ArgumentCaptor<JobPosting> jobCaptor = ArgumentCaptor.forClass(JobPosting.class);
        verify(jobPostingRepository, times(1)).save(jobCaptor.capture());
        JobPosting savedJob = jobCaptor.getValue();
        assertEquals("PENDING", savedJob.getStatus());
        assertEquals("Nhân viên phục vụ ca tối", savedJob.getTitle());
        assertEquals(result, savedJob.getEmployer());
        assertEquals(category, savedJob.getCategory());
    }

    @Test
    @DisplayName("Đăng ký doanh nghiệp không nhập tin đầu tiên thì không lưu JobPosting")
    void should_RegisterEmployerWithoutJob_When_JobTitleBlank() {
        EmployerRegisterDTO dto = EmployerRegisterDTO.builder()
                .username("tech_ct")
                .email("hr@techct.vn")
                .password("123456")
                .confirmPassword("123456")
                .companyName("Công Ty Tech Cần Thơ")
                .address("Đường 30/4, Quận Ninh Kiều, TP. Cần Thơ")
                .jobTitle("   ")
                .build();

        when(userService.registerUser(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(101L);
            return u;
        });
        when(employerRepository.save(any(Employer.class))).thenAnswer(inv -> {
            Employer e = inv.getArgument(0);
            e.setId(201L);
            return e;
        });

        Employer result = employerService.registerEmployer(dto);

        assertEquals("PENDING", result.getStatus());
        verify(jobPostingRepository, never()).save(any());
    }

    @Test
    @DisplayName("getOrCreateEmployerForUser khởi tạo trạng thái PENDING và không gán địa chỉ giả")
    void should_CreatePendingEmployerWithoutFakeAddress_When_GetOrCreateForUser() {
        User user = User.builder()
                .id(10L)
                .username("new_company")
                .fullName("Công Ty Mới")
                .email("info@newcompany.vn")
                .phone("0911222333")
                .role(Role.COMPANY_ADMIN)
                .build();

        when(employerRepository.findByUserId(10L)).thenReturn(Optional.empty());
        when(employerRepository.save(any(Employer.class))).thenAnswer(inv -> inv.getArgument(0));

        Employer created = employerService.getOrCreateEmployerForUser(user);

        assertEquals("PENDING", created.getStatus());
        assertEquals("", created.getAddress());
        assertNull(created.getDescription());
    }

    @Test
    @DisplayName("Admin duyệt approveEmployer sẽ chuyển Employer sang APPROVED và mở các tin PENDING -> ACTIVE")
    void should_ApproveEmployerAndActivatePendingJobs_When_ApproveEmployerCalled() {
        Employer pendingEmployer = Employer.builder()
                .id(50L)
                .companyName("TocoToco Cần Thơ")
                .address("55 Đường 30/4, Cần Thơ")
                .status("PENDING")
                .build();

        JobPosting pendingJob1 = JobPosting.builder().id(1L).title("Pha chế 1").status("PENDING").employer(pendingEmployer).build();
        JobPosting pendingJob2 = JobPosting.builder().id(2L).title("Thu ngân 2").status("PENDING").employer(pendingEmployer).build();

        when(employerRepository.findById(50L)).thenReturn(Optional.of(pendingEmployer));
        when(employerRepository.save(any(Employer.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jobPostingRepository.findByEmployerIdAndStatusOrderByCreatedAtDesc(50L, "PENDING"))
                .thenReturn(List.of(pendingJob1, pendingJob2));

        Employer approved = employerService.approveEmployer(50L);

        assertEquals("APPROVED", approved.getStatus());
        assertEquals("ACTIVE", pendingJob1.getStatus());
        assertEquals("ACTIVE", pendingJob2.getStatus());
        verify(jobPostingRepository, times(1)).saveAll(List.of(pendingJob1, pendingJob2));
    }
}
