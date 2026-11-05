# Configuration Security Findings & Remediation Log

**Project:** HirrApp Enterprise Microservices Migration  
**Module:** 07 of 50 — Externalized Configuration & Secret Hygiene  
**Assessment Date:** 2026-10-24  
**Audit Scope:** Monolith Core, `services/` Reactor, Compose Files, `.gitignore`, `.env.example`  

---

## 1. Executive Summary

During the inspection phase of Module 07, the configuration and secret-handling posture of the HirrApp repository was subjected to systematic security analysis. Five specific findings were identified and analyzed across the monolithic core, Docker configurations, and target microservices.

All actionable items within the module scope were successfully remediated without breaking existing functionality or exposing sensitive data.

---

## 2. Findings & Remediation Matrix

| Finding ID | Title / Vulnerability Description | Severity | Target Component | Remediation Status |
| :---: | :--- | :---: | :--- | :---: |
| **SEC-07-01** | Microservice Manifests Lacked Production Profiles | **HIGH** | `services/hyrrapp-*` | **RESOLVED** |
| **SEC-07-02** | Prohibited Secret Taxonomy Did Not Cover Microservice Keys | **MEDIUM** | `ConfigurationSafetyValidator.java` | **RESOLVED** |
| **SEC-07-03** | Startup Validator Omitted Internal Service Key Invariant | **MEDIUM** | `ConfigurationSafetyValidator.java` | **RESOLVED** |
| **SEC-07-04** | Potential for Cleartext Passwords in Microservices YAML | **LOW** | `services/` application configs | **RESOLVED** |
| **SEC-07-05** | Lack of Automated Repository-Level Secret Hygiene Test | **MEDIUM** | CI / Test Foundation | **RESOLVED** |

---

## 3. Detailed Security Findings

### Finding SEC-07-01: Microservice Manifests Lacked Production Profiles
* **Severity:** **HIGH**
* **Vulnerability Analysis:** While the monolithic core possessed a dedicated `application-prod.yaml`, the microservices (`hyrrapp-gateway`, `hyrrapp-billing-service`, `hyrrapp-notification-service`) only contained base `application.yaml` files. In these base files, default fallbacks existed (e.g. `internal-service-secret-key-min-32-chars-long`, `jdbc:h2:mem:...`). If deployed with `SPRING_PROFILES_ACTIVE=prod` without explicit overrides, the services could have operated on in-memory databases or weak shared keys.
* **Remediation:** Created `application-prod.yaml` in each microservice directory with `spring.config.activate.on-profile: prod`. Enforced zero-fallback lookups for `INTERNAL_SERVICE_KEY`, `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD`. Set `ddl-auto: validate` and `mode: never`.
* **Verification:** Confirmed clean binding and test passes in `services/pom.xml`.

---

### Finding SEC-07-02: Prohibited Secret Taxonomy Did Not Cover Microservice Keys
* **Severity:** **MEDIUM**
* **Vulnerability Analysis:** The `ConfigurationSafetyValidator` checked for common placeholder strings like `your_jwt_secret_min_64_hex_chars_here` and `your_database_password_here`, but did not include the default placeholder strings used for internal service keys (`internal-service-secret-key-min-32-chars-long`, `your_internal_service_key_here`).
* **Remediation:** Added `internal-service-secret-key-min-32-chars-long` and `your_internal_service_key_here` to `PROHIBITED_PRODUCTION_SECRETS` in `ConfigurationSafetyValidator.java`.
* **Verification:** Added `testProductionRejectsPlaceholderInternalServiceKey` in `ConfigurationBaselineAndValidationTest.java`; verified test passes cleanly.

---

### Finding SEC-07-03: Startup Validator Omitted Internal Service Key Invariant
* **Severity:** **MEDIUM**
* **Vulnerability Analysis:** When running with the `prod` profile, `ConfigurationSafetyValidator` validated `hyrrapp.jwt.secret` and database parameters, but did not assert cryptographic length and non-placeholder constraints on `hyrrapp.services.internal-service-key`.
* **Remediation:** Added invariant check inside `ConfigurationSafetyValidator.validateConfigurationSafety()`. In production, if `hyrrapp.services.internal-service-key` is configured, it must be at least 32 bytes (256 bits) and must not be a prohibited secret.
* **Verification:** Added `testProductionRejectsShortInternalServiceKey` and verified `BUILD SUCCESS` with 19/19 tests passing.

---

### Finding SEC-07-04: Potential for Cleartext Passwords in Microservices YAML
* **Severity:** **LOW**
* **Vulnerability Analysis:** In developing new microservices, developers might inadvertently commit plain YAML files with default passwords rather than parameterized environment variables.
* **Remediation:** Standardized all YAML files in `services/` to use `${ENV_VAR}` syntax. Added automated file scanning unit test.
* **Verification:** Verified by `ExternalizedConfigurationAndSecretHygieneTest$ConfigFileHygieneTests`.

---

### Finding SEC-07-05: Lack of Automated Repository-Level Secret Hygiene Test
* **Severity:** **MEDIUM**
* **Vulnerability Analysis:** Secret hygiene relied on human vigilance during code reviews rather than deterministic unit tests executing in the Maven build.
* **Remediation:** Authored `ExternalizedConfigurationAndSecretHygieneTest.java` in `services/hyrrapp-common`. The test programmatically traverses `.gitignore`, `.env.example`, and all YAML configuration files, asserting absence of plaintext credentials, placeholder compliance on sensitive keys, and Spring property precedence.
* **Verification:** Test runs automatically as part of `mvn test` in `hyrrapp-common`.

---

## 4. Unresolved Risks & Recommendations for Platform Owners

1. **Pre-Production Secret Rotation:**
   * Any credentials that were ever committed in historical Git commits prior to repository creation or migration must be rotated by the infrastructure team. As mandated by Module 07 rules, Git history was not rewritten.
2. **KMS / Cloud Secret Manager Integration:**
   * In future production deployment phases (e.g. Module 39 / 44), integrate Kubernetes External Secrets Operator (ESO) with AWS Secrets Manager or HashiCorp Vault to mount environment variables dynamically.
