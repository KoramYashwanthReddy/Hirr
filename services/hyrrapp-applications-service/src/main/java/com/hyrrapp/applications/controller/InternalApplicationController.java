package com.hyrrapp.applications.controller;

import com.hyrrapp.applications.dto.JobApplicationResponse;
import com.hyrrapp.applications.exception.ResourceNotFoundException;
import com.hyrrapp.applications.model.JobApplication;
import com.hyrrapp.applications.repository.JobApplicationRepository;
import com.hyrrapp.applications.service.JobApplicationLifecycleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/internal/v1/applications")
@RequiredArgsConstructor
public class InternalApplicationController {

    private final JobApplicationLifecycleService applicationService;
    private final JobApplicationRepository applicationRepository;

    @Value("${hyrrapp.services.internal-service-key:internal-service-secret-key-min-32-chars-long}")
    private String internalServiceKey;

    private void verifyInternalKey(String providedKey) {
        if (providedKey == null || !providedKey.equals(internalServiceKey)) {
            throw new AccessDeniedException("Invalid or missing X-Internal-Service-Key");
        }
    }

    @GetMapping("/jobs/{jobId}/count")
    public ResponseEntity<Map<String, Object>> getJobApplicationCount(
            @PathVariable Long jobId,
            @RequestHeader(value = "X-Internal-Service-Key", required = false) String serviceKey) {
        verifyInternalKey(serviceKey);
        long count = applicationService.getApplicationCountForJob(jobId);
        return ResponseEntity.ok(Map.of("jobId", jobId, "applicationCount", count));
    }

    @GetMapping("/users/{userId}/job/{jobId}/has-applied")
    public ResponseEntity<Map<String, Object>> hasCandidateApplied(
            @PathVariable Long userId,
            @PathVariable Long jobId,
            @RequestHeader(value = "X-Internal-Service-Key", required = false) String serviceKey) {
        verifyInternalKey(serviceKey);
        boolean applied = applicationService.hasCandidateApplied(userId, jobId);
        return ResponseEntity.ok(Map.of("userId", userId, "jobId", jobId, "hasApplied", applied));
    }

    @GetMapping("/{id}/summary")
    public ResponseEntity<Map<String, Object>> getApplicationSummary(
            @PathVariable Long id,
            @RequestHeader(value = "X-Internal-Service-Key", required = false) String serviceKey) {
        verifyInternalKey(serviceKey);
        JobApplication app = applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));

        return ResponseEntity.ok(Map.of(
                "applicationId", app.getId(),
                "candidateUserId", app.getUserId(),
                "candidateEmail", app.getCandidateEmail() != null ? app.getCandidateEmail() : "",
                "candidateName", app.getCandidateName() != null ? app.getCandidateName() : "",
                "jobId", app.getJobId(),
                "companyId", app.getCompanyId(),
                "status", app.getStatus() != null ? app.getStatus().name() : "APPLIED",
                "resumeDocumentId", app.getResumeDocumentId() != null ? app.getResumeDocumentId() : 0L,
                "formVersionId", app.getFormVersionId() != null ? app.getFormVersionId() : 0L
        ));
    }
}
