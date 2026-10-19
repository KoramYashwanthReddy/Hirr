# Module 51 — Administrative Action Safety & Audit Framework

## 1. Principles of Operational Safety

The Super Admin Subscription Operations Console adheres to strict non-negotiable enterprise safety guidelines:

1. **Read-Only by Default**:
   All list views, search results, and 360-degree investigation views are strictly read-only representations of authoritative domain state.
2. **Explicit Two-Phase Confirmation**:
   No state-changing administrative action can be submitted inadvertently. The frontend Action Confirmation Modal requires the operator to provide an administrative reason and check an explicit confirmation box (`explicitConfirmation: true`).
3. **Server-Side Validation of Invariants**:
   Even with explicit frontend confirmation, the backend `SuperAdminSubscriptionOperationsServiceImpl` verifies invariants (e.g. `c.getAttemptCount() < c.getMaxAttempts()`, idempotency keys, terminal state locks) before invoking canonical domain handlers.
4. **No Fabricated Financial State**:
   Operators cannot "mark as paid" or forge successful transactions in place of external provider confirmation. Payment status verification actively queries the provider API via `PaymentOrchestrationService.refreshTransactionStatus(...)`.
5. **Sensitive Credential Redaction**:
   Raw card data, CVV, provider private keys, and live payment secrets are never returned in DTOs. Provider payment IDs are masked (e.g., `pay_****8899`).
6. **Non-Repudiable Audit Logging**:
   Every administrative attempt (both successful and failed) generates an immutable `BillingAuditLogEntity` recording the actor email, role, action type, target entity, outcome, reason, and timestamp.

---

## 2. Action Matrix & Permissions

| Action Type | Target | Canonical Handler | Preconditions |
| :--- | :--- | :--- | :--- |
| `VERIFY_PAYMENT_STATUS` | `PaymentTransaction.id` | `PaymentOrchestrationService` | Payment exists; queries gateway; no duplicate charge |
| `RETRY_RECOVERY_CASE` | `PaymentRecoveryCase.id` | `PaymentRecoveryService` | Case non-terminal; attempts < maxAttempts; not locked |
| `REPLAY_WEBHOOK` | `BillingWebhookEvent.eventId` | `WebhookEventProcessingService` | Event persisted; idempotent replay through verification |
| `RETRY_BACKGROUND_JOB` | `BackgroundJob.jobId` | `BackgroundJobSchedulerService` | Job in `FAILED` or `DEAD_LETTER`; immediate re-schedule |
| `RESOLVE_RECONCILIATION_DISCREPANCY` | `UsageReconciliationLog.id` | `UsageReconciliationService` | Discrepancy logged; updates status and audit notes |

---

## 3. Audit Trail Schema Integration

Every execution persists an audit record into `billing_audit_logs`:

```sql
INSERT INTO billing_audit_logs (
    event_id, actor_email, actor_role, actor_type,
    action, target_entity, target_entity_id,
    outcome, severity, safe_summary, reason, created_at
) VALUES (
    'sa_act_UUID', 'superadmin@hyrrapp.com', 'ROLE_SUPER_ADMIN', 'SUPER_ADMIN',
    'SUPER_ADMIN_VERIFY_PAYMENT_STATUS', 'SUBSCRIPTION_OPERATIONS', '902',
    'SUCCESS', 'INFO', 'Action: VERIFY_PAYMENT_STATUS, Reason: Investigating gateway charge',
    'Investigating gateway charge', NOW()
);
```
