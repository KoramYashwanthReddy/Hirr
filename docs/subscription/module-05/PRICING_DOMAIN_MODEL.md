# HirrApp Subscription Platform — Module 05: Pricing Domain Model

## 1. Executive Summary

Module 05 introduces an enterprise-grade, centralized, and financially safe **Advanced Pricing & Price History Engine** for the HirrApp subscription platform. Building upon the foundational domain entities from Modules 01–03 and the immutable plan-versioning architecture established in Module 04, Module 05 guarantees mathematical precision, explicit currency validation, unambiguous point-in-time price resolution, and complete historical auditability.

---

## 2. Domain Entities & Value Objects Architecture

```mermaid
classDiagram
    class SubscriptionPlanEntity {
        +Long id
        +String code
        +String name
        +BigDecimal price
        +String currency
        +BillingInterval billingInterval
        +PlanStatus status
        +PlanAudience audience
    }

    class PlanPriceHistoryEntity {
        +Long id
        +Long planId
        +String planCode
        +Long planVersionId
        +BigDecimal amount
        +String currency
        +BillingInterval billingInterval
        +PricingType pricingType
        +PriceStatus status
        +Instant effectiveStartDate
        +Instant effectiveEndDate
        +Long supersededPriceId
        +String changeReason
        +String createdBy
        +Instant createdAt
        +Long version
    }

    class PlanPriceSnapshot {
        +Long priceId
        +Long planId
        +String planCode
        +Long planVersionId
        +Money money
        +BillingInterval billingInterval
        +PricingType pricingType
        +PriceStatus status
        +Instant effectiveStartDate
        +Instant effectiveEndDate
        +Instant evaluationTimestamp
    }

    class Money {
        +BigDecimal amount
        +String currency
    }

    class PriceStatus {
        <<enumeration>>
        ACTIVE
        SCHEDULED
        SUPERSEDED
        CANCELLED
    }

    class PricingType {
        <<enumeration>>
        STANDARD
        PROMOTIONAL
        GRANDFATHERED
        TIERED
    }

    SubscriptionPlanEntity "1" --> "0..*" PlanPriceHistoryEntity : price history
    PlanPriceHistoryEntity --> PriceStatus : status
    PlanPriceHistoryEntity --> PricingType : pricingType
    PlanPriceSnapshot --> Money : encapsulates
```

### 2.1 Relationship to Plan Catalog & Versions
- **Primary Source of Commercial Truth**: Prices are formally modeled in [`PlanPriceHistoryEntity`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/entity/PlanPriceHistoryEntity.java) linked to both parent `plan_id` and optional `plan_version_id`.
- **Plan Mirror Consistency**: For backward compatibility with legacy consumers and rapid catalog queries, [`SubscriptionPlanEntity.price`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/entity/SubscriptionPlanEntity.java) maintains an active mirror that is synchronously updated whenever an immediate price change occurs or when scheduled prices activate.
- **Optimistic Locking**: Every price history record features `@Version private Long version;` to prevent race conditions during concurrent administrative price updates.

---

## 3. Financial Precision & Monetary Invariants

1. **Strict `BigDecimal` Representation**:
   - Floating point arithmetic (`float`, `double`) is strictly banned across all financial domain classes, DTOs, and services.
   - All amounts are normalized to scale 2 using `RoundingMode.HALF_UP`.
2. **Explicit Currency Boundaries**:
   - Free-form strings or null currencies are rejected.
   - All monetary amounts must correspond to ISO-4217 supported currencies (`USD`, `EUR`, `GBP`, `INR`, `CAD`, `AUD`, `SGD`, `AED`).
3. **Non-Negative Invariant**:
   - Monetary amounts must satisfy `amount >= 0.00`.
   - Free plans and trials are modeled explicitly with `amount == 0.00` and `PricingType.STANDARD`. Negative prices throw [`InvalidPricingConfigurationException`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/domain/exception/InvalidPricingConfigurationException.java).

---

## 4. Domain Invariant Checklist

| Invariant | Enforcement Mechanism | Failure Outcome |
| :--- | :--- | :--- |
| Currency must be supported ISO code | `SUPPORTED_CURRENCIES` validation | `UnsupportedCurrencyException` (HTTP 400) |
| Amount must be non-negative (>= 0.00) | Domain pre-condition check | `InvalidPricingConfigurationException` (HTTP 400) |
| Explicit scale 2 | `amount.setScale(2, RoundingMode.HALF_UP)` | Deterministic decimal precision |
| No simultaneous overlapping active prices | JPQL `findEffectivePricesForPlan` uniqueness | `ConflictingEffectivePriceException` (HTTP 409) |
| Non-destructive price change | Supersession pointer (`supersededPriceId`) | History immutable; previous record retained |
| Concurrency safety | `@Version` optimistic locking on history | `OptimisticLockException` / rollback |
