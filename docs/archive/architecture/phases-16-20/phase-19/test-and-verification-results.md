# Module 19 — Test and Verification Results

## 1. Automated Execution Summary

- **Command Executed**: `.\mvnw.cmd -f services/pom.xml -pl hyrrapp-notification-service test`
- **Total Tests Executed in `hyrrapp-notification-service`**: **80 tests** (`6` comprehensive end-to-end integration tests in [`Module19SuperAdminEmailTemplateStudioTest`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module19SuperAdminEmailTemplateStudioTest.java) + `74` regression tests across Modules 11–18)
- **Exit Code**: `0` (`0` failures, `0` errors, `0` skipped)

---

## 2. Module 19 Test Suite Breakdown (`Module19SuperAdminEmailTemplateStudioTest`)

1. **`templateLibrarySeedsAndFiltersCorrectly`**:
   - Verifies baseline seeding of all 7 canonical Module 18 templates (`en` + `ar` RTL) and locale filtering.
2. **`authorizationEnforcedStrictlyAcrossRoles`**:
   - Verifies `401` for unauthenticated calls, `403` for `USER`, `403` for `COMPANY_ADMIN`, and read-only enforcement (`200` on `GET`, `403` on `drafts`/`publish`/`rollback`) for `ADMIN_READONLY`.
3. **`savingDraftDoesNotChangeActivePublishedVersion`**:
   - Verifies saving draft `v2` sets `draftVersionNumber = 2` and `status = VALIDATED` while preserving `activeVersionNumber = 1` and active subject copy.
4. **`publishConcurrencyAndRollbackPreserveCompleteHistory`**:
   - Verifies stale `expectedLockVersion` returns `409 Conflict`, valid publish promotes `v2` to `PUBLISHED` and archives `v1`, `compareVersions` computes field diffs, and rollback to `v1` creates immutable `v3` (`restoredFromVersion = 1`) preserving all 3 versions in history.
5. **`validationBlocksXssAndUnsafeUrlsAndPreventsPublishingInvalidDrafts`**:
   - Verifies `<script>`, `onerror=`, `{{unresolvedToken}}`, and `javascript:` URLs mark draft `v2` as `VALIDATION_FAILED` and block publication with `400 Bad Request`.
6. **`controlledTestSendEnforcesAllowlistTruthfulBlockedStateAndRateLimits`**:
   - Verifies non-allowlisted recipients are rejected (`400 Bad Request`) and audited as `TEST_SEND_REJECTED`, allowlisted recipients in default safe config return `sent = false` / `BLOCKED_SMTP_PROVIDER_DISABLED` (`TEST_SEND_BLOCKED`), duplicate `idempotencyKey` replays safely, and exceeding `5` requests/minute returns `409 Conflict` (`RATE_LIMIT_EXCEEDED`).

