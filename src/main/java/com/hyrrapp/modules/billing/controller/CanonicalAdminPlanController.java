package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.dto.PlanDefinitionDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.PlanVersionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.service.PlanCatalogService;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Canonical Administrative Plan Controller implementing Module 28 Section 12 & 16:
 * - GET   /api/v1/admin/plans
 * - GET   /api/v1/admin/plans/{planId}
 * - POST  /api/v1/admin/plans
 * - PUT   /api/v1/admin/plans/{planId}
 * - PATCH /api/v1/admin/plans/{planId}/status
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin/plans")
@PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class CanonicalAdminPlanController {

    private final SuperAdminBillingService billingService;
    private final PlanCatalogService planCatalogService;
    private final SubscriptionPlanRepository planRepository;
    private final PlanVersionRepository planVersionRepository;
    private final PricingEngineService pricingEngineService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<PlanDefinitionDto>>> listAdminPlans() {
        log.info("Admin querying full subscription plan catalog with version tree");
        List<PlanDefinitionDto> plans = planCatalogService.getAllPlans(true);
        return ResponseEntity.ok(ApiResponse.success("Subscription plans retrieved successfully", plans));
    }

    @GetMapping("/{planId}")
    public ResponseEntity<ApiResponse<PlanDefinitionDto>> getPlanDetails(@PathVariable Long planId) {
        log.info("Admin querying plan details for plan ID {}", planId);
        PlanDefinitionDto plan = planCatalogService.getPlan(planId);
        return ResponseEntity.ok(ApiResponse.success("Plan details retrieved successfully", plan));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SubscriptionPlanEntity>> createPlan(
            @RequestBody Map<String, Object> request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "admin@hyrrapp.com";
        log.info("Admin {} creating new subscription plan", actor);
        SubscriptionPlanEntity created = billingService.createPlan(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Subscription plan created successfully", created));
    }

    @PutMapping("/{planId}")
    public ResponseEntity<ApiResponse<SubscriptionPlanEntity>> updatePlan(
            @PathVariable Long planId,
            @RequestBody Map<String, Object> request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "admin@hyrrapp.com";
        log.info("Admin {} updating subscription plan ID {}", actor, planId);

        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("Plan not found: " + planId));

        if (request.containsKey("name")) {
            plan.setName(String.valueOf(request.get("name")));
        }
        if (request.containsKey("description")) {
            plan.setDescription(String.valueOf(request.get("description")));
        }
        if (request.containsKey("billingInterval")) {
            try {
                plan.setBillingInterval(BillingInterval.valueOf(String.valueOf(request.get("billingInterval")).trim().toUpperCase()));
            } catch (Exception ignored) {}
        }
        if (request.containsKey("currency")) {
            plan.setCurrency(String.valueOf(request.get("currency")));
        }
        if (request.containsKey("trialPeriodDays")) {
            try {
                plan.setTrialPeriodDays(Integer.parseInt(String.valueOf(request.get("trialPeriodDays"))));
            } catch (Exception ignored) {}
        }
        if (request.containsKey("displayOrder")) {
            try {
                plan.setDisplayOrder(Integer.parseInt(String.valueOf(request.get("displayOrder"))));
            } catch (Exception ignored) {}
        }
        if (request.containsKey("featuresJson")) {
            plan.setFeaturesJson(String.valueOf(request.get("featuresJson")));
        }
        if (request.containsKey("featureLimitsJson")) {
            plan.setFeatureLimitsJson(String.valueOf(request.get("featureLimitsJson")));
        }

        // Price update with historical preservation
        if (request.containsKey("price")) {
            BigDecimal newPrice = new BigDecimal(String.valueOf(request.get("price")).replaceAll("[^0-9.]", ""));
            if (newPrice.compareTo(plan.getPrice()) != 0) {
                log.info("Plan {} price changing from {} to {}", plan.getCode(), plan.getPrice(), newPrice);
                plan.setPrice(newPrice);
            }
        }

        SubscriptionPlanEntity saved = planRepository.save(plan);

        // Update active version snapshot or create new version snapshot for historical integrity
        if (planVersionRepository != null) {
            try {
                int nextVersion = (saved.getCurrentVersionNumber() != null ? saved.getCurrentVersionNumber() : 1) + 1;
                PlanVersionEntity newVersion = PlanVersionEntity.builder()
                        .planId(saved.getId())
                        .planCode(saved.getCode())
                        .versionNumber(nextVersion)
                        .name(saved.getName())
                        .description(saved.getDescription())
                        .audience(saved.getAudience())
                        .billingInterval(saved.getBillingInterval())
                        .price(saved.getPrice())
                        .currency(saved.getCurrency())
                        .trialPeriodDays(saved.getTrialPeriodDays())
                        .featuresJson(saved.getFeaturesJson())
                        .featureLimitsJson(saved.getFeatureLimitsJson())
                        .status(PlanVersionStatus.PUBLISHED)
                        .changeSummary("Admin update by " + actor)
                        .effectiveStartDate(LocalDateTime.now())
                        .publishedAt(LocalDateTime.now())
                        .publishedBy(actor)
                        .createdBy(actor)
                        .updatedBy(actor)
                        .build();
                PlanVersionEntity savedVersion = planVersionRepository.save(newVersion);
                saved.setActiveVersionId(savedVersion.getId());
                saved.setCurrentVersionNumber(nextVersion);
                saved = planRepository.save(saved);
            } catch (Exception ex) {
                log.warn("Failed to create snapshot plan version on update: {}", ex.getMessage());
            }
        }

        return ResponseEntity.ok(ApiResponse.success("Subscription plan updated successfully", saved));
    }

    @PatchMapping("/{planId}/status")
    public ResponseEntity<ApiResponse<SubscriptionPlanEntity>> updatePlanStatus(
            @PathVariable Long planId,
            @RequestBody Map<String, String> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "admin@hyrrapp.com";
        String status = body != null ? body.getOrDefault("status", "ACTIVE") : "ACTIVE";
        log.info("Admin {} changing plan {} status to {}", actor, planId, status);
        SubscriptionPlanEntity updated = billingService.updatePlanStatus(planId, status, actor);
        return ResponseEntity.ok(ApiResponse.success("Subscription plan status updated successfully", updated));
    }

    @DeleteMapping("/{planId}")
    public ResponseEntity<ApiResponse<Void>> deletePlan(
            @PathVariable String planId,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "admin@hyrrapp.com";
        log.info("Admin {} permanently deleting subscription plan {}", actor, planId);
        billingService.deletePlanPermanently(planId, actor);
        return ResponseEntity.ok(ApiResponse.success("Subscription plan permanently deleted successfully", null));
    }
}
