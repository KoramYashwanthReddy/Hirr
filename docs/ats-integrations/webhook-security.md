# MODULE 45 — Webhook Security & SSRF Protection Architecture

### 1. Cryptographic Signature Generation & Verification

HirrApp strictly enforces HMAC-SHA256 signatures for both outbound deliveries and inbound callback ingestion.

#### Outbound Signatures (`WebhookSignature`):
- Computed over exact raw payload bytes using the tenant endpoint's dedicated secret.
- Formatted as `v1=<hex_encoded_mac>`.
- Client receivers verify this signature using constant-time string comparison (`MessageDigest.isEqual`) to avoid timing attacks.

#### Inbound Signature Verification (`InboundWebhookVerificationServiceImpl`):
- Evaluates inbound payloads against the secret stored in `IntegrationCredentialVaultService` or environment configuration.
- Constant-time comparison ensures immunity to timing-based side-channel attacks.

### 2. Replay Defense Engine

To prevent replay attacks:
- Webhooks must include a freshness timestamp (e.g. `X-Hyrr-Timestamp`, `X-Slack-Request-Timestamp`, `X-Lever-Timestamp`).
- Timestamps outside a 300-second (5 minute) tolerance window are rejected with `HTTP 400 Bad Request`.
- Idempotency deduplication checks `event_id` against `InboundWebhookEventRepository`. Duplicate receipts are recognized and returned as `DUPLICATE` without re-executing business effects.

### 3. Server-Side Request Forgery (SSRF) Defense

Configured destinations are audited through `OutboundNetworkSecurityService` and `WebhookDestinationValidator`:
1. **Scheme Enforcement**: Strictly requires `https://` (HTTP is denied unless explicitly enabled for dev).
2. **DNS & Resolution Validation**: Evaluates all resolved IP addresses for the target host.
3. **Blocked Ranges**:
   - Loopback: `127.0.0.0/8`, `::1`
   - RFC 1918 Private: `10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`
   - RFC 6598 Shared: `100.64.0.0/10`
   - Link-Local & Cloud Metadata: `169.254.0.0/16`, `169.254.169.254`, `fe80::/10`
   - Unique Local IPv6: `fc00::/7`
   - Multicast: `224.0.0.0/4`, `ff00::/8`
   - IPv4-Mapped IPv6: `::ffff:127.0.0.1`, `::ffff:10.0.0.1`
4. **Port Restrictions**: Only standard outbound ports `80`, `443`, `8080`, `8443` are permissible.
5. **Redirect Defense**: HTTP client explicitly configured with `HttpClient.Redirect.NEVER` to prevent open-redirect SSRF bypasses.
