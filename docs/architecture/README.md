# Architecture

## Runtime shape

The repository contains a Spring Boot modular monolith rooted at `src/main/java/com/hyrrapp/HyrrAppApplication.java` (with `shared/mfa/src/main/java` compiled into the core artifact via `build-helper-maven-plugin`), a hybrid React/Vite/TypeScript and static HTML/JS frontend under `frontend/`, and a 15-module `services/` Maven reactor (`hyrrapp-gateway`, `hyrrapp-common`, and 13 domain services). The presence of a service in `services/` does not establish that every environment routes traffic to it; treat Compose/Kubernetes manifests as authoritative for a given deployment profile.

```mermaid
flowchart LR
  Browser[Browser: React 19 + Static Workspaces] -->|HTTPS / JSON / WS| Edge[Nginx / Gateway / Ingress]
  Edge --> Core[Core Spring Boot Monolith]
  Edge -. microservices profile .-> Reactor[15-Module Service Reactor]
  Core --> PG[(PostgreSQL 16)]
  Core -. when enabled .-> Redis[(Redis 7)]
  Core --> Egress[Outbound Adapters / Webhooks / SMTP]
  Reactor -. microservices profile .-> Infra[Kafka / OpenSearch]
```

## Evidence-backed stack (verified 2026-12-19)

| Area | Repository evidence | Status |
| --- | --- | --- |
| JVM / Core Backend | Java 21; Spring Boot `4.1.1` (`pom.xml`); `47` `com.hyrrapp.modules` packages (`10,762` main `.java` files) + `shared/mfa` | `IMPLEMENTED_VERIFIED` (compiles) |
| Service Reactor | `services/pom.xml` with `15` Maven modules (`hyrrapp-common`, `hyrrapp-gateway`, `13` domain services) | `IMPLEMENTED_UNVERIFIED` (per-service runtime varies) |
| Persistence & Migrations | PostgreSQL 16, Spring Data JPA (`ddl-auto: validate`, `open-in-view: false`), `spring-boot-starter-flyway` (`67` scripts in `db/migration/`), `385` scripts in `db/manual/` | `IMPLEMENTED_UNVERIFIED` |
| Cache & Coordination | Spring Data Redis (`spring-boot-starter-data-redis`); disabled/fallback-guarded by default unless `REDIS_ENABLED=true` | `IMPLEMENTED_UNVERIFIED` |
| Security & Auth | Spring Security, JJWT `0.12.6`, `spring-security-webauthn`, `spring-security-oauth2-jose`, `TenantContextFilter` | `IMPLEMENTED_UNVERIFIED` |
| Frontend | React 19, React Router 7, TypeScript 5.7, Vite 6.1 (`6` feature areas) + static `frontend/auth/` and `frontend/app/` (`6` workspace areas) | `IMPLEMENTED_UNVERIFIED` |
| Build & Deploy | Maven Wrapper (`mvnw` / `mvnw.cmd`), `Dockerfile`, `docker-compose*.yml`, `deploy/k8s/` (`14` manifests), `deploy/egress/`, `.github/workflows/` | `IMPLEMENTED_UNVERIFIED` |

## Backend boundaries

- `com.hyrrapp.modules` contains **47** top-level domain packages (see [module inventory](../modules/README.md)).
- `com.hyrrapp.common`, `com.hyrrapp.config`, and `com.hyrrapp.gateway` provide cross-cutting infrastructure, security filters, correlation/observability, rate limiting, and gateway routing.
- `shared/mfa/src/main/java/com/hyrrapp/mfa/` provides shared MFA policy, passkey, and factor storage helpers compiled into the core application.
- See [Engineering & Services Reactor](../engineering/services-reactor.md) for the 15-module `services/` breakdown.

## Data & security architecture

- **Data:** [Database Architecture](data/README.md) — `application.yaml` sets `spring.jpa.hibernate.ddl-auto: validate`, `open-in-view: false`, `sql.init.mode: never`, and `flyway.enabled: true` (`classpath:db/migration`).
- **Security:** [Security & IAM](../security/README.md) — `SecurityConfig.java` configures stateless JWT/API-key filters, method security, rate limiting, header sanitization, and `TenantContextFilter`.

## Visual Architecture & Editable Diagrams

- [Visual Architecture Catalog](diagrams/README.md) (C4 Containers, Auth/IAM/Tenant Flow, Core Domain ER, Kubernetes & Egress Topology)
- [Component overview (legacy)](component-overview.puml)
- [Request sequence (legacy)](request-sequence.puml)
