# Module 07: Centralized Configuration Management Architecture

## 1. Executive Summary

This document specifies the enterprise configuration architecture implemented for the **HirrApp recruitment platform** as part of **Module 07**.

A primary architectural mandate of Module 07 is to select a configuration-delivery model that is simple, resilient, auditable, and secure—without prematurely introducing unneeded infrastructure overhead (such as an external Spring Cloud Config Server cluster) before the operational environment demands it. 

HirrApp implements a **Hierarchical Externalized Configuration Architecture** leveraging Spring Boot 4.1.1's native property precedence, backed by strongly typed `@ConfigurationProperties` classes, explicit environment profiles (`dev`, `test`, `staging`, `prod`), container-level configuration injection (`deploy/k8s/02-configmap.yaml` and `03-secret-template.yaml`), and strict startup invariants verified by [`ConfigurationSafetyValidator.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/ConfigurationSafetyValidator.java).

---

## 2. Configuration Precedence & Delivery Hierarchy

Spring Boot's native environment abstraction enforces an unambiguous, deterministic hierarchy of configuration sources, guaranteeing that runtime operations can reliably override baseline application defaults without requiring source code modifications or rebuilding container images:

```
┌────────────────────────────────────────────────────────────────────────┐
│  1. Command-Line Arguments (--hyrrapp.jwt.secret=...)                  │ (Highest Precedence)
├────────────────────────────────────────────────────────────────────────┤
│  2. OS Environment Variables (export JWT_SECRET=...)                   │
│     • Injected via Kubernetes Secret / Platform Environment            │
├────────────────────────────────────────────────────────────────────────┤
│  3. External Profile YAML (config/application-prod.yaml)               │
│     • Injected via Kubernetes ConfigMap / Volume Mount                 │
├────────────────────────────────────────────────────────────────────────┤
│  4. Packaged Profile YAML (classpath:/application-prod.yaml)           │
├────────────────────────────────────────────────────────────────────────┤
│  5. Packaged Base YAML (classpath:/application.yaml)                   │ (Baseline Defaults)
└────────────────────────────────────────────────────────────────────────┘
```

### Precedence Invariants Verified in Code
As verified by [`Module07ExternalizedConfigurationAndSecretHygieneTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/config/Module07ExternalizedConfigurationAndSecretHygieneTest.java):
1. Environment variables (`systemEnvironment`) immediately take precedence over packaged properties (`classpath:/application.yaml` and `classpath:/application-prod.yaml`).
2. Production profiles require mandatory credentials to be supplied via environment variables, refusing to start if placeholder or insecure development defaults are detected.

---

## 3. Evaluated Delivery Approaches & Selection Rationale

| Delivery Mechanism | Architectural Evaluation | Verdict |
| :--- | :--- | :--- |
| **1. Spring Cloud Config Server** | Adds dedicated service instances, network latency on startup, Git/Vault backend synchronization dependencies, and failure modes where a config server outage prevents all service startups. | **Rejected as Premature**: Unnecessary operational overhead for HirrApp's current staged microservices transition. |
| **2. Kubernetes ConfigMaps & Secrets (Platform-Native)** | Platform-standard configuration delivery; immutable ConfigMaps for non-sensitive values, encrypted Secrets for credentials, mounted via environment variables or projected volume files. | **Selected & Implemented**: Manifests established in `deploy/k8s/` (`02-configmap.yaml`, `03-secret-template.yaml`). |
| **3. External Secrets Operator / Vault** | Industry standard for zero-trust dynamic secret leasing, audit trails, and automatic secret synchronization into Kubernetes Secrets. | **Target Production Architecture**: Kubernetes Secret template designed for automated population by Vault / External Secrets Operator. |
| **4. Local `.env` Developer Workflow** | Facilitates local developer ergonomics without requiring complex infrastructure or exposing secrets in Git; template provided via `.env.example`. | **Approved for Local Dev Only**: Strictly ignored by `.gitignore` to prevent repository leakage. |

---

## 4. Configuration Taxonomy & Property Classification

All configuration parameters in HirrApp are categorized into four distinct security tiers:

| Category | Description | Storage Location | Example Properties |
| :--- | :--- | :--- | :--- |
| **Category A: Non-Sensitive Application Defaults** | Functional settings, timeouts, limits, pagination, feature toggles. | Packaged in `application.yaml` | `hyrrapp.gateway.default-connect-timeout-ms`, `automation.batch-size`, `pagination.default-size` |
| **Category B: Environment Infrastructure** | Network locations, hostnames, ports, database names, Redis endpoints. | `ConfigMap` / Environment variables | `DB_HOST`, `DB_PORT`, `DB_NAME`, `REDIS_HOST`, `REDIS_PORT`, `SPRING_PROFILES_ACTIVE` |
| **Category C: Sensitive Credentials & Cryptographic Material** | Passwords, private keys, JWT secrets, service HMAC keys, OAuth secrets. | `Secret` / Platform Vault / SealedSecrets | `SPRING_DATASOURCE_PASSWORD`, `JWT_SECRET`, `HYRRAPP_INTERNAL_SERVICE_KEY`, `SPRING_MAIL_PASSWORD` |
| **Category D: Security-Critical Policy Controls** | CORS allowed origins, DDL behavior, SQL init modes, Actuator exposure. | Strictly validated in Profile YAMLs | `hyrrapp.security.cors.allowed-origins`, `spring.jpa.hibernate.ddl-auto`, `management.endpoint.health.show-details` |

---

## 5. Service-Level Configuration Ownership

In accordance with Module 02 service domain boundaries, configuration properties are namespaced and owned by individual domain components:

| Service / Subsystem | Configuration Prefix | Primary Owner Class | Key Responsibilities |
| :--- | :--- | :--- | :--- |
| **API Gateway** | `hyrrapp.gateway` | [`GatewayProperties.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/config/GatewayProperties.java) | Route inventory, canary cutover flags, rate limit tiers, size limits |
| **Core Monolith** | `hyrrapp` | [`HyrrappSecurityProperties.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/HyrrappSecurityProperties.java) | Security policies, CORS, core recruitment rules |
| **Identity & JWT** | `hyrrapp.jwt` | [`JwtProperties.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/JwtProperties.java) | Secret key length (>= 32 bytes), token TTL, refresh token expiration |
| **Service Communication**| `hyrrapp.services` | [`InternalServiceProperties.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/communication/InternalServiceProperties.java) | Internal HMAC key, caller allowlist, timeouts, resilience policies |
| **Storage & Media** | `hyrrapp.storage` | [`StorageProperties.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/StorageProperties.java) | Directories for candidate resumes, company branding, invoice PDFs |
| **Webhooks** | `hyrrapp.webhooks` | [`WebhookProperties.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/WebhookProperties.java) | Outbound webhook retries, timeouts, replay quotas, HTTP protocol guards |
| **Redis & Cache** | `hyrrapp.redis`, `app.redis` | [`RedisProperties.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/redis/RedisProperties.java) | Redis host/port/auth, TTLs for OTP, rate limiting, and cache names |
| **Automation & Jobs** | `hyrrapp.automation` | [`AutomationProperties.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/config/AutomationProperties.java) | Background job polling intervals, worker thread pool sizing |

---

## 6. Runtime Dependencies & Operational Boundaries

1. **Self-Contained Bootstrap**: No external network calls are required for a service to read its configuration at startup. Every service boots independently using its local profile and injected environment variables.
2. **PostgreSQL Port 5432 Invariant**: The database connection string defaults to port 5432 and is never dynamically shifted to conflicting ports.
3. **Graceful Shutdown**: All services configure `server.shutdown: graceful` with `spring.lifecycle.timeout-per-shutdown-phase: 30s` to allow in-flight requests to complete during rolling configuration updates.

