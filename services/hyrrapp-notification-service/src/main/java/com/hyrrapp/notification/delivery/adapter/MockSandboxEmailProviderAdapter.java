package com.hyrrapp.notification.delivery.adapter;

import com.hyrrapp.notification.delivery.EmailDeliveryErrorCode;
import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter;
import com.hyrrapp.notification.delivery.EmailSubmissionState;
import com.hyrrapp.notification.delivery.capabilities.EmailProviderCapabilities;
import com.hyrrapp.notification.delivery.capabilities.ProviderDiagnosticsResult;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Module 44: Standalone In-Memory Sandbox Capture Adapter for testing and local development.
 */
@Component
public class MockSandboxEmailProviderAdapter implements EmailDeliveryProviderAdapter {

    public static final String PROVIDER_ID = "MOCK_SANDBOX";

    @Getter
    private final Queue<ProviderSubmissionCommand> capturedSubmissions = new ConcurrentLinkedQueue<>();

    @Getter
    private boolean simulateFailure = false;
    private EmailSubmissionState simulatedFailureState = EmailSubmissionState.RETRYABLE_FAILURE;
    private EmailDeliveryErrorCode simulatedErrorCode = EmailDeliveryErrorCode.TEMPORARY_PROVIDER_OUTAGE;

    public void setSimulateFailure(boolean simulateFailure, EmailSubmissionState state, EmailDeliveryErrorCode code) {
        this.simulateFailure = simulateFailure;
        this.simulatedFailureState = state;
        this.simulatedErrorCode = code;
    }

    public void clear() {
        capturedSubmissions.clear();
        simulateFailure = false;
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
                .rateLimitPerMinute(10000)
                .build();
    }

    @Override
    public ProviderSubmissionResponse submit(ProviderSubmissionCommand command) {
        capturedSubmissions.add(command);

        if (simulateFailure) {
            return ProviderSubmissionResponse.builder()
                    .providerId(PROVIDER_ID)
                    .providerMessageId("mock-fail-" + UUID.randomUUID())
                    .submissionState(simulatedFailureState)
                    .errorCode(simulatedErrorCode)
                    .sanitizedDiagnosticMessage("Simulated test failure in mock adapter")
                    .safelyRetryable(simulatedErrorCode.isSafelyRetryable())
                    .latencyMs(1L)
                    .build();
        }

        String messageId = "mock-msg-" + UUID.randomUUID();
        return ProviderSubmissionResponse.builder()
                .providerId(PROVIDER_ID)
                .providerMessageId(messageId)
                .submissionState(EmailSubmissionState.ACCEPTED)
                .errorCode(EmailDeliveryErrorCode.NONE)
                .sanitizedDiagnosticMessage("Accepted by MockSandboxEmailProviderAdapter")
                .safelyRetryable(false)
                .latencyMs(1L)
                .build();
    }

    @Override
    public ProviderDiagnosticsResult checkHealthAndDiagnostics() {
        return ProviderDiagnosticsResult.builder()
                .providerId(PROVIDER_ID)
                .healthy(true)
                .status("HEALTHY")
                .checkedAt(Instant.now())
                .details(Map.of("capturedCount", capturedSubmissions.size(), "simulateFailure", simulateFailure))
                .build();
    }
}

