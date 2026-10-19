# HirrApp Subscription Platform — Module 05: Price Resolution Rules

## 1. Overview

The **Price Resolution Engine** provides an authoritative, point-in-time calculation that deterministically determines the applicable price for any subscription plan, plan version, or offering. To avoid revenue loss, client manipulation, and concurrency hazards, pricing resolution is **never** delegated to frontend clients or payment provider webhooks; all chargeable figures originate directly from the backend pricing engine.

---

## 2. Point-in-Time Resolution Algorithm

When a consumer (such as Checkout Orchestrator, Plan Catalog API, or Renewal Processor) resolves a price via:
```java
resolvePrice(Long planId, LocalDateTime evaluationTime, String currency, BillingInterval interval);
```
or
```java
resolvePriceForPlanCode(String planCode, LocalDateTime evaluationTime, String currency, BillingInterval interval);
```

The algorithm executes the following sequence:

```mermaid
flowchart TD
    Start([Resolve Price Request]) --> Normalize[Validate & Normalize Currency and Interval]
    Normalize --> Activate[Activate Due Scheduled Prices as of evalTime]
    Activate --> QueryEffective[Query Effective ACTIVE Prices<br/>effectiveStartDate <= evalTime AND<br/>(effectiveEndDate IS NULL OR effectiveEndDate > evalTime)]
    QueryEffective --> CheckFound{Effective Price Found?}
    CheckFound -- Yes --> CheckMultiple{Multiple Conflicting Prices?}
    CheckMultiple -- Yes --> ThrowConflict[Throw ConflictingEffectivePriceException]
    CheckMultiple -- No --> ReturnSnapshot[Return Immutable PlanPriceSnapshot]
    CheckFound -- No --> CheckPlan{Plan Exists in Catalog?}
    CheckPlan -- No --> ThrowNotFound[Throw PriceNotFoundException]
    CheckPlan -- Yes --> Bootstrap[Bootstrap Baseline Price History from Plan Entity]
    Bootstrap --> ReturnSnapshot
```

---

## 3. Resolution Step Details

1. **Currency & Interval Sanitization**:
   - Currency is trimmed and converted to uppercase.
   - Verified against `SUPPORTED_CURRENCIES = ["INR", "USD", "EUR", "GBP", "CAD", "AUD", "SGD", "AED"]`. Unsupported currencies immediately reject with `UnsupportedCurrencyException`.
   - Defaults to `INR` if null/blank, and `MONTHLY` if interval is unspecified.
2. **Scheduled Price Activation**:
   - Queries `billing_plan_price_history` for any records with `status = 'SCHEDULED'` where `effective_start_date <= evaluationTime`.
   - Transitions their status to `ACTIVE`, supersedes previous active records (`status = 'SUPERSEDED'`, `effective_end_date = scheduled.effective_start_date`), and sets `superseded_price_id`.
3. **Effective Price Search**:
   - Executes JPQL query matching `(plan_id, status = 'ACTIVE', currency, interval)` bounded by `effective_start_date <= evaluationTime` and `(effective_end_date IS NULL OR effective_end_date > evaluationTime)`.
4. **Conflict Guard**:
   - If more than 1 active price satisfies the criteria simultaneously, an invariant failure is detected and [`ConflictingEffectivePriceException`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/domain/exception/ConflictingEffectivePriceException.java) is thrown to protect financial integrity.
5. **Legacy Catalog Bootstrapping**:
   - If no historical price record has been created yet for a legacy plan (e.g., imported prior to Module 05), the engine reads [`SubscriptionPlanEntity.price`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/entity/SubscriptionPlanEntity.java), auto-persists an initial baseline `PlanPriceHistoryEntity`, and produces a valid snapshot.
