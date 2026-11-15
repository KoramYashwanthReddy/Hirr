package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
import com.hyrrapp.modules.search.dto.JobSearchFilterSummaryDto;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import com.hyrrapp.modules.search.dto.JobSearchSuggestionDto;
import com.hyrrapp.modules.search.service.JobSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

/**
 * Controller for Job Discovery, Search Queries, Multi-facet Filtering, Autocomplete, and Bookmarks.
 */
@RestController
@RequestMapping("/api/v1/jobs")
public class JobSearchController {
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.auth.repository.UserRepository userRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.recommendation.service.RecommendationFeedbackService recommendationFeedbackService;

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

    private final JobSearchService jobSearchService;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.jobs.service.JobDetailsService> jobDetailsServiceProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceService> verificationEvidenceServiceProvider;

    @org.springframework.beans.factory.annotation.Autowired
    public JobSearchController(
            JobSearchService jobSearchService,
            org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.jobs.service.JobDetailsService> jobDetailsServiceProvider,
            org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceService> verificationEvidenceServiceProvider) {
        this.jobSearchService = jobSearchService;
        this.jobDetailsServiceProvider = jobDetailsServiceProvider;
        this.verificationEvidenceServiceProvider = verificationEvidenceServiceProvider;
    }

    public JobSearchController(
            JobSearchService jobSearchService,
            org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.jobs.service.JobDetailsService> jobDetailsServiceProvider) {
        this(jobSearchService, jobDetailsServiceProvider, null);
    }

    public JobSearchController(JobSearchService jobSearchService) {
        this(jobSearchService, null, null);
    }

    @GetMapping({"", "/search"})
    public ResponseEntity<ApiResponse<PageResponse<JobSearchResultDto>>> searchJobs(
            @RequestParam(required = false, name = "q") String q,
            @RequestParam(required = false, name = "query") String query,
            @RequestParam(required = false, name = "location") String location,
            @RequestParam(required = false, name = "workplace") List<String> workplace,
            @RequestParam(required = false, name = "workMode") String workMode,
            @RequestParam(required = false, name = "employmentType") String employmentType,
            @RequestParam(required = false, name = "employmentTypes") List<String> employmentTypes,
            @RequestParam(required = false, name = "experienceLevel") String experienceLevel,
            @RequestParam(required = false, name = "experienceLevels") List<String> experienceLevels,
            @RequestParam(required = false, name = "department") String department,
            @RequestParam(required = false, name = "skills") String skills,
            @RequestParam(required = false, name = "company") String company,
            @RequestParam(required = false, name = "companyId") Long companyId,
            @RequestParam(required = false, name = "categoryId") Long categoryId,
            @RequestParam(required = false, name = "categorySlug") String categorySlug,
            @RequestParam(required = false, name = "locationId") Long locationId,
            @RequestParam(required = false, name = "salaryMin") Integer salaryMin,
            @RequestParam(required = false, name = "salaryMax") Integer salaryMax,
            @RequestParam(required = false, name = "minSalary") Integer minSalary,
            @RequestParam(required = false, name = "maxSalary") Integer maxSalary,
            @RequestParam(required = false, defaultValue = "INR", name = "currency") String currency,
            @RequestParam(required = false, name = "payPeriod") String payPeriod,
            @RequestParam(required = false, name = "minExperience") Integer minExperience,
            @RequestParam(required = false, name = "maxExperience") Integer maxExperience,
            @RequestParam(required = false, name = "educationLevel") String educationLevel,
            @RequestParam(required = false, name = "postedWithin") Integer postedWithin,
            @RequestParam(required = false, defaultValue = "ACTIVE", name = "status") String status,
            @RequestParam(required = false, name = "easyApply") Boolean easyApply,
            @RequestParam(required = false, name = "under10Applicants") Boolean under10Applicants,
            @RequestParam(required = false, name = "isFeatured") Boolean isFeatured,
            @RequestParam(required = false, defaultValue = "RELEVANCE", name = "sort") String sort,
            @RequestParam(required = false, name = "sortBy") String sortBy,
            @RequestParam(required = false, name = "sortDirection") String sortDirection,
            @RequestParam(required = false, defaultValue = "0", name = "page") int page,
            @RequestParam(required = false, defaultValue = "20", name = "size") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String searchTerm = (q != null && !q.isBlank()) ? q : query;
        List<String> skillsList = (skills != null && !skills.isBlank())
                ? Arrays.asList(skills.split("[,;|/]")) : null;

        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .query(searchTerm)
                .location(location)
                .locationId(locationId)
                .categoryId(categoryId)
                .categorySlug(categorySlug)
                .workplace(workplace)
                .workMode(workMode)
                .employmentType(employmentType)
                .employmentTypes(employmentTypes)
                .experienceLevel(experienceLevel)
                .experienceLevels(experienceLevels)
                .minExperience(minExperience)
                .maxExperience(maxExperience)
                .educationLevel(educationLevel)
                .department(department)
                .skills(skillsList)
                .company(company)
                .companyId(companyId)
                .salaryMin(salaryMin != null ? salaryMin : minSalary)
                .salaryMax(salaryMax != null ? salaryMax : maxSalary)
                .minSalary(minSalary)
                .maxSalary(maxSalary)
                .currency(currency)
                .payPeriod(payPeriod)
                .postedWithin(postedWithin)
                .status(status)
                .easyApply(easyApply)
                .under10Applicants(under10Applicants)
                .isFeatured(isFeatured)
                .sort(sortBy != null && !sortBy.isBlank() ? sortBy : sort)
                .sortBy(sortBy)
                .sortDirection(sortDirection)
                .page(page)
                .size(size)
                .build();

        userPrincipal = resolvePrincipal(userPrincipal);
        boolean enhancedFilters = isFeatureEnabled(com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags.FLAG_ENHANCED_FILTERS, userPrincipal);
        if (!enhancedFilters) {
            criteria.setSalaryMin(null);
            criteria.setSalaryMax(null);
            criteria.setMinSalary(null);
            criteria.setMaxSalary(null);
            criteria.setWorkplace(null);
            criteria.setWorkMode(null);
            criteria.setUnder10Applicants(null);
        }
        Long userId = (userPrincipal != null) ? userPrincipal.getId() : null;
        PageResponse<JobSearchResultDto> results = jobSearchService.searchJobs(criteria, userId);
        return ResponseEntity.ok(ApiResponse.success("Jobs retrieved successfully", results));
    }

    @GetMapping("/search/filters")
    public ResponseEntity<ApiResponse<JobSearchFilterSummaryDto>> getFilterSummary(
            @RequestParam(required = false) Long companyId) {
        JobSearchFilterSummaryDto summary = jobSearchService.getFilterSummary(companyId);
        return ResponseEntity.ok(ApiResponse.success("Search filter facets retrieved successfully", summary));
    }

    @GetMapping("/search/suggestions")
    public ResponseEntity<ApiResponse<List<JobSearchSuggestionDto>>> getSuggestions(
            @RequestParam(required = false, defaultValue = "", name = "q") String q,
            @RequestParam(required = false, defaultValue = "", name = "query") String query,
            @RequestParam(required = false, defaultValue = "10") int limit) {
        String searchTerm = (q != null && !q.isBlank()) ? q : query;
        List<JobSearchSuggestionDto> suggestions = jobSearchService.getSuggestions(searchTerm, limit);
        return ResponseEntity.ok(ApiResponse.success("Search suggestions retrieved successfully", suggestions));
    }

    @GetMapping("/{id:[0-9]+}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.jobs.dto.JobDetailDto>> getJobById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        userPrincipal = resolvePrincipal(userPrincipal);
        com.hyrrapp.modules.jobs.service.JobDetailsService detailsService = jobDetailsServiceProvider.getIfAvailable();
        if (detailsService != null) {
            com.hyrrapp.modules.jobs.dto.JobDetailDto job = detailsService.getJobDetails(id, userPrincipal);
            return ResponseEntity.ok(ApiResponse.success("Job retrieved successfully", job));
        }
        userPrincipal = resolvePrincipal(userPrincipal);
        Long userId = (userPrincipal != null) ? userPrincipal.getId() : null;
        JobSearchResultDto legacy = jobSearchService.getJobById(id, userId);
        com.hyrrapp.modules.jobs.dto.JobDetailDto fallback = com.hyrrapp.modules.jobs.dto.JobDetailDto.builder()
                .id(legacy.getId())
                .title(legacy.getTitle())
                .company(legacy.getCompany())
                .workplaceType(legacy.getWorkplaceType())
                .location(legacy.getLocation())
                .salary(legacy.getSalary())
                .employmentType(legacy.getEmploymentType())
                .description(legacy.getDescription())
                .build();
        return ResponseEntity.ok(ApiResponse.success("Job retrieved successfully", fallback));
    }

    @GetMapping("/{id:[0-9]+}/verification-evidence")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceDto>> getVerificationEvidence(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        userPrincipal = resolvePrincipal(userPrincipal);
        if (!isFeatureEnabled(com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags.FLAG_VERIFICATION_BADGE, userPrincipal)) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Verification evidence feature is currently disabled"));
        }
        com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceService evidenceService = verificationEvidenceServiceProvider != null
                ? verificationEvidenceServiceProvider.getIfAvailable() : null;
        if (evidenceService == null) {
            return ResponseEntity.ok(ApiResponse.success("Verification evidence unavailable", null));
        }
        com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceDto evidence = evidenceService.resolveVerificationEvidence(id);
        return ResponseEntity.ok(ApiResponse.success("Verification evidence retrieved successfully", evidence));
    }

    @PostMapping("/{id:[0-9]+}/save")
    public ResponseEntity<ApiResponse<Boolean>> saveJob(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        userPrincipal = resolvePrincipal(userPrincipal);
        if (userPrincipal == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required to save jobs");
        }
        boolean saved = jobSearchService.saveJob(id, userPrincipal.getId());
        return ResponseEntity.ok(ApiResponse.success(saved ? "Job saved successfully" : "Job was already saved", saved));
    }

    @DeleteMapping("/{id:[0-9]+}/save")
    public ResponseEntity<ApiResponse<Boolean>> unsaveJob(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        userPrincipal = resolvePrincipal(userPrincipal);
        if (userPrincipal == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required to unsave jobs");
        }
        boolean unsaved = jobSearchService.unsaveJob(id, userPrincipal.getId());
        return ResponseEntity.ok(ApiResponse.success(unsaved ? "Job unsaved successfully" : "Job was not saved", unsaved));
    }

    @GetMapping("/saved")
    public ResponseEntity<ApiResponse<PageResponse<JobSearchResultDto>>> getSavedJobs(
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        userPrincipal = resolvePrincipal(userPrincipal);
        if (userPrincipal == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required to view saved jobs");
        }
        PageResponse<JobSearchResultDto> savedJobs = jobSearchService.getSavedJobs(userPrincipal.getId(), page, size);
        return ResponseEntity.ok(ApiResponse.success("Saved jobs retrieved successfully", savedJobs));
    }

    @PostMapping("/{id:[0-9]+}/dismiss")
    public ResponseEntity<ApiResponse<Boolean>> dismissJob(
            @PathVariable Long id,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        userPrincipal = resolvePrincipal(userPrincipal);
        if (userPrincipal == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required to dismiss jobs");
        }
        if (recommendationFeedbackService != null) {
            com.hyrrapp.modules.recommendation.dto.request.RecommendationDismissalRequest req =
                    com.hyrrapp.modules.recommendation.dto.request.RecommendationDismissalRequest.builder()
                            .category(com.hyrrapp.modules.recommendation.enums.RecommendationCategory.JOBS)
                            .targetId(id)
                            .reason(reason)
                            .build();
            recommendationFeedbackService.dismissRecommendation(userPrincipal, req);
        }
        return ResponseEntity.ok(ApiResponse.success("Job dismissed successfully", true));
    }

    @PostMapping("/{id:[0-9]+}/undo-dismiss")
    public ResponseEntity<ApiResponse<Boolean>> undoDismissJob(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        userPrincipal = resolvePrincipal(userPrincipal);
        if (userPrincipal == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required to undo dismissal");
        }
        if (recommendationFeedbackService != null) {
            recommendationFeedbackService.restoreDismissal(userPrincipal, com.hyrrapp.modules.recommendation.enums.RecommendationCategory.JOBS, id);
        }
        return ResponseEntity.ok(ApiResponse.success("Job dismissal undone successfully", true));
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService candidateJobMatchingService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.recommendation.service.JobRecommendationService jobRecommendationService;

    @GetMapping("/recommendations")
    public ResponseEntity<ApiResponse<PageResponse<com.hyrrapp.modules.recommendation.dto.JobRecommendationDto>>> getRecommendedJobs(
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        userPrincipal = resolvePrincipal(userPrincipal);
        if (userPrincipal == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required to access recommendations");
        }
        if (jobRecommendationService == null) {
            return ResponseEntity.ok(ApiResponse.success("Recommendations service unavailable", PageResponse.empty()));
        }
        int clampedSize = Math.min(Math.max(1, size), 50);
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(Math.max(0, page), clampedSize);
        PageResponse<com.hyrrapp.modules.recommendation.dto.JobRecommendationDto> result = jobRecommendationService.getRecommendedJobs(userPrincipal, pageable);
        return ResponseEntity.ok(ApiResponse.success("Job recommendations retrieved successfully", result));
    }

    @GetMapping("/{jobId:[0-9]+}/match")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.recommendation.dto.response.JobCompatibilityResponseDto>> getJobMatch(
            @PathVariable Long jobId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        userPrincipal = resolvePrincipal(userPrincipal);
        if (userPrincipal == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required to view job match");
        }
        if (!isFeatureEnabled(com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags.FLAG_EXPLAINABLE_MATCH, userPrincipal)) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.error("Explainable match scoring is currently disabled"));
        }
        if (candidateJobMatchingService == null) {
            return ResponseEntity.status(404).body(ApiResponse.error("Matching service unavailable"));
        }
        var result = candidateJobMatchingService.evaluateJobCompatibility(userPrincipal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Job compatibility retrieved successfully", result));
    }

    @GetMapping("/{jobId:[0-9]+}/skills-gap")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.recommendation.dto.response.JobSkillsGapResponseDto>> getJobSkillsGap(
            @PathVariable Long jobId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        userPrincipal = resolvePrincipal(userPrincipal);
        if (userPrincipal == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required to view skills gap");
        }
        if (!isFeatureEnabled(com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags.FLAG_EXPLAINABLE_MATCH, userPrincipal)) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.error("Explainable match scoring is currently disabled"));
        }
        if (candidateJobMatchingService == null) {
            return ResponseEntity.status(404).body(ApiResponse.error("Skills gap service unavailable"));
        }
        var result = candidateJobMatchingService.getJobSkillsGap(userPrincipal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Skills gap analysis retrieved successfully", result));
    }

    @GetMapping("/{jobId:[0-9]+}/recommended-candidates")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<PageResponse<com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto>>> getRecommendedCandidatesForJob(
            @PathVariable Long jobId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        if (candidateJobMatchingService == null) {
            return ResponseEntity.ok(ApiResponse.success("Recommendation service unavailable", PageResponse.empty()));
        }
        int clampedSize = Math.min(Math.max(1, size), 50);
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(Math.max(0, page), clampedSize);
        PageResponse<com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto> response =
                candidateJobMatchingService.getCompatibleCandidatesForJob(userPrincipal, jobId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Requisition candidate recommendations retrieved successfully", response));
    }
}
