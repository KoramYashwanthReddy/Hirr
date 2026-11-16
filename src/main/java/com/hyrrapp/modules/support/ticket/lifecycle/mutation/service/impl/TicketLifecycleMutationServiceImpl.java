package com.hyrrapp.modules.support.ticket.lifecycle.mutation.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketResolutionRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionRequest;
import com.hyrrapp.modules.support.ticket.lifecycle.mutation.dto.*;
import com.hyrrapp.modules.support.ticket.lifecycle.mutation.service.TicketLifecycleMutationService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketLifecycleMutationServiceImpl implements TicketLifecycleMutationService {

    private final SupportTicketService supportTicketService;
    private final TicketHistoryService ticketHistoryService;

    private final Map<String, List<TicketFollowUpRecordDto>> followUpsByRef = new ConcurrentHashMap<>();
    private final Map<String, List<ResolutionConfirmationRecordDto>> confirmationsByRef = new ConcurrentHashMap<>();

    // Idempotency cache: Key -> Result object
    private final Map<String, Object> idempotencyCache = new ConcurrentHashMap<>();

    private final AtomicLong followUpIdSeq = new AtomicLong(100);
    private final AtomicLong confirmationIdSeq = new AtomicLong(100);

    @Override
    public CustomerLifecycleOptionsDto getLifecycleOptions(String publicReference, Long callerUserId, boolean isSupportAgent) {
        TicketDto ticket = supportTicketService.getTicketByReference(publicReference, callerUserId, null, isSupportAgent, null);

        String status = ticket.getStatus() != null ? ticket.getStatus().toUpperCase() : "OPEN";
        boolean canReopen = "RESOLVED".equalsIgnoreCase(status);
        boolean canCancel = "OPEN".equalsIgnoreCase(status)
                || "WAITING_FOR_CUSTOMER".equalsIgnoreCase(status)
                || "WAITING_FOR_SUPPORT".equalsIgnoreCase(status);
        boolean canFollowUp = "OPEN".equalsIgnoreCase(status)
                || "IN_PROGRESS".equalsIgnoreCase(status)
                || "WAITING_FOR_CUSTOMER".equalsIgnoreCase(status)
                || "WAITING_FOR_SUPPORT".equalsIgnoreCase(status);
        boolean canConfirmResolution = "RESOLVED".equalsIgnoreCase(status);

        List<String> actions = new ArrayList<>();
        if (canReopen) actions.add("REOPEN");
        if (canCancel) actions.add("CANCEL");
        if (canFollowUp) actions.add("FOLLOW_UP");
        if (canConfirmResolution) actions.add("CONFIRM_RESOLUTION");

        return CustomerLifecycleOptionsDto.builder()
                .publicReference(ticket.getPublicReference())
                .currentStatus(ticket.getStatus())
                .currentVersion(ticket.getVersion())
                .canReopen(canReopen)
                .canCancel(canCancel)
                .canFollowUp(canFollowUp)
                .canConfirmResolution(canConfirmResolution)
                .latestResolutionSummary(ticket.getResolutionSummary())
                .availableActions(actions)
                .build();
    }

    @Override
    public TicketDto reopenTicket(String publicReference, TicketReopenRequest request, Long callerUserId, String callerEmail, String callerName, boolean isSupportAgent, String clientIp) {
        if (request == null || request.getReason() == null || request.getReason().trim().length() < 5) {
            throw new BadRequestException("Reopening reason must be at least 5 characters.");
        }

        // Idempotency check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            String ikey = "REOPEN:" + publicReference + ":" + request.getIdempotencyKey().trim();
            if (idempotencyCache.containsKey(ikey)) {
                return (TicketDto) idempotencyCache.get(ikey);
            }
        }

        TicketDto ticket = supportTicketService.getTicketByReference(publicReference, callerUserId, callerEmail, isSupportAgent, clientIp);
        verifyOwnershipOrScope(ticket, callerUserId, isSupportAgent);

        if (!"RESOLVED".equalsIgnoreCase(ticket.getStatus())) {
            throw new BadRequestException("Only tickets in RESOLVED status can be reopened. Current status: " + ticket.getStatus());
        }

        // Execute state transition through canonical state machine
        TicketTransitionRequest transitionReq = TicketTransitionRequest.builder()
                .targetStatus("IN_PROGRESS")
                .expectedCurrentStatus("RESOLVED")
                .expectedVersion(request.getExpectedVersion())
                .reason(request.getReason().trim())
                .build();

        supportTicketService.transitionTicketStatus(publicReference, transitionReq, callerUserId, callerEmail, isSupportAgent, clientIp);

        // Record TICKET_REOPENED event in Activity History
        if (ticketHistoryService != null) {
            ticketHistoryService.recordFieldChange(
                    ticket.getId(),
                    ticket.getPublicReference(),
                    "TICKET_REOPENED",
                    "Ticket reopened by customer: " + request.getReason().trim(),
                    "status",
                    "RESOLVED",
                    "IN_PROGRESS",
                    request.getReason().trim(),
                    "CUSTOMER_VISIBLE",
                    callerUserId,
                    callerEmail,
                    callerName,
                    isSupportAgent ? "SUPPORT_AGENT" : "CUSTOMER"
            );
        }

        TicketDto updated = supportTicketService.getTicketByReference(publicReference, callerUserId, callerEmail, isSupportAgent, clientIp);
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            idempotencyCache.put("REOPEN:" + publicReference + ":" + request.getIdempotencyKey().trim(), updated);
        }
        return updated;
    }

    @Override
    public TicketDto cancelTicket(String publicReference, TicketCancelRequest request, Long callerUserId, String callerEmail, String callerName, boolean isSupportAgent, String clientIp) {
        if (request == null || request.getReason() == null || request.getReason().trim().length() < 5) {
            throw new BadRequestException("Cancellation reason must be at least 5 characters.");
        }

        // Idempotency check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            String ikey = "CANCEL:" + publicReference + ":" + request.getIdempotencyKey().trim();
            if (idempotencyCache.containsKey(ikey)) {
                return (TicketDto) idempotencyCache.get(ikey);
            }
        }

        TicketDto ticket = supportTicketService.getTicketByReference(publicReference, callerUserId, callerEmail, isSupportAgent, clientIp);
        verifyOwnershipOrScope(ticket, callerUserId, isSupportAgent);

        String currentStatus = ticket.getStatus();
        if ("RESOLVED".equalsIgnoreCase(currentStatus) || "CLOSED".equalsIgnoreCase(currentStatus) || "CANCELLED".equalsIgnoreCase(currentStatus)) {
            throw new BadRequestException("Ticket cannot be cancelled because it is in a terminal or resolved state: " + currentStatus);
        }

        // Execute state transition through canonical state machine to CANCELLED
        TicketTransitionRequest transitionReq = TicketTransitionRequest.builder()
                .targetStatus("CANCELLED")
                .expectedCurrentStatus(currentStatus)
                .expectedVersion(request.getExpectedVersion())
                .reason(request.getReason().trim())
                .build();

        supportTicketService.transitionTicketStatus(publicReference, transitionReq, callerUserId, callerEmail, isSupportAgent, clientIp);

        if (ticketHistoryService != null) {
            ticketHistoryService.recordFieldChange(
                    ticket.getId(),
                    ticket.getPublicReference(),
                    "TICKET_CANCELLED",
                    "Ticket cancelled by customer: " + request.getReason().trim(),
                    "status",
                    currentStatus,
                    "CANCELLED",
                    request.getReason().trim(),
                    "CUSTOMER_VISIBLE",
                    callerUserId,
                    callerEmail,
                    callerName,
                    isSupportAgent ? "SUPPORT_AGENT" : "CUSTOMER"
            );
        }

        TicketDto updated = supportTicketService.getTicketByReference(publicReference, callerUserId, callerEmail, isSupportAgent, clientIp);
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            idempotencyCache.put("CANCEL:" + publicReference + ":" + request.getIdempotencyKey().trim(), updated);
        }
        return updated;
    }

    @Override
    public TicketFollowUpRecordDto submitFollowUp(String publicReference, TicketFollowUpRequest request, Long callerUserId, String callerEmail, String callerName, boolean isSupportAgent, String clientIp) {
        if (request == null || request.getMessage() == null || request.getMessage().trim().length() < 5) {
            throw new BadRequestException("Follow-up message must be at least 5 characters.");
        }

        // Idempotency check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            String ikey = "FOLLOWUP:" + publicReference + ":" + request.getIdempotencyKey().trim();
            if (idempotencyCache.containsKey(ikey)) {
                return (TicketFollowUpRecordDto) idempotencyCache.get(ikey);
            }
        }

        TicketDto ticket = supportTicketService.getTicketByReference(publicReference, callerUserId, callerEmail, isSupportAgent, clientIp);
        verifyOwnershipOrScope(ticket, callerUserId, isSupportAgent);

        String currentStatus = ticket.getStatus();
        if ("CLOSED".equalsIgnoreCase(currentStatus) || "CANCELLED".equalsIgnoreCase(currentStatus)) {
            throw new BadRequestException("Follow-up cannot be submitted on terminal tickets. Current status: " + currentStatus);
        }

        TicketFollowUpRecordDto record = TicketFollowUpRecordDto.builder()
                .followUpId("FLP-" + followUpIdSeq.incrementAndGet())
                .ticketId(ticket.getId())
                .publicReference(ticket.getPublicReference())
                .requesterUserId(callerUserId)
                .requesterEmail(callerEmail)
                .requesterName(callerName != null ? callerName : "Customer")
                .message(request.getMessage().trim())
                .createdAt(Instant.now())
                .build();

        followUpsByRef.computeIfAbsent(publicReference.toUpperCase(), k -> Collections.synchronizedList(new ArrayList<>())).add(record);

        // If ticket was waiting for customer, submission auto-transitions it back to IN_PROGRESS
        if ("WAITING_FOR_CUSTOMER".equalsIgnoreCase(currentStatus)) {
            TicketTransitionRequest transitionReq = TicketTransitionRequest.builder()
                    .targetStatus("IN_PROGRESS")
                    .expectedCurrentStatus("WAITING_FOR_CUSTOMER")
                    .reason("Customer submitted follow-up: " + request.getMessage().trim())
                    .build();
            supportTicketService.transitionTicketStatus(publicReference, transitionReq, callerUserId, callerEmail, isSupportAgent, clientIp);
        }

        // Record FOLLOW_UP_SUBMITTED in Activity History
        if (ticketHistoryService != null) {
            ticketHistoryService.recordFieldChange(
                    ticket.getId(),
                    ticket.getPublicReference(),
                    "FOLLOW_UP_SUBMITTED",
                    "Customer follow-up: " + request.getMessage().trim(),
                    "followUp",
                    null,
                    record.getFollowUpId(),
                    request.getMessage().trim(),
                    "CUSTOMER_VISIBLE",
                    callerUserId,
                    callerEmail,
                    callerName,
                    isSupportAgent ? "SUPPORT_AGENT" : "CUSTOMER"
            );
        }

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            idempotencyCache.put("FOLLOWUP:" + publicReference + ":" + request.getIdempotencyKey().trim(), record);
        }
        return record;
    }

    @Override
    public ResolutionConfirmationRecordDto confirmResolution(String publicReference, ResolutionConfirmationRequest request, Long callerUserId, String callerEmail, String callerName, boolean isSupportAgent, String clientIp) {
        if (request == null || request.getOutcome() == null) {
            throw new BadRequestException("Confirmation outcome is required.");
        }
        String outcome = request.getOutcome().trim().toUpperCase();
        if (!"CONFIRMED_RESOLVED".equals(outcome) && !"NOT_RESOLVED".equals(outcome)) {
            throw new BadRequestException("Outcome must be either CONFIRMED_RESOLVED or NOT_RESOLVED.");
        }

        if ("NOT_RESOLVED".equals(outcome) && (request.getExplanation() == null || request.getExplanation().trim().length() < 5)) {
            throw new BadRequestException("Explanation is required (min 5 characters) when indicating issue is NOT_RESOLVED.");
        }

        // Idempotency check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            String ikey = "CONFIRM:" + publicReference + ":" + request.getIdempotencyKey().trim();
            if (idempotencyCache.containsKey(ikey)) {
                return (ResolutionConfirmationRecordDto) idempotencyCache.get(ikey);
            }
        }

        TicketDto ticket = supportTicketService.getTicketByReference(publicReference, callerUserId, callerEmail, isSupportAgent, clientIp);
        verifyOwnershipOrScope(ticket, callerUserId, isSupportAgent);

        if (!"RESOLVED".equalsIgnoreCase(ticket.getStatus())) {
            throw new BadRequestException("Resolution confirmation can only be performed when ticket is in RESOLVED status. Current status: " + ticket.getStatus());
        }

        Optional<TicketResolutionRecordDto> latestRes = ticketHistoryService != null
                ? ticketHistoryService.getLatestResolution(publicReference, callerUserId, callerEmail, isSupportAgent)
                : Optional.empty();

        String resId = latestRes.map(TicketResolutionRecordDto::getResolutionId).orElse("RES-PREVIOUS");

        ResolutionConfirmationRecordDto record = ResolutionConfirmationRecordDto.builder()
                .confirmationId("CNF-" + confirmationIdSeq.incrementAndGet())
                .ticketId(ticket.getId())
                .publicReference(ticket.getPublicReference())
                .resolutionId(resId)
                .outcome(outcome)
                .explanation(request.getExplanation() != null ? request.getExplanation().trim() : null)
                .actorUserId(callerUserId)
                .actorEmail(callerEmail)
                .actorName(callerName != null ? callerName : "Customer")
                .createdAt(Instant.now())
                .build();

        confirmationsByRef.computeIfAbsent(publicReference.toUpperCase(), k -> Collections.synchronizedList(new ArrayList<>())).add(record);

        if ("CONFIRMED_RESOLVED".equals(outcome)) {
            // Transition RESOLVED -> CLOSED via canonical state machine
            TicketTransitionRequest transitionReq = TicketTransitionRequest.builder()
                    .targetStatus("CLOSED")
                    .expectedCurrentStatus("RESOLVED")
                    .reason("Customer confirmed resolution: " + (request.getExplanation() != null ? request.getExplanation() : "Issue solved"))
                    .build();
            supportTicketService.transitionTicketStatus(publicReference, transitionReq, callerUserId, callerEmail, isSupportAgent, clientIp);

            if (ticketHistoryService != null) {
                ticketHistoryService.recordFieldChange(
                        ticket.getId(),
                        ticket.getPublicReference(),
                        "RESOLUTION_CONFIRMED",
                        "Customer confirmed resolution. Ticket closed.",
                        "resolutionConfirmation",
                        "RESOLVED",
                        "CONFIRMED_RESOLVED",
                        request.getExplanation(),
                        "CUSTOMER_VISIBLE",
                        callerUserId,
                        callerEmail,
                        callerName,
                        "CUSTOMER"
                );
            }
        } else {
            // NOT_RESOLVED: Transition RESOLVED -> IN_PROGRESS via canonical state machine
            TicketTransitionRequest transitionReq = TicketTransitionRequest.builder()
                    .targetStatus("IN_PROGRESS")
                    .expectedCurrentStatus("RESOLVED")
                    .reason("Customer indicated issue persists: " + request.getExplanation().trim())
                    .build();
            supportTicketService.transitionTicketStatus(publicReference, transitionReq, callerUserId, callerEmail, isSupportAgent, clientIp);

            if (ticketHistoryService != null) {
                ticketHistoryService.recordFieldChange(
                        ticket.getId(),
                        ticket.getPublicReference(),
                        "RESOLUTION_REJECTED",
                        "Customer rejected resolution: " + request.getExplanation().trim(),
                        "resolutionConfirmation",
                        "RESOLVED",
                        "NOT_RESOLVED",
                        request.getExplanation().trim(),
                        "CUSTOMER_VISIBLE",
                        callerUserId,
                        callerEmail,
                        callerName,
                        "CUSTOMER"
                );
            }
        }

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            idempotencyCache.put("CONFIRM:" + publicReference + ":" + request.getIdempotencyKey().trim(), record);
        }
        return record;
    }

    @Override
    public List<TicketFollowUpRecordDto> getFollowUps(String publicReference, Long callerUserId, boolean isSupportAgent) {
        TicketDto ticket = supportTicketService.getTicketByReference(publicReference, callerUserId, null, isSupportAgent, null);
        verifyOwnershipOrScope(ticket, callerUserId, isSupportAgent);

        List<TicketFollowUpRecordDto> list = followUpsByRef.get(publicReference.toUpperCase());
        return list != null ? new ArrayList<>(list) : Collections.emptyList();
    }

    @Override
    public List<ResolutionConfirmationRecordDto> getResolutionConfirmations(String publicReference, Long callerUserId, boolean isSupportAgent) {
        TicketDto ticket = supportTicketService.getTicketByReference(publicReference, callerUserId, null, isSupportAgent, null);
        verifyOwnershipOrScope(ticket, callerUserId, isSupportAgent);

        List<ResolutionConfirmationRecordDto> list = confirmationsByRef.get(publicReference.toUpperCase());
        return list != null ? new ArrayList<>(list) : Collections.emptyList();
    }

    private void verifyOwnershipOrScope(TicketDto ticket, Long callerUserId, boolean isSupportAgent) {
        if (isSupportAgent) return;
        if (callerUserId == null || !callerUserId.equals(ticket.getRequesterUserId())) {
            throw new AccessDeniedException("Access denied: You are not authorized to perform actions on this ticket.");
        }
    }
}

