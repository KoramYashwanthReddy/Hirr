package com.hyrrapp.modules.support.integration.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.integration.contract.EventContractRegistry;
import com.hyrrapp.modules.support.integration.dto.CreateSubscriptionRequest;
import com.hyrrapp.modules.support.integration.dto.UpdateSubscriptionRequest;
import com.hyrrapp.modules.support.integration.dto.WebhookSubscriptionDto;
import com.hyrrapp.modules.support.integration.entity.ExternalIntegrationEntity;
import com.hyrrapp.modules.support.integration.entity.IntegrationAuditEventEntity;
import com.hyrrapp.modules.support.integration.entity.WebhookSubscriptionEntity;
import com.hyrrapp.modules.support.integration.repository.ExternalIntegrationRepository;
import com.hyrrapp.modules.support.integration.repository.IntegrationAuditEventRepository;
import com.hyrrapp.modules.support.integration.repository.WebhookSubscriptionRepository;
import com.hyrrapp.modules.support.integration.security.WebhookEndpointValidator;
import com.hyrrapp.modules.support.integration.service.WebhookSubscriptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookSubscriptionServiceImpl implements WebhookSubscriptionService {

    private final WebhookSubscriptionRepository subscriptionRepository;
    private final ExternalIntegrationRepository integrationRepository;
    private final IntegrationAuditEventRepository auditRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public WebhookSubscriptionDto createSubscription(String integrationId, CreateSubscriptionRequest request, String performedBy) {
        String effectiveIntegrationId = integrationId != null && !integrationId.isBlank()
                ? integrationId : request.getIntegrationId();

        if (effectiveIntegrationId == null || effectiveIntegrationId.isBlank()) {
            throw new IllegalArgumentException("integrationId is required");
        }

        ExternalIntegrationEntity integration = integrationRepository.findById(effectiveIntegrationId)
                .orElseThrow(() -> new IllegalArgumentException("Integration not found: " + effectiveIntegrationId));

        if ("REVOKED".equals(integration.getStatus())) {
            throw new IllegalStateException("Cannot create subscription for revoked integration: " + effectiveIntegrationId);
        }

        // Validate destination URL against SSRF and protocol policies
        WebhookEndpointValidator.validateEndpoint(request.getDestinationUrl());

        // Validate event types against registry
        if (request.getSelectedEventTypes() == null || request.getSelectedEventTypes().isEmpty()) {
            throw new IllegalArgumentException("At least one event type must be selected");
        }
        for (String eventType : request.getSelectedEventTypes()) {
            if (!EventContractRegistry.isValidEventType(eventType)) {
                throw new IllegalArgumentException("Unknown or unsupported event type: " + eventType);
            }
        }

        String eventTypesJson;
        try {
            eventTypesJson = objectMapper.writeValueAsString(request.getSelectedEventTypes());
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize selected event types", e);
        }

        String subscriptionId = "SUB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String contractVersion = request.getContractVersion() != null && !request.getContractVersion().isBlank()
                ? request.getContractVersion() : "1.0";

        WebhookSubscriptionEntity entity = WebhookSubscriptionEntity.builder()
                .subscriptionId(subscriptionId)
                .integrationId(effectiveIntegrationId)
                .destinationUrl(request.getDestinationUrl())
                .selectedEventTypes(eventTypesJson)
                .contractVersion(contractVersion)
                .status("ACTIVE")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        WebhookSubscriptionEntity saved = subscriptionRepository.save(entity);

        recordAudit("CREATE_SUBSCRIPTION", effectiveIntegrationId, performedBy,
                "Created webhook subscription " + subscriptionId + " to " + request.getDestinationUrl());

        log.info("Subscription {} created for integration {} by {}", subscriptionId, effectiveIntegrationId, performedBy);
        return toDto(saved);
    }

    @Override
    @Transactional
    public WebhookSubscriptionDto updateSubscription(String subscriptionId, UpdateSubscriptionRequest request, String performedBy) {
        WebhookSubscriptionEntity entity = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Webhook subscription not found: " + subscriptionId));

        if (request.getDestinationUrl() != null && !request.getDestinationUrl().isBlank()) {
            WebhookEndpointValidator.validateEndpoint(request.getDestinationUrl());
            entity.setDestinationUrl(request.getDestinationUrl());
        }

        if (request.getSelectedEventTypes() != null && !request.getSelectedEventTypes().isEmpty()) {
            for (String eventType : request.getSelectedEventTypes()) {
                if (!EventContractRegistry.isValidEventType(eventType)) {
                    throw new IllegalArgumentException("Unknown or unsupported event type: " + eventType);
                }
            }
            try {
                entity.setSelectedEventTypes(objectMapper.writeValueAsString(request.getSelectedEventTypes()));
            } catch (Exception e) {
                throw new RuntimeException("Failed to serialize selected event types", e);
            }
        }

        if (request.getContractVersion() != null && !request.getContractVersion().isBlank()) {
            entity.setContractVersion(request.getContractVersion());
        }

        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            entity.setStatus(request.getStatus());
        }
        entity.setUpdatedAt(Instant.now());

        WebhookSubscriptionEntity updated = subscriptionRepository.save(entity);
        recordAudit("UPDATE_SUBSCRIPTION", entity.getIntegrationId(), performedBy,
                "Updated webhook subscription " + subscriptionId);

        return toDto(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<WebhookSubscriptionDto> getSubscriptionById(String subscriptionId) {
        return subscriptionRepository.findById(subscriptionId).map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<WebhookSubscriptionDto> getSubscriptionsByIntegrationId(String integrationId) {
        return subscriptionRepository.findByIntegrationId(integrationId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public WebhookSubscriptionDto pauseSubscription(String subscriptionId, String reason, String performedBy) {
        WebhookSubscriptionEntity entity = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Webhook subscription not found: " + subscriptionId));

        entity.setStatus("SUSPENDED");
        entity.setUpdatedAt(Instant.now());
        WebhookSubscriptionEntity updated = subscriptionRepository.save(entity);

        recordAudit("PAUSE_SUBSCRIPTION", entity.getIntegrationId(), performedBy,
                "Suspended subscription " + subscriptionId + ": " + (reason != null ? reason : "Manual suspension"));

        return toDto(updated);
    }

    @Override
    @Transactional
    public WebhookSubscriptionDto resumeSubscription(String subscriptionId, String performedBy) {
        WebhookSubscriptionEntity entity = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Webhook subscription not found: " + subscriptionId));

        entity.setStatus("ACTIVE");
        entity.setUpdatedAt(Instant.now());
        WebhookSubscriptionEntity updated = subscriptionRepository.save(entity);

        recordAudit("RESUME_SUBSCRIPTION", entity.getIntegrationId(), performedBy,
                "Resumed subscription " + subscriptionId);

        return toDto(updated);
    }

    @Override
    @Transactional
    public void deleteSubscription(String subscriptionId, String performedBy) {
        WebhookSubscriptionEntity entity = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Webhook subscription not found: " + subscriptionId));

        entity.setStatus("ARCHIVED");
        entity.setUpdatedAt(Instant.now());
        subscriptionRepository.save(entity);

        recordAudit("ARCHIVE_SUBSCRIPTION", entity.getIntegrationId(), performedBy,
                "Archived subscription " + subscriptionId);
    }

    private WebhookSubscriptionDto toDto(WebhookSubscriptionEntity entity) {
        List<String> eventTypes = new ArrayList<>();
        if (entity.getSelectedEventTypes() != null) {
            try {
                eventTypes = objectMapper.readValue(entity.getSelectedEventTypes(), new TypeReference<List<String>>() {});
            } catch (Exception e) {
                log.warn("Failed to parse event types JSON: {}", entity.getSelectedEventTypes());
            }
        }

        return WebhookSubscriptionDto.builder()
                .subscriptionId(entity.getSubscriptionId())
                .integrationId(entity.getIntegrationId())
                .destinationUrl(entity.getDestinationUrl())
                .selectedEventTypes(eventTypes)
                .contractVersion(entity.getContractVersion())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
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

