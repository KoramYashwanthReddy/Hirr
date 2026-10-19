package com.hyrrapp.modules.billing.contract.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class EnterpriseContractSchedulerService {

    private final EnterpriseContractLifecycleService lifecycleService;

    /**
     * Executes hourly to activate scheduled contracts whose start date has arrived
     * and expire active contracts whose end date has passed.
     */
    @Scheduled(cron = "0 0 * * * *")
    public void runScheduledContractLifecycle() {
        log.info("CONTRACT SCHEDULER: Initiating automated lifecycle pass for contracts...");
        try {
            lifecycleService.processScheduledActivationsAndExpirations();
            log.info("CONTRACT SCHEDULER: Lifecycle pass completed successfully.");
        } catch (Exception ex) {
            log.error("CONTRACT SCHEDULER ERROR: Failed to execute automated contract lifecycle pass", ex);
        }
    }
}
