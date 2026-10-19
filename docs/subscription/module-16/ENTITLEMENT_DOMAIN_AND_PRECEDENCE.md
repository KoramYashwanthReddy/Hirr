# ENTITLEMENT DOMAIN & PRECEDENCE

## Module 16 — HirrApp Subscription Platform

---

## 1. Domain Models

### 1.1 Entitlement Value Types (`EntitlementValueType`)
- `BOOLEAN`: Flag capability (e.g., `CANDIDATE_SEARCH`, `AI_MATCHING`, `CUSTOM_BRANDING`, `API_ACCESS`).
- `NUMERIC`: Bounded integer quota (e.g., `JOB_POSTINGS: 50`, `RECRUITER_SEATS: 10`, `RESUME_EXPORTS: 100`).
- `UNLIMITED`: Unrestricted access (`numericValue = -1L`).

### 1.2 Entitlement Sources (`EntitlementSource`)
1. `ADMIN_OVERRIDE`: Authorized manual override applied by Super Admin.
2. `PROMOTIONAL`: Temporary marketing or trial entitlement grants.
3. `ADDON`: Purchased modular add-ons.
4. `PLAN`: Authoritative baseline derived from the purchased plan or plan version.

### 1.3 Entitlement Statuses (`EntitlementStatus`)
- `ACTIVE`: Currently granted and effective.
- `EXPIRED`: Lapsed past `effectiveTo` timestamp.
- `SUSPENDED`: Temporarily paused due to dunning or policy.
- `REVOKED`: Explicitly cancelled or removed.

---

## 2. Precedence Evaluation Rules

When evaluating whether a billing account is entitled to a feature or checking a numeric quota:

```
+-------------------------------------------------------------+
| Check Active Administrative Overrides (billing_entitlement_overrides) |
| - Filter by billing_account_id & feature_code               |
| - Filter by status == 'ACTIVE'                              |
| - Filter by effective_from <= now <= effective_to           |
+-------------------------------------------------------------+
                              |
                [Found active override?]
                 /                    \
              YES                      NO
              /                          \
+---------------------------+   +---------------------------------------+
| Use Override Value        |   | Check Subscription Plan Entitlements   |
| (Boolean or Numeric limit)|   | (billing_subscription_entitlements)   |
+---------------------------+   | - Filter by subscription_id & feature |
                                | - Filter by status == 'ACTIVE'        |
                                | - Filter by now <= effective_to       |
                                +---------------------------------------+
                                                   |
                                       [Found active plan entitlement?]
                                        /                             \
                                     YES                               NO
                                     /                                   \
                       +----------------------------+   +-------------------------------+
                       | Use Plan Entitlement Value |   | Default: Denied / Quota = 0   |
                       +----------------------------+   +-------------------------------+
```

### Key Precedence Principles:
1. **Administrative Overrides Take Precedence**: Allows customer support to unblock a company or grant emergency seats without modifying the baseline subscription plan.
2. **Deterministic Fallback**: The moment an override expires (`effectiveTo < LocalDateTime.now()`), the system automatically reverts to the underlying plan entitlement.
3. **No Baseline Tampering**: Overrides are stored in a dedicated `billing_entitlement_overrides` audit table, preserving original plan entitlements untouched.
