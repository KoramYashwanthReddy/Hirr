package com.hyrrapp.modules.interview.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.interview.dto.InterviewCreateRequest;
import com.hyrrapp.modules.interview.dto.InterviewEvaluationRequest;
import com.hyrrapp.modules.interview.dto.InterviewEvaluationResponse;
import com.hyrrapp.modules.interview.dto.InterviewFilterRequest;
import com.hyrrapp.modules.interview.dto.InterviewRescheduleRequest;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.dto.InterviewStatusHistoryResponse;
import com.hyrrapp.modules.interview.dto.InterviewSummaryResponse;
import com.hyrrapp.modules.interview.dto.InterviewUpdateRequest;
import com.hyrrapp.modules.interview.dto.SchedulableApplicationResponse;
import com.hyrrapp.modules.interview.service.InterviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class InterviewController {

    private final InterviewService interviewService;

    @GetMapping("/api/interviews")
    public ResponseEntity<ApiResponse<PageResponse<InterviewResponse>>> searchInterviews(
            @ModelAttribute InterviewFilterRequest filter,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        PageResponse<InterviewResponse> result = interviewService.searchInterviews(filter, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interviews retrieved successfully", result));
    }

    @GetMapping("/api/interviews/summary")
    public ResponseEntity<ApiResponse<InterviewSummaryResponse>> getInterviewSummaryMetrics(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        InterviewSummaryResponse summary = interviewService.getInterviewSummaryMetrics(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview summary metrics retrieved successfully", summary));
    }

    @GetMapping("/api/interviews/schedulable-applications")
    public ResponseEntity<ApiResponse<List<SchedulableApplicationResponse>>> getSchedulableApplications(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<SchedulableApplicationResponse> list = interviewService.getSchedulableApplications(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Schedulable candidates retrieved successfully", list));
    }

    @PostMapping("/api/interviews/generate-meeting-link")
    public ResponseEntity<ApiResponse<String>> generateMeetingLink(
            @RequestParam(defaultValue = "Google Meet") String platform) {
        String link = interviewService.generateMeetingLink(platform);
        return ResponseEntity.ok(ApiResponse.success("Meeting link generated successfully", link));
    }

    @PostMapping("/api/interviews")
    public ResponseEntity<ApiResponse<InterviewResponse>> scheduleInterview(
            @Valid @RequestBody InterviewCreateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        InterviewResponse response = interviewService.createInterview(request.getApplicationId(), request, userPrincipal.getUsername());
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Interview scheduled successfully", response));
    }

    @PostMapping("/api/applications/{applicationId}/interviews")
    public ResponseEntity<ApiResponse<InterviewResponse>> createInterviewForApplication(
            @PathVariable Long applicationId,
            @Valid @RequestBody InterviewCreateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        InterviewResponse response = interviewService.createInterview(applicationId, request, userPrincipal.getUsername());
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Interview scheduled successfully", response));
    }

    @GetMapping("/api/applications/{applicationId}/interviews")
    public ResponseEntity<ApiResponse<List<InterviewResponse>>> getInterviewsForApplication(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<InterviewResponse> responses = interviewService.getInterviewsForApplication(applicationId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interviews retrieved successfully", responses));
    }

    @GetMapping("/api/interviews/{id}")
    public ResponseEntity<ApiResponse<InterviewResponse>> getInterviewById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        InterviewResponse response = interviewService.getInterviewById(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview retrieved successfully", response));
    }

    @PatchMapping("/api/interviews/{id}")
    public ResponseEntity<ApiResponse<InterviewResponse>> updateInterview(
            @PathVariable Long id,
            @Valid @RequestBody InterviewUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        InterviewResponse response = interviewService.updateInterview(id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview updated successfully", response));
    }

    @PostMapping("/api/interviews/{id}/reschedule")
    public ResponseEntity<ApiResponse<InterviewResponse>> rescheduleInterview(
            @PathVariable Long id,
            @Valid @RequestBody InterviewRescheduleRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        InterviewResponse response = interviewService.rescheduleInterview(id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview rescheduled successfully", response));
    }

    @PostMapping("/api/interviews/{id}/cancel")
    public ResponseEntity<ApiResponse<InterviewResponse>> cancelInterview(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        InterviewResponse response = interviewService.cancelInterview(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview cancelled successfully", response));
    }

    @PostMapping("/api/interviews/{id}/complete")
    public ResponseEntity<ApiResponse<InterviewResponse>> completeInterview(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        InterviewResponse response = interviewService.completeInterview(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview completed successfully", response));
    }

    @PostMapping("/api/interviews/{id}/no-show")
    public ResponseEntity<ApiResponse<InterviewResponse>> markNoShow(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        InterviewResponse response = interviewService.markNoShow(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview marked as NO_SHOW", response));
    }

    @GetMapping("/api/interviews/{id}/status-history")
    public ResponseEntity<ApiResponse<List<InterviewStatusHistoryResponse>>> getInterviewStatusHistory(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<InterviewStatusHistoryResponse> history = interviewService.getInterviewStatusHistory(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview status history retrieved successfully", history));
    }

    @PostMapping("/api/interviews/{id}/evaluations")
    public ResponseEntity<ApiResponse<InterviewEvaluationResponse>> submitEvaluation(
            @PathVariable Long id,
            @Valid @RequestBody InterviewEvaluationRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        InterviewEvaluationResponse response = interviewService.submitEvaluation(id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview evaluation submitted successfully", response));
    }

    @GetMapping("/api/interviews/{id}/evaluations")
    public ResponseEntity<ApiResponse<InterviewEvaluationResponse>> getEvaluation(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        InterviewEvaluationResponse response = interviewService.getEvaluation(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview evaluation retrieved successfully", response));
    }
}
