package com.hyrrapp.modules.referral.funding.service;

import com.hyrrapp.modules.referral.funding.dto.*;
import com.hyrrapp.modules.referral.funding.enums.FundingTransactionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface CompanyReferralFundingService {

    CompanyReferralFundingAccountDto getOrCreateFundingAccount(Long companyId, String currency, Authentication authentication);

    CompanyReferralBalanceDto getFundingBalance(Long companyId, String currency, Authentication authentication);

    CompanyReferralFundingTransactionDto initiateFundingTransaction(Long companyId, InitiateFundingRequest request, Authentication authentication);

    CompanyReferralFundingTransactionDto confirmFundingTransaction(Long companyId, String transactionReference, ConfirmFundingRequest request, Authentication authentication);

    CompanyReferralFundingTransactionDto cancelFundingTransaction(Long companyId, String transactionReference, String reason, Authentication authentication);

    CompanyReferralFundingTransactionDto getTransaction(Long companyId, String transactionReference, Authentication authentication);

    Page<CompanyReferralFundingTransactionDto> getTransactionHistory(
            Long companyId,
            FundingTransactionStatus status,
            String currency,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable,
            Authentication authentication);

    CompanyReferralFundingAccountDto adjustBalance(Long companyId, AdjustBalanceRequest request, Authentication authentication);

    // Module 38 Preparation Interface: Campaign Budget Allocation & Reservation
    void reserveFunds(Long companyId, String currency, BigDecimal amount, String reservationReference);

    void releaseReservation(Long companyId, String currency, BigDecimal amount, String reservationReference);
}

