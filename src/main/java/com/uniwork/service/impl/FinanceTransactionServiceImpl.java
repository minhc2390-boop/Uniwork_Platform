package com.uniwork.service.impl;

import com.uniwork.entity.FinanceTransaction;
import com.uniwork.repository.FinanceTransactionRepository;
import com.uniwork.service.FinanceTransactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FinanceTransactionServiceImpl implements FinanceTransactionService {

    private final FinanceTransactionRepository financeTransactionRepository;

    @Override
    public List<FinanceTransaction> getAllTransactionsOrderByCreatedAtDesc() {
        return financeTransactionRepository.findAllByOrderByCreatedAtDesc();
    }
}
