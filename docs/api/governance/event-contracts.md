# Domain Event Contracts & Outbox Specifications

## 1. Event-Driven Architecture

HirrApp uses the **Transactional Outbox Pattern** to ensure reliable, at-least-once asynchronous event delivery across bounded contexts without distributed locks.

---

## 2. Standardized Event Envelope

All domain events adhere to a uniform JSON envelope:

```json
{
  "eventId": "evt_9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
  "eventType": "JOB_APPLICATION_SUBMITTED",
  "aggregateType": "JOB_APPLICATION",
  "aggregateId": "app_54321",
  "tenantId": "company_101",
  "timestamp": "2026-10-23T18:30:00.000Z",
  "version": 1,
  "payload": {
    "applicationId": 54321,
    "jobId": 1001,
    "candidateId": 2002,
    "companyId": 101,
    "appliedAt": "2026-10-23T18:30:00.000Z"
  }
}
```

---

## 3. Core Event Catalog

| Domain | Event Type | Description | Primary Consumers |
|---|---|---|---|
| **Billing** | `SUBSCRIPTION_CREATED` | New company subscription activated | Notification Service, Core Backend |
| **Billing** | `PAYMENT_RECEIVED` | Webhook payment transaction verified | Billing Ledger, Notification Service |
| **Jobs** | `JOB_POSTING_PUBLISHED` | Recruiter publishes new job | Recommendation Engine, Search Index |
| **Applications** | `JOB_APPLICATION_SUBMITTED` | Candidate applies to job | Notification Service, Pipeline Engine |
| **Interviews** | `INTERVIEW_SCHEDULED` | Recruiter confirms interview slot | Calendar Service, Notification Service |
