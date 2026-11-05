package com.hyrrapp.modules.billing.invoice.service;

import com.hyrrapp.modules.billing.scheduler.BillingDistributedJobCoordinator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class InvoiceDeliveryScheduler {

    private final InvoiceDocumentDeliveryService deliveryService;
    private final BillingDistributedJobCoordinator jobCoordinator;

    /**
     * Periodically sweeps and retries eligible invoice document delivery operations.
     * Coordinated across instances via BillingDistributedJobCoordinator.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.billing.invoice.retry-poll-ms:30000}", initialDelay = 15000)
    public void sweepDeliveryRetries() {
        jobCoordinator.executeWithLock("invoice-delivery-retries", 60, () -> {
            try {
                Map<String, Object> result = deliveryService.processPendingRetries();
                int attempted = (int) result.getOrDefault("attempted", 0);
                if (attempted > 0) {
                    log.info("Invoice delivery scheduler executed: attempted={}, succeeded={}, failed={}",
                            result.get("attempted"), result.get("succeeded"), result.get("failed"));
                }
            } catch (Exception e) {
                log.error("Error running invoice delivery retry sweep: {}", e.getMessage(), e);
                throw e;
            }
        });
    }
}
