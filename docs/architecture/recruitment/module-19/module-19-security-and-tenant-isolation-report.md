# Module 19 — Security & Tenant Isolation Report

## 1. Scope & Objective

This report details the security safeguards, access control mechanisms, tenant isolation enforcement, and vulnerability mitigations governing Module 19.

---

## 2. Multi-Tenant Isolation Enforcement

Recruitment documents frequently contain sensitive Personally Identifiable Information (PII) including resumes, personal addresses, salary history, and academic transcripts.

HirrApp enforces tenant isolation through a multi-layer verification model:
1. **Candidate Verification**:
   - When a candidate accesses, uploads, or downloads documents via `/api/v1/candidates/applications/{applicationId}/documents/**`, the engine verifies:
     ```java
     if (application.getUserId() == null || !application.getUserId().equals(user.getId())) {
         throw new UnauthorizedException("Access denied: application does not belong to you");
     }
     ```
   - Candidates cannot access or enumerate documents belonging to other applicants.
2. **Company / Recruiter Tenant Isolation**:
   - Every recruiter request resolves the user's active company membership via `CompanyAccessPolicyService` and `resolveUserCompanyId(...)`.
   - Before returning or streaming any document, the engine asserts that `targetCompanyId.equals(doc.getCompanyId())`.
   - Attempts by recruiters from Company A to query or download documents belonging to Company B are rejected with `UnauthorizedException` (HTTP 403).

---

## 3. IDOR and Guessing Defenses

- **No Predictable Sequential Paths**: Physical storage references use randomized UUID tokens (`users/{userId}/{yyyy/MM}/{uuid8}-{filename}`).
- **Two-Key Lookup**: Recruiter lookups query `findByIdAndCompanyId(documentId, companyId)`; candidate lookups query `findByIdAndCandidateId(documentId, candidateId)`.
- Even if an attacker guesses a valid `documentId`, access fails immediately if the document is not linked to their authenticated identity or company.

---

## 4. Defense Against Malicious Payloads

- **Path Traversal**: Filenames containing `..`, `/`, `\`, or `\0` are rejected immediately.
- **Header Injection**: Safe filename replacement strips control characters before setting `Content-Disposition`.
- **Magic-Byte Sniffing Prevention**: Files must match expected binary headers (`%PDF-`, `\x89PNG`, `\xFF\xD8\xFF`, `PK\x03\x04`). Executables (`MZ`) are rejected.
- **XSS Prevention**: Script tags `<script>` and HTML constructs `<html` inside document payloads are rejected.
- **Strict Headers**: `X-Content-Type-Options: nosniff`, `Content-Security-Policy: default-src 'none'; sandbox`, and `X-Frame-Options: DENY`.

