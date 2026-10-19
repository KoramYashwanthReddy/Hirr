# Module 53: Metric Definitions & Monthly Normalization Specification

## 1. Metric Definitions

All metrics in HirrApp have centralized, deterministic definitions aligned with SaaS financial accounting best practices.

### 1.1 Monthly Recurring Revenue (MRR)
MRR represents the normalized monthly value of all active recurring subscription commitments at reporting cutoff.
$$\text{MRR} = \sum_{s \in \text{EligibleSub}} \text{normalizeToMonthly}(s.\text{price}, s.\text{interval})$$

### 1.2 Annual Recurring Revenue (ARR)
ARR represents the annualized run-rate of the current eligible subscription population:
$$\text{ARR} = \text{MRR} \times 12$$
*Note: ARR is distinct from trailing 12-month cash collections or GAAP/IFRS recognized revenue.*

### 1.3 Average Revenue Per Account (ARPA)
$$\text{ARPA} = \frac{\text{MRR}}{\text{Active Billing Accounts Count}}$$
If the active billing accounts count is 0, ARPA returns `0.00` without arithmetic exceptions.

### 1.4 Average Revenue Per Paying Subscription (ARPS)
$$\text{ARPS} = \frac{\text{MRR}}{\text{Active Paying Subscriptions Count}}$$

---

## 2. Deterministic Monthly Normalization Rules

The normalization engine supports all HirrApp billing intervals:

| Billing Interval | Multiplier / Normalization Formula | Example Price | Normalized Monthly MRR |
|---|---|---|---|
| `MONTHLY` | $P \times 1.0$ | ₹999.00 | **₹999.00** |
| `QUARTERLY` | $P / 3$ | ₹2,400.00 | **₹800.00** |
| `SEMI_ANNUAL` | $P / 6$ | ₹6,000.00 | **₹1,000.00** |
| `ANNUAL` | $P / 12$ | ₹12,000.00 | **₹1,000.00** |
| `BIENNIAL` | $P / 24$ | ₹24,000.00 | **₹1,000.00** |
| `WEEKLY` | $(P \times 52) / 12$ | ₹120.00 | **₹520.00** |
| `BIWEEKLY` | $(P \times 26) / 12$ | ₹240.00 | **₹520.00** |
| `DAILY` | $P \times 30$ | ₹10.00 | **₹300.00** |
| `ONE_TIME` | $0.00$ *(Excluded from recurring run-rate)* | ₹5,000.00 | **₹0.00** |

All division operations enforce `scale = 2` with `RoundingMode.HALF_UP`.

---

## 3. Subscription Lifecycle Eligibility Rules

Only subscriptions in active commercial commitment states contribute to MRR:

| Subscription Status | MRR Eligible? | Business Rationale |
|---|---|---|
| `ACTIVE` | **YES** | Current paid active contractual commitment. |
| `CANCEL_SCHEDULED` | **YES** | Remains active with full service access until period end date; still contributes to run-rate until termination. |
| `IN_GRACE_PERIOD` | **YES** | Under active retry recovery; service is maintained during the grace window. |
| `TRIALING` | **NO** | Free trial period does not contribute to paid recurring revenue run-rate. |
| `CANCELED` | **NO** | Terminated; subscription has churned. |
| `EXPIRED` | **NO** | Concluded without renewal; subscription has churned. |
| `INCOMPLETE` | **NO** | Initial payment not verified or finalized. |
| `SUSPENDED` | **NO** | Access locked; commitment not active. |
