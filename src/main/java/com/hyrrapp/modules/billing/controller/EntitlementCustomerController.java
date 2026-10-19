package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.dto.AccountEntitlementsSummaryDto;
import com.hyrrapp.modules.billing.dto.EntitlementDecisionDto;
import com.hyrrapp.modules.billing.dto.EvaluateEntitlementRequest;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping({"/api/v1/billing/entitlements", "/api/v1/billing/customer/entitlements"})
@RequiredArgsConstructor
public class EntitlementCustomerController {

    private final EntitlementEvaluationService entitlementEvaluationService;

    @GetMapping({"/me", "/summary"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AccountEntitlementsSummaryDto>> getMyEntitlements(
            @RequestParam(value = "billingAccountId", required = false) Long billingAccountId,
            @RequestParam(value = "companyId", required = false) Long companyId,
            Authentication auth
    ) {
        AccountEntitlementsSummaryDto summary = entitlementEvaluationService.getTenantSummary(billingAccountId, companyId, auth);
        return ResponseEntity.ok(ApiResponse.success("Entitlements retrieved successfully", summary));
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
}
