# Module 23: Scorecard Configuration, Criteria Rubrics & Versioning

## 1. Executive Summary

Configurable scorecards allow organizations to define standardized evaluation criteria for specific interview round types (Technical, System Design, Coding, Behavioral, Managerial, Panel). 

In enterprise recruitment, scorecard definitions cannot remain static across time, nor can historical evaluations be invalidated by subsequent criteria modifications. Module 23 introduces an immutable versioning model for `Scorecard` definitions (`DRAFT` $\to$ `PUBLISHED` $\to$ `ARCHIVED`), ensuring:
1. When a scorecard is published, its criteria rubric is locked.
2. Updates to a published scorecard spawn a new version ($v+1$) or draft copy.
3. Every submitted `InterviewEvaluation` permanently preserves its `scorecard_id` and `scorecard_version`, guaranteeing historical fidelity for compliance and auditing.

---

## 2. Scorecard Entity & Criteria Rubric Structure

```java
public class Scorecard {
    private Long id;
    private Long companyId;            // Tenant isolation (null for platform defaults)
    private String title;              // e.g. "Senior Backend Engineering Scorecard"
    private String description;
    private InterviewRoundType roundType; // TECHNICAL, SYSTEM_DESIGN, BEHAVIORAL, etc.
    private Integer version;           // Incremented upon publication of revisions
    private ScorecardStatus status;    // DRAFT, PUBLISHED, ARCHIVED
    private Long createdByUserId;
    private List<ScorecardCriterion> criteria;
}
```

### Competency Criteria Attributes:
Each `ScorecardCriterion` enforces:
- **`category`**: Domain competency (`TECHNICAL_SKILLS`, `SYSTEM_DESIGN`, `PROBLEM_SOLVING`, `COMMUNICATION`, `CULTURE_ADD`, `LEADERSHIP`, `DOMAIN_KNOWLEDGE`, `GENERAL`).
- **`name`**: Clear criterion label (e.g., "Data Structures & Concurrency").
- **`ratingScaleMin` & `ratingScaleMax`**: Configurable integer bounds (typically 1 to 5).
- **`evaluationGuidance`**: Explicit rubric anchors (e.g., "1 = Unable to write syntactically correct code, 3 = Solves with minor hints, 5 = Flawless optimal implementation").
- **`isRequired`**: Whether an answer is required to submit the evaluation.
- **`requiresWrittenEvidence`**: Whether written evidence is mandatory.
- **`minEvidenceLength`**: Minimum characters required (e.g., $\ge 20$ chars).
- **`weight`**: Decimal contribution factor for weighted overall scoring.

---

## 3. Scorecard Lifecycle State Machine

```
              ┌───────────────────────────┐
              │           DRAFT           │
              │  (Editable, test criteria)│
              └─────────────┬─────────────┘
                            │ POST /publish
                            ▼
              ┌───────────────────────────┐
              │         PUBLISHED         │
              │ (Immutable, in active use)│
              └─────────────┬─────────────┘
                            │ POST /archive
                            ▼
              ┌───────────────────────────┐
              │         ARCHIVED          │
              │ (Deprecated, read-only)   │
              └───────────────────────────┘
```

- **Publication Gate**: A scorecard cannot be published with zero criteria.
- **Immutability Enforcement**: Any attempt to update a `PUBLISHED` or `ARCHIVED` scorecard directly throws an `IllegalStateException`.
- **Tenant Scope**: Company-scoped scorecards are strictly isolated by `company_id`. Platform-wide default scorecards (`company_id IS NULL`) provide zero-config out-of-the-box evaluations for all standard interview round types.

