# Module 25: Offer Approval Workflow & Separation of Duties

## 1. Approval Workflow Overview

Employment offers commit corporate budget, legal liability, and strategic headcount. HirrApp enforces an enterprise approval workflow ensuring appropriate oversight before any candidate receives an offer.

```
+--------------------------------------------------------------------------+
|                       Offer Approval Governance Matrix                  |
|                                                                          |
|  Role               | Can Create / Draft | Can Submit | Can Approve Offer |
|  ------------------ | ------------------ | ---------- | ----------------- |
|  RECRUITER          | YES                | YES        | NO                |
|  HIRING_MANAGER     | YES                | YES        | NO                |
|  INTERVIEWER        | NO                 | NO         | NO                |
|  COMPANY_ADMIN      | YES                | YES        | YES (Other Users) |
|  COMPANY_OWNER      | YES                | YES        | YES (Other Users) |
|  SUPER_ADMIN        | YES                | YES        | YES (Other Users) |
+--------------------------------------------------------------------------+
```

---

## 2. Separation of Duties (Anti-Self-Approval Rule)

A foundational principle of corporate governance is that **no individual may unilaterally commit financial obligations without independent review**:
1. When a user creates or drafts an offer, their user ID is recorded in `JobOffer.createdByUserId`.
2. Even if that user holds `COMPANY_ADMIN`, `COMPANY_OWNER`, or platform `SUPER_ADMIN` credentials, the system blocks them from approving an offer they authored:
   ```java
   if (offer.getCreatedByUserId() != null && offer.getCreatedByUserId().equals(approver.getId())) {
       throw new BadRequestException("Separation of duties violation: offer creator cannot approve their own offer. Another authorized company administrator must review this offer.");
   }
   ```
3. A distinct administrator or owner must inspect the compensation components, hiring decision summary, and salary range compliance before rendering an approval decision.

---

## 3. Approval Actions & Endpoints

### 3.1 Approve Offer (`POST /api/v1/recruitment/offers/{id}/approve`)
- **Authority**: `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, `SUPER_ADMIN`.
- **Preconditions**:
  - Offer status is `SUBMITTED` or `PENDING_APPROVAL`.
  - Offer is not superseded.
  - Separation of duties invariant passes.
- **Outcome**:
  - `status` -> `APPROVED`
  - `approverId`, `approverName`, `approvedAt`, `approvalNotes` persisted.
  - If compensation exception was flagged, `isCompensationExceptionApproved = true`.
  - `JobOfferAction` recorded with action `APPROVED`.
  - Notification dispatched to authoring recruiter.

### 3.2 Reject Offer (`POST /api/v1/recruitment/offers/{id}/reject`)
- **Authority**: Approver roles.
- **Outcome**:
  - `status` -> `REJECTED`
  - `JobOfferAction` recorded with action `REJECTED` and mandatory rejection reasoning.

### 3.3 Return for Revision (`POST /api/v1/recruitment/offers/{id}/return`)
- **Authority**: Approver roles.
- **Outcome**:
  - `status` -> `RETURNED_FOR_REVISION`
  - Rejection / feedback notes provided to recruiter.
  - Offer can be edited, revised, and resubmitted, or superseded.

