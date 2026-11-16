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

`com.hyrrapp.modules` contains 43 top-level packages. The packages are documented as code boundaries in [module inventory](../modules/README.md). `common`, `config`, and `gateway` provide cross-cutting code outside those module packages. Package names are not proof of independent deployability.

## Data architecture

`application.yaml` configures PostgreSQL, SQL initialization from `classpath:db/schema.sql`, and Hibernate schema mode via `SPRING_JPA_HIBERNATE_DDL_AUTO` (default `update` in the checked-in config). The schema file contains 480 `CREATE TABLE` statements (468 distinct table names by simple text extraction). `src/main/resources/db/manual/` contains 367 SQL files. Their runtime execution, ordering, idempotency, and correspondence to the schema are not established by file presence. There is no Flyway or Liquibase dependency in the root POM; comments in source that say otherwise conflict with build configuration.

## Security architecture

`config/SecurityConfig.java` enables method security, stateless sessions, JWT and API-key filters, CORS, rate limiting, tenant context, internal-service checks, header sanitation, and a terminal authenticated-request rule. CSRF is disabled. Method and route rules coexist with custom bean checks; their effective coverage has not been exhaustively tested. See [security findings](../audits/security.md).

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
