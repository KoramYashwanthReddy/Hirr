# Module 33 — Reliability, Idempotency & Distributed Delivery Claims

## 1. At-Least-Once Delivery & Idempotency
Workflows consume events from the `outbox_events` table. To handle network partitions, transient failures, and application restarts without duplicate action dispatch:
1. **Unique Execution Constraint:**
   Executions are indexed by `(event_id, rule_id, action_type)`.
2. **Pre-Execution Check:**
   Before running any action, `EventProcessorImpl` checks if an execution record already exists in terminal state (`SUCCESS`, `SKIPPED`, `CANCELLED`, or `BLOCKED`). If present, the execution is skipped immediately.

## 2. Distributed Delivery Claims (`AutomationDeliveryClaimService`)
When running in a multi-instance clustered environment, instances coordinate via optimistic locking and claim tokens:
1. **Event Claiming:**
   - Candidate events are queried with `status = PENDING` and `availableAt <= now`.
   - Worker generates a unique UUID `claimToken` and sets `claimUntil = now + claimTtl`.
   - Update succeeds only if `claimToken IS NULL OR claimUntil < now`.
2. **Execution Claiming:**
   - Individual rule execution is claimed in the database before external service invocation.
   - External action runs outside the claiming database transaction.
3. **Execution Completion:**
   - Worker calls `completeExecution(id, token, success, failureReason, nextAttemptAt)`.
   - Token check verifies that the worker still holds the valid claim before committing terminal state.
4. **Stale Claim Recovery:**
   - Periodic worker sweeps expired claims where `claimUntil < now` and resets them for re-delivery.

## 3. Exponential Backoff & Circuit Safety
When an external action fails:
- Attempt count is incremented.
- Delay is calculated: `delay = min(retryDelaySeconds * 2^(attempts - 1), maxRetryDelaySeconds)`.
- Next attempt scheduled. If max attempts are exceeded, status is transitioned to `FAILED`.
- If an emergency kill switch is active for that action type, the execution is transitioned to `BLOCKED` with no further retry scheduling.

