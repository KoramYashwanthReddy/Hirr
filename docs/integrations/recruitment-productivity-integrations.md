# Recruitment and productivity integrations

## Current status

This module currently exposes one genuinely registered recruitment adapter:
Greenhouse Harvest v3 (`greenhouse-ats`). It uses the existing integration
catalog, OAuth transaction/state handling, credential vault, ownership checks,
RBAC, adapter registry, SSRF-safe HTTP client, lifecycle state machine, and
activity audit log. Calendar integrations are intentionally out of scope.

## Greenhouse Harvest v3

Authentication is OAuth 2.0 Authorization Code Grant for Greenhouse partner
integrations. The client ID and secret are server configuration; access and
refresh tokens are stored only in the existing credential vault. Required
scopes are `harvest:candidates:list`, `harvest:job_posts:list`, and
`harvest:applications:list` (subject to the scopes approved for the Greenhouse
client). Greenhouse v1/v2 API keys are not supported because those APIs were
deprecated on August 31, 2026.

The adapter performs read-only retrieval against the documented v3 endpoints:

- `READ_CANDIDATES`
- `READ_JOBS`
- `READ_APPLICATIONS`
- `TEST_CONNECTION`

Responses are provider records returned to the adapter caller. They are not
silently imported into HirrApp, and no bidirectional synchronization claim is
made. Pagination accepts the Greenhouse cursor returned by the caller.

Provider responses, tokens, and authorization headers are not logged. The
existing HTTP client enforces the Greenhouse host allowlist, bounded timeouts,
idempotent retries, rate-limit normalization, and private-network blocking.

## Not implemented

Lever, Ashby, Workable, BambooHR, Jira, Asana, Trello, external task creation,
calendar synchronization, internal candidate/job/application import, conflict
resolution, and persisted synchronization runs are not available. They must
not be presented as connected or operational until an adapter and end-to-end
tests are added.

## Verification

Automated tests use controlled HTTP doubles only. No live Greenhouse account or
production credential was used. Configure the server-side OAuth client values
and perform a controlled live validation before enabling production use.
