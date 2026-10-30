package com.hyrrapp.modules.calendar.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.calendar.config.CalendarProperties;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.entity.CalendarWebhookDelivery;
import com.hyrrapp.modules.calendar.entity.ExternalCalendarEvent;
import com.hyrrapp.modules.calendar.repository.CalendarWebhookDeliveryRepository;
import com.hyrrapp.modules.calendar.repository.ExternalCalendarEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CalendarWebhookSecurityService {

    private final CalendarProperties calendarProperties;
    private final CalendarWebhookDeliveryRepository deliveryRepository;
    private final ExternalCalendarEventRepository externalCalendarEventRepository;
    private final ObjectMapper objectMapper;

    /**
     * Verifies the authenticity of an incoming provider webhook.
     */
    public boolean verifyAuthenticity(
            CalendarProvider provider,
            String payload,
            Map<String, String> headers,
            String validationToken
    ) {
        if (!calendarProperties.getWebhook().isVerificationEnabled()) {
            // Verification is relaxed in test/dev environments
            return true;
        }

        if (provider == CalendarProvider.GOOGLE) {
            return verifyGoogleWebhook(headers, payload);
        } else if (provider == CalendarProvider.MICROSOFT) {
            return verifyMicrosoftWebhook(validationToken, payload, headers);
        }

        return verifyGenericSignature(payload, headers);
    }

    private boolean verifyGoogleWebhook(Map<String, String> headers, String payload) {
        String resourceState = getHeader(headers, "x-goog-resource-state");
        if ("sync".equalsIgnoreCase(resourceState)) {
            // Handshake notification
            return true;
        }

        String expectedToken = calendarProperties.getGoogle().getWebhookToken();
        if (expectedToken != null && !expectedToken.isBlank()) {
            String incomingToken = getHeader(headers, "x-goog-channel-token");
            if (incomingToken == null || !expectedToken.equals(incomingToken)) {
                log.warn("Google webhook verification failed: invalid x-goog-channel-token");
                return false;
            }
        }

        String secret = calendarProperties.getWebhook().getSecret();
        String signature = getHeader(headers, "x-goog-signature");
        if (signature != null && secret != null && !secret.isBlank()) {
            if (!isValidHmacSha256(payload, signature, secret)) {
                log.warn("Google webhook verification failed: invalid HMAC signature");
                return false;
            }
        }

        return true;
    }

    private boolean verifyMicrosoftWebhook(String validationToken, String payload, Map<String, String> headers) {
        // Handshake validation
        if (validationToken != null && !validationToken.isBlank()) {
            return true;
        }

        String expectedClientState = calendarProperties.getMicrosoft().getClientState();
        if (expectedClientState != null && !expectedClientState.isBlank()) {
            try {
                if (payload == null || payload.isBlank()) {
                    return false;
                }
                JsonNode root = objectMapper.readTree(payload);
                JsonNode values = root.get("value");
                if (values != null && values.isArray() && !values.isEmpty()) {
                    JsonNode clientStateNode = values.get(0).get("clientState");
                    if (clientStateNode == null || !expectedClientState.equals(clientStateNode.asText())) {
                        log.warn("Microsoft webhook verification failed: clientState mismatch");
                        return false;
                    }
                }
            } catch (Exception ex) {
                log.warn("Failed to parse Microsoft webhook payload for clientState verification: {}", ex.getMessage());
                return false;
            }
        }

        String secret = calendarProperties.getWebhook().getSecret();
        String signature = getHeader(headers, "x-hub-signature-256");
        if (signature != null && secret != null && !secret.isBlank()) {
            if (!isValidHmacSha256(payload, signature, secret)) {
                log.warn("Microsoft webhook verification failed: invalid signature");
                return false;
            }
        }

        return true;
    }

    private boolean verifyGenericSignature(String payload, Map<String, String> headers) {
        String secret = calendarProperties.getWebhook().getSecret();
        if (secret == null || secret.isBlank()) {
            return true;
        }
        String sig = getHeader(headers, "x-calendar-signature");
        if (sig == null) {
            sig = getHeader(headers, "x-hub-signature-256");
        }
        return sig != null && isValidHmacSha256(payload, sig, secret);
    }

    public boolean validatePayloadSize(String payload) {
        if (payload == null) {
            return true;
        }
        long size = payload.getBytes(StandardCharsets.UTF_8).length;
        return size <= calendarProperties.getWebhook().getMaxPayloadSizeBytes();
    }

    /**
     * Extracts a stable delivery or message identifier for replay protection.
     */
    public String extractDeliveryId(CalendarProvider provider, String payload, Map<String, String> headers) {
        String explicitId = getHeader(headers, "x-delivery-id");
        if (explicitId != null && !explicitId.isBlank()) {
            return explicitId.trim();
        }

        if (provider == CalendarProvider.GOOGLE) {
            String msgNumber = getHeader(headers, "x-goog-message-number");
            String channelId = getHeader(headers, "x-goog-channel-id");
            if (msgNumber != null && channelId != null) {
                return channelId + ":" + msgNumber;
            }
        }

        if (provider == CalendarProvider.MICROSOFT && payload != null) {
            try {
                JsonNode root = objectMapper.readTree(payload);
                JsonNode values = root.get("value");
                if (values != null && values.isArray() && !values.isEmpty()) {
                    JsonNode idNode = values.get(0).get("id");
                    if (idNode != null && !idNode.asText().isBlank()) {
                        return idNode.asText();
                    }
                }
            } catch (Exception ignored) {
            }
        }

        // SHA-256 fallback of payload
        if (payload != null && !payload.isBlank()) {
            return computeSha256(payload);
        }

        return "delivery-" + System.currentTimeMillis();
    }

    /**
     * Checks if this webhook delivery is a duplicate.
     */
    @Transactional(readOnly = true)
    public boolean isDuplicateDelivery(CalendarProvider provider, String deliveryId) {
        if (deliveryId == null || deliveryId.isBlank()) {
            return false;
        }
        return deliveryRepository.existsByProviderAndDeliveryId(provider, deliveryId);
    }

    /**
     * Records a webhook delivery in the ledger.
     */
    @Transactional
    public void recordDelivery(
            CalendarProvider provider,
            String deliveryId,
            String eventType,
            String payload,
            boolean verified,
            String status,
            String errorMessage
    ) {
        String summary = payload != null && payload.length() > 500 ? payload.substring(0, 500) : payload;
        CalendarWebhookDelivery delivery = CalendarWebhookDelivery.builder()
                .provider(provider)
                .deliveryId(deliveryId)
                .eventType(eventType)
                .signatureVerified(verified)
                .status(status)
                .payloadSummary(summary)
                .errorMessage(errorMessage)
                .receivedAt(LocalDateTime.now())
                .processedAt(LocalDateTime.now())
                .build();

        try {
            deliveryRepository.save(delivery);
        } catch (Exception ex) {
            log.warn("Failed to persist calendar webhook delivery {}: {}", deliveryId, ex.getMessage());
        }
    }

    /**
     * Detects if an external webhook update is an echo of an internal HirrApp-originated change.
     */
    @Transactional(readOnly = true)
    public boolean isEcho(CalendarProvider provider, String externalEventId, String incomingEtag) {
        if (externalEventId == null || externalEventId.isBlank()) {
            return false;
        }

        Optional<ExternalCalendarEvent> mappingOpt = externalCalendarEventRepository
                .findFirstByExternalEventIdAndProvider(externalEventId, provider);

        if (mappingOpt.isEmpty()) {
            return false;
        }

        ExternalCalendarEvent mapping = mappingOpt.get();

        // 1. Exact ETag match indicates provider is echoing the exact version HirrApp wrote
        if (incomingEtag != null && incomingEtag.equals(mapping.getEtag())) {
            log.info("Detected webhook echo via matching ETag {} for event {}", incomingEtag, externalEventId);
            return true;
        }

        // 2. Outbound sync within last 10 seconds with no internal divergence
        if (mapping.getLastSyncedAt() != null
                && mapping.getLastSyncedAt().isAfter(LocalDateTime.now().minusSeconds(10))
                && "OUTBOUND".equalsIgnoreCase(mapping.getSyncDirection())) {
            log.info("Detected recent outbound sync echo window for event {}", externalEventId);
            return true;
        }

        return false;
    }

    private String getHeader(Map<String, String> headers, String headerName) {
        if (headers == null || headerName == null) {
            return null;
        }
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (headerName.equalsIgnoreCase(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private boolean isValidHmacSha256(String data, String signature, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] rawHmac = mac.doFinal(data != null ? data.getBytes(StandardCharsets.UTF_8) : new byte[0]);
            String computed = HexFormat.of().formatHex(rawHmac);
            String cleanSig = signature.startsWith("sha256=") ? signature.substring(7) : signature;
            return MessageDigest.isEqual(computed.getBytes(StandardCharsets.UTF_8), cleanSig.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            log.error("HMAC verification error: {}", ex.getMessage());
            return false;
        }
    }

    private String computeSha256(String data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception ex) {
            return "hash-" + System.currentTimeMillis();
        }
    }
}
