# Module 23 — Digest Batch Management and Deduplication

## 1. Digest Pipeline Architecture

The digest management subsystem batches eligible non-urgent notifications into consolidated summary emails according to user preference (`DAILY` or `WEEKLY`).

```mermaid
sequenceDiagram
    autonumber
    participant Engine as Trigger / Scheduler
    participant Svc as NotificationDigestService
    participant Repo as NotificationRepository
    participant DB as Postgres (Batches & Items)
    participant Supp as SuppressionService (Mod 22)
    participant Email as EmailDeliveryService (Mod 21)

    Engine->>Svc: generateAndSendUserDigest(userId, frequency, windowStart, windowEnd)
    Svc->>DB: Check batch_key idempotency (uk_digest_batch_key)
    alt Already processed
        DB-->>Svc: Existing Batch Record
        Svc-->>Engine: Return cached batch
    end

    Svc->>Repo: findEligibleForDigest(userId, companyId, windowStart, windowEnd)
    Repo-->>Svc: List of unread/pending notifications

    loop For each candidate
        Svc->>DB: Check notification_digest_items (notification_id)
        Note over Svc,DB: Deduplicate across batches
    end

    alt Candidate Items > 0
        Svc->>Supp: evaluateSuppression(recipientEmail, tenantId)
        alt Suppressed
            Svc->>DB: Record batch status = SUPPRESSED
        else Eligible
            Svc->>Email: Submit consolidated HTML/Text digest
            Email-->>Svc: DeliveryResult (ACCEPTED)
            Svc->>DB: Insert batch & items; update status = SENT
        end
    else No New Items
        Svc->>DB: Record batch status = EMPTY
    end
```

---

## 2. Idempotency and Deduplication Guarantees

1. **Unique Batch Key**:
   Each digest execution computes a deterministic batch key:
   $$\text{batch\_key} = \text{recipientId} + \text{"\_"} + \text{frequency} + \text{"\_"} + \text{windowStartEpoch} + \text{"\_"} + \text{windowEndEpoch}$$
   Enforced via `uk_digest_batch_key UNIQUE (batch_key)`.
2. **Item-Level Deduplication**:
   The `notification_digest_items` table enforces `UNIQUE (notification_id)`. Even if multiple runs overlap in their query window, an individual notification cannot appear in more than one digest batch.
3. **Pre-Send Deliverability Verification**:
   Before dispatching the digest email, `EmailSuppressionAndRecoveryService.evaluateSuppression` checks the recipient's HMAC-SHA256 address against active hard-bounces and complaints, preventing spam complaints on aggregate emails.

