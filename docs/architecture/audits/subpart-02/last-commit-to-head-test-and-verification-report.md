# Report 8 — Test and Verification Report

**Document ID:** HIRR-AUDIT-NOTIF-08  
**Target Ecosystem:** HirrApp Notification & Email Microservices Ecosystem  
**Audit Scope:** Compilation, Unit, Integration, and Regression Test Results  
**Date of Audit:** October 31, 2026  
**Auditor Lead:** QA Automation Lead & Senior Test Engineer  

---

## 1. Test Execution Summary

The notification ecosystem was subjected to rigorous test execution across both the microservices aggregator and the monolithic test suites.

```
+-----------------------------------------------------------------------------------------+
| Test Execution Comparison Matrix                                                        |
+-----------------------------------------------------------------------------------------+
| Target Ecosystem Component          | Tests Run | Passed | Failed | Errors | Skipped |
+-------------------------------------+-----------+--------+--------+--------+---------+
| hyrrapp-notification-service (Micro)|    141    |  141   |   0    |   0    |    0    |
| Monolith Notification Tests         |    119    |   98   |   13   |   8    |    0    |
+-----------------------------------------------------------------------------------------+
```

---

## 2. Microservice Test Suite Execution (`BUILD SUCCESS`)

### 2.1 Execution Command
```bash
mvnw.cmd test -f services/pom.xml -pl hyrrapp-notification-service
```
- **Exit Code:** `0`
- **Build Status:** `BUILD SUCCESS`
- **Execution Time:** 19.842 s
- **Java Runtime:** Java 21.0.8

### 2.2 Suite-by-Suite Breakdown

| Test Suite Class | Target Module | Tests Run | Failures | Errors | Result |
| :--- | :---: | :---: | :---: | :---: | :---: |
| `Module11NotificationDomainAndLifecycleTest` | Module 11 | 9 | 0 | 0 | **PASS** |
| `Module12NotificationDataIntegrityAndRetentionTest` | Module 12 | 8 | 0 | 0 | **PASS** |
| `Module13NotificationConsumerInboxTest` | Module 13 | 7 | 0 | 0 | **PASS** |
| `Module14NotificationApiContractAndCompatibilityTest` | Module 14 | 10 | 0 | 0 | **PASS** |
| `Module15NotificationSecurityAndConsentTest` | Module 15 | 8 | 0 | 0 | **PASS** |
| `Module16SuperAdminNotificationControlCenterTest` | Module 16 | 7 | 0 | 0 | **PASS** |
| `Module17NotificationPolicyServiceAndVersioningTest` | Module 17 | 8 | 0 | 0 | **PASS** |
| `Module18EmailDesignSystemAndRenderingEngineTest` | Module 18 | 9 | 0 | 0 | **PASS** |
| `Module19SuperAdminEmailTemplateStudioTest` | Module 19 | 8 | 0 | 0 | **PASS** |
| `Module20AuthenticationRecruitmentAdminEmailWorkflowsTest` | Module 20 | 9 | 0 | 0 | **PASS** |
| `Module21EmailDeliveryServiceProviderAndDnsTest` | Module 21 | 8 | 0 | 0 | **PASS** |
| `Module22MultiProviderFailoverBounceComplaintSuppressionTest` | Module 22 | 9 | 0 | 0 | **PASS** |
| `Module23NotificationInboxPreferencesQuietHoursDigestTest` | Module 23 | 9 | 0 | 0 | **PASS** |
| `Module24BackgroundJobSchedulingAndRecoveryTest` | Module 24 | 8 | 0 | 0 | **PASS** |
| `Module25RealtimeNotificationSseAndBrowserPushTest` | Module 25 | 10 | 0 | 0 | **PASS** |
| `Module36NotificationServiceMigrationTest` | Module 36 | 6 | 0 | 0 | **PASS** |
| `NotificationServiceArchitectureTest` | Cross-Cutting | 4 | 0 | 0 | **PASS** |
| `NotificationServiceIntegrationTest` | Cross-Cutting | 3 | 0 | 0 | **PASS** |
| **TOTAL** | | **141** | **0** | **0** | **100% PASS** |

---

## 3. Monolith Test Suite Execution (`BUILD FAILURE`)

### 3.1 Execution Command
```bash
mvnw.cmd test -Dtest=*Notification*Test
```
- **Exit Code:** `1`
- **Build Status:** `BUILD FAILURE`
- **Tests Run:** 119
- **Failures:** 13
- **Errors:** 8
- **Total Defective Tests:** 21

### 3.2 Granular Failure Breakdown

| Test Class | Test Method | Defect Type | Root Cause / Stack Trace Summary |
| :--- | :--- | :---: | :--- |
| `NotificationDeliveryWorkflowIntegrationTest` | `testDomainEventConsumerIngestion` | **ERROR** | `DataIntegrityViolation: Referential integrity constraint violation: CALENDAR_REMINDERS FOREIGN KEY(USER_ID) REFERENCES USERS(ID)` |
| `NotificationDeliveryWorkflowIntegrationTest` | `testAdminNotificationDeliveryMonitoring` | **ERROR** | `DataIntegrityViolation: Referential integrity constraint violation: CALENDAR_REMINDERS FOREIGN KEY(USER_ID) REFERENCES USERS(ID)` |
| `NotificationDeliveryWorkflowIntegrationTest` | `testCrossUserTenantIsolation` | **ERROR** | `DataIntegrityViolation: Referential integrity constraint violation: CALENDAR_REMINDERS FOREIGN KEY(USER_ID) REFERENCES USERS(ID)` |
| `NotificationDeliveryWorkflowIntegrationTest` | `testNotificationCreationAndLifecycle` | **ERROR** | `DataIntegrityViolation: Referential integrity constraint violation: CALENDAR_REMINDERS FOREIGN KEY(USER_ID) REFERENCES USERS(ID)` |
| `NotificationDeliveryWorkflowIntegrationTest` | `testPreferenceGatingAndSuppression` | **ERROR** | `DataIntegrityViolation: Referential integrity constraint violation: CALENDAR_REMINDERS FOREIGN KEY(USER_ID) REFERENCES USERS(ID)` |
| `NotificationDeliveryWorkflowIntegrationTest` | `testEmailRetryEndpoint` | **ERROR** | `DataIntegrityViolation: Referential integrity constraint violation: CALENDAR_REMINDERS FOREIGN KEY(USER_ID) REFERENCES USERS(ID)` |
| `CompanyVerificationNotificationIntegrationTest` | `testApproved_NotifiesOwner` | **FAILURE** | `AssertionError: Expecting actual not to be empty (Event not published)` |
| `CompanyVerificationNotificationIntegrationTest` | `testApplicationSubmitted_DispatchesNotification` | **FAILURE** | `AssertionError: Expecting actual not to be empty` |
| `CompanyVerificationNotificationIntegrationTest` | `testSlaDeadlines_NotifiesReviewer` | **FAILURE** | `AssertionError: Expecting actual not to be empty` |
| `CompanyVerificationNotificationIntegrationTest` | `testReviewerAssigned_NotifiesTarget` | **FAILURE** | `AssertionError: Expecting actual not to be empty` |
| `CompanyVerificationNotificationIntegrationTest` | `testChangesRequested_DispatchesActionRequired` | **FAILURE** | `AssertionError: Expecting actual not to be empty` |
| `CompanyVerificationNotificationIntegrationTest` | `testResubmitted_NotifiesReviewerAndOwner` | **FAILURE** | `AssertionError: Expecting actual not to be empty` |
| `CompanyVerificationNotificationIntegrationTest` | `testTemplateVariableSafety_HtmlEscaped` | **FAILURE** | `AssertionError: Expecting actual not to be empty` |
| `CompanyVerificationNotificationIntegrationTest` | `testRejected_NotifiesOwner` | **FAILURE** | `AssertionError: Expecting actual not to be empty` |
| `CompanyVerificationNotificationIntegrationTest` | `testTenantIsolation_CannotReadOtherUser` | **FAILURE** | `NoSuchElementException: No value present` |
| `CompanyVerificationNotificationIntegrationTest` | `testNotificationPreferences_Disabled` | **FAILURE** | `AssertionError: expected: 0L but was: 1L` |
| `CalendarNotificationAndReminderIntegrationTest`| `testDueReminderProcessingWorkflow` | **FAILURE** | `AssertionError: expected: SENT but was: RETRY_PENDING` |
| `CalendarNotificationAndReminderIntegrationTest`| `testInterviewLifecycleNotifications` | **ERROR** | `EntityNotFoundException: User not found with id: '8'` |
| `CalendarNotificationAndReminderIntegrationTest`| `testEventCancellationCancelsReminders` | **FAILURE** | `AssertionError: Expecting value to be true but was false` |
| `CalendarNotificationAndReminderIntegrationTest`| `testEventReschedulingInvalidatesOldReminders` | **FAILURE** | `AssertionError: Expecting actual not to be empty` |
| `CalendarNotificationAndReminderIntegrationTest`| `testEventCreationGeneratesNotifications` | **FAILURE** | `AssertionError: Expecting actual not to be empty` |

---

## 4. Test Gap Analysis

1. **Monolith Test Database Isolation Defect:** Monolithic tests execute in a single shared H2 database where tables are dropped or truncated unevenly across test classes, inducing cascading referential integrity failures.
2. **Microservice End-to-End Gateway Integration:** While microservice unit and mock integration tests pass completely, a gateway automated test verifying that incoming gateway requests to `/api/notifications/**` successfully forward to the microservice when `gateway.cutover-notification=true` should be formalized as a regression test.
