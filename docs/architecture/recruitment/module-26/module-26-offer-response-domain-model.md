# Module 26 — Offer Response Domain Model

## 1. Domain Entities & Value Objects

Module 26 introduces dedicated domain entities, enums, and extensions to represent the complete offer delivery, negotiation, acceptance, and expiration lifecycle.

### 1.1 `JobOffer` (Core Aggregate Root - Enriched)

| Field | Type | Constraint | Description |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Identity | Unique offer identifier |
| `status` | `OfferStatus` | Not Null | `DRAFT`, `PENDING_APPROVAL`, `APPROVED`, `EXTENDED`, `NEGOTIATION_IN_PROGRESS`, `ACCEPTED`, `REJECTED`, `DECLINED`, `WITHDRAWN`, `EXPIRED`, `RETURNED_FOR_REVISION`, `SUPERSEDED` |
| `candidateViewedAt` | `LocalDateTime` | Nullable | Exact UTC timestamp when candidate first accessed offer details |
| `candidateViewCount` | `Integer` | Default 0 | Cumulative number of times the candidate accessed the offer workspace |
| `acceptedAt` | `LocalDateTime` | Nullable | Exact UTC timestamp of candidate acceptance |
| `declineReason` | `String (1000)` | Nullable | Formal candidate reason for declining the offer |
| `withdrawnAt` | `LocalDateTime` | Nullable | Timestamp when employer rescinded the offer |
| `withdrawnByUserId` | `Long` | FK -> `users(id)` | Recruiter or admin who executed withdrawal |
| `withdrawnReason` | `String (1000)` | Nullable | Mandatory rationale for withdrawing the offer |
| `extensionReason` | `String (1000)` | Nullable | Recruiter justification for extending expiration deadline |
| `extendedByUserId` | `Long` | FK -> `users(id)` | Recruiter who extended the expiration deadline |
| `version` | `Long` | JPA `@Version` | Optimistic concurrency control lock counter |

### 1.2 `OfferDeliveryAttempt` (Entity)

Records every outbound dispatch event to guarantee traceability and idempotency.

| Field | Type | Constraint | Description |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Identity | Unique delivery attempt ID |
| `offerId` | `Long` | FK -> `job_offers(id)` | Target offer |
| `companyId` | `Long` | Not Null | Multi-tenant organization |
| `candidateId` | `Long` | FK -> `users(id)` | Candidate recipient |
| `deliveryChannel` | `String (50)` | Default `'EMAIL'` | Dispatch channel (`EMAIL`, `IN_APP`) |
| `recipientEmail` | `String (150)` | Not Null | Target email address |
| `idempotencyKey` | `String (120)` | Unique, Not Null | Client-supplied unique token preventing duplicate dispatches |
| `status` | `DeliveryAttemptStatus` | Not Null | `REQUESTED`, `PENDING`, `DELIVERED`, `FAILED` |
| `providerMessageId` | `String (100)` | Nullable | External or internal email message ID |
| `isResend` | `Boolean` | Default `false` | True if this attempt was an explicit reminder/resend |
| `attemptTimestamp` | `LocalDateTime` | Not Null | UTC timestamp when dispatch was initiated |
| `deliveredTimestamp` | `LocalDateTime` | Nullable | UTC timestamp when communication provider acknowledged delivery |
| `errorMessage` | `String (1000)` | Nullable | Failure reason if delivery failed |
| `initiatedByUserId` | `Long` | FK -> `users(id)` | User who triggered the delivery |

### 1.3 `OfferNegotiation` (Entity)

Represents each round of structured compensation negotiation and counterproposal.

| Field | Type | Constraint | Description |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Identity | Unique negotiation proposal ID |
| `offerId` | `Long` | FK -> `job_offers(id)` | Target offer |
| `roundNumber` | `Integer` | Not Null | 1-based sequential negotiation round counter |
| `counterBaseSalary` | `BigDecimal (15,2)` | Nullable | Candidate proposed base salary |
| `counterCurrency` | `String (10)` | Nullable | Currency code (e.g., USD, EUR, INR) |
| `counterPayPeriod` | `String (30)` | Nullable | Pay frequency (e.g., ANNUAL, MONTHLY) |
| `counterVariableCompensation` | `BigDecimal (15,2)` | Nullable | Candidate proposed bonus/commission |
| `counterSignOnBonus` | `BigDecimal (15,2)` | Nullable | Candidate proposed sign-on bonus |
| `counterProposedStartDate` | `LocalDateTime` | Nullable | Candidate proposed start date |
| `candidateNotes` | `TEXT` | Nullable | Candidate justification or comments |
| `employerResponse` | `TEXT` | Nullable | Employer feedback on counterproposal |
| `status` | `String (40)` | Not Null | `PENDING_REVIEW`, `ACCEPTED`, `REJECTED`, `COUNTERED`, `REVISED` |
| `submittedByUserId` | `Long` | FK -> `users(id)` | Candidate user ID |
| `reviewedByUserId` | `Long` | FK -> `users(id)` | Recruiter or hiring manager user ID |
| `reviewedAt` | `LocalDateTime` | Nullable | Review timestamp |
| `supersededOfferId` | `Long` | FK -> `job_offers(id)` | New offer version if negotiation yielded supersession |

---

## 2. Domain Enums

### 2.1 `DeliveryAttemptStatus`
* `REQUESTED`
* `PENDING`
* `DELIVERED`
* `FAILED`

### 2.2 `NegotiationStatus`
* `SUBMITTED`
* `UNDER_REVIEW`
* `ACCEPTED`
* `REJECTED`
* `COUNTERED`
* `REVISED`

### 2.3 `JobOfferActionType` (Audit Extensions)
* `DELIVERED`
* `RESENT`
* `VIEWED_BY_CANDIDATE`
* `COUNTERPROPOSAL_SUBMITTED`
* `COUNTERPROPOSAL_ACCEPTED`
* `COUNTERPROPOSAL_REJECTED`
* `ACCEPTED`
* `DECLINED`
* `EXPIRED`
* `WITHDRAWN`
* `DEADLINE_EXTENDED`

