# Module 29: Atomic Reservations & Concurrency Control

## 1. Concurrency Problem: The Final Unit of Allowance

In distributed SaaS systems, a critical race condition emerges when an account approaches its quota ceiling:
- Account limit: `10`
- Current authoritative usage: `9`
- Two concurrent requests $T_1$ and $T_2$ arrive simultaneously at different instances.
- If both read usage as 9, both determine that 1 unit remains available.
- Both execute operations and commit usage $\to$ Final usage becomes 11 (violating the contract).

---

## 2. HirrApp Atomic Reservation Architecture

HirrApp solves this race condition definitively using **PostgreSQL Row-Level Locking** combined with an **Append-Only Active Reservation Ledger**:

1. **Serialized Entry Barrier**:
   ```java
   billingAccountRepository.findByIdForUpdate(billingAccountId);
   ```
   Executing `SELECT ... FOR UPDATE` acquires an exclusive row lock on the customer's billing account within the transaction. Any concurrent reservation or enforcement request for the same billing account blocks until the active transaction commits.

2. **Idempotency Guard**:
   ```sql
   CONSTRAINT uq_quota_reservation_key UNIQUE (billing_account_id, metric_key, reservation_key)
   ```
   Ensures duplicate network submissions or client retries return the previously generated reservation safely without consuming extra units.

3. **Effective Consumption Evaluation**:
   Inside the serialized transaction boundary, the engine computes:
   ```java
   BigDecimal currentUsage = usageAggregationService.getCurrentPeriodUsage(billingAccountId, metricKey);
   BigDecimal activeReservations = quotaReservationRepository.sumActiveReservationsForAccountAndMetric(billingAccountId, metricKey, now);
   BigDecimal totalConsumed = currentUsage.add(activeReservations);
   ```
   If `totalConsumed + requestedQuantity > limit`, the second thread is immediately rejected with `QuotaExceededException`.

4. **Lifecycle & Commitment**:
   - `RESERVED`: Capacity held for 15 minutes (`expires_at = now + 900s`).
   - `COMMITTED`: Operation succeeded $\to$ reservation marked `COMMITTED`, and durable usage recorded in Module 28 (`UsageMeteringService`).
   - `RELEASED`: Operation failed $\to$ reservation released, restoring available capacity immediately.
   - `EXPIRED`: Unfinalized reservations cleaned up automatically by scheduled sweeps.
