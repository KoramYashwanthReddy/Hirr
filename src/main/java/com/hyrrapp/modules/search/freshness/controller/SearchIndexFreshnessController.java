package com.hyrrapp.modules.search.freshness.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.freshness.dto.SearchIndexFreshnessDtos.*;
import com.hyrrapp.modules.search.freshness.service.SearchIndexFreshnessService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for HUSP Module 83: Search Index Freshness and Data Quality Monitoring.
 * Provides APIs for freshness evaluation, source-to-index discrepancy detection,
 * indexing failure tracking, and controlled reconciliation workflows.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/search/freshness", "/api/v1/search/admin/freshness", "/api/v1/search/governance/freshness"})
@RequiredArgsConstructor
public class SearchIndexFreshnessController {

    private final SearchIndexFreshnessService freshnessService;

    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<IndexFreshnessOverviewDto>> getFreshnessOverview(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        log.info("Index freshness overview requested by user [{}]", userPrincipal != null ? userPrincipal.getId() : "anon");
        IndexFreshnessOverviewDto overview = freshnessService.getFreshnessOverview();
        return ResponseEntity.ok(ApiResponse.success("Index freshness overview retrieved successfully", overview));
    }

    @GetMapping("/compare/{category}/{documentId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<SourceToIndexComparisonDto>> compareDocument(
            @PathVariable String category,
            @PathVariable String documentId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        SourceToIndexComparisonDto comparison = freshnessService.compareDocument(category, documentId);
        if (comparison == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(ApiResponse.success("Document source-to-index comparison retrieved successfully", comparison));
    }

    @PostMapping("/verify")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<VerificationJobDto>> runVerification(
            @RequestParam(required = false, defaultValue = "INCREMENTAL") String verificationType,
            @RequestParam(required = false, defaultValue = "ALL") String category,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        log.info("Search index freshness verification triggered by admin [{}] type [{}] category [{}]",
                userPrincipal != null ? userPrincipal.getId() : "anon", verificationType, category);
        VerificationJobDto job = freshnessService.runVerification(verificationType, category);
        return ResponseEntity.ok(ApiResponse.success("Index freshness verification completed successfully", job));
    }

    @GetMapping("/findings")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<List<IndexDataQualityFindingDto>>> getQualityFindings(
            @RequestParam(required = false, defaultValue = "ALL") String status,
            @RequestParam(required = false, defaultValue = "ALL") String category,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<IndexDataQualityFindingDto> findings = freshnessService.getQualityFindings(status, category);
        return ResponseEntity.ok(ApiResponse.success("Index data quality findings retrieved successfully", findings));
    }

    @GetMapping("/failures")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<List<IndexSyncFailureDto>>> getSyncFailures(
            @RequestParam(required = false, defaultValue = "ALL") String status,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<IndexSyncFailureDto> failures = freshnessService.getSyncFailures(status);
        return ResponseEntity.ok(ApiResponse.success("Index synchronization failures retrieved successfully", failures));
    }

    @PostMapping("/reconcile/finding/{findingId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<ReconciliationResultDto>> reconcileFinding(
            @PathVariable String findingId,
            @RequestParam(required = false) String actionType,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        log.info("Reconciliation action requested for finding [{}] by admin [{}]",
                findingId, userPrincipal != null ? userPrincipal.getId() : "anon");
        ReconciliationResultDto result = freshnessService.reconcileFinding(findingId, actionType);
        return ResponseEntity.ok(ApiResponse.success("Controlled reconciliation executed successfully", result));
    }

    @PostMapping("/reconcile")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<ReconciliationResultDto>> reconcileDocument(
            @RequestBody ReconciliationActionDto action,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        log.info("Reconciliation action [{}] requested for document [{}] by admin [{}]",
                action != null ? action.getActionType() : "null", action != null ? action.getDocumentId() : "null",
                userPrincipal != null ? userPrincipal.getId() : "anon");
        ReconciliationResultDto result = freshnessService.reconcileDocument(action);
        return ResponseEntity.ok(ApiResponse.success("Document reconciliation executed successfully", result));
    }

    @GetMapping("/history")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<List<VerificationJobDto>>> getVerificationHistory(
            @RequestParam(required = false, defaultValue = "10") int limit,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<VerificationJobDto> history = freshnessService.getVerificationHistory(limit);
        return ResponseEntity.ok(ApiResponse.success("Index verification history retrieved successfully", history));
    }
}
