# Data Ownership Audit

**Finding:** One shared JPA/PostgreSQL persistence boundary is evidenced by the root datasource and schema. Independent database-per-service ownership is not present.

## Evidence

- `src/main/resources/application.yaml`, profile configuration and root POM define one Spring/JPA datasource.
- `src/main/resources/schema.sql` and 66 scripts in `src/main/resources/db/manual/` represent a shared schema and manually managed SQL set. Migration ordering, checksums, rollback and live application are unverified.
- Entity and repository packages exist across domains in the same application. Cross-domain FK/write dependencies have not been fully mapped; do not use package as table ownership evidence.
- Redis is shared by auth state, cache, locks and invalidation. Key ownership and behavior during outages were not exercised here.
- Persisted outbox/inbox models are present under automation/event packages, but a broker and end-to-end delivery guarantee were not verified.

## Required before any extraction

1. Build table/FK/read/write ownership map from entities, repositories, JPQL/native SQL and all 66 SQL scripts.
2. Identify all cross-domain transactions and establish one writer per table.
3. Establish ordered, checksum-verified migration management with backup/restore and forward-recovery drills.
4. Specify outbox atomicity, event versioning, inbox deduplication, retries, dead-letter handling, replay and reconciliation with failure tests.
5. Document Redis key prefixes, tenant dimensions, TTL/invalidation, lock fencing and outage policy.

No database ownership transfer or schema migration was performed in this audit. Existing plan prices and payment/entitlement data were not modified.
