# Module 19 — Test-Send Safety & Delivery Integration

## 1. Existing Delivery Infrastructure Inspection

Inspection of [`EmailNotificationService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/EmailNotificationService.java) and [`NotificationEmailProperties.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/config/NotificationEmailProperties.java) established:
- Outbound email in `hyrrapp-notification-service` is controlled by `hyrrapp.email.enabled` (default `false`) and `ObjectProvider<JavaMailSender>`.
- Full production email provider integration, sender domain verification (SPF/DKIM/DMARC), and sandbox/production provider routing belong to **Module 21**.

---

## 2. Controlled Test-Send Safeguards Implemented in Module 19

1. **Strict Server-Side Recipient Allowlist**:
   - Controlled by `hyrrapp.email.allowed-test-recipients` (`superadmin@hyrrapp.com`, `superadmin@hirrapp.com`, `qa-sandbox@hyrrapp.com`, `qa-sandbox@hirrapp.com`, plus `*.hyrrapp.test` / `*.hirrapp.test` sandbox domains).
   - Any attempt to test-send to an arbitrary external address is rejected server-side with HTTP `400 Bad Request` (`DISALLOWED_TEST_RECIPIENT`) and persisted in `email_studio_audit_events` (`TEST_SEND_REJECTED` via `@Transactional(noRollbackFor = IllegalArgumentException.class)`).
2. **Pre-Send Validation Gate**:
   - Unvalidated (`VALIDATION_FAILED`) template versions cannot be test-sent (`UNVALIDATED_TEMPLATE_VERSION`).
   - Test sending renders the selected version with a mandatory `[TEST] ` subject prefix and never publishes or alters `activeVersionNumber`.
3. **Duplicate-Submission & Rate-Limit Protection**:
   - Supports client/admin `idempotencyKey` replay (`duplicateSubmissionReplayed = true`).
   - Enforces a sliding-window rate limit (`hyrrapp.email.test-send-max-per-minute = 5`) per administrator (`RATE_LIMIT_EXCEEDED` -> `409 Conflict`).
4. **Truthful Delivery Posture Reporting (No Fabricated Sends)**:
   - When `hyrrapp.email.enabled=false` or `hyrrapp.email.test-send-enabled=false` or no `JavaMailSender` bean is configured, `sendTestEmail` returns `sent = false` and `deliveryStatus = "BLOCKED_SMTP_PROVIDER_DISABLED"` (or `BLOCKED_TEST_SEND_DISABLED_IN_CONFIG`) and records `TEST_SEND_BLOCKED` in the audit trail.

