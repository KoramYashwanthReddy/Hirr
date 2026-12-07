package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.dunning.*;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.BillingAccountType;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus;
import com.hyrrapp.modules.billing.payment.PaymentProviderAdapter;
import com.hyrrapp.modules.billing.payment.PaymentProviderRegistry;
import com.hyrrapp.modules.billing.payment.PaymentStatusResult;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.permission.BillingPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Slf4j
@RestController
@RequestMapping("/api/v1/billing/recovery")
@RequiredArgsConstructor
public class DunningCustomerController {

    private final PaymentRecoveryService recoveryService;
    private final PaymentRecoveryAttemptRepository attemptRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;

    @Autowired(required = false)
    private PaymentProviderRegistry paymentProviderRegistry;

    @GetMapping("/cases/active")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CustomerRecoverySummaryDto>> getActiveRecoveryCase(
            @RequestParam(value = "companyId", required = false) Long companyId,
            Authentication auth
    ) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        Optional<BillingAccountEntity> accountOpt;
        Long targetCustomerId;

        if (companyId != null) {
            billingOwnershipGuard.assertCompanyBillingPermission(auth, companyId, BillingPermission.BILLING_PAYMENT_HISTORY_VIEW);
            accountOpt = billingAccountRepository.findByCompanyIdAndAccountType(companyId, BillingAccountType.COMPANY);
            targetCustomerId = companyId;
        } else {
            accountOpt = billingAccountRepository.findByUserIdAndAccountType(actor.getId(), BillingAccountType.INDIVIDUAL);
            targetCustomerId = actor.getId();
        }

        if (accountOpt.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.success("No active billing account",
                    CustomerRecoverySummaryDto.builder()
                            .hasActiveRecoveryCase(false)
                            .build()
            ));
        }

        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findActiveByBillingAccountId(accountOpt.get().getId());
        if (subOpt.isEmpty()) {
            List<SubscriptionEntity> subs = (companyId != null) ?
                    subscriptionRepository.findByCompanyId(companyId) :
                    subscriptionRepository.findByUserId(actor.getId());
            if (!subs.isEmpty()) {
                subOpt = Optional.of(subs.getFirst());
            }
        }

        if (subOpt.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.success("No active subscription",
                    CustomerRecoverySummaryDto.builder()
                            .hasActiveRecoveryCase(false)
                            .build()
            ));
        }

        CustomerRecoverySummaryDto summary = recoveryService.getCustomerSummary(subOpt.get().getId(), targetCustomerId);
        return ResponseEntity.ok(ApiResponse.success("Active recovery summary retrieved", summary));
    }

    public ResponseEntity<ApiResponse<CustomerRecoverySummaryDto>> getActiveRecoveryCase(Authentication auth) {
        return getActiveRecoveryCase(null, auth);
    }

    @GetMapping("/cases/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PaymentRecoveryCaseDto>> getRecoveryCaseDetails(
            @PathVariable("id") Long caseId,
            Authentication auth
    ) {
        PaymentRecoveryCaseEntity entity = recoveryService.getCaseById(caseId);
        assertCaseOwnership(auth, entity, BillingPermission.BILLING_PAYMENT_HISTORY_VIEW);

        return ResponseEntity.ok(ApiResponse.success("Recovery case retrieved", PaymentRecoveryCaseDto.fromEntity(entity)));
    }

    @GetMapping("/cases/{id}/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<PaymentRecoveryAttemptDto>>> getRecoveryAttempts(
            @PathVariable("id") Long caseId,
            Authentication auth
    ) {
        PaymentRecoveryCaseEntity entity = recoveryService.getCaseById(caseId);
        assertCaseOwnership(auth, entity, BillingPermission.BILLING_PAYMENT_HISTORY_VIEW);

        List<PaymentRecoveryAttemptEntity> attempts = attemptRepository.findByRecoveryCaseIdOrderByAttemptNumberDesc(caseId);
        List<PaymentRecoveryAttemptDto> dtoList = attempts.stream()
                .map(PaymentRecoveryAttemptDto::fromEntity)
                .toList();

        return ResponseEntity.ok(ApiResponse.success("Recovery attempts retrieved", dtoList));
    }

    @PostMapping("/cases/{id}/retry")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PaymentRecoveryCaseDto>> retryRecoveryCase(
            @PathVariable("id") Long caseId,
            @Valid @RequestBody(required = false) CustomerRetryRequest req,
            Authentication auth
    ) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        PaymentRecoveryCaseEntity entity = recoveryService.getCaseById(caseId);
        assertCaseOwnership(auth, entity, BillingPermission.BILLING_SUBSCRIPTION_RENEWAL_MANAGE);

        PaymentRecoveryCaseEntity updated;
        if (req != null && (req.getPaymentMethodToken() != null || req.getMandateId() != null)) {
            updated = recoveryService.updatePaymentMethodAndRetry(
                    caseId, entity.getCustomerId(), req.getPaymentMethodToken(), req.getMandateId(), actor.getEmail()
            );
        } else {
            updated = recoveryService.customerRetry(caseId, entity.getCustomerId(), actor.getEmail());
        }

        return ResponseEntity.ok(ApiResponse.success("Recovery attempt executed", PaymentRecoveryCaseDto.fromEntity(updated)));
    }

    @PostMapping("/cases/{id}/payment-method")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PaymentRecoveryCaseDto>> updatePaymentMethodAndRetry(
            @PathVariable("id") Long caseId,
            @Valid @RequestBody CustomerRetryRequest req,
            Authentication auth
    ) {
        if (req == null || ((req.getPaymentMethodToken() == null || req.getPaymentMethodToken().isBlank())
                && (req.getMandateId() == null || req.getMandateId().isBlank()))) {
            throw new IllegalArgumentException("A tokenized payment method or mandate ID is required");
        }
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        PaymentRecoveryCaseEntity entity = recoveryService.getCaseById(caseId);
        assertCaseOwnership(auth, entity, BillingPermission.BILLING_SUBSCRIPTION_RENEWAL_MANAGE);

        PaymentRecoveryCaseEntity updated = recoveryService.updatePaymentMethodAndRetry(
                caseId, entity.getCustomerId(), req.getPaymentMethodToken(), req.getMandateId(), actor.getEmail()
        );

        return ResponseEntity.ok(ApiResponse.success("Payment method updated and retry initiated", PaymentRecoveryCaseDto.fromEntity(updated)));
    }

    @PostMapping("/cases/{id}/check-status")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PaymentRecoveryCaseDto>> checkRecoveryStatus(
            @PathVariable("id") Long caseId,
            Authentication auth
    ) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        PaymentRecoveryCaseEntity entity = recoveryService.getCaseById(caseId);
        assertCaseOwnership(auth, entity, BillingPermission.BILLING_PAYMENT_HISTORY_VIEW);

        // If outcome is pending and provider adapter exists, check for reconciliation
        PaymentRecoveryCaseEntity fresh = entity;
        if (fresh.getStatus() == RecoveryStatus.OUTCOME_PENDING && paymentProviderRegistry != null && fresh.getProvider() != null) {
            try {
                PaymentProviderAdapter adapter = paymentProviderRegistry.getAdapter(fresh.getProvider());
                if (adapter != null && (fresh.getProviderOrderId() != null || fresh.getProviderPaymentId() != null)) {
                    PaymentStatusResult statusResult = adapter.getPaymentStatus(fresh.getProviderOrderId(), fresh.getProviderPaymentId());
                    if (statusResult != null) {
                        if (statusResult.getStatus() == PaymentNormalizedStatus.SUCCEEDED || statusResult.getStatus() == PaymentNormalizedStatus.AUTHORIZED) {
                            fresh = recoveryService.reconcileCase(caseId, "MARK_PAID", statusResult.getProviderPaymentId(),
                                    "Customer status check reconciled payment as SUCCEEDED", actor.getEmail());
                        } else if (statusResult.getStatus() == PaymentNormalizedStatus.FAILED) {
                            fresh = recoveryService.reconcileCase(caseId, "MARK_DECLINED", statusResult.getProviderPaymentId(),
                                    "Customer status check reconciled payment as FAILED", actor.getEmail());
                        }
                    }
                }
            } catch (Exception ex) {
                log.warn("Status check query for recovery case {} failed: {}", caseId, ex.getMessage());
            }
        }

        return ResponseEntity.ok(ApiResponse.success("Authoritative recovery status verified", PaymentRecoveryCaseDto.fromEntity(fresh)));
    }

    private void assertCaseOwnership(Authentication auth, PaymentRecoveryCaseEntity entity, BillingPermission permission) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        if (billingOwnershipGuard.isPlatformAdmin(actor)) {
            return;
        }

        if (entity.getCustomerType() == PlanAudience.COMPANY) {
            billingOwnershipGuard.assertCompanyBillingPermission(auth, entity.getCustomerId(), permission);
        } else {
            if (!actor.getId().equals(entity.getCustomerId())) {
                log.warn("IDOR attempt: User {} attempted to access recovery case {} owned by customer {}",
                        actor.getId(), entity.getId(), entity.getCustomerId());
                throw new SecurityException("Access denied: You do not own this recovery case.");
            }
        }
    }
}
