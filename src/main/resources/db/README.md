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

## Jobs contract migration

`V1_56__drop_consolidated_jobs_tables.sql` retires the twelve consolidated Jobs
source tables after the V1_54 backfill and Java cutover. It explicitly removes
the two known legacy FKs from application form versions and screening items,
preserving the identifier columns, snapshots, and every other retained column.
The drops do not use `CASCADE`; unexpected dependencies fail the transaction.
Drain old writers and preserve/export historical audit data before deployment.
Rollback requires a backup restore or a forward repair; restarting the old
application after this migration is not a supported rollback.

The reusable `scripts/audit/verify_jobs_drop_migration.py --postgres-bin <bin>`
check starts and stops an isolated PostgreSQL cluster on a random loopback port.
It verifies removal, retained columns/rows, repeat safety, and rollback for an
unexpected FK. It never connects to the developer's host database and is not a
full historical Flyway replay. See `docs/quality/verification-checklist.md` for test results
and the explicit retained-table inventory.

## Service applications

Each service artifact owns its own `db/schema.sql`; identical resource paths are safe because the services are separate Maven artifacts. The service's application configuration selects that artifact's baseline explicitly. The notification service also keeps its numbered scripts in `db/migration/` using `V<version>__<lower_snake_case_description>.sql`.

Schema baselines and versioned changes have different roles. Update the owning service baseline for clean installs and add a new versioned script when an existing database needs an upgrade. Keep the service ownership and rollback notes in `services/DATABASE_MIGRATION_GOVERNANCE.md` current.
