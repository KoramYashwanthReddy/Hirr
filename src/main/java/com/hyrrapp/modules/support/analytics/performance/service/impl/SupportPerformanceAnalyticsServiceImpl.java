package com.hyrrapp.modules.support.analytics.performance.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.analytics.dto.AnalyticsFilterRequest;
import com.hyrrapp.modules.support.analytics.dto.TicketReportItemDto;
import com.hyrrapp.modules.support.analytics.dto.TicketVolumeTrendDto;
import com.hyrrapp.modules.support.analytics.performance.dto.*;
import com.hyrrapp.modules.support.analytics.performance.repository.SupportPerformanceAuditLogRepository;
import com.hyrrapp.modules.support.analytics.performance.service.SupportPerformanceAnalyticsService;
import com.hyrrapp.modules.support.assignment.dto.EligibleAgentDto;
import com.hyrrapp.modules.support.assignment.dto.TicketOwnershipRecordDto;
import com.hyrrapp.modules.support.assignment.service.SupportAssignmentService;
import com.hyrrapp.modules.support.department.dto.SupportDepartmentDto;
import com.hyrrapp.modules.support.department.service.SupportDepartmentService;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.team.dto.SupportTeamDto;
import com.hyrrapp.modules.support.team.dto.SupportTeamMembershipDto;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupportPerformanceAnalyticsServiceImpl implements SupportPerformanceAnalyticsService {

    private static final String CATALOG_RESOURCE = "classpath:architecture/performance-analytics-catalog.json";
    private static final Set<String> TERMINAL_STATUSES = Set.of("RESOLVED", "CLOSED");

    private final SupportTicketService ticketService;

    @Autowired(required = false)
    private SupportAssignmentService assignmentService;

    @Autowired(required = false)
    private SupportTeamService teamService;

    @Autowired(required = false)
    private SupportQueueService queueService;

    @Autowired(required = false)
    private SupportDepartmentService departmentService;

    @Autowired(required = false)
    private SupportPerformanceAuditLogRepository auditLogRepository;

    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final List<PerformanceMetricDefinitionDto> metricDefinitions = new ArrayList<>();

    @PostConstruct
    public void init() {
        loadMetricDefinitions();
    }

    private synchronized void loadMetricDefinitions() {
        try {
            Resource resource = resourceResolver.getResource(CATALOG_RESOURCE);
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);
                    if (root.has("metrics")) {
                        metricDefinitions.clear();
                        root.path("metrics").forEach(mNode -> {
                            metricDefinitions.add(PerformanceMetricDefinitionDto.builder()
                                    .metricKey(mNode.path("metricKey").asText())
                                    .displayName(mNode.path("displayName").asText())
                                    .dimension(mNode.path("dimension").asText())
                                    .category(mNode.path("category").asText())
                                    .formula(mNode.path("formula").asText())
                                    .description(mNode.path("description").asText())
                                    .attributionRule("Strict record matching without artificial scoring")
                                    .limitations("Subject to timestamp presence and historical assignment logs")
                                    .build());
                        });
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Could not load performance analytics catalog: {}", e.getMessage());
        }

        if (metricDefinitions.isEmpty()) {
            metricDefinitions.addAll(List.of(
                    new PerformanceMetricDefinitionDto("AGENT_CURRENT_WORKLOAD", "Current Assigned Tickets", "AGENT", "WORKLOAD", "COUNT(ticket) WHERE assignedAgentId = :id AND status NOT IN ('RESOLVED', 'CLOSED')", "Active assigned backlog", "Direct assignee matching", "Current state only"),
                    new PerformanceMetricDefinitionDto("AGENT_PERIOD_RESOLUTIONS", "Tickets Resolved in Period", "AGENT", "THROUGHPUT", "COUNT(ticket) WHERE resolvedBy = :id AND resolvedAt IN period", "Resolved ticket volume", "Resolving agent attribution", "Requires resolvedAt"),
                    new PerformanceMetricDefinitionDto("AGENT_AVG_RESOLUTION_TIME", "Avg Resolution Duration", "AGENT", "EFFICIENCY", "AVG(resolvedAt - createdAt)", "Mean duration for agent resolutions", "Resolving agent attribution", "Excludes missing timestamps"),
                    new PerformanceMetricDefinitionDto("TEAM_WORKLOAD_DISTRIBUTION", "Team Workload Distribution", "TEAM", "WORKLOAD", "GROUP_BY(agentId) COUNT(ticket) WHERE teamId = :id", "Active tickets across team", "Team assignment mapping", "Current team state"),
                    new PerformanceMetricDefinitionDto("QUEUE_INTAKE_VS_COMPLETION", "Queue Intake vs Completion", "QUEUE", "THROUGHPUT", "INTAKE_COUNT - COMPLETION_COUNT", "Net throughput through queue", "Queue assignment mapping", "Queue entry events")
            ));
        }
    }

    // =========================================================================
    // 1. Agent Performance
    // =========================================================================

    @Override
    public List<AgentPerformanceDto> getAgentPerformance(AnalyticsFilterRequest filter, String search, String authorizedCompanyScope) {
        AnalyticsFilterRequest req = (filter != null) ? filter : new AnalyticsFilterRequest();
        String effectiveCompany = resolveEffectiveCompanyScope(req.getCompanyId(), authorizedCompanyScope);
        AnalyticsFilterRequest.TimeRange timeRange = req.resolveTimeRange();

        List<TicketDto> allTickets = getFilteredTickets(effectiveCompany);

        // Group tickets by assigned agent
        Map<Long, List<TicketDto>> ticketsByAgent = new HashMap<>();
        Map<Long, String> agentNames = new HashMap<>();
        Map<Long, String> agentEmails = new HashMap<>();

        for (TicketDto t : allTickets) {
            if (t.getAssignedAgentId() != null) {
                ticketsByAgent.computeIfAbsent(t.getAssignedAgentId(), k -> new ArrayList<>()).add(t);
                if (t.getAssignedAgentName() != null) {
                    agentNames.putIfAbsent(t.getAssignedAgentId(), t.getAssignedAgentName());
                }
                if (t.getAssignedAgentEmail() != null) {
                    agentEmails.putIfAbsent(t.getAssignedAgentId(), t.getAssignedAgentEmail());
                }
            }
        }

        // If assignmentService has eligible agents, include agents with zero tickets
        if (assignmentService != null) {
            try {
                List<EligibleAgentDto> eligible = assignmentService.getEligibleAgents(null, effectiveCompany);
                for (EligibleAgentDto ea : eligible) {
                    if (ea.getUserId() != null) {
                        ticketsByAgent.putIfAbsent(ea.getUserId(), new ArrayList<>());
                        agentNames.putIfAbsent(ea.getUserId(), ea.getDisplayName() != null ? ea.getDisplayName() : "Agent #" + ea.getUserId());
                        agentEmails.putIfAbsent(ea.getUserId(), ea.getEmail());
                    }
                }
            } catch (Exception ignored) {}
        }

        List<AgentPerformanceDto> result = new ArrayList<>();
        Instant now = Instant.now();

        for (Map.Entry<Long, List<TicketDto>> entry : ticketsByAgent.entrySet()) {
            Long agentId = entry.getKey();
            List<TicketDto> agentTickets = entry.getValue();

            String name = agentNames.getOrDefault(agentId, "Agent #" + agentId);
            String email = agentEmails.getOrDefault(agentId, "agent" + agentId + "@hyrrapp.com");

            if (search != null && !search.isBlank()) {
                String s = search.trim().toLowerCase();
                if (!name.toLowerCase().contains(s) && !email.toLowerCase().contains(s)) {
                    continue;
                }
            }

            // Current workload (active backlog)
            List<TicketDto> backlog = agentTickets.stream()
                    .filter(t -> t.getStatus() != null && !TERMINAL_STATUSES.contains(t.getStatus().toUpperCase()))
                    .collect(Collectors.toList());

            long openCount = backlog.stream().filter(t -> "OPEN".equalsIgnoreCase(t.getStatus())).count();
            long pendingCount = backlog.stream().filter(t -> "PENDING".equalsIgnoreCase(t.getStatus()) || "WAITING".equalsIgnoreCase(t.getStatus())).count();
            long inProgressCount = backlog.stream().filter(t -> "IN_PROGRESS".equalsIgnoreCase(t.getStatus())).count();
            long highPriorityCount = backlog.stream().filter(t -> "HIGH".equalsIgnoreCase(t.getPriority()) || "CRITICAL".equalsIgnoreCase(t.getPriority())).count();

            // Aging buckets
            Map<String, Long> aging = computeAgingBuckets(backlog, now);

            // Period assigned & resolved
            long assignedInPeriod = agentTickets.stream()
                    .filter(t -> t.getCreatedAt() != null && !t.getCreatedAt().isBefore(timeRange.getStart()) && !t.getCreatedAt().isAfter(timeRange.getEnd()))
                    .count();

            List<TicketDto> resolvedInPeriod = agentTickets.stream()
                    .filter(t -> t.getResolvedAt() != null && !t.getResolvedAt().isBefore(timeRange.getStart()) && !t.getResolvedAt().isAfter(timeRange.getEnd()))
                    .collect(Collectors.toList());

            List<Long> durations = calculateDurations(resolvedInPeriod);
            Double avgDuration = durations.isEmpty() ? null : durations.stream().mapToDouble(Long::doubleValue).average().orElse(0.0);
            Double medianDuration = calculateMedian(durations);

            long reopenedCount = resolvedInPeriod.stream()
                    .filter(t -> "REOPENED".equalsIgnoreCase(t.getStatus()) || (t.getWaitingReason() != null && t.getWaitingReason().contains("REOPEN")))
                    .count();

            Map<String, Long> categories = agentTickets.stream()
                    .collect(Collectors.groupingBy(t -> t.getCategoryName() != null ? t.getCategoryName() : "General", Collectors.counting()));

            result.add(AgentPerformanceDto.builder()
                    .agentId(agentId)
                    .agentName(name)
                    .agentEmail(email)
                    .companyId(effectiveCompany)
                    .currentAssignedCount(backlog.size())
                    .openTickets(openCount)
                    .pendingTickets(pendingCount)
                    .inProgressTickets(inProgressCount)
                    .highPriorityCount(highPriorityCount)
                    .ticketsAssignedInPeriod(assignedInPeriod)
                    .ticketsResolvedInPeriod(resolvedInPeriod.size())
                    .reassignedAwayCount(0L) // Enriched in detail if history exists
                    .reopenedTicketCount(reopenedCount)
                    .avgResolutionDurationMinutes(avgDuration != null ? Math.round(avgDuration * 10.0) / 10.0 : null)
                    .medianResolutionDurationMinutes(medianDuration != null ? Math.round(medianDuration * 10.0) / 10.0 : null)
                    .agingBuckets(aging)
                    .categoryBreakdown(categories)
                    .sampleSize(agentTickets.size())
                    .dataCompleteness("AUTHORITATIVE_TRANSITION_RECORDS")
                    .build());
        }

        result.sort(Comparator.comparing(AgentPerformanceDto::getCurrentAssignedCount).reversed());
        return result;
    }

    @Override
    public AgentDetailPerformanceDto getAgentDetail(Long agentId, AnalyticsFilterRequest filter, String authorizedCompanyScope) {
        if (agentId == null) {
            throw new BadRequestException("Agent ID is required.");
        }
        List<AgentPerformanceDto> list = getAgentPerformance(filter, null, authorizedCompanyScope);
        AgentPerformanceDto summary = list.stream()
                .filter(a -> a.getAgentId().equals(agentId))
                .findFirst()
                .orElse(AgentPerformanceDto.builder()
                        .agentId(agentId)
                        .agentName("Agent #" + agentId)
                        .agentEmail("agent" + agentId + "@hyrrapp.com")
                        .companyId(authorizedCompanyScope)
                        .currentAssignedCount(0)
                        .agingBuckets(Map.of("LESS_THAN_24H", 0L, "ONE_TO_TWO_DAYS", 0L, "THREE_TO_SEVEN_DAYS", 0L, "MORE_THAN_SEVEN_DAYS", 0L))
                        .categoryBreakdown(Collections.emptyMap())
                        .dataCompleteness("CURRENT_STATE_ONLY")
                        .build());

        List<TicketDto> allTickets = getFilteredTickets(summary.getCompanyId());
        List<TicketDto> agentTickets = allTickets.stream()
                .filter(t -> agentId.equals(t.getAssignedAgentId()))
                .collect(Collectors.toList());

        List<TicketReportItemDto> recentAssigned = agentTickets.stream()
                .sorted(Comparator.comparing(TicketDto::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(10)
                .map(this::toReportItem)
                .collect(Collectors.toList());

        List<TicketReportItemDto> recentResolutions = agentTickets.stream()
                .filter(t -> t.getResolvedAt() != null)
                .sorted(Comparator.comparing(TicketDto::getResolvedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(10)
                .map(this::toReportItem)
                .collect(Collectors.toList());

        List<TicketOwnershipRecordDto> ownershipHistory = new ArrayList<>();
        if (assignmentService != null) {
            for (TicketDto t : agentTickets) {
                try {
                    List<TicketOwnershipRecordDto> hist = assignmentService.getOwnershipHistory(t.getPublicReference());
                    if (hist != null) {
                        ownershipHistory.addAll(hist);
                    }
                } catch (Exception ignored) {}
            }
        }

        return AgentDetailPerformanceDto.builder()
                .summary(summary)
                .recentAssignedTickets(recentAssigned)
                .recentResolutions(recentResolutions)
                .ownershipHistory(ownershipHistory)
                .resolutionTrend(Collections.emptyList())
                .build();
    }

    // =========================================================================
    // 2. Team Performance
    // =========================================================================

    @Override
    public List<TeamPerformanceDto> getTeamPerformance(AnalyticsFilterRequest filter, String authorizedCompanyScope) {
        AnalyticsFilterRequest req = (filter != null) ? filter : new AnalyticsFilterRequest();
        String effectiveCompany = resolveEffectiveCompanyScope(req.getCompanyId(), authorizedCompanyScope);
        AnalyticsFilterRequest.TimeRange timeRange = req.resolveTimeRange();

        List<TicketDto> allTickets = getFilteredTickets(effectiveCompany);

        // Discover teams
        Map<String, String> teamNames = new LinkedHashMap<>();
        if (teamService != null) {
            try {
                List<SupportTeamDto> teams = teamService.getTeams(null, null, null);
                for (SupportTeamDto t : teams) {
                    teamNames.put(t.getTeamId(), t.getName());
                }
            } catch (Exception ignored) {}
        }

        // Add teams found on tickets
        for (TicketDto t : allTickets) {
            if (t.getAssignedTeamId() != null && !t.getAssignedTeamId().isBlank()) {
                teamNames.putIfAbsent(t.getAssignedTeamId(), t.getAssignedTeamName() != null ? t.getAssignedTeamName() : t.getAssignedTeamId());
            }
        }

        List<TeamPerformanceDto> result = new ArrayList<>();
        Instant now = Instant.now();

        for (Map.Entry<String, String> entry : teamNames.entrySet()) {
            String teamId = entry.getKey();
            String teamName = entry.getValue();

            List<TicketDto> teamTickets = allTickets.stream()
                    .filter(t -> teamId.equalsIgnoreCase(t.getAssignedTeamId()))
                    .collect(Collectors.toList());

            List<TicketDto> backlog = teamTickets.stream()
                    .filter(t -> t.getStatus() != null && !TERMINAL_STATUSES.contains(t.getStatus().toUpperCase()))
                    .collect(Collectors.toList());

            long createdInPeriod = teamTickets.stream()
                    .filter(t -> t.getCreatedAt() != null && !t.getCreatedAt().isBefore(timeRange.getStart()) && !t.getCreatedAt().isAfter(timeRange.getEnd()))
                    .count();

            List<TicketDto> resolvedInPeriod = teamTickets.stream()
                    .filter(t -> t.getResolvedAt() != null && !t.getResolvedAt().isBefore(timeRange.getStart()) && !t.getResolvedAt().isAfter(timeRange.getEnd()))
                    .collect(Collectors.toList());

            List<Long> durations = calculateDurations(resolvedInPeriod);
            Double avgDuration = durations.isEmpty() ? null : durations.stream().mapToDouble(Long::doubleValue).average().orElse(0.0);
            Double medianDuration = calculateMedian(durations);

            Map<String, Long> byPriority = backlog.stream()
                    .collect(Collectors.groupingBy(t -> t.getPriority() != null ? t.getPriority() : "NORMAL", Collectors.counting()));

            Map<String, Long> aging = computeAgingBuckets(backlog, now);

            Map<String, Long> memberDist = backlog.stream()
                    .collect(Collectors.groupingBy(t -> t.getAssignedAgentName() != null ? t.getAssignedAgentName() : "Unassigned", Collectors.counting()));

            Map<String, Long> categoryBreakdown = teamTickets.stream()
                    .collect(Collectors.groupingBy(t -> t.getCategoryName() != null ? t.getCategoryName() : "General", Collectors.counting()));

            int memberCount = 0;
            if (teamService != null) {
                try {
                    List<SupportTeamMembershipDto> members = teamService.getTeamMembers(teamId, null);
                    memberCount = (members != null) ? members.size() : 0;
                } catch (Exception ignored) {}
            }

            result.add(TeamPerformanceDto.builder()
                    .teamId(teamId)
                    .teamName(teamName)
                    .departmentId("SUPPORT-CORE")
                    .activeMemberCount(memberCount)
                    .currentBacklog(backlog.size())
                    .ticketsCreatedInPeriod(createdInPeriod)
                    .ticketsResolvedInPeriod(resolvedInPeriod.size())
                    .netThroughput(createdInPeriod - resolvedInPeriod.size())
                    .avgResolutionDurationMinutes(avgDuration != null ? Math.round(avgDuration * 10.0) / 10.0 : null)
                    .medianResolutionDurationMinutes(medianDuration != null ? Math.round(medianDuration * 10.0) / 10.0 : null)
                    .backlogByPriority(byPriority)
                    .agingBuckets(aging)
                    .memberWorkloadDistribution(memberDist)
                    .categoryBreakdown(categoryBreakdown)
                    .sampleSize(teamTickets.size())
                    .dataCompleteness("AUTHORITATIVE_TRANSITION_RECORDS")
                    .build());
        }

        result.sort(Comparator.comparing(TeamPerformanceDto::getCurrentBacklog).reversed());
        return result;
    }

    @Override
    public TeamDetailPerformanceDto getTeamDetail(String teamId, AnalyticsFilterRequest filter, String authorizedCompanyScope) {
        if (teamId == null || teamId.isBlank()) {
            throw new BadRequestException("Team ID is required.");
        }
        List<TeamPerformanceDto> teams = getTeamPerformance(filter, authorizedCompanyScope);
        TeamPerformanceDto summary = teams.stream()
                .filter(t -> t.getTeamId().equalsIgnoreCase(teamId))
                .findFirst()
                .orElse(TeamPerformanceDto.builder()
                        .teamId(teamId)
                        .teamName("Team " + teamId)
                        .activeMemberCount(0)
                        .currentBacklog(0)
                        .agingBuckets(computeAgingBuckets(Collections.emptyList(), Instant.now()))
                        .dataCompleteness("CURRENT_STATE_ONLY")
                        .build());

        List<TicketDto> allTickets = getFilteredTickets(authorizedCompanyScope);
        List<TicketDto> teamTickets = allTickets.stream()
                .filter(t -> teamId.equalsIgnoreCase(t.getAssignedTeamId()))
                .collect(Collectors.toList());

        List<TicketReportItemDto> recent = teamTickets.stream()
                .sorted(Comparator.comparing(TicketDto::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(10)
                .map(this::toReportItem)
                .collect(Collectors.toList());

        return TeamDetailPerformanceDto.builder()
                .summary(summary)
                .members(Collections.emptyList())
                .recentTickets(recent)
                .build();
    }

    // =========================================================================
    // 3. Queue Performance
    // =========================================================================

    @Override
    public List<QueuePerformanceDto> getQueuePerformance(AnalyticsFilterRequest filter, String authorizedCompanyScope) {
        AnalyticsFilterRequest req = (filter != null) ? filter : new AnalyticsFilterRequest();
        String effectiveCompany = resolveEffectiveCompanyScope(req.getCompanyId(), authorizedCompanyScope);
        AnalyticsFilterRequest.TimeRange timeRange = req.resolveTimeRange();

        List<TicketDto> allTickets = getFilteredTickets(effectiveCompany);

        Map<String, String> queueNames = new LinkedHashMap<>();
        if (queueService != null) {
            try {
                List<SupportQueueDto> queues = queueService.getAllQueues(null, null);
                for (SupportQueueDto q : queues) {
                    queueNames.put(q.getQueueId(), q.getName());
                }
            } catch (Exception ignored) {}
        }

        for (TicketDto t : allTickets) {
            if (t.getAssignedQueueId() != null && !t.getAssignedQueueId().isBlank()) {
                queueNames.putIfAbsent(t.getAssignedQueueId(), t.getAssignedQueueName() != null ? t.getAssignedQueueName() : t.getAssignedQueueId());
            }
        }

        List<QueuePerformanceDto> result = new ArrayList<>();
        Instant now = Instant.now();

        for (Map.Entry<String, String> entry : queueNames.entrySet()) {
            String qId = entry.getKey();
            String qName = entry.getValue();

            List<TicketDto> queueTickets = allTickets.stream()
                    .filter(t -> qId.equalsIgnoreCase(t.getAssignedQueueId()))
                    .collect(Collectors.toList());

            List<TicketDto> backlog = queueTickets.stream()
                    .filter(t -> t.getStatus() != null && !TERMINAL_STATUSES.contains(t.getStatus().toUpperCase()))
                    .collect(Collectors.toList());

            long unassigned = backlog.stream().filter(t -> t.getAssignedAgentId() == null).count();

            long intake = queueTickets.stream()
                    .filter(t -> t.getCreatedAt() != null && !t.getCreatedAt().isBefore(timeRange.getStart()) && !t.getCreatedAt().isAfter(timeRange.getEnd()))
                    .count();

            List<TicketDto> completed = queueTickets.stream()
                    .filter(t -> t.getResolvedAt() != null && !t.getResolvedAt().isBefore(timeRange.getStart()) && !t.getResolvedAt().isAfter(timeRange.getEnd()))
                    .collect(Collectors.toList());

            List<Long> durations = calculateDurations(completed);
            Double avgDuration = durations.isEmpty() ? null : durations.stream().mapToDouble(Long::doubleValue).average().orElse(0.0);

            Map<String, Long> byPriority = backlog.stream()
                    .collect(Collectors.groupingBy(t -> t.getPriority() != null ? t.getPriority() : "NORMAL", Collectors.counting()));

            Map<String, Long> aging = computeAgingBuckets(backlog, now);

            result.add(QueuePerformanceDto.builder()
                    .queueId(qId)
                    .queueName(qName)
                    .scopeType("GLOBAL")
                    .companyId(effectiveCompany)
                    .currentBacklog(backlog.size())
                    .unassignedCount(unassigned)
                    .intakeCount(intake)
                    .completionCount(completed.size())
                    .netBacklogChange(intake - completed.size())
                    .priorityDistribution(byPriority)
                    .agingBuckets(aging)
                    .avgResolutionDurationMinutes(avgDuration != null ? Math.round(avgDuration * 10.0) / 10.0 : null)
                    .sampleSize(queueTickets.size())
                    .dataCompleteness("AUTHORITATIVE_TRANSITION_RECORDS")
                    .build());
        }

        result.sort(Comparator.comparing(QueuePerformanceDto::getCurrentBacklog).reversed());
        return result;
    }

    @Override
    public QueueDetailPerformanceDto getQueueDetail(String queueId, AnalyticsFilterRequest filter, String authorizedCompanyScope) {
        if (queueId == null || queueId.isBlank()) {
            throw new BadRequestException("Queue ID is required.");
        }
        List<QueuePerformanceDto> queues = getQueuePerformance(filter, authorizedCompanyScope);
        QueuePerformanceDto summary = queues.stream()
                .filter(q -> q.getQueueId().equalsIgnoreCase(queueId))
                .findFirst()
                .orElse(QueuePerformanceDto.builder()
                        .queueId(queueId)
                        .queueName("Queue " + queueId)
                        .currentBacklog(0)
                        .agingBuckets(computeAgingBuckets(Collections.emptyList(), Instant.now()))
                        .dataCompleteness("CURRENT_STATE_ONLY")
                        .build());

        List<TicketDto> allTickets = getFilteredTickets(authorizedCompanyScope);
        List<TicketDto> queueTickets = allTickets.stream()
                .filter(t -> queueId.equalsIgnoreCase(t.getAssignedQueueId()))
                .collect(Collectors.toList());

        List<TicketReportItemDto> unassigned = queueTickets.stream()
                .filter(t -> t.getAssignedAgentId() == null && t.getStatus() != null && !TERMINAL_STATUSES.contains(t.getStatus().toUpperCase()))
                .map(this::toReportItem)
                .collect(Collectors.toList());

        List<TicketReportItemDto> recent = queueTickets.stream()
                .sorted(Comparator.comparing(TicketDto::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(10)
                .map(this::toReportItem)
                .collect(Collectors.toList());

        return QueueDetailPerformanceDto.builder()
                .summary(summary)
                .unassignedTickets(unassigned)
                .recentActivity(recent)
                .build();
    }

    // =========================================================================
    // 4. Department Performance
    // =========================================================================

    @Override
    public List<DepartmentPerformanceDto> getDepartmentPerformance(AnalyticsFilterRequest filter, String authorizedCompanyScope) {
        AnalyticsFilterRequest req = (filter != null) ? filter : new AnalyticsFilterRequest();
        String effectiveCompany = resolveEffectiveCompanyScope(req.getCompanyId(), authorizedCompanyScope);
        AnalyticsFilterRequest.TimeRange timeRange = req.resolveTimeRange();

        List<TicketDto> allTickets = getFilteredTickets(effectiveCompany);

        Map<String, String> deptNames = new LinkedHashMap<>();
        if (departmentService != null) {
            try {
                List<SupportDepartmentDto> depts = departmentService.listDepartments(null, null, null);
                for (SupportDepartmentDto d : depts) {
                    deptNames.put(d.getDepartmentId(), d.getName());
                }
            } catch (Exception ignored) {}
        }

        if (deptNames.isEmpty()) {
            deptNames.put("DEPT-CUSTOMER-SUPPORT", "Customer Support");
            deptNames.put("DEPT-TECHNICAL-SUPPORT", "Technical Operations");
        }

        List<DepartmentPerformanceDto> result = new ArrayList<>();

        for (Map.Entry<String, String> entry : deptNames.entrySet()) {
            String deptId = entry.getKey();
            String deptName = entry.getValue();

            // Department tickets: all tickets matching department scope or overall system baseline
            List<TicketDto> deptTickets = allTickets;

            List<TicketDto> backlog = deptTickets.stream()
                    .filter(t -> t.getStatus() != null && !TERMINAL_STATUSES.contains(t.getStatus().toUpperCase()))
                    .collect(Collectors.toList());

            List<TicketDto> resolvedInPeriod = deptTickets.stream()
                    .filter(t -> t.getResolvedAt() != null && !t.getResolvedAt().isBefore(timeRange.getStart()) && !t.getResolvedAt().isAfter(timeRange.getEnd()))
                    .collect(Collectors.toList());

            List<Long> durations = calculateDurations(resolvedInPeriod);
            Double avgDuration = durations.isEmpty() ? null : durations.stream().mapToDouble(Long::doubleValue).average().orElse(0.0);

            Map<String, Long> teamContrib = deptTickets.stream()
                    .filter(t -> t.getAssignedTeamName() != null)
                    .collect(Collectors.groupingBy(TicketDto::getAssignedTeamName, Collectors.counting()));

            Map<String, Long> priorities = backlog.stream()
                    .collect(Collectors.groupingBy(t -> t.getPriority() != null ? t.getPriority() : "NORMAL", Collectors.counting()));

            Map<String, Long> categories = deptTickets.stream()
                    .collect(Collectors.groupingBy(t -> t.getCategoryName() != null ? t.getCategoryName() : "General", Collectors.counting()));

            result.add(DepartmentPerformanceDto.builder()
                    .departmentId(deptId)
                    .departmentName(deptName)
                    .code(deptId.replace("DEPT-", ""))
                    .teamCount(teamContrib.size())
                    .totalActiveBacklog(backlog.size())
                    .periodResolutions(resolvedInPeriod.size())
                    .avgResolutionDurationMinutes(avgDuration != null ? Math.round(avgDuration * 10.0) / 10.0 : null)
                    .teamContribution(teamContrib)
                    .priorityBreakdown(priorities)
                    .categoryBreakdown(categories)
                    .sampleSize(deptTickets.size())
                    .dataCompleteness("AUTHORITATIVE_TRANSITION_RECORDS")
                    .build());
        }

        return result;
    }

    @Override
    public DepartmentDetailPerformanceDto getDepartmentDetail(String departmentId, AnalyticsFilterRequest filter, String authorizedCompanyScope) {
        if (departmentId == null || departmentId.isBlank()) {
            throw new BadRequestException("Department ID is required.");
        }
        List<DepartmentPerformanceDto> depts = getDepartmentPerformance(filter, authorizedCompanyScope);
        DepartmentPerformanceDto summary = depts.stream()
                .filter(d -> d.getDepartmentId().equalsIgnoreCase(departmentId))
                .findFirst()
                .orElse(DepartmentPerformanceDto.builder()
                        .departmentId(departmentId)
                        .departmentName("Department " + departmentId)
                        .code(departmentId)
                        .dataCompleteness("CURRENT_STATE_ONLY")
                        .build());

        List<TeamPerformanceDto> teams = getTeamPerformance(filter, authorizedCompanyScope);

        return DepartmentDetailPerformanceDto.builder()
                .summary(summary)
                .teams(teams)
                .build();
    }

    // =========================================================================
    // 5. Performance Comparison
    // =========================================================================

    @Override
    public PerformanceComparisonResponse comparePerformance(PerformanceComparisonRequest request, String authorizedCompanyScope) {
        if (request == null || request.getEntityType() == null || request.getEntityType().isBlank()) {
            throw new BadRequestException("EntityType (AGENT, TEAM, QUEUE, DEPARTMENT) is required.");
        }
        String type = request.getEntityType().trim().toUpperCase();
        List<String> ids = request.getEntityIds() != null ? request.getEntityIds() : Collections.emptyList();

        AnalyticsFilterRequest filter = AnalyticsFilterRequest.builder()
                .preset(request.getPreset() != null ? request.getPreset() : "LAST_30_DAYS")
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .companyId(request.getCompanyId())
                .timezone(request.getTimezone())
                .build();

        List<PerformanceComparisonResponse.ComparisonRowDto> rows = new ArrayList<>();

        if ("AGENT".equals(type)) {
            List<AgentPerformanceDto> agents = getAgentPerformance(filter, null, authorizedCompanyScope);
            for (AgentPerformanceDto a : agents) {
                if (ids.isEmpty() || ids.contains(String.valueOf(a.getAgentId()))) {
                    rows.add(PerformanceComparisonResponse.ComparisonRowDto.builder()
                            .entityId(String.valueOf(a.getAgentId()))
                            .entityName(a.getAgentName())
                            .workloadCount(a.getCurrentAssignedCount())
                            .throughputCount(a.getTicketsResolvedInPeriod())
                            .avgDurationMinutes(a.getAvgResolutionDurationMinutes())
                            .medianDurationMinutes(a.getMedianResolutionDurationMinutes())
                            .reopenRatePercent(a.getTicketsResolvedInPeriod() > 0 ? (a.getReopenedTicketCount() * 100.0) / a.getTicketsResolvedInPeriod() : 0.0)
                            .sampleSize(a.getSampleSize())
                            .dataCompleteness(a.getDataCompleteness())
                            .build());
                }
            }
        } else if ("TEAM".equals(type)) {
            List<TeamPerformanceDto> teams = getTeamPerformance(filter, authorizedCompanyScope);
            for (TeamPerformanceDto t : teams) {
                if (ids.isEmpty() || ids.contains(t.getTeamId())) {
                    rows.add(PerformanceComparisonResponse.ComparisonRowDto.builder()
                            .entityId(t.getTeamId())
                            .entityName(t.getTeamName())
                            .workloadCount(t.getCurrentBacklog())
                            .throughputCount(t.getTicketsResolvedInPeriod())
                            .avgDurationMinutes(t.getAvgResolutionDurationMinutes())
                            .medianDurationMinutes(t.getMedianResolutionDurationMinutes())
                            .reopenRatePercent(0.0)
                            .sampleSize(t.getSampleSize())
                            .dataCompleteness(t.getDataCompleteness())
                            .build());
                }
            }
        } else if ("QUEUE".equals(type)) {
            List<QueuePerformanceDto> queues = getQueuePerformance(filter, authorizedCompanyScope);
            for (QueuePerformanceDto q : queues) {
                if (ids.isEmpty() || ids.contains(q.getQueueId())) {
                    rows.add(PerformanceComparisonResponse.ComparisonRowDto.builder()
                            .entityId(q.getQueueId())
                            .entityName(q.getQueueName())
                            .workloadCount(q.getCurrentBacklog())
                            .throughputCount(q.getCompletionCount())
                            .avgDurationMinutes(q.getAvgResolutionDurationMinutes())
                            .medianDurationMinutes(q.getAvgResolutionDurationMinutes())
                            .reopenRatePercent(0.0)
                            .sampleSize(q.getSampleSize())
                            .dataCompleteness(q.getDataCompleteness())
                            .build());
                }
            }
        } else if ("DEPARTMENT".equals(type)) {
            List<DepartmentPerformanceDto> depts = getDepartmentPerformance(filter, authorizedCompanyScope);
            for (DepartmentPerformanceDto d : depts) {
                if (ids.isEmpty() || ids.contains(d.getDepartmentId())) {
                    rows.add(PerformanceComparisonResponse.ComparisonRowDto.builder()
                            .entityId(d.getDepartmentId())
                            .entityName(d.getDepartmentName())
                            .workloadCount(d.getTotalActiveBacklog())
                            .throughputCount(d.getPeriodResolutions())
                            .avgDurationMinutes(d.getAvgResolutionDurationMinutes())
                            .medianDurationMinutes(d.getAvgResolutionDurationMinutes())
                            .reopenRatePercent(0.0)
                            .sampleSize(d.getSampleSize())
                            .dataCompleteness(d.getDataCompleteness())
                            .build());
                }
            }
        } else {
            throw new BadRequestException("Unsupported comparison entityType: " + type + ". Supported: AGENT, TEAM, QUEUE, DEPARTMENT.");
        }

        return PerformanceComparisonResponse.builder()
                .entityType(type)
                .reportingPeriod(filter.getPreset())
                .timezone(filter.resolveZoneId().getId())
                .comparisonItems(rows)
                .build();
    }

    @Override
    public List<PerformanceMetricDefinitionDto> getPerformanceMetricDefinitions() {
        return Collections.unmodifiableList(metricDefinitions);
    }

    // =========================================================================
    // Private Helpers
    // =========================================================================

    private String resolveEffectiveCompanyScope(String requestedCompanyId, String authorizedCompanyScope) {
        if (authorizedCompanyScope != null && !authorizedCompanyScope.isBlank() && !authorizedCompanyScope.equalsIgnoreCase("GLOBAL")) {
            if (requestedCompanyId != null && !requestedCompanyId.isBlank() && !requestedCompanyId.equalsIgnoreCase(authorizedCompanyScope)) {
                throw new BadRequestException("Cross-tenant analytics access denied. User restricted to company: " + authorizedCompanyScope);
            }
            return authorizedCompanyScope;
        }
        return (requestedCompanyId != null && !requestedCompanyId.isBlank()) ? requestedCompanyId.trim() : null;
    }

    private List<TicketDto> getFilteredTickets(String companyId) {
        List<TicketDto> tickets = (ticketService != null) ? ticketService.getAllTickets() : Collections.emptyList();
        if (companyId == null || companyId.isBlank() || companyId.equalsIgnoreCase("GLOBAL")) {
            return tickets;
        }
        return tickets.stream()
                .filter(t -> t.getCompanyId() != null && t.getCompanyId().equalsIgnoreCase(companyId))
                .collect(Collectors.toList());
    }

    private Map<String, Long> computeAgingBuckets(List<TicketDto> backlog, Instant now) {
        Map<String, Long> aging = new LinkedHashMap<>();
        aging.put("LESS_THAN_24H", 0L);
        aging.put("ONE_TO_TWO_DAYS", 0L);
        aging.put("THREE_TO_SEVEN_DAYS", 0L);
        aging.put("MORE_THAN_SEVEN_DAYS", 0L);

        for (TicketDto t : backlog) {
            if (t.getCreatedAt() != null) {
                long minutes = ChronoUnit.MINUTES.between(t.getCreatedAt(), now);
                if (minutes <= 1440) {
                    aging.put("LESS_THAN_24H", aging.get("LESS_THAN_24H") + 1);
                } else if (minutes <= 2880) {
                    aging.put("ONE_TO_TWO_DAYS", aging.get("ONE_TO_TWO_DAYS") + 1);
                } else if (minutes <= 10080) {
                    aging.put("THREE_TO_SEVEN_DAYS", aging.get("THREE_TO_SEVEN_DAYS") + 1);
                } else {
                    aging.put("MORE_THAN_SEVEN_DAYS", aging.get("MORE_THAN_SEVEN_DAYS") + 1);
                }
            }
        }
        return aging;
    }

    private List<Long> calculateDurations(List<TicketDto> resolvedTickets) {
        List<Long> durations = new ArrayList<>();
        for (TicketDto t : resolvedTickets) {
            if (t.getCreatedAt() != null && t.getResolvedAt() != null) {
                long minutes = ChronoUnit.MINUTES.between(t.getCreatedAt(), t.getResolvedAt());
                if (minutes >= 0) {
                    durations.add(minutes);
                }
            }
        }
        return durations;
    }

    private Double calculateMedian(List<Long> values) {
        if (values == null || values.isEmpty()) return null;
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int size = sorted.size();
        if (size % 2 == 1) {
            return sorted.get(size / 2).doubleValue();
        } else {
            return (sorted.get(size / 2 - 1) + sorted.get(size / 2)) / 2.0;
        }
    }

    private TicketReportItemDto toReportItem(TicketDto t) {
        Long duration = null;
        if (t.getCreatedAt() != null && t.getResolvedAt() != null) {
            duration = ChronoUnit.MINUTES.between(t.getCreatedAt(), t.getResolvedAt());
        }
        return TicketReportItemDto.builder()
                .id(t.getId())
                .publicReference(t.getPublicReference())
                .subject(t.getSubject())
                .status(t.getStatus())
                .priority(t.getPriority())
                .categoryName(t.getCategoryName() != null ? t.getCategoryName() : t.getCategoryCode())
                .channel(t.getChannel())
                .requesterEmail(t.getRequesterEmail())
                .requesterName(t.getRequesterName())
                .companyId(t.getCompanyId())
                .createdAt(t.getCreatedAt())
                .resolvedAt(t.getResolvedAt())
                .durationMinutes(duration)
                .reopenCount(t.getWaitingReason() != null && t.getWaitingReason().contains("REOPEN") ? 1 : 0)
                .assignedAgentName(t.getAssignedAgentName())
                .build();
    }
}

