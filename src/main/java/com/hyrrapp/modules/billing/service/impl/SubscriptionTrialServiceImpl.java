package com.hyrrapp.modules.billing.service.impl;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.DuplicateTrialException;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.domain.exception.TrialConversionException;
import com.hyrrapp.modules.billing.domain.exception.TrialIneligibleException;
import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.domain.model.TrialEligibilityReason;
import com.hyrrapp.modules.billing.domain.service.BillingScheduleCalculator;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.BillingAccountService;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.billing.service.SubscriptionTrialService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionTrialServiceImpl implements SubscriptionTrialService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final BillingTrialHistoryRepository trialHistoryRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final BillingAccountService billingAccountService;
    private final PaymentTransactionRepository transactionRepository;
    private final InvoiceRepository invoiceRepository;
    private final BillingAuditLogRepository auditLogRepository;
    private final PricingEngineService pricingEngineService;
    private final BillingOwnershipGuard ownershipGuard;
    private final CompanyMemberRepository companyMemberRepository;
    private final BillingScheduleCalculator scheduleCalculator;

    @Override
    @Transactional(readOnly = true)
    public TrialEligibilityDto evaluateEligibility(Long planId, Authentication auth) {
        User actor = ownershipGuard.resolvePrincipal(auth);
        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Plan not found: " + planId));

        if (plan.getTrialPeriodDays() == null || plan.getTrialPeriodDays() <= 0) {
            return TrialEligibilityDto.builder()
                    .eligible(false)
                    .reason(TrialEligibilityReason.PLAN_DOES_NOT_SUPPORT_TRIAL)
                    .message("Selected plan does not offer a free trial period")
                    .planId(plan.getId())
                    .planName(plan.getName())
                    .build();
        }

        boolean isCompanyPlan = plan.getAudience() == PlanAudience.COMPANY;

        if (isCompanyPlan) {
            Long companyId = resolveCompanyIdForUser(actor.getId());
            if (companyId == null) {
                return TrialEligibilityDto.builder()
                        .eligible(false)
                        .reason(TrialEligibilityReason.INCOMPATIBLE_AUDIENCE)
                        .message("Company plans require membership in an active company")
                        .planId(plan.getId())
                        .planName(plan.getName())
                        .build();
            }

            CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, actor.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .orElse(null);

            if (member == null || (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN)) {
                return TrialEligibilityDto.builder()
                        .eligible(false)
                        .reason(TrialEligibilityReason.UNAUTHORIZED)
                        .message("Only Company Owners or Admins are authorized to evaluate or start company trials")
                        .planId(plan.getId())
                        .planName(plan.getName())
                        .build();
            }

            if (trialHistoryRepository.existsByCompanyId(companyId)) {
                return TrialEligibilityDto.builder()
                        .eligible(false)
                        .reason(TrialEligibilityReason.TRIAL_ALREADY_CONSUMED)
                        .message("This company has already consumed its permitted trial period")
                        .planId(plan.getId())
                        .planName(plan.getName())
                        .build();
            }

            Optional<SubscriptionEntity> existing = subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE);
            if (existing.isPresent()) {
                return TrialEligibilityDto.builder()
                        .eligible(false)
                        .reason(TrialEligibilityReason.ACTIVE_SUBSCRIPTION_EXISTS)
                        .message("Company already holds an active paid subscription")
                        .planId(plan.getId())
                        .planName(plan.getName())
                        .build();
            }

            LocalDateTime now = LocalDateTime.now();
            return TrialEligibilityDto.builder()
                    .eligible(true)
                    .reason(TrialEligibilityReason.ELIGIBLE)
                    .message("Company is eligible for a " + plan.getTrialPeriodDays() + "-day free trial")
                    .trialPeriodDays(plan.getTrialPeriodDays())
                    .expectedTrialStartDate(now)
                    .expectedTrialEndDate(now.plusDays(plan.getTrialPeriodDays()))
                    .planId(plan.getId())
                    .planName(plan.getName())
                    .audience(plan.getAudience().name())
                    .build();

        } else {
            // Individual / Candidate plan
            if (trialHistoryRepository.existsByUserId(actor.getId())) {
                return TrialEligibilityDto.builder()
                        .eligible(false)
                        .reason(TrialEligibilityReason.TRIAL_ALREADY_CONSUMED)
                        .message("You have already consumed your permitted trial period")
                        .planId(plan.getId())
                        .planName(plan.getName())
                        .build();
            }

            Optional<SubscriptionEntity> existing = subscriptionRepository.findByUserIdAndStatus(actor.getId(), SubscriptionStatus.ACTIVE);
            if (existing.isPresent()) {
                return TrialEligibilityDto.builder()
                        .eligible(false)
                        .reason(TrialEligibilityReason.ACTIVE_SUBSCRIPTION_EXISTS)
                        .message("You already hold an active subscription")
                        .planId(plan.getId())
                        .planName(plan.getName())
                        .build();
            }

            LocalDateTime now = LocalDateTime.now();
            return TrialEligibilityDto.builder()
                    .eligible(true)
                    .reason(TrialEligibilityReason.ELIGIBLE)
                    .message("You are eligible for a " + plan.getTrialPeriodDays() + "-day free trial")
                    .trialPeriodDays(plan.getTrialPeriodDays())
                    .expectedTrialStartDate(now)
                    .expectedTrialEndDate(now.plusDays(plan.getTrialPeriodDays()))
                    .planId(plan.getId())
                    .planName(plan.getName())
                    .audience(plan.getAudience().name())
                    .build();
        }
    }

    @Override
    @Transactional
    public TrialStatusDto startTrial(StartTrialRequest request, Authentication auth) {
        TrialEligibilityDto eligibility = evaluateEligibility(request.getPlanId(), auth);
        if (!eligibility.isEligible()) {
            throw new TrialIneligibleException("Cannot start trial: " + eligibility.getMessage() + " (Reason: " + eligibility.getReason() + ")");
        }

        User actor = ownershipGuard.resolvePrincipal(auth);
        SubscriptionPlanEntity plan = planRepository.findById(request.getPlanId())
                .orElseThrow(() -> new IllegalArgumentException("Plan not found: " + request.getPlanId()));

        boolean isCompany = plan.getAudience() == PlanAudience.COMPANY;
        Long companyId = isCompany ? resolveCompanyIdForUser(actor.getId()) : null;
        Long userId = isCompany ? null : actor.getId();

        BillingAccountEntity billingAccount = resolveOrCreateBillingAccount(actor, isCompany, companyId, request.getBillingAccountId());

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime trialEnd = now.plusDays(plan.getTrialPeriodDays());

        SubscriptionEntity subscription = SubscriptionEntity.builder()
                .userId(userId)
                .companyId(companyId)
                .billingAccountId(billingAccount.getId())
                .planId(plan.getId())
                .planVersionId(request.getPlanVersionId())
                .subscriberType(plan.getAudience())
                .status(SubscriptionStatus.TRIALING)
                .billingInterval(plan.getBillingInterval() != null ? plan.getBillingInterval() : BillingInterval.MONTHLY)
                .intervalUnit(plan.getBillingInterval() != null ? plan.getBillingInterval().getUnit() : null)
                .intervalCount(plan.getBillingInterval() != null ? plan.getBillingInterval().getCount() : 1)
                .billingAnchorDay(trialEnd.getDayOfMonth())
                .currentPrice(BigDecimal.ZERO)
                .currency(plan.getCurrency() != null ? plan.getCurrency() : "INR")
                .startDate(now)
                .trialExpirationDate(trialEnd)
                .nextBillingDate(trialEnd)
                .currentPeriodStart(now)
                .currentPeriodEnd(trialEnd)
                .paymentStatus("TRIAL")
                .autoRenew(true)
                .build();

        SubscriptionEntity savedSub = subscriptionRepository.save(subscription);

        BillingTrialHistoryEntity trialHistory = BillingTrialHistoryEntity.builder()
                .billingAccountId(billingAccount.getId())
                .userId(userId)
                .companyId(companyId)
                .subscriptionId(savedSub.getId())
                .planId(plan.getId())
                .planVersionId(request.getPlanVersionId())
                .trialStartDate(now)
                .trialEndDate(trialEnd)
                .status(TrialStatus.ACTIVE)
                .build();

        try {
            trialHistoryRepository.save(trialHistory);
        } catch (DataIntegrityViolationException ex) {
            log.warn("Concurrent duplicate trial prevention triggered for actor {} / company {}", actor.getEmail(), companyId);
            throw new DuplicateTrialException("Trial has already been consumed for this account");
        }

        logAudit(actor.getEmail(), "START_TRIAL", "Subscription", savedSub.getId().toString(),
                "Started " + plan.getTrialPeriodDays() + "-day trial for plan " + plan.getCode() + " ending at " + trialEnd);

        return toTrialStatusDto(savedSub, plan, trialHistory);
    }

    @Override
    @Transactional(readOnly = true)
    public TrialStatusDto getCurrentTrialStatus(Authentication auth) {
        User actor = ownershipGuard.resolvePrincipal(auth);
        Long companyId = resolveCompanyIdForUser(actor.getId());

        Optional<BillingTrialHistoryEntity> historyOpt = (companyId != null)
                ? trialHistoryRepository.findByCompanyId(companyId)
                : trialHistoryRepository.findByUserId(actor.getId());

        if (historyOpt.isEmpty()) {
            return null;
        }

        BillingTrialHistoryEntity history = historyOpt.get();
        SubscriptionEntity subscription = subscriptionRepository.findById(history.getSubscriptionId()).orElse(null);
        SubscriptionPlanEntity plan = planRepository.findById(history.getPlanId()).orElse(null);

        return toTrialStatusDto(subscription, plan, history);
    }

    @Override
    @Transactional(readOnly = true)
    public TrialStatusDto getTrialStatus(Long subscriptionId, Authentication auth) {
        SubscriptionEntity subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subscriptionId));

        ownershipGuard.verifySubscriptionAccess(subscription);

        SubscriptionPlanEntity plan = planRepository.findById(subscription.getPlanId()).orElse(null);
        BillingTrialHistoryEntity history = trialHistoryRepository.findBySubscriptionId(subscriptionId).orElse(null);

        return toTrialStatusDto(subscription, plan, history);
    }

    @Override
    @Transactional
    public TrialConversionResultDto convertTrialToPaid(ConvertTrialRequest request, Authentication auth) {
        SubscriptionEntity subscription = subscriptionRepository.findById(request.getSubscriptionId())
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + request.getSubscriptionId()));

        ownershipGuard.verifySubscriptionAccess(subscription);

        if (subscription.getStatus() == SubscriptionStatus.ACTIVE && "PAID".equalsIgnoreCase(subscription.getPaymentStatus())) {
            throw new TrialConversionException("Subscription is already active and paid");
        }

        if (subscription.getStatus() != SubscriptionStatus.TRIALING && subscription.getStatus() != SubscriptionStatus.EXPIRED) {
            throw new TrialConversionException("Only trialing or expired trial subscriptions can be converted. Current status: " + subscription.getStatus());
        }

        if (request.getProviderPaymentId() == null || request.getProviderPaymentId().isBlank()) {
            throw new TrialConversionException("Verified payment confirmation is required to convert a trial subscription");
        }

        PlanPriceSnapshot priceSnapshot = pricingEngineService.resolvePrice(
                subscription.getPlanId(),
                LocalDateTime.now(),
                subscription.getCurrency(),
                subscription.getBillingInterval()
        );

        BigDecimal chargeAmount = priceSnapshot != null ? priceSnapshot.getAmount() : subscription.getCurrentPrice();
        String currency = subscription.getCurrency();

        LocalDateTime now = LocalDateTime.now();
        String txNo = "TX-CONV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        User actor = ownershipGuard.resolvePrincipal(auth);

        PaymentTransactionEntity transaction = PaymentTransactionEntity.builder()
                .transactionNo(txNo)
                .customerId(subscription.getCompanyId() != null ? subscription.getCompanyId() : subscription.getUserId())
                .customerType(subscription.getSubscriberType())
                .customerName(actor != null ? actor.getEmail() : "Customer")
                .customerEmail(actor != null ? actor.getEmail() : "billing@hyrrapp.com")
                .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                .planId(subscription.getPlanId())
                .amount(chargeAmount)
                .currency(currency)
                .provider(PaymentProviderType.RAZORPAY)
                .providerOrderId(request.getProviderOrderId() != null ? request.getProviderOrderId() : "order_conv_" + subscription.getId())
                .providerPaymentId(request.getProviderPaymentId())
                .status(TransactionStatus.SUCCEEDED)
                .createdAt(now)
                .build();

        PaymentTransactionEntity savedTx = transactionRepository.save(transaction);

        // Record official invoice
        InvoiceEntity invoice = InvoiceEntity.builder()
                .invoiceNumber("INV-CONV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .subscriptionId(subscription.getId())
                .billingAccountId(subscription.getBillingAccountId())
                .companyId(subscription.getCompanyId())
                .userId(subscription.getUserId())
                .customerName(actor != null ? actor.getEmail() : "Customer")
                .customerEmail(actor != null ? actor.getEmail() : "billing@hyrrapp.com")
                .subtotal(chargeAmount)
                .totalAmount(chargeAmount)
                .currency(currency)
                .status(InvoiceStatus.PAID)
                .paymentStatus("PAID")
                .invoiceDate(now)
                .dueDate(now)
                .build();
        invoiceRepository.save(invoice);

        // Advance subscription to ACTIVE paid
        int anchorDay = subscription.getEffectiveAnchorDay();
        LocalDateTime nextPeriodEnd = scheduleCalculator.calculateNextPeriodEnd(
                now,
                anchorDay,
                subscription.getEffectiveIntervalUnit(),
                subscription.getEffectiveIntervalCount()
        );

        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setPaymentStatus("PAID");
        subscription.setCurrentPrice(chargeAmount);
        subscription.setCurrentPeriodStart(now);
        subscription.setCurrentPeriodEnd(nextPeriodEnd);
        subscription.setNextBillingDate(nextPeriodEnd);
        subscription.setRenewalDate(nextPeriodEnd);
        subscription.setLastSuccessfulRenewalDate(now);
        subscription.setAutoRenew(true);
        subscriptionRepository.save(subscription);

        // Update trial history
        trialHistoryRepository.findBySubscriptionId(subscription.getId()).ifPresent(history -> {
            history.setStatus(TrialStatus.CONVERTED);
            history.setConvertedAt(now);
            history.setConvertedTransactionId(savedTx.getTransactionNo());
            trialHistoryRepository.save(history);
        });

        String actorEmail = auth != null ? auth.getName() : "system";
        logAudit(actorEmail, "CONVERT_TRIAL", "Subscription", subscription.getId().toString(),
                "Converted trial to active paid plan via transaction " + txNo + " amount: " + chargeAmount + " " + currency);

        return TrialConversionResultDto.builder()
                .subscriptionId(subscription.getId())
                .status(subscription.getStatus())
                .transactionNo(savedTx.getTransactionNo())
                .amountPaid(chargeAmount)
                .currency(currency)
                .paidPeriodStart(now)
                .paidPeriodEnd(nextPeriodEnd)
                .success(true)
                .message("Trial successfully converted to paid subscription")
                .build();
    }

    @Override
    @Transactional
    public TrialStatusDto cancelTrial(Long subscriptionId, Authentication auth) {
        SubscriptionEntity subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subscriptionId));

        ownershipGuard.verifySubscriptionAccess(subscription);

        if (subscription.getStatus() != SubscriptionStatus.TRIALING) {
            throw new IllegalStateException("Only active trialing subscriptions can be canceled via trial cancellation");
        }

        LocalDateTime now = LocalDateTime.now();
        subscription.setStatus(SubscriptionStatus.CANCELED);
        subscription.setCanceledAt(now);
        subscription.setCancellationReason("Customer canceled trial");
        SubscriptionEntity saved = subscriptionRepository.save(subscription);

        trialHistoryRepository.findBySubscriptionId(subscription.getId()).ifPresent(history -> {
            history.setStatus(TrialStatus.CANCELED);
            trialHistoryRepository.save(history);
        });

        SubscriptionPlanEntity plan = planRepository.findById(subscription.getPlanId()).orElse(null);
        String actorEmail = auth != null ? auth.getName() : "system";
        logAudit(actorEmail, "CANCEL_TRIAL", "Subscription", subscription.getId().toString(), "Canceled active trial");

        return toTrialStatusDto(saved, plan, null);
    }

    @Override
    @Transactional
    public int processExpiredTrials() {
        LocalDateTime now = LocalDateTime.now();
        List<SubscriptionEntity> expiredSubs = subscriptionRepository.findByNextBillingDateBeforeAndStatusIn(
                now, List.of(SubscriptionStatus.TRIALING));

        int count = 0;
        for (SubscriptionEntity sub : expiredSubs) {
            sub.setStatus(SubscriptionStatus.EXPIRED);
            subscriptionRepository.save(sub);

            trialHistoryRepository.findBySubscriptionId(sub.getId()).ifPresent(history -> {
                history.setStatus(TrialStatus.EXPIRED);
                trialHistoryRepository.save(history);
            });

            logAudit("SYSTEM", "EXPIRE_TRIAL", "Subscription", sub.getId().toString(),
                    "Trial reached expiration boundary at " + sub.getTrialExpirationDate() + ". Revoked trial access.");
            count++;
        }
        return count;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BillingTrialHistoryEntity> getTrialHistory(Pageable pageable) {
        return trialHistoryRepository.findAllByOrderByCreatedAtDesc(pageable);
    }

    private Long resolveCompanyIdForUser(Long userId) {
        return companyMemberRepository.findByUserId(userId)
                .stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .map(m -> m.getCompany().getId())
                .findFirst()
                .orElse(null);
    }

    private BillingAccountEntity resolveOrCreateBillingAccount(User actor, boolean isCompany, Long companyId, Long requestedAccountId) {
        if (requestedAccountId != null) {
            return billingAccountRepository.findById(requestedAccountId)
                    .orElseThrow(() -> new IllegalArgumentException("Billing account not found: " + requestedAccountId));
        }

        if (isCompany && companyId != null) {
            return billingAccountRepository.findByCompanyIdAndAccountType(companyId, BillingAccountType.COMPANY)
                    .orElseGet(() -> {
                        BillingAccountDto dto = billingAccountService.getOrCreateCompanyAccount(companyId, actor.getEmail());
                        return billingAccountRepository.findById(dto.getId()).orElseThrow();
                    });
        } else {
            return billingAccountRepository.findByUserIdAndAccountType(actor.getId(), BillingAccountType.INDIVIDUAL)
                    .orElseGet(() -> {
                        BillingAccountDto dto = billingAccountService.getOrCreateIndividualAccount(actor.getId(), actor.getEmail());
                        return billingAccountRepository.findById(dto.getId()).orElseThrow();
                    });
        }
    }

    private TrialStatusDto toTrialStatusDto(SubscriptionEntity sub, SubscriptionPlanEntity plan, BillingTrialHistoryEntity history) {
        if (sub == null) {
            return null;
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime end = sub.getTrialExpirationDate() != null ? sub.getTrialExpirationDate() : sub.getCurrentPeriodEnd();
        long remaining = (end != null && end.isAfter(now)) ? ChronoUnit.DAYS.between(now, end) : 0L;
        boolean isExpired = sub.getStatus() == SubscriptionStatus.EXPIRED || (end != null && now.isAfter(end));
        boolean isConverted = sub.getStatus() == SubscriptionStatus.ACTIVE && "PAID".equalsIgnoreCase(sub.getPaymentStatus());

        TrialStatus status = history != null ? history.getStatus() : (isConverted ? TrialStatus.CONVERTED : (isExpired ? TrialStatus.EXPIRED : TrialStatus.ACTIVE));

        return TrialStatusDto.builder()
                .subscriptionId(sub.getId())
                .billingAccountId(sub.getBillingAccountId())
                .companyId(sub.getCompanyId())
                .userId(sub.getUserId())
                .planId(sub.getPlanId())
                .planName(plan != null ? plan.getName() : "Plan #" + sub.getPlanId())
                .trialStatus(status)
                .trialStartDate(sub.getStartDate())
                .trialEndDate(end)
                .remainingDays(remaining)
                .expired(isExpired)
                .converted(isConverted)
                .regularPlanPrice(plan != null ? plan.getPrice() : sub.getCurrentPrice())
                .currency(sub.getCurrency())
                .build();
    }

    private void logAudit(String actor, String action, String targetType, String targetId, String details) {
        try {
            BillingAuditLogEntity audit = BillingAuditLogEntity.builder()
                    .actorEmail(actor != null ? actor : "system")
                    .action(action)
                    .targetEntity(targetType)
                    .targetEntityId(targetId)
                    .safeSummary(details)
                    .ipAddress("127.0.0.1")
                    .createdAt(LocalDateTime.now())
                    .build();
            auditLogRepository.save(audit);
        } catch (Exception e) {
            log.warn("Failed to persist billing audit log for trial action: {}", action, e);
        }
    }
}
