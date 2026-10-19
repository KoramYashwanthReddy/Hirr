# Module 54: Metric Definitions and Retention Calculation Rules

---

### 1. Subscription Lifecycle Eligibility Classifications

The engine categorizes subscriptions based on their authoritative lifecycle state:

| Status | Retained / Contributing? | Churned? | Rationale |
| :--- | :---: | :---: | :--- |
| `ACTIVE` | **YES** | NO | Subscription is active and in good standing. |
| `CANCEL_SCHEDULED` | **YES** | NO | Customer requested cancellation at end of cycle, but service and billing entitlement remain active until period end. |
| `IN_GRACE_PERIOD` | **YES** | NO | Payment failed but grace period is active; customer retains entitlement during automated recovery. |
| `TRIALING` | NO (Evaluated for Trial Conversion) | NO | Non-paid trial period; evaluated separately in trial conversion analytics. |
| `CANCELED` | NO | **YES** | Subscription has reached effective termination date. |
| `EXPIRED` | NO | **YES** | Subscription has lapsed past grace period without payment or renewal. |

---

### 2. Metric Formulas & Calculation Policies

#### 2.1 Customer Churn & Retention Rates

- **Customer Starting Baseline ($C_{\text{start}}$)**:
  - Total distinct billing accounts with at least one qualifying subscription active at the start of the period or during period assessment.
- **Lost Customers ($C_{\text{lost}}$)**:
  - Distinct billing accounts whose qualifying subscriptions are *all* in `CANCELED` or `EXPIRED` state, with zero active, cancel-scheduled, or grace-period subscriptions remaining.
- **Retained Customers ($C_{\text{retained}}$)**:
  $$C_{\text{retained}} = C_{\text{start}} - C_{\text{lost}}$$
- **Customer Churn Rate**:
  $$\text{Customer Churn Rate} = \frac{C_{\text{lost}}}{C_{\text{start}}} \times 100$$
  *(Returns `0.00%` when $C_{\text{start}} = 0$)*
- **Customer Retention Rate**:
  $$\text{Customer Retention Rate} = \frac{C_{\text{retained}}}{C_{\text{start}}} \times 100$$
  *(Returns `100.00%` when $C_{\text{start}} = 0$)*

#### 2.2 Subscription Churn & Retention Rates

- **Subscription Starting Baseline ($S_{\text{start}}$)**:
  - Total qualifying subscriptions existing in the period:
    $$S_{\text{start}} = S_{\text{retained}} + S_{\text{churned}}$$
- **Churned Subscriptions ($S_{\text{churned}}$)**:
  - Subscriptions with lifecycle status `CANCELED` or `EXPIRED`.
- **Retained Subscriptions ($S_{\text{retained}}$)**:
  - Subscriptions with lifecycle status `ACTIVE`, `CANCEL_SCHEDULED`, or `IN_GRACE_PERIOD`.
- **Subscription Churn Rate**:
  $$\text{Subscription Churn Rate} = \frac{S_{\text{churned}}}{S_{\text{start}}} \times 100$$
- **Subscription Retention Rate**:
  $$\text{Subscription Retention Rate} = \frac{S_{\text{retained}}}{S_{\text{start}}} \times 100$$

#### 2.3 Gross Revenue Churn & Net Revenue Retention (NRR)

- **Starting Base MRR ($MRR_{\text{start}}$)**:
  - Sum of normalized monthly recurring revenue across all starting subscriptions, calculated via Module 53 normalization rules:
    $$MRR_{\text{start}} = \sum \text{normalizeToMonthly}(price, interval)$$
- **Churned MRR ($MRR_{\text{churned}}$)**:
  - Normalized monthly recurring revenue associated exclusively with subscriptions that transitioned to `CANCELED` or `EXPIRED`.
- **Gross Revenue Churn Rate**:
  $$\text{Gross Revenue Churn Rate} = \frac{MRR_{\text{churned}}}{MRR_{\text{start}}} \times 100$$
- **Net Revenue Retention (NRR)**:
  $$NRR = \frac{MRR_{\text{start}} - MRR_{\text{churned}} + MRR_{\text{expansion}}}{MRR_{\text{start}}} \times 100$$
  *(Defaulting expansion to 0.00 when not observable in period)*

#### 2.4 Trial Conversion Rate

- **Trials Started ($T_{\text{total}}$)**:
  - Subscriptions with current or prior status `TRIALING`.
- **Trials Converted ($T_{\text{converted}}$)**:
  - Subscriptions that transitioned from `TRIALING` into `ACTIVE` or paid recurring commitments.
- **Trial Conversion Rate**:
  $$\text{Trial Conversion Rate} = \frac{T_{\text{converted}}}{T_{\text{total}}} \times 100$$

#### 2.5 Customer Reactivation Rate

- **Eligible Churned Baseline ($C_{\text{churned\_base}}$)**:
  - Total billing accounts with at least one historical churned subscription.
- **Reactivated Customers ($C_{\text{reactivated}}$)**:
  - Accounts with a previously churned subscription that subsequently established a new `ACTIVE` subscription or had a canceled subscription resumed.
- **Reactivation Rate**:
  $$\text{Reactivation Rate} = \frac{C_{\text{reactivated}}}{C_{\text{churned\_base}}} \times 100$$
