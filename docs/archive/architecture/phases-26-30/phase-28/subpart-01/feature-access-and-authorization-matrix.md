# Module 28 — Feature Access and Authorization Matrix

## 1. Overview

The HirrApp recruitment platform categorizes capabilities strictly under **Recruitment Operations**. Module 28 explicitly governs runtime access permissions, role eligibility, tenant tenancy checks, and plan limits for all 8 recruitment features.

---

## 2. Definitive Feature Matrix

| Feature Key | Display Name | Entitlement Type | Default Free Limit | Company Starter | Company Pro | Enterprise Custom | Eligible Roles |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `APPLICATION_PIPELINE` | Candidate Pipeline Management | Boolean | Enabled (Basic) | Enabled (Standard) | Enabled (Custom Stages) | Enabled (Unlimited Stages) | `RECRUITER`, `COMPANY_ADMIN`, `SUPER_ADMIN` |
| `ADVANCED_SCREENING` | Advanced Candidate Screening | Boolean | Disabled | Disabled | Enabled | Enabled | `RECRUITER`, `COMPANY_ADMIN`, `SUPER_ADMIN` |
| `INTERVIEW_SCHEDULING` | Interview Scheduling Coordination | Metered Quota | 5 / month | 25 / month | 150 / month | Unlimited / Custom | `RECRUITER`, `COMPANY_ADMIN`, `SUPER_ADMIN` |
| `INTERVIEW_EVALUATION_SCORECARDS` | Structured Interview Scorecards | Boolean | Disabled | Enabled | Enabled | Enabled | `RECRUITER`, `COMPANY_ADMIN`, `SUPER_ADMIN` |
| `HIRING_DECISION_WORKFLOW` | Collaborative Decision Workflows | Boolean | Disabled | Disabled | Enabled | Enabled | `COMPANY_ADMIN`, `SUPER_ADMIN` |
| `OFFER_MANAGEMENT` | Formal Offer Generation & Delivery | Boolean | Disabled | Disabled | Enabled | Enabled | `COMPANY_ADMIN`, `SUPER_ADMIN` |
| `CANDIDATE_RECRUITER_MESSAGING` | Candidate Direct InMail Messaging | Metered Quota | 10 / month | 50 / month | 500 / month | Unlimited / Custom | `RECRUITER`, `COMPANY_ADMIN`, `SUPER_ADMIN` |
| `RECRUITMENT_ANALYTICS` | Hiring Analytics & Pipeline Velocity | Boolean | Disabled | Disabled | Enabled | Enabled | `COMPANY_ADMIN`, `SUPER_ADMIN` |

---

## 3. Role Authorization Hierarchies

### Platform Super Admin (`ROLE_SUPER_ADMIN`, `ROLE_ADMIN`)
- **Access Level:** Unrestricted cross-tenant oversight.
- **Enforcement Action:** Bypasses tenant membership verification. Can inspect company usage summaries, manually trigger quota reconciliations (`POST /api/v1/superadmin/entitlements/reconcile`), and perform administrative interventions.

### Company Administrator (`ROLE_COMPANY_ADMIN`, `CompanyRole.COMPANY_ADMIN`)
- **Access Level:** Authoritative administrative access scoped strictly to their verified `companyId`.
- **Enforcement Action:** Can access all plan-entitled recruitment capabilities including hiring decisions, offer management, and recruitment analytics. Can view company quota consumption and upgrade subscription tiers.

### Recruiter (`ROLE_RECRUITER`, `CompanyRole.RECRUITER`)
- **Access Level:** Operational recruitment workflows scoped to their assigned company.
- **Enforcement Action:** Permitted to execute pipeline transitions, candidate screening, interview scheduling (subject to quota), and direct messaging (subject to quota). Restricted from final offer approvals or changing subscription configurations.

### Candidate & General User (`ROLE_CANDIDATE`, `ROLE_USER`)
- **Access Level:** Strictly zero access to recruitment company capabilities.
- **Enforcement Action:** Any attempt to invoke recruitment enforcement endpoints or aspect-annotated recruiter actions is intercepted at Tier 2 and rejected with `403 Forbidden: INSUFFICIENT_ROLE`.

---

## 4. Reason Codes & Decision Outcomes

When checking or reserving capabilities, `EnforcementDecisionDto` returns structured, machine-readable reason codes:

| Reason Code | HTTP Status | Description | Action Required |
| :--- | :--- | :--- | :--- |
| `PERMITTED` | 200 OK | Capability permitted and quota capacity available. | Proceed with business execution. |
| `SUBSCRIPTION_INACTIVE` | 403 Forbidden | Company subscription is `EXPIRED`, `PAST_DUE`, or `INACTIVE`. | Redirect company owner to subscription billing portal. |
| `FEATURE_NOT_ENTITLED` | 403 Forbidden | Feature is not part of the active subscription plan. | Prompt user with plan upgrade modal. |
| `QUOTA_EXCEEDED` | 429 Too Many Requests | Monthly metered quota exhausted for billing cycle. | Notify user to wait for cycle reset or purchase top-up/upgrade. |
| `UNAUTHORIZED_TENANT` | 403 Forbidden | Caller does not have active membership in the target company. | Log security audit; deny operation. |
| `INSUFFICIENT_ROLE` | 403 Forbidden | User does not possess recruiter or admin privileges. | Deny access; prompt user regarding role elevation. |
| `SYSTEM_UNAVAILABLE` | 503 Service Unavailable | Entitlement evaluation service unreachable during fail-closed check. | Retry operation with exponential backoff. |

