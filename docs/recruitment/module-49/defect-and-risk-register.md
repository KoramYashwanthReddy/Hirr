# HirrApp Module 49 — Defect & Risk Register

## 1. Managed Risks & Technical Mitigations

| Risk / Finding ID | Severity | Category | Risk Description | Technical Mitigation Implemented |
| :--- | :--- | :--- | :--- | :--- |
| **RISK-49-01** | High | Security / PII Leakage | Raw uploaded resumes (PDF/DOCX) contain personal contact information in binary file headers and text streams. | Direct resume downloads and previews are strictly restricted during blind screening stages. Reviewers assess candidate qualifications via structured screening questions and skill inventories. Direct document access is unlocked only post-reveal or for tenant administrators. |
| **RISK-49-02** | High | Domain Integrity | Unmasking candidate identity without completed evaluations undermines objective evaluation. | Backend validation requires at least one persisted `CandidateEvaluation` before allowing the unmasking transition when `evaluationRequiredBeforeReveal` is active. |
| **RISK-49-03** | Medium | Multi-Tenancy | Recruiter attempting to read or update Fair Hiring guardrails for a different company requisition. | Enforced authoritative company check via `ApplicationRecruiterAuthorization.resolveJobCompanyId` and `authorizeCompany`. |
| **RISK-49-04** | Low | Data Corruption | Field-level masking altering original candidate entity records. | Masking operates strictly on outgoing DTO projections (`JobApplicationResponse`), preserving canonical entity snapshots in `job_applications`. |
| **RISK-49-05** | Low | Concurrency | Concurrent updates to requisition Fair Hiring settings. | Versioning token (`@Version Long version`) on `FairHiringConfiguration` ensures optimistic locking prevents silent race conditions. |

---

## 2. Process Limitations

1. **Masking Is Not Proof of Non-Discrimination:** Process guardrails help human evaluators focus on job-relevant skills, but do not provide legal immunity or guarantee zero bias in interview rounds.
2. **HirrApp Explicit AI Stance:** No machine learning or algorithmic ranking tools are introduced. All hiring decisions remain strictly human-driven.
