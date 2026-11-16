# Support ticket module

## Scope

This module owns ticket creation, requester and agent views, classification, priority/severity, lifecycle transitions, ticket history, resolution records, and guided creation. Main source: `src/main/java/com/hyrrapp/modules/support/ticket/`.

## Current source-level flow

```mermaid
flowchart TD
  U[Authenticated caller] --> C[Ticket or lifecycle controller]
  C --> R[TicketActorResolver: persisted user lookup]
  R -->|missing or unresolved identity| D[Reject request]
  R -->|persisted actor| P[Permission and ownership/scope checks]
  P -->|denied| D
  P -->|allowed| S[Ticket service]
  S --> T[PostgreSQL support_tickets via JPA repository]
  S --> A[PostgreSQL support_ticket_audits via JPA repository]
  S --> H[TicketHistoryService: PostgreSQL history and resolution repositories]
  S --> O[Ticket DTO response]
```

This flow describes the reviewed source paths. It does not establish behavior of every deployment filter, data store, or support integration.

## Lifecycle configuration flow

```mermaid
sequenceDiagram
  participant Admin as Support admin
  participant API as TicketLifecycleController
  participant Svc as TicketLifecycleService
  participant DB as PostgreSQL lifecycle tables
  Admin->>API: POST definition with change reason
  API->>API: Role authorization and persisted actor resolution
  API->>Svc: Validate actor, reason, and lifecycle rule
  Svc->>DB: Save versioned definition
  Svc->>DB: Append actor-attributed audit record
  Svc->>DB: Commit both writes atomically
  Svc-->>API: Persisted DTO
  API-->>Admin: 201 Created
  Note over Svc,DB: Reads and transition validation reload persisted rules
```

The source exposes `GET /api/v1/support/lifecycle/statuses`, `GET /transitions`, admin-gated `POST /statuses` and `POST /transitions`, and paged admin-only `GET /configuration-audits`. Mutation requests require a change reason; the controller resolves the actor through `TicketActorResolver`. Each config row has an optimistic version, database uniqueness constraints reject duplicate keys across instances, and the service writes an append-only application audit row in the same transaction as the configuration insert. Later rule reads refresh persisted configuration across instances. The application provides no audit update/delete route.

## HTTP surface observed in controllers

| Route group | Purpose |
|---|---|
| `/api/v1/support/tickets` | Create tickets, requester/agent lists, ticket lookup, classification update, transitions, and ticket audit reads. |
| `/api/v1/support/ticket-requests` | Guided form configuration, dynamic fields, and guided submission with idempotency key support. |
| `/api/v1/support/lifecycle` | Status/transition definitions and ticket transition operations. |
| `/api/v1/support/priority-classification` | Priority options/recommendations, ticket reclassification, and admin-managed definitions. |
| `/api/v1/support/tickets/{reference}` | Customer lifecycle options, reopen/cancel/follow-up, and resolution confirmations. |
| `/api/v1/support/tickets/{reference}/history` and `/resolution` | Ticket history and resolution records. |

Exact methods, DTOs, role policies, and response/error schemas are defined by the controller method declarations; they were not exhaustively contract-tested in this change.

## Durable-storage change and remaining gaps

- Added JPA entities and repositories for `support_tickets`, `support_ticket_audits`, `support_ticket_history`, and `support_ticket_resolutions`. Normal Spring wiring uses the repositories; the legacy in-memory fallback remains reachable only when the history service is constructed outside normal Spring wiring.
- Ticket creation, classification changes, lifecycle transitions, activity history, and resolution writes now use PostgreSQL repositories and service transactions. History timeline reads are database-paged; resolution versions are serialized using a pessimistic ticket-row lock.
- Entity versioning and explicit version comparison reject stale writes. Public references retain a unique database constraint, and audit IDs use random UUID-backed values to avoid multi-instance counter collisions.
- `db/schema.sql` includes the base tables and compatibility `ALTER TABLE` statements. `db/manual/V296_1__durable_support_ticket_storage.sql` records the same schema contract for the manual migration process.
- History and resolution tables are included in `db/schema.sql` and manual migration `db/manual/V296_1__durable_support_ticket_storage.sql`; actor columns allow system-generated events without fabricated user identities. The `@PostConstruct` startup path no longer invokes sample history seeding. The old seed helper and non-Spring in-memory fallback remain in source and should be removed after direct-construction test usages are migrated.
- Ticket service methods now allow history repository failures to propagate so the surrounding transaction can roll back coupled ticket/audit/history writes. Actual transaction behavior still depends on Spring proxying and the configured database transaction manager and has not been verified against a live database.
- Database paging covers requester and agent queues. The legacy all-ticket read and unpaged audit endpoint can still return large result sets and should be given explicit paging contracts.
- Schema init/migration execution against a clean and upgraded PostgreSQL database has not been run in this task. Manual migration ordering and production JPA validation still need environment verification.

**Persistence aspect rating: 8/10, source-level and provisional.** Ticket, audit, history, and resolution persistence, paging for history and agent/requester queues, optimistic ticket versioning, and row-lock-based resolution versioning are implemented in source. It is not 10/10: clean-install/upgrade migration behavior, real database transaction atomicity/concurrency, retry behavior, and operational backup/retention are not verified; all-ticket and audit reads still lack bounded paging.

**Ticket module overall: 7/10, provisional.** Durable ticket, audit, history, and resolution stores are implemented, and lifecycle configuration is repository-backed with actor-attributed change auditing. The module still has legacy non-Spring fallbacks, unresolved access-policy verification, and missing database/runtime evidence.

**Lifecycle configuration aspect: 8/10, provisional.** Status/transition rules are repository-backed; creation requires persisted actor identity and reason, config rows are versioned, and creation plus actor-attributed audit event is transactional. The audit is paged for administrators. It is not 10/10 because the `V296_3` migration, multi-node conflict behavior, audit rollback, and restart recovery have not been exercised against PostgreSQL; database-level append-only permissions and audit retention/archival are not configured here.

## Changes made

- Added a shared `TicketActorResolver` that requires an authenticated principal linked to a persisted user. For `UserPrincipal`, it resolves by immutable user ID; for other authenticated principals it resolves by canonical authentication name. Missing users are rejected.
- Removed fixed user IDs and synthetic support/candidate email fallbacks from ticket, guided creation, lifecycle, history, and priority controller paths.
- Added actor validation to guided creation and core ticket creation services so callers cannot bypass the controller and submit an invented identity.
- Made ticket audit writes reject missing actor IDs/emails instead of recording actor ID `0` or a fabricated system user.
- Removed the history service's synthetic ticket response when its ticket authorization dependency is absent. Missing dependency now fails closed.
- Added an authenticated-principal guard to ticket lifecycle mutation controller methods and rejected WebSocket chat senders that do not carry a `UserPrincipal` with a user ID and email.

## Previous assessment snapshot

The initial assessment below predates the repository-backed ticket, history, resolution, and lifecycle configuration work documented above. Its 5/10 score and memory-store findings are historical and are superseded by the current provisional scores above.

The selected actor-attribution control is **hardened in source, awaiting compilation and negative-test evidence**. No 10/10 claim is made before verification.

## Verification status

- Static scan: fixed-ID actor fallbacks and synthetic candidate/admin emails were removed from the reviewed request actor-resolution paths in ticket, guided creation, lifecycle, history, and priority controllers/services. Hard-coded sample actors remain in a legacy history seed helper, but normal startup no longer calls it; remove the dead helper and in-memory fallback after direct-construction test usages are migrated.
- Existing ticket test inventory: 18 test files; not executed in this change.
- Compile: `mvnw.cmd -q -DskipTests -Dmaven.repo.local=C:\Users\koram\.m2\repository compile` completed successfully for the ticket, lifecycle persistence, and lifecycle configuration audit/version changes. Tests were skipped.
- No database, browser, WebSocket broker, or external integration was started.

## Required work before enterprise sign-off

1. Remove the legacy history/resolution in-memory fallback and seed helper; verify lifecycle audit/versioning on PostgreSQL, then define durable event/outbox behavior for external side effects.
2. Add persistence integration coverage for clean install/upgrade, atomic ticket-plus-audit writes, concurrent transitions/version conflicts, restart recovery, and idempotent creation.
3. Run the existing ticket suite and add negative tests for unresolved principal IDs, principal/email mismatch, unauthorized owner, cross-company access, mutation scope, and actor IDs in audit/history.
4. Page the legacy all-ticket and audit reads; load-test requester/agent queues and summary metrics.
5. Verify WebSocket session ownership, forwarded-IP trust configuration, and all endpoint rules against deployed security configuration.
6. Document backup, retention, deletion, monitoring, SLOs, and incident recovery, then conduct load and security testing.
