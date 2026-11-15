package com.hyrrapp.modules.support.sla.service.impl;

import com.hyrrapp.modules.support.businesshours.dto.BusinessScheduleDto;
import com.hyrrapp.modules.support.businesshours.service.BusinessScheduleService;
import com.hyrrapp.modules.support.businesshours.service.BusinessTimeCalculationService;
import com.hyrrapp.modules.support.sla.dto.*;
import com.hyrrapp.modules.support.sla.service.SlaPolicyService;
import com.hyrrapp.modules.support.sla.service.TicketSlaClockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketSlaClockServiceImpl implements TicketSlaClockService {

    private final BusinessTimeCalculationService businessTimeCalculationService;
    private final BusinessScheduleService businessScheduleService;
    private final SlaPolicyService slaPolicyService;

    private final Map<String, TicketSlaClockDto> clockMap = new ConcurrentHashMap<>();
    private final Map<String, List<SlaClockTransitionDto>> transitionsMap = new ConcurrentHashMap<>();

    @Override
    public List<TicketSlaClockDto> getTicketClocks(String ticketReference) {
        if (ticketReference == null || ticketReference.isBlank()) {
            return Collections.emptyList();
        }

        Instant now = Instant.now();
        List<TicketSlaClockDto> clocks = clockMap.values().stream()
                .filter(c -> ticketReference.equalsIgnoreCase(c.getTicketReference()))
                .sorted(Comparator.comparing(TicketSlaClockDto::getCommitmentType))
                .map(c -> enrichClockMetrics(c, now))
                .collect(Collectors.toList());

        // If clocks not initialized yet, initialize them
        if (clocks.isEmpty()) {
            return initializeClocksForTicket(ticketReference, now, "SYSTEM");
        }

        return clocks;
    }

    @Override
    public Optional<TicketSlaClockDto> getClockById(String clockId) {
        if (clockId == null) return Optional.empty();
        TicketSlaClockDto raw = clockMap.get(clockId);
        if (raw == null) return Optional.empty();
        return Optional.of(enrichClockMetrics(raw, Instant.now()));
    }

    @Override
    public synchronized List<TicketSlaClockDto> initializeClocksForTicket(String ticketReference, Instant createdAt, String actor) {
        if (ticketReference == null || ticketReference.isBlank()) {
            throw new IllegalArgumentException("Ticket reference is required");
        }

        // Idempotency: return existing clocks if already present
        List<TicketSlaClockDto> existing = clockMap.values().stream()
                .filter(c -> ticketReference.equalsIgnoreCase(c.getTicketReference()))
                .sorted(Comparator.comparing(TicketSlaClockDto::getCommitmentType))
                .collect(Collectors.toList());
        if (!existing.isEmpty()) {
            Instant now = Instant.now();
            return existing.stream().map(c -> enrichClockMetrics(c, now)).collect(Collectors.toList());
        }

        Instant start = createdAt != null ? createdAt : Instant.now();
        String actorName = actor != null ? actor : "SYSTEM";

        // Resolve SLA Policy
        Optional<TicketSlaAssignmentDto> assignmentOpt = slaPolicyService.getTicketSlaAssignment(ticketReference);
        List<SlaCommitmentDto> commitments;
        String policyId;
        int policyVersion;

        if (assignmentOpt.isPresent()) {
            TicketSlaAssignmentDto assignment = assignmentOpt.get();
            commitments = assignment.getCommitments();
            policyId = assignment.getPolicyId();
            policyVersion = assignment.getPolicyVersion();
        } else {
            // Default commitments fallback: 1 hour (60 mins) for first response, 24 hours (1440 mins) for resolution
            commitments = List.of(
                    SlaCommitmentDto.builder()
                            .commitmentType(SlaCommitmentType.FIRST_RESPONSE)
                            .targetMinutes(60)
                            .businessHoursOnly(true)
                            .build(),
                    SlaCommitmentDto.builder()
                            .commitmentType(SlaCommitmentType.RESOLUTION)
                            .targetMinutes(1440)
                            .businessHoursOnly(true)
                            .build()
            );
            policyId = "POL-GLOBAL-DEFAULT";
            policyVersion = 1;
        }

        // Default active schedule
        BusinessScheduleDto defaultSchedule = businessScheduleService.getDefaultSchedule(null).orElse(null);
        String defaultScheduleId = defaultSchedule != null ? defaultSchedule.getId() : "SCHED-GLOBAL-STANDARD";
        String defaultScheduleName = defaultSchedule != null ? defaultSchedule.getName() : "Global Standard Business Hours";

        List<TicketSlaClockDto> createdClocks = new ArrayList<>();

        for (SlaCommitmentDto commitment : commitments) {
            String clockId = "CLK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            String scheduleId = commitment.isBusinessHoursOnly() ? defaultScheduleId : null;
            String scheduleName = commitment.isBusinessHoursOnly() ? defaultScheduleName : "Continuous 24x7";

            Instant deadline;
            if (commitment.isBusinessHoursOnly()) {
                deadline = businessTimeCalculationService.addBusinessMinutes(start, commitment.getTargetMinutes(), scheduleId);
            } else {
                deadline = start.plus(commitment.getTargetMinutes(), ChronoUnit.MINUTES);
            }

            TicketSlaClockDto clock = TicketSlaClockDto.builder()
                    .id(clockId)
                    .ticketReference(ticketReference)
                    .commitmentType(commitment.getCommitmentType())
                    .targetMinutes(commitment.getTargetMinutes())
                    .businessHoursOnly(commitment.isBusinessHoursOnly())
                    .clockState(SlaClockState.RUNNING)
                    .scheduleId(scheduleId)
                    .scheduleName(scheduleName)
                    .policyId(policyId)
                    .policyVersion(policyVersion)
                    .startedAt(start)
                    .lastTransitionAt(start)
                    .accumulatedBusinessMinutes(0)
                    .accumulatedCalendarMinutes(0)
                    .deadline(deadline)
                    .build();

            clockMap.put(clock.getId(), clock);

            // Record initial transition
            recordTransition(clock.getId(), null, SlaClockState.RUNNING, "Clock initialized", start, actorName, 0);

            createdClocks.add(enrichClockMetrics(clock, start));
        }

        createdClocks.sort(Comparator.comparing(TicketSlaClockDto::getCommitmentType));
        log.info("Initialized {} SLA clocks for ticket: {}", createdClocks.size(), ticketReference);
        return createdClocks;
    }

    @Override
    public synchronized TicketSlaClockDto transitionClock(String clockId, ClockTransitionRequest request, String actor) {
        if (clockId == null) {
            throw new IllegalArgumentException("Clock ID is required");
        }
        if (request == null || request.getTargetState() == null) {
            throw new IllegalArgumentException("TargetState is required");
        }

        TicketSlaClockDto clock = clockMap.get(clockId);
        if (clock == null) {
            throw new NoSuchElementException("SLA clock not found: " + clockId);
        }

        SlaClockState current = clock.getClockState();
        SlaClockState target = request.getTargetState();

        if (current == target) {
            return enrichClockMetrics(clock, Instant.now()); // Idempotent no-op
        }

        if (current == SlaClockState.COMPLETED) {
            throw new IllegalStateException("Clock " + clockId + " is already COMPLETED and cannot be transitioned");
        }
        if (current == SlaClockState.CANCELLED) {
            throw new IllegalStateException("Clock " + clockId + " is already CANCELLED and cannot be transitioned");
        }

        Instant now = Instant.now();
        String actorName = actor != null ? actor : "SYSTEM";
        String reason = request.getReason() != null ? request.getReason() : "State transitioned to " + target;

        if (current == SlaClockState.RUNNING && target == SlaClockState.PAUSED) {
            long elapsedBusiness = calculateElapsedBusinessMinutes(clock, clock.getLastTransitionAt(), now);
            clock.setAccumulatedBusinessMinutes(clock.getAccumulatedBusinessMinutes() + elapsedBusiness);
            clock.setAccumulatedCalendarMinutes(clock.getAccumulatedCalendarMinutes() + Duration.between(clock.getLastTransitionAt(), now).toMinutes());
            clock.setClockState(SlaClockState.PAUSED);
            clock.setPausedAt(now);
            clock.setLastTransitionAt(now);
        } else if (current == SlaClockState.PAUSED && target == SlaClockState.RUNNING) {
            // Recalculate deadline based on remaining business minutes
            long remaining = Math.max(0, clock.getTargetMinutes() - clock.getAccumulatedBusinessMinutes());
            Instant newDeadline;
            if (clock.isBusinessHoursOnly()) {
                newDeadline = businessTimeCalculationService.addBusinessMinutes(now, remaining, clock.getScheduleId());
            } else {
                newDeadline = now.plus(remaining, ChronoUnit.MINUTES);
            }
            clock.setDeadline(newDeadline);
            clock.setClockState(SlaClockState.RUNNING);
            clock.setPausedAt(null);
            clock.setLastTransitionAt(now);
        } else if (target == SlaClockState.COMPLETED) {
            if (current == SlaClockState.RUNNING) {
                long elapsedBusiness = calculateElapsedBusinessMinutes(clock, clock.getLastTransitionAt(), now);
                clock.setAccumulatedBusinessMinutes(clock.getAccumulatedBusinessMinutes() + elapsedBusiness);
                clock.setAccumulatedCalendarMinutes(clock.getAccumulatedCalendarMinutes() + Duration.between(clock.getLastTransitionAt(), now).toMinutes());
            }
            clock.setClockState(SlaClockState.COMPLETED);
            clock.setCompletedAt(now);
            clock.setLastTransitionAt(now);
        } else if (target == SlaClockState.CANCELLED) {
            clock.setClockState(SlaClockState.CANCELLED);
            clock.setLastTransitionAt(now);
        } else {
            throw new IllegalStateException("Invalid SLA clock transition from " + current + " to " + target);
        }

        clockMap.put(clock.getId(), clock);
        recordTransition(clock.getId(), current, target, reason, now, actorName, clock.getAccumulatedBusinessMinutes());

        log.info("Transitioned SLA clock {} from {} to {} for ticket {}", clockId, current, target, clock.getTicketReference());
        return enrichClockMetrics(clock, now);
    }

    @Override
    public synchronized List<TicketSlaClockDto> handleTicketLifecycleEvent(String ticketReference, String eventType, Instant eventTime, String actor, String reason) {
        if (ticketReference == null || ticketReference.isBlank() || eventType == null) {
            return Collections.emptyList();
        }

        Instant eventInstant = eventTime != null ? eventTime : Instant.now();
        List<TicketSlaClockDto> clocks = getTicketClocks(ticketReference);

        String upperEvent = eventType.toUpperCase();

        if (upperEvent.contains("CREATED") || upperEvent.contains("ASSIGNED")) {
            return clocks; // Already initialized in getTicketClocks
        }

        if (upperEvent.contains("FIRST_RESPONSE") || upperEvent.contains("AGENT_REPLIED")) {
            for (TicketSlaClockDto clock : clocks) {
                if (clock.getCommitmentType() == SlaCommitmentType.FIRST_RESPONSE && clock.getClockState() == SlaClockState.RUNNING) {
                    transitionClock(clock.getId(), ClockTransitionRequest.builder()
                            .targetState(SlaClockState.COMPLETED)
                            .reason(reason != null ? reason : "First response recorded")
                            .build(), actor);
                }
            }
        }

        if (upperEvent.contains("WAITING") || upperEvent.contains("ON_HOLD") || upperEvent.contains("PENDING_CUSTOMER")) {
            for (TicketSlaClockDto clock : clocks) {
                if (clock.getClockState() == SlaClockState.RUNNING) {
                    transitionClock(clock.getId(), ClockTransitionRequest.builder()
                            .targetState(SlaClockState.PAUSED)
                            .reason(reason != null ? reason : "Ticket placed in waiting state")
                            .build(), actor);
                }
            }
        }

        if (upperEvent.contains("IN_PROGRESS") || upperEvent.contains("OPEN") || upperEvent.contains("CUSTOMER_REPLY")) {
            for (TicketSlaClockDto clock : clocks) {
                if (clock.getClockState() == SlaClockState.PAUSED) {
                    transitionClock(clock.getId(), ClockTransitionRequest.builder()
                            .targetState(SlaClockState.RUNNING)
                            .reason(reason != null ? reason : "Ticket resumed to active progress")
                            .build(), actor);
                }
            }
        }

        if (upperEvent.contains("RESOLVED") || upperEvent.contains("CLOSED")) {
            for (TicketSlaClockDto clock : clocks) {
                if (clock.getClockState() == SlaClockState.RUNNING || clock.getClockState() == SlaClockState.PAUSED) {
                    transitionClock(clock.getId(), ClockTransitionRequest.builder()
                            .targetState(SlaClockState.COMPLETED)
                            .reason(reason != null ? reason : "Ticket resolved")
                            .build(), actor);
                }
            }
        }

        if (upperEvent.contains("CANCELLED")) {
            for (TicketSlaClockDto clock : clocks) {
                if (clock.getClockState() == SlaClockState.RUNNING || clock.getClockState() == SlaClockState.PAUSED) {
                    transitionClock(clock.getId(), ClockTransitionRequest.builder()
                            .targetState(SlaClockState.CANCELLED)
                            .reason(reason != null ? reason : "Ticket cancelled")
                            .build(), actor);
                }
            }
        }

        return getTicketClocks(ticketReference);
    }

    @Override
    public List<SlaClockTransitionDto> getClockTransitions(String clockId) {
        if (clockId == null) return Collections.emptyList();
        return transitionsMap.getOrDefault(clockId, Collections.emptyList());
    }

    private long calculateElapsedBusinessMinutes(TicketSlaClockDto clock, Instant start, Instant end) {
        if (start == null || end == null || !end.isAfter(start)) {
            return 0L;
        }
        if (clock.isBusinessHoursOnly()) {
            return businessTimeCalculationService.calculateBusinessMinutesBetween(start, end, clock.getScheduleId());
        } else {
            return Duration.between(start, end).toMinutes();
        }
    }

    private void recordTransition(String clockId, SlaClockState fromState, SlaClockState toState, String reason, Instant when, String actor, long accumulatedBusinessMins) {
        SlaClockTransitionDto transition = SlaClockTransitionDto.builder()
                .id("TR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .clockId(clockId)
                .fromState(fromState)
                .toState(toState)
                .reason(reason)
                .transitionedAt(when)
                .actor(actor)
                .accumulatedBusinessMinutes(accumulatedBusinessMins)
                .build();

        transitionsMap.computeIfAbsent(clockId, k -> Collections.synchronizedList(new ArrayList<>())).add(transition);
    }

    private TicketSlaClockDto enrichClockMetrics(TicketSlaClockDto original, Instant now) {
        long currentAccumulatedBiz = original.getAccumulatedBusinessMinutes();
        long currentAccumulatedCal = original.getAccumulatedCalendarMinutes();

        if (original.getClockState() == SlaClockState.RUNNING) {
            Instant from = original.getLastTransitionAt() != null ? original.getLastTransitionAt() : original.getStartedAt();
            long elapsedBiz = calculateElapsedBusinessMinutes(original, from, now);
            currentAccumulatedBiz += elapsedBiz;
            currentAccumulatedCal += Duration.between(from, now).toMinutes();
        }

        long remaining = Math.max(0, original.getTargetMinutes() - currentAccumulatedBiz);
        double progress = Math.min(100.0, (currentAccumulatedBiz * 100.0) / Math.max(1, original.getTargetMinutes()));

        SlaClockStatus status;
        if (original.getClockState() == SlaClockState.COMPLETED) {
            status = currentAccumulatedBiz > original.getTargetMinutes() ? SlaClockStatus.BREACHED : SlaClockStatus.WITHIN_SLA;
            remaining = 0;
            progress = 100.0;
        } else if (original.getClockState() == SlaClockState.CANCELLED) {
            status = SlaClockStatus.WITHIN_SLA;
            remaining = 0;
            progress = 0;
        } else {
            if (currentAccumulatedBiz >= original.getTargetMinutes() || (original.getDeadline() != null && now.isAfter(original.getDeadline()))) {
                status = SlaClockStatus.BREACHED;
            } else if (remaining <= original.getTargetMinutes() * 0.2) {
                status = SlaClockStatus.WARNING;
            } else {
                status = SlaClockStatus.WITHIN_SLA;
            }
        }

        return TicketSlaClockDto.builder()
                .id(original.getId())
                .ticketReference(original.getTicketReference())
                .commitmentType(original.getCommitmentType())
                .targetMinutes(original.getTargetMinutes())
                .businessHoursOnly(original.isBusinessHoursOnly())
                .clockState(original.getClockState())
                .scheduleId(original.getScheduleId())
                .scheduleName(original.getScheduleName())
                .policyId(original.getPolicyId())
                .policyVersion(original.getPolicyVersion())
                .startedAt(original.getStartedAt())
                .lastTransitionAt(original.getLastTransitionAt())
                .pausedAt(original.getPausedAt())
                .completedAt(original.getCompletedAt())
                .accumulatedBusinessMinutes(currentAccumulatedBiz)
                .accumulatedCalendarMinutes(currentAccumulatedCal)
                .deadline(original.getDeadline())
                .remainingMinutes(remaining)
                .slaStatus(status)
                .progressPercentage(Math.round(progress * 10.0) / 10.0)
                .build();
    }
}
