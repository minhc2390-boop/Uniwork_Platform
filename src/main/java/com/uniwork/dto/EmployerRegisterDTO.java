package com.uniwork.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

// DTO hứng dữ liệu riêng cho nhà tuyển dụng
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployerRegisterDTO {
    // thông tin tài khoản đại diện
    private String fullName;
    private String username;
    private String email;
    private String phone;
    private String password;
    private String confirmPassword;

    // Thông tin doanh nghiệp đăng ký với sàn
    private String companyName;
    private String address;
    private String website;
    private String contactEmail;
    private String contactPhone;
    private String companyDescription;
}
