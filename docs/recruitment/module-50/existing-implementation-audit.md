# Existing Implementation Audit — Candidate Profile & Application Kit

## 1. Executive Summary
Before designing Module 50, an exhaustive audit of HirrApp's candidate domain and recruitment submission workflows was conducted. The objective was to reuse existing domain entities, avoid duplicated models, and guarantee that new features extend the established architecture seamlessly.

---

## 2. Repository Findings

### 2.1 Candidate Profile Domain (`com.hyrrapp.modules.candidate`)
- **Entities & Tables**:
  - `user_profiles`: holds candidate summary, headline, contact coordinates, visibility mode, and links.
  - `candidate_employments`: records historical employment terms, companies, and achievements.
  - `candidate_educations`: stores academic credentials and degrees.
  - `candidate_skills`: contains tagged technical and behavioral competencies.
  - `candidate_certifications`: holds industry certificates and licenses.
  - `candidate_projects`: contains portfolio projects.
- **Completeness Engine**:
  - `ProfileCompletionResponse`: evaluates completeness percentage based on presence of essential sections (summary, experience, education, skills, certifications).

### 2.2 Resume Management (`com.hyrrapp.modules.user.repository.UserDocumentRepository`)
- **Document Model**:
  - Stored in `user_documents` with `category = 'RESUME'`, `is_primary BOOLEAN`, `active BOOLEAN`, and `version_number INT`.
  - Version trees supported via `parent_document_id`.
  - File binaries are persisted securely via configured object storage / file system providers.

### 2.3 Dynamic Job Forms (`com.hyrrapp.modules.jobs.form`)
- **Configurable Forms**:
  - Requisitions can configure custom forms with versioning (`JobFormVersion`).
  - Fields contain immutable keys (`fieldKey`), data types (`JobFormFieldType`), required flags, and choice options.
  - Answer submissions are validated via `JobFormSubmissionValidationRequest`.

### 2.4 Application Lifecycle & Snapshots (`JobApplicationServiceImpl.java`)
- When a candidate applies for a job:
  - `JobApplication` record is created in `job_applications`.
  - Immutable candidate contact snapshot is captured: `candidateNameSnapshot`, `candidateEmailSnapshot`, `candidatePhoneSnapshot`.
  - Form answers are persisted as an immutable JSON string: `formAnswersJson`.
  - The submitted resume document ID is recorded: `resumeDocumentId`.
- **Identified Gap Prior to Module 50**:
  - Candidates did not have a dedicated repository for reusable cover letters (`candidate_cover_letters`). Cover letters were ad-hoc or omitted.
  - Candidates could not persist canonical answers (`candidate_reusable_answers`) to automatically prefill recurring form fields across multiple employers.
  - No unified prefill endpoint existed to package the candidate's profile, default resume, default cover letter, and pre-mapped form answers in one pre-flight transaction.

---

## 3. Scope of Module 50 Enhancements
1. Add `candidate_cover_letters` table for saved pitch drafts with default selection.
2. Add `candidate_reusable_answers` table for key-value answers indexed by candidate ID.
3. Add `cover_letter_content TEXT` column to `job_applications` so each application permanently retains an immutable copy of the submitted pitch.
4. Implement `CareerPassportService` and `CareerPassportController` exposing prefill, management, and export endpoints.
5. Create modern HTML/CSS/JS frontend for the Candidate Career Passport.

