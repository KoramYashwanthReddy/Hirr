# HirrApp Module 44: Environment & Secrets Management Standard

## 1. Overview & Profile Architecture

HirrApp supports four standard Spring Boot profiles:
- `default` / `dev`: Local development configuration with development defaults, auto-migrating database settings, and human-readable logging.
- `test`: In-memory isolated test configuration (`application-test.yaml` / H2 database, mocked external endpoints).
- `staging`: Pre-production environment mimicking production infrastructure with JSON structured logging and strict database validation.
- `prod`: Production configuration with parameterized credentials, strict security, G1GC optimization, and externalized secrets.

---

## 2. Environment Variables & Parameter Reference

All production settings are supplied via externalized environment variables without hardcoded defaults:

| Environment Variable | Description | Safe Example Value | Required in Prod? |
|---|---|---|---|
| `SERVER_PORT` | HTTP listening port for application | `8080` (Monolith) / `8081` (behind Gateway) | Optional (defaults to 8080) |
| `SPRING_PROFILES_ACTIVE` | Active Spring profile | `prod` | **REQUIRED** |
| `DB_HOST` | PostgreSQL database hostname | `postgres.internal.prod` | **REQUIRED** |
| `DB_PORT` | PostgreSQL database port | `5432` | Optional (defaults to 5432) |
| `DB_NAME` | PostgreSQL database name | `HyrrApp` | **REQUIRED** |
| `DB_USERNAME` | PostgreSQL service user | `hyrrapp_app_user` | **REQUIRED** |
| `DB_PASSWORD` | PostgreSQL service password | `[REDACTED_SECRET]` | **REQUIRED (Secret)** |
| `JWT_SECRET` | HMAC-SHA512 signing key for JWT tokens (min 256 bits) | `[REDACTED_SECRET]` | **REQUIRED (Secret)** |
| `JWT_EXPIRATION_MS` | Access token lifespan in milliseconds | `3600000` (1 hour) | Optional (defaults to 3600000) |
| `REDIS_ENABLED` | Toggle for Redis caching and distributed rate limits | `true` | Optional (defaults to false) |
| `REDIS_HOST` | Redis hostname | `redis.internal.prod` | Required if `REDIS_ENABLED=true` |
| `REDIS_PORT` | Redis port | `6379` | Optional (defaults to 6379) |
| `REDIS_PASSWORD` | Redis authentication password | `[REDACTED_SECRET]` | Optional (if auth enabled) |
| `INTERNAL_SERVICE_KEY` | Shared secret key for service-to-service authentication | `[REDACTED_SECRET]` (min 32 chars) | **REQUIRED (Secret)** |
| `CORS_ALLOWED_ORIGINS` | Permitted browser origins for API access | `https://hyrrapp.com,https://app.hyrrapp.com` | **REQUIRED** |
| `MAIL_HOST` | SMTP server host | `smtp.sendgrid.net` | Required if emails enabled |
| `MAIL_PORT` | SMTP port | `587` | Optional (defaults to 587) |
| `MAIL_USERNAME` | SMTP username | `apikey` | Required if emails enabled |
| `MAIL_PASSWORD` | SMTP password / API token | `[REDACTED_SECRET]` | **REQUIRED (Secret)** |

---

## 3. Secret Management & Compliance Invariants

1. **Zero Hardcoded Secrets in Repository:**
   - Audited: Neither `application-prod.yaml` nor `Dockerfile` contains hardcoded production database passwords, JWT secrets, or cloud keys.
   - All credentials use the Spring parameter expansion syntax `${DB_PASSWORD:}` or `${JWT_SECRET}`.
2. **Secrets Injection Mechanism:**
   - Production secrets must be injected as Kubernetes Secrets, AWS Secrets Manager variables, or Docker Compose environment variables.
   - The `.env` file is included in `.gitignore` and `.dockerignore` to prevent accidental commits.
3. **Log Sanitization:**
   - As audited in Module 43, `SensitiveDataRedactor` automatically masks passwords, JWT tokens, and OTPs before log entries are output to stdout.
   - Spring Boot startup banners and environment property dumps (`/actuator/env`) mask sensitive property values (`******`).

