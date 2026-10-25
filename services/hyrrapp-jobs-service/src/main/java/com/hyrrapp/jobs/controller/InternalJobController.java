package com.hyrrapp.jobs.controller;

import com.hyrrapp.jobs.dto.JobDto;
import com.hyrrapp.jobs.dto.JobEligibilityResponse;
import com.hyrrapp.jobs.service.JobService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/internal/v1/jobs")
@RequiredArgsConstructor
public class InternalJobController {

    private final JobService jobService;
    private final com.hyrrapp.jobs.form.service.DynamicJobFormService dynamicJobFormService;

    @GetMapping("/{id}")
    public ResponseEntity<JobDto> getJobInternal(@PathVariable Long id) {
        JobDto job = jobService.getJobInternal(id);
        return ResponseEntity.ok(job);
    }

    @GetMapping("/{id}/eligibility")
    public ResponseEntity<JobEligibilityResponse> checkJobEligibility(@PathVariable Long id) {
        JobEligibilityResponse response = jobService.checkJobEligibility(id);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/increment-applications")
    public ResponseEntity<Map<String, Object>> incrementApplicationCount(@PathVariable Long id) {
        jobService.incrementApplicationCount(id);
        return ResponseEntity.ok(Map.of("success", true, "jobId", id));
    }

    @GetMapping("/company/{companyId}/active-count")
    public ResponseEntity<Map<String, Object>> getActiveJobCount(@PathVariable Long companyId) {
        long count = jobService.getActiveJobCount(companyId);
        return ResponseEntity.ok(Map.of("companyId", companyId, "activeJobCount", count));
    }

    @GetMapping("/forms/version/{versionId}/schema")
    public ResponseEntity<com.hyrrapp.jobs.form.dto.JobFormVersionDto> getFormVersionSchema(@PathVariable Long versionId) {
        com.hyrrapp.jobs.form.dto.JobFormVersionDto dto = dynamicJobFormService.getFormVersionById(versionId);
        return ResponseEntity.ok(dto);
    }

    @PostMapping("/forms/validate-submission")
    public ResponseEntity<com.hyrrapp.jobs.form.dto.JobFormValidationResultDto> validateSubmissionInternal(
            @RequestBody com.hyrrapp.jobs.form.dto.JobFormSubmissionValidationRequest request) {
        com.hyrrapp.jobs.form.dto.JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(
                request.getJobId(), request.getFormVersionId(), request.getAnswers());
        return ResponseEntity.ok(result);
    }
}
