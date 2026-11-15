package com.hyrrapp.modules.support.integration.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.integration.dto.*;
import com.hyrrapp.modules.support.integration.entity.*;
import com.hyrrapp.modules.support.integration.repository.*;
import com.hyrrapp.modules.support.integration.security.SecretEncryptionUtil;
import com.hyrrapp.modules.support.integration.service.ExternalIntegrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExternalIntegrationServiceImpl implements ExternalIntegrationService {

    private final ExternalIntegrationRepository integrationRepository;
    private final WebhookSubscriptionRepository subscriptionRepository;
    private final IntegrationAuditEventRepository auditRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public ExternalIntegrationDto createIntegration(CreateIntegrationRequest request, String performedBy) {
        if (integrationRepository.findByIntegrationKey(request.getIntegrationKey()).isPresent()) {
            throw new IllegalArgumentException("Integration with key '" + request.getIntegrationKey() + "' already exists");
        }

        String integrationId = "INT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String generatedSecret = SecretEncryptionUtil.generateSecret();
        String secretHash = SecretEncryptionUtil.hashSecret(generatedSecret);
        String maskedSecret = SecretEncryptionUtil.maskSecret(generatedSecret);

        ExternalIntegrationEntity entity = ExternalIntegrationEntity.builder()
                .integrationId(integrationId)
                .integrationKey(request.getIntegrationKey())
                .name(request.getName())
                .description(request.getDescription())
                .integrationType(request.getIntegrationType() != null ? request.getIntegrationType() : "OUTBOUND_WEBHOOK")
                .ownerType(request.getOwnerType() != null ? request.getOwnerType() : "COMPANY")
                .tenantId(request.getTenantId())
                .status("ACTIVE")
                .secretHash(secretHash)
                .signingSecretMasked(maskedSecret)
                .contractVersions("1.0")
                .rateLimitPerMinute(request.getRateLimitPerMinute() != null ? request.getRateLimitPerMinute() : 120)
                .consecutiveFailures(0)
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        ExternalIntegrationEntity saved = integrationRepository.save(entity);

        recordAudit("CREATE_INTEGRATION", integrationId, performedBy,
                "Created integration " + request.getIntegrationKey());

        log.info("Integration {} created by {}. Secret generated and masked.", integrationId, performedBy);
        return toDto(saved);
    }

    @Override
    @Transactional
    public ExternalIntegrationDto updateIntegration(String integrationId, UpdateIntegrationRequest request, String performedBy) {
        ExternalIntegrationEntity entity = integrationRepository.findById(integrationId)
                .orElseThrow(() -> new IllegalArgumentException("Integration not found: " + integrationId));

        if ("REVOKED".equals(entity.getStatus())) {
            throw new IllegalStateException("Cannot update revoked integration " + integrationId);
        }

        if (request.getName() != null) entity.setName(request.getName());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        if (request.getStatus() != null && !"REVOKED".equals(request.getStatus())) {
            entity.setStatus(request.getStatus());
        }
        if (request.getRateLimitPerMinute() != null) entity.setRateLimitPerMinute(request.getRateLimitPerMinute());
        entity.setUpdatedBy(performedBy);

        ExternalIntegrationEntity updated = integrationRepository.save(entity);
        recordAudit("UPDATE_INTEGRATION", integrationId, performedBy, "Updated integration settings");
        return toDtoWithSubscriptions(updated);
    }

    @Override
    @Transactional
    public RotateSecretResponse rotateSecret(String integrationId, String performedBy) {
        ExternalIntegrationEntity entity = integrationRepository.findById(integrationId)
                .orElseThrow(() -> new IllegalArgumentException("Integration not found: " + integrationId));

        if ("REVOKED".equals(entity.getStatus())) {
            throw new IllegalStateException("Cannot rotate secret for revoked integration " + integrationId);
        }

        String newSecret = SecretEncryptionUtil.generateSecret();
        String secretHash = SecretEncryptionUtil.hashSecret(newSecret);
        String maskedSecret = SecretEncryptionUtil.maskSecret(newSecret);

        entity.setSecretHash(secretHash);
        entity.setSigningSecretMasked(maskedSecret);
        entity.setUpdatedBy(performedBy);
        integrationRepository.save(entity);

        recordAudit("ROTATE_SECRET", integrationId, performedBy, "Rotated integration signing secret");
        log.info("Signing secret rotated for integration {} by {}", integrationId, performedBy);

        return RotateSecretResponse.builder()
                .integrationId(integrationId)
                .integrationKey(entity.getIntegrationKey())
                .newSigningSecret(newSecret) // returned only once!
                .signingSecretMasked(maskedSecret)
                .rotatedAt(Instant.now())
                .build();
    }

    @Override
    @Transactional
    public ExternalIntegrationDto revokeIntegration(String integrationId, String reason, String performedBy) {
        ExternalIntegrationEntity entity = integrationRepository.findById(integrationId)
                .orElseThrow(() -> new IllegalArgumentException("Integration not found: " + integrationId));

        entity.setStatus("REVOKED");
        entity.setRevokedAt(Instant.now());
        entity.setRevokedBy(performedBy);
        entity.setRevocationReason(reason);
        entity.setUpdatedBy(performedBy);

        ExternalIntegrationEntity saved = integrationRepository.save(entity);

        // Also suspend associated subscriptions
        List<WebhookSubscriptionEntity> subs = subscriptionRepository.findByIntegrationId(integrationId);
        for (WebhookSubscriptionEntity sub : subs) {
            sub.setStatus("SUSPENDED");
            subscriptionRepository.save(sub);
        }

        recordAudit("REVOKE_INTEGRATION", integrationId, performedBy, "Revoked integration: " + reason);
        log.warn("Integration {} revoked by {}: {}", integrationId, performedBy, reason);
        return toDtoWithSubscriptions(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ExternalIntegrationDto> getIntegrationById(String integrationId) {
        return integrationRepository.findById(integrationId).map(this::toDtoWithSubscriptions);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ExternalIntegrationDto> getIntegrations(Long tenantId, String status, Pageable pageable) {
        Page<ExternalIntegrationEntity> page;
        if (tenantId != null) {
            page = integrationRepository.findByTenantIdOrderByCreatedAtDesc(tenantId, pageable);
        } else if (status != null && !status.isBlank()) {
            page = integrationRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
        } else {
            page = integrationRepository.findAllByOrderByCreatedAtDesc(pageable);
        }
        return page.map(this::toDto);
    }

    private void recordAudit(String action, String integrationId, String performedBy, String details) {
        IntegrationAuditEventEntity audit = IntegrationAuditEventEntity.builder()
                .auditId("SIA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .action(action)
                .integrationId(integrationId)
                .performedBy(performedBy != null ? performedBy : "SYSTEM")
                .details(details)
                .createdAt(Instant.now())
                .build();
        auditRepository.save(audit);
    }

    private ExternalIntegrationDto toDto(ExternalIntegrationEntity entity) {
        return ExternalIntegrationDto.builder()
                .integrationId(entity.getIntegrationId())
                .integrationKey(entity.getIntegrationKey())
                .name(entity.getName())
                .description(entity.getDescription())
                .integrationType(entity.getIntegrationType())
                .ownerType(entity.getOwnerType())
                .tenantId(entity.getTenantId())
                .status(entity.getStatus())
                .signingSecretMasked(entity.getSigningSecretMasked())
                .contractVersions(entity.getContractVersions())
                .rateLimitPerMinute(entity.getRateLimitPerMinute())
                .lastSuccessfulDeliveryAt(entity.getLastSuccessfulDeliveryAt())
                .lastFailedDeliveryAt(entity.getLastFailedDeliveryAt())
                .consecutiveFailures(entity.getConsecutiveFailures())
                .revokedAt(entity.getRevokedAt())
                .revokedBy(entity.getRevokedBy())
                .revocationReason(entity.getRevocationReason())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .build();
    }

    private ExternalIntegrationDto toDtoWithSubscriptions(ExternalIntegrationEntity entity) {
        ExternalIntegrationDto dto = toDto(entity);
        List<WebhookSubscriptionEntity> subs = subscriptionRepository.findByIntegrationId(entity.getIntegrationId());
        dto.setSubscriptions(subs.stream().map(s -> WebhookSubscriptionDto.builder()
                .subscriptionId(s.getSubscriptionId())
                .integrationId(s.getIntegrationId())
                .destinationUrl(s.getDestinationUrl())
                .selectedEventTypes(deserializeList(s.getSelectedEventTypes()))
                .contractVersion(s.getContractVersion())
                .status(s.getStatus())
                .createdAt(s.getCreatedAt())
                .updatedAt(s.getUpdatedAt())
                .build()).collect(Collectors.toList()));
        return dto;
    }

    private List<String> deserializeList(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}

