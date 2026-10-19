# Module 26: Centralized Subscription Entitlement Engine — Architecture

## 1. Executive Summary

Module 26 establishes HirrApp's **Centralized Subscription Entitlement Engine**, an authoritative, deterministic evaluation and enforcement layer determining capability access, numeric limits, and quota enforcement across multi-tenant organizations and individual subscribers.

The engine establishes a clear distinction between:
- **Subscription Entitlements**: Authoritative capabilities and limits granted by the active subscription and immutable plan version.
- **Application Authorization (RBAC)**: User roles (e.g., `COMPANY_OWNER`, `RECRUITER`, `CANDIDATE`) governing operational permissions within an account.
- **Feature Flags**: Platform-wide operational controls enabling or disabling specific capabilities globally.
- **Usage Limits & Quotas**: Quantitative thresholds (e.g., active job postings, recruiter seats, resume export credits) evaluated against live or cached usage.

---

## 2. Core Architecture & Component Diagram

```mermaid
flowchart TD
    Client["Client / Browser / API Consumer"] --> Gateway["API Gateway / Spring Security"]
    Gateway --> Guard["BillingOwnershipGuard\n(Tenant Isolation & IDOR Defense)"]
    Guard --> Engine["EntitlementEvaluationService\n(Central Decision Engine)"]
    
    subgraph "12-Step Authoritative Evaluation Pipeline"
        Engine --> Step1["1. Authenticate Principal"]
        Step1 --> Step2["2. Resolve & Authorize Billing Account\n(Individual or Company Member)"]
        Step2 --> Step3["3. Platform Definition Availability Check\n(billing_entitlement_definitions)"]
        Step3 --> Step4["4. Active Administrative Overrides\n(billing_entitlement_overrides)"]
        Step4 --> Step5["5. Authoritative Subscription Resolution\n(billing_subscriptions)"]
        Step5 --> Step6["6. Subscription Lifecycle State Policy\n(SubscriptionTransitionPolicy)"]
        Step6 --> Step7["7. Provisioned Plan Entitlements\n(billing_subscription_entitlements)"]
        Step7 --> Step8["8. Plan Version & Tier Defaults"]
        Step8 --> Step9["9. Quota & Usage Limit Evaluation"]
        Step9 --> Step10["10. Record Evaluation Audit Log\n(billing_entitlement_evaluations)"]
    end

    Step10 --> Decision["EntitlementDecisionDto\n(ALLOWED / DENIED with Reason Code)"]
    Decision --> Enforcement["Enforcement Boundary\n(Controllers / Service Layer)"]
```

---

## 3. Key Design Decisions

1. **Server-Authoritative Evaluation**:
   Client requests never supply entitlement claims or status assertions. The engine derives context solely from the verified JWT principal and database state.
2. **Deterministic Evaluation Order**:
   Overrides take precedence over plan entitlements; platform-wide disablement overrides all; unauthenticated or cross-tenant access is immediately denied.
3. **Multi-Tenant Ownership Scoping**:
   Supports both Individual (`INDIVIDUAL_USER`) and Company (`COMPANY`) billing accounts. Company members (owners, admins, recruiters) inherit their organization's subscription entitlements while maintaining role isolation.
4. **Lifecycle State Machine Alignment**:
   Directly leverages `SubscriptionTransitionPolicy`:
   - `ACTIVE` and `TRIALING`: Full entitlement.
   - `IN_GRACE_PERIOD`: Permitted with `IN_GRACE_PERIOD_ALLOWED` reason during payment recovery.
   - `PAST_DUE`, `CANCELED`, `EXPIRED`, `SUSPENDED`, `INCOMPLETE`: Strictly denied.
5. **Auditable Evaluation Trail**:
   All diagnostic evaluations and tenant checks persist structured audit records in `billing_entitlement_evaluations` for compliance and observability.
