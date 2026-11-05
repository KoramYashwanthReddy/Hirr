# Module 55 — Official Decision Engine Integration (Module 24 Delegation)

## 1. Clean Architectural Boundary

Module 55 strictly avoids duplicating the business logic of formal hiring approvals, salary approvals, offer authoring, and application rejection. Instead, it serves as the **readiness gate** that prepares candidate files for formal submission to **Module 24 (`HiringDecisionEngine`)**.

---

## 2. Decision Readiness Guardrails

Before an official decision can be submitted from the calibration workspace, the `DecisionReadiness` rules evaluate four critical prerequisites:

```java
List<String> blockers = new ArrayList<>();

// 1. All evaluations submitted
if (completedReviewers < totalReviewers || totalReviewers == 0) {
    blockers.add("Missing evaluations: " + completedReviewers + "/" + totalReviewers + " completed");
}

// 2. All action items resolved
if (pendingActionItems > 0) {
    blockers.add("Unresolved action items: " + pendingActionItems + " open");
}

// 3. All discussion topics resolved
if (openDiscussionTopics > 0) {
    blockers.add("Unresolved discussion topics: " + openDiscussionTopics + " open");
}

// 4. Team consensus recorded
if (!consensusRecorded) {
    blockers.add("Team consensus has not been recorded");
}

boolean isReady = blockers.isEmpty();
```

If any blocker is present, the status is `NOT_READY`, the specific blocker strings are returned to the client, and the official submission trigger is strictly prevented.

---

## 3. Delegation Execution

When all readiness conditions pass, the hiring lead triggers `POST /api/v1/recruiter/calibration/{companyId}/workspaces/{workspaceId}/submit-official-decision`:

1. Calibration service maps the consensus outcome to Module 24 `HiringDecisionStatus`:
   - `STRONG_HIRE`, `HIRE`, `WEAK_HIRE` $\to$ `HiringDecisionStatus.HIRE`
   - `NO_HIRE`, `STRONG_NO_HIRE` $\to$ `HiringDecisionStatus.NO_HIRE`
   - `ADDITIONAL_INTERVIEW_NEEDED`, `SPLIT_PANEL` $\to$ `HiringDecisionStatus.HOLD`
2. Constructs `HiringDecisionRequest`:
   - Sets `applicationId`, `jobId`, mapped `decision`, combined consensus rationale + conditions, and links `calibrationWorkspaceId`.
3. Invokes:
   ```java
   HiringDecision officialDecision = hiringDecisionEngine.submitDecision(companyId, request, caller.getEmail());
   ```
4. Updates calibration workspace status to `ConsensusStatus.SUBMITTED` and logs security audit trail.
