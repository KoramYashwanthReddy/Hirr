package com.hyrrapp.modules.billing.webhook;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.entity.BillingSettingEntity;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class WebhookIngestionServiceImpl implements WebhookIngestionService {

    private static final int MAX_PAYLOAD_SIZE = 262144; // 256 KB

    private final BillingWebhookEventRepository webhookEventRepository;
    private final BillingSettingRepository settingRepository;
    private final RazorpayHelperService razorpayHelper;
    private final ObjectMapper objectMapper;

    @Autowired
    @Lazy
    private WebhookEventProcessingService eventProcessingService;

    @Autowired
    private WebhookEventPersistenceService eventPersistenceService;

    @Autowired(required = false)
    private com.hyrrapp.modules.billing.security.protection.DataProtectionEncryptionService encryptionService;

    @Override
    @Transactional
    public WebhookIngestionResult ingestWebhook(PaymentProviderType provider, String rawPayload, String signature, String headerEventId) {
        return ingestWebhookBytes(provider,
                rawPayload == null ? null : rawPayload.getBytes(StandardCharsets.UTF_8), signature, headerEventId);
    }

    @Override
    @Transactional
    public WebhookIngestionResult ingestWebhookBytes(PaymentProviderType provider, byte[] rawPayloadBytes,
                                                      String signature, String headerEventId) {
        if (provider != PaymentProviderType.RAZORPAY) {
            return WebhookIngestionResult.rejected("Webhook provider is not supported", 400);
        }
        // 1. Raw Payload Validation
        if (rawPayloadBytes == null || rawPayloadBytes.length == 0) {
            log.warn("FAIL-CLOSED: Webhook rejected due to empty payload for provider {}", provider);
            return WebhookIngestionResult.rejected("Payload is missing or empty", 400);
        }

        if (rawPayloadBytes.length > MAX_PAYLOAD_SIZE) {
            log.warn("FAIL-CLOSED: Webhook payload exceeds 256KB size limit ({} bytes) for provider {}", rawPayloadBytes.length, provider);
            return WebhookIngestionResult.rejected("Payload exceeds maximum size limit of 256KB", 400);
        }

        // 2. Signature Validation
        if (!StringUtils.hasText(signature)) {
            log.warn("FAIL-CLOSED: Webhook signature is missing for provider {}", provider);
            return WebhookIngestionResult.rejected("Signature is missing or blank", 400);
        }

        // 3. Provider Secret Resolution & Fail-Closed Authentication
        java.util.List<String> secrets = resolveWebhookSecrets(provider);
        if (secrets.isEmpty()) {
            log.error("FAIL-CLOSED: Webhook secret not configured for provider {}. Ingestion strictly forbidden.", provider);
            return WebhookIngestionResult.rejected("Webhook secret not configured", 503);
        }

        String trimmedSignature = signature.trim();
        if (provider == PaymentProviderType.RAZORPAY) {
            if (!trimmedSignature.matches("^[a-fA-F0-9]{64}$")) {
                log.warn("FAIL-CLOSED: Malformed Razorpay signature format (length: {})", trimmedSignature.length());
                return WebhookIngestionResult.rejected("Invalid webhook signature: malformed format", 400);
            }
        }

        // Check all configured keys to support controlled key rotation without
        // exposing which key matched through an early-return timing difference.
        boolean validSignature = false;
        for (String secret : secrets) {
            validSignature |= razorpayHelper.verifyWebhookSignature(rawPayloadBytes, signature, secret);
        }
        if (!validSignature) {
            log.warn("FAIL-CLOSED: Invalid webhook signature received for provider {}", provider);
            return WebhookIngestionResult.rejected("Invalid webhook signature", 400);
        }

        // Decode only after verifying the exact provider-signed bytes. Never let
        // replacement characters alter the payload that was authenticated.
        final String rawPayload;
        try {
            rawPayload = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                    .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                    .decode(java.nio.ByteBuffer.wrap(rawPayloadBytes)).toString();
        } catch (java.nio.charset.CharacterCodingException ex) {
            return WebhookIngestionResult.rejected("Webhook payload is not valid UTF-8", 400);
        }
        if (!StringUtils.hasText(rawPayload)) {
            return WebhookIngestionResult.rejected("Payload is missing or empty", 400);
        }

        // 4. Payload Parsing
        String providerEventId = null;
        String eventType = "unknown";
        try {
            JsonNode root = objectMapper.readTree(rawPayload);
            // The body is covered by the provider signature; the event-id header is not.
            // Prefer the authenticated body ID and reject a conflicting unsigned header.
            if (root.has("id") && StringUtils.hasText(root.get("id").asText())) {
                providerEventId = root.get("id").asText().trim();
                if (StringUtils.hasText(headerEventId)
                        && !providerEventId.equals(headerEventId.trim())) {
                    return WebhookIngestionResult.rejected("Webhook event ID header does not match signed payload", 400);
                }
            }

            if (root.has("event") && StringUtils.hasText(root.get("event").asText())) {
                eventType = root.get("event").asText().trim();
            }
        } catch (Exception e) {
            log.warn("Malformed JSON received in authenticated webhook payload: {}", e.getMessage());
            return WebhookIngestionResult.rejected("Malformed JSON payload", 400);
        }

        // Fallback event identifier if provider did not assign one
        if (!StringUtils.hasText(providerEventId)) {
            providerEventId = "evt_hash_" + calculateSha256(rawPayload);
        }
        if (providerEventId.length() > 150) {
            log.warn("Webhook event ID exceeds supported length for provider {}", provider);
            return WebhookIngestionResult.rejected("Webhook event ID exceeds maximum supported length", 400);
        }
        if (eventType.length() > 100) {
            return WebhookIngestionResult.rejected("Webhook event type exceeds maximum supported length", 400);
        }
        final String effectiveProviderEventId = providerEventId;

        // 5. Database-Level Deduplication
        Optional<BillingWebhookEventEntity> existingOpt = webhookEventRepository.findByProviderAndProviderEventId(provider, effectiveProviderEventId);
        if (existingOpt.isPresent()) {
            BillingWebhookEventEntity existing = existingOpt.get();
            log.info("Duplicate webhook delivery detected for provider {} event {} (current status: {})",
                    provider, effectiveProviderEventId, existing.getStatus());
            return WebhookIngestionResult.duplicate(existing.getEventId(), effectiveProviderEventId, existing.getStatus());
        }

        // 6. Durable Persistence
        String internalEventId = "wh_evt_" + UUID.randomUUID().toString().replace("-", "");
        BillingWebhookEventEntity event = BillingWebhookEventEntity.builder()
                .eventId(internalEventId)
                .provider(provider)
                .providerEventId(effectiveProviderEventId)
                .eventType(eventType)
                .status(WebhookProcessingStatus.ACCEPTED)
                .signatureValid(true)
                .signature(signature)
                .rawPayload(rawPayload)
                .attemptCount(0)
                .maxAttempts(5)
                .nextRetryAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        try {
            event = eventPersistenceService != null
                    ? eventPersistenceService.insert(event)
                    : webhookEventRepository.saveAndFlush(event);
            log.info("Webhook event {} ({}) durably persisted with status ACCEPTED", internalEventId, eventType);
        } catch (DataIntegrityViolationException ex) {
            // Concurrent duplicate insertion caught by database unique constraint
            log.info("Concurrent duplicate insertion caught for provider {} event {}", provider, effectiveProviderEventId);
            return webhookEventRepository.findByProviderAndProviderEventId(provider, effectiveProviderEventId)
                    .map(e -> WebhookIngestionResult.duplicate(e.getEventId(), effectiveProviderEventId, e.getStatus()))
                    .orElse(WebhookIngestionResult.duplicate(internalEventId, effectiveProviderEventId, WebhookProcessingStatus.ACCEPTED));
        }

        // 7. Dispatch only after durable acceptance commits. Processing inside this
        // transaction could mark it rollback-only while the controller still returns 200.
        if (eventProcessingService != null) {
            String persistedEventId = event.getEventId();
            Runnable processAcceptedEvent = () -> {
                try {
                    eventProcessingService.processEventAfterCommit(persistedEventId);
                } catch (Exception ex) {
                    log.error("Immediate processing of webhook event {} failed; background retry will recover it: {}",
                            persistedEventId, ex.getMessage(), ex);
                }
            };
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        processAcceptedEvent.run();
                    }
                });
            } else {
                processAcceptedEvent.run();
            }
        }

        return WebhookIngestionResult.accepted(event.getEventId(), providerEventId, eventType);
    }

    private java.util.List<String> resolveWebhookSecrets(PaymentProviderType provider) {
        if (provider == PaymentProviderType.RAZORPAY) {
            java.util.List<String> secrets = new java.util.ArrayList<>();
            Optional.ofNullable(System.getenv("RAZORPAY_WEBHOOK_SECRET"))
                    .filter(StringUtils::hasText)
                    .map(String::trim)
                    .ifPresent(secrets::add);
            settingRepository.findBySettingKey("razorpay_webhook_secret")
                    .map(s -> {
                        String val = s.getSettingValue();
                        if (val != null && encryptionService != null && encryptionService.isEncrypted(val)) {
                            return encryptionService.decrypt(val, "razorpay_webhook_secret");
                        }
                        return val;
                    })
                    .filter(StringUtils::hasText)
                    .map(String::trim)
                    .filter(secret -> !secrets.contains(secret))
                    .ifPresent(secrets::add);
            return secrets;
        }
        return java.util.List.of();
    }

    private String calculateSha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            return UUID.randomUUID().toString().replace("-", "");
        }
    }
}
