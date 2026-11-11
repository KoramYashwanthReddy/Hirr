package com.hyrrapp.modules.referral.maturation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.maturation.dto.*;
import com.hyrrapp.modules.referral.maturation.service.ReferralRewardMaturationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/companies/{companyId}/referral/maturation")
@RequiredArgsConstructor
@Slf4j
public class ReferralRewardMaturationController {

    private final ReferralRewardMaturationService maturationService;

    @PostMapping("/policies")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<RetentionPolicyDto>> createRetentionPolicy(
            @PathVariable Long companyId,
            @Valid @RequestBody CreateRetentionPolicyRequest request,
            Authentication authentication
    ) {
        RetentionPolicyDto result = maturationService.createRetentionPolicy(companyId, request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Retention policy created successfully", result));
    }

    @GetMapping("/policies/effective")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RetentionPolicyDto>> getEffectiveRetentionPolicy(
            @PathVariable Long companyId,
            @RequestParam(required = false) Long campaignId
    ) {
        RetentionPolicyDto result = maturationService.getEffectiveRetentionPolicy(companyId, campaignId);
        return ResponseEntity.ok(ApiResponse.success("Effective retention policy retrieved successfully", result));
    }

    @GetMapping("/policies")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<Page<RetentionPolicyDto>>> getRetentionPolicies(
            @PathVariable Long companyId,
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication
    ) {
        Page<RetentionPolicyDto> result = maturationService.getRetentionPolicies(companyId, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Retention policies retrieved successfully", result));
    }

    @PostMapping("/payables/{payableId}/evaluate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RewardMaturationEvaluationResultDto>> evaluatePayableMaturation(
            @PathVariable Long companyId,
            @PathVariable Long payableId,
            @RequestBody(required = false) EvaluatePayableMaturationRequest request,
            Authentication authentication
    ) {
        RewardMaturationEvaluationResultDto result = maturationService.evaluatePayableMaturation(
                companyId, payableId, request != null ? request : EvaluatePayableMaturationRequest.builder().build(), authentication);
        return ResponseEntity.ok(ApiResponse.success("Payable maturation evaluated successfully", result));
    }

    @PostMapping("/evaluate-batch")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<BatchMaturationExecutionSummaryDto>> evaluateCompanyBatch(
            @PathVariable Long companyId,
            @RequestParam(defaultValue = "50") int batchLimit,
            Authentication authentication
    ) {
        BatchMaturationExecutionSummaryDto result = maturationService.evaluateCompanyOverdueMaturationBatch(
                companyId, batchLimit, authentication);
        return ResponseEntity.ok(ApiResponse.success("Company maturation batch evaluated successfully", result));
    }

    @GetMapping("/records")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<Page<RewardMaturationEvaluationResultDto>>> getMaturationRecords(
            @PathVariable Long companyId,
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication
    ) {
        Page<RewardMaturationEvaluationResultDto> result = maturationService.getMaturationRecords(
                companyId, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Maturation records retrieved successfully", result));
    }
}

