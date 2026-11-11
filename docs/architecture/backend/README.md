# Backend architecture

## Current structure

The repository has a Spring Boot core application in `src/main/java` and a separate multi-project Maven reactor under `services/`. The reactor declares a gateway, shared common library, and domain services. A service project existing in source does not prove that production traffic is routed to it or that its data is isolated.

Core business domains live under `com.hyrrapp.modules`; shared configuration, tenant context, and cross-cutting services live under `com.hyrrapp.config` and `com.hyrrapp.common`.

## Request and dependency view

```mermaid
flowchart LR
    Client[Browser or API client] --> Gateway[Configured ingress]
    Gateway --> Core[Core backend]
    Gateway --> Services[Domain services]
    Core --> DB[(PostgreSQL)]
    Services --> DB
    Core --> Cache[(Redis)]
    Core --> Providers[Email, calendar, payments, OAuth, ATS]
```

See [system context](../system-context.md) for trust boundaries, [end-to-end application flow](../application-flow.md) for cross-feature journeys, and [integration flows](../integration-flows.md) for provider lifecycles. Route ownership must be verified against compose/deployment files and the active gateway configuration.

## Domain implementation

Most domains use controllers, DTOs, services, repositories, entities, and policies. Keep controllers thin, validate request DTOs, enforce authorization server-side, and apply tenant predicates close to data access. Avoid cross-domain writes that bypass the owning service/repository.

## Persistence and migrations

The core configuration uses Hibernate validation and initializes `classpath:db/schema.sql`; manually applied versioned SQL lives under `src/main/resources/db/manual`. Confirm the production migration mechanism before changing schema behavior. Every change must support rolling deployment and have a tested upgrade path.

## Security boundaries

- Spring Security and method security are configured in `src/main/java/com/hyrrapp/config/SecurityConfig.java`.
- Internal calls require environment-provided credentials and trusted caller checks.
- Tenant identity must come from verified authentication and server-side membership.
- Provider and webhook credentials stay server-side and out of logs.
- Verify webhook authenticity, freshness, and replay/idempotency before mutation.

See [API and security standards](../../standards/api-and-security.md) and [the audit](../../audits/codebase-audit.md).
Follow the [end-to-end application flow](../application-flow.md) for multi-domain user journeys and [integration flows](../integration-flows.md) for provider boundaries.

## Adding a capability

Identify the owner, define the API and authorization contract, add a migration, test authorized/unauthorized/cross-tenant/duplicate/failure cases, update observability, and update the feature's five docs.
