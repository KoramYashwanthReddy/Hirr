package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.lifecycle.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.permission.BillingPermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/billing/subscriptions/lifecycle")
@RequiredArgsConstructor
public class SubscriptionLifecycleCustomerController {

    private final SubscriptionLifecycleManager lifecycleManager;
    private final BillingOwnershipGuard billingOwnershipGuard;

    @GetMapping("/current")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CustomerLifecycleSummaryDto>> getCurrentLifecycle(
            @RequestParam(value = "companyId", required = false) Long companyId,
            Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isCompany = companyId != null;
        if (isCompany) {
            billingOwnershipGuard.assertCompanyBillingPermission(auth, companyId, BillingPermission.BILLING_SUBSCRIPTION_VIEW);
        }
        Long targetId = isCompany ? companyId : actor.getId();
        CustomerLifecycleSummaryDto summary = lifecycleManager.getCustomerLifecycleSummary(targetId, isCompany);
        return ResponseEntity.ok(ApiResponse.success("Subscription lifecycle summary retrieved", summary));
    }

    @GetMapping("/cancel/preview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CancellationPreviewDto>> previewCancellation(
            @RequestParam(value = "companyId", required = false) Long companyId,
            Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isCompany = companyId != null;
        if (isCompany) {
            billingOwnershipGuard.assertCompanyBillingPermission(auth, companyId, BillingPermission.BILLING_SUBSCRIPTION_CANCEL);
        }
        Long targetId = isCompany ? companyId : actor.getId();
        CancellationPreviewDto preview = lifecycleManager.previewCustomerCancellation(targetId, isCompany);
        return ResponseEntity.ok(ApiResponse.success("Cancellation preview retrieved", preview));
    }

    @PostMapping("/cancel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CancellationResponseDto>> cancelSubscription(
            @RequestParam(value = "companyId", required = false) Long queryCompanyId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader,
            @Valid @RequestBody(required = false) CancellationRequestDto request,
            Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        Long companyId = resolveCompanyId(queryCompanyId, request);
        boolean isCompany = companyId != null;
        if (isCompany) {
            billingOwnershipGuard.assertCompanyBillingPermission(auth, companyId, BillingPermission.BILLING_SUBSCRIPTION_CANCEL);
        }
        Long targetId = isCompany ? companyId : actor.getId();
        CancellationRequestDto req = request != null ? request : new CancellationRequestDto(false, "Customer cancellation", null, companyId);
        req.setCompanyId(companyId);
        String key = idempotencyKeyHeader != null && !idempotencyKeyHeader.isBlank() ? idempotencyKeyHeader.trim() : req.getIdempotencyKey();
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Idempotency-Key is required for subscription cancellation");
        }
        req.setIdempotencyKey(key);
        CancellationResponseDto response = lifecycleManager.requestCustomerCancellation(targetId, isCompany, req, actor.getEmail());
        return ResponseEntity.ok(ApiResponse.success(response.getMessage(), response));
    }

    @PostMapping("/cancel/confirm")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CancellationResponseDto>> confirmCancellation(
            @RequestParam(value = "companyId", required = false) Long queryCompanyId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader,
            @Valid @RequestBody(required = false) CancellationRequestDto request,
            Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        Long companyId = resolveCompanyId(queryCompanyId, request);
        boolean isCompany = companyId != null;
        if (isCompany) {
            billingOwnershipGuard.assertCompanyBillingPermission(auth, companyId, BillingPermission.BILLING_SUBSCRIPTION_CANCEL);
        }
        Long targetId = isCompany ? companyId : actor.getId();
        CancellationRequestDto req = request != null ? request : new CancellationRequestDto(false, "Customer confirmed cancellation", null, companyId);
        req.setCompanyId(companyId);
        String key = idempotencyKeyHeader != null && !idempotencyKeyHeader.isBlank() ? idempotencyKeyHeader.trim() : req.getIdempotencyKey();
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Idempotency-Key is required for subscription cancellation");
        }
        req.setIdempotencyKey(key);
        CancellationResponseDto response = lifecycleManager.requestCustomerCancellation(targetId, isCompany, req, actor.getEmail());
        return ResponseEntity.ok(ApiResponse.success(response.getMessage(), response));
    }

    @PostMapping("/cancel/reverse")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CancellationReversalResponseDto>> reverseCancellation(
            @RequestParam(value = "companyId", required = false) Long companyId,
            Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isCompany = companyId != null;
        if (isCompany) {
            billingOwnershipGuard.assertCompanyBillingPermission(auth, companyId, BillingPermission.BILLING_SUBSCRIPTION_CANCEL);
        }
        Long targetId = isCompany ? companyId : actor.getId();
        CancellationReversalResponseDto response = lifecycleManager.reverseCustomerCancellation(targetId, isCompany, actor.getEmail());
        return ResponseEntity.ok(ApiResponse.success(response.getMessage(), response));
    }

    @PostMapping("/resume")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CancellationReversalResponseDto>> resumeSubscription(
            @RequestParam(value = "companyId", required = false) Long companyId,
            Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isCompany = companyId != null;
        if (isCompany) {
            billingOwnershipGuard.assertCompanyBillingPermission(auth, companyId, BillingPermission.BILLING_SUBSCRIPTION_CANCEL);
        }
        Long targetId = isCompany ? companyId : actor.getId();
        CancellationReversalResponseDto response = lifecycleManager.resumeCustomerSubscription(targetId, isCompany, actor.getEmail());
        return ResponseEntity.ok(ApiResponse.success(response.getMessage(), response));
    }

    @GetMapping("/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<SubscriptionLifecycleEventDto>>> getLifecycleHistory(
            @RequestParam(value = "companyId", required = false) Long companyId,
            Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isCompany = companyId != null;
        if (isCompany) {
            billingOwnershipGuard.assertCompanyBillingPermission(auth, companyId, BillingPermission.BILLING_SUBSCRIPTION_VIEW);
        }
        Long targetId = isCompany ? companyId : actor.getId();
        List<SubscriptionLifecycleEventDto> history = lifecycleManager.getCustomerLifecycleHistory(targetId, isCompany);
        return ResponseEntity.ok(ApiResponse.success("Subscription lifecycle history retrieved", history));
    }

    private Long resolveCompanyId(Long queryCompanyId, CancellationRequestDto request) {
        Long requestCompanyId = request != null ? request.getCompanyId() : null;
        if (queryCompanyId != null && requestCompanyId != null && !queryCompanyId.equals(requestCompanyId)) {
            throw new IllegalArgumentException("companyId must match in the query parameter and request body");
        }
        return queryCompanyId != null ? queryCompanyId : requestCompanyId;
    }
}
