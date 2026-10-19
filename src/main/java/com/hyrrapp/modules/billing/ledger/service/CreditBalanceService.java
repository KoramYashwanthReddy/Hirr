package com.hyrrapp.modules.billing.ledger.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.billing.dto.ledger.ApplyCreditRequestDto;
import com.hyrrapp.modules.billing.dto.ledger.ApplyCreditResultDto;
import com.hyrrapp.modules.billing.dto.ledger.CreditBalanceResponseDto;
import com.hyrrapp.modules.billing.dto.ledger.FinancialLedgerEntryResponseDto;
import org.springframework.security.core.Authentication;

public interface CreditBalanceService {

    /**
     * Retrieves the available credit balance for an authorized billing account.
     */
    CreditBalanceResponseDto getBalance(Long billingAccountId, String currency, Authentication auth);

    /**
     * Retrieves paginated financial ledger history for an authorized billing account.
     */
    PageResponse<FinancialLedgerEntryResponseDto> getLedgerHistory(Long billingAccountId, int page, int size, Authentication auth);

    /**
     * Applies customer credit towards an invoice or checkout session with concurrency protection.
     */
    ApplyCreditResultDto applyCredit(ApplyCreditRequestDto request, Authentication auth);
}
