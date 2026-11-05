# Module 30 — Recommendation Feature Eligibility

## 1. Overview and Architectural Scope

HirrApp's upcoming roadmap phase (Phase 7: Modules 31–33) introduces candidate matching, stage recommendations, and automated workflow triggers. Module 30 establishes the upstream eligibility foundation for recommendation queries, ensuring that recommendation calculations, scoring passes, and UI widgets are served strictly to organizations holding entitled subscription tiers.

### Strict Non-AI Constraint
In strict adherence to the project charter, all candidate recommendations in HirrApp operate via **deterministic heuristic algorithms, attribute matching, score weighting, and structured rule engines**. There are **strictly NO machine learning models, large language models (LLMs), deep learning embeddings, or AI neural networks** employed in recommendation generation or evaluation.

---

## 2. Canonical Recommendation Features & Tier Entitlements

Recommendation and automation features map directly to three canonical recruitment capabilities:

| Recommendation Capability | Mapped Canonical Feature Key | Description | Required Subscription Tier |
| :--- | :--- | :--- | :--- |
| **Deterministic Screening Match** | `ADVANCED_SCREENING` | Algorithmic scoring of applicant skills, experience duration, and location against job criteria. | Professional, Enterprise |
| **Workflow Stage Recommendations** | `HIRING_DECISION_WORKFLOW` | Rule-based suggestions to advance, reject, or hold candidates based on completed interview scorecards. | Professional, Enterprise |
| **Hiring Pipeline Insights & Benchmarks**| `RECRUITMENT_ANALYTICS` | Comparative stage velocity and bottleneck recommendations computed across historical pipeline metrics. | Professional, Enterprise |

*Note: Starter plans include basic pipeline management (`APPLICATION_PIPELINE`) and interview scheduling (`INTERVIEW_SCHEDULING`), but are not entitled to advanced screening or recruitment analytics.*

---

## 3. Recommendation Evaluation Flow

Before executing any recommendation computation, the recommendation engine (or API endpoint) invokes `SubscriptionAwarePolicyService.evaluatePolicy()` with `policyCategory = RECOMMENDATION_ELIGIBILITY`:

```mermaid
sequenceDiagram
    autonumber
    participant RecEngine as Candidate Recommendation Engine
    participant PolicySvc as SubscriptionAwarePolicyService
    participant EntitleSvc as RecruitmentEntitlementEvaluationService (M28)
    participant OverrideRepo as CompanyPolicyOverrideRepository
    participant AuditLog as CompanyPolicyOverrideAuditRepository

    RecEngine->>PolicySvc: evaluatePolicy(companyId, featureKey="ADVANCED_SCREENING", category=RECOMMENDATION_ELIGIBILITY)
    
    rect rgb(240, 248, 255)
        Note over PolicySvc: Step 1: Check Subscription Entitlement
        PolicySvc->>EntitleSvc: evaluateEntitlement(companyId, "ADVANCED_SCREENING")
        EntitleSvc-->>PolicySvc: EntitlementEvaluationResult (isEntitled=true/false)
    end

    alt Feature Not Entitled / Subscription Inactive
        PolicySvc-->>RecEngine: PolicyEvaluationResult(permitted=false, outcome=DENIED_FEATURE_NOT_ENTITLED)
        Note over RecEngine: Return empty recommendations / upgrade prompt
    else Feature Entitled
        rect rgb(255, 250, 240)
            Note over PolicySvc: Step 2: Check Company Policy Override
            PolicySvc->>OverrideRepo: findByCompanyIdAndFeatureKeyAndCategory(companyId, "ADVANCED_SCREENING", RECOMMENDATION_ELIGIBILITY)
            OverrideRepo-->>PolicySvc: Optional<OverrideEntity>
        end
        alt Override Disabled by Company Admin
            PolicySvc-->>RecEngine: PolicyEvaluationResult(permitted=false, outcome=DENIED_COMPANY_OVERRIDE)
            Note over RecEngine: Suppress recommendations per company policy
        else Clean Permitted
            PolicySvc-->>RecEngine: PolicyEvaluationResult(permitted=true, outcome=PERMITTED)
            Note over RecEngine: Execute deterministic heuristic scoring & return matches
        end
    end
```

---

## 4. Policy Decision Outcomes for Recommendations

The engine returns standardized outcomes encapsulated in `PolicyDecisionOutcome`:

1. `PERMITTED`:
   - Subscription is `ACTIVE` or `TRIALING`.
   - The mapped canonical feature is active in the company's assigned plan version.
   - No company override has disabled recommendation eligibility for this capability.
   - Recommendation computation proceeds.

2. `DENIED_SUBSCRIPTION_INACTIVE`:
   - The company's subscription is in `CANCELED`, `EXPIRED`, `PAST_DUE`, or `UNPAID` status.
   - Recommendation computation is aborted immediately. UI displays a banner indicating subscription reactivation is required.

3. `DENIED_FEATURE_NOT_ENTITLED`:
   - Subscription is active, but the company is subscribed to a tier (e.g., Starter) that lacks the capability, or the dynamic plan builder excluded it.
   - Recommendation queries return an empty set or a structured upsell recommendation to upgrade to Professional.

4. `DENIED_COMPANY_OVERRIDE`:
   - The company's subscription entitles the feature, but an authorized administrator (`COMPANY_ADMIN` / `COMPANY_OWNER`) explicitly disabled candidate recommendation calculations for compliance, internal process consistency, or organizational preference.
   - Recommendation engine halts with audit trail logged.

5. `DENIED_DEPENDENCY_FAILURE`:
   - Entitlement service or backing data store is unavailable.
   - Fail-closed security kicks in; no unauthorized calculations or data leakage can occur.

---

## 5. Summary and UI Integration

When candidate lists or pipeline boards load in the recruiter frontend, the client calls `GET /api/v1/billing/policies/companies/{companyId}/eligibility` to retrieve the aggregate `CompanyEligibilitySummaryDto`. 

The response provides pre-computed eligibility booleans:
- `recommendationsEnabled`: Governed by `ADVANCED_SCREENING` and `HIRING_DECISION_WORKFLOW`.
- `analyticsEnabled`: Governed by `RECRUITMENT_ANALYTICS`.
- `scorecardsEnabled`: Governed by `INTERVIEW_EVALUATION_SCORECARDS`.
- `offerManagementEnabled`: Governed by `OFFER_MANAGEMENT`.

The UI dynamically hides or shows recommendation badges, filters, and action triggers based on these server-evaluated flags, preventing unnecessary backend calculation requests while guaranteeing tamper-proof server-side enforcement.

