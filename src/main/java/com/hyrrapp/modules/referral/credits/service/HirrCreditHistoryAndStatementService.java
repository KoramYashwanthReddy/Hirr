package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Service governing user-facing transaction history, wallet statements,
 * audit evidence projection, and secure statement exports (Module 72).
 */
public interface HirrCreditHistoryAndStatementService {

    /**
     * Lists paginated, filtered transaction history projected safely for the user.
     */
    Page<CreditTransactionItemDto> getTransactionHistory(
            String walletReference,
            Long companyId,
            CreditTransactionHistoryQueryRequest query,
            Pageable pageable,
            Authentication authentication
    );

    /**
     * Retrieves individual transaction details with permission-governed audit evidence.
     */
    CreditTransactionDetailDto getTransactionDetail(
            String transactionReference,
            Authentication authentication
    );

    /**
     * Generates or retrieves an authoritative statement of wallet activity over a specified period.
     */
    CreditWalletStatementDto generateWalletStatement(
            GenerateCreditStatementRequest request,
            Authentication authentication
    );

    /**
     * Exports transaction statement activity as safe, formula-injection protected CSV content.
     */
    byte[] exportStatementCsv(
            GenerateCreditStatementRequest request,
            Authentication authentication
    );
}

