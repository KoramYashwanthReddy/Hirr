package com.hyrrapp.modules.billing.usage;

import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.usage.dto.UsageRolloverDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UsageRolloverServiceImpl implements UsageRolloverService {

    private final UsageRolloverRepository usageRolloverRepository;
    private final OveragePolicyRepository overagePolicyRepository;
    private final SubscriptionRepository subscriptionRepository;

    @Override
    @Transactional
    public UsageRolloverDto calculateAndApplyRollover(UsagePeriodSummaryEntity closedSummary, LocalDateTime nextPeriodStart, LocalDateTime nextPeriodEnd) {
        if (closedSummary == null) {
            return null;
        }

        Long billingAccountId = closedSummary.getBillingAccountId();
        String metricKey = closedSummary.getMetricKey();
        LocalDateTime sourceStart = closedSummary.getPeriodStart();
        LocalDateTime sourceEnd = closedSummary.getPeriodEnd();

        // Idempotency check: don't create duplicate rollovers for identical source period
        Optional<UsageRolloverEntity> existingOpt = usageRolloverRepository
                .findByBillingAccountIdAndMetricKeyAndSourcePeriodStartAndSourcePeriodEnd(
                        billingAccountId, metricKey, sourceStart, sourceEnd
                );

        if (existingOpt.isPresent()) {
            log.info("Idempotent rollover replay detected for account: {}, metric: {}, sourceStart: {}",
                    billingAccountId, metricKey, sourceStart);
            return toDto(existingOpt.get());
        }

        // Resolve planId from subscription
        Long planId = null;
        if (closedSummary.getSubscriptionId() != null) {
            planId = subscriptionRepository.findById(closedSummary.getSubscriptionId())
                    .map(SubscriptionEntity::getPlanId)
                    .orElse(null);
        }

        OveragePolicyEntity policy = resolveEffectivePolicy(billingAccountId, planId, metricKey);
        if (policy == null || Boolean.FALSE.equals(policy.getRolloverEnabled())) {
            log.debug("Rollover not enabled for account: {}, metric: {}", billingAccountId, metricKey);
            return null;
        }

        BigDecimal unused = closedSummary.getUnusedAllowance() != null ? closedSummary.getUnusedAllowance() : BigDecimal.ZERO;
        if (unused.compareTo(BigDecimal.ZERO) <= 0) {
            log.debug("No unused allowance to roll over for account: {}, metric: {}", billingAccountId, metricKey);
            return null;
        }

        BigDecimal maxCap = policy.getMaxRolloverQuantity() != null ? policy.getMaxRolloverQuantity() : BigDecimal.ZERO;
        BigDecimal granted = unused;
        if (maxCap.compareTo(BigDecimal.ZERO) > 0 && granted.compareTo(maxCap) > 0) {
            granted = maxCap;
        }

        LocalDateTime expiresAt = nextPeriodEnd != null ? nextPeriodEnd : sourceEnd.plusMonths(1);
        int expiryPeriods = policy.getRolloverExpiryPeriods() != null ? policy.getRolloverExpiryPeriods() : 1;
        if (expiryPeriods > 1 && nextPeriodEnd != null && nextPeriodStart != null) {
            long periodDays = java.time.Duration.between(nextPeriodStart, nextPeriodEnd).toDays();
            expiresAt = nextPeriodStart.plusDays(periodDays * expiryPeriods);
        }

        UsageRolloverEntity rollover = UsageRolloverEntity.builder()
                .billingAccountId(billingAccountId)
                .metricKey(metricKey)
                .sourcePeriodStart(sourceStart)
                .sourcePeriodEnd(sourceEnd)
                .targetPeriodStart(nextPeriodStart != null ? nextPeriodStart : sourceEnd)
                .targetPeriodEnd(nextPeriodEnd != null ? nextPeriodEnd : sourceEnd.plusMonths(1))
                .rolloverQuantityGranted(granted)
                .rolloverQuantityConsumed(BigDecimal.ZERO)
                .rolloverQuantityExpired(BigDecimal.ZERO)
                .status(RolloverStatus.ACTIVE)
                .expiresAt(expiresAt)
                .build();

        UsageRolloverEntity saved = usageRolloverRepository.save(rollover);
        log.info("Created rollover: id={}, account={}, metric={}, granted={}, expiresAt={}",
                saved.getId(), billingAccountId, metricKey, granted, expiresAt);

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getActiveRolloverQuantity(Long billingAccountId, String metricKey, LocalDateTime targetTime) {
        LocalDateTime now = targetTime != null ? targetTime : LocalDateTime.now();
        List<UsageRolloverEntity> active = usageRolloverRepository.findActiveRollovers(billingAccountId, metricKey, now);

        BigDecimal total = BigDecimal.ZERO;
        for (UsageRolloverEntity r : active) {
            total = total.add(r.getRemainingQuantity());
        }
        return total;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UsageRolloverDto> getActiveRolloversForAccount(Long billingAccountId) {
        LocalDateTime now = LocalDateTime.now();
        return usageRolloverRepository.findByBillingAccountId(billingAccountId).stream()
                .filter(r -> r.getStatus() == RolloverStatus.ACTIVE && r.getExpiresAt().isAfter(now))
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public int expireStaleRollovers(LocalDateTime now) {
        LocalDateTime checkTime = now != null ? now : LocalDateTime.now();
        List<UsageRolloverEntity> expired = usageRolloverRepository.findExpiredActiveRollovers(checkTime);
        int count = 0;
        for (UsageRolloverEntity r : expired) {
            BigDecimal remaining = r.getRemainingQuantity();
            r.setRolloverQuantityExpired(r.getRolloverQuantityExpired().add(remaining));
            r.setStatus(RolloverStatus.EXPIRED);
            usageRolloverRepository.save(r);
            count++;
        }
        if (count > 0) {
            log.info("Expired {} stale usage rollovers at {}", count, checkTime);
        }
        return count;
    }

    private OveragePolicyEntity resolveEffectivePolicy(Long billingAccountId, Long planId, String metricKey) {
        if (billingAccountId != null) {
            Optional<OveragePolicyEntity> acc = overagePolicyRepository.findAccountOverride(billingAccountId, metricKey);
            if (acc.isPresent()) return acc.get();
        }
        if (planId != null) {
            Optional<OveragePolicyEntity> plan = overagePolicyRepository.findPlanPolicy(planId, metricKey);
            if (plan.isPresent()) return plan.get();
        }
        return overagePolicyRepository.findDefaultPolicy(metricKey).orElse(null);
    }

    private UsageRolloverDto toDto(UsageRolloverEntity entity) {
        return UsageRolloverDto.builder()
                .id(entity.getId())
                .billingAccountId(entity.getBillingAccountId())
                .metricKey(entity.getMetricKey())
                .sourcePeriodStart(entity.getSourcePeriodStart())
                .sourcePeriodEnd(entity.getSourcePeriodEnd())
                .targetPeriodStart(entity.getTargetPeriodStart())
                .targetPeriodEnd(entity.getTargetPeriodEnd())
                .rolloverQuantityGranted(entity.getRolloverQuantityGranted())
                .rolloverQuantityConsumed(entity.getRolloverQuantityConsumed())
                .rolloverQuantityExpired(entity.getRolloverQuantityExpired())
                .remainingQuantity(entity.getRemainingQuantity())
                .status(entity.getStatus())
                .expiresAt(entity.getExpiresAt())
                .build();
    }
}
