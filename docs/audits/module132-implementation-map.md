# HirrApp Module 132 — Architectural Implementation & Traceability Map
## Service-Level Objectives, Error Budgets & Intelligent Incident Alerting

---

### 1. Executive Summary & Repository Reality
- **System:** HirrApp Ultimate Enterprise Support Platform
- **Phase:** Phase 28 — *Site Reliability Engineering, Observability & Error Budget Governance*
- **Module:** 132 of 135 — *Service-Level Objectives, Error Budgets & Intelligent Incident Alerting*
- **Platform Architecture:** Modular Monolith / Java 21 LTS / Spring Boot 3.x / PostgreSQL 16
- **Hosting Environment Reality:**
  - Standalone Spring Boot 3.x backend bound to port 8080 (`hyrrapp-monolith`).
  - PostgreSQL 16 relational database with HikariCP connection pool (max 20 connections).
  - No external monitoring SaaS (Prometheus, Grafana, Datadog, New Relic, PagerDuty) assumed or required.
  - Internal SRE abstractions: empirical SLI measurement, algorithmic error budget calculation, multi-window burn rate evaluation, and SHA-256 alert deduplication.
  - Strict distinction: **PROVISIONAL** (proposed targets) vs **APPROVED** (formal organizational commitments).

---

### 2. Critical Business Workflows & SLI Traceability Matrix

| Workflow ID | Business Scope | Measurement Type | Target SLI Threshold | Numerator / Denominator | Outcome Classification | Invariants |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `AUTH_LOGIN` | User login, JWT token issuance | `AVAILABILITY` | ≥ 99.95% | Valid logins (200) / Eligible login requests | 401 invalid password = client error; 500 DB crash = service failure | `INV-SLO-01`, `INV-SLO-03` |
| `AUTH_LATENCY` | Login response latency | `LATENCY_P95` | p95 ≤ 350ms | Requests ≤ 350ms / Total login requests | Samples categorized into duration buckets | `INV-SLO-01`, `INV-SLO-04` |
| `JOB_SEARCH` | Candidate job query & filters | `AVAILABILITY` | ≥ 99.90% | Successful searches (200) / Search requests | 400 bad query = client error; 503 timeout = failure | `INV-SLO-01`, `INV-SLO-03` |
| `CANDIDATE_APPLY`| Application submit pipeline | `CORRECTNESS` | ≥ 99.90% | Successfully created apps / App attempts | 422 duplicate = client error; 500 txn abort = failure | `INV-SLO-01`, `INV-SLO-03` |
| `RESUME_VAULT` | PDF resume upload & store | `AVAILABILITY` | ≥ 99.50% | Saved documents / Upload attempts | 413 file too large = client error; 500 disk full = failure | `INV-SLO-01`, `INV-SLO-03` |
| `PAYMENT_RECON` | Checkout & dual-entry ledger | `CORRECTNESS` | ≥ 99.95% | Reconciled payments / Checkout intents | Razorpay 400 = client error; ledger mismatch = critical failure | `INV-SLO-01`, `INV-SLO-03` |
| `TICKET_LIFECYCLE`| Support ticket creation | `AVAILABILITY` | ≥ 99.90% | Created tickets / Ticket requests | Ticket intake API success ratio | `INV-SLO-01`, `INV-SLO-03` |
| `BACKGROUND_OUTBOX`| Module 129 outbox event processing | `FRESHNESS_BACKLOG` | ≥ 99.95% | Processed events / Published events | Backlog age > 60s & dead letters count as failures | `INV-SLO-01`, `INV-SLO-04` |

---

### 3. Error Budget Arithmetic & Multi-Window Burn Rates

#### Error Budget Formulas
1. $\text{Error Budget \%} = 100\% - \text{SLO Target \%}$
2. $\text{Allowed Bad Events} = \text{Eligible Events} \times \left(\frac{\text{Error Budget \%}}{100}\right)$
3. $\text{Budget Consumption \%} = \left(\frac{\text{Observed Bad Events}}{\text{Allowed Bad Events}}\right) \times 100$
4. $\text{Remaining Budget \%} = 100\% - \text{Budget Consumption \%}$

#### Multi-Window Burn-Rate Strategy (Google SRE Standard)
- **Fast Burn (1-Hour Window):**
  - Burn rate: **$14.4\times$** standard consumption rate.
  - Consumes **$2.0\%$** of the 30-day budget in 1 hour.
  - Generates: `CRITICAL` severity operational alert.
- **Slow Burn (6-Hour Window):**
  - Burn rate: **$6.0\times$** standard consumption rate.
  - Consumes **$5.0\%$** of the 30-day budget in 6 hours.
  - Generates: `HIGH` severity operational alert.
- **Sustained Burn (3-Day Window):**
  - Burn rate: **$1.0\times$** standard consumption rate.
  - Consumes **$10.0\%$** of budget in 3 days.
  - Generates: `WARNING` severity operational alert.

#### Reliability States
- `HEALTHY`: Budget Consumed < 70%.
- `AT_RISK`: Budget Consumed between 70% and 99.9%.
- `BUDGET_EXHAUSTED`: Budget Consumed ≥ 100%.
- `INSUFFICIENT_DATA`: Total eligible sample count < minimum threshold (e.g., < 100 events in evaluation window).
- `EVALUATION_FAILED`: Data pipeline or query error during computation.
- `DISABLED`: SLO monitoring paused or deactivated.

---

### 4. Alert Lifecycle & Noise Reduction Architecture

```mermaid
stateDiagram-v2
    [*] --> FIRING : Burn rate or error threshold exceeded
    FIRING --> FIRING : Duplicate trigger within cooldown (SUPPRESSED)
    FIRING --> ACKNOWLEDGED : SRE acknowledges alert with note
    FIRING --> RESOLVED : SLI metric recovers to healthy (Auto-Recovery)
    ACKNOWLEDGED --> RESOLVED : Operator resolves issue or SLI recovers
    RESOLVED --> [*] : Alert archived in historical ledger
```

1. **Fingerprint Deduplication (`INV-SLO-05`):**
   - Fingerprint calculated as: $\text{SHA-256}(\text{ruleId} + \text{":""} + \text{sloId} + \text{":""} + \text{componentName})$.
   - If an active alert with the identical fingerprint exists within `cooldownMinutes` (default 30 min), duplicate alerts are suppressed and existing occurrence counters incremented.
2. **Auto-Recovery Transition (`INV-SLO-06`):**
   - When consecutive evaluations observe error rate below threshold, `FIRING` alerts are automatically marked `RESOLVED` with recovery timestamp.
3. **Low-Cardinality Telemetry (`INV-SLO-07`):**
   - Labels restricted to bounded constants: `workflow`, `component`, `status_class` (`2xx`, `4xx`, `5xx`), `method` (`GET`, `POST`). Zero PII or dynamic database IDs.

---

### 5. Auditor Zero-Mutation Guard & Ledger (`INV-SLO-08`)

- `ROLE_SUPPORT_AUDITOR` and `ROLE_SUPPORT_QUALITY_AUDITOR` have strictly read-only inspection access.
- Any attempt by audit roles to propose SLOs, approve targets, update alert rules, acknowledge alerts, or resolve alerts throws `SecurityException`.
- Every configuration mutation and alert transition produces a cryptographic SHA-256 entry in `app_slo_audit_ledger`.

