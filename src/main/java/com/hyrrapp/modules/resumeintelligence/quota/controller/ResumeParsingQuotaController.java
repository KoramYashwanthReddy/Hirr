package com.hyrrapp.modules.resumeintelligence.quota.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.quota.dto.*;
import com.hyrrapp.modules.resumeintelligence.quota.service.ResumeParsingQuotaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for Resume Intelligence Module 17: Subscription Entitlements, Parsing Quotas & Usage Accounting.
 * Provides endpoints for viewing entitlements, current usage summaries, detailed usage operation histories,
 * and reserving parsing quotas safely.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/resume-parsing", "/api/resume-parsing"})
@RequiredArgsConstructor
public class ResumeParsingQuotaController {

    private final ResumeParsingQuotaService quotaService;

    @GetMapping("/entitlement")
    public ResponseEntity<ApiResponse<ResumeParsingEntitlementDto>> getEntitlement(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.debug("Fetching resume parsing entitlement for user {}", principal.getId());
        ResumeParsingEntitlementDto dto = quotaService.getEntitlement(principal);
        return ResponseEntity.ok(ApiResponse.success("Resume parsing entitlement retrieved successfully", dto));
    }

    @GetMapping("/usage")
    public ResponseEntity<ApiResponse<ResumeParsingUsageSummaryDto>> getUsageSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.debug("Fetching resume parsing usage summary for user {}", principal.getId());
        ResumeParsingUsageSummaryDto dto = quotaService.getUsageSummary(principal);
        return ResponseEntity.ok(ApiResponse.success("Resume parsing usage summary retrieved successfully", dto));
    }

    @GetMapping("/usage/history")
    public ResponseEntity<ApiResponse<Page<ResumeParsingUsageOperationDto>>> getUsageHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        log.debug("Fetching resume parsing usage history for user {}", principal.getId());
        Page<ResumeParsingUsageOperationDto> history = quotaService.getUsageHistory(principal, pageable);
        return ResponseEntity.ok(ApiResponse.success("Resume parsing usage history retrieved successfully", history));
    }

    @GetMapping("/usage/{usageId}")
    public ResponseEntity<ApiResponse<ResumeParsingUsageOperationDto>> getUsageOperation(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("usageId") Long usageId) {
        log.debug("Fetching resume parsing usage operation {} for user {}", usageId, principal.getId());
        ResumeParsingUsageOperationDto dto = quotaService.getUsageOperationById(principal, usageId);
        return ResponseEntity.ok(ApiResponse.success("Resume parsing usage operation retrieved successfully", dto));
    }

    @PostMapping("/reserve")
    public ResponseEntity<ApiResponse<ReserveQuotaResponse>> reserveQuota(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ReserveQuotaRequest request) {
        log.info("Requesting resume parsing quota reservation for user {} docId {}", principal.getId(), request.getDocumentId());
        ReserveQuotaResponse response = quotaService.reserveQuota(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Resume parsing quota reservation processed", response));
    }
}

