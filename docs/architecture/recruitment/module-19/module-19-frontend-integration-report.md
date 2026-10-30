# Module 19 — Frontend Integration Report

## 1. Scope & Objective

This report documents the vanilla JavaScript client integration, API client adapters, and recruiter UI wiring for recruitment documents, resumes, and evidence verification.

---

## 2. Frontend Files and Component Mapping

1. **Recruiter API Client**:
   - [`src/main/resources/static/app/recruiter/recruitment-documents.api.js`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/recruiter/recruitment-documents.api.js): Centralized client adapter for recruitment document management and evidence verification.
   - [`src/main/resources/static/app/recruiter/application-details/application-details.api.js`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/recruiter/application-details/application-details.api.js): Extended with `getApplicationDocuments`, `verifyDocumentEvidence`, and `rejectDocumentEvidence`.
2. **Candidate Application Client**:
   - [`src/main/resources/static/app/user/job-detail/apply-job-modal/apply-job-modal.js`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/job-detail/apply-job-modal/apply-job-modal.js): Manages candidate resume selection (`SAVED` vs `UPLOAD`) and snapshot binding during application submission.

---

## 3. JavaScript Methods in `recruitment-documents.api.js`

```javascript
import { apiClient } from '/js/core/api-client.js';

export const recruitmentDocumentsApi = {
    // 1. Recruiter: Retrieve application attachments and evidence
    async getApplicationDocuments(applicationId, companyId = null) { ... },

    // 2. Recruiter: Get document metadata
    async getDocumentMetadata(documentId, companyId = null) { ... },

    // 3. Recruiter: Download document (binary attachment)
    async downloadDocument(documentId, companyId = null) { ... },

    // 4. Recruiter: Preview document (inline tab)
    async previewDocument(documentId, companyId = null) { ... },

    // 5. Recruiter: Verify candidate evidence
    async verifyDocument(documentId, companyId = null, notes = '') { ... },

    // 6. Recruiter: Reject candidate evidence with reason
    async rejectDocument(documentId, companyId = null, reason = '') { ... },

    // 7. Recruiter: Deactivate document
    async deactivateDocument(documentId, companyId = null) { ... },

    // 8. Candidate: Upload new application attachment
    async uploadCandidateApplicationDocument(applicationId, file, category, notes) { ... },

    // 9. Candidate: Attach existing library document to application
    async attachCandidateDocument(applicationId, userDocumentId, category) { ... },

    // 10. Candidate: List own application documents
    async getMyApplicationDocuments(applicationId) { ... }
};
```

---

## 4. UI Guidelines & Security Practices

- **Sanitized Filename Rendering**: All filenames displayed in the DOM are escaped using `escapeHtml(...)` or `textContent` to prevent DOM-based XSS.
- **Evidence Verification Badges**: Render badges indicating verification state:
  * `UNVERIFIED`: Neutral warning badge (`badge-warning`).
  * `VERIFIED`: Green success badge (`badge-success`) with reviewer tooltip.
  * `REJECTED`: Red danger badge (`badge-danger`) with rejection reason tooltip.
- **Progressive Disclosure**: Verification and rejection action dialogs are displayed only to authorized recruiters and hiring managers.

