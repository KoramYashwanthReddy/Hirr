package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.TalentPoolCandidateDto;
import com.hyrrapp.modules.recommendation.dto.TalentPoolSummaryDto;
import com.hyrrapp.modules.recommendation.dto.request.TalentPoolFilterRequest;
import com.hyrrapp.modules.recommendation.service.TalentPoolRecommendationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Similar Candidate & Talent Pool Recommendation Engine (Module 18).
 * Provides endpoints for authorized recruiters to:
 * - Discover dynamic talent pool archetypes and aggregate metrics
 * - Retrieve candidates within a talent pool using job-anchored, reference-candidate-anchored, or custom criteria
 * - Inspect individual talent pool definitions
 */
@RestController
@RequestMapping("/api/v1/recommendations/talent-pools")
@RequiredArgsConstructor
@Slf4j
public class TalentPoolRecommendationController {

    private final TalentPoolRecommendationService talentPoolService;

    /**
     * Retrieves all active talent pool summaries and candidate counts.
     */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<TalentPoolSummaryDto>>> getTalentPools(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<TalentPoolSummaryDto> pools = talentPoolService.getTalentPools(principal);
        return ResponseEntity.ok(ApiResponse.success("Talent pools retrieved successfully", pools));
    }

    /**
     * Retrieves detail and metrics for a specific talent pool archetype.
     */
    @GetMapping("/{poolId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<TalentPoolSummaryDto>> getTalentPoolDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String poolId
    ) {
        TalentPoolSummaryDto pool = talentPoolService.getTalentPoolDetail(principal, poolId);
        return ResponseEntity.ok(ApiResponse.success("Talent pool detail retrieved successfully", pool));
    }

    /**
     * Discovers and ranks candidates within a talent pool archetype or custom criteria cohort.
     */
    @GetMapping("/candidates")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<TalentPoolCandidateDto>>> discoverTalentPoolCandidates(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String poolId,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) Long referenceCandidateId,
            @RequestParam(required = false) List<String> skills,
            @RequestParam(required = false) String specialization,
            @RequestParam(required = false) String seniority,
            @RequestParam(required = false) Double minExperience,
            @RequestParam(required = false) Double maxExperience,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String workMode,
            @RequestParam(required = false) Double minScore,
            @RequestParam(required = false) Boolean hasApplied,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "RELEVANCE") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        int clampedSize = Math.min(Math.max(1, size), 50);
        Pageable pageable = PageRequest.of(Math.max(0, page), clampedSize);

        TalentPoolFilterRequest filter = TalentPoolFilterRequest.builder()
                .poolId(poolId)
                .jobId(jobId)
                .referenceCandidateId(referenceCandidateId)
                .skills(skills)
                .specialization(specialization)
                .seniority(seniority)
                .minExperience(minExperience)
                .maxExperience(maxExperience)
                .location(location)
                .workMode(workMode)
                .minScore(minScore)
                .hasApplied(hasApplied)
                .query(query)
                .sortBy(sortBy)
                .sortDirection(sortDirection)
                .build();

        PageResponse<TalentPoolCandidateDto> response = talentPoolService.discoverTalentPoolCandidates(principal, filter, pageable);
        return ResponseEntity.ok(ApiResponse.success("Talent pool candidates retrieved successfully", response));
    }
}
