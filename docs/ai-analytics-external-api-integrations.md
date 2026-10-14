# Module 17: AI, analytics, and external API integrations

## Audit result

HirrApp already had a provider registry, adapter registry, encrypted credential vault, integration ownership/RBAC, lifecycle/OAuth infrastructure, audit logging, and an integration-management frontend. The existing OpenAI adapter exposed a serious false-success path: `AI_SCREENING` returned `QUEUED` without contacting OpenAI. That path was replaced with a real, bounded Chat Completions request.

## Supported provider

OpenAI is the only AI provider marked executable in this module. Jira, Asana, Trello, Anthropic, Gemini, and external analytics providers are not advertised as implemented because no verified end-to-end adapter/use case exists for them.

### OpenAI capabilities

| Operation | Authentication | Behavior |
|---|---|---|
| `TEST_CONNECTION` | Vault-backed API key | Real `GET https://api.openai.com/v1/models` request |
| `AI_SCREENING` | Vault-backed API key | Real `POST https://api.openai.com/v1/chat/completions` request with configured model and bounded prompt |

Supported configured models remain the adapter's explicit allowlist: `gpt-4o`, `gpt-4o-mini`, `gpt-4-turbo`, and `gpt-3.5-turbo`. The operation accepts a prompt of at most 12,000 characters and caps generated output at 1,000 tokens. Provider usage metadata is returned when supplied by OpenAI; no historical usage table or pricing estimate is presented as implemented.

## Privacy and safety

The backend accepts only an explicit prompt and does not automatically load or transmit profiles, resumes, applications, credentials, or company records. Prompt and response bodies are not persisted or logged. The system instruction treats supplied content as untrusted data, and AI output is returned as untrusted text; it does not execute code, SQL, commands, or tools. Frontend guidance tells users not to include credentials or unrelated personal data.

## Authentication and tenancy

API keys are stored and retrieved through the existing credential vault. The AI endpoint first resolves the integration instance through the existing ownership and authorization service, requires the provider to be `openai-screening`, and requires an enabled, connected instance. Client-supplied company or owner identifiers are not accepted.

Endpoint:

`POST /api/v1/integrations/instances/{instanceId}/ai/screen`

Request:

```json
{"prompt":"Evaluate this explicitly supplied recruitment text."}
```

The response uses the existing `ApiResponse` envelope and contains only provider operation status, generated content, model metadata, and provider-reported usage when present. Credentials are never returned.

## Reliability and SSRF

The existing `AdapterHttpClient` supplies fixed timeouts, strict `api.openai.com` allowlisting, private-address/metadata blocking, safe request logging, bounded idempotent retries, and normalized 401/403/429/5xx handling. The OpenAI mutation is a fixed POST and is not blindly retried by the shared client.

## Analytics and usage limitations

HirrApp's internal analytics endpoints remain separate product analytics and were not duplicated. This module does not claim external analytics-provider synchronization, quota enforcement, cost calculation, or historical AI usage reporting. Those require a separately designed tenant-scoped usage model and verified provider billing semantics.

## Testing

Controlled adapter tests cover configuration validation, missing API keys, real request construction, response mapping, prompt-size validation, invalid credentials, inaccessible models, rate limiting, provider outages, timeout normalization, malformed JSON, missing choices/content, missing usage metadata, oversized responses, and secret non-disclosure. Controller tests cover authorization-before-vault access, disabled-instance rejection, provider restriction, and successful authorized dispatch. The focused Module 17 regression run passed 15 OpenAI/HTTP tests plus the applicable integration, lifecycle, ownership, OAuth, Greenhouse, Slack, and registry tests. The full repository Maven run was attempted and reported 1,072 tests with 30 failures and 85 errors, primarily unrelated fixture/cleanup failures; it is not used as Module 17 acceptance evidence. Live OpenAI verification requires deployment credentials and was not claimed without them.
