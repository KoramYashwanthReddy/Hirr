# HirrApp Module 10 — Master Risk & Dependency Register

**Document Reference:** `docs/architecture/recruitment/module-10/module-10-master-risk-and-dependency-register.md`  
**Module ID:** Module 10  
**Module Name:** Recruitment Reliability, Integration & Implementation Governance  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Technical Program Manager & Enterprise Risk Lead  

---

## 1. Risk Governance & Consolidation Summary

This master register consolidates all verified technical, architectural, and operational risks identified across **Modules 01 through 09**. 

Every risk is prioritized by severity, assigned an explicit operational owner, and mapped to its target downstream implementation and verification modules.

---

## 2. Master Risk & Dependency Matrix

| Risk ID | Risk Name & Description | Severity | Likelihood | Affected Module | Architectural Mitigation Strategy | Responsible Owner | Verification Module | Status |
| :--- | :--- | :---: | :---: | :--- | :--- | :--- | :---: | :---: |
| **RSK-10-01** | **UserPrincipal Authority Flattening:** Roles from all active companies are flattened into a single set, allowing cross-tenant privilege escalation. | **CRITICAL** | High | Module 10, 11 | Scope authorities to `(companyId, role)` tuples; enforce active tenant context validation. | Security Lead | Module 37 | **ACTIVE MITIGATION** |
| **RSK-10-02** | **Incomplete Tenant Filter Whitelist:** `isStrictTenantScopedPath` in `TenantContextFilter` omits recruitment endpoints. | **CRITICAL** | High | Module 10, 11 | Expand filter whitelist to encompass all recruitment API routes; reject un-scoped requests with HTTP 403. | Security Lead | Module 37 | **ACTIVE MITIGATION** |
| **RSK-10-03** | **Direct Database Status Setter Bypass:** `HiringManagerController` calls `application.setStatus()` directly. | **HIGH** | High | Module 17, 27 | Route all status mutations through `ApplicationStateEngineService` and publish outbox events. | Application Lead | Module 37 | **SCHEDULED M17** |
| **RSK-10-04** | **Missing `job_offers` Table & Relational Model:** Offer management endpoints lack backend table in PostgreSQL. | **HIGH** | High | Module 11, 30 | Apply forward migration `V91_1` creating `job_offers`, `offer_terms`, and `offer_negotiations`. | Database Architect | Module 37 | **SCHEDULED M11** |
| **RSK-10-05** | **Frontend Silent Failure Mocking:** `screening.api.js` and `offers.api.js` catch errors and return fake hardcoded data. | **HIGH** | High | Module 15, 16, 30 | Refactor frontend API clients to eliminate static mock fallbacks and propagate errors to UI toasts. | Frontend Architect | Module 44 | **SCHEDULED M15** |
| **RSK-10-06** | **Concurrent Stage Move Lost Updates:** Two recruiters moving the same candidate card simultaneously. | **HIGH** | Medium | Module 15 | Enforce mandatory `expectedVersion` check; return HTTP 409 Conflict with conflict details. | Application Lead | Module 38 | **SCHEDULED M15** |
| **RSK-10-07** | **External Calendar API Rate Limits & Timeouts:** Google Meet / Microsoft Teams API outages hanging scheduler threads. | **HIGH** | Medium | Module 20, 21 | Asynchronous outbox worker synchronization; Resilience4j circuit breaker with 3s timeout. | Integration Lead | Module 38 | **SCHEDULED M20** |
| **RSK-10-08** | **Transactional Outbox Backlog Saturation:** Sudden burst of applications saturating outbox poller thread. | **MEDIUM** | Low | Module 42 | Partition `outbox_events` by month; use `SKIP LOCKED` batch queries; auto-purge completed events. | SRE / Database Lead | Module 38 | **SCHEDULED M42** |
| **RSK-10-09** | **Redis Cluster Outage Impact:** Loss of token blacklist or distributed locks during Redis failover. | **MEDIUM** | Medium | Module 10, 41 | Fail-closed for security tokens/locks; fail-open for entity read caches. | Infrastructure Lead | Module 38 | **SCHEDULED M41** |
| **RSK-10-10** | **Duplicate Event Processing in Consumers:** Network retry delivering `OfferAccepted` event multiple times. | **HIGH** | Medium | Module 43 | Mandatory `consumer_inbox` table with unique constraint `(event_id, consumer_name)`. | Distributed Lead | Module 43 | **SCHEDULED M43** |
| **RSK-10-11** | **Out-of-Order Event Sequencing:** Stage move event arriving before application submitted event. | **MEDIUM** | Medium | Module 43 | Kafka partition keying by `applicationId`; consumer version gating with 15-second Redis buffer. | Distributed Lead | Module 43 | **SCHEDULED M43** |
| **RSK-10-12** | **Candidate Privacy & Blind Review Violation:** Candidate demographic PII exposed to interviewers before scoring. | **HIGH** | High | Module 26 | Dynamic Jackson serializer PII masking; peer scorecard hiding until submission. | Security Lead | Module 40 | **SCHEDULED M26** |
| **RSK-10-13** | **Recruitment Entitlement Paywall Bypass:** Frontend hiding buttons without backend server-side entitlement check. | **HIGH** | Medium | Module 41 | Enforce `@RequireEntitlement` at controller method boundaries. | Billing Lead | Module 41 | **SCHEDULED M41** |
| **RSK-10-14** | **Unresolved Legal Data Retention Windows:** Exact statutory retention period for rejected applications awaiting sign-off. | **MEDIUM** | Low | Module 40 | Retain proposed default of 2 years (EEOC defense); submit for formal Legal Counsel sign-off. | Legal / TPM | Module 40 | **PENDING LEGAL** |
| **RSK-10-15** | **PostgreSQL Connection Pool Exhaustion:** Large analytics queries exhausting HikariCP connection pool. | **MEDIUM** | Medium | Module 37 | Size HikariCP pool appropriately; route analytics to dedicated read-replica. | Database Architect | Module 37 | **SCHEDULED M37** |

---

**Next Artifact:** `module-10-implementation-handoff-standard.md`

