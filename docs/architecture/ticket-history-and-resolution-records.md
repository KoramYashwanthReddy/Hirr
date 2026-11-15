# Module 25: Ticket History, Resolution Records & Auditable Activity Timeline

## 1. Executive Summary & Purpose

The **Ticket History, Resolution Records & Auditable Activity Timeline** module provides an enterprise-grade, append-only business event ledger and authoritative resolution tracking service for the HirrApp Enterprise Support System.

In enterprise support systems, a clear separation of concerns must exist between:
1. **Security & Access Audit Logs** (`support_ticket_audits` - Module 21): Tracks security operations, access denials, rate limits, and authentication checks.
2. **Business Activity Timeline** (`support_ticket_history` - Module 25): Tracks the chronological, human-readable evolution of the ticket (creation, field changes, state machine transitions, notes, and reassignment).
3. **Authoritative Resolution Records** (`support_ticket_resolutions` - Module 25): Captures formal remediation outcomes, root-cause categories, fix methodologies, and supporting evidence with explicit version control ($v1, v2, \dots$).

---

## 2. Core Architectural Pillars

### 2.1 Append-Only Immutability
All history records are strictly append-only. No `UPDATE` or `DELETE` endpoints exist. Once written to `support_ticket_history` or `support_ticket_resolutions`, records can never be overwritten, ensuring absolute evidentiary integrity for SLA audits, compliance verification, and dispute resolution.

### 2.2 Server-Enforced Visibility Separation
Every history record is tagged with an authoritative visibility tier:
- `CUSTOMER_VISIBLE`: Requesters and organization members can view these timeline items (e.g., ticket creation, customer-facing notes, priority updates, lifecycle transitions to in-progress or resolved).
- `INTERNAL_ONLY`: Strictly filtered out on the server before responses reach customer clients (e.g., internal triage notes, engineering defect severities, internal escalation handoffs).
Customers never receive `INTERNAL_ONLY` objects in the JSON payload, making data leakage impossible even if frontend code is bypassed.

### 2.3 Dedicated Versioned Resolution Records
Unlike arbitrary free-text comments, resolutions are formal entities recorded in `support_ticket_resolutions`:
- **Categorization**: `CODE_DEFECT_RESOLVED`, `WORKAROUND_PROVIDED`, `CONFIGURATION_CORRECTED`, `USER_EDUCATION`, `DUPLICATE_REPORT`, `NO_ACTION_REQUIRED`.
- **Methodology**: `MANUAL_FIX`, `HOTFIX_DEPLOYED`, `SCHEDULED_RELEASE`, `CONFIGURATION_CHANGE`.
- **Version Control**: If a resolved ticket is reopened and re-resolved with a different fix or deeper root-cause remediation, a new resolution record is appended with incremented `resolution_version` ($v1 \to v2 \to \dots$).

### 2.4 No-Op Event Deduplication
To prevent log spam and confusion, field update operations compare current values with previous values. If a triage agent saves a form where priority was `HIGH` and remains `HIGH`, no redundant `PRIORITY_CHANGED` history entry is emitted.

### 2.5 Anti-IDOR & Multi-Tenant Scope Gating
History retrieval endpoints strictly enforce ticket ownership and company tenant boundary rules established in Modules 18, 19, and 20:
- Customers can only query history for their own personal tickets or tickets belonging to companies they are authorized to represent.
- Cross-tenant and cross-customer queries are rejected at the server level with `AccessDeniedException` (HTTP 403) or `ResourceNotFoundException` (HTTP 404).

---

## 3. Database Schema Architecture

```sql
-- Append-only business activity history table
CREATE TABLE IF NOT EXISTS support_ticket_history (
    id BIGSERIAL PRIMARY KEY,
    history_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    public_reference VARCHAR(32) NOT NULL,
    activity_type VARCHAR(64) NOT NULL,
    summary VARCHAR(255) NOT NULL,
    description TEXT,
    actor_user_id BIGINT NOT NULL,
    actor_email VARCHAR(128) NOT NULL,
    actor_display_name VARCHAR(128),
    actor_type VARCHAR(32) NOT NULL DEFAULT 'CUSTOMER',
    previous_value TEXT,
    new_value TEXT,
    field_name VARCHAR(64),
    reason TEXT,
    visibility VARCHAR(32) NOT NULL DEFAULT 'CUSTOMER_VISIBLE',
    metadata_json TEXT,
    correlation_id VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Versioned ticket resolution records table
CREATE TABLE IF NOT EXISTS support_ticket_resolutions (
    id BIGSERIAL PRIMARY KEY,
    resolution_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    public_reference VARCHAR(32) NOT NULL,
    resolution_summary TEXT NOT NULL,
    resolution_category VARCHAR(64) NOT NULL DEFAULT 'WORKAROUND_PROVIDED',
    resolution_method VARCHAR(64) NOT NULL DEFAULT 'MANUAL_FIX',
    resolved_by_user_id BIGINT NOT NULL,
    resolved_by_email VARCHAR(128) NOT NULL,
    resolved_by_name VARCHAR(128),
    supporting_evidence_url VARCHAR(255),
    resolution_version INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

---

## 4. REST API Endpoints

| Method | Endpoint | Authorized Roles | Description |
|---|---|---|---|
| `GET` | `/api/v1/support/history/summary` | `ADMIN`, `SUPER_ADMIN` | Summary metrics, active activity types, and security invariants |
| `GET` | `/api/v1/support/tickets/{reference}/history` | `Authenticated` | Paginated ticket activity timeline with server-enforced visibility filtering |
| `GET` | `/api/v1/support/tickets/{reference}/resolution` | `Authenticated` | Latest authoritative resolution record for the ticket |
| `GET` | `/api/v1/support/tickets/{reference}/resolutions` | `Authenticated` | Complete chronological history of all resolution revisions ($v1, v2, \dots$) |
| `POST` | `/api/v1/support/tickets/{reference}/resolution` | `SUPPORT_AGENT`, `SUPPORT_LEAD`, `ADMIN`, `SUPER_ADMIN` | Record or update ticket resolution record |

---

## 5. Security Invariants & Guarantees

1. **Append-Only Immutability**: Historical records and resolution entries cannot be altered or removed.
2. **Server-Enforced Activity Visibility**: `INTERNAL_ONLY` records are scrubbed prior to serialization for customer principals.
3. **Atomic History Mutation**: Status transitions and classification updates write their corresponding history records synchronously.
4. **Anti-IDOR Access Control**: Requester identity and tenant scopes strictly bound timeline access.
5. **Defensive Redaction**: Sensitive authorization credentials, passwords, and tokens are stripped before persisting to history.

