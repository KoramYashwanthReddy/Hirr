# Privacy, Sharing & Data Retention

## 1. Candidate Privacy Model
HirrApp strictly enforces candidate privacy by default:
- **Default State**: Candidate profiles and Career Passport kits are private (`PRIVATE`).
- **Recruiter Discovery**: Recruiters cannot browse or view a candidate's Career Passport unless:
  1. The candidate explicitly submits an application to a job posted by that recruiter's tenant company, OR
  2. The candidate intentionally opts in to recruiter discovery and sets visibility to `PUBLIC` or `AUTHENTICATED`.

---

## 2. Multi-Tenant Isolation & IDOR Defenses
All endpoints in `CareerPassportController` enforce candidate isolation:
- Every query is scoped by `@AuthenticationPrincipal UserPrincipal principal`:
  ```java
  coverLetterRepository.findByIdAndUserId(id, principal.getId())
  ```
- If an attacker attempts to fetch, update, or delete a resource belonging to another candidate (e.g. `GET /api/v1/candidates/passport/cover-letters/999`), the repository query returns empty and the service throws `ResourceNotFoundException`.
- No sensitive error details or existence proofs are leaked to unauthorized parties.

---

## 3. Full Data Portability & Export
In accordance with GDPR Article 20 (Right to Data Portability) and CCPA, the Career Passport provides full data export:
- **Endpoint**: `GET /api/v1/candidates/passport/export`
- **Output**: Machine-readable structured JSON document (`CareerPassportExportDto`) containing:
  - Export schema version and timestamp
  - Full personal profile, employment history, education, skills, and certifications
  - Document metadata for all uploaded resumes
  - Saved cover letter pitches
  - Reusable screening answers
  - Complete history of submitted job applications and non-sensitive status milestones
  - Active privacy settings

---

## 4. Retention & Deletion Rights
When a candidate deletes a draft cover letter or reusable answer from their Career Passport:
- It is permanently purged from active lookup tables.
- Historical applications previously submitted with that letter or answer maintain their decoupled immutable snapshot as required by recruitment compliance and EEOC auditing standards.

