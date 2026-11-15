package com.hyrrapp.modules.support.analytics.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.support.analytics.dto.*;
import com.hyrrapp.modules.support.analytics.entity.SupportAnalyticsAuditEventEntity;
import com.hyrrapp.modules.support.analytics.repository.SupportAnalyticsAuditEventRepository;
import com.hyrrapp.modules.support.analytics.service.SupportAnalyticsService;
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
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupportAnalyticsServiceImpl implements SupportAnalyticsService {

    private static final String CATALOG_RESOURCE = "classpath:architecture/support-analytics-operational-reporting-catalog.json";
    private static final Set<String> TERMINAL_STATUSES = Set.of("RESOLVED", "CLOSED");

    private final SupportTicketService ticketService;
    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired(required = false)
    private SupportAnalyticsAuditEventRepository auditEventRepository;

    private final List<MetricDefinitionDto> metricDefinitions = new ArrayList<>();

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
                            metricDefinitions.add(MetricDefinitionDto.builder()
                                    .metricKey(mNode.path("metricKey").asText())
                                    .displayName(mNode.path("displayName").asText())
                                    .category(mNode.path("category").asText())
                                    .description(mNode.path("description").asText())
                                    .formula(mNode.path("formula").asText())
                                    .sourceTable(mNode.path("sourceTable").asText())
                                    .unit(mNode.path("unit").asText())
                                    .build());
                        });
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Could not load support analytics catalog, using built-in defaults: {}", e.getMessage());
        }

        if (metricDefinitions.isEmpty()) {
            metricDefinitions.addAll(List.of(
                    new MetricDefinitionDto("TOTAL_CREATED_TICKETS", "Total Inbound Tickets", "VOLUME", "Total tickets created within window", "COUNT(ticket) WHERE createdAt >= start AND createdAt <= end", "support_tickets", "TICKETS"),
                    new MetricDefinitionDto("TOTAL_RESOLVED_TICKETS", "Total Resolved Tickets", "THROUGHPUT", "Total tickets resolved within window", "COUNT(ticket) WHERE resolvedAt >= start AND resolvedAt <= end", "support_tickets", "TICKETS"),
                    new MetricDefinitionDto("CURRENT_BACKLOG", "Current Active Backlog", "BACKLOG", "Active tickets not in resolved/closed state", "COUNT(ticket) WHERE status NOT IN ('RESOLVED', 'CLOSED')", "support_tickets", "TICKETS"),
                    new MetricDefinitionDto("AVG_RESOLUTION_DURATION_MINUTES", "Average Resolution Duration", "RESOLUTION", "Mean duration from creation to resolution", "AVG(resolvedAt - createdAt)", "support_tickets", "MINUTES"),
                    new MetricDefinitionDto("MEDIAN_RESOLUTION_DURATION_MINUTES", "Median Resolution Duration", "RESOLUTION", "Median duration from creation to resolution", "PERCENTILE_CONT(0.5)", "support_tickets", "MINUTES"),
                    new MetricDefinitionDto("NET_BACKLOG_CHANGE", "Net Backlog Change", "BACKLOG", "Net change during window", "TOTAL_CREATED - TOTAL_RESOLVED", "support_tickets", "TICKETS"),
                    new MetricDefinitionDto("REOPEN_RATE_PERCENT", "Ticket Reopen Rate", "QUALITY", "Percentage of resolved tickets reopened", "(COUNT(reopened) / COUNT(resolved)) * 100", "support_tickets", "PERCENT")
            ));
        }
    }

    @Override
    public OperationalOverviewDto getOperationalOverview(AnalyticsFilterRequest filter, String authorizedCompanyScope) {
        AnalyticsFilterRequest req = (filter != null) ? filter : new AnalyticsFilterRequest();
        String effectiveCompany = resolveEffectiveCompanyScope(req.getCompanyId(), authorizedCompanyScope);
        AnalyticsFilterRequest.TimeRange timeRange = req.resolveTimeRange();

        List<TicketDto> allTickets = getFilteredTickets(effectiveCompany, req.getStatus(), req.getPriority(), req.getCategory(), req.getChannel());

        // Created within time window
        long totalCreated = allTickets.stream()
                .filter(t -> t.getCreatedAt() != null
                        && !t.getCreatedAt().isBefore(timeRange.getStart())
                        && !t.getCreatedAt().isAfter(timeRange.getEnd()))
                .count();

        // Resolved within time window
        List<TicketDto> resolvedInPeriod = allTickets.stream()
                .filter(t -> t.getResolvedAt() != null
                        && !t.getResolvedAt().isBefore(timeRange.getStart())
                        && !t.getResolvedAt().isAfter(timeRange.getEnd()))
                .collect(Collectors.toList());
        long totalResolved = resolvedInPeriod.size();

        // Current point-in-time backlog (status not in RESOLVED, CLOSED)
        List<TicketDto> backlogTickets = allTickets.stream()
                .filter(t -> t.getStatus() != null && !TERMINAL_STATUSES.contains(t.getStatus().toUpperCase()))
                .collect(Collectors.toList());
        long currentBacklog = backlogTickets.size();

        long openCount = backlogTickets.stream().filter(t -> "OPEN".equalsIgnoreCase(t.getStatus())).count();
        long pendingCount = backlogTickets.stream().filter(t -> "PENDING".equalsIgnoreCase(t.getStatus()) || "WAITING".equalsIgnoreCase(t.getStatus())).count();
        long inProgressCount = backlogTickets.stream().filter(t -> "IN_PROGRESS".equalsIgnoreCase(t.getStatus())).count();

        long netBacklogChange = totalCreated - totalResolved;

        // Resolution durations
        List<Long> durations = calculateValidDurations(resolvedInPeriod);
        Double avgDuration = durations.isEmpty() ? null : durations.stream().mapToDouble(Long::doubleValue).average().orElse(0.0);
        Double medianDuration = calculateMedian(durations);

        // Reopen rate
        long reopenedCount = resolvedInPeriod.stream()
                .filter(t -> "REOPENED".equalsIgnoreCase(t.getStatus()) || (t.getWaitingReason() != null && t.getWaitingReason().contains("REOPEN")))
                .count();
        Double reopenRate = totalResolved > 0 ? (reopenedCount * 100.0) / totalResolved : 0.0;

        return OperationalOverviewDto.builder()
                .totalCreated(totalCreated)
                .totalResolved(totalResolved)
                .currentBacklog(currentBacklog)
                .openTickets(openCount)
                .pendingTickets(pendingCount)
                .inProgressTickets(inProgressCount)
                .netBacklogChange(netBacklogChange)
                .avgResolutionDurationMinutes(avgDuration != null ? Math.round(avgDuration * 10.0) / 10.0 : null)
                .medianResolutionDurationMinutes(medianDuration != null ? Math.round(medianDuration * 10.0) / 10.0 : null)
                .reopenRatePercent(Math.round(reopenRate * 10.0) / 10.0)
                .periodStart(timeRange.getStart())
                .periodEnd(timeRange.getEnd())
                .timezone(req.resolveZoneId().getId())
                .build();
    }

    @Override
    public TicketVolumeTrendDto getTicketVolumeTrends(AnalyticsFilterRequest filter, String interval, String authorizedCompanyScope) {
        AnalyticsFilterRequest req = (filter != null) ? filter : new AnalyticsFilterRequest();
        String effectiveCompany = resolveEffectiveCompanyScope(req.getCompanyId(), authorizedCompanyScope);
        AnalyticsFilterRequest.TimeRange timeRange = req.resolveTimeRange();
        ZoneId zone = req.resolveZoneId();

        String chosenInterval = (interval != null && !interval.isBlank()) ? interval.toUpperCase() :
                (req.getInterval() != null && !req.getInterval().isBlank() ? req.getInterval().toUpperCase() : "DAILY");

        List<TicketDto> allTickets = getFilteredTickets(effectiveCompany, req.getStatus(), req.getPriority(), req.getCategory(), req.getChannel());

        List<TicketVolumeTrendDto.VolumeDataPointDto> datapoints = generateTrendBuckets(timeRange, chosenInterval, zone, allTickets);

        return TicketVolumeTrendDto.builder()
                .interval(chosenInterval)
                .datapoints(datapoints)
                .build();
    }

    @Override
    public BacklogAnalyticsDto getBacklogAnalytics(AnalyticsFilterRequest filter, String authorizedCompanyScope) {
        AnalyticsFilterRequest req = (filter != null) ? filter : new AnalyticsFilterRequest();
        String effectiveCompany = resolveEffectiveCompanyScope(req.getCompanyId(), authorizedCompanyScope);

        List<TicketDto> allTickets = getFilteredTickets(effectiveCompany, null, req.getPriority(), req.getCategory(), req.getChannel());

        // Active backlog
        List<TicketDto> backlog = allTickets.stream()
                .filter(t -> t.getStatus() != null && !TERMINAL_STATUSES.contains(t.getStatus().toUpperCase()))
                .collect(Collectors.toList());

        Map<String, Long> byStatus = backlog.stream()
                .collect(Collectors.groupingBy(t -> t.getStatus() != null ? t.getStatus().toUpperCase() : "UNKNOWN", Collectors.counting()));

        Map<String, Long> byPriority = backlog.stream()
                .collect(Collectors.groupingBy(t -> t.getPriority() != null ? t.getPriority().toUpperCase() : "NORMAL", Collectors.counting()));

        Map<String, Long> byCategory = backlog.stream()
                .collect(Collectors.groupingBy(t -> {
                    if (t.getCategoryName() != null && !t.getCategoryName().isBlank()) return t.getCategoryName();
                    if (t.getCategoryCode() != null && !t.getCategoryCode().isBlank()) return t.getCategoryCode();
                    return "Uncategorized";
                }, Collectors.counting()));

        Map<String, Long> byChannel = backlog.stream()
                .collect(Collectors.groupingBy(t -> t.getChannel() != null ? t.getChannel().toUpperCase() : "WEB_PORTAL", Collectors.counting()));

        // Aging buckets (<24h, 24-48h, 3-7d, >7d)
        Instant now = Instant.now();
        Map<String, Long> aging = new LinkedHashMap<>();
        aging.put("LESS_THAN_24H", 0L);
        aging.put("ONE_TO_TWO_DAYS", 0L);
        aging.put("THREE_TO_SEVEN_DAYS", 0L);
        aging.put("MORE_THAN_SEVEN_DAYS", 0L);

        for (TicketDto t : backlog) {
            if (t.getCreatedAt() != null) {
                long ageMinutes = ChronoUnit.MINUTES.between(t.getCreatedAt(), now);
                if (ageMinutes <= 1440) {
                    aging.put("LESS_THAN_24H", aging.get("LESS_THAN_24H") + 1);
                } else if (ageMinutes <= 2880) {
                    aging.put("ONE_TO_TWO_DAYS", aging.get("ONE_TO_TWO_DAYS") + 1);
                } else if (ageMinutes <= 10080) {
                    aging.put("THREE_TO_SEVEN_DAYS", aging.get("THREE_TO_SEVEN_DAYS") + 1);
                } else {
                    aging.put("MORE_THAN_SEVEN_DAYS", aging.get("MORE_THAN_SEVEN_DAYS") + 1);
                }
            }
        }

        // Oldest 5 open tickets
        List<TicketReportItemDto> oldest = backlog.stream()
                .filter(t -> t.getCreatedAt() != null)
                .sorted(Comparator.comparing(TicketDto::getCreatedAt))
                .limit(5)
                .map(this::toReportItem)
                .collect(Collectors.toList());

        return BacklogAnalyticsDto.builder()
                .currentBacklogCount(backlog.size())
                .backlogByStatus(byStatus)
                .backlogByPriority(byPriority)
                .backlogByCategory(byCategory)
                .backlogByChannel(byChannel)
                .agingBuckets(aging)
                .oldestOpenTickets(oldest)
                .build();
    }

    @Override
    public ResolutionAnalyticsDto getResolutionAnalytics(AnalyticsFilterRequest filter, String authorizedCompanyScope) {
        AnalyticsFilterRequest req = (filter != null) ? filter : new AnalyticsFilterRequest();
        String effectiveCompany = resolveEffectiveCompanyScope(req.getCompanyId(), authorizedCompanyScope);
        AnalyticsFilterRequest.TimeRange timeRange = req.resolveTimeRange();

        List<TicketDto> allTickets = getFilteredTickets(effectiveCompany, req.getStatus(), req.getPriority(), req.getCategory(), req.getChannel());

        List<TicketDto> resolvedInPeriod = allTickets.stream()
                .filter(t -> t.getResolvedAt() != null
                        && !t.getResolvedAt().isBefore(timeRange.getStart())
                        && !t.getResolvedAt().isAfter(timeRange.getEnd()))
                .collect(Collectors.toList());

        long totalResolved = resolvedInPeriod.size();
        long missingTimestamps = resolvedInPeriod.stream()
                .filter(t -> t.getCreatedAt() == null || t.getResolvedAt() == null)
                .count();

        List<Long> durations = calculateValidDurations(resolvedInPeriod);

        Double avgDuration = durations.isEmpty() ? null : durations.stream().mapToDouble(Long::doubleValue).average().orElse(0.0);
        Double medianDuration = calculateMedian(durations);
        Long minDuration = durations.isEmpty() ? null : Collections.min(durations);
        Long maxDuration = durations.isEmpty() ? null : Collections.max(durations);

        Map<String, Long> distribution = new LinkedHashMap<>();
        distribution.put("< 1h", 0L);
        distribution.put("1-4h", 0L);
        distribution.put("4-24h", 0L);
        distribution.put("1-3d", 0L);
        distribution.put("> 3d", 0L);

        for (Long d : durations) {
            if (d <= 60) {
                distribution.put("< 1h", distribution.get("< 1h") + 1);
            } else if (d <= 240) {
                distribution.put("1-4h", distribution.get("1-4h") + 1);
            } else if (d <= 1440) {
                distribution.put("4-24h", distribution.get("4-24h") + 1);
            } else if (d <= 4320) {
                distribution.put("1-3d", distribution.get("1-3d") + 1);
            } else {
                distribution.put("> 3d", distribution.get("> 3d") + 1);
            }
        }

        long reopenedCount = resolvedInPeriod.stream()
                .filter(t -> "REOPENED".equalsIgnoreCase(t.getStatus()) || (t.getWaitingReason() != null && t.getWaitingReason().contains("REOPEN")))
                .count();
        Double reopenRate = totalResolved > 0 ? (reopenedCount * 100.0) / totalResolved : 0.0;

        return ResolutionAnalyticsDto.builder()
                .totalResolvedCount(totalResolved)
                .avgDurationMinutes(avgDuration != null ? Math.round(avgDuration * 10.0) / 10.0 : null)
                .medianDurationMinutes(medianDuration != null ? Math.round(medianDuration * 10.0) / 10.0 : null)
                .minDurationMinutes(minDuration)
                .maxDurationMinutes(maxDuration)
                .durationDistribution(distribution)
                .reopenedTicketCount(reopenedCount)
                .reopenRatePercent(Math.round(reopenRate * 10.0) / 10.0)
                .excludedMissingTimestampCount(missingTimestamps)
                .build();
    }

    @Override
    public DistributionBreakdownDto getDistributions(AnalyticsFilterRequest filter, String authorizedCompanyScope) {
        AnalyticsFilterRequest req = (filter != null) ? filter : new AnalyticsFilterRequest();
        String effectiveCompany = resolveEffectiveCompanyScope(req.getCompanyId(), authorizedCompanyScope);
        AnalyticsFilterRequest.TimeRange timeRange = req.resolveTimeRange();

        List<TicketDto> allTickets = getFilteredTickets(effectiveCompany, null, null, null, null).stream()
                .filter(t -> t.getCreatedAt() != null
                        && !t.getCreatedAt().isBefore(timeRange.getStart())
                        && !t.getCreatedAt().isAfter(timeRange.getEnd()))
                .collect(Collectors.toList());

        Map<String, Long> statusDist = allTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getStatus() != null ? t.getStatus().toUpperCase() : "UNKNOWN", Collectors.counting()));

        Map<String, Long> priorityDist = allTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getPriority() != null ? t.getPriority().toUpperCase() : "NORMAL", Collectors.counting()));

        Map<String, Long> categoryDist = allTickets.stream()
                .collect(Collectors.groupingBy(t -> {
                    if (t.getCategoryName() != null && !t.getCategoryName().isBlank()) return t.getCategoryName();
                    if (t.getCategoryCode() != null && !t.getCategoryCode().isBlank()) return t.getCategoryCode();
                    return "Uncategorized";
                }, Collectors.counting()));

        Map<String, Long> channelDist = allTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getChannel() != null ? t.getChannel().toUpperCase() : "WEB_PORTAL", Collectors.counting()));

        return DistributionBreakdownDto.builder()
                .statusDistribution(statusDist)
                .priorityDistribution(priorityDist)
                .categoryDistribution(categoryDist)
                .channelDistribution(channelDist)
                .totalCount(allTickets.size())
                .build();
    }

    @Override
    public TicketReportPageResponse getDetailedTicketReport(AnalyticsFilterRequest filter, String authorizedCompanyScope) {
        AnalyticsFilterRequest req = (filter != null) ? filter : new AnalyticsFilterRequest();
        String effectiveCompany = resolveEffectiveCompanyScope(req.getCompanyId(), authorizedCompanyScope);
        AnalyticsFilterRequest.TimeRange timeRange = req.resolveTimeRange();

        List<TicketDto> matched = getFilteredTickets(effectiveCompany, req.getStatus(), req.getPriority(), req.getCategory(), req.getChannel()).stream()
                .filter(t -> t.getCreatedAt() != null
                        && !t.getCreatedAt().isBefore(timeRange.getStart())
                        && !t.getCreatedAt().isAfter(timeRange.getEnd()))
                .sorted(Comparator.comparing(TicketDto::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());

        int page = (req.getPage() != null && req.getPage() >= 0) ? req.getPage() : 0;
        int size = (req.getSize() != null && req.getSize() > 0) ? req.getSize() : 20;

        int totalElements = matched.size();
        int totalPages = (int) Math.ceil((double) totalElements / size);
        int fromIndex = Math.min(page * size, totalElements);
        int toIndex = Math.min(fromIndex + size, totalElements);

        List<TicketReportItemDto> pagedItems = matched.subList(fromIndex, toIndex).stream()
                .map(this::toReportItem)
                .collect(Collectors.toList());

        return TicketReportPageResponse.builder()
                .content(pagedItems)
                .page(page)
                .size(size)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .hasMore(toIndex < totalElements)
                .build();
    }

    @Override
    public List<MetricDefinitionDto> getMetricDefinitions() {
        return Collections.unmodifiableList(metricDefinitions);
    }

    @Override
    public AnalyticsMetadataDto getReportingMetadata(AnalyticsFilterRequest filter, String authorizedCompanyScope) {
        AnalyticsFilterRequest req = (filter != null) ? filter : new AnalyticsFilterRequest();
        String effectiveCompany = resolveEffectiveCompanyScope(req.getCompanyId(), authorizedCompanyScope);
        AnalyticsFilterRequest.TimeRange timeRange = req.resolveTimeRange();

        List<TicketDto> all = getFilteredTickets(effectiveCompany, null, null, null, null);
        long missingTimestamps = all.stream()
                .filter(t -> t.getCreatedAt() == null || (TERMINAL_STATUSES.contains(String.valueOf(t.getStatus()).toUpperCase()) && t.getResolvedAt() == null))
                .count();

        List<String> keys = metricDefinitions.stream().map(MetricDefinitionDto::getMetricKey).collect(Collectors.toList());

        return AnalyticsMetadataDto.builder()
                .reportingTimezone(req.resolveZoneId().getId())
                .periodStart(timeRange.getStart())
                .periodEnd(timeRange.getEnd())
                .dataFreshnessTimestamp(Instant.now())
                .excludedMissingRecordsCount(missingTimestamps)
                .totalEvaluatedRecords(all.size())
                .activeScope(effectiveCompany != null ? "COMPANY:" + effectiveCompany : "GLOBAL")
                .supportedMetrics(keys)
                .build();
    }

    @Override
    public byte[] exportOperationalReportCsv(AnalyticsFilterRequest filter, String authorizedCompanyScope, Long actorUserId, String actorEmail, String clientIp) {
        long startTime = System.currentTimeMillis();
        AnalyticsFilterRequest req = (filter != null) ? filter : new AnalyticsFilterRequest();
        String effectiveCompany = resolveEffectiveCompanyScope(req.getCompanyId(), authorizedCompanyScope);
        AnalyticsFilterRequest.TimeRange timeRange = req.resolveTimeRange();

        List<TicketDto> matched = getFilteredTickets(effectiveCompany, req.getStatus(), req.getPriority(), req.getCategory(), req.getChannel()).stream()
                .filter(t -> t.getCreatedAt() != null
                        && !t.getCreatedAt().isBefore(timeRange.getStart())
                        && !t.getCreatedAt().isAfter(timeRange.getEnd()))
                .sorted(Comparator.comparing(TicketDto::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(10000) // Bound exports to 10k max
                .collect(Collectors.toList());

        StringBuilder sb = new StringBuilder();
        sb.append("Ticket Reference,Subject,Status,Priority,Category,Channel,Requester Email,Requester Name,Company ID,Created At,Resolved At,Duration (Minutes)\n");

        for (TicketDto t : matched) {
            Long duration = null;
            if (t.getCreatedAt() != null && t.getResolvedAt() != null) {
                duration = ChronoUnit.MINUTES.between(t.getCreatedAt(), t.getResolvedAt());
            }

            sb.append(sanitizeCsv(t.getPublicReference())).append(",");
            sb.append(sanitizeCsv(t.getSubject())).append(",");
            sb.append(sanitizeCsv(t.getStatus())).append(",");
            sb.append(sanitizeCsv(t.getPriority())).append(",");
            sb.append(sanitizeCsv(t.getCategoryName() != null ? t.getCategoryName() : t.getCategoryCode())).append(",");
            sb.append(sanitizeCsv(t.getChannel())).append(",");
            sb.append(sanitizeCsv(t.getRequesterEmail())).append(",");
            sb.append(sanitizeCsv(t.getRequesterName())).append(",");
            sb.append(sanitizeCsv(t.getCompanyId())).append(",");
            sb.append(sanitizeCsv(t.getCreatedAt() != null ? t.getCreatedAt().toString() : "")).append(",");
            sb.append(sanitizeCsv(t.getResolvedAt() != null ? t.getResolvedAt().toString() : "")).append(",");
            sb.append(duration != null ? duration : "").append("\n");
        }

        long durationMs = System.currentTimeMillis() - startTime;

        // Audit log persistence
        if (auditEventRepository != null && actorUserId != null) {
            try {
                SupportAnalyticsAuditEventEntity audit = SupportAnalyticsAuditEventEntity.builder()
                        .eventId("EVT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .userId(actorUserId)
                        .userEmail(actorEmail != null ? actorEmail : "unknown")
                        .companyId(effectiveCompany)
                        .action("EXPORT_CSV")
                        .filterParams("preset=" + req.getPreset() + ";company=" + effectiveCompany)
                        .rowCount(matched.size())
                        .executionDurationMs(durationMs)
                        .clientIp(clientIp)
                        .createdAt(Instant.now())
                        .build();
                auditEventRepository.save(audit);
            } catch (Exception e) {
                log.warn("Failed to persist analytics export audit event: {}", e.getMessage());
            }
        }

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    // =========================================================================
    // Private Helpers & Aggregation Math
    // =========================================================================

    private String resolveEffectiveCompanyScope(String requestedCompanyId, String authorizedCompanyScope) {
        if (authorizedCompanyScope != null && !authorizedCompanyScope.isBlank() && !authorizedCompanyScope.equalsIgnoreCase("GLOBAL")) {
            // Authorized is restricted to a tenant; client cannot escape this scope
            if (requestedCompanyId != null && !requestedCompanyId.isBlank() && !requestedCompanyId.equalsIgnoreCase(authorizedCompanyScope)) {
                throw new BadRequestException("Cross-tenant analytics access denied. User restricted to company: " + authorizedCompanyScope);
            }
            return authorizedCompanyScope;
        }
        return (requestedCompanyId != null && !requestedCompanyId.isBlank()) ? requestedCompanyId.trim() : null;
    }

    private List<TicketDto> getFilteredTickets(String companyId, String status, String priority, String category, String channel) {
        List<TicketDto> tickets = (ticketService != null) ? ticketService.getAllTickets() : Collections.emptyList();

        return tickets.stream()
                .filter(t -> {
                    if (companyId != null && !companyId.isBlank()) {
                        if (t.getCompanyId() == null || !t.getCompanyId().equalsIgnoreCase(companyId)) {
                            return false;
                        }
                    }
                    if (status != null && !status.isBlank()) {
                        if (t.getStatus() == null || !t.getStatus().equalsIgnoreCase(status.trim())) {
                            return false;
                        }
                    }
                    if (priority != null && !priority.isBlank()) {
                        if (t.getPriority() == null || !t.getPriority().equalsIgnoreCase(priority.trim())) {
                            return false;
                        }
                    }
                    if (category != null && !category.isBlank()) {
                        boolean matchName = t.getCategoryName() != null && t.getCategoryName().equalsIgnoreCase(category.trim());
                        boolean matchCode = t.getCategoryCode() != null && t.getCategoryCode().equalsIgnoreCase(category.trim());
                        if (!matchName && !matchCode) {
                            return false;
                        }
                    }
                    if (channel != null && !channel.isBlank()) {
                        if (t.getChannel() == null || !t.getChannel().equalsIgnoreCase(channel.trim())) {
                            return false;
                        }
                    }
                    return true;
                })
                .collect(Collectors.toList());
    }

    private List<Long> calculateValidDurations(List<TicketDto> resolvedTickets) {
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

    private List<TicketVolumeTrendDto.VolumeDataPointDto> generateTrendBuckets(
            AnalyticsFilterRequest.TimeRange timeRange,
            String interval,
            ZoneId zone,
            List<TicketDto> tickets) {

        List<TicketVolumeTrendDto.VolumeDataPointDto> result = new ArrayList<>();
        Instant start = timeRange.getStart();
        Instant end = timeRange.getEnd();

        DateTimeFormatter formatter;
        ChronoUnit stepUnit;
        if ("HOURLY".equalsIgnoreCase(interval)) {
            formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:00").withZone(zone);
            stepUnit = ChronoUnit.HOURS;
        } else if ("WEEKLY".equalsIgnoreCase(interval)) {
            formatter = DateTimeFormatter.ofPattern("yyyy-'W'ww").withZone(zone);
            stepUnit = ChronoUnit.WEEKS;
        } else if ("MONTHLY".equalsIgnoreCase(interval)) {
            formatter = DateTimeFormatter.ofPattern("yyyy-MM").withZone(zone);
            stepUnit = ChronoUnit.MONTHS;
        } else {
            // DAILY default
            formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(zone);
            stepUnit = ChronoUnit.DAYS;
        }

        // Bound trend generation to prevent infinite loops (max 366 buckets)
        Instant cursor = start;
        int maxBuckets = 366;
        int count = 0;

        while (!cursor.isAfter(end) && count < maxBuckets) {
            Instant bucketStart = cursor;
            Instant bucketEnd;
            if (stepUnit == ChronoUnit.HOURS) {
                bucketEnd = cursor.plus(1, ChronoUnit.HOURS);
            } else if (stepUnit == ChronoUnit.WEEKS) {
                bucketEnd = cursor.plus(7, ChronoUnit.DAYS);
            } else if (stepUnit == ChronoUnit.MONTHS) {
                ZonedDateTime zdt = cursor.atZone(zone).plusMonths(1);
                bucketEnd = zdt.toInstant();
            } else {
                bucketEnd = cursor.plus(1, ChronoUnit.DAYS);
            }

            long created = tickets.stream()
                    .filter(t -> t.getCreatedAt() != null && !t.getCreatedAt().isBefore(bucketStart) && t.getCreatedAt().isBefore(bucketEnd))
                    .count();

            long resolved = tickets.stream()
                    .filter(t -> t.getResolvedAt() != null && !t.getResolvedAt().isBefore(bucketStart) && t.getResolvedAt().isBefore(bucketEnd))
                    .count();

            result.add(TicketVolumeTrendDto.VolumeDataPointDto.builder()
                    .bucketLabel(formatter.format(bucketStart))
                    .timestamp(bucketStart.toString())
                    .createdCount(created)
                    .resolvedCount(resolved)
                    .netChange(created - resolved)
                    .build());

            cursor = bucketEnd;
            count++;
        }

        return result;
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

    private String sanitizeCsv(String val) {
        if (val == null) return "";
        String s = val.trim();
        if (s.startsWith("=") || s.startsWith("+") || s.startsWith("-") || s.startsWith("@") || s.startsWith("\t") || s.startsWith("\r")) {
            s = "'" + s;
        }
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}

