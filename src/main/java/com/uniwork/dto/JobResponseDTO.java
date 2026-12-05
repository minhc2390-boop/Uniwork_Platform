package com.uniwork.dto;

import com.uniwork.entity.Employer;
import com.uniwork.entity.JobCategory;
import com.uniwork.entity.JobPosting;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * DTO trả dữ liệu Tin tuyển dụng qua REST API (/api/jobs) và MVC Detail View (/jobs/{id}),
 * tránh serialize hoặc render trực tiếp Entity có quan hệ FetchType.LAZY.
 *
 * @author Hùng Anh - Company Admin Portal (Phần Tin Tuyển Dụng)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobResponseDTO {

    private Long id;
    private String title;
    private String description;
    private String requirements;
    private String benefits;
    private String salaryRange;
    private String location;
    private String jobType;
    private String shiftSchedule;
    private LocalDate deadline;
    private String status;
    private Integer viewCount;
    private LocalDateTime createdAt;

    private Long employerId;
    private String companyName;
    private String companyLogo;
    private String companyDescription;
    private String companyAddress;
    private String companyWebsite;
    private String companyContactEmail;

    private Long categoryId;
    private String categoryName;

    public static JobResponseDTO fromEntity(JobPosting job) {
        if (job == null) {
            return null;
        }
        Employer employer = job.getEmployer();
        JobCategory category = job.getCategory();

        return JobResponseDTO.builder()
                .id(job.getId())
                .title(job.getTitle())
                .description(job.getDescription())
                .requirements(job.getRequirements())
                .benefits(job.getBenefits())
                .salaryRange(job.getSalaryRange())
                .location(job.getLocation())
                .jobType(job.getJobType())
                .shiftSchedule(job.getShiftSchedule())
                .deadline(job.getDeadline())
                .status(job.getStatus())
                .viewCount(job.getViewCount())
                .createdAt(job.getCreatedAt())
                .employerId(employer != null ? employer.getId() : null)
                .companyName(employer != null ? employer.getCompanyName() : null)
                .companyLogo(employer != null ? employer.getCompanyLogo() : null)
                .companyDescription(employer != null ? employer.getDescription() : null)
                .companyAddress(employer != null ? employer.getAddress() : null)
                .companyWebsite(employer != null ? employer.getWebsite() : null)
                .companyContactEmail(employer != null ? employer.getContactEmail() : null)
                .categoryId(category != null ? category.getId() : null)
                .categoryName(category != null ? category.getName() : null)
                .build();
    }
}
