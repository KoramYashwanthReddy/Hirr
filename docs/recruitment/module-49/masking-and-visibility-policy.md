# HirrApp Module 49 — Masking & Visibility Policy

## 1. Field-Level Masking Rules

During active blind screening stages, candidate identifying information is masked on the backend before the DTO leaves the service boundary. The browser receives only non-identifying tokens:

| Candidate Attribute | Masked Representation | Security Rationale |
| :--- | :--- | :--- |
| `applicantName` | `Candidate #<applicationId>` | Prevents ethnic, gender, and socio-economic name association bias. |
| `applicantEmail` | `[Masked — Fair Hiring Mode]` | Conceals personal domains, name patterns, and direct contact avenues. |
| `location` | `[Masked Location]` | Prevents geographical proximity and zip code discrimination. |
| `avatarInitials` | `C#` | Removes personal initials from visual avatars. |
| `avatarBgColor` | `#6c757d` | Uniform neutral grey avatar badge. |
| `previousCompany` | `null` | Eliminates prestige bias towards pedigree tech companies. |
| `aiFitScore` / `aiFitLabel` | `null` | HirrApp contains no AI scoring; fields explicitly sanitized. |
| `resumeDownloadUrl` | `null` | Prevents downloading raw PDF/DOCX resumes containing embedded PII headers. |
| `resumeDocumentId` | `null` | Conceals document IDs from network payload inspectors. |
| `formAnswers` | Sanitized Key/Value Map | Any key matching `name`, `email`, `phone`, `address`, `linkedin`, `github`, `portfolio` is replaced with `"[Masked — Fair Hiring Mode]"`. |

---

## 2. Document Access Protection

Resumes and portfolio documents contain embedded personal details (names, home addresses, phone numbers, university crests, and graduation years) in their rendered binary content. 

Because safe client-side redaction of binary PDF/DOCX files is technically vulnerable to metadata inspection and layer extraction, **HirrApp implements a strict access restriction policy**:
* During blind screening stages, direct resume downloads via `/api/v1/candidates/applications/{applicationId}/resumes/{id}/download` and previews are **RESTRICTED** for regular evaluators.
* Evaluators review candidate qualifications via structured screening questions, skills tags, and submitted work evidence.
* Direct document download is unlocked only when:
  1. The candidate is officially revealed by an authorized recruiter in an approved stage.
  2. Or the viewing user holds an exempt administrative role (`ROLE_COMPANY_ADMIN` or `ROLE_SUPER_ADMIN`).

---

## 3. Controlled Candidate Reveal Protocol

Candidate information is revealed only when all of the following conditions are satisfied:
1. **Permitted Stage:** Current application status is in `config.revealPermittedStages` (e.g. `INTERVIEW`, `OFFER`, `HIRED`).
2. **Evaluation Prerequisite:** If `config.evaluationRequiredBeforeReveal` is true, at least one completed evaluation must exist in `candidate_evaluations`.
3. **Mandatory Auditable Reason:** The recruiter must submit a non-blank justification explanation.
4. **Idempotency:** Duplicate reveal requests on already unmasked applications are rejected with HTTP 400.
