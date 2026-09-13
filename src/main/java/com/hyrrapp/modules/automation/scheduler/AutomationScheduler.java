package com.hyrrapp.modules.automation.scheduler;

import com.hyrrapp.modules.automation.config.AutomationProperties;
import com.hyrrapp.modules.automation.engine.EventProcessor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class AutomationScheduler {

    private final EventProcessor eventProcessor;
    private final AutomationProperties automationProperties;

    @Scheduled(fixedDelayString = "${hyrrapp.automation.poll-interval-ms:30000}")
    public void runAutomationCycle() {
        if (!automationProperties.isEnabled()) {
            return;
        }

        try {
            int processedEvents = eventProcessor.processPendingEvents();
            int retriedExecutions = eventProcessor.processRetryableExecutions();

            if (processedEvents > 0 || retriedExecutions > 0) {
                log.info("Automation cycle complete: {} events processed, {} executions retried",
                        processedEvents, retriedExecutions);
            }
        } catch (Exception ex) {
            log.error("Error during automation cycle execution: {}", ex.getMessage(), ex);
        }
    }
}
