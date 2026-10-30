# Module 25: Salary Range & Compensation Exceptions

## 1. Salary Range Policies & Job Posting Bands

HirrApp establishes compensation governance anchored on the approved pay ranges configured on each `JobPosting`:
- `JobPosting.salaryMin`: Lower threshold of the budgeted base salary.
- `JobPosting.salaryMax`: Upper threshold of the budgeted base salary.
- `JobPosting.currency`: ISO currency code standard (e.g. `USD`, `EUR`, `GBP`, `INR`).
- `JobPosting.payPeriod`: Pay cadence (`ANNUAL`, `MONTHLY`, `HOURLY`).

### Band Invariants:
1. When `salaryMin` and `salaryMax` are present on the job posting, proposed `JobOffer.baseSalary` is compared directly against this interval.
2. If `baseSalary` falls strictly within `[salaryMin, salaryMax]`, no compensation exception is required (`requiresCompensationException = false`).
3. If `baseSalary > salaryMax`, the offer is flagged as exceeding the band (`requiresCompensationException = true`).
4. If `baseSalary < salaryMin`, the offer is flagged as below the minimum band (`requiresCompensationException = true`).
5. If the proposed currency differs from the job posting's configured currency, a multi-currency warning/exception is registered.

---

## 2. Compensation Exception Workflow

When a candidate's market expectations, competing offers, or unique seniority require compensation outside the job's defined band:

```mermaid
sequenceDiagram
    autonumber
    actor Recruiter
    participant CompEngine as CompensationRulesEngine
    participant OfferService as JobOfferService
    actor ExecApprover as Approver (Admin/Owner)

    Recruiter->>CompEngine: validateCompensation(jobId, salary=220k, max=180k)
    CompEngine-->>Recruiter: Result(valid=false, requiresException=true, violation="Salary exceeds max")
    
    alt Missing Justification
        Recruiter->>OfferService: submitOffer(salary=220k, reason=null)
        OfferService-->>Recruiter: 400 Bad Request ("Compensation exception reason is required")
    else Documented Justification
        Recruiter->>OfferService: submitOffer(salary=220k, reason="Competing offer from Tier 1 firm; exceptional score")
        OfferService-->>OfferService: status = PENDING_APPROVAL, requiresApproval = true
        OfferService-->>Recruiter: 200 OK (JobOfferDto)
        
        ExecApprover->>OfferService: approveOffer(offerId, notes="Approved by VP of Engineering & CFO")
        OfferService-->>ExecApprover: 200 OK (status = APPROVED, isCompensationExceptionApproved = true)
    end
```

### 2.1 Governance Rules:
- **Mandatory Justification**: A non-empty, detailed `compensationExceptionReason` must accompany any out-of-band submission.
- **Mandatory Approval Requirement**: An out-of-band offer cannot be auto-approved, regardless of organizational default settings.
- **Authorized Sign-off**: Only users with `COMPANY_ADMIN` or `COMPANY_OWNER` (or platform `ADMIN` / `SUPER_ADMIN`) may approve an offer bearing a compensation exception.
- **Audit Logging**: Exception submissions and approvals record discrete audit log entries in `job_offer_actions` with full before/after diffs and approver identity.

