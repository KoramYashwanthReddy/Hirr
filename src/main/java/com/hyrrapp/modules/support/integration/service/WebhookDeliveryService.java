package com.hyrrapp.modules.support.integration.service;

import com.hyrrapp.modules.support.integration.dto.PreviewEventRequest;
import com.hyrrapp.modules.support.integration.dto.PreviewEventResponse;
import com.hyrrapp.modules.support.integration.dto.ReplayDeliveryRequest;
import com.hyrrapp.modules.support.integration.dto.WebhookDeliveryDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface WebhookDeliveryService {
    List<WebhookDeliveryDto> publishDomainEvent(String eventType, Long tenantId, Map<String, Object> payload, String correlationId);
    WebhookDeliveryDto executeDelivery(String deliveryId);
    WebhookDeliveryDto replayDelivery(String deliveryId, ReplayDeliveryRequest request, String performedBy);
    Optional<WebhookDeliveryDto> getDeliveryById(String deliveryId);
    Page<WebhookDeliveryDto> getDeliveries(String integrationId, String eventType, String status, Pageable pageable);
    PreviewEventResponse previewPayload(PreviewEventRequest request);
}

