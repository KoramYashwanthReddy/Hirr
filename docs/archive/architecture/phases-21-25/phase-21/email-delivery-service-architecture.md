# Module 21 — Email Delivery Service Architecture

## 1. Service Boundary & Deployment Posture

- **Owning Microservice**: `services/hyrrapp-notification-service` (independently runnable Spring Boot 4 / Java 21 microservice owning `hyrrapp_notification_db`).
- **Delivery Boundary**: `com.hyrrapp.notification.delivery`
  - [`EmailDeliveryService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/EmailDeliveryService.java): Authoritative delivery boundary enforcing validation, non-transactional external provider submission, idempotency, and tenant-isolated status lookup.
  - [`EmailDeliveryProviderAdapter`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/EmailDeliveryProviderAdapter.java) & [`JakartaSmtpEmailProviderAdapter`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/JakartaSmtpEmailProviderAdapter.java): Provider abstraction and concrete Jakarta Mail / SMTP implementation.
  - [`SenderAuthenticationAndDnsVerifier`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/SenderAuthenticationAndDnsVerifier.java): Server-side sender authorization and SPF/DKIM/DMARC DNS verification service.

---

## 2. Separation of Responsibilities Across Modules 18–21

```
Module 20 Workflow Orchestrator (NotificationEmailWorkflowOrchestrator)
  │  1. Resolves active PUBLISHED template version from Module 19 (EmailTemplateStudioService)
  │  2. Renders accessible HTML5 + plain-text via Module 18 (EmailTemplateRenderingEngine)
  ▼
Module 21 Email Delivery Service (EmailDeliveryService)
  │  3. Validates recipient, sender allowlist, size limits, header-injection, & sandbox restrictions
  │  4. Short DB TX #1: Checks idempotency & payload SHA-256; reserves SUBMISSION_IN_PROGRESS
  │  5. Outside DB TX: Calls EmailDeliveryProviderAdapter.submit(...)
  │  6. Short DB TX #2: Persists truthful EmailSubmissionState (ACCEPTED / SIMULATED_SANDBOX / UNKNOWN_OUTCOME / *_FAILURE)
  ▼
External SMTP Provider / Local Sandbox Capture
```

---

## 3. Typed Delivery Request & Result Contracts

- **Request Contract**: [`EmailDeliveryRequest`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/EmailDeliveryRequest.java)
- **Result Contract**: [`EmailDeliveryResult`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/EmailDeliveryResult.java)
- **Submission States**: [`EmailSubmissionState`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/EmailSubmissionState.java) (`REQUEST_RECEIVED`, `VALIDATED`, `SUBMISSION_IN_PROGRESS`, `ACCEPTED`, `SIMULATED_SANDBOX`, `REJECTED`, `RETRYABLE_FAILURE`, `PERMANENT_FAILURE`, `UNKNOWN_OUTCOME`, `CONFIRMED_DELIVERED`).
- **Failure Classification Codes**: [`EmailDeliveryErrorCode`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/EmailDeliveryErrorCode.java).

