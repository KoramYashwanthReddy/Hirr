# HirrApp Notification & Email Microservices — Configuration Architecture

**Document Reference:** `docs/architecture/notification-configuration-architecture.md`  
**Module:** Module 07 — Centralized Configuration, Secrets Management & Environment Validation  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** Principal Architects, DevSecOps Engineers, Platform Engineers  

---

## 1. Executive Summary & Core Design Philosophy

The HirrApp Notification and Email Microservices ecosystem (`hyrrapp-notification-service`, `hyrrapp-gateway`, `hyrrapp-common`) adopts a **Pragmatic Externalized 12-Factor Configuration Architecture**.

Rather than introducing an operationally heavy external centralized configuration server (such as Spring Cloud Config Server or HashiCorp Vault server clusters) during early decomposition, the platform implements:
1. **Strict Hierarchy of Precedence:** Environment variables and container platform secrets take precedence over profile-specific YAML files, which take precedence over standard application defaults.
2. **Fail-Closed Startup Validation:** Security-critical configuration (e.g. database credentials, JWT keys, S2S internal keys) is audited by `NotificationConfigurationValidator` during Spring Boot bootstrap. Insecure defaults cause an immediate, non-zero exit code in production.
3. **Environment Isolation:** Zero leakage of production credentials into development or automated test profiles.
4. **Decoupled Service Ownership:** Each microservice owns its independent database URL, Redis dependencies, and provider timeouts.

---

## 2. Configuration Precedence Model

The runtime configuration resolution follows the standard Spring Boot precedence hierarchy:

```
┌────────────────────────────────────────────────────────┐
│ 1. Operating System Environment Variables & CLI Args   │ (Highest Precedence)
│    (e.g., SPRING_DATASOURCE_PASSWORD, JWT_SECRET)      │
└──────────────────────────┬─────────────────────────────┘
                           │ overrides
                           ▼
┌────────────────────────────────────────────────────────┐
│ 2. Profile-Specific YAML (application-{profile}.yaml)  │
│    (e.g., application-prod.yaml, application-test.yaml)│
└──────────────────────────┬─────────────────────────────┘
                           │ overrides
                           ▼
┌────────────────────────────────────────────────────────┐
│ 3. Application Base YAML (application.yaml)            │
│    (Common defaults, structural properties, timeouts)  │
└──────────────────────────┬─────────────────────────────┘
                           │ overrides
                           ▼
┌────────────────────────────────────────────────────────┐
│ 4. Strongly-Typed Java Configuration Classes           │ (Lowest Precedence)
│    (@ConfigurationProperties defaults)                 │
└────────────────────────────────────────────────────────┘
```

---

## 3. Configuration Ownership & Categorization

| Configuration Category | Scope & Owning Component | Storage & Ingress Mechanism | Production Behavior | Test / Local Behavior |
| :--- | :--- | :--- | :--- | :--- |
| **Database (PostgreSQL)** | `hyrrapp-notification-service` | `SPRING_DATASOURCE_*` / `HIRR_NOTIFICATION_DB_*` | HikariCP to dedicated PostgreSQL schema; `ddl-auto=validate`; port 5432 strictly preserved. | In-memory H2 DB; `ddl-auto=update`; `schema.sql` initialized. |
| **Perimeter Routing** | `hyrrapp-gateway` | `application.yaml` / `GATEWAY_*` | Port 8080; circuit breakers; route registry dispatching to internal microservice URLs. | Local mock dispatchers; direct localhost bindings. |
| **JWT & Authentication** | `hyrrapp-common` & Services | `JWT_SECRET`, `JWT_ISSUER` | Min 256-bit symmetric HMAC-SHA256 key injected from platform secrets. | Unit test keys with known deterministic seed. |
| **Service-to-Service** | All Microservices | `INTERNAL_SERVICE_KEY`, `X-Caller-Service` | Min 32-character secret + `APPROVED_CALLERS` whitelist. | Local developer key; verified in test chains. |
| **Email Provider & SMTP** | `hyrrapp-notification-service` | `hyrrapp.email.*` | Jakarta SMTP over TLS 1.3 with certificate validation; strict rate limits. | `LOCAL_SANDBOX_CAPTURE` mode; zero external SMTP calls. |
| **Data Retention** | `hyrrapp-notification-service` | `NotificationRetentionProperties` | 90-day read, 30-day failed, 60-day delivery log batch cleanup. | Configurable via properties; dry-run mode supported. |

---

## 4. Startup Validation & Fail-Closed Guardrails

Spring Boot bootstrap in `hyrrapp-notification-service` is guarded by the `NotificationConfigurationValidator` component:

```java
@PostConstruct
public void validateConfigurationOnStartup() {
    boolean isProdProfile = Arrays.asList(environment.getActiveProfiles()).contains("prod");
    boolean isProductionMode = "PRODUCTION".equalsIgnoreCase(emailProperties.getEnvironmentMode());

    if (isProdProfile || isProductionMode) {
        // Enforce explicit internal service key without placeholder values
        if (!StringUtils.hasText(internalServiceKey) || internalServiceKey.contains("default") || internalServiceKey.contains("min-32-chars")) {
            throw new IllegalStateException("CRITICAL_CONFIGURATION_ERROR: In production, hyrrapp.services.internal-service-key must be explicitly supplied");
        }
        if (internalServiceKey.length() < 32) {
            throw new IllegalStateException("CRITICAL_CONFIGURATION_ERROR: In production, hyrrapp.services.internal-service-key must be at least 32 characters long");
        }
        // Enforce strong JWT secret key
        if (!StringUtils.hasText(jwtSecret) || jwtSecret.contains("super-secret") || jwtSecret.length() < 32) {
            throw new IllegalStateException("CRITICAL_CONFIGURATION_ERROR: In production, hyrrapp.jwt.secret must be explicitly supplied with a minimum of 256 bits");
        }
        // Enforce TLS and Certificate Verification
        if (!emailProperties.isRequireTls() || !emailProperties.isVerifyServerCertificate()) {
            throw new IllegalStateException("CRITICAL_CONFIGURATION_ERROR: In production mode, email delivery must require TLS and certificate verification");
        }
    }
}
```

### Safety Benefits:
1. **Prevents Placeholder Leakage:** Prevents engineers or CI scripts from starting containers in production using development default credentials.
2. **Clear Diagnostics:** Fails fast before the servlet container opens its HTTP port, returning unambiguous root causes.
3. **No Insecure Fallbacks:** Production mode cannot silently downgrade to insecure cleartext SMTP or untrusted JWT verification.

