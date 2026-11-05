package com.hyrrapp.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.crossprofile.*;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Cross-Profile Skill and Competency Matching (Module 69).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/cross-profile")
@RequiredArgsConstructor
public class CrossProfileMatchingController {

    private final CrossProfileMatchingService crossProfileMatchingService;

    /**
     * Compares multiple authorized candidate profiles to identify shared, unique, and complementary skills.
     */
    @PostMapping("/compare-profiles")
    public ResponseEntity<ApiResponse<CrossProfileComparisonResponseDto>> compareProfiles(
            @RequestBody CrossProfileComparisonRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        log.info("REST: Cross-profile comparison requested for candidates={}", request.getCandidateIds());

        try {
            CrossProfileComparisonResponseDto response = crossProfileMatchingService.compareProfiles(request, principal);
            return ResponseEntity.ok(ApiResponse.success("Cross-profile comparison evaluated successfully", response));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid cross-profile comparison request: {}", e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage(), "INVALID_CROSS_PROFILE_REQUEST"));
        } catch (SecurityException e) {
            log.warn("Unauthorized cross-profile comparison access: {}", e.getMessage());
            return ResponseEntity.status(403).body(ApiResponse.error(e.getMessage(), "CROSS_PROFILE_ACCESS_DENIED"));
        }
    }

    /**
     * Compares multiple candidate profiles against a specific job requisition's requirements.
     */
    @PostMapping("/compare-against-job")
    public ResponseEntity<ApiResponse<CandidateJobComparisonResponseDto>> compareAgainstJob(
            @RequestBody CandidateJobComparisonRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        log.info("REST: Candidate-to-job comparison requested for jobId={}, candidates={}",
                request.getJobId(), request.getCandidateIds());

        try {
            CandidateJobComparisonResponseDto response = crossProfileMatchingService.compareAgainstJob(request, principal);
            return ResponseEntity.ok(ApiResponse.success("Job requirement comparison evaluated successfully", response));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid candidate-job comparison request: {}", e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage(), "INVALID_JOB_COMPARISON_REQUEST"));
        } catch (SecurityException e) {
            log.warn("Unauthorized candidate-job comparison access: {}", e.getMessage());
            return ResponseEntity.status(403).body(ApiResponse.error(e.getMessage(), "JOB_COMPARISON_ACCESS_DENIED"));
        }
    }

    /**
     * Retrieves the server-governed competency framework and skill mappings.
     */
    @GetMapping("/competency-framework")
    public ResponseEntity<ApiResponse<List<CompetencyDefinitionDto>>> getCompetencyFramework() {
        List<CompetencyDefinitionDto> framework = crossProfileMatchingService.getCompetencyFramework();
        return ResponseEntity.ok(ApiResponse.success("Competency framework retrieved successfully", framework));
    }
}

