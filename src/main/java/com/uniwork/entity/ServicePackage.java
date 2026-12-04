package com.uniwork.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * Entity Gói Dịch Vụ Tuyển Dụng (lưu DB thật, mặc định rỗng khi chưa cấu hình).
 */
@Entity
@Table(name = "service_packages")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ServicePackage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Nationalized
    @Column(nullable = false, length = 120)
    private String name;

    @Nationalized
    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private Long price;

    @Column(nullable = false)
    private Integer jobQuota;

    @Column(nullable = false)
    private Integer durationDays;

    @Builder.Default
    @Column(nullable = false)
    private Boolean active = true;

    @Builder.Default
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
