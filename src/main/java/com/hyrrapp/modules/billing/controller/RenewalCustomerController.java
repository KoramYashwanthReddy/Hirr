package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.BillingAccountType;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.renewal.CustomerRenewalSummaryDto;
import com.hyrrapp.modules.billing.renewal.SubscriptionRenewalService;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

@Slf4j
@RestController
@RequestMapping("/api/v1/billing/renewals")
@RequiredArgsConstructor
public class RenewalCustomerController {

    private final SubscriptionRenewalService renewalService;
    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;

    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CustomerRenewalSummaryDto>> getRenewalSummary(Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        Optional<BillingAccountEntity> accountOpt = billingAccountRepository.findByUserIdAndAccountType(actor.getId(), BillingAccountType.INDIVIDUAL);

        if (accountOpt.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.success("No active billing account",
                    CustomerRenewalSummaryDto.builder()
                            .autoRenew(false)
                            .paymentRequired(false)
                            .inGracePeriod(false)
                            .build()
            ));
        }

        CustomerRenewalSummaryDto summary = renewalService.getCustomerRenewalSummary(accountOpt.get().getId());
        return ResponseEntity.ok(ApiResponse.success("Renewal summary retrieved successfully", summary));
    }

    @PostMapping("/auto-renew/toggle")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> toggleAutoRenew(
            @RequestParam("enabled") boolean enabled,
            Authentication auth
    ) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        Optional<BillingAccountEntity> accountOpt = billingAccountRepository.findByUserIdAndAccountType(actor.getId(), BillingAccountType.INDIVIDUAL);

        if (accountOpt.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("No active billing account found"));
        }

        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findActiveByBillingAccountId(accountOpt.get().getId());
        if (subOpt.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("No active subscription found"));
        }

        SubscriptionEntity sub = subOpt.get();
        sub.setAutoRenew(enabled);
        subscriptionRepository.save(sub);

        log.info("User {} set autoRenew={} for subscription {}", actor.getEmail(), enabled, sub.getId());
        return ResponseEntity.ok(ApiResponse.success("Auto-renewal setting updated",
                Map.of("subscriptionId", sub.getId(), "autoRenew", enabled)));
    }
}
