# ADR-0001: Modular Monolith Coexistence with Optional Service Reactor

- **Date:** 2026-12-19 (retrospective documentation of repository architecture)
- **Status:** Accepted

## Context

HirrApp (`com.hyrrapp`) houses 47 domain modules in a Spring Boot modular monolith (`pom.xml`) while progressively extracting selected bounded contexts into `services/pom.xml` (15 modules).

## Decision

1. Keep the core modular monolith (`src/main/java/com/hyrrapp/`) as the primary single-deployable execution shape (`docker-compose.yml`).
2. Maintain `services/` as a separate Maven reactor (`docker-compose.microservices.yml`) with strict single-writer database schema ownership (`services/DATABASE_MIGRATION_GOVERNANCE.md`).
3. Share cross-cutting contracts via `services/hyrrapp-common` and `shared/mfa` without creating circular dependencies back into domain modules.

## Consequences

- Teams can verify and deploy the core monolith without orchestrating 15 containers locally.
- Extracted services must be explicitly routed via `hyrrapp-gateway` and Compose/Kubernetes manifests rather than assumed active by directory presence alone.
