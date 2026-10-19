package com.hyrrapp.modules.billing.entitlement;

import com.hyrrapp.modules.billing.dto.SubscriptionActivationCommand;
import com.hyrrapp.modules.billing.dto.SubscriptionActivationResult;
import com.hyrrapp.modules.billing.dto.SubscriptionEntitlementDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.exception.SubscriptionActivationException;
import com.hyrrapp.modules.billing.idempotency.IdempotencyOperationType;
import com.hyrrapp.modules.billing.idempotency.IdempotencyService;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard;
import com.hyrrapp.modules.billing.service.SubscriptionLifecycleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionActivationServiceImpl implements SubscriptionActivationService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionActivationGuard subscriptionActivationGuard;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final SubscriptionLifecycleService lifecycleService;
    private final EntitlementProvisioningService entitlementProvisioningService;

    @Autowired(required = false)
    private IdempotencyService idempotencyService;

    public void setIdempotencyService(IdempotencyService idempotencyService) {
        this.idempotencyService = idempotencyService;
    }

    @Override
    @Transactional
    public SubscriptionActivationResult activateSubscription(SubscriptionActivationCommand command, Authentication auth) {
        if (command == null) {
            throw new SubscriptionActivationException("INVALID_COMMAND", "Activation command cannot be null");
        }

        // Idempotency check if key provided
        if (command.getIdempotencyKey() != null && !command.getIdempotencyKey().isBlank() && idempotencyService != null) {
            String scope = "ACCOUNT:" + command.getBillingAccountId();
            return idempotencyService.execute(
                    command.getIdempotencyKey(),
                    scope,
                    command.getBillingAccountId(),
                    IdempotencyOperationType.SUBSCRIPTION_ACTIVATE,
                    command,
                    SubscriptionActivationResult.class,
                    () -> doActivateSubscription(command, auth)
            );
        }

        return doActivateSubscription(command, auth);
    }

    private SubscriptionActivationResult doActivateSubscription(SubscriptionActivationCommand command, Authentication auth) {
        log.info("Executing subscription activation for billingAccountId: {}, planId: {}, txId: {}",
                command.getBillingAccountId(), command.getPlanId(), command.getPaymentTransactionId());

        // 1. Ownership & Authorization Check
        if (auth != null && command.getBillingAccountId() != null) {
            billingOwnershipGuard.assertCanManageBillingAccount(auth, command.getBillingAccountId());
        }

        BillingAccountEntity account = billingAccountRepository.findById(command.getBillingAccountId())
                .orElseThrow(() -> new SubscriptionActivationException("ACCOUNT_NOT_FOUND", "Billing account not found: " + command.getBillingAccountId()));

        if (account.getStatus() != BillingAccountStatus.ACTIVE) {
            throw new SubscriptionActivationException("ACCOUNT_SUSPENDED", "Cannot activate subscription for inactive/suspended billing account: " + account.getId());
        }

        // 2. Authoritative Payment Verification
        PaymentTransactionEntity tx = paymentTransactionRepository.findById(command.getPaymentTransactionId())
                .orElseThrow(() -> new SubscriptionActivationException("TRANSACTION_NOT_FOUND", "Payment transaction not found: " + command.getPaymentTransactionId()));

        // SEC-01 & SEC-11 Centralized Cryptographic Verification Assertion
        subscriptionActivationGuard.assertPaymentVerifiedBeforeActivation(tx);

        // Invariant: Account matching
        if (tx.getBillingAccountId() != null && !tx.getBillingAccountId().equals(command.getBillingAccountId())) {
            throw new SubscriptionActivationException("ACCOUNT_MISMATCH",
                    "Transaction billing account " + tx.getBillingAccountId() + " does not match activation command " + command.getBillingAccountId());
        }

        // Invariant: Amount & Currency matching
        if (command.getAuthoritativeAmount() != null && tx.getAmount().compareTo(command.getAuthoritativeAmount()) != 0) {
            throw new SubscriptionActivationException("AMOUNT_MISMATCH",
                    "Authoritative amount mismatch: expected " + command.getAuthoritativeAmount() + " but tx has " + tx.getAmount());
        }
        if (command.getAuthoritativeCurrency() != null && !tx.getCurrency().equalsIgnoreCase(command.getAuthoritativeCurrency())) {
            throw new SubscriptionActivationException("CURRENCY_MISMATCH",
                    "Authoritative currency mismatch: expected " + command.getAuthoritativeCurrency() + " but tx has " + tx.getCurrency());
        }

        // 3. Plan Validation
        SubscriptionPlanEntity plan = planRepository.findById(command.getPlanId())
                .orElseThrow(() -> new SubscriptionActivationException("PLAN_NOT_FOUND", "Subscription plan not found: " + command.getPlanId()));

        // 4. Subscription State Machine Transition
        SubscriptionEntity sub;
        if (command.getSubscriptionId() != null) {
            // Existing subscription: check current state
            sub = subscriptionRepository.findById(command.getSubscriptionId())
                    .orElseThrow(() -> new SubscriptionActivationException("SUBSCRIPTION_NOT_FOUND", "Subscription not found: " + command.getSubscriptionId()));

            if (sub.getStatus() == SubscriptionStatus.ACTIVE) {
                log.info("Subscription {} is already ACTIVE. Returning existing result idempotently.", sub.getId());
            } else {
                sub = lifecycleService.activate(sub.getId(), command.getActorEmail());
            }
        } else {
            // New subscription creation
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime periodEnd = plan.getBillingInterval() == BillingInterval.ANNUAL ? now.plusYears(1) : now.plusMonths(1);

            sub = SubscriptionEntity.builder()
                    .billingAccountId(account.getId())
                    .companyId(account.getAccountType() == BillingAccountType.COMPANY ? account.getCompanyId() : null)
                    .userId(account.getAccountType() == BillingAccountType.INDIVIDUAL ? account.getUserId() : null)
                    .planId(plan.getId())
                    .planVersionId(command.getPlanVersionId())
                    .subscriberType(account.getAccountType() == BillingAccountType.COMPANY ? PlanAudience.COMPANY : PlanAudience.INDIVIDUAL_USER)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(plan.getBillingInterval())
                    .currentPrice(tx.getAmount())
                    .currency(tx.getCurrency())
                    .startDate(now)
                    .renewalDate(periodEnd)
                    .nextBillingDate(periodEnd)
                    .paymentStatus("PAID")
                    .autoRenew(true)
                    .build();
            sub = subscriptionRepository.save(sub);
        }

        // Link transaction to subscription
        tx.setSubscriptionId(sub.getId());
        paymentTransactionRepository.save(tx);

        // 5. Entitlement Provisioning
        String opRef = command.getCheckoutReference() != null
                ? command.getCheckoutReference()
                : (command.getIdempotencyKey() != null ? command.getIdempotencyKey() : "TXN-" + tx.getId());

        List<SubscriptionEntitlementEntity> provisioned = entitlementProvisioningService.provisionForSubscription(sub, opRef);

        List<SubscriptionEntitlementDto> entitlementDtos = provisioned.stream()
                .map(e -> SubscriptionEntitlementDto.builder()
                        .id(e.getId())
                        .subscriptionId(e.getSubscriptionId())
                        .billingAccountId(e.getBillingAccountId())
                        .planId(e.getPlanId())
                        .planVersionId(e.getPlanVersionId())
                        .featureCode(e.getFeatureCode())
                        .featureName(e.getFeatureName())
                        .valueType(e.getValueType())
                        .booleanValue(e.getBooleanValue())
                        .numericValue(e.getNumericValue())
                        .source(e.getSource())
                        .effectiveFrom(e.getEffectiveFrom())
                        .effectiveTo(e.getEffectiveTo())
                        .status(e.getStatus())
                        .currentlyEffective(e.isCurrentlyEffective())
                        .build())
                .toList();

        return SubscriptionActivationResult.builder()
                .subscriptionId(sub.getId())
                .status(sub.getStatus())
                .billingAccountId(sub.getBillingAccountId())
                .planId(sub.getPlanId())
                .planVersionId(sub.getPlanVersionId())
                .paymentTransactionId(tx.getId())
                .checkoutReference(command.getCheckoutReference())
                .activated(true)
                .currentPeriodStart(sub.getStartDate())
                .currentPeriodEnd(sub.getRenewalDate())
                .provisionedEntitlements(entitlementDtos)
                .message("Subscription activated successfully and " + provisioned.size() + " entitlements provisioned.")
                .build();
    }
}
