# SERVICE LEVEL OBJECTIVES (SLO) & ERROR BUDGET POLICY
## SRE Reliability Targets, Error Budgets, and Alerting Thresholds

**Module:** 24 — Metrics, Health & SLO Instrumentation  

---

### 1. SRE Mathematical Foundations
HirrApp calculates operational reliability using Google SRE standards:
* **Service Level Indicator (SLI):**
  $$\text{SLI (\%)} = \frac{\text{Good Events}}{\text{Total Valid Events}} \times 100$$
* **Allowable Error Fraction:**
  $$\text{Error Budget Fraction} = 1.0 - \frac{\text{Target SLO}}{100}$$
* **Burn Rate:**
  $$\text{Burn Rate} = \frac{\text{Bad Event Fraction}}{\text{Allowable Error Fraction}}$$
  * A burn rate of $1.0$ consumes $100\%$ of the error budget over exactly $30$ days.
  * A burn rate of $14.4$ consumes $2\%$ of the $30$-day budget in $1$ hour (Critical Alert).
  * A burn rate of $6.0$ consumes $5\%$ of the $30$-day budget in $6$ hours (Warning Alert).

---

### 2. Critical User Journey (CUJ) SLO Catalog

| CUJ Identifier | User Journey / Critical Path | Operation / Target Endpoint | Availability Target | P95 Latency Target | Window | Baseline Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **AUTH_LOGIN** | User Authentication & Session Validation | `POST /api/auth/login` | **99.9%** | $\le 300\text{ ms}$ | 30 Days | Provisional |
| **JOB_SEARCH** | Job Discovery & Search Execution | `GET /api/v1/jobs/search` | **99.5%** | $\le 250\text{ ms}$ | 30 Days | Provisional |
| **JOB_APPLICATION_SUBMIT** | Candidate Job Application Submission | `POST /api/applications/submit` | **99.9%** | $\le 500\text{ ms}$ | 30 Days | Provisional |
| **OUTBOX_RELAY** | Transactional Outbox Publication Lag | `outbox.relay.sweep` | **99.9%** | $\le 10\text{ s}$ | 30 Days | Provisional |
| **INBOX_IDEMPOTENCY** | Consumer Inbox Effectively-Once Delivery | `inbox.consumer.execute` | **99.95%** | $\le 2\text{ s}$ | 30 Days | Provisional |

*Note on Provisional Status:* Targets are designated as **Provisional** until 30 continuous days of production traffic are measured and certified in Module 40.

---

### 3. Error Budget Burn Alerting Policy

| Alert Name | Burn Rate | Budget Depletion | Evaluation Window | Severity | Notification Channel |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `HirrAppSloBudgetFastBurn` | $\ge 14.4\times$ | $2\%$ in $1$ hour | 2 minutes | **CRITICAL** | PagerDuty / On-call SRE |
| `HirrAppSloBudgetSlowBurn` | $\ge 6.0\times$ | $5\%$ in $6$ hours | 15 minutes | **WARNING** | Slack `#alerts-sre` |
| `HirrAppP95LatencyDegraded`| N/A | P95 $> 500\text{ ms}$ | 5 minutes | **WARNING** | Slack `#alerts-backend` |
