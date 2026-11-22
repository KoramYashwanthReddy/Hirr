# Support system codebase audit

## Follow-up verification — chat identity and participant access (2026-11-21)

The chat controller no longer substitutes a fixed user ID or synthetic email. HTTP chat actors must resolve to an active persisted user, and the principal email must match the stored account. Chat reads and mutations enforce customer ownership or assigned-agent participation in the service. WebSocket messages reject missing identities; private chat topic subscriptions are limited to participants, and the chat queue topic requires a support role. Startup no longer injects catalog demo sessions into live chat.

Focused verification passed 21 tests across the chat service, HTTP identity, WebSocket subscription authorization, and shared WebSocket interceptor test classes. This verifies the source-level identity and participant-access controls in the test environment. It does not make live chat production-ready: sessions and messages remain in process memory, queue access is global to support roles, and PostgreSQL/shared-storage, tenant-scope, multi-instance, and runtime WebSocket deployment behavior still require implementation or verification.

**Assessment:** 5/10 enterprise readiness (substantial feature breadth; not yet demonstrated as production-grade enterprise software).

**Confidence:** Medium for the source-level findings below; low for operational behavior because no live environment was available. This is a static audit of the support package inventory and targeted traces of ticket creation/access/lifecycle, authorization, knowledge reading, chat, attachments, privacy, and refund execution. The package contains 2,432 Java files across 61 subdomains, so this report does not claim line-by-line behavioral verification of every class.

## Rating by area

| Area | Rating | Evidence-based assessment |
|---|---:|---|
| Product capability and breadth | 8/10 | 61 subdomains cover tickets, routing, SLAs, knowledge, chat, privacy, billing, incidents, automation, and analytics. Breadth is clear; completeness and operational quality are not established by package names. |
| Architecture and maintainability | 5/10 | The package is unusually large: 167 controllers, 221 service-named files, 280 repositories, 280 entity-named files, and 1,152 DTO-named files. This indicates high change surface and likely ownership/testing burden. Domain boundaries and runtime dependencies need validation. |
| Authorization and tenant isolation | 5/10 | Positive: method security is enabled, many controllers use permission expressions, and `SupportSecurityEvaluator` implements resource-level ticket checks and company-scope checks. Concerns: ten controllers lack literal method/controller role annotations; this can be intentional for public/authenticated routes, but needs an endpoint-by-endpoint policy map. Optional ticket-service injection causes ticket checks to fall back to a global permission when unavailable. Role strings include `CANDIDATE` and `SUPPORT_SUPERVISOR`, absent from the global auth role enum. |
| Identity and audit integrity | 3/10 | `SupportTicketController` substitutes user ID `2` or `1` when an authenticated email cannot be resolved, and uses a hard-coded admin email when authentication is null. `TicketLifecycleMutationController` similarly defaults to `candidate@hirrapp.com` and user ID `2`; chat defaults user ID to `2` for principals not represented as `UserPrincipal`. These paths can misattribute ticket actions and audit records. Remove synthetic actor fallbacks and reject unresolved identities. |
| Data and migration governance | 4/10 | 49 SQL filenames match support-related migration naming. Repository-level inventory did not establish that every migration is applied in order or matches entity mappings. Verify the actual migration runner, schema parity, rollback/forward-fix policy, and clean-database bootstrap. |
| Testing and verification evidence | 4/10 | Static inventory found support tests, but this audit did not execute them. Prior repository verification recorded 3,844 frontend tests with 1,748 failures; that suite is repository-wide and does not attribute all failures to support. Maven main compilation completed previously, but test-source compilation was interrupted; no passing support test run is evidenced here. |
| Operations and resilience | 5/10 | The package includes operational domains (incidents, retries, integrations, analytics), but static source inspection cannot establish production observability, alert coverage, recovery objectives, load behavior, or runbook quality. |

## Confirmed source observations

### Ticket identity and attribution

`SupportTicketController` uses `resolveEmail(authentication)` and falls back to `admin.support@hyrrapp.com`; unresolved users map to hard-coded IDs (`2L` on common read/create paths and `1L` on classification). `TicketLifecycleMutationController` uses a candidate email fallback when authentication is absent and substitutes `2L` when no user record is found. `SupportChatWebSocketController` starts with user ID `2L` and only replaces it when the principal is a `UserPrincipal`. These are confirmed fallbacks in source, not proof that the deployed security chain permits anonymous requests. Regardless, unresolved authenticated identities must not become another account's actor identity.

The ticket controller trusts the first `X-Forwarded-For` value for audit attribution without showing trusted-proxy validation in that controller. Confirm that ingress strips client-supplied forwarding headers and injects its own; otherwise the recorded address is not reliable evidence.

### Authorization and scope

`SupportSecurityEvaluator` denies when there is no `UserPrincipal`, grants platform admin roles broad support access, applies an auditor mutation guard, and checks requester ownership and company scope for ticket resources when the ticket service is available. For missing tickets, several checks return `true` to allow the downstream service to return a consistent 404; preserve this only if downstream behavior cannot disclose or mutate a missing resource.

The evaluator's ticket, identity, and team service dependencies are optional. If `ticketService` is absent, `canAccessTicket` and `canModifyTicket` rely on a global permission check rather than resource ownership/company scope. Confirm production bean wiring and fail closed if resource data cannot be loaded. Scope resolution loads active assignments and scans them for a user; confirm tenant filtering, performance, and deterministic behavior when users have multiple assignments.

Several routes rely on global URL matchers or service-level authorization instead of annotations. Absence of a controller annotation is a review flag, not by itself proof of a vulnerability. The WebSocket handler rejects a null principal, but its source does not itself verify that the authenticated sender belongs to the requested chat session; confirm that `SupportChatService.postMessage` performs that ownership check and that the STOMP inbound channel is authenticated and destination-authorized.

### Ticket lifecycle and module boundaries

The initial audit found that the lifecycle service loaded a classpath JSON catalog into in-memory maps. Follow-ups added repository-backed status/transition definitions, version columns, required admin change reasons, persisted actor resolution, atomic configuration-plus-audit writes, and a paged admin audit endpoint. Manual migration `V296_3` and consolidated schema definitions are present. PostgreSQL migration execution, cross-instance unique-conflict behavior, audit rollback, and restart recovery have not been tested; database-level append-only controls and archival remain operational tasks.

The large number of adjacent support subdomains and parallel DTO/service/entity layers increases the risk of duplicated rules and inconsistent endpoint contracts. Establish explicit module ownership and shared contracts for ticket identity, scope, lifecycle, and audit events.

### Attachments, privacy, and billing

The attachment flow was traced and hardened in a follow-up. It validates caller identity, ticket access, upload extension/size/visibility, loads metadata from the repository, verifies the ticket and server-resolved support company scope for attachment-ID routes, and checks `AVAILABLE + PASSED + CLEAN` before download. Disabled, unavailable, or failed scanning now fails closed; sensitive-data findings are quarantined; downloads verify SHA-256 and send `nosniff`. Startup no longer creates sample attachment files, and three placeholder database records are removed by manual migration `V296_2`. Remaining gaps include unverified scope-resolution behavior, separate filesystem and database failure windows, local-only storage, missing actor-attributed immutable attachment event history, and absent integration/runtime evidence.

Privacy lifecycle operations use distinct permission expressions for submission, viewing, review, processing, discovery, retention, and execution. Refund execution is guarded by `canExecuteRefund()`. These are useful control points, but the reviewer did not verify the underlying transactional side effects, segregation of duties, provider idempotency, or immutable audit evidence.

## Visual workflow: current source-level path

```mermaid
flowchart LR
  U[User or support agent] --> C[Support REST controller]
  C --> A[Method permission expression]
  A --> E[SupportSecurityEvaluator]
  E --> S[Permission service and optional scope/resource lookup]
  S -->|allow| D[Domain service]
  S -->|deny| X[Access denied]
  D --> R[Repository / external integration]
  R --> D
  D --> C
  C --> U
  I[Identity lookup failure] -. fallback actor ID/email .-> D
  W[Chat WebSocket] --> WS[Chat service]
  WS -. session ownership must be verified .-> R
```

Dashed paths mark confirmed risk/verification points, not proof of an exploitable deployed route. The actual URL filter chain, service checks, transaction behavior, storage controls, and runtime configuration need environment-level confirmation.

## Enterprise-readiness decision

The source shows serious investment in support capabilities and authorization concepts, but enterprise readiness requires consistent enforcement and verified operation, not only a large module surface. The confirmed identity fallbacks alone prevent a higher rating because actor attribution and ownership can become ambiguous. Optional resource-security dependencies, role vocabulary drift, lifecycle persistence questions, and missing runtime/test evidence keep this at **5/10**. This is a codebase readiness score, not a compliance certification or a claim about deployed production incidents.

## Priority actions

1. Remove fallback actor IDs/emails from ticket, lifecycle, chat, and feedback paths; require a resolvable principal and persist its immutable user ID.
2. Build an endpoint matrix for all support HTTP and WebSocket destinations: authentication, role/permission, resource ownership, tenant scope, and public access rationale. Add deny tests for cross-tenant and mismatched-session access.
3. Make resource authorization dependencies mandatory in production; fail closed if ticket/scope lookup is unavailable. Resolve scopes with tenant-filtered queries and explicit behavior for multiple assignments.
4. Verify the chat STOMP security chain and session ownership checks; run attachment scope, quarantine/scanning, visibility, retention, deletion, and storage recovery integration checks against the hardened source paths.
5. Reconcile role strings and permission registry sources with provisioned authorities; remove aliases that do not map to live roles or document their provisioning contract.
6. Verify lifecycle configuration and audit persistence from clean and upgraded databases, confirm concurrent create conflicts and audit rollback, then define DB-level append-only controls, archival, and upgrade/rollback procedures.
7. Run the backend support test suite and focused frontend tests in CI, publish passing/failing totals, and add coverage for identity resolution, IDOR/tenant boundaries, WebSocket ownership, privacy approvals, and refund idempotency.
8. Add operational evidence: service-level objectives, dashboards/alerts, retry/dead-letter procedures, incident runbooks, backup/restore checks, and load tests for ticket search, scope resolution, and attachment download.

## Audit limits

No tests, application startup, database migration, browser workflow, load/security scan, or external integration was executed for this assessment. Findings marked “verify” require those checks before they can be classified as confirmed runtime defects. Source inventory counts are repository-wide counts as of this checkout and may include generated or legacy classes.

## Subdomain-by-subdomain assessment

These are **provisional source-evidence scores**, not claims that each module's behavior was exhaustively reviewed. Inventory counts and explicit controller annotations are static signals only: an annotation is not proof that its policy is correct, and missing annotation is not proof of an exposed route (the security filter chain or service may enforce it). Scores reflect inspected risk signals, test evidence by file count, and domain criticality. Low-confidence rows require targeted service, persistence, API, and runtime review before treating the score as a quality verdict.

| Subdomain | Java files | Controller files | Test files | Controllers with explicit method/class auth | Provisional score | Review note |
|---|---:|---:|---:|---:|---:|---|
| admin | 12 | 1 | 1 | 1/1 | 5/10 | Small surface; single test file is limited evidence. |
| agent | 6 | 1 | 2 | 1/1 | 6/10 | Small, comparatively test-dense surface. |
| ai | 64 | 3 | 2 | 3/3 | 5/10 | AI use requires data access, output-safety, and human-oversight review. |
| analytics | 96 | 6 | 6 | 6/6 | 6/10 | Better inventory-level test density; verify tenant filters and aggregation access. |
| architecture | 9 | 1 | 2 | 1/1 | 6/10 | Small governance-oriented surface; runtime impact unverified. |
| assignment | 10 | 2 | 2 | 2/2 | 6/10 | Small surface and explicit controller security markers. |
| attachment | 32 | 2 | 6 | 2/2 | 7/10 | Source paths now fail closed on scan gaps, use persisted metadata, and resolve support scope server-side; isolation, migration, scanner, and storage behavior still need runtime proof. |
| audit | 41 | 2 | 3 | 2/2 | 5/10 | Audit immutability, completeness, and tamper resistance not verified. |
| authorization | 14 | 1 | 4 | 1/1 | 6/10 | Strong conceptual controls seen in evaluator/registry; role drift and optional resource-service fallback remain. |
| automation | 49 | 1 | 2 | 1/1 | 5/10 | Verify rule authorization, idempotency, retries, and loop prevention. |
| billing | 201 | 19 | 5 | 19/19 | 5/10 | Large, sensitive domain with relatively little test-file evidence; refund idempotency and approval separation unverified. |
| build | 9 | 1 | 2 | 1/1 | 5/10 | Governance/build metadata does not establish deploy reproducibility. |
| businesshours | 17 | 1 | 0 | 1/1 | 4/10 | No matching test files found in this subdomain's test directory. |
| chat | 15 | 2 | 1 | 1/2 | 4/10 | Fixed actor fallback observed; verify WebSocket authentication and session ownership. |
| config | 9 | 1 | 2 | 1/1 | 5/10 | Small surface; secure configuration/secrets handling not established here. |
| contracts | 7 | 1 | 2 | 1/1 | 5/10 | Contract versioning and compatibility policy not verified. |
| conversation | 7 | 1 | 3 | 1/1 | 6/10 | Small surface with several test files; content access policy still needs review. |
| copilot | 34 | 1 | 1 | 1/1 | 4/10 | AI-assisted workflow has limited test inventory; privacy, safety, and review controls need evidence. |
| customer | 17 | 2 | 5 | 2/2 | 6/10 | Good test-file density by inventory; customer ownership boundaries need adversarial tests. |
| delivery | 21 | 2 | 3 | 2/2 | 5/10 | Delivery/notification guarantees and retry behavior not verified. |
| department | 10 | 1 | 1 | 1/1 | 5/10 | Small scope; tenant and hierarchy rules need confirmation. |
| deployment | 8 | 1 | 2 | 1/1 | 5/10 | Files indicate deployment concerns; actual rollout/rollback evidence is absent. |
| discovery | 9 | 1 | 2 | 1/1 | 5/10 | Confirm public/authenticated discovery behavior and data exposure. |
| email | 9 | 1 | 1 | 1/1 | 5/10 | Verify inbound spoofing controls, parsing limits, and delivery failure handling. |
| escalation | 18 | 2 | 2 | 2/2 | 5/10 | Escalation policies and deadline behavior need integration tests. |
| events | 7 | 1 | 2 | 1/1 | 5/10 | Event delivery ordering, duplication, and replay guarantees not assessed. |
| experience | 52 | 1 | 1 | 1/1 | 4/10 | Broad UI/experience surface with low matching test-file count. |
| gateway | 8 | 1 | 2 | 1/1 | 5/10 | Verify route filters, throttling, and trust boundaries in deployed config. |
| governance | 8 | 1 | 2 | 1/1 | 5/10 | Documentation/process presence does not demonstrate enforcement. |
| identity | 17 | 1 | 4 | 1/1 | 5/10 | Assignment authorization and principal/user identity consistency need deeper tests. |
| identityresolution | 16 | 1 | 1 | 1/1 | 4/10 | Identity matching can merge records incorrectly; limited test-file inventory. |
| improvement | 58 | 1 | 1 | 1/1 | 4/10 | Improvement/governance surface is not itself evidence that remediation is tracked and verified. |
| incident | 252 | 20 | 5 | 16/20 | 4/10 | Largest critical surface; four controller-like files lack literal auth annotations and need policy tracing. |
| integration | 42 | 1 | 1 | 1/1 | 4/10 | Provider isolation, retries, and secret handling unverified. |
| job | 38 | 1 | 1 | 1/1 | 4/10 | Job idempotency, concurrency, backoff, and dead-letter behavior not verified. |
| knowledge | 94 | 8 | 5 | 5/8 | 5/10 | Three controller-like files lack literal auth annotations; published article routes may be public by design, but role/content policy needs review. |
| manager | 17 | 1 | 1 | 1/1 | 4/10 | Small test inventory; manager actions and scope restrictions need policy-level review. |
| matrix | 8 | 1 | 2 | 1/1 | 5/10 | Small scope; configuration consistency and persistence not verified. |
| migration | 8 | 1 | 2 | 1/1 | 5/10 | 49 support-named SQL files overall; execution ordering and clean install need verification. |
| monitoring | 33 | 1 | 1 | 1/1 | 4/10 | Monitoring code does not establish alert coverage or SLOs; tests are sparse by inventory. |
| notes | 6 | 1 | 3 | 1/1 | 6/10 | Small, test-dense surface; verify internal-note visibility separation. |
| notification | 39 | 1 | 1 | 1/1 | 4/10 | Delivery retries, preference enforcement, and sensitive-data leakage need tests. |
| omnichannel | 31 | 1 | 1 | 1/1 | 4/10 | Channel identity mapping and cross-channel authorization need review. |
| persistence | 7 | 1 | 2 | 1/1 | 5/10 | Small surface; transaction boundaries and schema parity not established. |
| privacy | 27 | 1 | 1 | 1/1 | 4/10 | Permission-specific controller controls are present; request verification, deletion, and retention outcomes need integration evidence. |
| quality | 58 | 1 | 1 | 1/1 | 4/10 | Quality workflow behavior and segregation of duties need test evidence. |
| queue | 18 | 2 | 3 | 2/2 | 6/10 | Reasonable test-file density; verify fairness, scope, and concurrency under load. |
| reply | 37 | 2 | 4 | 2/2 | 6/10 | Useful test inventory; template permissions and outbound-content safety still need review. |
| requirements | 24 | 1 | 2 | 1/1 | 5/10 | Requirements artifacts exist; traceability to tested runtime behavior not established. |
| security | 86 | 3 | 3 | 3/3 | 4/10 | Module boundaries and checks need adversarial review; annotation presence does not prove policy correctness. |
| selfservice | 39 | 3 | 2 | 2/3 | 4/10 | One controller-like file lacks literal auth annotation; public access and ticket ownership need tracing. |
| sla | 77 | 7 | 8 | 7/7 | 6/10 | Good test-file count by inventory; timer correctness, timezone handling, and pause/resume semantics still need runtime checks. |
| team | 18 | 1 | 4 | 1/1 | 6/10 | Relatively test-dense; cross-company membership invariants need negative tests. |
| technical | 202 | 11 | 5 | 11/11 | 4/10 | Large domain with relatively sparse test-file inventory; reliability and data-integrity paths need deeper review. |
| tenant | 12 | 1 | 2 | 1/1 | 5/10 | Tenant concepts exist; end-to-end isolation across repositories and jobs not demonstrated. |
| ticket | 70 | 7 | 18 | 6/7 | 7/10 | Actor fallbacks were removed from reviewed request paths; ticket, audit, history, and resolution repositories are implemented, while database migration, transaction, and authorization verification remain pending. |
| triage | 27 | 1 | 1 | 1/1 | 4/10 | Classification/routing correctness and model/rule explainability not verified. |
| trustsafety | 190 | 16 | 5 | 16/16 | 5/10 | Sensitive, large domain; explicit annotation signals exist, but decision correctness, appeal/auditability, and test depth need evidence. |
| verification | 13 | 1 | 2 | 1/1 | 5/10 | Verification flows need replay/expiry and identity-proofing tests. |
| workflow | 25 | 2 | 1 | 2/2 | 5/10 | Explicit security markers; workflow state persistence and duplicate-event handling unverified. |
| workload | 44 | 5 | 5 | 5/5 | 6/10 | Good inventory-level test density; assignment fairness and race behavior need load/concurrency tests. |

The support subdomain scores are not averaged into the overall score: a simple average would conceal critical cross-cutting identity, tenant-isolation, migration, and runtime-verification risks. The overall 5/10 reflects those shared risks and the absence of passing current test/runtime evidence.

### Follow-up change: ticket actor attribution

After the inventory above, ticket request actor resolution was hardened in `src/main/java/com/hyrrapp/modules/support/ticket/`. A shared resolver now maps an authenticated `UserPrincipal` by persisted user ID, maps other authenticated principals by canonical name, and rejects missing/unlinked users. Ticket, guided creation, lifecycle, history, and priority controllers use it; creation/audit services reject missing actor identity rather than inventing IDs. Ticket lifecycle mutation methods now require authentication. The chat WebSocket sender also rejects principals without a persisted `UserPrincipal` identity.

Actor-attribution and persistence follow-ups add JPA storage for tickets, audits, timelines, resolutions, status definitions, and lifecycle transitions; history reads are paged, ticket versions are optimistic-locked, and resolution version allocation locks its parent ticket. The consolidated schema includes these tables; the history/resolution migration is documented in `V296_1`, while lifecycle tables are present in the earlier `V240_1` migration. Normal history startup no longer invokes demo seeding. Current source compiles with tests skipped; migration execution, multi-instance concurrency, and runtime transaction behavior remain unverified. Ticket module score is provisionally 7/10 based on source review and compile evidence. See [ticket module assessment](../ticket/README.md).
