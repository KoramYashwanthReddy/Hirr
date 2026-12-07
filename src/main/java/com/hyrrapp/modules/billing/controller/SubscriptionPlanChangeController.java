package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.SubscriptionPlanChangeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Customer and tenant self-service controller for subscription plan upgrades, downgrades,
 * proration previews, and scheduled changes.
 *
 * All operations enforce server-side tenant isolation through BillingOwnershipGuard.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/billing/subscriptions/{subscriptionId}/plan-change")
@RequiredArgsConstructor
public class SubscriptionPlanChangeController {

    private final SubscriptionPlanChangeService planChangeService;

    @Autowired(required = false)
    private SubscriptionRepository subscriptionRepository;

    @Autowired(required = false)
    private SubscriptionPlanRepository planRepository;

    @Autowired(required = false)
    private BillingOwnershipGuard ownershipGuard;

    @Autowired(required = false)
    private com.hyrrapp.modules.billing.payment.PaymentProviderRegistry providerRegistry;

    @GetMapping("/eligible-plans")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> getEligiblePlans(
            @PathVariable Long subscriptionId,
            Authentication authentication) {
        if (subscriptionRepository == null || planRepository == null || ownershipGuard == null) {
            return ResponseEntity.ok(Map.of("success", true, "eligiblePlans", List.of()));
        }

        SubscriptionEntity subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + subscriptionId));
        ownershipGuard.verifySubscriptionAccess(subscription);

        List<SubscriptionPlanEntity> availablePlans = planRepository.findByAudienceAndStatus(
                subscription.getSubscriberType(), PlanStatus.ACTIVE
        );

        BigDecimal currentPrice = subscription.getCurrentPrice() != null ? subscription.getCurrentPrice() : BigDecimal.ZERO;
        boolean subscriptionInactive = subscription.getStatus() == SubscriptionStatus.CANCELED
                || subscription.getStatus() == SubscriptionStatus.EXPIRED
                || subscription.getStatus() == SubscriptionStatus.INCOMPLETE;

        List<EligiblePlanDto> dtos = availablePlans.stream().map(p -> {
            boolean isCurrent = !subscriptionInactive && p.getId().equals(subscription.getPlanId());
            BigDecimal diff = p.getPrice().subtract(currentPrice);
            PlanChangeType changeType;
            if (isCurrent) {
                changeType = PlanChangeType.SAME_TIER_CROSSGRADE;
            } else if (subscriptionInactive || diff.compareTo(BigDecimal.ZERO) > 0) {
                changeType = PlanChangeType.UPGRADE;
            } else {
                changeType = PlanChangeType.DOWNGRADE;
            }

            List<String> features = new ArrayList<>();
            if (p.getFeaturesJson() != null && !p.getFeaturesJson().isBlank()) {
                String json = p.getFeaturesJson().trim();
                if (json.startsWith("[") && json.endsWith("]")) {
                    String clean = json.substring(1, json.length() - 1);
                    for (String part : clean.split(",")) {
                        String f = part.trim().replace("\"", "");
                        if (!f.isEmpty()) features.add(f);
                    }
                } else {
                    features.add(json);
                }
            }

            Map<String, Object> featureLimits = new LinkedHashMap<>();
            if (p.getFeatureLimitsJson() != null && !p.getFeatureLimitsJson().isBlank()) {
                try {
                    featureLimits = new ObjectMapper().readValue(p.getFeatureLimitsJson(), new TypeReference<>() {});
                } catch (Exception ignored) {
                    // Fallback to empty map if malformed JSON
                }
            }
            String codeUpper = p.getCode() != null ? p.getCode().toUpperCase() : "";

            return EligiblePlanDto.builder()
                    .planId(p.getId())
                    .planVersionId(p.getActiveVersionId())
                    .name(p.getName())
                    .code(p.getCode())
                    .description(p.getDescription())
                    .price(p.getPrice())
                    .currency(p.getCurrency())
                    .billingInterval(p.getBillingInterval())
                    .trialPeriodDays(p.getTrialPeriodDays())
                    .isCurrent(isCurrent)
                    .changeType(changeType)
                    .priceDifference(diff)
                    .maxSeats(resolveMaxSeats(featureLimits))
                    .features(features)
                    .featureLimits(featureLimits)
                    .recommended(codeUpper.contains("PRO") || codeUpper.contains("GROWTH"))
                    .build();
        }).toList();

        return ResponseEntity.ok(Map.of(
                "success", true,
                "subscriptionId", subscriptionId,
                "currentPlanId", subscription.getPlanId(),
                "eligiblePlans", dtos
        ));
    }

    private Integer resolveMaxSeats(Map<String, Object> featureLimits) {
        if (featureLimits == null || featureLimits.isEmpty()) return null;
        for (Map.Entry<String, Object> entry : featureLimits.entrySet()) {
            if (entry.getKey() != null && entry.getKey().toLowerCase().contains("seat") && entry.getValue() instanceof Number num) {
                int v = num.intValue();
                return v == -1 ? -1 : (v > 0 ? v : null);
            }
        }
        return null;
    }

    @PostMapping("/preview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> previewPlanChange(
            @PathVariable Long subscriptionId,
            @Valid @RequestBody PlanChangePreviewRequest request,
            Authentication authentication) {
        PlanChangePreviewDto preview = planChangeService.previewPlanChange(subscriptionId, request, authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "preview", preview
        ));
    }

    @PostMapping("/payment-order")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<CheckoutOrderResponse> createPlanChangePaymentOrder(
            @PathVariable Long subscriptionId,
            @Valid @RequestBody PlanChangePreviewRequest request,
            Authentication authentication) {
        PlanChangePreviewDto preview = planChangeService.previewPlanChange(subscriptionId, request, authentication);
        if (!preview.isPaymentRequired() || preview.getNetAmountDue() == null || preview.getNetAmountDue().compareTo(BigDecimal.ZERO) <= 0) {
            return ResponseEntity.ok(CheckoutOrderResponse.builder()
                    .amount(BigDecimal.ZERO)
                    .discountAmount(BigDecimal.ZERO)
                    .finalAmount(BigDecimal.ZERO)
                    .currency(preview.getCurrency() != null ? preview.getCurrency() : "INR")
                    .planName(preview.getTargetPlanName())
                    .build());
        }
        if (providerRegistry == null) {
            throw new IllegalStateException("Payment provider registry is not available");
        }
        var adapter = providerRegistry.getDefaultAdapter();
        var orderRes = adapter.createPaymentOrder(com.hyrrapp.modules.billing.payment.PaymentOrderRequest.builder()
                .transactionNo("TX-PC-" + System.currentTimeMillis())
                .planId(preview.getTargetPlanId())
                .planName(preview.getTargetPlanName())
                .amount(preview.getNetAmountDue())
                .currency(preview.getCurrency())
                .description("Plan Upgrade: " + preview.getTargetPlanName())
                .build());
        return ResponseEntity.ok(CheckoutOrderResponse.builder()
                .provider(adapter.getProviderType())
                .providerOrderId(orderRes.getProviderOrderId())
                .checkoutKeyId(orderRes.getCheckoutKeyId())
                .amount(preview.getNetAmountDue())
                .discountAmount(BigDecimal.ZERO)
                .finalAmount(preview.getNetAmountDue())
                .currency(preview.getCurrency())
                .planName(preview.getTargetPlanName())
                .build());
    }

    @PostMapping("/confirm")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> confirmPlanChange(
            @PathVariable Long subscriptionId,
            @Valid @RequestBody ConfirmPlanChangeRequest request,
            Authentication authentication) {
        PlanChangeResultDto result = planChangeService.confirmPlanChange(subscriptionId, request, authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", result.getMessage() != null ? result.getMessage() : "Plan change executed successfully",
                "result", result
        ));
    }

    @GetMapping("/pending")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> getPendingPlanChange(
            @PathVariable Long subscriptionId,
            Authentication authentication) {
        PlanChangeResultDto pending = planChangeService.getPendingPlanChange(subscriptionId, authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "hasPendingChange", pending != null,
                "pendingChange", pending != null ? pending : Map.of()
        ));
    }

    @DeleteMapping("/pending")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> cancelPendingPlanChange(
            @PathVariable Long subscriptionId,
            Authentication authentication) {
        PlanChangeResultDto canceled = planChangeService.cancelPendingPlanChange(subscriptionId, authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Pending scheduled plan change canceled",
                "result", canceled != null ? canceled : Map.of()
        ));
    }

    @GetMapping("/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> listPlanChangeHistory(
            @PathVariable Long subscriptionId,
            Authentication authentication) {
        List<PlanChangeResultDto> history = planChangeService.listPlanChangeHistory(subscriptionId, authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "count", history.size(),
                "history", history
        ));
    }
}
