# Public Development Roadmap & Good First Issues

## Release Milestones

- **`v0.1.0-alpha.1` (Initial Public Pre-Release — Pending Approval):**
  - Remove/sanitize tracked sample files under `data/documents/users/61/` and `data/support-attachments/` (with owner approval).
  - Apply approved OSI license (`LICENSE`, `NOTICE`, `pom.xml`, `frontend/package.json`).
  - Publish public repository and verified CycloneDX SBOM + `SHA256SUMS.txt` draft release.
- **`v0.2.0` (Full CI Green Gate & Test Isolation):**
  - Mock external DNS lookups in the 5 network-dependent tests noted in `docs/quality/verification-checklist.md` (`AdapterHttpClientTest`, `WebhookDestinationValidatorTest`, `WebhookEndpointServiceTest`, `CalendarModule24SecurityPrivacyAndComplianceTest`, `Module45EnterpriseIntegrationsIntegrationTest`) so offline CI passes 100%.
  - Reconcile full frontend `node --test` suite and React/legacy route parity.
- **`v0.3.0` (Developer Experience & API Tooling):**
  - Add sanitized seed data script for local PostgreSQL startup without real user fixtures.
  - Add automated OpenAPI schema generation (`springdoc-openapi` or build-time spec) for internal verification.

## Genuine `good first issue` / `help wanted` Tasks

1. **Inject deterministic `HostAddressResolver` in `WebhookDestinationValidatorTest` / `AdapterHttpClientTest`** — Eliminates public DNS dependency during offline `.\mvnw.cmd test` runs.
2. **Add `@ConfigurationProperties` metadata & validation tests for `WebhookProperties` / `StorageProperties`** — Improves IDE autocomplete and startup config safety.
3. **Complete React migration parity tests for `frontend/src/features/`** — Expand `frontend/tests/` coverage for remaining legacy `frontend/app/` workspaces.
4. **Verify `services/hyrrapp-notification-service` Flyway migrations in isolated PostgreSQL** — Add repeatable CI verification step in `postgres-verification.yml`.
