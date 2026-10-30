# Module 26 — Offer Lifecycle and Transition Matrix

## 1. Offer State Transition Matrix

The `JobOffer` lifecycle is strictly defined to prevent illegal state mutations, race conditions, or unapproved terms delivery.

| Origin State | Permitted Target States | Trigger Actor | Preconditions & Invariants |
| :--- | :--- | :--- | :--- |
| `DRAFT` | `PENDING_APPROVAL`, `APPROVED` | Recruiter / HM | Compensation within budget or flagged for exception |
| `PENDING_APPROVAL`| `APPROVED`, `RETURNED_FOR_REVISION`, `REJECTED` | Approver / Admin | Role verification & budget review |
| `APPROVED` | `EXTENDED`, `SUPERSEDED`, `WITHDRAWN` | Recruiter | Must pass `OfferDeliveryEligibilityResponse` |
| `EXTENDED` | `NEGOTIATION_IN_PROGRESS`, `ACCEPTED`, `DECLINED`, `EXPIRED`, `WITHDRAWN`, `SUPERSEDED` | Candidate / Recruiter / System | Invariant: `expirationDate > now` |
| `NEGOTIATION_IN_PROGRESS` | `EXTENDED`, `ACCEPTED`, `DECLINED`, `EXPIRED`, `WITHDRAWN`, `SUPERSEDED` | Candidate / Recruiter / System | Proposal review status determines next state |
| `ACCEPTED` | *Terminal State* | Candidate | Atomically triggers Module 14 to `HIRED` |
| `DECLINED` | *Terminal State* | Candidate | Atomically triggers Module 14 to `REJECTED` |
| `EXPIRED` | `EXTENDED`, `WITHDRAWN` | Recruiter / System | Can be re-opened by extending deadline |
| `WITHDRAWN` | *Terminal State* | Recruiter / Employer | Offer rescinded before acceptance |
| `SUPERSEDED` | *Terminal State* | System / Recruiter | Newer version active |

---

## 2. Interaction with Module 14 Application Lifecycle Engine

```
                          [Application: OFFER]
                                    |
          +-------------------------+-------------------------+
          |                                                   |
Candidate Accepts                                   Candidate Declines
          |                                                   |
          v                                                   v
[Application: HIRED]                                [Application: REJECTED]
(Terminal State)                                    (Terminal State)
```

1. **Acceptance Integration**:
   * Command: `ApplicationTransitionCommand.builder().applicationId(offer.getApplicationId()).targetStatus(ApplicationStatus.HIRED).actorEmail(candidateEmail).actorRole("CANDIDATE").candidateInitiated(true).reason("Candidate accepted formal employment offer").build()`.
2. **Decline Integration**:
   * Command: `ApplicationTransitionCommand.builder().applicationId(offer.getApplicationId()).targetStatus(ApplicationStatus.REJECTED).actorEmail(candidateEmail).actorRole("CANDIDATE").candidateInitiated(true).reason("Candidate declined employment offer: " + reason).build()`.

