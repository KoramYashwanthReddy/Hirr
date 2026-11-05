# Module 29 — Retry Recovery and Operational Runbook

## 1. Executive Summary

In high-volume payment processing, temporary infrastructure glitches, gateway latency spikes, and transient database deadlocks are inevitable. Module 29 provides robust automatic recovery mechanisms paired with actionable operational runbooks for SRE and billing support teams.

---

## 2. Automated Retry Architecture

```mermaid
flowchart TD
    Start[Worker Executes Webhook] --> TryProc{Processing Successful?}
    
    TryProc -->|Yes| SetProcessed[Set Status PROCESSED]
    TryProc -->|No| CheckErr{Retryable Error?}
    
    CheckErr -->|No: Amount/Currency Mismatch, Fraud| SetFailed[Set Status FAILED Quarantined]
    CheckErr -->|Yes: DB Lock, Timeout| CheckAttempts{retry_count < 5?}
    
    CheckAttempts -->|Yes| IncRetry[Increment retry_count]
    IncRetry --> CalcBackoff[Calculate Exponential Backoff 2^n * 30s]
    CalcBackoff --> SchedRetry[Set Status RETRY_SCHEDULED]
    
    CheckAttempts -->|No| DeadLetter[Set Status DEAD_LETTERED Alert SRE]
```

### 2.1 Exponential Backoff Schedule

| Attempt # | Delay Multiplier | Wait Duration | Cumulative Elapsed Time |
|---|---|---|---|
| **1** | $2^1 \times 30\text{s}$ | 1 minute | 1 minute |
| **2** | $2^2 \times 30\text{s}$ | 2 minutes | 3 minutes |
| **3** | $2^3 \times 30\text{s}$ | 4 minutes | 7 minutes |
| **4** | $2^4 \times 30\text{s}$ | 8 minutes | 15 minutes |
| **5** | $2^5 \times 30\text{s}$ | 16 minutes | 31 minutes |
| **> 5** | N/A | Dead-lettered | Move to SRE Queue |

---

## 3. Operational Runbooks for Support Engineers

### Runbook 1: Investigating a `DEAD_LETTERED` Webhook
1. **Locate the Event**:
   ```sql
   SELECT event_id, provider, provider_event_id, failure_category, failure_reason, retry_count, created_at 
   FROM billing_webhook_events 
   WHERE status = 'DEAD_LETTERED' 
   ORDER BY created_at DESC;
   ```
2. **Inspect the Payload**:
   Read `raw_payload` for the affected `event_id` to determine if the customer or order ID exists in the system.
3. **Check Internal Transaction**:
   Verify if the corresponding `payment_transactions` record is in `PENDING` or `FAILED` status.
4. **Initiate Replay**:
   Call the admin replay endpoint:
   ```bash
   curl -X POST "https://api.hyrrapp.com/api/v1/billing/subscriptions/reconciliation/webhooks/wh_xyz/replay" \
     -H "Authorization: Bearer $SUPER_ADMIN_TOKEN"
   ```
5. **Verify Resolution**:
   Confirm that the event status moves to `PROCESSED` and audit trail records `TRIGGERED_BY: OPERATOR`.

---

### Runbook 2: Investigating Amount Mismatch Quarantines
1. **Locate Quarantined Event**:
   ```sql
   SELECT * FROM billing_webhook_events WHERE failure_category = 'AMOUNT_MISMATCH';
   ```
2. **Compare Expected vs Reported**:
   Compare the order amount in `payment_transactions` against the webhook JSON `payload.payment.entity.amount`.
3. **Root Cause Analysis**:
   - If the difference is due to currency rounding (e.g., paisa vs rupees), verify currency settings.
   - If the difference indicates payment tampering, keep the event `FAILED`, ensure subscription remains un-activated, and report the account to the security team.
4. **Never manually override** an amount mismatch without written approval from Finance/Billing Lead.

---

### Runbook 3: Manually Resolving an Open Payment Dispute
1. **Locate Flagged Events**:
   ```sql
   SELECT * FROM billing_webhook_events WHERE status = 'RECONCILIATION_REQUIRED';
   ```
2. **Check Gateway Evidence Window**:
   Access the Razorpay merchant dashboard under *Disputes*. Provide standard proof of service delivery (user login timestamps, scorecard exports, applicant tracking activity).
3. **If Dispute Won**:
   Mark webhook processed and ensure subscription remains `ACTIVE`.
4. **If Dispute Lost**:
   Invoke immediate cancellation:
   ```bash
   curl -X POST "https://api.hyrrapp.com/api/v1/billing/subscriptions/55/cancel" \
     -H "Authorization: Bearer $SUPER_ADMIN_TOKEN" \
     -H "Content-Type: application/json" \
     -d '{"immediate": true, "reason": "Chargeback lost - funds clawed back by bank"}'
   ```

