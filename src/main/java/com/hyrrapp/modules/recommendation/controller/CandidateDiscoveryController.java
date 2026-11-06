package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.criteria.RecommendationSearchFilterValidator;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CandidateDiscoveryFilterRequest;
import com.hyrrapp.modules.recommendation.dto.request.CandidateDismissalRequest;
import com.hyrrapp.modules.recommendation.dto.response.CandidateDiscoveryContextDto;
import com.hyrrapp.modules.recommendation.service.CandidateDiscoveryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Personalized Candidate Discovery & Recommendation Engine (Module 17).
 * Exposes endpoints for authorized recruiters, hiring managers, and company administrators to:
 * - Discover and filter suitable candidates for active job requisitions
 * - Retrieve company discovery context and active job requisitions
 * - Retrieve detailed candidate compatibility evaluations
 * - Dismiss candidate recommendations and reverse dismissals
 * Standardized under Module 30: Search, Filtering, Sorting & Pagination Integration.
 */
@RestController
@RequestMapping("/api/v1/recommendations/candidates")
@RequiredArgsConstructor
@Slf4j
public class CandidateDiscoveryController {

    private final CandidateDiscoveryService discoveryService;
    private final com.hyrrapp.modules.recommendation.service.SimilarCandidateService similarCandidateService;
    private final RecommendationSearchFilterValidator searchFilterValidator;

    /**
     * Retrieves ranked, personalized candidate recommendations matching job requirements and discovery filters.
     */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<CandidateRecommendationDto>>> discoverCandidates(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) List<String> skills,
            @RequestParam(required = false) List<Long> canonicalSkillIds,
            @RequestParam(required = false, defaultValue = "ANY") String skillMatchingMode,
            @RequestParam(required = false) List<String> requiredSkills,
            @RequestParam(required = false) List<String> optionalSkills,
            @RequestParam(required = false) String educationLevel,
            @RequestParam(required = false) Double minExperience,
            @RequestParam(required = false) Double maxExperience,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String workMode,
            @RequestParam(required = false) Double minScore,
            @RequestParam(required = false) String compatibilityLevel,
            @RequestParam(required = false) Boolean hasApplied,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "COMPATIBILITY") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        String cleanQuery = searchFilterValidator.sanitizeSearchQuery(query);
        searchFilterValidator.validateCandidateExperienceRange(minExperience, maxExperience);
        searchFilterValidator.validateMatchScore(minScore != null ? minScore.intValue() : null);
        searchFilterValidator.validateSortField(sortBy, List.of("COMPATIBILITY", "EXPERIENCE", "NAME", "RECENT"));

        Sort.Direction direction = searchFilterValidator.resolveSortDirection(sortDirection);
        Pageable pageable = searchFilterValidator.buildBoundedPageable(page, size, null, direction);

        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder()
                .jobId(jobId)
                .skills(skills)
                .canonicalSkillIds(canonicalSkillIds)
                .skillMatchingMode(skillMatchingMode)
                .requiredSkills(requiredSkills)
                .optionalSkills(optionalSkills)
                .educationLevel(educationLevel)
                .minExperience(minExperience)
                .maxExperience(maxExperience)
                .location(location)
                .workMode(workMode)
                .minScore(minScore)
                .compatibilityLevel(compatibilityLevel)
                .hasApplied(hasApplied)
                .query(cleanQuery)
                .sortBy(sortBy)
                .sortDirection(direction.name())
                .build();

        PageResponse<CandidateRecommendationDto> response = discoveryService.discoverCandidates(principal, filter, pageable);
        return ResponseEntity.ok(ApiResponse.success("Candidate recommendations retrieved successfully", response));
    }

    /**
     * Backward-compatible overload for existing programmatic invocations and unit tests.
     */
    public ResponseEntity<ApiResponse<PageResponse<CandidateRecommendationDto>>> discoverCandidates(
            UserPrincipal principal,
            Long jobId,
            List<String> skills,
            Double minExperience,
            Double maxExperience,
            String location,
            String workMode,
            Double minScore,
            String compatibilityLevel,
            Boolean hasApplied,
            String query,
            String sortBy,
            String sortDirection,
            int page,
            int size
    ) {
        return discoverCandidates(principal, jobId, skills, null, "ANY", null, null, null,
                minExperience, maxExperience, location, workMode, minScore, compatibilityLevel,
                hasApplied, query, sortBy, sortDirection, page, size);
    }

    /**
     * Retrieves the recruiter's active company context and available job requisitions.
     */
    @GetMapping("/context")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateDiscoveryContextDto>> getDiscoveryContext(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        CandidateDiscoveryContextDto context = discoveryService.getDiscoveryContext(principal);
        return ResponseEntity.ok(ApiResponse.success("Candidate discovery context retrieved successfully", context));
    }

    /**
     * Retrieves an in-depth compatibility and profile breakdown for a specific candidate.
     */
    @GetMapping("/{candidateId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateRecommendationDto>> getCandidateDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long candidateId,
            @RequestParam(required = false) Long jobId
    ) {
        CandidateRecommendationDto detail = discoveryService.getCandidateDetail(principal, candidateId, jobId);
        return ResponseEntity.ok(ApiResponse.success("Candidate recommendation detail retrieved successfully", detail));
    }

    /**
     * Dismisses a candidate recommendation, suppressing them from future discovery feeds for this recruiter.
     */
    @PostMapping("/{candidateId}/dismiss")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> dismissCandidate(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long candidateId,
            @Valid @RequestBody(required = false) CandidateDismissalRequest request
    ) {
        discoveryService.dismissCandidate(principal, candidateId, request);
        return ResponseEntity.ok(ApiResponse.success("Candidate recommendation dismissed successfully", null));
    }

    /**
     * Reverts a prior candidate recommendation dismissal.
     */
    @DeleteMapping("/{candidateId}/dismiss")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> undoDismissCandidate(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long candidateId
    ) {
        discoveryService.undoDismissCandidate(principal, candidateId);
        return ResponseEntity.ok(ApiResponse.success("Candidate recommendation dismissal reversed successfully", null));
    }

    /**
     * Saves or bookmarks a candidate recommendation for future review and shortlisting.
     */
    @PostMapping("/{candidateId}/save")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> saveCandidate(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long candidateId,
            @RequestParam(required = false) Long jobId
    ) {
        discoveryService.saveCandidate(principal, candidateId, jobId);
        return ResponseEntity.ok(ApiResponse.success("Candidate saved to your shortlist", null));
    }

    /**
     * Removes a candidate recommendation from the recruiter's saved collection.
     */
    @DeleteMapping("/{candidateId}/save")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> unsaveCandidate(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long candidateId
    ) {
        discoveryService.unsaveCandidate(principal, candidateId);
        return ResponseEntity.ok(ApiResponse.success("Candidate removed from saved collection", null));
    }

    /**
     * Retrieves the paginated list of saved/shortlisted candidates for the recruiter.
     */
    @GetMapping("/saved")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<CandidateRecommendationDto>>> getSavedCandidates(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = searchFilterValidator.buildBoundedPageable(page, size, null, Sort.Direction.DESC);
        PageResponse<CandidateRecommendationDto> response = discoveryService.getSavedCandidates(principal, pageable);
        return ResponseEntity.ok(ApiResponse.success("Saved candidates retrieved successfully", response));
    }

    /**
     * Retrieves candidates professionally similar to a reference candidate (Module 18).
     */
    @GetMapping("/{candidateId}/similar")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<com.hyrrapp.modules.recommendation.dto.SimilarCandidateDto>>> getSimilarCandidates(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long candidateId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = searchFilterValidator.buildBoundedPageable(page, size, null, Sort.Direction.DESC);
        PageResponse<com.hyrrapp.modules.recommendation.dto.SimilarCandidateDto> response =
                similarCandidateService.getSimilarCandidates(principal, candidateId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Similar candidate recommendations retrieved successfully", response));
    }

    /**
     * Compares two candidates side-by-side across 7 normalized similarity dimensions (Module 18).
     */
    @GetMapping("/compare")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.recommendation.dto.SimilarCandidateDto>> compareCandidates(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam Long referenceCandidateId,
            @RequestParam Long targetCandidateId
    ) {
        com.hyrrapp.modules.recommendation.dto.SimilarCandidateDto comparison =
                similarCandidateService.compareCandidates(principal, referenceCandidateId, targetCandidateId);
        return ResponseEntity.ok(ApiResponse.success("Candidate comparison completed successfully", comparison));
    }
}

