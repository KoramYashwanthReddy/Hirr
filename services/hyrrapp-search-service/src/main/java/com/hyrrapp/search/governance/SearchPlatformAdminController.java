package com.hyrrapp.search.governance;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.security.SearchPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.deployment.SearchReleaseGateEvaluator;
import com.hyrrapp.search.deployment.SearchReleaseGateReport;

/**
 * Privileged Platform Administration Controller for HUSP Search Governance (Module 41 & 50).
 *
 * <p>Protected by Spring Security: requires {@code ROLE_ADMIN}, {@code ROLE_SUPERADMIN}, or {@code ROLE_SUPER_ADMIN}.
 * All company-level roles (Company Admin, Company Owner, Recruiter, Interviewer) and public callers are strictly rejected.
 * All mutations and provisioning triggers are validated and recorded into an immutable search governance audit trail.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/admin/governance")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SearchPlatformAdminController {

    private final SearchGovernanceService governanceService;
    private final ObjectProvider<SearchCacheService> cacheServiceProvider;
    private final ObjectProvider<SearchReleaseGateEvaluator> releaseGateEvaluatorProvider;

    /**
     * Pre-release and post-deployment gate evaluation for deployment automation and SRE inspection (Module 50).
     */
    @GetMapping("/release-gate")
    public ResponseEntity<ApiResponse<SearchReleaseGateReport>> evaluateReleaseGate() {
        SearchReleaseGateEvaluator evaluator = releaseGateEvaluatorProvider != null
                ? releaseGateEvaluatorProvider.getIfAvailable()
                : null;
        if (evaluator == null) {
            return ResponseEntity.ok(ApiResponse.success("Release gate evaluator not configured", null));
        }
        SearchReleaseGateReport report = evaluator.evaluateGate();
        return ResponseEntity.ok(ApiResponse.success("Release gate evaluation completed", report));
    }

    /**
     * Inspect high-level search platform status, cluster integration health, active index counts, and operational query limits.
     */
    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<SearchGovernanceOverviewDto>> getOverview() {
        SearchGovernanceOverviewDto overview = governanceService.getOverview();
        return ResponseEntity.ok(ApiResponse.success("Search platform overview retrieved successfully", overview));
    }

    /**
     * Inspect search governance policies, distinguishing configured, effective, and default parameters.
     */
    @GetMapping("/policies")
    public ResponseEntity<ApiResponse<SearchGovernancePolicyDto>> getPolicies() {
        SearchGovernancePolicyDto policies = governanceService.getPolicies();
        return ResponseEntity.ok(ApiResponse.success("Search governance policies retrieved successfully", policies));
    }

    /**
     * Update search governance policies with server-side validation and audit logging.
     */
    @PutMapping("/policies")
    public ResponseEntity<ApiResponse<SearchGovernancePolicyDto>> updatePolicies(
            @Valid @RequestBody SearchGovernanceUpdateCommand command,
            @AuthenticationPrincipal SearchPrincipal principal,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {

        String actor = resolveActor(principal);
        log.info("Received search governance update from actor={}: {}", actor, command);
        SearchGovernancePolicyDto updated = governanceService.updatePolicies(command, actor, correlationId);
        if (cacheServiceProvider != null) {
            SearchCacheService cacheService = cacheServiceProvider.getIfAvailable();
            if (cacheService != null) {
                try {
                    cacheService.clearAll();
                    log.info("Search caches cleared following governance policy update by {}", actor);
                } catch (Exception ex) {
                    log.warn("Cache eviction following policy update suppressed error: {}", ex.getMessage());
                }
            }
        }
        return ResponseEntity.ok(ApiResponse.success("Search governance policies updated successfully", updated));
    }

    /**
     * Inspect all registered search index families, schema versions, and current lifecycle states.
     */
    @GetMapping("/indices")
    public ResponseEntity<ApiResponse<List<SearchIndexSummaryDto>>> getIndices() {
        List<SearchIndexSummaryDto> indices = governanceService.getIndexSummaries();
        return ResponseEntity.ok(ApiResponse.success("Search index summaries retrieved successfully", indices));
    }

    /**
     * Trigger safe, idempotent index provisioning for a specific index family or all families.
     */
    @PostMapping("/indices/provision")
    public ResponseEntity<ApiResponse<Map<String, Object>>> triggerProvisioning(
            @RequestParam(required = false, name = "family") String family,
            @AuthenticationPrincipal SearchPrincipal principal,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {

        String actor = resolveActor(principal);
        log.info("Received index provisioning request from actor={} for family={}", actor, family);
        Map<String, Object> result = governanceService.triggerIndexProvisioning(family, actor, correlationId);
        return ResponseEntity.ok(ApiResponse.success("Search index provisioning triggered successfully", result));
    }

    /**
     * Reset search governance policies and feature flags back to system defaults.
     */
    @PostMapping("/policies/reset")
    public ResponseEntity<ApiResponse<SearchGovernancePolicyDto>> resetPolicies(
            @AuthenticationPrincipal SearchPrincipal principal,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {

        String actor = resolveActor(principal);
        log.info("Received search governance policy reset request from actor={}", actor);
        SearchGovernancePolicyDto reset = governanceService.resetPoliciesToDefaults(actor, correlationId);
        return ResponseEntity.ok(ApiResponse.success("Search governance policies reset to defaults successfully", reset));
    }

    /**
     * Retrieve recent search governance audit log records.
     */
    @GetMapping("/audit-log")
    public ResponseEntity<ApiResponse<List<SearchGovernanceAuditRecord>>> getAuditLog(
            @RequestParam(required = false, name = "limit") Integer limit,
            @RequestParam(required = false, name = "action") String action,
            @RequestParam(required = false, name = "status") String status) {

        List<SearchGovernanceAuditRecord> auditLog = governanceService.getAuditLog(limit, action, status);
        return ResponseEntity.ok(ApiResponse.success("Search governance audit log retrieved successfully", auditLog));
    }

    private String resolveActor(SearchPrincipal principal) {
        if (principal != null) {
            if (principal.getEmail() != null && !principal.getEmail().isBlank()) {
                return principal.getEmail();
            }
            if (principal.getId() != null) {
                return "user-" + principal.getId();
            }
        }
        return "admin";
    }
}

