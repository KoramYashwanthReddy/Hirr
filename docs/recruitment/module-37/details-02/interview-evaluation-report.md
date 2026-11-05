# Module 37: Interview Planning, Scheduling & Evaluation Integration Report

## 1. Interview Workflow Stages

The interview management ecosystem connects multi-round interview planning, conflict-free scheduling, calendar synchronization, and structured scorecards.

```
[ Interview Planning ] ──> `POST /api/v1/recruitment/interviews/plans`
           │
           ▼
[ Conflict Check & Slot Discovery ] ──> `POST /api/v1/recruitment/interviews/scheduling/conflicts/check`
           │
           ▼
[ Interview Scheduled ] ──> Status: `SCHEDULED`
           │
           ├── Calendar sync webhook dispatched (`/api/calendar/webhooks/{provider}`)
           └── Application transitions to `INTERVIEW`
           │
           ▼
[ Scorecard Evaluation ] ──> `POST /api/v1/interviews/{id}/evaluations/submit`
           │
           ├── Draft saving (`/draft`)
           ├── Structured ratings (1-5 scale) + qualitative feedback
           └── Completeness gate (all assigned interviewers must submit)
           │
           ▼
[ Interview Completed ] ──> Status: `COMPLETED`
```

---

## 2. Integration Contract & Security Guarantees

1. **Conflict Detection & Calendar Webhooks:**
   - Double-booking prevention validates existing interviewer events across internal HirrApp schedules and external linked Google/Microsoft calendars.
   - External calendar updates via webhooks maintain bidirectional event status synchronization.

2. **Interviewer Evaluation Isolation:**
   - Interviewers can only evaluate interviews to which they are explicitly assigned (`uk_interview_eval_interview_interviewer`).
   - Draft evaluations remain private until formal submission (`EvaluationStatus.SUBMITTED`).
   - Submitted scorecards are immutable unless explicitly reopened by an authorized Recruiter or Hiring Manager.

3. **Candidate Boundary Protection:**
   - Candidates can view interview time, link, and interviewer titles, but cannot inspect interviewer evaluation scorecards or internal feedback notes.

