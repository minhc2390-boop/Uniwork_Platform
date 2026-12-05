package com.uniwork.repository;

import com.uniwork.entity.JobPosting;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository Quản lý Tin tuyển dụng
 * @author Hùng Anh - Company Admin Portal (Phần Tin Tuyển Dụng)
 */
@Repository
public interface JobPostingRepository extends JpaRepository<JobPosting, Long> {

    @Query("SELECT j FROM JobPosting j LEFT JOIN j.employer e WHERE j.status = :status " +
           "AND (e IS NULL OR UPPER(e.status) = 'APPROVED') ORDER BY j.createdAt DESC")
    List<JobPosting> findByStatusOrderByCreatedAtDesc(@Param("status") String status);

    @Query(value = "SELECT j FROM JobPosting j LEFT JOIN j.employer e WHERE j.status = :status " +
                   "AND (e IS NULL OR UPPER(e.status) = 'APPROVED') ORDER BY j.createdAt DESC",
           countQuery = "SELECT count(j) FROM JobPosting j LEFT JOIN j.employer e WHERE j.status = :status " +
                        "AND (e IS NULL OR UPPER(e.status) = 'APPROVED')")
    Page<JobPosting> findByStatusOrderByCreatedAtDesc(@Param("status") String status, Pageable pageable);

    @Query("SELECT j FROM JobPosting j LEFT JOIN j.employer e WHERE j.category.id = :categoryId AND j.status = :status " +
           "AND (e IS NULL OR UPPER(e.status) = 'APPROVED')")
    List<JobPosting> findByCategoryIdAndStatus(@Param("categoryId") Long categoryId, @Param("status") String status);

    boolean existsByCategoryId(Long categoryId);

    @Query("SELECT j FROM JobPosting j LEFT JOIN j.employer e WHERE j.jobType = :jobType AND j.status = :status " +
           "AND (e IS NULL OR UPPER(e.status) = 'APPROVED')")
    List<JobPosting> findByJobTypeAndStatus(@Param("jobType") String jobType, @Param("status") String status);

    @Query("SELECT j FROM JobPosting j LEFT JOIN j.employer e WHERE j.status = 'ACTIVE' " +
           "AND (e IS NULL OR UPPER(e.status) = 'APPROVED') AND " +
           "(LOWER(j.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           " LOWER(j.location) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           " LOWER(j.requirements) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    List<JobPosting> searchActiveJobs(@Param("keyword") String keyword);

    @Query(value = "SELECT j FROM JobPosting j LEFT JOIN j.employer e WHERE j.status = 'ACTIVE' " +
           "AND (e IS NULL OR UPPER(e.status) = 'APPROVED') " +
           "AND (:keyword IS NULL OR :keyword = '' OR LOWER(j.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(j.location) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(j.requirements) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND (:categoryId IS NULL OR j.category.id = :categoryId) " +
           "AND (:jobType IS NULL OR :jobType = '' OR j.jobType LIKE CONCAT('%', :jobType, '%'))",
           countQuery = "SELECT count(j) FROM JobPosting j LEFT JOIN j.employer e WHERE j.status = 'ACTIVE' " +
           "AND (e IS NULL OR UPPER(e.status) = 'APPROVED') " +
           "AND (:keyword IS NULL OR :keyword = '' OR LOWER(j.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(j.location) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(j.requirements) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND (:categoryId IS NULL OR j.category.id = :categoryId) " +
           "AND (:jobType IS NULL OR :jobType = '' OR j.jobType LIKE CONCAT('%', :jobType, '%'))")
    Page<JobPosting> searchJobsPaged(@Param("keyword") String keyword,
                                     @Param("categoryId") Long categoryId,
                                     @Param("jobType") String jobType,
                                     Pageable pageable);

    @Query(value = "SELECT j FROM JobPosting j LEFT JOIN j.employer e WHERE j.status = 'ACTIVE' " +
           "AND (e IS NULL OR UPPER(e.status) = 'APPROVED') " +
           "AND (:keyword IS NULL OR :keyword = '' OR LOWER(j.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(j.location) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(j.requirements) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND (:categoryId IS NULL OR j.category.id = :categoryId) " +
           "AND (:jobType IS NULL OR :jobType = '' OR j.jobType LIKE CONCAT('%', :jobType, '%')) " +
           "AND (:level IS NULL OR :level = '' OR LOWER(j.title) LIKE LOWER(CONCAT('%', :level, '%')) OR LOWER(j.requirements) LIKE LOWER(CONCAT('%', :level, '%'))) " +
           "AND (:experience IS NULL OR :experience = '' OR LOWER(j.requirements) LIKE LOWER(CONCAT('%', :experience, '%'))) " +
           "AND (:salary IS NULL OR :salary = '' OR LOWER(j.salaryRange) LIKE LOWER(CONCAT('%', :salary, '%'))) " +
           "AND (:education IS NULL OR :education = '' OR LOWER(j.requirements) LIKE LOWER(CONCAT('%', :education, '%'))) " +
           "AND (:postedAfter IS NULL OR j.createdAt >= :postedAfter)",
           countQuery = "SELECT count(j) FROM JobPosting j LEFT JOIN j.employer e WHERE j.status = 'ACTIVE' " +
           "AND (e IS NULL OR UPPER(e.status) = 'APPROVED') " +
           "AND (:keyword IS NULL OR :keyword = '' OR LOWER(j.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(j.location) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(j.requirements) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND (:categoryId IS NULL OR j.category.id = :categoryId) " +
           "AND (:jobType IS NULL OR :jobType = '' OR j.jobType LIKE CONCAT('%', :jobType, '%')) " +
           "AND (:level IS NULL OR :level = '' OR LOWER(j.title) LIKE LOWER(CONCAT('%', :level, '%')) OR LOWER(j.requirements) LIKE LOWER(CONCAT('%', :level, '%'))) " +
           "AND (:experience IS NULL OR :experience = '' OR LOWER(j.requirements) LIKE LOWER(CONCAT('%', :experience, '%'))) " +
           "AND (:salary IS NULL OR :salary = '' OR LOWER(j.salaryRange) LIKE LOWER(CONCAT('%', :salary, '%'))) " +
           "AND (:education IS NULL OR :education = '' OR LOWER(j.requirements) LIKE LOWER(CONCAT('%', :education, '%'))) " +
           "AND (:postedAfter IS NULL OR j.createdAt >= :postedAfter)")
    Page<JobPosting> searchJobsPagedAdvance(@Param("keyword") String keyword,
                                            @Param("categoryId") Long categoryId,
                                            @Param("jobType") String jobType,
                                            @Param("level") String level,
                                            @Param("experience") String experience,
                                            @Param("salary") String salary,
                                            @Param("education") String education,
                                            @Param("postedAfter") java.time.LocalDateTime postedAfter,
                                            Pageable pageable);

    @Query("SELECT j FROM JobPosting j LEFT JOIN j.employer e WHERE j.status = :status " +
           "AND (e IS NULL OR UPPER(e.status) = 'APPROVED') ORDER BY j.createdAt DESC LIMIT 6")
    List<JobPosting> findTop6ByStatusOrderByCreatedAtDesc(@Param("status") String status);

    List<JobPosting> findByEmployerId(Long employerId);

    // =========================================================================
    // CÁC HÀM TRUY VẤN DÀNH CHO COMPANY ADMIN (HÙNG ANH)
    // =========================================================================

    List<JobPosting> findByEmployerIdOrderByCreatedAtDesc(Long employerId);

    List<JobPosting> findByEmployerIdAndStatusOrderByCreatedAtDesc(Long employerId, String status);

    Optional<JobPosting> findByIdAndEmployerId(Long id, Long employerId);

    long countByEmployerId(Long employerId);

    long countByEmployerIdAndStatus(Long employerId, String status);

    long countByEmployerIdAndCreatedAtGreaterThanEqual(Long employerId, LocalDateTime from);

    @Query("SELECT j FROM JobPosting j WHERE j.employer.id = :employerId AND " +
           "(LOWER(j.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           " LOWER(j.location) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           " LOWER(j.shiftSchedule) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    List<JobPosting> searchEmployerJobs(@Param("employerId") Long employerId, @Param("keyword") String keyword);
}
