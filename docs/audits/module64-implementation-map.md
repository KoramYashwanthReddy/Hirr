# HirrApp Module 64 Implementation Map
## Problem Management, Root Cause Analysis & Recurring Issue Detection

### 1. Existing Reusable Components
- **Diagnostic Case Management (Module 61)**: `SupportDiagnosticCaseEntity`, `SupportDiagnosticCaseRepository`, linking cases to underlying problem records via `support_problem_case_associations`.
- **Diagnostic Error Observations (Module 62)**: `SupportDiagnosticErrorObservationEntity`, providing error categories, stack traces, and endpoints for automated detection candidate generation and correlation.
- **Diagnostic Evidence & Bug Reproduction (Module 63)**: `SupportDiagnosticEvidenceEntity`, `SupportBugReproductionReportEntity`, and `SupportEngineeringHandoffEntity`, providing supporting/contradicting evidence and engineering handoff linkage.
- **Secret Redaction Sanitizer (Module 62/63)**: `DiagnosticSecretSanitizer` to sanitize problem descriptions, hypothesis explanations, Five Whys reasoning, workarounds, and corrective actions before persistence.
- **Support Security Evaluator**: `@supportSecurity` (`SupportSecurityEvaluator.java`) for role evaluation and Auditor Zero-Mutation Guard enforcement.
- **Frontend Technical Support Workspace**: Tab 13 (`#section-technical-support`) in `dashboard.html`, `dashboard.api.js`, and `dashboard.js`.

### 2. Existing Functionality That Must Not Be Duplicated
- Do not duplicate Module 61 case triage/resolution state machine.
- Do not duplicate Module 62 error logging or troubleshooting playbooks.
- Do not duplicate Module 63 reproduction reports or engineering handoffs.
- Do not implement Module 65 (Technical Resolution Verification, Regression Evidence & Corrective Actions) verification workflow. Module 64 manages problem definition, root cause analysis, workarounds, and corrective action definition/tracking.

### 3. Required Backend Additions
- **Package**: `com.hyrrapp.modules.support.technical.problem`
  - `entity/`:
    - `SupportProblemEntity`: Problem record with lifecycle, severity, priority, component, root cause, and statistics.
    - `SupportProblemCaseAssociationEntity`: Correlation junction between problems and diagnostic cases (`uk_problem_case`).
    - `SupportProblemDetectionCandidateEntity`: Recurring issue patterns discovered automatically or manually (`uk_detection_key`).
    - `SupportProblemHypothesisEntity`: RCA hypotheses with supporting/contradicting evidence and evaluation status.
    - `SupportProblemFiveWhysEntity`: Structured 5-Whys root cause discovery steps.
    - `SupportProblemWorkaroundEntity`: Temporary workarounds with safety constraints and lifecycle (`DRAFT`, `UNDER_REVIEW`, `APPROVED`, `ACTIVE`, `DEPRECATED`, `WITHDRAWN`).
    - `SupportProblemCorrectiveActionEntity`: Permanent corrective actions with owners, target dates, and handoff links.
    - `SupportProblemEventEntity`: Audit log of problem lifecycle transitions and activities.
  - `repository/`:
    - `SupportProblemRepository`
    - `SupportProblemCaseAssociationRepository`
    - `SupportProblemDetectionCandidateRepository`
    - `SupportProblemHypothesisRepository`
    - `SupportProblemFiveWhysRepository`
    - `SupportProblemWorkaroundRepository`
    - `SupportProblemCorrectiveActionRepository`
    - `SupportProblemEventRepository`
  - `dto/`:
    - Problem request/response DTOs, filter DTOs, metrics/summary DTOs
    - Case association request/response DTOs
    - Detection candidate response DTOs, review/conversion request DTOs
    - Hypothesis request/response DTOs, evaluation request DTOs
    - Five Whys request/response DTOs
    - Workaround request/response DTOs, review request DTOs
    - Corrective action request/response DTOs, update request DTOs
  - `service/`:
    - `ProblemManagementService`: Problem CRUD, status transitions, impact calculation, event tracking.
    - `ProblemCorrelationService`: Associating/dissociating cases, deduplication, correlation metrics.
    - `RecurringIssueDetectionService`: Candidate scanning/evaluation, idempotency key generation, converting candidates to problems.
    - `RootCauseAnalysisService`: Hypothesis management, Five Whys progression, confirming root cause.
    - `WorkaroundService`: Workaround lifecycle, safety evaluation, active workaround retrieval.
    - `CorrectiveActionService`: Tracking preventative/remedial actions, owner assignments, handoff linkage.
  - `controller/`:
    - `ProblemManagementController` (`/api/v1/support/technical/problems/**`)
    - `RecurringIssueDetectionController` (`/api/v1/support/technical/problem-detections/**`)

### 4. Required Database Changes
- **Migration**: `V275_1__support_problem_management_rca_and_recurring_issue_detection.sql`
  - Create table `support_problems`.
  - Create table `support_problem_case_associations`.
  - Create table `support_problem_detection_candidates`.
  - Create table `support_problem_hypotheses`.
  - Create table `support_problem_five_whys`.
  - Create table `support_problem_workarounds`.
  - Create table `support_problem_corrective_actions`.
  - Create table `support_problem_events`.
  - Seed initial problem `PRB-2026-0001` linked to `CASE-TECH-1001` with complete RCA, Five Whys, workaround, and corrective action data.

### 5. Required API Additions
- `/api/v1/support/technical/problems`:
  - `GET /`: Search and filter problems.
  - `POST /`: Create new problem record.
  - `GET /{problemId}`: Get problem details by id or reference.
  - `PUT /{problemId}`: Update problem details.
  - `POST /{problemId}/status`: Transition problem status.
  - `GET /{problemId}/cases`: List linked diagnostic cases.
  - `POST /{problemId}/cases`: Link diagnostic case.
  - `DELETE /{problemId}/cases/{caseId}`: Unlink diagnostic case.
  - `GET /{problemId}/hypotheses`: List RCA hypotheses.
  - `POST /{problemId}/hypotheses`: Add hypothesis.
  - `PUT /{problemId}/hypotheses/{hypothesisId}/evaluate`: Evaluate hypothesis (SUPPORTED, REJECTED, CONFIRMED).
  - `GET /{problemId}/five-whys`: Get Five Whys chain.
  - `PUT /{problemId}/five-whys`: Upsert Five Whys steps.
  - `POST /{problemId}/confirm-root-cause`: Formally confirm root cause.
  - `GET /{problemId}/workarounds`: List workarounds.
  - `POST /{problemId}/workarounds`: Propose workaround.
  - `PUT /{problemId}/workarounds/{workaroundId}/status`: Transition workaround status (REVIEW, APPROVE, DEPRECATE).
  - `GET /{problemId}/corrective-actions`: List corrective actions.
  - `POST /{problemId}/corrective-actions`: Add corrective action.
  - `PUT /{problemId}/corrective-actions/{actionId}`: Update corrective action status and progress.
  - `GET /{problemId}/events`: Audit event timeline.
  - `GET /stats`: Problem metrics and summary counts.
- `/api/v1/support/technical/problem-detections`:
  - `GET /`: List recurring issue detection candidates.
  - `POST /evaluate`: Trigger detection evaluation based on error observations.
  - `PUT /{candidateId}/review`: Review candidate (dismiss, confirm pattern).
  - `POST /{candidateId}/convert`: Convert candidate into a new problem or link to existing problem.

### 6. Required Frontend Additions
- `dashboard.html`:
  - Technical Support Workspace subtabs: Add `tech-subtab-btn-problems` ("Problem Management") and `tech-subtab-btn-detections` ("Recurring Issue Detection").
  - Subtab Panes:
    - Problem Management Pane (`tech-pane-problems`): Problem table, filter by status/severity/category, create problem button, deep-dive problem modal / inspector.
    - Recurring Issue Detection Pane (`tech-pane-detections`): Candidate cards/table, detection signature, occurrence count, time window, status badges, review and convert actions.
  - Modals:
    - `modal-create-problem`: Modal for new problem creation.
    - `modal-problem-detail`: Comprehensive problem investigation inspector (Details, Linked Cases, RCA Hypotheses, 5 Whys, Workarounds, Corrective Actions, Events).
    - `modal-add-hypothesis`: Add hypothesis modal.
    - `modal-add-workaround`: Add workaround modal.
    - `modal-add-corrective-action`: Add corrective action modal.
    - `modal-convert-detection`: Convert recurring issue candidate modal.
- `dashboard.api.js`: Client API methods for problems and detections.
- `dashboard.js`: Event listeners, rendering, filtering, tab switching, and modal management.

### 7. Security Risks & Mitigations
- **Auditor privilege escalation**: Enforce **Auditor Zero-Mutation Guard** in `SupportSecurityEvaluator`: `isAuditorOnly(principal)` returns `false` for all mutations on problems, candidates, hypotheses, workarounds, and actions.
- **Sensitive data leakage**: Pass all user-supplied descriptions, hypotheses, workarounds, and actions through `DiagnosticSecretSanitizer`.
- **Deduplication & Concurrency**: Enforce unique constraint `uk_problem_case` on problem-case associations and `uk_detection_key` on detection candidates.

### 8. Test Coverage Strategy
- Architecture catalog validation.
- Unit tests (`ProblemManagementAndRcaServiceTest.java`).
- Acceptance test suite: 20 comprehensive tests in `frontend/tests/module64-problem-management-rca-recurring-issues.test.mjs`.
- Full Phase 12 & 13 regression test pass across Modules 56–63.
