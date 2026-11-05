# Module 21 — Security and Privacy Review

## 1. Security Controls Verified

| Security Domain | Implementation | Automated Verification |
|---|---|---|
| **Sender Authorization** | [`SenderAuthenticationAndDnsVerifier.isSenderAuthorized(...)`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/SenderAuthenticationAndDnsVerifier.java#L73-L90) restricts `requestedFromAddress` to `hyrrapp.email.approved-sender-addresses`. | `validationAndSecurityGateEnforcesStrictRules` (`UNAUTHORIZED_SENDER`) |
| **Recipient & Header Injection Prevention** | [`EmailDeliveryService.validateRequest(...)`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/EmailDeliveryService.java) rejects CR/LF (`\r`, `\n`), control characters, malformed syntax, and comma/semicolon bulk recipient lists. | `validationAndSecurityGateEnforcesStrictRules` (`HEADER_INJECTION_DETECTED`, `INVALID_RECIPIENT`) |
| **Sandbox Recipient Allowlist & Client Flag Rejection** | Rejects `clientOverrideDisableSandboxRestrictions=true` (`CLIENT_TEST_MODE_OVERRIDE_REJECTED`) and enforces `allowedTestRecipients` when `enforceTestRecipientAllowlist=true`. | `validationAndSecurityGateEnforcesStrictRules` (`SANDBOX_RECIPIENT_RESTRICTED`) |
| **Fail-Closed TLS Enforcement** | [`JakartaSmtpEmailProviderAdapter.submit(...)`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/JakartaSmtpEmailProviderAdapter.java) refuses to send in `PRODUCTION` mode if `requireTls` or `verifyServerCertificate` is `false`. | `providerExceptionClassificationAndTlsEnforcement` (`TLS_CONFIGURATION_UNSAFE`) |
| **Secret Redaction & PII Minimization** | `redactSecrets(...)` scrubs `password=...`, `secret=...`, `apikey=...`, and `authorization=...` from provider exception diagnostics; recipient addresses are masked (`a***a@hirrapp.com`). | `providerExceptionClassificationAndTlsEnforcement` |
| **Tenant Isolation** | `EmailDeliveryService.getDeliveryStatus(...)` throws `AccessDeniedException` when a caller tenant attempts to read another tenant's delivery record. | `tenantIsolationOnDeliveryRecords` |
| **Internal Service Boundary** | `/internal/v1/notifications/email-delivery/**` requires `X-Internal-Service-Key` via `InternalServiceSecurityFilter`. | `internalDeliveryApiAndHealthEndpoints` |

