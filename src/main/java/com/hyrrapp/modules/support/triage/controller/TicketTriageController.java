package com.hyrrapp.modules.support.triage.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.triage.dto.*;
import com.hyrrapp.modules.support.triage.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/triage")
@RequiredArgsConstructor
public class TicketTriageController {

    private final TicketTriageOrchestrationService triageOrchestrationService;
    private final TicketClassificationService82 classificationService;
    private final TicketDuplicateDetectionService duplicateDetectionService;
    private final TicketRoutingRecommendationService routingRecommendationService;

    // --- Overview & Full Triage ---
    @GetMapping("/tickets/{ticketReference}/overview")
    @PreAuthorize("@supportSecurityEvaluator.canViewTriage(principal)")
    public ResponseEntity<TicketTriageOverviewResponse> getTriageOverview(@PathVariable String ticketReference) {
        return ResponseEntity.ok(triageOrchestrationService.getTriageOverview(ticketReference));
    }

    @PostMapping("/tickets/{ticketReference}/run-full")
    @PreAuthorize("@supportSecurityEvaluator.canRequestTriageAnalysis(principal)")
    public ResponseEntity<TicketTriageOverviewResponse> runFullTriage(
            @PathVariable String ticketReference,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorRole = principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority() : "SUPPORT_STAFF";

        return ResponseEntity.ok(triageOrchestrationService.runFullTriage(ticketReference, actorId, actorRole));
    }

    // --- Classification ---
    @PostMapping("/tickets/{ticketReference}/classification")
    @PreAuthorize("@supportSecurityEvaluator.canRequestTriageAnalysis(principal)")
    public ResponseEntity<TicketClassificationResponse> requestClassification(
            @PathVariable String ticketReference,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorRole = principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority() : "SUPPORT_STAFF";

        return ResponseEntity.ok(classificationService.requestClassification(ticketReference, actorId, actorRole));
    }

    @GetMapping("/tickets/{ticketReference}/classification")
    @PreAuthorize("@supportSecurityEvaluator.canViewTriage(principal)")
    public ResponseEntity<TicketClassificationResponse> getLatestClassification(@PathVariable String ticketReference) {
        return ResponseEntity.ok(classificationService.getLatestClassification(ticketReference));
    }

    @GetMapping("/tickets/{ticketReference}/classification/history")
    @PreAuthorize("@supportSecurityEvaluator.canViewTriage(principal)")
    public ResponseEntity<List<TicketClassificationResponse>> getClassificationHistory(@PathVariable String ticketReference) {
        return ResponseEntity.ok(classificationService.getClassificationHistory(ticketReference));
    }

    @PostMapping("/tickets/{ticketReference}/classification/{classificationId}/review")
    @PreAuthorize("@supportSecurityEvaluator.canReviewTriageDecisions(principal)")
    public ResponseEntity<TicketClassificationResponse> reviewClassification(
            @PathVariable String ticketReference,
            @PathVariable Long classificationId,
            @Valid @RequestBody ReviewClassificationRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorRole = principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority() : "SUPPORT_STAFF";

        return ResponseEntity.ok(classificationService.reviewClassification(ticketReference, classificationId, request, actorId, actorRole));
    }

    // --- Duplicate Detection ---
    @PostMapping("/tickets/{ticketReference}/duplicates/detect")
    @PreAuthorize("@supportSecurityEvaluator.canRequestTriageAnalysis(principal)")
    public ResponseEntity<List<TicketDuplicateCandidateResponse>> detectDuplicates(
            @PathVariable String ticketReference,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorRole = principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority() : "SUPPORT_STAFF";

        return ResponseEntity.ok(duplicateDetectionService.detectDuplicates(ticketReference, actorId, actorRole));
    }

    @GetMapping("/tickets/{ticketReference}/duplicates")
    @PreAuthorize("@supportSecurityEvaluator.canViewTriage(principal)")
    public ResponseEntity<List<TicketDuplicateCandidateResponse>> getDuplicates(@PathVariable String ticketReference) {
        return ResponseEntity.ok(duplicateDetectionService.getDuplicateCandidates(ticketReference));
    }

    @PostMapping("/tickets/{ticketReference}/duplicates/{candidateId}/review")
    @PreAuthorize("@supportSecurityEvaluator.canReviewTriageDecisions(principal)")
    public ResponseEntity<TicketDuplicateCandidateResponse> reviewDuplicate(
            @PathVariable String ticketReference,
            @PathVariable Long candidateId,
            @Valid @RequestBody ReviewDuplicateCandidateRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorRole = principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority() : "SUPPORT_STAFF";

        return ResponseEntity.ok(duplicateDetectionService.reviewCandidate(ticketReference, candidateId, request, actorId, actorRole));
    }

    // --- Routing Recommendations ---
    @PostMapping("/tickets/{ticketReference}/routing-recommendations")
    @PreAuthorize("@supportSecurityEvaluator.canRequestTriageAnalysis(principal)")
    public ResponseEntity<List<TicketRoutingRecommendationResponse>> generateRoutingRecommendations(
            @PathVariable String ticketReference,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorRole = principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority() : "SUPPORT_STAFF";

        return ResponseEntity.ok(routingRecommendationService.generateRecommendations(ticketReference, actorId, actorRole));
    }

    @GetMapping("/tickets/{ticketReference}/routing-recommendations")
    @PreAuthorize("@supportSecurityEvaluator.canViewTriage(principal)")
    public ResponseEntity<List<TicketRoutingRecommendationResponse>> getRoutingRecommendations(@PathVariable String ticketReference) {
        return ResponseEntity.ok(routingRecommendationService.getRecommendations(ticketReference));
    }

    @PostMapping("/tickets/{ticketReference}/routing-recommendations/{recommendationId}/decision")
    @PreAuthorize("@supportSecurityEvaluator.canAcceptRoutingRecommendations(principal)")
    public ResponseEntity<TicketRoutingRecommendationResponse> decideRoutingRecommendation(
            @PathVariable String ticketReference,
            @PathVariable Long recommendationId,
            @Valid @RequestBody DecisionRoutingRecommendationRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorRole = principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority() : "SUPPORT_STAFF";

        return ResponseEntity.ok(routingRecommendationService.decideRecommendation(ticketReference, recommendationId, request, actorId, actorRole));
    }

    // --- Metrics ---
    @GetMapping("/metrics")
    @PreAuthorize("@supportSecurityEvaluator.canViewTriage(principal)")
    public ResponseEntity<TriageWorkspaceMetricsResponse> getWorkspaceMetrics() {
        return ResponseEntity.ok(triageOrchestrationService.getWorkspaceMetrics());
    }
}

