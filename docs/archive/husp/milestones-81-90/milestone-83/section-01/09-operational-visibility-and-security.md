# HUSP Module 83: Search Index Freshness and Data Quality Monitoring

## Document 09 — Operational Visibility, SuperAdmin Governance & Security

---

### 1. Operational Visibility in SuperAdmin Search Governance

Module 83 integrates into the centralized SuperAdmin Search Governance console at `frontend/app/superadmin/search-governance/`:

```mermaid
flowchart TD
    subgraph UI [SuperAdmin Search Governance Interface]
        TabFreshness[Tab: Index Freshness & Data Quality]
        KpiRow[Overview Metrics Grid: Status, P95 Delay, Parity, Inconsistencies, DLQ]
        VerifyControls[Verification Runner: Category, Mode, Spot Check Input]
        FindingsGrid[Quality Findings Table: Type Filter, Severity, Timestamps, Reconcile Button]
        DLQGrid[Sync Failures & Ingestion Exceptions Table: Retry Buttons]
        AuditGrid[Verification Job History Table: Duration, Records Checked, Repaired]
    end

    TabFreshness --> KpiRow
    TabFreshness --> VerifyControls
    TabFreshness --> FindingsGrid
    TabFreshness --> DLQGrid
    TabFreshness --> AuditGrid

    VerifyControls -->|POST /verify| API[Freshness Controller API]
    FindingsGrid -->|POST /reconcile| API
    DLQGrid -->|POST /reconcile| API
    KpiRow -->|GET /overview| API
```

---

### 2. Frontend Security & Defensive Design

1. **Defensive HTML Escaping**:
   * All dynamic attributes, finding IDs, category names, document IDs, error messages, and diff values are passed through `escapeHtml()` before insertion into the DOM, eliminating Cross-Site Scripting (XSS) risks.
2. **Role Verification & Access Guardrails**:
   * UI components verify `SUPER_ADMIN` or `ADMIN` roles in local session tokens; unauthorized roles receive explicit access-denied banners and are prevented from executing reconciliation.
3. **Audit Reason Requirement**:
   * Admin actions require an explicit reason field, logging who repaired which document and why into the immutable governance audit log.

---

### 3. REST API Contract & Security Configuration

| Endpoint | HTTP Method | Allowed Roles | Description |
| :--- | :--- | :--- | :--- |
| `/api/v1/search/governance/freshness/overview` | `GET` | `SUPER_ADMIN`, `ADMIN`, `COMPANY_ADMIN`, `RECRUITER` | Retrieves overall index health, P95 delay, parity rate, and aggregate inconsistency counts. |
| `/api/v1/search/governance/freshness/compare/{category}/{docId}` | `GET` | `SUPER_ADMIN`, `ADMIN`, `COMPANY_ADMIN`, `RECRUITER` | Compares single authoritative record with indexed document. |
| `/api/v1/search/governance/freshness/verify` | `POST` | `SUPER_ADMIN`, `ADMIN` | Launches an incremental, full, or spot verification job. |
| `/api/v1/search/governance/freshness/findings` | `GET` | `SUPER_ADMIN`, `ADMIN`, `RECRUITER` | Lists active inconsistency findings filtered by category and type. |
| `/api/v1/search/governance/freshness/failures` | `GET` | `SUPER_ADMIN`, `ADMIN` | Lists failed synchronization events from DLQ. |
| `/api/v1/search/governance/freshness/reconcile` | `POST` | `SUPER_ADMIN`, `ADMIN` | Executes controlled, audited repair operation. |
| `/api/v1/search/governance/freshness/history` | `GET` | `SUPER_ADMIN`, `ADMIN` | Lists historical verification job executions. |

