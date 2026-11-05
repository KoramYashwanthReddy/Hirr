# OUTBOX REPOSITORY CONTRACT

## Module 18: Persistence Interface & Relay Access Guarantees

**Interface:** `com.hyrrapp.modules.automation.repository.OutboxEventRepository`  
**Extends:** `org.springframework.data.jpa.repository.JpaRepository<OutboxEvent, Long>`

---

## 1. Supported Repository Operations

### 1.1 Outbox Ingestion & Lookup
* `save(OutboxEvent event)`: Inserts or updates the outbox event in the active transaction.
* `findByEventId(String eventId)`: Deterministic retrieval by unique business event ID.
* `findWithLockByEventId(String eventId)`: Acquires a `PESSIMISTIC_WRITE` row lock on PostgreSQL to prevent concurrent relay workers from double-publishing.

### 1.2 Bounded Polling for Future Relay (Module 19)
* `findByStatusAndAvailableAtBeforeOrderByAvailableAtAsc(OutboxStatus status, LocalDateTime availableAt, Pageable pageable)`:
  - Supports bounded batch retrieval (e.g., 50–100 records per poll).
  - Enforces FIFO ordering (`available_at ASC`) to maintain causal sequence.
* `findByStatusAndAvailableAtBeforeAndClaimUntilIsNullOrderByAvailableAtAsc(...)`:
  - Retrieves unassigned events ready for immediate worker lease acquisition.

### 1.3 Tenant & User Isolation Queries
* `findByTenantIdAndStatusOrderByCreatedAtDesc(String tenantId, OutboxStatus status, Pageable pageable)`: Bounded query for enterprise tenant event auditing.
* `findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable)`: Candidate/recruiter personal event history.

### 1.4 Retention & Purge Operations
* `deleteByStatusAndProcessedAtBefore(OutboxStatus status, LocalDateTime cutoff)`:
  - Strictly targets records with `status = 'PROCESSED'`.
  - Will NEVER delete `PENDING`, `FAILED`, or `DLQ` records awaiting operator intervention.\n