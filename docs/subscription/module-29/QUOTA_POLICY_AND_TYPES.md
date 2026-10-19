# Module 29: Quota Policy & Supported Types

## 1. Supported Quota Types

The Quota Evaluation Engine supports five distinct operational quota types tailored to SaaS job management:

| Quota Type | Example Resource / Action | Enforcement Mechanism & Lifecycle Behavior |
| :--- | :--- | :--- |
| `COUNT` | Resume parsing, resume export, AI requests, API calls | Period-based discrete operation ceiling. Enforces that total completed actions do not exceed configured limits within the billing period. |
| `ACTIVE_RESOURCE`| Active job postings | High-water mark gauge checking the count of currently published/active resources. Archiving or deactivating a resource frees quota allowance. |
| `SEAT` | Recruiter company seats | Maximum simultaneous organization member seats permitted under the active subscription plan. |
| `STORAGE` | Candidate resume storage, portfolio documents | Enforces total byte quotas against authoritative document storage records. |
| `UNLIMITED` | Candidate searches, enterprise API calls | Explicit sentinel indicating no restrictive quota ceiling applies. Never confused with limit of zero. |

---

## 2. Limit Quantity Semantics

- **Explicit Zero (`limitQuantity = 0`)**: Strictly prohibits consumption. Feature is blocked with `DENIED_QUOTA_EXCEEDED` if any consumption is requested.
- **Explicit Unlimited (`limitQuantity = -1` or `limitType = UNLIMITED`)**: Bypasses quota blocking while continuing to track consumption for analytics and overage forecasting.
- **Positive Limit (`limitQuantity > 0`)**: Standard ceiling evaluated against `currentUsage + activeReservations`.
- **Missing Quota Policy**: Resolved through strict deterministic fallback:
  1. Account-level override
  2. Plan-level policy
  3. Module 26 plan entitlement numeric limit
  4. Global baseline metric policy
  5. Fail-safe policy (informational/unmetered metrics allowed; metered metrics blocked if unconfigured).
