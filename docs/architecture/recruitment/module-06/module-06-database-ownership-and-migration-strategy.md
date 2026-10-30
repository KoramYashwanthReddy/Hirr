# HirrApp — Module 06 Deliverable 5: Database Ownership & Migration Strategy

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 06 — Recruitment Microservices Architecture & Migration Strategy
- **Deliverable:** Deliverable 5 — Database Ownership & Migration Strategy
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** Principal Database Architect, PostgreSQL Migration Specialist
- **Status:** APPROVED / CANONICAL DATABASE MIGRATION STRATEGY

### Executive Overview
This document specifies the data ownership architecture, schema evolution, and database migration path for transitioning HirrApp from a single shared PostgreSQL schema toward decoupled service data ownership.

**Strict Database Safety Mandate:**
Host **PostgreSQL port 5432** is strictly preserved. No destructive migrations (`DROP TABLE`, `DROP COLUMN`, `TRUNCATE`) or sequence resets are permitted. Database evolution is strictly forward-only and phased:
1. **Phase 1–3:** Logical data ownership within the shared `public` schema in PostgreSQL 16.
2. **Phase 4–5:** Schema-level isolation (`core.*`, `analytics.*`, `offers.*`) within the same PostgreSQL instance.
3. **Phase 6+:** Independent physical database clusters for extracted services where scaling demands it.

---

## 2. Current-State Table-to-Domain Ownership Audit

| PostgreSQL Table | Owning Domain Package | Foreign Key Dependencies (Cross-Domain) | Shared Write Violations Detected |
| :--- | :--- | :--- | :--- |
| `users` | `com.hyrrapp.modules.identity` | Referenced by almost every table | None (Identity owns updates) |
| `companies` | `com.hyrrapp.modules.company` | Referenced by jobs, applications, stages | None |
| `job_postings` | `com.hyrrapp.modules.jobs` | FK to `companies(id)`, `users(id)` | None |
| `job_applications` | `com.hyrrapp.modules.application` | FK to `job_postings(id)`, `companies(id)`, `users(id)` | **VIOLATION:** `HiringManagerController` mutates status directly (AUD-RISK-002) |
| `recruitment_stages` | `com.hyrrapp.modules.application` | FK to `companies(id)`, `job_postings(id)` | None |
| `candidate_evaluations` | `com.hyrrapp.modules.application` | FK to `job_applications(id)`, `users(id)` | Duplicates `interview_evaluations` |
| `interviews` | `com.hyrrapp.modules.interview` | FK to `job_applications(id)`, `users(id)` | Missing direct `company_id` |
| `interview_evaluations` | `com.hyrrapp.modules.interview` | FK to `interviews(id)`, `users(id)` | None |
| `hiring_decisions` | `com.hyrrapp.modules.recruitment` | FK to `job_applications(id)`, `users(id)` | Bypassed by `HiringManagerController` |
| `job_screening_criteria`| `com.hyrrapp.modules.recruitment` | FK to `job_postings(id)`, `companies(id)` | None |
| `job_application_submission_ledger`| `com.hyrrapp.modules.application` | None (Scalar IDs and idempotency key) | None (Clean golden ledger) |
| `outbox_events` | `com.hyrrapp.modules.automation` | None (JSON payload + scalar aggregate ID)| None (Centralized outbox table) |
| `job_offers` *(MISSING)* | `com.hyrrapp.modules.offer` | Target: FK to `job_applications(id)`, `companies(id)` | **CRITICAL GAP:** Table missing entirely |

---

## 3. Phased Database Evolution Architecture

```mermaid
graph TD
    subgraph Current Baseline (Phase 1 - 3): Single Shared Schema
        P_Public[PostgreSQL 16: public Schema - Port 5432]
        T_All[All 31 modules read/write via shared HikariCP pool]
    end

    subgraph Stage B (Phase 4): Schema-Level Logical Isolation
        subgraph PostgreSQL 16 Instance
            S_Core[schema: core - Applications, Jobs, Identity, Interviews]
            S_Analytics[schema: analytics - Read-model rollups, Funnel stats]
            S_Outbox[schema: outbox - outbox_events, dedup_ledger]
        end
    end

    subgraph Stage C (Phase 5 - 6): Independent Service Databases
        DB_Core_Instance[(PostgreSQL 16 - Core Monolith)]
        DB_Offer_Instance[(PostgreSQL 16 - Offers & Contracts DB)]
        DB_Analytics_Replica[(ClickHouse / PG Read Replica)]
    end

    P_Public --> Stage B
    Stage B --> Stage C
```

---

## 4. Cross-Service Data Consistency & Foreign References

When services are extracted, physical database foreign keys (`CONSTRAINT fk_... FOREIGN KEY`) across service boundaries must be replaced with **logical scalar references**:

1. **Foreign Key Replacement:** Instead of `job_applications.job_id REFERENCES job_postings(id)`, the extracted service stores `job_id BIGINT NOT NULL`. Referential integrity is enforced at the application/API layer rather than the database engine.
2. **Preventing Orphaned Records:** When a job posting is archived or closed in the Jobs service, it emits a `JobPostingClosedEvent`. The Application service consumes this event and updates intake policies without deleting historical applications.
3. **Read Projections for Aggregated Views:** Rather than executing cross-database joins between applications and candidate profiles, extracted services maintain read-only denormalized view tables populated asynchronously via domain events.

---

## 5. Forward-Only Migration Directives (`V91_1` Baseline)

All future recruitment schema modifications must begin at `V91_1` in `src/main/resources/db/manual/`:

### Migration Action 1: Create `job_offers` and `job_offer_version_history`
```sql
-- Migration: V91_1__job_offers_and_interview_tenant_enhancements.sql
CREATE TABLE IF NOT EXISTS job_offers (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    version INT NOT NULL DEFAULT 1,
    base_salary NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    signing_bonus NUMERIC(12, 2) DEFAULT 0.00,
    equity_shares INT DEFAULT 0,
    status VARCHAR(50) NOT NULL DEFAULT 'DRAFT',
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    candidate_signed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_offers_application FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_offers_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_job_offers_app ON job_offers(application_id);
CREATE INDEX IF NOT EXISTS idx_job_offers_company ON job_offers(company_id);
CREATE INDEX IF NOT EXISTS idx_job_offers_status ON job_offers(status);
```

### Migration Action 2: Denormalize `company_id` on `interviews`
```sql
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS company_id BIGINT;
CREATE INDEX IF NOT EXISTS idx_interviews_company ON interviews(company_id);
```

---

## 6. Zero-Downtime Data Reconciliation & Rollback Protocol
- **Reconciliation Jobs:** Automated daily verification queries compare active application statuses against offer states and pre-hire clearance to flag and heal any eventual consistency drift.
- **Rollback Safety:** New columns must always be nullable or supply default values. If application code is rolled back, the database schema remains fully backward compatible.

