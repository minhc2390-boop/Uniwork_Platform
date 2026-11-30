package com.uniwork.repository;

import com.uniwork.entity.FinanceTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Repository quản lý giao dịch thanh toán và hóa đơn gói dịch vụ. */
@Repository
public interface FinanceTransactionRepository extends JpaRepository<FinanceTransaction, Long> {
    List<FinanceTransaction> findAllByOrderByCreatedAtDesc();
    List<FinanceTransaction> findByEmployerIdOrderByCreatedAtDesc(Long employerId);
    List<FinanceTransaction> findByEmployerIdAndStatusOrderByProcessedAtDesc(Long employerId, String status);
    long countByStatus(String status);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM FinanceTransaction t WHERE t.status = 'APPROVED'")
    Long sumApprovedRevenue();
}
