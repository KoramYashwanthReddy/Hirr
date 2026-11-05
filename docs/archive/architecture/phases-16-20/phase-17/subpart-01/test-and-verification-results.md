# Module 17: Test & Verification Results

## 1. Exact Command Executed
```powershell
.\mvnw.cmd -f services/pom.xml -pl hyrrapp-notification-service test
```
- **Exit Code**: `0` (`BUILD SUCCESS`)
- **Total Tests Executed**: `62`
- **Passed**: `62`
- **Failed**: `0`
- **Errors**: `0`
- **Skipped**: `0`

## 2. Module 17 Verification Suite Breakdown
**Test Class**: [`Module17NotificationPolicyServiceAndVersioningTest`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/Module17NotificationPolicyServiceAndVersioningTest.java) (`6` comprehensive multi-stage tests):
1. **`testPolicyPrecedenceHierarchyAndPriorityClamping`**:
   - Verifies specificity rank ordering (`TENANT_SCOPED (400)` > `NOTIFICATION_TYPE (300)` > `COMMUNICATION_PURPOSE (200)` > `GLOBAL_DEFAULT (100)`), priority clamping (`CRITICAL` clamped to `HIGH`), and channel restriction (`IN_APP` only).
2. **`testEqualPrecedenceConflictResolution`**:
   - Verifies deterministic conflict resolution when two active `NOTIFICATION_TYPE` policies have identical `precedence = 500` (`SUPPRESS` wins over `ALLOW` with `PolicyReasonCode.POLICY_CONFLICT_RESOLVED_RESTRICTIVE`).
3. **`testRecipientEligibilityConsentAndMandatorySecurityRules`**:
   - Verifies `CANDIDATE` ineligibility for `VERIFICATION_REVIEWER_ACTION_REQUIRED` (`RECIPIENT_NOT_ELIGIBLE`).
   - Verifies inactive recipient rejection (`RECIPIENT_ACCOUNT_RESTRICTED`).
   - Verifies cross-tenant evaluation rejection (`CROSS_TENANT_VIOLATION`).
   - Verifies user consent opt-out (`PREFERENCE_DISABLED`) takes precedence over `ALLOW` policies for optional/transactional notifications.
   - Verifies `ESSENTIAL_SECURITY_AND_COMPLIANCE` notifications (`COMPANY_SUSPENDED`) cannot be suppressed by user opt-out or policy validation (`400 Bad Request`).
   - Verifies planned/unsupported channels (`SMS`) are rejected with `400 Bad Request`.
4. **`testPolicyVersioningConcurrencyActivationAndRollback`**:
   - Verifies draft creation (`v1`), atomic activation, optimistic lock conflict detection (`409 Conflict` on stale `expectedLockVersion`), version update (`v2`), traceable rollback to `v1` creating `v3` (`restoredFromVersion = 1`), and preservation of all historical versions (`v1`, `v2`, `v3`).
5. **`testDryRunPreviewInternalEndpointAndLifecycleIntegration`**:
   - Verifies `POST /api/v1/admin/notification-policies/preview` with a transient `proposedPolicy` produces zero DB side effects (`dryRun = true`).
   - Verifies `POST /internal/v1/notifications/policy-evaluate` with internal service authentication.
   - Verifies `NotificationService.createNotification` persists `priority`, `policyKey`, and `policyVersion` on created notifications.
6. **`testAdminRbacAndCompanyAdminTenantScopeIsolation`**:
   - Verifies `401` unauthenticated, `403` standard `USER`, `403` when `COMPANY_ADMIN` (tenant `10`) attempts to create a `GLOBAL_DEFAULT` policy or a `TENANT_SCOPED` policy for tenant `20`, and `201 Created` when managing their own tenant `10` policy.

## 3. Environment & Database Notes
- Automated tests execute against H2 in PostgreSQL-compatibility mode (`MODE=PostgreSQL`) initialized via `schema.sql`, while `V3__module17_notification_policy_engine.sql` provides the additive PostgreSQL Flyway migration.

