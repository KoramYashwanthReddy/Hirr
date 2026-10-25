package com.hyrrapp.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.recommendation.dto.JobCompatibilityResponseDto;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import com.hyrrapp.recommendation.service.CandidateJobMatchingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/recommendations")
@RequiredArgsConstructor
@Slf4j
public class CandidateJobMatchingController {

    private final CandidateJobMatchingService matchingService;

    @GetMapping("/match/jobs/{jobId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobCompatibilityResponseDto>> evaluateJobCompatibility(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @PathVariable Long jobId
    ) {
        JobCompatibilityResponseDto response = matchingService.evaluateJobCompatibility(principal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Job compatibility evaluation retrieved successfully", response));
    }

    @GetMapping("/match/jobs")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<JobCompatibilityResponseDto>>> getCompatibleJobs(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        int clampedSize = Math.min(Math.max(1, size), 50);
        Pageable pageable = PageRequest.of(Math.max(0, page), clampedSize);
        PageResponse<JobCompatibilityResponseDto> response = matchingService.getCompatibleJobsForCandidate(principal, pageable);
        return ResponseEntity.ok(ApiResponse.success("Compatible job recommendations retrieved successfully", response));
    }

    @GetMapping("/match/jobs/{jobId}/candidates")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<CandidateRecommendationDto>>> getCompatibleCandidatesForJob(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @PathVariable Long jobId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        int clampedSize = Math.min(Math.max(1, size), 50);
        Pageable pageable = PageRequest.of(Math.max(0, page), clampedSize);
        PageResponse<CandidateRecommendationDto> response = matchingService.getCompatibleCandidatesForJob(principal, jobId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Requisition candidate recommendations retrieved successfully", response));
    }

    @GetMapping("/match/jobs/{jobId}/candidates/{candidateId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateRecommendationDto>> evaluateCandidateForJob(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @PathVariable Long jobId,
            @PathVariable Long candidateId
    ) {
        CandidateRecommendationDto response = matchingService.evaluateCandidateForJob(principal, jobId, candidateId);
        return ResponseEntity.ok(ApiResponse.success("Candidate compatibility analysis retrieved successfully", response));
    }
}
