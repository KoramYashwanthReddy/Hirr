# Module 55 — Consensus Workflow & Immutable Audit Trail

## 1. Consensus Lifecycle

The calibration workspace transitions through explicit consensus states:

```
[ PENDING_REVIEWS ]
       |  (All interview evaluations submitted)
       v
[ IN_DISCUSSION ] <-------------------+
       |                              |
       +--> [ SPLIT_DECISION ] -------+ (Discussion continues)
       |
       +--> [ DECISION_BLOCKED ] ----+ (Action items pending)
       |
       v
[ CONSENSUS_REACHED ]
       |  (Decision readiness validated: 0 open items, 0 open topics)
       v
[ READY_FOR_DECISION ]
       |  (Delegated to Module 24 Hiring Decision Engine)
       v
[ SUBMITTED ]
```

---

## 2. Consensus Outcomes

When team consensus is recorded by a authorized panel lead (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, or `HIRING_MANAGER`), one of seven standardized outcomes is selected:

1. **`STRONG_HIRE`**: Panel unanimously recommends candidate with top percentile performance.
2. **`HIRE`**: Panel aligns on recommending candidate with solid job competency.
3. **`WEAK_HIRE`**: Candidate meets minimum threshold; minor reservations discussed.
4. **`NO_HIRE`**: Candidate did not demonstrate necessary competency for the role.
5. **`STRONG_NO_HIRE`**: Major competency or red-flag concerns identified.
6. **`ADDITIONAL_INTERVIEW_NEEDED`**: Critical area inconclusive; committee requests follow-up round.
7. **`SPLIT_PANEL`**: Inconclusive divergence; escalated to executive hiring sponsor.

---

## 3. Immutable Revision History

Every time consensus is recorded or updated:
1. The active state on `hiring_calibration_workspaces` is updated.
2. A complete, immutable snapshot is persisted into `calibration_consensus_history`.
3. The snapshot captures:
   - Incremented `revision_number` ($1, 2, 3, \dots$).
   - Consensus outcome and detailed `summary_rationale`.
   - `key_strengths` and `primary_concerns`.
   - `conditions` (e.g. leveling notes, compensation guidelines).
   - Current `decision_readiness_snapshot`.
   - Identifier and name of the committing user (`recorded_by_user_id`).
   - Timestamp (`recorded_at`).

This guarantees full auditability for compliance and prevents unrecorded retroactive changes to hiring committee rationale.
