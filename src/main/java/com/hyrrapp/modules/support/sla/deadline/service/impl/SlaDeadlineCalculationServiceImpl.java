package com.hyrrapp.modules.support.sla.deadline.service.impl;

import com.hyrrapp.modules.support.businesshours.dto.BusinessScheduleDto;
import com.hyrrapp.modules.support.businesshours.service.BusinessScheduleService;
import com.hyrrapp.modules.support.businesshours.service.BusinessTimeCalculationService;
import com.hyrrapp.modules.support.sla.deadline.dto.DeadlineStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.SlaDeadlineHistoryDto;
import com.hyrrapp.modules.support.sla.deadline.dto.TicketSlaDeadlineDto;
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
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SlaDeadlineCalculationServiceImpl implements SlaDeadlineCalculationService {

    private final BusinessTimeCalculationService businessTimeCalculationService;
    private final BusinessScheduleService businessScheduleService;
    private final TicketSlaClockService ticketSlaClockService;

    private final Map<String, TicketSlaDeadlineDto> deadlineMap = new ConcurrentHashMap<>();
    private final Map<String, List<SlaDeadlineHistoryDto>> historyMap = new ConcurrentHashMap<>();

    @Override
    public synchronized List<TicketSlaDeadlineDto> calculateDeadlinesForTicket(String ticketReference, Instant createdAt, String actor) {
        if (ticketReference == null || ticketReference.isBlank()) {
            throw new IllegalArgumentException("Ticket reference is required");
        }

        // Idempotency: return existing deadlines if already calculated
        List<TicketSlaDeadlineDto> existing = deadlineMap.values().stream()
                .filter(d -> ticketReference.equalsIgnoreCase(d.getTicketReference()))
                .sorted(Comparator.comparing(TicketSlaDeadlineDto::getCommitmentType))
                .collect(Collectors.toList());
        if (!existing.isEmpty()) {
            return existing.stream().map(this::enrichDeadlineMetrics).collect(Collectors.toList());
        }

        Instant start = createdAt != null ? createdAt : Instant.now();
        List<TicketSlaClockDto> clocks = ticketSlaClockService.getTicketClocks(ticketReference);
        List<TicketSlaDeadlineDto> createdDeadlines = new ArrayList<>();

        for (TicketSlaClockDto clock : clocks) {
            String scheduleId = clock.getScheduleId();
            BusinessScheduleDto schedule = scheduleId != null ? businessScheduleService.getScheduleById(scheduleId).orElse(null) : null;
            String timezone = schedule != null ? schedule.getTimezone() : "UTC";

            Instant calculatedDeadline;
            if (clock.isBusinessHoursOnly()) {
                calculatedDeadline = businessTimeCalculationService.addBusinessMinutes(start, clock.getTargetMinutes(), scheduleId);
            } else {
                calculatedDeadline = start.plus(clock.getTargetMinutes(), ChronoUnit.MINUTES);
            }

            DeadlineStatus initialStatus = clock.getClockState() == SlaClockState.PAUSED ? DeadlineStatus.PAUSED : DeadlineStatus.RUNNING;

            TicketSlaDeadlineDto deadline = TicketSlaDeadlineDto.builder()
                    .id("DL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .ticketReference(ticketReference)
                    .commitmentType(clock.getCommitmentType())
                    .policyId(clock.getPolicyId())
                    .policyVersion(clock.getPolicyVersion())
                    .clockId(clock.getId())
                    .scheduleId(scheduleId)
                    .scheduleTimezone(timezone)
                    .targetMinutes(clock.getTargetMinutes())
                    .businessHoursOnly(clock.isBusinessHoursOnly())
                    .calculatedDeadline(calculatedDeadline)
                    .status(initialStatus)
                    .evaluatedAt(start)
                    .businessMinutesAccumulated(clock.getAccumulatedBusinessMinutes())
                    .remainingBusinessMinutes(Math.max(0, clock.getTargetMinutes() - clock.getAccumulatedBusinessMinutes()))
                    .overdueMinutes(0)
                    .recalculationCount(0)
                    .lastRecalculationReason("Initial SLA deadline calculation")
                    .createdAt(start)
                    .updatedAt(start)
                    .version(1L)
                    .build();

            deadlineMap.put(deadline.getId(), deadline);
            createdDeadlines.add(enrichDeadlineMetrics(deadline));
        }

        createdDeadlines.sort(Comparator.comparing(TicketSlaDeadlineDto::getCommitmentType));
        log.info("Calculated {} SLA deadlines for ticket: {}", createdDeadlines.size(), ticketReference);
        return createdDeadlines;
    }

    @Override
    public synchronized List<TicketSlaDeadlineDto> recalculateDeadlinesForTicket(String ticketReference, String reason, String triggerEvent, String actor) {
        if (ticketReference == null || ticketReference.isBlank()) {
            throw new IllegalArgumentException("Ticket reference is required");
        }

        List<TicketSlaDeadlineDto> deadlines = getTicketDeadlines(ticketReference);
        if (deadlines.isEmpty()) {
            return calculateDeadlinesForTicket(ticketReference, Instant.now(), actor);
        }

        Instant now = Instant.now();
        String actorName = actor != null ? actor : "SYSTEM";
        String recalcReason = reason != null ? reason : "Recalculation triggered by " + triggerEvent;
        String eventName = triggerEvent != null ? triggerEvent : "MANUAL_RECALCULATION";

        List<TicketSlaDeadlineDto> updatedDeadlines = new ArrayList<>();

        for (TicketSlaDeadlineDto deadline : deadlines) {
            // Cannot recalculate already MET or CANCELLED commitments
            if (deadline.getStatus() == DeadlineStatus.MET || deadline.getStatus() == DeadlineStatus.CANCELLED) {
                updatedDeadlines.add(deadline);
                continue;
            }

            Instant previousDeadline = deadline.getCalculatedDeadline();
            Optional<TicketSlaClockDto> clockOpt = ticketSlaClockService.getClockById(deadline.getClockId());

            if (clockOpt.isPresent()) {
                TicketSlaClockDto clock = clockOpt.get();
                long remainingBusinessMinutes = Math.max(0, deadline.getTargetMinutes() - clock.getAccumulatedBusinessMinutes());

                Instant newDeadline;
                if (deadline.isBusinessHoursOnly()) {
                    newDeadline = businessTimeCalculationService.addBusinessMinutes(now, remainingBusinessMinutes, deadline.getScheduleId());
                } else {
                    newDeadline = now.plus(remainingBusinessMinutes, ChronoUnit.MINUTES);
                }

                deadline.setCalculatedDeadline(newDeadline);
                deadline.setBusinessMinutesAccumulated(clock.getAccumulatedBusinessMinutes());
                deadline.setRemainingBusinessMinutes(remainingBusinessMinutes);
                deadline.setRecalculationCount(deadline.getRecalculationCount() + 1);
                deadline.setLastRecalculationReason(recalcReason);
                deadline.setUpdatedAt(now);
                deadline.setVersion(deadline.getVersion() + 1);

                if (clock.getClockState() == SlaClockState.PAUSED) {
                    deadline.setStatus(DeadlineStatus.PAUSED);
                } else if (clock.getClockState() == SlaClockState.COMPLETED) {
                    deadline.setStatus(DeadlineStatus.MET);
                } else if (clock.getClockState() == SlaClockState.CANCELLED) {
                    deadline.setStatus(DeadlineStatus.CANCELLED);
                } else {
                    deadline.setStatus(DeadlineStatus.RUNNING);
                }

                // Record history entry
                recordHistory(deadline.getId(), previousDeadline, newDeadline, recalcReason, eventName, actorName, now);
            }

            deadlineMap.put(deadline.getId(), deadline);
            updatedDeadlines.add(enrichDeadlineMetrics(deadline));
        }

        updatedDeadlines.sort(Comparator.comparing(TicketSlaDeadlineDto::getCommitmentType));
        log.info("Recalculated {} SLA deadlines for ticket {} due to {}", updatedDeadlines.size(), ticketReference, triggerEvent);
        return updatedDeadlines;
    }

    @Override
    public Optional<TicketSlaDeadlineDto> getTicketDeadline(String ticketReference, SlaCommitmentType commitmentType) {
        if (ticketReference == null || commitmentType == null) return Optional.empty();
        return getTicketDeadlines(ticketReference).stream()
                .filter(d -> d.getCommitmentType() == commitmentType)
                .findFirst();
    }

    @Override
    public List<TicketSlaDeadlineDto> getTicketDeadlines(String ticketReference) {
        if (ticketReference == null || ticketReference.isBlank()) {
            return Collections.emptyList();
        }

        List<TicketSlaDeadlineDto> list = deadlineMap.values().stream()
                .filter(d -> ticketReference.equalsIgnoreCase(d.getTicketReference()))
                .sorted(Comparator.comparing(TicketSlaDeadlineDto::getCommitmentType))
                .map(this::enrichDeadlineMetrics)
                .collect(Collectors.toList());

        if (list.isEmpty()) {
            return calculateDeadlinesForTicket(ticketReference, Instant.now(), "SYSTEM");
        }

        return list;
    }

    @Override
    public List<TicketSlaDeadlineDto> listDeadlines(DeadlineStatus status, SlaCommitmentType commitmentType, String tenantId, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(100, size));

        return deadlineMap.values().stream()
                .filter(d -> status == null || d.getStatus() == status)
                .filter(d -> commitmentType == null || d.getCommitmentType() == commitmentType)
                .sorted(Comparator.comparing(TicketSlaDeadlineDto::getCalculatedDeadline))
                .skip((long) safePage * safeSize)
                .limit(safeSize)
                .map(this::enrichDeadlineMetrics)
                .collect(Collectors.toList());
    }

    @Override
    public List<SlaDeadlineHistoryDto> getDeadlineHistory(String deadlineId) {
        if (deadlineId == null) return Collections.emptyList();
        return historyMap.getOrDefault(deadlineId, Collections.emptyList());
    }

    @Override
    public void updateDeadlineStatus(String deadlineId, DeadlineStatus status, Instant completionTime, Instant breachedTime, Long overdueMinutes) {
        if (deadlineId == null) return;
        TicketSlaDeadlineDto existing = deadlineMap.get(deadlineId);
        if (existing != null) {
            existing.setStatus(status);
            if (completionTime != null) existing.setActualCompletionAt(completionTime);
            if (breachedTime != null) existing.setBreachedAt(breachedTime);
            if (overdueMinutes != null) existing.setOverdueMinutes(overdueMinutes);
            existing.setUpdatedAt(Instant.now());
            deadlineMap.put(deadlineId, existing);
        }
    }

    private void recordHistory(String deadlineId, Instant prev, Instant next, String reason, String trigger, String actor, Instant when) {
        SlaDeadlineHistoryDto h = SlaDeadlineHistoryDto.builder()
                .id("DLH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .deadlineId(deadlineId)
                .previousDeadline(prev)
                .newDeadline(next)
                .recalculationReason(reason)
                .triggerEvent(trigger)
                .recalculatedBy(actor)
                .recalculatedAt(when)
                .build();
        historyMap.computeIfAbsent(deadlineId, k -> Collections.synchronizedList(new ArrayList<>())).add(h);
    }

    private TicketSlaDeadlineDto enrichDeadlineMetrics(TicketSlaDeadlineDto original) {
        Instant now = Instant.now();
        long accumulatedBiz = original.getBusinessMinutesAccumulated();

        // If running, query clock for live metrics
        if (original.getStatus() == DeadlineStatus.RUNNING || original.getStatus() == DeadlineStatus.OVERDUE) {
            Optional<TicketSlaClockDto> clockOpt = ticketSlaClockService.getClockById(original.getClockId());
            if (clockOpt.isPresent()) {
                accumulatedBiz = clockOpt.get().getAccumulatedBusinessMinutes();
            }
        }

        long remaining = Math.max(0, original.getTargetMinutes() - accumulatedBiz);
        long overdue = 0;

        if (original.getStatus() != DeadlineStatus.MET && original.getStatus() != DeadlineStatus.CANCELLED) {
            if (now.isAfter(original.getCalculatedDeadline())) {
                overdue = Duration.between(original.getCalculatedDeadline(), now).toMinutes();
            }
        }

        return original.toBuilder()
                .evaluatedAt(now)
                .businessMinutesAccumulated(accumulatedBiz)
                .remainingBusinessMinutes(remaining)
                .overdueMinutes(overdue)
                .build();
    }
}
