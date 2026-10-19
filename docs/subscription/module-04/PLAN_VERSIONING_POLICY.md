# HirrApp Subscription Platform — Module 04: Plan Versioning Policy & Immutability

## 1. Version Lifecycle States

Every plan version transitions through an explicit lifecycle governed by [`PlanVersionStatus`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/entity/PlanVersionStatus.java):

| State | Editable? | Purchasable by New Subscriptions? | Referenced by Existing Subscriptions? | Transition Next States |
|---|---|---|---|---|
| `DRAFT` | **Yes** (Commercial & presentation terms) | **No** | **No** | `PUBLISHED`, `ARCHIVED` |
| `PUBLISHED` | **No** (Strictly Immutable) | **Yes** (if parent plan is active) | **Yes** | `RETIRED` |
| `RETIRED` | **No** (Strictly Immutable) | **No** | **Yes** (Grandfathered terms) | `ARCHIVED` |
| `ARCHIVED` | **No** (Terminal audit state) | **No** | Historical audit only | None (Terminal) |

---

## 2. Commercial Term Immutability

Once a version transitions to `PUBLISHED`:
1. **Price, Currency, Billing Interval, Trial Days, Features, and Limits are LOCKED.**
2. Any attempt to update commercial terms on a non-draft version throws [`PlanVersionImmutableException`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/domain/exception/PlanVersionImmutableException.java).
3. **Price Revision Flow:** To introduce a new price, quota, or billing interval:
   * The administrator calls `cloneVersionAsDraft(sourceVersionId, changeSummary)`.
   * A new version (e.g. Version 2) is created in `DRAFT` state with the cloned configuration.
   * The administrator edits the commercial terms on the draft.
   * The draft is validated and published via `publishVersion(version2Id)`.
   * Version 1 is automatically transitioned to `RETIRED` with `effectiveEndDate = now()`.
   * Existing customers on Version 1 continue on their grandfathered pricing without disruption.
   * New checkout orders automatically reference Version 2.
