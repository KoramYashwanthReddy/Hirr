package com.hyrrapp.modules.resumeintelligence.enrichment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.enrichment.dto.*;
import com.hyrrapp.modules.resumeintelligence.enrichment.service.CandidateProfileEnrichmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Resume Intelligence Module 16: Candidate Profile Auto-Enrichment, Conflict Resolution & Audit History.
 * Exposes endpoints for safely enriching the candidate profile from approved resume extraction data,
 * managing field-level diffs, resolving conflicts, and maintaining complete audit histories.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/candidate-profile/enrichment", "/api/candidate-profile/enrichment"})
@RequiredArgsConstructor
public class CandidateProfileEnrichmentController {

    private final CandidateProfileEnrichmentService enrichmentService;

    @PostMapping("/trigger")
    public ResponseEntity<ApiResponse<ProfileEnrichmentOperationDto>> triggerEnrichment(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody TriggerEnrichmentRequest request) {
        log.info("Triggering profile enrichment for user {} with stagingId {}", principal.getId(), request.getStagingId());
        ProfileEnrichmentOperationDto dto = enrichmentService.triggerEnrichment(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Profile enrichment executed successfully", dto));
    }

    @GetMapping("/latest")
    public ResponseEntity<ApiResponse<ProfileEnrichmentOperationDto>> getLatestEnrichment(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.debug("Retrieving latest profile enrichment for user {}", principal.getId());
        ProfileEnrichmentOperationDto dto = enrichmentService.getLatestEnrichment(principal);
        return ResponseEntity.ok(ApiResponse.success("Latest profile enrichment retrieved", dto));
    }

    @GetMapping("/{enrichmentId}")
    public ResponseEntity<ApiResponse<ProfileEnrichmentOperationDto>> getEnrichmentById(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("enrichmentId") Long enrichmentId) {
        log.debug("Retrieving profile enrichment id {} for user {}", enrichmentId, principal.getId());
        ProfileEnrichmentOperationDto dto = enrichmentService.getEnrichmentById(principal, enrichmentId);
        return ResponseEntity.ok(ApiResponse.success("Profile enrichment retrieved successfully", dto));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<List<ProfileEnrichmentOperationDto>>> listEnrichmentHistory(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.debug("Listing profile enrichment history for user {}", principal.getId());
        List<ProfileEnrichmentOperationDto> history = enrichmentService.listEnrichmentHistory(principal);
        return ResponseEntity.ok(ApiResponse.success("Profile enrichment history retrieved", history));
    }

    @GetMapping("/{enrichmentId}/changes")
    public ResponseEntity<ApiResponse<List<ProfileEnrichmentFieldChangeDto>>> getFieldChanges(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("enrichmentId") Long enrichmentId) {
        log.debug("Retrieving field changes for enrichment {} user {}", enrichmentId, principal.getId());
        List<ProfileEnrichmentFieldChangeDto> changes = enrichmentService.getFieldChanges(principal, enrichmentId);
        return ResponseEntity.ok(ApiResponse.success("Field changes retrieved successfully", changes));
    }

    @GetMapping("/conflicts")
    public ResponseEntity<ApiResponse<List<ProfileEnrichmentConflictDto>>> getUnresolvedConflicts(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.debug("Retrieving unresolved enrichment conflicts for user {}", principal.getId());
        List<ProfileEnrichmentConflictDto> conflicts = enrichmentService.getUnresolvedConflicts(principal);
        return ResponseEntity.ok(ApiResponse.success("Unresolved conflicts retrieved successfully", conflicts));
    }

    @GetMapping("/conflicts/{conflictId}")
    public ResponseEntity<ApiResponse<ProfileEnrichmentConflictDto>> getConflictById(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("conflictId") Long conflictId) {
        log.debug("Retrieving conflict {} for user {}", conflictId, principal.getId());
        ProfileEnrichmentConflictDto dto = enrichmentService.getConflictById(principal, conflictId);
        return ResponseEntity.ok(ApiResponse.success("Conflict retrieved successfully", dto));
    }

    @PostMapping("/conflicts/{conflictId}/resolve")
    public ResponseEntity<ApiResponse<ProfileEnrichmentConflictDto>> resolveConflict(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("conflictId") Long conflictId,
            @Valid @RequestBody ResolveConflictRequest request) {
        log.info("User {} resolving conflict {} with action {}", principal.getId(), conflictId, request.getAction());
        ProfileEnrichmentConflictDto dto = enrichmentService.resolveConflict(principal, conflictId, request);
        return ResponseEntity.ok(ApiResponse.success("Conflict resolved successfully", dto));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<ProfileEnrichmentSummaryDto>> getEnrichmentSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.debug("Retrieving enrichment summary for user {}", principal.getId());
        ProfileEnrichmentSummaryDto summary = enrichmentService.getEnrichmentSummary(principal);
        return ResponseEntity.ok(ApiResponse.success("Enrichment summary retrieved successfully", summary));
    }
}

