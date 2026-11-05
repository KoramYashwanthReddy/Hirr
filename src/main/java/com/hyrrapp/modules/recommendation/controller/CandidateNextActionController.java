package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.ApplicationNextStepDto;
import com.hyrrapp.modules.recommendation.dto.CandidateCareerInsightDto;
import com.hyrrapp.modules.recommendation.dto.CandidateNextActionDto;
import com.hyrrapp.modules.recommendation.dto.DeterministicRelevanceScoreDto;
import com.hyrrapp.modules.recommendation.dto.RelevanceScoreEvaluationRequest;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CandidateCareerInsightsService;
import com.hyrrapp.modules.recommendation.service.DeterministicRelevanceScoringEngine;
import com.hyrrapp.modules.recommendation.service.NextBestActionEngine;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Candidate Next-Best Actions, Career Insights,
 * Application Next Steps, and Deterministic Relevance Scoring (Module 31).
 */
@RestController
@RequestMapping("/api/v1/recommendations/candidate")
@RequiredArgsConstructor
@Slf4j
public class CandidateNextActionController {

    private final NextBestActionEngine nextBestActionEngine;
    private final CandidateCareerInsightsService candidateInsightsService;
    private final DeterministicRelevanceScoringEngine scoringEngine;
    private final RecommendationSecurityValidator securityValidator;

    /**
     * Retrieves prioritized next-best actions for the authenticated candidate.
     */
    @GetMapping("/next-actions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CandidateNextActionDto>>> getCandidateNextActions(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        securityValidator.assertUserNotAdmin(principal);
        List<CandidateNextActionDto> actions = nextBestActionEngine.getCandidateNextActions(principal);
        return ResponseEntity.ok(ApiResponse.success("Candidate next actions retrieved successfully", actions));
    }

    /**
     * Retrieves rule-based career insights derived from the authenticated candidate's profile.
     */
    @GetMapping("/insights")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CandidateCareerInsightDto>>> getCandidateCareerInsights(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        securityValidator.assertUserNotAdmin(principal);
        List<CandidateCareerInsightDto> insights = candidateInsightsService.generateCareerInsights(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Candidate career insights retrieved successfully", insights));
    }

    /**
     * Retrieves recommended next steps for each active job application of the authenticated candidate.
     */
    @GetMapping("/applications/next-steps")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ApplicationNextStepDto>>> getApplicationNextSteps(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        securityValidator.assertUserNotAdmin(principal);
        List<ApplicationNextStepDto> nextSteps = candidateInsightsService.getApplicationNextSteps(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Application next steps retrieved successfully", nextSteps));
    }

    /**
     * Evaluates transparent, deterministic relevance score between a candidate and a target job.
     */
    @PostMapping("/match/evaluate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<DeterministicRelevanceScoreDto>> evaluateMatchScore(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody RelevanceScoreEvaluationRequest request
    ) {
        Long targetCandidateId = request.getCandidateId() != null ? request.getCandidateId() : principal.getId();

        // Security check: non-recruiter candidate can only evaluate their own score
        if (!targetCandidateId.equals(principal.getId())) {
            securityValidator.assertCategoryPermittedForRole(
                    com.hyrrapp.modules.recommendation.enums.RecommendationCategory.CANDIDATES,
                    principal
            );
        }

        DeterministicRelevanceScoreDto score;
        if (request.getCandidateSkills() != null || request.getCandidateExperienceYears() != null) {
            // Evaluates using explicit client parameters (e.g. what-if / simulation analysis)
            score = scoringEngine.calculateScore(
                    request.getCandidateSkills(),
                    request.getCandidateExperienceYears(),
                    request.getCandidateLocation(),
                    request.getCandidateWorkModePreference(),
                    request.getCandidateEmploymentTypePreference(),
                    null, // Resolved from job
                    null,
                    null,
                    null,
                    null,
                    null
            );
        } else {
            // Evaluates using repository verified entities
            score = scoringEngine.evaluateCandidateForJob(targetCandidateId, request.getJobId());
        }

        return ResponseEntity.ok(ApiResponse.success("Relevance score evaluated successfully", score));
    }
}

