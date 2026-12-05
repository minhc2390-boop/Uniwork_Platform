package com.uniwork.repository;

import com.uniwork.entity.CompanyReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CompanyReviewRepository extends JpaRepository<CompanyReview, Long> {
    List<CompanyReview> findByEmployerIdOrderByCreatedAtDesc(Long employerId);
    List<CompanyReview> findTop3ByOrderByCreatedAtDesc();

    @Query("SELECT r FROM CompanyReview r LEFT JOIN r.employer e " +
           "WHERE e IS NULL OR UPPER(e.status) = 'APPROVED' ORDER BY r.createdAt DESC LIMIT 3")
    List<CompanyReview> findTop3PublicOrderByCreatedAtDesc();

    long countByEmployerId(Long employerId);
}
