# Support attachment security and lifecycle

**Aspect rating: 7/10, provisional source review.** This assessment covers attachment upload, visibility, malware scanning, storage metadata, download, deletion, and rescan.

## Implemented flow

```mermaid
flowchart TD
  U[Authenticated caller] --> T[Resolve ticket and verify ownership/scope]
  T --> V[Validate size, filename, extension, visibility, and identity]
  V --> S[Scan signatures, malware, and sensitive content]
  S -->|clean, scan passed| A[AVAILABLE]
  S -->|suspicious or sensitive| Q[QUARANTINED]
  S -->|scanner disabled, unavailable, or failed| F[SCAN_FAILED]
  A --> DB[Persist attachment metadata and storage key]
  Q --> DB
  F --> DB
  DB --> R[Ticket history and retention evidence]
  D[Metadata or download request] --> I[Load attachment from repository]
  I --> T2[Resolve ticket and server-owned company scope]
  T2 --> G{Public visibility and scan approved?}
  G -->|yes| H[Verify SHA-256 and return as attachment with nosniff]
  G -->|no| X[Reject or mask as not found]
```

## Changes in this pass

- Disabled scanning, missing scanner configuration, and unavailable ClamAV in fail-closed composite mode no longer produce downloadable files. A scan result is downloadable only when status is `AVAILABLE`, validation is `PASSED`, and malware scan is `CLEAN`.
- Sensitive data findings are quarantined for review. WebP signature validation was added, and download media types now come from the validated filename extension rather than the client-supplied content type.
- Attachment IDs, ticket lists, summaries, and storage keys are read from the database instead of seeded or process-local maps. Startup no longer creates fake attachment files or marks sample records clean. Upload metadata must persist before success is returned; a persistence failure triggers storage cleanup and an error.
- Service calls require caller ID and email. Support company scope now comes from the authenticated `UserPrincipal` and server-side scope resolver; request query parameters cannot broaden it. Visibility values outside `PUBLIC` and `INTERNAL` are rejected.
- Download listing, metadata, and summary use the same scan approval checks. Rescan and deletion state changes are persisted before returning success.
- Added `support_attachments` to consolidated `db/schema.sql`; manual migration `V296_2` removes the three historic placeholder records inserted by `V250_1`.

## API paths observed

| Method | Path | Access control in source |
|---|---|---|
| POST | `/api/v1/support/tickets/{ticketReference}/attachments` | `canUploadAttachment(ticketReference)` |
| GET | `/api/v1/support/tickets/{ticketReference}/attachments` | `canReadAttachments(ticketReference)` |
| GET | `/api/v1/support/tickets/{ticketReference}/attachments/summary` | `canReadAttachments(ticketReference)` |
| GET | `/api/v1/support/attachments/{attachmentId}` | Authenticated plus service-level ticket/scope check |
| GET | `/api/v1/support/attachments/{attachmentId}/download` | Authenticated plus service-level visibility, scope, scan, and digest checks |
| DELETE | `/api/v1/support/attachments/{attachmentId}` | Authenticated plus uploader/support check and retention hold |
| POST | `/api/v1/support/attachments/{attachmentId}/rescan` | Support roles plus service-level scope check |

## Remaining work before 10/10

- Run integration tests for requester, assigned support user, global admin, cross-company identity, internal-note attachment, infected file, sensitive data, scanner timeout/unavailable, database failure cleanup, restart persistence, and retention hold behavior.
- Verify ClamAV protocol behavior and production deployment health checks. The rule-based scanner is only a heuristic; it is not a malware verdict on its own.
- Replace local filesystem storage with a shared encrypted object store for multi-instance deployments, define key management and backup/restore, and exercise path/symlink and storage-integrity failure handling.
- Make file/object persistence and metadata/evidence writes recoverable across process crashes using staged upload state or an outbox/cleanup job. Current file storage and database writes are separate resources.
- Add immutable actor-attributed security events for download, deletion, rescan, quarantine release, and retention hold changes; define authorized quarantine release workflow.
- Page attachment list APIs and test tenant isolation and concurrency under load.

**Verification:** Maven compile passed with tests skipped. No integration tests, database migration, scanner daemon, or multi-instance storage environment was run. The 7/10 score reflects hardened source paths, not a 10/10 production readiness claim.
