# Module 33 — Audit Event Schema and Taxonomy

## 1. Overview
The recruitment audit logging infrastructure adheres to a strict canonical schema designed for immutable compliance records, distributed observability, and cryptographic verification.

---

## 2. Canonical Schema Definition (`recruitment_audit_logs`)

```sql
CREATE TABLE recruitment_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    event_ref VARCHAR(64) NOT NULL UNIQUE,
    event_type VARCHAR(64) NOT NULL,
    actor_type VARCHAR(32) NOT NULL,
    actor_id BIGINT,
    actor_email VARCHAR(120) NOT NULL,
    service_identity VARCHAR(64),
    tenant_id BIGINT NOT NULL,
    resource_type VARCHAR(64) NOT NULL,
    resource_id BIGINT NOT NULL,
    action VARCHAR(64) NOT NULL,
    outcome VARCHAR(32) NOT NULL,
    data_classification VARCHAR(32) NOT NULL DEFAULT 'INTERNAL',
    details VARCHAR(1000),
    sanitized_metadata TEXT,
    ip_address VARCHAR(45),
    correlation_id VARCHAR(64),
    trace_id VARCHAR(64),
    integrity_hash VARCHAR(64),
    previous_hash VARCHAR(64),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);
```

---

## 3. Cryptographic Hash-Chaining Formula

Each audit log entry computes its integrity hash as:

$$\text{IntegrityHash}_i = \text{SHA256}(\text{EventRef} \parallel \text{ActorEmail} \parallel \text{Action} \parallel \text{ResourceType} \parallel \text{ResourceId} \parallel \text{Outcome} \parallel \text{Timestamp} \parallel \text{PreviousHash}_{i-1})$$

Where $\text{PreviousHash}_0 = \text{"GENESIS"}$ for the initial entry of a tenant ledger.

---

## 4. Taxonomy & Classifications

### 4.1. Actor Types (`AuditActorType`)
- `RECRUITER`: Corporate recruiter or agency user acting within tenant boundaries.
- `HIRING_MANAGER`: Reviewer participating in screening, interviewing, or offer approval.
- `CANDIDATE`: Job seeker interacting with their application, profile, or privacy rights.
- `ADMIN`: Tenant administrator or Super Admin executing governance controls.
- `SYSTEM`: Background asynchronous jobs, consumer engines, or outbox relayers.

### 4.2. Data Classifications (`AuditDataClassification`)
- `PUBLIC`: Publicly accessible job listings or open disclosures.
- `INTERNAL`: Operational statuses, workflow state transitions, scheduling logs.
- `CONFIDENTIAL`: Recruiter feedback, compensation packages, offer terms, legal holds.
- `RESTRICTED_PII`: Candidate identification, background check records, DSAR erasure actions.

