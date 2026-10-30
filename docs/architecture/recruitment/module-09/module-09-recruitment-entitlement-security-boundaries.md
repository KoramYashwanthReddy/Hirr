# HirrApp Module 09 — Recruitment Entitlement Security Boundaries

**Document Reference:** `docs/architecture/recruitment/module-09/module-09-recruitment-entitlement-security-boundaries.md`  
**Module ID:** Module 09  
**Module Name:** Recruitment Security, Tenant Isolation & Data Integrity Architecture  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Enterprise SaaS Architect & Subscription Security Specialist  

---

## 1. Entitlement Security Principles & Invariants

HirrApp integrates subscription tiers (Free, Professional, Enterprise) that gate advanced recruitment capabilities. 

To maintain security, fairness, and system integrity, the entitlement architecture enforces four inviolable principles:

1. **Backend Authoritative Enforcement:** Frontend visibility controls (e.g. disabling an "AI Screen" button) are strictly presentation layer conveniences. Every restricted capability must be verified at the server-side service boundary.
2. **Entitlements Subordinate to RBAC & Tenant Isolation:** A paid subscription or enterprise plan NEVER overrides tenant boundaries or role permissions. A company owner with an Enterprise subscription CANNOT access another company's candidates, nor can an interviewer access salary offers simply because the company has a Pro tier.
3. **Core Candidate Rights Unrestricted:** Individual candidates are NEVER subject to paywalls for core job seeking rights:
   - Submitting applications to published jobs.
   - Viewing the sanitized status of their own applications.
   - Withdrawing an application.
   - Responding to formal job offers.
4. **Zero Cross-Tenant Entitlement Sharing:** An entitlement purchased by Company A cannot be used by Company B, even if the same user holds memberships in both companies.

---

## 2. Recruitment Entitlement Matrix & Tier Boundaries

As verified in `com.hyrrapp.modules.billing.entitlement.EntitlementCategory`, capabilities are categorized into six functional clusters:

| Entitlement Code | Feature Category | Description | Free Tier Policy | Pro Tier Policy | Enterprise Tier Policy | Backend Enforcement Hook |
| :--- | :--- | :--- | :---: | :---: | :---: | :--- |
| `REC_CORE_PIPELINE` | `CORE_RECRUITMENT` | Standard Kanban board & stage transitions | **UNRESTRICTED** | **UNRESTRICTED** | **UNRESTRICTED** | Permitted by default for all verified tenants. |
| `REC_SEATS_RECRUITER`| `SEATS_COLLABORATION`| Number of active recruiter / HM seats | Capped (e.g. 2 seats) | Capped (e.g. 10 seats) | Unlimited | Enforced during `company_members` invite creation. |
| `REC_AI_RESUME_PARSER`| `AI_AUTOMATION` | Automated resume parsing & skill extraction | Disabled | 100 parses / mo | Unlimited | Checked in `JobApplicationService.parseResume()`. |
| `REC_AUTO_SCREENING` | `AI_AUTOMATION` | AI-assisted rubric scoring & ranking | Disabled | Optional add-on | **ENABLED** | Checked in `ScreeningWorkflowController`. |
| `REC_CUSTOM_STAGES` | `CORE_RECRUITMENT` | Custom pipeline stage definition | Standard stages only | Up to 10 stages | Unlimited custom stages| Checked in `RecruitmentPipelineController.configureStage()`. |
| `REC_ANALYTICS_EXPORT`| `ANALYTICS_REPORTING`| CSV/Excel bulk export of pipeline funnel | Disabled | Enabled (Standard) | Enabled (Raw BI Feed) | Checked in `RecruitmentAnalyticsController.export()`. |
| `REC_PREHIRE_INTEG` | `PLATFORM_INTEGRATION`| Automated Checkr/FirstAdvantage integration| Manual checks only | Manual checks only | **ENABLED** | Checked in `PreHireController.initiateCase()`. |

---

## 3. Subscription Lifecycle: Expiration, Downgrade & Revocation

When a tenant's subscription changes, the system must handle transitions securely without corrupting historical recruitment records:

```
[ Subscription Event: EXPIRED / CANCELLED / DOWNGRADED ]
                       |
                       v
       [ Billing Webhook / Event Consumer ]
                       |
                       v
         [ 1. Invalidate Redis Entitlement Cache ]
            hirr:company:{cid}:entitlements
                       |
                       v
         [ 2. Update Subscription Status in PostgreSQL ]
                       |
                       v
         [ 3. Apply Grace Period Policy (Read-Only State) ]
```

### 3.1 Historical Data Preservation (No Data Destruction)
- **Policy:** If an Enterprise tenant with 5,000 candidate applications downgrades to Free tier (where active job limits or AI parsing are restricted), existing candidate applications, scorecards, and offers are **NEVER deleted or inaccessible**.
- **Read-Only Preservation:** The tenant retains full read access to historical recruitment records. Only *new* creation actions (e.g. creating a new requisition exceeding quota or running AI screening) are blocked with HTTP `402 Payment Required` or `403 Forbidden`.

### 3.2 Immediate Cache Purge
- To prevent users from continuing to consume paid AI features after a subscription is cancelled or revoked, the billing event handler immediately evicts `hirr:company:{companyId}:entitlements` from Redis.
- Subsequent calls fall back to PostgreSQL and evaluate to `FALSE`.

---

## 4. Open Business Decisions Awaiting Commercial Approval

The following subscription parameters are architectural placeholders and require executive/commercial sign-off:
1. **Decision OPEN-REC-ENT-01:** Exact numerical quotas for active job requisitions per tier (e.g., Free: 1, Pro: 5, Enterprise: Unlimited).
2. **Decision OPEN-REC-ENT-02:** Grace period duration before a delinquent account's active requisitions are automatically un-published (Proposed default: 14 days).
3. **Decision OPEN-REC-ENT-03:** Whether background check vendor integration costs are billed per-transaction or bundled into Enterprise subscription pricing.

---

**Next Artifact:** `module-09-module-dependency-and-requirements-traceability.md`

