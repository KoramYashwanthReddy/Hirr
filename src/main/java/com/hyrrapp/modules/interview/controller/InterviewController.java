package com.hyrrapp.modules.interview.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.interview.dto.InterviewCreateRequest;
import com.hyrrapp.modules.interview.dto.InterviewRescheduleRequest;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.dto.InterviewStatusHistoryResponse;
import com.hyrrapp.modules.interview.dto.InterviewUpdateRequest;
import com.hyrrapp.modules.interview.service.InterviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class InterviewController {

    private final InterviewService interviewService;

    @PostMapping("/api/applications/{applicationId}/interviews")
    public ResponseEntity<ApiResponse<InterviewResponse>> createInterview(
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
}
