package com.hyrrapp.common.iam.jml;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Lock-coordinated scheduler for Module 46 scheduled JML transitions.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JmlLifecycleScheduler {
    private final JmlLifecycleService jmlService;

    @Scheduled(fixedDelayString = "${hyrrapp.iam.jml.poll-ms:60000}")
    public void processScheduledJmlTransitions() {
        int processed = jmlService.processScheduledTransitions(Instant.now());
        if (processed > 0) {
            log.info("Processed {} scheduled JML lifecycle cases", processed);
        }
    }
}
