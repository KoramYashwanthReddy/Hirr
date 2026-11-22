package com.hyrrapp.modules.support.escalation.service.impl;

import com.hyrrapp.modules.support.assignment.dto.CurrentAssignmentDto;
import com.hyrrapp.modules.support.assignment.dto.TransferTicketRequest;
import com.hyrrapp.modules.support.assignment.service.SupportAssignmentService;
import com.hyrrapp.modules.support.escalation.dto.*;
import com.hyrrapp.modules.support.escalation.service.EscalationExecutionService;
import com.hyrrapp.modules.support.escalation.service.EscalationPolicyService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EscalationExecutionServiceImpl implements EscalationExecutionService {

    private final EscalationPolicyService escalationPolicyService;
    private final SupportAssignmentService supportAssignmentService;
    private final SupportTicketService supportTicketService;

    private final Map<String, EscalationInstanceDto> instanceMap = new ConcurrentHashMap<>();
    private final Map<String, List<EscalationHistoryDto>> historyMap = new ConcurrentHashMap<>();

    @Override
    public synchronized EscalationInstanceDto triggerEscalation(TriggerEscalationRequest request, String actor, String actorRole) {
        if (request == null || request.getTicketReference() == null || request.getTriggerType() == null) {
            throw new IllegalArgumentException("Ticket reference and trigger type are required");
        }

        String ticketRef = request.getTicketReference();
        TicketDto ticket = supportTicketService.findTicketByReference(ticketRef)
                .orElseThrow(() -> new NoSuchElementException("Ticket not found: " + ticketRef));

        // Invariant: Do not escalate cancelled or already resolved tickets
        if ("CANCELLED".equalsIgnoreCase(ticket.getStatus()) || "CLOSED".equalsIgnoreCase(ticket.getStatus())) {
            throw new IllegalStateException("Ticket " + ticketRef + " is in terminal state (" + ticket.getStatus() + ") and cannot be escalated");
        }

        // Idempotency check: uq_esc_trigger_event
        String eventKey = request.getTriggerEventId() != null ? request.getTriggerEventId() : request.getTriggerType().name();
        for (EscalationInstanceDto existing : instanceMap.values()) {
            if (ticketRef.equalsIgnoreCase(existing.getTicketReference()) &&
                existing.getTriggerType() == request.getTriggerType() &&
                Objects.equals(existing.getTriggerEventId(), eventKey) &&
                existing.getStatus() != EscalationState.CANCELLED &&
                existing.getStatus() != EscalationState.FAILED) {
                log.info("Idempotent trigger: returning existing escalation {} for ticket {}", existing.getId(), ticketRef);
                return existing;
            }
        }

        // Policy resolution
        String priority = ticket.getPriority();
        String severity = ticket.getSeverity();
        String category = ticket.getCategoryCode();
        String companyId = ticket.getCompanyId();

        EscalationPolicyDto policy = escalationPolicyService.resolveApplicablePolicy(priority, severity, category, request.getTriggerType(), companyId)
                .orElseThrow(() -> new IllegalStateException("No applicable active escalation policy found for ticket: " + ticketRef));

        if (policy.getLevels() == null || policy.getLevels().isEmpty()) {
            throw new IllegalStateException("Resolved escalation policy " + policy.getId() + " has no configured levels");
        }

        Instant now = Instant.now();
        String escalationId = "ESC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        EscalationLevelDto initialLevel = policy.getLevels().get(0);

        CurrentAssignmentDto currentAssignment = null;
        try {
            currentAssignment = supportAssignmentService.getCurrentAssignment(ticketRef);
        } catch (Exception e) {
            log.warn("Could not query current assignment for {}: {}", ticketRef, e.getMessage());
        }

        String prevAssigneeId = currentAssignment != null && currentAssignment.getAssignedAgentId() != null ? String.valueOf(currentAssignment.getAssignedAgentId()) : null;
        String prevAssigneeName = currentAssignment != null ? currentAssignment.getAssignedAgentName() : null;
        String prevQueueId = currentAssignment != null ? currentAssignment.getAssignedQueueId() : null;

        // Target resolution & transfer execution
        boolean fallback = false;
        String fallbackReason = null;
        EscalationTargetType targetType = initialLevel.getTargetType();
        String targetId = initialLevel.getTargetId();

        // Circular routing protection: cannot route to current assignee
        if (targetType == EscalationTargetType.SPECIFIC_USER && Objects.equals(targetId, prevAssigneeId)) {
            if (initialLevel.getFallbackTargetType() != null && initialLevel.getFallbackTargetId() != null) {
                targetType = initialLevel.getFallbackTargetType();
                targetId = initialLevel.getFallbackTargetId();
                fallback = true;
                fallbackReason = "Target user is already the current assignee; routing to configured fallback " + targetId;
                log.warn(fallbackReason);
            } else {
                throw new IllegalStateException("Circular routing rejected: Escalation target " + targetId + " is already assigned to ticket " + ticketRef);
            }
        }

        // Execute ownership transfer if configured
        if (initialLevel.isTransferOwnership()) {
            executeOwnershipTransfer(ticketRef, targetType, targetId, prevAssigneeId, request.getReason(), actor);
        }

        EscalationState state = initialLevel.isRequiresAcknowledgement() ? EscalationState.AWAITING_ACKNOWLEDGEMENT : EscalationState.ASSIGNED;
        Instant ackDeadline = initialLevel.isRequiresAcknowledgement() && initialLevel.getAcknowledgementTimeoutMinutes() > 0 ?
                now.plus(initialLevel.getAcknowledgementTimeoutMinutes(), ChronoUnit.MINUTES) : null;

        EscalationInstanceDto instance = EscalationInstanceDto.builder()
                .id(escalationId)
                .ticketReference(ticketRef)
                .policyId(policy.getId())
                .policyVersion(policy.getVersion())
                .currentLevelNumber(initialLevel.getLevelNumber())
                .maxLevelNumber(policy.getLevels().size())
                .status(state)
                .triggerType(request.getTriggerType())
                .triggerReason(request.getReason())
                .triggerEventId(eventKey)
                .previousAssigneeId(prevAssigneeId)
                .previousAssigneeName(prevAssigneeName)
                .previousQueueId(prevQueueId)
                .currentAssigneeId(targetType == EscalationTargetType.SPECIFIC_USER ? targetId : null)
                .currentAssigneeName(targetType == EscalationTargetType.SPECIFIC_USER ? targetId : initialLevel.getTargetName())
                .currentQueueId(targetType == EscalationTargetType.QUEUE ? targetId : null)
                .currentTargetType(targetType)
                .currentTargetId(targetId)
                .fallbackUsed(fallback)
                .fallbackReason(fallbackReason)
                .acknowledgementDeadline(ackDeadline)
                .initiatedBy(actor != null ? actor : "SYSTEM")
                .retryCount(0)
                .createdAt(now)
                .updatedAt(now)
                .version(1L)
                .build();

        instanceMap.put(escalationId, instance);

        // Record history entries
        recordHistory(escalationId, ticketRef, initialLevel.getLevelNumber(), null, EscalationState.PENDING,
                EscalationActionType.TRIGGERED, actor, actorRole, request.getReason(), "Triggered by " + request.getTriggerType());

        if (fallback) {
            recordHistory(escalationId, ticketRef, initialLevel.getLevelNumber(), EscalationState.PENDING, EscalationState.PROCESSING,
                    EscalationActionType.FALLBACK_INVOKED, actor, actorRole, fallbackReason, "Fallback to " + targetType + ":" + targetId);
        }

        recordHistory(escalationId, ticketRef, initialLevel.getLevelNumber(), EscalationState.PROCESSING, state,
                EscalationActionType.OWNERSHIP_TRANSFERRED, actor, actorRole, "Assigned to " + targetType + ":" + targetId, "Ownership transferred");

        log.info("Successfully triggered escalation {} for ticket {} at level {}", escalationId, ticketRef, initialLevel.getLevelNumber());
        return instance;
    }

    @Override
    public synchronized EscalationInstanceDto acknowledgeEscalation(String escalationId, String actor, String reason) {
        if (escalationId == null) throw new IllegalArgumentException("Escalation ID is required");
        EscalationInstanceDto instance = instanceMap.get(escalationId);
        if (instance == null) throw new NoSuchElementException("Escalation instance not found: " + escalationId);

        if (instance.getStatus() != EscalationState.AWAITING_ACKNOWLEDGEMENT && instance.getStatus() != EscalationState.ASSIGNED) {
            throw new IllegalStateException("Escalation " + escalationId + " is in status " + instance.getStatus() + " and cannot be acknowledged");
        }

        Instant now = Instant.now();
        EscalationState fromStatus = instance.getStatus();
        EscalationInstanceDto acknowledged = instance.toBuilder()
                .status(EscalationState.ACKNOWLEDGED)
                .acknowledgedBy(actor != null ? actor : "STAFF")
                .acknowledgedAt(now)
                .updatedAt(now)
                .version(instance.getVersion() + 1)
                .build();

        instanceMap.put(escalationId, acknowledged);
        recordHistory(escalationId, instance.getTicketReference(), instance.getCurrentLevelNumber(), fromStatus, EscalationState.ACKNOWLEDGED,
                EscalationActionType.ACKNOWLEDGED, actor, "ASSIGNEE", reason != null ? reason : "Escalation acknowledged", "Acknowledged by " + actor);

        log.info("Escalation {} acknowledged by {}", escalationId, actor);
        return acknowledged;
    }

    @Override
    public synchronized EscalationInstanceDto advanceEscalation(String escalationId, String actor, String actorRole, String reason) {
        if (escalationId == null) throw new IllegalArgumentException("Escalation ID is required");
        EscalationInstanceDto instance = instanceMap.get(escalationId);
        if (instance == null) throw new NoSuchElementException("Escalation instance not found: " + escalationId);

        if (instance.getStatus() == EscalationState.COMPLETED || instance.getStatus() == EscalationState.CANCELLED) {
            throw new IllegalStateException("Cannot advance terminal escalation: " + instance.getStatus());
        }

        EscalationPolicyDto policy = escalationPolicyService.getPolicyById(instance.getPolicyId())
                .orElseThrow(() -> new IllegalStateException("Policy not found: " + instance.getPolicyId()));

        int nextLevelNumber = instance.getCurrentLevelNumber() + 1;
        Optional<EscalationLevelDto> nextLevelOpt = policy.getLevels().stream()
                .filter(l -> l.getLevelNumber() == nextLevelNumber)
                .findFirst();

        Instant now = Instant.now();
        EscalationState fromStatus = instance.getStatus();

        if (nextLevelOpt.isEmpty()) {
            // Already at max level: mark completed or escalated
            EscalationInstanceDto completed = instance.toBuilder()
                    .status(EscalationState.COMPLETED)
                    .completedAt(now)
                    .updatedAt(now)
                    .version(instance.getVersion() + 1)
                    .build();
            instanceMap.put(escalationId, completed);
            recordHistory(escalationId, instance.getTicketReference(), instance.getCurrentLevelNumber(), fromStatus, EscalationState.COMPLETED,
                    EscalationActionType.COMPLETED, actor, actorRole, reason != null ? reason : "Advanced past maximum level", "Maximum escalation level reached");
            return completed;
        }

        EscalationLevelDto nextLevel = nextLevelOpt.get();
        EscalationTargetType targetType = nextLevel.getTargetType();
        String targetId = nextLevel.getTargetId();

        if (nextLevel.isTransferOwnership()) {
            executeOwnershipTransfer(instance.getTicketReference(), targetType, targetId, instance.getCurrentAssigneeId(), reason, actor);
        }

        EscalationState newState = nextLevel.isRequiresAcknowledgement() ? EscalationState.AWAITING_ACKNOWLEDGEMENT : EscalationState.ESCALATED;
        Instant ackDeadline = nextLevel.isRequiresAcknowledgement() && nextLevel.getAcknowledgementTimeoutMinutes() > 0 ?
                now.plus(nextLevel.getAcknowledgementTimeoutMinutes(), ChronoUnit.MINUTES) : null;

        EscalationInstanceDto advanced = instance.toBuilder()
                .currentLevelNumber(nextLevel.getLevelNumber())
                .status(newState)
                .currentTargetType(targetType)
                .currentTargetId(targetId)
                .currentAssigneeId(targetType == EscalationTargetType.SPECIFIC_USER ? targetId : null)
                .currentAssigneeName(targetType == EscalationTargetType.SPECIFIC_USER ? targetId : nextLevel.getTargetName())
                .currentQueueId(targetType == EscalationTargetType.QUEUE ? targetId : null)
                .acknowledgementDeadline(ackDeadline)
                .acknowledgedBy(null)
                .acknowledgedAt(null)
                .updatedAt(now)
                .version(instance.getVersion() + 1)
                .build();

        instanceMap.put(escalationId, advanced);
        recordHistory(escalationId, instance.getTicketReference(), nextLevel.getLevelNumber(), fromStatus, newState,
                EscalationActionType.ADVANCED, actor, actorRole, reason != null ? reason : "Advanced to level " + nextLevel.getLevelNumber(), "Routed to " + targetType + ":" + targetId);

        log.info("Escalation {} advanced from level {} to {} by {}", escalationId, instance.getCurrentLevelNumber(), nextLevel.getLevelNumber(), actor);
        return advanced;
    }

    @Override
    public synchronized EscalationInstanceDto retryEscalation(String escalationId, String actor, String actorRole) {
        if (escalationId == null) throw new IllegalArgumentException("Escalation ID is required");
        EscalationInstanceDto instance = instanceMap.get(escalationId);
        if (instance == null) throw new NoSuchElementException("Escalation instance not found: " + escalationId);

        Instant now = Instant.now();
        EscalationState fromStatus = instance.getStatus();

        try {
            executeOwnershipTransfer(instance.getTicketReference(), instance.getCurrentTargetType(), instance.getCurrentTargetId(),
                    instance.getPreviousAssigneeId(), "Retry escalation execution", actor);

            EscalationInstanceDto retried = instance.toBuilder()
                    .status(EscalationState.ASSIGNED)
                    .retryCount(instance.getRetryCount() + 1)
                    .lastErrorMessage(null)
                    .updatedAt(now)
                    .version(instance.getVersion() + 1)
                    .build();

            instanceMap.put(escalationId, retried);
            recordHistory(escalationId, instance.getTicketReference(), instance.getCurrentLevelNumber(), fromStatus, EscalationState.ASSIGNED,
                    EscalationActionType.RETRIED, actor, actorRole, "Retried escalation execution", "Retry successful");
            return retried;
        } catch (Exception e) {
            EscalationInstanceDto failed = instance.toBuilder()
                    .status(EscalationState.FAILED)
                    .retryCount(instance.getRetryCount() + 1)
                    .lastErrorMessage(e.getMessage())
                    .updatedAt(now)
                    .version(instance.getVersion() + 1)
                    .build();
            instanceMap.put(escalationId, failed);
            recordHistory(escalationId, instance.getTicketReference(), instance.getCurrentLevelNumber(), fromStatus, EscalationState.FAILED,
                    EscalationActionType.FAILED, actor, actorRole, e.getMessage(), "Retry failed");
            return failed;
        }
    }

    @Override
    public synchronized EscalationInstanceDto cancelEscalation(String escalationId, String actor, String reason) {
        if (escalationId == null) throw new IllegalArgumentException("Escalation ID is required");
        EscalationInstanceDto instance = instanceMap.get(escalationId);
        if (instance == null) throw new NoSuchElementException("Escalation instance not found: " + escalationId);

        if (instance.getStatus() == EscalationState.COMPLETED || instance.getStatus() == EscalationState.CANCELLED) {
            throw new IllegalStateException("Escalation " + escalationId + " is already in terminal state " + instance.getStatus());
        }

        Instant now = Instant.now();
        EscalationState fromStatus = instance.getStatus();
        EscalationInstanceDto cancelled = instance.toBuilder()
                .status(EscalationState.CANCELLED)
                .cancelledAt(now)
                .updatedAt(now)
                .version(instance.getVersion() + 1)
                .build();

        instanceMap.put(escalationId, cancelled);
        recordHistory(escalationId, instance.getTicketReference(), instance.getCurrentLevelNumber(), fromStatus, EscalationState.CANCELLED,
                EscalationActionType.CANCELLED, actor, "LEAD", reason != null ? reason : "Escalation manually cancelled", "Cancelled by " + actor);

        log.info("Escalation {} cancelled by {}", escalationId, actor);
        return cancelled;
    }

    @Override
    public Optional<EscalationInstanceDto> getEscalationById(String escalationId) {
        if (escalationId == null) return Optional.empty();
        return Optional.ofNullable(instanceMap.get(escalationId));
    }

    @Override
    public List<EscalationInstanceDto> getEscalationsForTicket(String ticketReference) {
        if (ticketReference == null) return Collections.emptyList();
        return instanceMap.values().stream()
                .filter(i -> ticketReference.equalsIgnoreCase(i.getTicketReference()))
                .sorted(Comparator.comparing(EscalationInstanceDto::getCreatedAt).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public List<EscalationInstanceDto> listEscalations(EscalationState status, String ticketReference, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(100, size));

        return instanceMap.values().stream()
                .filter(i -> status == null || i.getStatus() == status)
                .filter(i -> ticketReference == null || ticketReference.equalsIgnoreCase(i.getTicketReference()))
                .sorted(Comparator.comparing(EscalationInstanceDto::getCreatedAt).reversed())
                .skip((long) safePage * safeSize)
                .limit(safeSize)
                .collect(Collectors.toList());
    }

    @Override
    public List<EscalationHistoryDto> getEscalationHistory(String escalationId) {
        if (escalationId == null) return Collections.emptyList();
        return historyMap.getOrDefault(escalationId, Collections.emptyList());
    }

    private void executeOwnershipTransfer(String ticketRef, EscalationTargetType targetType, String targetId,
                                          String prevAssigneeId, String reason, String actor) {
        try {
            Long actorId = 1L;
            String actorEmail = actor != null ? actor : "system@hyrrapp.com";

            Long targetAgentId = targetType == EscalationTargetType.SPECIFIC_USER ? parseLongSafe(targetId) : null;
            if (targetAgentId == null) {
                targetAgentId = 1L; // Fallback duty agent for queue/role targets
            }
            String targetQueueId = targetType == EscalationTargetType.QUEUE ? targetId : null;
            String transferReason = reason != null ? reason : "Escalation routing to " + targetType + ":" + targetId;

            TransferTicketRequest transferReq = new TransferTicketRequest(
                    targetAgentId,
                    targetQueueId,
                    transferReason,
                    "Automated handoff via escalation engine",
                    null
            );

            supportAssignmentService.transferTicket(ticketRef, transferReq, actorId, actorEmail);
            log.info("Transferred ticket {} ownership to {}:{} due to escalation", ticketRef, targetType, targetId);
        } catch (Exception e) {
            log.warn("Ownership transfer failed for ticket {} to {}:{}", ticketRef, targetType, targetId, e);
            throw new IllegalStateException(
                    "Could not transfer ticket " + ticketRef + " during escalation to " + targetType + ":" + targetId,
                    e);
        }
    }

    private Long parseLongSafe(String str) {
        if (str == null) return null;
        try {
            return Long.parseLong(str);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void recordHistory(String escId, String ticketRef, int level, EscalationState from, EscalationState to,
                               EscalationActionType action, String actor, String role, String reason, String details) {
        EscalationHistoryDto hist = EscalationHistoryDto.builder()
                .id("EHIST-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .escalationId(escId)
                .ticketReference(ticketRef)
                .levelNumber(level)
                .fromStatus(from)
                .toStatus(to)
                .actionType(action)
                .actorId(actor != null ? actor : "SYSTEM")
                .actorRole(role != null ? role : "SYSTEM")
                .reason(reason)
                .details(details)
                .recordedAt(Instant.now())
                .build();

        historyMap.computeIfAbsent(escId, k -> Collections.synchronizedList(new ArrayList<>())).add(hist);
    }
}
