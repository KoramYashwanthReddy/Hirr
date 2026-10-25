# HirrApp Secret Management & Data Hygiene Policy

**Project:** HirrApp Enterprise Microservices Migration  
**Module:** 07 of 50 — Externalized Configuration & Secret Hygiene  
**Document Classification:** Enterprise Security Policy (DevSecOps)  

---

## 1. Purpose and Objectives

The objective of this policy is to establish binding rules for handling sensitive credentials, cryptographic keys, tokens, and operational parameters across the HirrApp monolithic core and all target microservices.

**Core Principles:**
1. Zero Secrets in Git: No production, staging, or integration credentials shall ever be committed to source code or configuration files.
2. No Insecure Defaults in Production: Applications running with the `prod` profile must fail fast during startup if required secrets are missing, weak, or using placeholder values.
3. Separation of Concerns: Secrets are injected at runtime via environment variables or cloud secret managers, decoupled from build artifacts.
4. Redaction by Default: Logging, error traces, and administrative diagnostics must never reveal cleartext secrets.

---

## 2. Configuration Data Classification

Configuration data is classified into three explicit tiers:

```mermaid
graph TD
    A[Configuration Data] --> B[Category A: Critical Secrets]
    A --> C[Category B: Sensitive Operational]
    A --> D[Category C: Non-Secret Config]
    
    B --> B1[Database Passwords]
    B --> B2[JWT Signing Keys]
    B --> B3[Internal Service HMAC Keys]
    B --> B4[OAuth Client Secrets & API Tokens]
    
    C --> C1[Database URLs & Hostnames]
    C --> C2[Internal Service Endpoints]
    C --> C3[Storage Directories]
    
    D --> D1[Ports & Connection Limits]
    D --> D2[Timeouts & Pool Sizes]
    D --> D3[Log Levels & Feature Flags]
```

### 2.1 Category A — Critical Secrets

* **Definition:** High-impact cryptographic keys, passwords, and tokens whose exposure directly compromises confidentiality, integrity, or system security.
* **Examples:**
  * Database passwords (`SPRING_DATASOURCE_PASSWORD`, `DB_PASSWORD`).
  * JWT HMAC-SHA256 signing secret (`JWT_SECRET`).
  * Inter-service communication symmetric key (`HYRRAPP_INTERNAL_SERVICE_KEY`, `INTERNAL_SERVICE_KEY`).
  * Redis authentication password (`REDIS_PASSWORD`).
  * SMTP application passwords (`SPRING_MAIL_PASSWORD`).
  * OAuth client secrets (`GOOGLE_CLIENT_SECRET`, `MICROSOFT_CLIENT_SECRET`).
  * Webhook cryptographic signing keys (`WEBHOOK_SIGNING_SECRET`).
* **Handling Requirements:**
  * Must never be committed to Git.
  * Must never have a cleartext fallback in `application-prod.yaml`.
  * Must be masked as `[PROTECTED - N chars]` in all application logs.
  * Stored in encrypted vaults (e.g., AWS Secrets Manager, HashiCorp Vault, Kubernetes SealedSecrets).

### 2.2 Category B — Sensitive Operational Settings

* **Definition:** Network topologies, database hosts, internal routing paths, and administrative identifiers that reveal infrastructure layout.
* **Examples:**
  * Database hostnames and JDBC URLs (`SPRING_DATASOURCE_URL`).
  * Redis hostnames (`REDIS_HOST`).
  * Internal upstream service URLs (`CORE_SERVICE_URL`, `BILLING_SERVICE_URL`, `NOTIFICATION_SERVICE_URL`).
  * SMTP server hostnames (`SPRING_MAIL_HOST`).
* **Handling Requirements:**
  * Configured via environment variables; separated by environment profile.
  * Internal hostnames should not be published in public documentation.

### 2.3 Category C — Non-Secret Operational Configuration

* **Definition:** Standard functional parameters, timeouts, connection limits, and feature toggles that do not expose credentials or internal infrastructure topologies.
* **Examples:**
  * Port numbers (`SERVER_PORT`, `GATEWAY_PORT`).
  * Connection pool maximum sizes (`hikari.maximum-pool-size`).
  * Network timeouts (`hyrrapp.services.default-connect-timeout-ms`).
  * Logging levels (`logging.level.root: INFO`).
* **Handling Requirements:**
  * Safe to commit in base `application.yaml` with sensible default values.

---

## 3. Secret Injection by Environment

### 3.1 Local Development
* Developers create a local `.env` file copied from `.env.example`.
* `.gitignore` explicitly prevents tracking of `.env`, `.env.*` (except `.env.example`), and local secret files.
* Test fixtures in `src/test/resources/application.yaml` use isolated, synthetic mock strings (`404E635266556...`) and in-memory H2 databases (`jdbc:h2:mem:...`).

### 3.2 Automated CI/CD
* Build pipelines execute unit and slice tests using Maven Surefire with mock environments and in-memory databases.
* Under no circumstances do CI pipelines connect to external databases or live secret managers during compile/test phases.

### 3.3 Production Runtime
* Production secrets are injected into container environments via the container orchestration runtime (e.g. Kubernetes Secret environment variables or Docker Compose environment mapping).
* `docker-compose.yml` utilizes mandatory environment syntax (`${DB_PASSWORD:?DB_PASSWORD must be set}`) to guarantee startup termination if secrets are omitted.

---

## 4. Secret Masking & Redaction Standards

All diagnostic components, exception handlers, and configuration validators must utilize standard redaction.
* **Empty/Null Values:** Masked as `[EMPTY]`.
* **Present Secrets:** Masked as `[PROTECTED - N chars]`.
* **Prohibited Log Output:** No raw secret bytes, hashes, substrings, or unmasked tokens may appear in loggers or HTTP error responses.
* Verified by `ConfigurationBaselineAndValidationTest$SecretMaskingTests`.

---

## 5. Secret Rotation Procedures & Responsibilities

1. **JWT Key Rotation:** 
   * Handled by Auth/IAM administrators. Dual-key verification must be staged when transitioning between keys to avoid terminating active user sessions.
2. **Internal Service Key Rotation:**
   * Coordinated deployment across API Gateway and microservice downstream instances with transient multi-key acceptance window.
3. **Database Credentials:**
   * Executed at the PostgreSQL engine level; application connection pool drains during staged rolling container update.
