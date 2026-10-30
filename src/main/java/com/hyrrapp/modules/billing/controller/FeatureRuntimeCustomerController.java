package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.capability.UnifiedFeatureAccessService;
import com.hyrrapp.modules.billing.capability.dto.CompositeFeatureDecisionDto;
import com.hyrrapp.modules.billing.capability.dto.CompositeFeatureEvaluationRequest;
import com.hyrrapp.modules.billing.dto.EntitlementResolutionSummaryDto;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.security.EntitlementSecurityEvaluator;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/features/runtime")
@RequiredArgsConstructor
public class FeatureRuntimeCustomerController {

    private final UnifiedFeatureAccessService unifiedFeatureAccessService;
    private final EntitlementSecurityEvaluator entitlementSecurityEvaluator;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<EntitlementResolutionSummaryDto>> getEntitlementSummary(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) PlanAudience audience,
            Authentication auth
    ) {
        EntitlementResolutionSummaryDto summary = entitlementSecurityEvaluator.resolveEntitlementsForCurrentPrincipal(companyId, audience);
        return ResponseEntity.ok(ApiResponse.success("Entitlement runtime summary resolved", summary));
    }

    @GetMapping("/evaluate")
    public ResponseEntity<ApiResponse<CompositeFeatureDecisionDto>> evaluateFeature(
            @RequestParam String featureKey,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false, defaultValue = "0") Long currentUsage,
            Authentication auth
    ) {
        CompositeFeatureDecisionDto decision = unifiedFeatureAccessService.evaluateAccess(
                featureKey,
                null,
                companyId,
                billingAccountId,
                currentUsage,
                auth
        );
        return ResponseEntity.ok(ApiResponse.success("Feature evaluation complete", decision));
    }

    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<CompositeFeatureDecisionDto>> evaluateFeaturePost(
            @Valid @RequestBody CompositeFeatureEvaluationRequest request,
            Authentication auth
    ) {
        CompositeFeatureDecisionDto decision = unifiedFeatureAccessService.evaluateAccess(request, auth);
        return ResponseEntity.ok(ApiResponse.success("Feature evaluation complete", decision));
    }
}
