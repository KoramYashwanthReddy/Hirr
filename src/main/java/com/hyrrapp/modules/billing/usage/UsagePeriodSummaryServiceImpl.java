package com.hyrrapp.modules.billing.usage;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.metering.UsageAggregationService;
import com.hyrrapp.modules.billing.quota.QuotaPolicyEntity;
import com.hyrrapp.modules.billing.quota.QuotaPolicyRepository;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.usage.dto.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UsagePeriodSummaryServiceImpl implements UsagePeriodSummaryService {

    private final UsagePeriodSummaryRepository periodSummaryRepository;
    private final UsageRolloverService usageRolloverService;
    private final OverageCalculationService overageCalculationService;
    private final UsageAggregationService usageAggregationService;
    private final UsageReconciliationLogRepository reconciliationLogRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final QuotaPolicyRepository quotaPolicyRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;

    // Dual concurrency protection: Account-level serialization barrier + DB row lock
    private final ConcurrentHashMap<Long, Object> accountLocks = new ConcurrentHashMap<>();

    @Override
    @Transactional
    public UsagePeriodSummaryDto getOrCreateCurrentPeriodSummary(Long billingAccountId, String metricKey) {
        String normKey = metricKey != null ? metricKey.trim().toLowerCase() : "";

        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findActiveByBillingAccountId(billingAccountId);
        LocalDateTime periodStart;
        LocalDateTime periodEnd;
        Long subscriptionId = null;
        Long planId = null;

        if (subOpt.isPresent()) {
            SubscriptionEntity sub = subOpt.get();
            subscriptionId = sub.getId();
            planId = sub.getPlanId();
            periodStart = sub.getCurrentPeriodStart() != null ? sub.getCurrentPeriodStart() : sub.getCreatedAt();
            periodEnd = sub.getCurrentPeriodEnd() != null ? sub.getCurrentPeriodEnd() : periodStart.plusMonths(1);
        } else {
            // Default 30-day window if no explicit subscription schedule exists
            periodEnd = LocalDateTime.now().plusDays(1);
            periodStart = periodEnd.minusDays(30);
        }

        Optional<UsagePeriodSummaryEntity> existingOpt = periodSummaryRepository
                .findByBillingAccountIdAndMetricKeyAndPeriodStartAndPeriodEnd(billingAccountId, normKey, periodStart, periodEnd);

        if (existingOpt.isPresent()) {
            UsagePeriodSummaryEntity summary = existingOpt.get();
            // Refresh consumption if OPEN
            if (summary.getStatus() == PeriodSummaryStatus.OPEN) {
                updateUsageCalculations(summary, planId);
                periodSummaryRepository.save(summary);
            }
            return toDto(summary);
        }

        // Create new OPEN period summary
        UsagePeriodSummaryEntity newSummary = UsagePeriodSummaryEntity.builder()
                .billingAccountId(billingAccountId)
                .subscriptionId(subscriptionId)
                .metricKey(normKey)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .status(PeriodSummaryStatus.OPEN)
                .recalculationCount(0)
                .build();

        updateUsageCalculations(newSummary, planId);
        UsagePeriodSummaryEntity saved = periodSummaryRepository.save(newSummary);
        log.info("Initialized OPEN usage period summary: id={}, account={}, metric={}, period=[{} to {}]",
                saved.getId(), billingAccountId, normKey, periodStart, periodEnd);

        return toDto(saved);
    }

    @Override
    @Transactional
    public UsagePeriodSummaryDto closePeriod(PeriodCloseRequest request, String actor) {
        if (request == null || request.getBillingAccountId() == null || request.getMetricKey() == null) {
            throw new IllegalArgumentException("BillingAccountId and metricKey are required for period close");
        }

        Long billingAccountId = request.getBillingAccountId();
        String normKey = request.getMetricKey().trim().toLowerCase();

        Object accountLock = accountLocks.computeIfAbsent(billingAccountId, k -> new Object());
        synchronized (accountLock) {
            billingAccountRepository.findByIdForUpdate(billingAccountId)
                    .orElseThrow(() -> new ResourceNotFoundException("BillingAccount", "id", billingAccountId));

            LocalDateTime periodStart = request.getPeriodStart();
            LocalDateTime periodEnd = request.getPeriodEnd();

            Optional<SubscriptionEntity> subOpt = subscriptionRepository.findActiveByBillingAccountId(billingAccountId);
            Long planId = subOpt.map(SubscriptionEntity::getPlanId).orElse(null);
            Long subscriptionId = subOpt.map(SubscriptionEntity::getId).orElse(request.getSubscriptionId());

            if (periodStart == null || periodEnd == null) {
                if (subOpt.isPresent()) {
                    periodStart = subOpt.get().getCurrentPeriodStart();
                    periodEnd = subOpt.get().getCurrentPeriodEnd();
                } else {
                    periodEnd = LocalDateTime.now();
                    periodStart = periodEnd.minusMonths(1);
                }
            }

            Optional<UsagePeriodSummaryEntity> existingOpt = periodSummaryRepository
                    .findByBillingAccountIdAndMetricKeyAndPeriodStartAndPeriodEnd(billingAccountId, normKey, periodStart, periodEnd);

            UsagePeriodSummaryEntity summary;
            if (existingOpt.isPresent()) {
                summary = existingOpt.get();
                if (summary.getStatus() == PeriodSummaryStatus.CLOSED) {
                    log.info("Idempotent period close replay detected for account: {}, metric: {}, periodEnd: {}",
                            billingAccountId, normKey, periodEnd);
                    return toDto(summary);
                }
            } else {
                summary = UsagePeriodSummaryEntity.builder()
                        .billingAccountId(billingAccountId)
                        .subscriptionId(subscriptionId)
                        .metricKey(normKey)
                        .periodStart(periodStart)
                        .periodEnd(periodEnd)
                        .status(PeriodSummaryStatus.OPEN)
                        .recalculationCount(0)
                        .build();
            }

            // Perform authoritative final aggregation
            updateUsageCalculations(summary, planId);

            summary.setStatus(PeriodSummaryStatus.CLOSED);
            summary.setClosedAt(LocalDateTime.now());
            summary.setClosedBy(actor != null ? actor : "system-scheduler");
            summary.setIdempotencyKey(request.getIdempotencyKey());
            if (request.getNotes() != null) {
                summary.setNotes(request.getNotes());
            }

            UsagePeriodSummaryEntity savedSummary = periodSummaryRepository.save(summary);
            log.info("Closed usage period summary id: {} for account: {}, metric: {}, netUsage: {}, allowance: {}, overage: {}, unused: {}",
                    savedSummary.getId(), billingAccountId, normKey, savedSummary.getNetUsageQuantity(),
                    savedSummary.getTotalEffectiveAllowance(), savedSummary.getOverageQuantity(), savedSummary.getUnusedAllowance());

            // 1. Rollover Evaluation: carry forward eligible unused allowance into next period
            LocalDateTime nextPeriodStart = periodEnd;
            LocalDateTime nextPeriodEnd = periodEnd.plusMonths(1);
            if (subOpt.isPresent() && subOpt.get().getNextBillingDate() != null) {
                nextPeriodEnd = subOpt.get().getNextBillingDate().plusMonths(1);
            }
            usageRolloverService.calculateAndApplyRollover(savedSummary, nextPeriodStart, nextPeriodEnd);

            // 2. Overage Calculation: calculate overages if applicable
            if (savedSummary.getOverageQuantity().compareTo(BigDecimal.ZERO) > 0) {
                overageCalculationService.calculateOverage(savedSummary);
            }

            // 3. Non-Destructive Reset: Initialize new OPEN period for next cycle
            // Historical usage records and previous closed summaries are NEVER deleted!
            Optional<UsagePeriodSummaryEntity> nextOpt = periodSummaryRepository
                    .findByBillingAccountIdAndMetricKeyAndPeriodStartAndPeriodEnd(billingAccountId, normKey, nextPeriodStart, nextPeriodEnd);

            if (nextOpt.isEmpty()) {
                UsagePeriodSummaryEntity nextSummary = UsagePeriodSummaryEntity.builder()
                        .billingAccountId(billingAccountId)
                        .subscriptionId(subscriptionId)
                        .metricKey(normKey)
                        .periodStart(nextPeriodStart)
                        .periodEnd(nextPeriodEnd)
                        .status(PeriodSummaryStatus.OPEN)
                        .recalculationCount(0)
                        .build();
                updateUsageCalculations(nextSummary, planId);
                periodSummaryRepository.save(nextSummary);
                log.info("Initialized new OPEN period summary for next cycle: account={}, metric={}, period=[{} to {}]",
                        billingAccountId, normKey, nextPeriodStart, nextPeriodEnd);
            }

            return toDto(savedSummary);
        }
    }

    @Override
    @Transactional
    public UsagePeriodSummaryDto recalculatePeriod(Long periodSummaryId, String actor) {
        UsagePeriodSummaryEntity summary = periodSummaryRepository.findById(periodSummaryId)
                .orElseThrow(() -> new ResourceNotFoundException("UsagePeriodSummary", "id", periodSummaryId));

        Long planId = null;
        if (summary.getSubscriptionId() != null) {
            planId = subscriptionRepository.findById(summary.getSubscriptionId())
                    .map(SubscriptionEntity::getPlanId)
                    .orElse(null);
        }

        updateUsageCalculations(summary, planId);
        summary.setRecalculationCount(summary.getRecalculationCount() + 1);
        if (summary.getStatus() == PeriodSummaryStatus.RECONCILIATION_REQUIRED) {
            summary.setStatus(PeriodSummaryStatus.CLOSED);
        }

        UsagePeriodSummaryEntity saved = periodSummaryRepository.save(summary);
        log.info("Recalculated usage period summary id: {} by actor: {}, new netUsage: {}",
                periodSummaryId, actor, saved.getNetUsageQuantity());

        // Re-evaluate overage if closed
        if (saved.getOverageQuantity().compareTo(BigDecimal.ZERO) > 0) {
            overageCalculationService.calculateOverage(saved);
        }

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PeriodRecalculationPreviewDto previewRecalculation(Long periodSummaryId) {
        UsagePeriodSummaryEntity summary = periodSummaryRepository.findById(periodSummaryId)
                .orElseThrow(() -> new ResourceNotFoundException("UsagePeriodSummary", "id", periodSummaryId));

        BigDecimal recalculatedNet = usageAggregationService.getAggregateUsage(
                summary.getBillingAccountId(), summary.getMetricKey(), summary.getPeriodStart(), summary.getPeriodEnd()
        );

        BigDecimal currentNet = summary.getNetUsageQuantity() != null ? summary.getNetUsageQuantity() : BigDecimal.ZERO;
        BigDecimal delta = recalculatedNet.subtract(currentNet);

        BigDecimal effectiveAllowance = summary.getTotalEffectiveAllowance() != null ? summary.getTotalEffectiveAllowance() : BigDecimal.ZERO;
        BigDecimal recalculatedOverage = recalculatedNet.subtract(effectiveAllowance).max(BigDecimal.ZERO);
        BigDecimal recalculatedRollover = effectiveAllowance.subtract(recalculatedNet).max(BigDecimal.ZERO);

        boolean discrepancy = delta.compareTo(BigDecimal.ZERO) != 0;

        return PeriodRecalculationPreviewDto.builder()
                .periodSummaryId(periodSummaryId)
                .billingAccountId(summary.getBillingAccountId())
                .metricKey(summary.getMetricKey())
                .periodStart(summary.getPeriodStart())
                .periodEnd(summary.getPeriodEnd())
                .currentRawUsage(summary.getRawUsageQuantity())
                .recalculatedRawUsage(recalculatedNet)
                .currentNetUsage(currentNet)
                .recalculatedNetUsage(recalculatedNet)
                .currentAllowance(effectiveAllowance)
                .currentOverageQuantity(summary.getOverageQuantity())
                .recalculatedOverageQuantity(recalculatedOverage)
                .currentRolloverQuantity(summary.getUnusedAllowance())
                .recalculatedRolloverQuantity(recalculatedRollover)
                .usageDelta(delta)
                .discrepancyDetected(discrepancy)
                .explanation(discrepancy
                        ? "Source usage records changed by " + delta + " units since period closing"
                        : "Source records exactly match calculated period summary")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public UsagePeriodSummaryDto getPeriodSummary(Long periodSummaryId) {
        return periodSummaryRepository.findById(periodSummaryId)
                .map(this::toDto)
                .orElseThrow(() -> new ResourceNotFoundException("UsagePeriodSummary", "id", periodSummaryId));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UsagePeriodSummaryDto> getPeriodsForAccount(Long billingAccountId, Pageable pageable) {
        return periodSummaryRepository.findByBillingAccountId(billingAccountId, pageable).map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UsagePeriodSummaryDto> getOpenPeriodsForAccount(Long billingAccountId) {
        return periodSummaryRepository.findByBillingAccountIdAndStatus(billingAccountId, PeriodSummaryStatus.OPEN)
                .stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerUsagePeriodHistoryDto getCustomerUsageHistory(Long billingAccountId, Long companyId, Authentication auth) {
        Long resolvedAccountId = billingAccountId;
        if (resolvedAccountId == null && companyId != null) {
            billingOwnershipGuard.assertCompanyAccess(auth, companyId);
            resolvedAccountId = billingAccountRepository.findByCompanyId(companyId)
                    .map(com.hyrrapp.modules.billing.entity.BillingAccountEntity::getId)
                    .orElse(null);
        } else if (resolvedAccountId != null) {
            billingOwnershipGuard.assertCanAccessBillingAccount(auth, resolvedAccountId);
        }

        if (resolvedAccountId == null) {
            return CustomerUsagePeriodHistoryDto.builder().build();
        }

        List<UsagePeriodSummaryDto> current = periodSummaryRepository
                .findByBillingAccountIdAndStatus(resolvedAccountId, PeriodSummaryStatus.OPEN)
                .stream().map(this::toDto).collect(Collectors.toList());

        List<UsagePeriodSummaryDto> closed = periodSummaryRepository
                .findByBillingAccountId(resolvedAccountId, PageRequest.of(0, 24))
                .getContent().stream()
                .filter(s -> s.getStatus() == PeriodSummaryStatus.CLOSED || s.getStatus() == PeriodSummaryStatus.RECONCILIATION_REQUIRED)
                .map(this::toDto).collect(Collectors.toList());

        List<UsageRolloverDto> rollovers = usageRolloverService.getActiveRolloversForAccount(resolvedAccountId);

        List<UsageOverageDto> overages = overageCalculationService.getOveragesForAccount(resolvedAccountId, PageRequest.of(0, 24))
                .getContent();

        return CustomerUsagePeriodHistoryDto.builder()
                .billingAccountId(resolvedAccountId)
                .companyId(companyId)
                .currentPeriods(current)
                .closedPeriods(closed)
                .activeRollovers(rollovers)
                .overages(overages)
                .build();
    }

    @Override
    @Transactional
    public void notifyLateArrivingUsage(Long billingAccountId, String metricKey, LocalDateTime eventTimestamp, BigDecimal quantity) {
        if (eventTimestamp == null) return;
        String normKey = metricKey != null ? metricKey.trim().toLowerCase() : "";

        // Check if eventTimestamp belongs to a CLOSED period summary
        Optional<UsagePeriodSummaryEntity> closedPeriodOpt = periodSummaryRepository.findPeriodForTimestamp(
                billingAccountId, normKey, eventTimestamp
        );

        if (closedPeriodOpt.isPresent()) {
            UsagePeriodSummaryEntity summary = closedPeriodOpt.get();
            if (summary.getStatus() == PeriodSummaryStatus.CLOSED) {
                log.warn("Late-arriving usage detected for account: {}, metric: {}, timestamp: {}. Period id {} is CLOSED. Flagging for reconciliation.",
                        billingAccountId, normKey, eventTimestamp, summary.getId());

                summary.setStatus(PeriodSummaryStatus.RECONCILIATION_REQUIRED);
                periodSummaryRepository.save(summary);

                UsageReconciliationLogEntity recLog = UsageReconciliationLogEntity.builder()
                        .billingAccountId(billingAccountId)
                        .metricKey(normKey)
                        .periodSummaryId(summary.getId())
                        .discrepancyType(ReconciliationDiscrepancyType.LATE_USAGE_DETECTED)
                        .expectedQuantity(summary.getNetUsageQuantity())
                        .actualQuantity(summary.getNetUsageQuantity().add(quantity != null ? quantity : BigDecimal.ONE))
                        .status("DETECTED")
                        .actionTaken("Period marked RECONCILIATION_REQUIRED for admin review")
                        .build();

                reconciliationLogRepository.save(recLog);
            }
        }
    }

    private void updateUsageCalculations(UsagePeriodSummaryEntity summary, Long planId) {
        Long accountId = summary.getBillingAccountId();
        String metricKey = summary.getMetricKey();
        LocalDateTime start = summary.getPeriodStart();
        LocalDateTime end = summary.getPeriodEnd();

        // 1. Authoritative aggregation from Module 28
        BigDecimal netUsage = usageAggregationService.getAggregateUsage(accountId, metricKey, start, end);
        if (netUsage == null) {
            netUsage = BigDecimal.ZERO;
        }
        summary.setRawUsageQuantity(netUsage);
        summary.setNetUsageQuantity(netUsage);

        // 2. Resolve Included Allowance from Quota Policies (Module 29 / Plan)
        BigDecimal allowance = BigDecimal.ZERO;
        Optional<QuotaPolicyEntity> quotaOpt = resolveQuotaPolicy(accountId, planId, metricKey);
        if (quotaOpt.isPresent()) {
            BigDecimal limit = quotaOpt.get().getLimitQuantity();
            if (limit != null && limit.compareTo(BigDecimal.valueOf(-1)) == 0) {
                allowance = BigDecimal.valueOf(9999999); // Unlimited
            } else if (limit != null && limit.compareTo(BigDecimal.ZERO) >= 0) {
                allowance = limit;
            }
        }
        summary.setIncludedAllowance(allowance);

        // 3. Resolve active rollover applied
        BigDecimal rollover = usageRolloverService.getActiveRolloverQuantity(accountId, metricKey, start);
        if (rollover == null) {
            rollover = BigDecimal.ZERO;
        }
        summary.setRolloverApplied(rollover);

        // 4. Calculate total effective allowance & overage/unused
        BigDecimal totalEffective = allowance.add(rollover);
        summary.setTotalEffectiveAllowance(totalEffective);

        BigDecimal unused = totalEffective.subtract(netUsage).max(BigDecimal.ZERO);
        BigDecimal overage = netUsage.subtract(totalEffective).max(BigDecimal.ZERO);

        summary.setUnusedAllowance(unused);
        summary.setOverageQuantity(overage);
    }

    private Optional<QuotaPolicyEntity> resolveQuotaPolicy(Long billingAccountId, Long planId, String metricKey) {
        if (billingAccountId != null) {
            Optional<QuotaPolicyEntity> acc = quotaPolicyRepository.findAccountOverride(billingAccountId, metricKey);
            if (acc.isPresent()) return acc;
        }
        if (planId != null) {
            Optional<QuotaPolicyEntity> plan = quotaPolicyRepository.findPlanPolicy(planId, metricKey);
            if (plan.isPresent()) return plan;
        }
        return quotaPolicyRepository.findDefaultPolicy(metricKey);
    }

    private UsagePeriodSummaryDto toDto(UsagePeriodSummaryEntity e) {
        return UsagePeriodSummaryDto.builder()
                .id(e.getId())
                .billingAccountId(e.getBillingAccountId())
                .subscriptionId(e.getSubscriptionId())
                .metricKey(e.getMetricKey())
                .periodStart(e.getPeriodStart())
                .periodEnd(e.getPeriodEnd())
                .status(e.getStatus())
                .rawUsageQuantity(e.getRawUsageQuantity())
                .adjustmentsQuantity(e.getAdjustmentsQuantity())
                .netUsageQuantity(e.getNetUsageQuantity())
                .includedAllowance(e.getIncludedAllowance())
                .rolloverApplied(e.getRolloverApplied())
                .totalEffectiveAllowance(e.getTotalEffectiveAllowance())
                .unusedAllowance(e.getUnusedAllowance())
                .overageQuantity(e.getOverageQuantity())
                .isOverageBilled(e.getIsOverageBilled())
                .recalculationCount(e.getRecalculationCount())
                .idempotencyKey(e.getIdempotencyKey())
                .closedAt(e.getClosedAt())
                .closedBy(e.getClosedBy())
                .notes(e.getNotes())
                .build();
    }
}
