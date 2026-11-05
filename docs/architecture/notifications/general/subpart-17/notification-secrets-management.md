# HirrApp Notification & Email Microservices — Secrets Management Policy

**Document Reference:** `docs/architecture/notification-secrets-management.md`  
**Module:** Module 07 — Centralized Configuration, Secrets Management & Environment Validation  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** DevSecOps, Security Engineers, Cloud Engineers  

---

## 1. Scope & Objective

This policy defines the lifecycle, storage, delivery, rotation, and incident response procedures for all sensitive credentials and secrets utilized by the HirrApp Notification and Email Microservices.

---

## 2. Secrets Taxonomy & Sensitivity Levels

| Secret Category | Examples in HirrApp | Storage & Delivery Mechanism | Exposure Impact |
| :--- | :--- | :--- | :--- |
| **Tier 1: Master Signing Keys** | `JWT_SECRET`, VAPID private key | Kubernetes Secret / AWS Secrets Manager / Vault | Critical — Could allow forged tokens or hijacked Web Push identity. |
| **Tier 2: Inter-Service Secret**| `INTERNAL_SERVICE_KEY` | Environment variable injected from deployment manifest | High — Could allow internal API call impersonation. |
| **Tier 3: Database Credentials**| `SPRING_DATASOURCE_PASSWORD` | Cloud Secret Manager / Injected at container run | Critical — Direct data breach or loss risk. |
| **Tier 4: Third-Party Provider Keys**| SMTP Password, SendGrid API Key | Cloud Secret Manager / Sealed Secret | Medium/High — Spam generation or financial charge via provider quota. |
| **Tier 5: Webhook Signing Secrets**| `hyrrapp.email.webhook-signing-secret` | Environment variable injected from CI/CD | Medium — Forged email delivery event injection. |

---

## 3. Approved Secrets Ingress Mechanisms

### 3.1 Local Development
- Safe default placeholders defined in `application.yaml` or `.env.example`.
- Real credentials **must never** be stored in developer workstations or committed `.env` files.
- Local email delivery runs in `LOCAL_SANDBOX_CAPTURE` mode with zero live provider calls.

### 3.2 Automated CI/CD & Testing
- Unit and integration tests run under the `test` Spring profile.
- Databases run in-memory via H2 (`jdbc:h2:mem:notification_test_db`).
- Live SMTP is explicitly disabled (`hyrrapp.email.enabled: false`).
- Test secrets use deterministic mock values and do not access external secret managers.

### 3.3 Production Containers (Kubernetes / ECS)
- Secrets are mounted as **environment variables** or files from Kubernetes `Secret` objects or AWS Secrets Manager / HashiCorp Vault.
- Production profile (`application-prod.yaml`) contains **zero default values** for credentials (`${SPRING_DATASOURCE_PASSWORD}`, `${INTERNAL_SERVICE_KEY}`).
- `NotificationConfigurationValidator` fails container startup if any secret contains development placeholder patterns.

---

## 4. Log Redaction & Diagnostics Sanitization

To prevent accidental secret leakage into application logs, APM systems, or Sentry traces:
1. **Sanitizing Pattern:** `JakartaSmtpEmailProviderAdapter` uses `SECRET_REDACTION_PATTERN` to strip passwords, API keys, and authorization tokens:
   ```java
   private static final Pattern SECRET_REDACTION_PATTERN = Pattern.compile(
       "(?i)(password|secret|apikey|api_key)\\s*[:=]\\s*[^\\s,;\"]+|Bearer\\s+[^\\s,;\"]+"
   );
   ```
2. **Diagnostic Error Messages:** Diagnostic fields on `EmailDeliveryResult` and `ProviderSubmissionResponse` must be passed through sanitization before logging.
3. **Actuator Masking:** `management.endpoint.health.show-details: when_authorized` hides database URLs, disk space, and internal component health from public callers.

---

## 5. Credential Rotation Guidelines

1. **JWT Secret Rotation:**
   - Supported via asymmetric JWKS endpoint (scheduled for Module 08/09) or staggered symmetric key arrays.
   - Dual-key window: Support previous key for validation while signing new tokens with current key.
2. **Internal Service Key Rotation:**
   - Deploy new key to consumers before enabling strict enforcement on receivers.
   - Temporary transition window supports dual-header checks (`X-Internal-Service-Key` and `X-Internal-Secret`).
3. **Database Password Rotation:**
   - Managed through cloud RDS / Cloud SQL IAM authentication or zero-downtime dual-user credential rotation.

