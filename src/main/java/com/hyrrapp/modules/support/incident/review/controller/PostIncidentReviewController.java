package com.hyrrapp.modules.support.incident.review.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.review.dto.*;
import com.hyrrapp.modules.support.incident.review.service.PostIncidentReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/incident-reviews")
@RequiredArgsConstructor
public class PostIncidentReviewController {

    private final PostIncidentReviewService reviewService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canManagePostIncidentReviews(principal)")
    public ResponseEntity<PostIncidentReviewResponse> createReview(
            @Valid @RequestBody CreatePostIncidentReviewRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        PostIncidentReviewResponse response = reviewService.createReview(request, actorId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<PostIncidentReviewResponse> getReviewById(
            @PathVariable Long id) {
        return ResponseEntity.ok(reviewService.getReviewById(id));
    }

    @GetMapping("/reference/{reference}")
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<PostIncidentReviewResponse> getReviewByReference(
            @PathVariable String reference) {
        return ResponseEntity.ok(reviewService.getReviewByReference(reference));
    }

    @GetMapping("/incident/{incidentId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<PostIncidentReviewResponse> getReviewByIncidentId(
            @PathVariable Long incidentId) {
        return ResponseEntity.ok(reviewService.getReviewByIncidentId(incidentId));
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<Page<PostIncidentReviewResponse>> listReviews(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long incidentId,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(reviewService.listReviews(status, incidentId, search, pageable));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canManagePostIncidentReviews(principal)")
    public ResponseEntity<PostIncidentReviewResponse> updateReview(
            @PathVariable Long id,
            @Valid @RequestBody UpdatePostIncidentReviewRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        return ResponseEntity.ok(reviewService.updateReview(id, request, actorId));
    }

    @PutMapping("/{id}/lead")
    @PreAuthorize("@supportSecurityEvaluator.canManagePostIncidentReviews(principal)")
    public ResponseEntity<PostIncidentReviewResponse> assignReviewLead(
            @PathVariable Long id,
            @Valid @RequestBody AssignReviewLeadRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        return ResponseEntity.ok(reviewService.assignReviewLead(id, request, actorId));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("@supportSecurityEvaluator.canManagePostIncidentReviews(principal)")
    public ResponseEntity<PostIncidentReviewResponse> updateReviewStatus(
            @PathVariable Long id,
            @RequestParam String status,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        return ResponseEntity.ok(reviewService.updateReviewStatus(id, status, reason, actorId));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("@supportSecurityEvaluator.canManagePostIncidentReviews(principal)")
    public ResponseEntity<PostIncidentReviewResponse> closeReview(
            @PathVariable Long id,
            @RequestBody(required = false) ClosePostIncidentReviewRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        ClosePostIncidentReviewRequest closeReq = request != null ? request : new ClosePostIncidentReviewRequest();
        return ResponseEntity.ok(reviewService.closeReview(id, closeReq, actorId));
    }

    @GetMapping("/{id}/closure-eligibility")
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<ReviewClosureEligibilityResponse> evaluateClosureEligibility(
            @PathVariable Long id) {
        return ResponseEntity.ok(reviewService.evaluateClosureEligibility(id));
    }

    @GetMapping("/metrics")
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<PostIncidentReviewWorkspaceMetricsResponse> getWorkspaceMetrics() {
        return ResponseEntity.ok(reviewService.getWorkspaceMetrics());
    }

    @GetMapping("/{id}/participants")
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<List<ReviewParticipantResponse>> listParticipants(
            @PathVariable Long id) {
        return ResponseEntity.ok(reviewService.listParticipants(id));
    }

    @PostMapping("/{id}/participants")
    @PreAuthorize("@supportSecurityEvaluator.canManagePostIncidentReviews(principal)")
    public ResponseEntity<ReviewParticipantResponse> addParticipant(
            @PathVariable Long id,
            @Valid @RequestBody AddReviewParticipantRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(reviewService.addParticipant(id, request, actorId));
    }

    @DeleteMapping("/{id}/participants/{participantId}")
    @PreAuthorize("@supportSecurityEvaluator.canManagePostIncidentReviews(principal)")
    public ResponseEntity<Void> removeParticipant(
            @PathVariable Long id,
            @PathVariable Long participantId,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        reviewService.removeParticipant(id, participantId, actorId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/audit-logs")
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<List<ReviewAuditLogResponse>> getReviewAuditLogs(
            @PathVariable Long id) {
        return ResponseEntity.ok(reviewService.getReviewAuditLogs(id));
    }

    private String resolveActorId(UserPrincipal principal) {
        if (principal != null && principal.getId() != null) {
            return String.valueOf(principal.getId());
        }
        return principal != null ? principal.getUsername() : "SYSTEM";
    }
}

