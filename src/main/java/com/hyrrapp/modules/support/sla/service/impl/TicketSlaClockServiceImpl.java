package com.hyrrapp.modules.support.sla.service.impl;

import com.hyrrapp.modules.support.businesshours.dto.BusinessScheduleDto;
import com.hyrrapp.modules.support.businesshours.service.BusinessScheduleService;
import com.hyrrapp.modules.support.businesshours.service.BusinessTimeCalculationService;
import com.hyrrapp.modules.support.sla.dto.*;
import com.hyrrapp.modules.support.sla.entity.SupportSlaClockTransitionEntity;
import com.hyrrapp.modules.support.sla.entity.SupportTicketSlaClockEntity;
import com.hyrrapp.modules.support.sla.repository.SupportSlaClockTransitionRepository;
import com.hyrrapp.modules.support.sla.repository.SupportTicketSlaClockRepository;
import com.hyrrapp.modules.support.sla.service.SlaPolicyService;
import com.hyrrapp.modules.support.sla.service.TicketSlaClockService;
import com.hyrrapp.modules.support.ticket.persistence.repository.SupportTicketRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class TicketSlaClockServiceImpl implements TicketSlaClockService {

    private final BusinessTimeCalculationService businessTimeCalculationService;
    private final BusinessScheduleService businessScheduleService;
    private final SlaPolicyService slaPolicyService;
    private final SupportTicketSlaClockRepository clockRepository;
    private final SupportSlaClockTransitionRepository transitionRepository;
    private final SupportTicketRepository ticketRepository;

    private final Map<String, TicketSlaClockDto> testClockMap = new ConcurrentHashMap<>();
    private final Map<String, List<SlaClockTransitionDto>> testTransitionsMap = new ConcurrentHashMap<>();

    @Autowired
    public TicketSlaClockServiceImpl(BusinessTimeCalculationService businessTimeCalculationService,
            BusinessScheduleService businessScheduleService, SlaPolicyService slaPolicyService,
            SupportTicketSlaClockRepository clockRepository,
            SupportSlaClockTransitionRepository transitionRepository,
            SupportTicketRepository ticketRepository) {
        this.businessTimeCalculationService = businessTimeCalculationService;
        this.businessScheduleService = businessScheduleService;
        this.slaPolicyService = slaPolicyService;
        this.clockRepository = clockRepository;
        this.transitionRepository = transitionRepository;
        this.ticketRepository = ticketRepository;
    }

    /** Compatibility constructor for persistence-backed tests without a ticket-row lock fixture. */
    public TicketSlaClockServiceImpl(BusinessTimeCalculationService businessTimeCalculationService,
            BusinessScheduleService businessScheduleService, SlaPolicyService slaPolicyService,
            SupportTicketSlaClockRepository clockRepository,
            SupportSlaClockTransitionRepository transitionRepository) {
        this(businessTimeCalculationService, businessScheduleService, slaPolicyService, clockRepository,
                transitionRepository, null);
    }

    /** Test-only constructor retaining the lightweight in-memory behavior of the SLA unit suite. */
    public TicketSlaClockServiceImpl(BusinessTimeCalculationService businessTimeCalculationService,
            BusinessScheduleService businessScheduleService, SlaPolicyService slaPolicyService) {
        this.businessTimeCalculationService = businessTimeCalculationService;
        this.businessScheduleService = businessScheduleService;
        this.slaPolicyService = slaPolicyService;
        this.clockRepository = null;
        this.transitionRepository = null;
        this.ticketRepository = null;
    }

    @Override
    @Transactional
    public List<TicketSlaClockDto> getTicketClocks(String ticketReference) {
        if (ticketReference == null || ticketReference.isBlank()) {
            return Collections.emptyList();
        }

        Instant now = Instant.now();
        List<TicketSlaClockDto> clocks = findClocksByTicket(ticketReference).stream()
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
        TicketSlaClockDto raw = findClock(clockId).orElse(null);
        if (raw == null) return Optional.empty();
        return Optional.of(enrichClockMetrics(raw, Instant.now()));
    }

    @Override
    @Transactional
    public synchronized List<TicketSlaClockDto> initializeClocksForTicket(String ticketReference, Instant createdAt, String actor) {
        if (ticketReference == null || ticketReference.isBlank()) {
            throw new IllegalArgumentException("Ticket reference is required");
        }

        // Serialize initial creation across application instances, not only this JVM.
        // Production tickets exist in this repository; missing rows remain supported by
        // the lightweight persistence fixtures and non-ticket callers.
        if (ticketRepository != null) {
            ticketRepository.findByPublicReferenceForUpdate(ticketReference);
        }

        // Idempotency: return existing clocks if already present
        List<TicketSlaClockDto> existing = findClocksByTicket(ticketReference);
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

            saveClock(clock);

            // Record initial transition
            recordTransition(clock.getId(), null, SlaClockState.RUNNING, "Clock initialized", start, actorName, 0);

            createdClocks.add(enrichClockMetrics(clock, start));
        }

        createdClocks.sort(Comparator.comparing(TicketSlaClockDto::getCommitmentType));
        log.info("Initialized {} SLA clocks for ticket: {}", createdClocks.size(), ticketReference);
        return createdClocks;
    }

    @Override
    @Transactional
    public synchronized TicketSlaClockDto transitionClock(String clockId, ClockTransitionRequest request, String actor) {
        return transitionClockAt(clockId, request, actor, Instant.now());
    }

    private TicketSlaClockDto transitionClockAt(String clockId, ClockTransitionRequest request, String actor,
            Instant transitionTime) {
        if (clockId == null) {
            throw new IllegalArgumentException("Clock ID is required");
        }
        if (request == null || request.getTargetState() == null) {
            throw new IllegalArgumentException("TargetState is required");
        }

        TicketSlaClockDto clock = (clockRepository == null ? findClock(clockId) :
                clockRepository.findByIdForUpdate(clockId).map(this::toDto)).orElse(null);
        if (clock == null) {
            throw new NoSuchElementException("SLA clock not found: " + clockId);
        }

        Instant now = transitionTime != null ? transitionTime : Instant.now();
        if (clock.getLastTransitionAt() != null && now.isBefore(clock.getLastTransitionAt())) {
            log.info("Ignoring stale SLA clock event for clock {} at {} (current transition: {})",
                    clockId, now, clock.getLastTransitionAt());
            return enrichClockMetrics(clock, Instant.now());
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

        saveClock(clock);
        recordTransition(clock.getId(), current, target, reason, now, actorName, clock.getAccumulatedBusinessMinutes());

        log.info("Transitioned SLA clock {} from {} to {} for ticket {}", clockId, current, target, clock.getTicketReference());
        return enrichClockMetrics(clock, now);
    }

    @Override
    @Transactional
    public synchronized List<TicketSlaClockDto> handleTicketLifecycleEvent(String ticketReference, String eventType, Instant eventTime, String actor, String reason) {
        if (ticketReference == null || ticketReference.isBlank() || eventType == null) {
            return Collections.emptyList();
        }

        Instant eventInstant = eventTime != null ? eventTime : Instant.now();
        String upperEvent = eventType.toUpperCase();
        List<TicketSlaClockDto> clocks = findClocksByTicket(ticketReference);
        if (clocks.isEmpty()) {
            clocks = initializeClocksForTicket(ticketReference, eventInstant, actor);
        } else {
            Instant metricsAt = Instant.now();
            clocks = clocks.stream().map(clock -> enrichClockMetrics(clock, metricsAt)).collect(Collectors.toList());
        }

        if (upperEvent.contains("CREATED") || upperEvent.contains("ASSIGNED")) {
            return clocks; // Already initialized in getTicketClocks
        }

        if (upperEvent.contains("FIRST_RESPONSE") || upperEvent.contains("AGENT_REPLIED")) {
            for (TicketSlaClockDto clock : clocks) {
                if (clock.getCommitmentType() == SlaCommitmentType.FIRST_RESPONSE && clock.getClockState() == SlaClockState.RUNNING) {
                    transitionClockAt(clock.getId(), ClockTransitionRequest.builder()
                            .targetState(SlaClockState.COMPLETED)
                            .reason(reason != null ? reason : "First response recorded")
                            .build(), actor, eventInstant);
                }
            }
        }

        if (upperEvent.contains("WAITING") || upperEvent.contains("ON_HOLD") || upperEvent.contains("PENDING_CUSTOMER")) {
            for (TicketSlaClockDto clock : clocks) {
                if (clock.getClockState() == SlaClockState.RUNNING) {
                    transitionClockAt(clock.getId(), ClockTransitionRequest.builder()
                            .targetState(SlaClockState.PAUSED)
                            .reason(reason != null ? reason : "Ticket placed in waiting state")
                            .build(), actor, eventInstant);
                }
            }
        }

        if (upperEvent.contains("IN_PROGRESS") || upperEvent.contains("OPEN") || upperEvent.contains("CUSTOMER_REPLY")) {
            for (TicketSlaClockDto clock : clocks) {
                if (clock.getClockState() == SlaClockState.PAUSED) {
                    transitionClockAt(clock.getId(), ClockTransitionRequest.builder()
                            .targetState(SlaClockState.RUNNING)
                            .reason(reason != null ? reason : "Ticket resumed to active progress")
                            .build(), actor, eventInstant);
                }
            }
        }

        if (upperEvent.contains("RESOLVED") || upperEvent.contains("CLOSED")) {
            for (TicketSlaClockDto clock : clocks) {
                if (clock.getClockState() == SlaClockState.RUNNING || clock.getClockState() == SlaClockState.PAUSED) {
                    transitionClockAt(clock.getId(), ClockTransitionRequest.builder()
                            .targetState(SlaClockState.COMPLETED)
                            .reason(reason != null ? reason : "Ticket resolved")
                            .build(), actor, eventInstant);
                }
            }
        }

        if (upperEvent.contains("CANCELLED")) {
            for (TicketSlaClockDto clock : clocks) {
                if (clock.getClockState() == SlaClockState.RUNNING || clock.getClockState() == SlaClockState.PAUSED) {
                    transitionClockAt(clock.getId(), ClockTransitionRequest.builder()
                            .targetState(SlaClockState.CANCELLED)
                            .reason(reason != null ? reason : "Ticket cancelled")
                            .build(), actor, eventInstant);
                }
            }
        }

        return getTicketClocks(ticketReference);
    }

    @Override
    public List<SlaClockTransitionDto> getClockTransitions(String clockId) {
        if (clockId == null) return Collections.emptyList();
        if (transitionRepository != null) {
            return transitionRepository.findAllByClockIdOrderByTransitionedAtAsc(clockId).stream()
                    .map(this::toDto).collect(Collectors.toList());
        }
        return testTransitionsMap.getOrDefault(clockId, Collections.emptyList());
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

        if (transitionRepository != null) {
            SupportSlaClockTransitionEntity entity = new SupportSlaClockTransitionEntity();
            entity.setId(transition.getId());
            entity.setClockId(transition.getClockId());
            entity.setFromState(transition.getFromState());
            entity.setToState(transition.getToState());
            entity.setReason(transition.getReason());
            entity.setTransitionedAt(transition.getTransitionedAt());
            entity.setActor(transition.getActor());
            entity.setAccumulatedBusinessMinutes(transition.getAccumulatedBusinessMinutes());
            transitionRepository.save(entity);
        } else {
            testTransitionsMap.computeIfAbsent(clockId, k -> Collections.synchronizedList(new ArrayList<>())).add(transition);
        }
    }

    private List<TicketSlaClockDto> findClocksByTicket(String ticketReference) {
        if (clockRepository != null) return clockRepository.findAllByTicketReferenceIgnoreCaseOrderByCommitmentType(ticketReference)
                .stream().map(this::toDto).collect(Collectors.toList());
        return testClockMap.values().stream().filter(c -> ticketReference.equalsIgnoreCase(c.getTicketReference()))
                .sorted(Comparator.comparing(TicketSlaClockDto::getCommitmentType)).collect(Collectors.toList());
    }

    private Optional<TicketSlaClockDto> findClock(String clockId) {
        if (clockRepository != null) return clockRepository.findById(clockId).map(this::toDto);
        return Optional.ofNullable(testClockMap.get(clockId));
    }

    private void saveClock(TicketSlaClockDto dto) {
        if (clockRepository == null) {
            testClockMap.put(dto.getId(), dto);
            return;
        }
        SupportTicketSlaClockEntity entity = clockRepository.findById(dto.getId()).orElseGet(SupportTicketSlaClockEntity::new);
        entity.setId(dto.getId());
        entity.setTicketReference(dto.getTicketReference());
        entity.setCommitmentType(dto.getCommitmentType());
        entity.setTargetMinutes(dto.getTargetMinutes());
        entity.setBusinessHoursOnly(dto.isBusinessHoursOnly());
        entity.setClockState(dto.getClockState());
        entity.setScheduleId(dto.getScheduleId());
        entity.setPolicyId(dto.getPolicyId());
        entity.setPolicyVersion(dto.getPolicyVersion());
        entity.setStartedAt(dto.getStartedAt());
        entity.setLastTransitionAt(dto.getLastTransitionAt());
        entity.setPausedAt(dto.getPausedAt());
        entity.setCompletedAt(dto.getCompletedAt());
        entity.setAccumulatedBusinessMinutes(dto.getAccumulatedBusinessMinutes());
        entity.setAccumulatedCalendarMinutes(dto.getAccumulatedCalendarMinutes());
        entity.setDeadline(dto.getDeadline());
        clockRepository.save(entity);
    }

    private TicketSlaClockDto toDto(SupportTicketSlaClockEntity entity) {
        BusinessScheduleDto schedule = entity.getScheduleId() == null ? null :
                businessScheduleService.getScheduleById(entity.getScheduleId()).orElse(null);
        return TicketSlaClockDto.builder().id(entity.getId()).ticketReference(entity.getTicketReference())
                .commitmentType(entity.getCommitmentType()).targetMinutes(entity.getTargetMinutes())
                .businessHoursOnly(entity.isBusinessHoursOnly()).clockState(entity.getClockState())
                .scheduleId(entity.getScheduleId()).scheduleName(schedule == null ? null : schedule.getName())
                .policyId(entity.getPolicyId()).policyVersion(entity.getPolicyVersion()).startedAt(entity.getStartedAt())
                .lastTransitionAt(entity.getLastTransitionAt()).pausedAt(entity.getPausedAt()).completedAt(entity.getCompletedAt())
                .accumulatedBusinessMinutes(entity.getAccumulatedBusinessMinutes())
                .accumulatedCalendarMinutes(entity.getAccumulatedCalendarMinutes()).deadline(entity.getDeadline()).build();
    }

    private SlaClockTransitionDto toDto(SupportSlaClockTransitionEntity entity) {
        return SlaClockTransitionDto.builder().id(entity.getId()).clockId(entity.getClockId())
                .fromState(entity.getFromState()).toState(entity.getToState()).reason(entity.getReason())
                .transitionedAt(entity.getTransitionedAt()).actor(entity.getActor())
                .accumulatedBusinessMinutes(entity.getAccumulatedBusinessMinutes()).build();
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
