package com.hyrrapp.billing.controller;

import com.hyrrapp.billing.dto.EntitlementResponse;
import com.hyrrapp.billing.dto.SubscriptionResponseDto;
import com.hyrrapp.billing.service.BillingService;
import com.hyrrapp.common.api.ApiResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@Profile("billing-compatibility")
@ConditionalOnProperty(
        prefix = "hyrrapp.billing.compatibility-api",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = false
)
@RequestMapping("/internal/billing")
@RequiredArgsConstructor
public class InternalBillingController {

    private final BillingService billingService;

    @GetMapping("/entitlements/{companyId}")
    public ResponseEntity<ApiResponse<EntitlementResponse>> getCompanyEntitlements(
            @PathVariable("companyId") Long companyId) {
        EntitlementResponse entitlements = billingService.getEntitlements(companyId);
        return ResponseEntity.ok(ApiResponse.success("Entitlements resolved successfully", entitlements));
    }

    @GetMapping("/subscriptions/{companyId}/status")
    public ResponseEntity<ApiResponse<SubscriptionResponseDto>> getSubscriptionStatus(
            @PathVariable("companyId") Long companyId) {
        return billingService.getSubscriptionSummary(companyId)
                .map(sub -> ResponseEntity.ok(ApiResponse.success("Subscription status resolved", sub)))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/subscriptions/expire-due")
    public ResponseEntity<ApiResponse<Map<String, Object>>> sweepExpiredSubscriptions() {
        int expiredCount = billingService.expireDueSubscriptions();
        return ResponseEntity.ok(ApiResponse.success("Expiration sweep executed successfully", Map.of(
                "expiredSubscriptionsCount", expiredCount
        )));
    }
}
