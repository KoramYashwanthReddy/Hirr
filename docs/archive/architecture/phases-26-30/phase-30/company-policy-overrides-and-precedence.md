# Module 30 — Company Policy Overrides and Precedence

## 1. Core Principle & Governing Invariant

The governing security and business invariant of Module 30 states:

> **A company policy override can NEVER grant or enable a capability that the company does not possess under its canonical subscription plan.**

Company administrators have the authority to restrict or narrow what their organization utilizes (for security policies, workflow simplification, or compliance reasons), but they can **never** expand their privileges beyond what has been contractually purchased and entitled under their active subscription tier.

---

## 2. Deterministic 5-Tier Precedence Hierarchy

Every policy evaluation traverses a deterministic five-tier evaluation ladder. The evaluation evaluates fail-closed at each step:

```
+-------------------------------------------------------------------------+
| Tier 1: Security, Auth & Essential Operational Controls                |
| - Password reset, email verify, 2FA, billing receipts, security alerts   |
| -> If matched: PERMITTED (Bypasses all subsequent subscription checks)  |
+------------------------------------+------------------------------------+
                                     |
                                 Not Essential
                                     v
+-------------------------------------------------------------------------+
| Tier 2: Canonical Subscription & Feature Entitlement                    |
| - Evaluated via RecruitmentEntitlementEvaluationService                 |
| - Requires ACTIVE or TRIALING subscription status                       |
| - Requires feature to exist in assigned plan version                    |
| -> If inactive: DENIED_SUBSCRIPTION_INACTIVE                            |
| -> If unentitled: DENIED_FEATURE_NOT_ENTITLED                           |
| -> If service throws error: DENIED_DEPENDENCY_FAILURE                   |
+------------------------------------+------------------------------------+
                                     |
                                  Entitled
                                     v
+-------------------------------------------------------------------------+
| Tier 3: User Consent & Category-Level Opt-In                            |
| - Evaluated via NotificationPreference & Consent entities              |
| - Checks GDPR / privacy opt-ins for marketing / non-essential notices   |
| -> If user opted out: DENIED_USER_CONSENT                               |
+------------------------------------+------------------------------------+
                                     |
                                 Consented
                                     v
+-------------------------------------------------------------------------+
| Tier 4: Company Policy Overrides                                        |
| - Evaluated via CompanyPolicyOverrideEntity                             |
| - Checks if company admin explicitly set enabled = false                |
| -> If enabled == false: DENIED_COMPANY_OVERRIDE                         |
+------------------------------------+------------------------------------+
                                     |
                            Company Permitted
                                     v
+-------------------------------------------------------------------------+
| Tier 5: User Preferences & Quiet Hours                                  |
| - Evaluated via User Notification Preferences                           |
| - Checks local timezone quiet hours schedule                            |
| -> If inside quiet window: DENIED_SUPPRESSION                           |
+------------------------------------+------------------------------------+
                                     |
                             Outside Quiet Hours
                                     v
                           +-------------------+
                           |     PERMITTED     |
                           +-------------------+
```

---

## 3. Override Validation at Persistence Boundary

To prevent unauthorized configuration or malicious tampering, validation occurs at the mutation boundary when an administrator creates or updates an override:

```java
// SubscriptionAwarePolicyServiceImpl.setCompanyOverride()
EntitlementEvaluationResult entitlement = entitlementEvaluationService
        .evaluateEntitlement(companyId, request.getFeatureKey());

if (Boolean.TRUE.equals(request.getEnabled()) && !entitlement.isEntitled()) {
    throw new AccessDeniedException(
            "Cannot enable feature override '" + request.getFeatureKey() 
            + "': company does not possess this entitlement in its active subscription plan (" 
            + entitlement.getReason() + ")");
}
```

### Double-Layer Defense
Even in the event of an out-of-band database update (such as direct SQL injection or operator error setting `enabled = true` on `company_policy_overrides` for an unentitled feature):
1. During policy evaluation, **Tier 2 runs before Tier 4**.
2. When `evaluateEntitlement()` returns `isEntitled = false`, Tier 2 immediately terminates evaluation with `DENIED_FEATURE_NOT_ENTITLED` or `DENIED_SUBSCRIPTION_INACTIVE`.
3. Tier 4 is never reached.

---

## 4. Database Schema: `company_policy_overrides`

The overrides table enforces strict tenant scoping and unique constraints:

```sql
CREATE TABLE IF NOT EXISTS company_policy_overrides (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    feature_key VARCHAR(100) NOT NULL,
    policy_category VARCHAR(50) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT true,
    reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    CONSTRAINT uq_company_feature_category UNIQUE (company_id, feature_key, policy_category)
);

CREATE INDEX IF NOT EXISTS idx_company_policy_overrides_lookup 
ON company_policy_overrides(company_id, policy_category);
```

---

## 5. Audit Logging: `company_policy_override_audits`

Every modification to a company override (creation, modification, or deletion) generates an immutable audit record:

```sql
CREATE TABLE IF NOT EXISTS company_policy_override_audits (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    override_id UUID NOT NULL,
    company_id UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    feature_key VARCHAR(100) NOT NULL,
    policy_category VARCHAR(50) NOT NULL,
    action VARCHAR(20) NOT NULL, -- CREATED, UPDATED, DELETED
    previous_value JSONB,
    new_value JSONB,
    performed_by VARCHAR(100) NOT NULL,
    performed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    reason TEXT
);
```

### Audit Invariant
- **Non-repudiation**: The user identity (`performed_by`), timestamp, previous JSON snapshot, new JSON snapshot, and explicit reason are captured atomically within the same database transaction.
- **Traceability**: Company owners can inspect the full audit trail at `GET /api/v1/billing/policies/companies/{companyId}/audits`.

