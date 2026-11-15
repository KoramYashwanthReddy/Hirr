package com.hyrrapp.modules.support.sla.deadline.service.impl;

import com.hyrrapp.modules.support.businesshours.service.BusinessTimeCalculationService;
import com.hyrrapp.modules.support.sla.deadline.dto.*;
import com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService;
import com.hyrrapp.modules.support.sla.deadline.service.SlaDeadlineCalculationService;
import com.hyrrapp.modules.support.sla.dto.SlaClockState;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import com.hyrrapp.modules.support.sla.dto.TicketSlaClockDto;
import com.hyrrapp.modules.support.sla.service.TicketSlaClockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SlaBreachDetectionServiceImpl implements SlaBreachDetectionService {

    private final SlaDeadlineCalculationService deadlineCalculationService;
    private final TicketSlaClockService ticketSlaClockService;
    private final BusinessTimeCalculationService businessTimeCalculationService;

    private final Map<String, SlaBreachRecordDto> breachMap = new ConcurrentHashMap<>();

    @Override
    public synchronized List<SlaBreachRecordDto> evaluateTicketBreaches(String ticketReference, Instant asOfTime) {
        if (ticketReference == null || ticketReference.isBlank()) {
            return Collections.emptyList();
        }

        Instant evalTime = asOfTime != null ? asOfTime : Instant.now();
        List<TicketSlaDeadlineDto> deadlines = deadlineCalculationService.getTicketDeadlines(ticketReference);

        for (TicketSlaDeadlineDto deadline : deadlines) {
            evaluateSingleDeadline(deadline, evalTime);
        }

        return breachMap.values().stream()
                .filter(b -> ticketReference.equalsIgnoreCase(b.getTicketReference()))
                .sorted(Comparator.comparing(SlaBreachRecordDto::getCommitmentType))
                .collect(Collectors.toList());
    }

    private void evaluateSingleDeadline(TicketSlaDeadlineDto deadline, Instant evalTime) {
        if (deadline.getStatus() == DeadlineStatus.CANCELLED) {
            return;
        }

        String breachKey = deadline.getTicketReference() + ":" + deadline.getCommitmentType();
        SlaBreachRecordDto existingBreach = breachMap.get(breachKey);

        // Case 1: Completed late
        if (deadline.getActualCompletionAt() != null) {
            if (deadline.getActualCompletionAt().isAfter(deadline.getCalculatedDeadline())) {
                long overdueMinutes = calculateOverdueMinutes(deadline, deadline.getCalculatedDeadline(), deadline.getActualCompletionAt());
                deadline.setStatus(DeadlineStatus.BREACHED);
                deadline.setBreachedAt(deadline.getCalculatedDeadline());
                deadline.setOverdueMinutes(overdueMinutes);
                deadlineCalculationService.updateDeadlineStatus(deadline.getId(), DeadlineStatus.BREACHED,
                        deadline.getActualCompletionAt(), deadline.getCalculatedDeadline(), overdueMinutes);

                if (existingBreach == null) {
                    BreachReason reason = deadline.getCommitmentType() == SlaCommitmentType.FIRST_RESPONSE
                            ? BreachReason.LATE_FIRST_RESPONSE : BreachReason.LATE_RESOLUTION;
                    SlaBreachRecordDto breach = createBreachRecord(deadline, deadline.getCalculatedDeadline(),
                            deadline.getActualCompletionAt(), overdueMinutes, reason, BreachStatus.RESOLVED_LATE, "COMPLETION_EVALUATOR");
                    breachMap.put(breachKey, breach);
                    log.warn("Confirmed late completion SLA breach: {} for ticket {}", reason, deadline.getTicketReference());
                }
            } else {
                deadline.setStatus(DeadlineStatus.MET);
                deadlineCalculationService.updateDeadlineStatus(deadline.getId(), DeadlineStatus.MET,
                        deadline.getActualCompletionAt(), null, 0L);
            }
            return;
        }

        // Case 2: Open and Paused
        Optional<TicketSlaClockDto> clockOpt = ticketSlaClockService.getClockById(deadline.getClockId());
        if (clockOpt.isPresent() && clockOpt.get().getClockState() == SlaClockState.PAUSED) {
            deadline.setStatus(DeadlineStatus.PAUSED);
            deadlineCalculationService.updateDeadlineStatus(deadline.getId(), DeadlineStatus.PAUSED,
                    null, null, null);
            return;
        }

        // Case 3: Open and Running
        long accumulatedBiz = deadline.getBusinessMinutesAccumulated();
        if (clockOpt.isPresent()) {
            accumulatedBiz = clockOpt.get().getAccumulatedBusinessMinutes();
        }

        boolean targetExceeded = accumulatedBiz >= deadline.getTargetMinutes();
        boolean deadlinePassed = evalTime.isAfter(deadline.getCalculatedDeadline());

        if (targetExceeded || deadlinePassed) {
            long overdueMinutes = Math.max(1L, Duration.between(deadline.getCalculatedDeadline(), evalTime).toMinutes());
            deadline.setStatus(DeadlineStatus.BREACHED);
            deadline.setBreachedAt(deadline.getCalculatedDeadline());
            deadline.setOverdueMinutes(overdueMinutes);
            deadlineCalculationService.updateDeadlineStatus(deadline.getId(), DeadlineStatus.BREACHED,
                    null, deadline.getCalculatedDeadline(), overdueMinutes);

            if (existingBreach == null) {
                BreachReason reason = deadline.getCommitmentType() == SlaCommitmentType.FIRST_RESPONSE
                        ? BreachReason.FIRST_RESPONSE_TARGET_EXCEEDED : BreachReason.RESOLUTION_DEADLINE_EXCEEDED;
                SlaBreachRecordDto breach = createBreachRecord(deadline, deadline.getCalculatedDeadline(),
                        null, overdueMinutes, reason, BreachStatus.CONFIRMED, "BREACH_DETECTION_ENGINE");
                breachMap.put(breachKey, breach);
                log.warn("Confirmed active SLA breach: {} for ticket {}", reason, deadline.getTicketReference());
            }
        } else {
            deadline.setStatus(DeadlineStatus.RUNNING);
            deadlineCalculationService.updateDeadlineStatus(deadline.getId(), DeadlineStatus.RUNNING,
                    null, null, 0L);
        }
    }

    private SlaBreachRecordDto createBreachRecord(TicketSlaDeadlineDto dl, Instant deadlineTime, Instant completionTime,
                                                 long overdueMins, BreachReason reason, BreachStatus status, String evaluator) {
        return SlaBreachRecordDto.builder()
                .id("BRCH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .ticketReference(dl.getTicketReference())
                .commitmentType(dl.getCommitmentType())
                .deadlineId(dl.getId())
                .deadline(deadlineTime)
                .breachConfirmedAt(Instant.now())
                .actualCompletionAt(completionTime)
                .policyId(dl.getPolicyId())
                .policyVersion(dl.getPolicyVersion())
                .scheduleId(dl.getScheduleId())
                .targetMinutes(dl.getTargetMinutes())
                .businessMinutesAccumulatedAtBreach(dl.getBusinessMinutesAccumulated())
                .overdueMinutes(overdueMins)
                .breachReason(reason)
                .status(status)
                .evaluatedBy(evaluator)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    private long calculateOverdueMinutes(TicketSlaDeadlineDto dl, Instant deadline, Instant completion) {
        if (dl.isBusinessHoursOnly() && dl.getScheduleId() != null) {
            return businessTimeCalculationService.calculateBusinessMinutesBetween(deadline, completion, dl.getScheduleId());
        } else {
            return Duration.between(deadline, completion).toMinutes();
        }
    }

    @Override
    public synchronized BreachEvaluationSummaryDto evaluateAllActiveDeadlines(Instant asOfTime) {
        Instant now = asOfTime != null ? asOfTime : Instant.now();
        List<TicketSlaDeadlineDto> allDeadlines = deadlineCalculationService.listDeadlines(null, null, null, 0, 1000);

        int evaluated = 0;
        int breaches = 0;
        int onTrack = 0;
        int overdue = 0;

        for (TicketSlaDeadlineDto dl : allDeadlines) {
            evaluated++;
            evaluateSingleDeadline(dl, now);

            if (dl.getStatus() == DeadlineStatus.BREACHED) {
                breaches++;
            } else if (dl.getStatus() == DeadlineStatus.OVERDUE) {
                overdue++;
            } else if (dl.getStatus() == DeadlineStatus.RUNNING || dl.getStatus() == DeadlineStatus.MET) {
                onTrack++;
            }
        }

        log.info("Batch SLA breach evaluation completed: {} evaluated, {} confirmed breaches, {} on-track",
                evaluated, breaches, onTrack);

        return BreachEvaluationSummaryDto.builder()
                .evaluatedCount(evaluated)
                .breachesConfirmedCount(breaches)
                .onTrackCount(onTrack)
                .overdueCount(overdue)
                .evaluatedAt(now)
                .build();
    }

    @Override
    public List<SlaBreachRecordDto> listBreaches(SlaCommitmentType commitmentType, BreachStatus status, String ticketReference,
                                                Instant fromTime, Instant toTime, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(100, size));

        return breachMap.values().stream()
                .filter(b -> commitmentType == null || b.getCommitmentType() == commitmentType)
                .filter(b -> status == null || b.getStatus() == status)
                .filter(b -> ticketReference == null || b.getTicketReference().equalsIgnoreCase(ticketReference))
                .filter(b -> fromTime == null || !b.getBreachConfirmedAt().isBefore(fromTime))
                .filter(b -> toTime == null || !b.getBreachConfirmedAt().isAfter(toTime))
                .sorted(Comparator.comparing(SlaBreachRecordDto::getBreachConfirmedAt).reversed())
                .skip((long) safePage * safeSize)
                .limit(safeSize)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<SlaBreachRecordDto> getBreachById(String breachId) {
        if (breachId == null) return Optional.empty();
        return breachMap.values().stream().filter(b -> b.getId().equals(breachId)).findFirst();
    }

    @Override
    public synchronized void onQualifyingFirstResponseRecorded(String ticketReference, Instant responseTime, String senderRole, String actor) {
        if (ticketReference == null || responseTime == null) return;

        // Invariant: Internal notes do NOT qualify as customer response!
        if (senderRole != null && (senderRole.equalsIgnoreCase("INTERNAL_NOTE") || senderRole.equalsIgnoreCase("CUSTOMER"))) {
            log.info("Ignoring non-qualifying message for first-response SLA: {}", senderRole);
            return;
        }

        Optional<TicketSlaDeadlineDto> frOpt = deadlineCalculationService.getTicketDeadline(ticketReference, SlaCommitmentType.FIRST_RESPONSE);
        if (frOpt.isEmpty()) {
            deadlineCalculationService.calculateDeadlinesForTicket(ticketReference, responseTime, actor);
            frOpt = deadlineCalculationService.getTicketDeadline(ticketReference, SlaCommitmentType.FIRST_RESPONSE);
        }

        if (frOpt.isPresent()) {
            TicketSlaDeadlineDto deadline = frOpt.get();
            // Idempotent: don't overwrite if already completed
            if (deadline.getActualCompletionAt() == null) {
                deadline.setActualCompletionAt(responseTime);
                evaluateSingleDeadline(deadline, responseTime);
                log.info("Recorded qualifying first response for ticket {} at {}, SLA status: {}",
                        ticketReference, responseTime, deadline.getStatus());
            }
        }

        // Complete clock
        ticketSlaClockService.handleTicketLifecycleEvent(ticketReference, "AGENT_FIRST_RESPONSE", responseTime, actor, "Qualifying first response recorded");
    }

    @Override
    public synchronized void onTicketResolved(String ticketReference, Instant resolvedTime, String actor) {
        if (ticketReference == null || resolvedTime == null) return;

        Optional<TicketSlaDeadlineDto> resOpt = deadlineCalculationService.getTicketDeadline(ticketReference, SlaCommitmentType.RESOLUTION);
        if (resOpt.isEmpty()) {
            deadlineCalculationService.calculateDeadlinesForTicket(ticketReference, resolvedTime, actor);
            resOpt = deadlineCalculationService.getTicketDeadline(ticketReference, SlaCommitmentType.RESOLUTION);
        }

        if (resOpt.isPresent()) {
            TicketSlaDeadlineDto deadline = resOpt.get();
            // Idempotent: don't overwrite if already completed
            if (deadline.getActualCompletionAt() == null) {
                deadline.setActualCompletionAt(resolvedTime);
                evaluateSingleDeadline(deadline, resolvedTime);
                log.info("Recorded resolution for ticket {} at {}, SLA status: {}",
                        ticketReference, resolvedTime, deadline.getStatus());
            }
        }

        // Complete clock
        ticketSlaClockService.handleTicketLifecycleEvent(ticketReference, "TICKET_RESOLVED", resolvedTime, actor, "Ticket resolved");
    }

    @Override
    public synchronized void onTicketReopened(String ticketReference, Instant reopenedTime, String actor) {
        if (ticketReference == null) return;

        // Invariant: Historical breach evidence is permanently preserved even after ticket reopening
        log.info("Ticket {} reopened by {}; preserving historical SLA records and recalculating deadlines", ticketReference, actor);
        deadlineCalculationService.recalculateDeadlinesForTicket(ticketReference, "Ticket reopened", "TICKET_REOPENED", actor);
        ticketSlaClockService.handleTicketLifecycleEvent(ticketReference, "TICKET_REOPENED", reopenedTime, actor, "Ticket reopened");
    }

    @Override
    public synchronized void onTicketCancelled(String ticketReference, Instant cancelledTime, String actor) {
        if (ticketReference == null) return;

        List<TicketSlaDeadlineDto> deadlines = deadlineCalculationService.getTicketDeadlines(ticketReference);
        for (TicketSlaDeadlineDto dl : deadlines) {
            if (dl.getStatus() != DeadlineStatus.MET && dl.getStatus() != DeadlineStatus.BREACHED) {
                dl.setStatus(DeadlineStatus.CANCELLED);
            }
        }

        log.info("Ticket {} cancelled by {}; cancelled pending SLA deadlines", ticketReference, actor);
        ticketSlaClockService.handleTicketLifecycleEvent(ticketReference, "TICKET_CANCELLED", cancelledTime, actor, "Ticket cancelled");
    }
}
