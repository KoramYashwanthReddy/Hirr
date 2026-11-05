# Module 30 — Event Ordering & Version Validation

## 1. The Challenge of Out-of-Order Distributed Events

In distributed recruitment environments, events relating to the same candidate application can arrive out of order:
- Example: An offer rejection event arrives before the offer extension event due to network routing variations.
- Applying events out of order causes invalid lifecycle transitions and corrupts candidate history.

---

## 2. AggregateOrderingGuard Implementation

HirrApp enforces per-aggregate monotonic causal sequence ordering via `AggregateOrderingGuard`:

1. **Contract Requirement**: Producers include `aggregateVersion` (monotonically increasing integer) in event metadata.
2. **Latest Processed Version Lookup**:
   ```sql
   SELECT * FROM outbox_consumer_inbox
   WHERE consumer_name = :consumerName AND aggregate_id = :aggregateId
   ORDER BY aggregate_version DESC LIMIT 1;
   ```
3. **Ordering Evaluation Logic**:
   - **Contiguous (`incoming == highest + 1`)**: Allowed. Business logic executes.
   - **Stale / Duplicate (`incoming <= highest`)**: Suppressed (`DUPLICATE_STALE`). Skipped without business side-effects.
   - **Sequence Gap (`incoming > highest + 1`)**: Detected (`SEQUENCE_GAP_DETECTED`). An `IllegalStateException` is thrown, preventing partial or corrupt aggregate updates.

---

## 3. Automated Ordering Verification Evidence

In `RecruitmentEventConsumerIdempotencyTest`:
- When aggregate version 2 is processed and duplicate version 2 arrives, `AggregateOrderingResult.status` is `DUPLICATE_STALE`. Execution is skipped.
- When aggregate version 2 is processed and version 5 arrives, `AggregateOrderingResult.status` is `SEQUENCE_GAP_DETECTED`. The coordinator throws an exception and halts execution.
