# HirrApp Unified Search Platform (HUSP) — Module 44
## Known Gaps, Operational Limitations, and Future Roadmap Alignments

### 1. Scope Boundary Enforcement
In strict compliance with the HUSP 60-module roadmap:
* Only **Module 44 (Search Security, Privacy, and Data Deletion)** was implemented in this phase.
* **Module 45 (Search Observability and Operational Monitoring)** and all subsequent modules (Modules 46–60) were deliberately **untouched**.
* No external microservices were introduced. Source-of-truth business operations remain exclusively within PostgreSQL and existing services (`jobs-service`, `profile-service`, `company-service`, `core-backend`).
* No artificial intelligence (AI) features were introduced.

---

### 2. Operational Considerations and Known Non-Blocking Limitations

#### 2.1 Tombstone Pruning Cadence
* **Current State**: `SearchDataDeletionService.pruneExpiredTombstones()` is executed on-demand via the admin endpoint `POST /api/v1/search/admin/privacy/tombstones/prune` or programmatic calls.
* **Future Evolution**: A recurring Spring `@Scheduled` background task or Kubernetes cron job can trigger daily pruning of tombstones older than 90 days.

#### 2.2 Distributed OpenSearch Delete-by-Query for Tenant Purge
* **Current State**: Tenant purge (`purgeTenantData`) deletes tenant entities by iterating known tenant projection IDs and issuing document deletes to OpenSearch, followed by database cascade.
* **Scale Consideration**: For tenants with more than 100,000 documents, a bulk OpenSearch `DeleteByQueryRequest` with `companyId` filter can be executed asynchronously to optimize cluster throughput.

#### 2.3 Cross-Service Kafka Topic Consumption for User Deletion
* **Current State**: `SearchIndexingServiceImpl` processes `UserDeletedEvent` and `AccountDeletedEvent` if delivered through `search_inbox_events` or Kafka topics.
* **Integration Consideration**: The authoritative `auth-service` / `user-service` must publish `UserDeletedEvent` to Kafka or invoke `/internal/v1/search/privacy/purge/user/{userId}` upon account deletion to guarantee end-to-end event triggering.

---

### 3. Readiness for Module 45
All prerequisites, data models, deletion services, privacy sanitizers, and integration test suites for Module 44 are 100% verified and operating cleanly. The codebase is fully prepared for **Module 45 — Search Observability and Operational Monitoring**.

