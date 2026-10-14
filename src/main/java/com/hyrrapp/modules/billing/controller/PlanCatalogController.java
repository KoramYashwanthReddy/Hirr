package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Universal Subscription Plan Catalog Controller
 * Provides active subscription plans across all user roles (Candidate/User, Company Owner, Recruiter, Admin, etc.)
 */
@RestController
@RequestMapping("/api/v1/plans")
@RequiredArgsConstructor
@Slf4j
public class PlanCatalogController {

    private final SuperAdminBillingService billingService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<SubscriptionPlanEntity>>> getAvailablePlans(
            @RequestParam(required = false) String audience,
            @RequestParam(required = false, defaultValue = "true") boolean activeOnly) {

        log.debug("Fetching available subscription plans. Audience filter: {}, activeOnly: {}", audience, activeOnly);
        List<SubscriptionPlanEntity> all = billingService.getAllPlans();

        if (activeOnly) {
            all = all.stream()
                    .filter(p -> p.getStatus() == PlanStatus.ACTIVE)
                    .toList();
        }

        if (audience != null && !audience.isBlank() && !"ALL".equalsIgnoreCase(audience)) {
            try {
                String cleanAudience = audience.trim().toUpperCase();
                if ("USER".equals(cleanAudience) || "CANDIDATE".equals(cleanAudience)) {
                    cleanAudience = "INDIVIDUAL_USER";
                }
                final PlanAudience targetAudience = PlanAudience.valueOf(cleanAudience);
                all = all.stream()
                        .filter(p -> p.getAudience() == targetAudience)
                        .toList();
            } catch (IllegalArgumentException e) {
                log.warn("Invalid plan audience filter requested: {}", audience);
            }
        }

        return ResponseEntity.ok(ApiResponse.success("Available plans retrieved successfully", all));
    }
}
