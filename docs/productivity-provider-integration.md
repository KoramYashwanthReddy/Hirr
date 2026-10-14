# Module 16C: Slack productivity integration

## Provider selection

Slack was selected as the first productivity provider because HirrApp already had a real Slack adapter, OAuth endpoints, encrypted credential-vault integration, lifecycle/revocation support, an existing notification delivery path, and controlled tests. Jira, Asana, and Trello were not advertised because their adapters and OAuth contracts are not implemented here.

## Implemented capabilities

The provider adapter exposes only these operations:

| Operation | Purpose | Access | Mutating | Retry behavior |
|---|---|---|---|---|
| `TEST_CONNECTION` | Verify the token with Slack `auth.test` | OAuth access token | No | Uses bounded adapter handling |
| `READ_WORKSPACE` | Retrieve safe workspace/user identifiers from `auth.test` | OAuth access token | No | Bounded GET retries |
| `READ_CHANNELS` | Read authorized public/private channels through `conversations.list` | `channels:read`, `groups:read` as applicable | No | Bounded GET retries; Slack 429 uses `Retry-After` |
| `SEND_NOTIFICATION` | Post a recruitment notification through `chat.postMessage` or the existing webhook delivery path | `chat:write` for OAuth | Yes | No blind retry for POST mutations |

No arbitrary Slack URL or method is accepted from the client. Provider URLs are fixed in the adapter and protected by the existing domain allowlist/SSRF checks. Pagination uses Slack's opaque `next_cursor`; provider-returned URLs are never followed.

## Authentication and credential handling

The OAuth authorization-code flow uses the existing state validation, redirect validation, token exchange, vault encryption, ownership checks, and disconnect/revocation lifecycle. Slack OAuth configuration is server-side and uses:

- `hyrrapp.integration.oauth.slack.client-id`
- `hyrrapp.integration.oauth.slack.client-secret`

Required OAuth scopes are limited to `chat:write`, `channels:read`, and `groups:read` for the implemented operations. Tokens are never placed in integration metadata, DTOs, browser storage, or logs. Empty defaults are used for local configuration; real credentials must be supplied through deployment configuration.

## Tenant and permission rules

Slack instances use the existing integration instance ownership model. Every lifecycle and operation request must resolve the instance through the existing authorization service. Company-owned Slack connections are available only to authorized users of that company; personal instances are not implicitly accessible to company administrators. External authorization does not grant HirrApp permissions.

## API and frontend

Existing integration catalog, instance lifecycle, OAuth, validation, disconnect, and notification endpoints are reused. The integration UI displays Slack's implemented capabilities and real connection status. Notification delivery uses the existing validated delivery workflow; unsupported arbitrary resource operations are not shown.

## Reliability and audit

The shared `AdapterHttpClient` applies connection/request timeouts, SSRF protection, secret-redacted logs, bounded retries for idempotent GET requests, and normalized handling for 401, 403, 429, and provider availability failures. Slack 429 responses preserve the provider's retry delay through `AdapterRateLimitException`. Lifecycle and external operation activity continue through the existing audit/logging infrastructure.

## Testing and limitations

The adapter tests use controlled HTTP responses and cover metadata, missing credentials, successful and rejected connection checks, safe notification failure, workspace reads, channel pagination, unsupported operations, and token-free request construction. Live Slack verification remains pending until deployment credentials and a test workspace are available. Slack channel membership and private-channel visibility remain governed by the scopes and authorization of the connected Slack app.

To add another provider, implement the existing `IntegrationAdapter`, register server-controlled OAuth metadata, add provider-specific fixtures and failure tests, seed accurate catalog metadata, and wire only operations that have verified authentication, ownership, and permission behavior.
