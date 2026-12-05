package com.uniwork.repository;

import com.uniwork.entity.Employer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository Quản lý Nhà tuyển dụng / Doanh nghiệp
 * @author Hùng Anh - Company Admin Portal (Phần Tin Tuyển Dụng)
 */
@Repository
public interface EmployerRepository extends JpaRepository<Employer, Long> {
    Optional<Employer> findByUserId(Long userId);
    Optional<Employer> findByCompanyNameIgnoreCase(String companyName);
    List<Employer> findByStatusOrderByCompanyNameAsc(String status);
    List<Employer> findAllByOrderByCompanyNameAsc();

    @Query("SELECT e FROM Employer e LEFT JOIN e.user u WHERE UPPER(e.status) = 'APPROVED' " +
           "AND (u IS NULL OR u.role <> com.uniwork.entity.Role.SUPER_ADMIN) ORDER BY e.companyName ASC")
    List<Employer> findAllPublicApprovedEmployers();

    @Query("SELECT COUNT(e) > 0 FROM Employer e LEFT JOIN e.user u WHERE e.id = :id " +
           "AND UPPER(e.status) = 'APPROVED' AND (u IS NULL OR u.role <> com.uniwork.entity.Role.SUPER_ADMIN)")
    boolean isPublicApprovedEmployer(@Param("id") Long id);

    long countByStatus(String status);
}
