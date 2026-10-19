package com.hyrrapp.modules.billing.ledger.service;

import com.hyrrapp.modules.billing.entity.*;

import java.math.BigDecimal;

public interface FinancialLedgerPostingService {

    /**
     * Atomically posts an immutable financial ledger entry with concurrency locking and idempotency protection.
     */
    FinancialLedgerEntryEntity postEntry(
            Long billingAccountId,
            FinancialLedgerAccountCategory accountCategory,
            FinancialLedgerEntryType entryType,
            FinancialLedgerDirection direction,
            BigDecimal amount,
            String currency,
            String idempotencyKey,
            String sourceTransactionType,
            String sourceTransactionId,
            String businessReason,
            String postingGroupId,
            Long reversalOfEntryId,
            String actor
    );

    FinancialLedgerEntryEntity recordPaymentReceived(PaymentTransactionEntity payment, String idempotencyKey, String actor);

    FinancialLedgerEntryEntity recordInvoiceSettled(InvoiceEntity invoice, String idempotencyKey, String actor);

    FinancialLedgerEntryEntity recordRefundConfirmed(RefundEntity refund, String idempotencyKey, String actor);

    FinancialLedgerEntryEntity grantCustomerCredit(Long billingAccountId, BigDecimal amount, String currency, String reason, String idempotencyKey, String actor);

    FinancialLedgerEntryEntity applyCustomerCredit(Long billingAccountId, BigDecimal amount, String currency, String targetRef, String idempotencyKey, String actor);

    FinancialLedgerEntryEntity reverseEntry(Long originalEntryId, String reason, String actor);
}
