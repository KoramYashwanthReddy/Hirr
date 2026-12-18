# Contributing to HirrApp

Thank you for your interest in contributing to **HirrApp** (`https://github.com/KoramYashwanthReddy/Hirr`).

## Code of Conduct

All contributors and maintainers agree to follow our [Code of Conduct](CODE_OF_CONDUCT.md).

## Ways to Contribute

- **Bug reports**: File an issue using the Bug Report template with reproduction steps, environment details, and sanitized logs.
- **Good first issues & help wanted**: Check issues labeled `good first issue` or `help wanted` (see [docs/open-source/ROADMAP.md](docs/open-source/ROADMAP.md) for current implementation gaps).
- **Documentation improvements**: Update docs under `docs/` and run `.\scripts\audit\validate-docs.ps1`.
- **Security vulnerabilities**: **Never** open a public issue. Follow [SECURITY.md](SECURITY.md).

## Local Development Setup

1. Copy `.env.example` to `.env` and set local-only values (never commit `.env`).
2. Run core backend verification:
   ```powershell
   .\mvnw.cmd test-compile
   .\mvnw.cmd test -Dtest=OutboundNetworkSecurityServiceTest
   ```
3. Run service reactor tests (when modifying `services/`):
   ```powershell
   .\mvnw.cmd -f services/pom.xml test
   ```
4. Run frontend build and contract tests:
   ```powershell
   npm --prefix frontend ci
   npm --prefix frontend run build
   npm --prefix frontend test
   ```
5. Validate documentation links, diagrams, and hygiene:
   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\audit\validate-docs.ps1
   ```

## Pull Request Expectations

- Keep changes focused and preserve tenant isolation (`TenantContextFilter` / `X-Company-ID`), `@PreAuthorize` boundaries, and `ApiResponse<T>` / `ErrorResponse` contracts.
- Add or update unit/integration tests for behavioral changes and record the exact commands run in your PR description.
- Never include real secrets, private keys, certificates, or personal data.
