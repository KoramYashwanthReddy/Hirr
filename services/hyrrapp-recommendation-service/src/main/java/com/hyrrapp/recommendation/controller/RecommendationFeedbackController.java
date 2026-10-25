package com.hyrrapp.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.recommendation.dto.RecommendationDismissalRequest;
import com.hyrrapp.recommendation.dto.RecommendationFeedbackRequest;
import com.hyrrapp.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.recommendation.enums.RecommendationCategory;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import com.hyrrapp.recommendation.service.RecommendationFeedbackService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/recommendations/feedback")
@RequiredArgsConstructor
@Slf4j
public class RecommendationFeedbackController {

    private final RecommendationFeedbackService feedbackService;

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationFeedback>> recordFeedback(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @Valid @RequestBody RecommendationFeedbackRequest request
    ) {
        RecommendationFeedback feedback = feedbackService.submitFeedback(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Recommendation feedback recorded successfully", feedback));
    }

    @PostMapping("/dismiss")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationFeedback>> dismissRecommendation(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @Valid @RequestBody RecommendationDismissalRequest request
    ) {
        RecommendationFeedback feedback = feedbackService.dismissRecommendation(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Recommendation dismissed successfully", feedback));
    }

    @PostMapping("/restore")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationFeedback>> restoreDismissal(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @RequestParam RecommendationCategory category,
            @RequestParam Long targetId
    ) {
        RecommendationFeedback feedback = feedbackService.restoreDismissal(principal, category, targetId);
        return ResponseEntity.ok(ApiResponse.success("Recommendation dismissal restored successfully", feedback));
    }

    @GetMapping("/status/{category}/{targetId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDismissalStatus(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @PathVariable RecommendationCategory category,
            @PathVariable Long targetId
    ) {
        Map<String, Object> status = feedbackService.getDismissalStatus(principal, category, targetId);
        return ResponseEntity.ok(ApiResponse.success(status));
    }

    @GetMapping("/suppressed")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Set<Long>>> getSuppressedTargets(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @RequestParam(defaultValue = "JOBS") RecommendationCategory category
    ) {
        Set<Long> suppressed = feedbackService.getSuppressedTargetIds(principal.getId(), category);
        return ResponseEntity.ok(ApiResponse.success(suppressed));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<RecommendationFeedback>>> getUserFeedbackHistory(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @RequestParam(required = false) RecommendationCategory category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 50));
        Page<RecommendationFeedback> history = feedbackService.getUserFeedbackHistory(principal, category, pageable);
        return ResponseEntity.ok(ApiResponse.success(PageResponse.of(history)));
    }
}
