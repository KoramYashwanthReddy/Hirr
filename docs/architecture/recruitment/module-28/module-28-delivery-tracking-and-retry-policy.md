# Module 28: Candidate, Recruiter & Interview Communication Management
## Delivery Tracking & Retry Policy

### 1. Delivery Attempt Ledger
Every outbound communication event in Module 28 produces granular, immutable delivery attempt records in `recruitment_communication_delivery_attempts`.

```
┌────────────────────────────────────────────────────────┐
│        RecruitmentCommunicationDeliveryAttempt         │
├────────────────────────────────────────────────────────┤
│ • id: BIGSERIAL                                        │
│ • communication_id: FK -> recruitment_communications   │
│ • company_id: BIGINT                                   │
│ • attempt_number: INT (1, 2, 3...)                     │
│ • channel: IN_APP | EMAIL                              │
│ • delivery_status: SENT | DELIVERED | FAILED | BOUNCED │
│ • provider_message_id: External ID / internal token    │
│ • provider_response: Raw response string or code       │
│ • error_message: Exception message if failure          │
│ • is_resend: BOOLEAN (true for recruiter-initiated)    │
│ • actor_user_id: ID of user triggering resend          │
│ • attempted_at: TIMESTAMP                              │
└────────────────────────────────────────────────────────┘
```

---

### 2. Retry Policy & Exponential Backoff
When transient channel failures occur:
- **Maximum Retries**: `maxRetries = 3` (configurable per communication record).
- **Retry Count**: Incremented upon each recorded failed attempt.
- **Backoff Strategy**: Exponential delay calculation:
  $$\text{nextRetryAt} = \text{now}() + (5 \times \text{retryCount}) \text{ minutes}$$
- **Terminal State**: Once `retryCount >= maxRetries`, further automated retries halt, marking the communication `FAILED` with actionable guidance for recruiter intervention.

---

### 3. Explicit Recruiter Resend Capability
Enterprise recruiters need the ability to manually re-dispatch an invitation or notice if a candidate claims they did not receive it or if an email provider temporarily rejected it.

#### Endpoint
`POST /api/v1/recruitment/communications/{communicationId}/resend`

#### Execution Workflow
1. Recruiter authentication and tenant membership validated via `companyAccessPolicyService`.
2. Target communication retrieved and validated against company ownership.
3. Max retry guard checked: if `retryCount >= maxRetries`, a `BadRequestException` is returned to prevent spamming.
4. `retryCount` incremented.
5. Outbound delivery pipeline re-executed for all applicable channels.
6. New attempt created with `isResend = true` and `actorUserId = recruiter.getId()`.
7. Updated `RecruitmentCommunicationDto` returned with current audit status.

