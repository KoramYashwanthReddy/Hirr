# Workflow automation (Module 18 / 18A)

## Supported surface

Authenticated users manage personal workflows at `/api/v1/workflows`; the UI is `/app/user/workflows/`.

Supported triggers: `APPLICATION_CREATED`, `APPLICATION_STATUS_CHANGED`, `INTERVIEW_CREATED`, `INTERVIEW_RESCHEDULED`, `INTERVIEW_CANCELLED`, `INTERVIEW_COMPLETED`, and `INTERVIEW_NO_SHOW`.

Supported actions are the existing `CREATE_NOTIFICATION` and `SEND_EMAIL` handlers. Calendar synchronization, provider-specific actions, and legacy placeholder enum values are rejected. Calendar Integration is intentionally outside this module.

## Authorization and ownership

Workflow ownership is derived from the authenticated JWT principal. Request bodies cannot set `ownerId`, `userId`, `companyId`, or `tenantId`. Reads, updates, lifecycle operations, execution history, and retry are scoped by workflow ID and authenticated user ID. Resource ownership failures use not-found behavior so another user cannot probe workflow existence.

The safe supported scope is personal workflows. Current application/interview events carry a user ID but do not consistently carry a trusted company tenant ID through the complete relationship chain. Company-wide workflows are therefore not exposed. The engine rejects owned workflows when event ownership differs and ignores owned workflows unless they are `ACTIVE`.

Legacy administrator endpoints remain restricted to `ADMIN`/`SUPER_ADMIN`. Fictional startup rule and execution seeding has been removed.

## Lifecycle and validation

New workflows start as `DRAFT`. Supported transitions are `DRAFT/PAUSED -> ACTIVE`, `ACTIVE -> PAUSED/DISABLED/ARCHIVED`, and `DRAFT/PAUSED -> DISABLED/ARCHIVED`. Archived workflows are terminal. Active definitions cannot be edited; edits to non-active definitions increment `workflow_version`.

Conditions are a bounded JSON array of `{field, operator, value}` objects. At most 10 conditions and 16KB are accepted. Fields and operators are whitelisted; SpEL, JavaScript, SQL, shell commands, reflection execution, arbitrary paths, and unrestricted expression evaluation are not used.

## Execution guarantees

Execution records use `(event_id, rule_id, action_type)` as a database uniqueness key and handlers retain their existing idempotency behavior. This provides at-least-once processing with duplicate suppression where handlers/providers honor idempotency keys; it does not provide universal exactly-once external side effects. A provider failure after its remote side effect but before local success persistence can still cause a duplicate retry.

The existing outbox and scheduler remain the delivery mechanism. Retry attempts and exponential backoff are bounded by `AutomationProperties`. Execution history is limited to the newest 100 records per workflow and does not return event payloads or secrets.

## Delivery transaction boundaries

The delivery processor now uses three phases. A short claim transaction pessimistically locks an eligible outbox/execution row, sets `RUNNING`/`PROCESSING`, records a random claim token, and assigns a bounded lease. The transaction commits before the existing email or notification handler is invoked. A separate completion transaction updates the result only when the claim token still matches, preventing an expired worker from overwriting a newer worker. Claims that expire in `RUNNING`/`PROCESSING` are recovered by the next cycle as retryable work, or permanently failed when the attempt limit is exhausted.

The database uniqueness key and claim locks prevent competing workers from claiming the same persisted execution. A crash after provider success but before completion can still produce a duplicate on lease recovery; provider idempotency is used only where the existing handler supports it. Delivery is at-least-once, not exactly-once. Paused/disabled/archived owned workflows are rechecked before delayed retry execution.

## API

- `GET /api/v1/workflows/catalog`
- `GET /api/v1/workflows`
- `POST /api/v1/workflows`
- `GET /api/v1/workflows/{id}`
- `PUT /api/v1/workflows/{id}`
- `POST /api/v1/workflows/{id}/activate`
- `POST /api/v1/workflows/{id}/pause`
- `POST /api/v1/workflows/{id}/disable`
- `POST /api/v1/workflows/{id}/archive`
- `GET /api/v1/workflows/{id}/executions`
- `POST /api/v1/workflows/{id}/executions/{executionId}/retry`

## Database and verification

`automation_rules.owner_user_id`, `automation_rules.workflow_version`, and `automation_executions.workflow_version` are additive columns. `idx_auto_rules_owner` supports owner/status lookup. No second migration mechanism was introduced.

The Maven wrapper script fails in this managed PowerShell environment (`icm : Cannot index into a null array`). Verification used installed Maven 3.9.16 with a workspace-local Maven repository.

Verification completed with a clean compile and 30 automation-module tests passing with 0 failures and 0 errors, including claim/lease recovery, stale completion rejection, workflow authorization, and admin authorization coverage.

Company-tenant event propagation remains intentionally unsupported; this module continues the personal owner-scoped workflow boundary and does not modify Calendar Integration or Module 19.
