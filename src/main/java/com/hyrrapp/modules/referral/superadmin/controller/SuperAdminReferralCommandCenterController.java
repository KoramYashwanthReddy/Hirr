package com.hyrrapp.modules.referral.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.superadmin.dto.*;
import com.hyrrapp.modules.referral.superadmin.service.SuperAdminReferralCommandCenterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Super Admin Referral Command Center Controller (Module 82).
 * Provides centralized, read-only platform-level oversight of the Hirr Referral ecosystem.
 * Exclusively restricted to SUPER_ADMIN or users with REFERRAL_SYSTEM_READ authority.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/superadmin/referrals/command-center", "/api/superadmin/referrals/command-center"})
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('SYSTEM_ADMIN') or hasRole('ADMIN') or hasAuthority('REFERRAL_SYSTEM_READ')")
public class SuperAdminReferralCommandCenterController {

    private final SuperAdminReferralCommandCenterService commandCenterService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<SuperAdminReferralOverviewDto>> getCommandCenterOverview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false) String preset) {
        log.debug("SuperAdmin command center overview requested. preset={}, start={}, end={}", preset, startDate, endDate);
        SuperAdminReferralOverviewDto overview = commandCenterService.getCommandCenterOverview(startDate, endDate, preset);
        return ResponseEntity.ok(ApiResponse.success("Super Admin referral overview retrieved successfully", overview));
    }

    @GetMapping("/trends")
    public ResponseEntity<ApiResponse<List<ReferralTrendPointDto>>> getActivityTrends(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false) Integer days) {
        log.debug("SuperAdmin referral trends requested. days={}, start={}, end={}", days, startDate, endDate);
        List<ReferralTrendPointDto> trends = commandCenterService.getActivityTrends(startDate, endDate, days);
        return ResponseEntity.ok(ApiResponse.success("Referral activity trends retrieved successfully", trends));
    }

    @GetMapping("/lifecycle-breakdown")
    public ResponseEntity<ApiResponse<ReferralLifecycleBreakdownDto>> getLifecycleBreakdown() {
        log.debug("SuperAdmin referral lifecycle breakdown requested");
        ReferralLifecycleBreakdownDto breakdown = commandCenterService.getLifecycleBreakdown();
        return ResponseEntity.ok(ApiResponse.success("Referral lifecycle breakdown retrieved successfully", breakdown));
    }

    @GetMapping("/campaigns-summary")
    public ResponseEntity<ApiResponse<SuperAdminCampaignSummaryDto>> getCampaignSummary() {
        log.debug("SuperAdmin referral campaign summary requested");
        SuperAdminCampaignSummaryDto summary = commandCenterService.getCampaignSummary();
        return ResponseEntity.ok(ApiResponse.success("Referral campaign summary retrieved successfully", summary));
    }

    @GetMapping("/ledger-summary")
    public ResponseEntity<ApiResponse<CreditLedgerSummaryDto>> getCreditLedgerSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        log.debug("SuperAdmin credit ledger summary requested. start={}, end={}", startDate, endDate);
        CreditLedgerSummaryDto summary = commandCenterService.getCreditLedgerSummary(startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success("Credit ledger summary retrieved successfully", summary));
    }

    @GetMapping("/operational-exceptions")
    public ResponseEntity<ApiResponse<OperationalExceptionsDetailDto>> getOperationalExceptions() {
        log.debug("SuperAdmin operational exceptions detail requested");
        OperationalExceptionsDetailDto exceptions = commandCenterService.getOperationalExceptions();
        return ResponseEntity.ok(ApiResponse.success("Operational exceptions retrieved successfully", exceptions));
    }
}

