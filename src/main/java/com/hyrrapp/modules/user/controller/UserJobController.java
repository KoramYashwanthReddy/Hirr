package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.hyrrapp.modules.user.dto.TopCompanyResponse;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
public class UserJobController {

    private final JobPostingRepository jobPostingRepository;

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
}
