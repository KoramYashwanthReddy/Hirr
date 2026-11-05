# Employer Verification Workflow

## 1. Corporate Identity Verification Lifecycle

```mermaid
stateDiagram-v2
    [*] --> NOT_SUBMITTED
    NOT_SUBMITTED --> PENDING_REVIEW : Submit Evidence & Registration
    PENDING_REVIEW --> REQUIRES_MORE_INFORMATION : Auditor Requests Clarification
    REQUIRES_MORE_INFORMATION --> PENDING_REVIEW : Resubmitted by Employer
    PENDING_REVIEW --> VERIFIED : Approved by Independent Auditor
    PENDING_REVIEW --> REJECTED : Fraudulent/Invalid Evidence
    VERIFIED --> SUSPENDED : Violation / Investigation
    SUSPENDED --> VERIFIED : Reinstated after Audit
    REJECTED --> [*]
```

---

## 2. Evidence Submission & Validation Rules

When an employer submits a verification request (`POST /api/v1/employer/verification`):
1. **Corporate Metadata**:
   - `companyName`: Required, trimmed.
   - `businessRegistrationNumber`: Official government tax/registration code (EIN, GSTIN, CIN).
   - `officialWebsite`: Validated URL format.
   - `officialEmail`: Must be a corporate domain email.
2. **Document Evidence**:
   - Valid file types: PDF, PNG, JPG/JPEG, WEBP.
   - Prohibited dangerous extensions strictly blocked: `.exe`, `.sh`, `.bat`, `.cmd`, `.msi`, `.vbs`, and path traversal (`../`, `..\`).
   - Secure non-public storage link.

---

## 3. Administrative Review & Separation of Duties

The verification review endpoint (`POST /api/v1/admin/job-verification-requests/{requestId}/decision`) enforces:
1. **Auditor Authentication**: Restricted to `ROLE_ADMIN` and `ROLE_SUPER_ADMIN`.
2. **Separation of Duties (No Self-Approval)**:
   - If `reviewerEmail.equalsIgnoreCase(request.getOfficialEmail())` -> Rejected (`400 Bad Request`).
   - If reviewer's authenticated user ID equals `request.getUserId()` -> Rejected (`400 Bad Request`).
3. **State Synchronization**:
   - `VERIFIED`: Company entity verification field set to `"VERIFIED"`.
   - `REJECTED`: Company entity verification field set to `"REJECTED"`.
   - `SUSPENDED`: Company entity verification field set to `"UNVERIFIED"`.
4. **Audit Logging & Notifications**:
   - Logs `EMPLOYER_VERIFICATION_REVIEWED` in `SuperAdminAuditLogService`.
   - Sends real-time notification to the employer owner.

