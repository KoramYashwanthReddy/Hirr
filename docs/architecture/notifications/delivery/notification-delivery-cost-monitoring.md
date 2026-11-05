# HirrApp Notification Service — Delivery Cost Monitoring & FinOps Architecture

## 1. Cost Allocation Model
The notification FinOps tracking engine divides delivery costs into **Direct Provider Charges** and **Shared Infrastructure Allocations**:

### 1.1 Direct Provider Charges (Per Unit)
- **SendGrid**: $\$0.00085$ per email dispatched.
- **AWS SES**: $\$0.00010$ per email ($\$0.10$ per 1,000 emails).
- **Postmark**: $\$0.00125$ per transactional email.
- **Mailgun**: $\$0.00080$ per transactional email.
- **SMS (Twilio/AWS SNS)**: $\$0.00750$ per message.
- **Push Notifications (FCM/APNS)**: $\$0.00005$ per push event.
- **Webhooks**: $\$0.00002$ per external webhook POST.
- **In-App Notifications**: $\$0.00001$ per internal notification write.

### 1.2 Shared Infrastructure Allocations (Amortized Daily)
- **Container Compute**: $\$2.50\text{ / day}$ ($\$75.00\text{ / month}$ for 2 baseline pods).
- **PostgreSQL Database Storage & IOPS**: $\$3.33\text{ / day}$ ($\$100.00\text{ / month}$ for multi-AZ RDS).

---

## 2. Key FinOps Metrics & Formulas

$$\text{Total Operating Cost} = C_{\text{provider}} + C_{\text{compute}} + C_{\text{database}}$$

$$\text{Cost per 1,000 Successful Notifications} = \left(\frac{\text{Total Operating Cost}}{N_{\text{delivered}}}\right) \times 1,000$$

$$\text{Retry Cost Overhead} = \sum_{r \in \text{retries}} \text{Cost}(r)$$

$$\text{Retry Overhead Percentage} = \left(\frac{\text{Retry Cost Overhead}}{\text{Total Operating Cost}}\right) \times 100$$

---

## 3. Cost Anomaly Detection Rules
The FinOps monitoring engine runs continuous anomaly evaluations:
1. **Safety Threshold**: Baseline rate is $\$0.85$ per 1,000 notifications. If the measured cost per 1k exceeds $\$1.50$, an anomaly alert is raised.
2. **Root Causes Detected**:
   - Provider pricing shifts or unexpected failover to more expensive providers (e.g. SES failing over to Postmark).
   - Retry storms caused by third-party recipient server rejections (5xx bounce loops).
   - High volume of SMS fallback for unconfirmed email deliveries.
3. **Automated Containment**:
   - Circuit breakers trip on failing endpoints.
   - Per-tenant daily email quotas cap run-away scripts before billing impact exceeds monthly budgets.

