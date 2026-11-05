# HirrApp Service-Level Objectives (SLO) & Error Budget Policy

## 1. Governance Principles & Terminology

To balance high deployment velocity with enterprise reliability, **HirrApp** (`careertrack-backend`) establishes this formal Service Level Objective (SLO) and Error Budget Policy:

* **Service Level Indicator (SLI)**: A strictly defined, quantifiable metric tracking service health (e.g., successful request ratio, P95 latency).
* **Service Level Objective (SLO)**: An agreed internal reliability target over a rolling 30-day window (e.g., 99.9% availability).
* **Service Level Agreement (SLA)**: A contractually binding commitment made to customers with commercial consequences. Internal SLOs are always stricter than external SLAs.
* **Error Budget**: The acceptable margin of unreliability over a 30-day window ($1.0 - \text{SLO}$). For a 99.9% SLO, the error budget is 0.1% of requests.

> [!IMPORTANT]
> **Approval Status**: All targets defined herein are **PROPOSED — NOT APPROVED** pending formal 30-day staging baseline review. No metric shall be claimed as approved without executive SRE sign-off.

---

## 2. Critical User Journey (CUJ) SLI & SLO Catalog

| User Journey / Subsystem | SLI Definition (Numerator / Denominator) | Proposed SLO (30-Day Window) | Error Budget (30 Days) | Approval Status |
|---|---|---|---|---|
| **API Availability (Global)** | $\frac{\text{HTTP 2xx, 3xx, 4xx (valid)}}{\text{Total Requests (excl. 429)}} \times 100$ | **99.90%** | **0.10%** (~43.8 min/month) | **PROPOSED — NOT APPROVED** |
| **Authentication & Login** | $\frac{\text{Successful Login \& Token Refreshes}}{\text{Total Auth Attempts (excl. bad password)}} \times 100$ | **99.95%** | **0.05%** (~21.9 min/month) | **PROPOSED — NOT APPROVED** |
| **Job Search & Faceting** | $\frac{\text{Search Requests Returning } 200 \text{ in } < 500\text{ms}}{\text{Total Valid Search Queries}} \times 100$ | **99.50%** | **0.50%** | **PROPOSED — NOT APPROVED** |
| **Job Application Submission** | $\frac{\text{Applications Persisted \& Outbox Event Written}}{\text{Total Valid Application Submissions}} \times 100$ | **99.95%** | **0.05%** | **PROPOSED — NOT APPROVED** |
| **Interview Scheduling** | $\frac{\text{Calendar Slots Booked Without Conflict}}{\text{Total Booking Attempts}} \times 100$ | **99.90%** | **0.10%** | **PROPOSED — NOT APPROVED** |
| **Billing & Payment Verification** | $\frac{\text{Payment Webhooks Verified \& Entitlements Updated}}{\text{Total Inbound Payment Webhooks}} \times 100$ | **99.99%** | **0.01%** (~4.38 min/month) | **PROPOSED — NOT APPROVED** |
| **Transactional Outbox Relay** | $\frac{\text{Outbox Events Dispatched to Kafka in } < 10\text{s}}{\text{Total Outbox Events Generated}} \times 100$ | **99.50%** | **0.50%** | **PROPOSED — NOT APPROVED** |

---

## 3. Multi-Window Multi-Burn-Rate Alerting

Following modern Google SRE practices, alerts trigger on the rate of error budget consumption rather than raw momentary spikes:

```
+-------------------+-----------+----------------+---------------+----------------------+
| Alert Rule        | Severity  | Burn Rate      | Window (Time) | Budget Consumed      |
+-------------------+-----------+----------------+---------------+----------------------+
| Fast Burn Paging  | SEV-1     | 14.4x rate     | 1 Hour        | 2.0% in 1 hour       |
| Medium Burn Alert | SEV-2     | 6.0x rate      | 6 Hours       | 5.0% in 6 hours      |
| Slow Burn Warning | SEV-3     | 1.0x rate      | 3 Days        | 10.0% in 3 days      |
+-------------------+-----------+----------------+---------------+----------------------+
```

* **Fast Burn Expression (Prometheus)**:
  ```promql
  (
    sum(rate(hyrrapp_http_errors_total{status_class=~"5xx"}[1h]))
    /
    sum(rate(hyrrapp_http_requests_total[1h]))
  ) > (14.4 * (1 - 0.999))
  ```

---

## 4. Error Budget Policy & Release Governance

| Error Budget Remaining | State | Governance Action Required |
|---|---|---|
| **100% – 50%** | **GREEN (Normal Velocity)** | Normal product feature development and continuous deployment releases. |
| **49% – 20%** | **YELLOW (Cautionary)** | Reliability review during sprint planning; non-urgent technical debt remediated. |
| **< 20%** | **ORANGE (High Risk)** | Architectural freeze on high-risk database migrations and breaking changes. |
| **0% (Exhausted)** | **RED (Reliability Freeze)** | Feature releases paused; 100% engineering capacity redirected to SRE reliability, database tuning, and bug remediation until error budget resets. |
