# Application Transparency Model & Status Explanations

## 1. Domain Architecture
The Application Transparency Model bridges the gap between internal recruitment pipeline operations and candidate clarity. Candidates require context regarding where their application stands, what criteria are being evaluated, and what actions to expect next.

```
       Canonical ApplicationStatus (JobApplication.java)
                              │
               ┌──────────────┴──────────────┐
               ▼                             ▼
    Internal Recruitment Ops      Candidate Transparency View
    (Scores, evaluations,        (Status title, public explanation,
     recruiter private notes)      next steps, response commitments,
                                   chronological public milestones)
```

## 2. Canonical Status Explanation Matrix

| Canonical Status | Public Status Title | Candidate Explanation | Expected Next Step |
| :--- | :--- | :--- | :--- |
| **`APPLIED`** | Application Submitted & Received | Your application materials and screening questionnaire have been successfully logged and queued for review. | A recruiter will evaluate your profile against job requirements. |
| **`SCREENING`** | Under Active Qualification Review | The recruiting and talent team is reviewing your resume, experience, and submission answers against role prerequisites. | Screening feedback will determine if you advance to interview loops. |
| **`SHORTLISTED`** | Shortlisted for Next Steps | Congratulations! Your profile has passed initial screening requirements and advanced to the interview scheduling pool. | The recruitment coordinator will reach out with interview scheduling options. |
| **`INTERVIEW`** | Interview Loop in Progress | You have advanced to active interview rounds. Complete your scheduled discussions and evaluations with the panel. | Attend scheduled rounds; interviewer feedback will be compiled following all sessions. |
| **`OFFER`** | Official Employment Offer Extended | Congratulations! An official job offer package has been extended. Review the compensation breakdown, equity, and benefits. | Accept, negotiate, or decline your offer package before the response deadline. |
| **`HIRED`** | Offer Finalized & Hired | Hiring confirmation complete! You have been successfully hired for this position. Welcome to the team! | The HR onboarding team will follow up with pre-hire documentation and start dates. |
| **`REJECTED`** | Application Process Concluded | The hiring organization has concluded reviews and selected other candidates whose experience more closely matches current needs. | No further action needed. You may continue exploring other open roles. |
| **`WITHDRAWN`** | Voluntarily Withdrawn by Candidate | You have voluntarily withdrawn this application from consideration. No further recruitment actions are active. | This application is closed. You may apply for future openings at any time. |

## 3. Candidate Timeline Projection
The candidate timeline reconstructs milestones chronologically:
1. **Submission Milestone**: Exact timestamp of application creation.
2. **Status Changes**: Progression through screening, shortlisting, interviewing, offer, and terminal outcomes.
3. **Response Commitments**: Transparent log of commitments made, revisions, and fulfillment.
4. **Interview Loops**: Scheduled interview dates and round titles.
5. **Offers**: Delivery of formal offer package.

### Confidentiality Invariant
Internal evaluations (`CandidateEvaluation`), reviewer ratings (1-5), scorecard criteria, cultural/technical scores, and private notes are strictly filtered and omitted from the timeline payload.

