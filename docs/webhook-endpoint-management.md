# Module 19 — Webhook Endpoint Management

Module 19 provides owner-scoped webhook configuration only. It does not deliver events, retry deliveries, maintain dead-letter queues, or add an internal event bus.

## API

All routes require the authenticated user’s bearer token:

- `GET /api/webhooks/events`
- `POST /api/webhooks`
- `GET /api/webhooks?page=0&size=20` (size is capped at 100)
- `GET /api/webhooks/{id}`
- `PUT /api/webhooks/{id}` with `configVersion`
- `POST /api/webhooks/{id}/activate`
- `POST /api/webhooks/{id}/disable`
- `POST /api/webhooks/{id}/rotate-secret`
- `DELETE /api/webhooks/{id}` (archives; it does not destroy history)

Create and rotate responses include the new signing secret exactly once. Ordinary list/detail responses include only `secretConfigured`; stored secret material is never returned.

## Ownership and security

Endpoints are owned by the authenticated `UserPrincipal.id`. Client-supplied owner or company identifiers are not accepted. Existing organizational ownership relationships were not sufficiently trusted for this feature, so Module 19 intentionally supports personal user ownership only.

Destinations must use HTTPS by default, cannot contain URL credentials, queries, or fragments, and are DNS-resolved during validation. Loopback, private, link-local, multicast, metadata, carrier-grade NAT, and other reserved addresses are rejected. HTTP can be explicitly enabled for local development with `hyrrapp.webhooks.allow-http=true`; it is disabled by default. Future delivery code must resolve and validate again immediately before connecting to reduce DNS-rebinding risk.

Signing secrets use the existing AES-256-GCM vault encryption service with webhook-id AAD. Module 20 should sign the exact UTF-8 request body with HMAC-SHA256 and send a versioned header such as `X-Hyrr-Signature: v1=<hex(hmac_sha256(secret, body))>`. Secret values are not logged or included in audit details.

## Event catalog

The backend catalog is derived from verified `EventType` values: user registration, password reset request, application creation/submission/status changes, stage changes, and interview creation/reschedule/cancel/completion/no-show. Internal scheduler/execution events are intentionally not exposed as webhook subscriptions in this module.

## Persistence and lifecycle

Module 19 evolves the existing `webhook_configs` table with owner, description, status, update timestamp, and optimistic `config_version` columns. `ACTIVE`, `DISABLED`, and `ARCHIVED` are supported; archived endpoints cannot be edited, activated, or rotated and are excluded from owner listings. Existing admin integration responses were hardened to stop returning secret material.

## UI and boundaries

The management page is `/app/user/webhooks/index.html` and uses the existing static JavaScript conventions. It displays configuration state only; it does not display delivery history or claim connectivity/delivery health.

Modules 20–22 and Calendar Integration were not implemented or changed by this module.
