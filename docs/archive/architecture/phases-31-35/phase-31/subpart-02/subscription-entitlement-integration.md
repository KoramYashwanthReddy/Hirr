# Module 31 — Subscription Entitlement Integration

## 1. Architectural Relationship with Modules 26–30

Module 31 does not invent a parallel or competing subscription system. Instead, it acts as a **consumer** of the authoritative subscription, plan builder, and policy services established in Modules 26 through 30:

```
[Module 26: Plan Lifecycle & Subscriptions]
       |
[Module 27: Feature Catalog & Dynamic Plan Builder (8 Canonical Features)]
       |
[Module 28: Runtime Entitlement Enforcement & Quotas]
       |
[Module 29: Payment Processing & Subscription Reconciliation]
       |
[Module 30: Subscription-Aware Policy Service & Company Overrides]
       |
       v  (Handshake via SubscriptionAwarePolicyService)
[Module 31: Recommendation & Next-Best-Action Engine]
```

---

## 2. Recommendation Capability Entitlement Mapping

In strict accordance with the roadmap, recommendations map to canonical recruitment capabilities:

| Recommendation Capability | Mapped Canonical Feature | Plan Tiers Permitted | Subscription Denial Behavior |
| :--- | :--- | :--- | :--- |
| **Candidate Discovery & Screening** | `ADVANCED_SCREENING` | Professional, Enterprise | Denied: `403 Forbidden` (`DENIED_FEATURE_NOT_ENTITLED`). Recruiter is directed to standard pipeline views. |
| **Recruiter Next Actions & Decision Alerts** | `HIRING_DECISION_WORKFLOW` | Professional, Enterprise | Denied: `403 Forbidden` (`DENIED_FEATURE_NOT_ENTITLED`). Recruiter workspace hides recommendation panel. |
| **Recruitment Analytics & Insights** | `RECRUITMENT_ANALYTICS` | Professional, Enterprise | Denied: `403 Forbidden` (`DENIED_FEATURE_NOT_ENTITLED`). Historical benchmark recommendations suppressed. |
| **Application Pipeline Reminders** | `APPLICATION_PIPELINE` | Starter, Professional, Enterprise | Basic stage reminders remain active on all paid tiers. |
| **Candidate Career Insights & Next Actions** | N/A (Candidate-Facing) | Free / Public for Job Seekers | Bypasses company subscription. Job seekers are not subject to recruiter company subscription tiers. |

---

## 3. Evaluation Flow & Code Integration

In `NextBestActionEngineImpl.java` and `CandidateDiscoveryServiceImpl.java`:

```java
// 1. Resolve Recruiter Company
Long companyId = resolveRecruiterCompany(principal);

// 2. Query Module 30 Policy Service
if (policyService != null && companyId != null) {
    PolicyEvaluationResult evaluation = policyService.evaluateRecommendationEligibility(
            companyId,
            "HIRING_DECISION_WORKFLOW",
            principal.getId(),
            correlationId
    );

    if (evaluation != null && !evaluation.isAllowed()) {
        if (evaluation.getDecisionOutcome() == PolicyDecisionOutcome.DENIED_SUBSCRIPTION_INACTIVE) {
            throw new AccessDeniedException("Recruiter recommendations disabled: company subscription is inactive");
        }
        if (evaluation.getDecisionOutcome() == PolicyDecisionOutcome.DENIED_FEATURE_NOT_ENTITLED) {
            throw new AccessDeniedException("Recruiter recommendations feature is not entitled under company's current subscription plan");
        }
        if (evaluation.getDecisionOutcome() == PolicyDecisionOutcome.DENIED_COMPANY_OVERRIDE) {
            throw new AccessDeniedException("Recruiter recommendations disabled by company administrative policy override.");
        }
        throw new AccessDeniedException("Recruiter recommendations access denied: " + evaluation.getReasonMessage());
    }
}
```

---

## 4. Guarantees & Constraints

1. **No Job-Posting Quota Contamination**: Recommendation features never gate job posting volume, job expiration, or sponsored listing placement.
2. **Fail-Closed on Service Failure**: If `SubscriptionAwarePolicyService` throws a dependency timeout or connection error, the evaluation returns `DENIED_DEPENDENCY_FAILURE`, guaranteeing that subscription boundaries cannot be bypassed during network partitions.
3. **No Hardcoded Plan Names**: Application code never inspects strings like `"PRO"` or `"ENTERPRISE"` directly; evaluations query canonical feature keys (`ADVANCED_SCREENING`, `HIRING_DECISION_WORKFLOW`) evaluated through the dynamic plan catalog.

