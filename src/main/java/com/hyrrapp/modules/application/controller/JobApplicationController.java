package com.hyrrapp.modules.application.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.application.dto.JobApplicationCreateRequest;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.dto.JobApplicationUpdateRequest;
import com.hyrrapp.modules.application.service.JobApplicationService;
import com.hyrrapp.modules.company.service.IdempotencyService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
@RequestMapping("/api/applications")
@RequiredArgsConstructor
public class JobApplicationController {

    private final JobApplicationService jobApplicationService;
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    @PostMapping
    public ResponseEntity<ApiResponse<JobApplicationResponse>> createApplication(
            @Valid @RequestBody JobApplicationCreateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobApplicationResponse response = jobApplicationService.createApplication(request, userPrincipal.getUsername());
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Job application created successfully", response));
    }

    @PostMapping({"/jobs/{jobId}/apply", "/v1/jobs/{jobId}/apply"})
    public ResponseEntity<ApiResponse<JobApplicationResponse>> applyForJob(
            @PathVariable Long jobId,
            @RequestBody(required = false) com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest subRequest =
                request != null ? request : new com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest();
        String actorEmail = userPrincipal.getUsername();
        String operationType = "JOB_APPLICATION_SUBMISSION";
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            java.util.Optional<IdempotencyService.IdempotencyExecutionResult> cached = idempotencyService
                    .startOrCheckOperation(idempotencyKey, operationType, actorEmail,
                            java.util.Map.of("jobId", jobId, "request", subRequest));
            if (cached.isPresent()) {
                try {
                    JobApplicationResponse cachedResponse = objectMapper.readValue(
                            cached.get().getResponsePayload(), JobApplicationResponse.class);
                    return ResponseEntity.status(cached.get().getStatusCode() != null
                                    ? cached.get().getStatusCode() : HttpStatus.CREATED.value())
                            .body(ApiResponse.success("Application submitted successfully", cachedResponse));
                } catch (Exception ex) {
                    // The durable submission ledger below remains the source of
                    // truth if an expired/corrupt response snapshot cannot parse.
                    log.warn("Could not parse cached job application response for actor {}", actorEmail, ex);
                }
            }
        }
        JobApplicationResponse response;
        try {
            response = jobApplicationService.applyForJob(jobId, subRequest, actorEmail, idempotencyKey);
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
                // The application and permanent ledger have committed. A retry
                // is still prevented from creating a second submission.
                log.error("Could not cache completed job application idempotency response for actor {}", actorEmail, ex);
            }
        }
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Application submitted successfully", response));
    }

    @PostMapping("/{id}/withdraw")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> withdrawApplication(
            @PathVariable Long id,
            @RequestBody(required = false) com.hyrrapp.modules.application.dto.ApplicationWithdrawalRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobApplicationResponse response = jobApplicationService.withdrawApplication(id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application withdrawn successfully", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<JobApplicationResponse>>> getMyApplications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Sort sortObj = parseSort(sort);
        Pageable pageable = PageRequest.of(page, size, sortObj);

        PageResponse<JobApplicationResponse> response = jobApplicationService.getMyApplications(userPrincipal.getUsername(), pageable);
        return ResponseEntity.ok(ApiResponse.success("Job applications retrieved successfully", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> getMyApplicationById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobApplicationResponse response = jobApplicationService.getMyApplicationById(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Job application retrieved successfully", response));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> updateMyApplication(
            @PathVariable Long id,
            @Valid @RequestBody JobApplicationUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobApplicationResponse response = jobApplicationService.updateMyApplication(id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Job application updated successfully", response));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMyApplication(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        jobApplicationService.deleteMyApplication(id, userPrincipal.getUsername());
        return ResponseEntity.noContent().build();
    }

    private Sort parseSort(String sortParam) {
        if (sortParam == null || sortParam.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }
        String[] parts = sortParam.split(",");
        String property = parts[0].trim();
        // Whitelist safe sort properties
        if (!property.equals("createdAt") && !property.equals("appliedDate") && !property.equals("companyName") && !property.equals("jobTitle")) {
            property = "createdAt";
        }
        Sort.Direction direction = (parts.length > 1 && parts[1].trim().equalsIgnoreCase("asc"))
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;

        return Sort.by(direction, property);
    }
}
