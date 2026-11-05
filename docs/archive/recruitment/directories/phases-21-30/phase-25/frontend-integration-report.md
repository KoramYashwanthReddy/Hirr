# Module 25: Frontend Integration Report

## 1. Vanilla JavaScript Client Adapter Architecture

In alignment with HirrApp's zero-build-step frontend strategy, Module 25 delivers a lightweight, dependency-free client adapter:
`src/main/resources/static/app/recruiter/job-offers.api.js`

### Key Design Pillars:
- **Zero Build Step**: Native browser execution without Webpack, Vite, Babel, or external bundles.
- **Universal Module Compatibility**: Supports browser window global `window.JobOffersApi` and CommonJS `module.exports`.
- **Integrated Token & Multi-Tenancy**: Automatically retrieves JWT Bearer authentication tokens from `localStorage` / `sessionStorage` and injects `X-Company-Id` headers when specified.
- **Robust Binary Blob Handling**: Seamlessly transforms binary PDF streams into automatic client-side file downloads with content-disposition header parsing.

---

## 2. API Method Signature Mapping

| Client Method | HTTP Verb | Backend URL | Purpose |
| :--- | :--- | :--- | :--- |
| `validateCompensation(req, companyId)` | `POST` | `/api/v1/recruitment/offers/validate` | Validates proposed package against salary bands. |
| `saveDraft(req, companyId)` | `POST` | `/api/v1/recruitment/offers/draft` | Creates or updates an offer draft without lifecycle advance. |
| `submitOffer(req, companyId)` | `POST` | `/api/v1/recruitment/offers` | Submits offer for formal review or auto-approval. |
| `approveOffer(id, req, companyId)` | `POST` | `/api/v1/recruitment/offers/{id}/approve` | Approves offer (enforces separation of duties). |
| `rejectOffer(id, reason, companyId)` | `POST` | `/api/v1/recruitment/offers/{id}/reject` | Rejects offer with mandatory audit reasoning. |
| `returnForRevision(id, reason, companyId)` | `POST` | `/api/v1/recruitment/offers/{id}/return` | Returns offer to recruiter for compensation revision. |
| `supersedeOffer(id, req, companyId)` | `POST` | `/api/v1/recruitment/offers/{id}/supersede` | Revises and supersedes old offer with new version. |
| `generateOfferDocument(id, companyId)` | `POST` | `/api/v1/recruitment/offers/{id}/document` | Generates official PDF-1.4 employment agreement. |
| `downloadOfferDocument(id, companyId)` | `GET` | `/api/v1/recruitment/offers/{id}/document` | Triggers browser download of generated PDF letter. |
| `getOfferById(id, companyId)` | `GET` | `/api/v1/recruitment/offers/{id}` | Fetches offer details and compensation package. |
| `getOfferHistory(id, companyId)` | `GET` | `/api/v1/recruitment/offers/{id}/history` | Retrieves chronological audit trail of offer actions. |
| `getActiveOfferForApplication(appId, companyId)` | `GET` | `/api/v1/recruitment/offers/applications/{appId}` | Retrieves current active, non-superseded offer. |
| `getPendingApprovals(params, companyId)` | `GET` | `/api/v1/recruitment/offers/pending` | Retrieves offers awaiting executive review. |
| `checkDeliveryEligibility(id, companyId)` | `GET` | `/api/v1/recruitment/offers/{id}/delivery-eligibility` | Evaluates Module 26 delivery readiness. |
| `getOffers(params, companyId)` | `GET` | `/api/v1/recruitment/offers` | Paginated search with optional status filters. |

---

## 3. UI Component Integration Pattern

Example Recruiter UI invocation:
```javascript
// Step 1: Pre-flight validate compensation
const validation = await JobOffersApi.validateCompensation({
    jobId: currentJobId,
    baseSalary: 165000,
    currency: 'USD',
    payPeriod: 'ANNUAL',
    signOnBonus: 10000
});

if (validation.requiresCompensationException) {
    showExceptionModal("Proposed salary exceeds band. Please provide justification.");
}

// Step 2: Submit offer with justification
const offer = await JobOffersApi.submitOffer({
    applicationId: currentAppId,
    baseSalary: 165000,
    currency: 'USD',
    payPeriod: 'ANNUAL',
    signOnBonus: 10000,
    compensationExceptionReason: "Top 1% technical evaluation score"
});

// Step 3: Once approved, generate and download letter
await JobOffersApi.generateOfferDocument(offer.id);
await JobOffersApi.downloadOfferDocument(offer.id);
```

