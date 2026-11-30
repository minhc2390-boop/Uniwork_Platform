package com.uniwork.service;

import com.uniwork.entity.FinanceTransaction;

import java.util.List;

public interface FinanceTransactionService {
    List<FinanceTransaction> getAllTransactionsOrderByCreatedAtDesc();
}
