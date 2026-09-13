# Security Reference & Hardening

## Authentication & Authorization
- Stateless JWT authentication via `Bearer` tokens.
- Role-based authorization (`ROLE_USER`, `ROLE_ADMIN`).
- Actuator management endpoints restricted to `ROLE_ADMIN` (except `/actuator/health` and `/actuator/info`).

## Security Headers
- `X-Content-Type-Options: nosniff`
- `X-Frame-Options: DENY`
- `X-XSS-Protection: 1; mode=block`
- `Referrer-Policy: strict-origin-when-cross-origin`

## Sensitive Logging Prevention
Passwords, tokens, credentials, and full request payloads containing secrets are excluded from logs.