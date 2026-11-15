package com.hyrrapp.modules.support.audit.platform.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.audit.platform.dto.*;
import com.hyrrapp.modules.support.audit.platform.service.SupportAuditPlatformService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

/**
 * REST API Controller for Module 103 — Support Audit Service, Sensitive Access Monitoring & Evidence Integrity.
 * Base Path: /api/v1/support/audit-platform
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/audit-platform")
@RequiredArgsConstructor
public class SupportAuditPlatformController {

    private final SupportAuditPlatformService auditService;
    private final SupportSecurityEvaluator supportSecurity;

    @PostMapping("/events")
    @PreAuthorize("@supportSecurity.canRecordAuditEvent()")
    public ResponseEntity<SupportAuditEventDto> recordEvent(
            @Valid @RequestBody RecordAuditEventRequest request) {
        UserPrincipal principal = resolvePrincipal();
        SupportAuditEventDto created = auditService.recordEvent(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/events")
    @PreAuthorize("@supportSecurity.canViewAuditPlatform()")
    public ResponseEntity<AuditEventPageResponse> searchEvents(
            @RequestParam(required = false) String eventCategory,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String actorEmail,
            @RequestParam(required = false) String companyScope,
            @RequestParam(required = false) String targetResourceType,
            @RequestParam(required = false) String targetResourceId,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) String requestCorrelationId,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false, defaultValue = "0") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size,
            @RequestParam(required = false, defaultValue = "createdAt") String sortBy,
            @RequestParam(required = false, defaultValue = "DESC") String sortDirection) {

        UserPrincipal principal = resolvePrincipal();
        SearchAuditEventsRequest request = SearchAuditEventsRequest.builder()
                .eventCategory(eventCategory)
                .eventType(eventType)
                .actorEmail(actorEmail)
                .companyScope(companyScope)
                .targetResourceType(targetResourceType)
                .targetResourceId(targetResourceId)
                .outcome(outcome)
                .requestCorrelationId(requestCorrelationId)
                .startDate(startDate)
                .endDate(endDate)
                .page(page)
                .size(size)
                .sortBy(sortBy)
                .sortDirection(sortDirection)
                .build();

        return ResponseEntity.ok(auditService.searchAuditEvents(request, principal));
    }

    @GetMapping("/events/{eventId}")
    @PreAuthorize("@supportSecurity.canViewAuditPlatform()")
    public ResponseEntity<SupportAuditEventDto> getEvent(
            @PathVariable String eventId) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(auditService.getAuditEvent(eventId, principal));
    }

    @GetMapping("/sensitive-access/summary")
    @PreAuthorize("@supportSecurity.canViewAuditPlatform()")
    public ResponseEntity<SensitiveAccessSummaryDto> getSensitiveAccessSummary(
            @RequestParam(required = false) String companyScope,
            @RequestParam(required = false, defaultValue = "30") Integer days) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(auditService.getSensitiveAccessSummary(companyScope, days, principal));
    }

    @GetMapping("/alerts")
    @PreAuthorize("@supportSecurity.canViewAuditPlatform()")
    public ResponseEntity<List<SuspiciousAlertDto>> listAlerts(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String companyScope) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(auditService.listSuspiciousAlerts(status, severity, companyScope, principal));
    }

    @GetMapping("/alerts/{alertId}")
    @PreAuthorize("@supportSecurity.canViewAuditPlatform()")
    public ResponseEntity<SuspiciousAlertDto> getAlert(
            @PathVariable String alertId) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(auditService.getSuspiciousAlert(alertId, principal));
    }

    @PostMapping("/alerts/{alertId}/status")
    @PreAuthorize("@supportSecurity.canManageSuspiciousAlerts()")
    public ResponseEntity<SuspiciousAlertDto> updateAlertStatus(
            @PathVariable String alertId,
            @Valid @RequestBody UpdateAlertStatusRequest request) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(auditService.updateAlertStatus(alertId, request, principal));
    }

    @PostMapping("/integrity/verify")
    @PreAuthorize("@supportSecurity.canRunIntegrityVerification()")
    public ResponseEntity<AuditIntegrityRunDto> runIntegrityVerification(
            @RequestBody(required = false) TriggerIntegrityVerificationRequest request) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(auditService.runIntegrityVerification(
                request != null ? request : new TriggerIntegrityVerificationRequest(), principal));
    }

    @GetMapping("/integrity/runs")
    @PreAuthorize("@supportSecurity.canViewAuditPlatform()")
    public ResponseEntity<List<AuditIntegrityRunDto>> listIntegrityRuns(
            @RequestParam(required = false) String partitionKey) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(auditService.listRecentIntegrityRuns(partitionKey, principal));
    }

    @GetMapping("/integrity/runs/{runId}")
    @PreAuthorize("@supportSecurity.canViewAuditPlatform()")
    public ResponseEntity<AuditIntegrityRunDto> getIntegrityRun(
            @PathVariable String runId) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(auditService.getIntegrityRun(runId, principal));
    }

    @GetMapping("/rules")
    @PreAuthorize("@supportSecurity.canViewAuditPlatform()")
    public ResponseEntity<List<AuditDetectionRuleDto>> listDetectionRules() {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(auditService.listDetectionRules(principal));
    }

    @PostMapping("/rules/{ruleId}")
    @PreAuthorize("@supportSecurity.canManageAuditRules()")
    public ResponseEntity<AuditDetectionRuleDto> updateDetectionRule(
            @PathVariable String ruleId,
            @Valid @RequestBody UpdateDetectionRuleRequest request) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(auditService.updateDetectionRule(ruleId, request, principal));
    }

    @GetMapping("/catalog")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<AuditPlatformCatalogDto> getCatalog() {
        return ResponseEntity.ok(auditService.getCatalog());
    }

    private UserPrincipal resolvePrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        return null;
    }
}

