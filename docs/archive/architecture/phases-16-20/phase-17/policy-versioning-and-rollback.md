# Module 17: Policy Versioning, Atomic Activation & Traceable Rollback

## 1. Versioned Persistence Schema
- **`notification_policies` (`NotificationPolicy`)**:
  - Holds the current master state, `status` (`DRAFT`, `ACTIVE`, `INACTIVE`, `ARCHIVED`), `activeVersionNumber`, `latestVersionNumber`, and `@Version lockVersion` for optimistic concurrency control.
- **`notification_policy_versions` (`NotificationPolicyVersion`)**:
  - Immutable append-only version history table with unique constraint `uk_notif_policy_ver (policy_id, version_number)`.
  - Records `versionNumber`, `status` (`DRAFT`, `ACTIVE`, `SUPERSEDED`, `ROLLED_BACK`), full rule snapshot (`scopeType`, `tenantId`, `targetPurpose`, `targetNotificationType`, `precedence`, `actionOutcome`, `assignedPriority`, `minPriority`, `maxPriority`, `allowedChannelsCsv`, `eligibleRecipientCategoriesCsv`, `effectiveFrom`, `effectiveUntil`), `changeReason`, `restoredFromVersion`, `actorId`, `actorRole`, `correlationId`, `createdAt`, and `activatedAt`.

## 2. Draft, Update & Atomic Activation Lifecycle
1. **Create Draft (`POST /api/v1/admin/notification-policies`)**:
   - Validates configuration via `validatePolicyRequest`.
   - Creates `NotificationPolicy` with `status = DRAFT`, `latestVersionNumber = 1`, `activeVersionNumber = null`, and saves `NotificationPolicyVersion` `v1` (`status = DRAFT`).
2. **Update Policy (`PUT /api/v1/admin/notification-policies/{policyKey}`)**:
   - Verifies `expectedLockVersion` against `policy.getLockVersion()`. If mismatched, throws `IllegalStateException` -> HTTP `409 Conflict` (`CONFLICT`).
   - Increments `latestVersionNumber` (`vN + 1`) and appends a new `NotificationPolicyVersion` snapshot without overwriting prior version rows.
3. **Atomic Activation (`POST /api/v1/admin/notification-policies/{policyKey}/activate`)**:
   - Executes inside a `@Transactional` boundary with optimistic lock verification.
   - Re-validates the policy configuration.
   - Transitions any previously `ACTIVE` version in `notification_policy_versions` to `SUPERSEDED`, marks the latest version `ACTIVE`, updates `policy.activeVersionNumber`, and invalidates the in-memory active policy cache.

## 3. Traceable Rollback (`POST /api/v1/admin/notification-policies/{policyKey}/rollback/{targetVersion}`)
- Rolling back to `targetVersion` **never deletes history**:
  - The currently active version is marked `ROLLED_BACK`.
  - A new version `v(latest + 1)` is created copying all validated attributes from `v(targetVersion)` with `restoredFromVersion = targetVersion` and `status = ACTIVE`.
  - `policy.activeVersionNumber` and `policy.latestVersionNumber` advance to `v(latest + 1)`, and a `NOTIFICATION_POLICY_AUDIT` log entry records `action=ROLLBACK_POLICY_VERSION`, `previousVersion`, `newVersion`, and `restoredFromVersion`.

