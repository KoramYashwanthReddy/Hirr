# Module 20 — Authentication, Identity & Account Recovery Workflows

## 1. Scope & Implemented Workflows

Implemented in [`AccountRecoveryAndVerificationWorkflowService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/workflow/AccountRecoveryAndVerificationWorkflowService.java) and [`NotificationEmailWorkflowOrchestrator`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/workflow/NotificationEmailWorkflowOrchestrator.java):

1. **Registration Confirmation (`WF_AUTH_REGISTRATION_CONFIRMED`)**:
   - Triggered via `triggerRegistrationConfirmed(...)` or `USER_REGISTERED` / `CANDIDATE_REGISTERED` domain events.
   - Deduplicated via deterministic idempotency key `wf-reg-confirmed-u<userId>-<eventId>`.
2. **Email Verification Request & Completion (`WF_AUTH_EMAIL_VERIFICATION_REQUESTED` & `WF_AUTH_EMAIL_VERIFIED`)**:
   - Generates a 256-bit `SecureRandom` Base64URL token.
   - Stores **only the SHA-256 hex digest** (`tokenSha256`) in `HashedSecurityTokenRecord`, bound to `(userId, normalizedEmail, TokenPurpose.EMAIL_VERIFICATION, expiresAt)`.
   - Invalidates any prior unconsumed `EMAIL_VERIFICATION` tokens for that user/email upon re-issuance.
   - Constructs the verification URL strictly against the trusted platform origin (`https://app.hirrapp.com/auth/verify-email?token=...`), ignoring any untrusted `Host` or `X-Forwarded-Host` header.
   - Redacts the raw token in persisted notification records and audit metadata (`https://app.hirrapp.com/auth/verify-email?token=[REDACTED]`).
   - Upon `verifyEmailTokenAndNotify(...)`, marks the token consumed (`consumed = true`), prevents replay, and triggers `WF_AUTH_EMAIL_VERIFIED`.
3. **Password-Reset Request (`WF_AUTH_PASSWORD_RESET_REQUESTED`)**:
   - Enforces **uniform anti-enumeration**: `requestPasswordResetAntiEnumeration(...)` returns the exact same external response (`accepted = true`, `publicMessage = "If an account exists for the provided email address, password recovery instructions have been processed."`) whether `accountExists` is `true` or `false`.
   - Never returns `resetToken` or `resetLink` in the external API response.
   - When `accountExists == false`, performs a constant-structure token + SHA-256 computation and emits no email or notification.
   - When `accountExists == true`, invalidates prior reset tokens, stores only the SHA-256 token hash with a 15-minute TTL, and constructs the trusted HTTPS link (`https://app.hirrapp.com/auth/reset-password?token=...`).
4. **Password-Reset Completion (`WF_AUTH_PASSWORD_RESET_COMPLETED`)**:
   - Validates SHA-256 token digest, `TokenPurpose.PASSWORD_RESET` (rejects `EMAIL_VERIFICATION` tokens), account/email ownership (rejects cross-account token use with `AccessDeniedException`), expiration, and single-use status.
   - Marks the token consumed, invalidates all remaining reset tokens for that user, and sends a security alert confirming the password change — **never including the new password or raw reset token**.
5. **Security-Relevant Account Change Alert (`WF_AUTH_SECURITY_ACCOUNT_CHANGED`)**:
   - Triggered on credential, email, or security setting changes (`ACCOUNT_SECURITY_CHANGED`, `PASSWORD_CHANGED`, `EMAIL_ADDRESS_CHANGED`).
   - Classified as `ESSENTIAL_SECURITY_AND_COMPLIANCE` so it cannot be suppressed by optional notification opt-out.

---

## 2. Abuse & Rate-Limiting Controls

- `AccountRecoveryAndVerificationWorkflowService` enforces a sliding-window rate limit of **5 requests per 15 minutes** per normalized email/purpose bucket (`EMAIL_VERIFICATION:<email>` and `PASSWORD_RESET:<email>`).
- Requests exceeding the threshold are rejected with `BadRequestException("Rate limit exceeded for security workflow requests. Please wait before retrying.")`.

