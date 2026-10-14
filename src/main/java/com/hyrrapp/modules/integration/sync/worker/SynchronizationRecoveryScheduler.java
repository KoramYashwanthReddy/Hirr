package com.hyrrapp.modules.integration.sync.worker;

import com.hyrrapp.modules.integration.sync.model.SynchronizationRunStatus;
import com.hyrrapp.modules.integration.sync.repository.SynchronizationRunRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;

@Component @RequiredArgsConstructor
public class SynchronizationRecoveryScheduler {
    private final SynchronizationRunRepository runRepository;
    private final SynchronizationWorker worker;

    @Scheduled(fixedDelayString = "${hyrrapp.integration.sync-recovery-interval-ms:15000}")
    public void recoverDueRuns() {
        runRepository.findByStatusAndNextRetryAtLessThanEqual(SynchronizationRunStatus.RECOVERABLE, LocalDateTime.now())
                .forEach(run -> { if (runRepository.claimRecovery(run.getId(), LocalDateTime.now()) == 1) worker.executeAsync(run.getId()); });
    }
}
