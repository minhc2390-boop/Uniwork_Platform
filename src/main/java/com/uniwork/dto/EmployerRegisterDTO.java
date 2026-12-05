package com.uniwork.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * DTO gom toàn bộ dữ liệu Form Đăng Ký Nhà Tuyển Dụng (3 phần)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployerRegisterDTO {

    // Phần 1: Tài khoản người đại diện
    private String fullName;
    private String username;
    private String email;
    private String phone;
    private String password;
    private String confirmPassword;

    // Phần 2: Hồ sơ công ty gửi lên sàn
    private String companyName;
    private String website;
    @Builder.Default
    private String district = "Quận Ninh Kiều";
    private String detailAddress;
    private String description;
    private String companyLogo;

    // Phần 3: Tùy chọn đăng ngay tin tuyển dụng đầu tiên
    @Builder.Default
    private boolean postFirstJob = false;
    private String jobTitle;
    private Long categoryId;
    @Builder.Default
    private String jobType = "Part-time (Bán thời gian)";
    private String salaryRange;
    private String shiftSchedule;
    @Builder.Default
    private String jobDistrict = "Quận Ninh Kiều";
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @Builder.Default
    private LocalDate deadline = LocalDate.now().plusDays(30);
    private String jobDescription;
    private String jobRequirements;
    private String jobBenefits;
}
