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
@RequestMapping({"/api/v1/plans", "/api/v1/billing/plans", "/api/plans", "/api/billing/plans"})
@RequiredArgsConstructor
@Slf4j
public class PlanCatalogController {

    private final SuperAdminBillingService billingService;
    private final com.hyrrapp.modules.billing.service.PlanCatalogService planCatalogService;
    private final com.hyrrapp.modules.billing.service.PricingEngineService pricingEngineService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<SubscriptionPlanEntity>>> getAvailablePlans(
            @RequestParam(required = false) String audience,
            @RequestParam(required = false, defaultValue = "true") boolean activeOnly) {

        log.debug("Fetching available subscription plans. Audience filter: {}, activeOnly: {}", audience, activeOnly);
        List<SubscriptionPlanEntity> all = billingService.getAllPlans();

        // Security Guard (SEC-45-01): Only platform administrators can view draft/inactive/archived plans
        if (!activeOnly) {
            org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            boolean isPlatformAdmin = auth != null && auth.isAuthenticated() && !"anonymousUser".equalsIgnoreCase(auth.getName())
                    && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().contains("ADMIN") || a.getAuthority().contains("SUPER_ADMIN"));
            if (!isPlatformAdmin) {
                log.warn("UNAUTHORIZED_PLAN_ACCESS_ATTEMPT: Non-admin attempted to query inactive plans. Enforcing activeOnly=true.");
                activeOnly = true;
            }
        }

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
                if ("ORGANIZATION".equals(cleanAudience) || "TEAMS".equals(cleanAudience) || "TEAM".equals(cleanAudience)) {
                    cleanAudience = "COMPANY";
                }
                final PlanAudience targetAudience = PlanAudience.valueOf(cleanAudience);
                List<SubscriptionPlanEntity> audienceFiltered = all.stream()
                        .filter(p -> p.getAudience() == targetAudience)
                        .toList();
                if (!audienceFiltered.isEmpty()) {
                    all = audienceFiltered;
                }
            } catch (IllegalArgumentException e) {
                log.warn("Invalid plan audience filter requested: {}", audience);
            }
        }

        all = all.stream()
                .sorted(java.util.Comparator.comparingInt(p -> p.getDisplayOrder() != null ? p.getDisplayOrder() : 99))
                .toList();

        return ResponseEntity.ok(ApiResponse.success("Available plans retrieved successfully", all));
    }

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<List<com.hyrrapp.modules.billing.dto.PlanDefinitionDto>>> getPublicVersionedCatalog(
            @RequestParam(required = false) String audience) {
        log.debug("Fetching public versioned plan catalog. Audience: {}", audience);
        return ResponseEntity.ok(ApiResponse.success("Published catalog retrieved successfully", planCatalogService.getPublicCatalog(audience)));
    }

    @GetMapping("/{code}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.PlanDefinitionDto>> getPlanByCode(@PathVariable String code) {
        log.debug("Fetching plan details for code: {}", code);
        return ResponseEntity.ok(ApiResponse.success("Plan details retrieved successfully", planCatalogService.getPlanByCode(code)));
    }

    @GetMapping("/{code}/price")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot>> getPlanPrice(
            @PathVariable String code,
            @RequestParam(required = false) String effectiveAt,
            @RequestParam(required = false) String currency,
            @RequestParam(required = false) String interval) {
        log.debug("Resolving authoritative price for plan code: {}, currency: {}, interval: {}", code, currency, interval);
        java.time.LocalDateTime evalTime = (effectiveAt != null && !effectiveAt.isBlank())
                ? java.time.LocalDateTime.parse(effectiveAt)
                : java.time.LocalDateTime.now();
        com.hyrrapp.modules.billing.entity.BillingInterval billingInterval = (interval != null && !interval.isBlank())
                ? com.hyrrapp.modules.billing.entity.BillingInterval.valueOf(interval.trim().toUpperCase())
                : null;
        return ResponseEntity.ok(ApiResponse.success("Plan price resolved successfully",
                pricingEngineService.resolvePriceForPlanCode(code, evalTime, currency, billingInterval)));
    }
}
