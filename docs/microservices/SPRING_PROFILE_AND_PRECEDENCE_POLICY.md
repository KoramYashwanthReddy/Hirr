# Spring Profile & Configuration Precedence Policy

**Project:** HirrApp Enterprise Microservices Migration  
**Module:** 07 of 50 — Externalized Configuration & Secret Hygiene  
**Scope:** Spring Boot 4.x / 3.x Configuration Order & Profile Hierarchy  

---

## 1. Overview

Spring Boot resolves configuration values through an ordered hierarchy of `PropertySource` loaders. Understanding and strictly adhering to this precedence order is vital to ensuring that environment variables in production override base file defaults without code changes, while preventing test environments from accidentally running against live services.

---

## 2. Spring Profile Hierarchy

The HirrApp ecosystem establishes 5 distinct profile tiers:

```mermaid
graph TD
    A[Default: application.yaml] --> B[Environment Profile]
    B --> C[local: application-dev.yaml]
    B --> D[test: application-test.yaml / in-memory]
    B --> E[staging: application-staging.yaml]
    B --> F[prod: application-prod.yaml]
    
    C --> G[Local Developer Defaults]
    D --> H[In-Memory Isolation / Zero DB Access]
    E --> I[Staging Database / Test Integrations]
    F --> J[Strict Env Var Injection / No Fallback Secrets]
```

### 2.1 Profile Definitions

1. **`default` (`application.yaml`):**
   * Shared operational defaults, connection timeouts, base actuator endpoints, and fallback expressions.
2. **`dev` (`application-dev.yaml`):**
   * Activated when `SPRING_PROFILES_ACTIVE=dev`. Enables detailed logging, developer tools, and relaxed local caching.
3. **`test` (`src/test/resources/application.yaml`):**
   * Activated during automated JUnit test execution. Forces in-memory H2 database, disables live Redis, and uses synthetic cryptographic test keys. Port 5432 is strictly protected and isolated.
4. **`staging` (`application-staging.yaml`):**
   * Pre-production integration testing against dedicated staging infrastructure. Requires `ddl-auto: validate`.
5. **`prod` (`application-prod.yaml`):**
   * Production runtime. Enforces strict zero-fallback externalization for all Category A secrets, `ddl-auto: validate`, and startup safety verification via `ConfigurationSafetyValidator`.

---

## 3. Configuration Property Precedence

In accordance with Spring Boot property resolution rules, when the same property is defined across multiple sources, the source with the **lowest number (highest priority)** wins:

| Precedence Rank | Property Source | Use Case in HirrApp |
| :---: | :--- | :--- |
| **1 (Highest)** | Command Line Arguments (`--server.port=9090`) | Emergency operations / hotfix port remapping |
| **2** | Java System Properties (`-Dspring.datasource.url=...`) | JVM runtime flags / test harness overrides |
| **3** | **OS Environment Variables (`SPRING_DATASOURCE_URL`)** | **Primary mechanism for production container injection** |
| **4** | Profile-specific application properties outside packaged jar | External mounted volume config in Kubernetes |
| **5** | **Profile-specific application properties packaged inside jar (`application-prod.yaml`)** | **Base production settings (e.g. `ddl-auto: validate`)** |
| **6** | Application properties outside packaged jar | External mounted base configuration |
| **7** | **Application properties inside jar (`application.yaml`)** | **Universal platform defaults and timeout thresholds** |
| **8 (Lowest)** | `@PropertySource` annotations on `@Configuration` classes | Legacy bean defaults |

### 3.1 Precedence Verification Test

The precedence hierarchy is programmatically verified in `ExternalizedConfigurationAndSecretHygieneTest$PrecedenceHierarchyTests`:
```java
// StandardEnvironment enforces higher precedence for OS environment variables over application.yaml
assertThat(env.getProperty("hyrrapp.services.internal-service-key"))
        .isEqualTo("env-var-production-vault-key");
```

---

## 4. Multi-Service Configuration Conventions

For all microservices within the `services/` directory:
1. Base configuration is stored in `services/<service>/src/main/resources/application.yaml`.
2. Production profiles are defined in `services/<service>/src/main/resources/application-prod.yaml` activated by `on-profile: prod`.
3. Microservices read service discovery URLs from `hyrrapp.services.endpoints.<service>.baseUrl`.
4. All inter-service calls supply `X-Internal-Service-Key: ${INTERNAL_SERVICE_KEY}`. In production, this key must be injected via environment variable and validated by startup checks.
