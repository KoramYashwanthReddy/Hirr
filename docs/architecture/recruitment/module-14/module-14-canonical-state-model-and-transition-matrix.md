# Module 14 — Canonical State Model & Transition Matrix

## 1. Canonical State Model

The HirrApp recruitment lifecycle is strictly restricted to **eight canonical states**. No arbitrary, custom, or bypass states are permitted in the recruitment domain.

```mermaid
stateDiagram-v2
    [*] --> APPLIED : Candidate Applies

    APPLIED --> SCREENING : Recruiter Screening
    APPLIED --> SHORTLISTED : Fast-Track Shortlist
    APPLIED --> REJECTED : Screen Out (Reason Req)
    APPLIED --> WITHDRAWN : Candidate Withdraws

    SCREENING --> APPLIED : Re-evaluation Rollback
    SCREENING --> SHORTLISTED : Pass Screening
    SCREENING --> INTERVIEW : Fast-Track Interview
    SCREENING --> REJECTED : Rejection (Reason Req)
    SCREENING --> WITHDRAWN : Candidate Withdraws

    SHORTLISTED --> SCREENING : Rollback
    SHORTLISTED --> INTERVIEW : Schedule Round
    SHORTLISTED --> OFFER : Executive Fast-Track
    SHORTLISTED --> REJECTED : Rejection (Reason Req)
    SHORTLISTED --> WITHDRAWN : Candidate Withdraws

    INTERVIEW --> SCREENING : Rollback to Pool
    INTERVIEW --> SHORTLISTED : Additional Review
    INTERVIEW --> OFFER : Interview Cleared
    INTERVIEW --> REJECTED : Interview Failed (Reason Req)
    INTERVIEW --> WITHDRAWN : Candidate Withdraws

    OFFER --> INTERVIEW : Renegotiation / Tech Re-eval
    OFFER --> SHORTLISTED : Offer Declined / Pool
    OFFER --> HIRED : Offer Accepted & Verified
    OFFER --> REJECTED : Offer Rescinded (Admin Only)
    OFFER --> WITHDRAWN : Candidate Declines & Withdraws

    HIRED --> [*] : TERMINAL IMMUTABLE
    REJECTED --> [*] : TERMINAL IMMUTABLE
    WITHDRAWN --> [*] : TERMINAL IMMUTABLE
```

---

## 2. State Classification & Semantics

| State | Category | Description | Terminal? | Can Reopen? |
| :--- | :--- | :--- | :--- | :--- |
| `APPLIED` | Active | Initial application landed in repository, eligibility verified, duplicate checks passed. | No | N/A |
| `SCREENING` | Active | Under review by recruiter or recruiting coordinator for minimum qualifications. | No | N/A |
| `SHORTLISTED` | Active | Passed preliminary screening; qualified for hiring team interview loops. | No | N/A |
| `INTERVIEW` | Active | One or more interview rounds (technical, behavioral, executive) actively scheduled or in evaluation. | No | N/A |
| `OFFER` | Active | Formal employment offer extended to candidate; awaiting signature or negotiation. | No | N/A |
| `HIRED` | Terminal | Offer accepted, background checks verified, employment confirmed. Closed loop. | **YES** | **NO** |
| `REJECTED` | Terminal | Application declined at screening, interview, or offer rescission. Cooldown active. | **YES** | **NO** |
| `WITHDRAWN` | Terminal | Candidate voluntarily withdrew from consideration. Active requisition released. | **YES** | **NO** |

---

## 3. Authoritative Transition Matrix

The table below specifies the permitted transitions from each source state to target states, along with authorized roles and preconditions:

| Source State | Target State | Authorized Roles | Business Precondition |
| :--- | :--- | :--- | :--- |
| `APPLIED` | `SCREENING` | Recruiter, Hiring Manager, Company Admin, Owner, Admin | Candidate account active; requisition open. |
| `APPLIED` | `SHORTLISTED` | Recruiter, Hiring Manager, Company Admin, Owner, Admin | Direct match on criteria. |
| `APPLIED` | `REJECTED` | Recruiter, Hiring Manager, Company Admin, Owner, Admin | **Mandatory rejection reason (min 3 chars).** |
| `APPLIED` | `WITHDRAWN` | **Candidate Only** | Owned application (`user_id == candidate.id`). |
| `SCREENING` | `APPLIED` | Recruiter, Hiring Manager, Company Admin, Owner, Admin | Re-evaluation rollback. |
| `SCREENING` | `SHORTLISTED` | Recruiter, Hiring Manager, Company Admin, Owner, Admin | Meets baseline rubric criteria. |
| `SCREENING` | `INTERVIEW` | Recruiter, Hiring Manager, Company Admin, Owner, Admin | Expedited scheduling. |
| `SCREENING` | `REJECTED` | Recruiter, Hiring Manager, Company Admin, Owner, Admin | Mandatory rejection reason. |
| `SCREENING` | `WITHDRAWN` | **Candidate Only** | Owned application. |
| `SHORTLISTED` | `SCREENING` | Recruiter, Hiring Manager, Company Admin, Owner, Admin | Rollback for additional resume review. |
| `SHORTLISTED` | `INTERVIEW` | Recruiter, Hiring Manager, Company Admin, Owner, Admin | Assign to interview pipeline. |
| `SHORTLISTED` | `OFFER` | Company Admin, Owner, Admin | Executive hiring bypass. |
| `SHORTLISTED` | `REJECTED` | Recruiter, Hiring Manager, Company Admin, Owner, Admin | Mandatory rejection reason. |
| `SHORTLISTED` | `WITHDRAWN` | **Candidate Only** | Owned application. |
| `INTERVIEW` | `SCREENING` | Recruiter, Hiring Manager, Company Admin, Owner, Admin | Rollback. |
| `INTERVIEW` | `SHORTLISTED` | Recruiter, Hiring Manager, Company Admin, Owner, Admin | Return to talent pool / additional review. |
| `INTERVIEW` | `OFFER` | Hiring Manager, Company Admin, Owner, Admin | Passed interview loops. |
| `INTERVIEW` | `REJECTED` | Recruiter, Hiring Manager, Company Admin, Owner, Admin | Mandatory rejection reason. |
| `INTERVIEW` | `WITHDRAWN` | **Candidate Only** | Owned application. |
| `OFFER` | `INTERVIEW` | Hiring Manager, Company Admin, Owner, Admin | Offer renegotiation / scope re-evaluation. |
| `OFFER` | `SHORTLISTED` | Recruiter, Hiring Manager, Company Admin, Owner, Admin | Candidate declined offer; return to pool. |
| `OFFER` | `HIRED` | **Company Admin, Owner, Admin ONLY** | Signed offer letter; job opening confirmed. |
| `OFFER` | `REJECTED` | **Company Admin, Owner, Admin ONLY** | Offer rescinded with executive justification. |
| `OFFER` | `WITHDRAWN` | **Candidate Only** | Candidate declines and withdraws application. |
| `HIRED` | *(None)* | **NONE** | **Terminal State. All transitions rejected.** |
| `REJECTED` | *(None)* | **NONE** | **Terminal State. All transitions rejected.** |
| `WITHDRAWN` | *(None)* | **NONE** | **Terminal State. All transitions rejected.** |

---

## 4. Forbidden Matrix Skips & Violations

The following transitions are strictly prohibited and blocked by the lifecycle engine:
* `APPLIED -> HIRED` (Direct hire skip without screening/interview)
* `APPLIED -> OFFER` (Direct offer skip)
* `SCREENING -> HIRED` (Bypassing interview & offer stages)
* `HIRED -> REJECTED` (Rescinding a hired employee via application status is forbidden; employee lifecycle belongs to HR/Module 31)
* `REJECTED -> APPLIED` (In-place reopening is forbidden; requires new application subject to REC-001)
* `WITHDRAWN -> APPLIED` (In-place reactivation is forbidden; requires new application)

