package com.hyrrapp.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.matchexplanation.*;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for Candidate Match Explanation and Evidence-Based Scoring (Module 68).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/match-explanation")
@RequiredArgsConstructor
public class MatchExplanationController {

    private final MatchExplanationService matchExplanationService;

    /**
     * Evaluates a candidate's comprehensive match explanation and evidence breakdown against a job requisition.
     */
    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<CandidateMatchExplanationResponseDto>> evaluateMatchExplanation(
            @RequestBody CandidateMatchExplanationRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        log.info("REST: Candidate match explanation requested for candidateId={}, jobId={}",
                request.getCandidateId(), request.getJobId());

        try {
            CandidateMatchExplanationResponseDto response = matchExplanationService.evaluateMatchExplanation(request, principal);
            return ResponseEntity.ok(ApiResponse.success("Match explanation evaluated successfully", response));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid match explanation request: {}", e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage(), "INVALID_MATCH_EXPLANATION_REQUEST"));
        } catch (SecurityException e) {
            log.warn("Unauthorized match explanation access: {}", e.getMessage());
            return ResponseEntity.status(403).body(ApiResponse.error(e.getMessage(), "MATCH_EXPLANATION_ACCESS_DENIED"));
        }
    }

    /**
     * Batch evaluates multiple candidates against a target requisition, returning ranked explanations.
     */
    @PostMapping("/batch")
    public ResponseEntity<ApiResponse<BatchMatchExplanationResponseDto>> evaluateBatchMatchExplanation(
            @RequestBody BatchMatchExplanationRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        log.info("REST: Batch match explanation requested for jobId={}, candidateCount={}",
                request.getJobId(), request.getCandidateIds() != null ? request.getCandidateIds().size() : 0);

        try {
            BatchMatchExplanationResponseDto response = matchExplanationService.evaluateBatchMatchExplanation(request, principal);
            return ResponseEntity.ok(ApiResponse.success("Batch match explanation evaluated successfully", response));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid batch match explanation request: {}", e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage(), "INVALID_BATCH_MATCH_REQUEST"));
        } catch (SecurityException e) {
            log.warn("Unauthorized batch match explanation access: {}", e.getMessage());
            return ResponseEntity.status(403).body(ApiResponse.error(e.getMessage(), "MATCH_EXPLANATION_ACCESS_DENIED"));
        }
    }

    /**
     * Side-by-side comparison of 2 to 5 candidates for a specific job requisition.
     */
    @PostMapping("/compare")
    public ResponseEntity<ApiResponse<CandidateComparisonResponseDto>> compareCandidates(
            @RequestBody CandidateComparisonRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        log.info("REST: Candidate comparison requested for jobId={}, candidateCount={}",
                request.getJobId(), request.getCandidateIds() != null ? request.getCandidateIds().size() : 0);

        try {
            CandidateComparisonResponseDto response = matchExplanationService.compareCandidates(request, principal);
            return ResponseEntity.ok(ApiResponse.success("Candidate comparison completed successfully", response));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid candidate comparison request: {}", e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage(), "INVALID_COMPARISON_REQUEST"));
        } catch (SecurityException e) {
            log.warn("Unauthorized candidate comparison access: {}", e.getMessage());
            return ResponseEntity.status(403).body(ApiResponse.error(e.getMessage(), "MATCH_EXPLANATION_ACCESS_DENIED"));
        }
    }

    /**
     * Retrieves current active dimension weights and configuration for match scoring.
     */
    @GetMapping("/config")
    public ResponseEntity<ApiResponse<MatchScoringConfigDto>> getScoringConfig() {
        return ResponseEntity.ok(ApiResponse.success("Match scoring configuration retrieved", matchExplanationService.getScoringConfig()));
    }

    /**
     * Updates dimension weights and parameters for match scoring (admin only).
     */
    @PutMapping("/config")
    public ResponseEntity<ApiResponse<MatchScoringConfigDto>> updateScoringConfig(
            @RequestBody MatchScoringConfigDto updatedConfig,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        try {
            MatchScoringConfigDto config = matchExplanationService.updateScoringConfig(updatedConfig, principal);
            return ResponseEntity.ok(ApiResponse.success("Match scoring configuration updated successfully", config));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage(), "INVALID_SCORING_CONFIG"));
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(ApiResponse.error(e.getMessage(), "CONFIG_UPDATE_FORBIDDEN"));
        }
    }
}

