package com.hyrrapp.notification.recovery;

import com.hyrrapp.notification.controller.AdminNotificationRecoveryController;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.dto.NotificationResponse;
import com.hyrrapp.notification.entity.*;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord.DeliveryStatus;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
public class Module38DisasterRecoveryAndRestorationTest {

    @Autowired
    private PostgreSqlRestorationValidator restorationValidator;

    @Autowired
    private NotificationRecoveryStateService recoveryStateService;

    @Autowired
    private NotificationDeliveryReconciliationService reconciliationService;

    @Autowired
    private NotificationCacheReconstructionService cacheReconstructionService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationDeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private AdminNotificationRecoveryController adminRecoveryController;

    @BeforeEach
    void setUp() {
        // Reset recovery state to NORMAL before each test
        recoveryStateService.setRecoveryMode(NotificationRecoveryMode.NORMAL, "TEST_SUITE", "Resetting test environment");
    }

    @Test
    @DisplayName("Module 38.1: Valid backup manifest and matching SHA-256 dump passes validation")
    void testValidBackupManifestAndSha256() throws Exception {
        byte[] dumpContent = "-- PostgreSQL Database Dump\nCREATE TABLE test();\n".getBytes(StandardCharsets.UTF_8);
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        String sha256 = HexFormat.of().formatHex(md.digest(dumpContent));

        PostgreSqlBackupMetadata metadata = PostgreSqlBackupMetadata.builder()
                .backupId("notification-backup-20261101_000001")
                .databaseName("hyrrapp_notification")
                .port(5432)
                .host("localhost")
                .createdAt(Instant.now())
                .schemaVersion("V38_1")
                .checksumSha256(sha256)
                .dumpSizeBytes(dumpContent.length)
                .tableCounts(Map.of("notifications", 10L, "notification_delivery_records", 5L))
                .status("COMPLETED")
                .build();

        var result = restorationValidator.validateBackup(metadata, dumpContent);

        assertThat(result.isValid()).isTrue();
        assertThat(result.getChecksumCalculated()).isEqualTo(sha256);
        assertThat(result.getErrorMessages()).isEmpty();
    }

    @Test
    @DisplayName("Module 38.2: Empty dump bytes or checksum mismatch is strictly rejected")
    void testCorruptedBackupRejected() throws Exception {
        byte[] dumpContent = "-- Dump content".getBytes(StandardCharsets.UTF_8);

        PostgreSqlBackupMetadata metadata = PostgreSqlBackupMetadata.builder()
                .backupId("notification-backup-corrupt")
                .databaseName("hyrrapp_notification")
                .port(5432)
                .host("localhost")
                .schemaVersion("V38_1")
                .checksumSha256("bad_checksum_sha256_deadbeef")
                .dumpSizeBytes(dumpContent.length)
                .build();

        // Checksum mismatch
        var checksumMismatchResult = restorationValidator.validateBackup(metadata, dumpContent);
        assertThat(checksumMismatchResult.isValid()).isFalse();
        assertThat(checksumMismatchResult.getErrorMessages()).anyMatch(msg -> msg.contains("Checksum mismatch"));

        // Empty dump bytes
        var emptyDumpResult = restorationValidator.validateBackup(metadata, new byte[0]);
        assertThat(emptyDumpResult.isValid()).isFalse();
        assertThat(emptyDumpResult.getErrorMessages()).anyMatch(msg -> msg.contains("empty"));
    }

    @Test
    @DisplayName("Module 38.3: Restoration safety gate blocks target when isolated confirmation is missing")
    void testRestorationSafetyGateEnforcement() {
        // Missing isolated confirmation -> MUST be blocked
        var blockedResult = restorationValidator.evaluateRestorationSafety("localhost", 5432, "hyrrapp_notification", false);
        assertThat(blockedResult.isSafeToProceed()).isFalse();
        assertThat(blockedResult.getSafetyViolations()).anyMatch(v -> v.contains("CRITICAL SAFETY GATE"));

        // With isolated confirmation -> Permitted
        var approvedResult = restorationValidator.evaluateRestorationSafety("localhost", 5432, "hyrrapp_notification", true);
        assertThat(approvedResult.isSafeToProceed()).isTrue();
        assertThat(approvedResult.getSafetyViolations()).isEmpty();
        assertThat(approvedResult.getPassedGuards()).anyMatch(p -> p.contains("SAFETY GATE PASSED"));
    }

    @Test
    @DisplayName("Module 38.4: Recovery modes manage dispatch gating, background sweeps, and audit log")
    void testRecoveryModeTransitionsAndGating() {
        assertThat(recoveryStateService.getRecoveryMode()).isEqualTo(NotificationRecoveryMode.NORMAL);
        assertThat(recoveryStateService.isDispatchAllowed()).isTrue();
        assertThat(recoveryStateService.isWorkerProcessingAllowed()).isTrue();

        // 1. Transition to DISPATCH_PAUSED
        recoveryStateService.setRecoveryMode(NotificationRecoveryMode.DISPATCH_PAUSED, "SUPERADMIN_1", "Maintenance pause");
        assertThat(recoveryStateService.getRecoveryMode()).isEqualTo(NotificationRecoveryMode.DISPATCH_PAUSED);
        assertThat(recoveryStateService.isDispatchAllowed()).isFalse();
        assertThat(recoveryStateService.isWorkerProcessingAllowed()).isFalse();

        // 2. Transition to RECOVERY_IN_PROGRESS
        recoveryStateService.setRecoveryMode(NotificationRecoveryMode.RECOVERY_IN_PROGRESS, "SRE_LEAD", "Database failover in progress");
        assertThat(recoveryStateService.isDispatchAllowed()).isFalse();
        assertThat(recoveryStateService.isWorkerProcessingAllowed()).isFalse();

        // 3. Transition to RECONCILIATION_IN_PROGRESS
        recoveryStateService.setRecoveryMode(NotificationRecoveryMode.RECONCILIATION_IN_PROGRESS, "SRE_LEAD", "Reconciling in-flight events");
        assertThat(recoveryStateService.isDispatchAllowed()).isFalse();

        // 4. Transition to RECOVERY_VALIDATION
        recoveryStateService.setRecoveryMode(NotificationRecoveryMode.RECOVERY_VALIDATION, "SRE_LEAD", "Canary validation");
        assertThat(recoveryStateService.isDispatchAllowed()).isTrue();
        assertThat(recoveryStateService.isWorkerProcessingAllowed()).isFalse();

        // 5. Back to NORMAL
        recoveryStateService.setRecoveryMode(NotificationRecoveryMode.NORMAL, "SUPERADMIN_1", "Full recovery complete");
        assertThat(recoveryStateService.isDispatchAllowed()).isTrue();
        assertThat(recoveryStateService.isWorkerProcessingAllowed()).isTrue();

        // Verify audit log has recorded all transitions
        List<NotificationRecoveryStateService.RecoveryModeAuditEntry> audit = recoveryStateService.getAuditHistory();
        assertThat(audit).isNotEmpty();
        assertThat(audit.getLast().getNewMode()).isEqualTo(NotificationRecoveryMode.NORMAL);
    }

    @Test
    @Transactional
    @DisplayName("Module 38.5: In-flight delivery reconciliation prevents duplicate emails when delivery already completed")
    void testDeliveryReconciliationPreventsDuplicateDispatches() {
        String testIdempKey = "test-reconciliation-idemp-" + System.currentTimeMillis();

        // Create an existing delivery record marked as DELIVERED
        NotificationDeliveryRecord deliveryRecord = NotificationDeliveryRecord.builder()
                .notificationId(9999L)
                .tenantId(10L)
                .userId(101L)
                .recipientEmail("user101@example.com")
                .channel(NotificationChannel.EMAIL)
                .status(DeliveryStatus.DELIVERED)
                .idempotencyKey(testIdempKey)
                .providerMessageId("msg-provider-12345")
                .build();
        deliveryRecordRepository.save(deliveryRecord);

        // Create a restored notification that appears stuck in PROCESSING
        Notification inFlightNotif = Notification.builder()
                .tenantId(10L)
                .userId(101L)
                .type(NotificationType.GENERAL)
                .channel(NotificationChannel.EMAIL)
                .title("Important Update")
                .message("Restored in-flight notification message")
                .lifecycleStatus(NotificationLifecycleStatus.PROCESSING)
                .idempotencyKey(testIdempKey)
                .build();
        Notification saved = notificationRepository.save(inFlightNotif);

        // Execute reconciliation
        var summary = reconciliationService.reconcileInFlightDeliveries(50, 10);

        // Verification
        Notification reconciled = notificationRepository.findById(saved.getId()).orElseThrow();
        assertThat(reconciled.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.COMPLETED);
        assertThat(summary.getDuplicatesPrevented()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @Transactional
    @DisplayName("Module 38.6: In-flight delivery reconciliation cancels stale unconfirmed processing notifications")
    void testDeliveryReconciliationCancelsStaleUnconfirmedProcessing() {
        String testIdempKey = "test-stale-proc-" + System.currentTimeMillis();

        // Create notification stuck in PROCESSING with past creation/updated timestamp
        Notification staleNotif = Notification.builder()
                .tenantId(10L)
                .userId(102L)
                .type(NotificationType.GENERAL)
                .channel(NotificationChannel.EMAIL)
                .title("Stale Alert")
                .message("Stale notification message")
                .lifecycleStatus(NotificationLifecycleStatus.PROCESSING)
                .idempotencyKey(testIdempKey)
                .createdAt(LocalDateTime.now().minusHours(2))
                .updatedAt(LocalDateTime.now().minusHours(2))
                .build();
        Notification saved = notificationRepository.save(staleNotif);

        // Execute reconciliation with 15 min threshold
        var summary = reconciliationService.reconcileInFlightDeliveries(50, 15);

        Notification reconciled = notificationRepository.findById(saved.getId()).orElseThrow();
        assertThat(reconciled.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.FAILED);
        assertThat(summary.getCancelledCount()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @Transactional
    @DisplayName("Module 38.7: In-flight delivery reconciliation marks expired notifications")
    void testDeliveryReconciliationMarksExpiredNotifications() {
        Notification expiredNotif = Notification.builder()
                .tenantId(10L)
                .userId(103L)
                .type(NotificationType.GENERAL)
                .channel(NotificationChannel.IN_APP)
                .title("Expired Verification Notice")
                .message("This notice has expired")
                .lifecycleStatus(NotificationLifecycleStatus.PENDING)
                .expiresAt(LocalDateTime.now().minusMinutes(30))
                .build();
        Notification saved = notificationRepository.save(expiredNotif);

        var summary = reconciliationService.reconcileInFlightDeliveries(50, 15);

        Notification reconciled = notificationRepository.findById(saved.getId()).orElseThrow();
        assertThat(reconciled.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.EXPIRED);
        assertThat(summary.getExpiredCount()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("Module 38.8: Redis cache reconstruction sanitizes caches without FLUSHALL or FLUSHDB")
    void testCacheReconstructionSafety() {
        var summary = cacheReconstructionService.reconstructAndSanitizeCaches(List.of(101L, 102L));

        assertThat(summary.isSuccess()).isTrue();
        assertThat(summary.isFlushAllAttempted()).isFalse();
        assertThat(summary.getSafetyMessage()).contains("Zero FLUSHALL or FLUSHDB");
        assertThat(summary.getReconstructedUsersCount()).isEqualTo(2);
    }

    @Test
    @Transactional
    @DisplayName("Module 38.9: Notification dispatch is safely paused when operational recovery mode is active")
    void testNotificationDispatchGatedByRecoveryMode() {
        // Put recovery mode into DISPATCH_PAUSED
        recoveryStateService.setRecoveryMode(NotificationRecoveryMode.DISPATCH_PAUSED, "SRE_ADMIN", "Gating dispatch test");

        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .tenantId(10L)
                .userId(105L)
                .userEmail("user105@example.com")
                .type(NotificationType.GENERAL)
                .channel(NotificationChannel.EMAIL)
                .title("Paused Dispatch Test")
                .message("This message should be saved as PENDING and not dispatched")
                .idempotencyKey("test-paused-dispatch-" + System.currentTimeMillis())
                .build();

        NotificationResponse response = notificationService.createNotification(command);

        assertThat(response).isNotNull();
        assertThat(response.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.PENDING);

        // Reset recovery mode back to NORMAL
        recoveryStateService.setRecoveryMode(NotificationRecoveryMode.NORMAL, "TEST_SUITE", "Resetting");
    }

    @Test
    @WithMockUser(roles = "SUPER_ADMIN")
    @DisplayName("Module 38.10: Admin Notification Recovery Controller endpoints operate cleanly")
    void testAdminNotificationRecoveryControllerEndpoints() {
        // Status endpoint
        var statusResp = adminRecoveryController.getRecoveryStatus();
        assertThat(statusResp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(statusResp.getBody()).isNotNull();
        assertThat(statusResp.getBody().getData().getCurrentMode()).isEqualTo(NotificationRecoveryMode.NORMAL);

        // Mode endpoint
        var modeResp = adminRecoveryController.setRecoveryMode(
                NotificationRecoveryMode.DISPATCH_PAUSED, "SUPERADMIN_TEST", "Test mode update");
        assertThat(modeResp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(modeResp.getBody().getData().getNewMode()).isEqualTo(NotificationRecoveryMode.DISPATCH_PAUSED);

        // Audit history endpoint
        var auditResp = adminRecoveryController.getAuditHistory();
        assertThat(auditResp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(auditResp.getBody().getData()).isNotEmpty();

        // Target safety evaluation endpoint
        var targetEvalResp = adminRecoveryController.evaluateRestorationTarget("localhost", 5432, "hyrrapp_notification", true);
        assertThat(targetEvalResp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(targetEvalResp.getBody().getData().isSafeToProceed()).isTrue();

        // Cache reconstruct endpoint
        var cacheResp = adminRecoveryController.reconstructCaches(List.of(200L));
        assertThat(cacheResp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(cacheResp.getBody().getData().isFlushAllAttempted()).isFalse();

        // Reset
        adminRecoveryController.setRecoveryMode(NotificationRecoveryMode.NORMAL, "TEST_SUITE", "Restored normal");
    }
}
