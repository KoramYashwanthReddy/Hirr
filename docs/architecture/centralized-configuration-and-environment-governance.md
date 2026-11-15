# HirrApp Enterprise Support System — Centralized Configuration Management & Environment-Specific Configuration

## 1. Executive Summary
- **Module:** Module 7 of 120
- **Phase:** Phase 2 — Microservices Foundation & Infrastructure
- **Exact Module Name:** Centralized Configuration Management & Environment-Specific Configuration
- **Centralization Strategy:** Version-Controlled Git-Governed Externalization (`REPOSITORY_GIT_GOVERNED_EXTERNALIZATION`).
- **Baseline Architecture:** Modular Monolith (`MODULAR_MONOLITH`) transitioning to selective independent microservices.
- **Technology Stack:** Java 21, Spring Boot 4.1.1, Spring Security JWT, PostgreSQL, Redis, Vanilla JS / HTML5 / CSS3.

This architecture specification formalizes the configuration management strategy, environment separation rules, deterministic resolution precedence, secret-handling boundaries, and automated configuration integrity validation for the HirrApp Enterprise Support System. In accordance with ADR-0001 (Modular Monolith Deployment Baseline), centralized governance is achieved through version-controlled configuration profiles, container environment overrides, and platform secret injection, avoiding premature introduction of a dedicated configuration server.

---

## 2. Centralization Strategy & Architectural Decision

### 2.1 Evaluated Alternatives
1. **Dedicated Configuration Server (e.g. Spring Cloud Config Server / Consul / ZooKeeper) [DEFERRED]:**
   - *Pros:* Central dynamic property refresh across distributed nodes via Spring Cloud Bus / Webhooks.
   - *Cons:* Introduces an extra infrastructure dependency, network latency on startup, single point of failure (SPOF), and high operational clustering overhead.
   - *Verdict:* Inappropriate for Phase 2. Core support services reside in a modular monolith container (`hyrrapp.jar`). A dedicated config server would violate rule 4 ("Do not create unnecessary infrastructure").
2. **Git-Governed Profile Hierarchy + Platform Secret Injection [APPROVED BASELINE]:**
   - *Pros:* Fully version-controlled, auditable in Git, hermetic local and CI testing, zero runtime network overhead on startup, zero SPOF.
   - *Cons:* Requires service restart to reload startup-time properties.
   - *Verdict:* Perfectly aligns with the modular monolith architecture while fully supporting future containerized services.

---

## 3. Configuration Resolution Precedence

Configuration resolution strictly follows Spring Boot's deterministic hierarchy:

```
[Highest Precedence]
       ▲
       │  1. Command Line Arguments (--key=value)
       │  2. Spring Cloud / Container JSON (SPRING_APPLICATION_JSON)
       │  3. OS / Container System Environment Variables (e.g. DB_PASSWORD, JWT_SECRET)
       │  4. Java System Properties (-Dkey=value)
       │  5. Profile-Specific YAML (application-{profile}.yaml)
       │  6. Master Default Application YAML (application.yaml)
       │  7. Dotenv (.env) Fallback (Local development only; strictly disabled in prod/test)
       ▼
[Lowest Precedence]
```

### Safety Guarantees:
- `DotenvEnvironmentPostProcessor` explicitly checks the active profile and environment variables. If `prod`, `production`, or `test` is active, `.env` file loading is completely bypassed.
- Production environments must strictly rely on OS/container environment variables or secret managers (e.g. AWS Secrets Manager, HashiCorp Vault, Kubernetes Secrets).

---

## 4. Configuration Classification & Inventory

Configuration properties are partitioned into eight distinct architectural categories:

| Category | Description | Examples | Data Classification |
| :--- | :--- | :--- | :--- |
| **APPLICATION** | Feature behavior, runtime limits, and switches | `hyrrapp.support.ai.copilot-enabled`, `hyrrapp.support.ai.confidence-threshold` | `INTERNAL` |
| **INFRASTRUCTURE** | Database, Redis, and network endpoints | `spring.datasource.url`, `app.redis.host`, `app.redis.port` | `INTERNAL` |
| **SECURITY** | JWT validation, trusted origins, CORS | `hyrrapp.jwt.secret`, `hyrrapp.security.cors.allowed-origins` | `CONFIDENTIAL` / `RESTRICTED_SECRET` |
| **INTEGRATION** | Payment gateways, calendar, third-party APIs | `hyrrapp.payment.razorpay.key-id`, `hyrrapp.payment.razorpay.key-secret` | `INTERNAL` / `RESTRICTED_SECRET` |
| **OPERATIONAL** | Thread pools, connection pools, logging, health probes | `spring.datasource.hikari.maximum-pool-size`, `spring.jpa.hibernate.ddl-auto` | `INTERNAL` |
| **BUSINESS** | Approved business policy limits | `hyrrapp.support.tickets.default-sla-hours`, `hyrrapp.support.refunds.dual-control-threshold` | `INTERNAL` |
| **SECRET** | Passwords, private keys, signing tokens | `spring.datasource.password`, `hyrrapp.services.internal-service-key` | `RESTRICTED_SECRET` |
| **TEST** | In-memory and mock settings for hermetic testing | `spring.cache.type=none`, `app.redis.enabled=false` | `INTERNAL` |

---

## 5. Secret Governance & Masking Policy

1. **Zero Raw Secret Exposure:**
   - Secret property values are NEVER stored in git-committed YAML files.
   - REST metadata APIs (`/api/v1/support/config/*`) return masked strings (`***MASKED_SECRET***` or `************************`).
   - The frontend Configuration Governance Center displays secret metadata, classification, owning service, and injection source without displaying credentials.
2. **Mandatory Production Values:**
   - In `application-prod.yaml`, sensitive properties (`JWT_SECRET`, `SPRING_DATASOURCE_PASSWORD`, `RAZORPAY_KEY_SECRET`, `HYRRAPP_INTERNAL_SERVICE_KEY`) lack fallbacks and fail startup if unbound.
3. **Audit & Rotation:**
   - Critical secrets are flagged with a 90-day rotation schedule (`90_DAYS_KMS_ROTATION`).
   - Trust & Safety investigation keys (`hyrrapp.support.trust-safety.encryption-key-alias`) are isolated with dedicated aliases per ADR-0005.

---

## 6. Environment Separation

| Dimension | Local Development (`dev`) | Automated Testing (`test`) | Staging (`staging`) | Production (`prod`) |
| :--- | :--- | :--- | :--- | :--- |
| **Database** | Local PostgreSQL (`localhost:5432`) | In-memory H2 / Testcontainers | External Aurora / Cloud SQL | External Multi-AZ PostgreSQL |
| **DDL Mode** | `validate` | `validate` | `validate` | `validate` |
| **Redis** | In-memory fallback (`enabled: false`) | In-memory fallback (`enabled: false`) | Cluster (`enabled: true`) | Multi-AZ Cluster (`enabled: true`) |
| **Secret Source** | Local `.env` (gitignored) | Static mock test credentials | Kubernetes Secrets | AWS Secrets Manager / Vault |
| **CORS Origins** | `http://localhost:3000, 8080` | `http://localhost:8080` | `https://staging.hyrrapp.com` | `https://hyrrapp.com, app.hyrrapp.com` |
| **Log Level** | `DEBUG` (`com.hyrrapp`) | `WARN` / `INFO` | `INFO` | `INFO` |

---

## 7. Frontend Dashboard: Configuration Governance Center

The **HirrApp Configuration Governance Center** is deployed under [frontend/app/admin/configuration-governance/](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/admin/configuration-governance/):
- **Overview KPIs:** Real-time metrics for total cataloged properties (15), required properties (11), secret properties (4), active environments (4), and centralization strategy.
- **Configuration Inventory:** Searchable and filterable table (by Category, Environment, Secret status) with a slide-in property detail drawer.
- **Environment Comparison Matrix:** Side-by-side view of property values across `dev`, `test`, `staging`, and `prod` with automated masking for secrets.
- **Secret Governance Panel:** Metadata view tracking secret properties, classification, owning service, injection source, and compliance status.
- **Precedence & Strategy Guide:** Visual reference for configuration resolution priority.
- **Validation Panel:** Live verification report asserting 0 unsafe production defaults, 0 missing mandatory properties, and 0 duplicate ownership conflicts.

