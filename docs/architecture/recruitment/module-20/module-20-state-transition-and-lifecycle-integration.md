# Module 20 — State Transition & Lifecycle Integration

## 1. Recruitment Lifecycle Context

In HirrApp, candidate applications progress through an authoritative state machine governed by `ApplicationLifecycleEngine`:
```
APPLIED -> SCREENING -> SHORTLISTED -> INTERVIEW -> OFFER -> HIRED
   \           \             \             \          \
    +-----------+-------------+-------------+----------+----> REJECTED / WITHDRAWN
```

---

## 2. Interview Planning Integration Mechanics

### 2.1 Precondition Gatekeeping
Before an interview instance can be planned for an application:
1. **Tenant Integrity Check**: `application.companyId` must match the caller's authorized company.
2. **Terminal State Rejection**: Applications in `HIRED`, `REJECTED`, or `WITHDRAWN` states cannot be scheduled for interviews. Any attempt raises `ApplicationNotInInterviewStageException`.
3. **Unscreened Gatekeeping**: Applications in `APPLIED` status cannot have interviews planned directly without passing screening or shortlisting stages.

### 2.2 Automatic Transition Execution
When an interview is planned for an application in `SCREENING` or `SHORTLISTED` state:
- The engine executes an authoritative transition to `ApplicationStatus.INTERVIEW` via `ApplicationLifecycleEngine.executeTransition(command)`.
- If the application is already in `ApplicationStatus.INTERVIEW` (e.g. scheduling round 2 or 3 of a loop), it remains in `INTERVIEW`.
- Audit logs record:
  - Transition actor (`RECRUITER`)
  - Target status: `INTERVIEW`
  - Trigger reason: `"Automatic transition triggered by interview round planning"`
  - Metadata notes referencing `planRoundId`.

---

## 3. Plan Lifecycle Integration

Interview Plans possess their own independent lifecycle state machine:
```
  [DRAFT] --------(activate: requires >= 1 round)--------> [ACTIVE]
     |                                                        |
     +------------------------(archive)-----------------------+
                                 |
                                 v
                            [ARCHIVED]
```

### 3.1 State Invariants
- **`DRAFT`**:
  - Rounds can be added, updated, deleted, and reordered freely.
  - Plan cannot be used to instantiate candidate interviews until activated.
- **`ACTIVE`**:
  - Requires at least 1 configured round before activation can succeed.
  - Can be selected by recruiters to plan interview loops for candidates.
  - Rounds can still be reordered or added to support evolving hiring criteria.
- **`ARCHIVED`**:
  - Completely locked against modifications (`addRound`, `deleteRound` throw `BadRequestException`).
  - Preserved for historical audits and analytics.

