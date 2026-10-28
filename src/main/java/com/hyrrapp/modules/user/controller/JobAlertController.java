package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.JobAlertDto;
import com.hyrrapp.modules.user.dto.JobAlertEvaluationResultDto;
import com.hyrrapp.modules.user.service.JobAlertService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/users/me/job-alerts")
@RequiredArgsConstructor
public class JobAlertController {

    private final JobAlertService jobAlertService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<JobAlertDto>>> getJobAlerts(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        List<JobAlertDto> alerts = jobAlertService.getUserAlerts(userPrincipal.getId());
        return ResponseEntity.ok(ApiResponse.success("Job alerts retrieved successfully", alerts));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<JobAlertDto>> getJobAlert(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {

        JobAlertDto alert = jobAlertService.getAlertById(userPrincipal.getId(), id);
        return ResponseEntity.ok(ApiResponse.success("Job alert retrieved successfully", alert));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<JobAlertDto>> createJobAlert(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody JobAlertDto request) {

        JobAlertDto created = jobAlertService.createAlert(userPrincipal.getId(), request);
        return ResponseEntity.ok(ApiResponse.success("Job alert created successfully", created));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<JobAlertDto>> updateJobAlert(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @RequestBody JobAlertDto request) {

        JobAlertDto updated = jobAlertService.updateAlert(userPrincipal.getId(), id, request);
        return ResponseEntity.ok(ApiResponse.success("Job alert updated successfully", updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteJobAlert(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {

        jobAlertService.deleteAlert(userPrincipal.getId(), id);
        return ResponseEntity.ok(ApiResponse.success("Job alert deleted successfully", null));
    }

    @PostMapping("/{id}/evaluate")
    public ResponseEntity<ApiResponse<JobAlertEvaluationResultDto>> evaluateJobAlert(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {

        JobAlertEvaluationResultDto result = jobAlertService.evaluateAlert(id, userPrincipal.getId());
        return ResponseEntity.ok(ApiResponse.success("Job alert evaluated successfully", result));
    }
}
