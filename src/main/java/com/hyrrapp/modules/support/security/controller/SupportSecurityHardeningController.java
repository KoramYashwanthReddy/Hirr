package com.hyrrapp.modules.support.security.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.security.dto.*;
import com.hyrrapp.modules.support.security.service.SupportSecurityHardeningService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API Controller for Module 101 - End-to-End Support Security Audit & Authorization Hardening.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/security")
@RequiredArgsConstructor
public class SupportSecurityHardeningController {

    private final SupportSecurityHardeningService securityService;
    private final SupportSecurityEvaluator supportSecurity;

    @GetMapping("/posture")
    @PreAuthorize("@supportSecurity.canViewSecurityFindings()")
    public ResponseEntity<SecurityPostureSummaryDto> getSecurityPosture() {
        return ResponseEntity.ok(securityService.getSecurityPostureSummary());
    }

    @GetMapping("/findings")
    @PreAuthorize("@supportSecurity.canViewSecurityFindings()")
    public ResponseEntity<List<SecurityFindingDto>> listSecurityFindings(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity) {
        return ResponseEntity.ok(securityService.listSecurityFindings(status, severity));
    }

    @GetMapping("/findings/{findingId}")
    @PreAuthorize("@supportSecurity.canViewSecurityFindings()")
    public ResponseEntity<SecurityFindingDto> getSecurityFinding(@PathVariable String findingId) {
        return ResponseEntity.ok(securityService.getSecurityFinding(findingId));
    }

    @PostMapping("/findings/{findingId}/verify")
    @PreAuthorize("@supportSecurity.canManageSecurityFindings()")
    public ResponseEntity<SecurityFindingDto> verifyFinding(
            @PathVariable String findingId,
            @Valid @RequestBody(required = false) VerifyFindingRequest request) {
        UserPrincipal principal = resolvePrincipal();
        return ResponseEntity.ok(securityService.verifyFinding(findingId, request, principal));
    }

    @GetMapping("/events")
    @PreAuthorize("@supportSecurity.canViewSecurityAuditEvents()")
    public ResponseEntity<List<SecurityAuditEventDto>> listSecurityAuditEvents(
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String companyScope,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        String authorizedScope = resolveAuthorizedScope(companyScope);
        return ResponseEntity.ok(securityService.listSecurityAuditEvents(eventType, severity, authorizedScope, page, size));
    }

    @PostMapping("/evaluate-access")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<EvaluateAccessResponse> evaluateAccess(
            @Valid @RequestBody EvaluateAccessRequest request) {
        UserPrincipal principal = resolvePrincipal();
        String authorizedScope = resolveAuthorizedScope(request.getTargetCompanyId());
        return ResponseEntity.ok(securityService.evaluateAccess(request, principal, authorizedScope));
    }

    @GetMapping("/catalog")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<SecurityPostureSummaryDto> getSecurityCatalog() {
        return ResponseEntity.ok(securityService.getSecurityPostureSummary());
    }

    // =========================================================================
    // Security & Scope Resolution Helpers
    // =========================================================================

    private String resolveAuthorizedScope(String requestedCompanyId) {
        if (supportSecurity.canViewGlobalSupportAnalytics()) {
            return "GLOBAL";
        }
        UserPrincipal principal = resolvePrincipal();
        if (principal == null) {
            throw new AccessDeniedException("Authentication required for security operations.");
        }
        String userScope = supportSecurity.resolveUserCompanyScope(principal.getId());
        if (userScope == null || userScope.isBlank()) {
            throw new AccessDeniedException("No company scope assigned.");
        }
        if (requestedCompanyId != null && !requestedCompanyId.isBlank() && !requestedCompanyId.equalsIgnoreCase(userScope)) {
            throw new AccessDeniedException("Cross-tenant security assessment denied.");
        }
        return userScope;
    }

    private UserPrincipal resolvePrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        return null;
    }
}

