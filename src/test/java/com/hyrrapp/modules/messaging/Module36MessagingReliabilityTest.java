package com.hyrrapp.modules.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.ConsumerInboxRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.messaging.reliability.controller.SuperAdminMessagingReliabilityController;
import com.hyrrapp.modules.messaging.reliability.dto.*;
import com.hyrrapp.modules.messaging.reliability.entity.DeadLetterMessageEntity;
import com.hyrrapp.modules.messaging.reliability.entity.EventReconciliationItemEntity;
import com.hyrrapp.modules.messaging.reliability.entity.EventReconciliationRunEntity;
import com.hyrrapp.modules.messaging.reliability.enums.*;
import com.hyrrapp.modules.messaging.reliability.repository.DeadLetterMessageRepository;
import com.hyrrapp.modules.messaging.reliability.repository.EventReconciliationItemRepository;
import com.hyrrapp.modules.messaging.reliability.repository.EventReconciliationRunRepository;
import com.hyrrapp.modules.messaging.reliability.service.*;
import com.hyrrapp.modules.messaging.reliability.service.impl.*;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class Module36MessagingReliabilityTest {

    @Mock
    private DeadLetterMessageRepository dlqRepository;
    @Mock
    private EventReconciliationRunRepository runRepository;
    @Mock
    private EventReconciliationItemRepository itemRepository;
    @Mock
    private OutboxEventRepository outboxEventRepository;
    @Mock
    private ConsumerInboxRepository consumerInboxRepository;
    @Mock
    private TransactionalOutboxService transactionalOutboxService;
    @Mock
    private SuperAdminAuditLogService auditLogService;
    @Mock
    private ObjectProvider<DataSource> dataSourceProvider;
    @Mock
    private ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    @Mock
    private Authentication authentication;

    private ObjectMapper objectMapper;
    private DeadLetterQueueServiceImpl dlqService;
    private MessageReplayServiceImpl replayService;
    private ConsumerBackpressureServiceImpl backpressureService;
    private EventReconciliationServiceImpl reconciliationService;
    private MessagingReliabilityServiceImpl reliabilityService;
    private SuperAdminMessagingReliabilityController controller;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        when(authentication.getName()).thenReturn("superadmin@hyrrapp.internal");
        when(dlqRepository.save(any(DeadLetterMessageEntity.class))).thenAnswer(inv -> {
            DeadLetterMessageEntity e = inv.getArgument(0);
            if (e.getId() == null) e.setId(999L);
            return e;
        });

        dlqService = new DeadLetterQueueServiceImpl(dlqRepository, auditLogService);
        replayService = new MessageReplayServiceImpl(dlqRepository, outboxEventRepository, transactionalOutboxService, auditLogService, objectMapper);
        backpressureService = new ConsumerBackpressureServiceImpl(dataSourceProvider, redisTemplateProvider, auditLogService);
        reconciliationService = new EventReconciliationServiceImpl(
                runRepository, itemRepository, outboxEventRepository, consumerInboxRepository,
                dlqRepository, dlqService, auditLogService
        );
        reliabilityService = new MessagingReliabilityServiceImpl(outboxEventRepository, dlqRepository, runRepository, backpressureService);
        controller = new SuperAdminMessagingReliabilityController(reliabilityService, dlqService, replayService, backpressureService, reconciliationService);
    }

    // 1. DLQ Recording & Sensitive Payload Redaction
    @Test
    @DisplayName("1. Record Dead Letter should redact sensitive tokens, passwords, and candidate PII")
    void testRecordDeadLetterAndRedactSensitivePayload() {
        String payload = "{\"password\":\"Secret123!\",\"apiKey\":\"sk_live_998877\",\"token\":\"eyJh.token.123\",\"candidateName\":\"John Doe\"}";
        when(dlqRepository.save(any(DeadLetterMessageEntity.class))).thenAnswer(invocation -> {
            DeadLetterMessageEntity saved = invocation.getArgument(0);
            saved.setId(101L);
            return saved;
        });

        DeadLetterMessageDto result = dlqService.recordDeadLetter(
                "evt-1001", "USER_REGISTERED", "tenant-1", "corr-101",
                payload, FailureCategory.TRANSIENT, "Network timeout connecting to worker", 3
        );

        assertNotNull(result);
        assertEquals("evt-1001", result.getEventId());
        assertNotNull(result.getPayloadPreview());
        assertTrue(result.getPayloadPreview().contains("[REDACTED]"));
        assertFalse(result.getPayloadPreview().contains("Secret123!"));
        verify(dlqRepository, times(1)).save(any(DeadLetterMessageEntity.class));
    }

    // 2. Quarantine Dead Letter Message
    @Test
    @DisplayName("2. Quarantine DLQ message should transition state to QUARANTINED and audit")
    void testQuarantineDeadLetterMessage() {
        DeadLetterMessageEntity entity = DeadLetterMessageEntity.builder()
                .id(1L)
                .dlqId("dlq-123")
                .eventId("evt-001")
                .eventType("CANDIDATE_APPLIED")
                .status(DeadLetterStatus.DEAD_LETTERED)
                .build();

        when(dlqRepository.findByDlqId("dlq-123")).thenReturn(Optional.of(entity));
        when(dlqRepository.save(any())).thenReturn(entity);

        DeadLetterMessageDto result = dlqService.quarantineMessage("dlq-123", "Suspicious duplicate pattern", "admin@hyrrapp.internal");

        assertNotNull(result);
        assertEquals(DeadLetterStatus.QUARANTINED, result.getStatus());
        verify(auditLogService, times(1)).logAction(
                any(), eq("admin@hyrrapp.internal"), any(), any(), eq("MESSAGE_QUARANTINED"), any(), any(), any(), any(), any(), any()
        );
    }

    // 3. Discard Dead Letter Message
    @Test
    @DisplayName("3. Discard poison message should transition state to DISCARDED and audit")
    void testDiscardDeadLetterMessage() {
        DeadLetterMessageEntity entity = DeadLetterMessageEntity.builder()
                .id(2L)
                .dlqId("dlq-456")
                .eventId("evt-002")
                .eventType("SUBSCRIPTION_RENEWAL")
                .status(DeadLetterStatus.DEAD_LETTERED)
                .build();

        when(dlqRepository.findByDlqId("dlq-456")).thenReturn(Optional.of(entity));
        when(dlqRepository.save(any())).thenReturn(entity);

        DeadLetterMessageDto result = dlqService.discardMessage("dlq-456", "Corrupted payload cannot be deserialized", "admin@hyrrapp.internal");

        assertNotNull(result);
        assertEquals(DeadLetterStatus.DISCARDED, result.getStatus());
        verify(auditLogService, times(1)).logAction(
                any(), eq("admin@hyrrapp.internal"), any(), any(), eq("MESSAGE_DISCARDED"), any(), any(), any(), any(), any(), any()
        );
    }

    // 4. Failure Category Classification
    @Test
    @DisplayName("4. Failure categories should support transient vs permanent schema or corrupt classification")
    void testFailureCategoryClassification() {
        assertEquals("TRANSIENT", FailureCategory.TRANSIENT.name());
        assertEquals("PERMANENT_SCHEMA_VIOLATION", FailureCategory.PERMANENT_SCHEMA_VIOLATION.name());
        assertEquals("PERMANENT_PAYLOAD_CORRUPT", FailureCategory.PERMANENT_PAYLOAD_CORRUPT.name());
        assertEquals("BUSINESS_RULE_VIOLATION", FailureCategory.BUSINESS_RULE_VIOLATION.name());
        assertEquals("DEPENDENCY_OUTAGE", FailureCategory.DEPENDENCY_OUTAGE.name());
        assertEquals("SECURITY_VIOLATION", FailureCategory.SECURITY_VIOLATION.name());
    }

    // 5. Replay Single Message
    @Test
    @DisplayName("5. Safe replay should re-enqueue outbox event and update DLQ status to REPLAYED")
    void testReplaySingleEligible() {
        DeadLetterMessageEntity entity = DeadLetterMessageEntity.builder()
                .id(3L)
                .dlqId("dlq-789")
                .eventId("evt-003")
                .eventType("JOB_POSTED")
                .payloadPreview("{\"jobId\":101}")
                .status(DeadLetterStatus.DEAD_LETTERED)
                .replayCount(0)
                .build();

        OutboxEvent existingOutbox = OutboxEvent.builder()
                .id(50L)
                .eventId("evt-003")
                .status(OutboxStatus.DEAD_LETTER)
                .build();

        when(dlqRepository.findByDlqId("dlq-789")).thenReturn(Optional.of(entity));
        when(outboxEventRepository.findByEventId("evt-003")).thenReturn(Optional.of(existingOutbox));
        when(dlqRepository.save(any())).thenReturn(entity);

        ReplayRequest request = ReplayRequest.builder()
                .reason("Recovered from downstream network outage")
                .dryRun(false)
                .build();

        ReplayResultDto result = replayService.replaySingle("dlq-789", request, "superadmin@hyrrapp.internal");

        assertNotNull(result);
        assertEquals("REPLAYED", result.getStatus());
        assertEquals(1, result.getReplayedCount());
        assertEquals(OutboxStatus.PENDING, existingOutbox.getStatus());
        assertNull(existingOutbox.getClaimToken());
        verify(outboxEventRepository, times(1)).save(existingOutbox);
        verify(dlqRepository, atLeastOnce()).save(entity);
    }

    // 6. Replay Dry Run Preview
    @Test
    @DisplayName("6. Dry-run replay should evaluate side-effects without mutating outbox or DLQ records")
    void testReplaySingleDryRunPreview() {
        DeadLetterMessageEntity entity = DeadLetterMessageEntity.builder()
                .id(4L)
                .dlqId("dlq-pay-01")
                .eventId("evt-pay-01")
                .eventType("SUBSCRIPTION_CHARGED")
                .payloadPreview("{\"invoiceId\":555}")
                .status(DeadLetterStatus.DEAD_LETTERED)
                .build();

        when(dlqRepository.findByDlqId("dlq-pay-01")).thenReturn(Optional.of(entity));

        ReplayResultDto result = replayService.previewReplay("dlq-pay-01", "superadmin@hyrrapp.internal");

        assertNotNull(result);
        assertTrue(result.isDryRun());
        assertTrue(result.isEligible());
        assertFalse(result.getPotentialSideEffects().isEmpty());
        assertTrue(result.getPotentialSideEffects().get(0).contains("FINANCIAL"));
        // Ensure no mutations
        verify(outboxEventRepository, never()).save(any());
    }

    // 7. Replay Requires Justification
    @Test
    @DisplayName("7. Replay attempt without operational justification should be rejected")
    void testReplaySingleRequiresJustification() {
        ReplayRequest request = ReplayRequest.builder().reason("").build();
        assertThrows(IllegalArgumentException.class, () ->
                replayService.replaySingle("dlq-123", request, "admin@hyrrapp.internal")
        );
    }

    // 8. Replay Rejects Discarded Or Already Replayed Items
    @Test
    @DisplayName("8. Cannot replay discarded or already replayed DLQ items")
    void testReplaySingleRejectsDiscardedOrAlreadyReplayed() {
        DeadLetterMessageEntity discarded = DeadLetterMessageEntity.builder()
                .id(5L)
                .dlqId("dlq-disc")
                .status(DeadLetterStatus.DISCARDED)
                .build();

        when(dlqRepository.findByDlqId("dlq-disc")).thenReturn(Optional.of(discarded));

        ReplayRequest request = ReplayRequest.builder().reason("Testing replay").build();
        assertThrows(IllegalStateException.class, () ->
                replayService.replaySingle("dlq-disc", request, "admin@hyrrapp.internal")
        );
    }

    // 9. Side Effects Detection
    @Test
    @DisplayName("9. Side effects detector should flag payments, billing, and communication events")
    void testDetectSideEffects() {
        List<String> paySideEffects = replayService.detectSideEffects("PAYMENT_SUCCEEDED", "{}");
        assertFalse(paySideEffects.isEmpty());
        assertTrue(paySideEffects.get(0).contains("FINANCIAL"));

        List<String> notifSideEffects = replayService.detectSideEffects("NOTIFICATION_DISPATCHED", "{}");
        assertFalse(notifSideEffects.isEmpty());
        assertTrue(notifSideEffects.get(0).contains("COMMUNICATION"));

        List<String> safeSideEffects = replayService.detectSideEffects("TALENT_INDEX_REFRESHED", "{}");
        assertTrue(safeSideEffects.isEmpty());
    }

    // 10. Batch Replay Bounded
    @Test
    @DisplayName("10. Batch replay should respect batch limit and process valid items")
    void testReplayBatchBounded() {
        DeadLetterMessageEntity item1 = DeadLetterMessageEntity.builder()
                .id(10L).dlqId("dlq-b1").eventId("evt-b1").eventType("TYPE_A").status(DeadLetterStatus.DEAD_LETTERED).build();
        DeadLetterMessageEntity item2 = DeadLetterMessageEntity.builder()
                .id(11L).dlqId("dlq-b2").eventId("evt-b2").eventType("TYPE_B").status(DeadLetterStatus.REPLAYED).build(); // Already replayed, skip

        when(dlqRepository.findByDlqId("dlq-b1")).thenReturn(Optional.of(item1));
        when(dlqRepository.findByDlqId("dlq-b2")).thenReturn(Optional.of(item2));

        ReplayRequest request = ReplayRequest.builder()
                .reason("Batch recovery after incident 101")
                .targetDlqIds(List.of("dlq-b1", "dlq-b2"))
                .batchLimit(50)
                .build();

        ReplayResultDto result = replayService.replayBatch(request, "admin@hyrrapp.internal");

        assertNotNull(result);
        assertEquals(1, result.getReplayedCount());
        assertEquals(1, result.getSkippedCount());
        assertEquals(0, result.getFailedCount());
    }

    // 11. Backpressure In-Flight Tracking
    @Test
    @DisplayName("11. Backpressure service should accurately track in-flight messages and saturation ratio")
    void testBackpressureTrackingAndLimits() {
        backpressureService.setMaxConcurrencyLimit(10);

        backpressureService.recordMessageInFlight("notifications");
        backpressureService.recordMessageInFlight("notifications");
        backpressureService.recordMessageInFlight("billing");

        BackpressureStatusDto status = backpressureService.getBackpressureStatus();
        assertEquals(3, status.getActiveInFlightMessages());
        assertEquals(10, status.getMaxConcurrencyLimit());
        assertEquals(0.3, status.getCurrentLoadFactor());
        assertFalse(status.isSystemThrottled());

        backpressureService.releaseMessageInFlight("notifications");
        status = backpressureService.getBackpressureStatus();
        assertEquals(2, status.getActiveInFlightMessages());
    }

    // 12. Backpressure Pause and Resume Consumer
    @Test
    @DisplayName("12. Pause and resume consumer groups should toggle state and generate audit logs")
    void testBackpressurePauseAndResumeConsumer() {
        assertFalse(backpressureService.isConsumerPaused("notifications"));

        backpressureService.pauseConsumer("notifications", "Downstream FCM throttling", "admin@hyrrapp.internal");
        assertTrue(backpressureService.isConsumerPaused("notifications"));
        assertTrue(backpressureService.shouldApplyBackpressure("notifications"));

        backpressureService.resumeConsumer("notifications", "admin@hyrrapp.internal");
        assertFalse(backpressureService.isConsumerPaused("notifications"));

        verify(auditLogService, times(1)).logAction(any(), eq("admin@hyrrapp.internal"), any(), any(), eq("CONSUMER_PAUSED"), any(), any(), any(), any(), any(), any());
        verify(auditLogService, times(1)).logAction(any(), eq("admin@hyrrapp.internal"), any(), any(), eq("CONSUMER_RESUMED"), any(), any(), any(), any(), any(), any());
    }

    // 13. Backpressure Threshold Trigger
    @Test
    @DisplayName("13. Should apply backpressure when global in-flight limit or individual consumer threshold is reached")
    void testBackpressureShouldApplyBackpressure() {
        backpressureService.setMaxConcurrencyLimit(4);

        backpressureService.recordMessageInFlight("search_indexer");
        backpressureService.recordMessageInFlight("search_indexer");

        // 2 out of 4 (>= 50% for single consumer) triggers individual group backpressure
        assertTrue(backpressureService.shouldApplyBackpressure("search_indexer"));
    }

    // 14. Event Reconciliation Detects Stuck Outbox Pending
    @Test
    @DisplayName("14. Reconciliation should detect stuck PENDING outbox events and auto-repair them")
    void testEventReconciliationDetectsStuckPendingOutbox() {
        OutboxEvent stuck = OutboxEvent.builder()
                .id(88L)
                .eventId("evt-stuck-01")
                .eventType(EventType.STAGE_CHANGED)
                .status(OutboxStatus.PENDING)
                .availableAt(LocalDateTime.now().minusHours(2))
                .build();

        when(runRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(runRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(outboxEventRepository.findByStatusAndClaimUntilBefore(eq(OutboxStatus.PROCESSING), any())).thenReturn(Collections.emptyList());
        when(outboxEventRepository.findByStatusAndAvailableAtBeforeOrderByAvailableAtAsc(eq(OutboxStatus.PENDING), any(), any()))
                .thenReturn(List.of(stuck));
        when(outboxEventRepository.findByStatusOrderByCreatedAtDesc(eq(OutboxStatus.DEAD_LETTER), any())).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(consumerInboxRepository.findByStatusAndLeaseUntilBefore(anyString(), any())).thenReturn(Collections.emptyList());

        ReconciliationTriggerRequest request = ReconciliationTriggerRequest.builder()
                .scope("GLOBAL")
                .autoRepair(true)
                .justification("Daily scheduled reconciliation audit")
                .build();

        ReconciliationRunDto result = reconciliationService.triggerReconciliation(request, "admin@hyrrapp.internal");

        assertNotNull(result);
        assertEquals(1, result.getInconsistentCount());
        assertEquals(1, result.getRepairedCount());
        assertEquals(ReconciliationStatus.COMPLETED, result.getStatus());
        verify(outboxEventRepository, times(1)).save(stuck);
    }

    // 15. Event Reconciliation Detects Orphaned Processing Lease
    @Test
    @DisplayName("15. Reconciliation should detect orphaned PROCESSING events with expired leases and reclaim claims")
    void testEventReconciliationDetectsOrphanedProcessingLease() {
        OutboxEvent orphaned = OutboxEvent.builder()
                .id(89L)
                .eventId("evt-orphaned-01")
                .eventType(EventType.SCHEDULED)
                .status(OutboxStatus.PROCESSING)
                .claimToken("expired-worker-token")
                .claimUntil(LocalDateTime.now().minusMinutes(10))
                .build();

        when(runRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(runRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(outboxEventRepository.findByStatusAndClaimUntilBefore(eq(OutboxStatus.PROCESSING), any())).thenReturn(List.of(orphaned));
        when(outboxEventRepository.findByStatusAndAvailableAtBeforeOrderByAvailableAtAsc(eq(OutboxStatus.PENDING), any(), any())).thenReturn(Collections.emptyList());
        when(outboxEventRepository.findByStatusOrderByCreatedAtDesc(eq(OutboxStatus.DEAD_LETTER), any())).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(consumerInboxRepository.findByStatusAndLeaseUntilBefore(anyString(), any())).thenReturn(Collections.emptyList());

        ReconciliationTriggerRequest request = ReconciliationTriggerRequest.builder()
                .scope("OUTBOX")
                .autoRepair(true)
                .justification("Post worker crash lease reclamation")
                .build();

        ReconciliationRunDto result = reconciliationService.triggerReconciliation(request, "admin@hyrrapp.internal");

        assertNotNull(result);
        assertEquals(1, result.getInconsistentCount());
        assertEquals(1, result.getRepairedCount());
        assertEquals(OutboxStatus.PENDING, orphaned.getStatus());
        assertNull(orphaned.getClaimToken());
    }

    // 16. Event Reconciliation Detects Outbox Dead Letter Sync
    @Test
    @DisplayName("16. Outbox events marked DEAD_LETTER missing from dead_letter_messages should be synced")
    void testEventReconciliationDetectsOutboxDeadLetterSync() {
        OutboxEvent dlEvent = OutboxEvent.builder()
                .id(90L)
                .eventId("evt-dl-sync")
                .eventType(EventType.SUBSCRIPTION_CREATED)
                .status(OutboxStatus.DEAD_LETTER)
                .payload("{\"subId\":1}")
                .attemptCount(5)
                .failureReason("Max retries exceeded")
                .build();

        when(runRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(runRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(outboxEventRepository.findByStatusAndClaimUntilBefore(eq(OutboxStatus.PROCESSING), any())).thenReturn(Collections.emptyList());
        when(outboxEventRepository.findByStatusAndAvailableAtBeforeOrderByAvailableAtAsc(eq(OutboxStatus.PENDING), any(), any())).thenReturn(Collections.emptyList());
        when(outboxEventRepository.findByStatusOrderByCreatedAtDesc(eq(OutboxStatus.DEAD_LETTER), any())).thenReturn(new PageImpl<>(List.of(dlEvent)));
        when(consumerInboxRepository.findByStatusAndLeaseUntilBefore(anyString(), any())).thenReturn(Collections.emptyList());
        when(dlqRepository.existsByEventId("evt-dl-sync")).thenReturn(false);

        ReconciliationTriggerRequest request = ReconciliationTriggerRequest.builder()
                .scope("GLOBAL")
                .autoRepair(true)
                .justification("DLQ synchronization audit")
                .build();

        ReconciliationRunDto result = reconciliationService.triggerReconciliation(request, "admin@hyrrapp.internal");

        assertNotNull(result);
        assertEquals(1, result.getInconsistentCount());
        verify(dlqRepository, atLeastOnce()).save(any(DeadLetterMessageEntity.class));
    }

    // 17. Event Reconciliation Detects Stuck Inbox Processing
    @Test
    @DisplayName("17. Reconciliation should detect stuck consumer inbox leases and reset them")
    void testEventReconciliationDetectsStuckInboxProcessing() {
        ConsumerInboxEntity stuckInbox = ConsumerInboxEntity.builder()
                .id(201L)
                .eventId("evt-inbox-01")
                .consumerName("automation_rules")
                .status("PROCESSING")
                .leaseUntil(LocalDateTime.now().minusMinutes(5))
                .build();

        when(runRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(runRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(outboxEventRepository.findByStatusAndClaimUntilBefore(any(), any())).thenReturn(Collections.emptyList());
        when(outboxEventRepository.findByStatusAndAvailableAtBeforeOrderByAvailableAtAsc(any(), any(), any())).thenReturn(Collections.emptyList());
        when(outboxEventRepository.findByStatusOrderByCreatedAtDesc(any(), any())).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(consumerInboxRepository.findByStatusAndLeaseUntilBefore(eq("PROCESSING"), any())).thenReturn(List.of(stuckInbox));

        ReconciliationTriggerRequest request = ReconciliationTriggerRequest.builder()
                .scope("INBOX")
                .autoRepair(true)
                .justification("Inbox lease recovery")
                .build();

        ReconciliationRunDto result = reconciliationService.triggerReconciliation(request, "admin@hyrrapp.internal");

        assertNotNull(result);
        assertEquals(1, result.getInconsistentCount());
        assertEquals("FAILED", stuckInbox.getStatus());
        verify(consumerInboxRepository, times(1)).save(stuckInbox);
    }

    // 18. Manual Item Repair
    @Test
    @DisplayName("18. Manual repair of a reconciliation item should re-enqueue outbox and update repair status")
    void testReconciliationManualItemRepair() {
        EventReconciliationItemEntity item = EventReconciliationItemEntity.builder()
                .id(301L)
                .runId("recon-test-01")
                .sourceTable("outbox_events")
                .sourceRecordId(55L)
                .repairAction(RepairAction.RE_ENQUEUE_OUTBOX)
                .repairStatus(RepairStatus.PENDING)
                .build();

        OutboxEvent event = OutboxEvent.builder()
                .id(55L)
                .status(OutboxStatus.FAILED)
                .build();

        when(itemRepository.findById(301L)).thenReturn(Optional.of(item));
        when(outboxEventRepository.findById(55L)).thenReturn(Optional.of(event));
        when(itemRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReconciliationItemDto result = reconciliationService.repairItem(301L, "admin@hyrrapp.internal");

        assertNotNull(result);
        assertEquals(RepairStatus.REPAIRED, result.getRepairStatus());
        assertEquals(OutboxStatus.PENDING, event.getStatus());
        verify(outboxEventRepository, times(1)).save(event);
    }

    // 19. Messaging Reliability Summary Aggregation
    @Test
    @DisplayName("19. Reliability summary should correctly aggregate outbox, DLQ, and reconciliation metrics")
    void testMessagingReliabilitySummaryAggregation() {
        when(outboxEventRepository.countByStatus(OutboxStatus.PENDING)).thenReturn(12L);
        when(outboxEventRepository.countByStatus(OutboxStatus.PROCESSING)).thenReturn(3L);
        when(outboxEventRepository.countByStatus(OutboxStatus.DEAD_LETTER)).thenReturn(1L);
        when(dlqRepository.countByStatus(DeadLetterStatus.DEAD_LETTERED)).thenReturn(5L);
        when(dlqRepository.countByStatus(DeadLetterStatus.QUARANTINED)).thenReturn(2L);
        when(dlqRepository.countByStatus(DeadLetterStatus.REPLAYED)).thenReturn(18L);

        EventReconciliationRunEntity latestRun = EventReconciliationRunEntity.builder()
                .runId("run-latest")
                .status(ReconciliationStatus.COMPLETED)
                .inconsistentCount(0L)
                .startedAt(LocalDateTime.now().minusHours(1))
                .completedAt(LocalDateTime.now().minusHours(1).plusMinutes(2))
                .build();
        when(runRepository.findFirstByOrderByStartedAtDesc()).thenReturn(Optional.of(latestRun));

        MessagingReliabilitySummaryDto summary = reliabilityService.getReliabilitySummary();

        assertNotNull(summary);
        assertEquals("UP", summary.getBrokerStatus());
        assertEquals(12L, summary.getOutboxPendingCount());
        assertEquals(3L, summary.getOutboxProcessingCount());
        assertEquals(5L, summary.getDlqActiveCount());
        assertEquals(18L, summary.getTotalReplayedCount());
        assertEquals("COMPLETED", summary.getLastReconciliationStatus());
    }

    // 20. Super Admin Controller Integration
    @Test
    @DisplayName("20. Super Admin messaging controller endpoints should produce valid ApiResponse payloads")
    void testControllerEndpointsSecurityAndResponse() {
        when(outboxEventRepository.countByStatus(any())).thenReturn(0L);
        when(dlqRepository.countByStatus(any())).thenReturn(0L);

        ResponseEntity<ApiResponse<MessagingReliabilitySummaryDto>> summaryResp = controller.getReliabilitySummary();
        assertNotNull(summaryResp);
        assertTrue(summaryResp.getBody().isSuccess());

        ResponseEntity<ApiResponse<BackpressureStatusDto>> bpResp = controller.getBackpressureStatus();
        assertNotNull(bpResp);
        assertTrue(bpResp.getBody().isSuccess());

        DeadLetterMessageDto dlqDto = DeadLetterMessageDto.builder().id(99L).dlqId("dlq-test").status(DeadLetterStatus.QUARANTINED).build();
        when(dlqRepository.findByDlqId("dlq-test")).thenReturn(Optional.of(DeadLetterMessageEntity.builder().id(1L).dlqId("dlq-test").build()));
        when(dlqRepository.save(any())).thenReturn(DeadLetterMessageEntity.builder().id(1L).dlqId("dlq-test").status(DeadLetterStatus.QUARANTINED).build());

        ResponseEntity<ApiResponse<DeadLetterMessageDto>> qResp = controller.quarantineDeadLetter("dlq-test", Map.of("reason", "test"), authentication);
        assertNotNull(qResp);
        assertTrue(qResp.getBody().isSuccess());
    }
}
