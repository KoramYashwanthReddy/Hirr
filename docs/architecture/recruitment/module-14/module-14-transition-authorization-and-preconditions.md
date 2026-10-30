# Module 14 — Transition Authorization & Preconditions

## 1. Overview

Application status transitions alter candidate lifecycles, contractual exposure, recruiter allocations, and company reporting. Module 14 enforces rigorous **multi-tier authorization** and **business precondition validation** prior to committing any state transition.

---

## 2. Role-Based Authorization Model

```mermaid
flowchart TD
    subgraph Roles["Actor Roles"]
        CAND["Candidate (Role: USER)"]
        REC["Recruiter (CompanyRole: RECRUITER)"]
        HM["Hiring Manager (CompanyRole: HIRING_MANAGER)"]
        ADMIN["Company Admin / Owner / SysAdmin"]
        INT["Interviewer (CompanyRole: INTERVIEWER)"]
    end

    subgraph Actions["Permitted Actions"]
        ACT_WITHDRAW["Withdraw Own Application"]
        ACT_PIPE["Move Pipeline (Screening / Shortlist / Interview)"]
        ACT_REJ["Reject Application (With Reason)"]
        ACT_OFFER["Extend / Modify Offer Stage"]
        ACT_HIRE["Confirm Hire"]
        ACT_BLOCKED["BLOCKED (No Direct Status Mutation)"]
    end

    CAND --> ACT_WITHDRAW
    REC --> ACT_PIPE
    REC --> ACT_REJ
    HM --> ACT_PIPE
    HM --> ACT_REJ
    HM --> ACT_OFFER
    ADMIN --> ACT_PIPE
    ADMIN --> ACT_REJ
    ADMIN --> ACT_OFFER
    ADMIN --> ACT_HIRE
    INT --> ACT_BLOCKED
```

### Detailed Role Permissions

| Role | Allowed Status Transitions | Prohibited Status Transitions | Failure HTTP Code |
| :--- | :--- | :--- | :--- |
| **CANDIDATE** | `* -> WITHDRAWN` (own application only) | Any promotion (`SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`) or rejection | **403 Forbidden** |
| **RECRUITER** | `APPLIED <-> SCREENING <-> SHORTLISTED <-> INTERVIEW`, `* -> REJECTED` | `OFFER -> HIRED`, `* -> WITHDRAWN` | **403 Forbidden** (for hire), **400 Bad Request** (for withdraw) |
| **HIRING_MANAGER** | `APPLIED <-> SCREENING <-> SHORTLISTED <-> INTERVIEW <-> OFFER`, `* -> REJECTED` | `OFFER -> HIRED`, `* -> WITHDRAWN` | **403 Forbidden** (for hire), **400 Bad Request** (for withdraw) |
| **COMPANY_ADMIN / OWNER** | All allowed transitions in the matrix, including `OFFER -> HIRED` and `OFFER -> REJECTED` | `* -> WITHDRAWN` (only candidate can withdraw) | **400 Bad Request** (for withdraw) |
| **INTERVIEWER** | **None** (must submit scorecards/evaluations via Module 23) | All status transitions | **403 Forbidden** |
| **PLATFORM ADMIN** | All allowed transitions in the matrix | `* -> WITHDRAWN` | **400 Bad Request** (for withdraw) |

---

## 3. Precondition Gates

Before applying state mutation, the `ApplicationLifecycleEngine` verifies the following six preconditions:

### 3.1 Precondition 1: Non-Terminal State Gate
* **Rule**: Current application status must not be in `(HIRED, REJECTED, WITHDRAWN)`.
* **Enforcement**: `if (currentStatus.isTerminal()) throw new InvalidApplicationStatusTransitionException(...)`.
* **Outcome on Failure**: Immediate HTTP 409 Conflict. No DB writes or audit history.

### 3.2 Precondition 2: Ownership & Tenant Boundary Gate
* **Candidate**: Must match `application.getUser().getId().equals(actor.getId())`. Mismatched candidate receives `AccessDeniedException` (HTTP 403).
* **Recruiter/Staff**: Must have active membership in the application's owning company (`applicationRecruiterAuthorization.authorizeApplication(...)`). Mismatched tenant receives `AccessDeniedException` (HTTP 403).

### 3.3 Precondition 3: Idempotency Gate
* **Rule**: If `currentStatus == targetStatus`, the transition is redundant.
* **Enforcement**: Returns existing application entity cleanly without updating timestamps, version, audit history, or outbox events.

### 3.4 Precondition 4: Structural Transition Matrix Gate
* **Rule**: `ALLOWED_TRANSITIONS.get(currentStatus).contains(targetStatus)` must be true.
* **Enforcement**: Disallowed transitions (e.g., `APPLIED -> HIRED` or `SCREENING -> OFFER`) throw `InvalidApplicationStatusTransitionException` (HTTP 400/409).

### 3.5 Precondition 5: Mandatory Rejection Reason Gate
* **Rule**: Transition to `REJECTED` strictly requires a non-blank explanation string (minimum 3 characters, recommended $\ge 10$).
* **Enforcement**: Missing or whitespace-only reason throws `BadRequestException` ("A valid rejection reason must be provided when rejecting an application").

### 3.6 Precondition 6: Optimistic Concurrency Version Gate
* **Rule**: If client provides `expectedVersion`, it must equal `application.getVersion()`.
* **Enforcement**: Version mismatch throws `OptimisticLockingFailureException` (HTTP 409 Conflict).

