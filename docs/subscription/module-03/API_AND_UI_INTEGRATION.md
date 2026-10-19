# HirrApp Subscription Platform — Module 03: API & UI Integration

## 1. REST API Endpoints

The lifecycle engine exposes authoritative state inspection and mutation operations under [`SuperAdminBillingController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/controller/SuperAdminBillingController.java) at `/api/v1/superadmin/billing`:

| Method | Endpoint | Authorization | Description |
|---|---|---|---|
| `GET` | `/subscriptions/{id}/lifecycle-status` | `ROLE_SUPER_ADMIN` | Returns authoritative lifecycle status, entitlements, billability, and allowed next transitions using [`SubscriptionLifecycleStatusDto`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/dto/SubscriptionLifecycleStatusDto.java). |
| `POST` | `/subscriptions/{id}/cancel` | `ROLE_SUPER_ADMIN` | Cancels subscription with parameters `immediate` (boolean) and `reason`. |
| `POST` | `/subscriptions/{id}/revoke-cancellation` | `ROLE_SUPER_ADMIN` | Revokes scheduled cancellation if `currentPeriodEnd` has not elapsed. |
| `POST` | `/subscriptions/{id}/suspend` | `ROLE_SUPER_ADMIN` | Suspends active or trialing subscription for review. |
| `POST` | `/subscriptions/{id}/unsuspend` | `ROLE_SUPER_ADMIN` | Unsuspends a previously suspended subscription. |

---

## 2. DTO Serialization & Security

1. **Information Protection**:
   `SubscriptionLifecycleStatusDto` exposes only client-safe lifecycle information:
   * `subscriptionId`, `companyId`, `companyName`, `planCode`, `planName`
   * `status`, `permittedNextTransitions`, `terminalState`
   * `entitlementsPermitted`, `billable`, `renewable`
   * `currentPeriodStart`, `currentPeriodEnd`, `cancelAtPeriodEnd`, `canceledAt`, `cancelReason`
   * Internal DB implementation details and sensitive credentials are never serialized.
2. **Fail-Closed Security**:
   Super Admin endpoints require Spring Security pre-authorization (`ROLE_SUPER_ADMIN`), ensuring unauthenticated or low-privilege actors cannot trigger state mutations.

---

## 3. Frontend Integration

* The Super Admin billing console ([`index.html`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/superadmin/billing/index.html)) communicates with the lifecycle APIs to render accurate subscription status badges (`ACTIVE`, `TRIALING`, `CANCEL_SCHEDULED`, `PAST_DUE`, `CANCELED`, etc.).
* Dynamic actions (Cancel Subscription, Suspend, Revoke Cancellation) are enabled or disabled based on `permittedNextTransitions` and `terminalState` values returned by `/lifecycle-status`.
