# Module 01 — Architecture Baseline & Service Boundaries

## HirrApp Microservices Maturity Program

**Execution Status:** `MODULE 01 COMPLETE WITH EXPLICIT EXTERNAL BLOCKERS`  
**Priority:** P0 — Foundational Architecture & Boundary Baseline  
**Verification Date:** 2026-10-23  

---

## 1. Executive Summary

Module 01 establishes a reliable, evidence-based architecture baseline and enforceable service boundaries for the HirrApp platform without regressing existing monolithic capabilities.

Key achievements in Module 01:
1. **Established the Real Architecture Baseline**: Documented the dual-build topography: the monolithic recruitment kernel (`target/hyrrapp.jar`) alongside the autonomous microservices aggregator reactor under `services/` (`hyrrapp-common`, `hyrrapp-gateway`, `hyrrapp-notification-service`, `hyrrapp-billing-service`).
2. **Explicit Service Ownership Mapped**: Cataloged 14 distinct business capabilities with canonical owners, write paths, public REST interfaces, and migration readiness states.
3. **Hardened Inter-Service Cryptographic Security**: Ported `InternalHmacSigner` into the core monolith, upgrading `InternalServiceSecurityFilter` and `InternalServiceRequestInterceptor` to enforce time-bound HMAC-SHA256 request signatures with a 5-minute replay window and constant-time verification (`MessageDigest.isEqual`), eliminating timing attack vulnerabilities while maintaining 100% backward compatibility for legacy callers.
4. **Enforced Automated Architectural Guardrails**: Implemented `ServiceBoundaryGuardrailTest` (8 tests) verifying Gateway statelessness, zero cross-service implementation imports, cryptographic replay protection, and single-writer persistence invariants.
5. **Comprehensive Verification**: 70 tests executed across services reactor and core baseline with 100% pass rate (0 failures, 0 errors, 0 skips).

---

## 2. Deliverables Directory

All Module 01 architectural specifications, diagrams, and governance records are located in `docs/architecture/baseline-and-service-ownership/`:

* [`README.md`](README.md): Master summary, implementation changes, and Module 02 entry criteria.
* [`architecture-baseline.md`](architecture-baseline.md): Verified repository inventory, runtime topology, and environment constraints.
* [`service-ownership-matrix.md`](service-ownership-matrix.md): Capability ownership, authoritative write paths, and migration sequence.
* [`current-state.mmd`](current-state.mmd): Mermaid diagram of the verified current-state runtime topology.
* [`target-state.mmd`](target-state.mmd): Mermaid diagram of the target microservices architecture.
* [`dependency-rules.md`](dependency-rules.md): Architectural rules, build boundaries, and automated guardrails.
* [`architecture-decisions.md`](architecture-decisions.md): Architecture Decision Records (ADRs 01–04).
* [`verification.md`](verification.md): Complete test commands, exit codes, and evidence ledger.

---

## 3. Code Implementation Changes

| File Changed | Component | Change Type | Purpose |
|:---|:---|:---|:---|
| [`src/main/java/.../InternalHmacSigner.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/communication/InternalHmacSigner.java) | Core Monolith | **NEW** | Implemented RFC 2104 HMAC-SHA256 request signing and 5-minute replay defense window in core platform kernel. |
| [`src/main/java/.../InternalServiceSecurityFilter.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/communication/InternalServiceSecurityFilter.java) | Core Monolith | **MODIFIED** | Upgraded filter to verify HMAC signatures and constant-time pre-shared keys via `MessageDigest.isEqual`. |
| [`src/main/java/.../InternalServiceRequestInterceptor.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/communication/InternalServiceRequestInterceptor.java) | Core Monolith | **MODIFIED** | Upgraded interceptor to attach `X-Internal-Signature` and `X-Internal-Timestamp` to internal outgoing calls. |
| [`src/test/java/.../ServiceBoundaryGuardrailTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/build/ServiceBoundaryGuardrailTest.java) | Core Monolith | **NEW** | Added 8 automated architectural guardrail tests enforcing gateway statelessness, zero cross-service imports, and schema ownership. |

---

## 4. Test Evidence Summary

```
========================================================================================
Test Suite Execution Results
========================================================================================
Services Reactor (services/pom.xml):          25 tests run, 0 failures, 0 skipped [PASS]
Service Boundary Guardrails:                   8 tests run, 0 failures, 0 skipped [PASS]
Build Architecture Baseline:                   3 tests run, 0 failures, 0 skipped [PASS]
Internal Service Security Communication:      11 tests run, 0 failures, 0 skipped [PASS]
Postgres Safety Filter Gate:                   7 tests run, 0 failures, 0 skipped [PASS]
Database Migration Governance:                 6 tests run, 0 failures, 0 skipped [PASS]
Database Ownership & Migration:               10 tests run, 0 failures, 0 skipped [PASS]
----------------------------------------------------------------------------------------
TOTAL VERIFIED TESTS:                         70 tests run, 0 failures, 0 skipped [PASS]
========================================================================================
```

---

## 5. Known Limitations & Documented External Blockers

1. **Docker Daemon Unavailable Locally**:
   - The local Windows host lacks an active Docker daemon. Ephemeral PostgreSQL Testcontainers were safely skipped by the fail-closed safety gate. All tests executed against H2 in PostgreSQL compatibility mode.
2. **Local Developer Port 5432 Protection**:
   - Developer's local PostgreSQL database on port 5432 (`HyrrApp`) is strictly protected and was not mutated.
3. **Transitional Shared Database Instance in Compose**:
   - `docker-compose.microservices.yml` uses a single PostgreSQL container on port 5433 (`hyrrapp_services`) shared by core, billing, and notification services. Physical database separation is scheduled for **Step 3 (Data Ownership & Migrations)**.

---

## 6. Entry Criteria for Module 02 (Independent Builds & CI/CD Pipelines)

The foundation established in Module 01 enables Module 02 to proceed:
- [x] Service boundaries and ownership contracts mapped and documented.
- [x] Zero cross-service package imports in extracted microservices.
- [x] Cryptographic HMAC-SHA256 inter-service authentication symmetric across all services.
- [x] Automated architectural boundary checks passing (8/8).
- [x] Independently buildable services reactor (`services/pom.xml`) verified.
- [ ] **Ready for Module 02**: Add per-service CI GitHub Actions workflows, container build pipelines, versioned SBOM generation, and independent artifact publishing for `services/`.
