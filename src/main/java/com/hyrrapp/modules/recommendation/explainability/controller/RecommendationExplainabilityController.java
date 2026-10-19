package com.hyrrapp.modules.recommendation.explainability.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.explainability.dto.MatchReasonDetailDto;
import com.hyrrapp.modules.recommendation.explainability.dto.MatchReasonRequest;
import com.hyrrapp.modules.recommendation.explainability.dto.RecommendationExplanationDto;
import com.hyrrapp.modules.recommendation.explainability.model.ExplanationFactorCategory;
import com.hyrrapp.modules.recommendation.explainability.service.RecommendationExplainabilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API Controller for Module 23: Recommendation Explainability & Match Reason Engine.
 * Exposes evidence-based explanation and match reason endpoints across all recommendation categories.
 */
@RestController
@RequestMapping("/api/v1/recommendations/explain")
@RequiredArgsConstructor
@Slf4j
public class RecommendationExplainabilityController {

    private final RecommendationExplainabilityService explainabilityService;

    /**
     * Retrieves an evidence-based explanation for a recommendation entity.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<RecommendationExplanationDto>> getExplanation(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam RecommendationCategory category,
            @RequestParam Long targetId
    ) {
        RecommendationExplanationDto explanation = explainabilityService.explainRecommendation(
                principal,
                category,
                targetId,
                null
        );
        return ResponseEntity.ok(ApiResponse.success("Explanation generated successfully", explanation));
    }

    /**
     * Evaluates a recommendation explanation with contextual signals or overrides.
     */
    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<RecommendationExplanationDto>> evaluateExplanation(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody MatchReasonRequest request
    ) {
        RecommendationExplanationDto explanation = explainabilityService.explainRecommendation(
                principal,
                request.getCategory(),
                request.getTargetId(),
                request.getContextualSignals()
        );
        return ResponseEntity.ok(ApiResponse.success("Explanation evaluated successfully", explanation));
    }

    /**
     * Deep-dive match reason evaluation for a candidate-job pairing.
     */
    @PostMapping("/candidate-match")
    public ResponseEntity<ApiResponse<MatchReasonDetailDto>> getCandidateJobMatchReason(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody MatchReasonRequest request
    ) {
        Long jobId = (request.getJobId() != null) ? request.getJobId() : request.getTargetId();
        Long candidateId = request.getCandidateId();

        MatchReasonDetailDto detail = explainabilityService.explainCandidateJobMatch(principal, jobId, candidateId);
        return ResponseEntity.ok(ApiResponse.success("Candidate match reason evaluated successfully", detail));
    }

    /**
     * Returns the full list of supported explanation factor categories.
     */
    @GetMapping("/factors")
    public ResponseEntity<ApiResponse<List<ExplanationFactorCategory>>> getSupportedFactors() {
        List<ExplanationFactorCategory> factors = explainabilityService.getSupportedFactorCategories();
        return ResponseEntity.ok(ApiResponse.success(factors));
    }

    /**
     * Evicts cached explanation for a target entity.
     */
    @PostMapping("/cache/clear")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> clearExplanationCache(
            @RequestParam(required = false) Long targetId,
            @RequestParam(required = false) RecommendationCategory category
    ) {
        explainabilityService.invalidateExplanationCache(targetId, category);
        return ResponseEntity.ok(ApiResponse.success("Explanation cache evicted successfully", null));
    }
}
