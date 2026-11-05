# Application Snapshot & Version Integrity

## 1. The Immutability Invariant
A foundational requirement of enterprise recruitment is legal defensibility and audit compliance. When an applicant applies for a position, the submitted materials constitute a point-in-time legal submission.

### Invariant Statement:
> **An applicant's subsequent modifications, deletions, or updates to their Career Passport, profile, resumes, cover letters, or reusable answers MUST NEVER mutate, overwrite, or delete historical submitted application records.**

---

## 2. Technical Implementation in HirrApp

In `com.hyrrapp.modules.application.service.impl.JobApplicationServiceImpl.applyForJob`:
1. **Contact Snapshot**:
   - `candidateNameSnapshot`: Captured string from candidate's full name at submission.
   - `candidateEmailSnapshot`: Captured email address.
   - `candidatePhoneSnapshot`: Captured contact number.
2. **Document Snapshot**:
   - `resumeDocumentId`: Immutable ID referencing the exact binary uploaded or selected at the time of submission.
3. **Form Answers Snapshot**:
   - `formAnswersJson`: Full JSON snapshot of all submitted responses, locked against future form edits or answer changes.
4. **Cover Letter Snapshot**:
   - `coverLetterContent`: Dedicated column added in `V114_1` storing the full verbatim text of the cover letter submitted for this specific requisition.

---

## 3. Comparative Verification

| Entity / Property | State at Submission (T0) | Candidate Edits at (T1) | Result on Historical Application Record |
|---|---|---|---|
| Candidate Name | "Jane Doe" | Changed to "Jane Smith" | Remains "Jane Doe" |
| Phone Number | "+1-555-0100" | Changed to "+1-555-9999" | Remains "+1-555-0100" |
| Resume Document | Document ID 10 | Replaced by Document ID 15 | References Document ID 10 |
| Cover Letter Draft | "Pitch version A" | Rewritten to "Pitch version B" | Preserves "Pitch version A" |
| Work Auth Answer | "US Citizen" | Changed to "Need H1B transfer" | Preserves "US Citizen" |

This guarantee protects both candidates (ensuring employers cannot manipulate past submissions) and employers (ensuring applicant qualifications are preserved for compliance audits).

