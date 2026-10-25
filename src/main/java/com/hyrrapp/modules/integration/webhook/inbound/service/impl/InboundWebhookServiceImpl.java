package com.hyrrapp.modules.integration.webhook.inbound.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService;
import com.hyrrapp.modules.integration.webhook.inbound.dto.InboundWebhookEventDto;
import com.hyrrapp.modules.integration.webhook.inbound.dto.InboundWebhookIngestResult;
import com.hyrrapp.modules.integration.webhook.inbound.dto.InboundWebhookStatsDto;
import com.hyrrapp.modules.integration.webhook.inbound.entity.InboundWebhookEvent;
import com.hyrrapp.modules.integration.webhook.inbound.model.InboundWebhookStatus;
import com.hyrrapp.modules.integration.webhook.inbound.repository.InboundWebhookEventRepository;
import com.hyrrapp.modules.integration.webhook.inbound.service.InboundWebhookService;
import com.hyrrapp.modules.integration.webhook.inbound.service.InboundWebhookVerificationService;
import com.hyrrapp.modules.superadmin.entity.AuditCategory;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class InboundWebhookServiceImpl implements InboundWebhookService {

    private static final int MAX_BODY_BYTES = 1024 * 1024; // 1MB payload ceiling

    private final InboundWebhookEventRepository eventRepository;
    private final InboundWebhookVerificationService verificationService;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationCredentialVaultService vaultService;
    private final SuperAdminAuditLogService auditLogService;
    private final Environment environment;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public InboundWebhookIngestResult ingestWebhook(String provider, Long instanceId, String rawBody, Map<String, String> headers, String clientIp) {
        if (provider == null || provider.isBlank()) {
            return InboundWebhookIngestResult.builder()
                    .accepted(false)
                    .status(InboundWebhookStatus.REJECTED)
                    .message("Missing integration provider parameter")
                    .build();
        }

        String normProvider = provider.toUpperCase(Locale.ROOT).trim();

        // 1. Guard against oversized payloads
        if (rawBody != null && rawBody.length() > MAX_BODY_BYTES) {
            log.warn("Rejected oversized inbound webhook for provider='{}' (size={} bytes)", normProvider, rawBody.length());
            return InboundWebhookIngestResult.builder()
                    .accepted(false)
                    .status(InboundWebhookStatus.REJECTED)
                    .message("Payload exceeds maximum permitted size of 1MB")
                    .build();
        }

        // 2. Resolve identifiers and tenant context
        String eventId = verificationService.resolveEventId(normProvider, rawBody, headers);
        String eventType = verificationService.resolveEventType(normProvider, rawBody, headers);
        String tenantId = null;

        IntegrationInstance instance = null;
        if (instanceId != null) {
            instance = instanceRepository.findById(instanceId).orElse(null);
            if (instance != null && instance.getCompanyId() != null) {
                tenantId = String.valueOf(instance.getCompanyId());
            }
        }

        // 3. Resolve signing secret
        String secret = resolveSigningSecret(normProvider, instance);
        if (secret == null || secret.isBlank()) {
            log.warn("No signing secret configured for provider='{}' (instanceId={})", normProvider, instanceId);
            recordAudit(normProvider, eventId, tenantId, "INBOUND_WEBHOOK_CONFIG_MISSING",
                    "Signing secret not configured for provider " + normProvider, AuditSeverity.HIGH, "REJECTED");

            return InboundWebhookIngestResult.builder()
                    .eventId(eventId)
                    .provider(normProvider)
                    .accepted(false)
                    .status(InboundWebhookStatus.REJECTED)
                    .message("Inbound webhook signing secret not configured")
                    .build();
        }

        // 4. Verify cryptographic signature & timestamp freshness
        boolean verified = verificationService.verifySignature(normProvider, rawBody, headers, secret);
        if (!verified) {
            log.warn("Invalid signature for inbound webhook provider='{}', eventId='{}' from ip='{}'", normProvider, eventId, clientIp);

            InboundWebhookEvent rejectedEvent = InboundWebhookEvent.builder()
                    .eventId(eventId)
                    .provider(normProvider)
                    .tenantId(tenantId)
                    .instanceId(instanceId)
                    .eventType(eventType)
                    .status(InboundWebhookStatus.REJECTED)
                    .signatureVerified(false)
                    .payloadSummary(verificationService.sanitizePayloadSummary(rawBody))
                    .errorMessage("Signature verification failed or timestamp expired")
                    .receivedAt(LocalDateTime.now())
                    .build();
            eventRepository.save(rejectedEvent);

            recordAudit(normProvider, eventId, tenantId, "INBOUND_WEBHOOK_SIGNATURE_FAILED",
                    "Cryptographic signature mismatch from IP " + clientIp, AuditSeverity.HIGH, "FAILED");

            return InboundWebhookIngestResult.builder()
                    .eventId(eventId)
                    .provider(normProvider)
                    .accepted(false)
                    .status(InboundWebhookStatus.REJECTED)
                    .message("Cryptographic signature verification failed")
                    .build();
        }

        // 5. Deduplication check (Idempotency)
        Optional<InboundWebhookEvent> existing = eventRepository.findByProviderAndEventId(normProvider, eventId);
        if (existing.isPresent()) {
            InboundWebhookEvent prev = existing.get();
            log.info("Duplicate inbound webhook detected for provider='{}', eventId='{}' (originalStatus={})",
                    normProvider, eventId, prev.getStatus());

            recordAudit(normProvider, eventId, tenantId, "INBOUND_WEBHOOK_DUPLICATE",
                    "Duplicate event received and suppressed", AuditSeverity.MEDIUM, "DUPLICATE");

            return InboundWebhookIngestResult.builder()
                    .eventId(eventId)
                    .provider(normProvider)
                    .accepted(true)
                    .duplicate(true)
                    .status(InboundWebhookStatus.DUPLICATE)
                    .message("Event already received and processed")
                    .build();
        }

        // 6. Special handshake handling (e.g. Slack url_verification)
        String challengeToken = null;
        if ("SLACK".equals(normProvider) && rawBody != null && rawBody.contains("url_verification")) {
            try {
                JsonNode root = objectMapper.readTree(rawBody);
                if ("url_verification".equals(root.path("type").asText())) {
                    challengeToken = root.path("challenge").asText();
                }
            } catch (Exception ignored) {
            }
        }

        // 7. Persist verified event
        InboundWebhookEvent event = InboundWebhookEvent.builder()
                .eventId(eventId)
                .provider(normProvider)
                .tenantId(tenantId)
                .instanceId(instanceId)
                .eventType(eventType)
                .status(InboundWebhookStatus.PROCESSED)
                .signatureVerified(true)
                .payloadSummary(verificationService.sanitizePayloadSummary(rawBody))
                .receivedAt(LocalDateTime.now())
                .processedAt(LocalDateTime.now())
                .build();
        eventRepository.save(event);

        recordAudit(normProvider, eventId, tenantId, "INBOUND_WEBHOOK_RECEIVED",
                "Successfully verified and processed event type: " + eventType, AuditSeverity.INFO, "SUCCESS");

        log.info("Inbound webhook successfully accepted: provider='{}', eventId='{}', type='{}'", normProvider, eventId, eventType);

        return InboundWebhookIngestResult.builder()
                .eventId(eventId)
                .provider(normProvider)
                .accepted(true)
                .duplicate(false)
                .status(InboundWebhookStatus.PROCESSED)
                .message("Inbound webhook verified and accepted")
                .challenge(challengeToken)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<InboundWebhookEventDto> listEvents(UserPrincipal principal, String provider, String status, int page, int size) {
        validatePrincipal(principal);
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));

        boolean isSuper = isSuperAdmin(principal);
        String currentTenant = resolveTenantId(principal);

        InboundWebhookStatus filterStatus = null;
        if (status != null && !status.isBlank()) {
            try {
                filterStatus = InboundWebhookStatus.valueOf(status.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
            }
        }

        if (!isSuper) {
            if (currentTenant == null) {
                throw new AccessDeniedException("Tenant context is required to inspect company webhooks");
            }
            if (provider != null && !provider.isBlank()) {
                return eventRepository.findByTenantIdAndProviderOrderByReceivedAtDesc(currentTenant, provider.toUpperCase(Locale.ROOT), pageRequest)
                        .map(InboundWebhookEventDto::fromEntity);
            }
            return eventRepository.findByTenantIdOrderByReceivedAtDesc(currentTenant, pageRequest)
                    .map(InboundWebhookEventDto::fromEntity);
        }

        // Super Admin / Platform Admin view
        if (provider != null && !provider.isBlank()) {
            return eventRepository.findByProviderOrderByReceivedAtDesc(provider.toUpperCase(Locale.ROOT), pageRequest)
                    .map(InboundWebhookEventDto::fromEntity);
        }

        return eventRepository.findAllByOrderByReceivedAtDesc(pageRequest)
                .map(InboundWebhookEventDto::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public InboundWebhookEventDto getEvent(UserPrincipal principal, Long id) {
        validatePrincipal(principal);
        InboundWebhookEvent event = eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Inbound webhook event not found"));

        if (!isSuperAdmin(principal)) {
            String currentTenant = resolveTenantId(principal);
            if (currentTenant == null || !currentTenant.equals(event.getTenantId())) {
                throw new AccessDeniedException("Access denied to event outside caller's tenant boundary");
            }
        }

        return InboundWebhookEventDto.fromEntity(event);
    }

    @Override
    @Transactional
    public InboundWebhookIngestResult replayEvent(UserPrincipal principal, Long id) {
        validatePrincipal(principal);
        InboundWebhookEvent event = eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Inbound webhook event not found"));

        if (!isSuperAdmin(principal)) {
            String currentTenant = resolveTenantId(principal);
            if (currentTenant == null || !currentTenant.equals(event.getTenantId())) {
                throw new AccessDeniedException("Access denied to replay event outside caller's tenant boundary");
            }
        }

        if (event.getStatus() == InboundWebhookStatus.REJECTED) {
            throw new BusinessException("Cannot replay an event that failed cryptographic signature verification");
        }

        event.setStatus(InboundWebhookStatus.PROCESSED);
        event.setProcessedAt(LocalDateTime.now());
        eventRepository.save(event);

        recordAudit(event.getProvider(), event.getEventId(), event.getTenantId(), "INBOUND_WEBHOOK_REPLAYED",
                "Manual replay executed by " + principal.getUsername(), AuditSeverity.MEDIUM, "SUCCESS");

        log.info("Inbound webhook event id={} (eventId='{}') replayed by principal='{}'",
                event.getId(), event.getEventId(), principal.getUsername());

        return InboundWebhookIngestResult.builder()
                .eventId(event.getEventId())
                .provider(event.getProvider())
                .accepted(true)
                .duplicate(false)
                .status(InboundWebhookStatus.PROCESSED)
                .message("Inbound webhook replayed successfully")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public InboundWebhookStatsDto getStats(UserPrincipal principal) {
        validatePrincipal(principal);

        LocalDateTime last24h = LocalDateTime.now().minusHours(24);
        long total = eventRepository.countSince(last24h);
        long processed = eventRepository.countByStatusSince(InboundWebhookStatus.PROCESSED, last24h);
        long duplicate = eventRepository.countByStatusSince(InboundWebhookStatus.DUPLICATE, last24h);
        long rejected = eventRepository.countByStatusSince(InboundWebhookStatus.REJECTED, last24h);
        long failed = eventRepository.countByStatusSince(InboundWebhookStatus.FAILED, last24h);

        Map<String, Long> providerStats = new LinkedHashMap<>();
        for (String p : List.of("GITHUB", "SLACK", "GREENHOUSE", "GENERIC")) {
            long pProcessed = eventRepository.countByProviderAndStatus(p, InboundWebhookStatus.PROCESSED);
            providerStats.put(p, pProcessed);
        }

        return InboundWebhookStatsDto.builder()
                .totalEventsReceived(total)
                .totalProcessed(processed)
                .totalDuplicate(duplicate)
                .totalRejected(rejected)
                .totalFailed(failed)
                .eventsByProvider(providerStats)
                .generatedAt(LocalDateTime.now())
                .build();
    }

    private String resolveSigningSecret(String provider, IntegrationInstance instance) {
        // 1. Try instance vault credentials if instance present
        if (instance != null && vaultService != null) {
            try {
                Map<String, String> creds = vaultService.getInternalDecryptedCredentials(instance.getId());
                if (creds != null) {
                    for (String key : List.of("webhookSecret", "signingSecret", "secret", "clientSecret", "apiKey")) {
                        String s = creds.get(key);
                        if (s != null && !s.isBlank()) return s.trim();
                    }
                }
            } catch (Exception e) {
                log.warn("Could not retrieve vault credentials for instance id={}: {}", instance.getId(), e.getMessage());
            }
        }

        // 2. Fall back to environment/configuration properties
        String propKey = "hyrrapp.integrations." + provider.toLowerCase(Locale.ROOT) + ".webhook-secret";
        String val = environment.getProperty(propKey);
        if (val != null && !val.isBlank()) return val.trim();

        // 3. Fall back to shared secret property
        String genericProp = environment.getProperty("hyrrapp.webhooks.inbound.shared-secret");
        if (genericProp != null && !genericProp.isBlank()) return genericProp.trim();

        return null;
    }

    private void recordAudit(String provider, String eventId, String tenantId, String action, String details, AuditSeverity severity, String outcome) {
        try {
            Long tId = null;
            if (tenantId != null && tenantId.matches("^\\d+$")) {
                tId = Long.parseLong(tenantId);
            }
            auditLogService.logAction(
                    null,
                    "system@hyrrapp.com",
                    null,
                    provider,
                    action,
                    details,
                    AuditCategory.WEBHOOK.name(),
                    severity,
                    outcome,
                    tId,
                    "{\"provider\":\"" + provider + "\",\"eventId\":\"" + eventId + "\"}"
            );
        } catch (Exception e) {
            log.warn("Failed recording inbound webhook audit event: {}", e.getMessage());
        }
    }

    private boolean isSuperAdmin(UserPrincipal principal) {
        if (principal == null) return false;
        if (principal.getRole() != null) {
            String roleName = principal.getRole().name();
            if ("SUPER_ADMIN".equals(roleName) || "ADMIN".equals(roleName)) return true;
        }
        if (principal.getAuthorities() != null) {
            return principal.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()));
        }
        return false;
    }

    private void validatePrincipal(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Full authentication required to access webhook management");
        }
    }

    private String resolveTenantId(UserPrincipal principal) {
        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId != null) return String.valueOf(tenantId);
        return null;
    }
}
