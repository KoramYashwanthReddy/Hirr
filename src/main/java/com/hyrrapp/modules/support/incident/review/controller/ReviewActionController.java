package com.hyrrapp.modules.support.incident.review.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.review.dto.CorrectivePreventiveActionResponse;
import com.hyrrapp.modules.support.incident.review.dto.CreateCorrectiveActionRequest;
import com.hyrrapp.modules.support.incident.review.service.CorrectiveActionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/incident-reviews/{reviewId}/actions")
@RequiredArgsConstructor
public class ReviewActionController {

    private final CorrectiveActionService actionService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canManageCorrectiveActions(principal)")
    public ResponseEntity<CorrectivePreventiveActionResponse> createAction(
            @PathVariable Long reviewId,
            @Valid @RequestBody CreateCorrectiveActionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        CorrectivePreventiveActionResponse response = actionService.createAction(reviewId, request, actorId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<List<CorrectivePreventiveActionResponse>> listActionsForReview(
            @PathVariable Long reviewId) {
        return ResponseEntity.ok(actionService.listActionsForReview(reviewId));
    }

    private String resolveActorId(UserPrincipal principal) {
        if (principal != null && principal.getId() != null) {
            return String.valueOf(principal.getId());
        }
        return principal != null ? principal.getUsername() : "SYSTEM";
    }
}

