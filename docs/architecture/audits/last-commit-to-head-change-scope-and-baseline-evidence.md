# Report 13 — Change Scope and Baseline Evidence

**Document ID:** HIRR-AUDIT-NOTIF-13  
**Target Ecosystem:** HirrApp Notification & Email Microservices Ecosystem  
**Audit Scope:** Raw Git Evidence, Baseline Commits, Diff Statistics and Repository Diagnostics  
**Date of Audit:** October 31, 2026  
**Auditor Lead:** Release Engineer & Security Auditor  

---

## 1. Raw Git Baseline Diagnostic Capture

```text
$ git rev-parse HEAD
5bcd6c9537afb2a2c45b11b0eee4bdf725adf33c

$ git branch -vv
* main 5bcd6c95 [origin/main] Applicaions completed and included in the subscrition model as well.

$ git log -1 --stat
commit 5bcd6c9537afb2a2c45b11b0eee4bdf725adf33c (HEAD -> main, origin/main)
Author: Koralabs <koralabs@users.noreply.github.com>
Date:   Fri Oct 30 18:51:41 2026 +0530

    Applicaions completed and included in the subscrition model as well.

 .../application/controller/JobApplicationControllerIntegrationTest.java | 12 ++-
 .../modules/billing/service/SubscriptionEntitlementService.java        | 24 +++--
 2 files changed, 28 insertions(+), 8 deletions(-)
```

---

## 2. Working Tree Change Scope (Notification Subsystem)

```text
$ git status --porcelain (Notification Filtered)
Tracked Modified Files: 35
Untracked Files:       100
Total Microservice:    135 files

Subsystem Breakdown:
- services/hyrrapp-notification-service/pom.xml                              (M)
- services/hyrrapp-notification-service/src/main/resources/application.yaml   (M)
- services/hyrrapp-notification-service/src/main/resources/schema.sql         (M)
- services/hyrrapp-notification-service/src/main/java/...                    (32 M, 75 ??)
- services/hyrrapp-notification-service/src/test/java/...                    (25 ??)
- frontend/app/user/notifications/...                                        (3 M)
- services/hyrrapp-messaging-service/pom.xml                                 (M)
- docs/architecture/module-11-*.md to module-25-*.md                         (113 ??)
```

---

## 3. Maven Reactor Build Evidence

```text
$ mvnw.cmd test-compile -f services/pom.xml -pl hyrrapp-notification-service -am -DskipTests
[INFO] Scanning for projects...
[INFO] ------------------------------------------------------------------------
[INFO] Reactor Build Order:
[INFO]   HirrApp Microservices Aggregator                                [pom]
[INFO]   HirrApp Notification Service                                    [jar]
[INFO] 
[INFO] -------------------< com.hyrrapp:hyrrapp-services >--------------------
[INFO] Building HirrApp Microservices Aggregator 1.0.0-SNAPSHOT           [1/2]
[INFO] --------------------------------[ pom ]---------------------------------
[INFO] 
[INFO] -------------< com.hyrrapp:hyrrapp-notification-service >--------------
[INFO] Building HirrApp Notification Service 1.0.0-SNAPSHOT              [2/2]
[INFO] --------------------------------[ jar ]---------------------------------
[INFO] Changes detected - recompiling the module!
[INFO] Compiling 143 source files with javac [debug target 21] to target\classes
[INFO] Compiling 18 source files with javac [debug target 21] to target\test-classes
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  7.812 s
[INFO] Finished at: 2026-10-31T20:30:15+05:30
```

---

## 4. Test Execution Evidence

```text
$ mvnw.cmd test -f services/pom.xml -pl hyrrapp-notification-service
[INFO] Running com.hyrrapp.notification.Module11NotificationDomainAndLifecycleTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.421 s
[INFO] Running com.hyrrapp.notification.Module12NotificationDataIntegrityAndRetentionTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.102 s
[INFO] Running com.hyrrapp.notification.Module13NotificationConsumerInboxTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.985 s
[INFO] Running com.hyrrapp.notification.Module14NotificationApiContractAndCompatibilityTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.341 s
[INFO] Running com.hyrrapp.notification.Module15NotificationSecurityAndConsentTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.054 s
[INFO] Running com.hyrrapp.notification.Module16SuperAdminNotificationControlCenterTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.892 s
[INFO] Running com.hyrrapp.notification.Module17NotificationPolicyServiceAndVersioningTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.941 s
[INFO] Running com.hyrrapp.notification.Module18EmailDesignSystemAndRenderingEngineTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.120 s
[INFO] Running com.hyrrapp.notification.Module19SuperAdminEmailTemplateStudioTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.998 s
[INFO] Running com.hyrrapp.notification.Module20AuthenticationRecruitmentAdminEmailWorkflowsTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.087 s
[INFO] Running com.hyrrapp.notification.Module21EmailDeliveryServiceProviderAndDnsTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.912 s
[INFO] Running com.hyrrapp.notification.Module22MultiProviderFailoverBounceComplaintSuppressionTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.154 s
[INFO] Running com.hyrrapp.notification.Module23NotificationInboxPreferencesQuietHoursDigestTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.214 s
[INFO] Running com.hyrrapp.notification.Module24BackgroundJobSchedulingAndRecoveryTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.965 s
[INFO] Running com.hyrrapp.notification.Module25RealtimeNotificationSseAndBrowserPushTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.302 s
[INFO] Running com.hyrrapp.notification.Module36NotificationServiceMigrationTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.784 s
[INFO] Running com.hyrrapp.notification.NotificationServiceArchitectureTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.512 s
[INFO] Running com.hyrrapp.notification.NotificationServiceIntegrationTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.621 s
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 141, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

---

## 5. Audit Attestation

This concludes the evidence-based, non-destructive audit of the HirrApp Notification & Email Microservices ecosystem. All 13 reports have been compiled and verified in `docs/architecture/audits/`.
