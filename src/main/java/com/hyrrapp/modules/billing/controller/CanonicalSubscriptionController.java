package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.dto.ConfirmPlanChangeRequest;
import com.hyrrapp.modules.billing.dto.PlanChangeResultDto;
import com.hyrrapp.modules.billing.dto.SubscriptionChangePlanApiRequest;
import com.hyrrapp.modules.billing.entity.PlanChangeTiming;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.lifecycle.*;
import com.hyrrapp.modules.billing.metering.UsageAggregationService;
import com.hyrrapp.modules.billing.metering.dto.AccountUsageSummaryDto;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.SubscriptionPlanChangeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Canonical Subscription Controller implementing Module 28 Section 16 specification:
 * - GET  /api/v1/subscriptions/current
 * - GET  /api/v1/subscriptions/history
 * - POST /api/v1/subscriptions/upgrade
 * - POST /api/v1/subscriptions/downgrade
 * - POST /api/v1/subscriptions/cancel
 * - GET  /api/v1/subscriptions/usage
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/subscriptions")
@RequiredArgsConstructor
public class CanonicalSubscriptionController {

    private final SubscriptionLifecycleManager lifecycleManager;
    private final SubscriptionPlanChangeService planChangeService;
    private final UsageAggregationService usageAggregationService;
    private final SubscriptionRepository subscriptionRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.service.SuperAdminBillingService superAdminBillingService;

    @GetMapping("/plans")
    public ResponseEntity<ApiResponse<List<com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity>>> getAvailablePlans(
            @RequestParam(required = false) String audience,
            @RequestParam(required = false, defaultValue = "true") boolean activeOnly) {
        log.debug("Canonical subscription plan query. Audience: {}, activeOnly: {}", audience, activeOnly);
        List<com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity> all = (superAdminBillingService != null)
                ? superAdminBillingService.getAllPlans()
                : List.of();
        if (activeOnly) {
            all = all.stream()
                    .filter(p -> p.getStatus() == com.hyrrapp.modules.billing.entity.PlanStatus.ACTIVE)
                    .toList();
        }
        return ResponseEntity.ok(ApiResponse.success("Available subscription plans retrieved successfully", all));
    }

    @GetMapping("/current")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CustomerLifecycleSummaryDto>> getCurrentSubscription(
            @RequestParam(value = "companyId", required = false) Long companyId,
            Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isCompany = companyId != null;
        if (isCompany) {
            billingOwnershipGuard.assertCompanyAccess(auth, companyId);
        }
        Long targetId = isCompany ? companyId : actor.getId();
        CustomerLifecycleSummaryDto summary = lifecycleManager.getCustomerLifecycleSummary(targetId, isCompany);
        return ResponseEntity.ok(ApiResponse.success("Current subscription retrieved successfully", summary));
    }

    @GetMapping("/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<SubscriptionLifecycleEventDto>>> getSubscriptionHistory(
            @RequestParam(value = "companyId", required = false) Long companyId,
            Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isCompany = companyId != null;
        if (isCompany) {
            billingOwnershipGuard.assertCompanyAccess(auth, companyId);
        }
        Long targetId = isCompany ? companyId : actor.getId();
        List<SubscriptionLifecycleEventDto> history = lifecycleManager.getCustomerLifecycleHistory(targetId, isCompany);
        return ResponseEntity.ok(ApiResponse.success("Subscription history retrieved successfully", history));
    }

    @PostMapping("/upgrade")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PlanChangeResultDto>> upgradeSubscription(
            @Valid @RequestBody SubscriptionChangePlanApiRequest request,
            Authentication auth) {
        SubscriptionEntity targetSub = resolveTargetSubscription(request, auth);
        billingOwnershipGuard.verifySubscriptionAccess(auth, targetSub);

        ConfirmPlanChangeRequest confirmReq = ConfirmPlanChangeRequest.builder()
                .targetPlanId(request.getTargetPlanId())
                .targetPlanVersionId(request.getTargetPlanVersionId())
                .timing(request.getTiming() != null ? request.getTiming() : PlanChangeTiming.IMMEDIATE)
                .providerPaymentId(request.getProviderPaymentId())
                .providerOrderId(request.getProviderOrderId())
                .providerSignature(request.getProviderSignature())
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        PlanChangeResultDto result = planChangeService.confirmPlanChange(targetSub.getId(), confirmReq, auth);
        return ResponseEntity.ok(ApiResponse.success(
                result.getMessage() != null ? result.getMessage() : "Subscription upgraded successfully",
                result
        ));
    }

    @PostMapping("/downgrade")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PlanChangeResultDto>> downgradeSubscription(
            @Valid @RequestBody SubscriptionChangePlanApiRequest request,
            Authentication auth) {
        SubscriptionEntity targetSub = resolveTargetSubscription(request, auth);
        billingOwnershipGuard.verifySubscriptionAccess(auth, targetSub);

        ConfirmPlanChangeRequest confirmReq = ConfirmPlanChangeRequest.builder()
                .targetPlanId(request.getTargetPlanId())
                .targetPlanVersionId(request.getTargetPlanVersionId())
                .timing(request.getTiming() != null ? request.getTiming() : PlanChangeTiming.SCHEDULED_AT_RENEWAL)
                .providerPaymentId(request.getProviderPaymentId())
                .providerOrderId(request.getProviderOrderId())
                .providerSignature(request.getProviderSignature())
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        PlanChangeResultDto result = planChangeService.confirmPlanChange(targetSub.getId(), confirmReq, auth);
        return ResponseEntity.ok(ApiResponse.success(
                result.getMessage() != null ? result.getMessage() : "Subscription downgraded successfully",
                result
        ));
    }

    @PostMapping("/cancel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CancellationResponseDto>> cancelSubscription(
            @RequestParam(value = "companyId", required = false) Long queryCompanyId,
            @RequestBody(required = false) CancellationRequestDto request,
            Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        Long companyId = queryCompanyId != null ? queryCompanyId : (request != null ? request.getCompanyId() : null);
        boolean isCompany = companyId != null;
        if (isCompany) {
            billingOwnershipGuard.assertCompanyAccess(auth, companyId);
        }
        Long targetId = isCompany ? companyId : actor.getId();
        CancellationRequestDto req = request != null ? request : new CancellationRequestDto(false, "Customer cancellation", null, companyId);
        CancellationResponseDto response = lifecycleManager.requestCustomerCancellation(targetId, isCompany, req, actor.getEmail());
        return ResponseEntity.ok(ApiResponse.success(response.getMessage(), response));
    }

    @GetMapping("/usage")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AccountUsageSummaryDto>> getSubscriptionUsage(
            @RequestParam(value = "billingAccountId", required = false) Long billingAccountId,
            @RequestParam(value = "companyId", required = false) Long companyId,
            Authentication auth) {
        AccountUsageSummaryDto summary = usageAggregationService.getTenantUsageSummary(billingAccountId, companyId, auth);
        return ResponseEntity.ok(ApiResponse.success("Subscription usage summary retrieved successfully", summary));
    }

    private SubscriptionEntity resolveTargetSubscription(SubscriptionChangePlanApiRequest request, Authentication auth) {
        if (request.getSubscriptionId() != null) {
            return subscriptionRepository.findById(request.getSubscriptionId())
                    .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + request.getSubscriptionId()));
        }
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        if (request.getCompanyId() != null) {
            billingOwnershipGuard.assertCompanyAccess(auth, request.getCompanyId());
            return subscriptionRepository.findByCompanyIdAndStatus(request.getCompanyId(), SubscriptionStatus.ACTIVE)
                    .orElseThrow(() -> new ResourceNotFoundException("No active subscription found for company: " + request.getCompanyId()));
        }
        return subscriptionRepository.findByUserIdAndStatus(actor.getId(), SubscriptionStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("No active subscription found for user: " + actor.getId()));
    }
}
