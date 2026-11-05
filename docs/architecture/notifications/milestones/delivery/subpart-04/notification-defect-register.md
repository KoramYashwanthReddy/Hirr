# Notification Module 39 Defect Register

## 1. Overview
This register tracks defects, contract misalignments, and discrepancies discovered during Module 39 end-to-end integration testing, along with their root-cause analysis and resolutions.

## 2. Defects Identified & Resolved

| Defect ID | Description | Root Cause | Resolution | Status |
| :--- | :--- | :--- | :--- | :--- |
| **DEF-39-01** | `No value at JSON path "$.data.pageNumber"` in `testGetNotificationsEnvelope` | `PageResponse` in `hyrrapp-common` serializes pagination index as `page` and size as `size` rather than `pageNumber` and `pageSize`. | Updated test assertions to match canonical `PageResponse` envelope fields (`page` and `size`). | **RESOLVED** |
| **DEF-39-02** | `Status expected:<200> but was:<403>` on recovery status endpoint for SuperAdmin | `NotificationPrincipal.of()` automatically prepends `"ROLE_"` to the provided role claim. Providing `"ROLE_SUPER_ADMIN"` produced `"ROLE_ROLE_SUPER_ADMIN"`, which failed `@PreAuthorize("hasAnyRole('SUPER_ADMIN')")`. | Passed role name `"SUPER_ADMIN"` directly without leading `"ROLE_"` prefix. | **RESOLVED** |
| **DEF-39-03** | `NULL not allowed for column "TITLE"` during delivery reconciliation test | Test seeded in-flight `Notification` entity directly without setting `title` and `message` properties, violating PostgreSQL `NOT NULL` constraint. | Populated `title` and `message` values in test entity instantiation. | **RESOLVED** |
| **DEF-39-04** | `testQuietHoursDeferral` failed with `Expecting value to be true but was false` | Test obtained `nowTime = LocalTime.now()` from host system timezone (IST, UTC+5:30) while setting preference timezone to `"UTC"`. At ~00:48 IST, UTC time was ~19:18, falling outside the test's window of `23:48` to `01:48`. | Correctly generated time window in the user's preference timezone (`ZonedDateTime.now(ZoneId.of("UTC")).toLocalTime()`). | **RESOLVED** |
| **DEF-39-05** | `cannot find symbol: method channel(NotificationChannel)` in `NotificationDecisionRequestBuilder` | Builder field in Module 31 contract is named `requestedChannel`, not `channel`. | Corrected method invocation to `.requestedChannel(NotificationChannel.EMAIL)`. | **RESOLVED** |
| **DEF-39-06** | `testSensitiveDataSanitization` failed to redact token | `JWT_OR_BEARER_PATTERN` regex requires a complete 3-segment dot-separated JWT (`header.payload.signature`), but sample string only provided 1 segment. | Updated test input string to provide a well-formed 3-segment Bearer JWT token and `password: ...` pair. | **RESOLVED** |

## 3. Summary Metrics
- Total Defects Identified: **6**
- Critical Defects: **0**
- Major Defects: **3** (Contract & Authentication mismatches)
- Minor / Test Data Defects: **3**
- Unresolved Defects: **0**
- Test Pass Rate after Remediation: **100% (183/183)**

