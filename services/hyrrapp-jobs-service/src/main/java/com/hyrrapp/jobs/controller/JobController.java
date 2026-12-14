package com.hyrrapp.jobs.controller;

import com.hyrrapp.jobs.dto.*;
import com.hyrrapp.jobs.model.JobAuditEvent;
import com.hyrrapp.jobs.model.JobPostingStatus;
import com.hyrrapp.jobs.security.JobsPrincipal;
import com.hyrrapp.jobs.service.JobService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.time.Instant;

@Slf4j
@RestController
@RequiredArgsConstructor
public class JobController {

    private final JobService jobService;

    // --- Public Discovery Endpoints ---

    @GetMapping({"/api/v1/jobs", "/api/jobs"})
    public ResponseEntity<Page<JobDto>> searchPublicJobs(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String department,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction
    ) {
        Sort sort = direction.equalsIgnoreCase("asc") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);
        Page<JobDto> results = jobService.searchPublicJobs(keyword, location, department, pageable);
        return ResponseEntity.ok(results);
    }

    @GetMapping({"/api/v1/jobs/cards", "/api/jobs/cards"})
    public ResponseEntity<JobCursorPageDto> publicJobCards(
            @RequestParam(required = false) Instant cursorCreatedAt,
            @RequestParam(required = false) Long cursorId,
            @RequestParam(defaultValue = "20") int size) {
        validateCursor(cursorCreatedAt, cursorId, size);
        return ResponseEntity.ok(jobService.publicJobCards(cursorCreatedAt, cursorId, size));
    }

    @GetMapping({"/api/v1/jobs/{id}", "/api/jobs/{id}"})
    public ResponseEntity<JobDto> getPublicJobById(@PathVariable Long id) {
        JobDto job = jobService.getPublicJobById(id);
        return ResponseEntity.ok(job);
    }

    // --- Company Recruiter / Admin Management Endpoints ---

    @PostMapping({"/api/v1/company/{companyId}/jobs", "/api/company/{companyId}/jobs"})
    public ResponseEntity<JobDto> createJob(
            @PathVariable Long companyId,
            @Valid @RequestBody CreateJobRequest request,
            @AuthenticationPrincipal JobsPrincipal principal
    ) {
        JobDto created = jobService.createJob(companyId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping({"/api/v1/company/{companyId}/jobs", "/api/company/{companyId}/jobs"})
    public ResponseEntity<Page<JobDto>> listCompanyJobs(
            @PathVariable Long companyId,
            @RequestParam(required = false) JobPostingStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            @AuthenticationPrincipal JobsPrincipal principal
    ) {
        Sort sort = direction.equalsIgnoreCase("asc") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);
        Page<JobDto> jobs = jobService.listCompanyJobs(companyId, status, pageable, principal);
        return ResponseEntity.ok(jobs);
    }

    @GetMapping({"/api/v1/company/{companyId}/jobs/cards", "/api/company/{companyId}/jobs/cards"})
    public ResponseEntity<JobCursorPageDto> companyJobCards(
            @PathVariable Long companyId,
            @RequestParam(required = false) JobPostingStatus status,
            @RequestParam(required = false) Instant cursorCreatedAt,
            @RequestParam(required = false) Long cursorId,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal JobsPrincipal principal) {
        validateCursor(cursorCreatedAt, cursorId, size);
        return ResponseEntity.ok(jobService.companyJobCards(
                companyId, status, cursorCreatedAt, cursorId, size, principal));
    }

    private void validateCursor(Instant cursorCreatedAt, Long cursorId, int size) {
        if (size < 1 || size > 100 || (cursorCreatedAt == null) != (cursorId == null)
                || (cursorId != null && cursorId < 1)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid job cursor or size");
        }
    }

    @GetMapping({"/api/v1/company/{companyId}/jobs/stats", "/api/company/{companyId}/jobs/stats"})
    public ResponseEntity<JobStatsDto> getCompanyJobStats(
            @PathVariable Long companyId,
            @AuthenticationPrincipal JobsPrincipal principal
    ) {
        JobStatsDto stats = jobService.getCompanyJobStats(companyId, principal);
        return ResponseEntity.ok(stats);
    }

    @GetMapping({"/api/v1/company/{companyId}/jobs/{jobId}", "/api/company/{companyId}/jobs/{jobId}"})
    public ResponseEntity<JobDto> getCompanyJob(
            @PathVariable Long companyId,
            @PathVariable Long jobId,
            @AuthenticationPrincipal JobsPrincipal principal
    ) {
        JobDto job = jobService.getCompanyJob(companyId, jobId, principal);
        return ResponseEntity.ok(job);
    }

    @PutMapping({"/api/v1/company/{companyId}/jobs/{jobId}", "/api/company/{companyId}/jobs/{jobId}"})
    public ResponseEntity<JobDto> updateJob(
            @PathVariable Long companyId,
            @PathVariable Long jobId,
            @Valid @RequestBody UpdateJobRequest request,
            @AuthenticationPrincipal JobsPrincipal principal
    ) {
        JobDto updated = jobService.updateJob(companyId, jobId, request, principal);
        return ResponseEntity.ok(updated);
    }

    @PatchMapping({"/api/v1/company/{companyId}/jobs/{jobId}/status", "/api/company/{companyId}/jobs/{jobId}/status"})
    public ResponseEntity<JobDto> transitionJobStatus(
            @PathVariable Long companyId,
            @PathVariable Long jobId,
            @Valid @RequestBody JobStatusTransitionRequest request,
            @AuthenticationPrincipal JobsPrincipal principal
    ) {
        JobDto updated = jobService.transitionJobStatus(companyId, jobId, request, principal);
        return ResponseEntity.ok(updated);
    }

    @PostMapping({"/api/v1/company/{companyId}/jobs/{jobId}/publish", "/api/company/{companyId}/jobs/{jobId}/publish"})
    public ResponseEntity<JobDto> publishJob(
            @PathVariable Long companyId,
            @PathVariable Long jobId,
            @RequestParam(required = false) Long expectedVersion,
            @AuthenticationPrincipal JobsPrincipal principal
    ) {
        JobDto updated = jobService.publishJob(companyId, jobId, expectedVersion, principal);
        return ResponseEntity.ok(updated);
    }

    @PostMapping({"/api/v1/company/{companyId}/jobs/{jobId}/pause", "/api/company/{companyId}/jobs/{jobId}/pause"})
    public ResponseEntity<JobDto> pauseJob(
            @PathVariable Long companyId,
            @PathVariable Long jobId,
            @RequestParam(required = false) Long expectedVersion,
            @AuthenticationPrincipal JobsPrincipal principal
    ) {
        JobDto updated = jobService.pauseJob(companyId, jobId, expectedVersion, principal);
        return ResponseEntity.ok(updated);
    }

    @PostMapping({"/api/v1/company/{companyId}/jobs/{jobId}/close", "/api/company/{companyId}/jobs/{jobId}/close"})
    public ResponseEntity<JobDto> closeJob(
            @PathVariable Long companyId,
            @PathVariable Long jobId,
            @RequestParam(required = false) Long expectedVersion,
            @AuthenticationPrincipal JobsPrincipal principal
    ) {
        JobDto updated = jobService.closeJob(companyId, jobId, expectedVersion, principal);
        return ResponseEntity.ok(updated);
    }

    @PostMapping({"/api/v1/company/{companyId}/jobs/{jobId}/archive", "/api/company/{companyId}/jobs/{jobId}/archive"})
    public ResponseEntity<JobDto> archiveJob(
            @PathVariable Long companyId,
            @PathVariable Long jobId,
            @RequestParam(required = false) Long expectedVersion,
            @AuthenticationPrincipal JobsPrincipal principal
    ) {
        JobDto updated = jobService.archiveJob(companyId, jobId, expectedVersion, principal);
        return ResponseEntity.ok(updated);
    }

    @GetMapping({"/api/v1/company/{companyId}/jobs/{jobId}/audit-history", "/api/company/{companyId}/jobs/{jobId}/audit-history"})
    public ResponseEntity<List<JobAuditEvent>> getJobAuditHistory(
            @PathVariable Long companyId,
            @PathVariable Long jobId,
            @AuthenticationPrincipal JobsPrincipal principal
    ) {
        List<JobAuditEvent> history = jobService.getJobAuditHistory(companyId, jobId, principal);
        return ResponseEntity.ok(history);
    }
}
