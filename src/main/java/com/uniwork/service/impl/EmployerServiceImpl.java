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
import com.uniwork.repository.UserRepository;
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
    private final UserRepository userRepository;
    private final JobCategoryRepository jobCategoryRepository;
    private final JobPostingRepository jobPostingRepository;

    @Override
    public Employer registerEmployerAccount(EmployerRegisterDTO form, String resolvedLogoUrl) {
        // 1. Tạo tài khoản đại diện (COMPANY_ADMIN)
        User newUser = User.builder()
                .fullName(form.getFullName().trim())
                .username(form.getUsername().trim())
                .email(form.getEmail().trim().toLowerCase())
                .phone(form.getPhone() != null && !form.getPhone().isBlank() ? form.getPhone().trim() : null)
                .password(form.getPassword())
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build();
        User savedUser = userService.registerUser(newUser);

        // 2. Tạo hồ sơ Doanh nghiệp ở trạng thái PENDING chờ Super Admin duyệt
        String fullAddress = buildCanThoAddress(form.getDetailAddress(), form.getDistrict());
        Employer employer = Employer.builder()
                .companyName(form.getCompanyName().trim())
                .website(form.getWebsite() != null && !form.getWebsite().isBlank() ? form.getWebsite().trim() : null)
                .address(fullAddress)
                .description(form.getDescription() != null && !form.getDescription().isBlank()
                        ? form.getDescription().trim()
                        : "Đơn vị tuyển dụng sinh viên tại TP. Cần Thơ")
                .companyLogo(resolvedLogoUrl)
                .contactEmail(savedUser.getEmail())
                .contactPhone(savedUser.getPhone())
                .status("PENDING")
                .user(savedUser)
                .build();
        Employer savedEmployer = employerRepository.save(employer);

        savedUser.setCompany(savedEmployer);
        userRepository.save(savedUser);

        // 3. Nếu bật tùy chọn đăng ngay tin đầu tiên -> lưu JobPosting (PENDING)
        if (form.isPostFirstJob()) {
            String jobDistrict = (form.getJobDistrict() != null && !form.getJobDistrict().isBlank())
                    ? form.getJobDistrict()
                    : form.getDistrict();

            JobPosting firstJob = JobPosting.builder()
                    .title(form.getJobTitle().trim())
                    .description(form.getJobDescription().trim())
                    .requirements(form.getJobRequirements() != null ? form.getJobRequirements().trim() : "")
                    .benefits(form.getJobBenefits() != null ? form.getJobBenefits().trim() : "")
                    .salaryRange(form.getSalaryRange() != null && !form.getSalaryRange().isBlank()
                            ? form.getSalaryRange().trim()
                            : "Thỏa thuận")
                    .location(buildCanThoAddress(null, jobDistrict))
                    .jobType(form.getJobType() != null && !form.getJobType().isBlank()
                            ? form.getJobType().trim()
                            : "Part-time (Bán thời gian)")
                    .shiftSchedule(form.getShiftSchedule() != null && !form.getShiftSchedule().isBlank()
                            ? form.getShiftSchedule().trim()
                            : "Ca xoay linh hoạt (Đăng ký theo lịch học sinh viên)")
                    .deadline(form.getDeadline() != null ? form.getDeadline() : LocalDate.now().plusDays(30))
                    .status("PENDING")
                    .viewCount(0)
                    .createdAt(LocalDateTime.now())
                    .employer(savedEmployer)
                    .build();

            if (form.getCategoryId() != null) {
                JobCategory category = jobCategoryRepository.findById(form.getCategoryId()).orElse(null);
                firstJob.setCategory(category);
            }
            jobPostingRepository.save(firstJob);
            log.info("Doanh nghiệp '{}' đã đăng kèm tin tuyển dụng đầu tiên (PENDING): {}",
                    savedEmployer.getCompanyName(), firstJob.getTitle());
        }

        return savedEmployer;
    }

    private String buildCanThoAddress(String detailAddress, String district) {
        String dist = (district != null && !district.isBlank()) ? district.trim() : "Quận Ninh Kiều";
        if (detailAddress != null && !detailAddress.isBlank()) {
            String detail = detailAddress.trim();
            return detail.toLowerCase().contains("cần thơ") ? detail : detail + ", " + dist + ", TP. Cần Thơ";
        }
        return dist + ", TP. Cần Thơ";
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
                    log.info("Khởi tạo hồ sơ doanh nghiệp mới cho tài khoản Company Admin: {}", user.getUsername());
                    String companyName = (user.getFullName() != null && !user.getFullName().trim().isEmpty())
                            ? user.getFullName().trim()
                            : "Doanh nghiệp của " + user.getUsername();
                    Employer newEmployer = Employer.builder()
                            .companyName(companyName)
                            .address("TP. Cần Thơ")
                            .contactEmail(user.getEmail())
                            .contactPhone(user.getPhone())
                            .description("Đơn vị tuyển dụng sinh viên làm thêm và thực tập tại TP. Cần Thơ")
                            .status("APPROVED")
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
        log.info("Super Admin đã DUYỆT hồ sơ doanh nghiệp: {} (ID: {})", employer.getCompanyName(), id);
        return employerRepository.save(employer);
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
