# Module 33 — Action Handlers & Dispatch Contracts

## 1. Action Handler Interface Contract
All workflow actions implement `AutomationActionHandler`:
```java
public interface AutomationActionHandler {
    void execute(OutboxEvent event, AutomationRule rule, AutomationExecution execution, Map<String, Object> payload) throws Exception;
    ActionType getActionType();
}
```

## 2. Dispatch Architecture (`AutomationActionRegistry`)
The `AutomationActionRegistry` discovers all Spring beans implementing `AutomationActionHandler` upon startup and maps them by `ActionType`.

```mermaid
flowchart TD
    EventProcessor["EventProcessorImpl"] --> ActionRegistry["AutomationActionRegistry"]
    ActionRegistry --> H1["NotificationActionHandler<br/>(CREATE_NOTIFICATION)"]
    ActionRegistry --> H2["EmailActionHandler<br/>(SEND_EMAIL)"]
    ActionRegistry --> H3["ApplicationStatusActionHandler<br/>(UPDATE_APPLICATION_STATUS)"]
    ActionRegistry --> H4["TaskActionHandler<br/>(ASSIGN_TASK)"]
    ActionRegistry --> H5["RecommendationActionHandler<br/>(REQUEST_RECOMMENDATION)"]
    ActionRegistry --> H6["GovernanceActionHandler<br/>(RECORD_GOVERNANCE_TASK)"]
    ActionRegistry --> H7["InterviewReminderActionHandler<br/>(SCHEDULE_INTERVIEW_REMINDER)"]
```

## 3. Action Execution Semantics
1. **Idempotency Check:**
   Before handler invocation, `AutomationExecutionRepository` checks for an existing execution matching `(eventId, ruleId, actionType)`. If an execution exists in `SUCCESS`, `SKIPPED`, `CANCELLED`, or `BLOCKED` status, the action is skipped.
2. **Execution Timing & State:**
   - Execution status transitioned to `RUNNING` and persisted.
   - Handler invoked inside boundary.
   - On success: status set to `SUCCESS`, `completedAt` timestamp populated.
   - On failure: status set to `RETRYING` (with exponential backoff) or `FAILED` if max attempts reached.
3. **Execution Blocked Handling:**
   If `emergencyControlService.isActionTypeDisabled(rule.getActionType())`, the handler is never called; the execution is stored with `status = BLOCKED`.

