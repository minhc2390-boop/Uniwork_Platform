package com.uniwork.service.impl;

import com.uniwork.entity.CompanyReview;
import com.uniwork.entity.Employer;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.repository.CompanyReviewRepository;
import com.uniwork.service.CompanyReviewService;
import com.uniwork.service.EmployerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Triển khai nghiệp vụ Đánh giá & Chấm sao Doanh nghiệp
 *
 * @author Hùng Anh - Company Admin Portal (Phần Tin Tuyển Dụng)
 */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class CompanyReviewServiceImpl implements CompanyReviewService {

    private final CompanyReviewRepository companyReviewRepository;
    private final EmployerService employerService;

    @Override
    @Transactional(readOnly = true)
    public List<CompanyReview> getAllReviews() {
        return companyReviewRepository.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyReview> getReviewsByEmployerId(Long employerId) {
        return companyReviewRepository.findByEmployerIdOrderByCreatedAtDesc(employerId);
    }

    @Override
    @Transactional(readOnly = true)
    public long countReviewsByEmployerId(Long employerId) {
        return companyReviewRepository.countByEmployerId(employerId);
    }

    @Override
    public CompanyReview saveReview(CompanyReview review) {
        return companyReviewRepository.save(review);
    }

    @Override
    public CompanyReview createReview(Long employerId,
                                      User student,
                                      Integer rating,
                                      String title,
                                      String content,
                                      String salaryRating,
                                      String environmentRating) {
        if (student == null) {
            throw new IllegalArgumentException("Vui lòng đăng nhập để gửi đánh giá!");
        }
        if (student.getRole() != Role.STUDENT) {
            throw new IllegalArgumentException("Chỉ tài khoản Sinh viên (STUDENT) mới có quyền gửi đánh giá doanh nghiệp!");
        }
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Tiêu đề đánh giá không được để trống!");
        }
        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("Nội dung đánh giá không được để trống!");
        }

        Employer employer = employerService.getEmployerById(employerId);
        if (!"APPROVED".equalsIgnoreCase(employer.getStatus())) {
            throw new IllegalStateException("Doanh nghiệp chưa được duyệt hoặc đang bị khóa, không thể gửi đánh giá!");
        }
        if (employer.getUser() != null && employer.getUser().getId() != null
                && employer.getUser().getId().equals(student.getId())) {
            throw new IllegalArgumentException("Không thể tự đánh giá doanh nghiệp của chính mình!");
        }

        int normalizedRating = rating != null ? Math.min(5, Math.max(1, rating)) : 5;

        CompanyReview review = CompanyReview.builder()
                .employer(employer)
                .student(student)
                .studentName(student.getFullName() != null && !student.getFullName().isBlank()
                        ? student.getFullName().trim()
                        : student.getUsername())
                .rating(normalizedRating)
                .title(title.trim())
                .content(content.trim())
                .salaryRating(salaryRating)
                .environmentRating(environmentRating)
                .verifiedStudent(true)
                .build();

        CompanyReview saved = companyReviewRepository.save(review);
        log.info("Sinh viên '{}' đã gửi đánh giá cho doanh nghiệp '{}' ({} sao)",
                student.getUsername(), employer.getCompanyName(), normalizedRating);
        return saved;
    }
}
