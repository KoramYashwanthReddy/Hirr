# Architecture

## Runtime shape

The repository contains a Spring Boot application rooted at `src/main/java/com/hyrrapp/HyrrAppApplication.java`, a React/Vite/TypeScript frontend with static JavaScript authentication and feature pages under `frontend/`, and a separate Maven `services/` workspace containing service projects and templates. The existence of service projects does not establish that production traffic is split across them.

```mermaid
flowchart LR
  Browser[Browser: React landing and static app pages] -->|HTTP / JSON| App[Spring Boot application]
  App --> PG[(PostgreSQL)]
  App -. optional/configured .-> Redis[(Redis)]
  App --> Mail[SMTP integration]
  App --> Integrations[Integration adapters and webhooks]
  Services[services/ Maven projects] -. deployment topology not verified .-> App
```

## Evidence-backed stack

| Area | Repository evidence | Status |
|---|---|---|
| JVM/backend | Java 21; Spring Boot parent 4.1.1; Maven root `pom.xml` | Source verified |
| Persistence | Spring Data JPA, PostgreSQL driver, SQL schema initializer in `src/main/resources/application.yaml` | Config verified; runtime not run |
| Cache | Spring Data Redis dependency and optional Redis configuration | Config verified; use varies by module |
| Web/security | Spring MVC, Spring Security, JWT libraries, WebSocket dependency | Dependencies/config found |
| Frontend | React 19, React Router 7, TypeScript 5.7, Vite 6; plus static HTML/JS/CSS | Manifest/source verified |
| Build/deploy | Maven wrapper, Dockerfiles, Compose files, Nginx frontend config | Files found; deployment not run |

## Backend boundaries

`com.hyrrapp.modules` contains 46 top-level packages, including `telemetry` and `persistence`. The packages are documented as code boundaries in [module inventory](../modules/README.md). `common`, `config`, and `gateway` provide cross-cutting code outside those module packages. Package names are not proof of independent deployability.

## Data architecture

`application.yaml` configures PostgreSQL, SQL initialization from `classpath:db/schema.sql`, and Hibernate schema mode via `SPRING_JPA_HIBERNATE_DDL_AUTO` (default `update` in the checked-in config). The current static inventory contains 382 files under `src/main/resources/db/manual/` and five root versioned migration files. Counts are filename/text inventories, not proof of execution, ordering, idempotency, or schema correspondence. The root `pom.xml` currently includes Flyway dependencies, but runtime migration behavior still requires execution verification.

## Security architecture

`config/SecurityConfig.java` enables method security, stateless sessions, JWT and API-key filters, CORS, rate limiting, tenant context, internal-service checks, header sanitation, and a terminal authenticated-request rule. CSRF is disabled. Method and route rules coexist with custom bean checks; their effective coverage has not been exhaustively tested. See [security findings](../audits/security.md).

For authenticated core HTTP requests, `TenantContextFilter` removes company-role authorities inherited from other memberships. When a request selects a company, it adds only the role returned by `TenantAuthorizationService` for that active membership. Without a verified company, Spring Security receives no company-role authority for the request. This protects authority-based URL and method checks; domain code that reads persisted `User.role` or applies its own role logic still requires separate tenant-aware review. `TenantScopedAuthoritiesTest` covers the request-local authority boundary; a full application-context integration run remains blocked by duplicate support-chat repository beans in the current checkout.

## System request flow

```mermaid
sequenceDiagram
  actor U as User
  participant F as Frontend
  participant S as Spring Security filters
  participant C as REST controller
  participant B as Service/business logic
  participant R as Spring Data repository
  participant D as PostgreSQL
  U->>F: Interact with page or form
  F->>S: HTTP request with applicable credential
  S->>S: Authentication and route/method checks
  S->>C: Continue when filters permit
  C->>B: Validate request and invoke operation
  B->>R: Read/write through repository
  R->>D: SQL operation
  D-->>R: Result or persistence error
  R-->>B: Entity/result
  B-->>C: DTO/result or exception
  C-->>F: HTTP response
```

The diagram is a structural summary; individual endpoints may omit or add steps.

## Editable UML

- [Component overview](component-overview.puml)
- [Request sequence](request-sequence.puml)
