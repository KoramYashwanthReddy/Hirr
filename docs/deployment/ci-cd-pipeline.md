# CI/CD Pipelines (`.github/workflows/`)

| Workflow | Trigger | Key Gates & Artifacts |
| --- | --- | --- |
| `ci-cd.yml` | Push / PR (`main`, `master`, `develop`), manual | `scripts/audit/scan_secrets.py`, JDK 21 `mvn test-compile` + `./mvnw test -B`, `npm --prefix frontend ci && run build`, `node --test frontend/tests/*.test.mjs`, result collector, CycloneDX SBOM, non-root container check (`10001:10001`) |
| `microservices-ci.yml` | Push / PR touching `services/` | Reactor build and tests (`./mvnw -f services/pom.xml test`) |
| `microservices-release.yml` | Release / tag / manual | Microservices image build and release pipeline |
| `postgres-verification.yml` | Push / PR / manual | PostgreSQL integration and migration verification |
| `docs-validation.yml` | Push / PR touching `docs/**`, `README.md` | Automated Markdown link, diagram syntax, and secret hygiene validation (`scripts/audit/validate-docs.ps1`) |
