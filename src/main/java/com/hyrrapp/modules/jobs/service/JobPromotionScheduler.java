package com.hyrrapp.modules.jobs.service;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Scheduled background processor for job promotions (Module 18).
 * Periodically activates due scheduled promotions and expires finished promotions.
 */
@Slf4j
@Service
public class JobPromotionScheduler {

    private final JobPromotionService jobPromotionService;

    @Getter
    @Setter
    private Clock clock = Clock.systemDefaultZone();

    // Observability metrics
    @Getter private final AtomicLong scheduledPromotionsActivatedCount = new AtomicLong(0);
    @Getter private final AtomicLong expiredPromotionsCount = new AtomicLong(0);
    @Getter private final AtomicLong schedulerErrorsCount = new AtomicLong(0);

    @Autowired
    public JobPromotionScheduler(JobPromotionService jobPromotionService) {
        this.jobPromotionService = jobPromotionService;
    }

    /**
     * Polls and activates scheduled promotions whose start time has arrived.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.jobs.promotion.activate-interval-ms:15000}")
    public int pollAndActivateScheduledPromotions() {
        try {
            LocalDateTime now = LocalDateTime.now(clock);
            int count = jobPromotionService.processDuePromotions(now);
            if (count > 0) {
                scheduledPromotionsActivatedCount.addAndGet(count);
                log.info("JobPromotionScheduler activated {} due promotions at {}", count, now);
            }
            return count;
        } catch (Exception e) {
            schedulerErrorsCount.incrementAndGet();
            log.error("JobPromotionScheduler error activating scheduled promotions: {}", e.getMessage(), e);
            return 0;
        }
    }

    /**
     * Sweeps and transitions completed promotions whose end time has elapsed.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.jobs.promotion.expire-interval-ms:30000}")
    public int sweepAndExpirePromotions() {
        try {
            LocalDateTime now = LocalDateTime.now(clock);
            int count = jobPromotionService.processExpiredPromotions(now);
            if (count > 0) {
                expiredPromotionsCount.addAndGet(count);
                log.info("JobPromotionScheduler expired {} completed promotions at {}", count, now);
            }
            return count;
        } catch (Exception e) {
            schedulerErrorsCount.incrementAndGet();
            log.error("JobPromotionScheduler error expiring promotions: {}", e.getMessage(), e);
            return 0;
        }
    }
}
