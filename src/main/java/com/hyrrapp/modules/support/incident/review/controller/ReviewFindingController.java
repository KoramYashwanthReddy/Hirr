package com.hyrrapp.modules.support.incident.review.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.review.dto.CreateReviewFindingRequest;
import com.hyrrapp.modules.support.incident.review.dto.ReviewFindingResponse;
import com.hyrrapp.modules.support.incident.review.dto.UpdateReviewFindingRequest;
import com.hyrrapp.modules.support.incident.review.service.ReviewFindingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/incident-reviews/{reviewId}/findings")
@RequiredArgsConstructor
public class ReviewFindingController {

    private final ReviewFindingService findingService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canManagePostIncidentReviews(principal)")
    public ResponseEntity<ReviewFindingResponse> createFinding(
            @PathVariable Long reviewId,
            @Valid @RequestBody CreateReviewFindingRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        ReviewFindingResponse response = findingService.createFinding(reviewId, request, actorId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<List<ReviewFindingResponse>> listFindings(
            @PathVariable Long reviewId) {
        return ResponseEntity.ok(findingService.listFindings(reviewId));
    }

    @GetMapping("/{findingId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<ReviewFindingResponse> getFindingById(
            @PathVariable Long reviewId,
            @PathVariable Long findingId) {
        return ResponseEntity.ok(findingService.getFindingById(reviewId, findingId));
    }

    @PutMapping("/{findingId}")
    @PreAuthorize("@supportSecurityEvaluator.canManagePostIncidentReviews(principal)")
    public ResponseEntity<ReviewFindingResponse> updateFinding(
            @PathVariable Long reviewId,
            @PathVariable Long findingId,
            @RequestBody UpdateReviewFindingRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        return ResponseEntity.ok(findingService.updateFinding(reviewId, findingId, request, actorId));
    }

    @DeleteMapping("/{findingId}")
    @PreAuthorize("@supportSecurityEvaluator.canManagePostIncidentReviews(principal)")
    public ResponseEntity<Void> deleteFinding(
            @PathVariable Long reviewId,
            @PathVariable Long findingId,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        findingService.deleteFinding(reviewId, findingId, actorId);
        return ResponseEntity.noContent().build();
    }

    private String resolveActorId(UserPrincipal principal) {
        if (principal != null && principal.getId() != null) {
            return String.valueOf(principal.getId());
        }
        return principal != null ? principal.getUsername() : "SYSTEM";
    }
}

