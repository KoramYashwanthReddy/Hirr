package com.hyrrapp.modules.resumeintelligence.orchestration.scheduler;

import com.hyrrapp.modules.resumeintelligence.orchestration.service.ResumeProcessingQueueService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class ResumeProcessingScheduler {

    private final ResumeProcessingQueueService queueService;

    public ResumeProcessingScheduler(ResumeProcessingQueueService queueService) {
        this.queueService = queueService;
    }

    /**
     * Periodically check for jobs requiring retry and recover stale jobs.
     */
    @Scheduled(fixedDelay = 15000)
    public void scheduleRecoveryAndRetries() {
        try {
            queueService.processRetryJobs();
            queueService.recoverStaleRunningJobs();
        } catch (Exception ex) {
            log.error("Error during scheduled resume processing recovery: {}", ex.getMessage());
        }
    }
}

