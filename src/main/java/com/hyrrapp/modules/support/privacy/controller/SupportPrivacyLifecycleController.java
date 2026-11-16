package com.hyrrapp.modules.support.privacy.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.privacy.dto.*;
import com.hyrrapp.modules.support.privacy.service.SupportPrivacyLifecycleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API Controller for Module 102 — Privacy Requests, Data Retention, Redaction & Secure Deletion.
 * Base Path: /api/v1/support/privacy/lifecycle (legacy alias comment: @RequestMapping("/api/v1/support/privacy"))
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/privacy/lifecycle")
@RequiredArgsConstructor
public class SupportPrivacyLifecycleController {

    private final SupportPrivacyLifecycleService privacyService;
    private final SupportSecurityEvaluator supportSecurity;

    @PostMapping("/requests")
    @PreAuthorize("@supportSecurity.canSubmitPrivacyRequest()")
    public ResponseEntity<PrivacyRequestSummaryDto> createPrivacyRequest(
            @Valid @RequestBody CreatePrivacyRequest request) {
        UserPrincipal principal = resolvePrincipal();
        PrivacyRequestSummaryDto created = privacyService.createPrivacyRequest(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/requests")
    @PreAuthorize("@supportSecurity.canViewPrivacyRequests()")
    public ResponseEntity<List<PrivacyRequestSummaryDto>> listPrivacyRequests(
            @RequestParam(required = false) String companyScope,
            @RequestParam(required = false) String status) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(privacyService.listPrivacyRequests(companyScope, status, principal));
    }

    @GetMapping("/requests/{requestId}")
    @PreAuthorize("@supportSecurity.canViewPrivacyRequests()")
    public ResponseEntity<PrivacyRequestSummaryDto> getPrivacyRequest(
            @PathVariable String requestId) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(privacyService.getPrivacyRequest(requestId, principal));
    }

    @PostMapping("/requests/{requestId}/verify-identity")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<PrivacyRequestSummaryDto> verifyIdentity(
            @PathVariable String requestId,
            @Valid @RequestBody VerifyPrivacyIdentityRequest request) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(privacyService.verifyIdentity(requestId, request, principal));
    }

    @PostMapping("/requests/{requestId}/review")
    @PreAuthorize("@supportSecurity.canManagePrivacyRequests()")
    public ResponseEntity<PrivacyRequestSummaryDto> reviewPrivacyRequest(
            @PathVariable String requestId,
            @Valid @RequestBody ReviewPrivacyRequest review) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(privacyService.reviewPrivacyRequest(requestId, review, principal));
    }

    @PostMapping("/requests/{requestId}/process")
    @PreAuthorize("@supportSecurity.canManagePrivacyRequests()")
    public ResponseEntity<PrivacyRequestSummaryDto> processPrivacyRequest(
            @PathVariable String requestId,
            @RequestBody(required = false) ProcessPrivacyRequest process) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(privacyService.processPrivacyRequest(requestId, process != null ? process : new ProcessPrivacyRequest(), principal));
    }

    @GetMapping("/discovery")
    @PreAuthorize("@supportSecurity.canManagePrivacyRequests()")
    public ResponseEntity<DataDiscoverySummaryDto> discoverPersonalData(
            @RequestParam String subjectIdentifier,
            @RequestParam(required = false) String companyScope) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(privacyService.discoverPersonalData(subjectIdentifier, companyScope, principal));
    }

    @GetMapping("/policies")
    @PreAuthorize("@supportSecurity.canViewPrivacyRequests()")
    public ResponseEntity<List<RetentionPolicyDto>> listRetentionPolicies(
            @RequestParam(required = false) String companyScope) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(privacyService.listRetentionPolicies(companyScope, principal));
    }

    @PostMapping("/policies")
    @PreAuthorize("@supportSecurity.canManageRetentionPolicies()")
    public ResponseEntity<RetentionPolicyDto> createOrUpdateRetentionPolicy(
            @Valid @RequestBody CreateRetentionPolicyRequest request) {
        UserPrincipal principal = resolvePrincipal();
        RetentionPolicyDto saved = privacyService.createOrUpdateRetentionPolicy(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PostMapping("/policies/{policyId}/evaluate")
    @PreAuthorize("@supportSecurity.canManageRetentionPolicies()")
    public ResponseEntity<RetentionEvaluationResultDto> evaluateRetentionPolicy(
            @PathVariable String policyId) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(privacyService.evaluateRetentionPolicy(policyId, principal));
    }

    @PostMapping("/policies/{policyId}/execute")
    @PreAuthorize("@supportSecurity.canExecuteRetentionActions()")
    public ResponseEntity<RetentionExecutionResultDto> executeRetentionPolicy(
            @PathVariable String policyId,
            @RequestBody(required = false) ExecuteRetentionRequest request) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(privacyService.executeRetentionPolicy(policyId, request != null ? request : new ExecuteRetentionRequest(), principal));
    }

    @GetMapping("/holds")
    @PreAuthorize("@supportSecurity.canViewPrivacyRequests()")
    public ResponseEntity<List<LegalHoldDto>> listLegalHolds(
            @RequestParam(required = false) String companyScope,
            @RequestParam(required = false) String status) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(privacyService.listLegalHolds(companyScope, status, principal));
    }

    @PostMapping("/holds")
    @PreAuthorize("@supportSecurity.canManageLegalHolds()")
    public ResponseEntity<LegalHoldDto> createLegalHold(
            @Valid @RequestBody CreateLegalHoldRequest request) {
        UserPrincipal principal = resolvePrincipal();
        LegalHoldDto created = privacyService.createLegalHold(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/holds/{holdId}/release")
    @PreAuthorize("@supportSecurity.canManageLegalHolds()")
    public ResponseEntity<LegalHoldDto> releaseLegalHold(
            @PathVariable String holdId,
            @Valid @RequestBody ReleaseLegalHoldRequest request) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(privacyService.releaseLegalHold(holdId, request, principal));
    }

    @GetMapping("/events")
    @PreAuthorize("@supportSecurity.canViewPrivacyAuditEvents()")
    public ResponseEntity<List<PrivacyAuditEventDto>> listAuditEvents(
            @RequestParam(required = false) String companyScope,
            @RequestParam(required = false) String requestId) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(privacyService.listAuditEvents(companyScope, requestId, principal));
    }

    @GetMapping("/catalog")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<PrivacyCatalogDto> getPrivacyCatalog() {
        return ResponseEntity.ok(privacyService.getPrivacyCatalog());
    }

    private UserPrincipal resolvePrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        return null;
    }
}

