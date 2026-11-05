# Known Limitations & Risk Register — Module 50

## 1. Known Limitations & Design Boundaries

1. **Deterministic Key Matching for Application Answers**:
   - Reusable answers rely on deterministic question keys (`work_authorization`, `notice_period`, etc.).
   - If an employer creates an entirely custom, non-standard question key in their dynamic form (e.g. `req_question_9812`), the prefill engine cannot guess the intent without manual candidate input. This is by design to prevent erroneous or hallucinated candidate answers.
2. **Text-Only Cover Letters**:
   - Saved cover letters are stored as UTF-8 formatted text. Rich HTML or formatted Word documents are not parsed into styled templates, preventing cross-browser layout inconsistencies and XSS vectors.
3. **Single File Download on Export**:
   - Full data portability exports metadata and references for uploaded resumes. Binary documents (PDFs) are downloaded individually via existing document endpoints to keep JSON export payloads lightweight and performant.

---

## 2. Risk Register & Mitigations

| Risk ID | Description | Severity | Likelihood | Mitigation Implemented |
|---|---|---|---|---|
| **RSK-50-01** | Candidate updates profile or deletes resume, causing past submitted job applications to lose data. | Critical | Low | **Snapshot Architecture**: Historical applications store immutable text and binary IDs that are completely decoupled from subsequent profile mutations. |
| **RSK-50-02** | Attacker probes integer IDs to read or delete another candidate's cover letters or reusable answers (IDOR). | High | Low | **Strict Principal Scoping**: All database queries enforce `WHERE id = :id AND user_id = :userId`. Throws 404 on mismatched ownership. |
| **RSK-50-03** | Multiple simultaneous requests attempt to set conflicting default cover letters. | Medium | Low | **Atomic Default Clearing**: `coverLetterRepository.clearDefaultCoverLetters(userId)` executed within a single `@Transactional` method before setting new default. |
| **RSK-50-04** | Rapid application submissions with prefill kits cause accidental duplicate submissions. | Medium | Low | **Eligibility Gate & Idempotency**: `generateApplicationPrefillKit` checks active submission state; application submission enforces unique constraint `uk_active_job_application` and idempotency hashing. |

