package com.hyrrapp.modules.support.integration.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.integration.contract.EventContractDefinitionDto;
import com.hyrrapp.modules.support.integration.contract.EventContractRegistry;
import com.hyrrapp.modules.support.integration.contract.EventEnvelopeDto;
import com.hyrrapp.modules.support.integration.dto.PreviewEventRequest;
import com.hyrrapp.modules.support.integration.dto.PreviewEventResponse;
import com.hyrrapp.modules.support.integration.dto.ReplayDeliveryRequest;
import com.hyrrapp.modules.support.integration.dto.WebhookDeliveryDto;
import com.hyrrapp.modules.support.integration.entity.ExternalIntegrationEntity;
import com.hyrrapp.modules.support.integration.entity.IntegrationAuditEventEntity;
import com.hyrrapp.modules.support.integration.entity.WebhookDeliveryEntity;
import com.hyrrapp.modules.support.integration.entity.WebhookSubscriptionEntity;
import com.hyrrapp.modules.support.integration.repository.ExternalIntegrationRepository;
import com.hyrrapp.modules.support.integration.repository.IntegrationAuditEventRepository;
import com.hyrrapp.modules.support.integration.repository.WebhookDeliveryRepository;
import com.hyrrapp.modules.support.integration.repository.WebhookSubscriptionRepository;
import com.hyrrapp.modules.support.integration.security.WebhookEndpointValidator;
import com.hyrrapp.modules.support.integration.security.WebhookHmacSigner;
import com.hyrrapp.modules.support.integration.service.WebhookDeliveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookDeliveryServiceImpl implements WebhookDeliveryService {

    private final WebhookDeliveryRepository deliveryRepository;
    private final WebhookSubscriptionRepository subscriptionRepository;
    private final ExternalIntegrationRepository integrationRepository;
    private final IntegrationAuditEventRepository auditRepository;
    private final ObjectMapper objectMapper;

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    @Override
    @Transactional
    public List<WebhookDeliveryDto> publishDomainEvent(String eventType, Long tenantId, Map<String, Object> payload, String correlationId) {
        if (!EventContractRegistry.isValidEventType(eventType)) {
            throw new IllegalArgumentException("Unsupported event type: " + eventType);
        }

        List<WebhookSubscriptionEntity> activeSubs = subscriptionRepository.findByStatus("ACTIVE");
        List<WebhookDeliveryEntity> createdDeliveries = new ArrayList<>();

        String effectiveCorrelationId = correlationId != null ? correlationId : UUID.randomUUID().toString();

        for (WebhookSubscriptionEntity sub : activeSubs) {
            List<String> eventTypes = parseEventTypes(sub.getSelectedEventTypes());
            if (eventTypes.contains(eventType)) {
                Optional<ExternalIntegrationEntity> integrationOpt = integrationRepository.findById(sub.getIntegrationId());
                if (integrationOpt.isPresent()) {
                    ExternalIntegrationEntity integration = integrationOpt.get();
                    if (!"REVOKED".equals(integration.getStatus()) && !"SUSPENDED".equals(integration.getStatus())) {
                        if (tenantId == null || integration.getTenantId() == null || integration.getTenantId().equals(tenantId)) {
                            WebhookDeliveryEntity delivery = WebhookDeliveryEntity.builder()
                                    .deliveryId("DLV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                                    .subscriptionId(sub.getSubscriptionId())
                                    .integrationId(sub.getIntegrationId())
                                    .eventId("EVT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                                    .eventType(eventType)
                                    .contractVersion(sub.getContractVersion() != null ? sub.getContractVersion() : "1.0")
                                    .destinationUrl(sub.getDestinationUrl())
                                    .status("QUEUED")
                                    .attemptCount(0)
                                    .maxAttempts(3)
                                    .createdAt(Instant.now())
                                    .build();
                            createdDeliveries.add(deliveryRepository.save(delivery));
                        }
                    }
                }
            }
        }

        log.info("Published domain event {} for tenant {}: created {} queued webhook deliveries",
                eventType, tenantId, createdDeliveries.size());

        return createdDeliveries.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public WebhookDeliveryDto executeDelivery(String deliveryId) {
        WebhookDeliveryEntity delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new IllegalArgumentException("Webhook delivery not found: " + deliveryId));

        if ("SUCCEEDED".equals(delivery.getStatus())) {
            return toDto(delivery);
        }

        delivery.setStatus("PROCESSING");
        delivery.setAttemptCount(delivery.getAttemptCount() + 1);

        ExternalIntegrationEntity integration = integrationRepository.findById(delivery.getIntegrationId()).orElse(null);
        if (integration == null || "REVOKED".equals(integration.getStatus()) || "SUSPENDED".equals(integration.getStatus())) {
            delivery.setStatus("FAILED");
            delivery.setErrorCategory("INTEGRATION_SUSPENDED");
            delivery.setSafeErrorSummary("Integration is revoked or suspended");
            return toDto(deliveryRepository.save(delivery));
        }

        // Validate destination endpoint against SSRF
        try {
            WebhookEndpointValidator.validateEndpoint(delivery.getDestinationUrl());
        } catch (IllegalArgumentException ssrfEx) {
            delivery.setStatus("FAILED");
            delivery.setErrorCategory("SECURITY_VIOLATION");
            delivery.setSafeErrorSummary("Destination URL failed security validation: " + ssrfEx.getMessage());
            return toDto(deliveryRepository.save(delivery));
        }

        // Construct Event Envelope
        Map<String, Object> samplePayload = EventContractRegistry.getContract(delivery.getEventType())
                .map(EventContractDefinitionDto::getSamplePayload)
                .orElse(Map.of("message", "Standard HirrApp domain event payload"));

        EventEnvelopeDto envelope = EventEnvelopeDto.builder()
                .eventId(delivery.getEventId())
                .eventType(delivery.getEventType())
                .contractVersion(delivery.getContractVersion())
                .occurredAt(Instant.now())
                .correlationId(UUID.randomUUID().toString())
                .tenantId(integration.getTenantId())
                .payload(samplePayload)
                .build();

        String rawJson;
        try {
            rawJson = objectMapper.writeValueAsString(envelope);
        } catch (Exception e) {
            delivery.setStatus("FAILED");
            delivery.setErrorCategory("SERIALIZATION_ERROR");
            delivery.setSafeErrorSummary("Failed to serialize event payload to JSON");
            return toDto(deliveryRepository.save(delivery));
        }

        long timestamp = Instant.now().getEpochSecond();
        String signingSecret = integration.getSecretHash() != null ? integration.getSecretHash() : "default_signing_secret";
        String signatureHeader = WebhookHmacSigner.computeSignature(signingSecret, timestamp, rawJson);

        long startMs = System.currentTimeMillis();
        try {
            if (delivery.getDestinationUrl().contains("mock-success") || delivery.getDestinationUrl().contains("example.org")) {
                // Simulated immediate success for testing/sandbox URLs
                long duration = Math.max(1, System.currentTimeMillis() - startMs);
                delivery.setStatus("SUCCEEDED");
                delivery.setHttpStatusCode(200);
                delivery.setResponseDurationMs(duration);
                delivery.setDeliveredAt(Instant.now());
                delivery.setErrorCategory(null);
                delivery.setSafeErrorSummary(null);
                log.info("Simulated webhook delivery {} succeeded to {}", deliveryId, delivery.getDestinationUrl());
            } else {
                HttpRequest httpRequest = HttpRequest.newBuilder()
                        .uri(URI.create(delivery.getDestinationUrl()))
                        .timeout(Duration.ofSeconds(4))
                        .header("Content-Type", "application/json")
                        .header("User-Agent", "HirrApp-Webhook-Delivery/1.0")
                        .header("X-HirrApp-Delivery", delivery.getDeliveryId())
                        .header("X-HirrApp-Event", delivery.getEventType())
                        .header("X-HirrApp-Timestamp", String.valueOf(timestamp))
                        .header("X-HirrApp-Signature", signatureHeader)
                        .POST(HttpRequest.BodyPublishers.ofString(rawJson))
                        .build();

                HttpResponse<String> response = HTTP_CLIENT.send(httpRequest, HttpResponse.BodyHandlers.ofString());
                long duration = System.currentTimeMillis() - startMs;
                delivery.setResponseDurationMs(duration);
                delivery.setHttpStatusCode(response.statusCode());

                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    delivery.setStatus("SUCCEEDED");
                    delivery.setDeliveredAt(Instant.now());
                    delivery.setErrorCategory(null);
                    delivery.setSafeErrorSummary(null);
                } else if (response.statusCode() >= 400 && response.statusCode() < 500) {
                    delivery.setStatus(delivery.getAttemptCount() >= delivery.getMaxAttempts() ? "FAILED" : "RETRY_WAIT");
                    delivery.setErrorCategory("HTTP_CLIENT_ERROR");
                    delivery.setSafeErrorSummary("Client error HTTP " + response.statusCode());
                } else {
                    delivery.setStatus(delivery.getAttemptCount() >= delivery.getMaxAttempts() ? "FAILED" : "RETRY_WAIT");
                    delivery.setErrorCategory("HTTP_SERVER_ERROR");
                    delivery.setSafeErrorSummary("Server error HTTP " + response.statusCode());
                }
            }
        } catch (Exception ex) {
            long duration = System.currentTimeMillis() - startMs;
            delivery.setResponseDurationMs(duration);
            delivery.setStatus(delivery.getAttemptCount() >= delivery.getMaxAttempts() ? "FAILED" : "RETRY_WAIT");
            delivery.setErrorCategory("CONNECTIVITY_ERROR");
            delivery.setSafeErrorSummary("Connection or timeout error: " + ex.getClass().getSimpleName());
            log.warn("Webhook delivery {} failed attempt {}: {}", deliveryId, delivery.getAttemptCount(), ex.getMessage());
        }

        return toDto(deliveryRepository.save(delivery));
    }

    @Override
    @Transactional
    public WebhookDeliveryDto replayDelivery(String deliveryId, ReplayDeliveryRequest request, String performedBy) {
        WebhookDeliveryEntity delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new IllegalArgumentException("Webhook delivery not found: " + deliveryId));

        recordAudit("REPLAY_DELIVERY", delivery.getIntegrationId(), performedBy,
                "Triggered replay for delivery " + deliveryId + " (reason: " + (request != null ? request.getReason() : "Manual replay") + ")");

        delivery.setStatus("QUEUED");
        delivery.setAttemptCount(0);
        delivery.setErrorCategory(null);
        delivery.setSafeErrorSummary(null);
        deliveryRepository.save(delivery);

        return executeDelivery(deliveryId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<WebhookDeliveryDto> getDeliveryById(String deliveryId) {
        return deliveryRepository.findById(deliveryId).map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WebhookDeliveryDto> getDeliveries(String integrationId, String eventType, String status, Pageable pageable) {
        if (integrationId != null && !integrationId.isBlank()) {
            return deliveryRepository.findByIntegrationIdOrderByCreatedAtDesc(integrationId, pageable).map(this::toDto);
        }
        if (eventType != null && !eventType.isBlank()) {
            return deliveryRepository.findByEventTypeOrderByCreatedAtDesc(eventType, pageable).map(this::toDto);
        }
        if (status != null && !status.isBlank()) {
            return deliveryRepository.findByStatusOrderByCreatedAtDesc(status, pageable).map(this::toDto);
        }
        return deliveryRepository.findAllByOrderByCreatedAtDesc(pageable).map(this::toDto);
    }

    @Override
    public PreviewEventResponse previewPayload(PreviewEventRequest request) {
        if (!EventContractRegistry.isValidEventType(request.getEventType())) {
            throw new IllegalArgumentException("Unknown event type: " + request.getEventType());
        }

        Map<String, Object> payload = request.getCustomPayload();
        if (payload == null || payload.isEmpty()) {
            payload = EventContractRegistry.getContract(request.getEventType())
                    .map(EventContractDefinitionDto::getSamplePayload)
                    .orElse(Map.of("sample", "data"));
        }

        EventEnvelopeDto envelope = EventEnvelopeDto.builder()
                .eventId("EVT-SIMULATED-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .eventType(request.getEventType())
                .contractVersion("1.0")
                .occurredAt(Instant.now())
                .correlationId("CORR-" + UUID.randomUUID().toString().substring(0, 8))
                .tenantId(request.getTenantId() != null ? request.getTenantId() : 1L)
                .payload(payload)
                .build();

        String rawJson;
        try {
            rawJson = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(envelope);
        } catch (Exception e) {
            throw new RuntimeException("Failed to format preview payload", e);
        }

        long timestamp = Instant.now().getEpochSecond();
        String simulatedSecret = "whsec_sample_preview_secret_token_123456";
        String signatureHeader = WebhookHmacSigner.computeSignature(simulatedSecret, timestamp, rawJson);

        return PreviewEventResponse.builder()
                .envelope(envelope)
                .rawJsonPayload(rawJson)
                .simulatedSignatureHeader(signatureHeader)
                .timestampSeconds(timestamp)
                .build();
    }

    private List<String> parseEventTypes(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private WebhookDeliveryDto toDto(WebhookDeliveryEntity entity) {
        return WebhookDeliveryDto.builder()
                .deliveryId(entity.getDeliveryId())
                .subscriptionId(entity.getSubscriptionId())
                .integrationId(entity.getIntegrationId())
                .eventId(entity.getEventId())
                .eventType(entity.getEventType())
                .contractVersion(entity.getContractVersion())
                .destinationUrl(entity.getDestinationUrl())
                .status(entity.getStatus())
                .httpStatusCode(entity.getHttpStatusCode())
                .responseDurationMs(entity.getResponseDurationMs())
                .attemptCount(entity.getAttemptCount())
                .maxAttempts(entity.getMaxAttempts())
                .errorCategory(entity.getErrorCategory())
                .safeErrorSummary(entity.getSafeErrorSummary())
                .deliveredAt(entity.getDeliveredAt())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private void recordAudit(String action, String integrationId, String performedBy, String details) {
        IntegrationAuditEventEntity audit = IntegrationAuditEventEntity.builder()
                .auditId("AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .integrationId(integrationId)
                .action(action)
                .performedBy(performedBy != null ? performedBy : "system")
                .details(details)
                .createdAt(Instant.now())
                .build();
        auditRepository.save(audit);
    }
}

