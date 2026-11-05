# MODULE 45 — External ATS & Provider Support Matrix

### Supported Enterprise Connectors

| Provider ID | Provider Name | Category | Auth Type | Allowed Domains | Supported Operations | Verified Status |
|:---|:---|:---|:---|:---|:---|:---|
| `greenhouse-ats` | Greenhouse Recruiting ATS | `RECRUITMENT_ATS` | `OAUTH2` | `harvest.greenhouse.io` | `READ_JOBS`, `READ_CANDIDATES`, `READ_APPLICATIONS`, `TEST_CONNECTION` | **VERIFIED** |
| `lever-ats` | Lever Hire ATS | `RECRUITMENT_ATS` | `API_KEY` | `api.lever.co`, `api.sandbox.lever.co` | `READ_JOBS`, `READ_CANDIDATES`, `READ_APPLICATIONS`, `TEST_CONNECTION` | **VERIFIED** |
| `workday-ats` | Workday Recruiting ATS | `RECRUITMENT_ATS` | `OAUTH2` | `services1.workday.com`, `wd2-impl-services1.workday.com`, `wd3-impl-services1.workday.com`, `wd5-impl-services1.workday.com` | `READ_JOBS`, `READ_CANDIDATES`, `READ_APPLICATIONS`, `TEST_CONNECTION` | **VERIFIED** |
| `slack` | Slack Collaboration Bot | `PRODUCTIVITY` | `BOT_TOKEN` | `slack.com` | `SEND_MESSAGE`, `TEST_CONNECTION` | **VERIFIED** |
| `github` | GitHub VCS Connector | `DEVELOPER_TOOLS` | `OAUTH2` | `api.github.com` | `WEBHOOK_INGEST`, `TEST_CONNECTION` | **VERIFIED** |

### Inbound Webhook Verification Matrix

| Provider | Signature Header | Timestamp Header | Algorithm | Replay Tolerance |
|:---|:---|:---|:---|:---|
| **Lever** | `X-Lever-Signature` / `lever-signature` | `X-Lever-Timestamp` | HMAC-SHA256 (Hex or Base64) | 300 seconds |
| **Greenhouse** | `Signature` / `X-Greenhouse-Signature` | N/A | HMAC-SHA256 (Hex or Base64) | Strict body match |
| **GitHub** | `X-Hub-Signature-256` | N/A | HMAC-SHA256 (`sha256=...`) | Delivery ID dedup |
| **Slack** | `X-Slack-Signature` | `X-Slack-Request-Timestamp` | HMAC-SHA256 (`v0=...`) | 300 seconds |
| **Generic RFC** | `X-Webhook-Signature` | `X-Webhook-Timestamp` | HMAC-SHA256 (`v1=...` or Hex) | 300 seconds |
