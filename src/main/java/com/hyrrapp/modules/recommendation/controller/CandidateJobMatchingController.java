package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.matching.CandidateJobMatchingInputDto;
import com.hyrrapp.modules.candidate.matching.CandidateJobMatchingInputService;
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
    private final CandidateJobMatchingInputService candidateJobMatchingInputService;
    private final com.hyrrapp.modules.candidate.matching.CanonicalCandidateJobMatchingService canonicalCandidateJobMatchingService;
    private final com.hyrrapp.modules.auth.repository.UserRepository userRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine> featureEvaluationEngineProvider;

    private boolean isFeatureEnabled(String flagKey, UserPrincipal principal) {
        if (featureEvaluationEngineProvider == null) return true;
        var engine = featureEvaluationEngineProvider.getIfAvailable();
        if (engine == null) return true;
        try {
            if (principal != null) {
                var ctx = com.hyrrapp.modules.featureflag.dto.FeatureEvaluationContext.builder()
                        .userId(principal.getId())
                        .role(principal.getRole() != null ? principal.getRole().name() : null)
                        .build();
                return engine.isEnabled(flagKey, ctx);
            }
            return engine.isEnabled(flagKey);
        } catch (Exception ex) {
            return true;
        }
    }

    public CandidateJobMatchingController(CandidateJobMatchingService matchingService) {
        this(matchingService, null, null, null, null);
    }

    public CandidateJobMatchingController(
            CandidateJobMatchingService matchingService,
            ExplainableMatchScoringService explainableMatchScoringService) {
        this(matchingService, explainableMatchScoringService, null, null, null);
    }

    @Autowired
    public CandidateJobMatchingController(
            CandidateJobMatchingService matchingService,
            ExplainableMatchScoringService explainableMatchScoringService,
            @Autowired(required = false) CandidateJobMatchingInputService candidateJobMatchingInputService,
            @Autowired(required = false) com.hyrrapp.modules.candidate.matching.CanonicalCandidateJobMatchingService canonicalCandidateJobMatchingService,
            @Autowired(required = false) com.hyrrapp.modules.auth.repository.UserRepository userRepository) {
        this.matchingService = matchingService;
        this.explainableMatchScoringService = explainableMatchScoringService;
        this.candidateJobMatchingInputService = candidateJobMatchingInputService;
        this.canonicalCandidateJobMatchingService = canonicalCandidateJobMatchingService;
        this.userRepository = userRepository;
    }

    private UserPrincipal resolvePrincipal(UserPrincipal principal) {
        if (principal != null && principal.getId() != null) {
            return principal;
        }
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            String email = auth.getName();
            if (userRepository != null && email != null) {
                var userOpt = userRepository.findByEmail(email);
                if (userOpt.isPresent()) {
                    var u = userOpt.get();
                    return UserPrincipal.builder()
                            .id(u.getId())
                            .email(u.getEmail())
                            .firstName(u.getFirstName())
                            .lastName(u.getLastName())
                            .role(u.getRole())
                            .enabled(u.isActive())
                            .authorities(auth.getAuthorities())
                            .build();
                }
            }
        }
        return principal;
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
        principal = resolvePrincipal(principal);
        if (!isFeatureEnabled(com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags.FLAG_EXPLAINABLE_MATCH, principal)) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.error("Explainable match scoring is currently disabled"));
        }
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
        principal = resolvePrincipal(principal);
        if (!isFeatureEnabled(com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags.FLAG_EXPLAINABLE_MATCH, principal)) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.error("Explainable match scoring is currently disabled"));
        }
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
        principal = resolvePrincipal(principal);
        if (!isFeatureEnabled(com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags.FLAG_EXPLAINABLE_MATCH, principal)) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.error("Explainable match scoring is currently disabled"));
        }
        Long candidateId = principal != null ? principal.getId() : null;
        log.info("Retrieving explainable match for candidate {} against job {}", candidateId, jobId);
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
        principal = resolvePrincipal(principal);
        Long callerId = principal != null ? principal.getId() : null;
        log.info("Recruiter {} retrieving explainable match for candidate {} against job {}", callerId, candidateId, jobId);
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
        principal = resolvePrincipal(principal);
        Long callerId = principal != null ? principal.getId() : null;
        log.info("Recomputing explainable match for job {} (caller: {})", jobId, callerId);
        ExplainableMatchResultDto result = explainableMatchScoringService.evaluateExplainableMatch(principal, jobId, candidateId, true);
        return ResponseEntity.ok(ApiResponse.success("Match score and explanation recomputed successfully", result));
    }

    /**
     * Module 21: Retrieves candidate-to-job matching input breakdown (matching vs missing skills,
     * experience comparison, qualifications, certifications) without arbitrary scores or fabricated defaults.
     */
    @GetMapping({"/match/jobs/{jobId}/inputs", "/jobs/{jobId}/match/inputs"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateJobMatchingInputDto>> getJobMatchingInputs(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long jobId
    ) {
        principal = resolvePrincipal(principal);
        Long candidateId = principal != null ? principal.getId() : null;
        log.info("Candidate {} retrieving matching input preparation for job {}", candidateId, jobId);
        CandidateJobMatchingInputDto inputDto = candidateJobMatchingInputService.prepareMatchingInput(principal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Candidate-to-job matching inputs retrieved successfully", inputDto));
    }

    /**
     * Module 23: Retrieves standardized, canonical match score and compatibility assessment
     * for the authenticated candidate against a target job posting.
     */
    @GetMapping({"/match/jobs/{jobId}/canonical", "/jobs/{jobId}/match/canonical"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto>> getCanonicalJobMatch(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long jobId
    ) {
        principal = resolvePrincipal(principal);
        Long candidateId = principal != null ? principal.getId() : null;
        log.info("Candidate {} retrieving canonical job matching for job {}", candidateId, jobId);
        com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto result = (canonicalCandidateJobMatchingService != null)
                ? canonicalCandidateJobMatchingService.evaluateJobMatch(principal, jobId)
                : com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto.unavailable(jobId, candidateId, "SERVICE_UNAVAILABLE", "Canonical matching service temporarily unavailable.");
        return ResponseEntity.ok(ApiResponse.success("Canonical candidate job match retrieved successfully", result));
    }
}
