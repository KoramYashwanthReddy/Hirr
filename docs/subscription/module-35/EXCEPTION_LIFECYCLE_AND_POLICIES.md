# Module 35: Subscription Exception Lifecycle State Machine & Approval Policies

## 1. Lifecycle State Machine

The subscription exception engine enforces a rigid 11-state deterministic state machine. No transition is permitted unless explicitly validated by `SubscriptionExceptionStatus.canTransitionTo()`.

```
                    +--------------------+
                    |       DRAFT        |<-------------+ (Changes Requested)
                    +---------+----------+              |
                              |                         |
                              | submit()                |
                              v                         |
                    +--------------------+              |
             +----->|   PENDING_REVIEW   |--------------+
             |      +---------+----------+
             |                |
             |                | review(FORWARD)
             |                v
             |      +--------------------+
             |      |  PENDING_APPROVAL  |--------------+
             |      +----+----------+----+              |
             |           |          |                   |
             |           |          | approve()         |
             |           |          v                   |
             |           |  +---------------+           |
             |           |  |   APPROVED    |           |
             |           |  +-------+-------+           |
             |           |          |                   |
             |           |          +-------+           |
             |           |                  |           |
             |           v (Future start)   v (Now)     |
             |   +---------------+  +---------------+   |
             |   |   SCHEDULED   |  |    ACTIVE     |   |
             |   +-------+-------+  +---+-------+---+   |
             |           | activate()   |       |       |
             |           +------------->|       |       |
             |                          |       |       |
             |         expire()         v       v       | reject()
             |     +---------------+ +-----+ +-----+    v
             |     |    EXPIRED    | |REVOK| |FAIL | +----------+
             |     +---------------+ +-----+ +-----+ | REJECTED |
             |                                  |    +----------+
             |                                  | retry()
             +----------------------------------+
```

### 1.1 State Definitions

| State | Description | Permitted Modifications | Grants Effective Access? |
|---|---|---|---|
| `DRAFT` | Initial composition by authorized requester | Full field edits | No |
| `PENDING_REVIEW` | Under technical or commercial review | Reviewer comments | No |
| `PENDING_APPROVAL` | Formally queued for authorized approver | Approval / rejection decisions | No |
| `APPROVED` | Legally authorized; queued for scheduling or activation | None | No |
| `SCHEDULED` | Future-dated effective window; pending start time | Cancellation | No |
| `ACTIVE` | Currently effective and enforced by evaluation engine | Revocation | **Yes** |
| `REJECTED` | Formally denied by approver with recorded justification | Terminal | No |
| `EXPIRED` | Effective end date passed; retired by scheduler | Terminal | No |
| `REVOKED` | Manually cancelled or prematurely terminated with reason | Terminal | No |
| `CANCELLED` | Cancelled by requester before approval | Terminal | No |
| `FAILED` | Application error encountered during activation | Retryable by Super Admin | No |

---

## 2. Separation of Duties Policy

To comply with SOX, SOC 2 Type II, and enterprise billing governance:
1. **Requester Self-Approval Prohibited**:
   ```java
   if (actor.getId() != null && actor.getId().equals(exception.getRequesterUserId())) {
       throw new ExceptionSeparationOfDutiesViolationException(
           "Separation of duties violation: Requester (" + actor.getEmail() + ") cannot approve their own exception request."
       );
   }
   ```
2. **Permission Boundary**:
   - Creating/Editing drafts requires `EXCEPTION_MANAGE` or `SUPER_ADMIN`.
   - Approving/Rejecting requires `EXCEPTION_APPROVE` or `SUPER_ADMIN`.
   - Viewing requires `EXCEPTION_VIEW`, `EXCEPTION_MANAGE`, or `EXCEPTION_APPROVE`.
3. **Risk Tiering & Dual Approvals**:
   - `LOW` / `MEDIUM`: Single independent reviewer approval required.
   - `HIGH` / `CRITICAL`: Super Admin or Delegated Billing Officer approval mandatory.
