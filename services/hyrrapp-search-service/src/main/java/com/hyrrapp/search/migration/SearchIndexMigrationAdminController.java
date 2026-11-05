package com.hyrrapp.search.migration;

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

/**
 * Privileged administrative controller for HUSP search index migration,
 * zero-downtime reindexing, consistency verification, cutover, and rollback (Module 51).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/admin/migration")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SearchIndexMigrationAdminController {

    private final SearchIndexMigrationService migrationService;

    /**
     * Initializes a new index migration plan.
     */
    @PostMapping("/plan")
    public ResponseEntity<ApiResponse<SearchIndexMigrationPlan>> createPlan(
            @Valid @RequestBody CreateMigrationPlanRequest request,
            @AuthenticationPrincipal SearchPrincipal principal,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {

        String actor = resolveActor(principal);
        log.info("Received index migration plan creation request from actor={}: {}", actor, request);
        SearchIndexMigrationPlan plan = migrationService.createPlan(request, actor, correlationId);
        return ResponseEntity.ok(ApiResponse.success("Search index migration plan created successfully", plan));
    }

    /**
     * Provisions the replacement physical index on OpenSearch without attaching live aliases.
     */
    @PostMapping("/provision")
    public ResponseEntity<ApiResponse<SearchIndexMigrationPlan>> provisionTargetIndex(
            @RequestParam("migrationId") String migrationId,
            @AuthenticationPrincipal SearchPrincipal principal) {

        String actor = resolveActor(principal);
        log.info("Received target index provisioning request for migration [{}] from actor={}", migrationId, actor);
        SearchIndexMigrationPlan plan = migrationService.provisionTargetIndex(migrationId);
        return ResponseEntity.ok(ApiResponse.success("Replacement index provisioned successfully", plan));
    }

    /**
     * Triggers historical data backfill from PostgreSQL into the replacement index.
     */
    @PostMapping("/backfill")
    public ResponseEntity<ApiResponse<SearchIndexMigrationPlan>> executeBackfill(
            @RequestParam("migrationId") String migrationId,
            @RequestParam(value = "batchSize", defaultValue = "100") int batchSize,
            @RequestParam(value = "maxRecords", required = false) Long maxRecords,
            @AuthenticationPrincipal SearchPrincipal principal) {

        String actor = resolveActor(principal);
        log.info("Received historical backfill request for migration [{}] from actor={}", migrationId, actor);
        SearchIndexMigrationPlan plan = migrationService.executeBackfill(migrationId, batchSize, maxRecords);
        return ResponseEntity.ok(ApiResponse.success("Historical data backfill executed", plan));
    }

    /**
     * Validates source-to-index consistency (Module 51 Scope F pre-cutover verification gate).
     */
    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<SearchIndexConsistencyReport>> verifyConsistency(
            @RequestParam("migrationId") String migrationId,
            @RequestParam(value = "maxDiscrepancyPercentage", defaultValue = "0.0") double maxDiscrepancyPercentage,
            @AuthenticationPrincipal SearchPrincipal principal) {

        String actor = resolveActor(principal);
        log.info("Received consistency verification request for migration [{}] from actor={}", migrationId, actor);
        SearchIndexConsistencyReport report = migrationService.verifyConsistency(migrationId, maxDiscrepancyPercentage);
        return ResponseEntity.ok(ApiResponse.success("Source-to-index consistency verification completed", report));
    }

    /**
     * Executes zero-downtime atomic alias cutover (enforces pre-cutover verification gate).
     */
    @PostMapping("/cutover")
    public ResponseEntity<ApiResponse<SearchIndexMigrationPlan>> executeCutover(
            @RequestParam("migrationId") String migrationId,
            @AuthenticationPrincipal SearchPrincipal principal) {

        String actor = resolveActor(principal);
        log.info("Received atomic alias cutover request for migration [{}] from actor={}", migrationId, actor);
        SearchIndexMigrationPlan plan = migrationService.executeCutover(migrationId);
        return ResponseEntity.ok(ApiResponse.success("Zero-downtime alias cutover completed successfully", plan));
    }

    /**
     * Reverts atomic alias back to previous physical index and evicts search caches.
     */
    @PostMapping("/rollback")
    public ResponseEntity<ApiResponse<SearchIndexMigrationPlan>> executeRollback(
            @Valid @RequestBody RollbackMigrationRequest request,
            @AuthenticationPrincipal SearchPrincipal principal) {

        String actor = resolveActor(principal);
        log.warn("Received emergency rollback request for migration [{}] from actor={}: reason={}",
                request.getMigrationId(), actor, request.getReason());
        SearchIndexMigrationPlan plan = migrationService.executeRollback(request.getMigrationId(), request.getReason());
        return ResponseEntity.ok(ApiResponse.success("Migration rollback executed successfully", plan));
    }

    /**
     * Executes automated end-to-end migration pipeline.
     */
    @PostMapping("/execute")
    public ResponseEntity<ApiResponse<SearchIndexMigrationPlan>> executeEndToEnd(
            @Valid @RequestBody ExecuteMigrationRequest request,
            @AuthenticationPrincipal SearchPrincipal principal,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {

        String actor = resolveActor(principal);
        log.info("Received end-to-end migration execution request from actor={}: {}", actor, request);
        SearchIndexMigrationPlan plan = migrationService.executeEndToEnd(request, actor, correlationId);
        return ResponseEntity.ok(ApiResponse.success("End-to-end migration pipeline executed", plan));
    }

    /**
     * Inspects status of a specific migration plan.
     */
    @GetMapping("/status/{migrationId}")
    public ResponseEntity<ApiResponse<SearchIndexMigrationPlan>> getStatus(@PathVariable("migrationId") String migrationId) {
        SearchIndexMigrationPlan plan = migrationService.getPlan(migrationId);
        return ResponseEntity.ok(ApiResponse.success("Migration plan retrieved", plan));
    }

    /**
     * Lists all registered migration plans.
     */
    @GetMapping("/plans")
    public ResponseEntity<ApiResponse<List<SearchIndexMigrationPlan>>> getAllPlans() {
        List<SearchIndexMigrationPlan> plans = migrationService.getAllPlans();
        return ResponseEntity.ok(ApiResponse.success("All migration plans retrieved", plans));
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

