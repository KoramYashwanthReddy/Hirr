package com.hyrrapp.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.recommendation.dto.JobRecommendationDto;
import com.hyrrapp.recommendation.entity.UserSavedJob;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import com.hyrrapp.recommendation.service.RecommendationFeedService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/recommendations")
@RequiredArgsConstructor
@Slf4j
public class RecommendationFeedController {

    private final RecommendationFeedService feedService;

    @GetMapping("/jobs")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<JobRecommendationDto>>> getRecommendedJobs(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String employmentType,
            @RequestParam(required = false) String workArrangement,
            @RequestParam(required = false) BigDecimal minimumSalary,
            @RequestParam(required = false) BigDecimal maximumSalary,
            @RequestParam(required = false) Integer minScore,
            @RequestParam(required = false) Boolean excludeApplied,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        String effectiveQuery = (query != null && !query.isBlank()) ? query : q;
        int clampedSize = Math.min(Math.max(1, size), 50);
        Pageable pageable = PageRequest.of(Math.max(0, page), clampedSize);

        PageResponse<JobRecommendationDto> response = feedService.getPersonalizedJobs(
                principal, effectiveQuery, location, employmentType, workArrangement,
                minimumSalary, maximumSalary, minScore, excludeApplied, pageable
        );
        return ResponseEntity.ok(ApiResponse.success("Personalized job recommendations retrieved successfully", response));
    }

    @PostMapping("/jobs/{jobId}/save")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> saveJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal RecommendationPrincipal principal
    ) {
        UserSavedJob saved = feedService.saveJob(principal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Job saved successfully", Map.of(
                "saved", true,
                "jobId", jobId,
                "id", saved != null ? saved.getId() : 0L
        )));
    }

    @DeleteMapping("/jobs/{jobId}/save")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> unsaveJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal RecommendationPrincipal principal
    ) {
        feedService.unsaveJob(principal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Job unsaved successfully", Map.of(
                "saved", false,
                "jobId", jobId
        )));
    }

    @GetMapping("/jobs/saved")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<UserSavedJob>>> getSavedJobs(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int clampedSize = Math.min(Math.max(1, size), 50);
        Pageable pageable = PageRequest.of(Math.max(0, page), clampedSize);
        Page<UserSavedJob> savedJobs = feedService.getSavedJobs(principal, pageable);
        return ResponseEntity.ok(ApiResponse.success("Saved jobs retrieved successfully", savedJobs));
    }

    @GetMapping("/jobs/{jobId}/similar")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<JobRecommendationDto>>> getSimilarJobs(
            @PathVariable Long jobId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        int clampedSize = Math.min(Math.max(1, size), 50);
        Pageable pageable = PageRequest.of(Math.max(0, page), clampedSize);
        PageResponse<JobRecommendationDto> response = feedService.getSimilarJobs(jobId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Similar jobs retrieved successfully", response));
    }

    @GetMapping("/jobs/{jobId}/alternatives")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<JobRecommendationDto>>> getAlternativeJobs(
            @PathVariable Long jobId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        int clampedSize = Math.min(Math.max(1, size), 50);
        Pageable pageable = PageRequest.of(Math.max(0, page), clampedSize);
        PageResponse<JobRecommendationDto> response = feedService.getAlternativeJobs(jobId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Alternative opportunities retrieved successfully", response));
    }
}
