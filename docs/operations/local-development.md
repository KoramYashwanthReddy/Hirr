# Local development

## Prerequisites

- Java 21 or later
- The repository Maven Wrapper
- Node.js and npm for frontend workflows
- PostgreSQL and Redis for workflows that need them

## Environment setup

Copy `.env.example` to `.env`. Set local database values, a random JWT key, and the internal service key. Configure provider credentials only for integrations used locally. Set superadmin bootstrap values only when creating the first platform administrator. The real `.env` is ignored by Git.

The core application loads `.env` when started at the repository root. Independently started services need their required values in the process environment. Compose passes only variables declared in the service configuration. Never paste real values into source, docs, or logs.

## Common commands

```powershell
# Core backend
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run

# Service reactor
.\mvnw.cmd -f services/pom.xml test

# Frontend
npm --prefix frontend test
npm --prefix frontend run build
npm --prefix frontend run dev
```

These are available workflows, not assertions that they passed on the current commit. Check `.github/workflows/` for CI commands and environment requirements.

## Local containers

Use `docker-compose.yml` for the core topology and `docker-compose.microservices.yml` for the service topology. Fill required values before startup. Check health endpoints and redact credentials from logs.

## Troubleshooting

- Missing placeholder: check variable spelling, active profile, and which process receives it.
- JWT rejection: verify key bytes and encoding are consistent across issuer and validators.
- Internal request denial: verify both sides use the same key and the caller is allowed.
- Schema mismatch: use the approved migration path; do not disable validation to hide drift.
- CORS/CSP failure: confirm the exact origin/provider against reviewed allowlists.
