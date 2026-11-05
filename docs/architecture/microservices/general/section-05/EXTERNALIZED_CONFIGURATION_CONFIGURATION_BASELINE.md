# Module 07 — Configuration Architecture & Secret Hygiene Baseline

**Project:** HirrApp Enterprise Microservices Migration  
**Module:** 07 of 50  
**Phase:** Phase B — Build Foundation & Shared Platform  
**Status:** IMPLEMENTED & VERIFIED  

---

## 1. Executive Summary

As part of HirrApp's Strangler Fig migration toward 13 independently deployable microservices, **Module 07 — Externalized Configuration & Secret Hygiene** establishes an enterprise-grade configuration foundation that decouples application artifacts from environment-specific configuration and enforces rigorous secret hygiene across the entire repository.

Prior to Module 07, the codebase was a hybrid monolithic core with incipient microservices (`hyrrapp-gateway`, `hyrrapp-notification-service`, `hyrrapp-billing-service`). While modern environment variable lookups were partially utilized in the root `application.yaml`, several microservices contained fallbacks that could inadvertently permit insecure credentials or in-memory persistence in staging or production environments.

Module 07 resolves these vulnerabilities by:
1. Establishing strict separation of configuration across **Local Development (`local`)**, **Automated Testing (`test`)**, **Integration/Development (`dev`)**, **Staging (`staging`)**, and **Production (`prod`)**.
2. Introducing profile-specific production configuration manifests (`application-prod.yaml`) across all services in the Maven reactor with non-fallback environment variable injection.
3. Hardening `ConfigurationSafetyValidator` to validate both JWT signing keys and internal service authentication tokens (`hyrrapp.services.internal-service-key`), rejecting placeholder or short secrets (< 32 bytes / 256 bits) and prohibiting in-memory H2 databases in production.
4. Implementing a repository-level automated secret hygiene and configuration verification test suite (`ExternalizedConfigurationAndSecretHygieneTest.java` and `ConfigurationBaselineAndValidationTest.java`) ensuring no cleartext secrets exist in committed configuration.
5. Guaranteeing complete isolation during automated testing, completely protecting the host PostgreSQL instance on port `5432` from test executions.

---

## 2. Configuration Inventory & Baseline Architecture

### 2.1 Configuration File Inventory

| Configuration File Path | Purpose / Target Scope | Applicable Environments | Sensitive Values Contained | Externalization Status | Consuming Services | Fallback Behavior | Remediation Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `src/main/resources/application.yaml` | Core monolithic application settings | All (base defaults) | Category A/B/C references | Fully externalized via `${VAR:default}` | Monolithic core | Safe local defaults; prod overrides required | Verified & Secure |
| `src/main/resources/application-dev.yaml` | Monolith local development profile | Local / Dev | Non-production dev credentials | Externalized with dev fallbacks | Monolithic core | H2/local Postgres fallback | Verified & Secure |
| `src/main/resources/application-staging.yaml` | Monolith staging profile | Staging | DB/Redis parameters | Externalized (`${VAR}`) | Monolithic core | Dedicated staging DB; ddl-auto validate | Verified & Secure |
| `src/main/resources/application-prod.yaml` | Monolith production profile | Production | References DB, Redis, JWT, Internal Key | Strict externalization (no fallback secrets) | Monolithic core | Fails fast if env vars missing | Hardened & Verified |
| `src/test/resources/application.yaml` | Monolith unit & slice testing | Test | Synthetic test fixture keys only | Isolated in-memory H2 | Monolithic test suites | In-memory H2; zero external network | 100% Isolated (Port 5432 Untouched) |
| `services/hyrrapp-gateway/src/main/resources/application.yaml` | API Gateway base routing & service discovery | All (base) | Category B/C endpoints, dev internal key | Externalized | Gateway service | Local dev fallback key | Verified |
| `services/hyrrapp-gateway/src/main/resources/application-prod.yaml` | API Gateway production profile | Production | References `INTERNAL_SERVICE_KEY`, service URLs | Strict externalization (`${VAR}`) | Gateway service | Fails fast if env vars missing | Created & Verified in Mod 07 |
| `services/hyrrapp-billing-service/src/main/resources/application.yaml` | Billing service base settings | All (base) | Category B/C, dev internal key | Externalized | Billing service | In-memory H2 / local key | Verified |
| `services/hyrrapp-billing-service/src/main/resources/application-prod.yaml` | Billing service production profile | Production | References DB credentials, internal key | Strict externalization (`${VAR}`) | Billing service | Fails fast; ddl-auto validate | Created & Verified in Mod 07 |
| `services/hyrrapp-notification-service/src/main/resources/application.yaml` | Notification service base settings | All (base) | Category B/C, dev internal key | Externalized | Notification service | In-memory H2 / local key | Verified |
| `services/hyrrapp-notification-service/src/main/resources/application-prod.yaml` | Notification service production profile | Production | References DB credentials, internal key | Strict externalization (`${VAR}`) | Notification service | Fails fast; ddl-auto validate | Created & Verified in Mod 07 |
| `docker-compose.yml` | Containerized runtime orchestration | Staging / Prod / Local Containerized | Category A references | `${VAR:?error}` syntax | All containers | Refuses container start if secret unset | Verified |
| `.env.example` | Local developer setup template | Development | Template placeholders only (`your_...`) | Placeholders | Developers | Non-executable template | Verified |
| `.gitignore` | Version control exclusion rules | Repository-wide | Prevents accidental commit of `.env`, keys | File exclusion | Git tooling | Ignores `.env`, `*.pem`, `*.key` | Verified |

---

## 3. Configuration Security Controls

### 3.1 Startup Safety Invariants (`ConfigurationSafetyValidator`)

The `ConfigurationSafetyValidator` bean executes during container startup (`afterSingletonsInstantiated`) and enforces the following fail-fast rules when the active profile contains `prod` or `production`:

1. **Mandatory JWT Signing Key:** Must be explicitly supplied via `${JWT_SECRET}`. Startup fails immediately if missing.
2. **Cryptographic Strength Enforcement:** Secret length must be at least 256 bits (32 bytes). Shorter keys trigger `IllegalStateException`.
3. **Placeholder Detection:** Secrets matching common template defaults (e.g. `your_jwt_secret_min_64_hex_chars_here`, `secret`, `password`, `12345678`) are rejected with an explicit configuration error.
4. **Internal Service Authentication Key:** Must not use default template strings (`internal-service-secret-key-min-32-chars-long`, `your_internal_service_key_here`) and must contain at least 32 bytes.
5. **No In-Memory Database in Production:** Datasource URLs containing `:h2:mem:` are prohibited in production profiles.
6. **Masked Diagnostics:** Diagnostic logging never outputs cleartext credentials, replacing them with `[PROTECTED - N chars]` or `[EMPTY]`.

### 3.2 Automated Git & Repository Hygiene

To prevent accidental leaks, the repository is guarded by automated test assertions:
- **`ExternalizedConfigurationAndSecretHygieneTest`:** Scans all committed YAML configuration files across monolith and microservices modules to ensure zero hardcoded production secrets.
- **Git Ignore Safeguards:** Asserts that `.gitignore` prevents tracking `.env`, `application-secrets.yml`, `*.key`, `*.pem`, and keystores.
- **Template Placeholder Hygiene:** Asserts that `.env.example` contains solely safe placeholders (`your_...`) on sensitive keys, preventing accidental leak of live tokens.

---

## 4. Protected Database Compliance

Under no circumstances does Module 07 touch, query, modify, or connect to the host PostgreSQL instance on port `5432`.
- All automated unit and configuration tests execute against either:
  1. Isolated in-memory H2 instances (`jdbc:h2:mem:...;MODE=PostgreSQL`).
  2. Mocked Spring `Environment` (`MockEnvironment`).
- Verified zero network requests dispatched to `127.0.0.1:5432` during build and test runs.
