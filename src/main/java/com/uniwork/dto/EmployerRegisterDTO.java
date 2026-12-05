package com.uniwork.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * DTO phục vụ đăng ký tài khoản Doanh nghiệp (COMPANY_ADMIN) kèm hồ sơ công ty
 * và tin tuyển dụng đầu tiên (nếu có) ở trạng thái chờ duyệt PENDING.
 *
 * @author Hùng Anh - Company Admin Portal (Phần Tin Tuyển Dụng)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployerRegisterDTO {

    // Thông tin tài khoản COMPANY_ADMIN
    private String fullName;
    private String username;
    private String email;
    private String phone;
    private String password;
    private String confirmPassword;

    // Thông tin hồ sơ Doanh nghiệp (Employer)
    private String companyName;
    private String address;
    private String website;
    private String description;

    public String getCompanyDescription() {
        return description;
    }

    public void setCompanyDescription(String companyDescription) {
        this.description = companyDescription;
    }
    private String contactEmail;
    private String contactPhone;
    private String companyLogo;

    // Thông tin tin tuyển dụng đầu tiên (tùy chọn, lưu ở trạng thái PENDING nếu có nhập)
    private String jobTitle;
    private String jobDescription;
    private String jobRequirements;
    private String jobBenefits;
    private String salaryRange;
    private String jobLocation;
    private String district;
    private String detailAddress;
    private String jobType;
    private String shiftSchedule;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate deadline;

    private Long categoryId;
}
