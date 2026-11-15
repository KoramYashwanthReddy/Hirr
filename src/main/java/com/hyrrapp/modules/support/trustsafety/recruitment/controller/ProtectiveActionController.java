package com.hyrrapp.modules.support.trustsafety.recruitment.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.CreateRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.ExecuteRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.RecommendationResponse;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.ReviewRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.service.ProtectiveActionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/trust-safety/recruitment/recommendations")
@RequiredArgsConstructor
public class ProtectiveActionController {

    private final ProtectiveActionService protectiveActionService;

    @PostMapping("/investigations/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canCreateProtectiveRecommendation()")
    public ResponseEntity<RecommendationResponse> createRecommendation(
            @PathVariable Long id,
            @Valid @RequestBody CreateRecommendationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(protectiveActionService.createRecommendation(id, request, principal));
    }

    @GetMapping("/investigations/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecruitmentDashboard()")
    public ResponseEntity<List<RecommendationResponse>> getRecommendationsByInvestigationId(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(protectiveActionService.getRecommendationsByInvestigationId(id, principal));
    }

    @PostMapping("/investigations/{id}/{recommendationId}/submit")
    @PreAuthorize("@supportSecurityEvaluator.canCreateProtectiveRecommendation()")
    public ResponseEntity<RecommendationResponse> submitRecommendationForReview(
            @PathVariable Long id,
            @PathVariable Long recommendationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(protectiveActionService.submitRecommendationForReview(id, recommendationId, principal));
    }

    @PostMapping("/investigations/{id}/{recommendationId}/review")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<RecommendationResponse> reviewRecommendation(
            @PathVariable Long id,
            @PathVariable Long recommendationId,
            @Valid @RequestBody ReviewRecommendationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(protectiveActionService.reviewRecommendation(id, recommendationId, request, principal));
    }

    @PostMapping("/investigations/{id}/{recommendationId}/execute")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteProtectiveAction()")
    public ResponseEntity<RecommendationResponse> executeRecommendation(
            @PathVariable Long id,
            @PathVariable Long recommendationId,
            @Valid @RequestBody ExecuteRecommendationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(protectiveActionService.executeRecommendation(id, recommendationId, request, principal));
    }
}

