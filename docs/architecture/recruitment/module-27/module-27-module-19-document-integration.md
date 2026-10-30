# Module 27 — Module 19 Document Integration Report

## 1. Integration Scope
Module 27 leverages the document storage, virus scanning, and access control capabilities implemented in **Module 19 (Recruitment Document, Resume & Evidence Management)**.

## 2. Integration Architecture

```mermaid
flowchart LR
    Candidate[Candidate User] -->|1. Upload File| M19[Module 19: RecruitmentDocumentService]
    M19 -->|2. Validate & Store| AppDoc[(ApplicationDocument)]
    Candidate -->|3. Submit Evidence with documentId| M27[Module 27: PreHireService]
    M27 -->|4. Verify Ownership| AppDoc
    M27 -->|5. Link Evidence Submission| PreHireSub[(PreHireEvidenceSubmission)]
    Recruiter[Recruiter / Reviewer] -->|6. Inspect Linked Document| M19
```

## 3. Ownership & Multi-Tenant Security Controls
When a candidate submits an evidence payload containing a `documentId`:
1. `PreHireVerificationAndConfirmationServiceImpl` looks up the `ApplicationDocument` from `ApplicationDocumentRepository`.
2. Verifies that `doc.getCandidateId().equals(candidate.getId())`.
3. Verifies that `doc.getCompanyId().equals(workflow.getCompanyId())`.
4. If either check fails, an `UnauthorizedException` is thrown, preventing cross-candidate and cross-tenant evidence spoofing.

## 4. Document Types & Storage Resilience
- Acceptable document types defined on the prerequisite template (`acceptableDocumentTypes = "PDF,PNG,JPEG"`) are enforced.
- Files stored via Module 19 retain immutable hashes and audit trails accessible during pre-hire compliance reviews.

