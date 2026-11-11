package com.hyrrapp.modules.referral.funding.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.referral.funding.dto.*;
import com.hyrrapp.modules.referral.funding.enums.FundingTransactionStatus;
import com.hyrrapp.modules.referral.funding.service.CompanyReferralFundingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/companies/{companyId}/referral-funding")
@RequiredArgsConstructor
public class CompanyReferralFundingController {

    private final CompanyReferralFundingService fundingService;

    @GetMapping("/account")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CompanyReferralFundingAccountDto>> getFundingAccount(
            @PathVariable Long companyId,
            @RequestParam(required = false, defaultValue = "USD") String currency,
            Authentication authentication) {

        CompanyReferralFundingAccountDto account = fundingService.getOrCreateFundingAccount(companyId, currency, authentication);
        return ResponseEntity.ok(ApiResponse.success("Company referral funding account retrieved", account));
    }

    @GetMapping("/balance")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CompanyReferralBalanceDto>> getFundingBalance(
            @PathVariable Long companyId,
            @RequestParam(required = false, defaultValue = "USD") String currency,
            Authentication authentication) {

        CompanyReferralBalanceDto balance = fundingService.getFundingBalance(companyId, currency, authentication);
        return ResponseEntity.ok(ApiResponse.success("Authoritative referral funding balance retrieved", balance));
    }

    @PostMapping("/transactions")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyReferralFundingTransactionDto>> initiateFunding(
            @PathVariable Long companyId,
            @Valid @RequestBody InitiateFundingRequest request,
            Authentication authentication) {

        CompanyReferralFundingTransactionDto tx = fundingService.initiateFundingTransaction(companyId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Funding transaction initiated successfully", tx));
    }

    @PostMapping("/transactions/{transactionReference}/confirm")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyReferralFundingTransactionDto>> confirmFunding(
            @PathVariable Long companyId,
            @PathVariable String transactionReference,
            @Valid @RequestBody ConfirmFundingRequest request,
            Authentication authentication) {

        CompanyReferralFundingTransactionDto tx = fundingService.confirmFundingTransaction(companyId, transactionReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Funding transaction verified and account credited successfully", tx));
    }

    @PostMapping("/transactions/{transactionReference}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyReferralFundingTransactionDto>> cancelFunding(
            @PathVariable Long companyId,
            @PathVariable String transactionReference,
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication) {

        String reason = body != null ? body.get("reason") : null;
        CompanyReferralFundingTransactionDto tx = fundingService.cancelFundingTransaction(companyId, transactionReference, reason, authentication);
        return ResponseEntity.ok(ApiResponse.success("Funding transaction cancelled", tx));
    }

    @GetMapping("/transactions/{transactionReference}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CompanyReferralFundingTransactionDto>> getTransaction(
            @PathVariable Long companyId,
            @PathVariable String transactionReference,
            Authentication authentication) {

        CompanyReferralFundingTransactionDto tx = fundingService.getTransaction(companyId, transactionReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Funding transaction retrieved", tx));
    }

    @GetMapping("/transactions")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<PageResponse<CompanyReferralFundingTransactionDto>>> getTransactionHistory(
            @PathVariable Long companyId,
            @RequestParam(required = false) FundingTransactionStatus status,
            @RequestParam(required = false) String currency,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            Authentication authentication) {

        Pageable pageable = PageRequest.of(page, Math.min(size, 100));
        Page<CompanyReferralFundingTransactionDto> paged = fundingService.getTransactionHistory(
                companyId, status, currency, startDate, endDate, pageable, authentication);

        PageResponse<CompanyReferralFundingTransactionDto> response = PageResponse.of(paged);
        return ResponseEntity.ok(ApiResponse.success("Funding transaction history retrieved", response));
    }

    @PostMapping("/adjustments")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<CompanyReferralFundingAccountDto>> adjustBalance(
            @PathVariable Long companyId,
            @Valid @RequestBody AdjustBalanceRequest request,
            Authentication authentication) {

        CompanyReferralFundingAccountDto updated = fundingService.adjustBalance(companyId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Account balance adjusted successfully", updated));
    }
}

