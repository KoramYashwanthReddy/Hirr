package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Authoritative ledger service for recording immutable Hirr Credits transactions
 * and enforcing atomic balance integrity (Module 61).
 *
 * Immutability: Committed ledger entries cannot be updated or deleted. Corrections
 * and reversals are executed through explicitly linked compensating transactions.
 */
public interface HirrCreditLedgerService {

    /**
     * Atomically records an immutable ledger transaction and updates the associated wallet balance.
     */
    HirrCreditLedgerTransactionDto recordTransaction(
            RecordLedgerTransactionRequest request,
            Authentication authentication
    );

    /**
     * Records an authorized administrative adjustment (credit or debit) with full audit trail.
     */
    HirrCreditLedgerTransactionDto recordAdminAdjustment(
            AdminCreditAdjustmentRequest request,
            Authentication authentication
    );

    /**
     * Records an authorized reconciliation correction with full audit trail.
     */
    HirrCreditLedgerTransactionDto recordReconciliationCorrection(
            ReconciliationCorrectionRequest request,
            Authentication authentication
    );

    /**
     * Retrieves an immutable ledger transaction by its unique reference.
     */
    HirrCreditLedgerTransactionDto getTransactionByReference(
            String transactionReference,
            Authentication authentication
    );

    /**
     * Queries paginated, filtered transaction history for a specific wallet.
     */
    Page<HirrCreditLedgerTransactionDto> getWalletTransactions(
            String walletReference,
            LedgerTransactionFilterRequest filter,
            Pageable pageable,
            Authentication authentication
    );

    /**
     * Retrieves an authoritative balance and transaction summary for a wallet.
     */
    HirrCreditLedgerSummaryDto getWalletSummary(
            String walletReference,
            Authentication authentication
    );
}

