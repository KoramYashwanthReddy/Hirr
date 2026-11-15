package com.hyrrapp.modules.support.integration.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.integration.dto.InboundWebhookResponse;
import com.hyrrapp.modules.support.integration.entity.ExternalIntegrationEntity;
import com.hyrrapp.modules.support.integration.entity.InboundWebhookRecordEntity;
import com.hyrrapp.modules.support.integration.entity.IntegrationAuditEventEntity;
import com.hyrrapp.modules.support.integration.repository.ExternalIntegrationRepository;
import com.hyrrapp.modules.support.integration.repository.InboundWebhookRecordRepository;
import com.hyrrapp.modules.support.integration.repository.IntegrationAuditEventRepository;
import com.hyrrapp.modules.support.integration.security.WebhookHmacSigner;
import com.hyrrapp.modules.support.integration.service.InboundWebhookService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class InboundWebhookServiceImpl implements InboundWebhookService {

    private final InboundWebhookRecordRepository inboundRepository;
    private final ExternalIntegrationRepository integrationRepository;
    private final IntegrationAuditEventRepository auditRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public InboundWebhookResponse processInboundWebhook(String integrationId, String signatureHeader, Long timestampHeader, String idempotencyKey, String payloadJson, String ipAddress) {
        ExternalIntegrationEntity integration = integrationRepository.findById(integrationId).orElse(null);
        if (integration == null) {
            return InboundWebhookResponse.builder()
                    .recordId(null)
                    .status("REJECTED")
                    .message("Unknown integration: " + integrationId)
                    .receivedAt(Instant.now())
                    .build();
        }

        if (!"ACTIVE".equals(integration.getStatus())) {
            return InboundWebhookResponse.builder()
                    .recordId(null)
                    .status("REJECTED")
                    .message("Integration is not active: " + integration.getStatus())
                    .receivedAt(Instant.now())
                    .build();
        }

        if (timestampHeader == null || !WebhookHmacSigner.isValidTimestamp(timestampHeader)) {
            return InboundWebhookResponse.builder()
                    .recordId(null)
                    .status("REJECTED")
                    .message("Timestamp expired or out of 5-minute replay window")
                    .receivedAt(Instant.now())
                    .build();
        }

        String secret = integration.getSecretHash() != null ? integration.getSecretHash() : "";
        if (!WebhookHmacSigner.verifySignature(secret, timestampHeader, payloadJson, signatureHeader)) {
            return InboundWebhookResponse.builder()
                    .recordId(null)
                    .status("REJECTED")
                    .message("Invalid HMAC signature")
                    .receivedAt(Instant.now())
                    .build();
        }

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return InboundWebhookResponse.builder()
                    .recordId(null)
                    .status("REJECTED")
                    .message("Missing idempotencyKey header or parameter")
                    .receivedAt(Instant.now())
                    .build();
        }

        // Deduplication check
        Optional<InboundWebhookRecordEntity> existingRecord = inboundRepository.findByIntegrationIdAndIdempotencyKey(integrationId, idempotencyKey);
        if (existingRecord.isPresent()) {
            log.info("Duplicate inbound webhook detected for integration {} with idempotencyKey {}", integrationId, idempotencyKey);
            return InboundWebhookResponse.builder()
                    .recordId(existingRecord.get().getRecordId())
                    .status("DUPLICATE")
                    .message("Duplicate webhook event previously processed")
                    .receivedAt(existingRecord.get().getCreatedAt())
                    .build();
        }

        String eventId = "INB-EVT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String eventType = "INBOUND_GENERIC";
        String contractVersion = "1.0";

        try {
            JsonNode rootNode = objectMapper.readTree(payloadJson);
            if (rootNode.has("eventId")) eventId = rootNode.get("eventId").asText();
            if (rootNode.has("eventType")) eventType = rootNode.get("eventType").asText();
            if (rootNode.has("contractVersion")) contractVersion = rootNode.get("contractVersion").asText();
        } catch (Exception e) {
            log.warn("Payload is not standard JSON event envelope, persisting raw body");
        }

        String recordId = "INB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        InboundWebhookRecordEntity record = InboundWebhookRecordEntity.builder()
                .recordId(recordId)
                .integrationId(integrationId)
                .eventId(eventId)
                .eventType(eventType)
                .contractVersion(contractVersion)
                .idempotencyKey(idempotencyKey)
                .status("PROCESSED")
                .payloadJson(payloadJson)
                .createdAt(Instant.now())
                .build();

        InboundWebhookRecordEntity saved = inboundRepository.save(record);

        recordAudit("INBOUND_WEBHOOK_ACCEPTED", integrationId, "inbound:" + (ipAddress != null ? ipAddress : "external"),
                "Accepted inbound webhook " + recordId + " event=" + eventType + " idempotencyKey=" + idempotencyKey);

        return InboundWebhookResponse.builder()
                .recordId(saved.getRecordId())
                .status("ACCEPTED")
                .message("Inbound webhook accepted and verified successfully")
                .receivedAt(saved.getCreatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<InboundWebhookRecordEntity> getInboundRecords(String integrationId, Pageable pageable) {
        return inboundRepository.findByIntegrationIdOrderByCreatedAtDesc(integrationId, pageable);
    }

    private void recordAudit(String action, String integrationId, String performedBy, String details) {
        IntegrationAuditEventEntity audit = IntegrationAuditEventEntity.builder()
                .auditId("AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .integrationId(integrationId)
                .action(action)
                .performedBy(performedBy)
                .details(details)
                .createdAt(Instant.now())
                .build();
        auditRepository.save(audit);
    }
}

