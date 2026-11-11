# Deployment and operations

## Environment separation

Keep local, CI, staging, and production credentials separate. Inject secrets through the deployment platform or secret manager. Never commit `.env` or environment-specific credentials.

## Release sequence

1. Build artifacts from a known commit.
2. Run backend, service, frontend, migration, and security checks in CI.
3. Validate settings and health checks in a production-like environment.
4. Apply backward-compatible migrations in the documented order.
5. Deploy according to route and data ownership.
6. Verify health, error rates, queue lag, database connectivity, and webhook processing.
7. Keep a compatible prior artifact and rollback procedure until stable.

## Configuration

JWT, internal service, encryption, webhook, database, mail, payment, and OAuth credentials must be provided at runtime. Validate required settings when the associated capability is enabled. Never expose values through logs or health endpoints.

## Database changes

Use the approved versioned migration flow. Test clean installation and upgrade from the last supported schema. Preserve expand/contract compatibility during rolling deployments. Maintain restorable backups and document recovery objectives.

## Health and recovery

Use liveness for process restart decisions and readiness for traffic admission. Document retry limits, idempotency, replay/reconciliation, and operator actions for stateful failures.

## Release evidence

Record commit, artifact digest, environment, migration version, config validation, health checks, and rollback owner. Never include secret values in release notes.
