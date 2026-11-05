# HUSP Module 85: Search Ranking Experiments and Configuration Rollback Management

## Document 02 — Immutable Configuration Versioning & Mathematical Validation

---

### 1. Conceptual Model of a Ranking Configuration

A ranking configuration in HUSP formalizes all factors, weights, rules, boosts, and tie-breakers that govern candidate and job requisition retrieval order:

```json
{
  "configId": "cfg_v80_standard",
  "version": "v1.0.0",
  "name": "HUSP Production Relevance Standard (v1.0.0)",
  "description": "Authoritative baseline ranking factor weights from Module 80 explainability and scoring.",
  "status": "ACTIVE",
  "factorWeights": {
    "REQUIRED_SKILLS": 0.35,
    "RELEVANT_EXPERIENCE": 0.25,
    "TEXT_RELEVANCE": 0.20,
    "EDUCATION_QUALIFICATIONS": 0.10,
    "PERSONALIZATION_BOOST": 0.10
  },
  "rules": {
    "strictEligibilitySeparation": true,
    "tieBreakingRule": "validRankScore DESC -> retrievalOrderIndex ASC -> entityId ASC",
    "missingMustHavePenalty": 0.50
  },
  "boostConfigs": {
    "verifiedCandidateBoost": 0.05,
    "activeApplicantBoost": 0.05
  },
  "parentConfigVersion": "v0.9.0",
  "createdBy": "SystemBootstrap",
  "approvedBy": "ChiefSearchArchitect",
  "activatedAt": "2026-10-20T00:00:00Z"
}
```

---

### 2. Supported Ranking Factors & Weight Invariants

All ranking configurations are validated against the canonical set of supported factors:

| Ranking Factor Key | Description | Valid Weight Range | Baseline Weight (`v1.0.0`) |
| :--- | :--- | :--- | :--- |
| **`REQUIRED_SKILLS`** | Overlap ratio of candidate skills with requisition required skills | `[0.0, 1.0]` | **0.35** |
| **`RELEVANT_EXPERIENCE`** | Candidate years of experience aligned with job seniorities | `[0.0, 1.0]` | **0.25** |
| **`TEXT_RELEVANCE`** | OpenSearch BM25 score over resume, headline, and bio | `[0.0, 1.0]` | **0.20** |
| **`EDUCATION_QUALIFICATIONS`** | Degree level, certifications, and institutional prestige alignment | `[0.0, 1.0]` | **0.10** |
| **`PERSONALIZATION_BOOST`** | Recruiter saved location and industry preference boost (Module 71) | `[0.0, 1.0]` | **0.10** |
| **`RECENCY_BOOST`** | Freshness boost based on profile last updated or active date | `[0.0, 1.0]` | **0.00** (0.05 in exp) |
| **`BUSINESS_BOOST`** | Verified candidate, top talent badge, or urgent hiring indicator | `[0.0, 1.0]` | **0.00** |

### Mathematical Invariants

1. **Sum of Factor Weights**:
   $$\sum_{i=1}^{n} w_i = 1.00 \pm 0.005$$
   Configurations where weights sum to $\neq 1.00$ are rejected during pre-flight validation.

2. **Non-Negativity Constraint**:
   $$\forall i, \quad w_i \ge 0.0$$
   Negative weights are strictly prohibited to prevent inverted ranking anomalies.

3. **Dominance Ceiling Warning**:
   If any single factor weight $w_i > 0.60$, a configuration warning is generated advising operators that the factor will excessively dominate search outcomes.

4. **Boost Ceilings**:
   Multiplicative boosts must not exceed $+0.50$ ($50\%$) to prevent artificial promotion of non-relevant candidates.

---

### 3. Structural Configuration Comparison (Diffing)

The configuration diff engine calculates exact delta vectors between two configuration versions:

$$\Delta w_i = w_{i,\text{target}} - w_{i,\text{base}}$$

Example diff between `v1.0.0` and `v1.1.0-exp`:
* `REQUIRED_SKILLS`: $0.35 \rightarrow 0.40 \quad (\Delta = +0.05)$
* `TEXT_RELEVANCE`: $0.20 \rightarrow 0.15 \quad (\Delta = -0.05)$
* `PERSONALIZATION_BOOST`: $0.10 \rightarrow 0.05 \quad (\Delta = -0.05)$
* `RECENCY_BOOST`: $0.00 \rightarrow 0.05 \quad (\Delta = +0.05)$

This mathematical transparency ensures operators understand exact weight migrations before initiating experiments or promoting changes.

