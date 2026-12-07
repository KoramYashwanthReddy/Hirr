# Database resources

## Core application

- Flyway is the authoritative runtime migration mechanism for the core application.
- `db/migration/` contains forward Flyway SQL migrations. New core migrations must use `V<major>_<minor>__<lower_snake_case_description>.sql`.
- `db/migration/V1__core_schema_baseline.sql` is the clean-install PostgreSQL baseline.
- Existing databases are baselined at version 1 before new Flyway migrations run. `db/manual/` remains historical migration documentation and is not scanned by Flyway.
- `schema.sql` remains the clean-install compatibility baseline and uses `^^^` as the statement separator in legacy Spring initialization paths.

### Referral identity tenant policy rollout

`V1_49__fail_closed_referral_identity_tenant_policies.sql` upgrades the historical
`referral_identity_evaluations` and `referral_identity_findings` tables when present.
Both policies require `hyrrapp.current_tenant_id` in the current transaction and
enforce the same tenant on reads and writes. The separately verified and audited
platform administrator inspection path uses `hyrrapp.platform_admin_bypass=true`
for its existing cross-company findings view. The migration is conditional because
the tables originated in `db/manual/`, which Flyway does not scan. A production
instance now refuses startup unless both tables, their forced RLS settings, and
their tenant policies are present. Run the historical schema installation first
where these tables are missing, then run Flyway.

The application database role must be `NOSUPERUSER NOBYPASSRLS`. The production
startup validator checks this before serving traffic. Apply the migration with
a separate privileged migration role; the runtime role should hold only the
table privileges it needs. Test tenant and platform administrator referral
operations after deployment. Rollback requires a reviewed replacement policy;
restoring the historical absent-tenant allowance would expose cross-tenant rows.

## Service applications

Each service artifact owns its own `db/schema.sql`; identical resource paths are safe because the services are separate Maven artifacts. The service's application configuration selects that artifact's baseline explicitly. The notification service also keeps its numbered scripts in `db/migration/` using `V<version>__<lower_snake_case_description>.sql`.

Schema baselines and versioned changes have different roles. Update the owning service baseline for clean installs and add a new versioned script when an existing database needs an upgrade. Keep the service ownership and rollback notes in `services/DATABASE_MIGRATION_GOVERNANCE.md` current.
