# MODULE 57: DATA MIGRATION SAFETY, CONSISTENCY & RECONCILIATION REPORT

**Document ID:** HIRR-M57-DATA-001  
**Project:** HirrApp Enterprise Recruitment Platform  
**Focus Area:** Schema Decoupling, Dual-Write Prevention & Data Safety  
**Port 5432 Restriction Status:** **STRICTLY ENFORCED & COMPLIANT**  

---

## 1. Current Database Architecture & Entanglements

The operational core of HirrApp utilizes a single monolithic PostgreSQL database schema. An inspection of entities, Flyway migrations, and JPA repositories reveals significant cross-domain coupling:

```
[users] (Identity Domain)
  ├── 1:N ──> [companies] (Company Domain)
  │             ├── 1:N ──> [job_postings] (Job Domain)
  │             │             ├── 1:N ──> [job_applications] (Application Domain)
  │             │             │             ├── 1:N ──> [interviews] (Interview Domain)
  │             │             │             └── 1:N ──> [application_notes]
  ├── 1:1 ──> [candidate_profiles] (Profile Domain)
  │             ├── 1:N ──> [resumes]
  │             └── 1:N ──> [skills]
  └── 1:1 ──> [subscriptions] (Billing Domain)
                └── 1:N ──> [invoices]
```

### Major Architectural Data Risks:
1. **Shared Foreign Keys:** Directly enforced database foreign keys between `job_postings` and `companies`, and `job_applications` and `candidate_profiles`, prevent moving any single table to a separate microservice database without breaking relational integrity.
2. **Dual-Write Vulnerability:** If a candidate microservice writes to its own isolated database while the monolith simultaneously writes to the legacy database, inconsistencies are guaranteed without distributed transactions or strict event sourcing.
3. **Cross-Service Database Joins:** Monolith queries rely on SQL joins across `job_postings`, `company`, and `user_accounts` for recruiter dashboards and search indexing.

---

## 2. Safe Migration Strategy: Expand and Contract

To decouple services safely without downtime or data corruption, HirrApp must implement the **Expand-and-Contract (Parallel Run)** database pattern:

```mermaid
sequenceDiagram
    participant Monolith as Modular Monolith
    participant Outbox as Transactional Outbox
    participant Kafka as Kafka Event Bus
    participant Service as Target Microservice
    participant NewDB as Service-Owned DB

    Note over Monolith, NewDB: Phase 1: Expand (Dual-Sync via Events)
    Monolith->>Outbox: Write Entity + Outbox Event (Atomic Local Tx)
    Outbox->>Kafka: Relay Event (CDC / Outbox Publisher)
    Kafka->>Service: Consume Event
    Service->>NewDB: Upsert into Independent Store

    Note over Monolith, NewDB: Phase 2: Reconciliation & Validation
    Service->>Monolith: Run Checksum Reconciliation (Zero Discrepancies)

    Note over Monolith, NewDB: Phase 3: Contract (Cutover Writes to Service)
    Service->>NewDB: Primary Writes Go to Service DB
    Service->>Kafka: Service Publishes Mutation Event
    Kafka->>Monolith: Monolith Updates Legacy Read-Only Table
```

---

## 3. Mandatory Safeguards & Prohibited Port 5432 Rule

### Rule Enforcement:
In strict compliance with **Phase 6 Mandatory Engineering Safeguards**:
* **PostgreSQL Port 5432 has NOT been accessed, queried, modified, or migrated** during this assessment or test execution.
* All database unit tests use isolated in-memory H2 databases (`jdbc:h2:mem:...`) or mocked repositories.
* Automated runtime checks in `CutoverGovernanceEngine.assertPostgresSafety()` programmatically abort and throw a `SecurityException` if any connection target references port `5432`.

---

## 4. Reconciliation Engine Implementation

Data consistency must be continuously verified using non-PII hashing:
* **Implementation:** `CutoverGovernanceEngine.verifyDataReconciliation(serviceName, sourceMap, targetMap)`.
* **Hash Computation:** SHA-256 over canonical JSON representation of entity business fields (excluding transient database auto-increment IDs).
* **Automated Failure Detection:** If checksum mismatches occur, the engine flags the record ID and records a discrepancy count without exposing candidate or company personal information in log files.

---

## 5. Non-Reversible Operations & Forward-Recovery Plan

Certain real-world actions cannot be undone via database rollback:
* **Payment Processing:** If Stripe charges a credit card, rolling back the database cannot silently delete the bank transaction.
  * *Forward-Recovery:* Issue formal refund API call via Stripe dashboard or credit invoice balance.
* **Email & Push Notifications:** Sent emails cannot be recalled.
  * *Forward-Recovery:* Send clarifying correction notification to impacted recipients if faulty notification was dispatched.
* **External ATS Webhooks:** Webhooks dispatched to third-party ATS platforms (Workday, Greenhouse).
  * *Forward-Recovery:* Dispatch compensating cancellation webhook event.

---

## 6. Data Migration Blockers (Must Be Resolved Prior to Production)

1. [ ] **Cross-Module Relational Tables:** `company_users` and `job_posting_skills` must be refactored to store logical UUIDs rather than database foreign keys.
2. [ ] **Transactional Outbox Deployment:** The outbox publisher (`OutboxEventPublisher`) must be configured with guaranteed at-least-once delivery and deduplication in target microservice consumers.
3. [ ] **Historical Data Backfill Scripts:** Reversible SQL backfill scripts must be created and tested on disposable non-5432 test databases before production execution.
