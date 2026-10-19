# Module 28: Consumption Recording & Idempotency Strategy

## 1. Authoritative Consumption Recording Flow

Consumption recording is orchestrated through `UsageMeteringService.recordUsage(RecordUsageRequest)`. The sequence enforces strict transactional integrity:

1. **Tenant Resolution**: Derives `billingAccountId`, `companyId`, and `userId` from authenticated server context or authoritative business records.
2. **Metric Verification**: Queries `UsageMetricRepository.findByMetricKeyAndStatus(normKey, UsageMetricStatus.ACTIVE)`. If absent or not `ACTIVE`, throws `UsageMetricNotFoundException` or `IllegalArgumentException`.
3. **Idempotency Guard**:
   - Queries `UsageRecordRepository.findByBillingAccountIdAndMetricKeyAndIdempotencyKey(billingAccountId, normKey, idempotencyKey)`.
   - If an existing record is found:
     - If `existing.quantity.compareTo(request.quantity) == 0` and resource IDs match: **Idempotent Replay** (returns the existing record, no new consumption is recorded).
     - If quantities or core parameters differ: Throws `IdempotencyConflictException` (HTTP 409 Conflict).
4. **Billing Period Resolution**:
   - Locates the active `SubscriptionEntity` via `findActiveByBillingAccountId` or company/user fallbacks.
   - Extracts `currentPeriodStart` and `currentPeriodEnd`.
5. **Persistence**:
   - Inserts append-only `UsageRecordEntity` with status `RECORDED`.
   - Uses `uq_usage_record_idempotency` (`billing_account_id, metric_key, idempotency_key`) as the database-level concurrency barrier.

---

## 2. Concurrency & Deduplication Defense

Under high concurrency or distributed multi-instance deployments:
- Application threads may attempt to ingest identical idempotency keys concurrently.
- The unique constraint `uq_usage_record_idempotency` ensures that PostgreSQL rejects concurrent inserts at the transaction commit boundary (`DataIntegrityViolationException`).
- `UsageMeteringServiceImpl` catches constraint violations and transparently resolves the committed row for safe idempotent return, completely preventing unhandled 500 errors to caller services.

---

## 3. Audited Adjustments & Reversals

In compliance with SaaS financial accounting principles:
- Usage history is strictly append-only.
- Inaccurate, disputed, or refunded usage is corrected via `billing_usage_adjustments`:
  - `original_record_id` (foreign key to `billing_usage_records`).
  - `adjustment_quantity` (positive or negative `BigDecimal`).
  - `reason` (mandatory explanatory context).
  - `adjusted_by_email` (audited operator identity).
  - `status` (`APPLIED` or `REJECTED`).
- The aggregation engine dynamically nets `APPLIED` adjustments against base consumption.
