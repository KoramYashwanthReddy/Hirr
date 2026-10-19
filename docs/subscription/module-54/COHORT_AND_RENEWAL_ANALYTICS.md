# Module 54: Cohort Retention and Renewal Analytics Engine

---

### 1. Monthly Acquisition Cohort Retention Framework

#### 1.1 Cohort Identification Rules
- **Cohort Key**: Formatted as `YYYY-MM` based on the subscription's initial paid activation timestamp (`currentPeriodStart` or `createdAt`).
- **Baseline (Month 0)**:
  - Reflects 100.0% retention by mathematical definition, measuring the exact initial count of subscribers acquiring paid subscriptions during that calendar month.
  - Initial cohort size and initial normalized MRR are permanently recorded for both customer count and revenue retention tracking.

#### 1.2 Longitudinal Retention Intervals (Month 1 to Month 6+)
- For each subsequent month offset $M_k$ (where $k \in \{1, 2, 3, 4, 5, 6\}$):
  - Determine if the target calendar month $\text{TargetMonth} = \text{CohortMonth} + k$ is in the past, current, or future.
  - **If $\text{TargetMonth} > \text{CurrentMonth}$**:
    - The retention rate is set to `null` and displayed in the UI as non-observable (`–`). Under no circumstances is an unobserved future month presented as 0.0% retention.
  - **If $\text{TargetMonth} \le \text{CurrentMonth}$**:
    - Count the number of cohort subscriptions that remained continuously active through that target month (i.e. not canceled or expired prior to that month).
    - Retention percentage is calculated:
      $$\text{Cohort Retention Rate}(M_k) = \frac{\text{Retained Subscriptions}(M_k)}{\text{Initial Cohort Size}} \times 100$$
    - Retained recurring revenue is similarly tracked using Module 53 monthly normalized revenue:
      $$\text{Revenue Retention Rate}(M_k) = \frac{\text{Retained MRR}(M_k)}{\text{Initial Cohort MRR}} \times 100$$

#### 1.3 Cohort Matrix Structure

```
+------------+-------------+---------+---------+---------+---------+---------+---------+
| Cohort     | Initial Size| Month 0 | Month 1 | Month 2 | Month 3 | Month 4 | Month 5 |
+------------+-------------+---------+---------+---------+---------+---------+---------+
| 2026-05    |     140     | 100.0%  |  88.5%  |  82.1%  |  78.4%  |  75.0%  |  72.1%  |
| 2026-06    |     165     | 100.0%  |  90.2%  |  84.8%  |  80.0%  |  76.5%  |    –    |
| 2026-07    |     180     | 100.0%  |  89.4%  |  85.0%  |  81.2%  |    –    |    –    |
| 2026-08    |     210     | 100.0%  |  91.0%  |  86.5%  |    –    |    –    |    –    |
| 2026-09    |     240     | 100.0%  |  92.5%  |    –    |    –    |    –    |    –    |
| 2026-10    |     260     | 100.0%  |    –    |    –    |    –    |    –    |    –    |
+------------+-------------+---------+---------+---------+---------+---------+---------+
```

---

### 2. Renewal Performance Engine

#### 2.1 Renewal Transaction Classification
Authoritative payment transactions (`PaymentTransactionEntity`) with transaction types `RECURRING` or `RENEWAL` are classified according to finalized outcome:

1. **Successful Renewals**:
   - `PaymentStatus.COMPLETED` or `PaymentStatus.SUCCESS`.
   - Authoritative funds capture confirmed by gateway webhook or reconciliation.
2. **Failed Renewals**:
   - `PaymentStatus.FAILED` or `PaymentStatus.REJECTED`.
   - Card declined, insufficient funds, expired authorization.
3. **Pending / Unresolved Renewals**:
   - `PaymentStatus.PENDING`, `PaymentStatus.PROCESSING`, or `PaymentStatus.INITIATED`.
   - Gateway webhook awaiting settlement or timeout under investigation.
   - **Critical Rule**: Pending renewals are kept strictly segregated in the denominator and are never presumed to be failed or successful.
4. **Recoveries After Failure**:
   - An initially failed renewal transaction that was successfully recovered via automated dunning or card update retry.

#### 2.2 Renewal Formulas
- **Total Renewals Due ($R_{\text{due}}$)**:
  $$R_{\text{due}} = R_{\text{success}} + R_{\text{failed}} + R_{\text{pending}}$$
- **Finalized Renewals ($R_{\text{finalized}}$)**:
  $$R_{\text{finalized}} = R_{\text{success}} + R_{\text{failed}}$$
- **Renewal Success Rate**:
  $$\text{Renewal Success Rate} = \frac{R_{\text{success}}}{R_{\text{finalized}}} \times 100$$
  *(When $R_{\text{finalized}} = 0$, defaults to 100.00%)*
- **Renewal Failure Rate**:
  $$\text{Renewal Failure Rate} = \frac{R_{\text{failed}}}{R_{\text{finalized}}} \times 100$$
- **Recovery Rate**:
  $$\text{Recovery Rate} = \frac{R_{\text{recovered}}}{R_{\text{failed}}} \times 100$$
