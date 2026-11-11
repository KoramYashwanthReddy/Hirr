package com.hyrrapp.modules.referral.ledger.period.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.ledger.period.dto.*;
import com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodStatus;
import com.hyrrapp.modules.referral.ledger.period.service.ReferralFinancialPeriodService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/referral-financial-periods")
@RequiredArgsConstructor
public class ReferralFinancialPeriodController {

    private final ReferralFinancialPeriodService periodService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<FinancialPeriodDto>> createFinancialPeriod(
            @Valid @RequestBody CreateFinancialPeriodRequest request,
            Authentication authentication
    ) {
        FinancialPeriodDto result = periodService.createFinancialPeriod(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Financial period created successfully", result));
    }

    @PostMapping("/{periodReference}/close")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<LedgerPeriodSnapshotDto>> closeFinancialPeriod(
            @PathVariable String periodReference,
            @RequestBody(required = false) CloseFinancialPeriodRequest request,
            Authentication authentication
    ) {
        LedgerPeriodSnapshotDto snapshot = periodService.closeFinancialPeriod(periodReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Financial period closed and snapshot finalized successfully", snapshot));
    }

    @PostMapping("/{periodReference}/reopen")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<FinancialPeriodDto>> reopenFinancialPeriod(
            @PathVariable String periodReference,
            @Valid @RequestBody ReopenFinancialPeriodRequest request,
            Authentication authentication
    ) {
        FinancialPeriodDto result = periodService.reopenFinancialPeriod(periodReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Financial period reopened successfully", result));
    }

    @PostMapping("/{periodReference}/verify-historical-balance")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<HistoricalBalanceVerificationDto>> verifyHistoricalBalance(
            @PathVariable String periodReference,
            @RequestBody(required = false) VerifyHistoricalBalanceRequest request,
            Authentication authentication
    ) {
        HistoricalBalanceVerificationDto result = periodService.verifyHistoricalBalance(periodReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Historical balance verification completed", result));
    }

    @GetMapping("/{periodReference}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<FinancialPeriodDto>> getPeriodByReference(
            @PathVariable String periodReference,
            Authentication authentication
    ) {
        FinancialPeriodDto result = periodService.getPeriodByReference(periodReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Financial period retrieved successfully", result));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<Page<FinancialPeriodDto>>> searchPeriods(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) FinancialPeriodStatus status,
            Pageable pageable,
            Authentication authentication
    ) {
        Page<FinancialPeriodDto> results = periodService.searchPeriods(companyId, status, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Financial periods retrieved successfully", results));
    }

    @GetMapping("/{periodReference}/snapshots/latest")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<LedgerPeriodSnapshotDto>> getLatestSnapshotForPeriod(
            @PathVariable String periodReference,
            Authentication authentication
    ) {
        LedgerPeriodSnapshotDto result = periodService.getLatestSnapshotForPeriod(periodReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Latest finalized snapshot retrieved successfully", result));
    }

    @GetMapping("/{periodReference}/snapshots")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<List<LedgerPeriodSnapshotDto>>> getSnapshotsForPeriod(
            @PathVariable String periodReference,
            Authentication authentication
    ) {
        List<LedgerPeriodSnapshotDto> results = periodService.getSnapshotsForPeriod(periodReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Period snapshots retrieved successfully", results));
    }

    @GetMapping("/snapshots/{snapshotReference}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<LedgerPeriodSnapshotDto>> getSnapshotByReference(
            @PathVariable String snapshotReference,
            Authentication authentication
    ) {
        LedgerPeriodSnapshotDto result = periodService.getSnapshotByReference(snapshotReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Snapshot retrieved successfully", result));
    }

    @GetMapping("/{periodReference}/verifications")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<List<HistoricalBalanceVerificationDto>>> getVerificationsForPeriod(
            @PathVariable String periodReference,
            Authentication authentication
    ) {
        List<HistoricalBalanceVerificationDto> results = periodService.getVerificationsForPeriod(periodReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Historical verifications retrieved successfully", results));
    }

    @GetMapping("/{periodReference}/audit-logs")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<List<FinancialPeriodAuditLogDto>>> getAuditLogsForPeriod(
            @PathVariable String periodReference,
            Authentication authentication
    ) {
        List<FinancialPeriodAuditLogDto> results = periodService.getAuditLogsForPeriod(periodReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Period audit logs retrieved successfully", results));
    }
}

