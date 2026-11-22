package com.hyrrapp.modules.support.sla.deadline.service.impl;

import com.hyrrapp.modules.support.businesshours.dto.BusinessScheduleDto;
import com.hyrrapp.modules.support.businesshours.service.BusinessScheduleService;
import com.hyrrapp.modules.support.businesshours.service.BusinessTimeCalculationService;
import com.hyrrapp.modules.support.sla.deadline.dto.DeadlineStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.SlaDeadlineHistoryDto;
import com.hyrrapp.modules.support.sla.deadline.dto.TicketSlaDeadlineDto;
import com.hyrrapp.modules.support.sla.deadline.entity.SupportSlaDeadlineHistoryEntity;
import com.hyrrapp.modules.support.sla.deadline.entity.SupportTicketSlaDeadlineEntity;
import com.hyrrapp.modules.support.sla.deadline.repository.SupportSlaDeadlineHistoryRepository;
import com.hyrrapp.modules.support.sla.deadline.repository.SupportTicketSlaDeadlineRepository;
import com.hyrrapp.modules.support.sla.deadline.service.SlaDeadlineCalculationService;
import com.hyrrapp.modules.support.sla.dto.SlaClockState;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import com.hyrrapp.modules.support.sla.dto.TicketSlaClockDto;
import com.hyrrapp.modules.support.sla.service.TicketSlaClockService;
import com.hyrrapp.modules.support.ticket.persistence.repository.SupportTicketRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class SlaDeadlineCalculationServiceImpl implements SlaDeadlineCalculationService {

    private final BusinessTimeCalculationService businessTimeCalculationService;
    private final BusinessScheduleService businessScheduleService;
    private final TicketSlaClockService ticketSlaClockService;
    private final SupportTicketSlaDeadlineRepository deadlineRepository;
    private final SupportSlaDeadlineHistoryRepository historyRepository;
    private SupportTicketRepository ticketRepository;

    @Autowired(required = false)
    public void setTicketRepository(SupportTicketRepository ticketRepository) {
        this.ticketRepository = ticketRepository;
    }

    private final Map<String, TicketSlaDeadlineDto> testDeadlineMap = new ConcurrentHashMap<>();
    private final Map<String, List<SlaDeadlineHistoryDto>> testHistoryMap = new ConcurrentHashMap<>();

    @Autowired
    public SlaDeadlineCalculationServiceImpl(BusinessTimeCalculationService businessTimeCalculationService,
            BusinessScheduleService businessScheduleService, TicketSlaClockService ticketSlaClockService,
            SupportTicketSlaDeadlineRepository deadlineRepository,
            SupportSlaDeadlineHistoryRepository historyRepository) {
        this.businessTimeCalculationService = businessTimeCalculationService;
        this.businessScheduleService = businessScheduleService;
        this.ticketSlaClockService = ticketSlaClockService;
        this.deadlineRepository = deadlineRepository;
        this.historyRepository = historyRepository;
    }

    /** Test-only constructor retaining the lightweight in-memory behavior of the SLA unit suite. */
    public SlaDeadlineCalculationServiceImpl(BusinessTimeCalculationService businessTimeCalculationService,
            BusinessScheduleService businessScheduleService, TicketSlaClockService ticketSlaClockService) {
        this.businessTimeCalculationService = businessTimeCalculationService;
        this.businessScheduleService = businessScheduleService;
        this.ticketSlaClockService = ticketSlaClockService;
        this.deadlineRepository = null;
        this.historyRepository = null;
    }

    @Override
    @Transactional
    public synchronized List<TicketSlaDeadlineDto> calculateDeadlinesForTicket(String ticketReference, Instant createdAt, String actor) {
        if (ticketReference == null || ticketReference.isBlank()) {
            throw new IllegalArgumentException("Ticket reference is required");
        }

        // Idempotency: return existing deadlines if already calculated
        List<TicketSlaDeadlineDto> existing = findDeadlinesByTicket(ticketReference);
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

            saveDeadline(deadline);
            createdDeadlines.add(enrichDeadlineMetrics(deadline));
        }

        createdDeadlines.sort(Comparator.comparing(TicketSlaDeadlineDto::getCommitmentType));
        log.info("Calculated {} SLA deadlines for ticket: {}", createdDeadlines.size(), ticketReference);
        return createdDeadlines;
    }

    @Override
    @Transactional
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
                if (deadlineRepository == null) deadline.setVersion(deadline.getVersion() + 1);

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

            saveDeadline(deadline);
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
    @Transactional
    public List<TicketSlaDeadlineDto> getTicketDeadlines(String ticketReference) {
        if (ticketReference == null || ticketReference.isBlank()) {
            return Collections.emptyList();
        }

        List<TicketSlaDeadlineDto> list = findDeadlinesByTicket(ticketReference).stream()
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

        List<TicketSlaDeadlineDto> pageItems;
        if (deadlineRepository != null) {
            pageItems = deadlineRepository.findFilteredForTenant(status, commitmentType, tenantId, PageRequest.of(safePage, safeSize))
                    .getContent().stream().map(this::toDto).collect(Collectors.toList());
        } else {
            pageItems = findAllDeadlines().stream()
                    .filter(d -> status == null || d.getStatus() == status)
                    .filter(d -> commitmentType == null || d.getCommitmentType() == commitmentType)
                    .filter(d -> tenantId == null || Objects.equals(tenantId, ticketCompanyId(d.getTicketReference())))
                    .sorted(Comparator.comparing(TicketSlaDeadlineDto::getCalculatedDeadline)
                            .thenComparing(TicketSlaDeadlineDto::getId))
                    .skip((long) safePage * safeSize).limit(safeSize).collect(Collectors.toList());
        }
        return pageItems.stream().map(this::enrichDeadlineMetrics).collect(Collectors.toList());
    }

    private String ticketCompanyId(String ticketReference) {
        if (ticketRepository == null || ticketReference == null) return null;
        return ticketRepository.findByPublicReferenceIgnoreCase(ticketReference)
                .map(com.hyrrapp.modules.support.ticket.persistence.entity.SupportTicketEntity::getCompanyId)
                .orElse(null);
    }

    @Override
    public List<SlaDeadlineHistoryDto> getDeadlineHistory(String deadlineId) {
        if (deadlineId == null) return Collections.emptyList();
        if (historyRepository != null) {
            return historyRepository.findAllByDeadlineIdOrderByRecalculatedAtAsc(deadlineId).stream()
                    .map(this::toDto).collect(Collectors.toList());
        }
        return testHistoryMap.getOrDefault(deadlineId, Collections.emptyList());
    }

    @Override
    public Optional<TicketSlaDeadlineDto> getDeadlineById(String deadlineId) {
        return deadlineId == null ? Optional.empty() : findDeadlineById(deadlineId);
    }

    @Override
    @Transactional
    public void updateDeadlineStatus(String deadlineId, DeadlineStatus status, Instant completionTime, Instant breachedTime, Long overdueMinutes) {
        if (deadlineId == null) return;
        TicketSlaDeadlineDto existing = findDeadlineById(deadlineId).orElse(null);
        if (existing != null) {
            existing.setStatus(status);
            if (completionTime != null) existing.setActualCompletionAt(completionTime);
            if (breachedTime != null) existing.setBreachedAt(breachedTime);
            if (overdueMinutes != null) existing.setOverdueMinutes(overdueMinutes);
            existing.setUpdatedAt(Instant.now());
            saveDeadline(existing);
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
        if (historyRepository != null) {
            SupportSlaDeadlineHistoryEntity entity = new SupportSlaDeadlineHistoryEntity();
            entity.setId(h.getId());
            entity.setDeadlineId(h.getDeadlineId());
            entity.setPreviousDeadline(h.getPreviousDeadline());
            entity.setNewDeadline(h.getNewDeadline());
            entity.setRecalculationReason(h.getRecalculationReason());
            entity.setTriggerEvent(h.getTriggerEvent());
            entity.setRecalculatedBy(h.getRecalculatedBy());
            entity.setRecalculatedAt(h.getRecalculatedAt());
            historyRepository.save(entity);
        } else {
            testHistoryMap.computeIfAbsent(deadlineId, k -> Collections.synchronizedList(new ArrayList<>())).add(h);
        }
    }

    private List<TicketSlaDeadlineDto> findDeadlinesByTicket(String ticketReference) {
        if (deadlineRepository != null) {
            return deadlineRepository.findAllByTicketReferenceIgnoreCaseOrderByCommitmentType(ticketReference)
                    .stream().map(this::toDto).collect(Collectors.toList());
        }
        return testDeadlineMap.values().stream()
                .filter(d -> ticketReference.equalsIgnoreCase(d.getTicketReference()))
                .sorted(Comparator.comparing(TicketSlaDeadlineDto::getCommitmentType)).collect(Collectors.toList());
    }

    private List<TicketSlaDeadlineDto> findAllDeadlines() {
        if (deadlineRepository != null) return deadlineRepository.findAll().stream().map(this::toDto).collect(Collectors.toList());
        return new ArrayList<>(testDeadlineMap.values());
    }

    private Optional<TicketSlaDeadlineDto> findDeadlineById(String id) {
        if (deadlineRepository != null) return deadlineRepository.findById(id).map(this::toDto);
        return Optional.ofNullable(testDeadlineMap.get(id));
    }

    private void saveDeadline(TicketSlaDeadlineDto dto) {
        if (deadlineRepository == null) {
            testDeadlineMap.put(dto.getId(), dto);
            return;
        }
        SupportTicketSlaDeadlineEntity entity = deadlineRepository.findById(dto.getId())
                .orElseGet(SupportTicketSlaDeadlineEntity::new);
        entity.setId(dto.getId());
        entity.setTicketReference(dto.getTicketReference());
        entity.setCommitmentType(dto.getCommitmentType());
        entity.setPolicyId(dto.getPolicyId());
        entity.setPolicyVersion(dto.getPolicyVersion());
        entity.setClockId(dto.getClockId());
        entity.setScheduleId(dto.getScheduleId());
        entity.setScheduleTimezone(dto.getScheduleTimezone());
        entity.setTargetMinutes(dto.getTargetMinutes());
        entity.setBusinessHoursOnly(dto.isBusinessHoursOnly());
        entity.setCalculatedDeadline(dto.getCalculatedDeadline());
        entity.setStatus(dto.getStatus());
        entity.setActualCompletionAt(dto.getActualCompletionAt());
        entity.setBreachedAt(dto.getBreachedAt());
        entity.setEvaluatedAt(dto.getEvaluatedAt());
        entity.setBusinessMinutesAccumulated(dto.getBusinessMinutesAccumulated());
        entity.setRemainingBusinessMinutes(dto.getRemainingBusinessMinutes());
        entity.setOverdueMinutes(dto.getOverdueMinutes());
        entity.setRecalculationCount(dto.getRecalculationCount());
        entity.setLastRecalculationReason(dto.getLastRecalculationReason());
        entity.setCreatedAt(dto.getCreatedAt());
        entity.setUpdatedAt(dto.getUpdatedAt());
        deadlineRepository.save(entity);
        dto.setVersion(entity.getVersion());
    }

    private TicketSlaDeadlineDto toDto(SupportTicketSlaDeadlineEntity entity) {
        return TicketSlaDeadlineDto.builder().id(entity.getId()).ticketReference(entity.getTicketReference())
                .commitmentType(entity.getCommitmentType()).policyId(entity.getPolicyId()).policyVersion(entity.getPolicyVersion())
                .clockId(entity.getClockId()).scheduleId(entity.getScheduleId()).scheduleTimezone(entity.getScheduleTimezone())
                .targetMinutes(entity.getTargetMinutes()).businessHoursOnly(entity.isBusinessHoursOnly())
                .calculatedDeadline(entity.getCalculatedDeadline()).status(entity.getStatus())
                .actualCompletionAt(entity.getActualCompletionAt()).breachedAt(entity.getBreachedAt())
                .evaluatedAt(entity.getEvaluatedAt()).businessMinutesAccumulated(entity.getBusinessMinutesAccumulated())
                .remainingBusinessMinutes(entity.getRemainingBusinessMinutes()).overdueMinutes(entity.getOverdueMinutes())
                .recalculationCount(entity.getRecalculationCount()).lastRecalculationReason(entity.getLastRecalculationReason())
                .createdAt(entity.getCreatedAt()).updatedAt(entity.getUpdatedAt()).version(entity.getVersion()).build();
    }

    private SlaDeadlineHistoryDto toDto(SupportSlaDeadlineHistoryEntity entity) {
        return SlaDeadlineHistoryDto.builder().id(entity.getId()).deadlineId(entity.getDeadlineId())
                .previousDeadline(entity.getPreviousDeadline()).newDeadline(entity.getNewDeadline())
                .recalculationReason(entity.getRecalculationReason()).triggerEvent(entity.getTriggerEvent())
                .recalculatedBy(entity.getRecalculatedBy()).recalculatedAt(entity.getRecalculatedAt()).build();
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
