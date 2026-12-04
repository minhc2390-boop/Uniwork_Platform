package com.uniwork.service.impl;

import com.uniwork.entity.FinanceTransaction;
import com.uniwork.entity.ServicePackage;
import com.uniwork.repository.FinanceTransactionRepository;
import com.uniwork.repository.JobPostingRepository;
import com.uniwork.service.FinanceTransactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FinanceTransactionServiceImpl implements FinanceTransactionService {

    private static final DateTimeFormatter EXPIRY_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final FinanceTransactionRepository financeTransactionRepository;
    private final JobPostingRepository jobPostingRepository;

    @Override
    public List<FinanceTransaction> getAllTransactionsOrderByCreatedAtDesc() {
        return financeTransactionRepository.findAllByOrderByCreatedAtDesc();
    }

    @Override
    public EmployerSubscriptionSummary getEmployerSubscriptionSummary(Long employerId) {
        if (employerId == null) {
            return emptySubscriptionSummary();
        }

        List<FinanceTransaction> approvedTx = financeTransactionRepository
                .findByEmployerIdAndStatusOrderByProcessedAtDesc(employerId, "APPROVED");
        if (approvedTx.isEmpty()) {
            return emptySubscriptionSummary();
        }

        FinanceTransaction currentTx = approvedTx.get(0);
        ServicePackage activePkg = currentTx.getServicePackage();
        if (activePkg == null) {
            return emptySubscriptionSummary();
        }

        LocalDateTime startTime = currentTx.getProcessedAt() != null
                ? currentTx.getProcessedAt()
                : currentTx.getCreatedAt();
        int totalQuota = activePkg.getJobQuota() != null ? Math.max(0, activePkg.getJobQuota()) : 0;
        int durationDays = activePkg.getDurationDays() != null ? Math.max(0, activePkg.getDurationDays()) : 0;

        LocalDateTime expiresAt = (startTime != null && durationDays > 0)
                ? startTime.plusDays(durationDays)
                : null;
        boolean expired = expiresAt == null || LocalDateTime.now().isAfter(expiresAt);
        String expiryText = expiresAt != null ? expiresAt.format(EXPIRY_FORMAT) : "—";

        long usedQuota = startTime != null
                ? jobPostingRepository.countByEmployerIdAndCreatedAtGreaterThanEqual(employerId, startTime)
                : 0L;
        int remainingQuota = expired ? 0 : (int) Math.max(0L, (long) totalQuota - usedQuota);

        String packageName = (currentTx.getPackageName() != null && !currentTx.getPackageName().isBlank())
                ? currentTx.getPackageName()
                : activePkg.getName();

        return new EmployerSubscriptionSummary(
                true,
                packageName,
                totalQuota,
                usedQuota,
                remainingQuota,
                expired,
                expiryText);
    }

    private EmployerSubscriptionSummary emptySubscriptionSummary() {
        return new EmployerSubscriptionSummary(false, "Chưa đăng ký gói", 0, 0L, 0, false, "—");
    }
}
