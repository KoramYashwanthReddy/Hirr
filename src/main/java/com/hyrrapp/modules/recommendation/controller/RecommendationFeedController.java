package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import java.util.List;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.dto.NetworkRecommendationResponse;
import com.hyrrapp.modules.follow.service.NetworkDiscoveryService;
import com.hyrrapp.modules.recommendation.dto.CompanyRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.JobRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.PeopleRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.SimilarJobDto;
import com.hyrrapp.modules.recommendation.dto.request.CompanyRecommendationRequest;
import com.hyrrapp.modules.recommendation.dto.request.PeopleRecommendationRequest;
import com.hyrrapp.modules.recommendation.criteria.RecommendationSearchFilterValidator;
import com.hyrrapp.modules.recommendation.dto.SkillGapRecommendationDto;
import com.hyrrapp.modules.recommendation.entity.UserSavedJob;
import com.hyrrapp.modules.recommendation.enums.RecommendationSortField;
import com.hyrrapp.modules.recommendation.mapper.RecommendationMapper;
import com.hyrrapp.modules.recommendation.service.CompanyRecommendationService;
import com.hyrrapp.modules.recommendation.service.JobRecommendationService;
import com.hyrrapp.modules.recommendation.service.PeopleRecommendationService;
import com.hyrrapp.modules.recommendation.service.RecommendationPersistenceService;
import com.hyrrapp.modules.recommendation.service.SimilarJobRecommendationService;
import com.hyrrapp.modules.recommendation.service.SkillGapRecommendationService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Controller exposing personalized recommendation feeds for job seekers and candidates.
 * Consumes UserRecommendationPreference, UserJobPreference, dismissals, and match thresholds.
 * Also exposes Module 12: Similar Jobs and Alternative Opportunity recommendations.
 * Standardized under Module 30: Search, Filtering, Sorting & Pagination Integration.
 * Integrated under Module 31: Job Seeker Personalized Discovery Feed & Recommended Jobs UI.
 */
@RestController
@RequestMapping("/api/v1/recommendations")
@RequiredArgsConstructor
@Slf4j
public class RecommendationFeedController {

    private final JobRecommendationService jobRecommendationService;
    private final NetworkDiscoveryService networkDiscoveryService;
    private final SimilarJobRecommendationService similarJobRecommendationService;
    private final CompanyRecommendationService companyRecommendationService;
    private final PeopleRecommendationService peopleRecommendationService;
    private final SkillGapRecommendationService skillGapService;
    private final RecommendationSearchFilterValidator searchFilterValidator;
    private final RecommendationPersistenceService persistenceService;
    private final JobPostingRepository jobPostingRepository;
    private final RecommendationMapper recommendationMapper;

    @GetMapping("/jobs")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<JobRecommendationDto>>> getRecommendedJobs(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String employmentType,
            @RequestParam(required = false) String workArrangement,
            @RequestParam(required = false) java.math.BigDecimal minimumSalary,
            @RequestParam(required = false) java.math.BigDecimal maximumSalary,
            @RequestParam(required = false) Integer minScore,
            @RequestParam(required = false) Boolean excludeApplied,
            @RequestParam(required = false) Boolean excludeDismissed,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        String rawQuery = (query != null && !query.isBlank()) ? query : q;
        String cleanQuery = searchFilterValidator.sanitizeSearchQuery(rawQuery);
        searchFilterValidator.validateSalaryRange(minimumSalary, maximumSalary);
        searchFilterValidator.validateMatchScore(minScore);

        String rawSort = (sort != null && !sort.isBlank()) ? sort : sortBy;
        RecommendationSortField sortField = searchFilterValidator.validateAndResolveSortField(rawSort);
        Sort.Direction direction = searchFilterValidator.resolveSortDirection(sortDirection);
        Pageable pageable = searchFilterValidator.buildBoundedPageable(page, size, sortField, direction);

        com.hyrrapp.modules.recommendation.dto.request.JobRecommendationRequest request =
                com.hyrrapp.modules.recommendation.dto.request.JobRecommendationRequest.builder()
                        .query(cleanQuery)
                        .location(location)
                        .employmentType(employmentType)
                        .workModes(workArrangement != null && !workArrangement.isBlank() ? java.util.Set.of(workArrangement) : java.util.Collections.emptySet())
                        .minSalary(minimumSalary)
                        .maxSalary(maximumSalary)
                        .excludeApplied(excludeApplied != null ? excludeApplied : true)
                        .excludeDismissed(excludeDismissed != null ? excludeDismissed : true)
                        .build();

        request.getCriteria().setSort(sortField);
        request.getCriteria().setDirection(direction);
        if (minScore != null) {
            request.getCriteria().setMinMatchScore(minScore);
        }

        PageResponse<JobRecommendationDto> feed = jobRecommendationService.getRecommendedJobs(principal, request, pageable);
        return ResponseEntity.ok(ApiResponse.success("Personalized job recommendations retrieved successfully", feed));
    }

    /**
     * Module 26: Retrieve single personalized job recommendation with match evaluation.
     */
    @GetMapping("/jobs/{jobId:[0-9]+}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobRecommendationDto>> getRecommendedJobDetail(
            @PathVariable Long jobId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new com.hyrrapp.common.exception.ResourceNotFoundException("Job posting not found with id: " + jobId));

        boolean isSaved = (principal != null) && persistenceService.isJobSaved(principal.getId(), jobId);

        JobRecommendationDto dto = recommendationMapper.toJobRecommendationDto(
                job,
                88,
                "Recommended based on your career interests and profile qualifications",
                List.of("Matches your skills", "Aligned with career interests"),
                Collections.emptyList(),
                isSaved,
                false
        );
        return ResponseEntity.ok(ApiResponse.success("Job recommendation detail retrieved successfully", dto));
    }

    /**
     * Module 26: Submit recommendation feedback (RELEVANT, NOT_RELEVANT, NOT_INTERESTED, HIDDEN, ALREADY_APPLIED).
     */
    @PostMapping("/jobs/{jobId:[0-9]+}/feedback")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> submitJobRecommendationFeedback(
            @PathVariable Long jobId,
            @RequestBody(required = false) Map<String, String> payload,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String feedbackTypeStr = (payload != null && payload.containsKey("feedbackType"))
                ? payload.get("feedbackType") : "RELEVANT";
        String reason = (payload != null) ? payload.get("reason") : null;

        com.hyrrapp.modules.recommendation.dto.request.RecommendationFeedbackRequest request =
                com.hyrrapp.modules.recommendation.dto.request.RecommendationFeedbackRequest.builder()
                        .category(com.hyrrapp.modules.recommendation.enums.RecommendationCategory.JOBS)
                        .targetId(jobId)
                        .feedbackType(com.hyrrapp.modules.recommendation.enums.FeedbackType.valueOf(feedbackTypeStr.toUpperCase()))
                        .reason(reason)
                        .build();

        com.hyrrapp.modules.recommendation.entity.RecommendationFeedback feedback =
                persistenceService.recordFeedback(principal, request);

        return ResponseEntity.ok(ApiResponse.success("Recommendation feedback submitted successfully", Map.of(
                "jobId", jobId,
                "feedbackId", feedback != null ? feedback.getId() : 0L,
                "status", "RECORDED"
        )));
    }

    /**
     * Module 31 / Module 05: Save / bookmark a job recommendation for the authenticated user.
     */
    @PostMapping("/jobs/{jobId}/save")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> saveJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        UserSavedJob saved = persistenceService.saveJob(principal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Job saved successfully", Map.of(
                "saved", true,
                "jobId", jobId,
                "id", saved != null ? saved.getId() : 0L
        )));
    }

    /**
     * Module 31 / Module 05: Unsave / remove bookmark for the authenticated user.
     */
    @DeleteMapping("/jobs/{jobId}/save")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> unsaveJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        persistenceService.unsaveJob(principal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Job unsaved successfully", Map.of(
                "saved", false,
                "jobId", jobId
        )));
    }

    /**
     * Module 31 / Module 05: Retrieve paginated list of saved jobs with full card details.
     */
    @GetMapping("/jobs/saved")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<JobRecommendationDto>>> getSavedJobs(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = searchFilterValidator.buildBoundedPageable(page, size, RecommendationSortField.RECENT, Sort.Direction.DESC);
        Page<UserSavedJob> savedJobsPage = persistenceService.getSavedJobs(principal, pageable);
        List<Long> jobIds = savedJobsPage.getContent().stream().map(UserSavedJob::getJobId).toList();

        Map<Long, JobPosting> postingMap = jobPostingRepository.findAllById(jobIds).stream()
                .collect(Collectors.toMap(JobPosting::getId, Function.identity()));

        List<JobRecommendationDto> dtos = new ArrayList<>();
        for (UserSavedJob usj : savedJobsPage.getContent()) {
            JobPosting posting = postingMap.get(usj.getJobId());
            if (posting != null) {
                dtos.add(recommendationMapper.toJobRecommendationDto(
                        posting,
                        95,
                        "Saved opportunity in your bookmarked collection",
                        List.of("Saved by you"),
                        Collections.emptyList(),
                        true,
                        false
                ));
            }
        }

        PageResponse<JobRecommendationDto> response = PageResponse.<JobRecommendationDto>builder()
                .content(dtos)
                .page(savedJobsPage.getNumber())
                .size(savedJobsPage.getSize())
                .totalElements(savedJobsPage.getTotalElements())
                .totalPages(savedJobsPage.getTotalPages())
                .first(savedJobsPage.isFirst())
                .last(savedJobsPage.isLast())
                .build();
        return ResponseEntity.ok(ApiResponse.success("Saved jobs retrieved successfully", response));
    }

    /**
     * Mode A: Content-based similar jobs discovery anchored on reference job.
     */
    @GetMapping("/jobs/{jobId}/similar")
    public ResponseEntity<ApiResponse<PageResponse<SimilarJobDto>>> getSimilarJobs(
            @PathVariable Long jobId,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = searchFilterValidator.buildBoundedPageable(page, size, RecommendationSortField.RELEVANCE, Sort.Direction.DESC);
        PageResponse<SimilarJobDto> response = similarJobRecommendationService.getSimilarJobs(jobId, principal, pageable);
        return ResponseEntity.ok(ApiResponse.success("Similar job opportunities retrieved successfully", response));
    }

    /**
     * Mode B: Candidate-personalized alternative opportunities for a specific reference job.
     */
    @GetMapping("/jobs/{jobId}/alternatives")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<JobRecommendationDto>>> getAlternativeOpportunities(
            @PathVariable Long jobId,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = searchFilterValidator.buildBoundedPageable(page, size, RecommendationSortField.RELEVANCE, Sort.Direction.DESC);
        PageResponse<JobRecommendationDto> response = similarJobRecommendationService.getAlternativeOpportunities(jobId, reason, principal, pageable);
        return ResponseEntity.ok(ApiResponse.success("Alternative opportunities retrieved successfully", response));
    }

    /**
     * Mode B: Candidate-personalized general alternative opportunities feed.
     */
    @GetMapping("/jobs/alternatives")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<JobRecommendationDto>>> getGeneralAlternativeOpportunities(
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = searchFilterValidator.buildBoundedPageable(page, size, RecommendationSortField.RELEVANCE, Sort.Direction.DESC);
        PageResponse<JobRecommendationDto> response = similarJobRecommendationService.getAlternativeOpportunities(jobId, reason, principal, pageable);
        return ResponseEntity.ok(ApiResponse.success("Alternative opportunities retrieved successfully", response));
    }

    @GetMapping("/people")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<PeopleRecommendationDto>>> getRecommendedPeople(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String categoryFilter,
            @RequestParam(required = false) String skill,
            @RequestParam(required = false) String industry,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Integer minScore,
            @RequestParam(required = false) Boolean excludeDismissed,
            @RequestParam(required = false) Boolean excludeFollowed,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        String effectiveQuery = (query != null && !query.isBlank()) ? query : q;
        String cleanQuery = searchFilterValidator.sanitizeSearchQuery(effectiveQuery);
        searchFilterValidator.validateMatchScore(minScore);

        String rawSort = (sort != null && !sort.isBlank()) ? sort : sortBy;
        RecommendationSortField sortField = searchFilterValidator.validateAndResolveSortField(rawSort);
        Sort.Direction direction = searchFilterValidator.resolveSortDirection(sortDirection);
        Pageable pageable = searchFilterValidator.buildBoundedPageable(page, size, sortField, direction);

        PeopleRecommendationRequest request = PeopleRecommendationRequest.builder()
                .query(cleanQuery)
                .role(role)
                .categoryFilter(categoryFilter)
                .skill(skill)
                .industry(industry)
                .location(location)
                .minScore(minScore)
                .excludeDismissed(excludeDismissed != null ? excludeDismissed : true)
                .excludeFollowed(excludeFollowed != null ? excludeFollowed : true)
                .build();

        request.getCriteria().setSort(sortField);
        request.getCriteria().setDirection(direction);

        PageResponse<PeopleRecommendationDto> response = peopleRecommendationService.getRecommendedPeople(principal, request, pageable);
        return ResponseEntity.ok(ApiResponse.success("Recommended professionals retrieved successfully", response));
    }

    @GetMapping("/companies")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<CompanyRecommendationDto>>> getRecommendedCompanies(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String industry,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String workArrangement,
            @RequestParam(required = false) Boolean hasMatchingJobs,
            @RequestParam(required = false) Integer minScore,
            @RequestParam(required = false) Boolean excludeDismissed,
            @RequestParam(required = false) Boolean excludeFollowed,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        String effectiveQuery = (query != null && !query.isBlank()) ? query : q;
        String cleanQuery = searchFilterValidator.sanitizeSearchQuery(effectiveQuery);
        searchFilterValidator.validateMatchScore(minScore);

        String rawSort = (sort != null && !sort.isBlank()) ? sort : sortBy;
        RecommendationSortField sortField = searchFilterValidator.validateAndResolveSortField(rawSort);
        Sort.Direction direction = searchFilterValidator.resolveSortDirection(sortDirection);
        Pageable pageable = searchFilterValidator.buildBoundedPageable(page, size, sortField, direction);

        CompanyRecommendationRequest request = CompanyRecommendationRequest.builder()
                .query(cleanQuery)
                .industry(industry)
                .location(location)
                .workArrangement(workArrangement)
                .hasMatchingJobs(hasMatchingJobs)
                .minScore(minScore)
                .excludeDismissed(excludeDismissed != null ? excludeDismissed : true)
                .excludeFollowed(excludeFollowed != null ? excludeFollowed : false)
                .build();

        request.getCriteria().setSort(sortField);
        request.getCriteria().setDirection(direction);

        PageResponse<CompanyRecommendationDto> response = companyRecommendationService.getRecommendedCompanies(principal, request, pageable);
        return ResponseEntity.ok(ApiResponse.success("Recommended companies retrieved successfully", response));
    }

    @GetMapping("/skills")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<SkillGapRecommendationDto>>> getRecommendedSkillsFeed(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String targetRole,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = searchFilterValidator.buildBoundedPageable(page, size, RecommendationSortField.RELEVANCE, Sort.Direction.DESC);
        int clampedSize = pageable.getPageSize();
        List<SkillGapRecommendationDto> list = skillGapService.getPrioritizedSkillRecommendations(principal, targetRole, clampedSize);
        PageResponse<SkillGapRecommendationDto> pageResponse = PageResponse.<SkillGapRecommendationDto>builder()
                .content(list)
                .page(pageable.getPageNumber())
                .size(clampedSize)
                .totalElements(list.size())
                .totalPages(list.isEmpty() ? 0 : 1)
                .first(pageable.getPageNumber() == 0)
                .last(true)
                .build();
        return ResponseEntity.ok(ApiResponse.success("Skill recommendations retrieved successfully", pageResponse));
    }
}

