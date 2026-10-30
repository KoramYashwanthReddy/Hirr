# Module 37: Hiring Decisions, Approvals & Offer Delivery Integration Report

## 1. Collaborative Decision & Offer Lifecycle

The transition from completed candidate interviews to a confirmed hire requires strict multi-role governance:

```
[ All Interview Evaluations Submitted ]
                    │
                    ▼
[ Hiring Committee Review ] ──> `HiringCollaborationService`
                    │
                    ├── Decision Types: `HIRE`, `NO_HIRE`, `HOLD`, `ADDITIONAL_INTERVIEW_REQUIRED`
                    ├── If `HIRE`: Enters `PENDING_APPROVAL`
                    │
                    ▼
[ Executive Approval Gate ] ──> Restricted to `COMPANY_OWNER` / `COMPANY_ADMIN`
                    │
                    ├── Approve: Unlocks Job Offer authoring
                    ├── Return for Revision: Bounces back to recruiter with feedback
                    └── Reject: Transitions application to `REJECTED`
                    │
                    ▼
[ Job Offer Formulation ] ──> `JobOfferService`
                    │
                    ├── Validate compensation against approved budget & bands (`CompensationRulesEngine`)
                    ├── High-compensation exceptions require additional executive sign-off
                    │
                    ▼
[ Offer Delivery & Candidate Actions ]
                    │
                    ├── Recruiter Dispatches Offer: `POST /api/v1/recruitment/offers/{id}/deliver`
                    ├── Status: `EXTENDED`
                    │
                    ├── Candidate Views: `GET /api/v1/candidate/offers/{id}`
                    │
                    ├── Candidate Counterproposals: `POST .../counterproposal` -> `NEGOTIATION_IN_PROGRESS`
                    │
                    ├── Candidate Declines: `POST .../decline` -> `DECLINED`
                    │
                    └── Candidate Accepts: `POST .../accept` -> `ACCEPTED`
                                │
                                ▼
        [ Application Lifecycle Transitions to `HIRED` ]
        [ Pre-Hire Background Check Workflow Kickoff ]
```

---

## 2. Empirical Verification Evidence

1. **Eligibility Check Gate:**
   - Attempting to author an offer before the hiring decision is formally `APPROVED` is blocked with a 400 Bad Request error.
2. **Executive Decision Override Audit:**
   - When a Company Owner overrides a committee recommendation (e.g. from `NO_HIRE` to `HIRE`), an audit entry is created in `hiring_decision_actions`, recording the overriding user, timestamp, original decision, and detailed business justification.
3. **Offer Acceptance & Atomicity:**
   - Calling `POST /api/v1/candidate/offers/{id}/accept` transitions the offer to `ACCEPTED`, updates the application status to `HIRED`, logs the event to the Transactional Outbox, and triggers onboarding preparation in a single consistent transaction.

