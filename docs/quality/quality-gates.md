# Quality gates

## Required checks

- Core backend compile and tests
- Service reactor compile and tests for affected services
- Frontend tests and production build
- Database migration checks for clean and upgrade paths
- Authorization and tenant-isolation scenarios
- Secret scanning and dependency analysis
- Accessibility and browser checks for changed flows

The GitHub Actions workflows under `.github/workflows/` are the source of truth for CI commands. Badges and historical reports do not prove the current commit passed.

## Test layers

Unit tests cover domain rules; slice tests cover web/security/persistence; integration tests cover databases, cache, messaging, and providers; contract tests protect service and browser APIs; end-to-end checks cover critical cross-role workflows; load/resilience checks validate declared objectives.

## Security scenarios

Test anonymous and wrong-role access, cross-tenant isolation, privilege escalation, webhook replay, duplicate mutations, secret redaction, expired JWTs, internal-header spoofing, and provider timeouts.

## Reporting

Include commit, command, toolchain, profile, date, outcome, and artifact. Separate measured results from targets. Do not claim a check passed if it was not run against the recorded commit.
