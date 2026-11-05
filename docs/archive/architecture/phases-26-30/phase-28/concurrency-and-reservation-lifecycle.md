# Module 28 — Concurrency & Reservation Lifecycle

## 1. Overview

Recruitment workflows often feature sudden bursts of high concurrency—such as multiple recruiters simultaneously scheduling candidate interview panels across different departments. A naive check-then-act approach would suffer from race conditions leading to quota over-allocation.

Module 28 solves this with a **Two-Phase Reservation Protocol** backed by PostgreSQL pessimistic row locking (`SELECT FOR UPDATE`) and Redis atomic hash synchronization.

---

## 2. Reservation State Machine

```mermaid
stateDiagram-v2
    [*] --> RESERVED: reserveQuota(request)
    note right of RESERVED: Invariant: activeReservedUsage += Q<br/>TTL: 15 minutes
    
    RESERVED --> COMMITTED: commitReservation(resId)
    note right of COMMITTED: activeReservedUsage -= Q<br/>committedUsage += Q<br/>Append to Ledger
    
    RESERVED --> RELEASED: releaseReservation(resId)
    note right of RELEASED: activeReservedUsage -= Q<br/>Capacity Restored
    
    RESERVED --> EXPIRED: Background Reconciliation
    note right of EXPIRED: activeReservedUsage -= Q<br/>Capacity Restored
    
    COMMITTED --> [*]
    RELEASED --> [*]
    EXPIRED --> [*]
```

### 1. `RESERVED`
- **Creation:** Initiated by `POST /api/v1/entitlements/enforce/reserve` or `@RequireRecruitmentEntitlement(autoReserve = true)`.
- **Action:** Row lock acquired on `recruitment_usage_periods`. Checks if `effective_usage + requested_units <= quota_limit`. If valid, increments `active_reserved_usage` and creates `recruitment_quota_reservations` with status `RESERVED` and `expires_at = now + 900s`.
- **Capacity Impact:** Units are held; other concurrent requests cannot claim these units.

### 2. `COMMITTED`
- **Trigger:** Triggered upon successful completion of business logic (e.g. interview record persisted, calendar invite dispatched).
- **Action:** Row lock acquired on period. Decrements `active_reserved_usage`, increments `committed_usage`. Marks reservation `COMMITTED`. Appends entry to `recruitment_usage_ledgers`.
- **Replay Behavior:** Replays with the same `reservationId` return success immediately without modifying counters.

### 3. `RELEASED`
- **Trigger:** Triggered if an operational failure occurs downstream (e.g., candidate rejects interview time, calendar API rejects invite, unhandled exception).
- **Action:** Decrements `active_reserved_usage`. Marks reservation `RELEASED`. Capacity is instantly restored for other operations.

### 4. `EXPIRED`
- **Trigger:** Triggered when an operation crashes or abandons a reservation without committing or releasing within the 15-minute TTL window.
- **Action:** Scanned by `reconcileExpiredReservations()` scheduled job. Marks reservation `EXPIRED`, decrements `active_reserved_usage`, restoring available units.

---

## 3. Concurrency Protection Implementation

In `RecruitmentUsagePeriodRepository.java`:
```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT p FROM RecruitmentUsagePeriodEntity p WHERE p.companyId = :companyId AND p.featureKey = :featureKey AND p.periodStart <= :now AND p.periodEnd >= :now")
Optional<RecruitmentUsagePeriodEntity> findCurrentPeriodForUpdate(
        @Param("companyId") Long companyId,
        @Param("featureKey") String featureKey,
        @Param("now") Instant now
);
```

By executing this query within a Spring transaction (`@Transactional(isolation = Isolation.READ_COMMITTED)`), PostgreSQL serializes all reservation attempts for the same company and feature at the database row level. Even under 100 simultaneous threads attempting to claim the final available quota unit, exactly one succeeds and 99 fail with `429 Too Many Requests: QUOTA_EXCEEDED`. Zero over-allocation is mathematically guaranteed.

