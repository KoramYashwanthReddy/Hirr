package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.response.JobCompatibilityResponseDto;
import com.hyrrapp.modules.recommendation.explainability.dto.ExplainableMatchResultDto;
import com.hyrrapp.modules.recommendation.explainability.service.ExplainableMatchScoringService;
import com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller exposing Candidate-to-Job Matching, Compatibility Scoring, and Explainable Matching (Module 18).
 * Supports both candidate self-assessment for job postings and authorized recruiter candidate discovery.
 */
@RestController
@RequestMapping({"/api/v1/recommendations", "/api/recommendations"})
@Slf4j
public class CandidateJobMatchingController {

    private final CandidateJobMatchingService matchingService;
    private final ExplainableMatchScoringService explainableMatchScoringService;

    public CandidateJobMatchingController(CandidateJobMatchingService matchingService) {
        this(matchingService, null);
    }

    @Autowired
    public CandidateJobMatchingController(
            CandidateJobMatchingService matchingService,
            ExplainableMatchScoringService explainableMatchScoringService) {
        this.matchingService = matchingService;
        this.explainableMatchScoringService = explainableMatchScoringService;
    }

    /**
     * Evaluates compatibility of the authenticated candidate against a target job posting.
     */
    @GetMapping({"/match/jobs/{jobId}", "/jobs/{jobId}/match"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobCompatibilityResponseDto>> evaluateJobCompatibility(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long jobId
    ) {
        JobCompatibilityResponseDto response = matchingService.evaluateJobCompatibility(principal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Job compatibility evaluation retrieved successfully", response));
    }

    /**
     * Retrieves structured skills gap analysis for the authenticated candidate against a target job posting.
     */
    @GetMapping({"/match/jobs/{jobId}/skills-gap", "/jobs/{jobId}/skills-gap"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.recommendation.dto.response.JobSkillsGapResponseDto>> getJobSkillsGap(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long jobId
    ) {
        com.hyrrapp.modules.recommendation.dto.response.JobSkillsGapResponseDto response = matchingService.getJobSkillsGap(principal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Skills gap analysis retrieved successfully", response));
    }

    /**
     * Retrieves active job opportunities ranked by compatibility score for the authenticated candidate.
     */
    @GetMapping("/match/jobs")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<JobCompatibilityResponseDto>>> getCompatibleJobs(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        int clampedSize = Math.min(Math.max(1, size), 50);
        Pageable pageable = PageRequest.of(Math.max(0, page), clampedSize);
        PageResponse<JobCompatibilityResponseDto> response = matchingService.getCompatibleJobsForCandidate(principal, pageable);
        return ResponseEntity.ok(ApiResponse.success("Compatible job recommendations retrieved successfully", response));
    }

    /**
     * Retrieves ranked, compatible candidate talent pool for a specific requisition (Authorized Recruiters/Hiring Managers).
     */
    @GetMapping("/match/jobs/{jobId}/candidates")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<CandidateRecommendationDto>>> getCompatibleCandidatesForJob(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long jobId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        int clampedSize = Math.min(Math.max(1, size), 50);
        Pageable pageable = PageRequest.of(Math.max(0, page), clampedSize);
        PageResponse<CandidateRecommendationDto> response = matchingService.getCompatibleCandidatesForJob(principal, jobId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Requisition candidate recommendations retrieved successfully", response));
    }

    /**
     * Evaluates a specific candidate's compatibility for a requisition (Authorized Recruiters/Hiring Managers).
     */
    @GetMapping("/match/jobs/{jobId}/candidates/{candidateId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateRecommendationDto>> evaluateCandidateForJob(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long jobId,
            @PathVariable Long candidateId
    ) {
        CandidateRecommendationDto response = matchingService.evaluateCandidateForJob(principal, jobId, candidateId);
        return ResponseEntity.ok(ApiResponse.success("Candidate compatibility analysis retrieved successfully", response));
    }

    /**
     * Module 18: Retrieves deterministic, explainable match scoring breakdown for the authenticated candidate.
     */
    @GetMapping({"/match/jobs/{jobId}/explanation", "/jobs/{jobId}/match/explanation"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ExplainableMatchResultDto>> getExplainableMatch(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long jobId
    ) {
        log.info("Retrieving explainable match for candidate {} against job {}", principal.getId(), jobId);
        ExplainableMatchResultDto result = explainableMatchScoringService.evaluateExplainableMatch(principal, jobId, null, false);
        return ResponseEntity.ok(ApiResponse.success("Explainable match breakdown retrieved successfully", result));
    }

    /**
     * Module 18: Retrieves deterministic, explainable match scoring breakdown for a specific candidate (Recruiter caller).
     */
    @GetMapping("/match/jobs/{jobId}/candidates/{candidateId}/explanation")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ExplainableMatchResultDto>> getExplainableCandidateMatch(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long jobId,
            @PathVariable Long candidateId
    ) {
        log.info("Recruiter {} retrieving explainable match for candidate {} against job {}", principal.getId(), candidateId, jobId);
        ExplainableMatchResultDto result = explainableMatchScoringService.evaluateExplainableMatch(principal, jobId, candidateId, false);
        return ResponseEntity.ok(ApiResponse.success("Candidate explainable match breakdown retrieved successfully", result));
    }

    /**
     * Module 18: Forces recalculation of explainable match scoring when underlying candidate or job data changes.
     */
    @PostMapping({"/match/jobs/{jobId}/recompute", "/jobs/{jobId}/match/recompute"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ExplainableMatchResultDto>> recomputeMatch(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long jobId,
            @RequestParam(required = false) Long candidateId
    ) {
        log.info("Recomputing explainable match for job {} (caller: {})", jobId, principal.getId());
        ExplainableMatchResultDto result = explainableMatchScoringService.evaluateExplainableMatch(principal, jobId, candidateId, true);
        return ResponseEntity.ok(ApiResponse.success("Match score and explanation recomputed successfully", result));
    }
}
