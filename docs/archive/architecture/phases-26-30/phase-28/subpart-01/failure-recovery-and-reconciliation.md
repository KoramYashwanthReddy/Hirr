# Module 28 — Failure Recovery and Reconciliation

## 1. Overview

In high-volume distributed microservices, transient anomalies inevitably occur: network drops, server crashes mid-flight, calendar integration timeouts, or unexpected database disconnects. Without proactive automated recovery, capacity held in `RESERVED` state could become orphaned, resulting in phantom quota exhaustion.

Module 28 incorporates multi-level fault recovery mechanisms:
1. **Automated Stale Reservation Reconciliation**
2. **Idempotency Replay Healing**
3. **Pessimistic Locking Deadlock Prevention**
4. **Redis Ephemeral Fail-Soft Recovery**

---

## 2. Stale Reservation Reconciliation Engine

Whenever capacity is reserved, an expiration deadline is computed:
$$\text{expires\_at} = \text{created\_at} + \text{ttl\_seconds} \quad (\text{Default } 900\text{s / 15 minutes})$$

### Scheduled & On-Demand Execution:
- The reconciliation engine queries:
  ```sql
  SELECT * FROM recruitment_quota_reservations 
  WHERE status = 'RESERVED' AND expires_at < CURRENT_TIMESTAMP;
  ```
- For each expired reservation:
  1. Updates `status = 'EXPIRED'`.
  2. Acquires row lock on the corresponding `recruitment_usage_periods`.
  3. Restores capacity:
     $$\text{active\_reserved\_usage} = \max(0, \text{active\_reserved\_usage} - \text{reservation.quantity})$$
  4. Resynchronizes Redis counters.
- **API Endpoint:** Super admins can also trigger on-demand reconciliation via `POST /api/v1/superadmin/entitlements/reconcile`.
- Verified in automated test case: `case18_expiredReservationReconciliation_restoresReservedUsageAndMarksExpired`.

---

## 3. Resilience to Database & Network Timeouts

- **Transaction Isolation:** Read Committed isolation ensures transactions only read committed changes, preventing dirty reads.
- **Lock Ordering:** All multi-row locking transactions acquire locks in strict numerical order (`company_id` ASC, `id` ASC) to guarantee freedom from circular deadlocks.
- **Fail-Closed Guarantees:** If the database or Module 27 evaluation service is completely unreachable during an entitlement check, the system fails closed (denies access) rather than risking unauthorized execution.

