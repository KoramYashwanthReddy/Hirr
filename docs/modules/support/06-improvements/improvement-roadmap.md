# Support enterprise-readiness improvement roadmap

The provisional source-level assessment is **5/10 overall for support** and **7/10 for the ticket module**. Ticket/audit/history/resolution persistence, lifecycle configuration persistence, and actor resolution compile with tests skipped. Database/runtime and test evidence is pending.

| Priority | Improvement | Verification gate |
|---|---|---|
| P0 | **Partially implemented:** ticket, guided creation, lifecycle, history, and priority controller paths now resolve a persisted actor; ticket audit writes reject absent actors. The chat WebSocket handler rejects principals without a `UserPrincipal`. Remaining chat REST/feedback defaults still need an inventory and removal. | Compile passed. Add/run negative tests proving unresolved identities cannot create/update tickets, post chat, or create audit events under another user ID. |
| P1 | Establish a complete authorization matrix for REST endpoints and WebSocket destinations, including public routes and resource/tenant scope. | Automated deny tests cover unauthenticated access, wrong role, wrong ticket owner, cross-company access, and wrong chat session. |
| P1 | Make resource/scope authorization dependencies mandatory and fail closed when ticket or assignment lookup fails. | Startup wiring checks and integration tests prove missing resources or lookup errors do not grant global access. |
| P1 | **Partially implemented:** support attachment scope is server-resolved, metadata uses the database, sensitive findings quarantine, and disabled/unavailable scanning fails closed. Consolidated schema and demo-record cleanup migration are added. | Run upload/download/delete/rescan tests for requester, assigned support user, global admin, wrong tenant, internal-note visibility, infected/sensitive files, scanner outage, DB failure cleanup, retention holds, and restart recovery. |
| P1 | Reconcile role/permission names across annotations, auth enums, role assignments, and permission registries. | Every protected route maps to a provisioned authority; unknown names fail CI or are explicitly documented. |
| P1 | **Partially implemented:** core tickets, ticket audits, history, resolution, status definitions, and allowed transitions use JPA repositories; lifecycle creation requires persisted actor/reason and records an audit row atomically, with versioned configuration entities. | Compile passed with tests skipped. Run clean-database install and sequential upgrade; verify restart recovery, atomic ticket/audit/history writes, concurrent resolution/configuration creates, lifecycle audit rollback, and schema parity. |
| P2 | Reduce support package sprawl with named domain ownership and stable contracts for tickets, scope, lifecycle, and audit events. | Dependency and ownership map reviewed; duplicate rules and cross-domain cycles are tracked and reduced. |
| P2 | Add operational readiness evidence for integrations, retries, incidents, privacy, and refunds. | Dashboards, alerts, runbooks, recovery checks, idempotency tests, and load results are linked from module docs. |
| P2 | Restore reliable CI evidence for support backend and frontend coverage. | Publish clean support-focused test results; track failures separately from unrelated repository-wide failures. |

## Current workflow risk map

```mermaid
flowchart TD
  P[Authenticated principal] --> I{Identity resolves?}
  I -->|yes| Z[Permission and tenant/resource checks]
  I -->|no| F[Remaining chat REST or feedback fallback paths]
  F --> N[Reject after remaining paths are hardened]
  Z -->|allow| D
  Z -->|deny| N[Reject request]
  D --> DB[Repository or external provider]
  DB --> O[Result and audit record]
```

The ticket request fallback paths were removed in the current change. Remaining support chat/feedback occurrences still need review; route reachability depends on security configuration and downstream checks.

## Exit criteria for raising the rating

- Identity fallback paths across support chat, feedback, and ticket routes are removed; audited actor IDs are verified by negative tests.
- Endpoint and WebSocket authorization is covered by positive and negative tests, including cross-tenant boundaries.
- Migration, ticket/history/lifecycle persistence, attachment, privacy, and refund behavior are verified in integration environments.
- Support test suites pass in CI and operational ownership/runbooks are documented.

Do not interpret this roadmap as completed work; it records recommendations from a static audit.
