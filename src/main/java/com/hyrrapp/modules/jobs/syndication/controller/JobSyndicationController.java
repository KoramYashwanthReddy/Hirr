package com.hyrrapp.modules.jobs.syndication.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.syndication.dto.JobSyndicationStatusDto;
import com.hyrrapp.modules.jobs.syndication.service.JobSyndicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class JobSyndicationController {

    private final JobSyndicationService jobSyndicationService;

    // Public syndication feeds
    @GetMapping(value = "/api/v1/jobs/syndication/feed.xml", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> getSyndicationFeedXml() {
        String xml = jobSyndicationService.generateSyndicationFeedXml();
        return ResponseEntity.ok()
                .header("Cache-Control", "public, max-age=1800")
                .body(xml);
    }

    @GetMapping(value = "/api/v1/jobs/syndication/jobs.json", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<List<JobSyndicationStatusDto.SyndicationJobItemDto>>> getSyndicationFeedJson() {
        List<JobSyndicationStatusDto.SyndicationJobItemDto> jobs = jobSyndicationService.generateSyndicationFeedJson();
        return ResponseEntity.ok(ApiResponse.success(jobs));
    }

    // Recruiter & Company Admin management endpoints
    @GetMapping({"/api/v1/jobs/manage/{jobId}/integrations", "/api/jobs/manage/{jobId}/integrations"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<List<JobSyndicationStatusDto>>> getJobIntegrations(
            @PathVariable Long jobId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<JobSyndicationStatusDto> statuses = jobSyndicationService.getJobSyndicationStatuses(jobId, principal);
        return ResponseEntity.ok(ApiResponse.success(statuses));
    }

    @PostMapping({"/api/v1/jobs/manage/{jobId}/integrations/{provider}", "/api/jobs/manage/{jobId}/integrations/{provider}"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<JobSyndicationStatusDto>> syndicateJob(
            @PathVariable Long jobId,
            @PathVariable String provider,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        JobSyndicationStatusDto result = jobSyndicationService.syndicateJob(jobId, provider, principal);
        return ResponseEntity.ok(ApiResponse.success("Job submitted for syndication with " + provider, result));
    }

    @PostMapping({"/api/v1/jobs/manage/{jobId}/integrations/{provider}/retry", "/api/jobs/manage/{jobId}/integrations/{provider}/retry"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<JobSyndicationStatusDto>> retrySyndication(
            @PathVariable Long jobId,
            @PathVariable String provider,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        JobSyndicationStatusDto result = jobSyndicationService.retrySyndication(jobId, provider, principal);
        return ResponseEntity.ok(ApiResponse.success("Syndication retry initiated for " + provider, result));
    }

    @DeleteMapping({"/api/v1/jobs/manage/{jobId}/integrations/{provider}", "/api/jobs/manage/{jobId}/integrations/{provider}"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<JobSyndicationStatusDto>> removeSyndication(
            @PathVariable Long jobId,
            @PathVariable String provider,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        JobSyndicationStatusDto result = jobSyndicationService.removeSyndication(jobId, provider, principal);
        return ResponseEntity.ok(ApiResponse.success("Syndication removed for " + provider, result));
    }
}
