# Recruitment integration import and conflict handling

## Scope

Module 16B currently supports importing Greenhouse Harvest v3 **jobs** only. A job is imported into the owning HirrApp company as a `JobPosting` with status `DRAFT`; importing never publishes a job or triggers notifications.

Greenhouse candidates and applications are read by the adapter but are reported as `UNSUPPORTED`. HirrApp currently has no dedicated candidate domain model, and `JobApplication` does not have the required job/candidate relationships for a safe tenant-owned import. No replacement entities or fabricated relationships were introduced.

## Mapping identity and tenant safety

`integration_external_resource_mappings` is unique on `(instance_id, resource_type, external_resource_id)`. Provider and instance are therefore part of identity: the same external ID from another provider or another integration instance is not reused. Each mapping stores the internal type and ID plus company ownership. Mappings are created in the same transaction as the internal job.

The integration instance is authorized before a run is queued, and job persistence requires a valid company on the instance. The company ID is taken from the server-side integration instance, never from the provider payload or client request.

## Job mapping rules

The stable provider `id` and nonblank `name` are required. Supported fields are title, description/content, location name, first department name, and employment type. Values are trimmed and bounded. Unknown or absent values remain null; no arbitrary status is inferred. External HTML is stored as ordinary text and is not trusted by the frontend. Jobs are created as drafts and `postedBy` is the initiating user.

An existing mapping is a deterministic duplicate: the existing internal ID is retained and no second job is created. A database uniqueness constraint backs up the application check. There is currently no automatic email-based candidate matching, merge, last-write-wins update, or external overwrite of internal records.

## Counters and item history

`recordsDiscovered` counts provider records returned. `recordsProcessed` counts records that reached import handling. `recordsImported` counts successfully committed new jobs. `recordsUpdated` and `recordsConflicts` are reserved for future supported policies; duplicate records increment both the skipped and duplicate counters. Unsupported, skipped, and failed records create an item with a safe reason code and message. A run is partially successful when it completes with skips or item failures.

Import item history is available at:

`GET /api/v1/integrations/instances/{instanceId}/sync-runs/{runId}/import-items`

The existing synchronization run endpoints provide the aggregate summary and pagination. All endpoints verify instance and run ownership through the existing integration authorization path.

## Transaction and recovery boundaries

Provider HTTP calls occur outside the item persistence transaction. Each supported item commits its internal `JobPosting` and external mapping atomically. Checkpoints are written after a provider page's item processing, and retries replay safely because mappings make the operation idempotent. Provider timeouts, rate limits, and availability failures use the existing recoverable synchronization state; item validation failures do not expose raw payloads.

## Future extension

Additional providers should normalize their response into the adapter's `records` representation while keeping provider-specific parsing inside the adapter. A new resource type should only be enabled after its internal model, required relationships, ownership rules, field mappings, and persistence tests exist.

## Verification

Use the repository Maven configuration with the local Maven cache, then run focused synchronization, adapter, and frontend integration tests. Live Greenhouse credentials are not required for unit tests; provider contract fixtures should be used for pagination, malformed responses, rate limits, and empty pages.
