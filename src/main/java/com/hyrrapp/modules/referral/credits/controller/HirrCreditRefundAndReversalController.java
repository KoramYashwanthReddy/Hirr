package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.CreditRefundRequestStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditReversalReasonType;
import com.hyrrapp.modules.referral.credits.service.HirrCreditRefundAndReversalPolicyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * REST API Controller for Hirr Credits refunds, cancellation adjustments,
 * spent-credit award reversals, and policy administration (Module 71).
 */
@RestController
@RequestMapping("/api/v1/credit-refunds")
@RequiredArgsConstructor
public class HirrCreditRefundAndReversalController {

    private final HirrCreditRefundAndReversalPolicyService refundService;

    // =========================================================================
    // 1. POLICY ADMINISTRATION
    // =========================================================================

    @PostMapping("/policies")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<CreditRefundPolicyDto> createOrUpdatePolicy(
            @Valid @RequestBody CreateCreditRefundPolicyRequest request,
            Authentication authentication
    ) {
        CreditRefundPolicyDto policy = refundService.createOrUpdateRefundPolicy(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(policy);
    }

    @GetMapping("/policies")
    public ResponseEntity<List<CreditRefundPolicyDto>> listActivePolicies(
            Authentication authentication
    ) {
        List<CreditRefundPolicyDto> policies = refundService.listActiveRefundPolicies(authentication);
        return ResponseEntity.ok(policies);
    }

    // =========================================================================
    // 2. ELIGIBILITY EVALUATION (READ-ONLY)
    // =========================================================================

    @PostMapping("/evaluate-eligibility")
    public ResponseEntity<CreditRefundEligibilityDecisionDto> evaluateEligibility(
            @Valid @RequestBody EvaluateCreditRefundEligibilityRequest request,
            Authentication authentication
    ) {
        CreditRefundEligibilityDecisionDto decision = refundService.evaluateRefundOrReversalEligibility(request, authentication);
        return ResponseEntity.ok(decision);
    }

    // =========================================================================
    // 3. SUBMISSION & EXECUTION
    // =========================================================================

    @PostMapping("/requests")
    public ResponseEntity<CreditRefundRequestResultDto> submitRefundOrReversal(
            @Valid @RequestBody SubmitCreditRefundOrReversalRequest request,
            Authentication authentication
    ) {
        CreditRefundRequestResultDto result = refundService.submitRefundOrReversalRequest(request, authentication);
        HttpStatus status = result.getRequestStatus() == CreditRefundRequestStatus.COMPLETED
                || result.getRequestStatus() == CreditRefundRequestStatus.PARTIALLY_COMPLETED
                ? HttpStatus.OK
                : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status).body(result);
    }

    @PostMapping("/requests/{requestReference}/review")
    public ResponseEntity<CreditRefundRequestResultDto> reviewRequest(
            @PathVariable String requestReference,
            @Valid @RequestBody ApproveOrRejectCreditRefundRequest request,
            Authentication authentication
    ) {
        CreditRefundRequestResultDto result = refundService.reviewRefundOrReversalRequest(requestReference, request, authentication);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/requests/{requestReference}/retry")
    public ResponseEntity<CreditRefundRequestResultDto> retryInterruptedRequest(
            @PathVariable String requestReference,
            @RequestParam(required = false) String idempotencyKey,
            Authentication authentication
    ) {
        CreditRefundRequestResultDto result = refundService.retryInterruptedRefundRequest(requestReference, idempotencyKey, authentication);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/cancellations/{operationReference}")
    public ResponseEntity<CreditRefundRequestResultDto> processCancellationAdjustment(
            @PathVariable String operationReference,
            @RequestParam(required = false) BigDecimal requestedRefundAmount,
            @RequestParam(required = false) CreditReversalReasonType reasonType,
            @RequestParam(required = false) String reasonNotes,
            @RequestHeader(name = "X-Idempotency-Key", required = true) String idempotencyKey,
            Authentication authentication
    ) {
        CreditRefundRequestResultDto result = refundService.processRedemptionCancellationAdjustment(
                operationReference,
                requestedRefundAmount,
                reasonType,
                reasonNotes,
                idempotencyKey,
                authentication
        );
        return ResponseEntity.ok(result);
    }

    // =========================================================================
    // 4. QUERIES
    // =========================================================================

    @GetMapping("/requests/{requestReference}")
    public ResponseEntity<CreditRefundRequestResultDto> getRequest(
            @PathVariable String requestReference,
            Authentication authentication
    ) {
        CreditRefundRequestResultDto result = refundService.getRefundRequestByReference(requestReference, authentication);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/requests")
    public ResponseEntity<Page<CreditRefundRequestResultDto>> listRequests(
            @RequestParam(required = false) Long accountPositionId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long ownerUserId,
            @RequestParam(required = false) CreditRefundRequestStatus status,
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication
    ) {
        Page<CreditRefundRequestResultDto> page = refundService.listRefundRequests(
                accountPositionId,
                companyId,
                ownerUserId,
                status,
                pageable,
                authentication
        );
        return ResponseEntity.ok(page);
    }
}

