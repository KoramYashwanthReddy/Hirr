package com.hyrrapp.notification.delivery.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.delivery.EmailDeliveryErrorCode;
import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter;
import com.hyrrapp.notification.delivery.EmailSubmissionState;
import com.hyrrapp.notification.delivery.adapter.SendGridHttpClient.SendGridHttpResponse;
import com.hyrrapp.notification.delivery.capabilities.EmailProviderCapabilities;
import com.hyrrapp.notification.delivery.capabilities.ProviderDiagnosticsResult;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Module 44: Concrete SendGrid HTTP API v3 Email Provider Adapter.
 *
 * Implements:
 * - Production-ready v3 Mail Send HTTP protocol.
 * - Deterministic HTTP status error classification (202, 401, 403, 429, 5xx, timeouts).
 * - Safe X-Message-Id extraction.
 * - Rate-limit retry-after extraction.
 * - Zero API key leakage in logs or exceptions.
 * - Truthful sandbox vs live submission distinction.
 */
@Slf4j
@Component
public class SendGridEmailProviderAdapter implements EmailDeliveryProviderAdapter {

    private static final String PROVIDER_ID = "SENDGRID";
    private static final Pattern KEY_REDACTION_PATTERN = Pattern.compile("(?i)(bearer\\s+|apikey\\s+|key=)[a-zA-Z0-9_.-]+");

    private final NotificationEmailProperties emailProperties;
    private final ObjectMapper objectMapper;

    @Getter
    @Setter
    private SendGridHttpClient httpClient;

    public SendGridEmailProviderAdapter(
            NotificationEmailProperties emailProperties,
            ObjectMapper objectMapper,
            SendGridHttpClient httpClient) {
        this.emailProperties = emailProperties;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    @Override
    public String getProviderId() {
        return PROVIDER_ID;
    }

    @Override
    public EmailProviderCapabilities getCapabilities() {
        return EmailProviderCapabilities.builder()
                .htmlSupported(true)
                .plainTextSupported(true)
                .customHeadersSupported(true)
                .attachmentsSupported(true)
                .idempotencySupported(true)
                .deliveryStatusWebhooksSupported(true)
                .bouncesAndComplaintsSupported(true)
                .providerSchedulingSupported(true)
                .rateLimitPerMinute(600)
                .build();
    }

    @Override
    public ProviderSubmissionResponse submit(ProviderSubmissionCommand command) {
        long startNanos = System.nanoTime();

        // 1. Check if live email or SendGrid specifically is disabled
        boolean liveActive = emailProperties.isEnabled() && emailProperties.isSendgridEnabled();
        if (!liveActive && !"PRODUCTION".equalsIgnoreCase(emailProperties.getEnvironmentMode())) {
            long elapsedMs = elapsedMillis(startNanos);
            String sandboxMsgId = "sg-sandbox-" + UUID.randomUUID();
            log.info("SendGrid email processed in sandbox simulation mode [msgId={}, template={}, corrId={}]",
                    sandboxMsgId, command.getTemplateId(), command.getCorrelationId());
            return ProviderSubmissionResponse.builder()
                    .providerId(PROVIDER_ID)
                    .providerMessageId(sandboxMsgId)
                    .submissionState(EmailSubmissionState.SIMULATED_SANDBOX)
                    .errorCode(EmailDeliveryErrorCode.NONE)
                    .sanitizedDiagnosticMessage("SendGrid processed in simulated sandbox mode; live external call skipped")
                    .safelyRetryable(false)
                    .latencyMs(elapsedMs)
                    .build();
        }

        // 2. Validate API key presence
        String apiKey = emailProperties.getSendgridApiKey();
        if (!StringUtils.hasText(apiKey)) {
            long elapsedMs = elapsedMillis(startNanos);
            return ProviderSubmissionResponse.builder()
                    .providerId(PROVIDER_ID)
                    .submissionState(EmailSubmissionState.PERMANENT_FAILURE)
                    .errorCode(EmailDeliveryErrorCode.INVALID_PROVIDER_CREDENTIALS)
                    .sanitizedDiagnosticMessage("SendGrid API key is missing or blank")
                    .safelyRetryable(false)
                    .latencyMs(elapsedMs)
                    .build();
        }

        // 3. Build SendGrid v3 JSON payload
        String jsonPayload;
        try {
            Map<String, Object> payloadMap = new LinkedHashMap<>();

            // personalizations
            List<Map<String, Object>> personalizations = new ArrayList<>();
            Map<String, Object> personalization = new LinkedHashMap<>();
            personalization.put("to", List.of(Map.of("email", command.getRecipientEmail())));
            personalizations.add(personalization);
            payloadMap.put("personalizations", personalizations);

            // from & reply_to
            Map<String, String> fromMap = new LinkedHashMap<>();
            fromMap.put("email", command.getFromAddress());
            if (StringUtils.hasText(command.getFromName())) {
                fromMap.put("name", command.getFromName());
            }
            payloadMap.put("from", fromMap);

            if (StringUtils.hasText(command.getReplyToAddress())) {
                payloadMap.put("reply_to", Map.of("email", command.getReplyToAddress()));
            }

            // subject
            payloadMap.put("subject", command.getSubject());

            // content
            List<Map<String, String>> contentList = new ArrayList<>();
            if (StringUtils.hasText(command.getPlainTextBody())) {
                contentList.add(Map.of("type", "text/plain", "value", command.getPlainTextBody()));
            }
            if (StringUtils.hasText(command.getHtmlBody())) {
                contentList.add(Map.of("type", "text/html", "value", command.getHtmlBody()));
            }
            payloadMap.put("content", contentList);

            // custom_args for correlation
            Map<String, String> customArgs = new LinkedHashMap<>();
            if (StringUtils.hasText(command.getCorrelationId())) {
                customArgs.put("correlation_id", command.getCorrelationId());
            }
            if (StringUtils.hasText(command.getDeliveryRequestId())) {
                customArgs.put("delivery_request_id", command.getDeliveryRequestId());
            }
            if (StringUtils.hasText(command.getTemplateId())) {
                customArgs.put("template_id", command.getTemplateId());
            }
            if (!customArgs.isEmpty()) {
                payloadMap.put("custom_args", customArgs);
            }

            jsonPayload = objectMapper.writeValueAsString(payloadMap);
        } catch (Exception ex) {
            long elapsedMs = elapsedMillis(startNanos);
            return ProviderSubmissionResponse.builder()
                    .providerId(PROVIDER_ID)
                    .submissionState(EmailSubmissionState.PERMANENT_FAILURE)
                    .errorCode(EmailDeliveryErrorCode.INVALID_REQUEST)
                    .sanitizedDiagnosticMessage("Failed to serialize SendGrid payload: " + ex.getMessage())
                    .safelyRetryable(false)
                    .latencyMs(elapsedMs)
                    .build();
        }

        // 4. Dispatch via HTTP client
        String endpoint = StringUtils.hasText(emailProperties.getSendgridEndpoint())
                ? emailProperties.getSendgridEndpoint()
                : "https://api.sendgrid.com/v3/mail/send";

        try {
            SendGridHttpResponse response = httpClient.sendMail(
                    endpoint,
                    apiKey,
                    jsonPayload,
                    command.getSafeHeaders(),
                    emailProperties.getConnectionTimeoutMs(),
                    emailProperties.getReadTimeoutMs()
            );

            long elapsedMs = elapsedMillis(startNanos);
            return mapSendGridResponse(response, elapsedMs);

        } catch (HttpConnectTimeoutException | ConnectException connectEx) {
            long elapsedMs = elapsedMillis(startNanos);
            log.warn("SendGrid connection timeout before payload transmission [elapsed={}ms]: {}",
                    elapsedMs, connectEx.getMessage());
            return ProviderSubmissionResponse.builder()
                    .providerId(PROVIDER_ID)
                    .submissionState(EmailSubmissionState.RETRYABLE_FAILURE)
                    .errorCode(EmailDeliveryErrorCode.CONNECTION_TIMEOUT_BEFORE_SEND)
                    .sanitizedDiagnosticMessage("Connection timeout connecting to SendGrid endpoint")
                    .safelyRetryable(true)
                    .latencyMs(elapsedMs)
                    .build();

        } catch (HttpTimeoutException | SocketTimeoutException readTimeoutEx) {
            long elapsedMs = elapsedMillis(startNanos);
            log.warn("SendGrid read timeout after payload dispatch; submission outcome ambiguous [elapsed={}ms]: {}",
                    elapsedMs, readTimeoutEx.getMessage());
            return ProviderSubmissionResponse.builder()
                    .providerId(PROVIDER_ID)
                    .submissionState(EmailSubmissionState.UNKNOWN_OUTCOME)
                    .errorCode(EmailDeliveryErrorCode.NETWORK_TIMEOUT_AMBIGUOUS)
                    .sanitizedDiagnosticMessage("Read timeout waiting for SendGrid response; outcome uncertain")
                    .safelyRetryable(false)
                    .latencyMs(elapsedMs)
                    .build();

        } catch (Exception ex) {
            long elapsedMs = elapsedMillis(startNanos);
            String safeMsg = sanitizeErrorMessage(ex.getMessage());
            log.error("SendGrid HTTP client failure [elapsed={}ms]: {}", elapsedMs, safeMsg);
            return ProviderSubmissionResponse.builder()
                    .providerId(PROVIDER_ID)
                    .submissionState(EmailSubmissionState.RETRYABLE_FAILURE)
                    .errorCode(EmailDeliveryErrorCode.TEMPORARY_PROVIDER_OUTAGE)
                    .sanitizedDiagnosticMessage("SendGrid transport error: " + safeMsg)
                    .safelyRetryable(true)
                    .latencyMs(elapsedMs)
                    .build();
        }
    }

    private ProviderSubmissionResponse mapSendGridResponse(SendGridHttpResponse response, long elapsedMs) {
        int status = response.getStatusCode();

        // 202 Accepted (Standard SendGrid success response) or 200 OK
        if (status == 202 || status == 200) {
            String msgId = extractHeaderCaseInsensitive(response.getHeaders(), "X-Message-Id");
            if (!StringUtils.hasText(msgId)) {
                msgId = "sg-" + UUID.randomUUID();
            }
            return ProviderSubmissionResponse.builder()
                    .providerId(PROVIDER_ID)
                    .providerMessageId(msgId)
                    .submissionState(EmailSubmissionState.ACCEPTED)
                    .errorCode(EmailDeliveryErrorCode.NONE)
                    .sanitizedDiagnosticMessage("Accepted by SendGrid API [status=" + status + "]")
                    .safelyRetryable(false)
                    .latencyMs(elapsedMs)
                    .build();
        }

        // 401 Unauthorized / 403 Forbidden
        if (status == 401 || status == 403) {
            return ProviderSubmissionResponse.builder()
                    .providerId(PROVIDER_ID)
                    .submissionState(EmailSubmissionState.PERMANENT_FAILURE)
                    .errorCode(EmailDeliveryErrorCode.INVALID_PROVIDER_CREDENTIALS)
                    .sanitizedDiagnosticMessage("SendGrid authentication failed [HTTP " + status + "]; check API key")
                    .safelyRetryable(false)
                    .latencyMs(elapsedMs)
                    .build();
        }

        // 429 Too Many Requests (Rate limit)
        if (status == 429) {
            String retryAfterStr = extractHeaderCaseInsensitive(response.getHeaders(), "Retry-After");
            int retryAfter = 60;
            if (StringUtils.hasText(retryAfterStr)) {
                try {
                    retryAfter = Integer.parseInt(retryAfterStr.trim());
                } catch (NumberFormatException ignored) {
                }
            }
            return ProviderSubmissionResponse.builder()
                    .providerId(PROVIDER_ID)
                    .submissionState(EmailSubmissionState.RETRYABLE_FAILURE)
                    .errorCode(EmailDeliveryErrorCode.PROVIDER_RATE_LIMITED)
                    .sanitizedDiagnosticMessage("SendGrid rate limit exceeded [HTTP 429]; retry after " + retryAfter + "s")
                    .safelyRetryable(true)
                    .retryAfterSeconds(retryAfter)
                    .latencyMs(elapsedMs)
                    .build();
        }

        // 5xx Server Errors (Temporary Provider Outage)
        if (status >= 500 && status < 600) {
            return ProviderSubmissionResponse.builder()
                    .providerId(PROVIDER_ID)
                    .submissionState(EmailSubmissionState.RETRYABLE_FAILURE)
                    .errorCode(EmailDeliveryErrorCode.TEMPORARY_PROVIDER_OUTAGE)
                    .sanitizedDiagnosticMessage("SendGrid reported internal service error [HTTP " + status + "]")
                    .safelyRetryable(true)
                    .retryAfterSeconds(30)
                    .latencyMs(elapsedMs)
                    .build();
        }

        // 4xx Client Rejections (400 Bad Request, 413 Payload Too Large, etc.)
        return ProviderSubmissionResponse.builder()
                .providerId(PROVIDER_ID)
                .submissionState(EmailSubmissionState.PERMANENT_FAILURE)
                .errorCode(EmailDeliveryErrorCode.PERMANENT_PROVIDER_REJECTION)
                .sanitizedDiagnosticMessage("SendGrid permanently rejected submission [HTTP " + status + "]")
                .safelyRetryable(false)
                .latencyMs(elapsedMs)
                .build();
    }

    @Override
    public ProviderDiagnosticsResult checkHealthAndDiagnostics() {
        boolean hasKey = StringUtils.hasText(emailProperties.getSendgridApiKey());
        String endpoint = emailProperties.getSendgridEndpoint();
        boolean validUri = false;
        try {
            URI u = URI.create(endpoint);
            validUri = u.getScheme() != null && u.getHost() != null;
        } catch (Exception ignored) {
        }

        boolean healthy = hasKey && validUri;
        String status = healthy ? "HEALTHY" : (!hasKey ? "UNCONFIGURED_API_KEY" : "INVALID_ENDPOINT");

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("providerId", PROVIDER_ID);
        details.put("configured", hasKey);
        details.put("keyMasked", hasKey ? "SG.***" : "NONE");
        details.put("endpoint", endpoint);
        details.put("validEndpointUri", validUri);
        details.put("enabled", emailProperties.isSendgridEnabled());

        return ProviderDiagnosticsResult.builder()
                .providerId(PROVIDER_ID)
                .healthy(healthy)
                .status(status)
                .checkedAt(Instant.now())
                .details(details)
                .build();
    }

    private String extractHeaderCaseInsensitive(Map<String, String> headers, String targetHeader) {
        if (headers == null) return null;
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(targetHeader)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private String sanitizeErrorMessage(String msg) {
        if (msg == null) return "Unknown error";
        return KEY_REDACTION_PATTERN.matcher(msg).replaceAll("$1[REDACTED]");
    }

    private long elapsedMillis(long startNanos) {
        return Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);
    }
}

