# Offer Negotiation and Acceptance Analytics

## 1. Offer Pipeline Metrics

Module 35 integrates offer analytics from Modules 25 & 26:

```
Offers Generated ──► Offers Approved ──► Offers Delivered (Extended)
                                                │
                 ┌──────────────────────────────┼──────────────────────────────┐
                 ▼                              ▼                              ▼
          Offers Accepted                Offers Rejected                Offers Expired
```

## 2. Accurate Acceptance Rate Formulation

To prevent distortions during active recruiting periods, the denominator includes only closed/decided offers:

$$\text{Acceptance Rate} = \frac{\text{Offers Accepted}}{\text{Offers Accepted} + \text{Offers Rejected} + \text{Offers Expired}} \times 100$$

Offers currently under negotiation (`NEGOTIATION_IN_PROGRESS`) or pending candidate response (`EXTENDED`) remain in `offersPending` and are not classified as rejected.

## 3. Compensation Governance and Masking

In compliance with Module 33 privacy and access control standards:
- Base salaries and compensation percentiles (mean and median annual salaries) are **strictly masked** for general recruiters.
- Only users with `COMPANY_OWNER`, `COMPANY_ADMIN`, or platform `SUPER_ADMIN` credentials receive non-null salary values.
- When masked, `compensationMetricsVisible = false` and `averageAnnualSalary = null`.

