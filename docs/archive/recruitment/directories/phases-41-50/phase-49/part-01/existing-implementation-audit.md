# HirrApp Module 49 — Existing Implementation Audit

## 1. Audited Capabilities & Components

Prior to implementing Module 49, an in-depth audit of HirrApp's recruitment, authorization, document management, and evaluation infrastructure was conducted:

| Subsystem / Component | Canonical Location | Audited Capabilities & Baseline |
| :--- | :--- | :--- |
| **Canonical Application Model** | `JobApplication.java` | Maintained candidate snapshot fields (`candidateNameSnapshot`, `candidateEmailSnapshot`, `location`, `resumeDocumentId`, `formAnswers`). Projections directly mapped PII via `JobApplicationResponse.fromEntity`. |
| **ATS & Pipeline Projections** | `AtsServiceImpl.java`, `JobApplicationServiceImpl.java` | Served recruiter queries with unredacted applicant names and emails across all application stages. |
| **Document & Resume Management** | `CandidateResumeServiceImpl.java` | Enforced role-based access (`ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_INTERVIEWER`), but did not differentiate blind screening stages from post-reveal stages, exposing full PDF resumes containing candidate identifying headers. |
| **Evaluation & Scorecard Engine** | `CandidateEvaluationRepository.java`, `com.hyrrapp.modules.evaluation` | Tracked interview evaluations and ratings; existed separately from early screening stages and was not enforced as a prerequisite for candidate unmasking. |
| **Tenant Isolation & Security** | `ApplicationRecruiterAuthorization.java` | Enforced company-level tenant security across jobs and applications based on authoritative `job.companyId`. |
| **Recruitment Audit Logging** | `RecruitmentAuditLogService.java` | Provided tamper-evident audit trail entries for recruitment actions, but lacked dedicated schemas for Fair Hiring configurations and candidate unmasking events. |

---

## 2. Identified Vulnerabilities & Gaps

1. **Unconscious Bias Exposure in Early Screening (GAP-49-01):**
   Recruiters viewing applications in `APPLIED`, `SCREENING`, and `SHORTLISTED` stages had immediate visibility into candidate names, emails, photos, residential locations, and prior employer brands.
2. **Resume PII Bypass (GAP-49-02):**
   Even if UI masked candidate names visually, downloading the raw PDF/DOCX resume file via `/api/v1/candidates/applications/{applicationId}/resumes/{id}/download` leaked all candidate PII.
3. **Absence of Reveal Guardrails (GAP-49-03):**
   There was no controlled workflow for unmasking candidates; recruiters could bypass evaluation completion before discovering candidate demographics.
4. **Lack of Configuration Governance (GAP-49-04):**
   Fair hiring policies were not configurable per job requisition; no mechanism existed to define stage-specific masking rules or unmasked role exemptions.

---

## 3. Architecture Extension Strategy

Rather than introducing a disconnected applicant tracking system or parallel lifecycle, Module 49:
* Extends `JobApplicationResponse` with optional, non-null masking flags.
* Injects `FairHiringService` into `AtsServiceImpl`, `JobApplicationServiceImpl`, and `CandidateResumeServiceImpl` using decoupled `@Autowired(required = false)` patterns to guarantee zero breaking changes to existing tests and service constructors.
* Protects the canonical `JobApplication` entity so underlying candidate database records remain 100% authentic and uncorrupted.
