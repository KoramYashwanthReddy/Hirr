package com.hyrrapp.modules.billing.service.impl;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.PendingPlanChangeConflictException;
import com.hyrrapp.modules.billing.domain.exception.PlanChangePaymentRequiredException;
import com.hyrrapp.modules.billing.domain.exception.PlanChangeValidationException;
import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.domain.model.ProrationCalculationResult;
import com.hyrrapp.modules.billing.domain.service.ProrationCalculator;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationCommand;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationResult;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationService;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.billing.service.SubscriptionPlanChangeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionPlanChangeServiceImpl implements SubscriptionPlanChangeService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final PlanChangeOperationRepository planChangeOperationRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final InvoiceRepository invoiceRepository;
    private final BillingAuditLogRepository auditLogRepository;
    private final PricingEngineService pricingEngineService;
    private final ProrationCalculator prorationCalculator;
    private final BillingOwnershipGuard ownershipGuard;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PaymentVerificationService paymentVerificationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private EntitlementProvisioningService entitlementProvisioningService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private BillingNotificationService notificationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.outbox.BillingTransactionalOutboxService outboxService;

    public void setPaymentVerificationService(PaymentVerificationService paymentVerificationService) {
        this.paymentVerificationService = paymentVerificationService;
    }

    public void setEntitlementProvisioningService(EntitlementProvisioningService entitlementProvisioningService) {
        this.entitlementProvisioningService = entitlementProvisioningService;
    }

    public void setNotificationService(BillingNotificationService notificationService) {
        this.notificationService = notificationService;
    }

    public void setBillingTransactionalOutboxService(com.hyrrapp.modules.billing.outbox.BillingTransactionalOutboxService outboxService) {
        this.outboxService = outboxService;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.audit.BillingAuditTrailService auditTrailService;

    public void setBillingAuditTrailService(com.hyrrapp.modules.billing.audit.BillingAuditTrailService auditTrailService) {
        this.auditTrailService = auditTrailService;
    }

    @Override
    @Transactional(readOnly = true)
    public PlanChangePreviewDto previewPlanChange(Long subscriptionId, PlanChangePreviewRequest request, Authentication auth) {
        SubscriptionEntity subscription = findSubscriptionOrThrow(subscriptionId);
        ownershipGuard.verifySubscriptionAccess(subscription);

        SubscriptionPlanEntity currentPlan = planRepository.findById(subscription.getPlanId())
                .orElse(null);

        SubscriptionPlanEntity targetPlan = planRepository.findById(request.getTargetPlanId())
                .orElseThrow(() -> new PlanChangeValidationException("Target plan not found with ID: " + request.getTargetPlanId()));

        LocalDateTime now = LocalDateTime.now();
        BigDecimal targetPrice = resolveTargetPrice(targetPlan, subscription.getCurrency(), now);

        ProrationCalculationResult result = prorationCalculator.calculate(
                subscription, currentPlan, targetPlan, targetPrice, now, request.getTiming()
        );

        return PlanChangePreviewDto.builder()
                .subscriptionId(subscription.getId())
                .currentPlanId(currentPlan != null ? currentPlan.getId() : subscription.getPlanId())
                .currentPlanName(currentPlan != null ? currentPlan.getName() : "Current Plan")
                .currentPrice(result.getCurrentPlanPrice())
                .targetPlanId(targetPlan.getId())
                .targetPlanName(targetPlan.getName())
                .targetPrice(result.getTargetPlanPrice())
                .currency(result.getCurrency())
                .changeType(result.getChangeType())
                .timing(result.getTiming())
                .currentPeriodStart(result.getCurrentPeriodStart())
                .currentPeriodEnd(result.getCurrentPeriodEnd())
                .effectiveDate(result.getEffectiveDate())
                .totalPeriodSeconds(result.getTotalPeriodSeconds())
                .remainingPeriodSeconds(result.getRemainingPeriodSeconds())
                .remainingFraction(result.getRemainingFraction())
                .proratedUnusedAmount(result.getProratedUnusedAmount())
                .proratedChargeAmount(result.getProratedChargeAmount())
                .netAmountDue(result.getNetAmountDue())
                .creditAmount(result.getCreditAmount())
                .paymentRequired(result.isPaymentRequired())
                .previewTimestamp(now)
                .build();
    }

    @Override
    @Transactional
    public PlanChangeResultDto confirmPlanChange(Long subscriptionId, ConfirmPlanChangeRequest request, Authentication auth) {
        SubscriptionEntity subscription = findSubscriptionOrThrow(subscriptionId);
        ownershipGuard.verifySubscriptionAccess(subscription);

        // 1. Idempotency check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<PlanChangeOperationEntity> existingOp = planChangeOperationRepository.findByIdempotencyKey(request.getIdempotencyKey());
            if (existingOp.isPresent()) {
                log.info("Idempotent plan change hit for key {}. Returning existing operation {}",
                        request.getIdempotencyKey(), existingOp.get().getOperationKey());
                return toResultDto(existingOp.get(), "Existing operation returned from idempotency key");
            }
        }

        // 2. Resolve plans and authoritative pricing
        SubscriptionPlanEntity currentPlan = planRepository.findById(subscription.getPlanId())
                .orElse(null);

        SubscriptionPlanEntity targetPlan = planRepository.findById(request.getTargetPlanId())
                .orElseThrow(() -> new PlanChangeValidationException("Target plan not found with ID: " + request.getTargetPlanId()));

        LocalDateTime now = LocalDateTime.now();
        BigDecimal targetPrice = resolveTargetPrice(targetPlan, subscription.getCurrency(), now);

        // 3. Authoritative calculation
        ProrationCalculationResult calc = prorationCalculator.calculate(
                subscription, currentPlan, targetPlan, targetPrice, now, request.getTiming()
        );

        User actor = ownershipGuard.resolvePrincipal(auth);
        String actorEmail = actor != null ? actor.getEmail() : "system@hyrrapp.com";

        // 4. Handle timing branches
        if (calc.getTiming() == PlanChangeTiming.SCHEDULED_AT_RENEWAL) {
            // Check for existing pending schedule conflicts
            if (subscription.getPendingPlanId() != null) {
                throw new PendingPlanChangeConflictException(
                        "Subscription already has a pending plan change scheduled for plan ID: " + subscription.getPendingPlanId()
                );
            }

            String opKey = "PCO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            PlanChangeOperationEntity operation = PlanChangeOperationEntity.builder()
                    .operationKey(opKey)
                    .subscriptionId(subscription.getId())
                    .billingAccountId(subscription.getBillingAccountId())
                    .companyId(subscription.getCompanyId())
                    .userId(subscription.getUserId())
                    .previousPlanId(subscription.getPlanId())
                    .previousPlanVersionId(subscription.getPlanVersionId())
                    .targetPlanId(targetPlan.getId())
                    .targetPlanVersionId(request.getTargetPlanVersionId() != null ? request.getTargetPlanVersionId() : targetPlan.getActiveVersionId())
                    .changeType(calc.getChangeType())
                    .changeTiming(calc.getTiming())
                    .status(PlanChangeStatus.SCHEDULED)
                    .currency(calc.getCurrency())
                    .previousPlanPrice(calc.getCurrentPlanPrice())
                    .targetPlanPrice(calc.getTargetPlanPrice())
                    .proratedUnusedAmount(BigDecimal.ZERO)
                    .proratedChargeAmount(BigDecimal.ZERO)
                    .netAmountDue(BigDecimal.ZERO)
                    .creditAmount(BigDecimal.ZERO)
                    .periodStartSnapshot(calc.getCurrentPeriodStart())
                    .periodEndSnapshot(calc.getCurrentPeriodEnd())
                    .effectiveDate(calc.getEffectiveDate())
                    .idempotencyKey(request.getIdempotencyKey())
                    .initiatedBy(actorEmail)
                    .build();

            PlanChangeOperationEntity savedOp = planChangeOperationRepository.save(operation);

            subscription.setPendingPlanId(targetPlan.getId());
            subscription.setPendingPlanVersionId(operation.getTargetPlanVersionId());
            subscription.setPendingPlanChangeOperationId(savedOp.getId());
            subscription.setPendingPlanEffectiveDate(calc.getEffectiveDate());
            subscriptionRepository.save(subscription);

            logAudit(actorEmail, "SCHEDULE_PLAN_CHANGE", "Subscription", subscription.getId().toString(),
                    String.format("Scheduled %s to plan %s effective %s", calc.getChangeType(), targetPlan.getName(), calc.getEffectiveDate()));

            return toResultDto(savedOp, "Plan change successfully scheduled for next renewal");
        }

        // IMMEDIATE change branch:
        Long txId = null;
        Long invId = null;

        if (calc.isPaymentRequired()) {
            if (request.getProviderPaymentId() == null || request.getProviderPaymentId().isBlank()) {
                throw new PlanChangePaymentRequiredException(
                        String.format("Immediate upgrade requires verified payment. Net amount due: %s %s",
                                calc.getNetAmountDue(), calc.getCurrency()),
                        calc.getNetAmountDue(),
                        calc.getCurrency()
                );
            }

            // Create PaymentTransaction
            String txNo = "TX-PC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .transactionNo(txNo)
                    .billingAccountId(subscription.getBillingAccountId())
                    .subscriptionId(subscription.getId())
                    .customerId(subscription.getCompanyId() != null ? subscription.getCompanyId() : subscription.getUserId())
                    .customerType(subscription.getSubscriberType())
                    .customerName(actor != null ? actor.getEmail() : "Subscriber")
                    .customerEmail(actorEmail)
                    .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                    .planId(targetPlan.getId())
                    .amount(calc.getNetAmountDue())
                    .currency(calc.getCurrency())
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId(request.getProviderOrderId() != null ? request.getProviderOrderId() : "order_pc_" + subscription.getId())
                    .providerPaymentId(request.getProviderPaymentId())
                    .providerSignature(request.getProviderSignature())
                    .status(paymentVerificationService != null ? TransactionStatus.PENDING : TransactionStatus.SUCCEEDED)
                    .build();
            PaymentTransactionEntity savedTx = paymentTransactionRepository.save(tx);

            if (paymentVerificationService != null) {
                PaymentVerificationCommand verifyCmd = PaymentVerificationCommand.builder()
                        .transactionNo(savedTx.getTransactionNo())
                        .providerOrderId(savedTx.getProviderOrderId())
                        .providerPaymentId(request.getProviderPaymentId())
                        .providerSignature(request.getProviderSignature())
                        .expectedAmount(calc.getNetAmountDue())
                        .expectedCurrency(calc.getCurrency())
                        .billingAccountId(subscription.getBillingAccountId())
                        .build();

                try {
                    PaymentVerificationResult verifyResult = paymentVerificationService.verifyPayment(verifyCmd, auth);
                    if (verifyResult == null || !verifyResult.isVerified()) {
                        savedTx.setStatus(TransactionStatus.FAILED);
                        paymentTransactionRepository.save(savedTx);
                        String reason = verifyResult != null
                                ? (verifyResult.getDiscrepancyReason() != null ? verifyResult.getDiscrepancyReason() : verifyResult.getMessage())
                                : "Verification unsuccessful";
                        throw new PlanChangeValidationException("Plan upgrade payment verification failed: " + reason);
                    }
                } catch (PlanChangeValidationException ex) {
                    throw ex;
                } catch (Exception ex) {
                    savedTx.setStatus(TransactionStatus.FAILED);
                    paymentTransactionRepository.save(savedTx);
                    log.error("Payment verification failed for plan change on subscription {}: {}", subscription.getId(), ex.getMessage());
                    throw new PlanChangeValidationException("Plan upgrade payment verification failed: " + ex.getMessage());
                }
            }

            txId = savedTx.getId();

            // Create Invoice
            String invNo = "INV-PC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            BigDecimal netDue = calc.getNetAmountDue();
            BigDecimal subtotal = netDue.divide(BigDecimal.valueOf(1.18), 2, RoundingMode.HALF_UP);
            BigDecimal taxAmount = netDue.subtract(subtotal);

            InvoiceEntity inv = InvoiceEntity.builder()
                    .invoiceNumber(invNo)
                    .billingAccountId(subscription.getBillingAccountId())
                    .subscriptionId(subscription.getId())
                    .transactionId(savedTx.getId())
                    .companyId(subscription.getCompanyId())
                    .userId(subscription.getUserId())
                    .customerName(actor != null ? actor.getEmail() : "Subscriber")
                    .customerEmail(actorEmail)
                    .invoiceDate(now)
                    .subtotal(subtotal)
                    .taxAmount(taxAmount)
                    .taxRate(BigDecimal.valueOf(18.00))
                    .totalAmount(netDue)
                    .currency(calc.getCurrency())
                    .paymentStatus("PAID")
                    .status(InvoiceStatus.PAID)
                    .lineItemsJson(String.format("[{\"description\":\"Prorated upgrade to %s\",\"amount\":%s}]",
                            targetPlan.getName(), netDue))
                    .build();
            InvoiceEntity savedInv = invoiceRepository.save(inv);
            invId = savedInv.getId();
        }

        // Apply immediate changes to subscription
        subscription.setPlanId(targetPlan.getId());
        subscription.setPlanVersionId(request.getTargetPlanVersionId() != null ? request.getTargetPlanVersionId() : targetPlan.getActiveVersionId());
        subscription.setCurrentPrice(calc.getTargetPlanPrice());
        subscription.setBillingInterval(targetPlan.getBillingInterval());
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscriptionRepository.save(subscription);

        // Record operation
        String opKey = "PCO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        PlanChangeOperationEntity operation = PlanChangeOperationEntity.builder()
                .operationKey(opKey)
                .subscriptionId(subscription.getId())
                .billingAccountId(subscription.getBillingAccountId())
                .companyId(subscription.getCompanyId())
                .userId(subscription.getUserId())
                .previousPlanId(currentPlan != null ? currentPlan.getId() : subscription.getPlanId())
                .previousPlanVersionId(subscription.getPlanVersionId())
                .targetPlanId(targetPlan.getId())
                .targetPlanVersionId(request.getTargetPlanVersionId() != null ? request.getTargetPlanVersionId() : targetPlan.getActiveVersionId())
                .changeType(calc.getChangeType())
                .changeTiming(calc.getTiming())
                .status(PlanChangeStatus.COMPLETED)
                .currency(calc.getCurrency())
                .previousPlanPrice(calc.getCurrentPlanPrice())
                .targetPlanPrice(calc.getTargetPlanPrice())
                .proratedUnusedAmount(calc.getProratedUnusedAmount())
                .proratedChargeAmount(calc.getProratedChargeAmount())
                .netAmountDue(calc.getNetAmountDue())
                .creditAmount(calc.getCreditAmount())
                .periodStartSnapshot(calc.getCurrentPeriodStart())
                .periodEndSnapshot(calc.getCurrentPeriodEnd())
                .effectiveDate(calc.getEffectiveDate())
                .providerPaymentId(request.getProviderPaymentId())
                .transactionId(txId)
                .invoiceId(invId)
                .idempotencyKey(request.getIdempotencyKey())
                .initiatedBy(actorEmail)
                .completedAt(now)
                .build();

        PlanChangeOperationEntity savedOp = planChangeOperationRepository.save(operation);

        // Synchronize entitlements immediately
        if (entitlementProvisioningService != null) {
            try {
                entitlementProvisioningService.onSubscriptionUpgradedOrDowngraded(
                        subscription,
                        targetPlan.getId(),
                        subscription.getPlanVersionId(),
                        savedOp.getOperationKey()
                );
            } catch (Exception ex) {
                log.warn("Failed to synchronize entitlements for subscription {} upgrade: {}", subscription.getId(), ex.getMessage());
            }
        }

        // Dispatch notification
        if (notificationService != null) {
            try {
                notificationService.sendSubscriptionUpdatedNotification(
                        subscription,
                        currentPlan != null ? currentPlan.getName() : "Previous Plan",
                        targetPlan.getName()
                );
            } catch (Exception ex) {
                log.warn("Failed to send subscription updated notification for subscription {}: {}", subscription.getId(), ex.getMessage());
            }
        }

        if (outboxService != null) {
            try {
                outboxService.publishSubscriptionPlanChanged(
                        subscription,
                        currentPlan != null ? currentPlan.getId() : null,
                        targetPlan.getId(),
                        currentPlan != null ? currentPlan.getCode() : null,
                        targetPlan.getCode(),
                        BigDecimal.ZERO,
                        "CUSTOMER"
                );
            } catch (Exception ex) {
                log.warn("Failed to publish subscription plan change outbox event: {}", ex.getMessage());
            }
        }

        logAudit(actorEmail, "EXECUTE_PLAN_CHANGE", "Subscription", subscription.getId().toString(),
                String.format("Executed %s to %s with net due %s %s and credit %s",
                        calc.getChangeType(), targetPlan.getName(), calc.getNetAmountDue(), calc.getCurrency(), calc.getCreditAmount()));

        return toResultDto(savedOp, "Plan change successfully executed immediately");
    }

    @Override
    @Transactional(readOnly = true)
    public PlanChangeResultDto getPendingPlanChange(Long subscriptionId, Authentication auth) {
        SubscriptionEntity subscription = findSubscriptionOrThrow(subscriptionId);
        ownershipGuard.verifySubscriptionAccess(subscription);

        if (subscription.getPendingPlanId() == null) {
            return null;
        }

        if (subscription.getPendingPlanChangeOperationId() != null) {
            return planChangeOperationRepository.findById(subscription.getPendingPlanChangeOperationId())
                    .map(op -> toResultDto(op, "Pending scheduled plan change"))
                    .orElse(null);
        }

        return null;
    }

    @Override
    @Transactional
    public PlanChangeResultDto cancelPendingPlanChange(Long subscriptionId, Authentication auth) {
        SubscriptionEntity subscription = findSubscriptionOrThrow(subscriptionId);
        ownershipGuard.verifySubscriptionAccess(subscription);

        if (subscription.getPendingPlanId() == null) {
            throw new PlanChangeValidationException("Subscription has no pending plan change to cancel");
        }

        Long opId = subscription.getPendingPlanChangeOperationId();
        PlanChangeOperationEntity op = null;
        if (opId != null) {
            op = planChangeOperationRepository.findById(opId).orElse(null);
            if (op != null) {
                op.setStatus(PlanChangeStatus.CANCELED);
                op = planChangeOperationRepository.save(op);
            }
        }

        subscription.setPendingPlanId(null);
        subscription.setPendingPlanVersionId(null);
        subscription.setPendingPlanChangeOperationId(null);
        subscription.setPendingPlanEffectiveDate(null);
        subscriptionRepository.save(subscription);

        User actor = ownershipGuard.resolvePrincipal(auth);
        String actorEmail = actor != null ? actor.getEmail() : "system@hyrrapp.com";

        logAudit(actorEmail, "CANCEL_PLAN_CHANGE", "Subscription", subscription.getId().toString(),
                "Canceled pending scheduled plan change");

        return op != null ? toResultDto(op, "Pending plan change canceled") : null;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanChangeResultDto> listPlanChangeHistory(Long subscriptionId, Authentication auth) {
        SubscriptionEntity subscription = findSubscriptionOrThrow(subscriptionId);
        ownershipGuard.verifySubscriptionAccess(subscription);

        return planChangeOperationRepository.findBySubscriptionIdOrderByCreatedAtDesc(subscriptionId)
                .stream()
                .map(op -> toResultDto(op, null))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public PlanChangeResultDto applyScheduledPlanChange(Long subscriptionId) {
        SubscriptionEntity subscription = findSubscriptionOrThrow(subscriptionId);

        if (subscription.getPendingPlanId() == null) {
            log.info("No pending plan change to apply for subscription {}", subscriptionId);
            return null;
        }

        SubscriptionPlanEntity targetPlan = planRepository.findById(subscription.getPendingPlanId())
                .orElseThrow(() -> new PlanChangeValidationException("Target plan not found for scheduled change: " + subscription.getPendingPlanId()));

        Long opId = subscription.getPendingPlanChangeOperationId();
        PlanChangeOperationEntity op = null;
        if (opId != null) {
            op = planChangeOperationRepository.findById(opId).orElse(null);
        }

        LocalDateTime now = LocalDateTime.now();
        BigDecimal targetPrice = resolveTargetPrice(targetPlan, subscription.getCurrency(), now);

        SubscriptionPlanEntity oldPlan = planRepository.findById(subscription.getPlanId()).orElse(null);
        String oldPlanName = oldPlan != null ? oldPlan.getName() : "Previous Plan";

        subscription.setPlanId(targetPlan.getId());
        subscription.setPlanVersionId(subscription.getPendingPlanVersionId());
        subscription.setCurrentPrice(targetPrice);
        subscription.setBillingInterval(targetPlan.getBillingInterval());
        subscription.setStatus(SubscriptionStatus.ACTIVE);

        // Clear pending fields
        subscription.setPendingPlanId(null);
        subscription.setPendingPlanVersionId(null);
        subscription.setPendingPlanChangeOperationId(null);
        subscription.setPendingPlanEffectiveDate(null);
        SubscriptionEntity savedSub = subscriptionRepository.save(subscription);

        if (op != null) {
            op.setStatus(PlanChangeStatus.COMPLETED);
            op.setCompletedAt(now);
            op = planChangeOperationRepository.save(op);
        }

        String opRef = op != null ? op.getOperationKey() : "SCHED_PC_" + subscription.getId();

        // Synchronize entitlements at scheduled renewal boundary
        if (entitlementProvisioningService != null) {
            try {
                entitlementProvisioningService.onSubscriptionUpgradedOrDowngraded(
                        savedSub,
                        targetPlan.getId(),
                        savedSub.getPlanVersionId(),
                        opRef
                );
            } catch (Exception ex) {
                log.warn("Failed to synchronize entitlements for scheduled plan change on subscription {}: {}", savedSub.getId(), ex.getMessage());
            }
        }

        // Dispatch notification
        if (notificationService != null) {
            try {
                notificationService.sendSubscriptionUpdatedNotification(
                        savedSub,
                        oldPlanName,
                        targetPlan.getName()
                );
            } catch (Exception ex) {
                log.warn("Failed to send scheduled plan update notification: {}", ex.getMessage());
            }
        }

        if (outboxService != null) {
            try {
                outboxService.publishSubscriptionPlanChanged(
                        savedSub,
                        subscription.getPlanId(),
                        targetPlan.getId(),
                        oldPlanName,
                        targetPlan.getCode(),
                        BigDecimal.ZERO,
                        "SCHEDULER"
                );
            } catch (Exception ex) {
                log.warn("Failed to publish scheduled plan change outbox event: {}", ex.getMessage());
            }
        }

        logAudit("renewal-scheduler@hyrrapp.com", "APPLY_SCHEDULED_PLAN_CHANGE", "Subscription", subscription.getId().toString(),
                "Applied scheduled plan change to " + targetPlan.getName());

        return op != null ? toResultDto(op, "Scheduled plan change activated at renewal boundary") : null;
    }

    @Override
    @Transactional
    public PlanChangeResultDto adminChangePlan(Long subscriptionId, Long newPlanId, boolean immediate, String providerPaymentId, String actorEmail) {
        SubscriptionEntity subscription = findSubscriptionOrThrow(subscriptionId);
        SubscriptionPlanEntity targetPlan = planRepository.findById(newPlanId)
                .orElseThrow(() -> new PlanChangeValidationException("Target plan not found with ID: " + newPlanId));

        ConfirmPlanChangeRequest request = ConfirmPlanChangeRequest.builder()
                .targetPlanId(newPlanId)
                .timing(immediate ? PlanChangeTiming.IMMEDIATE : PlanChangeTiming.SCHEDULED_AT_RENEWAL)
                .providerPaymentId(providerPaymentId)
                .build();

        SubscriptionPlanEntity currentPlan = planRepository.findById(subscription.getPlanId()).orElse(null);
        LocalDateTime now = LocalDateTime.now();
        BigDecimal targetPrice = resolveTargetPrice(targetPlan, subscription.getCurrency(), now);

        ProrationCalculationResult calc = prorationCalculator.calculate(
                subscription, currentPlan, targetPlan, targetPrice, now, request.getTiming()
        );

        if (calc.getTiming() == PlanChangeTiming.SCHEDULED_AT_RENEWAL) {
            subscription.setPendingPlanId(targetPlan.getId());
            subscription.setPendingPlanVersionId(targetPlan.getActiveVersionId());
            subscription.setPendingPlanEffectiveDate(calc.getEffectiveDate());
            subscriptionRepository.save(subscription);

            String opKey = "PCO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            PlanChangeOperationEntity op = PlanChangeOperationEntity.builder()
                    .operationKey(opKey)
                    .subscriptionId(subscription.getId())
                    .billingAccountId(subscription.getBillingAccountId())
                    .companyId(subscription.getCompanyId())
                    .userId(subscription.getUserId())
                    .previousPlanId(subscription.getPlanId())
                    .targetPlanId(targetPlan.getId())
                    .changeType(calc.getChangeType())
                    .changeTiming(calc.getTiming())
                    .status(PlanChangeStatus.SCHEDULED)
                    .currency(calc.getCurrency())
                    .previousPlanPrice(calc.getCurrentPlanPrice())
                    .targetPlanPrice(calc.getTargetPlanPrice())
                    .effectiveDate(calc.getEffectiveDate())
                    .initiatedBy(actorEmail)
                    .build();
            PlanChangeOperationEntity savedOp = planChangeOperationRepository.save(op);
            subscription.setPendingPlanChangeOperationId(savedOp.getId());
            subscriptionRepository.save(subscription);

            logAudit(actorEmail, "ADMIN_SCHEDULE_PLAN_CHANGE", "Subscription", subscriptionId.toString(),
                    "Admin scheduled plan change to " + targetPlan.getName());
            return toResultDto(savedOp, "Admin scheduled plan change successfully");
        }

        // Immediate admin change
        Long txId = null;
        Long invId = null;
        if (calc.isPaymentRequired() && providerPaymentId != null && !providerPaymentId.isBlank()) {
            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .transactionNo("TX-ADMIN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .customerId(subscription.getCompanyId() != null ? subscription.getCompanyId() : subscription.getUserId())
                    .customerType(subscription.getSubscriberType())
                    .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                    .planId(targetPlan.getId())
                    .amount(calc.getNetAmountDue())
                    .currency(calc.getCurrency())
                    .provider(PaymentProviderType.MANUAL)
                    .providerPaymentId(providerPaymentId)
                    .status(TransactionStatus.SUCCEEDED)
                    .build();
            PaymentTransactionEntity savedTx = paymentTransactionRepository.save(tx);
            txId = savedTx.getId();

            InvoiceEntity inv = InvoiceEntity.builder()
                    .invoiceNumber("INV-ADMIN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .billingAccountId(subscription.getBillingAccountId())
                    .subscriptionId(subscription.getId())
                    .transactionId(savedTx.getId())
                    .companyId(subscription.getCompanyId())
                    .userId(subscription.getUserId())
                    .customerName("Admin Action")
                    .customerEmail(actorEmail)
                    .invoiceDate(now)
                    .subtotal(calc.getNetAmountDue())
                    .totalAmount(calc.getNetAmountDue())
                    .currency(calc.getCurrency())
                    .status(InvoiceStatus.PAID)
                    .build();
            InvoiceEntity savedInv = invoiceRepository.save(inv);
            invId = savedInv.getId();
        }

        SubscriptionPlanEntity oldPlan = planRepository.findById(subscription.getPlanId()).orElse(null);
        String oldPlanName = oldPlan != null ? oldPlan.getName() : "Previous Plan";

        subscription.setPlanId(targetPlan.getId());
        subscription.setPlanVersionId(targetPlan.getActiveVersionId());
        subscription.setCurrentPrice(calc.getTargetPlanPrice());
        subscription.setBillingInterval(targetPlan.getBillingInterval());
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        SubscriptionEntity savedSub = subscriptionRepository.save(subscription);

        PlanChangeOperationEntity op = PlanChangeOperationEntity.builder()
                .operationKey("PCO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .subscriptionId(subscription.getId())
                .billingAccountId(subscription.getBillingAccountId())
                .companyId(subscription.getCompanyId())
                .userId(subscription.getUserId())
                .previousPlanId(currentPlan != null ? currentPlan.getId() : subscription.getPlanId())
                .targetPlanId(targetPlan.getId())
                .changeType(calc.getChangeType())
                .changeTiming(calc.getTiming())
                .status(PlanChangeStatus.COMPLETED)
                .currency(calc.getCurrency())
                .previousPlanPrice(calc.getCurrentPlanPrice())
                .targetPlanPrice(calc.getTargetPlanPrice())
                .proratedUnusedAmount(calc.getProratedUnusedAmount())
                .proratedChargeAmount(calc.getProratedChargeAmount())
                .netAmountDue(calc.getNetAmountDue())
                .creditAmount(calc.getCreditAmount())
                .effectiveDate(calc.getEffectiveDate())
                .providerPaymentId(providerPaymentId)
                .transactionId(txId)
                .invoiceId(invId)
                .initiatedBy(actorEmail)
                .completedAt(now)
                .build();
        PlanChangeOperationEntity savedOp = planChangeOperationRepository.save(op);

        if (entitlementProvisioningService != null) {
            try {
                entitlementProvisioningService.onSubscriptionUpgradedOrDowngraded(
                        savedSub,
                        targetPlan.getId(),
                        savedSub.getPlanVersionId(),
                        savedOp.getOperationKey()
                );
            } catch (Exception ex) {
                log.warn("Failed to synchronize entitlements for admin plan change on subscription {}: {}", savedSub.getId(), ex.getMessage());
            }
        }

        if (notificationService != null) {
            try {
                notificationService.sendSubscriptionUpdatedNotification(
                        savedSub,
                        oldPlanName,
                        targetPlan.getName()
                );
            } catch (Exception ex) {
                log.warn("Failed to send plan update notification for admin plan change: {}", ex.getMessage());
            }
        }

        if (outboxService != null) {
            try {
                outboxService.publishSubscriptionPlanChanged(
                        savedSub,
                        subscription.getPlanId(),
                        targetPlan.getId(),
                        oldPlanName,
                        targetPlan.getCode(),
                        BigDecimal.ZERO,
                        actorEmail != null ? actorEmail : "ADMIN"
                );
            } catch (Exception ex) {
                log.warn("Failed to publish admin plan change outbox event: {}", ex.getMessage());
            }
        }

        logAudit(actorEmail, "ADMIN_CHANGE_PLAN", "Subscription", subscriptionId.toString(),
                "Admin changed plan to " + targetPlan.getName() + " (Immediate: true)");

        return toResultDto(savedOp, "Admin plan change executed successfully");
    }

    private BigDecimal resolveTargetPrice(SubscriptionPlanEntity targetPlan, String currency, LocalDateTime now) {
        PlanPriceSnapshot snapshot = pricingEngineService.resolvePrice(
                targetPlan.getId(), now, currency, targetPlan.getBillingInterval()
        );
        return snapshot != null && snapshot.getAmount() != null
                ? snapshot.getAmount()
                : targetPlan.getPrice();
    }

    private SubscriptionEntity findSubscriptionOrThrow(Long subscriptionId) {
        return subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new PlanChangeValidationException("Subscription not found with ID: " + subscriptionId));
    }

    private PlanChangeResultDto toResultDto(PlanChangeOperationEntity op, String message) {
        String targetName = planRepository.findById(op.getTargetPlanId())
                .map(SubscriptionPlanEntity::getName)
                .orElse("Target Plan");

        return PlanChangeResultDto.builder()
                .operationKey(op.getOperationKey())
                .subscriptionId(op.getSubscriptionId())
                .previousPlanId(op.getPreviousPlanId())
                .targetPlanId(op.getTargetPlanId())
                .targetPlanName(targetName)
                .changeType(op.getChangeType())
                .changeTiming(op.getChangeTiming())
                .status(op.getStatus())
                .currency(op.getCurrency())
                .previousPlanPrice(op.getPreviousPlanPrice())
                .targetPlanPrice(op.getTargetPlanPrice())
                .proratedUnusedAmount(op.getProratedUnusedAmount())
                .proratedChargeAmount(op.getProratedChargeAmount())
                .netAmountDue(op.getNetAmountDue())
                .creditAmount(op.getCreditAmount())
                .effectiveDate(op.getEffectiveDate())
                .transactionId(op.getTransactionId())
                .invoiceId(op.getInvoiceId())
                .completedAt(op.getCompletedAt())
                .message(message)
                .build();
    }

    private void logAudit(String actor, String action, String targetEntity, String targetEntityId, String details) {
        try {
            BillingAuditLogEntity audit = BillingAuditLogEntity.builder()
                    .actorEmail(actor)
                    .action(action)
                    .targetEntity(targetEntity)
                    .targetEntityId(targetEntityId)
                    .safeSummary(details)
                    .outcome("SUCCESS")
                    .severity("INFO")
                    .build();
            auditLogRepository.save(audit);
        } catch (Exception ex) {
            log.warn("Failed to write plan change audit log: {}", ex.getMessage());
        }
    }
}
