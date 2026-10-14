package com.hyrrapp.modules.integration.communication;
import com.hyrrapp.modules.integration.adapter.core.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
@Component @RequiredArgsConstructor @Slf4j
public class IntegrationDeliveryScheduler {
    private final IntegrationDeliveryService deliveries;
    @Scheduled(fixedDelayString = "${hyrrapp.integration.delivery-poll-interval-ms:5000}")
    public void processDueDeliveries() { for (Long id : deliveries.dueIds()) deliveries.claim(id).ifPresent(d -> { try { deliveries.complete(id, deliveries.deliver(d)); } catch (AdapterException ex) { deliveries.complete(id, AdapterOperationResult.failure("SEND_NOTIFICATION", ex.getErrorCode(), ex.getMessage(), 0)); } catch (Exception ex) { deliveries.complete(id, AdapterOperationResult.failure("SEND_NOTIFICATION", AdapterErrorCode.INTERNAL_INTEGRATION_ERROR, "Delivery processing failed", 0)); log.warn("Integration delivery {} failed", id, ex); } }); }
}
