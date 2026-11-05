package com.hyrrapp.modules.evaluation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.enforcement.annotation.RequireRecruitmentEntitlement;
import com.hyrrapp.modules.evaluation.dto.*;
import com.hyrrapp.modules.evaluation.service.InterviewEvaluationEngine;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/interviews/{interviewId}/evaluations")
@RequireRecruitmentEntitlement("INTERVIEW_EVALUATION_SCORECARDS")
@RequiredArgsConstructor
@Slf4j
public class InterviewEvaluationController {

    private final InterviewEvaluationEngine evaluationEngine;
    private final UserRepository userRepository;

    @GetMapping("/scorecard")
    public ResponseEntity<ApiResponse<ScorecardResponse>> getScorecard(
            @PathVariable Long interviewId,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long userId = getUserId(principal);
        ScorecardResponse response = evaluationEngine.getScorecardForInterview(interviewId, userId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/my")
    public ResponseEntity<ApiResponse<StructuredEvaluationResponse>> getMyEvaluation(
            @PathVariable Long interviewId,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long userId = getUserId(principal);
        StructuredEvaluationResponse response = evaluationEngine.getMyEvaluation(interviewId, userId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/draft")
    public ResponseEntity<ApiResponse<StructuredEvaluationResponse>> saveDraft(
            @PathVariable Long interviewId,
            @Valid @RequestBody EvaluationDraftRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long userId = getUserId(principal);
        StructuredEvaluationResponse response = evaluationEngine.saveDraft(interviewId, request, userId);
        return ResponseEntity.ok(ApiResponse.success("Draft saved successfully", response));
    }

    @PostMapping("/submit")
    public ResponseEntity<ApiResponse<StructuredEvaluationResponse>> submitEvaluation(
            @PathVariable Long interviewId,
            @Valid @RequestBody EvaluationSubmitRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long userId = getUserId(principal);
        StructuredEvaluationResponse response = evaluationEngine.submitEvaluation(interviewId, request, userId);
        return ResponseEntity.ok(ApiResponse.success("Interview evaluation submitted successfully", response));
    }

    @PostMapping("/{interviewerId}/reopen")
    public ResponseEntity<ApiResponse<StructuredEvaluationResponse>> reopenEvaluation(
            @PathVariable Long interviewId,
            @PathVariable Long interviewerId,
            @Valid @RequestBody EvaluationReopenRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long userId = getUserId(principal);
        StructuredEvaluationResponse response = evaluationEngine.reopenEvaluation(interviewId, interviewerId, request, userId);
        return ResponseEntity.ok(ApiResponse.success("Evaluation reopened for correction", response));
    }

    @GetMapping("/completeness")
    public ResponseEntity<ApiResponse<EvaluationCompletenessResponse>> getCompleteness(
            @PathVariable Long interviewId,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long userId = getUserId(principal);
        EvaluationCompletenessResponse response = evaluationEngine.getEvaluationCompleteness(interviewId, userId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<EvaluationSummaryContract>> getSummary(
            @PathVariable Long interviewId,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long userId = getUserId(principal);
        EvaluationSummaryContract response = evaluationEngine.getEvaluationSummaryForHiringDecision(interviewId, userId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<StructuredEvaluationResponse>>> listEvaluations(
            @PathVariable Long interviewId,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long userId = getUserId(principal);
        List<StructuredEvaluationResponse> responses = evaluationEngine.getEvaluationsForInterview(interviewId, userId);
        return ResponseEntity.ok(ApiResponse.success(responses));
    }

    private Long getUserId(UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        return userRepository.findByEmail(principal.getUsername())
                .map(User::getId)
                .orElseThrow(() -> new UnauthorizedException("User not found"));
    }
}
