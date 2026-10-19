package com.hyrrapp.modules.billing.usage;

import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.metering.UsageMetricEntity;
import com.hyrrapp.modules.billing.metering.UsageMetricRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.usage.dto.PeriodCloseRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class UsagePeriodCloseScheduler {

    private final SubscriptionRepository subscriptionRepository;
    private final UsageMetricRepository usageMetricRepository;
    private final UsagePeriodSummaryService periodSummaryService;
    private final UsageRolloverService usageRolloverService;

    /**
     * Periodic background task to detect subscriptions whose billing period has elapsed
     * and close usage periods, calculate rollovers, and trigger overage evaluation.
     */
    @Scheduled(cron = "${billing.usage.period-close.cron:0 0 * * * *}") // Every hour by default
    public void executeScheduledPeriodClose() {
        LocalDateTime now = LocalDateTime.now();
        log.info("Starting scheduled usage billing period close at {}", now);

        // 1. Expire stale rollovers
        try {
            int expiredCount = usageRolloverService.expireStaleRollovers(now);
            if (expiredCount > 0) {
                log.info("Expired {} stale usage rollovers", expiredCount);
            }
        } catch (Exception e) {
            log.error("Error expiring stale rollovers in scheduler", e);
        }

        // 2. Discover active subscriptions whose period has ended
        List<SubscriptionEntity> activeSubs = subscriptionRepository.findByStatus(SubscriptionStatus.ACTIVE);
        List<UsageMetricEntity> metrics = usageMetricRepository.findAll();

        int closedCount = 0;
        for (SubscriptionEntity sub : activeSubs) {
            if (sub.getBillingAccountId() == null) continue;
            if (sub.getCurrentPeriodEnd() != null && sub.getCurrentPeriodEnd().isBefore(now)) {
                for (UsageMetricEntity metric : metrics) {
                    try {
                        String idempotencyKey = "sched-close-" + sub.getBillingAccountId() + "-" + metric.getMetricKey() + "-" + sub.getCurrentPeriodEnd();
                        periodSummaryService.closePeriod(PeriodCloseRequest.builder()
                                .billingAccountId(sub.getBillingAccountId())
                                .subscriptionId(sub.getId())
                                .metricKey(metric.getMetricKey())
                                .periodStart(sub.getCurrentPeriodStart())
                                .periodEnd(sub.getCurrentPeriodEnd())
                                .idempotencyKey(idempotencyKey)
                                .notes("Automated period close by UsagePeriodCloseScheduler")
                                .build(), "scheduled-job");
                        closedCount++;
                    } catch (Exception e) {
                        log.error("Failed to close period for account: {}, metric: {}",
                                sub.getBillingAccountId(), metric.getMetricKey(), e);
                    }
                }
            }
        }

        log.info("Completed scheduled usage period close. Processed {} period summaries.", closedCount);
    }
}
