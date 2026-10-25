package com.hyrrapp.interview.controller;

import com.hyrrapp.interview.dto.*;
import com.hyrrapp.interview.security.InterviewPrincipal;
import com.hyrrapp.interview.service.InterviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/interviews")
@RequiredArgsConstructor
public class InterviewController {

    private final InterviewService interviewService;

    @PostMapping
    public ResponseEntity<Map<String, Object>> createInterview(
            @Valid @RequestBody InterviewCreateRequest request,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        InterviewResponse response = interviewService.createInterview(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "success", true,
                "message", "Interview scheduled successfully",
                "data", response
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getInterviewById(
            @PathVariable Long id,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        InterviewResponse response = interviewService.getInterviewById(id, principal);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", response
        ));
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> searchInterviews(
            @ModelAttribute InterviewFilterRequest filter,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        Page<InterviewResponse> page = interviewService.searchInterviews(filter, principal);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", page.getContent(),
                "page", page.getNumber(),
                "size", page.getSize(),
                "totalElements", page.getTotalElements(),
                "totalPages", page.getTotalPages()
        ));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateInterview(
            @PathVariable Long id,
            @Valid @RequestBody InterviewUpdateRequest request,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        InterviewResponse response = interviewService.updateInterview(id, request, principal);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Interview updated successfully",
                "data", response
        ));
    }

    @PostMapping("/{id}/reschedule")
    public ResponseEntity<Map<String, Object>> rescheduleInterview(
            @PathVariable Long id,
            @Valid @RequestBody InterviewRescheduleRequest request,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        InterviewResponse response = interviewService.rescheduleInterview(id, request, principal);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Interview rescheduled successfully",
                "data", response
        ));
    }

    @PostMapping("/{id}/confirm")
    public ResponseEntity<Map<String, Object>> confirmInterview(
            @PathVariable Long id,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        InterviewResponse response = interviewService.confirmInterview(id, principal);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Interview confirmed successfully",
                "data", response
        ));
    }

    @PostMapping("/{id}/start")
    public ResponseEntity<Map<String, Object>> startInterview(
            @PathVariable Long id,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        InterviewResponse response = interviewService.startInterview(id, principal);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Interview started successfully",
                "data", response
        ));
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<Map<String, Object>> completeInterview(
            @PathVariable Long id,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        InterviewResponse response = interviewService.completeInterview(id, principal);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Interview marked as completed",
                "data", response
        ));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<Map<String, Object>> cancelInterview(
            @PathVariable Long id,
            @Valid @RequestBody InterviewCancelRequest request,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        InterviewResponse response = interviewService.cancelInterview(id, request, principal);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Interview cancelled successfully",
                "data", response
        ));
    }

    @PostMapping("/{id}/no-show")
    public ResponseEntity<Map<String, Object>> markNoShow(
            @PathVariable Long id,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        InterviewResponse response = interviewService.markNoShow(id, principal);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Interview marked as NO_SHOW",
                "data", response
        ));
    }

    @PostMapping("/{id}/participants")
    public ResponseEntity<Map<String, Object>> assignParticipant(
            @PathVariable Long id,
            @Valid @RequestBody InterviewParticipantRequest request,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        InterviewParticipantResponse response = interviewService.assignParticipant(id, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "success", true,
                "message", "Participant assigned successfully",
                "data", response
        ));
    }

    @DeleteMapping("/{id}/participants/{userId}")
    public ResponseEntity<Map<String, Object>> removeParticipant(
            @PathVariable Long id,
            @PathVariable Long userId,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        interviewService.removeParticipant(id, userId, principal);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Participant removed successfully"
        ));
    }

    @PostMapping("/{id}/evaluations")
    public ResponseEntity<Map<String, Object>> submitEvaluation(
            @PathVariable Long id,
            @Valid @RequestBody InterviewEvaluationRequest request,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        InterviewEvaluationResponse response = interviewService.submitEvaluation(id, request, principal);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Interview evaluation submitted successfully",
                "data", response
        ));
    }

    @GetMapping("/{id}/evaluations")
    public ResponseEntity<Map<String, Object>> getEvaluations(
            @PathVariable Long id,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        List<InterviewEvaluationResponse> evaluations = interviewService.getEvaluations(id, principal);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", evaluations
        ));
    }

    @GetMapping("/{id}/evaluations/{evaluationId}")
    public ResponseEntity<Map<String, Object>> getEvaluationById(
            @PathVariable Long id,
            @PathVariable Long evaluationId,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        InterviewEvaluationResponse evaluation = interviewService.getEvaluationById(id, evaluationId, principal);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", evaluation
        ));
    }

    @GetMapping("/{id}/status-history")
    public ResponseEntity<Map<String, Object>> getStatusHistory(
            @PathVariable Long id,
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        List<InterviewStatusHistoryResponse> history = interviewService.getStatusHistory(id, principal);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", history
        ));
    }

    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> getSummaryMetrics(
            @AuthenticationPrincipal InterviewPrincipal principal
    ) {
        InterviewSummaryResponse summary = interviewService.getSummaryMetrics(principal);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", summary
        ));
    }
}
