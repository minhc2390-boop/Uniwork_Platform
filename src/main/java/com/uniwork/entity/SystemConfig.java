package com.uniwork.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Entity lưu cấu hình vận hành hệ thống của Super Admin (SystemConfig)
 */
@Entity
@Table(name = "system_configs")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Builder.Default
    @Column(nullable = false, length = 200)
    private String siteName = "JOB PORTAL - Cổng Tuyển Dụng Sinh Viên Cần Thơ";

    @Builder.Default
    @Column(nullable = false, length = 200)
    private String managingOrganization = "Trường Cao Đẳng FPT Polytechnic Cần Thơ";

    @Builder.Default
    @Column(nullable = false, length = 120)
    private String supportEmail = "hotro@jobportal.cantho.vn";

    @Builder.Default
    @Column(nullable = false, length = 50)
    private String hotline = "0292.7300.888";

    @Builder.Default
    @Column(nullable = false, length = 300)
    private String officeAddress = "Số 288, Đường Nguyễn Văn Cừ Nối Dài, Quận Ninh Kiều, TP. Cần Thơ";

    @Builder.Default
    @Column(nullable = false, length = 30)
    private String siteStatus = "ONLINE"; // ONLINE, MAINTENANCE

    @Builder.Default
    @Column(nullable = false)
    private Integer jobsPerPage = 10;

    @Builder.Default
    @Column(nullable = false)
    private Integer jobExpiryDays = 30;

    @Builder.Default
    @Column(nullable = false)
    private Boolean requireCompanyApproval = true;

    @Builder.Default
    @Column(nullable = false)
    private Boolean enableOneClickLock = true;

    @Builder.Default
    @Column(columnDefinition = "NVARCHAR(MAX)")
    private String blacklistKeywords = "thu phí đồng phục, đặt cọc hồ sơ, làm giàu online, đa cấp, gõ văn bản 15 triệu, đầu tư sinh lời";

    @Builder.Default
    @Column(nullable = false)
    private Integer sessionTimeoutMinutes = 60;

    @Builder.Default
    @Column(nullable = false)
    private Integer minPasswordLength = 6;

    @Builder.Default
    @Column(nullable = false)
    private Boolean enableAdminAuditLog = true;

    @Builder.Default
    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();
}
