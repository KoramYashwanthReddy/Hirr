package com.hyrrapp.notification.delivery;

import com.hyrrapp.notification.delivery.capabilities.EmailProviderCapabilities;
import com.hyrrapp.notification.delivery.capabilities.ProviderDiagnosticsResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

/**
 * Module 21 & 22: Provider-Neutral Email Delivery Adapter Interface.
 */
@FunctionalInterface
public interface EmailDeliveryProviderAdapter {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    class ProviderSubmissionCommand {
        private String deliveryRequestId;
        private String fromAddress;
        private String fromName;
        private String replyToAddress;
        private String recipientEmail;
        private String subject;
        private String plainTextBody;
        private String htmlBody;
        private String correlationId;
        private String templateId;
        private String templateVersion;
        private Map<String, String> safeHeaders;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    class ProviderSubmissionResponse {
        private String providerId;
        private String providerMessageId;
        private EmailSubmissionState submissionState;
        private EmailDeliveryErrorCode errorCode;
        private String sanitizedDiagnosticMessage;
        private boolean safelyRetryable;
        private Integer retryAfterSeconds;
        private long latencyMs;
    }

    /**
     * Submits a validated email message to the configured provider or sandbox capture adapter.
     */
    ProviderSubmissionResponse submit(ProviderSubmissionCommand command);

    /**
     * Returns the canonical identifier for this provider adapter.
     */
    default String getProviderId() {
        return "GENERIC_PROVIDER";
    }

    /**
     * Classifies a provider or transport exception into a structured, sanitized ProviderSubmissionResponse.
     */
    default ProviderSubmissionResponse classifyProviderException(Throwable exception, long elapsedMs) {
        return ProviderSubmissionResponse.builder()
                .providerId(getProviderId())
                .submissionState(EmailSubmissionState.PERMANENT_FAILURE)
                .errorCode(EmailDeliveryErrorCode.PERMANENT_PROVIDER_REJECTION)
                .sanitizedDiagnosticMessage(exception != null ? exception.getMessage() : "Provider error")
                .safelyRetryable(false)
                .latencyMs(elapsedMs)
                .build();
    }

    /**
     * Returns safe operational capability metadata for health/readiness reporting without sending an email.
     */
    default Map<String, Object> getProviderCapabilitiesAndReadiness() {
        return Map.of("providerId", getProviderId(), "status", "READY");
    }

    /**
     * Returns formal capability declarations for this provider adapter.
     */
    default EmailProviderCapabilities getCapabilities() {
        return EmailProviderCapabilities.builder().build();
    }

    /**
     * Executes non-sending diagnostics to verify adapter connectivity and configuration integrity.
     */
    default ProviderDiagnosticsResult checkHealthAndDiagnostics() {
        return ProviderDiagnosticsResult.builder()
                .providerId(getProviderId())
                .healthy(true)
                .status("HEALTHY")
                .checkedAt(Instant.now())
                .details(Map.of("providerId", getProviderId(), "status", "READY"))
                .build();
    }
}
