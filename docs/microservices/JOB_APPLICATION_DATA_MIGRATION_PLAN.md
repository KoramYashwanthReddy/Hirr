# Job & Application Data Migration Plan

## Dynamic Job Form Engine Immutability, Historical Submission Preservation & Ownership Boundaries

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 17 of 50 — Per-Service Database & Migration Strategy  

---

### 1. Bounded Context Separation

- **Job Domain (`jobs`):** Authoritative owner of `job_postings`, `job_forms`, `job_form_versions`, and `job_form_fields`.
- **Application Domain (`application`):** Authoritative owner of `job_applications`, `application_status_history`, `candidate_evaluations`, and `cumulative_job_application_ledger`.

### 2. Invariants & Historical Data Integrity

1. **Immutable Published Versions:** When a recruiter updates a job application form, `DynamicJobFormService` publishes a new `JobFormVersion` with an incremented `versionNumber`. The previous version is immutable and never overwritten.
2. **Submission Snapshot Preservation:** `JobApplication.formAnswersJson` stores the exact answers submitted by the candidate at the moment of submission, tied to `formVersionId`. When an application record is viewed years later, it renders against its submission snapshot, completely unaffected by subsequent form revisions.
