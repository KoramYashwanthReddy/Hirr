# Module 50: Candidate-Controlled Career Passport & Reusable Application Kit

## Overview
Module 50 delivers the **Candidate-Controlled Career Passport & Reusable Application Kit** in HirrApp's enterprise recruitment platform. This marks the successful completion of the **final module of the fixed 50-module roadmap (Module 50 of 50)**.

The Career Passport provides candidates with a unified, portable, and sovereign career profile workspace. It empowers job seekers to manage verified credentials, maintain multiple targeted resumes, store reusable cover letter pitches, and save canonical application responses. Candidates can prefill compatible job applications with a single click, review and customize application packages prior to submission, provide explicit sharing consent, and maintain immutable submitted application snapshots that are completely decoupled from subsequent profile edits.

---

## Key Capabilities Delivered

1. **Unified Career Passport & Profile Completeness**:
   - Single sovereign workspace aggregating candidate profile details, employment history, education, skills, certifications, and career preferences.
   - Deterministic completeness scoring engine providing actionable feedback on incomplete profile sections.

2. **Reusable Document & Resume Library**:
   - Multi-resume support with metadata, targeting labels, version tracking, and designated primary resume.
   - Decoupled document snapshots ensure historical applications preserve the exact resume version submitted.

3. **Reusable Cover Letter Drafts & Pitch Library**:
   - Dedicated `candidate_cover_letters` storage allowing candidates to draft, organize, and designate a default cover letter.
   - Role-specific customization before submission.

4. **Canonical Reusable Application Answers**:
   - Structured key-value storage (`candidate_reusable_answers`) for recurring screening questions (e.g. work authorization, notice periods, salary expectations).
   - Normalized key indexing (`work_authorization`, `notice_period`, `salary_expectation`).

5. **Application Prefill & Review Workspace**:
   - Dynamic application kit prefill (`/api/v1/candidates/kit/prefill?jobId={jobId}`).
   - Schema mapping against requisition dynamic forms (`JobFormVersionDto`).
   - Detection of missing required fields prior to submission.
   - Explicit candidate consent disclosure.

6. **Historical Snapshot & Version Immutability**:
   - Every submitted application captures an immutable candidate snapshot (`candidateNameSnapshot`, `candidateEmailSnapshot`, `candidatePhoneSnapshot`, `resumeDocumentId`, `formAnswersJson`, `coverLetterContent`).
   - Subsequent modifications, deletions, or updates to the candidate's Career Passport or profile never mutate historical application records.

7. **Candidate Sovereignty, Privacy & Data Portability**:
   - Default private visibility with granular privacy controls.
   - Cross-candidate isolation and protection against Insecure Direct Object References (IDOR).
   - One-click machine-readable full data export (`/api/v1/candidates/passport/export`) formatted in compliant JSON.

8. **Zero AI Invariant**:
   - Strictly deterministic, candidate-driven workflows without automated ranking, predictive scoring, or generative AI.

---

## Documentation Index

| Document | Purpose |
|---|---|
| [README.md](./README.md) | Module 50 summary and technical roadmap index |
| [existing-implementation-audit.md](./existing-implementation-audit.md) | Baseline inspection of candidate profile, resumes, and dynamic forms |
| [career-passport-domain-design.md](./career-passport-domain-design.md) | Domain architecture, entities, and completeness rules |
| [reusable-resume-and-document-kit.md](./reusable-resume-and-document-kit.md) | Document kit, primary selection, and version integrity |
| [reusable-cover-letter-and-answer-design.md](./reusable-cover-letter-and-answer-design.md) | Saved cover letters and canonical answer mapping |
| [application-prefill-and-review-workflow.md](./application-prefill-and-review-workflow.md) | Prefill engine, form mapping, and consent disclosure |
| [application-snapshot-and-version-integrity.md](./application-snapshot-and-version-integrity.md) | Immutability architecture of submitted applications |
| [privacy-sharing-and-retention.md](./privacy-sharing-and-retention.md) | Data portability, privacy controls, and tenant isolation |
| [api-contracts.md](./api-contracts.md) | OpenAPI specification and contract definitions |
| [frontend-integration.md](./frontend-integration.md) | Career Passport UI and apply job modal prefill integration |
| [database-and-migration-report.md](./database-and-migration-report.md) | Schema design, indexes, and V114_1 migration report |
| [security-and-tenant-isolation-report.md](./security-and-tenant-isolation-report.md) | RBAC, IDOR defenses, and candidate data isolation |
| [test-plan-and-results.md](./test-plan-and-results.md) | Unit and integration test verification evidence |
| [regression-test-results.md](./regression-test-results.md) | Regression test suite execution across preceding modules |
| [known-limitations-and-risk-register.md](./known-limitations-and-risk-register.md) | Operational boundaries and risk mitigations |
| [module-50-completion-report.md](./module-50-completion-report.md) | Final module acceptance sign-off |
| [master-50-module-roadmap-traceability.md](./master-50-module-roadmap-traceability.md) | Complete 50-Module Roadmap Traceability Matrix & Production Recommendation |

