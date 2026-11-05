# Module 17: Notification Policy Service Architecture

## 1. Current Architecture Findings & Service Boundary
During Step 1 inspection of the repository (`services/pom.xml` and Modules 1–16 implementations):
- `hyrrapp-notification-service` is the dedicated, independently buildable Notification Service owning the `notification_db` database boundary (`notifications`, `notification_preferences`, `notification_delivery_records`, `notification_consumer_inbox`).
- No separate `hyrrapp-notification-policy-service` Maven artifact exists. Introducing a separate microservice solely for policy evaluation would create synchronous network round-trips and circular dependencies between `NotificationServiceImpl` and the policy engine.
- Accordingly, Module 17 implements [`NotificationPolicyService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/NotificationPolicyService.java) within `hyrrapp-notification-service` as a self-contained, deterministic policy engine with dedicated persistence tables (`notification_policies` and `notification_policy_versions`), cleanly separated from transport/delivery adapters.

## 2. Integration with the Notification Lifecycle

```
CreateNotificationCommand / Domain Event
          |
          v
+-------------------------------------------------------------+
| NotificationServiceImpl.createNotification                  |
|  1. Validate command & enforce caller tenant boundary       |
|  2. Check idempotencyKey                                    |
|  3. Invoke NotificationPolicyService.evaluate(...)          |
+---------+---------------------------------------------------+
          |
          v
+-------------------------------------------------------------+
| NotificationPolicyService.evaluate(...)                     |
|  - Contract version & tenant isolation guard                |
|  - Recipient account status & role eligibility guard        |
|  - Module 15 NotificationConsentPolicyEvaluator (fresh)     |
|  - Versioned NotificationPolicy specificity & precedence    |
|  - Equal-precedence restrictive conflict resolution         |
|  - Priority clamping & operational channel intersection     |
+---------+---------------------------------------------------+
          |
          +---> REJECT / SUPPRESS: Do not dispatch; log reason codes
          |
          +---> DEFER: Persist Notification in PENDING state with
          |            effectivePriority, policyKey & policyVersion
          |
          +---> ALLOW: Persist Notification in ACCEPTED -> PROCESSING
                       -> COMPLETED with effectivePriority, policyKey,
                       policyVersion & dispatch only permittedChannels
```

## 3. Responsibilities vs. Non-Responsibilities
### Responsibilities
- Deterministically evaluate notification eligibility, recipient role rules, priority clamping, and permitted delivery channels.
- Manage versioned policy definitions (`DRAFT`, `ACTIVE`, `INACTIVE`, `SUPERSEDED`, `ROLLED_BACK`) with optimistic locking (`@Version lockVersion`).
- Enforce that mandatory security notifications (`ESSENTIAL_SECURITY_AND_COMPLIANCE`) and recipient consent opt-outs (`NotificationConsentPolicyEvaluator`) cannot be bypassed by policy rules.
- Provide zero-side-effect dry-run previews (`POST /api/v1/admin/notification-policies/preview`).

### Non-Responsibilities (Reserved for Later Modules)
- Email template authoring and localization (Modules 18–19).
- Multi-provider SMTP failover and bounce webhooks (Modules 21–22).
- Quiet hours and digest batching (Module 23).
- Subscription-tier entitlement policy rules (Module 30).

## 4. Caching & Failure Handling
- Active policies are cached in memory for a bounded `30-second` TTL (`ACTIVE_POLICY_CACHE_TTL_NANOS`) and immediately invalidated upon any create/update/activate/deactivate/rollback mutation.
- Recipient consent (`NotificationConsentPolicyEvaluator`) and tenant authorization are **never cached** — they are evaluated fresh on every request.
- If the policy store is unavailable:
  - `ESSENTIAL_SECURITY_AND_COMPLIANCE` notifications fall back to the built-in mandatory security baseline (`ALLOW`, `CRITICAL` priority, `IN_APP, EMAIL`).
  - All non-essential notifications **fail closed** (`REJECT` with `POLICY_EVALUATION_UNAVAILABLE`).

