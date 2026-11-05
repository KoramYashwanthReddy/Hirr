package com.hyrrapp.modules.messaging.reliability.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.ConsumerInboxRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.messaging.reliability.dto.ReconciliationItemDto;
import com.hyrrapp.modules.messaging.reliability.dto.ReconciliationRunDto;
import com.hyrrapp.modules.messaging.reliability.dto.ReconciliationTriggerRequest;
import com.hyrrapp.modules.messaging.reliability.entity.DeadLetterMessageEntity;
import com.hyrrapp.modules.messaging.reliability.entity.EventReconciliationItemEntity;
import com.hyrrapp.modules.messaging.reliability.entity.EventReconciliationRunEntity;
import com.hyrrapp.modules.messaging.reliability.enums.*;
import com.hyrrapp.modules.messaging.reliability.repository.DeadLetterMessageRepository;
import com.hyrrapp.modules.messaging.reliability.repository.EventReconciliationItemRepository;
import com.hyrrapp.modules.messaging.reliability.repository.EventReconciliationRunRepository;
import com.hyrrapp.modules.messaging.reliability.service.DeadLetterQueueService;
import com.hyrrapp.modules.messaging.reliability.service.EventReconciliationService;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class EventReconciliationServiceImpl implements EventReconciliationService {

    private final EventReconciliationRunRepository runRepository;
    private final EventReconciliationItemRepository itemRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ConsumerInboxRepository consumerInboxRepository;
    private final DeadLetterMessageRepository dlqRepository;
    private final DeadLetterQueueService dlqService;
    private final SuperAdminAuditLogService auditLogService;

    @Override
    @Transactional
    public ReconciliationRunDto triggerReconciliation(ReconciliationTriggerRequest request, String actorEmail) {
        if (request == null || request.getJustification() == null || request.getJustification().trim().isBlank()) {
            throw new IllegalArgumentException("Operational justification is mandatory to trigger reconciliation");
        }

        String runId = "recon-" + UUID.randomUUID();
        log.info("Starting reconciliation run [{}] initiated by: {}", runId, actorEmail);

        LocalDateTime now = LocalDateTime.now();
        EventReconciliationRunEntity run = EventReconciliationRunEntity.builder()
                .runId(runId)
                .scope(request.getScope() != null ? request.getScope().toUpperCase() : "GLOBAL")
                .tenantId(request.getTenantId())
                .status(ReconciliationStatus.IN_PROGRESS)
                .checkpointTimestamp(now)
                .initiatedBy(actorEmail)
                .justification(request.getJustification())
                .startedAt(now)
                .recordsInspected(0L)
                .consistentCount(0L)
                .inconsistentCount(0L)
                .repairedCount(0L)
                .unresolvedCount(0L)
                .build();
        run = runRepository.saveAndFlush(run);

        List<EventReconciliationItemEntity> items = new ArrayList<>();
        long inspected = 0;
        long repaired = 0;

        try {
            int lookbackMins = request.getLookbackMinutes() > 0 ? request.getLookbackMinutes() : 1440;
            LocalDateTime cutoff = now.minusMinutes(lookbackMins);
            int batchLimit = request.getBatchLimit() > 0 ? Math.min(request.getBatchLimit(), 1000) : 500;

            // 1. Scan for Orphaned Outbox Processing (claims expired)
            List<OutboxEvent> expiredClaims = outboxEventRepository.findByStatusAndClaimUntilBefore(
                    OutboxStatus.PROCESSING, now);
            inspected += expiredClaims.size();

            for (OutboxEvent event : expiredClaims) {
                boolean autoRepair = request.isAutoRepair();
                if (autoRepair) {
                    event.setStatus(OutboxStatus.PENDING);
                    event.setClaimToken(null);
                    event.setClaimUntil(null);
                    event.setAvailableAt(now);
                    event.setFailureReason("Reconciliation auto-repaired orphaned worker lease");
                    outboxEventRepository.save(event);
                    repaired++;
                }

                items.add(EventReconciliationItemEntity.builder()
                        .runId(runId)
                        .itemRef("item-" + UUID.randomUUID())
                        .inconsistencyType(InconsistencyType.ORPHANED_OUTBOX_PROCESSING)
                        .severity(InconsistencySeverity.HIGH)
                        .eventId(event.getEventId())
                        .eventType(event.getEventType() != null ? event.getEventType().name() : "UNKNOWN")
                        .sourceTable("outbox_events")
                        .sourceRecordId(event.getId())
                        .details("Worker processing claim expired at " + event.getClaimUntil() + " but event remained in PROCESSING status.")
                        .repairAction(RepairAction.RECLAIM_LEASE)
                        .repairStatus(autoRepair ? RepairStatus.REPAIRED : RepairStatus.PENDING)
                        .repairedAt(autoRepair ? now : null)
                        .repairedBy(autoRepair ? "SYSTEM_AUTO_REPAIR" : null)
                        .build());
            }

            // 2. Scan for Stuck Outbox Pending Events (pending for > 15 mins)
            LocalDateTime stuckThreshold = now.minusMinutes(15);
            List<OutboxEvent> stuckPending = outboxEventRepository.findByStatusAndAvailableAtBeforeOrderByAvailableAtAsc(
                    OutboxStatus.PENDING, stuckThreshold, PageRequest.of(0, batchLimit));
            inspected += stuckPending.size();

            for (OutboxEvent event : stuckPending) {
                // If availableAt is earlier than stuck threshold and not yet claimed
                if (event.getClaimUntil() == null || event.getClaimUntil().isBefore(now)) {
                    boolean autoRepair = request.isAutoRepair();
                    if (autoRepair) {
                        event.setAvailableAt(now);
                        outboxEventRepository.save(event);
                        repaired++;
                    }

                    items.add(EventReconciliationItemEntity.builder()
                            .runId(runId)
                            .itemRef("item-" + UUID.randomUUID())
                            .inconsistencyType(InconsistencyType.STUCK_OUTBOX_PENDING)
                            .severity(InconsistencySeverity.MEDIUM)
                            .eventId(event.getEventId())
                            .eventType(event.getEventType() != null ? event.getEventType().name() : "UNKNOWN")
                            .sourceTable("outbox_events")
                            .sourceRecordId(event.getId())
                            .details("Event stuck in PENDING status since " + event.getAvailableAt() + " without being claimed.")
                            .repairAction(RepairAction.RE_ENQUEUE_OUTBOX)
                            .repairStatus(autoRepair ? RepairStatus.REPAIRED : RepairStatus.PENDING)
                            .repairedAt(autoRepair ? now : null)
                            .repairedBy(autoRepair ? "SYSTEM_AUTO_REPAIR" : null)
                            .build());
                }
            }

            // 3. Scan for Outbox Dead Letters not yet synchronized to dead_letter_messages
            List<OutboxEvent> deadLetterEvents = outboxEventRepository.findByStatusOrderByCreatedAtDesc(
                    OutboxStatus.DEAD_LETTER, PageRequest.of(0, 100)).getContent();
            inspected += deadLetterEvents.size();

            for (OutboxEvent dlEvent : deadLetterEvents) {
                boolean existsInDlq = dlqRepository.existsByEventId(dlEvent.getEventId());
                if (!existsInDlq) {
                    boolean autoRepair = request.isAutoRepair();
                    if (autoRepair) {
                        dlqService.recordDeadLetter(
                                dlEvent.getEventId(),
                                dlEvent.getEventType() != null ? dlEvent.getEventType().name() : "UNKNOWN",
                                dlEvent.getTenantId(),
                                dlEvent.getCorrelationId(),
                                dlEvent.getPayload(),
                                FailureCategory.UNRESOLVED,
                                dlEvent.getFailureReason() != null ? dlEvent.getFailureReason() : "Reconciliation auto-synced from outbox DEAD_LETTER",
                                dlEvent.getAttemptCount()
                        );
                        repaired++;
                    }

                    items.add(EventReconciliationItemEntity.builder()
                            .runId(runId)
                            .itemRef("item-" + UUID.randomUUID())
                            .inconsistencyType(InconsistencyType.OUTBOX_DEAD_LETTER)
                            .severity(InconsistencySeverity.HIGH)
                            .eventId(dlEvent.getEventId())
                            .eventType(dlEvent.getEventType() != null ? dlEvent.getEventType().name() : "UNKNOWN")
                            .sourceTable("outbox_events")
                            .sourceRecordId(dlEvent.getId())
                            .details("Outbox marked DEAD_LETTER but missing corresponding entry in dead_letter_messages.")
                            .repairAction(RepairAction.TRIGGER_REPLAY)
                            .repairStatus(autoRepair ? RepairStatus.REPAIRED : RepairStatus.PENDING)
                            .repairedAt(autoRepair ? now : null)
                            .repairedBy(autoRepair ? "SYSTEM_AUTO_REPAIR" : null)
                            .build());
                }
            }

            // 4. Scan Consumer Inbox for Stuck Leases
            List<ConsumerInboxEntity> stuckInboxes = consumerInboxRepository.findByStatusAndLeaseUntilBefore("PROCESSING", now);
            inspected += stuckInboxes.size();

            for (ConsumerInboxEntity inbox : stuckInboxes) {
                boolean autoRepair = request.isAutoRepair();
                if (autoRepair) {
                    inbox.setStatus("FAILED");
                    inbox.setLastError("Reconciliation reset expired consumer processing lease.");
                    consumerInboxRepository.save(inbox);
                    repaired++;
                }

                items.add(EventReconciliationItemEntity.builder()
                        .runId(runId)
                        .itemRef("item-" + UUID.randomUUID())
                        .inconsistencyType(InconsistencyType.STUCK_INBOX_PROCESSING)
                        .severity(InconsistencySeverity.HIGH)
                        .eventId(inbox.getEventId())
                        .eventType(inbox.getEventType())
                        .sourceTable("outbox_consumer_inbox")
                        .sourceRecordId(inbox.getId())
                        .details("Consumer [" + inbox.getConsumerName() + "] lease expired at " + inbox.getLeaseUntil())
                        .repairAction(RepairAction.RECLAIM_LEASE)
                        .repairStatus(autoRepair ? RepairStatus.REPAIRED : RepairStatus.PENDING)
                        .repairedAt(autoRepair ? now : null)
                        .repairedBy(autoRepair ? "SYSTEM_AUTO_REPAIR" : null)
                        .build());
            }

            // Persist all items
            if (!items.isEmpty()) {
                itemRepository.saveAll(items);
            }

            long totalInconsistencies = items.size();
            long unresolved = totalInconsistencies - repaired;
            long consistent = Math.max(0, inspected - totalInconsistencies);

            run.setRecordsInspected(inspected);
            run.setConsistentCount(consistent);
            run.setInconsistentCount(totalInconsistencies);
            run.setRepairedCount(repaired);
            run.setUnresolvedCount(unresolved);
            run.setStatus(totalInconsistencies == 0
                    ? ReconciliationStatus.COMPLETED
                    : (unresolved == 0 ? ReconciliationStatus.COMPLETED : ReconciliationStatus.COMPLETED_WITH_INCONSISTENCIES));
            run.setCompletedAt(LocalDateTime.now());
            run = runRepository.save(run);

            // Audit
            auditLogService.logAction(
                    null,
                    actorEmail,
                    null,
                    request.getTenantId(),
                    "MESSAGING_RECONCILIATION_RUN",
                    String.format("Reconciliation run [%s] finished. Inspected: %d, Inconsistencies: %d, Repaired: %d. Scope: %s",
                            runId, inspected, totalInconsistencies, repaired, request.getScope()),
                    "MESSAGING_RECONCILIATION",
                    totalInconsistencies > 0 ? AuditSeverity.HIGH : AuditSeverity.INFO,
                    "SUCCESS",
                    null,
                    String.format("{\"runId\":\"%s\",\"inconsistencies\":%d}", runId, totalInconsistencies)
            );

            log.info("Reconciliation run [{}] completed. Inconsistencies: {}, Repaired: {}", runId, totalInconsistencies, repaired);

        } catch (Exception ex) {
            log.error("Reconciliation run [{}] failed", runId, ex);
            run.setStatus(ReconciliationStatus.FAILED);
            run.setErrorMessage(ex.getMessage());
            run.setCompletedAt(LocalDateTime.now());
            runRepository.save(run);

            auditLogService.logAction(
                    null,
                    actorEmail,
                    null,
                    request.getTenantId(),
                    "MESSAGING_RECONCILIATION_FAILED",
                    "Reconciliation run [" + runId + "] failed: " + ex.getMessage(),
                    "MESSAGING_RECONCILIATION",
                    AuditSeverity.CRITICAL,
                    "FAILURE",
                    null,
                    null
            );
            throw new RuntimeException("Reconciliation run failed: " + ex.getMessage(), ex);
        }

        return toRunDto(run, items);
    }

    @Override
    @Transactional(readOnly = true)
    public ReconciliationRunDto getReconciliationRun(String runId) {
        EventReconciliationRunEntity run = runRepository.findByRunId(runId)
                .orElseThrow(() -> new NoSuchElementException("Reconciliation run not found: " + runId));
        List<EventReconciliationItemEntity> items = itemRepository.findByRunId(runId);
        return toRunDto(run, items);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ReconciliationRunDto> listReconciliationRuns(Pageable pageable) {
        Page<EventReconciliationRunEntity> page = runRepository.findByOrderByStartedAtDesc(pageable);
        return PageResponse.of(page, r -> toRunDto(r, Collections.emptyList()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReconciliationItemDto> getRunItems(String runId) {
        return itemRepository.findByRunId(runId).stream()
                .map(this::toItemDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ReconciliationItemDto repairItem(Long itemId, String actorEmail) {
        EventReconciliationItemEntity item = itemRepository.findById(itemId)
                .orElseThrow(() -> new NoSuchElementException("Reconciliation item not found: " + itemId));

        if (item.getRepairStatus() == RepairStatus.REPAIRED) {
            return toItemDto(item);
        }

        LocalDateTime now = LocalDateTime.now();
        log.info("Executing targeted repair on reconciliation item [{}] by: {}", itemId, actorEmail);

        if (item.getRepairAction() == RepairAction.RE_ENQUEUE_OUTBOX && item.getSourceRecordId() != null) {
            Optional<OutboxEvent> opt = outboxEventRepository.findById(item.getSourceRecordId());
            if (opt.isPresent()) {
                OutboxEvent event = opt.get();
                event.setStatus(OutboxStatus.PENDING);
                event.setClaimToken(null);
                event.setClaimUntil(null);
                event.setAvailableAt(now);
                outboxEventRepository.save(event);
            }
        } else if (item.getRepairAction() == RepairAction.RECLAIM_LEASE) {
            if ("outbox_events".equalsIgnoreCase(item.getSourceTable()) && item.getSourceRecordId() != null) {
                outboxEventRepository.findById(item.getSourceRecordId()).ifPresent(event -> {
                    event.setStatus(OutboxStatus.PENDING);
                    event.setClaimToken(null);
                    event.setClaimUntil(null);
                    event.setAvailableAt(now);
                    outboxEventRepository.save(event);
                });
            } else if ("outbox_consumer_inbox".equalsIgnoreCase(item.getSourceTable()) && item.getSourceRecordId() != null) {
                consumerInboxRepository.findById(item.getSourceRecordId()).ifPresent(inbox -> {
                    inbox.setStatus("FAILED");
                    inbox.setLastError("Manual lease reclamation by " + actorEmail);
                    consumerInboxRepository.save(inbox);
                });
            }
        }

        item.setRepairStatus(RepairStatus.REPAIRED);
        item.setRepairedAt(now);
        item.setRepairedBy(actorEmail);
        item = itemRepository.save(item);

        // Update run repaired/unresolved counts
        runRepository.findByRunId(item.getRunId()).ifPresent(run -> {
            run.setRepairedCount(run.getRepairedCount() + 1);
            if (run.getUnresolvedCount() > 0) {
                run.setUnresolvedCount(run.getUnresolvedCount() - 1);
            }
            runRepository.save(run);
        });

        return toItemDto(item);
    }

    private ReconciliationRunDto toRunDto(EventReconciliationRunEntity entity, List<EventReconciliationItemEntity> items) {
        return ReconciliationRunDto.builder()
                .id(entity.getId())
                .runId(entity.getRunId())
                .scope(entity.getScope())
                .tenantId(entity.getTenantId())
                .status(entity.getStatus())
                .checkpointTimestamp(entity.getCheckpointTimestamp())
                .recordsInspected(entity.getRecordsInspected())
                .consistentCount(entity.getConsistentCount())
                .inconsistentCount(entity.getInconsistentCount())
                .repairedCount(entity.getRepairedCount())
                .unresolvedCount(entity.getUnresolvedCount())
                .initiatedBy(entity.getInitiatedBy())
                .justification(entity.getJustification())
                .startedAt(entity.getStartedAt())
                .completedAt(entity.getCompletedAt())
                .errorMessage(entity.getErrorMessage())
                .items(items.stream().map(this::toItemDto).collect(Collectors.toList()))
                .build();
    }

    private ReconciliationItemDto toItemDto(EventReconciliationItemEntity entity) {
        return ReconciliationItemDto.builder()
                .id(entity.getId())
                .runId(entity.getRunId())
                .itemRef(entity.getItemRef())
                .inconsistencyType(entity.getInconsistencyType())
                .severity(entity.getSeverity())
                .eventId(entity.getEventId())
                .eventType(entity.getEventType())
                .sourceTable(entity.getSourceTable())
                .sourceRecordId(entity.getSourceRecordId())
                .details(entity.getDetails())
                .repairAction(entity.getRepairAction())
                .repairStatus(entity.getRepairStatus())
                .repairedAt(entity.getRepairedAt())
                .repairedBy(entity.getRepairedBy())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
