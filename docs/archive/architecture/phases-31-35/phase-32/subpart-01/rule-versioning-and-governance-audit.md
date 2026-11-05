# Module 32: Rule Versioning & Governance Audit Trail

## 1. Immutable Rule Versioning

To ensure that historical evaluations and explanations can always be audited and reproduced, Module 32 binds all evaluations and metric definitions to explicit version identifiers:

1. **Scoring Policy Version**: `v1.0-deterministic`
   - Defines the exact weights (40% required skills, 20% preferred skills, 20% experience, 10% work mode, 10% employment type).
   - Encoded in `DeterministicRelevanceScoreDto.scoringPolicyVersion`.
   - Recorded on every `RecommendationEvaluationRunEntity` and `RecommendationQualityMetricsDto`.
2. **Metric Definitions Version**: `v1.0`
   - Formalizes the numerators, denominators, and thresholds for the 8 quality metrics.
   - Any future modifications to metric calculation formulas require bumping this version (e.g., to `v1.1`).
3. **Operational Disparity Methodology Version**: `v1.0-operational-disparity`
   - Specifies the ratio-to-baseline disparity calculation without demographic inference.

---

## 2. Governance Finding Review Lifecycle

When an evaluation run or operational disparity assessment detects a threshold breach, a `RecommendationGovernanceFindingEntity` is created. It moves through a controlled state machine:

```mermaid
stateDiagram-v2
    [*] --> NEW : Auto-generated on SLA breach
    NEW --> UNDER_REVIEW : Admin begins investigation
    UNDER_REVIEW --> CONFIRMED : Root-cause verified
    UNDER_REVIEW --> NOT_SUBSTANTIATED : False alarm / transient variance
    CONFIRMED --> REMEDIATION_REQUIRED : Needs scoring/filter adjustment
    REMEDIATION_REQUIRED --> RESOLVED : Remediation deployed & verified
    NOT_SUBSTANTIATED --> CLOSED : Closed with explanation
    RESOLVED --> CLOSED : Post-remediation sign-off
    CLOSED --> [*]
```

### Review Status Transitions
- `NEW`: Automatically created, awaiting administrative review.
- `UNDER_REVIEW`: Assigned reviewer is actively investigating evidence.
- `CONFIRMED`: Problem confirmed (e.g., stale cache or missing skill dictionary mapping).
- `NOT_SUBSTANTIATED`: Variance explained by valid factors (e.g. holiday seasonality).
- `REMEDIATION_REQUIRED`: Requires code, rule, or configuration change.
- `RESOLVED`: Corrective action completed (sets `resolvedAt` timestamp).
- `CLOSED`: Final administrative closure with complete review notes.

---

## 3. Governance Audit Ledger

Every material administrative action is recorded in `recommendation_governance_audits`:

```sql
CREATE TABLE recommendation_governance_audits (
    id BIGSERIAL PRIMARY KEY,
    action VARCHAR(50) NOT NULL,
    entity_type VARCHAR(50) NOT NULL,
    entity_id VARCHAR(100) NOT NULL,
    performed_by VARCHAR(100) NOT NULL,
    tenant_id BIGINT,
    details VARCHAR(2000),
    timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### Audited Actions (`GovernanceAuditAction`)
- `EVALUATION_TRIGGERED`: Triggering of ad-hoc or scheduled evaluation runs.
- `FINDING_STATUS_CHANGED`: State transitions in the finding lifecycle.
- `FINDING_RESOLVED`: Marking a governance defect finding as resolved.
- `FAIRNESS_ASSESSED`: Execution of operational disparity assessments.
- `POLICY_UPDATED`: Changes to governance thresholds or scoring parameters.

