# Module 2 — Known Limitations & Scope Boundaries

## 1. Intentional Scope Boundaries (Module 2 vs Later Modules)
In adherence to the strict boundary rules of Module 2, the following features are intentionally scoped to later modules and are not implemented here:

1. **Document Storage & Upload Infrastructure (Module 4 & Module 5)**:
   - Module 2 defines `requiredEvidenceTypes` and tracks document metadata within `stageData`.
   - Direct multipart S3/local file uploads, virus scanning, chunked uploads, and encrypted presigned URLs belong to Module 4 (Evidence Storage Engine).

2. **Automated Third-Party Integration Verifiers (Module 8 - 12)**:
   - Module 2 supports reviewer manual verification and deterministic policy rules.
   - Real-time automated API verifications (e.g., MCA API, GSTIN Sandbox API, Digilocker Aadhaar e-KYC, Bank Penny Drop verification) belong to their respective dedicated modules.

3. **In-Flight Workflow Migration Engine**:
   - In-flight verification cases remain anchored to the workflow version that was active when their case was created.
   - If an administrator publishes version 2, existing in-progress cases continue on version 1. An automated migration tool to upgrade in-flight cases between incompatible versions is scheduled for a future governance milestone.

4. **Multi-Jurisdiction Tax Engines**:
   - Basic applicability rules support `INDIA` and `GLOBAL`. Complex multi-country regional tax compliance engines (e.g., VAT, EIN, EU VAT VIES) will expand in Module 15.

## 2. Technical Considerations & Edge Cases Handled
- **Concurrency Conflicts**: Handled via optimistic transaction locking and distinct role enforcement.
- **Network Interruptions**: The Company Owner UI saves drafts automatically or on demand before submission; in-flight edits are not lost.
- **Idempotency**: Submitting an already submitted or approved stage produces an idempotent or clear state error response rather than duplicating state.
