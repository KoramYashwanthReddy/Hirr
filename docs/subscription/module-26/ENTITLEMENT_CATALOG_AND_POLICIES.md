# Module 26: Entitlement Catalog & Policy Matrix

## 1. Entitlement Definition Catalog

The catalog defines the complete set of capabilities, quantitative quotas, and functional feature gates available across HirrApp:

| Feature Code | Feature Name | Category | Value Type | Default Free | Description |
|---|---|---|---|---|---|
| `JOB_POSTINGS` | Active Job Postings | `CORE_RECRUITMENT` | `NUMERIC` | 5 | Max concurrent active job postings |
| `RECRUITER_SEATS` | Recruiter Seats | `SEATS_COLLABORATION` | `NUMERIC` | 1 | Team member recruiter seats |
| `RESUME_EXPORTS` | Resume Exports | `CANDIDATE_SOURCING` | `NUMERIC` | 2 | Monthly candidate resume downloads |
| `CANDIDATE_SEARCH` | Candidate Database Search | `CANDIDATE_SOURCING` | `BOOLEAN` | `false` | Full candidate pool search & filters |
| `AI_MATCHING` | AI Candidate Match Scoring | `AI_AUTOMATION` | `BOOLEAN` | `false` | Automated match scoring for jobs |
| `ADVANCED_ANALYTICS` | Advanced Recruitment Analytics | `ANALYTICS_REPORTING` | `BOOLEAN` | `false` | Cohort and funnel conversion reports |
| `CUSTOM_BRANDING` | Custom Employer Branding | `CORE_RECRUITMENT` | `BOOLEAN` | `false` | White-labeled career page & emails |
| `API_ACCESS` | REST API & Webhooks Access | `PLATFORM_INTEGRATION` | `BOOLEAN` | `false` | Programmatic API & webhook events |
| `DEDICATED_SUPPORT` | Dedicated Account Manager | `CORE_RECRUITMENT` | `BOOLEAN` | `false` | Priority 1-hour SLA & support |
| `AUTOMATION_WORKFLOWS` | Workflow Automation Rules | `AI_AUTOMATION` | `BOOLEAN` | `false` | Automated status progression triggers |
| `RESUME_PARSING` | Automated Resume Parsing | `CANDIDATE_SOURCING` | `BOOLEAN` | `false` | NLP parsing into candidate profiles |

---

## 2. Subscription Lifecycle Policy Matrix

| Subscription Status | Entitled? | Reason Code Returned | Policy Behavior |
|---|---|---|---|
| `ACTIVE` | **YES** | `ENTITLED_BY_PLAN` | Full access to plan-included features and limits. |
| `TRIALING` | **YES** | `ENTITLED_BY_PLAN` | Trial access with reason note. |
| `CANCEL_SCHEDULED` | **YES** | `ENTITLED_BY_PLAN` | Active until current paid period ends. |
| `IN_GRACE_PERIOD` | **YES** | `IN_GRACE_PERIOD_ALLOWED` | Payment recovery window active; continued access. |
| `PAST_DUE` | **NO** | `SUBSCRIPTION_PAST_DUE` | Dunning window expired; paid access restricted. |
| `CANCELED` | **NO** | `SUBSCRIPTION_CANCELED` | Subscription terminated. |
| `EXPIRED` | **NO** | `SUBSCRIPTION_EXPIRED` | Natural conclusion without renewal. |
| `SUSPENDED` | **NO** | `SUBSCRIPTION_SUSPENDED` | Administrative or fraud hold. |
| `INCOMPLETE` | **NO** | `SUBSCRIPTION_INCOMPLETE` | Initial checkout unverified or payment pending. |

---

## 3. Administrative Overrides & Exceptions

Super Admins can grant or restrict capabilities through time-limited overrides (`billing_entitlement_overrides`):
- **Precedence**: Evaluated immediately after platform definitions, overriding plan constraints.
- **Expiration Safety**: Overrides with `effective_to < now` are automatically ignored.
- **Audit Logging**: Reason and granting admin identity are permanently recorded.
- **Revocation**: Can be immediately revoked via `DELETE /api/v1/billing/admin/entitlements/overrides/{id}`.
