package com.hyrrapp.notification.delivery;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Module 21 & 22: Normalized, Sanitized Failure Classification Codes for Email Delivery,
 * Multi-Provider Failover, Suppression Lists & Delivery Recovery.
 */
@Getter
@RequiredArgsConstructor
public enum EmailDeliveryErrorCode {

    NONE(false, false, "No error"),
    INVALID_REQUEST(false, false, "Delivery request is missing required fields"),
    INVALID_RECIPIENT(false, false, "Recipient email address is malformed or invalid"),
    UNAUTHORIZED_SENDER(false, false, "Requested From or Reply-To sender identity is not authorized"),
    HEADER_INJECTION_DETECTED(false, false, "Control characters or CR/LF header injection detected"),
    UNRESOLVED_PLACEHOLDER_DETECTED(false, false, "Unresolved template placeholder token detected in outbound content"),
    CONTENT_SIZE_EXCEEDED(false, false, "Subject, HTML body, or plain-text body exceeds configured provider size limits"),
    SANDBOX_RECIPIENT_RESTRICTED(false, false, "Recipient is not in the approved non-production test recipient allowlist"),
    CLIENT_TEST_MODE_OVERRIDE_REJECTED(false, false, "Client-supplied test-mode or restriction-bypass flag was rejected"),
    CROSS_TENANT_ACCESS_DENIED(false, false, "Cross-tenant delivery submission or status inspection denied"),
    PAYLOAD_MISMATCH_IDEMPOTENCY_CONFLICT(false, false, "Idempotency key was already used with a different delivery payload"),
    RECIPIENT_SUPPRESSED_HARD_BOUNCE(false, false, "Recipient is suppressed due to a prior permanent hard bounce"),
    RECIPIENT_SUPPRESSED_COMPLAINT(false, false, "Recipient is suppressed due to a prior spam/abuse complaint"),
    RECIPIENT_SUPPRESSED_SOFT_BOUNCE_THRESHOLD(false, false, "Recipient is suppressed after exceeding the soft-bounce threshold"),
    RECIPIENT_SUPPRESSED_ADMIN(false, false, "Recipient is suppressed by administrative policy"),
    RECIPIENT_SUPPRESSED_CONSENT_WITHDRAWN(false, false, "Recipient consent was withdrawn prior to delivery or retry"),
    SUPPRESSION_STORE_UNAVAILABLE_FAIL_CLOSED(false, false, "Suppression store unavailable; failing closed for optional/non-essential email"),
    TLS_CONFIGURATION_UNSAFE(false, false, "TLS or server certificate verification cannot be disabled in production mode"),
    TLS_VERIFICATION_FAILURE(false, false, "TLS handshake or server certificate verification failed"),
    INVALID_PROVIDER_CREDENTIALS(false, false, "Provider authentication failed; verify externalized SMTP/API credentials"),
    PERMANENT_PROVIDER_REJECTION(false, false, "Provider permanently rejected the submission (5xx)"),
    PROVIDER_RATE_LIMITED(true, true, "Provider rate limit or local submission throttle reached"),
    TEMPORARY_PROVIDER_OUTAGE(true, true, "Provider reported a temporary service outage (4xx)"),
    CONNECTION_TIMEOUT_BEFORE_SEND(true, true, "Connection timeout before message payload transmission"),
    NETWORK_TIMEOUT_AMBIGUOUS(false, false, "Read timeout occurred after message transmission; submission outcome is unknown"),
    LOCAL_PERSISTENCE_FAILURE(true, false, "Local database persistence failure after submission processing"),
    MAX_RETRIES_EXHAUSTED(false, false, "Maximum bounded delivery retry attempts reached"),
    AMBIGUOUS_OUTCOME_RETRY_BLOCKED(false, false, "Automatic retry or failover blocked because previous attempt ended in UNKNOWN_OUTCOME");

    private final boolean safelyRetryable;
    private final boolean safelyFailoverEligible;
    private final String defaultDescription;
}
