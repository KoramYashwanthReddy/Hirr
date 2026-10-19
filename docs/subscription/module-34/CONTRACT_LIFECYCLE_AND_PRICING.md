# Module 34: Enterprise Contract Lifecycle, State Machine & Pricing Engine

## 1. Contract State Machine

The contract state machine guarantees that contract status transitions follow audited business paths.

```
       ┌───────────┐
       │   DRAFT   │
       └─────┬─────┘
             │ submit()
             ▼
       ┌──────────────────┐
       │ PENDING_APPROVAL │◄──────────────┐
       └─────┬────────────┘               │
             ├──────────────┐             │
    approve()│              │ reject()    │ request_changes()
             ▼              ▼             │
   ┌──────────────────┐ ┌──────────┐ ┌────┴─────────────┐
   │ APPROVED/ACTIVE  │ │ REJECTED │ │  PENDING_REVIEW  │
   └─────────┬────────┘ └──────────┘ └──────────────────┘
             │
     ┌───────┴───────────────┐
     │                       │
     ▼                       ▼
┌───────────┐         ┌────────────┐
│ SUSPENDED │         │ TERMINATED │
└─────┬─────┘         └────────────┘
      │ resume()
      ▼
┌───────────┐
│  ACTIVE   │
└───────────┘
```

### Valid Transition Matrix
| Current State | Permitted Target States | Trigger Action | Required Permission |
| :--- | :--- | :--- | :--- |
| `DRAFT` | `PENDING_REVIEW`, `PENDING_APPROVAL`, `CANCELLED` | `submitDraft` | `CONTRACT_MANAGE` |
| `PENDING_REVIEW` | `PENDING_APPROVAL`, `REJECTED`, `DRAFT` | `reviewContract` | `CONTRACT_MANAGE` |
| `PENDING_APPROVAL` | `APPROVED`, `SCHEDULED`, `ACTIVE`, `REJECTED` | `approveContract` | `CONTRACT_APPROVE` (Separation of duties enforced) |
| `SCHEDULED` | `ACTIVE`, `SUSPENDED`, `CANCELLED` | Scheduled runner / `activateContract` | `CONTRACT_MANAGE` / System Scheduler |
| `ACTIVE` | `SUSPENDED`, `EXPIRED`, `TERMINATED`, `TERMINATION_PENDING` | `suspendContract` / `terminateContract` | `CONTRACT_MANAGE` |
| `SUSPENDED` | `ACTIVE`, `TERMINATED` | `resumeContract` | `CONTRACT_MANAGE` |
| `EXPIRED` | `TERMINATED`, `ACTIVE` (via renewal amendment) | Renewal or Closeout | System Scheduler / Admin |
| `TERMINATED` | *Terminal State* | Irreversible | N/A |
| `REJECTED` | `DRAFT` (revision required) | Resubmit | `CONTRACT_MANAGE` |
| `CANCELLED` | *Terminal State* | Cancellation | N/A |

---

## 2. Separation of Duties Policy
To satisfy enterprise governance standards:
- The actor who created the enterprise contract draft (`createdByUserId`) is forbidden from approving the contract.
- Attempted self-approval throws `ContractSeparationOfDutiesViolationException`.
- A distinct user holding `Role.SUPER_ADMIN` or explicit `CONTRACT_APPROVE` permission must review and approve commercial terms.

---

## 3. Effective-Dated Resolution & Background Automation
- **Scheduled Activation:** Contracts approved with `effectiveStartDate > now` transition to `SCHEDULED`. The automated hourly background runner (`EnterpriseContractSchedulerService`) queries `findScheduledReadyToActivate` and activates them when their start date arrives.
- **Expiration Processing:** When an active contract reaches `effectiveEndDate < now`, it transitions to `EXPIRED`. Subscriptions referencing the expired contract automatically fall back to standard published catalog prices or negotiated renewal terms.
