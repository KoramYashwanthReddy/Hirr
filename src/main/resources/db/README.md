# Database resources

## Core application

- Flyway is the authoritative runtime migration mechanism for the core application.
- `db/migration/` contains forward Flyway SQL migrations. New core migrations must use `V<major>_<minor>__<lower_snake_case_description>.sql`.
- `db/migration/V1__core_schema_baseline.sql` is the clean-install PostgreSQL baseline.
- Existing databases are baselined at version 1 before new Flyway migrations run. `db/manual/` remains historical migration documentation and is not scanned by Flyway.
- `schema.sql` remains the clean-install compatibility baseline and uses `^^^` as the statement separator in legacy Spring initialization paths.

## Service applications

Each service artifact owns its own `db/schema.sql`; identical resource paths are safe because the services are separate Maven artifacts. The service's application configuration selects that artifact's baseline explicitly. The notification service also keeps its numbered scripts in `db/migration/` using `V<version>__<lower_snake_case_description>.sql`.

Schema baselines and versioned changes have different roles. Update the owning service baseline for clean installs and add a new versioned script when an existing database needs an upgrade. Keep the service ownership and rollback notes in `services/DATABASE_MIGRATION_GOVERNANCE.md` current.
