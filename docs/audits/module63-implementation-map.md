# HirrApp Module 63 Implementation Map
## Diagnostic Evidence, Bug Reproduction & Engineering Handoffs

### 1. Existing Reusable Components
- **Diagnostic Case Entity & Repository (Module 61)**: `SupportDiagnosticCaseEntity`, `SupportDiagnosticCaseRepository`, `SupportDiagnosticCaseActivityRepository` for case state, references, and audit activity logging.
- **Diagnostic Error Observations (Module 62)**: `SupportDiagnosticErrorObservationEntity`, `SupportDiagnosticErrorObservationRepository` to associate observed runtime errors with evidence and reproduction reports.
- **Secret Redaction Sanitizer (Module 62)**: `DiagnosticSecretSanitizer` to sanitize titles, descriptions, notes, and payloads, ensuring secrets/JWTs/cookies are never persisted in plain text.
- **Support Security Evaluator**: `@supportSecurity` (`SupportSecurityEvaluator.java`) for role evaluation and Auditor Zero-Mutation Guard enforcement.
- **Frontend Technical Support Workspace**: Tab 13 (`#section-technical-support`), modals, and client APIs in `dashboard.html`, `dashboard.api.js`, and `dashboard.js`.

### 2. Existing Functionality That Must Not Be Duplicated
- Do not duplicate Module 61 case lifecycle machine (OPEN -> TRIAGED -> IN_PROGRESS -> RESOLVED -> CLOSED).
- Do not duplicate Module 61 internal engineer transfer (`support_diagnostic_handoff_records` which is for internal support transfers); Module 63 implements cross-functional **Engineering Handoffs** with readiness validation, clarification cycles, and defect tracking.
- Do not duplicate Module 62 troubleshooting playbooks.
- Do not prematurely implement Module 64 Problem Management or Root Cause Analysis engine.

### 3. Required Backend Additions
- **Package**: `com.hyrrapp.modules.support.technical.reproduction`
  - `entity/`:
    - `SupportBugReproductionReportEntity`
    - `SupportBugReproductionStepEntity`
    - `SupportBugReproductionAttemptEntity`
    - `SupportEngineeringHandoffEntity`
    - `SupportEngineeringHandoffClarificationEntity`
  - `repository/`:
    - `SupportBugReproductionReportRepository`
    - `SupportBugReproductionStepRepository`
    - `SupportBugReproductionAttemptRepository`
    - `SupportEngineeringHandoffRepository`
    - `SupportEngineeringHandoffClarificationRepository`
  - `dto/`:
    - Diagnostic evidence upload/creation requests and responses
    - Reproduction report DTOs, step requests, attempt requests
    - Engineering handoff DTOs, readiness validation result, clarification request/response DTOs, completion requests
  - `service/`:
    - `DiagnosticEvidenceService` & `DiagnosticEvidenceServiceImpl`: evidence management, secure file ingestion, checksum calculation, review & restriction lifecycle.
    - `BugReproductionService` & `BugReproductionServiceImpl`: report creation, structured steps ordering, reproduction attempt history, outcome evaluation.
    - `EngineeringHandoffService` & `EngineeringHandoffServiceImpl`: handoff creation, deterministic readiness scoring (0-100), lifecycle state machine (DRAFT -> READY -> SUBMITTED -> ACCEPTED -> AWAITING_CLARIFICATION -> CLARIFICATION_PROVIDED -> RESOLUTION_PROPOSED -> VERIFICATION_REQUIRED -> COMPLETED), clarification dialogue history, audit logging.
  - `controller/`:
    - `DiagnosticEvidenceController` (`/api/v1/support/technical/evidence/**`)
    - `BugReproductionController` (`/api/v1/support/technical/reproduction-reports/**`)
    - `EngineeringHandoffController` (`/api/v1/support/technical/engineering-handoffs/**`)

### 4. Required Database Changes
- **Migration**: `V274_1__support_diagnostic_evidence_bug_reproduction_and_engineering_handoffs.sql`
  - Extend `support_diagnostic_evidence_references` with metadata columns (`report_id`, `file_name`, `file_size`, `media_type`, `checksum`, `storage_path`, `sanitization_status`, `verification_status`, `lifecycle_status`, `reviewed_by`, `reviewed_at`, `updated_at`, `version`).
  - Create table `support_bug_reproduction_reports`.
  - Create table `support_bug_reproduction_steps`.
  - Create table `support_bug_reproduction_attempts`.
  - Create table `support_engineering_handoffs`.
  - Create table `support_engineering_handoff_clarifications`.
  - Create performance indexes and seed initial reproduction reports and engineering handoffs.

### 5. Required API Additions
- Evidence APIs: upload, metadata update, review, restrict, download/content.
- Reproduction Report APIs: create, get, list by case, update steps, record attempts, attempt history.
- Engineering Handoff APIs: create, validate readiness, submit, accept, reject, request clarification, provide clarification, record engineering response, request verification, complete handoff, get history.

### 6. Required Frontend Additions
- `dashboard.html`:
  - Enhance Case Deep-Dive Panes:
    - Pane 2 (`Evidence`): Enhanced upload modal, file validation, metadata cards, review/restrict action buttons.
    - New Pane 8 (`Reproduction Reports`): Report summaries, step-by-step reproduction sequence, attempt recorder, outcome indicators.
    - New Pane 9 (`Engineering Handoffs`): Handoff creation wizard, readiness score indicator (0-100), clarification dialogue timeline, engineering response, acceptance actions.
  - Modals:
    - `modal-create-reproduction-report`
    - `modal-record-reproduction-attempt`
    - `modal-create-engineering-handoff`
    - `modal-request-clarification`
    - `modal-respond-clarification`
    - `modal-complete-engineering-handoff`
- `dashboard.api.js`: Client API methods for evidence, reproduction reports, and engineering handoffs.
- `dashboard.js`: Event listeners, rendering routines, readiness checks, clarification updates.

### 7. Security Risks & Mitigations
- **Arbitrary file execution / Path traversal**: Enforce strict file extension allowlist (`png`, `jpg`, `jpeg`, `gif`, `log`, `txt`, `json`, `pdf`, `csv`), randomize storage keys, normalize filenames, reject malicious paths.
- **Secret leakage in evidence/reproduction**: Enforce `DiagnosticSecretSanitizer` across all text payloads, notes, and handoff summaries.
- **Auditor privilege escalation**: Enforce **Auditor Zero-Mutation Guard** in `SupportSecurityEvaluator`: `isAuditorOnly(principal)` returns `false` for all mutation endpoints.
- **Cross-tenant / unauthorized access**: Enforce case ownership, company scope checks, and state machine validation.

### 8. Test Coverage Strategy
- Architecture catalog and migration verification.
- Unit tests (`DiagnosticEvidenceServiceTest`, `BugReproductionServiceTest`, `EngineeringHandoffServiceTest`).
- Acceptance test suite: 20 comprehensive tests in `frontend/tests/module63-diagnostic-evidence-reproduction-handoffs.test.mjs`.
- Full Phase 12 & 13 regression tests across Modules 56–63.

