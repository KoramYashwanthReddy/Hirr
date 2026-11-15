# Module 65 Implementation Map: Technical Resolution Verification, Regression Evidence & Corrective Actions

**Phase:** 13 — Technical Support & Problem Management  
**Module:** 65 of 120  
**Implementation Standard:** Full-stack enterprise-grade, Zero Mock Policy  
**Dependencies:** Modules 61, 62, 63, 64

---

## 1. Domain Entities & Database Mapping (PostgreSQL V276_1)

| Entity Class | Database Table | Key Attributes | Invariants / Constraints |
|---|---|---|---|
| `SupportTechnicalResolutionEntity` | `support_technical_resolutions` | `resolution_id`, `resolution_reference`, `case_id`, `problem_id`, `handoff_id`, `corrective_action_id`, `company_id`, `title`, `technical_summary`, `proposed_fix_description`, `root_cause_reference`, `affected_component`, `affected_environment`, `affected_version`, `fix_version`, `implementation_reference`, `author_id`, `responsible_team`, `status`, `verification_outcome` | Unique `resolution_reference`, lifecycle transition validation, tenant isolation |
| `SupportVerificationPlanEntity` | `support_resolution_verification_plans` | `plan_id`, `plan_reference`, `resolution_id`, `title`, `objective`, `scope`, `verification_method`, `environment`, `target_version`, `preconditions`, `responsible_verifier_id`, `status` | Unique `plan_reference`, foreign key to resolution |
| `SupportVerificationCriterionEntity` | `support_verification_criteria` | `criterion_id`, `criterion_reference`, `plan_id`, `criterion_order`, `category`, `title`, `description`, `procedure_steps`, `expected_outcome`, `is_mandatory`, `requires_evidence`, `status`, `actual_outcome` | Unique `criterion_reference`, non-null mandatory flag |
| `SupportVerificationExecutionEntity` | `support_verification_executions` | `execution_id`, `plan_id`, `criterion_id`, `resolution_id`, `attempt_number`, `executed_by_id`, `executed_at`, `environment`, `target_version`, `outcome`, `actual_result`, `notes`, `blocker_details`, `justification` | Immutable execution attempt records, historical preservation |
| `SupportRegressionEvidenceEntity` | `support_regression_evidence_records` | `evidence_reference`, `resolution_id`, `plan_id`, `criterion_id`, `evidence_id`, `evidence_category`, `title`, `description`, `evidence_source`, `test_or_build_reference`, `test_outcome`, `payload_or_url`, `review_status`, `reviewed_by_id` | Full evidence review lifecycle (`PENDING_REVIEW`, `ACCEPTED`, `REJECTED`, `CHANGES_REQUESTED`) |
| `SupportResolutionReviewEntity` | `support_resolution_reviews` | `review_id`, `resolution_id`, `decision`, `reviewer_id`, `reviewer_name`, `rationale`, `conditions_or_limitations` | Separation of duties enforcement (`reviewer_id != author_id`) |
| `SupportResolutionReopenEntity` | `support_resolution_reopens` | `reopen_id`, `resolution_id`, `trigger_type`, `reason`, `failed_criteria_summary`, `reopened_by_id` | Audit trail for reopening verified resolutions |
| `SupportResolutionEventEntity` | `support_resolution_events` | `event_id`, `resolution_id`, `event_type`, `previous_state`, `new_state`, `description`, `actor_id`, `actor_username` | Chronological immutable audit history |

---

## 2. Service Layer & Business Invariants

- **`TechnicalResolutionService`**:
  - Resolution lifecycle: `DRAFT` -> `SUBMITTED` -> `VERIFICATION_IN_PROGRESS` -> `VERIFICATION_PASSED` / `VERIFICATION_FAILED` / `VERIFICATION_BLOCKED` -> `AWAITING_APPROVAL` -> `APPROVED` / `REJECTED` -> `REOPENED`.
  - Secret sanitization on all free-text fields.
  - KPI calculation: total resolutions, awaiting verification, in progress, passed, awaiting approval, approved.
- **`VerificationPlanService`**:
  - Plan definition, criteria ordering, mandatory requirement verification.
  - Summary evaluation: checks if all mandatory criteria are `PASSED` before allowing status progression.
- **`VerificationExecutionService`**:
  - Executes criteria, appends attempt history, increments attempt numbers.
  - Computes plan status based on criterion outcomes.
- **`RegressionEvidenceService`**:
  - Associates regression test runs, benchmark logs, and Module 63 evidence items.
  - Review workflows: `ACCEPTED`, `REJECTED`, `CHANGES_REQUESTED`.
- **`ResolutionApprovalService`**:
  - Validates approval prerequisites:
    1. Zero failed mandatory criteria.
    2. Zero blocked mandatory criteria.
    3. Zero incomplete mandatory criteria.
    4. Required regression evidence is accepted.
    5. Separation of duties: author cannot approve own resolution.
  - Optional sync: automatically marks linked Module 64 corrective actions as `COMPLETED` and problem as `RESOLVED`.
- **`ResolutionReopeningService`**:
  - Reopens approved or verified resolutions upon regression detection or recurring incidents.
  - Increments reopen count and records audit event.

---

## 3. Security & Governance

- Role-based authorization via `SupportSecurityEvaluator`:
  - `canViewResolutions()`
  - `canManageResolutions()`
  - `canCreateVerificationPlans()`
  - `canExecuteVerificationCriteria()`
  - `canSubmitRegressionEvidence()`
  - `canReviewRegressionEvidence()`
  - `canApproveResolution()`
  - `canReopenResolution()`
- Strict `Auditor Zero-Mutation Guard` blocks `SUPPORT_AUDITOR` and `SUPPORT_QUALITY_AUDITOR` from mutating any resolution state.

---

## 4. Frontend Integration

- **`dashboard.html`**:
  - View switcher: added "Resolutions & Verification" button (`tech-btn-open-resolutions-hub`).
  - View pane: `tech-view-resolutions-section` with KPI cards, filters, search toolbar, and resolution cards.
  - Subtabs:
    - In Diagnostic Case Details: `tech-subtab-btn-resolutions` and `tech-subtab-pane-resolutions`.
    - In Problem Details: `ptab-btn-resolutions` and `ptab-pane-resolutions`.
  - Resolution Deep-Dive Inspector modal (`modal-resolution-detail`) with 8 sub-panes.
  - 8 Modals for resolution creation, plan definition, criterion execution, evidence upload, evidence review, approval, rejection, and reopening.
- **`dashboard.api.js`**: 24 exported client functions with full error handling and auth headers.
- **`dashboard.js`**: Wireframes, event listeners, status badges, and interactive forms.

