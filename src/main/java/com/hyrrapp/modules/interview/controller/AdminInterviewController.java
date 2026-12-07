package com.hyrrapp.modules.interview.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.interview.dto.InterviewAuditSummaryResponse;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.service.InterviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/admin/interviews", "/api/app/admin/interviews"})
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminInterviewController {

    private final InterviewService interviewService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<InterviewResponse>>> getAllInterviews() {
        List<InterviewResponse> responses = interviewService.getAllInterviewsForAdmin();
        return ResponseEntity.ok(ApiResponse.success("All interviews retrieved successfully", responses));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<InterviewAuditSummaryResponse>> getInterviewSummary() {
        InterviewAuditSummaryResponse summary = interviewService.getInterviewAuditSummary();
        return ResponseEntity.ok(ApiResponse.success("Interview summary metrics retrieved successfully", summary));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<InterviewResponse>> getInterviewById(@PathVariable Long id) {
        List<InterviewResponse> all = interviewService.getAllInterviewsForAdmin();
        InterviewResponse found = all.stream()
                .filter(i -> java.util.Objects.equals(i.getId(), id))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Interview", "id", id));
        return ResponseEntity.ok(ApiResponse.success("Interview retrieved successfully", found));
    }
}
