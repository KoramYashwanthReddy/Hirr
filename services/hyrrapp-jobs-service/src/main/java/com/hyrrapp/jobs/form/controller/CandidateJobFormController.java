package com.hyrrapp.jobs.form.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.jobs.form.dto.JobFormSubmissionValidationRequest;
import com.hyrrapp.jobs.form.dto.JobFormValidationResultDto;
import com.hyrrapp.jobs.form.dto.JobFormVersionDto;
import com.hyrrapp.jobs.form.service.DynamicJobFormService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Public and Candidate-facing Controller for retrieving published application schemas
 * and validating candidate answers before or during application submission.
 */
@RestController
@RequestMapping({"/api/jobs/{jobId}/application-form", "/api/v1/jobs/{jobId}/application-form"})
@RequiredArgsConstructor
public class CandidateJobFormController {

    private final DynamicJobFormService dynamicJobFormService;

    @GetMapping
    public ResponseEntity<ApiResponse<JobFormVersionDto>> getPublishedFormForJob(@PathVariable Long jobId) {
        JobFormVersionDto schema = dynamicJobFormService.getPublishedVersionForJob(jobId);
        return ResponseEntity.ok(ApiResponse.success("Active job application form retrieved", schema));
    }

    @PostMapping("/validate")
    public ResponseEntity<ApiResponse<JobFormValidationResultDto>> validateAnswers(
            @PathVariable Long jobId,
            @RequestBody JobFormSubmissionValidationRequest request) {
        JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(
                jobId, request.getFormVersionId(), request.getAnswers());
        return ResponseEntity.ok(ApiResponse.success("Form submission validated", result));
    }
}
