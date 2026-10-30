# Module 25: Offer Eligibility & Module 24 Integration

## 1. Overview & Policy Requirements

In HirrApp, an employment offer cannot be drafted or issued without verified authority. Module 25 integrates directly with Module 24 (`HiringDecisionEngine`) to enforce strict pre-offer preconditions.

### Core Eligibility Criteria:
1. **Application Lifecycle State**:
   - The candidate's `JobApplication` must have advanced to `ApplicationStatus.OFFER`.
   - Any attempt to create an offer for applications in `APPLIED`, `SCREENING`, `INTERVIEW`, `REJECTED`, or `WITHDRAWN` is immediately rejected.
2. **Authorized Hiring Decision**:
   - An active (non-superseded) `HiringDecision` must exist for the application in the same company tenant.
   - The decision outcome must be `HiringDecisionStatus.HIRE`.
   - The decision's approval workflow status must be `ApprovalStatus.APPROVED` and `HiringDecisionWorkflowStatus.APPROVED`.
3. **Active Lineage Linking**:
   - The created `JobOffer` permanently records `decisionId`, binding the offer to the exact evidentiary and governance record of the hiring decision.
4. **Tenant Isolation**:
   - The company ID on the application, hiring decision, and job posting must match the operator's authenticated company tenancy.

---

## 2. Integration Flow

```mermaid
sequenceDiagram
    autonumber
    actor Recruiter
    participant OfferController as JobOfferController
    participant OfferService as JobOfferServiceImpl
    participant DecisionEngine as HiringDecisionEngine
    participant ApplicationRepo as JobApplicationRepository
    participant JobOfferRepo as JobOfferRepository

    Recruiter->>OfferController: POST /api/v1/recruitment/offers (or /draft)
    OfferController->>OfferService: submitOffer(companyId, request, username)
    OfferService->>ApplicationRepo: findById(applicationId)
    ApplicationRepo-->>OfferService: JobApplication (status=OFFER)
    OfferService->>DecisionEngine: getOfferEligibility(companyId, applicationId, username)
    DecisionEngine-->>OfferService: OfferEligibilityResponse(eligible=true, decisionId=777)
    OfferService->>JobOfferRepo: save(JobOffer with decisionId=777)
    JobOfferRepo-->>OfferService: Saved JobOffer
    OfferService-->>OfferController: JobOfferDto
    OfferController-->>Recruiter: 200 OK (JobOfferDto)
```

---

## 3. Failure Handling & Blocker Messages

When eligibility checks fail, the engine generates clear, actionable error messages:
- `"Application status is INTERVIEW, but must be in OFFER state to draft or issue an employment offer"`
- `"Application 500 is not eligible for offer generation: Hiring decision has not been approved yet"`
- `"Job application not found in company tenant"`
- `"Separation of duties violation: offer creator cannot approve their own offer"`

