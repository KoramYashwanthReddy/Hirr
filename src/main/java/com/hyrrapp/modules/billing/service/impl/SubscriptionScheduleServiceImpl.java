package com.hyrrapp.modules.billing.service.impl;

import com.hyrrapp.modules.billing.domain.exception.InvalidScheduleTransitionException;
import com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit;
import com.hyrrapp.modules.billing.domain.model.BillingScheduleConfiguration;
import com.hyrrapp.modules.billing.domain.service.BillingScheduleCalculator;
import com.hyrrapp.modules.billing.dto.SchedulePreviewDto;
import com.hyrrapp.modules.billing.dto.SubscriptionScheduleDto;
import com.hyrrapp.modules.billing.dto.UpdateScheduleRequest;
import com.hyrrapp.modules.billing.entity.BillingAuditLogEntity;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.SubscriptionScheduleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionScheduleServiceImpl implements SubscriptionScheduleService {

    private final SubscriptionRepository subscriptionRepository;
    private final BillingScheduleCalculator scheduleCalculator;
    private final BillingOwnershipGuard ownershipGuard;
    private final BillingAuditLogRepository auditLogRepository;

    @Override
    @Transactional(readOnly = true)
    public SubscriptionScheduleDto getSubscriptionSchedule(Long subscriptionId) {
        SubscriptionEntity subscription = findSubscriptionOrThrow(subscriptionId);
        ownershipGuard.verifySubscriptionAccess(subscription);
        return toDto(subscription);
    }

    @Override
    @Transactional(readOnly = true)
    public SchedulePreviewDto previewScheduleChange(Long subscriptionId, BillingIntervalUnit newUnit, int newCount) {
        SubscriptionEntity subscription = findSubscriptionOrThrow(subscriptionId);
        ownershipGuard.verifySubscriptionAccess(subscription);

        BillingScheduleConfiguration newConfig = BillingScheduleConfiguration.of(newUnit, newCount);

        LocalDateTime currentEnd = subscription.getEffectiveCurrentPeriodEnd();
        LocalDateTime proposedStart = currentEnd;
        int anchorDay = subscription.getEffectiveAnchorDay();
        LocalDateTime proposedEnd = scheduleCalculator.calculateNextPeriodEnd(proposedStart, anchorDay, newConfig);

        return SchedulePreviewDto.builder()
                .subscriptionId(subscription.getId())
                .currentIntervalUnit(subscription.getEffectiveIntervalUnit())
                .currentIntervalCount(subscription.getEffectiveIntervalCount())
                .proposedIntervalUnit(newConfig.getUnit())
                .proposedIntervalCount(newConfig.getCount())
                .anchorDay(anchorDay)
                .currentPeriodEnd(currentEnd)
                .proposedNextPeriodStart(proposedStart)
                .proposedNextPeriodEnd(proposedEnd)
                .billingAnchorPolicy("MONTH_END_SNAP_PRESERVE_ANCHOR")
                .build();
    }

    @Override
    @Transactional
    public SubscriptionScheduleDto initializeSchedule(SubscriptionEntity subscription, BillingIntervalUnit unit, int count, LocalDateTime anchor) {
        BillingScheduleConfiguration config = BillingScheduleConfiguration.of(unit, count);
        LocalDateTime baseAnchor = anchor != null ? anchor : LocalDateTime.now();
        int anchorDay = baseAnchor.getDayOfMonth();

        LocalDateTime nextEnd = scheduleCalculator.calculateNextPeriodEnd(baseAnchor, anchorDay, config);

        subscription.setIntervalUnit(unit);
        subscription.setIntervalCount(count);
        subscription.setBillingAnchorDay(anchorDay);
        subscription.setCurrentPeriodStart(baseAnchor);
        subscription.setCurrentPeriodEnd(nextEnd);
        subscription.setNextBillingDate(nextEnd);
        subscription.setRenewalDate(nextEnd);

        BillingInterval legacy = config.toLegacyBillingInterval();
        if (legacy != null) {
            subscription.setBillingInterval(legacy);
        }

        SubscriptionEntity saved = subscriptionRepository.save(subscription);
        logAudit("SYSTEM", "INITIALIZE_SCHEDULE", "Subscription", saved.getId().toString(),
                "Initialized billing schedule: " + count + " " + unit + " anchored on day " + anchorDay);

        return toDto(saved);
    }

    @Override
    @Transactional
    public SubscriptionScheduleDto updateSubscriptionSchedule(Long subscriptionId, UpdateScheduleRequest request, String actorEmail) {
        SubscriptionEntity subscription = findSubscriptionOrThrow(subscriptionId);
        ownershipGuard.verifySubscriptionAccess(subscription);

        BillingScheduleConfiguration config = BillingScheduleConfiguration.of(request.getIntervalUnit(), request.getIntervalCount());
        subscription.setIntervalUnit(config.getUnit());
        subscription.setIntervalCount(config.getCount());

        if (request.getAnchorDay() != null) {
            subscription.setBillingAnchorDay(request.getAnchorDay());
        }

        BillingInterval legacy = config.toLegacyBillingInterval();
        if (legacy != null) {
            subscription.setBillingInterval(legacy);
        }

        SubscriptionEntity updated = subscriptionRepository.save(subscription);
        logAudit(actorEmail, "UPDATE_SCHEDULE_CONFIG", "Subscription", updated.getId().toString(),
                "Updated schedule config to: " + config.getCount() + " " + config.getUnit() +
                        ", anchorDay: " + updated.getEffectiveAnchorDay());

        return toDto(updated);
    }

    @Override
    @Transactional
    public SubscriptionEntity advanceScheduleOnConfirmedRenewal(Long subscriptionId, String transactionNo, LocalDateTime confirmedAt) {
        SubscriptionEntity subscription = findSubscriptionOrThrow(subscriptionId);

        if (subscription.getStatus() == SubscriptionStatus.CANCELED || subscription.getStatus() == SubscriptionStatus.EXPIRED) {
            throw new InvalidScheduleTransitionException("Cannot advance renewal schedule for terminal subscription #" +
                    subscriptionId + " with status: " + subscription.getStatus());
        }

        if (transactionNo == null || transactionNo.isBlank()) {
            throw new InvalidScheduleTransitionException("Schedule advancement requires verified transaction number");
        }

        LocalDateTime newPeriodStart = subscription.getEffectiveCurrentPeriodEnd();
        int anchorDay = subscription.getEffectiveAnchorDay();
        BillingIntervalUnit unit = subscription.getEffectiveIntervalUnit();
        int count = subscription.getEffectiveIntervalCount();

        LocalDateTime newPeriodEnd = scheduleCalculator.calculateNextPeriodEnd(newPeriodStart, anchorDay, unit, count);

        subscription.setCurrentPeriodStart(newPeriodStart);
        subscription.setCurrentPeriodEnd(newPeriodEnd);
        subscription.setNextBillingDate(newPeriodEnd);
        subscription.setRenewalDate(newPeriodEnd);
        subscription.setLastSuccessfulRenewalDate(confirmedAt != null ? confirmedAt : LocalDateTime.now());
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setPaymentStatus("PAID");
        subscription.setRetryCount(0);
        subscription.setGracePeriodEndDate(null);

        SubscriptionEntity saved = subscriptionRepository.save(subscription);
        logAudit("SYSTEM", "ADVANCE_SCHEDULE", "Subscription", saved.getId().toString(),
                "Advanced schedule on confirmed transaction " + transactionNo + " to " + newPeriodEnd);

        return saved;
    }

    @Override
    @Transactional
    public SubscriptionEntity handleFailedPayment(Long subscriptionId, String reason) {
        SubscriptionEntity subscription = findSubscriptionOrThrow(subscriptionId);

        // INVARIANT: DO NOT advance currentPeriodEnd or nextBillingDate on payment failure!
        int retries = (subscription.getRetryCount() != null ? subscription.getRetryCount() : 0) + 1;
        subscription.setRetryCount(retries);
        subscription.setPaymentStatus("PAYMENT_FAILED");

        if (subscription.getStatus() == SubscriptionStatus.ACTIVE) {
            subscription.setStatus(SubscriptionStatus.IN_GRACE_PERIOD);
            subscription.setGracePeriodEndDate(LocalDateTime.now().plusDays(7));
        }

        SubscriptionEntity saved = subscriptionRepository.save(subscription);
        logAudit("SYSTEM", "SCHEDULE_PAYMENT_FAILED", "Subscription", saved.getId().toString(),
                "Payment failed on renewal boundary: " + reason + " (Retry #" + retries + "). Schedule not advanced.");

        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SubscriptionScheduleDto> findDueRenewals(LocalDateTime cutoffUtc, Pageable pageable) {
        LocalDateTime cutoff = cutoffUtc != null ? cutoffUtc : LocalDateTime.now();
        List<SubscriptionStatus> activeStatuses = List.of(SubscriptionStatus.ACTIVE, SubscriptionStatus.IN_GRACE_PERIOD);

        return subscriptionRepository.findDueRenewals(cutoff, activeStatuses, pageable)
                .map(this::toDto);
    }

    private SubscriptionEntity findSubscriptionOrThrow(Long subscriptionId) {
        return subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subscriptionId));
    }

    private SubscriptionScheduleDto toDto(SubscriptionEntity sub) {
        return SubscriptionScheduleDto.builder()
                .subscriptionId(sub.getId())
                .billingAccountId(sub.getBillingAccountId())
                .companyId(sub.getCompanyId())
                .userId(sub.getUserId())
                .intervalUnit(sub.getEffectiveIntervalUnit())
                .intervalCount(sub.getEffectiveIntervalCount())
                .anchorDay(sub.getEffectiveAnchorDay())
                .billingInterval(sub.getBillingInterval() != null ? sub.getBillingInterval().name() : "CUSTOM")
                .currentPeriodStart(sub.getEffectiveCurrentPeriodStart())
                .currentPeriodEnd(sub.getEffectiveCurrentPeriodEnd())
                .nextRenewalDate(sub.getNextBillingDate() != null ? sub.getNextBillingDate() : sub.getEffectiveCurrentPeriodEnd())
                .trialExpirationDate(sub.getTrialExpirationDate())
                .lastSuccessfulRenewalDate(sub.getLastSuccessfulRenewalDate())
                .autoRenew(sub.getAutoRenew() != null ? sub.getAutoRenew() : true)
                .status(sub.getStatus() != null ? sub.getStatus().name() : "ACTIVE")
                .timezone("UTC")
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
            log.warn("Failed to persist billing audit log for action: {}", action, e);
        }
    }
}
