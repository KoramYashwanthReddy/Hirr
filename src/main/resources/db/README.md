# Database resources

## Core application

- `schema.sql` is the core PostgreSQL baseline. Spring SQL initialization loads it through `classpath:db/schema.sql` and uses `^^^` as the statement separator.
- `manual/` contains versioned, manually applied SQL changes. Name these files `V<major>_<minor>__<lower_snake_case_description>.sql`. Do not rename an applied migration or imply that Spring applies this folder automatically.

## Service applications

Each service artifact owns its own `db/schema.sql`; identical resource paths are safe because the services are separate Maven artifacts. The service's application configuration selects that artifact's baseline explicitly. The notification service also keeps its numbered scripts in `db/migration/` using `V<version>__<lower_snake_case_description>.sql`.

Schema baselines and versioned changes have different roles. Update the owning service baseline for clean installs and add a new versioned script when an existing database needs an upgrade. Keep the service ownership and rollback notes in `services/DATABASE_MIGRATION_GOVERNANCE.md` current.
