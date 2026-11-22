package com.hyrrapp.modules.support.manager.service.impl;

import com.hyrrapp.modules.support.department.dto.SupportDepartmentDto;
import com.hyrrapp.modules.support.department.service.SupportDepartmentService;
import com.hyrrapp.modules.support.escalation.dto.EscalationInstanceDto;
import com.hyrrapp.modules.support.escalation.dto.EscalationState;
import com.hyrrapp.modules.support.escalation.service.EscalationExecutionService;
import com.hyrrapp.modules.support.manager.dto.*;
import com.hyrrapp.modules.support.manager.entity.SupportManagerAlertThresholdEntity;
import com.hyrrapp.modules.support.manager.entity.SupportManagerSavedViewEntity;
import com.hyrrapp.modules.support.manager.repository.SupportManagerAlertThresholdRepository;
import com.hyrrapp.modules.support.manager.repository.SupportManagerSavedViewRepository;
import com.hyrrapp.modules.support.manager.service.SupportManagerDashboardService;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.sla.deadline.dto.BreachStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.DeadlineStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.SlaBreachRecordDto;
import com.hyrrapp.modules.support.sla.deadline.dto.TicketSlaDeadlineDto;
import com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService;
import com.hyrrapp.modules.support.sla.deadline.service.SlaDeadlineCalculationService;
import com.hyrrapp.modules.support.team.dto.SupportTeamDto;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupportManagerDashboardServiceImpl implements SupportManagerDashboardService {

    private final SupportTicketService ticketService;
    private final SupportQueueService queueService;
    private final SupportTeamService teamService;
    private final SupportDepartmentService departmentService;
    private final SlaBreachDetectionService slaBreachService;
    private final SlaDeadlineCalculationService slaDeadlineService;
    private final EscalationExecutionService escalationService;
    private final SupportManagerAlertThresholdRepository thresholdRepository;
    private final SupportManagerSavedViewRepository savedViewRepository;

    private static final Set<String> TERMINAL_STATUSES = Set.of("RESOLVED", "CLOSED", "CANCELLED");

    @Override
    @Transactional(readOnly = true)
    public SupportManagerDashboardSummaryDto getDashboardSummary(String companyScope) {
        List<TicketDto> tickets = getScopedTickets(companyScope);
        ManagerAlertThresholdDto thresholds = getEffectiveThreshold(companyScope);

        long openCount = tickets.stream().filter(t -> "OPEN".equalsIgnoreCase(t.getStatus())).count();
        long inProgressCount = tickets.stream().filter(t -> "IN_PROGRESS".equalsIgnoreCase(t.getStatus())).count();
        long pendingCount = tickets.stream().filter(t -> t.getStatus() != null && t.getStatus().toUpperCase().startsWith("PENDING")).count();
        long resolvedCount = tickets.stream().filter(t -> "RESOLVED".equalsIgnoreCase(t.getStatus())).count();
        long closedCount = tickets.stream().filter(t -> "CLOSED".equalsIgnoreCase(t.getStatus())).count();
        long totalActive = tickets.stream().filter(this::isActiveTicket).count();

        long unassignedCount = tickets.stream()
                .filter(this::isActiveTicket)
                .filter(t -> t.getAssignedAgentId() == null)
                .count();

        List<SlaBreachRecordDto> breaches = slaBreachService.listBreaches(null, BreachStatus.CONFIRMED, null, null, null, 0, 500);
        Set<String> breachedTicketRefs = breaches.stream()
                .map(SlaBreachRecordDto::getTicketReference)
                .collect(Collectors.toSet());

        long slaBreachedCount = tickets.stream()
                .filter(this::isActiveTicket)
                .filter(t -> breachedTicketRefs.contains(t.getPublicReference()))
                .count();

        List<TicketSlaDeadlineDto> runningDeadlines = slaDeadlineService.listDeadlines(DeadlineStatus.RUNNING, null, companyScope, 0, 500);
        Set<String> approachingTicketRefs = runningDeadlines.stream()
                .filter(d -> isApproachingBreach(d, thresholds.getBreachWarningPercentage()))
                .map(TicketSlaDeadlineDto::getTicketReference)
                .collect(Collectors.toSet());

        long slaApproachingCount = tickets.stream()
                .filter(this::isActiveTicket)
                .filter(t -> approachingTicketRefs.contains(t.getPublicReference()))
                .count();

        List<EscalationInstanceDto> escalations = escalationService.listEscalations(null, null, 0, 500);
        long activeEscalationsCount = escalations.stream()
                .filter(e -> isActiveEscalation(e.getStatus()))
                .filter(e -> tickets.stream().anyMatch(t -> t.getPublicReference().equalsIgnoreCase(e.getTicketReference())))
                .count();

        long criticalUnresolved = tickets.stream()
                .filter(this::isActiveTicket)
                .filter(t -> "CRITICAL".equalsIgnoreCase(t.getPriority()) || "URGENT".equalsIgnoreCase(t.getPriority()))
                .count();

        long highUnresolved = tickets.stream()
                .filter(this::isActiveTicket)
                .filter(t -> "HIGH".equalsIgnoreCase(t.getPriority()))
                .count();

        List<SupportQueueDto> queues = queueService.getAllQueues(companyScope, null);
        List<SupportTeamDto> teams = teamService.getTeams(null, null, null);
        List<SupportDepartmentDto> departments = departmentService.listDepartments(null, null, null);

        Set<Long> activeAgentIds = tickets.stream()
                .filter(this::isActiveTicket)
                .map(TicketDto::getAssignedAgentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        return SupportManagerDashboardSummaryDto.builder()
                .totalActiveTickets(totalActive)
                .openTickets(openCount)
                .inProgressTickets(inProgressCount)
                .pendingTickets(pendingCount)
                .resolvedTickets(resolvedCount)
                .closedTickets(closedCount)
                .unassignedTickets(unassignedCount)
                .slaBreachedTickets(slaBreachedCount)
                .slaApproachingTickets(slaApproachingCount)
                .activeEscalationsCount(activeEscalationsCount)
                .criticalPriorityUnresolvedCount(criticalUnresolved)
                .highPriorityUnresolvedCount(highUnresolved)
                .totalQueuesCount(queues != null ? queues.size() : 0)
                .totalTeamsCount(teams != null ? teams.size() : 0)
                .totalDepartmentsCount(departments != null ? departments.size() : 0)
                .totalActiveAgents(activeAgentIds.size())
                .calculatedAt(Instant.now())
                .scopeType(isGlobal(companyScope) ? "GLOBAL" : "TENANT")
                .scopeId(companyScope)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TeamOperationalSummaryDto> getTeamsOverview(String departmentId, String companyScope) {
        List<SupportTeamDto> teams = teamService.getTeams(null, null, null);
        if (departmentId != null && !departmentId.isBlank()) {
            teams = teams.stream()
                    .filter(t -> departmentId.equalsIgnoreCase(t.getDepartmentId()))
                    .collect(Collectors.toList());
        }

        List<TicketDto> tickets = getScopedTickets(companyScope);
        List<SlaBreachRecordDto> breaches = slaBreachService.listBreaches(null, BreachStatus.CONFIRMED, null, null, null, 0, 500);
        Set<String> breachedRefs = breaches.stream().map(SlaBreachRecordDto::getTicketReference).collect(Collectors.toSet());

        ManagerAlertThresholdDto thresholds = getEffectiveThreshold(companyScope);
        List<TicketSlaDeadlineDto> runningDeadlines = slaDeadlineService.listDeadlines(DeadlineStatus.RUNNING, null, companyScope, 0, 500);
        Set<String> approachingRefs = runningDeadlines.stream()
                .filter(d -> isApproachingBreach(d, thresholds.getBreachWarningPercentage()))
                .map(TicketSlaDeadlineDto::getTicketReference)
                .collect(Collectors.toSet());

        Map<String, String> deptNameMap = departmentService.listDepartments(null, null, null).stream()
                .collect(Collectors.toMap(SupportDepartmentDto::getDepartmentId, SupportDepartmentDto::getName, (a, b) -> a));

        List<TeamOperationalSummaryDto> summaries = new ArrayList<>();
        for (SupportTeamDto team : teams) {
            List<TicketDto> teamTickets = tickets.stream()
                    .filter(this::isActiveTicket)
                    .filter(t -> team.getTeamId().equalsIgnoreCase(t.getAssignedTeamId()))
                    .collect(Collectors.toList());

            long breachedCount = teamTickets.stream().filter(t -> breachedRefs.contains(t.getPublicReference())).count();
            long approachingCount = teamTickets.stream().filter(t -> approachingRefs.contains(t.getPublicReference())).count();
            long highPriorityCount = teamTickets.stream()
                    .filter(t -> "HIGH".equalsIgnoreCase(t.getPriority()) || "CRITICAL".equalsIgnoreCase(t.getPriority()) || "URGENT".equalsIgnoreCase(t.getPriority()))
                    .count();

            int memberCount = 0;
            try {
                var members = teamService.getTeamMembers(team.getTeamId(), "ACTIVE");
                memberCount = members != null ? members.size() : 0;
            } catch (Exception ex) {
                log.debug("Could not fetch members for team {}: {}", team.getTeamId(), ex.getMessage());
            }

            summaries.add(TeamOperationalSummaryDto.builder()
                    .teamId(team.getTeamId())
                    .teamName(team.getName())
                    .departmentId(team.getDepartmentId())
                    .departmentName(team.getDepartmentId() != null ? deptNameMap.getOrDefault(team.getDepartmentId(), team.getDepartmentId()) : "General")
                    .leadEmail(team.getManagerEmail())
                    .activeMemberCount(memberCount)
                    .assignedActiveTickets(teamTickets.size())
                    .assignedBreachedTickets(breachedCount)
                    .assignedApproachingTickets(approachingCount)
                    .assignedHighPriorityTickets(highPriorityCount)
                    .status(team.getStatus() != null ? team.getStatus() : "ACTIVE")
                    .build());
        }

        return summaries;
    }

    @Override
    @Transactional(readOnly = true)
    public List<QueueOperationalSummaryDto> getQueuesOverview(String departmentId, String companyScope) {
        List<SupportQueueDto> queues = queueService.getAllQueues(companyScope, null);
        if (departmentId != null && !departmentId.isBlank()) {
            queues = queues.stream()
                    .filter(q -> departmentId.equalsIgnoreCase(q.getDepartmentId()))
                    .collect(Collectors.toList());
        }

        List<TicketDto> tickets = getScopedTickets(companyScope);
        List<SlaBreachRecordDto> breaches = slaBreachService.listBreaches(null, BreachStatus.CONFIRMED, null, null, null, 0, 500);
        Set<String> breachedRefs = breaches.stream().map(SlaBreachRecordDto::getTicketReference).collect(Collectors.toSet());

        Map<String, String> deptNameMap = departmentService.listDepartments(null, null, null).stream()
                .collect(Collectors.toMap(SupportDepartmentDto::getDepartmentId, SupportDepartmentDto::getName, (a, b) -> a));
        Map<String, String> teamNameMap = teamService.getTeams(null, null, null).stream()
                .collect(Collectors.toMap(SupportTeamDto::getTeamId, SupportTeamDto::getName, (a, b) -> a));

        List<QueueOperationalSummaryDto> queueSummaries = new ArrayList<>();
        for (SupportQueueDto q : queues) {
            List<TicketDto> qTickets = tickets.stream()
                    .filter(this::isActiveTicket)
                    .filter(t -> q.getQueueId().equalsIgnoreCase(t.getAssignedQueueId()))
                    .collect(Collectors.toList());

            long unassigned = qTickets.stream().filter(t -> t.getAssignedAgentId() == null).count();
            long breached = qTickets.stream().filter(t -> breachedRefs.contains(t.getPublicReference())).count();

            Map<String, Long> priorityDist = qTickets.stream()
                    .collect(Collectors.groupingBy(
                            t -> t.getPriority() != null ? t.getPriority().toUpperCase() : "MEDIUM",
                            Collectors.counting()
                    ));

            queueSummaries.add(QueueOperationalSummaryDto.builder()
                    .queueId(q.getQueueId())
                    .queueName(q.getName())
                    .departmentId(q.getDepartmentId())
                    .departmentName(q.getDepartmentId() != null ? deptNameMap.getOrDefault(q.getDepartmentId(), q.getDepartmentId()) : "General")
                    .teamId(q.getTeamId())
                    .teamName(q.getTeamId() != null ? teamNameMap.getOrDefault(q.getTeamId(), q.getTeamId()) : "General Support")
                    .specialistRoleRequirement(q.getSpecialistRoleRequirement())
                    .backlogCount(qTickets.size())
                    .unassignedCount(unassigned)
                    .activeCount(qTickets.size())
                    .breachedCount(breached)
                    .enabled(q.isEnabled())
                    .priorityDistribution(priorityDist)
                    .build());
        }

        return queueSummaries;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ManagerAttentionItemDto> getAttentionItems(String departmentId, String priority, AttentionItemType itemType, String companyScope) {
        List<TicketDto> tickets = getScopedTickets(companyScope);
        Map<String, TicketDto> ticketMap = tickets.stream()
                .collect(Collectors.toMap(TicketDto::getPublicReference, t -> t, (a, b) -> a));

        List<ManagerAttentionItemDto> items = new ArrayList<>();
        ManagerAlertThresholdDto thresholds = getEffectiveThreshold(companyScope);

        // 1. SLA Breaches (CRITICAL)
        if (itemType == null || itemType == AttentionItemType.SLA_BREACH) {
            List<SlaBreachRecordDto> breaches = slaBreachService.listBreaches(null, BreachStatus.CONFIRMED, null, null, null, 0, 500);
            for (SlaBreachRecordDto b : breaches) {
                TicketDto t = ticketMap.get(b.getTicketReference());
                if (t != null && isActiveTicket(t)) {
                    items.add(ManagerAttentionItemDto.builder()
                            .itemId("ATTN-BREACH-" + b.getId())
                            .itemType(AttentionItemType.SLA_BREACH)
                            .ticketReference(t.getPublicReference())
                            .ticketSubject(t.getSubject())
                            .priority(t.getPriority())
                            .status(t.getStatus())
                            .queueId(t.getAssignedQueueId())
                            .queueName(t.getAssignedQueueName())
                            .assignedTeamId(t.getAssignedTeamId())
                            .assignedTeamName(t.getAssignedTeamName())
                            .assignedAgentId(t.getAssignedAgentId())
                            .assignedAgentName(t.getAssignedAgentName())
                            .assignedAgentEmail(t.getAssignedAgentEmail())
                            .deadline(b.getDeadline())
                            .timeRemainingMinutes(-b.getOverdueMinutes())
                            .reason(b.getBreachReason() != null ? b.getBreachReason().name() : "SLA commitment exceeded")
                            .severity("CRITICAL")
                            .detectedAt(b.getBreachConfirmedAt() != null ? b.getBreachConfirmedAt() : b.getCreatedAt())
                            .build());
                }
            }
        }

        // 2. Active Escalations (CRITICAL)
        if (itemType == null || itemType == AttentionItemType.ACTIVE_ESCALATION) {
            List<EscalationInstanceDto> escalations = escalationService.listEscalations(null, null, 0, 500);
            for (EscalationInstanceDto e : escalations) {
                if (isActiveEscalation(e.getStatus())) {
                    TicketDto t = ticketMap.get(e.getTicketReference());
                    if (t != null && isActiveTicket(t)) {
                        items.add(ManagerAttentionItemDto.builder()
                                .itemId("ATTN-ESC-" + e.getId())
                                .itemType(AttentionItemType.ACTIVE_ESCALATION)
                                .ticketReference(t.getPublicReference())
                                .ticketSubject(t.getSubject())
                                .priority(t.getPriority())
                                .status(t.getStatus())
                                .queueId(t.getAssignedQueueId())
                                .queueName(t.getAssignedQueueName())
                                .assignedTeamId(t.getAssignedTeamId())
                                .assignedTeamName(t.getAssignedTeamName())
                                .assignedAgentId(t.getAssignedAgentId())
                                .assignedAgentName(t.getAssignedAgentName())
                                .assignedAgentEmail(t.getAssignedAgentEmail())
                                .deadline(e.getAcknowledgementDeadline())
                                .timeRemainingMinutes(calculateMinutesRemaining(e.getAcknowledgementDeadline()))
                                .reason("Level " + e.getCurrentLevelNumber() + " Escalation: " + (e.getTriggerReason() != null ? e.getTriggerReason() : e.getTriggerType()))
                                .severity("CRITICAL")
                                .detectedAt(e.getAcknowledgedAt() != null ? e.getAcknowledgedAt() : Instant.now())
                                .build());
                    }
                }
            }
        }

        // 3. Approaching SLA Deadlines (HIGH)
        if (itemType == null || itemType == AttentionItemType.SLA_APPROACHING) {
            List<TicketSlaDeadlineDto> runningDeadlines = slaDeadlineService.listDeadlines(DeadlineStatus.RUNNING, null, companyScope, 0, 500);
            for (TicketSlaDeadlineDto d : runningDeadlines) {
                if (isApproachingBreach(d, thresholds.getBreachWarningPercentage())) {
                    TicketDto t = ticketMap.get(d.getTicketReference());
                    if (t != null && isActiveTicket(t)) {
                        items.add(ManagerAttentionItemDto.builder()
                                .itemId("ATTN-APPROACH-" + d.getId())
                                .itemType(AttentionItemType.SLA_APPROACHING)
                                .ticketReference(t.getPublicReference())
                                .ticketSubject(t.getSubject())
                                .priority(t.getPriority())
                                .status(t.getStatus())
                                .queueId(t.getAssignedQueueId())
                                .queueName(t.getAssignedQueueName())
                                .assignedTeamId(t.getAssignedTeamId())
                                .assignedTeamName(t.getAssignedTeamName())
                                .assignedAgentId(t.getAssignedAgentId())
                                .assignedAgentName(t.getAssignedAgentName())
                                .assignedAgentEmail(t.getAssignedAgentEmail())
                                .deadline(d.getCalculatedDeadline())
                                .timeRemainingMinutes(d.getRemainingBusinessMinutes())
                                .reason("SLA commitment at " + thresholds.getBreachWarningPercentage() + "%+ elapsed (" + d.getRemainingBusinessMinutes() + " mins remaining)")
                                .severity("HIGH")
                                .detectedAt(d.getCreatedAt())
                                .build());
                    }
                }
            }
        }

        // 4. Critical Unresolved Tickets (HIGH)
        if (itemType == null || itemType == AttentionItemType.CRITICAL_UNRESOLVED) {
            for (TicketDto t : tickets) {
                if (isActiveTicket(t) && ("CRITICAL".equalsIgnoreCase(t.getPriority()) || "URGENT".equalsIgnoreCase(t.getPriority()))) {
                    boolean alreadyBreachedOrEscalated = items.stream()
                            .anyMatch(i -> i.getTicketReference().equalsIgnoreCase(t.getPublicReference()) &&
                                    (i.getItemType() == AttentionItemType.SLA_BREACH || i.getItemType() == AttentionItemType.ACTIVE_ESCALATION));
                    if (!alreadyBreachedOrEscalated) {
                        items.add(ManagerAttentionItemDto.builder()
                                .itemId("ATTN-CRIT-" + t.getPublicReference())
                                .itemType(AttentionItemType.CRITICAL_UNRESOLVED)
                                .ticketReference(t.getPublicReference())
                                .ticketSubject(t.getSubject())
                                .priority(t.getPriority())
                                .status(t.getStatus())
                                .queueId(t.getAssignedQueueId())
                                .queueName(t.getAssignedQueueName())
                                .assignedTeamId(t.getAssignedTeamId())
                                .assignedTeamName(t.getAssignedTeamName())
                                .assignedAgentId(t.getAssignedAgentId())
                                .assignedAgentName(t.getAssignedAgentName())
                                .assignedAgentEmail(t.getAssignedAgentEmail())
                                .timeRemainingMinutes(null)
                                .reason("High-impact priority ticket in progress")
                                .severity("HIGH")
                                .detectedAt(t.getCreatedAt())
                                .build());
                    }
                }
            }
        }

        // 5. Unassigned Backlog (MEDIUM)
        if (itemType == null || itemType == AttentionItemType.UNASSIGNED_BACKLOG) {
            for (TicketDto t : tickets) {
                if (isActiveTicket(t) && t.getAssignedAgentId() == null) {
                    boolean alreadyCovered = items.stream()
                            .anyMatch(i -> i.getTicketReference().equalsIgnoreCase(t.getPublicReference()));
                    if (!alreadyCovered) {
                        items.add(ManagerAttentionItemDto.builder()
                                .itemId("ATTN-UNASSIGNED-" + t.getPublicReference())
                                .itemType(AttentionItemType.UNASSIGNED_BACKLOG)
                                .ticketReference(t.getPublicReference())
                                .ticketSubject(t.getSubject())
                                .priority(t.getPriority())
                                .status(t.getStatus())
                                .queueId(t.getAssignedQueueId())
                                .queueName(t.getAssignedQueueName())
                                .assignedTeamId(t.getAssignedTeamId())
                                .assignedTeamName(t.getAssignedTeamName())
                                .assignedAgentId(null)
                                .assignedAgentName(null)
                                .assignedAgentEmail(null)
                                .timeRemainingMinutes(null)
                                .reason("Unassigned ticket awaiting agent intake")
                                .severity("MEDIUM")
                                .detectedAt(t.getCreatedAt())
                                .build());
                    }
                }
            }
        }

        // Filter by Priority
        if (priority != null && !priority.isBlank()) {
            items = items.stream()
                    .filter(i -> priority.equalsIgnoreCase(i.getPriority()))
                    .collect(Collectors.toList());
        }

        // Sort items: CRITICAL first, then HIGH, then MEDIUM; secondary sort by detectedAt desc
        items.sort(Comparator
                .comparingInt((ManagerAttentionItemDto i) -> severityRank(i.getSeverity()))
                .thenComparing((ManagerAttentionItemDto i) -> i.getDetectedAt() != null ? i.getDetectedAt() : Instant.EPOCH, Comparator.reverseOrder()));

        return items;
    }

    @Override
    @Transactional(readOnly = true)
    public List<OperationalActivityEventDto> getRecentOperationalActivity(int limit, String companyScope) {
        List<TicketDto> tickets = getScopedTickets(companyScope);
        List<OperationalActivityEventDto> events = new ArrayList<>();

        for (TicketDto t : tickets) {
            try {
                var audits = ticketService.getAudits(t.getPublicReference(), null, companyScope);
                if (audits != null) {
                    for (var a : audits) {
                        events.add(OperationalActivityEventDto.builder()
                                .eventId("ACT-" + (a.getAuditId() != null ? a.getAuditId() : UUID.randomUUID().toString().substring(0, 8)))
                                .ticketReference(t.getPublicReference())
                                .eventType(a.getAction() != null ? a.getAction() : "TICKET_MUTATION")
                                .summary("Ticket " + t.getPublicReference() + ": " + (a.getAction() != null ? a.getAction() : "Updated"))
                                .details(a.getDetails() != null ? a.getDetails() : (a.getOutcome() != null ? a.getOutcome() : "Ticket activity updated"))
                                .actorEmail(a.getActorEmail())
                                .actorName(a.getActorEmail())
                                .timestamp(a.getTimestamp() != null ? a.getTimestamp() : Instant.now())
                                .severity(determineActivitySeverity(a.getAction()))
                                .build());
                    }
                }
            } catch (Exception ex) {
                log.debug("Error retrieving audits for ticket {}: {}", t.getPublicReference(), ex.getMessage());
            }
        }

        // Add Escalations into activity feed
        try {
            List<EscalationInstanceDto> escalations = escalationService.listEscalations(null, null, 0, 50);
            for (EscalationInstanceDto e : escalations) {
                if (tickets.stream().anyMatch(t -> t.getPublicReference().equalsIgnoreCase(e.getTicketReference()))) {
                    events.add(OperationalActivityEventDto.builder()
                            .eventId("ACT-ESC-" + e.getId())
                            .ticketReference(e.getTicketReference())
                            .eventType("ESCALATION_" + e.getStatus())
                            .summary("Ticket " + e.getTicketReference() + " escalated to Level " + e.getCurrentLevelNumber())
                            .details(e.getTriggerReason() != null ? e.getTriggerReason() : "Trigger type: " + e.getTriggerType())
                            .actorEmail(e.getInitiatedBy() != null ? e.getInitiatedBy() : "system")
                            .actorName(e.getInitiatedBy() != null ? e.getInitiatedBy() : "System Automation")
                            .timestamp(e.getAcknowledgedAt() != null ? e.getAcknowledgedAt() : Instant.now())
                            .severity("CRITICAL")
                            .build());
                }
            }
        } catch (Exception ex) {
            log.debug("Error adding escalations to activity feed: {}", ex.getMessage());
        }

        events.sort(Comparator.comparing(OperationalActivityEventDto::getTimestamp, Comparator.nullsLast(Comparator.reverseOrder())));
        int max = limit > 0 ? limit : 20;
        return events.stream().limit(max).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ManagerAlertThresholdDto getAlertThresholds(String scopeType, String scopeId) {
        String effectiveScopeType = (scopeType == null || scopeType.isBlank()) ? "GLOBAL" : scopeType.toUpperCase();
        String effectiveScopeId = (scopeId == null || scopeId.isBlank()) ? "GLOBAL" : scopeId;

        return thresholdRepository.findByScopeTypeAndScopeId(effectiveScopeType, effectiveScopeId)
                .map(this::mapToThresholdDto)
                .orElseGet(() -> thresholdRepository.findFirstByScopeTypeOrderByCreatedAtAsc("GLOBAL")
                        .map(this::mapToThresholdDto)
                        .orElseGet(this::createDefaultThresholdDto));
    }

    @Override
    @Transactional
    public ManagerAlertThresholdDto updateAlertThresholds(String scopeType, String scopeId, UpdateManagerThresholdRequest request, String actingAdmin) {
        String effectiveScopeType = (scopeType == null || scopeType.isBlank()) ? "GLOBAL" : scopeType.toUpperCase();
        String effectiveScopeId = (scopeId == null || scopeId.isBlank()) ? "GLOBAL" : scopeId;

        SupportManagerAlertThresholdEntity entity = thresholdRepository.findByScopeTypeAndScopeId(effectiveScopeType, effectiveScopeId)
                .orElseGet(() -> SupportManagerAlertThresholdEntity.builder()
                        .thresholdId("THRESH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .scopeType(effectiveScopeType)
                        .scopeId(effectiveScopeId)
                        .createdBy(actingAdmin)
                        .build());

        if (request.getMaxUnassignedMinutes() != null) {
            entity.setMaxUnassignedMinutes(request.getMaxUnassignedMinutes());
        }
        if (request.getBreachWarningPercentage() != null) {
            entity.setBreachWarningPercentage(request.getBreachWarningPercentage());
        }
        if (request.getBacklogWarningThreshold() != null) {
            entity.setBacklogWarningThreshold(request.getBacklogWarningThreshold());
        }
        if (request.getCriticalResolutionMinutes() != null) {
            entity.setCriticalResolutionMinutes(request.getCriticalResolutionMinutes());
        }
        entity.setUpdatedBy(actingAdmin);

        SupportManagerAlertThresholdEntity saved = thresholdRepository.save(entity);
        log.info("Manager operational alert threshold updated for {}/{} by {}", effectiveScopeType, effectiveScopeId, actingAdmin);
        return mapToThresholdDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ManagerSavedViewDto> getSavedViews(Long managerUserId) {
        if (managerUserId == null) return Collections.emptyList();
        return savedViewRepository.findByManagerUserIdOrderByCreatedAtDesc(managerUserId).stream()
                .map(this::mapToSavedViewDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ManagerSavedViewDto createSavedView(Long managerUserId, CreateManagerSavedViewRequest request) {
        boolean isDefault = Boolean.TRUE.equals(request.getIsDefault());
        if (isDefault) {
            savedViewRepository.findByManagerUserIdAndIsDefaultTrue(managerUserId)
                    .ifPresent(existing -> {
                        existing.setDefault(false);
                        savedViewRepository.save(existing);
                    });
        }

        SupportManagerSavedViewEntity entity = SupportManagerSavedViewEntity.builder()
                .viewId("VIEW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .managerUserId(managerUserId)
                .viewName(request.getViewName())
                .departmentFilter(request.getDepartmentFilter())
                .queueFilter(request.getQueueFilter())
                .priorityFilter(request.getPriorityFilter())
                .isDefault(isDefault)
                .build();

        SupportManagerSavedViewEntity saved = savedViewRepository.save(entity);
        return mapToSavedViewDto(saved);
    }

    @Override
    @Transactional
    public void deleteSavedView(String viewId, Long managerUserId) {
        savedViewRepository.findByViewId(viewId).ifPresent(v -> {
            if (v.getManagerUserId().equals(managerUserId)) {
                savedViewRepository.delete(v);
            }
        });
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private List<TicketDto> getScopedTickets(String companyScope) {
        List<TicketDto> allTickets = ticketService.getAllTickets();
        if (allTickets == null) return Collections.emptyList();
        if (isGlobal(companyScope)) {
            return allTickets;
        }
        return allTickets.stream()
                .filter(t -> t.getCompanyId() != null && t.getCompanyId().equalsIgnoreCase(companyScope))
                .collect(Collectors.toList());
    }

    private boolean isGlobal(String scope) {
        return scope == null || scope.isBlank() || "GLOBAL".equalsIgnoreCase(scope);
    }

    private boolean isActiveTicket(TicketDto ticket) {
        if (ticket == null || ticket.getStatus() == null) return false;
        return !TERMINAL_STATUSES.contains(ticket.getStatus().toUpperCase());
    }

    private boolean isActiveEscalation(EscalationState state) {
        if (state == null) return false;
        return state != EscalationState.COMPLETED &&
                state != EscalationState.CANCELLED &&
                state != EscalationState.FAILED;
    }

    private boolean isApproachingBreach(TicketSlaDeadlineDto deadline, int warningPercentage) {
        if (deadline == null || deadline.getStatus() != DeadlineStatus.RUNNING) {
            return false;
        }
        if (deadline.getTargetMinutes() > 0) {
            double elapsedPct = ((double) deadline.getBusinessMinutesAccumulated() / deadline.getTargetMinutes()) * 100.0;
            if (elapsedPct >= warningPercentage) {
                return true;
            }
        }
        return deadline.getRemainingBusinessMinutes() <= 60 && deadline.getRemainingBusinessMinutes() > 0;
    }

    private Long calculateMinutesRemaining(Instant deadline) {
        if (deadline == null) return null;
        Instant now = Instant.now();
        if (now.isAfter(deadline)) {
            return -Duration.between(deadline, now).toMinutes();
        }
        return Duration.between(now, deadline).toMinutes();
    }

    private int severityRank(String severity) {
        if (severity == null) return 3;
        return switch (severity.toUpperCase()) {
            case "CRITICAL" -> 0;
            case "HIGH" -> 1;
            case "MEDIUM" -> 2;
            default -> 3;
        };
    }

    private String determineActivitySeverity(String action) {
        if (action == null) return "INFO";
        String upper = action.toUpperCase();
        if (upper.contains("BREACH") || upper.contains("ESCALAT") || upper.contains("CRITICAL")) {
            return "CRITICAL";
        }
        if (upper.contains("ASSIGN") || upper.contains("TRANSFER") || upper.contains("PRIORITY")) {
            return "WARNING";
        }
        return "INFO";
    }

    private ManagerAlertThresholdDto getEffectiveThreshold(String companyScope) {
        return getAlertThresholds(isGlobal(companyScope) ? "GLOBAL" : "TENANT", companyScope);
    }

    private ManagerAlertThresholdDto mapToThresholdDto(SupportManagerAlertThresholdEntity entity) {
        return ManagerAlertThresholdDto.builder()
                .thresholdId(entity.getThresholdId())
                .scopeType(entity.getScopeType())
                .scopeId(entity.getScopeId())
                .maxUnassignedMinutes(entity.getMaxUnassignedMinutes())
                .breachWarningPercentage(entity.getBreachWarningPercentage())
                .backlogWarningThreshold(entity.getBacklogWarningThreshold())
                .criticalResolutionMinutes(entity.getCriticalResolutionMinutes())
                .updatedBy(entity.getUpdatedBy())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private ManagerAlertThresholdDto createDefaultThresholdDto() {
        return ManagerAlertThresholdDto.builder()
                .thresholdId("THRESH-GLOBAL-DEFAULT")
                .scopeType("GLOBAL")
                .scopeId("GLOBAL")
                .maxUnassignedMinutes(30)
                .breachWarningPercentage(75)
                .backlogWarningThreshold(25)
                .criticalResolutionMinutes(120)
                .updatedBy("SYSTEM_BOOTSTRAP")
                .build();
    }

    private ManagerSavedViewDto mapToSavedViewDto(SupportManagerSavedViewEntity entity) {
        return ManagerSavedViewDto.builder()
                .viewId(entity.getViewId())
                .managerUserId(entity.getManagerUserId())
                .viewName(entity.getViewName())
                .departmentFilter(entity.getDepartmentFilter())
                .queueFilter(entity.getQueueFilter())
                .priorityFilter(entity.getPriorityFilter())
                .isDefault(entity.isDefault())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
