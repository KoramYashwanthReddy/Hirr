# Module 20 — Security, Anti-Enumeration & Privacy Review

## 1. Security Controls Verified

| Control Area | Implementation | Verification Evidence |
|---|---|---|
| **Token Hashing (Zero Raw Storage)** | [`AccountRecoveryAndVerificationWorkflowService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/workflow/AccountRecoveryAndVerificationWorkflowService.java) stores only `SHA-256(rawToken)` in `tokenStoreBySha256`. | `emailVerificationTokenLifecycleAndReplayProtection` proves `isRawTokenPresentInStoreKeys(rawToken) == false`. |
| **Single-Use & Replay Prevention** | `validateAndConsumeToken(...)` marks tokens `consumed = true` and rejects any second use; issuing a new token invalidates prior unconsumed tokens for that account/purpose. | Verified for both email verification and password reset tokens. |
| **Cross-Account & Cross-Purpose Isolation** | Tokens are bound to `(userId, normalizedEmail, TokenPurpose)`. Presenting a token for a different `userId`/`email` throws `AccessDeniedException`; presenting a `PASSWORD_RESET` token to `verifyEmailTokenAndNotify` throws `BadRequestException`. | Verified in `passwordResetAntiEnumerationAndSecurityInvariants`. |
| **Password-Reset Anti-Enumeration** | `requestPasswordResetAntiEnumeration(...)` returns identical `accepted = true` and `UNIFORM_PASSWORD_RESET_MESSAGE` whether `accountExists` is `true` or `false`, performing constant-structure SHA-256 work on unknown emails. | Verified in `passwordResetAntiEnumerationAndSecurityInvariants`. |
| **Trusted Server-Side Link Construction** | `buildTrustedActionUrl(...)` enforces `https://app.hirrapp.com` and explicitly ignores any caller-supplied `untrustedHostHeader` / `X-Forwarded-Host`. | Verified against forged `attacker-host.evil.com` and `phishing.evil.org` headers. |
| **Zero Password & Raw Token Leakage** | Raw tokens are redacted (`token=[REDACTED]`) in `constructedActionUrl` and omitted from persisted `Notification.message`; `completePasswordResetAndNotify` never passes `newPassword` to notifications, templates, or logs. | Verified in tests 2 and 3 of `Module20AuthenticationRecruitmentAdminEmailWorkflowsTest`. |
| **Confidential Recruiter & Admin Note Stripping** | `sanitizeVariables(...)` automatically strips `internalNotes`, `recruiterNotes`, `privateAssessment`, `interviewerNotes`, `internalCancellationReason`, `internalModerationNote`, `password`, and `rawToken`. | Verified in tests 5 and 6 (`strippedConfidentialFields`). |
| **Cross-Tenant Boundary Enforcement** | `validateTenantIsolation(...)` rejects workflow execution with `AccessDeniedException` when `recipientTenantId` conflicts with event `tenantId`. | Verified in `crossTenantProtectionAndAdminWorkflows`. |
| **Rate Limiting** | Sliding window limit of 5 requests per 15 minutes per account/email bucket (`EMAIL_VERIFICATION:<email>`, `PASSWORD_RESET:<email>`). | Verified in `rateLimitingPreventsRecoveryAbuse`. |

