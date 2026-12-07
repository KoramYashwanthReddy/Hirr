package com.hyrrapp.modules.referral.compensation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.compensation.dto.*;
import com.hyrrapp.modules.referral.compensation.enums.TerminationCompensationStatus;
import com.hyrrapp.modules.referral.compensation.service.ReferralRewardCompensationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/referral-compensation")
@RequiredArgsConstructor
public class ReferralRewardCompensationController {

    private final ReferralRewardCompensationService compensationService;

    @PostMapping("/evaluate")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<CompensationDecisionResultDto>> evaluateFinancialImpact(
            @RequestParam Long companyId,
            @Valid @RequestBody EvaluateCompensationImpactRequest request,
            Authentication authentication
    ) {
        CompensationDecisionResultDto result = compensationService.evaluateFinancialImpact(companyId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Compensation impact evaluated successfully", result));
    }

    @PostMapping("/process")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<CompensationDecisionResultDto>> processCompensation(
            @RequestParam Long companyId,
            @Valid @RequestBody ProcessEarlyTerminationCompensationRequest request,
            Authentication authentication
    ) {
        CompensationDecisionResultDto result = compensationService.processEarlyTerminationCompensation(companyId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Early termination compensation processed successfully", result));
    }

    @PostMapping("/batch-process")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<BatchCompensationExecutionSummaryDto>> processBatchTerminations(
            @RequestParam(defaultValue = "50") int limit,
            Authentication authentication
    ) {
        BatchCompensationExecutionSummaryDto summary = compensationService.processBatchVerifiedEarlyTerminations(limit, authentication);
        return ResponseEntity.ok(ApiResponse.success("Batch early termination processing completed", summary));
    }

    @GetMapping("/records/{reference}")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER', 'ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<CompensationDecisionResultDto>> getRecordByReference(
            @RequestParam Long companyId,
            @PathVariable String reference,
            Authentication authentication
    ) {
        CompensationDecisionResultDto record = compensationService.getCompensationRecordByReference(companyId, reference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Compensation record retrieved", record));
    }

    @GetMapping("/records/by-payable/{payableId}")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER', 'ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<CompensationDecisionResultDto>> getRecordByPayableId(
            @RequestParam Long companyId,
            @PathVariable Long payableId,
            Authentication authentication
    ) {
        CompensationDecisionResultDto record = compensationService.getCompensationRecordByPayableId(companyId, payableId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Compensation record retrieved", record));
    }

    @GetMapping("/records")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<Page<CompensationDecisionResultDto>>> searchRecords(
            @RequestParam Long companyId,
            @RequestParam(required = false) TerminationCompensationStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        Page<CompensationDecisionResultDto> page = compensationService.searchCompensationRecords(companyId, status, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Compensation records retrieved", page));
    }
}

