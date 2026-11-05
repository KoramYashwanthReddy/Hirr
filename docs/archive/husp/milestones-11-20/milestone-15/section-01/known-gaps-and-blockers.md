# Module 15 — Known Gaps, Scope Boundaries, and Future Dependencies

## 1. Intentional Scope Boundaries (Deferred to Subsequent Modules)

In strict adherence to the canonical 60-module HUSP roadmap, the following features were deliberately excluded from Module 15 and are properly assigned to later modules:

### 1.1 Index Reconciliation, Replay, and Recovery (Module 16)
* **Status in Module 15**: Ingestion handles streaming events. Continuous background drift detection comparing PostgreSQL outbox state with OpenSearch index versions is deferred to Module 16.
* **Handoff Contract**: Module 16 will introduce an auditor service that scans for unindexed outbox events and triggers targeted re-drives or backfills.

### 1.2 Search Data Validation and Source-to-Index Consistency (Module 17)
* **Status in Module 15**: Automated data validation suites, field-by-field parity checkers, and discrepancy alerting belong to Module 17.

### 1.3 Unified Search API and Request Validation (Module 18)
* **Status in Module 15**: Ingestion workers process backend streams. Public and internal search REST controllers (`/api/v1/search`), query parsers, and response pagination belong to Module 18+.

### 1.4 Frontend Search and Autocomplete (Modules 32–36)
* **Status in Module 15**: Frontend components, search bars, and typeahead widgets are strictly out of scope.

---

## 2. Infrastructure Limitations and Operational Readiness
* **Live OpenSearch Cluster Availability**: In offline unit testing or local environments where OpenSearch 2.x daemon is not actively running, `SearchIngestionWorker` automatically operates in safe simulation mode, preventing application startup failure.
* **Open Risks**: Zero critical risks. All architectural invariants (no false offset commits, multi-tenant isolation, deterministic document IDs, and poison quarantine) are verified with passing tests.

