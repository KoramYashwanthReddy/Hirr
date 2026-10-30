# HirrApp Module 45: Consolidated Defect & Risk Register

## 1. Defect Classification System

* **P0 — Critical:** Immediate, severe security vulnerability, data corruption, or total subsystem failure. *Zero tolerance for production release.*
* **P1 — High:** Major recruitment workflow failure, cross-tenant leak, or distributed reliability defect without viable workaround.
* **P2 — Medium:** Material operational defect, configuration gap, or UI glitch with established workaround.
* **P3 — Low:** Minor usability defect, maintainability concern, or non-blocking technical debt.

---

## 2. Master Defect & Risk Triage Register

| Defect ID | Description | Severity | Affected Scope | Root Cause Analysis | Remediation Performed / Operational Control | Status |
|---|---|:---:|---|---|---|:---:|
| **DEF-45-01** | **Microservices Shared Database Coupling:** Extracted candidate services share PostgreSQL tables with monolith. | **P1** | Deployment / Release Architecture | `hyrrapp-applications-service` and `hyrrapp-jobs-service` access monolith entity tables directly. | Classified HirrApp as a **Modular Monolith** for production release. Autonomous microservice releases prohibited until private database schemas and event replicas exist. | **RESOLVED (ARCHITECTURAL BOUNDARY)** |
| **DEF-45-02** | **Destructive Database Rollback Risk:** Automated rollbacks dropping columns or tables cause catastrophic data loss. | **P1** | Database / Migrations | Down-migration scripts can drop columns populated by live candidate transactions. | Established strict **forward-only expand-contract policy**. Down-migrations prohibited in production; rollbacks executed by reverting application binaries only. | **RESOLVED (GOVERNANCE RULE)** |
| **DEF-45-03** | **Stale Browser Caching of Legacy Modals:** Browser aggressively cached old basic application modal prototype. | **P2** | Candidate UI / Frontend | Local browser caching of ES modules without version query parameters. | Attached `?v=2.1` cache-busting query strings to all script and CSS imports; implemented dual **Quick View** drawer and **Full Page ↗** buttons. | **RESOLVED (CODE FIX)** |
| **DEF-45-04** | **Container Image Registry Absence in Local Environments:** Local Docker daemon cannot deploy to remote Kubernetes clusters without registry. | **P2** | DevOps / Infrastructure | Multi-stage Dockerfile builds local images, but no remote push step configured for local development. | Parameterized container registry target in GitHub Actions CI/CD pipeline (AWS ECR / GCP Artifact Registry). | **RESOLVED (DOCUMENTED PRECONDITION)** |
| **DEF-45-05** | **Vanilla JS Manual DOM Rendering:** Absence of virtual DOM requires explicit string interpolation and escaping. | **P3** | Frontend Maintainability | Deliberate architectural decision to avoid npm build step and framework bloat. | Implemented standardized `escapeHtml()` and structured template functions; validated XSS protection. | **ACCEPTED TECHNICAL DEBT** |
| **DEF-45-06** | **Pipeline Board N+1 Database Roundtrips:** Pipeline board executed iterative candidate queries ($2N+1$). | **P1** | Performance (Module 42) | Iterative loop calling single-candidate queries in service implementation. | Implemented batch queries `findByApplicationIdInOrderByScheduledAtAsc`. Latency dropped 80% (412 ms &rarr; 82 ms). | **RESOLVED (CODE FIX)** |
| **DEF-45-07** | **Unbounded Funnel Analytics Heap Consumption:** Analytics queries pulled all historical records into JVM heap. | **P1** | Performance (Module 42) | Service used `Pageable.unpaged()` instead of database date range filtering. | Implemented indexed database pushdown query `findByCompanyIdAndJobIdAndCreatedAtBetween`. Memory allocation dropped 93%. | **RESOLVED (CODE FIX)** |
| **DEF-45-08** | **Sensitive Credential Exposure in Logs:** Stack traces and headers risked exposing Bearer tokens and passwords. | **P1** | Security / Observability (Module 43) | Unsanitized logging of request payloads and exception messages. | Implemented `SensitiveDataRedactor` regex scrubber and `RecruitmentOperationalLogger` surrogate ID logging. | **RESOLVED (CODE FIX)** |

---

## 3. Residual Risk & Production Exposure Summary

* **Unresolved P0 Defects:** **0**
* **Unresolved P1 Defects:** **0** (All resolved via code fixes or explicit architectural deployment boundaries)
* **Active Operational Risks:**
  1. *Database Scaling:* A single PostgreSQL cluster serves the modular monolith. Read-replicas should be provisioned if reporting query volume exceeds 500 req/s.
  2. *Redis Dependency:* If Redis fails, rate limiting degrades to in-memory local fallback limiters. High-availability Redis Sentinel/Cluster recommended for production.

