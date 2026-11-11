# API and security standards

## API contracts

- Use explicit DTOs; do not expose persistence entities.
- Validate input at the boundary and return stable errors with correlation IDs.
- Document method, route, request/response, roles, tenant scope, pagination, and retry behavior.
- Make compatibility and versioning explicit.
- Define idempotency for retried mutations.

## Authorization and tenant isolation

- Enforce permissions with Spring Security and method-level controls.
- Resolve tenant access from the authenticated principal and server-side membership.
- Apply tenant predicates to reads, writes, exports, jobs, and cache keys.
- Test wrong-role and cross-tenant denial for every data-bearing route.
- Treat client role fields and internal headers from public ingress as untrusted.

## Secrets

- Read credentials from environment variables or a secret manager; do not use runtime development-key fallbacks.
- Keep real `.env` files ignored; keep `.env.example` free of real values.
- Use independent random keys for JWTs, internal calls, webhooks, and encryption.
- Redact secrets and tokens from logs and audit events. Rotate exposed credentials.

## Webhooks and internal requests

Use constant-time signature comparison, timestamp windows, and durable idempotency before applying side effects. Missing secret configuration must fail closed. Internal requests require both an allowed caller and a valid key. Strip caller-supplied internal identity headers at public ingress.

## Browser security

Escape values at HTML sinks, validate URL protocols, and keep CSP source lists narrow. Avoid broad wildcards, `unsafe-eval`, and inline scripts unless there is a documented, time-bounded exception.

## Verification

Cover anonymous access, wrong roles, tenant boundaries, invalid input, replay/duplicate requests, expired credentials, downstream failures, and sensitive-data redaction. Feature-specific requirements belong in `contracts-security-data.md` and `improvements.md`.
