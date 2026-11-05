# Module 16: Test & Verification Results

## 1. Automated Verification Suite
**Test Class**: `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module16SuperAdminNotificationControlCenterTest.java`

### 1.1 Verified Test Scenarios
1. **`testControlCenterRoleBasedAccessControl`**:
   - Verifies unauthenticated `GET` requests to `/registry` and `/dashboard` return `401 Unauthorized`.
   - Verifies forged `X-User-Id` + `X-User-Role: SUPER_ADMIN` headers without a valid `X-Internal-Service-Key` are rejected with `401 Unauthorized`.
   - Verifies standard `USER`, `RECRUITER`, and `COMPANY_ADMIN` JWTs receive `403 Forbidden`.
   - Verifies `SUPERADMIN` and `SUPER_ADMIN` JWTs receive `200 OK` on both `/api/v1/admin/notification-control-center/*` and `/api/v1/admin/notification-deliveries/control-center/*`.
2. **`testGlobalNotificationRegistryFilteringSortingAndPagination`**:
   - Seeds live `INTERVIEW_CREATED` notifications and verifies `observedVolume24h` enrichment (`2`).
   - Verifies filtering by `producer=hyrrapp-interview-service` and `purpose=ESSENTIAL_SECURITY_AND_COMPLIANCE` (`4` mandatory types with `MANDATORY_NON_OVERRIDABLE` policy).
   - Verifies sorting by `volume` descending and bounded page size clamping (`size=200` -> `50`).
3. **`testServiceAndDependencyInventoryTruthfulness`**:
   - Verifies live database connectivity (`databaseConnected=true`), overall status `OPERATIONAL_WITH_SIMULATED_CHANNELS`, `OPERATIONAL` status on `hyrrapp-notification-service`, `SIMULATED` status on `notification-email-adapter` (`hyrrapp.email.enabled=false`), and `PLANNED` status on `notification-sms-push-channels`.
4. **`testOperationalDashboardMetricsAndValidation`**:
   - Seeds recent (`-2h`) and historical (`-10d`) notifications, `SENT`/`FAILED`/`SUPPRESSED` delivery records, and `PROCESSED`/`QUARANTINED` consumer inbox events.
   - Verifies exact counts in `24h` vs `30d` windows and explicit `metricAvailability` metadata (`EXACT_DB_QUERY` vs `UNAVAILABLE_IN_CURRENT_ARCHITECTURE`).
   - Verifies `400 Bad Request` on invalid window (`window=invalid_window`) and inverted custom range (`from > to`).
5. **`testSanitizedFailuresRedactsPiiAndSecrets`**:
   - Seeds a failed delivery record and quarantined inbox event containing raw email `alice.candidate@example.com`, a raw Bearer JWT, `password=mySuperSecretSmtpPass123`, and `api_key=sk_live_9988776655`.
   - Verifies response masks email to `al***@example.com` and replaces tokens/secrets with `[REDACTED_TOKEN]` and `[REDACTED_SECRET]`.


## 2. Maven Surefire Execution Summary
- **Command**: `.\mvnw.cmd -f services/pom.xml -pl hyrrapp-notification-service test`
- **Total Tests Executed**: `56` (including all Module 11–16 & Architecture Isolation suites)
- **Failures**: `0`
- **Errors**: `0`
- **Skipped**: `0`
- **Status**: `BUILD SUCCESS`
