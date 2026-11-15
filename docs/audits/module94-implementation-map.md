# Module 94 — Implementation Map & Governance Specification
## External Integration Service, Webhooks & Integration Contract Governance

**Phase 19:** Automation, Notifications & Integrations  
**Module:** 94 of 120  
**Status:** In Progress / ACTIVE  

---

### 1. Architectural Scope & Boundary Definition
- **Module 91 Boundary:** Workflow rules can trigger webhook publication (`AUTOMATION_ACTION_EXECUTED`), but Module 94 does not evaluate workflow conditions or rule triggers.
- **Module 92 Boundary:** Webhooks deliver external machine-to-machine events. They do not duplicate user notification templates, quiet hours, or user email/in-app preferences.
- **Module 93 Boundary:** Outbound webhook deliveries are enqueued and retried using Module 93's durable background job infrastructure (`WEBHOOK_OUTBOUND_DELIVERY`). Module 94 classifies the HTTP delivery outcome (success, retryable failure, terminal failure) and updates delivery records, while Module 93 manages the retry backoff and worker claiming.
- **Module 95 Boundary:** Module 94 exposes structured delivery records, latency, response codes, and sanitized failure summaries; it does not build Module 95's full automation failure investigation workspace.
- **Auditor Zero-Mutation Guard:** `ROLE_SUPPORT_AUDITOR` is strictly read-only across all integration configurations, subscriptions, secret rotations, revocations, and delivery replays.

---

### 2. Security & Delivery Invariants
- **SSRF Protection:** Endpoint URLs must use `https://` (or `http://` in local development). All loopback addresses (`127.0.0.1`, `localhost`, `::1`), private ranges (`10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`), link-local (`169.254.0.0/16`), cloud metadata (`169.254.169.254`), and credentials in URLs are blocked.
- **Cryptographic Signing:** HMAC-SHA256 signature generated over exact raw request body bytes and transmitted via `X-HirrApp-Signature: v1=<hex>` accompanied by `X-HirrApp-Timestamp`. Constant-time comparison (`MessageDigest.isEqual`) and 5-minute replay window are enforced.
- **Secret Lifecycle:** Secrets are masked in all standard API responses (`whsec_***`). Plaintext secret is only returned once during initial creation or explicit rotation.
- **Tenant Isolation:** Integrations and subscriptions are strictly tenant-scoped (`tenantId`); cross-tenant access, subscription, or delivery manipulation is denied.

---

### 3. Database Schema (`V295_8`)
- `support_external_integrations`
- `support_webhook_subscriptions`
- `support_webhook_deliveries`
- `support_inbound_webhook_records`
- `support_integration_audit_events`

---

### 4. API Surface (`/api/v1/support/integrations/**`)
1. `GET /api/v1/support/integrations` — List integrations (filtered by tenant/status).
2. `GET /api/v1/support/integrations/{integrationId}` — Get integration details and health.
3. `POST /api/v1/support/integrations` — Register new integration (Admin/Manager).
4. `PUT /api/v1/support/integrations/{integrationId}` — Update integration configuration.
5. `POST /api/v1/support/integrations/{integrationId}/rotate-secret` — Rotate signing secret.
6. `POST /api/v1/support/integrations/{integrationId}/revoke` — Revoke integration.
7. `GET /api/v1/support/integrations/{integrationId}/subscriptions` — List subscriptions.
8. `POST /api/v1/support/integrations/{integrationId}/subscriptions` — Create webhook subscription with SSRF validation.
9. `PUT /api/v1/support/integrations/subscriptions/{subscriptionId}` — Update subscription.
10. `GET /api/v1/support/integrations/deliveries` — List delivery records.
11. `POST /api/v1/support/integrations/deliveries/{deliveryId}/replay` — Replay delivery.
12. `GET /api/v1/support/integrations/events/contracts` — List event contracts and schemas.
13. `POST /api/v1/support/integrations/events/preview` — Preview signed event envelope.
14. `POST /api/v1/support/integrations/inbound/{integrationKey}` — Inbound webhook receiver with HMAC signature verification.
15. `GET /api/v1/support/integrations/dashboard` — Integration health and delivery KPI metrics.

