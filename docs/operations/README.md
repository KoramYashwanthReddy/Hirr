# Operations

- [Configuration Reference](configuration-reference.md)
- [Incident Response & Troubleshooting Runbook](runbook-incident-and-troubleshooting.md)
- [Backup, Recovery & Disaster Recovery](backup-recovery-and-dr.md)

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

## Local infrastructure verification (2026-12-02)

- Docker CLI access from the restricted coding sandbox was denied at the Docker named pipe. The approved host execution environment reached Docker Desktop through the `desktop-linux` context, with a Linux Docker Engine 29.10.1.
- `docker compose config --quiet` passed for the core profile. `docker compose -f docker-compose.microservices.yml config --quiet` passed for the service profile. Configuration validation does not establish service readiness.
- `docker ps` showed `hyrrapp-redis` healthy. The other Compose services were not running in that observation; their configured presence is not runtime verification.
- PostgreSQL-specific tests should be run with `-Dpostgres.test.required=true` so unavailable infrastructure fails the build rather than recording a skip. The test harness uses an isolated Testcontainers PostgreSQL instance when Docker is accessible. Do not point `TEST_POSTGRES_URL` at the developer database on port 5432.
- The custom Redis connection factory reads `spring.data.redis` connection settings, including the ACL username, with legacy `app.redis` connection settings as fallback. `app.redis.enabled` controls custom bean activation; `hyrrapp.redis` controls application TTL and fallback behavior. A permissive polymorphic Redis serializer remains a security blocker until its data contracts and existing key compatibility are verified.
- The required `GrantBoundaryPostgresIntegrationTest` initially failed with zero skips because Testcontainers 2.0.5 could not discover Docker from the Maven JVM, despite the Docker CLI reaching the daemon. The test harness accepts an explicit isolated database URL. A disposable `postgres:16-alpine` container was started on random loopback port `62846`; the grant-boundary test passed (1 run, 0 failures, 0 errors, 0 skips). Related IAM persistence and harness safety tests passed (10 run, 0 failures, 0 errors, 0 skips). The disposable container was stopped and removed after verification. This validates those migrations and constraints, not the full IAM workflow or Testcontainers execution.
- To reproduce the isolated database check, start a disposable PostgreSQL container with a dedicated database and random loopback port, then run the Maven wrapper with `-Dpostgres.test.required=true`, `-Dtest.postgres.url=jdbc:postgresql://127.0.0.1:<random-port>/hyrrapp_ephemeral_test`, `-Dtest.postgres.user=<test-user>`, and `-Dtest.postgres.password=<test-password>`. Use `-Dtest=GrantBoundaryPostgresIntegrationTest` (quote each `-D` argument in PowerShell). Never use the developer's port 5432 database for these tests.
- The local `.env` was confirmed ignored and untracked. Its Redis activation flag remained disabled during this verification because Redis serialization and security-sensitive fallback behavior have not been fully remediated or verified. No local secret value was changed.
- Setting `DOCKER_HOST` to Docker Desktop's `npipe:////./pipe/dockerDesktopLinuxEngine` endpoint did not make Testcontainers discover the daemon. The explicit disposable database path above remains the verified way to execute PostgreSQL checks in this environment; Testcontainers itself remains unverified and requires further diagnosis.
- After the Redis factory and cache error handling edits, `.\mvnw.cmd test-compile` passed. The targeted `RedisDisabledIntegrationTest` and `SupportWebhookConfigurationSafetyTest` run passed 8 tests with 0 failures, 0 errors, and 0 skips using the test profile and H2. This does not verify an enabled application connected to Redis, named ACL authentication, or safe Redis object deserialization.

## Infrastructure continuation (2026-12-02)

- Maven's resolved Testcontainers graph originally mixed core `2.0.5` with PostgreSQL/JUnit `1.20.4`. The core artifact is now explicitly pinned to `1.20.4` alongside its modules. The attempted `org.testcontainers:postgresql:2.0.5` and `junit-jupiter:2.0.5` coordinates do not resolve from Maven Central; do not restore that combination. Recheck with `.\mvnw.cmd dependency:tree "-Dincludes=org.testcontainers,com.github.docker-java"` after dependency changes.
- In an approved host Maven run, Testcontainers `1.20.4` reached `NpipeSocketClientProviderStrategy` but Docker Desktop returned HTTP 400 to the Java client `/info` probe; Docker CLI access alone does not demonstrate Java client discovery. The required grant boundary test failed explicitly with zero skips. The exact reason for Docker Desktop's 400 remains unresolved.
- `scripts/testing/test-postgres-isolated.ps1` runs required tests against an auto-removed PostgreSQL 16 container using a random loopback port and fresh test credentials. Invoke `pwsh -File scripts/testing/test-postgres-isolated.ps1 -Tests GrantBoundaryPostgresIntegrationTest` from the repository root. This command passed on 2026-12-02: 1 test, 0 failures, 0 errors, 0 skips. The disposable container was absent afterward. It never uses the developer's port 5432 database.
- `spring.data.redis` owns connection settings, `app.redis.enabled` owns bean activation, and `hyrrapp.redis.ttl` owns TTL configuration. The development profile now permits `REDIS_ENABLED` to override its disabled default. Keep the local `.env` disabled until the enabled Spring Boot integration and security failure gates pass.
- Redis JSON type metadata is restricted by `RedisObjectMapperFactory` to DTO path types, `PageResponse`, selected enforcement models, and explicit JDK time and collection implementations. It no longer trusts whole application or JDK packages. Existing cache entries may be incompatible and must expire through bounded TTLs; do not flush security keys. Redis rate limiting rejects requests when the distributed counter is unavailable.
- Roll back local Redis activation by setting `REDIS_ENABLED=false` and `MANAGEMENT_HEALTH_REDIS_ENABLED=false`, then restart the application. This does not roll back data or authorize production deployment.
- Latest focused Maven run (`.\mvnw.cmd test "-Dtest=RedisObjectMapperFactoryTest,Module32RedisCachingAndConsistencyIntegrationTest,VerificationSecurityAndRetentionTest,Module19AbuseDetectionAndRateLimitingTest" -q`) finished with exit code 0. The serializer class ran 3 tests and the Module 32 class ran 8 tests with zero failures or skips. The two selected outer classes containing nested tests reported zero direct tests; their nested cases are not counted as verified by that command.
- Redis activation decision: **NO-GO**. Application-level memory-failure handling, security consumer fallbacks, tenant negative tests, and nested regression tests have not all passed. Keep the ignored local `.env` disabled. This remains an infrastructure recovery dependency for HIAM; production readiness requires separate review.
- `pwsh -File scripts/testing/test-redis-isolated.ps1` runs `RedisEnabledIntegrationTest` against a disposable authenticated Redis container with a random loopback port. The latest run passed 2 tests with 0 failures, errors, or skips. It verified the enabled Spring context, named default ACL user, connection factory, templates, authenticated string/object operations, TTL, immediate cache eviction and clearing, and fail-closed application behavior after a `noeviction` write rejection. Earlier iterations failed on test assumptions about transaction-aware deferred cache operations; those failures were corrected. The script removed its container afterward.
- `.\mvnw.cmd test "-Dtest=RedisObjectMapperFactoryTest" -q` passed 6 tests with 0 failures, errors, or skips after narrowing the type validator, including a nested DTO collection, nested unapproved application type, and unknown type. Full cache payload compatibility still requires broader verification.
- `.\mvnw.cmd test '-Dtest=VerificationSecurityAndRetentionTest$RedisFailureAndRateLimitTests,Module19AbuseDetectionAndRateLimitingTest$RedisFailurePolicyTests' -q` exited successfully. The Surefire XML suites record 3 verification security cases and 2 billing Redis failure cases, all passing with zero skips. Their text summary files report zero direct outer-class tests; use the XML testcase counts for nested execution evidence.
