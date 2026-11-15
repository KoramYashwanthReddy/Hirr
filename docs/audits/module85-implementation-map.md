# Module 85 — Architectural Compliance & Implementation Map

## AI Evaluation, Confidence Thresholds, Human Review & Safe Fallback Mechanisms

**Roadmap Location:** Phase 17 (AI-Assisted Support Services), Module 85 of 120 (Phase Completion)  
**Status:** IMPLEMENTED & AUDITED  
**Database Migration Target:** `V293_4__ai_evaluation_confidence_thresholds_human_review_and_safe_fallback_mechanisms.sql`  

---

### Invariants & Architectural Rules

1. **AI Output as Proposal Invariant (AC-04, AC-05, AC-08):**
   - AI outputs are strictly treated as proposals and never assumed to be verified facts or authorized actions.
   - Self-reported model confidence is explicitly decoupled from search relevance, classification probability, evidence coverage, and review status.

2. **6-Stage Operation-Aware Evaluation Pipeline (AC-04, AC-06, AC-07):**
   - Stage 1: Request Eligibility & Tenant Scoping.
   - Stage 2: Structural Validation (format, bounds, non-empty content).
   - Stage 3: Evidence Validation (grounding article checks, message references).
   - Stage 4: Operation-Specific Quality Checks (classification taxonomy, reply draft note leakage protection, non-destructive troubleshooting steps).
   - Stage 5: Confidence-Policy Evaluation against operation thresholds.
   - Stage 6: Final Disposition (`ACCEPTED`, `ACCEPTED_WITH_WARNINGS`, `REQUIRES_REVIEW`, `REJECTED`, `FALLBACK_APPLIED`, `PROCESSING_FAILED`).

3. **Versioned Confidence Policies & Separation of Duties (AC-10, AC-11, AC-12, AC-13):**
   - Operation-specific confidence thresholds and review requirements are governed through versioned policies (`DRAFT` -> `PENDING_APPROVAL` -> `APPROVED` -> `ACTIVE` -> `RETIRED`).
   - Separation of duties prohibits policy creators from independently approving and activating their own policy revisions.
   - Historical evaluations retain immutable references to the exact `policyId` and `policyVersion` applied.

4. **Human Review Lifecycle & No-Auto-Dispatch Invariant (AC-14, AC-15, AC-16, AC-18):**
   - Review requests are queued for low-confidence, questionable, or policy-mandated AI outputs.
   - Decisions (`APPROVE`, `REJECT`, `REQUEST_CHANGES`, `EDIT_AND_APPROVE`) require mandatory structured feedback codes and documented reasons.
   - Human approval of drafts or recommendations does NOT auto-send messages or execute actions, strictly requiring the agent's explicit manual dispatch.

5. **Safe Fallback Mechanisms & Fail-Closed Semantics (AC-19, AC-20, AC-21, AC-22):**
   - Fails closed on privacy violations, unauthorized access, or destructive commands.
   - Supported fallback strategies (`MANUAL_WORKFLOW`, `DETERMINISTIC_PROCESSING`, `HUMAN_REVIEW`, `PARTIAL_RESULT`, `REJECT`) clearly attribute output origin (`AI_GENERATED`, `DETERMINISTIC`, `HUMAN_REVIEWED`, `PARTIAL`, `UNAVAILABLE`).

6. **Security, Privacy & Auditor Zero-Mutation Guard (AC-08, AC-23, AC-29):**
   - Evaluator methods enforce role-based access for policy management, reviews, and evaluations.
   - `ROLE_SUPPORT_AUDITOR` is strictly read-only and blocked from creating or modifying policies and submitting review decisions.
   - Full prompts and confidential raw responses are excluded from persistent evaluation audit records.

7. **Roadmap Boundary Enforcement (AC-33):**
   - Module 85 migration is strictly `V293_4`.
   - Max manual migration remains 293. No migration $\ge 294$ is introduced.
   - Strictly terminates Phase 17; zero premature Phase 18 / Module 86 code is introduced.

