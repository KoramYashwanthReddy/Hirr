# Module 24 — Frontend Integration Report

## 1. Overview

Frontend integration for Module 24 is delivered through a vanilla JavaScript client API adapter located at:
`src/main/resources/static/app/recruiter/hiring-decisions.api.js`

The adapter adheres to HirrApp's architectural requirements:
- Zero build tools or compilation steps required.
- Standard fetch API with async/await.
- Automatic JWT authentication and company tenant header attachment.
- UMD export compatible with browser globals (`window.HiringDecisionApi`) and CommonJS/Node environments.

---

## 2. API Method Signatures

```javascript
// 1. Evaluate Decision Eligibility & Evidence Warnings
HiringDecisionApi.evaluateEligibility(applicationId, companyId);

// 2. Save Decision Draft
HiringDecisionApi.saveDraft(request, companyId);

// 3. Submit Decision for Approval & Lifecycle Execution
HiringDecisionApi.submitDecision(request, companyId);

// 4. Approve Decision (Advances to OFFER)
HiringDecisionApi.approveDecision(decisionId, approvalNotes, companyId);

// 5. Reject Decision Request
HiringDecisionApi.rejectDecisionRequest(decisionId, reason, companyId);

// 6. Return Decision for Revision
HiringDecisionApi.returnForRevision(decisionId, reason, companyId);

// 7. Supersede / Revise Decision
HiringDecisionApi.supersedeDecision(decisionId, newRequest, companyId);

// 8. Apply Executive Override
HiringDecisionApi.overrideDecision(decisionId, overrideRequest, companyId);

// 9. Get Decision by ID
HiringDecisionApi.getDecisionById(decisionId, companyId);

// 10. Get Decision Action Audit History
HiringDecisionApi.getDecisionHistory(decisionId, companyId);

// 11. Get Active Decision for Application
HiringDecisionApi.getActiveDecisionForApplication(applicationId, companyId);

// 12. List Pending Approvals (for Approver Dashboard)
HiringDecisionApi.getPendingApprovals(page, size, companyId);

// 13. Module 25 Offer Eligibility Contract
HiringDecisionApi.getOfferEligibility(applicationId, companyId);
```

