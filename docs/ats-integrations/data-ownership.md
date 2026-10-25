# MODULE 45 — Data Ownership Boundaries & Entity Management

### 1. Domain Ownership Matrix

| Entity | Owning Subsystem | Table Name | Storage Classification | Isolation Policy |
|:---|:---|:---|:---|:---|
| `IntegrationInstance` | Integration Platform | `integration_instances` | Relational (PostgreSQL) | Multi-tenant (`company_id` scoped) |
| `IntegrationCredentialSecret` | Vault Service | `integration_credential_secrets` | Encrypted Relational (AES-256-GCM) | Multi-tenant (`instance_id` reference) |
| `WebhookEndpoint` | Webhook Subsystem | `webhook_endpoints` | Relational (PostgreSQL) | Multi-tenant (`tenant_id` scoped) |
| `WebhookDelivery` | Delivery Engine | `webhook_deliveries` | Relational (PostgreSQL) | Ephemeral / Partitioned |
| `WebhookDeadLetter` | Recovery Engine | `webhook_dead_letters` | Relational (PostgreSQL) | Retained for 90 days |
| `InboundWebhookEvent` | Inbound Subsystem | `inbound_webhook_events` | Relational (PostgreSQL) | Deduplication index on `(provider, event_id)` |
| `SyncRun` | Synchronization | `integration_sync_runs` | Relational (PostgreSQL) | Multi-tenant (`instance_id` reference) |

### 2. Cross-Service Interaction Rules

- **Zero Direct Database Joins**: Neither the Jobs Service (Module 42) nor Applications Service (Module 44) directly references integration tables.
- **Event-Driven Integration Triggers**: Domain events (`JOB_POSTING_CREATED`, `APPLICATION_SUBMITTED`) are consumed asynchronously through internal event listeners or messaging topics.
- **Read-Only Remote ATS Operations**: Adapters execute read operations on remote platforms (`READ_JOBS`, `READ_CANDIDATES`, `READ_APPLICATIONS`) without directly overwriting or mutating local HirrApp domain entities unless explicitly orchestrated by an authorized synchronization job.
- **Port 5432 Safety Compliance**: All schema changes and queries adhere to the safety policy prohibiting tests or unverified migrations on PostgreSQL port 5432.
