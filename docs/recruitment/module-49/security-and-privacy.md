# HirrApp Module 49 — Security & Privacy Verification

## 1. Security Architecture & Threat Vectors

Security verification for Module 49 was designed to test against direct access attacks, tenant boundary violations, client-side tampering, and covert document leaks.

| Threat Scenario | Tested Vector | Defense Mechanism | Verified Outcome |
| :--- | :--- | :--- | :--- |
| **Direct PII Access via API** | Recruiter queries `/api/recruiter/applications/{id}` directly using Postman/cURL during screening stage. | `FairHiringService.maskApplicationResponse` transforms response DTO before serialization. | **PROTECTED:** Candidate name returned as `"Candidate #101"`, email as `"[Masked — Fair Hiring Mode]"`, location masked. |
| **Unredacted Resume Download** | Recruiter attempts GET `/api/v1/candidates/applications/{id}/resumes/{resId}/download` during blind screening. | `CandidateResumeServiceImpl` queries `fairHiringService.isResumeDownloadAllowed`. | **PROTECTED:** Throws `AccessDeniedException` stating resume access is restricted during blind screening. |
| **Cross-Tenant Access** | Recruiter from Tenant B attempts to fetch or edit Fair Hiring config for Tenant A's job. | `ApplicationRecruiterAuthorization` verifies company ownership before dispatching service logic. | **PROTECTED:** Throws `AccessDeniedException: Recruiter is not authorized for company`. |
| **Premature Candidate Unmasking** | Recruiter attempts POST `/api/v1/recruiter/fair-hiring/applications/{id}/reveal` while candidate is in `SCREENING`. | Stage whitelist check against `config.revealPermittedStages`. | **PROTECTED:** Throws `BadRequestException: Candidate reveal is not permitted in stage 'SCREENING'`. |
| **Evaluation Bypassing** | Recruiter attempts candidate reveal in `INTERVIEW` before submitting a scorecard. | Check against `candidateEvaluationRepository.countByApplicationId(id)`. | **PROTECTED:** Throws `BadRequestException: A structured candidate evaluation must be completed before candidate information can be revealed`. |
| **DOM Inspection / HTML Tampering** | Attacker inspects DOM or hidden inputs for candidate email/phone. | Frontend receives only masked backend DTO; no hidden PII is ever sent in HTML attributes or JS objects. | **PROTECTED:** Zero candidate PII present in client memory. |
| **Tamper-Evident Audit Trail** | Actor attempts covert identity unmasking without audit logs. | Unmasking action transactionally inserts into `fair_hiring_reveal_events` and `fair_hiring_audit_logs`. | **AUDITED:** Actor email, timestamp, stage, and justification logged permanently. |

---

## 2. Privacy & Data Minimization Principles

* **No Synthetic Demographics:** HirrApp does not collect or infer candidate race, ethnicity, religion, or protected characteristics.
* **Canonical Record Immutability:** Masking does not alter original candidate submission data stored in `job_applications`. When candidates progress past screening to on-site interviewing or offer issuance, original verified contact details remain intact.
