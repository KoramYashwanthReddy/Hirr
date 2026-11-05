# MODULE 06 — CONFIGURATION SECURITY & SECRET MANAGEMENT

## 1. Zero-Leak Security Posture

Configuration management in HirrApp is governed by strict security policies designed to prevent secret leakage in logs, heap dumps, exception traces, or diagnostic actuator endpoints.

### Mandatory Security Principles:
1. **Zero Cleartext Secrets in Version Control**: Source code repositories (`application.yaml`, etc.) MUST NEVER contain production credentials, HMAC keys, database passwords, or payment API keys.
2. **Environment Variable Injection**: All production secrets are injected at container startup via secure orchestrator mechanisms (Kubernetes Secrets, HashiCorp Vault, or AWS Secrets Manager).
3. **Comprehensive Log Masking**: All startup configuration diagnostics, exception handlers, and log filters run through [`SensitiveDataRedactor.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/logging/SensitiveDataRedactor.java).
4. **Diagnostic Actuator Sanitization**: Spring Boot Actuator `/actuator/env` and `/actuator/configprops` are strictly sanitized, masking all keys matching `*password*`, `*secret*`, `*key*`, `*token*`, or `*credential*`.

---

## 2. Secrets Inventory & Injection Model

| Secret Property | Purpose | Minimum Entropy | Injection Source | Redaction Pattern |
|---|---|---|---|---|
| `hyrrapp.services.internal-service-key` | Service-to-service HMAC-SHA256 signing | >= 32 characters | `INTERNAL_SERVICE_KEY` | `[PROTECTED - N chars]` |
| `hyrrapp.jwt.secret` | Public JWT signature minting & validation | >= 64 characters (512 bits) | `JWT_SECRET` | `[PROTECTED - N chars]` |
| `spring.datasource.password` | Authoritative PostgreSQL password | High entropy | `SPRING_DATASOURCE_PASSWORD` | `[PROTECTED]` |
| `app.redis.password` | Distributed cache & lock authentication | High entropy | `REDIS_PASSWORD` | `[PROTECTED]` |
| `hyrrapp.payment.razorpay.key-secret` | Payment webhook & signature verification | Provider secret | `RAZORPAY_KEY_SECRET` | `[PROTECTED]` |

---

## 3. Redaction & Diagnostic Protection Implementation

### 3.1. Sensitive Data Redactor
The [`SensitiveDataRedactor.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/logging/SensitiveDataRedactor.java) utility intercepts diagnostic strings and applies regex pattern replacements:

```java
// Masks JWT tokens:
text = JWT_PATTERN.matcher(text).replaceAll("$1[REDACTED_JWT]$3");

// Masks JSON password / secret fields:
text = JSON_SECRET_PATTERN.matcher(text).replaceAll("\"$1\": \"[REDACTED]\"");

// Masks Database JDBC URLs containing credentials:
text = DB_URL_PASSWORD_PATTERN.matcher(text).replaceAll("://$1:***@");
```

### 3.2. Configuration Safety Validator
During startup in production and staging, [`ConfigurationSafetyValidator.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/ConfigurationSafetyValidator.java) verifies entropy and outputs protected masked logs:

```
2026-10-23T21:19:27.480+05:30 INFO [main] c.h.config.ConfigurationSafetyValidator :
Configuration validated: hyrrapp.jwt.secret has valid key length (96 bytes), secret masked: [PROTECTED - 96 chars]
```
Even under debug or trace logging levels, raw secrets are never printed to `stdout` or log aggregators.

---

## 4. Anti-Tampering & Security Hardening

### 4.1. Minimum Key Length Enforced
To prevent weak or placeholder keys in production, `InternalServiceProperties.validateConfiguration()` enforces a minimum length of 16 characters (recommended 32+ characters). Any attempt to deploy with dummy values such as `password` or `secret` aborts the JVM bootstrap immediately with an `IllegalStateException`.

### 4.2. Ingress Sanitization Filter
External clients attempting to exploit internal services by injecting `X-Internal-Key`, `X-Internal-Signature`, or `X-Caller-Service` into gateway requests have those headers immediately stripped by [`GatewayHeaderSanitizationFilter.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayHeaderSanitizationFilter.java), ensuring untrusted external input cannot impersonate internal components.
