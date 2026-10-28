package com.hyrrapp.modules.jobs.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.dto.JobFeedbackDto;
import com.hyrrapp.modules.jobs.dto.JobFeedbackRequest;
import com.hyrrapp.modules.jobs.service.JobFeedbackService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/jobs/{jobId}/feedback")
@RequiredArgsConstructor
public class JobFeedbackController {

    private final JobFeedbackService jobFeedbackService;

    @PostMapping
    public ResponseEntity<ApiResponse<JobFeedbackDto>> submitFeedback(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long jobId,
            @Valid @RequestBody JobFeedbackRequest request) {

        JobFeedbackDto response = jobFeedbackService.submitFeedback(
                userPrincipal.getId(),
                userPrincipal.getEmail(),
                jobId,
                request
        );

        return ResponseEntity.ok(ApiResponse.success("Feedback submitted successfully. Thank you for your report.", response));
    }

    @GetMapping("/my")
    public ResponseEntity<ApiResponse<List<JobFeedbackDto>>> getMyFeedback(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long jobId) {

        List<JobFeedbackDto> responses = jobFeedbackService.getMyFeedbackForJob(userPrincipal.getId(), jobId);
        return ResponseEntity.ok(ApiResponse.success("User feedback retrieved", responses));
    }
}
