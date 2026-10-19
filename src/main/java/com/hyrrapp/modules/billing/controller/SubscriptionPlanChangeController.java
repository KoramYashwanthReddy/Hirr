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

import java.math.BigDecimal;
import java.util.ArrayList;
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

        List<EligiblePlanDto> dtos = availablePlans.stream().map(p -> {
            boolean isCurrent = p.getId().equals(subscription.getPlanId());
            BigDecimal diff = p.getPrice().subtract(currentPrice);
            PlanChangeType changeType;
            if (isCurrent) {
                changeType = PlanChangeType.SAME_TIER_CROSSGRADE;
            } else if (diff.compareTo(BigDecimal.ZERO) > 0) {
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

            return EligiblePlanDto.builder()
                    .planId(p.getId())
                    .planVersionId(p.getActiveVersionId())
                    .name(p.getName())
                    .code(p.getCode())
                    .description(p.getDescription())
                    .price(p.getPrice())
                    .currency(p.getCurrency())
                    .billingInterval(p.getBillingInterval())
                    .isCurrent(isCurrent)
                    .changeType(changeType)
                    .priceDifference(diff)
                    .maxSeats(subscription.getSubscriberType() == PlanAudience.COMPANY ? 50 : 1)
                    .features(features)
                    .recommended(p.getCode() != null && (p.getCode().contains("PRO") || p.getCode().contains("GROWTH")))
                    .build();
        }).toList();

        return ResponseEntity.ok(Map.of(
                "success", true,
                "subscriptionId", subscriptionId,
                "currentPlanId", subscription.getPlanId(),
                "eligiblePlans", dtos
        ));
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
