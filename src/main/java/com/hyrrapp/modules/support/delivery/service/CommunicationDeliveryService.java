package com.hyrrapp.modules.support.delivery.service;

import com.hyrrapp.modules.support.delivery.dto.*;

import java.util.List;
import java.util.Optional;

public interface CommunicationDeliveryService {

    CommunicationDeliveryDto registerDelivery(CreateCommunicationDeliveryRequest request);

    CommunicationDeliveryDto recordAttempt(RecordDeliveryAttemptRequest request);

    Optional<CommunicationDeliveryDto> getDeliveryById(String deliveryId);

    List<CommunicationDeliveryDto> listDeliveries(String channel, DeliveryState status, String ticketReference, int page, int size);

    CommunicationDeliveryDto retryDelivery(String deliveryId, String reason, String actor);

    CommunicationDeliveryDto cancelDelivery(String deliveryId, String reason, String actor);

    CommunicationDeliveryDto deadLetterDelivery(String deliveryId, String reason, String actor);

    CommunicationDeliverySummaryDto getOperationalSummary();

    List<RetryPolicyConfigDto> getRetryPolicies();

    RetryPolicyConfigDto updateRetryPolicy(String channel, RetryPolicyConfigDto updatedPolicy);
}

