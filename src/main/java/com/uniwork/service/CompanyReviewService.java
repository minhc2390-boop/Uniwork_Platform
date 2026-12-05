package com.uniwork.service;

import com.uniwork.entity.CompanyReview;
import com.uniwork.entity.User;

import java.util.List;

/**
 * Service quản lý Đánh giá & Chấm sao Doanh nghiệp (CompanyReview)
 *
 * @author Hùng Anh - Company Admin Portal (Phần Tin Tuyển Dụng)
 */
public interface CompanyReviewService {

    List<CompanyReview> getAllReviews();

    List<CompanyReview> getReviewsByEmployerId(Long employerId);

    long countReviewsByEmployerId(Long employerId);

    CompanyReview saveReview(CompanyReview review);

    CompanyReview createReview(Long employerId,
                               User student,
                               Integer rating,
                               String title,
                               String content,
                               String salaryRating,
                               String environmentRating);
}
