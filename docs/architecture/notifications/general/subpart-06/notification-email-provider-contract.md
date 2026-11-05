# Canonical Email Provider Contract & Capability Specifications

## 1. Executive Summary

Module 44 establishes a canonical, provider-independent abstraction layer separating HirrApp's notification business logic from external email delivery protocols (SMTP, SendGrid, Amazon SES, etc.). The design guarantees loose coupling, strict capability negotiation, deterministic error mapping, and standardized lifecycle management.

---

## 2. Canonical Provider Adapter Interface

The core boundary is defined by `com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter`:

```java
public interface EmailDeliveryProviderAdapter {

    String getProviderId();

    EmailProviderCapabilities getCapabilities();

    ProviderSubmissionResponse submit(ProviderSubmissionCommand command);

    ProviderDiagnosticsResult checkHealthAndDiagnostics();

    default ProviderSubmissionResponse classifyProviderException(Throwable exception, long elapsedMs) { ... }
}
```

### 2.1 Provider Submission Command (`ProviderSubmissionCommand`)
Encapsulates all necessary metadata and rendered content for outbound dispatch without leaking provider-specific structures:
* `deliveryRequestId`: Unique correlation identifier for delivery tracking.
* `fromAddress`: Validated sender email address.
* `fromName`: Friendly sender display name.
* `replyToAddress`: Optional reply-to address.
* `recipientEmail`: Normalized recipient address.
* `subject`: Subject line (pre-validated against header injection).
* `plainTextBody`: Fallback plain text representation.
* `htmlBody`: Responsive HTML email content.
* `correlationId`: Distributed W3C trace / event correlation ID.
* `templateId` & `templateVersion`: Audit reference to originating template.
* `safeHeaders`: Sanitized RFC 822 custom headers.

### 2.2 Provider Submission Response (`ProviderSubmissionResponse`)
Standardized response normalized across all external transports:
* `providerId`: Canonical identifier of the fulfilling adapter (e.g., `SENDGRID`, `JAKARTA_SMTP`).
* `providerMessageId`: Upstream provider tracking ID (e.g., `X-Message-Id` header or SMTP response ID).
* `submissionState`: Authoritative lifecycle outcome (`ACCEPTED`, `RETRYABLE_FAILURE`, `PERMANENT_FAILURE`, `UNKNOWN_OUTCOME`, `SIMULATED_SANDBOX`).
* `errorCode`: Normalized classification from `EmailDeliveryErrorCode`.
* `sanitizedDiagnosticMessage`: Redacted, non-sensitive diagnostic details.
* `safelyRetryable`: Whether the failure can be retried without duplicate risk.
* `retryAfterSeconds`: Upstream throttle delay (e.g., HTTP 429 `Retry-After`).
* `latencyMs`: Elapsed round-trip time in milliseconds.

---

## 3. Provider Capabilities Specification (`EmailProviderCapabilities`)

Adapters explicitly declare their capabilities to prevent runtime failures caused by unsupported features:

```java
public class EmailProviderCapabilities {
    private boolean htmlSupported;
    private boolean plainTextSupported;
    private boolean customHeadersSupported;
    private boolean attachmentsSupported;
    private boolean idempotencySupported;
    private boolean deliveryStatusWebhooksSupported;
    private boolean bouncesAndComplaintsSupported;
    private boolean providerSchedulingSupported;
    private int rateLimitPerMinute;
}
```

### Comparison Matrix

| Capability | Jakarta Mail / SMTP | SendGrid API v3 | Mock Sandbox Capture |
| :--- | :--- | :--- | :--- |
| **HTML Body** | Yes | Yes | Yes |
| **Plain Text** | Yes | Yes | Yes |
| **Custom Headers** | Yes | Yes | Yes |
| **Attachments** | No (deferred) | Yes | Yes |
| **Idempotency** | No (client-side only) | Yes (custom_args) | Yes (in-memory) |
| **Delivery Webhooks** | No | Yes (Event Webhooks) | Yes |
| **Bounce / Complaints** | Simulated | Yes | Yes |
| **Rate Limit** | 120 / min | 600 / min | 10,000 / min |

---

## 4. Submission Acceptance vs. Downstream Delivery

> [!IMPORTANT]
> A successful provider response (`EmailSubmissionState.ACCEPTED`) confirms **only that the external provider accepted the message for queuing and routing**. It does **not** signify that the message reached the recipient's inbox.
> 
> Inbox delivery confirmation (`CONFIRMED_DELIVERED`), bounces (`HARD_BOUNCED`, `SOFT_BOUNCED`), or spam complaints (`COMPLAINED`) arrive asynchronously via provider event webhooks or DSN feedback loops and are reconciled outside the synchronous submission path.

