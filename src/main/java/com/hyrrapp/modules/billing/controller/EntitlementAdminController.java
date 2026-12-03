package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entitlement.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/super-admin/billing/entitlements", "/api/v1/billing/admin/entitlements"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class EntitlementAdminController {

    private final EntitlementEvaluationService entitlementEvaluationService;
    private final EntitlementProvisioningService entitlementProvisioningService;

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<List<EntitlementDefinitionDto>>> getCatalog() {
        List<EntitlementDefinitionDto> catalog = entitlementEvaluationService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Entitlement catalog retrieved successfully", catalog));
    }

    @PostMapping("/definitions")
    public ResponseEntity<ApiResponse<EntitlementDefinitionDto>> createOrUpdateDefinition(
            @Valid @RequestBody CreateEntitlementDefinitionRequest request,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        log.info("Super Admin {} upserting entitlement definition: {}", actor, request.getFeatureCode());
        EntitlementDefinitionDto dto = entitlementEvaluationService.createOrUpdateDefinition(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Entitlement definition saved successfully", dto));
    }

    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<EntitlementDecisionDto>> diagnosticEvaluation(
            @Valid @RequestBody EvaluateEntitlementRequest request,
            Authentication auth
    ) {
        log.info("Super Admin running diagnostic evaluation for account: {}, company: {}, feature: {}",
                request.getBillingAccountId(), request.getCompanyId(), request.getFeatureCode());
        EntitlementDecisionDto decision = entitlementEvaluationService.evaluateForTenant(
                request.getBillingAccountId(),
                request.getCompanyId(),
                request.getFeatureCode(),
                request.getCurrentUsage(),
                auth
        );
        return ResponseEntity.ok(ApiResponse.success("Diagnostic entitlement evaluation complete", decision));
    }

    @GetMapping("/evaluations/audit")
    public ResponseEntity<ApiResponse<List<EntitlementEvaluationAuditEntity>>> getEvaluationAudits(
            @RequestParam(value = "billingAccountId", required = false) Long billingAccountId
    ) {
        List<EntitlementEvaluationAuditEntity> audits = entitlementEvaluationService.getEvaluationAudits(billingAccountId);
        return ResponseEntity.ok(ApiResponse.success("Entitlement audit logs retrieved successfully", audits));
    }

    @GetMapping("/subscriptions/{subId}")
    public ResponseEntity<ApiResponse<List<SubscriptionEntitlementDto>>> getSubscriptionEntitlements(@PathVariable Long subId) {
        List<SubscriptionEntitlementDto> entitlements = entitlementEvaluationService.getSubscriptionEntitlements(subId);
        return ResponseEntity.ok(ApiResponse.success("Subscription entitlements retrieved", entitlements));
    }

    @PostMapping("/subscriptions/{subId}/reprovision")
    public ResponseEntity<ApiResponse<List<SubscriptionEntitlementEntity>>> reprovisionSubscription(@PathVariable Long subId) {
        log.info("Super Admin requesting manual reprovisioning for subscription {}", subId);
        List<SubscriptionEntitlementEntity> provisioned = entitlementProvisioningService.reconcileSubscription(subId);
        return ResponseEntity.ok(ApiResponse.success("Subscription entitlements successfully reprovisioned", provisioned));
    }

    @GetMapping("/accounts/{accountId}")
    public ResponseEntity<ApiResponse<AccountEntitlementsSummaryDto>> getAccountSummary(@PathVariable Long accountId) {
        AccountEntitlementsSummaryDto summary = entitlementEvaluationService.getAccountSummary(accountId);
        return ResponseEntity.ok(ApiResponse.success("Account entitlements summary retrieved", summary));
    }

    @GetMapping("/accounts/{accountId}/overrides")
    public ResponseEntity<ApiResponse<List<EntitlementOverrideDto>>> getAccountOverrides(@PathVariable Long accountId) {
        List<EntitlementOverrideDto> overrides = entitlementEvaluationService.getAccountOverrides(accountId);
        return ResponseEntity.ok(ApiResponse.success("Account overrides retrieved", overrides));
    }

    @PostMapping("/overrides")
    public ResponseEntity<ApiResponse<EntitlementOverrideDto>> createOverride(
            @Valid @RequestBody CreateEntitlementOverrideRequest request,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        log.info("Super Admin {} creating override for account {}: feature {}",
                actor, request.getBillingAccountId(), request.getFeatureCode());
        EntitlementOverrideDto created = entitlementEvaluationService.createOverride(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Entitlement override created successfully", created));
    }

    @DeleteMapping("/overrides/{overrideId}")
    public ResponseEntity<ApiResponse<Void>> revokeOverride(
            @PathVariable Long overrideId,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        log.info("Super Admin {} revoking override {}", actor, overrideId);
        entitlementEvaluationService.revokeOverride(overrideId, actor);
        return ResponseEntity.ok(ApiResponse.success("Entitlement override revoked successfully", null));
    }

    @GetMapping("/reconciliation/report")
    public ResponseEntity<ApiResponse<EntitlementReconciliationReportDto>> getReconciliationReport() {
        EntitlementReconciliationReportDto report = entitlementProvisioningService.reconcileAllActiveSubscriptions();
        return ResponseEntity.ok(ApiResponse.success("Reconciliation scan completed", report));
    }

    @PostMapping("/reconciliation/execute")
    public ResponseEntity<ApiResponse<EntitlementReconciliationReportDto>> executeReconciliation() {
        log.info("Super Admin triggered entitlement reconciliation execution");
        EntitlementReconciliationReportDto report = entitlementProvisioningService.reconcileAllActiveSubscriptions();
        return ResponseEntity.ok(ApiResponse.success("Reconciliation execution completed", report));
    }
}
