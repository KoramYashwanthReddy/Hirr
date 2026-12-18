# Governance

## Project Roles

- **Lead Maintainer:** Holds repository administration, merge, release, and security advisory authority. Listed in [MAINTAINERS.md](MAINTAINERS.md).
- **Contributors:** Community members submitting issues, pull requests, tests, and documentation improvements.

## Decision Making

- **Routine fixes & docs:** Reviewed by code owners (`.github/CODEOWNERS`) and merged after CI checks pass.
- **Architectural & schema changes:** Changes affecting database migrations (`db/migration/`, `services/*/db/migration/`), authentication/IAM, or API contracts require design discussion in an issue/ADR before merging.
- **Security fixes:** Managed privately under [SECURITY.md](SECURITY.md) until patched.

## Release Governance

- Releases follow [Semantic Versioning 2.0.0](https://semver.org/) and are triggered from verified `vX.Y.Z*` tags via `.github/workflows/release.yml`, accompanied by CycloneDX SBOMs and SHA-256 checksums.
