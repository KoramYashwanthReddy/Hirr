# Support System Production Readiness Review

**Review date:** 2026-11-14  
**Scope:** Current support domain under `src/main/java/com/hyrrapp/modules/support`, related migrations/configuration, backend tests, and support UI paths.  
**Decision:** **Not production ready for customer or financial data.**  
**Readiness rating:** **3/10 (pre-production prototype with broad functional coverage).**

## Executive assessment

The repository contains a wide support feature set: ticket intake and lifecycle, role and permission governance, tenant/team scope, conversations and notes, attachments, queues and assignment, SLA and escalation, knowledge, customer verification, billing investigations, trust and safety, and operational dashboards. This breadth is useful, but feature breadth and architecture catalogs do not establish production behavior. The critical end-to-end controls are inconsistent: several controllers fabricate a user identity when resolution fails; attachment security can explicitly bypass scanning; the reliable-delivery surface is backed by sample JSON and process memory rather than a durable outbox; and attachment storage is local disk. These are release-blocking risks.

This assessment is based on current source, not the older repository audit document (which says the support domain was not yet implemented and is stale). I inspected the main request paths, authorization evaluator, attachment validation/storage, delivery governance implementation, schema/migration set, support test inventory, and deployment configuration references. This is a static repository review, not a live deployment, penetration test, full suite execution, or load test.

## Release blockers

| Severity | Finding | Evidence and impact |
|---|---|---|
| **Critical** | Fallback identities are used in authenticated support actions. | `SupportTicketController` substitutes user ID `2L` when email lookup fails and supplies a hard-coded support email when authentication is missing. `SupportConversationController` also returns `2L` and a fabricated email. Similar patterns exist in chat and verification controllers. This can attribute writes to the wrong user and may make ownership checks act on a shared identity. Remove fallbacks; require an authenticated principal with a validated stable user ID and email, otherwise fail closed. See [SupportTicketController.java](../../src/main/java/com/hyrrapp/modules/support/ticket/controller/SupportTicketController.java), [SupportConversationController.java](../../src/main/java/com/hyrrapp/modules/support/conversation/controller/SupportConversationController.java). |
| **Critical** | Attachment validation has a bypass mode that marks content available. | `AttachmentValidationPipelineImpl.processAttachment` returns `AVAILABLE` with `SECURITY_DISABLED` when `hyrrapp.support.attachment.security.enabled=false`. This setting must be prohibited in production or removed from production behavior. Further, composite mode treats a clean heuristic scan as clean if ClamAV is unavailable; the implementation must have a documented, tested fail-closed production policy. See [AttachmentValidationPipelineImpl.java](../../src/main/java/com/hyrrapp/modules/support/attachment/security/AttachmentValidationPipelineImpl.java) and [AttachmentSecurityProperties.java](../../src/main/java/com/hyrrapp/modules/support/attachment/security/AttachmentSecurityProperties.java). |
| **Critical** | The “reliable delivery/outbox” API is not an outbox implementation. | `ReliableDeliveryServiceImpl` loads catalog JSON into in-memory maps/lists, returns hard-coded fallback metrics/sample records, and “retry” only changes an in-memory DTO status. A restart loses state; no transaction couples domain writes to events. This cannot guarantee zero-loss delivery or durable retries. Replace with a database-backed transactional outbox, leased dispatcher, durable inbox/idempotency, retry/dead-letter state, and operational metrics. See [ReliableDeliveryServiceImpl.java](../../src/main/java/com/hyrrapp/modules/support/delivery/service/impl/ReliableDeliveryServiceImpl.java). |
| **High** | Attachment storage is instance-local filesystem storage with no encryption-at-rest guarantee. | `LocalFileSystemSupportAttachmentStorageService` writes directly beneath a local path. This is not shared across replicas and has no demonstrated encryption, backup, lifecycle, or disaster-recovery guarantees. Production should use private object storage with KMS-backed encryption, retention/versioning, malware quarantine, and narrowly scoped time-limited access. See [LocalFileSystemSupportAttachmentStorageService.java](../../src/main/java/com/hyrrapp/modules/support/attachment/storage/LocalFileSystemSupportAttachmentStorageService.java). |
| **High** | Authorization is split between method security, evaluator checks, and service parameters; the fail-closed behavior is not uniform. | `SupportSecurityEvaluator` has useful requester and company-scope checks, but missing ticket records often return `true` to defer to downstream behavior; several endpoints accept client `companyScope`; support role detection is implemented separately across controllers. Each data operation must enforce ownership/tenant scope in the service/repository query, regardless of controller pre-check. Establish one principal/tenant context and central policy, and test every endpoint for IDOR and cross-tenant access. |
| **High** | The persistence and migration scheme needs a single verified deployment path. | The support domain spans migrations `V228_1` onward while the repository also uses a manually assembled `schema.sql` and custom migration governance. The review did not establish that every supported production deployment applies all support migrations exactly once and validates the resulting schema. Make migration execution deterministic, checksum/versioned, deployment-gated, and tested against a clean database and an upgrade fixture before release. |

## Major production gaps

- **Message and audit durability:** verify the actual conversation, note, ticket history, and external notification writes use transactional boundaries and cannot expose internal notes through customer APIs, email, or webhooks. Email dispatch currently catches and suppresses delivery exceptions in the controller; dispatch should be asynchronous and durable through the outbox, with a visible retry state.
- **Concurrency and idempotency:** ticket creation, status transitions, assignment, refunds, and external webhook processing need duplicate-request protection, optimistic/pessimistic concurrency where appropriate, and deterministic idempotency keys. Verify duplicate and race behavior against PostgreSQL, not only mocked repositories.
- **Data protection:** establish attachment encryption, DLP/redaction behavior, secrets and payment-data handling, retention execution, legal hold, deletion, access audit, backup/restore, and data residency policy. Current scanner comments/configuration alone do not prove these controls.
- **Operational readiness:** production SLOs, alerting, tracing/correlation IDs, queue depth and delivery-lag dashboards, backup restoration evidence, capacity/load results, incident/runbook ownership, and tested rollback/forward-only migration procedures are not evidenced by the inspected source.
- **Frontend/API alignment:** the support surface is spread across legacy admin and user workspaces. Validate every shipped customer and agent flow against actual API contracts and authorization behavior; mock-based governance UI tests are not end-to-end evidence.
- **Feature breadth vs. maintainability:** 1,290 Java source files are under the support package. Multiple governance/catalog/architecture surfaces and specialized workflows add operational complexity. Define the supported MVP, retire sample/catalog-backed “operational” screens, and document owners and service boundaries before scaling the feature set.

## Positive evidence

- Clear domain separation by support capability and substantial focused unit/integration/security test coverage exists in `src/test/java/com/hyrrapp/modules/support`.
- The ticket and attachment APIs generally apply method-level authorization, and the security evaluator includes requester ownership, support permissions, and company-scope checks.
- Attachment processing has file signature checks, quarantine outcomes, sensitive-data inspection hooks, ClamAV integration, checksum support, and path traversal defenses.
- The repository includes detailed requirements, role/permission matrices, architecture records, audit docs, and incremental SQL changes. These are useful inputs to a release checklist but are not substitutes for validating runtime behavior.

## Readiness scorecard

| Area | Score / 10 | Assessment |
|---|---:|---|
| Functional coverage | 7 | Broad workflow coverage; runtime completeness varies by module. |
| Architecture and maintainability | 5 | Sensible domain decomposition, but very large scope and catalog/sample implementations blur real capabilities. |
| Authentication and authorization | 3 | Multiple layers exist, but fabricated identity fallback and uneven enforcement block release. |
| Tenant isolation | 4 | Scope-aware design exists; must be enforced in all repository queries and proven with adversarial tests. |
| Persistence and event delivery | 2 | Durable business tables exist, but the advertised delivery/outbox governance implementation is in-memory/sample data. |
| Attachment security and privacy | 3 | Several controls exist, with a scanner bypass and local non-shared storage. |
| Testing evidence | 5 | Large targeted test inventory; no full test execution or production-like E2E evidence was collected in this review. |
| Operations and deployment | 2 | Production SLO, scaling, restore, and rollout evidence is absent from this review. |

**Overall: 3/10.** The support system is **not ready for production**. Do not enable customer file uploads, financial-support actions, or cross-tenant agent operations in production until all critical/high findings are fixed and independently verified.

## Required remediation order

1. Remove all fabricated user ID/email fallbacks and derive identity only from a validated authenticated principal.
2. Enforce attachment scanning fail-closed in production; reject startup/configuration if scanning is disabled or required scanner policy is unmet.
3. Implement and wire a durable transactional outbox/inbox; remove sample metrics and in-memory retry behavior from operational endpoints.
4. Move attachments to private shared object storage with encryption, quarantine isolation, retention, and tested authorization on every read/download.
5. Make tenant ownership part of service/repository queries and add adversarial cross-tenant and internal-note leakage coverage for every support endpoint.
6. Verify migrations from clean and upgrade databases, then execute backend/frontend suites and production-like integration tests. Add concurrency, failure/retry, security, and load tests for stated SLOs.
7. Complete deployment readiness: secrets/config validation, observability/alerts, backup restore, incident runbooks, rollout and rollback drills, and security review.

## Verification limits

No tests were executed as part of this review. No production credentials, cloud infrastructure, live SMTP/ClamAV, or customer data were accessed. The working tree already contained numerous modified and untracked files before this report was added; those changes were left untouched.
