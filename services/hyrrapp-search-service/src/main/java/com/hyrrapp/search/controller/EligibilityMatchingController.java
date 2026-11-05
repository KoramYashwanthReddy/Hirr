package com.hyrrapp.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.eligibility.*;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * REST Controller for Candidate Experience, Qualification, and Eligibility Matching (Module 67).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/eligibility")
@RequiredArgsConstructor
public class EligibilityMatchingController {

    private final CandidateEligibilityService eligibilityService;

    /**
     * Evaluates a single candidate's experience, qualification, and criteria eligibility against a job requisition.
     */
    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<CandidateEligibilityResponseDto>> evaluateEligibility(
            @RequestBody CandidateEligibilityRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        log.info("REST: Candidate eligibility evaluation requested for candidateId={}, jobId={}",
                request.getCandidateId(), request.getJobId());

        CandidateEligibilityResponseDto response = eligibilityService.evaluateCandidateEligibility(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Candidate eligibility evaluated successfully", response));
    }

    /**
     * Batch evaluates multiple candidates against a job requisition, returning candidates ranked by eligibility status.
     */
    @PostMapping("/batch")
    public ResponseEntity<ApiResponse<BatchCandidateEligibilityResponseDto>> evaluateBatchEligibility(
            @RequestBody BatchCandidateEligibilityRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        log.info("REST: Batch candidate eligibility requested for jobId={}, candidateCount={}",
                request.getJobId(), request.getCandidateIds() != null ? request.getCandidateIds().size() : 0);

        BatchCandidateEligibilityResponseDto response = eligibilityService.evaluateBatchEligibility(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Batch candidate eligibility evaluated successfully", response));
    }

    /**
     * Returns a combined multi-dimensional assessment featuring Module 66 Skill Matching and Module 67 Eligibility Matching.
     */
    @PostMapping("/combined")
    public ResponseEntity<ApiResponse<CombinedCandidateEvaluationResponseDto>> evaluateCombined(
            @RequestBody CandidateEligibilityRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        log.info("REST: Combined skill and eligibility evaluation requested for candidateId={}, jobId={}",
                request.getCandidateId(), request.getJobId());

        CombinedCandidateEvaluationResponseDto response = eligibilityService.evaluateCombined(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Combined candidate evaluation completed successfully", response));
    }

    /**
     * Returns canonical qualification level tiers for UI filter configurations.
     */
    @GetMapping("/levels")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getQualificationLevels() {
        List<Map<String, Object>> levels = Arrays.stream(QualificationLevel.values())
                .filter(l -> l != QualificationLevel.NONE && l != QualificationLevel.OTHER)
                .map(l -> Map.<String, Object>of(
                        "name", l.name(),
                        "displayName", l.getDisplayName(),
                        "rank", l.getRank()
                ))
                .toList();

        return ResponseEntity.ok(ApiResponse.success("Qualification levels retrieved successfully", levels));
    }
}

