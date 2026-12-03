package com.hyrrapp.modules.jobs.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.jobs.service.JobAuditService;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Unified Canonical Job Management REST Controller.
 * Provides standardized job operations across all personas (Individual Posters, Recruiters, Admins).
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/jobs/manage", "/api/jobs/manage"})
@RequiredArgsConstructor
public class JobManagementController {

    private final JobManagementService jobManagementService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private JobAuditService jobAuditService;

    public void setJobAuditService(JobAuditService jobAuditService) {
        this.jobAuditService = jobAuditService;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.jobs.security.JobAuthorizationService jobAuthorizationService;

    public void setJobAuthorizationService(com.hyrrapp.modules.jobs.security.JobAuthorizationService jobAuthorizationService) {
        this.jobAuthorizationService = jobAuthorizationService;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.jobs.service.JobEntitlementService jobEntitlementService;

    public void setJobEntitlementService(com.hyrrapp.modules.jobs.service.JobEntitlementService jobEntitlementService) {
        this.jobEntitlementService = jobEntitlementService;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.company.service.IdempotencyService idempotencyService;

    public void setIdempotencyService(com.hyrrapp.modules.company.service.IdempotencyService idempotencyService) {
        this.idempotencyService = idempotencyService;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    public void setObjectMapper(com.fasterxml.jackson.databind.ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    private com.fasterxml.jackson.databind.ObjectMapper getObjectMapper() {
        return objectMapper != null ? objectMapper : new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules();
    }


    public ResponseEntity<ApiResponse<JobResponse>> createJob(
            JobCreateRequest request,
            UserPrincipal userPrincipal) {
        return createJob(null, request, userPrincipal);
    }

    public ResponseEntity<ApiResponse<JobResponse>> saveDraft(
            JobDraftRequest request,
            UserPrincipal userPrincipal) {
        return saveDraft(null, request, userPrincipal);
    }

    public ResponseEntity<ApiResponse<JobResponse>> publishJob(
            Long id,
            Long companyId,
            String ifMatchHeader,
            UserPrincipal userPrincipal) {
        return publishJob(id, companyId, null, ifMatchHeader, userPrincipal);
    }

    public ResponseEntity<ApiResponse<JobResponse>> scheduleJob(
            Long id,
            String ifMatchHeader,
            JobScheduleRequest request,
            UserPrincipal userPrincipal) {
        return scheduleJob(id, null, ifMatchHeader, request, userPrincipal);
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> createJob(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody JobCreateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;

        if (request.getCompanyId() != null) {
            if (jobAuthorizationService != null) {
                jobAuthorizationService.enforceCompanyAccess(request.getCompanyId(), userPrincipal, "CREATE_JOB");
            }
            request.setUserId(null);
        } else {
            // Strictly enforce server-derived identity for individual postings; never trust client-supplied ownerId
            request.setUserId(userId);
        }

        String operationType = "JOB_CREATION";
        if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
            var cached = idempotencyService.startOrCheckOperation(idempotencyKey, operationType, actor, request);
            if (cached.isPresent()) {
                try {
                    JobResponse cachedResponse = getObjectMapper().readValue(cached.get().getResponsePayload(), JobResponse.class);
                    return ResponseEntity.status(cached.get().getStatusCode() != null ? cached.get().getStatusCode() : HttpStatus.CREATED.value())
                            .body(ApiResponse.success("Job posting created successfully", cachedResponse));
                } catch (Exception ex) {
                    log.warn("Could not deserialize cached JobResponse for key '{}'", idempotencyKey, ex);
                }
            }
        }

        JobResponse response;
        try {
            response = jobManagementService.createJob(request, actor, userId);
        } catch (RuntimeException ex) {
            if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
                idempotencyService.failOperation(idempotencyKey, operationType, actor, ex.getMessage());
            }
            throw ex;
        }

        if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
            try {
                idempotencyService.completeOperation(idempotencyKey, operationType, actor, response,
                        HttpStatus.CREATED.value(), String.valueOf(response.getId()));
            } catch (RuntimeException ex) {
                log.error("Could not record completed idempotency for job creation", ex);
            }
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Job posting created successfully", response));
    }

    @PostMapping("/draft")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> saveDraft(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody JobDraftRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;

        if (request.getCompanyId() != null) {
            if (jobAuthorizationService != null) {
                jobAuthorizationService.enforceCompanyAccess(request.getCompanyId(), userPrincipal, "CREATE_DRAFT");
            }
            request.setUserId(null);
        } else {
            request.setUserId(userId);
        }

        String operationType = "JOB_SAVE_DRAFT";
        if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
            var cached = idempotencyService.startOrCheckOperation(idempotencyKey, operationType, actor, request);
            if (cached.isPresent()) {
                try {
                    JobResponse cachedResponse = getObjectMapper().readValue(cached.get().getResponsePayload(), JobResponse.class);
                    return ResponseEntity.status(cached.get().getStatusCode() != null ? cached.get().getStatusCode() : HttpStatus.CREATED.value())
                            .body(ApiResponse.success("Job draft saved successfully", cachedResponse));
                } catch (Exception ex) {
                    log.warn("Could not deserialize cached draft JobResponse for key '{}'", idempotencyKey, ex);
                }
            }
        }

        JobResponse response;
        try {
            response = jobManagementService.saveDraft(request, actor, userId);
        } catch (RuntimeException ex) {
            if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
                idempotencyService.failOperation(idempotencyKey, operationType, actor, ex.getMessage());
            }
            throw ex;
        }

        if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
            try {
                idempotencyService.completeOperation(idempotencyKey, operationType, actor, response,
                        HttpStatus.CREATED.value(), String.valueOf(response.getId()));
            } catch (RuntimeException ex) {
                log.error("Could not record completed idempotency for draft", ex);
            }
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Job draft saved successfully", response));
    }

    @PutMapping("/draft/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> updateDraft(
            @PathVariable Long id,
            @RequestHeader(value = org.springframework.http.HttpHeaders.IF_MATCH, required = false) String ifMatchHeader,
            @Valid @RequestBody JobDraftRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;

        if (request.getVersion() == null && ifMatchHeader != null) {
            request.setVersion(parseETagVersion(ifMatchHeader));
        }

        JobResponse response = jobManagementService.updateDraft(id, request, actor, userId);
        var builder = ResponseEntity.ok();
        if (response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Job draft updated successfully", response));
    }

    @GetMapping("/drafts")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<JobResponse>>> getDrafts(
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        if (companyId != null) {
            if (jobAuthorizationService == null) {
                throw new UnauthorizedException("Company authorization is unavailable");
            }
            jobAuthorizationService.enforceCompanyAccess(companyId, userPrincipal, "VIEW_DRAFTS");
        }
        int clampedPage = Math.max(0, page);
        int clampedSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(clampedPage, clampedSize, Sort.by(Sort.Direction.DESC, "updatedAt"));
        PageResponse<JobResponse> drafts = jobManagementService.getDrafts(companyId, userId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Draft jobs retrieved successfully", drafts));
    }

    @GetMapping("/form-config")
    public ResponseEntity<ApiResponse<JobFormConfigDto>> getJobFormConfig() {
        JobFormConfigDto config = jobManagementService.getJobFormConfig();
        return ResponseEntity.ok(ApiResponse.success("Dynamic job creation form metadata configuration", config));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> getJobById(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        JobResponse response = jobManagementService.getJobById(id, companyId, actor, userId);
        if (response == null) {
            response = jobManagementService.getJobById(id, companyId, actor);
        }
        var builder = ResponseEntity.ok();
        if (response != null && response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Job posting retrieved successfully", response));
    }

    @GetMapping("/{id}/audit")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<AuditLogResponse>>> getJobAudit(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;

        int clampedPage = Math.max(0, page);
        int clampedSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(clampedPage, clampedSize, Sort.by(Sort.Direction.DESC, "timestamp"));

        PageResponse<AuditLogResponse> logs = jobAuditService != null
                ? jobAuditService.getJobAuditLogs(id, companyId, actor, userId, pageable)
                : PageResponse.empty();

        return ResponseEntity.ok(ApiResponse.success("Job audit logs retrieved successfully", logs));
    }

    @PutMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> updateJob(
            @PathVariable Long id,
            @RequestHeader(value = org.springframework.http.HttpHeaders.IF_MATCH, required = false) String ifMatchHeader,
            @Valid @RequestBody JobUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;

        if (request.getVersion() == null && ifMatchHeader != null) {
            request.setVersion(parseETagVersion(ifMatchHeader));
        }

        JobResponse response = jobManagementService.updateJob(id, request, actor, userId);
        var builder = ResponseEntity.ok();
        if (response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Job posting updated successfully", response));
    }

    private Long parseETagVersion(String etag) {
        if (etag == null || etag.trim().isBlank()) return null;
        String cleaned = etag.trim().replace("\"", "").replace("W/", "");
        try {
            return Long.parseLong(cleaned);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> updateJobStatus(
            @PathVariable Long id,
            @RequestHeader(value = org.springframework.http.HttpHeaders.IF_MATCH, required = false) String ifMatchHeader,
            @Valid @RequestBody JobStatusUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;

        if (request.getVersion() == null && ifMatchHeader != null) {
            request.setVersion(parseETagVersion(ifMatchHeader));
        }

        JobResponse response = jobManagementService.updateJobStatus(
                id, request.getStatus(), request.getReason(), request.getScheduledPublishAt(),
                actor, userId, request.getVersion()
        );
        var builder = ResponseEntity.ok();
        if (response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Job status updated successfully to " + request.getStatus(), response));
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> publishJob(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = org.springframework.http.HttpHeaders.IF_MATCH, required = false) String ifMatchHeader,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;

        String operationType = "JOB_PUBLISH";
        Map<String, Object> payloadFingerprint = Map.of("jobId", id, "companyId", companyId != null ? companyId : 0L);
        if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
            var cached = idempotencyService.startOrCheckOperation(idempotencyKey, operationType, actor, payloadFingerprint);
            if (cached.isPresent()) {
                try {
                    JobResponse cachedResponse = getObjectMapper().readValue(cached.get().getResponsePayload(), JobResponse.class);
                    var builder = ResponseEntity.status(cached.get().getStatusCode() != null ? cached.get().getStatusCode() : HttpStatus.OK.value());
                    if (cachedResponse.getVersion() != null) {
                        builder.eTag("\"" + cachedResponse.getVersion() + "\"");
                    }
                    return builder.body(ApiResponse.success("Job posting published successfully", cachedResponse));
                } catch (Exception ex) {
                    log.warn("Could not deserialize cached published JobResponse for key '{}'", idempotencyKey, ex);
                }
            }
        }

        JobResponse response;
        try {
            response = jobManagementService.publishJob(id, actor, userId, companyId);
        } catch (RuntimeException ex) {
            if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
                idempotencyService.failOperation(idempotencyKey, operationType, actor, ex.getMessage());
            }
            throw ex;
        }

        if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
            try {
                idempotencyService.completeOperation(idempotencyKey, operationType, actor, response,
                        HttpStatus.OK.value(), String.valueOf(response.getId()));
            } catch (RuntimeException ex) {
                log.error("Could not record completed idempotency for publish", ex);
            }
        }

        var builder = ResponseEntity.ok();
        if (response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Job posting published successfully", response));
    }

    @PostMapping("/{id}/schedule")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> scheduleJob(
            @PathVariable Long id,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = org.springframework.http.HttpHeaders.IF_MATCH, required = false) String ifMatchHeader,
            @Valid @RequestBody JobScheduleRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        Long version = request.getVersion() != null ? request.getVersion() : parseETagVersion(ifMatchHeader);

        String operationType = "JOB_SCHEDULE";
        Map<String, Object> payloadFingerprint = Map.of("jobId", id, "scheduledPublishAt", String.valueOf(request.getScheduledPublishAt()));
        if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
            var cached = idempotencyService.startOrCheckOperation(idempotencyKey, operationType, actor, payloadFingerprint);
            if (cached.isPresent()) {
                try {
                    JobResponse cachedResponse = getObjectMapper().readValue(cached.get().getResponsePayload(), JobResponse.class);
                    var builder = ResponseEntity.status(cached.get().getStatusCode() != null ? cached.get().getStatusCode() : HttpStatus.OK.value());
                    if (cachedResponse.getVersion() != null) {
                        builder.eTag("\"" + cachedResponse.getVersion() + "\"");
                    }
                    return builder.body(ApiResponse.success("Job posting scheduled successfully for " + request.getScheduledPublishAt(), cachedResponse));
                } catch (Exception ex) {
                    log.warn("Could not deserialize cached scheduled JobResponse for key '{}'", idempotencyKey, ex);
                }
            }
        }

        JobResponse response;
        try {
            response = jobManagementService.scheduleJob(id, request.getScheduledPublishAt(), actor, userId, null, version);
        } catch (RuntimeException ex) {
            if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
                idempotencyService.failOperation(idempotencyKey, operationType, actor, ex.getMessage());
            }
            throw ex;
        }

        if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
            try {
                idempotencyService.completeOperation(idempotencyKey, operationType, actor, response,
                        HttpStatus.OK.value(), String.valueOf(response.getId()));
            } catch (RuntimeException ex) {
                log.error("Could not record completed idempotency for schedule", ex);
            }
        }

        var builder = ResponseEntity.ok();
        if (response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Job posting scheduled successfully for " + request.getScheduledPublishAt(), response));
    }

    @PostMapping("/{id}/cancel-schedule")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> cancelScheduledJob(
            @PathVariable Long id,
            @RequestHeader(value = org.springframework.http.HttpHeaders.IF_MATCH, required = false) String ifMatchHeader,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        Long version = parseETagVersion(ifMatchHeader);

        JobResponse response = jobManagementService.cancelScheduledJob(id, actor, userId, null, version);
        var builder = ResponseEntity.ok();
        if (response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Scheduled job publication canceled and reverted to draft", response));
    }

    @PostMapping("/{id}/submit-approval")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> submitForApproval(
            @PathVariable Long id,
            @RequestHeader(value = org.springframework.http.HttpHeaders.IF_MATCH, required = false) String ifMatchHeader,
            @RequestBody(required = false) JobApprovalRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        Long version = (request != null && request.getVersion() != null) ? request.getVersion() : parseETagVersion(ifMatchHeader);
        String notes = request != null ? (request.getNotes() != null ? request.getNotes() : request.getReason()) : null;

        JobResponse response = jobManagementService.submitForApproval(id, notes, actor, userId, null, version);
        var builder = ResponseEntity.ok();
        if (response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Job requisition submitted for approval", response));
    }

    public ResponseEntity<ApiResponse<JobResponse>> submitForApproval(
            Long id,
            String ifMatchHeader,
            UserPrincipal userPrincipal) {
        return submitForApproval(id, ifMatchHeader, null, userPrincipal);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> approveJob(
            @PathVariable Long id,
            @RequestHeader(value = org.springframework.http.HttpHeaders.IF_MATCH, required = false) String ifMatchHeader,
            @RequestBody(required = false) JobApprovalRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        Long version = (request != null && request.getVersion() != null) ? request.getVersion() : parseETagVersion(ifMatchHeader);
        String notes = request != null ? request.getNotes() : null;

        JobResponse response = jobManagementService.approveJob(id, notes, actor, userId, null, version);
        var builder = ResponseEntity.ok();
        if (response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Job requisition approved successfully", response));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> rejectJob(
            @PathVariable Long id,
            @RequestHeader(value = org.springframework.http.HttpHeaders.IF_MATCH, required = false) String ifMatchHeader,
            @Valid @RequestBody JobApprovalRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        Long version = request.getVersion() != null ? request.getVersion() : parseETagVersion(ifMatchHeader);
        String reason = request.getReason() != null ? request.getReason() : request.getNotes();

        JobResponse response = jobManagementService.rejectJob(id, reason, actor, userId, null, version);
        var builder = ResponseEntity.ok();
        if (response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Job requisition rejected", response));
    }

    @PostMapping("/{id}/pause")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> pauseJob(
            @PathVariable Long id,
            @RequestHeader(value = org.springframework.http.HttpHeaders.IF_MATCH, required = false) String ifMatchHeader,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        Long version = parseETagVersion(ifMatchHeader);

        JobResponse response = jobManagementService.updateJobStatus(id, "PAUSED", null, null, actor, userId, version);
        var builder = ResponseEntity.ok();
        if (response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Job posting paused successfully", response));
    }

    @PostMapping("/{id}/resume")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> resumeJob(
            @PathVariable Long id,
            @RequestHeader(value = org.springframework.http.HttpHeaders.IF_MATCH, required = false) String ifMatchHeader,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        Long version = parseETagVersion(ifMatchHeader);

        JobResponse response = jobManagementService.resumeJob(id, actor, userId, null, version);
        var builder = ResponseEntity.ok();
        if (response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Job posting resumed successfully", response));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> closeJob(
            @PathVariable Long id,
            @RequestHeader(value = org.springframework.http.HttpHeaders.IF_MATCH, required = false) String ifMatchHeader,
            @RequestBody(required = false) JobStatusUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        Long version = (request != null && request.getVersion() != null) ? request.getVersion() : parseETagVersion(ifMatchHeader);
        String reason = request != null ? request.getReason() : null;

        JobResponse response = jobManagementService.closeJob(id, reason, actor, userId, null, version);
        var builder = ResponseEntity.ok();
        if (response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Job posting closed successfully", response));
    }

    @PostMapping("/{id}/reopen")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> reopenJob(
            @PathVariable Long id,
            @RequestHeader(value = org.springframework.http.HttpHeaders.IF_MATCH, required = false) String ifMatchHeader,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        Long version = parseETagVersion(ifMatchHeader);

        JobResponse response = jobManagementService.reopenJob(id, actor, userId, null, version);
        var builder = ResponseEntity.ok();
        if (response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Job posting reopened successfully", response));
    }

    @PostMapping("/{id}/archive")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> archiveJob(
            @PathVariable Long id,
            @RequestHeader(value = org.springframework.http.HttpHeaders.IF_MATCH, required = false) String ifMatchHeader,
            @RequestBody(required = false) JobStatusUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        Long version = (request != null && request.getVersion() != null) ? request.getVersion() : parseETagVersion(ifMatchHeader);

        JobResponse response = jobManagementService.archiveJob(id, actor, userId, null, version);
        var builder = ResponseEntity.ok();
        if (response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Job posting archived successfully", response));
    }

    public ResponseEntity<ApiResponse<JobResponse>> archiveJob(
            Long id,
            String ifMatchHeader,
            UserPrincipal userPrincipal) {
        return archiveJob(id, ifMatchHeader, null, userPrincipal);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteJob(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;

        jobManagementService.deleteJob(id, actor, userId, companyId);
        return ResponseEntity.ok(ApiResponse.success("Job posting processed successfully", null));
    }

    @PostMapping(path = {"/{id}/duplicate", "/{id}/clone"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> duplicateJob(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;

        JobResponse response = jobManagementService.duplicateJob(id, companyId, actor, userId);
        var builder = ResponseEntity.status(HttpStatus.CREATED);
        if (response.getVersion() != null) {
            builder.eTag("\"" + response.getVersion() + "\"");
        }
        return builder.body(ApiResponse.success("Job requisition duplicated successfully into draft", response));
    }

    @GetMapping("/mine")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<JobResponse>>> getMyIndividualJobs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        int clampedPage = Math.max(0, page);
        int clampedSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(clampedPage, clampedSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<JobResponse> jobs = jobManagementService.searchJobs(null, userId, null, status, null, null, null, pageable);
        return ResponseEntity.ok(ApiResponse.success("My individual jobs retrieved successfully", jobs));
    }

    @GetMapping("/company/{companyId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<JobResponse>>> getCompanyJobs(
            @PathVariable Long companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String location,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        if (jobAuthorizationService != null) {
            jobAuthorizationService.enforceCompanyAccess(companyId, userPrincipal, "VIEW_COMPANY_JOBS");
        }

        int clampedPage = Math.max(0, page);
        int clampedSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(clampedPage, clampedSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<JobResponse> jobs = jobManagementService.searchJobs(companyId, null, query, status, department, location, null, pageable);
        return ResponseEntity.ok(ApiResponse.success("Company jobs retrieved successfully", jobs));
    }

    @GetMapping("/stats")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Long>>> getJobStats(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        if (companyId != null && jobAuthorizationService != null) {
            jobAuthorizationService.enforceCompanyAccess(companyId, userPrincipal, "VIEW_ANALYTICS");
        }
        Map<String, Long> stats = jobManagementService.getJobStats(companyId, userId);
        return ResponseEntity.ok(ApiResponse.success("Job statistics retrieved successfully", stats));
    }

    @GetMapping("/entitlements")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobPostingEntitlementDto>> getEntitlements(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        String actor = userPrincipal != null ? userPrincipal.getUsername() : null;

        if (companyId != null && jobAuthorizationService != null) {
            jobAuthorizationService.enforceCompanyAccess(companyId, userPrincipal, "VIEW_COMPANY_JOBS");
        }

        if (jobEntitlementService == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.error("Entitlement service unavailable"));
        }

        JobPostingEntitlementDto entitlement = jobEntitlementService.resolvePostingEntitlements(
                companyId != null ? null : userId,
                companyId,
                actor
        );
        return ResponseEntity.ok(ApiResponse.success("Job posting entitlements retrieved successfully", entitlement));
    }

    @GetMapping("/entitlements/preflight")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobPostingPreflightDto>> preflightOperation(
            @RequestParam String operation,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long jobId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        String actor = userPrincipal != null ? userPrincipal.getUsername() : null;

        if (companyId != null && jobAuthorizationService != null) {
            jobAuthorizationService.enforceCompanyAccess(companyId, userPrincipal, "VIEW_COMPANY_JOBS");
        }

        if (jobEntitlementService == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.error("Entitlement service unavailable"));
        }

        JobPostingPreflightDto preflight = jobEntitlementService.preflightJobOperation(
                companyId != null ? null : userId,
                companyId,
                operation,
                jobId,
                actor
        );
        return ResponseEntity.ok(ApiResponse.success("Preflight check completed", preflight));
    }

    @GetMapping("/{id}/screening-questions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<java.util.List<com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto>>> getScreeningQuestions(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;

        if (companyId != null && jobAuthorizationService != null) {
            jobAuthorizationService.enforceCompanyAccess(companyId, userPrincipal, "VIEW_COMPANY_JOBS");
        }

        java.util.List<com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto> questions = jobManagementService.getScreeningQuestions(id, companyId, actor, userId);
        return ResponseEntity.ok(ApiResponse.success("Screening questions retrieved successfully", questions));
    }

    @PutMapping("/{id}/screening-questions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> updateScreeningQuestions(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @RequestBody java.util.List<com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto> questions,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;

        if (companyId != null && jobAuthorizationService != null) {
            jobAuthorizationService.enforceCompanyAccess(companyId, userPrincipal, "UPDATE_JOB");
        }

        JobResponse response = jobManagementService.updateScreeningQuestions(id, questions, companyId, actor, userId);
        return ResponseEntity.ok(ApiResponse.success("Screening questions updated successfully", response));
    }

    @DeleteMapping("/{id}/screening-questions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> deleteScreeningQuestions(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;

        if (companyId != null && jobAuthorizationService != null) {
            jobAuthorizationService.enforceCompanyAccess(companyId, userPrincipal, "UPDATE_JOB");
        }

        JobResponse response = jobManagementService.deleteScreeningQuestions(id, companyId, actor, userId);
        return ResponseEntity.ok(ApiResponse.success("Screening questions deleted successfully", response));
    }

    @GetMapping("/screening-templates")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<java.util.List<com.hyrrapp.modules.jobs.form.dto.JobFormDto>>> getScreeningTemplates(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        if (companyId != null && jobAuthorizationService != null) {
            jobAuthorizationService.enforceCompanyAccess(companyId, userPrincipal, "VIEW_COMPANY_JOBS");
        }

        java.util.List<com.hyrrapp.modules.jobs.form.dto.JobFormDto> templates = jobManagementService.getScreeningTemplates(companyId);
        return ResponseEntity.ok(ApiResponse.success("Screening templates retrieved successfully", templates));
    }

    @PostMapping("/{id}/screening-questions/from-template")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobResponse>> applyScreeningTemplate(
            @PathVariable Long id,
            @RequestParam Long templateId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;

        if (companyId != null && jobAuthorizationService != null) {
            jobAuthorizationService.enforceCompanyAccess(companyId, userPrincipal, "UPDATE_JOB");
        }

        JobResponse response = jobManagementService.applyScreeningTemplate(id, templateId, companyId, actor, userId);
        return ResponseEntity.ok(ApiResponse.success("Screening template applied successfully", response));
    }
}
