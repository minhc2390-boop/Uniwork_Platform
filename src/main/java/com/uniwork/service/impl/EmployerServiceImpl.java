package com.uniwork.service.impl;

import com.uniwork.dto.EmployerRegisterDTO;
import com.uniwork.entity.Employer;
import com.uniwork.entity.JobCategory;
import com.uniwork.entity.JobPosting;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.exception.ResourceNotFoundException;
import com.uniwork.repository.EmployerRepository;
import com.uniwork.repository.JobCategoryRepository;
import com.uniwork.repository.JobPostingRepository;
import com.uniwork.service.EmployerService;
import com.uniwork.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Xử lý nghiệp vụ Doanh nghiệp / Nhà tuyển dụng
 * @author Hùng Anh - Company Admin Portal (Phần Tin Tuyển Dụng)
 */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class EmployerServiceImpl implements EmployerService {

    private final EmployerRepository employerRepository;
    private final UserService userService;
    private final JobPostingRepository jobPostingRepository;
    private final JobCategoryRepository jobCategoryRepository;

    @Override
    public Employer registerEmployer(EmployerRegisterDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("Thông tin đăng ký doanh nghiệp không được để trống!");
        }
        if (dto.getUsername() == null || dto.getUsername().isBlank()) {
            throw new IllegalArgumentException("Tên đăng nhập không được để trống!");
        }
        if (dto.getEmail() == null || dto.getEmail().isBlank()) {
            throw new IllegalArgumentException("Email không được để trống!");
        }
        if (dto.getPassword() == null || dto.getPassword().length() < 6) {
            throw new IllegalArgumentException("Mật khẩu phải có độ dài tối thiểu 6 ký tự!");
        }
        if (dto.getConfirmPassword() == null || !dto.getPassword().equals(dto.getConfirmPassword())) {
            throw new IllegalArgumentException("Mật khẩu xác nhận không trùng khớp hoặc không được để trống!");
        }
        if (dto.getCompanyName() == null || dto.getCompanyName().isBlank()) {
            throw new IllegalArgumentException("Tên doanh nghiệp không được để trống!");
        }
        if (dto.getAddress() == null || dto.getAddress().isBlank()) {
            throw new IllegalArgumentException("Địa chỉ doanh nghiệp không được để trống!");
        }

        String trimmedCompanyName = dto.getCompanyName().trim();
        String trimmedFullName = (dto.getFullName() != null && !dto.getFullName().isBlank())
                ? dto.getFullName().trim()
                : trimmedCompanyName;
        String normalizedEmail = dto.getEmail().trim().toLowerCase();
        String trimmedPhone = (dto.getPhone() != null && !dto.getPhone().isBlank())
                ? dto.getPhone().trim()
                : null;

        User newUser = User.builder()
                .username(dto.getUsername().trim())
                .password(dto.getPassword())
                .fullName(trimmedFullName)
                .email(normalizedEmail)
                .phone(trimmedPhone)
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build();
        User savedUser = userService.registerUser(newUser);

        Employer newEmployer = Employer.builder()
                .companyName(trimmedCompanyName)
                .address(dto.getAddress().trim())
                .website(dto.getWebsite() != null && !dto.getWebsite().isBlank() ? dto.getWebsite().trim() : null)
                .description(dto.getDescription() != null && !dto.getDescription().isBlank() ? dto.getDescription().trim() : null)
                .contactEmail(dto.getContactEmail() != null && !dto.getContactEmail().isBlank()
                        ? dto.getContactEmail().trim()
                        : savedUser.getEmail())
                .contactPhone(dto.getContactPhone() != null && !dto.getContactPhone().isBlank()
                        ? dto.getContactPhone().trim()
                        : savedUser.getPhone())
                .companyLogo(dto.getCompanyLogo() != null && !dto.getCompanyLogo().isBlank() ? dto.getCompanyLogo().trim() : null)
                .status("PENDING")
                .user(savedUser)
                .build();
        Employer savedEmployer = employerRepository.save(newEmployer);

        if (dto.getJobTitle() != null && !dto.getJobTitle().trim().isEmpty()) {
            String jobLocation = resolveFirstJobLocation(dto, savedEmployer.getAddress());
            JobPosting firstJob = JobPosting.builder()
                    .title(dto.getJobTitle().trim())
                    .description(dto.getJobDescription() != null ? dto.getJobDescription().trim() : "")
                    .requirements(dto.getJobRequirements() != null ? dto.getJobRequirements().trim() : "")
                    .benefits(dto.getJobBenefits() != null ? dto.getJobBenefits().trim() : "")
                    .salaryRange(dto.getSalaryRange() != null && !dto.getSalaryRange().isBlank()
                            ? dto.getSalaryRange().trim()
                            : "Thỏa thuận")
                    .location(jobLocation)
                    .jobType(dto.getJobType() != null && !dto.getJobType().isBlank()
                            ? dto.getJobType().trim()
                            : "Part-time (Bán thời gian)")
                    .shiftSchedule(dto.getShiftSchedule() != null && !dto.getShiftSchedule().isBlank()
                            ? dto.getShiftSchedule().trim()
                            : "Ca linh hoạt theo lịch học")
                    .deadline(dto.getDeadline() != null ? dto.getDeadline() : LocalDate.now().plusDays(30))
                    .status("PENDING")
                    .viewCount(0)
                    .createdAt(LocalDateTime.now())
                    .employer(savedEmployer)
                    .build();

            if (dto.getCategoryId() != null) {
                Optional<JobCategory> catOpt = jobCategoryRepository.findById(dto.getCategoryId());
                catOpt.ifPresent(firstJob::setCategory);
            }

            jobPostingRepository.save(firstJob);
            log.info("Đã lưu tin tuyển dụng đầu tiên '{}' ở trạng thái PENDING cho doanh nghiệp '{}'",
                    firstJob.getTitle(), savedEmployer.getCompanyName());
        }

        log.info("Đăng ký doanh nghiệp mới '{}' (User: {}) ở trạng thái PENDING thành công",
                savedEmployer.getCompanyName(), savedUser.getUsername());
        return savedEmployer;
    }

    private String resolveFirstJobLocation(EmployerRegisterDTO dto, String employerAddress) {
        if (dto.getJobLocation() != null && !dto.getJobLocation().isBlank()) {
            return dto.getJobLocation().trim();
        }
        String detail = dto.getDetailAddress() != null ? dto.getDetailAddress().trim() : "";
        String district = dto.getDistrict() != null ? dto.getDistrict().trim() : "";
        if (!detail.isEmpty() && !district.isEmpty()) {
            return detail + ", " + district;
        }
        if (!district.isEmpty()) {
            return district;
        }
        if (!detail.isEmpty()) {
            return detail;
        }
        return employerAddress;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Employer> findByUserId(Long userId) {
        return employerRepository.findByUserId(userId);
    }

    @Override
    public Employer getOrCreateEmployerForUser(User user) {
        return employerRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    log.info("Khởi tạo hồ sơ doanh nghiệp mới (PENDING) cho tài khoản Company Admin: {}", user.getUsername());
                    String companyName = (user.getFullName() != null && !user.getFullName().trim().isEmpty())
                            ? user.getFullName().trim()
                            : "Doanh nghiệp của " + user.getUsername();
                    Employer newEmployer = Employer.builder()
                            .companyName(companyName)
                            .address("")
                            .contactEmail(user.getEmail())
                            .contactPhone(user.getPhone())
                            .status("PENDING")
                            .user(user)
                            .build();
                    return employerRepository.save(newEmployer);
                });
    }

    @Override
    @Transactional(readOnly = true)
    public Employer getEmployerById(Long id) {
        return employerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông tin doanh nghiệp mã: " + id));
    }

    @Override
    public Employer saveEmployer(Employer employer) {
        return employerRepository.save(employer);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Employer> getAllEmployers() {
        return employerRepository.findAllByOrderByCompanyNameAsc();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Employer> getEmployersByStatus(String status) {
        if (status == null || status.equalsIgnoreCase("ALL") || status.isBlank()) {
            return employerRepository.findAllByOrderByCompanyNameAsc();
        }
        return employerRepository.findByStatusOrderByCompanyNameAsc(status.toUpperCase());
    }

    @Override
    public Employer approveEmployer(Long id) {
        Employer employer = getEmployerById(id);
        employer.setStatus("APPROVED");
        Employer savedEmployer = employerRepository.save(employer);

        List<JobPosting> pendingJobs = jobPostingRepository
                .findByEmployerIdAndStatusOrderByCreatedAtDesc(id, "PENDING");
        if (!pendingJobs.isEmpty()) {
            for (JobPosting job : pendingJobs) {
                job.setStatus("ACTIVE");
            }
            jobPostingRepository.saveAll(pendingJobs);
            log.info("Đã mở {} tin tuyển dụng chờ duyệt (PENDING -> ACTIVE) cho doanh nghiệp ID: {}",
                    pendingJobs.size(), id);
        }

        log.info("Super Admin đã DUYỆT hồ sơ doanh nghiệp: {} (ID: {})", employer.getCompanyName(), id);
        return savedEmployer;
    }

    @Override
    public Employer lockEmployer(Long id) {
        Employer employer = getEmployerById(id);
        employer.setStatus("LOCKED");
        log.warn("Super Admin đã KHÓA doanh nghiệp vi phạm / nghi đa cấp: {} (ID: {})", employer.getCompanyName(), id);
        return employerRepository.save(employer);
    }

    @Override
    public Employer unlockEmployer(Long id) {
        Employer employer = getEmployerById(id);
        employer.setStatus("APPROVED");
        log.info("Super Admin đã MỞ KHÓA doanh nghiệp: {} (ID: {})", employer.getCompanyName(), id);
        return employerRepository.save(employer);
    }

    @Override
    @Transactional(readOnly = true)
    public long countEmployersByStatus(String status) {
        return employerRepository.countByStatus(status);
    }

    @Override
    @Transactional(readOnly = true)
    public long countTotalEmployers() {
        return employerRepository.count();
    }
}
