package com.uniwork.service;

import com.uniwork.entity.FinanceTransaction;

import java.util.List;

public interface FinanceTransactionService {
    List<FinanceTransaction> getAllTransactionsOrderByCreatedAtDesc();

    /**
     * Tóm tắt trạng thái gói dịch vụ tuyển dụng đang hiệu lực của một doanh nghiệp.
     */
    EmployerSubscriptionSummary getEmployerSubscriptionSummary(Long employerId);

    record EmployerSubscriptionSummary(
            boolean hasApprovedPackage,
            String packageName,
            int totalQuota,
            long usedQuota,
            int remainingQuota,
            boolean expired,
            String expiryDateText
    ) {
        public boolean canPostNewJob() {
            return hasApprovedPackage && !expired && remainingQuota > 0;
        }

        public boolean hasActiveNonExpiredPackage() {
            return hasApprovedPackage && !expired;
        }
    }
}
