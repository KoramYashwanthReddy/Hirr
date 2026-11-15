package com.hyrrapp.modules.support.incident.review.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.review.dto.AddTimelineAnnotationRequest;
import com.hyrrapp.modules.support.incident.review.dto.AttachReviewEvidenceRequest;
import com.hyrrapp.modules.support.incident.review.dto.ReviewEvidenceReferenceResponse;
import com.hyrrapp.modules.support.incident.review.dto.ReviewTimelineItemResponse;
import com.hyrrapp.modules.support.incident.review.service.ReviewTimelineService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/incident-reviews/{reviewId}/timeline")
@RequiredArgsConstructor
public class ReviewTimelineController {

    private final ReviewTimelineService timelineService;

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<List<ReviewTimelineItemResponse>> getConsolidatedTimeline(
            @PathVariable Long reviewId) {
        return ResponseEntity.ok(timelineService.getConsolidatedTimeline(reviewId));
    }

    @PostMapping("/annotations")
    @PreAuthorize("@supportSecurityEvaluator.canManagePostIncidentReviews(principal)")
    public ResponseEntity<ReviewTimelineItemResponse> addTimelineAnnotation(
            @PathVariable Long reviewId,
            @Valid @RequestBody AddTimelineAnnotationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(timelineService.addTimelineAnnotation(reviewId, request, actorId));
    }

    @DeleteMapping("/annotations/{annotationId}")
    @PreAuthorize("@supportSecurityEvaluator.canManagePostIncidentReviews(principal)")
    public ResponseEntity<Void> deleteTimelineAnnotation(
            @PathVariable Long reviewId,
            @PathVariable Long annotationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        timelineService.deleteTimelineAnnotation(reviewId, annotationId, actorId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/evidence")
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<List<ReviewEvidenceReferenceResponse>> listEvidence(
            @PathVariable Long reviewId) {
        return ResponseEntity.ok(timelineService.listEvidence(reviewId));
    }

    @PostMapping("/evidence")
    @PreAuthorize("@supportSecurityEvaluator.canManagePostIncidentReviews(principal)")
    public ResponseEntity<ReviewEvidenceReferenceResponse> attachEvidence(
            @PathVariable Long reviewId,
            @Valid @RequestBody AttachReviewEvidenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(timelineService.attachEvidence(reviewId, request, actorId));
    }

    @DeleteMapping("/evidence/{evidenceId}")
    @PreAuthorize("@supportSecurityEvaluator.canManagePostIncidentReviews(principal)")
    public ResponseEntity<Void> removeEvidence(
            @PathVariable Long reviewId,
            @PathVariable Long evidenceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        timelineService.removeEvidence(reviewId, evidenceId, actorId);
        return ResponseEntity.noContent().build();
    }

    private String resolveActorId(UserPrincipal principal) {
        if (principal != null && principal.getId() != null) {
            return String.valueOf(principal.getId());
        }
        return principal != null ? principal.getUsername() : "SYSTEM";
    }
}

