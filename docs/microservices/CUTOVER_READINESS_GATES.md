# Microservices Cutover Readiness Gates
## Mandatory Production Promotion Criteria, Quantitative Thresholds, and Sign-Off Gates

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** CUTOVER-GATES-04  
**Module:** 04 of 50 — Migration Control Plane & Rollback Strategy  
**Phase:** Phase A — Architecture, Planning & Migration Safety  
**Status:** Architecture Approved  

---

## 1. Purpose & Non-Negotiable Gate Policy

> **The Cutover Invariant:**
> No extracted microservice may receive production user traffic (even canary 1%) unless ALL seven mandatory cutover gates (Gates A through G) have been evaluated, evidenced, and formally signed off.

---

## 2. The Seven Mandatory Cutover Readiness Gates

### Gate A: Architecture & Contract Integrity
* **Objective:** Ensure service boundaries and communication contracts adhere to single-writer invariants.
* **Mandatory Criteria:**
  - [ ] Domain boundaries, aggregates, and single-writer authority documented in [DOMAIN_OWNERSHIP_MATRIX.md](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/microservices/DOMAIN_OWNERSHIP_MATRIX.md).
  - [ ] All public endpoints documented in [API_CONTRACT_REGISTRY.md](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/contracts/API_CONTRACT_REGISTRY.md).
  - [ ] All inter-service calls use versioned `/internal/v1/*` contracts or Kafka events.
  - [ ] Zero circular synchronous dependencies across service boundaries.
  - [ ] Dynamic Job Form Engine boundary satisfies schema immutability and answer snapshot invariants.
* **Sign-off Authority:** Principal Software Architect

---

### Gate B: Build, Tests & Contract Verification
* **Objective:** Ensure technical correctness, high coverage, and contract conformance.
* **Mandatory Criteria:**
  - [ ] Clean build via Maven (`mvn clean compile`) with zero compiler warnings.
  - [ ] Unit test branch coverage $\ge 80\%$ with 100% test pass rate.
  - [ ] Consumer-Driven Contract Tests (WireMock / Spring Cloud Contract) pass 100%.
  - [ ] Regression suite covering monolith existing workflows passes without deviation.
  - [ ] CycloneDX Software Bill of Materials (SBOM) generated with zero Critical/High CVEs.
* **Sign-off Authority:** QA Automation Lead

---

### Gate C: Security & Zero-Trust Verification
* **Objective:** Ensure isolation, authorization, and credential hygiene.
* **Mandatory Criteria:**
  - [ ] Asymmetric JWT signature verification (RS256) enforced at gateway.
  - [ ] Gateway sanitizes incoming headers, stripping client-supplied `X-Auth-*` and `X-Internal-*`.
  - [ ] Gateway injects verified `X-Auth-User-Id`, `X-Auth-User-Role`, and `X-Auth-Company-Id`.
  - [ ] Internal `/internal/v1/*` endpoints mandate `X-Internal-Service-Key` verification.
  - [ ] Zero database credentials, JWT private keys, or third-party API tokens committed to Git.
  - [ ] Log sanitization active: zero passwords, tokens, or PII exposed in server logs.
* **Sign-off Authority:** Application Security Officer

---

### Gate D: Data Ownership & Reconciliation Verification
* **Objective:** Ensure single-writer integrity and zero data loss.
* **Mandatory Criteria:**
  - [ ] Service connects exclusively to its isolated database schema (port 5433); zero access to port 5432.
  - [ ] Data backfill from monolith to microservice schema executed and verified in staging.
  - [ ] Multi-point reconciliation pass rate = 100%:
    $$\text{Mismatch Ratio} = \frac{|\text{Rows}_{\text{Monolith}} - \text{Rows}_{\text{Microservice}}|}{\text{Rows}_{\text{Monolith}}} == 0.0000$$
  - [ ] Stable primary key mapping preserved; zero duplicate records created.
  - [ ] Transactional Outbox active: business write + outbox event commit in single ACID transaction.
* **Sign-off Authority:** Database Architect

---

### Gate E: Reliability, Latency & Resilience
* **Objective:** Ensure fault tolerance and performance under production load.
* **Mandatory Criteria:**
  - [ ] Resilience4j Circuit Breakers configured on all Feign clients (50% trip threshold, 10s wait).
  - [ ] Synchronous remote call timeouts strictly capped at $\le 1000\text{ms}$.
  - [ ] P99 latency under simulated peak load $\le 800\text{ms}$ for read queries, $\le 1200\text{ms}$ for writes.
  - [ ] Kafka consumer idempotency verified: duplicate events cause zero double writes.
  - [ ] Dead-Letter Topic (`*.DLT`) and retry policies configured for poisoned messages.
* **Sign-off Authority:** Site Reliability Engineer (SRE Lead)

---

### Gate F: Operational Telemetry & Rollback Readiness
* **Objective:** Ensure observability, alerting, and rapid rollback execution.
* **Mandatory Criteria:**
  - [ ] Spring Boot Actuator liveness and readiness probes active (`/actuator/health/*`).
  - [ ] Prometheus metrics exported: HTTP request rates, 4xx/5xx error rates, JVM memory/threads.
  - [ ] W3C distributed tracing context (`traceparent`, `X-Correlation-Id`) propagated end-to-end.
  - [ ] Rollback Runbook ([ROLLBACK_AND_RECOVERY_RUNBOOK.md](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/microservices/ROLLBACK_AND_RECOVERY_RUNBOOK.md)) validated in staging; traffic reversion tested in $< 60$ seconds.
  - [ ] Designated primary and secondary on-call engineers assigned for cutover window.
* **Sign-off Authority:** Production Operations Lead

---

### Gate G: Business Domain Functional Verification
* **Objective:** Verify end-to-end business workflows in an isolated pre-production staging environment.
* **Mandatory Criteria by Domain:**
  - **Identity:** User registration, password authentication, JWT refresh, and MFA flow pass.
  - **Job & Dynamic Form:** Recruiter creates job, configures screening questions, publishes form schema, and candidate applies.
  - **Application:** Candidate dynamic answers validated, resume bound, application status transitions recorded.
  - **Interview:** Interview round scheduled, calendar invite dispatched, interviewer feedback recorded.
  - **Billing:** Quota checks enforce active job limits; webhook processing creates subscription records.
* **Sign-off Authority:** Business Product Owner & Engineering Lead
