package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.service.ReferralCreditAwardIssuanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for Referral Credit Award Issuance, Eligibility Validation & Duplicate Prevention (Module 62).
 */
@RestController
@RequestMapping("/api/v1/referral-credit-awards")
@RequiredArgsConstructor
public class ReferralCreditAwardWorkflowController {

    private final ReferralCreditAwardIssuanceService awardIssuanceService;

    @PostMapping("/evaluate-eligibility")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralAwardEligibilityResultDto>> evaluateEligibility(
            @Valid @RequestBody EvaluateReferralAwardEligibilityRequest request,
            Authentication authentication
    ) {
        ReferralAwardEligibilityResultDto result = awardIssuanceService.evaluateEligibility(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral credit award eligibility evaluated", result));
    }

    @PostMapping("/issue")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralCreditAwardDetailDto>> issueCreditAward(
            @Valid @RequestBody IssueCreditAwardWorkflowRequest request,
            Authentication authentication
    ) {
        ReferralCreditAwardDetailDto award = awardIssuanceService.issueCreditAward(request, authentication);
        HttpStatus status = award.isIdempotentReplay() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status)
                .body(ApiResponse.success("Referral credit award processed", award));
    }

    @PostMapping("/{creditAwardReference}/approve")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralCreditAwardDetailDto>> approveCreditAward(
            @PathVariable String creditAwardReference,
            @Valid @RequestBody ApproveCreditAwardRequest request,
            Authentication authentication
    ) {
        ReferralCreditAwardDetailDto award = awardIssuanceService.approveCreditAward(creditAwardReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral credit award approved and issued", award));
    }

    @PostMapping("/{creditAwardReference}/reject")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralCreditAwardDetailDto>> rejectCreditAward(
            @PathVariable String creditAwardReference,
            @Valid @RequestBody RejectCreditAwardRequest request,
            Authentication authentication
    ) {
        ReferralCreditAwardDetailDto award = awardIssuanceService.rejectCreditAward(creditAwardReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral credit award rejected", award));
    }

    @PostMapping("/{creditAwardReference}/re-evaluate")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralCreditAwardDetailDto>> reEvaluateCreditAward(
            @PathVariable String creditAwardReference,
            @Valid @RequestBody ReEvaluateCreditAwardRequest request,
            Authentication authentication
    ) {
        ReferralCreditAwardDetailDto award = awardIssuanceService.reEvaluateCreditAward(creditAwardReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral credit award re-evaluated", award));
    }

    @GetMapping("/{creditAwardReference}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCreditAwardDetailDto>> getCreditAward(
            @PathVariable String creditAwardReference,
            Authentication authentication
    ) {
        ReferralCreditAwardDetailDto award = awardIssuanceService.getCreditAward(creditAwardReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral credit award retrieved", award));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<ReferralCreditAwardDetailDto>>> listCreditAwards(
            @ModelAttribute CreditAwardFilterRequest filter,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        Page<ReferralCreditAwardDetailDto> awards = awardIssuanceService.listCreditAwards(filter, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral credit awards retrieved", awards));
    }
}

