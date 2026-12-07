package com.hyrrapp.applications.controller;

import com.hyrrapp.applications.dto.ApplicationWithdrawalRequest;
import com.hyrrapp.applications.dto.JobApplicationResponse;
import com.hyrrapp.applications.dto.JobApplicationSubmissionRequest;
import com.hyrrapp.applications.service.JobApplicationLifecycleService;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequiredArgsConstructor
public class CandidateApplicationController {

    private final JobApplicationLifecycleService applicationService;

    @PostMapping({"/api/applications/jobs/{jobId}/apply", "/api/v1/applications/jobs/{jobId}/apply"})
    public ResponseEntity<ApiResponse<JobApplicationResponse>> applyForJob(
            @PathVariable Long jobId,
            @RequestBody(required = false) JobApplicationSubmissionRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Email", required = false) String headerUserEmail,
            @RequestHeader(value = "X-User-Name", required = false) String headerUserName,
            Authentication authentication) {

        Long candidateUserId = resolveUserId(headerUserId, authentication);
        String candidateEmail = resolveUserEmail(headerUserEmail, authentication);
        String candidateName = candidateEmail;

        JobApplicationResponse response = applicationService.submitApplication(
                jobId, request, candidateUserId, candidateEmail, candidateName, idempotencyKey);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Application submitted successfully", response));
    }

    @GetMapping({"/api/applications/me", "/api/v1/applications/me"})
    public ResponseEntity<ApiResponse<PageResponse<JobApplicationResponse>>> getMyApplications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort,
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Email", required = false) String headerUserEmail,
            Authentication authentication) {

        Long candidateUserId = resolveUserId(headerUserId, authentication);
        Pageable pageable = parsePageable(page, size, sort);

        PageResponse<JobApplicationResponse> response = applicationService.getMyApplications(candidateUserId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Applications retrieved successfully", response));
    }

    @GetMapping({"/api/applications/{id}", "/api/v1/applications/{id}"})
    public ResponseEntity<ApiResponse<JobApplicationResponse>> getMyApplicationById(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            Authentication authentication) {

        Long candidateUserId = resolveUserId(headerUserId, authentication);
        JobApplicationResponse response = applicationService.getMyApplicationById(id, candidateUserId);
        return ResponseEntity.ok(ApiResponse.success("Application details retrieved successfully", response));
    }

    @PostMapping({"/api/applications/{id}/withdraw", "/api/v1/applications/{id}/withdraw"})
    public ResponseEntity<ApiResponse<JobApplicationResponse>> withdrawApplication(
            @PathVariable Long id,
            @RequestBody(required = false) ApplicationWithdrawalRequest request,
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Email", required = false) String headerUserEmail,
            Authentication authentication) {

        Long candidateUserId = resolveUserId(headerUserId, authentication);
        String candidateEmail = resolveUserEmail(headerUserEmail, authentication);

        JobApplicationResponse response = applicationService.withdrawApplication(
                id, request, candidateUserId, candidateEmail);

        return ResponseEntity.ok(ApiResponse.success("Application withdrawn successfully", response));
    }

    private Long resolveUserId(Long headerUserId, Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Number n) {
            return n.longValue();
        }
        throw new org.springframework.security.access.AccessDeniedException("Authenticated user identity is required");
    }

    private String resolveUserEmail(String headerUserEmail, Authentication authentication) {
        if (authentication != null && authentication.getDetails() instanceof io.jsonwebtoken.Claims claims
                && claims.getSubject() != null && !claims.getSubject().isBlank()) {
            return claims.getSubject();
        }
        throw new org.springframework.security.access.AccessDeniedException("Authenticated user email is required");
    }

    private Pageable parsePageable(int page, int size, String sort) {
        int boundedSize = Math.max(1, Math.min(size, 100));
        Sort sortObj = Sort.by(Sort.Direction.DESC, "createdAt");
        if (sort != null && sort.contains(",")) {
            String[] parts = sort.split(",");
            Sort.Direction dir = parts[1].trim().equalsIgnoreCase("asc") ? Sort.Direction.ASC : Sort.Direction.DESC;
            sortObj = Sort.by(dir, parts[0].trim());
        }
        return PageRequest.of(page, boundedSize, sortObj);
    }
}
