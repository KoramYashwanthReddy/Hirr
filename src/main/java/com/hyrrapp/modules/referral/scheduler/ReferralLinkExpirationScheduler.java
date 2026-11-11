package com.hyrrapp.modules.referral.scheduler;

import com.hyrrapp.modules.referral.service.ReferralTokenService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Scheduled background job for Module 14: Referral Link Lifecycle, Expiration & Revocation Management.
 * Periodically sweeps active referral tokens whose expiration timestamp has passed,
 * transitioning their status to EXPIRED in bounded batches.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReferralLinkExpirationScheduler {

    private final ReferralTokenService tokenService;

    private final AtomicLong totalSweptTokens = new AtomicLong(0);
    private final AtomicLong totalSweepExecutions = new AtomicLong(0);

    @Scheduled(fixedDelay = 60000, initialDelay = 15000)
    public void scheduleExpirationSweep() {
        runExpirationSweep();
    }

    /**
     * Executes an expiration sweep and updates operational metrics.
     * Can also be called directly by administrators or tests.
     *
     * @return count of tokens transitioned to EXPIRED in this sweep run
     */
    public int runExpirationSweep() {
        totalSweepExecutions.incrementAndGet();
        try {
            int swept = tokenService.sweepExpiredTokens();
            if (swept > 0) {
                totalSweptTokens.addAndGet(swept);
                log.info("Scheduled link expiration sweep marked {} tokens as EXPIRED (lifetime swept: {})",
                        swept, totalSweptTokens.get());
            }
            return swept;
        } catch (Exception ex) {
            log.error("Scheduled referral link expiration sweep encountered an error: {}", ex.getMessage(), ex);
            return 0;
        }
    }

    public long getTotalSweptTokens() {
        return totalSweptTokens.get();
    }

    public long getTotalSweepExecutions() {
        return totalSweepExecutions.get();
    }
}

