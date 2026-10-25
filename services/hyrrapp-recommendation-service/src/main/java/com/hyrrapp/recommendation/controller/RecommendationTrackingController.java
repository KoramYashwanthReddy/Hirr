package com.hyrrapp.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.recommendation.dto.ActivityRecordRequest;
import com.hyrrapp.recommendation.dto.BatchActivityRequest;
import com.hyrrapp.recommendation.dto.BatchImpressionRequest;
import com.hyrrapp.recommendation.dto.ImpressionRecordRequest;
import com.hyrrapp.recommendation.entity.RecommendationActivity;
import com.hyrrapp.recommendation.entity.RecommendationImpression;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import com.hyrrapp.recommendation.service.RecommendationTrackingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/recommendations/tracking")
@RequiredArgsConstructor
@Slf4j
public class RecommendationTrackingController {

    private final RecommendationTrackingService trackingService;

    @PostMapping("/impressions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationImpression>> recordImpression(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @Valid @RequestBody ImpressionRecordRequest request
    ) {
        RecommendationImpression impression = trackingService.recordImpression(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Recommendation impression recorded successfully", impression));
    }

    @PostMapping("/impressions/batch")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<RecommendationImpression>>> recordBatchImpressions(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @Valid @RequestBody BatchImpressionRequest request
    ) {
        List<RecommendationImpression> impressions = trackingService.recordBatchImpressions(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Batch recommendation impressions recorded successfully", impressions));
    }

    @PostMapping("/activities")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationActivity>> recordActivity(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @Valid @RequestBody ActivityRecordRequest request
    ) {
        RecommendationActivity activity = trackingService.recordActivity(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Recommendation activity recorded successfully", activity));
    }

    @PostMapping("/activities/batch")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<RecommendationActivity>>> recordBatchActivities(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @Valid @RequestBody BatchActivityRequest request
    ) {
        List<RecommendationActivity> activities = trackingService.recordBatchActivities(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Batch recommendation activities recorded successfully", activities));
    }
}
