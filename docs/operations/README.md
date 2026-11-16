# Operations

## Build and runtime

- Backend build entry: root `pom.xml`; Java 21; Maven wrapper `mvnw` / `mvnw.cmd`.
- Main entry point: `com.hyrrapp.HyrrAppApplication`; scheduling and async execution are enabled.
- Main configuration: `src/main/resources/application.yaml`; dev, staging and prod variants exist.
- Frontend: Vite build via scripts in `frontend/package.json`; frontend Dockerfile and Nginx config exist.
- Root Dockerfile and Compose files exist; runtime deployment was not executed.

## External dependencies configured

PostgreSQL is the primary configured datasource. Redis, SMTP, OAuth, calendar, payment, integrations, object storage, webhooks, and service/gateway endpoints have configuration keys or code references. Actual credentials and provider connectivity were not checked. Never put secret values in documentation.

## Operational unknowns

Health probes, monitoring exposure, logging retention, alert routing, backups, recovery objectives, production profile values, migration rollout, and rollback were not dynamically verified. Review deployment manifests under `deploy/` and root Compose files before production operations.
