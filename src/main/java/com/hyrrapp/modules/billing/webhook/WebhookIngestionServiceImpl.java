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

    @Autowired(required = false)
    private com.hyrrapp.modules.billing.security.protection.DataProtectionEncryptionService encryptionService;

    @Override
    @Transactional
    public WebhookIngestionResult ingestWebhook(PaymentProviderType provider, String rawPayload, String signature, String headerEventId) {
        // 1. Raw Payload Validation
        if (!StringUtils.hasText(rawPayload)) {
            log.warn("FAIL-CLOSED: Webhook rejected due to empty payload for provider {}", provider);
            return WebhookIngestionResult.rejected("Payload is missing or empty", 400);
        }

        if (rawPayload.length() > MAX_PAYLOAD_SIZE) {
            log.warn("FAIL-CLOSED: Webhook payload exceeds 256KB size limit ({} bytes) for provider {}", rawPayload.length(), provider);
            return WebhookIngestionResult.rejected("Payload exceeds maximum size limit of 256KB", 400);
        }

        // 2. Signature Validation
        if (!StringUtils.hasText(signature)) {
            log.warn("FAIL-CLOSED: Webhook signature is missing for provider {}", provider);
            return WebhookIngestionResult.rejected("Signature is missing or blank", 400);
        }

        // 3. Provider Secret Resolution & Fail-Closed Authentication
        String secret = resolveWebhookSecret(provider);
        if (!StringUtils.hasText(secret)) {
            log.error("FAIL-CLOSED: Webhook secret not configured for provider {}. Ingestion strictly forbidden.", provider);
            return WebhookIngestionResult.rejected("Webhook secret not configured", 400);
        }

        String trimmedSignature = signature.trim();
        if (provider == PaymentProviderType.RAZORPAY) {
            if (!trimmedSignature.matches("^[a-fA-F0-9]{64}$")) {
                log.warn("FAIL-CLOSED: Malformed Razorpay signature format (length: {})", trimmedSignature.length());
                return WebhookIngestionResult.rejected("Invalid webhook signature: malformed format", 400);
            }
        }

        boolean validSignature = razorpayHelper.verifyWebhookSignature(rawPayload, signature, secret);
        if (!validSignature) {
            log.warn("FAIL-CLOSED: Invalid webhook signature received for provider {}", provider);
            return WebhookIngestionResult.rejected("Invalid webhook signature", 400);
        }

        // 4. Payload Parsing
        String providerEventId = null;
        String eventType = "unknown";
        try {
            JsonNode root = objectMapper.readTree(rawPayload);
            if (StringUtils.hasText(headerEventId)) {
                providerEventId = headerEventId.trim();
            } else if (root.has("id") && StringUtils.hasText(root.get("id").asText())) {
                providerEventId = root.get("id").asText().trim();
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
            event = webhookEventRepository.saveAndFlush(event);
            log.info("Webhook event {} ({}) durably persisted with status ACCEPTED", internalEventId, eventType);
        } catch (DataIntegrityViolationException ex) {
            // Concurrent duplicate insertion caught by database unique constraint
            log.info("Concurrent duplicate insertion caught for provider {} event {}", provider, effectiveProviderEventId);
            return webhookEventRepository.findByProviderAndProviderEventId(provider, effectiveProviderEventId)
                    .map(e -> WebhookIngestionResult.duplicate(e.getEventId(), effectiveProviderEventId, e.getStatus()))
                    .orElse(WebhookIngestionResult.duplicate(internalEventId, effectiveProviderEventId, WebhookProcessingStatus.ACCEPTED));
        }

        // 7. Dispatch Processing (Synchronous or Asynchronous)
        try {
            if (eventProcessingService != null) {
                eventProcessingService.processEvent(event.getEventId());
            }
        } catch (Exception ex) {
            log.error("Immediate processing of webhook event {} failed, scheduled for background retry: {}",
                    event.getEventId(), ex.getMessage());
        }

        return WebhookIngestionResult.accepted(event.getEventId(), providerEventId, eventType);
    }

    private String resolveWebhookSecret(PaymentProviderType provider) {
        if (provider == PaymentProviderType.RAZORPAY) {
            return settingRepository.findBySettingKey("razorpay_webhook_secret")
                    .map(s -> {
                        String val = s.getSettingValue();
                        if (val != null && encryptionService != null && encryptionService.isEncrypted(val)) {
                            return encryptionService.decrypt(val, "razorpay_webhook_secret");
                        }
                        return val;
                    })
                    .filter(StringUtils::hasText)
                    .orElseGet(() -> Optional.ofNullable(System.getenv("RAZORPAY_WEBHOOK_SECRET"))
                            .filter(StringUtils::hasText)
                            .orElse(""));
        }
        return "";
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
