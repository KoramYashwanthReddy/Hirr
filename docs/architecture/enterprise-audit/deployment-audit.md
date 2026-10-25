# Deployment Audit

## Evidence

- One multi-stage root `Dockerfile` builds one executable JAR and runs it as UID/GID 10001 on Java 21. This definition was inspected but not built because Docker is unavailable.
- `docker-compose.yml` declares one backend plus PostgreSQL and Redis. The backend defaults to `prod`; database password, JWT secret and internal service key are now mandatory inputs. Host ports are loopback-bound in the current file.
- `.github/workflows/ci-cd.yml` declares CI work, but no current GitHub run was inspected. CI presence is not proof of a green pipeline.
- Maven wrapper was repaired for a null link-target lookup and Windows user-cache resolution. Maven 3.9.16 was fetched into the user cache after explicit approval.
- Latest full Maven run: exit code 0; 547 test sources compiled, 4,631 tests, 0 failures, 0 errors, 3 skipped across 544 reports. Tests used H2 (`create-drop`) with Redis disabled. See the [test verification](test-failure-matrix.md).
- Local JavaScript tests ran with Node 24.18.0: 380 passed, 0 failed. Browser E2E was not run.
- The Java full-suite result includes prior focused auth/company/bulk/recommendation and analytics fixture remediations; it does not establish PostgreSQL/Redis or production behavior.
- PyYAML parsed `docker-compose.yml` successfully; this checks YAML syntax only, not Docker Compose interpolation, schema rules or runtime behavior.

## Not verified

Docker Compose interpolation/schema validation, image build, container startup, readiness/liveness, secret injection, PostgreSQL schema rollout, persistent volume permissions, backups/restore, rollback, TLS/ingress, monitoring/alerts and production topology. Docker CLI is unavailable; PyYAML syntax parsing alone does not prove Compose validity. Run `docker compose config`, `docker compose build backend`, then start and health-check in a disposable non-production environment. Never use `down -v` against data that must be retained.
