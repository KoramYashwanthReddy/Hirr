# Module 30 — Subscription-Aware Policy Architecture

## 1. Executive Summary

Module 30 establishes the policy decision and governance layer connecting HirrApp's subscription, plan, and entitlement engine (Modules 26–29) with downstream operational subsystems—specifically notification delivery (Modules 23–25), candidate recommendations, company-level administrative controls, and feature eligibility enforcement.

The fundamental engineering principle of Module 30 is **deterministic, hierarchical policy evaluation**:
1. **Precedence Invariant**: Company policy overrides and user preferences can **never** grant or enable an entitlement that the company's active subscription plan does not provide. Entitlements are bounded strictly by the canonical subscription contract evaluated via `RecruitmentEntitlementEvaluationService`.
2. **Essential Notification Immunity**: Critical system and transactional notifications (such as security alerts, password resets, email verifications, company invitations, legal notices, and billing receipts) bypass subscription state checks entirely. No organization or user can be denied essential operational communications due to subscription lapses, past-due invoices, or policy overrides.
3. **Canonical Recruitment Scope**: Entitlement checks govern exclusively the **8 canonical recruitment capabilities**:
   - `APPLICATION_PIPELINE`
   - `ADVANCED_SCREENING`
   - `INTERVIEW_SCHEDULING`
   - `INTERVIEW_EVALUATION_SCORECARDS`
   - `HIRING_DECISION_WORKFLOW`
   - `OFFER_MANAGEMENT`
   - `CANDIDATE_RECRUITER_MESSAGING`
   - `RECRUITMENT_ANALYTICS`
   Strictly **zero** job-posting quotas, job-listing promotions, sponsored placements, or artificial intelligence (AI) mechanisms are included.
4. **Deterministic Precedence Ladder**: All policy evaluation requests execute against a strict 5-tier evaluation hierarchy that evaluates fail-closed, auditing every step of the decision trail.
5. **Event-Driven Cache Consistency**: Changes to subscription state (activation, renewal, plan modification, cancellation, expiration) immediately invalidate cached policy decisions in Redis, ensuring microsecond-level synchronization across distributed cluster nodes.

---

## 2. End-to-End Architectural Topology

The following diagram illustrates the interaction between upstream triggers, the policy evaluation engine, the authoritative subscription services, and downstream delivery engines:

```mermaid
flowchart TD
    subgraph Triggers ["Evaluation Triggers"]
        NOTIF_REQ["Notification Dispatch (M23-25)"]
        REC_REQ["Recommendation Query (M31)"]
        UI_REQ["Company Settings / Feature Gate Check"]
    end

    subgraph PolicyEngine ["Module 30 Policy Evaluation Engine"]
        API["SubscriptionPolicyController"]
        SVC["SubscriptionAwarePolicyService"]
        CACHE[("Redis Cache (policy:*)")]
    end

    subgraph Authority ["Authoritative Domain Services"]
        M28_ENT["RecruitmentEntitlementEvaluationService (M28)"]
        M26_SUB["SubscriptionPlanRepository / CompanySubscriptionRepository (M26)"]
        M23_PREF["NotificationPreferenceService / UserConsent (M23)"]
        OVERRIDE_DB[("company_policy_overrides & audits (PostgreSQL)")]
    end

    subgraph Downstream ["Actionable Outcomes"]
        DISPATCH["Deliver Notification / Render Feature"]
        SUPPRESS["Suppress with Audited PolicyDecisionOutcome"]
    end

    NOTIF_REQ --> SVC
    REC_REQ --> SVC
    UI_REQ --> API --> SVC

    SVC --> CACHE
    CACHE -- "Cache Hit" --> EVAL_RES[PolicyEvaluationResult]
    CACHE -- "Cache Miss" --> TIER1["Tier 1: Essential Bypass Check"]

    TIER1 -- "Essential" --> PERMIT[PERMITTED]
    TIER1 -- "Non-Essential" --> TIER2["Tier 2: Canonical Entitlement Evaluation"]

    TIER2 -- "Inactive / Not Entitled" --> DENY_SUB[DENIED_SUBSCRIPTION_INACTIVE / DENIED_FEATURE_NOT_ENTITLED]
    TIER2 -- "Entitled" --> TIER3["Tier 3: User Consent & Category Opt-In"]

    TIER3 -- "Opted Out" --> DENY_CONSENT[DENIED_USER_CONSENT]
    TIER3 -- "Consented" --> TIER4["Tier 4: Company Policy Override Validation"]

    TIER4 -- "Company Disabled" --> DENY_COMP[DENIED_COMPANY_OVERRIDE]
    TIER4 -- "Company Allowed" --> TIER5["Tier 5: User Quiet Hours & Suppression Rules"]

    TIER5 -- "Suppressed / Quiet Hours" --> DENY_SUPP[DENIED_SUPPRESSION]
    TIER5 -- "Clean Pass" --> PERMIT

    PERMIT --> DISPATCH
    DENY_SUB --> SUPPRESS
    DENY_CONSENT --> SUPPRESS
    DENY_COMP --> SUPPRESS
    DENY_SUPP --> SUPPRESS
```

---

## 3. High-Level Core Subsystems

### 3.1 Policy Evaluation Engine (`SubscriptionAwarePolicyServiceImpl`)
The evaluation engine coordinates deterministic checks across security, subscription entitlements, company overrides, user consents, and quiet hours. It returns structured `PolicyEvaluationResult` instances detailing the exact `PolicyDecisionOutcome`, the timestamp of evaluation, the associated plan version, and human-readable diagnostic messages.

### 3.2 Company Policy Override Management
Permits company administrators (`COMPANY_ADMIN`, `COMPANY_OWNER`, or platform `SUPER_ADMIN`) to selectively disable entitled features or specific notification/recommendation channels at the tenant level. 
- **Enforcement Rule**: Any administrative request attempting to enable a feature override for a capability that the company does not possess under its active subscription plan is rejected immediately with an HTTP 403 `AccessDeniedException`.
- **Tamper Protection**: Even if a rogue database record exists with `enabled = true` for an unentitled feature, Tier 2 evaluation halts evaluation before Tier 4 is reached, guaranteeing fail-closed entitlement integrity.

### 3.3 Event-Driven Cache Invalidation
Subscribes to transactional outbox and domain events emitted by Module 26 and Module 29:
- `SUBSCRIPTION_ACTIVATED`
- `SUBSCRIPTION_RENEWED`
- `SUBSCRIPTION_PLAN_CHANGED`
- `SUBSCRIPTION_CANCELLED`
- `SUBSCRIPTION_EXPIRED`
Upon receipt, cache keys tagged with tenant identifiers (`policy:eval:{companyId}:*` and `policy:eligibility:{companyId}`) are purged synchronously from Redis, eliminating stale policy decisions.

### 3.4 Administrative Policy Console
A responsive, WCAG 2.1 AA compliant, tabbed administrative interface implemented in vanilla JavaScript, HTML5, and CSS3. Allows company administrators to view active plan feature entitlements, configure company overrides, inspect comprehensive audit logs, and simulate policy evaluations in real time without external frameworks.

---

## 4. Key Architectural Decisions (ADRs)

### ADR-30.1: Deterministic 5-Tier Policy Hierarchy
- **Context**: Multiple entities (platform security, subscription tier, company administrators, and individual users) exert control over whether an action, notification, or recommendation may occur. Without a deterministic order, conflicting rules could permit unauthorized usage or silence critical operational alerts.
- **Decision**: Impose a strict top-down evaluation order:
  1. *Tier 1: Security & Essential Operational Controls* (Auth, billing receipts, account alerts always pass).
  2. *Tier 2: Canonical Subscription Entitlements* (Subscription must be `ACTIVE` or `TRIALING` and feature entitled).
  3. *Tier 3: User Consent & Explicit Opt-Ins* (GDPR/privacy consent and category enablement).
  4. *Tier 4: Company Policy Overrides* (Tenant-wide restrictions or channel suppressions).
  5. *Tier 5: User Preferences & Quiet Hours* (Personal schedules, channel mute, delivery frequency).
- **Consequence**: Guaranteed predictable evaluations across all integration points with zero policy ambiguity.

### ADR-30.2: Fail-Closed Dependency Resiliency
- **Context**: If the underlying subscription database, Redis cluster, or entitlement service experiences intermittent network partitions or unexpected exceptions, policy evaluation must protect the system from unauthorized capability access.
- **Decision**: Any unhandled exception during entitlement lookup results in `PolicyDecisionOutcome.DENIED_DEPENDENCY_FAILURE` (fail-closed), accompanied by an alert logged with tenant context. Essential notifications, however, do not query the entitlement engine and continue uninterrupted.

### ADR-30.3: Multi-Tenant Policy Override Isolation
- **Context**: Multi-tenant platforms must guarantee that company administrative actions cannot read, alter, or influence the policy configurations of other tenants.
- **Decision**: All administrative endpoints enforce tenant membership checks via `CompanyMemberRepository`. Endpoints require `hasRole('SUPER_ADMIN')` or `(hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER') and memberOf(companyId))`. All JPA operations filter explicitly on `company_id`.

