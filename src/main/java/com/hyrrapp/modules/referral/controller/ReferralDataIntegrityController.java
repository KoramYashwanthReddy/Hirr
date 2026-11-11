package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralRemediationStatus;
import com.hyrrapp.modules.referral.service.ReferralDataIntegrityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for Module 09: Referral Data Integrity, Backward Compatibility & Migration Safety.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/referrals/integrity", "/api/v1/admin/referral/integrity"})
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ReferralDataIntegrityController {

    private final ReferralDataIntegrityService dataIntegrityService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<ReferralIntegrityOverviewDto>> getIntegrityOverview(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        log.debug("Fetching referral data integrity overview for companyId={}", companyId);
        ReferralIntegrityOverviewDto overview = dataIntegrityService.getIntegrityOverview(authentication, companyId);
        return ResponseEntity.ok(ApiResponse.success("Referral data integrity overview retrieved successfully", overview));
    }

    @PostMapping("/audit-sweep")
    public ResponseEntity<ApiResponse<ReferralIntegrityAuditResultDto>> runIntegrityAuditSweep(
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "false") boolean autoRemediate,
            Authentication authentication) {
        log.info("Running referral data integrity audit sweep for companyId={}, autoRemediate={}", companyId, autoRemediate);
        ReferralIntegrityAuditResultDto result = dataIntegrityService.runIntegrityAuditSweep(authentication, companyId, autoRemediate);
        return ResponseEntity.ok(ApiResponse.success("Referral data integrity audit sweep completed successfully", result));
    }

    @GetMapping("/quarantine")
    public ResponseEntity<ApiResponse<Page<ReferralQuarantineRecordDto>>> getQuarantinedRecords(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) ReferralRemediationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        PageRequest pageRequest = PageRequest.of(Math.max(0, page), Math.max(1, size), Sort.by(Sort.Direction.DESC, "quarantinedAt"));
        Page<ReferralQuarantineRecordDto> records = dataIntegrityService.getQuarantinedRecords(authentication, companyId, status, pageRequest);
        return ResponseEntity.ok(ApiResponse.success("Quarantined referral records retrieved successfully", records));
    }

    @GetMapping("/quarantine/{quarantineUuid}")
    public ResponseEntity<ApiResponse<ReferralQuarantineRecordDto>> getQuarantineRecord(
            @PathVariable String quarantineUuid,
            Authentication authentication) {
        ReferralQuarantineRecordDto record = dataIntegrityService.getQuarantineRecordByUuid(authentication, quarantineUuid);
        return ResponseEntity.ok(ApiResponse.success("Quarantine record details retrieved successfully", record));
    }

    @PutMapping("/quarantine/{quarantineUuid}/remediate")
    public ResponseEntity<ApiResponse<ReferralQuarantineRecordDto>> remediateQuarantineRecord(
            @PathVariable String quarantineUuid,
            @Valid @RequestBody ReferralQuarantineRemediationRequest request,
            Authentication authentication) {
        log.info("Remediating quarantined referral record uuid={}, action={}", quarantineUuid, request.getRemediationAction());
        ReferralQuarantineRecordDto remediated = dataIntegrityService.remediateQuarantinedRecord(authentication, quarantineUuid, request);
        return ResponseEntity.ok(ApiResponse.success("Quarantined record remediated successfully", remediated));
    }
}

