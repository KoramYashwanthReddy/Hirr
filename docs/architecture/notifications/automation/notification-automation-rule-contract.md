# Module 33: Notification Automation Rule Contract & Specification

## 1. Declarative Condition AST Model

The notification automation engine enforces declarative, serializable, and human-readable condition structures.
To guarantee complete security against code injection and resource exhaustion:
1. **No Dynamic Language Evaluation**: SpEL (`#{...}`), OGNL, JavaScript `eval()`, Groovy, MVEL, or raw SQL are strictly disallowed.
2. **Safe Identifier Grammar**: Field path tokens must conform strictly to `^[a-zA-Z0-9_.-]+$`.
3. **AST Depth Boundary**: Maximum depth of nested condition groups is bounded at $\le 5$ levels.
4. **Condition Count Boundary**: Total number of condition nodes across any single rule is bounded at $\le 20$.

```json
{
  "combinator": "AND",
  "conditions": [
    {
      "field": "eventType",
      "operator": "EQUALS",
      "value": "INTERVIEW_SCHEDULED"
    },
    {
      "combinator": "OR",
      "conditions": [
        {
          "field": "interviewType",
          "operator": "EQUALS",
          "value": "TECHNICAL"
        },
        {
          "field": "durationMinutes",
          "operator": "GREATER_THAN",
          "value": 45
        }
      ]
    }
  ]
}
```

---

## 2. Supported Condition Operators

| Operator | Syntax Symbol | Supported Target Types | Evaluation Semantics |
|---|---|---|---|
| `EQUALS` | `==` | String, Number, Boolean | Strict equality checking. Case-insensitive for strings; numeric comparison converts to `double`. |
| `NOT_EQUALS` | `!=` | String, Number, Boolean | Logical negation of strict equality. |
| `IN` | `IN` | Collection / Array / List | Evaluates whether target field value matches any element in the specified value list. |
| `NOT_IN` | `NOT IN` | Collection / Array / List | Evaluates whether target field value is absent from the specified value list. |
| `GREATER_THAN` | `>` | Number, Numeric Strings | Evaluates $A > B$ using double-precision float parsing. |
| `LESS_THAN` | `<` | Number, Numeric Strings | Evaluates $A < B$ using double-precision float parsing. |
| `GREATER_OR_EQUAL` | `>=` | Number, Numeric Strings | Evaluates $A \ge B$ using double-precision float parsing. |
| `LESS_OR_EQUAL` | `<=` | Number, Numeric Strings | Evaluates $A \le B$ using double-precision float parsing. |
| `CONTAINS` | `CONTAINS` | String, Collection | Substring check for strings; containment check for collections. |
| `EXISTS` | `EXISTS` | Any Object | Evaluates to `true` if field is non-null and present in the payload. |
| `NOT_EXISTS` | `NOT EXISTS`| Any Object | Evaluates to `true` if field is absent or explicitly `null`. |

---

## 3. Supported Trigger Types

| Trigger Type | Description | Inbound Event Correlation |
|---|---|---|
| `DOMAIN_EVENT` | Generic domain events matching canonical topic and envelope names. | Matches `eventType` from message envelope or header. |
| `RECRUITMENT_APPLICATION_EVENT`| Events originating from hiring workflows (e.g. `APPLICATION_SUBMITTED`, `STAGE_CHANGED`). | Matches `candidateId`, `jobId`, `applicationId`. |
| `INTERVIEW_EVENT` | Interview scheduling, rescheduling, cancellations, and feedback requests. | Matches `interviewId`, `candidateId`, `interviewerId`. |
| `SUBSCRIPTION_EVENT` | Subscription plan changes, quota warnings, entitlement limits, renewals. | Matches `tenantId`, `subscriptionTier`, `quotaRemaining`. |
| `NOTIFICATION_LIFECYCLE_EVENT` | Internal lifecycle notifications (e.g. delivery failures, quiet-hours defers). | Matches `notificationId`, `channel`, `failureReason`. |
| `SCHEDULED_TIME` | Time-based reminders and periodic automated checks. | Triggered by scheduled cron or due-timestamp scanner. |

---

## 4. Supported Action Types

| Action Type | Parameters & Configuration | Downstream Target |
|---|---|---|
| `DISPATCH_NOTIFICATION` | `notificationType`, `channel`, `priority`, `recipientUserIdField`, `recipientEmailField`, `titleTemplate`, `messageTemplate` | Dispatches directly to `NotificationService.createNotification(...)`. |
| `SCHEDULE_REMINDER` | `delayMinutes`, `reminderJobType`, `recipientUserIdField`, `recipientEmailField` | Submits a scheduled job to `BackgroundJobSchedulerService`. |
| `EMIT_DOMAIN_EVENT` | `targetEventTopic`, `eventPayloadTemplate` | Publishes canonical outbound domain event via Outbox. |
| `CANCEL_PENDING_NOTIFICATION` | `targetEntityIdField`, `targetEntityType` | Cancels pending scheduled jobs or pending automated executions. |

---

## 5. Rule Lifecycle and Versioning Semantics

```mermaid
stateDiagram-v2
    [*] --> DRAFT: Create Rule (v1)
    DRAFT --> ACTIVE: Validate & Activate (v1)
    ACTIVE --> ACTIVE: Update Rule (version++)
    ACTIVE --> INACTIVE: Deactivate
    INACTIVE --> ACTIVE: Reactivate
    INACTIVE --> ARCHIVED: Archive Rule
    ACTIVE --> ARCHIVED: Archive Rule
    ARCHIVED --> [*]
```

- **Immutability of Executions**: Each rule modification strictly increments the rule version counter (`version = version + 1`).
- **Audit Traceability**: Existing execution history retains the exact rule version (`rule_version`) that produced the notification.
- **Dry-Run Testing**: Admin endpoints provide `/api/v1/admin/notification-automation/rules/{id}/test` which evaluates payload samples against draft or active rules without triggering notifications or storing executions.

