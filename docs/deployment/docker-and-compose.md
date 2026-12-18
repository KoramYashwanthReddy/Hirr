# Docker & Compose Deployment

## Container Images

- **Backend (`Dockerfile`):** Java 21 Spring Boot monolith package (`hyrrapp.jar`), non-root user `10001:10001`, `/app/data/{documents,company-branding,invoices}` storage directories.
- **Frontend (`frontend/Dockerfile`, `frontend/nginx.conf`):** Builds static/SPA assets and serves via Nginx.

## Compose Profiles

1. **Core Local (`docker-compose.yml`):** Starts the core Spring Boot monolith with PostgreSQL, Redis, and storage mounts (`HYRRAPP_STORAGE_DOCUMENTS`, `HYRRAPP_STORAGE_BRANDING`, `HYRRAPP_STORAGE_INVOICES`). Requires `DB_PASSWORD`, `JWT_SECRET`, `JWT_SERVICE_SECRET`, and `HYRRAPP_INTERNAL_SERVICE_KEY`.
2. **Microservices (`docker-compose.microservices.yml` / `docker-compose.microservices.dev.yml`):** Starts configured reactor services from `services/` alongside PostgreSQL, Redis, Kafka, and OpenSearch.
3. **Production TLS (`docker-compose.prod.yml`):** Mounts TLS certs from `deploy/prod/certs/` (git-ignored) and initializes least-privilege PostgreSQL roles from `deploy/prod/postgres/01-least-privilege-roles.sql` and `02-init-prod-dbs.sh`. Also configures `deploy/prod/opensearch/opensearch.yml`.

> **Validation note:** `docker compose config --quiet` and `docker compose -f docker-compose.microservices.yml config --quiet` passed on `2026-12-02` (recorded in `docs/operations/README.md`). Full multi-container production runtime has not been executed in this audit.
