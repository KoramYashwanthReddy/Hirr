package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.dto.AccountEntitlementsSummaryDto;
import com.hyrrapp.modules.billing.dto.EntitlementDecisionDto;
import com.hyrrapp.modules.billing.dto.EntitlementResolutionSummaryDto;
import com.hyrrapp.modules.billing.dto.EvaluateEntitlementRequest;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.BillingAccountType;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.security.EntitlementSecurityEvaluator;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping({"/api/v1/billing/entitlements", "/api/v1/billing/customer/entitlements", "/api/v1/entitlements"})
@RequiredArgsConstructor
public class EntitlementCustomerController {

    private final EntitlementEvaluationService entitlementEvaluationService;
    private final EntitlementSecurityEvaluator entitlementSecurityEvaluator;
    private final BillingAccountRepository billingAccountRepository;

    @GetMapping({"", "/", "/me", "/summary"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AccountEntitlementsSummaryDto>> getMyEntitlements(
            @RequestParam(value = "billingAccountId", required = false) Long billingAccountId,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @RequestParam(value = "audience", required = false) PlanAudience audience,
            Authentication auth
    ) {
        Long targetAccountId = billingAccountId;
        if (targetAccountId == null && audience == PlanAudience.INDIVIDUAL_USER && auth != null) {
            try {
                var user = entitlementSecurityEvaluator.resolveCurrentUser();
                targetAccountId = billingAccountRepository
                        .findByUserIdAndAccountType(user.getId(), BillingAccountType.INDIVIDUAL)
                        .map(BillingAccountEntity::getId)
                        .orElse(null);
            } catch (Exception ignored) {}
        }

        AccountEntitlementsSummaryDto summary = entitlementEvaluationService.getTenantSummary(targetAccountId, companyId, auth);
        return ResponseEntity.ok(ApiResponse.success("Entitlements retrieved successfully", summary));
    }

    @GetMapping("/resolution")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<EntitlementResolutionSummaryDto>> resolveEntitlements(
            @RequestParam(value = "companyId", required = false) Long companyId,
            @RequestParam(value = "audience", required = false) PlanAudience audience
    ) {
        EntitlementResolutionSummaryDto resolution = entitlementSecurityEvaluator
                .resolveEntitlementsForCurrentPrincipal(companyId, audience);
        return ResponseEntity.ok(ApiResponse.success("Entitlement resolution evaluated successfully", resolution));
    }

    @PostMapping("/evaluate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<EntitlementDecisionDto>> evaluateEntitlement(
            @Valid @RequestBody EvaluateEntitlementRequest request,
            Authentication auth
    ) {
        EntitlementDecisionDto decision = entitlementEvaluationService.evaluateForTenant(
                request.getBillingAccountId(),
                request.getCompanyId(),
                request.getFeatureCode(),
                request.getCurrentUsage(),
                auth
        );
        return ResponseEntity.ok(ApiResponse.success("Entitlement evaluated successfully", decision));
    }

    @GetMapping("/check")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<EntitlementDecisionDto>> checkFeatureCapability(
            @RequestParam("feature") String featureCode,
            @RequestParam(value = "billingAccountId", required = false) Long billingAccountId,
            @RequestParam(value = "companyId", required = false) Long companyId,
            Authentication auth
    ) {
        EntitlementDecisionDto decision = entitlementEvaluationService.evaluateForTenant(
                billingAccountId,
                companyId,
                featureCode,
                null,
                auth
        );
        return ResponseEntity.ok(ApiResponse.success("Feature capability evaluated", decision));
    }

    @GetMapping("/limits/{featureCode}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<EntitlementDecisionDto>> getFeatureLimit(
            @PathVariable("featureCode") String featureCode,
            @RequestParam(value = "billingAccountId", required = false) Long billingAccountId,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @RequestParam(value = "currentUsage", required = false) Long currentUsage,
            Authentication auth
    ) {
        EntitlementDecisionDto decision = entitlementEvaluationService.evaluateForTenant(
                billingAccountId,
                companyId,
                featureCode,
                currentUsage,
                auth
        );
        return ResponseEntity.ok(ApiResponse.success("Feature limit evaluated", decision));
    }

    @GetMapping("/{entitlementKey}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<EntitlementDecisionDto>> getEntitlementByKey(
            @PathVariable("entitlementKey") String entitlementKey,
            @RequestParam(value = "billingAccountId", required = false) Long billingAccountId,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @RequestParam(value = "currentUsage", required = false) Long currentUsage,
            Authentication auth
    ) {
        EntitlementDecisionDto decision = entitlementEvaluationService.evaluateForTenant(
                billingAccountId,
                companyId,
                entitlementKey,
                currentUsage,
                auth
        );
        return ResponseEntity.ok(ApiResponse.success("Entitlement evaluated successfully", decision));
    }

    @PostMapping("/enforce")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<String>> enforceFeatureAccess(
            @RequestParam("feature") String featureCode,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @RequestParam(value = "audience", required = false) PlanAudience audience
    ) {
        if (companyId != null || audience == PlanAudience.COMPANY) {
            entitlementSecurityEvaluator.enforceCompanyEntitlement(companyId, featureCode);
        } else if (audience == PlanAudience.INDIVIDUAL_USER || entitlementSecurityEvaluator.isCandidateFeature(featureCode)) {
            entitlementSecurityEvaluator.enforceCandidateEntitlement(featureCode);
        } else {
            entitlementSecurityEvaluator.enforceEntitlement(featureCode);
        }
        return ResponseEntity.ok(ApiResponse.success("Access granted: Feature entitled under active plan", featureCode));
    }
}
