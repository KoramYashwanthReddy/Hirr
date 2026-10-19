# Module 28: Aggregation & Billing Periods

## 1. Supported Aggregation Methods

The `UsageAggregationService` computes real-time aggregates across raw `billing_usage_records` and nets active adjustments from `billing_usage_adjustments`:

| Method | Database Computation | Business Use Case |
| :--- | :--- | :--- |
| `SUM` | `COALESCE(SUM(r.quantity), 0)` | Cumulative usage (e.g., storage bytes transferred, API units). |
| `COUNT` | `COUNT(r.id)` | Discrete completed event counts (e.g., resume parses, job postings, automation runs). |
| `MAX` | `COALESCE(MAX(r.quantity), 0)` | High-water mark gauge measurement (e.g., peak seat assignments, maximum concurrency). |
| `LAST` | Most recent record by `event_timestamp DESC` | Current snapshot state. |
| `UNIQUE_COUNT`| `COUNT(DISTINCT r.resourceId)` | Unique entities operated on within the period (e.g., unique candidates contacted). |

---

## 2. Billing Period Resolution

### 2.1 Subscription-Aligned Boundaries
- Consumption is evaluated within the customer's current billing cycle:
  - If a subscription is active: `billing_period_start = subscription.startDate` and `billing_period_end = subscription.nextBillingDate` (or `renewalDate`).
  - Fallback for non-subscribed or ad-hoc accounts: defaults to the trailing 30-day window.
- Historical queries support explicitly bounded periods (`start`, `end`) for invoice reconciliation and past billing review.

### 2.2 Late-Arriving Events
- Events with an earlier `event_timestamp` arriving late due to offline clients or message retries retain their original `event_timestamp`.
- Ingestion timestamp (`created_at`) is logged separately, ensuring events are aggregated into the period when the consumption actually took place rather than when it was ingested.

---

## 3. Integration with Module 26 Entitlement Quotas

The aggregate computed by `UsageAggregationService` directly powers quota calculations:
```java
BigDecimal currentUsage = usageAggregationService.getCurrentPeriodUsage(billingAccountId, metricKey);
Long limit = entitlementEvaluationService.getNumericLimit(companyId, "limit." + metricKey);
```
- If `limit == -1`: Marked as `unlimited = true`, `percentConsumed = 0.0`.
- If `currentUsage >= limit`: Marked as `quotaExceeded = true`.
- If `currentUsage < limit`: Calculates `remainingUsage = limit - currentUsage` and precise `percentConsumed`.
