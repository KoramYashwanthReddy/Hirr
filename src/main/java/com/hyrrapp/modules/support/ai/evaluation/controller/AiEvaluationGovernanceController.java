package com.hyrrapp.modules.support.ai.evaluation.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.ai.evaluation.dto.*;
import com.hyrrapp.modules.support.ai.evaluation.service.AiConfidencePolicyService;
import com.hyrrapp.modules.support.ai.evaluation.service.AiEvaluationService;
import com.hyrrapp.modules.support.ai.evaluation.service.AiFallbackOrchestrationService;
import com.hyrrapp.modules.support.ai.evaluation.service.AiGovernanceIntegrationService;
import com.hyrrapp.modules.support.ai.evaluation.service.AiHumanReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AiEvaluationGovernanceController {

    private final AiEvaluationService evaluationService;
    private final AiConfidencePolicyService policyService;
    private final AiHumanReviewService reviewService;
    private final AiFallbackOrchestrationService fallbackService;
    private final AiGovernanceIntegrationService integrationService;

    // =========================================================================
    // 1. AI Evaluation Endpoints
    // =========================================================================
    @PostMapping("/support/ai/evaluations")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteAiEvaluation()")
    public ResponseEntity<AiEvaluationResponse> evaluateAiOutput(
            @Valid @RequestBody EvaluateAiOutputRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AiEvaluationResponse response = evaluationService.evaluateAiOutput(request, principal);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/support/ai/evaluations/{evaluationId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewAiEvaluations()")
    public ResponseEntity<AiEvaluationResponse> getEvaluation(
            @PathVariable String evaluationId) {
        AiEvaluationResponse response = evaluationService.getEvaluation(evaluationId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/support/ai/evaluations")
    @PreAuthorize("@supportSecurityEvaluator.canViewAiEvaluations()")
    public ResponseEntity<List<AiEvaluationResponse>> getEvaluations(
            @RequestParam(required = false) String ticketReference,
            @RequestParam(required = false, defaultValue = "20") int limit) {
        List<AiEvaluationResponse> list;
        if (ticketReference != null && !ticketReference.isBlank()) {
            list = evaluationService.getEvaluationsForTicket(ticketReference);
        } else {
            list = evaluationService.getRecentEvaluations(limit);
        }
        return ResponseEntity.ok(list);
    }

    @GetMapping("/support/ai/evaluations/metrics")
    @PreAuthorize("@supportSecurityEvaluator.canViewAiEvaluations()")
    public ResponseEntity<AiGovernanceMetricsDto> getGovernanceMetrics() {
        AiGovernanceMetricsDto metrics = integrationService.getGovernanceMetrics();
        return ResponseEntity.ok(metrics);
    }

    // =========================================================================
    // 2. AI Confidence Policy Endpoints
    // =========================================================================
    @GetMapping("/admin/support/ai/policies")
    @PreAuthorize("@supportSecurityEvaluator.canViewAiEvaluationPolicies()")
    public ResponseEntity<List<AiEvaluationPolicyDto>> getAllPolicies(
            @RequestParam(required = false) String operationType) {
        List<AiEvaluationPolicyDto> policies;
        if (operationType != null && !operationType.isBlank()) {
            policies = policyService.getPoliciesByOperation(operationType);
        } else {
            policies = policyService.getAllPolicies();
        }
        return ResponseEntity.ok(policies);
    }

    @PostMapping("/admin/support/ai/policies")
    @PreAuthorize("@supportSecurityEvaluator.canManageAiEvaluationPolicies()")
    public ResponseEntity<AiEvaluationPolicyDto> createPolicy(
            @Valid @RequestBody CreateEvaluationPolicyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AiEvaluationPolicyDto created = policyService.createPolicy(request, principal);
        return ResponseEntity.ok(created);
    }

    @GetMapping("/admin/support/ai/policies/{policyId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewAiEvaluationPolicies()")
    public ResponseEntity<AiEvaluationPolicyDto> getPolicy(
            @PathVariable String policyId) {
        AiEvaluationPolicyDto policy = policyService.getPolicy(policyId);
        return ResponseEntity.ok(policy);
    }

    @PutMapping("/admin/support/ai/policies/{policyId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageAiEvaluationPolicies()")
    public ResponseEntity<AiEvaluationPolicyDto> updatePolicy(
            @PathVariable String policyId,
            @RequestBody UpdateEvaluationPolicyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AiEvaluationPolicyDto updated = policyService.updatePolicy(policyId, request, principal);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/admin/support/ai/policies/{policyId}/submit")
    @PreAuthorize("@supportSecurityEvaluator.canManageAiEvaluationPolicies()")
    public ResponseEntity<AiEvaluationPolicyDto> submitPolicy(
            @PathVariable String policyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        AiEvaluationPolicyDto submitted = policyService.submitForApproval(policyId, principal);
        return ResponseEntity.ok(submitted);
    }

    @PostMapping("/admin/support/ai/policies/{policyId}/approve")
    @PreAuthorize("@supportSecurityEvaluator.canManageAiEvaluationPolicies()")
    public ResponseEntity<AiEvaluationPolicyDto> approvePolicy(
            @PathVariable String policyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        AiEvaluationPolicyDto approved = policyService.approvePolicy(policyId, principal);
        return ResponseEntity.ok(approved);
    }

    @PostMapping("/admin/support/ai/policies/{policyId}/activate")
    @PreAuthorize("@supportSecurityEvaluator.canManageAiEvaluationPolicies()")
    public ResponseEntity<AiEvaluationPolicyDto> activatePolicy(
            @PathVariable String policyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        AiEvaluationPolicyDto activated = policyService.activatePolicy(policyId, principal);
        return ResponseEntity.ok(activated);
    }

    @PostMapping("/admin/support/ai/policies/{policyId}/retire")
    @PreAuthorize("@supportSecurityEvaluator.canManageAiEvaluationPolicies()")
    public ResponseEntity<AiEvaluationPolicyDto> retirePolicy(
            @PathVariable String policyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        AiEvaluationPolicyDto retired = policyService.retirePolicy(policyId, principal);
        return ResponseEntity.ok(retired);
    }

    // =========================================================================
    // 3. Human Review Endpoints
    // =========================================================================
    @GetMapping("/support/ai/reviews")
    @PreAuthorize("@supportSecurityEvaluator.canViewAiReviews()")
    public ResponseEntity<List<AiReviewRequestDto>> getReviewQueue(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String operationType) {
        List<AiReviewRequestDto> queue = reviewService.getReviewQueue(status, operationType);
        return ResponseEntity.ok(queue);
    }

    @GetMapping("/support/ai/reviews/{reviewId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewAiReviews()")
    public ResponseEntity<AiReviewRequestDto> getReview(
            @PathVariable String reviewId) {
        AiReviewRequestDto review = reviewService.getReview(reviewId);
        return ResponseEntity.ok(review);
    }

    @PostMapping("/support/ai/reviews/{reviewId}/assign")
    @PreAuthorize("@supportSecurityEvaluator.canDecideAiReviews()")
    public ResponseEntity<AiReviewRequestDto> assignReview(
            @PathVariable String reviewId,
            @Valid @RequestBody AssignReviewerRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AiReviewRequestDto assigned = reviewService.assignReviewer(reviewId, request, principal);
        return ResponseEntity.ok(assigned);
    }

    @PostMapping("/support/ai/reviews/{reviewId}/claim")
    @PreAuthorize("@supportSecurityEvaluator.canDecideAiReviews()")
    public ResponseEntity<AiReviewRequestDto> claimReview(
            @PathVariable String reviewId,
            @AuthenticationPrincipal UserPrincipal principal) {
        AiReviewRequestDto claimed = reviewService.claimReview(reviewId, principal);
        return ResponseEntity.ok(claimed);
    }

    @PostMapping("/support/ai/reviews/{reviewId}/decision")
    @PreAuthorize("@supportSecurityEvaluator.canDecideAiReviews()")
    public ResponseEntity<AiReviewDecisionDto> submitDecision(
            @PathVariable String reviewId,
            @Valid @RequestBody SubmitReviewDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AiReviewDecisionDto decision = reviewService.submitDecision(reviewId, request, principal);
        return ResponseEntity.ok(decision);
    }

    @GetMapping("/support/ai/reviews/{reviewId}/history")
    @PreAuthorize("@supportSecurityEvaluator.canViewAiReviews()")
    public ResponseEntity<List<AiReviewDecisionDto>> getReviewHistory(
            @PathVariable String reviewId) {
        List<AiReviewDecisionDto> history = reviewService.getReviewHistory(reviewId);
        return ResponseEntity.ok(history);
    }

    // =========================================================================
    // 4. Fallback Policy Endpoints
    // =========================================================================
    @GetMapping("/admin/support/ai/fallback-policies")
    @PreAuthorize("@supportSecurityEvaluator.canViewAiFallbackPolicies()")
    public ResponseEntity<List<AiFallbackPolicyDto>> getFallbackPolicies() {
        List<AiFallbackPolicyDto> fallbacks = fallbackService.getAllFallbackPolicies();
        return ResponseEntity.ok(fallbacks);
    }

    @PutMapping("/admin/support/ai/fallback-policies/{policyId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageAiFallbackPolicies()")
    public ResponseEntity<AiFallbackPolicyDto> updateFallbackPolicy(
            @PathVariable String policyId,
            @RequestParam String fallbackStrategy) {
        AiFallbackPolicyDto updated = fallbackService.updateFallbackPolicy(policyId, fallbackStrategy);
        return ResponseEntity.ok(updated);
    }
}
