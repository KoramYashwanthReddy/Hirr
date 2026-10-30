# Module 41: Idempotency Architecture & Verification Report

## 1. Overview
HirrApp implements enterprise-grade idempotency mechanisms across candidate submissions, stage transitions, interview operations, offer decisions, and asynchronous message ingestion.

This ensures network retries, client double-clicks, and distributed message replays never result in duplicate side effects or data corruption.

---

## 2. Idempotency Mechanisms By Domain

### 2.1 Candidate Application Submission Idempotency
1. **Idempotency-Key Header Support:**
   - Callers may pass an optional `Idempotency-Key` header (UUID or client-generated token).
   - The key is normalized and hashed using SHA-256 (`idempotency_key_hash`).
2. **Payload Fingerprinting:**
   - The canonical request attributes (`jobId`, `resumeDocumentId`, `formAnswersJson`, `notes`) are digested into a SHA-256 fingerprint (`request_hash`).
3. **Submission Ledger (`job_application_submission_ledger`):**
   - Stores `(job_id, applicant_user_id, application_id, idempotency_key_hash, request_hash)`.
   - Before evaluating expensive eligibility or acquiring row locks, the service queries the submission ledger for an existing record matching `(jobId, userId, idempotencyKeyHash)`.
4. **Deterministic Replay Behavior:**
   - If the incoming request matches an existing ledger record and the `request_hash` matches, the service reloads the committed `JobApplication` and returns the identical response (HTTP 200/201).
   - If the `idempotency_key_hash` matches but the `request_hash` differs, the service rejects the call with `BadRequestException` ("Idempotency key was previously used with a different request payload"), preventing fraudulent parameter spoofing.
5. **Fast-Retry Without Idempotency Key:**
   - If no `Idempotency-Key` is supplied, the partial unique database index `idx_job_apps_active_unique` serializes concurrent submissions, preventing duplicate active applications.

---

### 2.2 Asynchronous Event Delivery Idempotency (Consumer Inbox)
1. **Delivery Lease Claim:**
   - Every recruitment consumer registers its delivery attempt with `ConsumerInboxService.claimDelivery(consumerName, eventId)`.
   - The `consumer_inbox` table enforces a unique constraint on `(consumer_name, event_id)`.
2. **Concurrent Claim Resolution:**
   - Winning thread: Returns `NEW_CLAIMED`, proceeds to execute business logic.
   - Losing concurrent thread: Catches `DataIntegrityViolationException`, returns `CONCURRENT_PROCESSING_ACTIVE`, skips execution.
   - Subsequent retry after completion: Returns `ALREADY_PROCESSED`, immediately returns without re-triggering business handlers.
3. **Dead-Letter Handling:**
   - Repeated handler failures mark the inbox status as `DEAD_LETTER` with structured failure diagnosis, allowing administrator review without poisoning consumer queues.

