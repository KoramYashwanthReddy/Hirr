# Calendar contracts, security, and data

## Controller and route inventory

- **CalendarAdminController.java** — `@RequestMapping("/api/v1/calendar/admin")`; `@GetMapping("/analytics")`; `@GetMapping("/audit-logs")`; `@GetMapping("/audit-logs/{id}")`; `@GetMapping("/health")`; `@GetMapping("/export/analytics")`; `@GetMapping("/export/audit-logs")`
- **CalendarInterviewController.java** — `@RequestMapping({"/api/v1/interviews", "/api/interviews"})`; `@PostMapping("/reserve-slot")`; `@PostMapping("/{id}/release-slot")`; `@PostMapping("/{id}/calendar/sync")`; `@GetMapping("/{id}/calendar")`; `@GetMapping("/{id}/calendar.ics")`
- **CalendarEventController.java** — `@RequestMapping("/api/v1/calendar-events")`; `@GetMapping("/{eventId}")`; `@PatchMapping("/{eventId}")`; `@PutMapping("/{eventId}")`; `@DeleteMapping("/{eventId}")`; `@PostMapping("/{eventId}/cancel")`; `@PostMapping("/{eventId}/reschedule")`; `@GetMapping("/{eventId}/reschedule-history")`
- **CalendarCoreController.java** — `@RequestMapping("/api/v1/calendars")`; `@GetMapping("/overview")`; `@GetMapping`; `@GetMapping("/primary")`; `@GetMapping("/{id}")`; `@PostMapping`; `@PatchMapping("/{id}")`; `@PutMapping("/{id}")`
- **CalendarConnectionController.java** — `@RequestMapping({"/api/v1/calendar", "/api/calendar"})`; `@GetMapping("/connections")`; `@DeleteMapping("/connections/{id}")`; `@GetMapping("/connections/{id}/calendars")`; `@PostMapping("/connections/{id}/select-calendar")`; `@PutMapping("/connections/{id}/settings")`; `@PostMapping("/connections/{id}/sync")`; `@GetMapping("/connections/{id}/history")`
- **CalendarAvailabilityController.java** — `@RequestMapping("/api/v1/availability")`; `@GetMapping("/working-hours")`; `@GetMapping("/working-hours/{userId}")`; `@PutMapping("/working-hours")`; `@PutMapping("/working-hours/{userId}")`; `@GetMapping("/exceptions")`; `@GetMapping("/exceptions/{userId}")`; `@PostMapping("/exceptions")`
- **CalendarAutomationController.java** — `@RequestMapping({"/api/v1/calendar/automations", "/api/calendar/automations"})`; `@GetMapping("/rules")`; `@GetMapping("/rules/{id}")`; `@PostMapping("/rules")`; `@PutMapping("/rules/{id}")`; `@PatchMapping("/rules/{id}/toggle")`; `@DeleteMapping("/rules/{id}")`; `@PostMapping("/rules/validate")`
- **CalendarAnalyticsController.java** — `@RequestMapping({"/api/v1/calendar/analytics", "/api/calendar/analytics"})`; `@GetMapping({"/overview", "/summary"})`; `@GetMapping("/trends")`; `@GetMapping("/workload")`; `@GetMapping("/efficiency")`; `@GetMapping("/operations")`; `@GetMapping("/reports")`; `@GetMapping("/export")`
- **CalendarPreferenceController.java** — `@RequestMapping("/api/v1/calendars/preferences")`; `@GetMapping`; `@PutMapping`; `@PatchMapping`; `@PostMapping("/reset")`
- **CalendarOperationsController.java** — `@RequestMapping("/api/v1/calendar/operations")`; `@GetMapping("/health")`; `@GetMapping("/dr/plan")`; `@PostMapping("/dr/verify-backup")`; `@PostMapping("/dr/simulate")`; `@PostMapping("/circuit-breaker/reset")`; `@GetMapping("/runbooks")`
- **CalendarNotificationController.java** — `@RequestMapping({"/api/v1/calendar", "/api/calendar"})`; `@GetMapping("/reminders")`; `@DeleteMapping("/reminders/{id}")`; `@GetMapping("/preferences/notifications")`; `@PutMapping("/preferences/notifications")`
- **CalendarMeetingController.java** — `@GetMapping("/api/v1/calendar/meetings/providers")`; `@PostMapping("/api/v1/calendar/meetings/generate")`; `@PostMapping("/api/v1/calendar/meetings/validate-url")`; `@GetMapping("/api/v1/calendar/events/{eventId}/meeting")`; `@PutMapping("/api/v1/calendar/events/{eventId}/meeting")`; `@GetMapping({"/api/v1/calendar/interviews/{interviewId}/meeting", "/api/interviews/{interviewId}/meeting"})`; `@PutMapping({"/api/v1/calendar/interviews/{interviewId}/meeting", "/api/interviews/{interviewId}/meeting"})`
- **CalendarSecurityController.java** — `@RequestMapping("/api/v1/calendar/security")`; `@GetMapping("/settings")`; `@PutMapping("/settings")`; `@PostMapping("/retention/cleanup")`; `@PostMapping("/privacy/sar-export")`; `@PostMapping("/privacy/anonymize")`; `@PostMapping("/validate-url")`
- **CalendarRecurrenceController.java** — `@RequestMapping("/api/v1/calendars")`; `@PostMapping("/recurrence/preview")`; `@GetMapping("/holidays")`; `@PostMapping("/holidays")`; `@DeleteMapping("/holidays/{id}")`; `@GetMapping("/scheduling-policy")`; `@PutMapping("/scheduling-policy")`
- **CalendarTimezoneController.java** — `@RequestMapping({"/api/v1/calendar/timezone", "/api/calendar/timezone"})`; `@GetMapping`; `@PutMapping`; `@GetMapping("/supported")`; `@PostMapping("/convert")`
- **CalendarViewController.java** — `@RequestMapping("/api/v1/calendars/views")`; `@GetMapping("/events")`; `@GetMapping("/search")`; `@GetMapping("/workload")`
- **CalendarWebhookController.java** — `@RequestMapping({"/api/calendar/webhooks", "/api/v1/calendar/webhooks"})`; `@PostMapping(value = "/{provider}", consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.ALL_VALUE})`

## Security requirements

- Document the authenticated roles/authorities for each operation and enforce them on the server.
- Resolve user and tenant ownership from trusted server-side identity; do not trust submitted owner IDs.
- Validate inputs and constrain pagination, file size, URL targets, and bulk operation limits.
- Redact credentials, tokens, and sensitive personal data from logs and audit events.
- Make mutations idempotent when clients, providers, queues, or operators may retry them.

## Data requirements

Identify the owning entity and repository before changing persistence. Add indexes for measured access patterns, preserve tenant predicates, and ship schema changes through the approved migration flow. Define retention and export/deletion behavior for personal data.

## Contract verification

For each route, record method, path, request/response DTO, success/error status, role, tenant scope, and retry behavior. Test public, authorized, unauthorized, cross-tenant, duplicate, and dependency-failure cases. The source-level route list above is an inventory, not a complete API specification.

## Integration and system handoffs

Provider/event adapter candidates found in this package:

  - `CalendarMeetingServiceImpl.java`
  - `GoogleCalendarProvider.java`
  - `MicrosoftCalendarProvider.java`

### Boundary flow

1. Authenticate the caller or verify the inbound provider/event before loading protected state.
2. Check role, tenant, consent, and ownership before reading or mutating data.
3. Validate payload version, expected state, and idempotency before accepting side effects.
4. Persist business state with its audit, outbox, or checkpoint at the correct transaction boundary.
5. Invoke configured adapters with scoped credentials, bounded timeouts, and redacted diagnostics.
6. Return a safe result and correlation ID; make retryable failures recoverable without duplicate effects.

For inbound webhooks, verify signature and timestamp before persisting event ID and applying the domain transition. For outbound providers, retrieve credentials server-side and never return them to the browser.


## Request, security, and data flow

This flow shows how a typical operation in the Calendar feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

```mermaid
sequenceDiagram
    actor Caller
    participant API as Feature API
    participant Guard as Authentication and authorization
    participant Logic as Feature service
    participant Store as Feature data store
    Caller->>API: Submit validated feature request
    API->>Guard: Resolve identity, role, tenant, and scope
    Guard-->>API: Allow or reject
    API->>Logic: Execute feature rule
    Logic->>Store: Read or write within transaction
    Store-->>Logic: Persisted state or conflict
    Logic-->>API: Result DTO or domain error
    API-->>Caller: Status and safe response
```