# Interview Evaluation and Scorecard Analytics

## 1. Interview Operations Metrics

Interview scheduling, attendance, and evaluation metrics track hiring team engagement:

- **Interviews Scheduled**: Total interview sessions created.
- **Interviews Completed**: Sessions successfully held.
- **Interviews Cancelled**: Sessions cancelled prior to commencement.
- **Interviews Rescheduled**: Sessions rescheduled due to conflict or candidate request.
- **Interviews No-Show**: Candidate or interviewer missed sessions.

## 2. Rates and Round Breakdown

- **Completion Rate**: $\frac{\text{Completed}}{\text{Total Sessions}} \times 100$
- **Cancellation Rate**: $\frac{\text{Cancelled}}{\text{Total Sessions}} \times 100$
- **Round Breakdown**: Aggregation by interview round (`ROUND_1`, `TECHNICAL`, `SYSTEM_DESIGN`, `HR`, `BEHAVIORAL`).

## 3. Scorecard and Evaluation Velocity

- **Evaluations Submitted**: Count of completed evaluations from `interview_evaluations`.
- **Average Evaluation Score**: Mean arithmetic score across submitted ratings (scale 1.0 to 5.0).
- **Scorecard Turnaround Hours**: Mean hours elapsed between `interview.scheduledAt` and `interview_evaluations.submittedAt`. Fast turnaround ($< 24$ hours) correlates with high candidate conversion and positive candidate experience.

