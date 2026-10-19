# RECOVERY WORKFLOW & STATE MACHINE SPECIFICATION

## Module 18 — Failed Payment, Dunning & Recovery Engine

---

## 1. Recovery Case State Machine

The recovery lifecycle is modeled as a formal, deterministic state machine implemented in `RecoveryStatus.java`.

```
                  +--------------------------------+
                  |              OPEN              |
                  +--------------------------------+
                               |
             +-----------------+-----------------+
             |                 |                 |
             v                 v                 v
   +------------------+ +----------------+ +------------------+
   | RETRY_SCHEDULED  | | ACTION_REQUIRED| | OUTCOME_PENDING  |
   +------------------+ +----------------+ +------------------+
             |                 |                 |
             v                 v                 v
   +------------------+        |           [Reconciliation]
   |    PROCESSING    |<-------+                 |
   +------------------+                          v
             |                         +------------------+
     +-------+-------+                 |    RECOVERED     | (Terminal)
     |               |                 +------------------+
     v               v                           ^
+----------+   +---------------+                 |
|RECOVERED |   | FINAL_FAILURE | (Terminal)      |
|(Terminal)|   +---------------+                 |
+----------+           ^                         |
                       |                         |
               +---------------+                 |
               |   CANCELLED   | (Terminal)      |
               +---------------+                 |
                       ^                         |
                       |                         |
               [User Canceled / Admin Override]--+
```

### State Definitions & Valid Transitions

1. **`OPEN`**:
   - Initial state upon detecting payment failure.
   - Permitted transitions: `RETRY_SCHEDULED`, `PROCESSING`, `ACTION_REQUIRED`, `OUTCOME_PENDING`, `GRACE_PERIOD`, `CANCELLED`.
2. **`RETRY_SCHEDULED`**:
   - Next retry timestamp has been calculated using exponential backoff.
   - Permitted transitions: `PROCESSING`, `ACTION_REQUIRED`, `OUTCOME_PENDING`, `FINAL_FAILURE`, `CANCELLED`.
3. **`PROCESSING`**:
   - Worker has claimed lease (`locked_until = now + 5m`). Payment execution in progress.
   - Permitted transitions: `RECOVERED`, `RETRY_SCHEDULED`, `ACTION_REQUIRED`, `OUTCOME_PENDING`, `FINAL_FAILURE`, `CANCELLED`.
4. **`ACTION_REQUIRED`**:
   - Payment method expired, revoked, or requires 3DS step-up.
   - Permitted transitions: `RETRY_SCHEDULED`, `PROCESSING`, `FINAL_FAILURE`, `CANCELLED`.
5. **`OUTCOME_PENDING`**:
   - Provider timed out or returned ambiguous response. Blind charging is frozen.
   - Permitted transitions: `RECOVERED`, `FINAL_FAILURE`, `RETRY_SCHEDULED`, `RESOLVED`, `CANCELLED`.
6. **`GRACE_PERIOD`**:
   - Informational active grace period state.
   - Permitted transitions: `RETRY_SCHEDULED`, `PROCESSING`, `RECOVERED`, `FINAL_FAILURE`, `CANCELLED`.
7. **`RECOVERED` (Terminal)**:
   - Payment successfully verified. Subscription period advanced and entitlements refreshed.
8. **`FINAL_FAILURE` (Terminal)**:
   - Max retry attempts exhausted or unrecoverable error. Subscription marked past-due.
9. **`CANCELLED` (Terminal)**:
   - User cancelled subscription or admin manually closed case.
10. **`RESOLVED` (Terminal)**:
    - Case resolved through external accounting adjustment.

---

## 2. End-to-End Execution Flow

### Step 1: Ingestion
Module 17's `SubscriptionRenewalServiceImpl` encounters a decline or network timeout. It calls `PaymentRecoveryService.createOrUpdateRecoveryCase(...)`.

### Step 2: Scheduling & Leases
`DunningPolicyService` evaluates the failure category and attempt count. If retryable, it schedules `nextRetryAt` with exponential backoff and jitter.

### Step 3: Worker Execution
Every 15 minutes, `PaymentDunningScheduler` queries all due, unlocked cases. For each case:
1. Atomically sets `status = PROCESSING`, `locked_by = workerId`, `locked_until = now + 5 min`.
2. Executes charge via `RecurringPaymentExecutionService`.
3. Logs attempt in `billing_payment_recovery_attempts`.

### Step 4: Outcome Resolution
- **Success**: Case marked `RECOVERED`. Period end advanced. `EntitlementProvisioningService` notified. Confirmation email sent.
- **Decline**: Attempt count incremented. If count < 3, `RETRY_SCHEDULED`; otherwise `FINAL_FAILURE`.
- **Timeout**: Marked `OUTCOME_PENDING`. Administrator alerted.
