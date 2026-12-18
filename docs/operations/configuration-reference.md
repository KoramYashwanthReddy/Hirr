# Configuration Reference

All runtime properties are defined in `src/main/resources/application.yaml` (with `dev`, `staging`, and `prod` profiles) and `.env.example`.

| Category | Key Environment Variables | Authoritative Default (`application.yaml`) |
| --- | --- | --- |
| **Server** | `SERVER_PORT`, `SERVER_MAX_HTTP_REQUEST_HEADER_SIZE` | `8080`, `128KB`, graceful shutdown (`30s`) |
| **Database** | `SPRING_DATASOURCE_URL`, `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `HIKARI_MAX_POOL_SIZE` | `jdbc:postgresql://localhost:5432/HyrrApp`, pool max `20`, min-idle `5` |
| **JPA & Flyway** | `SPRING_JPA_HIBERNATE_DDL_AUTO`, `SPRING_SQL_INIT_MODE`, `FLYWAY_ENABLED`, `FLYWAY_BASELINE_ON_MIGRATE` | `ddl-auto: validate`, `open-in-view: false`, `sql.init.mode: never`, `flyway: true` |
| **Redis** | `REDIS_ENABLED`, `REDIS_HOST`, `REDIS_PORT`, `REDIS_USERNAME`, `REDIS_PASSWORD`, `MANAGEMENT_HEALTH_REDIS_ENABLED` | `localhost:6379` (disabled by default in local `.env` until verified) |
| **JWT & Service Auth** | `JWT_SECRET`, `JWT_SERVICE_SECRET`, `HYRRAPP_INTERNAL_SERVICE_KEY` | Required by Compose; `JWT_SERVICE_SECRET` must differ from `JWT_SECRET` |
| **Mail (SMTP)** | `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | `smtp.gmail.com:587` with STARTTLS required, 15s timeouts |
| **Storage** | `HYRRAPP_STORAGE_DOCUMENTS`, `HYRRAPP_STORAGE_BRANDING`, `HYRRAPP_STORAGE_INVOICES` | `/app/data/*` in Docker Compose |
| **Egress Proxy** | `EGRESS_PROXY_ENABLED`, `EGRESS_PROXY_HOST`, `EGRESS_PROXY_PORT` | `false`, port `4750` |

> `ConfigurationSafetyValidator` fails startup in production profiles if unsafe fallback secrets or insecure defaults are detected.
