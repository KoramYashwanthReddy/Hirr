# Proposed capability audit: offer and pre-hire workflow

**Status:** Verify existing application/recruitment/interview code and migrations before adding this capability; parts of offer lifecycle may already exist.

## Current capability flow to verify

```mermaid
flowchart LR
    Decision[Hiring decision] --> Application[Application / recruitment state]
    Application --> Notify[Candidate communication]
    Notify --> Hire[Hired / closed state]
```

## Proposed enterprise flow

```mermaid
flowchart LR
    Decision[Authorized hiring decision] --> Approval[Compensation and headcount approval]
    Approval --> Draft[Versioned offer draft]
    Draft --> Review[Legal / manager approval]
    Review --> Deliver[Secure delivery and acceptance]
    Deliver --> Change[Negotiate / amend / withdraw / expire]
    Change --> Sign[Signature evidence]
    Sign --> Handoff[Pre-hire checks and HR handoff]
    Handoff --> Audit[Retention and audit record]
```

## To verify/build

- Model offer versions, terms, currency, approvals, authorized signers, candidate delivery, acceptance, decline, expiry and withdrawal.
- Keep negotiation history, e-signature evidence, document access, provider callbacks and idempotency auditable.
- Coordinate pre-hire verification and HRIS/onboarding handoff only in markets where customer/legal scope supports it.
- Acceptance: exercise concurrent edits, failed delivery, expired link, candidate counteroffer, withdrawal and final hiring-state reconciliation.
