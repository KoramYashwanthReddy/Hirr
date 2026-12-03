package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.reconciliation.SubscriptionReconciliationAuditEntity;
import com.hyrrapp.modules.billing.reconciliation.SubscriptionReconciliationService;
import com.hyrrapp.modules.billing.reconciliation.dto.ReconciliationRunSummaryDto;
import com.hyrrapp.modules.billing.reconciliation.dto.SubscriptionReconciliationResultDto;
import com.hyrrapp.modules.billing.reconciliation.dto.TargetedReconciliationRequest;
import com.hyrrapp.modules.billing.security.EntitlementSecurityEvaluator;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventEntity;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
public class SubscriptionReconciliationController {

    private final SubscriptionReconciliationService reconciliationService;
    private final EntitlementSecurityEvaluator entitlementSecurityEvaluator;
    private final CompanyMemberRepository companyMemberRepository;

    @PostMapping("/api/v1/billing/reconciliation/targeted")
    public ResponseEntity<ApiResponse<SubscriptionReconciliationResultDto>> reconcileCompanySubscription(
            @Valid @RequestBody TargetedReconciliationRequest request
    ) {
        User caller = entitlementSecurityEvaluator.resolveCurrentUser();
        validateTenantAccess(caller, request.getCompanyId());

        SubscriptionReconciliationResultDto result = reconciliationService.reconcileCompanySubscription(
                request.getCompanyId(),
                request.isDryRun(),
                caller.getEmail(),
                request.getCorrelationId()
        );
        return ResponseEntity.ok(ApiResponse.success("Subscription reconciliation completed", result));
    }

    @GetMapping("/api/v1/billing/reconciliation/status/{companyId}")
    public ResponseEntity<ApiResponse<SubscriptionReconciliationResultDto>> getReconciliationStatus(
            @PathVariable Long companyId
    ) {
        User caller = entitlementSecurityEvaluator.resolveCurrentUser();
        validateTenantAccess(caller, companyId);

        SubscriptionReconciliationResultDto result = reconciliationService.reconcileCompanySubscription(
                companyId,
                true,
                caller.getEmail(),
                null
        );
        return ResponseEntity.ok(ApiResponse.success("Reconciliation status retrieved", result));
    }

    @GetMapping("/api/v1/billing/reconciliation/history/{companyId}")
    public ResponseEntity<ApiResponse<List<SubscriptionReconciliationAuditEntity>>> getReconciliationHistory(
            @PathVariable Long companyId
    ) {
        User caller = entitlementSecurityEvaluator.resolveCurrentUser();
        validateTenantAccess(caller, companyId);

        List<SubscriptionReconciliationAuditEntity> history = reconciliationService.getCompanyReconciliationHistory(companyId);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation history retrieved", history));
    }

    @PostMapping("/api/v1/superadmin/billing/reconciliation/run")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<ReconciliationRunSummaryDto>> runGlobalReconciliation(
            @RequestParam(defaultValue = "false") boolean dryRun
    ) {
        User caller = entitlementSecurityEvaluator.resolveCurrentUser();
        ReconciliationRunSummaryDto summary = reconciliationService.reconcileAllSubscriptions(
                dryRun,
                caller != null ? caller.getEmail() : "SUPER_ADMIN",
                null
        );
        return ResponseEntity.ok(ApiResponse.success("Global reconciliation run completed", summary));
    }

    @PostMapping("/api/v1/billing/webhooks/replay/{eventId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<BillingWebhookEventEntity>> replayWebhookEvent(
            @PathVariable String eventId
    ) {
        User caller = entitlementSecurityEvaluator.resolveCurrentUser();
        BillingWebhookEventEntity event = reconciliationService.replayWebhookEvent(
                eventId,
                caller != null ? caller.getEmail() : "SUPER_ADMIN"
        );
        return ResponseEntity.ok(ApiResponse.success("Webhook event replay initiated successfully", event));
    }

    @GetMapping("/internal/v1/billing/reconciliation/check/{companyId}")
    public ResponseEntity<ApiResponse<SubscriptionReconciliationResultDto>> internalCheckReconciliation(
            @PathVariable Long companyId
    ) {
        SubscriptionReconciliationResultDto result = reconciliationService.reconcileCompanySubscription(
                companyId,
                true,
                "INTERNAL_SERVICE",
                null
        );
        return ResponseEntity.ok(ApiResponse.success("Internal reconciliation check completed", result));
    }

    private void validateTenantAccess(User caller, Long companyId) {
        if (caller == null) {
            throw new AccessDeniedException("Authentication required");
        }

        if (caller.getRole() == Role.SUPER_ADMIN || caller.getRole() == Role.SYSTEM_ADMIN || caller.getRole() == Role.ADMIN) {
            return;
        }

        boolean isMember = companyMemberRepository.findByCompanyIdAndUserId(companyId, caller.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .isPresent();

        if (!isMember) {
            log.warn("Access denied: User {} does not have active membership in company {}", caller.getId(), companyId);
            throw new AccessDeniedException("Access denied: Caller does not have access to company " + companyId);
        }
    }
}

