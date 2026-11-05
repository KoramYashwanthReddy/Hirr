# Module 16D verification and hardening

## Audit method

The audit reviewed the working tree, provider registry, adapter registry, OAuth configuration, vault APIs, ownership and authorization services, synchronization entities/services/workers, import mappings, schema, integration UI, and focused tests. Existing uncommitted work was preserved; Calendar Integration was not modified.

## Capability matrix

| Capability | Status | Evidence |
|---|---|---|
| Provider catalog | Verified | Slack and Greenhouse catalog entries reconcile executable adapter state |
| OAuth connection | Partial | Existing state/redirect/token flow and Slack OAuth registry tests; no live credentials |
| Credential security | Verified by focused tests | Vault API is backend-only; adapters receive decrypted credentials internally; no token DTOs/logs |
| Greenhouse connection testing | Verified in fixture tests | Harvest v3 `candidates?per_page=1` request and safe error handling |
| Greenhouse read operations | Verified in fixture tests | `READ_JOBS`, `READ_CANDIDATES`, `READ_APPLICATIONS`, cursor extraction, empty page, rate-limit tests |
| Synchronization | Partial | Persistent runs, authorization, checkpoints, bounded pages, partial status; no full persistence suite run |
| Checkpoint recovery | Partial | Durable cursor checkpoints and atomic recovery claim exist; database-backed recovery test not run |
| Job import | Verified by unit tests | Company-owned draft `JobPosting`, mapping uniqueness, idempotent duplicate handling |
| Candidate import | Unsupported | No dedicated candidate domain model; explicitly reported unsupported |
| Application import | Unsupported | Existing application lacks required job/candidate relationships; explicitly reported unsupported |
| Conflict resolution | Partial | Duplicate/unsupported/failed item policies exist; interactive conflict resolution is not implemented |
| Slack productivity provider | Verified by controlled adapter tests | OAuth metadata, workspace read, channel read/pagination, notification mutation |
| Tenant isolation | Partial | Existing instance authorization is reused and tested indirectly; dedicated cross-tenant Module 16D suite not run |
| Frontend workflows | Partial | Real status/counters, Slack resource panel, Greenhouse sync/import panel; dedicated UI integration suite not run |
| Audit logging | Partial | Existing lifecycle audit plus synchronization completion audit; item-level audit events are not separate records |

## Hardening fixes

1. Restricted recruitment synchronization runs to `READ_JOBS`, `READ_CANDIDATES`, and `READ_APPLICATIONS`. Slack workspace/channel operations now use dedicated, provider-scoped endpoints and cannot be routed through the recruitment importer.
2. Added atomic queued-run claiming with a database update, preventing duplicate workers from processing the same queued run.
3. Added Greenhouse empty-page, cursor, and rate-limit regression tests.
4. Added Slack workspace/channel operation tests and verified no arbitrary provider URL is followed.
5. Kept Slack catalog metadata synchronized for older databases where the provider was seeded before the adapter became executable.

## Synchronization and import findings

Module 16A/16B are implemented but not fully persistence-verified in this environment. Job import is intentionally draft-only and uses server-side instance company ownership. Mapping identity is `(instance_id, resource_type, external_resource_id)`. Candidate/application imports and interactive conflict resolution remain unsupported and are documented as such.

## Exact verification commands

Executed successfully:

```text
mvn -Dmaven.repo.local=... -o clean compile
mvn -Dmaven.repo.local=... -o -Dtest=GreenhouseAtsAdapterTest,SlackAdapterTest,SynchronizationServiceImplTest,RecruitmentImportServiceTest,OAuthProviderConfigRegistryTest,IntegrationAdapterRegistryTest test
node --test src/test/javascript/integration-adapter.test.mjs
node --check src/main/resources/static/app/integrations/script.js
node --check src/main/resources/static/app/integrations/core/api.js
git diff --check -- src/main/resources/schema.sql
```

The focused Maven run passed 27 tests. The frontend test run passed 8 tests. A previous Module 16B focused run passed 15 tests before this hardening pass.

## Not run / remaining work

- Full Maven test suite: NOT RUN.
- Database-backed persistence, migration, concurrency, and security integration suites: NOT RUN.
- Live Slack and Greenhouse provider verification: NOT RUN; real credentials and test tenants are unavailable.
- Full browser end-to-end connection/import/recovery workflows: NOT RUN.
- Interactive conflict review/resolution: not implemented.

Module 16 should remain `PARTIALLY COMPLETE` until database-backed authorization/recovery tests, full frontend workflow tests, and live-provider smoke tests are executed.
