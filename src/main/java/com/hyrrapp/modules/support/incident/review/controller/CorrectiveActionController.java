package com.hyrrapp.modules.support.incident.review.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.review.dto.CorrectivePreventiveActionResponse;
import com.hyrrapp.modules.support.incident.review.dto.SubmitActionForVerificationRequest;
import com.hyrrapp.modules.support.incident.review.dto.UpdateCorrectiveActionRequest;
import com.hyrrapp.modules.support.incident.review.dto.VerifyCorrectiveActionRequest;
import com.hyrrapp.modules.support.incident.review.service.CorrectiveActionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/support/corrective-actions")
@RequiredArgsConstructor
public class CorrectiveActionController {

    private final CorrectiveActionService actionService;

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<Page<CorrectivePreventiveActionResponse>> listActions(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String ownerUserId,
            @RequestParam(required = false) Long reviewId,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(actionService.listActions(status, priority, ownerUserId, reviewId, pageable));
    }

    @GetMapping("/{actionId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<CorrectivePreventiveActionResponse> getActionById(
            @PathVariable Long actionId) {
        return ResponseEntity.ok(actionService.getActionById(actionId));
    }

    @PutMapping("/{actionId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageCorrectiveActions(principal)")
    public ResponseEntity<CorrectivePreventiveActionResponse> updateAction(
            @PathVariable Long actionId,
            @RequestBody UpdateCorrectiveActionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        return ResponseEntity.ok(actionService.updateAction(actionId, request, actorId));
    }

    @PostMapping("/{actionId}/submit-verification")
    @PreAuthorize("@supportSecurityEvaluator.canManageCorrectiveActions(principal)")
    public ResponseEntity<CorrectivePreventiveActionResponse> submitForVerification(
            @PathVariable Long actionId,
            @Valid @RequestBody SubmitActionForVerificationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        return ResponseEntity.ok(actionService.submitForVerification(actionId, request, actorId));
    }

    @PostMapping("/{actionId}/verify")
    @PreAuthorize("@supportSecurityEvaluator.canVerifyCorrectiveAction(principal)")
    public ResponseEntity<CorrectivePreventiveActionResponse> verifyAction(
            @PathVariable Long actionId,
            @Valid @RequestBody VerifyCorrectiveActionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        return ResponseEntity.ok(actionService.verifyAction(actionId, request, actorId));
    }

    @DeleteMapping("/{actionId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageCorrectiveActions(principal)")
    public ResponseEntity<Void> deleteAction(
            @PathVariable Long actionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        actionService.deleteAction(actionId, actorId);
        return ResponseEntity.noContent().build();
    }

    private String resolveActorId(UserPrincipal principal) {
        if (principal != null && principal.getId() != null) {
            return String.valueOf(principal.getId());
        }
        return principal != null ? principal.getUsername() : "SYSTEM";
    }
}

