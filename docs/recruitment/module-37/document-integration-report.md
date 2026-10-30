# Module 37: Document & Evidence Management Integration Report

## 1. Document Lifecycle & Classification

Recruitment documents (resumes, certifications, degree transcripts, identity proofs, reference letters) represent sensitive evidence submitted by candidates and reviewed by recruiters.

### Document Classification & Verification States

```
[ Candidate / Recruiter Upload ]
              │
              ▼
    `DocumentVerificationStatus.UNVERIFIED` / `PENDING_REVIEW`
              │
              ├── [ Automated Validation ] (MIME type check, virus scan stub)
              │
              ├── [ Recruiter Approves ] ──> `VERIFIED`
              │
              └── [ Recruiter Rejects ] ──> `REJECTED` (with required reason)
```

---

## 2. API Contract & Security Verification

1. **Upload Contract:**
   - `POST /api/recruitment/documents/applications/{applicationId}/upload`
   - Content-Type: `multipart/form-data`
   - Parameters: `file` (MultipartFile), `category` (`RESUME`, `PORTFOLIO`, `CERTIFICATE`, `TRANSCRIPT`, `IDENTIFICATION`), `notes`
   - Response: `ApiResponse<ApplicationDocumentResponse>`

2. **Verification Contract:**
   - `POST /api/recruitment/documents/{id}/verify`
   - Body: `{"notes": "Verified against degree repository"}`
   - Outcome: Updates `verification_status` to `VERIFIED`, captures `verified_by` and `verified_at`.

3. **Rejection Contract:**
   - `POST /api/recruitment/documents/{id}/reject`
   - Body: `{"reason": "Document blurred and illegible"}`
   - Outcome: Updates `verification_status` to `REJECTED`, captures rejection reason and triggers notification to candidate.

4. **Multi-Tenant Boundary:**
   - Documents cannot be accessed or verified across tenants. Attempts by a recruiter in Company Beta to view or modify Company Alpha's candidate documents return an immediate 401/403 rejection.

