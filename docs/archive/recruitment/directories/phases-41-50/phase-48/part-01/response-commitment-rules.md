# Employer Response Commitment Rules & Decoupling Invariants

## 1. Commitment Types & Semantics
HirrApp defines five structured commitment categories:
- `APPLICATION_SCREENING`: Review of initial application, qualifications, and resume.
- `INTERVIEW_FEEDBACK`: Aggregation of interviewer panel notes and round outcome.
- `FINAL_DECISION`: Concluding hiring determination.
- `OFFER_DELIVERY`: Preparation and extension of formal employment terms.
- `GENERAL_UPDATE`: Ad-hoc operational progress update.

## 2. Commitment Lifecycle States
Commitments traverse a rigorous state machine:
- **`UPCOMING`**: The commitment is active, and the deadline has not passed.
- **`MET`**: The recruiter fulfilled the commitment (e.g., provided feedback or transitioned status) before or on deadline.
- **`OVERDUE`**: Dynamically computed when `status == UPCOMING` and `now() > expectedResponseDate`.
- **`REVISED`**: Recruiter extended or revised the response date, preserving the audit reason and previous target date.
- **`CANCELLED`**: The position was closed, candidate withdrew, or the commitment was voided with documented rationale.

```
                  ┌──────────────┐
                  │   UPCOMING   │
                  └──┬────────┬──┘
                     │        │
     now() > deadline│        │ recruiter fulfills
                     ▼        ▼
               ┌─────────┐  ┌─────┐
               │ OVERDUE │  │ MET │
               └──┬──────┘  └─────┘
                  │
   recruiter revises with reason
                  ▼
              ┌─────────┐
              │ REVISED │ ──► (new UPCOMING deadline)
              └─────────┘
```

## 3. The Decoupling Invariant
A fundamental architectural invariant of HirrApp Module 48:
> **An overdue commitment must NEVER alter, override, or corrupt the canonical `JobApplication.status`.**

### Rationale:
1. **Separation of Concerns**: Pipeline state reflects candidate qualification and process stages (`SCREENING`, `INTERVIEW`), whereas commitments represent operational service-level agreements (SLAs).
2. **Deterministic State**: Automatically moving an application to another status because a deadline elapsed would introduce false assumptions (e.g., auto-rejection or auto-advancement).
3. **Objective Transparency**: When a commitment is overdue, HirrApp presents an objective, neutral notice:
   > *"The expected response date has passed. The hiring team has been automatically flagged. Your application status remains actively recorded."*
   This avoids fabricating promises while transparently acknowledging elapsed deadlines.

