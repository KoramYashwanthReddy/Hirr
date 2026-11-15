package com.hyrrapp.modules.support.delivery.service;

import com.hyrrapp.modules.support.delivery.dto.*;

import java.util.List;
import java.util.Optional;

public interface ReliableDeliveryService {

    DeliveryGovernanceSummaryDto getSummary();

    List<OutboxEventDto> getOutboxEvents(String status, String eventType, String tenantId);

    Optional<OutboxEventDto> getOutboxEventById(String eventId);

    List<ConsumerInboxDto> getConsumerInboxRecords(String consumerName, String status);

    List<DeliveryFailureDto> getDeliveryFailures();

    DeliveryRetryResultDto retryOutboxEvent(String eventId, String actor);
}

