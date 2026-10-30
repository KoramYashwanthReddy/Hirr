# Metric Semantics and Canonical Definitions

## 1. Canonical Terminology Standards

To eliminate ambiguity across recruitment dashboards, reports, and executives, Module 35 formalizes strict, mathematically sound definitions for recruitment metrics.

### A. Application Counts
- **Total Applications Received**: Count of distinct application records created within the reporting window.
- **Distinct Candidates**: Count of unique `user_id` values represented across applications in the period.
- **Active Applications**: Applications where `status.isActive() == true` (i.e. `status NOT IN ('HIRED', 'REJECTED', 'WITHDRAWN')`).

### B. Funnel Stage Transitions
- **Screened Count**: Applications that transitioned into `SCREENING` or `SHORTLISTED`.
- **Interviewed Count**: Applications that reached `INTERVIEW` status and had at least one interview completed.
- **Offered Count**: Applications that received a formal job offer (`offersGenerated`).
- **Hired Count**: Applications confirmed hired (`FINAL_HIRING_CONFIRMED` or `status == HIRED`).

### C. Rates and Denominator Integrity
- **Offer Acceptance Rate**:
  $$\text{Acceptance Rate} = \frac{\text{Offers Accepted}}{\text{Offers Accepted} + \text{Offers Rejected} + \text{Offers Expired}} \times 100$$
  *Invariant*: Pending offers (`EXTENDED`, `PENDING_APPROVAL`, `NEGOTIATION_IN_PROGRESS`) are strictly excluded from the denominator to prevent under-reporting current acceptance momentum.
- **Overall Hire Conversion Rate**:
  $$\text{Overall Hire Rate} = \frac{\text{Total Hires}}{\text{Total Applications Received}} \times 100$$
- **Drop-Off Rate**:
  $$\text{Drop-Off Rate} = \frac{\text{Rejections} + \text{Withdrawals}}{\text{Total Applications Received}} \times 100$$

