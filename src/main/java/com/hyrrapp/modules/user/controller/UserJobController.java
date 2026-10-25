package com.hyrrapp.modules.user.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest;
import com.hyrrapp.modules.application.service.JobApplicationService;
import com.hyrrapp.modules.company.service.IdempotencyService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@Slf4j
@RequestMapping("/api/jobs")
@ApiDeprecated(since = "2026-10-01", sunset = "Wed, 30 Jun 2027 00:00:00 GMT", successor = "/api/v1/jobs", docUrl = "https://hyrrapp.com/docs/api-governance/migration")
@RequiredArgsConstructor
public class UserJobController {

    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationService jobApplicationService;
    private final JobSearchService jobSearchService;
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    @PostMapping("/{id}/apply")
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
        
        // If status is not provided, default to ACTIVE for public candidate view, unless ALL is specified
        String targetStatus = (status != null && !status.isBlank()) ? status : "ACTIVE";
        
        Page<JobPosting> jobsPage = jobPostingRepository.searchJobs(query, targetStatus, company, location, jobType, pageable);
        
        // If ACTIVE status search yielded no results, search across all statuses as fallback to ensure available DB postings show
        if (jobsPage.isEmpty() && (status == null || status.isBlank())) {
            jobsPage = jobPostingRepository.searchJobs(query, "ALL", company, location, jobType, pageable);
        }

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
    public ResponseEntity<ApiResponse<JobPosting>> getJobById(@PathVariable Long id) {
        return jobPostingRepository.findById(id)
                .map(job -> ResponseEntity.ok(ApiResponse.success("Job retrieved successfully", job)))
                .orElseGet(() -> ResponseEntity.status(404).body(ApiResponse.error("Job not found with id: " + id)));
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
}
