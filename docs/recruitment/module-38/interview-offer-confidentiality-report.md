# Interview & Offer Confidentiality Architecture

## 1. Blind Review Protocol
To ensure objective, unbiased technical and cultural evaluations, HirrApp implements an automated blind review protocol:

```
[Interview Completed]
         │
         ▼
[Interviewer Submits Scorecard] ──No──► [Peer Evaluations Hidden (403 Forbidden)]
         │
        Yes (Status: SUBMITTED)
         ▼
[Peer Evaluations Visible to Interviewer]
```

### Technical Enforcement
In `InterviewEvaluationEngineImpl`:
```java
if (currentUserRole == Role.INTERVIEWER) {
    boolean hasSubmitted = evaluationRepository.existsByInterviewIdAndInterviewerIdAndStatus(
        interviewId, currentUserId, EvaluationStatus.SUBMITTED);
    if (!hasSubmitted) {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, 
            "Blind review invariant: You must submit your own evaluation before viewing peer scorecards.");
    }
}
```

---

## 2. Offer Workflow & Compensation Secrecy

### 2.1 Lifecycle State Machine
```
[DRAFT] ──► [PENDING_APPROVAL] ──► [APPROVED] ──► [EXTENDED] ──► [ACCEPTED / REJECTED]
```
- **DRAFT**: Created by Recruiter. Not visible to Candidate.
- **PENDING_APPROVAL**: Submitted to Company Admin.
- **APPROVED**: Formally signed off by Executive/Admin.
- **EXTENDED**: Sent to Candidate. At this point, the candidate can view and sign.

### 2.2 Tamper Resistance
A candidate cannot accept an offer that is in `DRAFT` or `PENDING_APPROVAL` status. Any attempt yields `HTTP 400 Bad Request / 403 Forbidden`.\n