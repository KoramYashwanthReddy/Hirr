# Current and Target Architecture Decision

**Decision date:** 2026-10-22  
**Current classification:** Level A — modular monolithic application.  
**Production recommendation:** NOT FULLY VERIFIABLE; do not interpret repository evidence as production approval.

## Current architecture

The repository builds one Spring Boot application from a single Maven project. It has one application entry point, one executable JAR/container, one shared Spring/JPA runtime, one configured PostgreSQL datasource and a shared Redis configuration. Business packages provide useful source organization, but there are no independently buildable/deployable domain services or gateway runtime evidenced in the deployment files. Static role-specific frontends ship with the backend.

The code includes scheduled/background work and persisted outbox/inbox and webhook recovery concepts. These are internal implementation mechanisms; source presence does not demonstrate independent consumers, durable broker delivery, failure isolation or production recovery.

The repository also has an in-process gateway with remote forwarding support and an `InternalServiceEndpointResolver` that uses configured URLs or platform DNS naming; default gateway routes still target the local application and no remote business service is deployed. `EnterpriseEventBus` provides local async/post-commit dispatch, and `DefaultSagaCoordinator` persists saga state and recovery leases. These are real foundations, but the outbox currently dispatches into local Spring listeners/webhook delivery and the company onboarding saga is not started by the normal onboarding entry point. They do not establish a distributed deployment. The focused communication/event/saga tests passed 65/65 against the H2 test profile.

## Decision

Retain a modular monolith as the supported target for the current evidence. Do not begin broad service extraction until an identified operational need and measured boundary justify its cost. This preserves simple local transactions and avoids adding network, deployment, data replication and on-call failure modes before service ownership is defined.

## Target boundaries and ownership

First define module-level ownership inside the existing runtime. Keep tightly coupled workflows together until verified transaction and authorization boundaries support a split:

- Identity and access policy, including token/session lifecycle.
- Company membership and tenant authorization.
- Jobs and company quota/visibility policy.
- Applications and status history.
- Interviews and calendar synchronization.
- Billing, payments, subscriptions and entitlements.

Notification/webhook delivery or recommendation computation may be evaluated as a first extraction only after dependency mapping shows they can own data, enforce authorization and run independently. These are candidates, not commitments.

## Communication and data rules

- Keep in-process calls and local transactions while modules share one deployable unit.
- For a future extraction, define versioned HTTP/event contracts, authentication and tenant context propagation, timeouts, bounded retries, idempotency, observability, and compatibility/rollback requirements before implementation.
- Establish a single writer and explicit ownership for every table before creating a service database. Do not allow a new service to write another domain's tables.
- Preserve existing API routes and response formats at the edge during any future migration.
- Use the existing PostgreSQL and Redis only with explicitly documented ownership and key/failure semantics. Add a broker only when durable cross-process delivery requirements warrant it.

## Deployment and operational requirements

The current supported deployment shape is one backend artifact with PostgreSQL and Redis dependencies. Compose now requires the database password, JWT secret and internal service key rather than providing production-profile static defaults. Compose is a development/deployment definition, not evidence of a production rollout. Before production approval, verify secrets management, image build, migrations, health behavior, backups/restore, monitoring, alerting, capacity, security tests and rollback in the intended environment.

An extracted service must have its own artifact, configuration, health checks, deployment and rollback, data ownership, contract and integration tests, service identity, metrics/logs/traces, and operational owner. No such independent service is established by the current repository evidence.

## Gaps and trade-offs

The shared database and broad domain graph limit independent deployment and scaling. Manually named SQL scripts need an ordered, checksum-aware migration process and verified backup/restore before schema ownership changes. Cross-module authorization, event delivery, external integrations, Redis outage behavior, and frontend/API compatibility need executed tests. No workload or incident data establishes that microservice operational costs are presently justified.

The modular-monolith decision favors current transaction simplicity and deployment reliability while leaving clean module boundaries available for measured, gradual extraction. Revisit only with a concrete scaling, release-independence or fault-isolation need and an evidence-backed ownership plan.
