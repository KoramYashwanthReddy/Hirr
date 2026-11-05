# Module 23: Evaluation Submission, Completeness Tracking & Reopening

## 1. Executive Summary

In collaborative panel interviews, an interview is not an isolated encounter with a single reviewer; multiple panel members evaluate different competencies (e.g. lead interviewer, system design specialist, coding assessor, bar raiser). 

Module 23 introduces an automated evaluation completeness engine that:
1. Tracks assigned panelists vs. submitted scorecards for each interview.
2. Derives aggregate interview completeness (`NOT_EVALUATED`, `PARTIALLY_EVALUATED`, `FULLY_EVALUATED`).
3. Automatically transitions the parent `Interview` to `COMPLETED` when all assigned panel members have submitted their evaluations.
4. Provides an audited, controlled reopening workflow for recruiters or company admins to authorize revisions without breaking audit provenance.

---

## 2. Evaluation Completeness Lifecycle & Logic

### 2.1 States: `EvaluationCompletenessStatus`
- **`NOT_EVALUATED`**: Zero submitted evaluations.
- **`PARTIALLY_EVALUATED`**: $0 < \text{submittedCount} < \text{assignedCount}$. Some panel evaluations are still pending.
- **`FULLY_EVALUATED`**: $\text{submittedCount} \ge \text{assignedCount}$. All required assigned evaluations have been submitted and locked.

### 2.2 Aggregation Logic:
```java
List<InterviewAssignment> activePanel = assignments.stream()
        .filter(a -> a.getStatus() == AssignmentStatus.ASSIGNED)
        .collect(Collectors.toList());

int assignedCount = activePanel.size();
if (assignedCount == 0 && interview.getInterviewer() != null) {
    assignedCount = 1;
}

int submittedCount = submittedInterviewerIds.size();
boolean isComplete = (submittedCount >= assignedCount && assignedCount > 0);
```

- When `isComplete == true`, the engine automatically updates the interview entity:
  ```java
  interview.setStatus(InterviewStatus.COMPLETED);
  interviewRepository.save(interview);
  ```

---

## 3. Draft Auto-Save & Resumption

- Interviewers can save partial feedback at any time via `POST /api/v1/interviews/{id}/evaluations/draft`.
- Incomplete ratings, draft criteria notes, and interim recommendations are serialized into `interview_evaluation_drafts`.
- Drafts remain private exclusively to the author.
- When the final evaluation is submitted, the draft record is automatically deleted in the same transaction.

---

## 4. Controlled Reopening & Audited Revision Workflow

Once submitted, an evaluation is locked (`is_locked = TRUE`) to prevent silent alteration of hiring feedback.

### Reopening Governance:
1. **Initiator Authorization**: Evaluators **cannot** reopen their own evaluations. Reopening requires privileged roles: `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`, or `ROLE_SUPER_ADMIN`.
2. **Mandatory Justification**: The requester must supply a non-blank audit reason explaining why a revision is necessary (e.g., "Candidate provided post-interview code clarification").
3. **Historical Snapshot**: Prior to unlocking, the current evaluation state is archived into `interview_evaluation_history` along with the supervisor user ID and timestamp.
4. **State Transition**: Evaluation status transitions to `REOPENED` with `is_locked = FALSE`.
5. **Audited Resubmission**: When resubmitted, `version` is incremented and the evaluation is re-locked.

