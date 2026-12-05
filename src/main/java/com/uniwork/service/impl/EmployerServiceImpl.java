package com.uniwork.service.impl;

import com.uniwork.dto.EmployerRegisterDTO;
import com.uniwork.entity.Employer;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.exception.ResourceNotFoundException;
import com.uniwork.repository.EmployerRepository;
import com.uniwork.service.EmployerService;
import com.uniwork.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Xử lý nghiệp vụ Doanh nghiệp / Nhà tuyển dụng
 * 
 * @author Hùng Anh - Company Admin Portal (Phần Tin Tuyển Dụng)
 */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class EmployerServiceImpl implements EmployerService {

    private final EmployerRepository employerRepository;
    private final UserService userService;

    @Override
    public Employer registerEmployerAccount(EmployerRegisterDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("Dữ liệu đăng ký không hợp lệ");
        }
        String fullName = requireNonBlank(dto.getFullName(), "Vui lòng nhập họ và tên người đại diện!");
        String username = requireNonBlank(dto.getUsername(), "Vui lòng nhập tên đăng nhập!");
        String email = requireNonBlank(dto.getEmail(), "Vui lòng nhập email đăng nhập!").toLowerCase();
        String password = dto.getPassword();
        String companyName = requireNonBlank(dto.getCompanyName(), "Vui lòng nhập tên doanh nghiệp!");
        String address = requireNonBlank(dto.getAddress(), "Vui lòng nhập địa chỉ doanh nghiệp!");

        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Mật khẩu phải có ít nhất 6 ký tự!");
        }
        if (!password.equals(dto.getConfirmPassword())) {
            throw new IllegalArgumentException("Mật khẩu xác nhận không trùng khớp!");
        }

        // Tạo tài khoản User với vai trò COMPANY_ADMIN
        User newUser = User.builder()
                .fullName(fullName)
                .username(username)
                .email(email)
                .phone(trimToNull(dto.getPhone()))
                .password(password)
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build();
        User savedUser = userService.registerUser(newUser);

        // tạo hồ sơ doanh nghiệp ở trạng thái PENDING chờ Admin tổng duyệt
        String contactEmail = trimToNull(dto.getContactEmail());
        String contactPhone = trimToNull(dto.getContactPhone());
        String companyDesc = trimToNull(dto.getCompanyDescription());

        Employer employer = Employer.builder()
                .companyName(companyName)
                .address(address)
                .website(trimToNull(dto.getWebsite()))
                .contactEmail(contactEmail != null ? contactEmail.toLowerCase() : savedUser.getEmail())
                .contactPhone(contactPhone != null ? contactPhone : savedUser.getPhone())
                .description(companyDesc != null ? companyDesc
                        : "Đơn vị tuyển dụng sinh viên làm thêm và thực tập tại TP. Cần Thơ")
                .status("PENDING")
                .user(savedUser)
                .build();
        Employer savedEmployer = employerRepository.save(employer);

        // gắn 2 chiều để user.getCompany() dùng được
        savedUser.setCompany(savedEmployer);
        userService.saveUser(savedUser);

        log.info("Đã tiếp nhận hồ sơ đăng ký Nhà tuyển dụng '{}' (Employer ID: {}, trạng thái PENDING)",
                savedEmployer.getCompanyName(), savedEmployer.getId());
        return savedEmployer;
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
    public List<Employer> getPublicApprovedEmployers() {
        return employerRepository.findAllPublicApprovedEmployers();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isPublicApprovedEmployer(Long id) {
        return id != null && employerRepository.isPublicApprovedEmployer(id);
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
        Employer approved = employerRepository.save(employer);

        log.info("Super Admin đã duyệt hồ sơ của doanh nghiệp: {} (ID: {})", approved.getCompanyName(), id);
        return approved;
    }

    @Override
    public Employer lockEmployer(Long id) {
        Employer employer = getEmployerById(id);
        employer.setStatus("LOCKED");
        log.warn("Super Admin đã khóa doanh nghiệp vi phạm / nghi đa cấp: {} (ID: {})", employer.getCompanyName(), id);
        return employerRepository.save(employer);
    }

    @Override
    public Employer unlockEmployer(Long id) {
        Employer employer = getEmployerById(id);
        employer.setStatus("APPROVED");
        log.info("Super Admin đã mở khóa doanh nghiệp: {} (ID: {})", employer.getCompanyName(), id);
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

    private String requireNonBlank(String value, String message) {
        String cleaned = trimToNull(value);
        if (cleaned == null) {
            throw new IllegalArgumentException(message);
        }
        return cleaned;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
