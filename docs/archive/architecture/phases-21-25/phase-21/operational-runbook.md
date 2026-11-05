# Module 21 — Email Delivery Operational Runbook

## 1. Local & Sandbox Setup (Default Safe Posture)

By default, `hyrrapp-notification-service` runs with `hyrrapp.email.enabled=false` and `hyrrapp.email.environment-mode=SANDBOX`:
- All delivery requests are validated and recorded with `submissionState = SIMULATED_SANDBOX` (`providerId = LOCAL_SANDBOX_CAPTURE`).
- No outbound SMTP connection is attempted, preventing accidental external emails during development or automated CI.

---

## 2. Production SMTP Provider Configuration Procedure

1. Provision externalized credentials in the secret manager / environment:
   - `HYRRAPP_EMAIL_ENABLED=true`
   - `HYRRAPP_EMAIL_ENVIRONMENT_MODE=PRODUCTION`
   - `SPRING_MAIL_HOST=<smtp-provider-host>`
   - `SPRING_MAIL_PORT=587`
   - `SPRING_MAIL_USERNAME=<secret-ref>`
   - `SPRING_MAIL_PASSWORD=<secret-ref>`
2. Verify `hyrrapp.email.require-tls=true` and `hyrrapp.email.verify-server-certificate=true`.
3. Verify DNS TXT records (`SPF`, `DKIM`, `DMARC`) via `GET /api/v1/admin/notification-deliveries/dns-authentication`.

---

## 3. Health-Check & Troubleshooting Guide

- **Health Endpoint**: `GET /api/v1/admin/notification-deliveries/email-delivery-health` (or `/internal/v1/notifications/email-delivery/health`)
  - Does **not** send an email on health checks and never exposes credentials.
- **Investigating `UNKNOWN_OUTCOME` (`NETWORK_TIMEOUT_AMBIGUOUS`)**:
  - Indicates a socket read timeout occurred after the message payload was transmitted to the SMTP server.
  - Automatic retries are intentionally blocked to prevent duplicate emails. Query the SMTP provider's message logs by `correlationId` (`X-HirrApp-Correlation-ID`) before manually re-triggering.
- **Credential Rotation**:
  - Rotate `SPRING_MAIL_PASSWORD` in the secret store and restart or refresh the service instance; verify `INVALID_PROVIDER_CREDENTIALS` (`535`) count remains `0` in `metrics.permanentFailures`.

