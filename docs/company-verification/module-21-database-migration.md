# Module 21 database migration and rollout

The application has no Flyway/Liquibase dependency or versioned migration
runner. `schema.sql` is used for schema initialization, while Hibernate uses
`ddl-auto: validate`; therefore, editing `schema.sql` does not upgrade an
existing installation.

## Versioned manual migration

`src/main/resources/db/manual/V21_1__notification_email_idempotency.sql` is
the versioned compatibility migration for existing PostgreSQL databases. It
adds the notification idempotency key, email idempotency key (if absent), and
email retry timestamp (if absent), then creates partial unique indexes for
non-null keys. Historical null keys remain null and historical records are
not rewritten or deleted. The migration checks for duplicate non-null keys
and aborts the transaction if any are found.

## Deployment procedure

1. Back up the database and verify restore capability.
2. Confirm `notifications` and `email_messages` exist and check current index
   definitions. Run duplicate preflight queries for non-null idempotency keys.
3. If duplicates exist, stop deployment. Investigate and document the logical
   records; do not delete or merge them automatically. Resolve through an
   approved data-remediation plan, then rerun the preflight.
4. Test the script against a staging copy and confirm the application starts
   with Hibernate validation enabled.
5. Schedule a deployment window. The unique-index creation takes PostgreSQL
   locks and this script uses transactional index creation; assess table size
   and write impact before running it on a busy production database.
6. Execute the SQL once through the normal database release process and record
   version `V21_1` in the deployment's migration ledger/change record. The
   repository does not currently have an automatic ledger or migration runner.
7. Deploy the application and verify columns, indexes, email queue polling,
   and notification/email idempotency in smoke tests.

The script is repeatable for already-applied columns and indexes, but it is
not a substitute for release tracking. Rollback should normally be a forward
fix. Dropping the new indexes/columns is technically possible only if the
application version no longer depends on them; doing so loses deduplication
and retry scheduling capability. No production database was available here,
so this migration has not been executed against production data.

Fresh installations continue to use `schema.sql`. Keep the manual migration
and the fresh-schema definitions aligned when schema changes are made.

## Verification event idempotency keys

Verification deliveries use the global partial unique key indexes, with tenant
scope encoded in each key rather than a composite database constraint. The
format is `tenant:{companyId}:verification:{notificationType}:event:{auditEventId}:recipient:{userId}`
for in-app notifications and
`tenant:{companyId}:verification-email:{emailType}:event:{auditEventId}:recipient:{userId}`
for email records. Assignment and workflow event producers use their persisted
audit-event identity; repeated actions therefore create a new delivery, while
retries of the same event and recipient converge on the same row. This does
not provide authorization or exactly-once provider delivery. The shared unique
indexes still enforce global key uniqueness, and tenant scope is a semantic
namespace in the key; changing to composite constraints would require schema,
historical-key, and consumer review.
