# Module 25: Offer Domain Model & State Machine

## 1. Domain Entities & Enums

### 1.1 `JobOffer` Entity
The primary recruitment offer record representing compensation parameters, formal commitments, approval state, and lifecycle lineage.

Key attributes:
- `id` (BIGINT, Primary Key)
- `applicationId` (BIGINT, indexed)
- `jobId` (BIGINT)
- `companyId` (BIGINT, indexed)
- `candidateId` (BIGINT)
- `decisionId` (BIGINT, references `HiringDecision`)
- `status` (`OfferStatus`: `DRAFT`, `SUBMITTED`, `APPROVED`, `REJECTED`, `RETURNED_FOR_REVISION`, `SUPERSEDED`, `EXTENDED`, `ACCEPTED`, `DECLINED`, `EXPIRED`, `WITHDRAWN`)
- `baseSalary` (NUMERIC(15, 2))
- `currency` (VARCHAR(10))
- `payPeriod` (VARCHAR(30))
- `variableCompensation` (NUMERIC(15, 2))
- `signOnBonus` (NUMERIC(15, 2))
- `equityGrantDetails` (VARCHAR(1000))
- `benefitsSummary` (TEXT)
- `specialConditions` (TEXT)
- `proposedStartDate` (DATE)
- `expirationDate` (TIMESTAMP)
- `decisionDate` (TIMESTAMP)
- `requiresApproval` (BOOLEAN)
- `approverId` / `approverName` / `approvalNotes` / `approvedAt`
- `requiresCompensationException` (BOOLEAN)
- `compensationExceptionReason` (TEXT)
- `isCompensationExceptionApproved` (BOOLEAN)
- `isSuperseded` (BOOLEAN, indexed)
- `supersededById` / `supersededOfferId`
- `offerLetterDocumentId` (BIGINT, references `application_documents`)
- `createdByUserId` / `submittedByUserId` / `submittedAt`
- `version` (Optimistic locking version counter)

### 1.2 `JobOfferAction` Entity
Immutable event ledger tracking every action executed on an offer:
- `id` (BIGINT)
- `offerId` (BIGINT)
- `actionType` (`JobOfferActionType`)
- `actorId` / `actorName` / `actorEmail` / `actorRole`
- `previousStatus` / `newStatus`
- `notes` (TEXT)
- `createdAt` (TIMESTAMP)

---

## 2. Offer State Machine

```mermaid
stateDiagram-v2
    [*] --> DRAFT: saveDraft()
    DRAFT --> SUBMITTED: submitOffer() (Requires Review)
    DRAFT --> APPROVED: submitOffer() (Within Band / Auto-Approved)
    
    SUBMITTED --> APPROVED: approveOffer()
    SUBMITTED --> REJECTED: rejectOffer()
    SUBMITTED --> RETURNED_FOR_REVISION: returnForRevision()
    
    RETURNED_FOR_REVISION --> SUPERSEDED: supersedeOffer()
    REJECTED --> SUPERSEDED: supersedeOffer()
    DRAFT --> SUPERSEDED: supersedeOffer()
    
    APPROVED --> EXTENDED: Module 26 Delivery
    EXTENDED --> ACCEPTED: Candidate Signs
    EXTENDED --> DECLINED: Candidate Rejects
    EXTENDED --> EXPIRED: Expiration Date Reached
    EXTENDED --> WITHDRAWN: Employer Revokes
```

### 2.1 State Transitions Summary

| From State | Trigger Action | Permitted Actor | Target State | Notes |
| :--- | :--- | :--- | :--- | :--- |
| `[None]` | `saveDraft` | Recruiter, Hiring Manager | `DRAFT` | Validates hiring decision eligibility. |
| `DRAFT` | `submitOffer` | Authoring Recruiter | `SUBMITTED` | Compensation exception verified if out of range. |
| `DRAFT` | `submitOffer` | Authoring Recruiter | `APPROVED` | If no exception required & company allows auto-approval. |
| `SUBMITTED` | `approveOffer` | Company Admin / Owner | `APPROVED` | Anti-self-approval strictly enforced. |
| `SUBMITTED` | `rejectOffer` | Company Admin / Owner | `REJECTED` | Reason mandatory; moves to terminal review state. |
| `SUBMITTED` | `returnForRevision` | Company Admin / Owner | `RETURNED_FOR_REVISION` | Guidance returned to recruiter. |
| Any non-terminal | `supersedeOffer` | Recruiter / Admin | `SUPERSEDED` | Marks old offer superseded; creates fresh offer version. |
| `APPROVED` | Module 26 Send | Recruiter / System | `EXTENDED` | Handed off to Module 26 delivery engine. |

