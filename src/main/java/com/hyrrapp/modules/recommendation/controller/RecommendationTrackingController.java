package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.ActivityRecordRequest;
import com.hyrrapp.modules.recommendation.dto.request.BatchActivityRequest;
import com.hyrrapp.modules.recommendation.dto.request.BatchImpressionRequest;
import com.hyrrapp.modules.recommendation.dto.request.ImpressionRecordRequest;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationActivityDto;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationSignalSummaryDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationImpression;
import com.hyrrapp.modules.recommendation.service.RecommendationActivitySignalService;
import com.hyrrapp.modules.recommendation.service.RecommendationTrackingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API controller for capturing recommendation impressions, interactions,
 * and user behavioral signals.
 */
@RestController
@RequestMapping("/api/v1/recommendations/tracking")
@RequiredArgsConstructor
@Slf4j
public class RecommendationTrackingController {

    private final RecommendationTrackingService trackingService;
    private final RecommendationActivitySignalService signalService;

    @PostMapping("/impressions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationImpression>> recordImpression(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ImpressionRecordRequest request
    ) {
        RecommendationImpression impression = trackingService.recordImpression(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Recommendation impression recorded successfully", impression));
    }

    @PostMapping("/impressions/batch")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<RecommendationImpression>>> recordBatchImpressions(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody BatchImpressionRequest request
    ) {
        List<RecommendationImpression> impressions = trackingService.recordBatchImpressions(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Batch recommendation impressions recorded successfully", impressions));
    }

    @PostMapping("/activities")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationActivityDto>> recordActivity(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ActivityRecordRequest request
    ) {
        RecommendationActivityDto activity = trackingService.recordActivity(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Recommendation activity recorded successfully", activity));
    }

    @PostMapping("/activities/batch")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<RecommendationActivityDto>>> recordBatchActivities(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody BatchActivityRequest request
    ) {
        List<RecommendationActivityDto> activities = trackingService.recordBatchActivities(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Batch recommendation activities recorded successfully", activities));
    }

    @GetMapping("/activities/my")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<RecommendationActivityDto>>> getUserActivities(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int clampedSize = Math.min(Math.max(1, size), 50);
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, clampedSize);
        PageResponse<RecommendationActivityDto> response = trackingService.getUserActivities(principal, pageable);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/signals/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationSignalSummaryDto>> getSignalSummary(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        RecommendationSignalSummaryDto summary = signalService.getSignalSummary(principal);
        return ResponseEntity.ok(ApiResponse.success("Recommendation signal summary retrieved successfully", summary));
    }
}
