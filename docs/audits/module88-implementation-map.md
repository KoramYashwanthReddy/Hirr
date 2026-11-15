# Module 88 — Support Quality Service, Agent Scorecards & Resolution Accuracy Reviews
## Architectural Invariants and Implementation Map

**Roadmap Reference**: Phase 18 (Customer Success & Quality Assurance), Module 88 of 120  
**Status**: ACTIVE  
**Package**: `com.hyrrapp.modules.support.quality`  
**Migration Version**: `V295_2`  

---

### 1. Invariants and Boundaries

1. **Frozen Roadmap Integrity**:
   - Module 88 specifically and exclusively owns support quality evaluations, forms, scoring, reviews, accuracy assessments, disputes, calibration, and agent scorecards.
   - Module 89 (Customer Satisfaction, Effort & Repeat-Contact Analytics) and Module 90 (Quality Improvement Plans, Agent Coaching & Support Process Optimization) remain strictly separate.
   - No competing coaching engine, survey system, or duplicate ticket platform is introduced.

2. **Canonical Grounding & Evidence Integrity**:
   - Reviews reference canonical tickets (`support_tickets(public_reference)` and `support_tickets(id)`).
   - Conversations and messages are retrieved directly through `SupportConversationService`.
   - Evidence references (`messageId`, `eventId`) must be legitimate identifiers associated with the reviewed ticket.

3. **Separation of Duties & Workflow Integrity**:
   - An agent cannot review their own ticket (`reviewerId != agentId`).
   - A reviewer cannot approve their own review when independent approval is enforced (`approverId != reviewerId`).
   - Draft reviews can be saved and resumed; once submitted or approved, reviews are immutable and cannot be silently altered.
   - Approved review corrections must proceed through audited supersession workflows.

4. **Deterministic Server-Side Scoring Engine**:
   - Formula: `Normalized score = (earned weighted points / applicable weighted maximum points) * 100`
   - Not-applicable criteria (`isNotApplicable = true`) are removed from both numerator and denominator.
   - Critical failures trigger configured penalty / failure states while preserving criterion-level findings.
   - Rounding is strictly 2 decimal places (`HALF_UP`).

5. **Auditor Zero-Mutation Guard**:
   - `ROLE_SUPPORT_AUDITOR` is strictly READ-ONLY across all quality management surfaces.
   - Auditors can view all forms, reviews, responses, evidence, scorecards, disputes, and calibration sessions.
   - Mutating actions (`createForm`, `publishForm`, `assignReview`, `submitReview`, `approveReview`, `disputeReview`, `adjudicateDispute`, `createCalibrationSession`) are strictly prohibited for auditors.

---

### 2. Database Schema Components (`V295_2`)

| Table Name | Entity | Description |
| :--- | :--- | :--- |
| `sq_forms` | `QualityFormEntity` | Header for evaluation forms with scoring model and category |
| `sq_form_versions` | `QualityFormVersionEntity` | Immutable snapshot of published form definitions |
| `sq_criteria` | `QualityCriterionEntity` | Individual weighted evaluation rubrics and response types |
| `sq_reviews` | `QualityReviewEntity` | Live quality reviews tied to canonical tickets and agents |
| `sq_criterion_responses` | `QualityCriterionResponseEntity` | Persisted answers, awarded points, and evidence references |
| `sq_review_disputes` | `QualityReviewDisputeEntity` | Formal agent challenges and adjudicator rulings |
| `sq_calibration_sessions` | `QualityCalibrationSessionEntity` | Group calibration sessions on sample cases |
| `sq_calibration_participants` | `QualityCalibrationParticipantEntity` | Reviewers participating in calibration sessions |
| `sq_calibration_comparisons` | `QualityCalibrationComparisonEntity` | Criterion-level comparison and discrepancy tracking |
| `sq_audit_events` | `QualityAuditEventEntity` | Comprehensive audit ledger of quality operations |

