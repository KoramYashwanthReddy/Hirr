package com.hyrrapp.modules.user.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.service.JobApplicationService;
import com.hyrrapp.modules.company.service.IdempotencyService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
import com.hyrrapp.modules.search.dto.JobSearchFilterSummaryDto;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import com.hyrrapp.modules.search.dto.JobSearchSuggestionDto;
import com.hyrrapp.modules.search.service.JobSearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import com.hyrrapp.modules.user.dto.TopCompanyResponse;

import com.hyrrapp.common.versioning.ApiDeprecated;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@Slf4j
@RequestMapping({"/api/jobs", "/api/user/jobs"})
@ApiDeprecated(since = "2026-10-01", sunset = "Wed, 30 Jun 2027 00:00:00 GMT", successor = "/api/v1/jobs", docUrl = "https://hyrrapp.com/docs/api-governance/migration")
public class UserJobController {

    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationService jobApplicationService;
    private final JobSearchService jobSearchService;
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;
    private final com.hyrrapp.modules.jobs.security.JobAuthorizationService jobAuthorizationService;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.jobs.service.JobDetailsService> jobDetailsServiceProvider;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService> matchingServiceProvider;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.recommendation.service.JobRecommendationService> jobRecommendationServiceProvider;


    @org.springframework.beans.factory.annotation.Autowired
    public UserJobController(
            JobPostingRepository jobPostingRepository,
            JobApplicationService jobApplicationService,
            JobSearchService jobSearchService,
            IdempotencyService idempotencyService,
            ObjectMapper objectMapper,
            com.hyrrapp.modules.jobs.security.JobAuthorizationService jobAuthorizationService,
            org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.jobs.service.JobDetailsService> jobDetailsServiceProvider) {
        this.jobPostingRepository = jobPostingRepository;
        this.jobApplicationService = jobApplicationService;
        this.jobSearchService = jobSearchService;
        this.idempotencyService = idempotencyService;
        this.objectMapper = objectMapper;
        this.jobAuthorizationService = jobAuthorizationService;
        this.jobDetailsServiceProvider = jobDetailsServiceProvider;
    }

    public UserJobController(
            JobPostingRepository jobPostingRepository,
            JobApplicationService jobApplicationService,
            JobSearchService jobSearchService,
            IdempotencyService idempotencyService,
            ObjectMapper objectMapper,
            com.hyrrapp.modules.jobs.security.JobAuthorizationService jobAuthorizationService) {
        this(jobPostingRepository, jobApplicationService, jobSearchService, idempotencyService, objectMapper, jobAuthorizationService, null);
    }


    @GetMapping({"/{id}/eligibility", "/{id}/application-eligibility"})
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.application.dto.ApplicationEligibilityResponse>> checkEligibility(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        com.hyrrapp.modules.application.dto.ApplicationEligibilityResponse response =
                jobApplicationService.checkEligibility(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application eligibility retrieved successfully", response));
    }

    @PostMapping({"/{id}/apply", "/{id}/applications"})
    public ResponseEntity<ApiResponse<JobApplicationResponse>> applyForJob(
            @PathVariable Long id,
            @RequestBody(required = false) JobApplicationSubmissionRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobApplicationSubmissionRequest subRequest =
                request != null ? request : new JobApplicationSubmissionRequest();
        String actorEmail = userPrincipal.getUsername();
        String operationType = "JOB_APPLICATION_SUBMISSION";
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            java.util.Optional<IdempotencyService.IdempotencyExecutionResult> cached = idempotencyService
                    .startOrCheckOperation(idempotencyKey, operationType, actorEmail,
                            java.util.Map.of("jobId", id, "request", subRequest));
            if (cached.isPresent()) {
                try {
                    JobApplicationResponse cachedResponse = objectMapper.readValue(
                            cached.get().getResponsePayload(), JobApplicationResponse.class);
                    return ResponseEntity.status(cached.get().getStatusCode() != null
                                    ? cached.get().getStatusCode() : HttpStatus.CREATED.value())
                            .body(ApiResponse.success("Application submitted successfully", cachedResponse));
                } catch (Exception ex) {
                    // The durable submission ledger remains authoritative if
                    // the cached response cannot be parsed.
                    log.warn("Could not parse cached job application response for actor {}", actorEmail, ex);
                }
            }
        }
        JobApplicationResponse response;
        try {
            response = jobApplicationService.applyForJob(id, subRequest, actorEmail, idempotencyKey);
        } catch (RuntimeException ex) {
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotencyService.failOperation(idempotencyKey, operationType, actorEmail, ex.getMessage());
            }
            throw ex;
        }
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            try {
                idempotencyService.completeOperation(idempotencyKey, operationType, actorEmail, response,
                        HttpStatus.CREATED.value(), String.valueOf(response.getId()));
            } catch (RuntimeException ex) {
                // The application and durable ledger have committed; retrying
                // the request cannot increment the count again.
                log.error("Could not cache completed job application idempotency response for actor {}", actorEmail, ex);
            }
        }
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Application submitted successfully", response));
    }

    @GetMapping({"/{id}/applications", "/{id}/applicants"})
    @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<JobApplicationResponse>>> getJobApplications(
            @PathVariable Long id,
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        ApplicationStatus effectiveStatus = status;
        if (effectiveStatus == null && stage != null && !stage.isBlank()) {
            effectiveStatus = new com.hyrrapp.modules.application.entity.ApplicationStatusConverter().convertToEntityAttribute(stage);
        }

        Sort sortObj = parseApplicationsSort(sort);
        Pageable pageable = PageRequest.of(page, size, sortObj);

        PageResponse<JobApplicationResponse> response = jobApplicationService.getApplicationsForRecruiter(
                companyId, id, effectiveStatus, pageable, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Job applications retrieved successfully", response));
    }

    private Sort parseApplicationsSort(String sortParam) {
        if (sortParam == null || sortParam.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }
        String[] parts = sortParam.split(",");
        String property = parts[0].trim();
        if (!property.equals("createdAt") && !property.equals("appliedDate") && !property.equals("status") && !property.equals("jobTitle")) {
            property = "createdAt";
        }
        Sort.Direction direction = (parts.length > 1 && parts[1].trim().equalsIgnoreCase("asc"))
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        return Sort.by(direction, property);
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<JobPosting>>> searchJobs(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String company,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String jobType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        
        // Public candidate discovery is strictly restricted to ACTIVE jobs within listing duration
        String targetStatus = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) ? status.toUpperCase() : "ACTIVE";
        
        Page<JobPosting> jobsPage = jobPostingRepository.searchJobs(query, targetStatus, company, location, jobType, pageable);

        return ResponseEntity.ok(ApiResponse.success("Jobs retrieved successfully", PageResponse.of(jobsPage)));
    }

    @GetMapping("/top-companies")
    public ResponseEntity<ApiResponse<List<TopCompanyResponse>>> getTopCompanies() {
        List<String> companyNames = jobPostingRepository.findTopCompaniesGrouped();
        List<TopCompanyResponse> result = new ArrayList<>();

        int matchPercent = 98;
        for (String cName : companyNames) {
            if (cName == null || cName.isBlank()) continue;
            long openRoles = jobPostingRepository.countByCompanyIgnoreCase(cName);
            
            Page<JobPosting> samplePage = jobPostingRepository.searchJobs("", "ALL", cName, "", "", PageRequest.of(0, 1));
            String location = "Remote / On-site";
            String department = "Engineering & Technology";
            String title = "";
            String desc = "";
            if (!samplePage.isEmpty()) {
                JobPosting sample = samplePage.getContent().get(0);
                if (sample.getLocation() != null && !sample.getLocation().isBlank()) {
                    location = sample.getLocation();
                }
                if (sample.getDepartment() != null && !sample.getDepartment().isBlank()) {
                    department = sample.getDepartment();
                }
                if (sample.getTitle() != null && !sample.getTitle().isBlank()) {
                    title = sample.getTitle();
                }
                if (sample.getDescription() != null && !sample.getDescription().isBlank()) {
                    desc = sample.getDescription();
                }
            }

            String logoText = cName.substring(0, 1).toUpperCase();
            String low = cName.toLowerCase();
            String companyClass = "default";
            if (low.contains("google")) companyClass = "google";
            else if (low.contains("stripe")) companyClass = "stripe";
            else if (low.contains("microsoft")) companyClass = "microsoft";
            else if (low.contains("uber")) companyClass = "uber";
            else if (low.contains("hcl")) companyClass = "hcl";
            else if (low.contains("tcs") || low.contains("tata")) companyClass = "tcs";

            String spotlightTitle = !title.isBlank() ? title + " Roles" : (department + " Hiring Insight");
            String spotlightDesc = !desc.isBlank() ? desc : "Active hiring enterprise matching candidate qualifications, tech stack, and target location preferences.";

            result.add(TopCompanyResponse.builder()
                    .name(cName)
                    .description(department)
                    .location(location)
                    .openRoles(openRoles)
                    .logoText(logoText)
                    .companyClass(companyClass)
                    .matchPercentage(matchPercent + "% MATCH")
                    .spotlightTitle(spotlightTitle)
                    .spotlightDesc(spotlightDesc)
                    .build());

            matchPercent = Math.max(82, matchPercent - 3);
        }

        return ResponseEntity.ok(ApiResponse.success("Top hiring companies retrieved successfully", result));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<JobPosting>> getJobById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        // Check public discovery query first (ACTIVE, not expired, scheduled publish reached)
        java.util.Optional<JobPosting> publicJob = jobPostingRepository.findPublicJobById(id);
        if (publicJob.isPresent()) {
            JobPosting job = publicJob.get();
            com.hyrrapp.modules.jobs.service.JobDetailsService detailsService = jobDetailsServiceProvider != null ? jobDetailsServiceProvider.getIfAvailable() : null;
            if (detailsService != null) {
                detailsService.enrichJobPosting(job, userPrincipal);
            } else {
                boolean isAuthorized = userPrincipal != null && jobAuthorizationService != null && jobAuthorizationService.canViewJob(job, userPrincipal);
                if (!isAuthorized && Boolean.FALSE.equals(job.getIsSalaryDisclosed())) {
                    job.setSalaryMin(null);
                    job.setSalaryMax(null);
                    job.setSalaryRange("Competitive");
                }
            }
            return ResponseEntity.ok(ApiResponse.success("Job retrieved successfully", job));
        }

        // If not publicly discoverable, permit only if authenticated and authorized (owner, company member, admin)
        if (userPrincipal != null && jobAuthorizationService != null) {
            java.util.Optional<JobPosting> anyJob = jobPostingRepository.findById(id);
            if (anyJob.isPresent() && jobAuthorizationService.canViewJob(anyJob.get(), userPrincipal)) {
                JobPosting job = anyJob.get();
                com.hyrrapp.modules.jobs.service.JobDetailsService detailsService = jobDetailsServiceProvider != null ? jobDetailsServiceProvider.getIfAvailable() : null;
                if (detailsService != null) {
                    detailsService.enrichJobPosting(job, userPrincipal);
                }
                return ResponseEntity.ok(ApiResponse.success("Job retrieved successfully", job));
            }
        }

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error("Job not found with id: " + id));
    }

    @GetMapping("/{id}/details")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.jobs.dto.JobDetailDto>> getJobDetails(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            org.springframework.security.core.Authentication authentication) {
        com.hyrrapp.modules.jobs.service.JobDetailsService detailsService = jobDetailsServiceProvider != null ? jobDetailsServiceProvider.getIfAvailable() : null;
        if (detailsService == null) {
            throw new ResourceNotFoundException("Job details service not available");
        }
        if (userPrincipal == null && authentication != null && authentication.isAuthenticated() && !"anonymousUser".equals(authentication.getPrincipal())) {
            if (authentication.getPrincipal() instanceof UserPrincipal up) {
                userPrincipal = up;
            } else {
                boolean isAdmin = authentication.getAuthorities().stream()
                        .anyMatch(a -> a.getAuthority().equalsIgnoreCase("ROLE_ADMIN") || a.getAuthority().equalsIgnoreCase("ROLE_SUPER_ADMIN"));
                userPrincipal = UserPrincipal.builder()
                        .email(authentication.getName())
                        .role(isAdmin ? com.hyrrapp.modules.auth.entity.Role.ADMIN : com.hyrrapp.modules.auth.entity.Role.USER)
                        .authorities(authentication.getAuthorities())
                        .enabled(true)
                        .build();
            }
        }
        com.hyrrapp.modules.jobs.dto.JobDetailDto details = detailsService.getJobDetails(id, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Job details retrieved successfully", details));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getJobStats() {
        long totalJobs = jobPostingRepository.count();
        long activeJobs = jobPostingRepository.countByStatus("ACTIVE");

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalJobs", totalJobs);
        stats.put("activeJobs", activeJobs);

        return ResponseEntity.ok(ApiResponse.success("Job statistics retrieved successfully", stats));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<PageResponse<JobSearchResultDto>>> searchJobsAdvanced(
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

    @PostMapping("/{id:[0-9]+}/save")
    public ResponseEntity<ApiResponse<Boolean>> saveJob(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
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
        if (userPrincipal == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required to view saved jobs");
        }
        PageResponse<JobSearchResultDto> savedJobs = jobSearchService.getSavedJobs(userPrincipal.getId(), page, size);
        return ResponseEntity.ok(ApiResponse.success("Saved jobs retrieved successfully", savedJobs));
    }

    @GetMapping("/recommendations")
    public ResponseEntity<ApiResponse<PageResponse<com.hyrrapp.modules.recommendation.dto.JobRecommendationDto>>> getRecommendedJobs(
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        if (userPrincipal == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required to access recommendations");
        }
        var recService = jobRecommendationServiceProvider != null ? jobRecommendationServiceProvider.getIfAvailable() : null;
        if (recService == null) {
            return ResponseEntity.ok(ApiResponse.success("Recommendations service unavailable", PageResponse.empty()));
        }
        int clampedSize = Math.min(Math.max(1, size), 50);
        Pageable pageable = PageRequest.of(Math.max(0, page), clampedSize);
        PageResponse<com.hyrrapp.modules.recommendation.dto.JobRecommendationDto> result = recService.getRecommendedJobs(userPrincipal, pageable);
        return ResponseEntity.ok(ApiResponse.success("Job recommendations retrieved successfully", result));
    }

    @GetMapping("/{id:[0-9]+}/match")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.recommendation.dto.response.JobCompatibilityResponseDto>> getJobMatch(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        if (userPrincipal == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required to view job match");
        }
        var matchingService = matchingServiceProvider != null ? matchingServiceProvider.getIfAvailable() : null;
        if (matchingService == null) {
            throw new ResourceNotFoundException("Matching service unavailable");
        }
        var result = matchingService.evaluateJobCompatibility(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Job compatibility retrieved successfully", result));
    }

    @GetMapping("/{id:[0-9]+}/skills-gap")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.recommendation.dto.response.JobSkillsGapResponseDto>> getJobSkillsGap(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        if (userPrincipal == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required to view skills gap");
        }
        var matchingService = matchingServiceProvider != null ? matchingServiceProvider.getIfAvailable() : null;
        if (matchingService == null) {
            throw new ResourceNotFoundException("Skills gap service unavailable");
        }
        var result = matchingService.getJobSkillsGap(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Skills gap analysis retrieved successfully", result));
    }
}
