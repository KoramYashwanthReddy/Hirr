package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralAuditEventCategory;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * REST Controller for Module 07: Referral Audit Logging & Administrative Action History.
 * Exposes referral-specific chronological history, single-event inspection, administrative
 * filtered audit search with server-side pagination, audited administrative actions,
 * and append-only immutability enforcement.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/referrals", "/api/v1/admin/referral"})
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ReferralAuditController {

    private final ReferralAuditService auditService;

    @GetMapping("/audit-history/overview")
    public ResponseEntity<ApiResponse<ReferralAuditOverviewDto>> getAuditOverview(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        log.debug("Fetching Referral Audit Logging & Action History overview for companyId={}", companyId);
        ReferralAuditOverviewDto overview = auditService.getAuditOverview(authentication, companyId);
        return ResponseEntity.ok(ApiResponse.success("Referral audit history overview retrieved successfully", overview));
    }

    @GetMapping("/audit-history/catalogue")
    public ResponseEntity<ApiResponse<List<ReferralAuditEventTypeDto>>> getEventCatalogue(
            @RequestParam(required = false) ReferralAuditEventCategory category) {
        log.debug("Fetching Referral Audit Event Catalogue with category={}", category);
        List<ReferralAuditEventTypeDto> catalogue = auditService.getEventCatalogue(category);
        return ResponseEntity.ok(ApiResponse.success("Referral audit event catalogue retrieved successfully", catalogue));
    }

    @GetMapping("/{referralId}/audit-history")
    public ResponseEntity<ApiResponse<Page<ReferralAuditEventDto>>> getReferralAuditHistory(
            @PathVariable Long referralId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        log.debug("Fetching chronological audit history for referralId={}, companyId={}, page={}, size={}",
                referralId, companyId, page, size);
        Page<ReferralAuditEventDto> history = auditService.getReferralAuditHistory(
                authentication, referralId, companyId, PageRequest.of(Math.max(0, page), Math.max(1, size)));
        return ResponseEntity.ok(ApiResponse.success("Referral chronological audit history retrieved successfully", history));
    }

    @GetMapping("/{referralId}/audit-history/{auditId}")
    public ResponseEntity<ApiResponse<ReferralAuditEventDto>> getReferralAuditEventById(
            @PathVariable Long referralId,
            @PathVariable Long auditId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        log.debug("Fetching referral audit event auditId={} for referralId={}, companyId={}",
                auditId, referralId, companyId);
        ReferralAuditEventDto event = auditService.getReferralAuditEventById(authentication, referralId, auditId, companyId);
        return ResponseEntity.ok(ApiResponse.success("Referral audit event detail retrieved successfully", event));
    }

    @GetMapping({"/audit-history", "/referral-audit-history"})
    public ResponseEntity<ApiResponse<Page<ReferralAuditEventDto>>> searchAdminAuditHistory(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long referralId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) ReferralAuditEventCategory category,
            @RequestParam(required = false) ReferralAuditEventType eventType,
            @RequestParam(required = false) Long actorUserId,
            @RequestParam(required = false) String actorQuery,
            @RequestParam(required = false) ReferralAuditOutcome outcome,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {

        ReferralAuditSearchRequest searchRequest = ReferralAuditSearchRequest.builder()
                .companyId(companyId)
                .referralId(referralId)
                .campaignId(campaignId)
                .category(category)
                .eventType(eventType)
                .actorUserId(actorUserId)
                .actorQuery(actorQuery)
                .outcome(outcome)
                .fromDate(fromDate)
                .toDate(toDate)
                .page(page)
                .size(size)
                .build();

        Page<ReferralAuditEventDto> results = auditService.searchAdminAuditHistory(authentication, searchRequest);
        return ResponseEntity.ok(ApiResponse.success("Administrative referral audit history retrieved successfully", results));
    }

    @PostMapping("/{referralId}/audit-actions")
    public ResponseEntity<ApiResponse<ReferralAuditEventDto>> executeReferralActionWithAudit(
            @PathVariable Long referralId,
            @Valid @RequestBody ReferralAdminActionRequest request,
            Authentication authentication) {
        log.info("Executing audited referral action={} for referralId={}, companyId={}",
                request.getActionType(), referralId, request.getCompanyId());
        ReferralAuditEventDto auditEvent = auditService.executeReferralActionWithAudit(authentication, referralId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Audited referral action recorded successfully", auditEvent));
    }

    @PutMapping({"/audit-history/{auditId}", "/{referralId}/audit-history/{auditId}"})
    public ResponseEntity<ApiResponse<Void>> rejectUpdateAuditRecord(
            @PathVariable Long auditId,
            Authentication authentication) {
        auditService.rejectAuditMutationAttempt(authentication, auditId, "UPDATE");
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    @DeleteMapping({"/audit-history/{auditId}", "/{referralId}/audit-history/{auditId}"})
    public ResponseEntity<ApiResponse<Void>> rejectDeleteAuditRecord(
            @PathVariable Long auditId,
            Authentication authentication) {
        auditService.rejectAuditMutationAttempt(authentication, auditId, "DELETE");
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }
}

