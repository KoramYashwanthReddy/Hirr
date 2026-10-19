package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationDismissalRequest;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationFeedbackRequest;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationDismissalStatusDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.service.RecommendationFeedbackService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

/**
 * REST API endpoints for Module 10: Recommendation Feedback, Dismissals & Personalization Controls.
 */
@RestController
@RequestMapping("/api/v1/recommendations/feedback")
@RequiredArgsConstructor
@Slf4j
public class RecommendationFeedbackController {

    private final RecommendationFeedbackService feedbackService;

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationFeedback>> recordFeedback(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody RecommendationFeedbackRequest request
    ) {
        RecommendationFeedback feedback = feedbackService.submitFeedback(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Recommendation feedback recorded successfully", feedback));
    }

    @PostMapping("/dismiss")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationFeedback>> dismissRecommendation(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody RecommendationDismissalRequest request
    ) {
        RecommendationFeedback feedback = feedbackService.dismissRecommendation(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Recommendation dismissed successfully", feedback));
    }

    @PostMapping("/restore")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationFeedback>> restoreDismissal(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam RecommendationCategory category,
            @RequestParam Long targetId
    ) {
        RecommendationFeedback feedback = feedbackService.restoreDismissal(principal, category, targetId);
        return ResponseEntity.ok(ApiResponse.success("Recommendation dismissal restored successfully", feedback));
    }

    @GetMapping("/status/{category}/{targetId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationDismissalStatusDto>> getDismissalStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable RecommendationCategory category,
            @PathVariable Long targetId
    ) {
        RecommendationDismissalStatusDto status = feedbackService.getDismissalStatus(principal, category, targetId);
        return ResponseEntity.ok(ApiResponse.success(status));
    }

    @GetMapping("/suppressed")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Set<Long>>> getSuppressedTargets(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "JOBS") RecommendationCategory category
    ) {
        Set<Long> suppressed = feedbackService.getSuppressedTargetIds(principal.getId(), category);
        return ResponseEntity.ok(ApiResponse.success(suppressed));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<RecommendationFeedback>>> getUserFeedbackHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) RecommendationCategory category,
            @RequestParam(required = false) Boolean activeOnly,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        Page<RecommendationFeedback> history = feedbackService.getUserFeedbackHistory(principal, category, activeOnly, pageable);
        return ResponseEntity.ok(ApiResponse.success(PageResponse.of(history)));
    }

    @DeleteMapping("/{category}/{targetId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> removeFeedback(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable RecommendationCategory category,
            @PathVariable Long targetId
    ) {
        feedbackService.removeFeedback(principal, category, targetId);
        return ResponseEntity.ok(ApiResponse.success("Recommendation feedback removed", null));
    }
}
