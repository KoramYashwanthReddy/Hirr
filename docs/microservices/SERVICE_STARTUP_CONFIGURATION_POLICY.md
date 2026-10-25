# Service Startup & Configuration Safety Policy

**Project:** HirrApp Enterprise Microservices Migration  
**Module:** 08 of 50 — Service Runtime Template & Health Contracts  
**Standard Status:** PRODUCTION PLATFORM INVARIANT  

---

## 1. Executive Summary

A core architectural principle of cloud-native microservices is **Fail-Fast Startup Initialization**. If an instance is launched with missing credentials, weak cryptographic keys, invalid database connection parameters, or insecure defaults, it must terminate startup immediately with a clear, non-sensitive error message rather than entering service and failing unpredictably during user transactions.

---

## 2. Startup Phases & Separation of Concerns

HirrApp enforces strict separation between four distinct initialization phases:

```mermaid
graph TD
    A[Phase 1: Configuration Binding & Validation] --> B[Phase 2: Spring Context Assembly]
    B --> C[Phase 3: Database & Resource Connectivity Probe]
    C --> D[Phase 4: Traffic Readiness Activation]
    
    A -->|Validation Error| E[FATAL: Fast Exit Code 1]
    C -->|Transient DB Failure| F[Keep Process Alive / Mark Readiness DOWN]
```

1. **Phase 1: Configuration Binding & Validation (`SmartInitializingSingleton`):**
   * Validates typed properties (`@ConfigurationProperties`).
   * Validates mandatory environment variables without connecting to external systems.
   * Enforces cryptographic key strength and placeholder rejection.
2. **Phase 2: Spring Context Assembly:**
   * Instantiates beans, registers filters, configures security chains.
3. **Phase 3: Resource Connectivity Probe (Authoritative DB):**
   * Verifies that the authoritative datasource is reachable via bounded probe (`isValid(2)`).
4. **Phase 4: Traffic Readiness Activation:**
   * Marks `/actuator/health/readiness` as `UP`.

---

## 3. Startup Invariants & Rejection Rules

Implemented in `ConfigurationSafetyValidator.java` and verified by automated unit tests:

| Target Property | Environment | Validation Rule | Action on Violation |
| :--- | :--- | :--- | :--- |
| `hyrrapp.jwt.secret` | `prod` | Mandatory; >= 32 bytes (256 bits); cannot match prohibited placeholder | `IllegalStateException` -> Terminate startup |
| `hyrrapp.services.internal-service-key` | `prod` | Mandatory; >= 32 bytes; cannot match prohibited placeholder | `IllegalStateException` -> Terminate startup |
| `spring.datasource.url` | `prod` | Must not contain `:h2:mem:` | `IllegalStateException` -> Terminate startup |
| `spring.datasource.password` | `prod` | Cannot be empty or match template placeholders (`your_...`) | `IllegalStateException` -> Terminate startup |
| `app.redis.host` | `prod` | Must be non-blank if Redis is enabled | `IllegalStateException` -> Terminate startup |

---

## 4. Safe Diagnostic Error Reporting

Startup configuration errors must be actionable for DevOps and SRE teams while strictly protecting secrets from being logged:

* **Compliant Diagnostic:**
  ```text
  CONFIGURATION REJECTED [hyrrapp.jwt.secret]: Production environment cannot use placeholder or insecure credentials.
  ```
* **Compliant Diagnostic:**
  ```text
  CONFIGURATION REJECTED [spring.datasource.url]: In-memory H2 database is prohibited in production.
  ```
* **Prohibited Diagnostic:**
  * Printing the candidate password or key.
  * Printing full connection strings with embedded passwords.
  * Dumping the raw environment map.
