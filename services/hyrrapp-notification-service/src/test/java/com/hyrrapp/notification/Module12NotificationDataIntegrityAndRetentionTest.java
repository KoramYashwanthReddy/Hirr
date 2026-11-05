package com.hyrrapp.notification;

import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.notification.config.NotificationRetentionProperties;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.dto.NotificationResponse;
import com.hyrrapp.notification.entity.*;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.NotificationRetentionAndPrivacyService;
import com.hyrrapp.notification.service.NotificationService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 12: Notification Data Service — Schema Migrations, Data Retention, Privacy & Data Integrity Tests")
class Module12NotificationDataIntegrityAndRetentionTest {

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationPreferenceRepository preferenceRepository;

    @Autowired
    private NotificationDeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationRetentionAndPrivacyService retentionAndPrivacyService;

    @Autowired
    private NotificationRetentionProperties retentionProperties;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        InternalTenantContext.clear();
        deliveryRecordRepository.deleteAll();
        notificationRepository.deleteAll();
        preferenceRepository.deleteAll();
    }

    @AfterEach
    void tearDown() {
        InternalTenantContext.clear();
    }

    // =========================================================================
    // 1. VERSION-CONTROLLED SCHEMA MIGRATIONS & DATABASE OWNERSHIP
    // =========================================================================
    @Nested
    @DisplayName("1. Version-Controlled Schema Migrations & DDL Verification")
    class SchemaMigrationsTests {

        @Test
        @DisplayName("V1 baseline and V2 integrity/retention migration scripts exist, are forward-compatible, and execute cleanly")
        void testVersionedMigrationsExistAndExecuteCleanly() throws Exception {
            ClassPathResource v1 = new ClassPathResource("db/migration/V1__notification_service_baseline_schema.sql");
            ClassPathResource v2 = new ClassPathResource("db/migration/V2__notification_data_integrity_and_retention_indexes.sql");

            assertThat(v1.exists()).isTrue();
            assertThat(v2.exists()).isTrue();

            String v1Sql = new String(v1.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            String v2Sql = new String(v2.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

            // Verify non-destructive forward-compatible DDL (no DROP TABLE or TRUNCATE)
            assertThat(v1Sql.toUpperCase()).doesNotContain("DROP TABLE").doesNotContain("TRUNCATE");
            assertThat(v2Sql.toUpperCase()).doesNotContain("DROP TABLE").doesNotContain("TRUNCATE");
            assertThat(v2Sql).contains("idx_notifications_tenant_user_created")
                    .contains("idx_notifications_lifecycle_expires")
                    .contains("idx_notifications_retention_cleanup")
                    .contains("idx_deliv_rec_idempotency");

            // Execute both idempotently against the active test datasource to verify SQL validity
            jdbcTemplate.execute(v1Sql);
            jdbcTemplate.execute(v2Sql);
        }
    }

    // =========================================================================
    // 2. DATA INTEGRITY, UNIQUE CONSTRAINTS & OPTIMISTIC CONCURRENCY
    // =========================================================================
    @Nested
    @DisplayName("2. Data Integrity, Unique Constraints & Optimistic Locking")
    class DataIntegrityAndConcurrencyTests {

        @Test
        @DisplayName("Database unique constraint rejects duplicate idempotency_key on notifications")
        void testDuplicateIdempotencyKeyRejectedByConstraint() {
            Notification first = Notification.builder()
                    .tenantId(100L)
                    .userId(501L)
                    .type(NotificationType.APPLICATION_CREATED)
                    .channel(NotificationChannel.IN_APP)
                    .title("First Notification")
                    .message("Body 1")
                    .idempotencyKey("uk-idemp-m12-001")
                    .build();
            notificationRepository.saveAndFlush(first);

            Notification duplicate = Notification.builder()
                    .tenantId(100L)
                    .userId(501L)
                    .type(NotificationType.APPLICATION_CREATED)
                    .channel(NotificationChannel.IN_APP)
                    .title("Duplicate Notification")
                    .message("Body 2")
                    .idempotencyKey("uk-idemp-m12-001")
                    .build();

            assertThatThrownBy(() -> notificationRepository.saveAndFlush(duplicate))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        @DisplayName("Service-level createNotification handles duplicate idempotency_key safely without throwing")
        void testServiceLevelIdempotentCreate() {
            CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                    .tenantId(100L)
                    .userId(502L)
                    .type(NotificationType.INTERVIEW_CREATED)
                    .channel(NotificationChannel.IN_APP)
                    .title("Interview Scheduled")
                    .message("Round 1")
                    .idempotencyKey("service-idemp-m12-002")
                    .build();

            NotificationResponse first = notificationService.createNotification(cmd);
            NotificationResponse second = notificationService.createNotification(cmd);

            assertThat(second.getId()).isEqualTo(first.getId());
            assertThat(notificationRepository.count()).isEqualTo(1L);
        }

        @Test
        @DisplayName("@Version optimistic locking detects concurrent stale update and throws ObjectOptimisticLockingFailureException")
        void testOptimisticConcurrencyControlOnNotification() {
            Notification created = notificationRepository.saveAndFlush(
                    Notification.builder()
                            .userId(503L)
                            .type(NotificationType.GENERAL)
                            .title("Concurrent Target")
                            .message("Initial state")
                            .build()
            );

            // Reader 1 and Reader 2 load the same version (version = 0)
            Notification reader1 = notificationRepository.findById(created.getId()).orElseThrow();
            Notification reader2 = notificationRepository.findById(created.getId()).orElseThrow();

            // Reader 1 updates and flushes -> version becomes 1
            reader1.setStatus(NotificationStatus.READ);
            notificationRepository.saveAndFlush(reader1);

            // Reader 2 attempts to update with stale version 0 -> must fail with ObjectOptimisticLockingFailureException
            reader2.setLifecycleStatus(NotificationLifecycleStatus.COMPLETED);
            assertThatThrownBy(() -> notificationRepository.saveAndFlush(reader2))
                    .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        }
    }

    // =========================================================================
    // 3. TENANT-SAFE DATA ACCESS & ISOLATION
    // =========================================================================
    @Nested
    @DisplayName("3. Tenant-Safe Data Access & Cross-Tenant Isolation")
    class TenantIsolationTests {

        @Test
        @DisplayName("Tenant-scoped queries isolate Tenant A from Tenant B while preserving global (null-tenant) notifications for the owning user")
        void testTenantScopedRetrievalAndIsolation() {
            Long userId = 700L;

            Notification tenantANotif = notificationRepository.saveAndFlush(Notification.builder()
                    .tenantId(10L)
                    .userId(userId)
                    .type(NotificationType.COMPANY_APPROVED)
                    .title("Tenant 10 Notice")
                    .message("Belongs to Company 10")
                    .build());

            Notification tenantBNotif = notificationRepository.saveAndFlush(Notification.builder()
                    .tenantId(20L)
                    .userId(userId)
                    .type(NotificationType.COMPANY_APPROVED)
                    .title("Tenant 20 Notice")
                    .message("Belongs to Company 20")
                    .build());

            Notification globalNotif = notificationRepository.saveAndFlush(Notification.builder()
                    .tenantId(null)
                    .userId(userId)
                    .type(NotificationType.GENERAL)
                    .title("Platform Security Notice")
                    .message("Global notification")
                    .build());

            // 1. Under Tenant 10 context: user sees Tenant 10 + Global, NOT Tenant 20
            InternalTenantContext.setTenantId(10L);
            var tenant10Page = notificationService.getNotifications(userId, PageRequest.of(0, 10));
            assertThat(tenant10Page.getContent())
                    .extracting(NotificationResponse::getId)
                    .containsExactlyInAnyOrder(tenantANotif.getId(), globalNotif.getId())
                    .doesNotContain(tenantBNotif.getId());

            // Attempting to read, mark-read, or delete Tenant 20's notification while scoped to Tenant 10 fails with ResourceNotFoundException
            assertThatThrownBy(() -> notificationService.getNotificationById(tenantBNotif.getId(), userId))
                    .isInstanceOf(ResourceNotFoundException.class);
            assertThatThrownBy(() -> notificationService.markAsRead(tenantBNotif.getId(), userId))
                    .isInstanceOf(ResourceNotFoundException.class);
            assertThatThrownBy(() -> notificationService.deleteNotification(tenantBNotif.getId(), userId))
                    .isInstanceOf(ResourceNotFoundException.class);

            // 2. Under Tenant 20 context: user sees Tenant 20 + Global, NOT Tenant 10
            InternalTenantContext.setTenantId(20L);
            var tenant20Page = notificationService.getNotifications(userId, PageRequest.of(0, 10));
            assertThat(tenant20Page.getContent())
                    .extracting(NotificationResponse::getId)
                    .containsExactlyInAnyOrder(tenantBNotif.getId(), globalNotif.getId())
                    .doesNotContain(tenantANotif.getId());
        }
    }

    // =========================================================================
    // 4. EXPIRATION VS. RETENTION PURGE, BOUNDED BATCHES & DRY-RUN
    // =========================================================================
    @Nested
    @DisplayName("4. Expiration vs. Retention Cleanup & Dry-Run Safeguards")
    class RetentionAndExpirationTests {

        @Test
        @DisplayName("Expiration sweep transitions overdue active notifications to EXPIRED without deleting rows")
        void testExpirationTransitionsWithoutDeleting() {
            LocalDateTime now = LocalDateTime.now();

            Notification overdueActive = notificationRepository.saveAndFlush(Notification.builder()
                    .userId(801L)
                    .type(NotificationType.INTERVIEW_REMINDER)
                    .lifecycleStatus(NotificationLifecycleStatus.PENDING)
                    .title("Overdue Reminder")
                    .message("Starts 1 hour ago")
                    .expiresAt(now.minusHours(1))
                    .build());

            Notification futureActive = notificationRepository.saveAndFlush(Notification.builder()
                    .userId(801L)
                    .type(NotificationType.INTERVIEW_REMINDER)
                    .lifecycleStatus(NotificationLifecycleStatus.PENDING)
                    .title("Upcoming Reminder")
                    .message("Starts tomorrow")
                    .expiresAt(now.plusDays(1))
                    .build());

            int expiredCount = retentionAndPrivacyService.expireOverdueNotifications(now, 50);

            assertThat(expiredCount).isEqualTo(1);
            assertThat(notificationRepository.count()).isEqualTo(2L); // Neither row deleted!

            Notification reloadedOverdue = notificationRepository.findById(overdueActive.getId()).orElseThrow();
            Notification reloadedFuture = notificationRepository.findById(futureActive.getId()).orElseThrow();

            assertThat(reloadedOverdue.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.EXPIRED);
            assertThat(reloadedFuture.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.PENDING);
        }

        @Test
        @DisplayName("Retention purge respects dry-run mode, retention windows, and bounded batch size while preserving active/recent data")
        void testRetentionPurgeDryRunAndBoundedExecution() {
            LocalDateTime now = LocalDateTime.now();

            // 1. Old COMPLETED notification (100 days old > 90-day policy) -> eligible
            Notification oldCompleted = notificationRepository.saveAndFlush(Notification.builder()
                    .userId(802L)
                    .type(NotificationType.APPLICATION_CREATED)
                    .lifecycleStatus(NotificationLifecycleStatus.COMPLETED)
                    .title("Old Completed")
                    .message("100 days old")
                    .build());
            jdbcTemplate.update("UPDATE notifications SET updated_at = ? WHERE id = ?",
                    now.minusDays(100), oldCompleted.getId());

            // 2. Recent COMPLETED notification (10 days old < 90-day policy) -> NOT eligible
            Notification recentCompleted = notificationRepository.saveAndFlush(Notification.builder()
                    .userId(802L)
                    .type(NotificationType.APPLICATION_CREATED)
                    .lifecycleStatus(NotificationLifecycleStatus.COMPLETED)
                    .title("Recent Completed")
                    .message("10 days old")
                    .build());
            jdbcTemplate.update("UPDATE notifications SET updated_at = ? WHERE id = ?",
                    now.minusDays(10), recentCompleted.getId());

            // 3. Old EXPIRED notification (45 days old > 30-day policy) -> eligible
            Notification oldExpired = notificationRepository.saveAndFlush(Notification.builder()
                    .userId(802L)
                    .type(NotificationType.INTERVIEW_REMINDER)
                    .lifecycleStatus(NotificationLifecycleStatus.EXPIRED)
                    .title("Old Expired")
                    .message("45 days old")
                    .build());
            jdbcTemplate.update("UPDATE notifications SET updated_at = ? WHERE id = ?",
                    now.minusDays(45), oldExpired.getId());

            // 4. Old PENDING (active non-terminal) notification (120 days old) -> NEVER eligible for retention deletion
            Notification oldPendingActive = notificationRepository.saveAndFlush(Notification.builder()
                    .userId(802L)
                    .type(NotificationType.GENERAL)
                    .lifecycleStatus(NotificationLifecycleStatus.PENDING)
                    .title("Stuck Pending")
                    .message("Active state must not be deleted by retention purge")
                    .build());
            jdbcTemplate.update("UPDATE notifications SET updated_at = ? WHERE id = ?",
                    now.minusDays(120), oldPendingActive.getId());

            // 5. Old DeliveryRecord (75 days old > 60-day policy) -> eligible
            NotificationDeliveryRecord oldDelivery = deliveryRecordRepository.saveAndFlush(
                    NotificationDeliveryRecord.builder()
                            .notificationId(oldCompleted.getId())
                            .userId(802L)
                            .recipientEmail("user802@example.com")
                            .channel(NotificationChannel.EMAIL)
                            .status(NotificationDeliveryRecord.DeliveryStatus.SENT)
                            .subject("Old Subject")
                            .build()
            );
            jdbcTemplate.update("UPDATE notification_delivery_records SET created_at = ? WHERE id = ?",
                    now.minusDays(75), oldDelivery.getId());

            // Step A: Execute in DRY-RUN mode -> reports counts, deletes nothing
            var dryRunResult = retentionAndPrivacyService.purgeRetainedData(now, 50, true);
            assertThat(dryRunResult.isDryRun()).isTrue();
            assertThat(dryRunResult.getCompletedNotificationsProcessed()).isEqualTo(1);
            assertThat(dryRunResult.getFailedAndExpiredNotificationsProcessed()).isEqualTo(1);
            assertThat(dryRunResult.getDeliveryRecordsProcessed()).isEqualTo(1);
            assertThat(notificationRepository.count()).isEqualTo(4L);
            assertThat(deliveryRecordRepository.count()).isEqualTo(1L);

            // Step B: Execute live purge (dryRun = false) -> deletes only eligible terminal records
            var liveResult = retentionAndPrivacyService.purgeRetainedData(now, 50, false);
            assertThat(liveResult.isDryRun()).isFalse();
            assertThat(liveResult.getTotalProcessed()).isEqualTo(3);

            List<Long> remainingIds = notificationRepository.findAll().stream().map(Notification::getId).toList();
            assertThat(remainingIds)
                    .containsExactlyInAnyOrder(recentCompleted.getId(), oldPendingActive.getId())
                    .doesNotContain(oldCompleted.getId(), oldExpired.getId());
            assertThat(deliveryRecordRepository.count()).isZero();
        }
    }

    // =========================================================================
    // 5. DATA PRIVACY & PII MASKING
    // =========================================================================
    @Nested
    @DisplayName("5. Data Privacy & PII Redaction")
    class PrivacyAndRedactionTests {

        @Test
        @DisplayName("PII email masking redacts personal address while preserving domain for operational diagnostics")
        void testEmailMaskingAndNotificationAnonymization() {
            assertThat(NotificationRetentionAndPrivacyService.maskEmailForDiagnostics("alice.smith@hyrrapp.com"))
                    .isEqualTo("a***h@hyrrapp.com");
            assertThat(NotificationRetentionAndPrivacyService.maskEmailForDiagnostics("ab@hyrrapp.com"))
                    .isEqualTo("a***@hyrrapp.com");
            assertThat(NotificationRetentionAndPrivacyService.maskEmailForDiagnostics(null))
                    .isEqualTo("[redacted]");

            Notification saved = notificationRepository.saveAndFlush(Notification.builder()
                    .userId(901L)
                    .userEmail("sensitive.candidate@example.org")
                    .type(NotificationType.GENERAL)
                    .lifecycleStatus(NotificationLifecycleStatus.COMPLETED)
                    .title("Completed Notice")
                    .message("Body")
                    .build());

            Notification anonymized = retentionAndPrivacyService.anonymizeNotificationPii(saved);
            assertThat(anonymized.getUserEmail()).isEqualTo("s***e@example.org");
        }
    }
}
