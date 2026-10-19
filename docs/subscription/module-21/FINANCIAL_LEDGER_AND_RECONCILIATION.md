# Module 21: Exactly-Once Financial Ledger & Reconciliation Integration

## 1. Exactly-Once Ledger Synchronization

In double-entry financial accounting, modifying or executing a refund must update all related ledger entries atomically and deterministically without rewriting historical snapshots.

```
+-----------------------------------------------------------------------------------+
|                           REFUND LIFECYCLE EVENT                                  |
|          (Provider Response: REFUNDED / Webhook: refund.processed)                |
+-----------------------------------------+-----------------------------------------+
                                          |
        +---------------------------------v---------------------------------+
        |                    REFUND ENTITY UPDATE                           |
        | - status = SUCCEEDED                                              |
        | - refundedAmount = amount                                         |
        | - providerRefundId = {id}                                         |
        | - completedAt = now()                                             |
        +---------------------------------+---------------------------------+
                                          |
        +---------------------------------v---------------------------------+
        |               PAYMENT TRANSACTION ENTITY UPDATE                   |
        | - Calculate Total Succeeded Refunds for Transaction:              |
        |   Total Succeeded >= Original Amount?                             |
        |     YES -> status = REFUNDED                                      |
        |     NO  -> status = PARTIALLY_REFUNDED                            |
        +---------------------------------+---------------------------------+
                                          |
        +---------------------------------v---------------------------------+
        |                      INVOICE ENTITY UPDATE                        |
        | - paymentStatus = 'REFUNDED' or 'PARTIALLY_REFUNDED'              |
        | - invoice status unchanged (preserves historical billing snapshot)|
        +---------------------------------+---------------------------------+
                                          |
        +---------------------------------v---------------------------------+
        |                    AUDIT LOG ENTITY WRITTEN                       |
        | - action = 'REFUND_SUCCEEDED'                                     |
        | - outcome = 'SUCCESS'                                             |
        | - actorEmail recorded                                             |
        +-------------------------------------------------------------------+
```

---

## 2. Webhook Event Ingestion

Webhooks from payment gateways (Razorpay, Stripe) represent authoritative, out-of-band notifications of settlement or failure.

### 2.1 Webhook Processing Flow
1. Gateway posts webhook payload to `POST /api/v1/billing/webhook/{provider}`.
2. Webhook cryptographic signature is verified in `PaymentWebhookController`.
3. Event is processed by `WebhookEventProcessingServiceImpl`, which delegates to `RefundOrchestrationService.processWebhookRefund(...)`.
4. If the refund is in state `PROCESSING`, `SUBMITTED`, or `SUBMISSION_PENDING`:
   - `refund.processed` / `refund.succeeded`: Marks refund `SUCCEEDED`, updates transaction, invoice, and releases reservation.
   - `refund.failed`: Marks refund `FAILED`, sets `failureReason`, releases balance hold, and issues operational alert.

---

## 3. Fail-Closed Reconciliation Escalation (Module 20 Integration)

When a refund cannot be verified due to provider timeouts, network interruptions, or 5xx gateway errors:

1. **State Transition**: The refund moves to `RefundStatus.REQUIRES_RECONCILIATION`.
2. **Reconciliation Status**: Set to `NEEDS_INVESTIGATION`.
3. **Balance Hold Retained**: The balance reservation remains active in the DB, preventing parallel over-refunding while the financial outcome is uncertain.
4. **Module 20 Discrepancy Detection Engine Integration**:
   - `DiscrepancyDetectionServiceImpl` scans for refunds in `REQUIRES_RECONCILIATION` or stuck in `PROCESSING` longer than 15 minutes (Rule 5).
   - Generates an actionable discrepancy item for finance teams with link to external provider console.
   - Operations teams can execute automated status verification via `POST /api/v1/billing/admin/refunds/{id}/reconcile`, which queries `PaymentProviderAdapter.getRefundStatus()`.
