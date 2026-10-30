# Module 33 — Reliable Audit Capture and Transaction Boundaries

## 1. Architectural Strategy
To ensure that audit logs cannot be lost during transaction rollbacks or failed business operations, Module 33 employs an isolated, append-only transaction boundary strategy combined with transactional messaging consumer capture.

---

## 2. Transaction Propagation (`REQUIRES_NEW`)

```java
@Override
@Transactional(propagation = Propagation.REQUIRES_NEW)
public RecruitmentAuditLog recordAuditEvent(RecruitmentAuditLog entry) {
    // 1. Resolve predecessor hash for the specific tenant
    // 2. Compute SHA-256 digest
    // 3. Save immutable audit record in isolated physical transaction
}
```

### Architectural Guarantees:
1. **Failure Auditability:** If a candidate application, offer generation, or security operation fails and rolls back the outer database transaction, the audit event detailing the attempt and failure outcome (`outcome = 'FAILURE'`) commits independently.
2. **Hash Chain Continuity:** Tenant-scoped row locks during hash resolution ensure atomic sequence generation, preventing parallel transaction race conditions from creating fork branches in the cryptographic chain.

---

## 3. Asynchronous Consumer Projection Capture

In addition to synchronous audit recording, `RecruitmentAuditProjectionConsumer` listens to canonical recruitment domain events published via the transactional outbox (Module 29) and inbox (Module 30).

```mermaid
sequenceDiagram
    participant Recruiter as Recruiter/API
    participant CoreService as Job Offer Service
    participant Outbox as Transactional Outbox
    participant Consumer as RecruitmentAuditProjectionConsumer
    participant AuditLog as RecruitmentAuditLogService

    Recruiter->>CoreService: POST /offers (Extend Offer)
    CoreService->>Outbox: Save domain event (JOB_OFFER_ACCEPTED)
    CoreService-->>Recruiter: HTTP 200 OK
    Outbox->>Consumer: Dispatch EventEnvelope
    Consumer->>AuditLog: logEvent(tenantId, "JOB_OFFER_ACCEPTED", SYSTEM, ...)
    AuditLog->>AuditLog: Compute SHA-256 & Append to recruitment_audit_logs
```

