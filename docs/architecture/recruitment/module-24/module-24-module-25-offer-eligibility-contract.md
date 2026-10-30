# Module 24 — Module 25 Offer Eligibility Contract

## 1. Context & Downstream Boundary

Module 25 owns formal offer generation, compensation rule validation, and offer letter generation.
Module 24 acts as the strict gatekeeper that qualifies whether a candidate application is authorized to proceed to formal offer generation.

---

## 2. Offer Eligibility Contract Specification

The service method:
`OfferEligibilityResponse getOfferEligibility(Long companyId, Long applicationId, String username)`

And the corresponding REST endpoint:
`GET /api/v1/recruitment/decisions/offer-eligibility/{applicationId}`

Provide the formal integration contract consumed by Module 25.

### 2.1 Verification Gate Invariants
For `isEligibleForOffer` to evaluate to `TRUE`, the following conditions must hold simultaneously:
1. **Application Status Invariant**:
   - `job_applications.status == ApplicationStatus.OFFER`.
2. **Active Decision Invariant**:
   - There must exist an active, non-superseded `HiringDecision` for the application (`is_superseded = FALSE`).
3. **Approval Status Invariant**:
   - The decision's `workflow_status == APPROVED`.
   - The decision's `approval_status == APPROVED`.
   - The decision's outcome `decision == APPROVED`.
4. **Tenant Isolation Invariant**:
   - The application and decision must belong to the requesting caller's verified company.

---

## 3. Contract Schema (`OfferEligibilityResponse`)

```json
{
  "success": true,
  "message": "Offer eligibility evaluated successfully",
  "data": {
    "applicationId": 200,
    "companyId": 100,
    "candidateId": 99,
    "candidateName": "David Candidate",
    "candidateEmail": "candidate@example.com",
    "jobId": 50,
    "jobTitle": "Senior Cloud Architect",
    "decisionId": 80,
    "decisionStatus": "APPROVED",
    "isEligibleForOffer": true,
    "recommendedSalary": 190000.00,
    "recommendedCurrency": "USD",
    "recommendedTitle": "Staff Systems Architect",
    "decisionMakerId": 2,
    "decisionMakerName": "Bob Hiring Manager",
    "approverId": 3,
    "approverName": "Carol Company Owner",
    "approvedAt": "2026-10-29T05:30:00",
    "ineligibilityReasons": []
  }
}
```

If any check fails, `isEligibleForOffer` is `false`, and `ineligibilityReasons` lists specific blockers (e.g. `"Application status is 'INTERVIEW'; must be in 'OFFER' status to generate offer."` or `"Hiring decision ID #81 is not approved"`).

