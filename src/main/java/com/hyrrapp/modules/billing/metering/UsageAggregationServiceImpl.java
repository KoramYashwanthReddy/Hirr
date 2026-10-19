package com.hyrrapp.modules.billing.metering;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.metering.dto.AccountUsageSummaryDto;
import com.hyrrapp.modules.billing.metering.dto.MetricUsageSummaryDto;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class UsageAggregationServiceImpl implements UsageAggregationService {

    private final UsageMetricRepository usageMetricRepository;
    private final UsageRecordRepository usageRecordRepository;
    private final UsageAdjustmentRepository usageAdjustmentRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final EntitlementEvaluationService entitlementEvaluationService;

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getAggregateUsage(Long billingAccountId, String metricKey, LocalDateTime start, LocalDateTime end) {
        String normKey = metricKey != null ? metricKey.trim().toLowerCase() : "";
        UsageMetricEntity metric = usageMetricRepository.findByMetricKey(normKey)
                .orElseThrow(() -> new UsageMetricNotFoundException(normKey));

        LocalDateTime periodStart = start != null ? start : LocalDateTime.now().minusDays(30);
        LocalDateTime periodEnd = end != null ? end : LocalDateTime.now().plusDays(1);

        BigDecimal baseAggregate = BigDecimal.ZERO;
        UsageAggregationMethod method = metric.getAggregationMethod() != null ? metric.getAggregationMethod() : UsageAggregationMethod.SUM;

        switch (method) {
            case SUM -> baseAggregate = usageRecordRepository.sumQuantityForPeriod(
                    billingAccountId, normKey, periodStart, periodEnd, UsageRecordStatus.RECORDED
            );
            case MAX -> baseAggregate = usageRecordRepository.maxQuantityForPeriod(
                    billingAccountId, normKey, periodStart, periodEnd, UsageRecordStatus.RECORDED
            );
            case COUNT -> {
                long count = usageRecordRepository.countEventsForPeriod(
                        billingAccountId, normKey, periodStart, periodEnd, UsageRecordStatus.RECORDED
                );
                baseAggregate = BigDecimal.valueOf(count);
            }
            case UNIQUE_COUNT -> {
                long distinct = usageRecordRepository.countDistinctResourcesForPeriod(
                        billingAccountId, normKey, periodStart, periodEnd, UsageRecordStatus.RECORDED
                );
                baseAggregate = BigDecimal.valueOf(distinct);
            }
            case LAST -> {
                baseAggregate = usageRecordRepository
                        .findFirstByBillingAccountIdAndMetricKeyAndStatusOrderByEventTimestampDesc(
                                billingAccountId, normKey, UsageRecordStatus.RECORDED
                        )
                        .map(UsageRecordEntity::getQuantity)
                        .orElse(BigDecimal.ZERO);
            }
        }

        if (baseAggregate == null) {
            baseAggregate = BigDecimal.ZERO;
        }

        // Apply adjustments
        BigDecimal adjustments = usageAdjustmentRepository.sumAdjustmentForPeriod(
                billingAccountId, normKey, periodStart, periodEnd, UsageAdjustmentStatus.APPLIED
        );
        if (adjustments != null) {
            baseAggregate = baseAggregate.add(adjustments);
        }

        return baseAggregate.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : baseAggregate;
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getCurrentPeriodUsage(Long billingAccountId, String metricKey) {
        Optional<SubscriptionEntity> subOpt = resolveActiveSubscription(billingAccountId);
        LocalDateTime start = subOpt.map(s -> s.getStartDate() != null ? s.getStartDate() : s.getCreatedAt())
                .orElse(LocalDateTime.now().minusDays(30));
        LocalDateTime end = subOpt.map(s -> s.getRenewalDate() != null ? s.getRenewalDate() : s.getNextBillingDate())
                .orElse(LocalDateTime.now().plusDays(1));

        return getAggregateUsage(billingAccountId, metricKey, start, end);
    }

    @Override
    @Transactional(readOnly = true)
    public AccountUsageSummaryDto getAccountUsageSummary(Long billingAccountId) {
        BillingAccountEntity account = billingAccountRepository.findById(billingAccountId)
                .orElseThrow(() -> new ResourceNotFoundException("BillingAccount", "id", billingAccountId));

        Optional<SubscriptionEntity> subOpt = resolveActiveSubscription(billingAccountId);
        SubscriptionEntity sub = subOpt.orElse(null);

        String planName = "No Active Plan";
        String planCode = "NONE";
        LocalDateTime periodStart = LocalDateTime.now().minusDays(30);
        LocalDateTime periodEnd = LocalDateTime.now().plusDays(1);
        Long subId = null;

        if (sub != null) {
            subId = sub.getId();
            periodStart = sub.getStartDate() != null ? sub.getStartDate() : sub.getCreatedAt();
            periodEnd = sub.getRenewalDate() != null ? sub.getRenewalDate() : sub.getNextBillingDate();

            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
            if (planOpt.isPresent()) {
                planName = planOpt.get().getName();
                planCode = planOpt.get().getCode();
            }
        }

        List<UsageMetricEntity> activeMetrics = usageMetricRepository.findByStatus(UsageMetricStatus.ACTIVE);
        List<MetricUsageSummaryDto> metricSummaries = new ArrayList<>();

        for (UsageMetricEntity metric : activeMetrics) {
            BigDecimal usage = getAggregateUsage(billingAccountId, metric.getMetricKey(), periodStart, periodEnd);
            long configuredLimit = -1L;

            if (entitlementEvaluationService != null) {
                try {
                    String featureCode = metric.getMetricKey().toUpperCase();
                    configuredLimit = entitlementEvaluationService.getNumericLimit(billingAccountId, featureCode);
                } catch (Exception ignored) {}
            }

            boolean isUnlimited = configuredLimit == -1L;
            BigDecimal remaining = isUnlimited
                    ? BigDecimal.valueOf(-1)
                    : BigDecimal.valueOf(Math.max(0, configuredLimit - usage.longValue()));

            Double percentConsumed = null;
            boolean isQuotaExceeded = false;
            if (!isUnlimited && configuredLimit > 0) {
                double pct = usage.doubleValue() / (double) configuredLimit * 100.0;
                percentConsumed = Math.min(100.0, Math.round(pct * 100.0) / 100.0);
                isQuotaExceeded = usage.compareTo(BigDecimal.valueOf(configuredLimit)) >= 0;
            }

            Optional<UsageRecordEntity> lastRec = usageRecordRepository
                    .findFirstByBillingAccountIdAndMetricKeyAndStatusOrderByEventTimestampDesc(
                            billingAccountId, metric.getMetricKey(), UsageRecordStatus.RECORDED
                    );

            metricSummaries.add(MetricUsageSummaryDto.builder()
                    .metricKey(metric.getMetricKey())
                    .displayName(metric.getDisplayName())
                    .measurementUnit(metric.getMeasurementUnit())
                    .metricType(metric.getMetricType())
                    .currentUsage(usage)
                    .configuredLimit(configuredLimit)
                    .unlimited(isUnlimited)
                    .remainingUsage(remaining)
                    .percentConsumed(percentConsumed)
                    .quotaExceeded(isQuotaExceeded)
                    .lastRecordedAt(lastRec.map(UsageRecordEntity::getEventTimestamp).orElse(null))
                    .build());
        }

        return AccountUsageSummaryDto.builder()
                .billingAccountId(billingAccountId)
                .companyId(account.getCompanyId())
                .subscriptionId(subId)
                .planName(planName)
                .planCode(planCode)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .metrics(metricSummaries)
                .totalEventsRecorded(usageRecordRepository.count())
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AccountUsageSummaryDto getTenantUsageSummary(Long billingAccountId, Long companyId, Authentication auth) {
        if (companyId != null) {
            billingOwnershipGuard.assertCompanyAccess(auth, companyId);
        }

        Long targetAccountId = billingAccountId;
        if (targetAccountId == null && companyId != null) {
            targetAccountId = billingAccountRepository.findByCompanyId(companyId)
                    .map(BillingAccountEntity::getId)
                    .orElse(null);
        }

        if (targetAccountId == null) {
            var user = billingOwnershipGuard.resolvePrincipal(auth);
            if (user != null && user.getId() != null) {
                targetAccountId = billingAccountRepository.findByUserId(user.getId())
                        .map(BillingAccountEntity::getId)
                        .orElse(null);
            }
        }

        if (targetAccountId == null) {
            throw new ResourceNotFoundException("BillingAccount", "companyId/userId", companyId);
        }

        final Long resolvedAccountId = targetAccountId;
        BillingAccountEntity account = billingAccountRepository.findById(resolvedAccountId)
                .orElseThrow(() -> new ResourceNotFoundException("BillingAccount", "id", resolvedAccountId));

        billingOwnershipGuard.assertCanAccessBillingAccount(auth, resolvedAccountId);

        if (companyId != null && !companyId.equals(account.getCompanyId())) {
            throw new com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException(
                    "Tenant isolation check failed: billing account does not belong to company " + companyId
            );
        }

        return getAccountUsageSummary(targetAccountId);
    }

    @Override
    @Transactional(readOnly = true)
    public MetricUsageSummaryDto getMetricUsageSummary(Long billingAccountId, String metricKey) {
        String normKey = metricKey.trim().toLowerCase();
        UsageMetricEntity metric = usageMetricRepository.findByMetricKey(normKey)
                .orElseThrow(() -> new UsageMetricNotFoundException(normKey));

        BigDecimal usage = getCurrentPeriodUsage(billingAccountId, normKey);
        long configuredLimit = -1L;
        if (entitlementEvaluationService != null) {
            try {
                configuredLimit = entitlementEvaluationService.getNumericLimit(billingAccountId, normKey.toUpperCase());
            } catch (Exception ignored) {}
        }

        boolean isUnlimited = configuredLimit == -1L;
        BigDecimal remaining = isUnlimited
                ? BigDecimal.valueOf(-1)
                : BigDecimal.valueOf(Math.max(0, configuredLimit - usage.longValue()));

        Double percentConsumed = null;
        boolean isQuotaExceeded = false;
        if (!isUnlimited && configuredLimit > 0) {
            double pct = usage.doubleValue() / (double) configuredLimit * 100.0;
            percentConsumed = Math.min(100.0, Math.round(pct * 100.0) / 100.0);
            isQuotaExceeded = usage.compareTo(BigDecimal.valueOf(configuredLimit)) >= 0;
        }

        Optional<UsageRecordEntity> lastRec = usageRecordRepository
                .findFirstByBillingAccountIdAndMetricKeyAndStatusOrderByEventTimestampDesc(
                        billingAccountId, normKey, UsageRecordStatus.RECORDED
                );

        return MetricUsageSummaryDto.builder()
                .metricKey(normKey)
                .displayName(metric.getDisplayName())
                .measurementUnit(metric.getMeasurementUnit())
                .metricType(metric.getMetricType())
                .currentUsage(usage)
                .configuredLimit(configuredLimit)
                .unlimited(isUnlimited)
                .remainingUsage(remaining)
                .percentConsumed(percentConsumed)
                .quotaExceeded(isQuotaExceeded)
                .lastRecordedAt(lastRec.map(UsageRecordEntity::getEventTimestamp).orElse(null))
                .build();
    }

    private Optional<SubscriptionEntity> resolveActiveSubscription(Long billingAccountId) {
        Optional<SubscriptionEntity> activeSub = subscriptionRepository.findActiveByBillingAccountId(billingAccountId);
        if (activeSub.isPresent()) {
            return activeSub;
        }
        Optional<BillingAccountEntity> accountOpt = billingAccountRepository.findById(billingAccountId);
        if (accountOpt.isPresent()) {
            BillingAccountEntity account = accountOpt.get();
            if (account.getCompanyId() != null) {
                return subscriptionRepository.findByCompanyIdAndStatus(
                        account.getCompanyId(), SubscriptionStatus.ACTIVE
                );
            }
            if (account.getUserId() != null) {
                return subscriptionRepository.findByUserIdAndStatus(
                        account.getUserId(), SubscriptionStatus.ACTIVE
                );
            }
        }
        return Optional.empty();
    }
}
