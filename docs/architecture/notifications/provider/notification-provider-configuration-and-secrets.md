# Email Provider Configuration, Secrets & Credential Management

## 1. Overview & Security Baseline

HirrApp enforces strict externalization and hygiene for all email provider credentials (SMTP passwords, SendGrid API keys, OAuth tokens). In accordance with Module 07, secrets are never hardcoded, never committed to source repositories, and never exposed through logging, diagnostic endpoints, or administrative APIs.

---

## 2. Configuration Properties Structure

Defined in `com.hyrrapp.notification.config.NotificationEmailProperties` with prefix `hyrrapp.email`:

```yaml
hyrrapp:
  email:
    enabled: ${HIRR_EMAIL_ENABLED:false}
    provider-id: ${HIRR_EMAIL_PRIMARY_PROVIDER:JAKARTA_SMTP}
    secondary-provider-id: ${HIRR_EMAIL_SECONDARY_PROVIDER:}
    failover-enabled: ${HIRR_EMAIL_FAILOVER_ENABLED:true}
    environment-mode: ${ENVIRONMENT:SANDBOX}
    from: ${HIRR_EMAIL_FROM:no-reply@hyrrapp.com}
    from-name: ${HIRR_EMAIL_FROM_NAME:HirrApp Enterprise Workspace}
    require-tls: ${HIRR_EMAIL_REQUIRE_TLS:true}
    verify-server-certificate: ${HIRR_EMAIL_VERIFY_SERVER_CERT:true}
    connection-timeout-ms: 5000
    read-timeout-ms: 5000
    # SendGrid Specific Settings
    sendgrid-enabled: ${HIRR_SENDGRID_ENABLED:false}
    sendgrid-api-key: ${HIRR_SENDGRID_API_KEY:}
    sendgrid-endpoint: ${HIRR_SENDGRID_ENDPOINT:https://api.sendgrid.com/v3/mail/send}
```

---

## 3. Startup Configuration Validation

Enforced during context initialization in `NotificationConfigurationValidator`:
1. **Production Mode Guard**:
   - If running in `PRODUCTION` environment mode, TLS (`requireTls`) and server certificate verification (`verifyServerCertificate`) cannot be disabled.
   - If `sendgridEnabled == true` and SendGrid is selected as a delivery provider, `sendgridApiKey` must be explicitly configured and non-blank.
2. **Fail-Closed Policy**:
   - If provider credentials or TLS configurations are invalid upon bootstrap, the service fails fast with actionable errors (`CRITICAL_CONFIGURATION_ERROR`).
3. **Disabled Provider Exemption**:
   - If SendGrid is disabled (`sendgridEnabled = false`), absence of an API key does not prevent application startup.

---

## 4. Secret Masking & Non-Disclosure

* **Diagnostics**: Provider diagnostics check returns masked strings (e.g. `SG.***` or `CONFIGURED`) rather than actual secret values.
* **Logging**: Regex scrubbers (`KEY_REDACTION_PATTERN`) actively sanitize `Bearer` tokens and authorization strings before writing to application log files.
* **REST APIs**: Administrative endpoints (`/api/admin/email-providers/**`) strictly serialize redacted metadata only.

