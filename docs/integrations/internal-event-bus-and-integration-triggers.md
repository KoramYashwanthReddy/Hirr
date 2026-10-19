# Module 22 — Internal Event Bus and Integration Triggers

## Architectural Overview

Module 22 establishes a production-oriented Internal Event Bus and Integration Triggers layer for HirrApp. Rather than inventing duplicate outbox tables, redundant queue workers, or divergent delivery mechanisms, Module 22 is built directly upon the existing event-driven infrastructure established in Modules 18 through 21:

- **Core Event Dispatch:** `DomainEventPublisher` and `DomainEventPublisherImpl` publish verified domain events transactionally.
- **Transactional Outbox:** `OutboxEvent` and `OutboxEventRepository` persist all domain events within the business transaction boundary before publishing to in-memory listeners or enqueueing webhook deliveries.
- **Authoritative Event Registry:** The `EventType` enum acts as the single source of truth for all domain event types across HirrApp.
- **Trigger Execution:** Existing workflow automation engines (`EventProcessorImpl`, `AutomationExecutionRepository`) and webhook dispatchers (`WebhookDeliveryEnqueuer`) are triggered automatically by published domain events.
- **Inspection Facade:** `EventBusService` and `EventBusController` provide secure, user-isolated inspection capabilities without duplicating delivery logic.

## Event Catalog & Trigger Scopes

The event bus supports distinct event categories to enforce clear boundary separation:

| Event Type | Display Name | Webhook Supported | Workflow Supported | Internal Only |
| :--- | :--- | :---: | :---: | :---: |
| `APPLICATION_CREATED` | Application Created | Yes | Yes | No |
| `APPLICATION_SUBMITTED` | Application Submitted | Yes | No | No |
| `APPLICATION_STATUS_CHANGED` | Application Status Changed | Yes | Yes | No |
| `STAGE_CHANGED` | Stage Changed | Yes | No | No |
| `INTERVIEW_CREATED` | Interview Created | Yes | Yes | No |
| `INTERVIEW_RESCHEDULED` | Interview Rescheduled | Yes | Yes | No |
| `INTERVIEW_CANCELLED` | Interview Cancelled | Yes | Yes | No |
| `INTERVIEW_COMPLETED` | Interview Completed | Yes | Yes | No |
| `INTERVIEW_NO_SHOW` | Interview No Show | Yes | Yes | No |
| `USER_REGISTERED` | User Registered | Yes | No | No |
| `PASSWORD_RESET_REQUESTED` | Password Reset Requested | Yes | No | No |
| `INTERVIEW_REMINDER_DUE` | Interview Reminder Due | No | No | No |
| `INACTIVITY` | Inactivity | No | No | **Yes** |
| `SCHEDULED` | Scheduled | No | No | **Yes** |
| `EXECUTION_FAILED` | Execution Failed | No | No | **Yes** |

> [!IMPORTANT]
> Internal-only events (`INACTIVITY`, `SCHEDULED`, `EXECUTION_FAILED`) are strictly excluded from user-facing webhook subscriptions and workflow automation triggers. They exist solely for scheduled reconciliation and system error monitoring.

## Delivery Guarantees & Reliability

1. **At-Least-Once Delivery:**
   - Every domain event is persisted to the `outbox_events` table in the same database transaction as the business aggregate change.
   - If downstream services crash or the JVM restarts, uncommitted in-memory messages are recovered from the outbox table by periodic claim processors.
   - Universal exactly-once delivery across distributed systems is not claimed.

2. **Idempotency & Duplicate Suppression:**
   - Execution records use a composite unique constraint `(event_id, rule_id, action_type)` in the database to prevent duplicate side-effect execution.
   - Outbox rows feature bounded leases and pessimistic locking (`findWithLockByEventId`) with claim tokens to prevent competing workers from double-processing.

3. **Safe Error Handling:**
   - Raw stack traces, SQL errors, or sensitive environment details are never leaked.
   - Failure reasons persisted or returned in API responses are truncated to a maximum of 500 characters and sanitized.

## Security & Multi-Tenancy Isolation

- **Owner-Scoped Queries:** All event history and trigger inspection queries require an authenticated `UserPrincipal` and filter directly at the database repository layer by `userId`.
- **Cross-Tenant Leakage Prevention:** Even if a user knows a valid `eventId`, attempting to query trigger execution results will only return executions for workflow rules owned by that authenticated user (`rule.ownerUserId == principal.id`).
- **Enumeration Defense:** Attempting to query an event owned by another user returns an identical `404 Not Found` (`ResourceNotFoundException`), preventing attacker probe attacks.
- **Endpoint Security:** `/api/v1/eventbus/**` is secured in `SecurityConfig` requiring valid authentication.

## REST API Specification

All endpoints return responses wrapped in `ApiResponse<T>`.

### 1. Catalog
- **Endpoint:** `GET /api/v1/eventbus/catalog`
- **Description:** Returns the catalog of all domain event types, indicating webhook and workflow eligibility.

### 2. User Event History
- **Endpoint:** `GET /api/v1/eventbus/history`
- **Query Parameters:**
  - `eventType` (optional, `EventType`)
  - `status` (optional, `OutboxStatus`)
  - `page` (optional int, default `0`)
  - `size` (optional int, default `20`, max `100`)
- **Description:** Returns paginated outbox event history belonging exclusively to the authenticated user.

### 3. Event Detail
- **Endpoint:** `GET /api/v1/eventbus/history/{eventId}`
- **Description:** Returns metadata and processing status for an owned event. Returns 404 if not found or owned by another user.

### 4. Trigger Execution Results
- **Endpoint:** `GET /api/v1/eventbus/history/{eventId}/triggers`
- **Description:** Returns execution results (status, attempt count, started/completed timestamps) for all workflow rules owned by the authenticated user that fired on this event.

### 5. Trigger Summary
- **Endpoint:** `GET /api/v1/eventbus/summary`
- **Description:** Returns aggregated counts of total workflows, active workflows, paused workflows, and active trigger event types for the authenticated user.

## Frontend UI Integration

The frontend under `/app/user/workflows/` includes:
- **Event Bus Status Bar:** Real-time metrics showing active workflows, total workflows, subscribed trigger tags, and outbox health indicators.
- **Event Bus Activity Modal:** Interactive stream of recent verified domain events with status tags, timestamps, and an "Inspect" drawer revealing exact integration trigger execution outcomes.

## Verification & Test Results

The Module 22 test suite was verified against Java 21:
- `EventBusServiceTest` (10 tests): Validates catalog correctness, owner-isolated pagination, trigger execution filtering, error sanitization, and unauthenticated access rejection.
- `EventBusControllerTest` (5 tests): Validates REST endpoint mapping, parameter binding, and response envelope encapsulation.
- `EventBusRoutingIntegrationTest` (4 tests): Validates end-to-end routing guarantees, transactional outbox persistence, failure propagation, and internal event contract isolation.
- `Regression Suite` (8 tests): Validates existing `DomainEventPublisherTest`, `AutomationDeliveryClaimServiceTest`, and `WorkflowServiceTest`.

**Overall Test Suite Result: 27 / 27 tests passing, 0 failures, 0 errors.**
