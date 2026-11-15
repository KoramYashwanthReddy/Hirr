# HirrApp Module 75 — Architecture & Specification Map

**System:** Ultimate Enterprise Support System  
**Phase:** Phase 15 — Trust, Safety & Confidential Investigations  
**Module:** 75 of 120 (Phase 15 Final Module)  
**Exact Canonical Title:** Appeals, Repeat-Offender Analysis & Trust and Safety Audit Reporting  
**Implementation Type:** Complete Enterprise Full-Stack Production Implementation  
**Database Migration:** `V286_1__trust_safety_appeals_repeat_offender_analysis_and_audit_reporting.sql`  
**Previous Modules:** Module 71 (Restricted Investigation Management), Module 72 (Fraud & Scam Investigations), Module 73 (Harassment, Abuse, Misconduct Reporting), Module 74 (Investigation Evidence, Confidentiality Controls & Authorized Enforcement)  
**Next Phase:** Phase 16 (Strict Boundary: No Phase 16 code, no V287_ migrations)

---

## 1. Core Architectural Concepts & Differentiation

Module 75 strictly differentiates eight core domain concepts to prevent conflation:
1. **Allegation**: Unverified external report or claim of platform misuse (Modules 72 & 73).
2. **Submitted Report**: Registered intake artifact (`MCR-YYYY-XXXX`).
3. **Investigation**: Formal administrative inquiry under strict confidentiality (`TSI-YYYY-XXXX`, Module 71).
4. **Substantiated Finding**: Evaluated finding with verified evidence items (Modules 72, 73, 74).
5. **Approved Enforcement Decision**: Authorized enforcement recommendation approved by Manager or Admin (`ENF-YYYY-XXXX`, Module 74).
6. **Executed Enforcement Action**: Consequentially executed moderation action targeting a job, company, or user account (`EXECUTED`, Module 74).
7. **Appeal**: Formal, eligibility-validated challenge submitted by an affected party (`APL-YYYY-XXXX`, Module 75).
8. **Appeal Outcome**: Traceable, independent adjudication (`UPHELD`, `PARTIALLY_UPHELD`, `OVERTURNED`, `CLOSED_WITHOUT_DECISION`) with optional downstream corrective execution.

---

## 2. Invariants & Security Rules

1. **Reviewer Independence & Original Decision-Maker Separation**:
   - The original recommender, reviewer, or executor of the enforcement action (`ENF-YYYY-XXXX`) CANNOT be the appeal reviewer for that appeal.
   - Self-assignment and conflicting reviews are rejected at the service layer and security evaluator.
2. **Reviewer Conflict-of-Interest Declaration**:
   - Reviewers can formally declare conflicts (`PRIOR_INVOLVEMENT`, `PERSONAL_RELATIONSHIP`, `ORGANIZATIONAL_AFFILIATION`, `PREVIOUS_DECISION_MAKER`, `OTHER`), automatically unassigning the appeal and routing to manager re-triage.
3. **Evidence-Based Repeat-Offender Analysis (No Guilt Inferences)**:
   - Analysis uses ONLY reliable, confirmed enforcement outcomes (`EXECUTED` actions with non-overturned status) and substantiated findings.
   - Overturned enforcement decisions are strictly excluded.
   - Pending appeals are distinguished and not counted as final violations.
   - High report volume, allegations, or open investigations NEVER count as confirmed violations.
   - Repeat-offender indicators are review aids; **strict human review is required before any consequential action**.
4. **Separation of Decision and Execution**:
   - Recording an appeal outcome (`OVERTURNED`) does not claim downstream restoration has succeeded until the corrective execution (`SuperAdminJobService`, `SuperAdminCompanyService`) succeeds idempotently.
5. **Auditor Zero-Mutation Guard**:
   - `ROLE_SUPPORT_AUDITOR` is strictly read-only across all appeals, conflicts, decisions, repeat analysis, and audit exports.
6. **CSV Formula Injection Prevention**:
   - All exported CSV string values starting with `=`, `+`, `-`, or `@` are safely prefixed with `'` to prevent remote command execution in spreadsheet viewers.
7. **Roadmap Boundary**:
   - Module 75 concludes Phase 15. Migration file is strictly `V286_1`. Zero `V287_` files or Phase 16 artifacts.

