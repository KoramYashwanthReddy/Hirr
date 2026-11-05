# HirrApp Unified Search Platform (HUSP) — Module 41 Audit Trail Design
## Audit Logging, Event Taxonomy, Privacy Protection, and Immutability

### 1. Executive Summary

Search platform administration requires complete traceability without compromising system performance or exposing sensitive credentials. Module 41 implements a dedicated, thread-safe, bounded, immutable search governance audit trail in `SearchGovernanceAuditService` and exposes it via `/api/v1/search/admin/governance/audit-log`.

---

### 2. Audit Record Schema

Each administrative operation is recorded as a `SearchGovernanceAuditRecord`:

```java
public class SearchGovernanceAuditRecord {
    private String auditId;         // Unique UUID
    private Instant timestamp;      // High-precision UTC timestamp
    private String actor;          // Authenticated administrator username / email
    private String action;         // Canonical action identifier
    private String targetResource; // Configuration property or index family
    private String previousValue;  // Sanitized previous state representation
    private String newValue;       // Sanitized applied state representation
    private String status;         // SUCCESS, REJECTED, or FAILED
    private String details;        // Diagnostic narrative or rejection reason
    private String correlationId;  // Distributed request trace ID (W3C / X-Correlation-Id)
}
```

---

### 3. Captured Event Taxonomy

| Action Identifier | Triggering Operation | Target Resource | Captured Metadata |
|---|---|---|---|
| `UPDATE_DEFAULT_PAGE_SIZE` | `PUT /policies` | `effectiveDefaultPageSize` | Previous vs. new page size value. |
| `UPDATE_MAX_PAGE_SIZE` | `PUT /policies` | `effectiveMaxPageSize` | Previous vs. new max limit. |
| `UPDATE_DESTRUCTIVE_SAFEGUARD` | `PUT /policies` | `destructiveOperationsPermitted` | Previous boolean vs. applied boolean override. |
| `TOGGLE_GOVERNANCE_FLAG` | `PUT /policies` | `flag:<flagKey>` | Target flag key and applied boolean state. |
| `TRIGGER_INDEX_PROVISIONING` | `POST /indices/provision` | `<family> \| all_families` | Provisioning status (`SUCCESS`, `FAILED`) and message. |
| `RESET_GOVERNANCE_DEFAULTS` | `POST /policies/reset` | `all_policies` | System default restored settings. |
| `UPDATE_GOVERNANCE_POLICIES` | `PUT /policies` (Rejected) | `query-limits` | Validation error reason (e.g. default > max). |

---

### 4. Privacy, PII & Secret Redaction

1. **Zero Secrets in Audit Records**:
   - Cluster connection passwords, tokens, API keys, and private certificates are strictly excluded from audit payloads.
   - Host URIs undergo regex masking (e.g. `http://***:***@localhost:9200`).
2. **Zero Candidate PII**:
   - The governance audit trail tracks administrative actions on configuration and infrastructure; it never logs end-user search queries, candidate resumes, or evaluation notes.
3. **Traceability Without Exposure**:
   - Distributed correlation IDs (`X-Correlation-Id`) link administrative UI actions to server-side logs without requiring redundant payload storage.

---

### 5. Immutability & Retention Guarantees

1. **Tamper Resistance**:
   - The `SearchGovernanceAuditService` provides no `delete`, `update`, or `truncate` methods.
   - The REST API provides only `GET /api/v1/search/admin/governance/audit-log`. There are no HTTP `DELETE` or `PUT` endpoints for audit records.
2. **Bounded In-Memory Buffer**:
   - Audit entries are stored in a high-concurrency `ConcurrentLinkedDeque` capped at `MAX_AUDIT_LOG_ENTRIES = 500`.
   - Older entries are evicted automatically (FIFO) upon buffer saturation to prevent memory exhaustion, while maintaining sufficient operational history for diagnostic audits.

