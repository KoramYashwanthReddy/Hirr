# HirrApp Module 10 — Microservices Extraction & Deployment Gates

**Document Reference:** `docs/architecture/recruitment/module-10/module-10-microservices-extraction-and-deployment-gates.md`  
**Module ID:** Module 10  
**Module Name:** Recruitment Reliability, Integration & Implementation Governance  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Microservices Migration Specialist & DevOps Lead  

---

## 1. Migration Philosophy: Modularity Before Extraction

A foundational principle established in **Module 06 (Recruitment Microservices Architecture & Migration Strategy)** is:
> **"Do not extract services before establishing strict modular boundaries within the monolith."**

Premature extraction of services with tangled database relationships, shared JPA entities, or direct foreign-key joins produces a "distributed monolith" that combines the worst aspects of monoliths and microservices.

HirrApp enforces a strict **7-Stage Migration Sequence (Stages A through G)**. No service may be extracted until its domain encapsulation is 100% verified within the existing Spring Boot codebase.

---

## 2. The Twelve Mandatory Extraction Readiness Gates

A candidate microservice (e.g. `service-notification-worker`, `service-offer-management`, `service-analytics`) must not be detached into an independent deployment unit unless ALL twelve (12) readiness gates are formally satisfied with reproducible evidence:

```
+-----------------------------------------------------------------------------------+
| THE 12 EXTRACTION READINESS GATES                                                 |
|                                                                                   |
| GATE 01: Single Bounded Responsibility (Module 05 domain boundary verified)       |
| GATE 02: Exclusive Authoritative Data Ownership (Zero shared tables)              |
| GATE 03: Zero Cross-Domain JPA Joins (Foreign keys replaced with scalar IDs)      |
| GATE 04: Independently Executable Build (Dedicated Maven pom.xml & Dockerfile)   |
| GATE 05: Externalized Configuration (12-Factor App / ConfigMaps / Secrets)        |
| GATE 06: Zero-Trust Authentication (mTLS + Scoped 5-minute RSA service tokens)    |
| GATE 07: Standard Health & Readiness Probes (/actuator/health/liveness & readiness)|
| GATE 08: Versioned Contracts (OpenAPI 3.1 & CloudEvents 1.0 schemas)             |
| GATE 09: Consumer-Driven Contract Tests (Passing Pact / Spring Cloud Contract)   |
| GATE 10: Documented Blue-Green / Canary Deployment & Rollback Strategy           |
| GATE 11: End-to-End Distributed Tracing (W3C TraceContext & SLF4J MDC correlation)|
| GATE 12: Verified Fault-Tolerance (Resilience4j circuit breakers & fallbacks)    |
+-----------------------------------------------------------------------------------+
```

### Gate Assessment Matrix for Target Services
| Target Microservice | Business Responsibility | Exclusive Database Schema | Zero Direct DB Joins | Independent Build Ready? | Current Extraction Status |
| :--- | :--- | :--- | :---: | :---: | :---: |
| **Notification Worker** | Email/SMS event consumption | None (Stateless worker) | **YES** | **YES (Stage E)** | **FIRST EXTRACTION CANDIDATE** |
| **Analytics Read-Model** | Funnel & SLA reporting | Dedicated Read Replica | **YES** | Stage F | Awaiting Stage E verification |
| **Offer Management** | Compensation & Contracts | Dedicated `offers` schema | Needs DDL V91 | Stage F | Awaiting Module 30 completion |
| **Interview Coordination**| Scheduling & Scorecards | Shared `interviews` table | Requires decoupling | Stage G | Retained in monolith for Phase 2–4 |
| **Application Lifecycle**| Core ATS Pipeline | Shared `job_applications` | Core monolith anchor | Retained | Permanent core anchor |

---

## 3. Independent Build & Runtime Configuration Standards

When a service is cleared for extraction:
1. **Maven Monorepo Multi-Module Hierarchy:**
   ```
   pom.xml (Root parent)
     ├── hyrrapp-common-contracts (Shared POJO DTOs, CloudEvents envelopes - NO JPA)
     ├── hyrrapp-core-monolith (Active monolith application)
     └── service-notification-worker (Extracted Spring Boot microservice)
   ```
2. **Container Standards:**
   - Multi-stage `Dockerfile` based on `eclipse-temurin:21-jre-alpine`.
   - Non-root user execution (`USER appuser`).
   - JVM flags tuned for containers: `-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0`.
3. **Configuration & Secrets:**
   - Zero hardcoded passwords, tokens, or private keys.
   - Credentials injected exclusively via Kubernetes Secrets or HashiCorp Vault.

---

## 4. Deployment Sequencing, Canary Shifts & Safe Rollback

To prevent service outages during distributed microservice deployments:

```
[ Deploy Extracted Service (Version N+1) ]
                  |
                  v
[ Liveness & Readiness Probes Pass (/actuator/health) ]
                  |
                  v
[ Route 5% Canary Traffic via Envoy / API Gateway ]
                  |
   +--------------+--------------+
   |                             |
(Error Rate > 0.1%)       (Error Rate < 0.1% for 15 mins)
   |                             |
   v                             v
[ Instant Canary Rollback ] [ Shift 100% Traffic to Version N+1 ]
                             [ Decommission Version N Pods ]
```

### Rollback Limitations & Data Compatibility
- **Database Backward Compatibility:** In accordance with the Expand-and-Contract migration pattern, a newly deployed service must NEVER drop or alter existing columns in a way that breaks running older service instances.
- If a rollback is triggered, the previous container version must be capable of running against the current database schema without runtime crashes.

---

**Next Artifact:** `module-10-quality-gates-and-verification-governance.md`

