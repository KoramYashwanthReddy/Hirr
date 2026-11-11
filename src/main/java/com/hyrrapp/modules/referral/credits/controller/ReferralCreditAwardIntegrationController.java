package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.service.ReferralCreditAwardIntegrationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller exposing Module 57 Authoritative Credit Award Issuance,
 * Maturation, Reversal, Account Position, and Credit Transaction Ledger Endpoints.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referral-credits-integration")
@RequiredArgsConstructor
public class ReferralCreditAwardIntegrationController {

    private final ReferralCreditAwardIntegrationService creditAwardIntegrationService;

    @PostMapping("/awards")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<ReferralCreditAwardDto>> issueCreditAward(
            @Valid @RequestBody IssueReferralCreditAwardRequest request,
            Authentication authentication
    ) {
        ReferralCreditAwardDto dto = creditAwardIntegrationService.issueCreditAward(request, authentication);
        return ResponseEntity.status(dto.isIdempotentReplay() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(ApiResponse.success("Referral credit award processed successfully", dto));
    }

    @PostMapping("/awards/mature")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<ReferralCreditAwardDto>> maturePendingCreditAward(
            @Valid @RequestBody MatureReferralCreditAwardRequest request,
            Authentication authentication
    ) {
        ReferralCreditAwardDto dto = creditAwardIntegrationService.maturePendingCreditAward(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral credit award matured to AVAILABLE", dto));
    }

    @PostMapping("/awards/reverse")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<ReferralCreditAwardDto>> reverseOrCancelCreditAward(
            @Valid @RequestBody ReverseReferralCreditAwardRequest request,
            Authentication authentication
    ) {
        ReferralCreditAwardDto dto = creditAwardIntegrationService.reverseOrCancelCreditAward(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral credit award reversal processed", dto));
    }

    @PostMapping("/admin/adjustments")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<HirrCreditLedgerTransactionDto>> recordAdminCreditAdjustment(
            @Valid @RequestBody AdminCreditAdjustmentRequest request,
            Authentication authentication
    ) {
        HirrCreditLedgerTransactionDto dto = creditAwardIntegrationService.recordAdminCreditAdjustment(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Administrative credit adjustment recorded", dto));
    }

    @GetMapping("/awards/{creditAwardReference}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCreditAwardDto>> getCreditAwardByReference(
            @PathVariable String creditAwardReference,
            Authentication authentication
    ) {
        ReferralCreditAwardDto dto = creditAwardIntegrationService.getCreditAwardByReference(creditAwardReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral credit award retrieved", dto));
    }

    @GetMapping("/awards/submission/{referralSubmissionId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ReferralCreditAwardDto>>> listCreditAwardsBySubmission(
            @PathVariable Long referralSubmissionId,
            Authentication authentication
    ) {
        List<ReferralCreditAwardDto> awards = creditAwardIntegrationService
                .listCreditAwardsBySubmission(referralSubmissionId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral submission credit awards retrieved", awards));
    }

    @GetMapping("/awards/company/{companyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<List<ReferralCreditAwardDto>>> listCompanyCreditAwards(
            @PathVariable Long companyId,
            Authentication authentication
    ) {
        List<ReferralCreditAwardDto> awards = creditAwardIntegrationService
                .listCompanyCreditAwards(companyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Company referral credit awards retrieved", awards));
    }

    @GetMapping("/awards/user/{userId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ReferralCreditAwardDto>>> listUserCreditAwards(
            @PathVariable Long userId,
            Authentication authentication
    ) {
        List<ReferralCreditAwardDto> awards = creditAwardIntegrationService
                .listUserCreditAwards(userId, authentication);
        return ResponseEntity.ok(ApiResponse.success("User referral credit awards retrieved", awards));
    }

    @GetMapping("/positions/individual/{userId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<HirrCreditAccountPositionDto>> getIndividualAccountPosition(
            @PathVariable Long userId,
            Authentication authentication
    ) {
        HirrCreditAccountPositionDto dto = creditAwardIntegrationService.getAccountPosition(
                HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT,
                userId,
                null,
                authentication
        );
        return ResponseEntity.ok(ApiResponse.success("Individual Hirr Credits account position retrieved", dto));
    }

    @GetMapping("/positions/company/{companyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<HirrCreditAccountPositionDto>> getCompanyAccountPosition(
            @PathVariable Long companyId,
            Authentication authentication
    ) {
        HirrCreditAccountPositionDto dto = creditAwardIntegrationService.getAccountPosition(
                HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT,
                null,
                companyId,
                authentication
        );
        return ResponseEntity.ok(ApiResponse.success("Company Hirr Credits account position retrieved", dto));
    }

    @GetMapping("/transactions/individual/{userId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<HirrCreditLedgerTransactionDto>>> listIndividualTransactions(
            @PathVariable Long userId,
            Authentication authentication
    ) {
        List<HirrCreditLedgerTransactionDto> txs = creditAwardIntegrationService.listAccountTransactions(
                HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT,
                userId,
                null,
                authentication
        );
        return ResponseEntity.ok(ApiResponse.success("Individual Hirr Credits transactions retrieved", txs));
    }

    @GetMapping("/transactions/company/{companyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<List<HirrCreditLedgerTransactionDto>>> listCompanyTransactions(
            @PathVariable Long companyId,
            Authentication authentication
    ) {
        List<HirrCreditLedgerTransactionDto> txs = creditAwardIntegrationService.listAccountTransactions(
                HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT,
                null,
                companyId,
                authentication
        );
        return ResponseEntity.ok(ApiResponse.success("Company Hirr Credits transactions retrieved", txs));
    }
}

