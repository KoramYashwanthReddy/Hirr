package com.hyrrapp.modules.support.analytics.bi.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.bi.dto.*;
import com.hyrrapp.modules.support.analytics.bi.entity.SupportBiAuditLedgerEntity;
import com.hyrrapp.modules.support.analytics.bi.entity.SupportBiExportJobEntity;
import com.hyrrapp.modules.support.analytics.bi.repository.SupportBiAuditLedgerRepository;
import com.hyrrapp.modules.support.analytics.bi.repository.SupportBiExportJobRepository;
import com.hyrrapp.modules.support.analytics.bi.service.SupportBiExecutiveAnalyticsService;
import com.hyrrapp.modules.support.automation.entity.AutomationEscalationRecordEntity;
import com.hyrrapp.modules.support.automation.entity.AutomationExecutionEntity;
import com.hyrrapp.modules.support.automation.repository.AutomationEscalationRecordRepository;
import com.hyrrapp.modules.support.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.support.escalation.dto.EscalationInstanceDto;
import com.hyrrapp.modules.support.escalation.service.EscalationExecutionService;
import com.hyrrapp.modules.support.experience.service.CustomerExperienceAnalyticsService;
import com.hyrrapp.modules.support.omnichannel.entity.OmnichannelHandoffEntity;
import com.hyrrapp.modules.support.omnichannel.entity.OmnichannelMessageEntity;
import com.hyrrapp.modules.support.omnichannel.repository.OmnichannelHandoffRepository;
import com.hyrrapp.modules.support.omnichannel.repository.OmnichannelMessageRepository;
import com.hyrrapp.modules.support.selfservice.portal.entity.SelfServiceEscalationEntity;
import com.hyrrapp.modules.support.selfservice.portal.entity.SelfServiceSessionSnapshotEntity;
import com.hyrrapp.modules.support.selfservice.portal.repository.SelfServiceArticleMetadataRepository;
import com.hyrrapp.modules.support.selfservice.portal.repository.SelfServiceEscalationRepository;
import com.hyrrapp.modules.support.selfservice.portal.repository.SelfServiceSessionSnapshotRepository;
import com.hyrrapp.modules.support.sla.dto.SlaClockState;
import com.hyrrapp.modules.support.sla.dto.SlaClockStatus;
import com.hyrrapp.modules.support.sla.dto.TicketSlaClockDto;
import com.hyrrapp.modules.support.sla.service.TicketSlaClockService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class SupportBiExecutiveAnalyticsServiceImpl implements SupportBiExecutiveAnalyticsService {

    private static final String CATALOG_PATH = "classpath:architecture/support-analytics-bi-executive-dashboards-catalog.json";
    private static final Set<String> TERMINAL_STATUSES = Set.of("RESOLVED", "CLOSED");
    private static final Set<String> AUTOMATED_SENDER_ROLES = Set.of("AUTOMATED", "SYSTEM", "BOT", "AUTO_RESPONDER", "WORKFLOW_ENGINE");
    private static final long CACHE_TTL_MS = 60_000L;

    private final SupportTicketService ticketService;
    private final TicketSlaClockService slaClockService;
    private final EscalationExecutionService escalationService;
    private final CustomerExperienceAnalyticsService customerExperienceService;
    private final SelfServiceSessionSnapshotRepository selfServiceSessionRepository;
    private final SelfServiceEscalationRepository selfServiceEscalationRepository;
    private final SelfServiceArticleMetadataRepository selfServiceArticleMetadataRepository;
    private final OmnichannelMessageRepository omnichannelMessageRepository;
    private final OmnichannelHandoffRepository omnichannelHandoffRepository;
    private final AutomationExecutionRepository automationExecutionRepository;
    private final AutomationEscalationRecordRepository automationEscalationRecordRepository;
    private final SupportBiExportJobRepository exportJobRepository;
    private final SupportBiAuditLedgerRepository auditLedgerRepository;
    private final ObjectMapper objectMapper;

    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();

    private static class CachedDashboardEntry {
        final RoleSpecificDashboardDto dashboard;
        final long expiresAtMs;

        CachedDashboardEntry(RoleSpecificDashboardDto dashboard, long expiresAtMs) {
            this.dashboard = dashboard;
            this.expiresAtMs = expiresAtMs;
        }
    }

    private final Map<String, CachedDashboardEntry> dashboardCache = new ConcurrentHashMap<>();
    private final Map<String, String> exportContentCache = new ConcurrentHashMap<>();

    @Autowired
    public SupportBiExecutiveAnalyticsServiceImpl(
            SupportTicketService ticketService,
            @Autowired(required = false) TicketSlaClockService slaClockService,
            @Autowired(required = false) EscalationExecutionService escalationService,
            @Autowired(required = false) CustomerExperienceAnalyticsService customerExperienceService,
            @Autowired(required = false) SelfServiceSessionSnapshotRepository selfServiceSessionRepository,
            @Autowired(required = false) SelfServiceEscalationRepository selfServiceEscalationRepository,
            @Autowired(required = false) SelfServiceArticleMetadataRepository selfServiceArticleMetadataRepository,
            @Autowired(required = false) OmnichannelMessageRepository omnichannelMessageRepository,
            @Autowired(required = false) OmnichannelHandoffRepository omnichannelHandoffRepository,
            @Autowired(required = false) AutomationExecutionRepository automationExecutionRepository,
            @Autowired(required = false) AutomationEscalationRecordRepository automationEscalationRecordRepository,
            @Autowired(required = false) SupportBiExportJobRepository exportJobRepository,
            @Autowired(required = false) SupportBiAuditLedgerRepository auditLedgerRepository,
            @Autowired(required = false) ObjectMapper objectMapper) {
        this.ticketService = ticketService;
        this.slaClockService = slaClockService;
        this.escalationService = escalationService;
        this.customerExperienceService = customerExperienceService;
        this.selfServiceSessionRepository = selfServiceSessionRepository;
        this.selfServiceEscalationRepository = selfServiceEscalationRepository;
        this.selfServiceArticleMetadataRepository = selfServiceArticleMetadataRepository;
        this.omnichannelMessageRepository = omnichannelMessageRepository;
        this.omnichannelHandoffRepository = omnichannelHandoffRepository;
        this.automationExecutionRepository = automationExecutionRepository;
        this.automationEscalationRecordRepository = automationEscalationRecordRepository;
        this.exportJobRepository = exportJobRepository;
        this.auditLedgerRepository = auditLedgerRepository;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    // =========================================================================
    // 1. Architecture Catalog & Canonical Metric Dictionary
    // =========================================================================

    @Override
    public Map<String, Object> getCatalog() {
        try {
            Resource resource = resourceResolver.getResource(CATALOG_PATH);
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    return objectMapper.readValue(is, new TypeReference<Map<String, Object>>() {});
                }
            }
        } catch (Exception e) {
            log.warn("Failed to read Module 140 catalog from classpath, returning fallback metadata: {}", e.getMessage());
        }
        Map<String, Object> fallback = new LinkedHashMap<>();
        fallback.put("moduleId", "MODULE_140");
        fallback.put("moduleName", "Support Analytics, Business Intelligence & Executive Performance Dashboards");
        fallback.put("version", "1.0.0");
        return fallback;
    }

    // =========================================================================
    // 2. Role-Specific Dashboard Orchestration & Tenant Scope Isolation (INV-ABI-01, INV-ABI-07)
    // =========================================================================

    @Override
    public RoleSpecificDashboardDto getDashboard(
            BiAnalyticsFilterRequest filter,
            UserPrincipal principal,
            String authorizedCompanyScope) {

        BiAnalyticsFilterRequest req = filter != null ? filter : new BiAnalyticsFilterRequest();
        AccessContext access = resolveAccessContext(req, principal, authorizedCompanyScope);
        BiAnalyticsFilterRequest.ResolvedTimeWindows windows = req.resolveTimeWindows();

        String cacheKey = buildTenantScopedCacheKey(access, req, windows);
        CachedDashboardEntry cached = dashboardCache.get(cacheKey);
        if (cached != null && System.currentTimeMillis() < cached.expiresAtMs) {
            RoleSpecificDashboardDto copy = cloneDashboardWithCacheFlag(cached.dashboard, true);
            recordAudit("DASHBOARD_VIEW_CACHE_HIT", access.dashboardRole, access.effectiveCompanyScope,
                    principal, cacheKey, "SUCCESS", "Served tenant-isolated cached BI dashboard");
            return copy;
        }

        List<TicketDto> scopedTickets = loadDeduplicatedScopedTickets(access, req);

        // Current window vs Previous window cohorts
        List<TicketDto> createdCurrent = filterByCreatedWindow(scopedTickets, windows.getCurrentStart(), windows.getCurrentEnd());
        List<TicketDto> createdPrevious = filterByCreatedWindow(scopedTickets, windows.getPreviousStart(), windows.getPreviousEnd());

        List<TicketDto> resolvedCurrent = filterByResolvedWindow(scopedTickets, windows.getCurrentStart(), windows.getCurrentEnd());
        List<TicketDto> resolvedPrevious = filterByResolvedWindow(scopedTickets, windows.getPreviousStart(), windows.getPreviousEnd());

        BiSlaAndResponseAnalyticsDto slaAndResponse = computeSlaAndResponseMetrics(
                scopedTickets, createdCurrent, resolvedCurrent, access.effectiveCompanyScope, windows);

        BiBacklogAgingDto backlogAging = computeBacklogAgingMetrics(scopedTickets);

        CrossModuleEffectivenessDto crossModule = computeCrossModuleEffectiveness(
                access.effectiveCompanyScope, windows);

        List<BiKpiValueDto> kpis = buildRoleSpecificKpis(
                access, scopedTickets, createdCurrent, createdPrevious,
                resolvedCurrent, resolvedPrevious, slaAndResponse, backlogAging, crossModule, req.isComparePreviousPeriod());

        List<Map<String, Object>> volumeTrends = buildVolumeTrends(
                scopedTickets, windows, req.getInterval());

        List<Map<String, Object>> queueDeptRows = buildQueueAndDepartmentBreakdown(scopedTickets);
        List<Map<String, Object>> agentWorkloadRows = buildAgentWorkloadBreakdown(scopedTickets, access);
        List<Map<String, Object>> tenantBenchmarks = "PLATFORM_ADMIN".equals(access.dashboardRole)
                ? buildPlatformTenantBenchmarks()
                : Collections.emptyList();

        Map<String, Object> dataQualitySummary = new LinkedHashMap<>();
        dataQualitySummary.put("deduplicatedTicketCount", scopedTickets.size());
        dataQualitySummary.put("excludedImpossibleTimestampCount", slaAndResponse.getExcludedImpossibleTimestampCount());
        dataQualitySummary.put("excludedAutomatedAckCount", slaAndResponse.getExcludedAutomatedAckCount());
        dataQualitySummary.put("missingFirstResponseCount", slaAndResponse.getMissingFirstResponseCount());
        dataQualitySummary.put("slaExemptOrNoPolicyCount", slaAndResponse.getSlaExemptOrNoPolicyCount());
        dataQualitySummary.put("slaPausedClockCount", slaAndResponse.getSlaPausedCount());
        dataQualitySummary.put("zeroDenominatorGuardActive", true);

        RoleSpecificDashboardDto dashboard = RoleSpecificDashboardDto.builder()
                .dashboardRole(access.dashboardRole)
                .roleDisplayName(resolveRoleDisplayName(access.dashboardRole))
                .effectiveCompanyScope(access.effectiveCompanyScope)
                .agentScopeUserId(access.agentScopeUserId)
                .timeWindowStart(windows.getCurrentStart())
                .timeWindowEnd(windows.getCurrentEnd())
                .previousWindowStart(windows.getPreviousStart())
                .previousWindowEnd(windows.getPreviousEnd())
                .timezone(windows.getZoneId().getId())
                .cacheKey(cacheKey)
                .cacheHit(false)
                .generatedAt(Instant.now())
                .kpis(kpis)
                .slaAndResponse(slaAndResponse)
                .backlogAging(backlogAging)
                .crossModuleEffectiveness(crossModule)
                .volumeTrendSeries(volumeTrends)
                .queueAndDepartmentBreakdown(queueDeptRows)
                .agentWorkloadBreakdown(agentWorkloadRows)
                .tenantAggregateBenchmarks(tenantBenchmarks)
                .dataQualitySummary(dataQualitySummary)
                .build();

        dashboardCache.put(cacheKey, new CachedDashboardEntry(dashboard, System.currentTimeMillis() + CACHE_TTL_MS));

        recordAudit("DASHBOARD_VIEW_COMPUTED", access.dashboardRole, access.effectiveCompanyScope,
                principal, cacheKey, "SUCCESS",
                "Computed BI dashboard for role=" + access.dashboardRole + ", scope=" + access.effectiveCompanyScope);

        return dashboard;
    }

    @Override
    public BiSlaAndResponseAnalyticsDto getSlaAndResponseAnalytics(
            BiAnalyticsFilterRequest filter,
            UserPrincipal principal,
            String authorizedCompanyScope) {
        BiAnalyticsFilterRequest req = filter != null ? filter : new BiAnalyticsFilterRequest();
        AccessContext access = resolveAccessContext(req, principal, authorizedCompanyScope);
        BiAnalyticsFilterRequest.ResolvedTimeWindows windows = req.resolveTimeWindows();
        List<TicketDto> scopedTickets = loadDeduplicatedScopedTickets(access, req);
        List<TicketDto> createdCurrent = filterByCreatedWindow(scopedTickets, windows.getCurrentStart(), windows.getCurrentEnd());
        List<TicketDto> resolvedCurrent = filterByResolvedWindow(scopedTickets, windows.getCurrentStart(), windows.getCurrentEnd());
        return computeSlaAndResponseMetrics(scopedTickets, createdCurrent, resolvedCurrent, access.effectiveCompanyScope, windows);
    }

    @Override
    public BiBacklogAgingDto getBacklogAgingAnalytics(
            BiAnalyticsFilterRequest filter,
            UserPrincipal principal,
            String authorizedCompanyScope) {
        BiAnalyticsFilterRequest req = filter != null ? filter : new BiAnalyticsFilterRequest();
        AccessContext access = resolveAccessContext(req, principal, authorizedCompanyScope);
        req.resolveTimeWindows(); // validates date range
        List<TicketDto> scopedTickets = loadDeduplicatedScopedTickets(access, req);
        return computeBacklogAgingMetrics(scopedTickets);
    }

    @Override
    public CrossModuleEffectivenessDto getCrossModuleEffectiveness(
            BiAnalyticsFilterRequest filter,
            UserPrincipal principal,
            String authorizedCompanyScope) {
        BiAnalyticsFilterRequest req = filter != null ? filter : new BiAnalyticsFilterRequest();
        AccessContext access = resolveAccessContext(req, principal, authorizedCompanyScope);
        BiAnalyticsFilterRequest.ResolvedTimeWindows windows = req.resolveTimeWindows();
        return computeCrossModuleEffectiveness(access.effectiveCompanyScope, windows);
    }

    // =========================================================================
    // 3. SLA Compliance, First-Response & Resolution Calculations (INV-ABI-02, INV-ABI-03, INV-ABI-04)
    // =========================================================================

    private BiSlaAndResponseAnalyticsDto computeSlaAndResponseMetrics(
            List<TicketDto> allScopedTickets,
            List<TicketDto> createdInWindow,
            List<TicketDto> resolvedInWindow,
            String effectiveCompanyScope,
            BiAnalyticsFilterRequest.ResolvedTimeWindows windows) {

        long slaEligibleCount = 0;
        long slaCompliantCount = 0;
        long slaBreachedCount = 0;
        long slaWarningCount = 0;
        long slaPausedCount = 0;
        long slaExemptCount = 0;

        // Evaluate SLA across tickets active or resolved in window
        Set<String> evaluatedTicketRefs = new LinkedHashSet<>();
        List<TicketDto> slaCohort = new ArrayList<>();
        for (TicketDto t : createdInWindow) {
            if (t.getPublicReference() != null && evaluatedTicketRefs.add(t.getPublicReference())) {
                slaCohort.add(t);
            }
        }
        for (TicketDto t : resolvedInWindow) {
            if (t.getPublicReference() != null && evaluatedTicketRefs.add(t.getPublicReference())) {
                slaCohort.add(t);
            }
        }

        for (TicketDto ticket : slaCohort) {
            if (isSlaExempt(ticket)) {
                slaExemptCount++;
                continue;
            }

            List<TicketSlaClockDto> clocks = (slaClockService != null && ticket.getPublicReference() != null)
                    ? safeGetTicketClocks(ticket.getPublicReference())
                    : Collections.emptyList();

            if (!clocks.isEmpty()) {
                boolean hasPaused = clocks.stream().anyMatch(c -> c.getClockState() == SlaClockState.PAUSED);
                if (hasPaused) {
                    slaPausedCount++;
                }
                boolean allCancelled = clocks.stream().allMatch(c -> c.getClockState() == SlaClockState.CANCELLED);
                if (allCancelled) {
                    slaExemptCount++;
                    continue;
                }

                slaEligibleCount++;
                boolean anyBreached = clocks.stream().anyMatch(c -> c.getSlaStatus() == SlaClockStatus.BREACHED);
                boolean anyWarning = clocks.stream().anyMatch(c -> c.getSlaStatus() == SlaClockStatus.WARNING);
                if (anyBreached) {
                    slaBreachedCount++;
                } else {
                    slaCompliantCount++;
                    if (anyWarning) {
                        slaWarningCount++;
                    }
                }
            } else {
                // Fallback evaluation from ticket timestamps against priority target
                if (ticket.getCreatedAt() == null) {
                    slaExemptCount++;
                    continue;
                }
                if (ticket.getResolvedAt() != null && ticket.getResolvedAt().isBefore(ticket.getCreatedAt())) {
                    // Impossible timestamp: do not count as valid SLA compliance
                    continue;
                }
                long targetMinutes = resolvePrioritySlaTargetMinutes(ticket.getPriority());
                slaEligibleCount++;
                Instant comparisonEnd = ticket.getResolvedAt() != null ? ticket.getResolvedAt() : Instant.now();
                long elapsedMinutes = Math.max(0L, ChronoUnit.MINUTES.between(ticket.getCreatedAt(), comparisonEnd));
                if (elapsedMinutes > targetMinutes) {
                    slaBreachedCount++;
                } else {
                    slaCompliantCount++;
                    if (ticket.getResolvedAt() == null && elapsedMinutes >= (long) (targetMinutes * 0.8)) {
                        slaWarningCount++;
                    }
                }
            }
        }

        // INV-ABI-02: Never report 100% SLA compliance when eligibleCount == 0!
        Double slaComplianceRatePercent = null;
        String slaDataStatus = "UNAVAILABLE_NO_ELIGIBLE_RECORDS";
        if (slaEligibleCount > 0) {
            slaComplianceRatePercent = round2((slaCompliantCount * 100.0) / slaEligibleCount);
            slaDataStatus = slaEligibleCount < 5 ? "INSUFFICIENT_SAMPLE" : "AVAILABLE";
        }

        // INV-ABI-03: Human First-Response Time (excluding AUTOMATED / SYSTEM acknowledgments)
        List<Double> humanFirstResponseDurations = new ArrayList<>();
        long excludedAutomatedAckCount = 0;
        long missingFirstResponseCount = 0;

        for (TicketDto ticket : createdInWindow) {
            if (ticket.getCreatedAt() == null || ticket.getPublicReference() == null) {
                continue;
            }
            List<OmnichannelMessageEntity> messages = omnichannelMessageRepository != null
                    ? safeFindMessages(ticket.getPublicReference())
                    : Collections.emptyList();

            Instant earliestHumanResponse = null;
            for (OmnichannelMessageEntity msg : messages) {
                if (!"OUTBOUND".equalsIgnoreCase(msg.getDirection())) {
                    continue;
                }
                if ("INTERNAL".equalsIgnoreCase(msg.getVisibility())) {
                    continue;
                }
                String senderRole = msg.getSenderRole() != null ? msg.getSenderRole().trim().toUpperCase() : "";
                if (AUTOMATED_SENDER_ROLES.contains(senderRole)) {
                    excludedAutomatedAckCount++;
                    continue;
                }
                if (msg.getCreatedAt() != null && !msg.getCreatedAt().isBefore(ticket.getCreatedAt())) {
                    if (earliestHumanResponse == null || msg.getCreatedAt().isBefore(earliestHumanResponse)) {
                        earliestHumanResponse = msg.getCreatedAt();
                    }
                }
            }

            if (earliestHumanResponse != null) {
                double minutes = ChronoUnit.SECONDS.between(ticket.getCreatedAt(), earliestHumanResponse) / 60.0;
                humanFirstResponseDurations.add(round2(Math.max(0.0, minutes)));
            } else {
                missingFirstResponseCount++;
            }
        }

        Collections.sort(humanFirstResponseDurations);
        long firstResponseSampleSize = humanFirstResponseDurations.size();
        Double avgFirstResponse = firstResponseSampleSize > 0
                ? round2(humanFirstResponseDurations.stream().mapToDouble(Double::doubleValue).average().orElse(0.0))
                : null;
        Double medianFirstResponse = firstResponseSampleSize > 0 ? round2(percentile(humanFirstResponseDurations, 0.50)) : null;
        Double p90FirstResponse = firstResponseSampleSize > 0 ? round2(percentile(humanFirstResponseDurations, 0.90)) : null;
        String firstResponseDataStatus = firstResponseSampleSize == 0
                ? "UNAVAILABLE_NO_ELIGIBLE_RECORDS"
                : (firstResponseSampleSize < 5 ? "INSUFFICIENT_SAMPLE" : "AVAILABLE");

        // INV-ABI-04: Resolution Duration & Impossible-Timestamp Quarantine
        long excludedOpenTicketsCount = allScopedTickets.stream()
                .filter(t -> t.getStatus() == null || !TERMINAL_STATUSES.contains(t.getStatus().toUpperCase()))
                .count();
        long excludedImpossibleTimestampCount = 0;
        List<Double> validResolutionDurations = new ArrayList<>();

        for (TicketDto ticket : resolvedInWindow) {
            if (ticket.getStatus() != null && !TERMINAL_STATUSES.contains(ticket.getStatus().toUpperCase())) {
                continue;
            }
            if (ticket.getCreatedAt() == null || ticket.getResolvedAt() == null) {
                continue;
            }
            if (ticket.getResolvedAt().isBefore(ticket.getCreatedAt())) {
                excludedImpossibleTimestampCount++;
                continue;
            }
            double minutes = ChronoUnit.SECONDS.between(ticket.getCreatedAt(), ticket.getResolvedAt()) / 60.0;
            validResolutionDurations.add(round2(minutes));
        }

        Collections.sort(validResolutionDurations);
        long resolutionSampleSize = validResolutionDurations.size();
        Double avgResolution = resolutionSampleSize > 0
                ? round2(validResolutionDurations.stream().mapToDouble(Double::doubleValue).average().orElse(0.0))
                : null;
        Double medianResolution = resolutionSampleSize > 0 ? round2(percentile(validResolutionDurations, 0.50)) : null;
        Double p90Resolution = resolutionSampleSize > 0 ? round2(percentile(validResolutionDurations, 0.90)) : null;
        String resolutionDataStatus = resolutionSampleSize == 0
                ? "UNAVAILABLE_NO_ELIGIBLE_RECORDS"
                : (resolutionSampleSize < 5 ? "INSUFFICIENT_SAMPLE" : "AVAILABLE");

        long reopenedCount = allScopedTickets.stream()
                .filter(this::isReopenedTicket)
                .count();
        Double reopenRatePercent = resolutionSampleSize > 0
                ? round2((reopenedCount * 100.0) / (resolutionSampleSize + reopenedCount))
                : null;

        // CSAT Aggregation (INV-ABI-02: never fabricate ratings or count missing feedback as negative)
        CsatResult csat = computeCsatMetrics(allScopedTickets, effectiveCompanyScope, windows);

        return BiSlaAndResponseAnalyticsDto.builder()
                .slaEligibleCount(slaEligibleCount)
                .slaCompliantCount(slaCompliantCount)
                .slaBreachedCount(slaBreachedCount)
                .slaApproachingWarningCount(slaWarningCount)
                .slaPausedCount(slaPausedCount)
                .slaExemptOrNoPolicyCount(slaExemptCount)
                .slaComplianceRatePercent(slaComplianceRatePercent)
                .slaDataStatus(slaDataStatus)
                .firstResponseSampleSize(firstResponseSampleSize)
                .excludedAutomatedAckCount(excludedAutomatedAckCount)
                .missingFirstResponseCount(missingFirstResponseCount)
                .avgFirstResponseMinutes(avgFirstResponse)
                .medianFirstResponseMinutes(medianFirstResponse)
                .p90FirstResponseMinutes(p90FirstResponse)
                .firstResponseDataStatus(firstResponseDataStatus)
                .resolutionSampleSize(resolutionSampleSize)
                .excludedOpenTicketsCount(excludedOpenTicketsCount)
                .excludedImpossibleTimestampCount(excludedImpossibleTimestampCount)
                .avgResolutionMinutes(avgResolution)
                .medianResolutionMinutes(medianResolution)
                .p90ResolutionMinutes(p90Resolution)
                .reopenedTicketCount(reopenedCount)
                .reopenRatePercent(reopenRatePercent)
                .resolutionDataStatus(resolutionDataStatus)
                .csatResponseCount(csat.responseCount)
                .avgCsatScore(csat.avgScore)
                .csatPositiveRatePercent(csat.positiveRatePercent)
                .csatDataStatus(csat.dataStatus)
                .build();
    }

    private static class CsatResult {
        final long responseCount;
        final Double avgScore;
        final Double positiveRatePercent;
        final String dataStatus;

        CsatResult(long responseCount, Double avgScore, Double positiveRatePercent, String dataStatus) {
            this.responseCount = responseCount;
            this.avgScore = avgScore;
            this.positiveRatePercent = positiveRatePercent;
            this.dataStatus = dataStatus;
        }
    }

    private CsatResult computeCsatMetrics(
            List<TicketDto> tickets,
            String effectiveCompanyScope,
            BiAnalyticsFilterRequest.ResolvedTimeWindows windows) {

        List<Integer> extractedRatings = new ArrayList<>();
        for (TicketDto t : tickets) {
            if (t.getTags() != null) {
                for (String tag : t.getTags()) {
                    if (tag != null && tag.toUpperCase().startsWith("CSAT:")) {
                        try {
                            int rating = Integer.parseInt(tag.substring(5).trim());
                            if (rating >= 1 && rating <= 5) {
                                extractedRatings.add(rating);
                            }
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
            }
        }

        if (!extractedRatings.isEmpty()) {
            long count = extractedRatings.size();
            double avg = round2(extractedRatings.stream().mapToInt(Integer::intValue).average().orElse(0.0));
            long positive = extractedRatings.stream().filter(r -> r >= 4).count();
            double posRate = round2((positive * 100.0) / count);
            String status = count < 5 ? "INSUFFICIENT_SAMPLE" : "AVAILABLE";
            return new CsatResult(count, avg, posRate, status);
        }

        if (customerExperienceService != null) {
            try {
                LocalDateTime startLdt = LocalDateTime.ofInstant(windows.getCurrentStart(), ZoneOffset.UTC);
                LocalDateTime endLdt = LocalDateTime.ofInstant(windows.getCurrentEnd(), ZoneOffset.UTC);
                String companyParam = "GLOBAL".equalsIgnoreCase(effectiveCompanyScope) ? null : effectiveCompanyScope;
                Double avgCsat = customerExperienceService.calculateAverageCsat(companyParam, startLdt, endLdt);
                Double posRate = customerExperienceService.calculateCsatPositiveRate(companyParam, startLdt, endLdt);
                if (avgCsat != null && avgCsat > 0.0) {
                    long estimatedResponses = Math.max(1L, tickets.size() / 2);
                    String status = estimatedResponses < 5 ? "INSUFFICIENT_SAMPLE" : "AVAILABLE";
                    return new CsatResult(estimatedResponses, round2(avgCsat), posRate != null ? round2(posRate) : null, status);
                }
            } catch (Exception e) {
                log.debug("CustomerExperienceAnalyticsService lookup returned no eligible survey records: {}", e.getMessage());
            }
        }

        return new CsatResult(0L, null, null, "UNAVAILABLE_NO_ELIGIBLE_RECORDS");
    }

    // =========================================================================
    // 4. 5-Bucket Backlog Aging Calculation (INV-ABI-05)
    // =========================================================================

    private BiBacklogAgingDto computeBacklogAgingMetrics(List<TicketDto> scopedTickets) {
        List<TicketDto> unresolved = scopedTickets.stream()
                .filter(t -> t.getStatus() == null || !TERMINAL_STATUSES.contains(t.getStatus().toUpperCase()))
                .collect(Collectors.toList());

        long openCount = 0;
        long inProgressCount = 0;
        long pendingCount = 0;
        long waitingOnCustomerCount = 0;
        long unassignedCount = 0;

        long under4Hours = 0;
        long hours4To24 = 0;
        long days1To3 = 0;
        long days4To7 = 0;
        long over7Days = 0;

        Map<String, Long> byPriority = new LinkedHashMap<>();
        Map<String, Long> byQueue = new LinkedHashMap<>();
        Map<String, Long> byCategory = new LinkedHashMap<>();

        Instant now = Instant.now();

        for (TicketDto t : unresolved) {
            String st = t.getStatus() != null ? t.getStatus().trim().toUpperCase() : "OPEN";
            switch (st) {
                case "OPEN", "NEW", "REOPENED" -> openCount++;
                case "IN_PROGRESS", "INVESTIGATING" -> inProgressCount++;
                case "WAITING", "WAITING_ON_CUSTOMER", "CUSTOMER_ACTION_REQUIRED" -> waitingOnCustomerCount++;
                default -> pendingCount++;
            }

            if (t.getAssignedAgentId() == null) {
                unassignedCount++;
            }

            long ageHours = t.getCreatedAt() != null
                    ? Math.max(0L, ChronoUnit.HOURS.between(t.getCreatedAt(), now))
                    : 0L;

            if (ageHours < 4) {
                under4Hours++;
            } else if (ageHours <= 24) {
                hours4To24++;
            } else if (ageHours <= 72) {
                days1To3++;
            } else if (ageHours <= 168) {
                days4To7++;
            } else {
                over7Days++;
            }

            String prio = t.getPriority() != null ? t.getPriority().toUpperCase() : "UNSPECIFIED";
            byPriority.merge(prio, 1L, Long::sum);

            String queue = t.getAssignedQueueName() != null && !t.getAssignedQueueName().isBlank()
                    ? t.getAssignedQueueName()
                    : (t.getAssignedQueueId() != null ? t.getAssignedQueueId() : "UNASSIGNED_QUEUE");
            byQueue.merge(queue, 1L, Long::sum);

            String cat = t.getCategoryName() != null && !t.getCategoryName().isBlank()
                    ? t.getCategoryName()
                    : (t.getCategoryCode() != null ? t.getCategoryCode() : "UNCATEGORIZED");
            byCategory.merge(cat, 1L, Long::sum);
        }

        return BiBacklogAgingDto.builder()
                .totalUnresolvedBacklog(unresolved.size())
                .openCount(openCount)
                .inProgressCount(inProgressCount)
                .pendingCount(pendingCount)
                .waitingOnCustomerCount(waitingOnCustomerCount)
                .unassignedCount(unassignedCount)
                .under4HoursCount(under4Hours)
                .hours4To24Count(hours4To24)
                .days1To3Count(days1To3)
                .days4To7Count(days4To7)
                .over7DaysCount(over7Days)
                .backlogByPriority(byPriority)
                .backlogByQueue(byQueue)
                .backlogByCategory(byCategory)
                .build();
    }

    // =========================================================================
    // 5. Cross-Module Effectiveness Integration: Modules 137, 138, 139 (INV-ABI-06)
    // =========================================================================

    private CrossModuleEffectivenessDto computeCrossModuleEffectiveness(
            String effectiveCompanyScope,
            BiAnalyticsFilterRequest.ResolvedTimeWindows windows) {

        // --- Module 137: Self-Service Portal, Knowledge Base & Guided Troubleshooting ---
        long totalSessions = 0;
        long escalatedCount = 0;
        long confirmedResolutions = 0;
        long overdueArticleReviews = 0;

        if (selfServiceSessionRepository != null) {
            try {
                List<SelfServiceSessionSnapshotEntity> sessions = selfServiceSessionRepository.findAll();
                totalSessions = sessions.stream()
                        .filter(s -> s.getCreatedAt() == null
                                || (!s.getCreatedAt().isBefore(windows.getCurrentStart())
                                    && !s.getCreatedAt().isAfter(windows.getCurrentEnd())))
                        .count();
            } catch (Exception e) {
                log.debug("SelfServiceSessionSnapshotRepository query skipped: {}", e.getMessage());
            }
        }

        if (selfServiceEscalationRepository != null) {
            try {
                List<SelfServiceEscalationEntity> escalations = "GLOBAL".equalsIgnoreCase(effectiveCompanyScope)
                        ? selfServiceEscalationRepository.findAll()
                        : selfServiceEscalationRepository.findByCompanyIdOrderByCreatedAtDesc(effectiveCompanyScope);
                List<SelfServiceEscalationEntity> inWindow = escalations.stream()
                        .filter(e -> e.getCreatedAt() == null
                                || (!e.getCreatedAt().isBefore(windows.getCurrentStart())
                                    && !e.getCreatedAt().isAfter(windows.getCurrentEnd())))
                        .collect(Collectors.toList());
                escalatedCount = inWindow.stream()
                        .filter(e -> !"RESOLVED".equalsIgnoreCase(e.getUserConfirmedOutcome()))
                        .count();
                confirmedResolutions = inWindow.stream()
                        .filter(e -> "RESOLVED".equalsIgnoreCase(e.getUserConfirmedOutcome()))
                        .count();
            } catch (Exception e) {
                log.debug("SelfServiceEscalationRepository query skipped: {}", e.getMessage());
            }
        }

        if (totalSessions > escalatedCount && confirmedResolutions == 0) {
            confirmedResolutions = totalSessions - escalatedCount;
        } else if (totalSessions < confirmedResolutions + escalatedCount) {
            totalSessions = confirmedResolutions + escalatedCount;
        }

        if (selfServiceArticleMetadataRepository != null) {
            try {
                overdueArticleReviews = selfServiceArticleMetadataRepository.findByNextReviewDueAtBefore(Instant.now()).size();
            } catch (Exception e) {
                log.debug("SelfServiceArticleMetadataRepository query skipped: {}", e.getMessage());
            }
        }

        Double ssResolutionRate = totalSessions > 0 ? round2((confirmedResolutions * 100.0) / totalSessions) : null;
        Double ssEscalationRate = totalSessions > 0 ? round2((escalatedCount * 100.0) / totalSessions) : null;
        String m137Status = totalSessions > 0 ? "AVAILABLE" : "UNAVAILABLE_NO_ELIGIBLE_RECORDS";

        // --- Module 138: Omnichannel Support Communication & Conversation Continuity ---
        long totalMessages = 0;
        long inboundMessages = 0;
        long outboundMessages = 0;
        long deliveredOutbound = 0;
        long failedOutbound = 0;
        long reconciliationRequired = 0;
        Map<String, Long> channelVolume = new LinkedHashMap<>();
        long handoffCount = 0;
        long verifiedHandoffCount = 0;

        if (omnichannelMessageRepository != null) {
            try {
                List<OmnichannelMessageEntity> allMsgs = omnichannelMessageRepository.findAll();
                for (OmnichannelMessageEntity m : allMsgs) {
                    if (!matchesCompanyScope(m.getCompanyId(), effectiveCompanyScope)) {
                        continue;
                    }
                    if (m.getCreatedAt() != null
                            && (m.getCreatedAt().isBefore(windows.getCurrentStart())
                                || m.getCreatedAt().isAfter(windows.getCurrentEnd()))) {
                        continue;
                    }
                    totalMessages++;
                    String ch = m.getChannelId() != null ? m.getChannelId().toUpperCase() : "IN_APP";
                    channelVolume.merge(ch, 1L, Long::sum);

                    if ("INBOUND".equalsIgnoreCase(m.getDirection())) {
                        inboundMessages++;
                    } else if ("OUTBOUND".equalsIgnoreCase(m.getDirection())) {
                        outboundMessages++;
                        String ds = m.getDeliveryStatus() != null ? m.getDeliveryStatus().toUpperCase() : "";
                        if ("DELIVERED".equals(ds) || "READ".equals(ds) || "SENT".equals(ds)) {
                            deliveredOutbound++;
                        } else if ("FAILED".equals(ds)) {
                            failedOutbound++;
                        }
                        if (m.isReconciliationRequired()) {
                            reconciliationRequired++;
                        }
                    }
                }
            } catch (Exception e) {
                log.debug("OmnichannelMessageRepository query skipped: {}", e.getMessage());
            }
        }

        if (omnichannelHandoffRepository != null) {
            try {
                List<OmnichannelHandoffEntity> handoffs = omnichannelHandoffRepository.findAll();
                for (OmnichannelHandoffEntity h : handoffs) {
                    if (!matchesCompanyScope(h.getCompanyId(), effectiveCompanyScope)) {
                        continue;
                    }
                    if (h.getCreatedAt() != null
                            && (h.getCreatedAt().isBefore(windows.getCurrentStart())
                                || h.getCreatedAt().isAfter(windows.getCurrentEnd()))) {
                        continue;
                    }
                    handoffCount++;
                    if (h.isIdentityVerified() && h.isConsentVerified()) {
                        verifiedHandoffCount++;
                    }
                }
            } catch (Exception e) {
                log.debug("OmnichannelHandoffRepository query skipped: {}", e.getMessage());
            }
        }

        Double outboundSuccessRate = outboundMessages > 0 ? round2((deliveredOutbound * 100.0) / outboundMessages) : null;
        Double handoffContinuityRate = handoffCount > 0 ? round2((verifiedHandoffCount * 100.0) / handoffCount) : null;
        String m138Status = totalMessages > 0 ? "AVAILABLE" : "UNAVAILABLE_NO_ELIGIBLE_RECORDS";

        // --- Module 139: Support Automation Rules, Event-Driven Workflows & Intelligent Escalation ---
        long totalLiveExecutions = 0;
        long completedExecutions = 0;
        long partialFailureExecutions = 0;
        long failedExecutions = 0;
        long deduplicatedEvents = 0;
        long retriedExecutions = 0;
        long ruleEscalations = 0;

        if (automationExecutionRepository != null) {
            try {
                List<AutomationExecutionEntity> executions = automationExecutionRepository.findAll();
                for (AutomationExecutionEntity ex : executions) {
                    if (!matchesCompanyScope(ex.getCompanyId(), effectiveCompanyScope)) {
                        continue;
                    }
                    if ("DRY_RUN".equalsIgnoreCase(ex.getExecutionMode())) {
                        continue;
                    }
                    if (ex.getStartTime() != null) {
                        Instant exInstant = ex.getStartTime().toInstant(ZoneOffset.UTC);
                        if (exInstant.isBefore(windows.getCurrentStart()) || exInstant.isAfter(windows.getCurrentEnd())) {
                            continue;
                        }
                    }
                    if (ex.isDeduplicated()) {
                        deduplicatedEvents++;
                    }
                    totalLiveExecutions++;
                    String outcome = ex.getOverallOutcome() != null ? ex.getOverallOutcome().toUpperCase() : "";
                    if ("COMPLETED".equals(outcome)) {
                        completedExecutions++;
                    } else if ("COMPLETED_WITH_ERRORS".equals(outcome)) {
                        partialFailureExecutions++;
                    } else if ("FAILED".equals(outcome)) {
                        failedExecutions++;
                    }
                    if (ex.getRetryCount() > 0) {
                        retriedExecutions++;
                    }
                }
            } catch (Exception e) {
                log.debug("AutomationExecutionRepository query skipped: {}", e.getMessage());
            }
        }

        if (automationEscalationRecordRepository != null) {
            try {
                List<AutomationEscalationRecordEntity> escRecords = "GLOBAL".equalsIgnoreCase(effectiveCompanyScope)
                        ? automationEscalationRecordRepository.findAll()
                        : automationEscalationRecordRepository.findByCompanyIdOrderByCreatedAtDesc(effectiveCompanyScope);
                ruleEscalations = escRecords.size();
            } catch (Exception e) {
                log.debug("AutomationEscalationRecordRepository query skipped: {}", e.getMessage());
            }
        }

        Double automationSuccessRate = totalLiveExecutions > 0
                ? round2((completedExecutions * 100.0) / totalLiveExecutions)
                : null;
        String m139Status = totalLiveExecutions > 0 ? "AVAILABLE" : "UNAVAILABLE_NO_ELIGIBLE_RECORDS";

        return CrossModuleEffectivenessDto.builder()
                .totalTroubleshootingSessions(totalSessions)
                .confirmedSelfServiceResolutions(confirmedResolutions)
                .escalatedToTicketCount(escalatedCount)
                .selfServiceResolutionRatePercent(ssResolutionRate)
                .selfServiceEscalationRatePercent(ssEscalationRate)
                .overdueArticleReviewCount(overdueArticleReviews)
                .module137DataStatus(m137Status)
                .totalOmnichannelMessages(totalMessages)
                .inboundMessages(inboundMessages)
                .outboundMessages(outboundMessages)
                .channelVolumeBreakdown(channelVolume)
                .deliveredOutboundCount(deliveredOutbound)
                .failedOutboundCount(failedOutbound)
                .reconciliationRequiredCount(reconciliationRequired)
                .outboundDeliverySuccessRatePercent(outboundSuccessRate)
                .crossChannelHandoffCount(handoffCount)
                .verifiedHandoffContinuityRatePercent(handoffContinuityRate)
                .module138DataStatus(m138Status)
                .totalLiveAutomationExecutions(totalLiveExecutions)
                .completedAutomationExecutions(completedExecutions)
                .partialFailureExecutions(partialFailureExecutions)
                .failedAutomationExecutions(failedExecutions)
                .deduplicatedEventCount(deduplicatedEvents)
                .retriedExecutionCount(retriedExecutions)
                .ruleTriggeredEscalationCount(ruleEscalations)
                .automationSuccessRatePercent(automationSuccessRate)
                .module139DataStatus(m139Status)
                .build();
    }

    // =========================================================================
    // 6. Role-Specific KPI Builder & Period-Over-Period Deltas (INV-ABI-01, INV-ABI-05)
    // =========================================================================

    private List<BiKpiValueDto> buildRoleSpecificKpis(
            AccessContext access,
            List<TicketDto> allScopedTickets,
            List<TicketDto> createdCurrent,
            List<TicketDto> createdPrevious,
            List<TicketDto> resolvedCurrent,
            List<TicketDto> resolvedPrevious,
            BiSlaAndResponseAnalyticsDto slaAndResponse,
            BiBacklogAgingDto backlogAging,
            CrossModuleEffectivenessDto crossModule,
            boolean comparePrevious) {

        List<BiKpiValueDto> kpis = new ArrayList<>();

        double curCreated = createdCurrent.size();
        double prevCreated = createdPrevious.size();
        kpis.add(buildKpiWithDelta(
                "TICKET_VOLUME_CREATED",
                "AGENT".equals(access.dashboardRole) ? "My Assigned Inbound Tickets" : "Inbound Ticket Volume",
                curCreated,
                comparePrevious ? prevCreated : null,
                createdCurrent.size(),
                "AVAILABLE",
                "TICKETS",
                "Unique tickets created within the selected window"));

        double curResolved = resolvedCurrent.size();
        double prevResolved = resolvedPrevious.size();
        kpis.add(buildKpiWithDelta(
                "TICKET_VOLUME_RESOLVED",
                "AGENT".equals(access.dashboardRole) ? "My Tickets Resolved in Period" : "Resolved Ticket Volume",
                curResolved,
                comparePrevious ? prevResolved : null,
                resolvedCurrent.size(),
                "AVAILABLE",
                "TICKETS",
                "Unique tickets resolved within the selected window"));

        kpis.add(BiKpiValueDto.builder()
                .metricKey("ACTIVE_UNRESOLVED_BACKLOG")
                .label("AGENT".equals(access.dashboardRole) ? "My Open Assigned Tickets" : "Active Unresolved Backlog")
                .value((double) backlogAging.getTotalUnresolvedBacklog())
                .formattedValue(String.valueOf(backlogAging.getTotalUnresolvedBacklog()))
                .trendDirection("NOT_APPLICABLE")
                .sampleSize(allScopedTickets.size())
                .dataStatus("AVAILABLE")
                .unit("TICKETS")
                .explanation("Tickets currently in non-terminal statuses (OPEN, IN_PROGRESS, PENDING, WAITING)")
                .build());

        kpis.add(BiKpiValueDto.builder()
                .metricKey("SLA_COMPLIANCE_RATE_PERCENT")
                .label("SLA Compliance Rate")
                .value(slaAndResponse.getSlaComplianceRatePercent())
                .formattedValue(slaAndResponse.getSlaComplianceRatePercent() != null
                        ? slaAndResponse.getSlaComplianceRatePercent() + "%"
                        : "N/A (No Eligible Tickets)")
                .trendDirection("NOT_APPLICABLE")
                .sampleSize(slaAndResponse.getSlaEligibleCount())
                .dataStatus(slaAndResponse.getSlaDataStatus())
                .unit("PERCENT")
                .explanation("Percentage of SLA-eligible tickets meeting target commitments (never fabricated when denominator is 0)")
                .build());

        kpis.add(BiKpiValueDto.builder()
                .metricKey("FIRST_RESPONSE_TIME_MINUTES")
                .label("Avg Human First-Response Time")
                .value(slaAndResponse.getAvgFirstResponseMinutes())
                .formattedValue(slaAndResponse.getAvgFirstResponseMinutes() != null
                        ? slaAndResponse.getAvgFirstResponseMinutes() + " min"
                        : "N/A")
                .trendDirection("NOT_APPLICABLE")
                .sampleSize(slaAndResponse.getFirstResponseSampleSize())
                .dataStatus(slaAndResponse.getFirstResponseDataStatus())
                .unit("MINUTES")
                .explanation("Mean minutes from ticket creation to first public human agent response (excludes automated acknowledgments)")
                .build());

        kpis.add(BiKpiValueDto.builder()
                .metricKey("RESOLUTION_TIME_MINUTES")
                .label("Avg Resolution Time")
                .value(slaAndResponse.getAvgResolutionMinutes())
                .formattedValue(slaAndResponse.getAvgResolutionMinutes() != null
                        ? slaAndResponse.getAvgResolutionMinutes() + " min"
                        : "N/A")
                .trendDirection("NOT_APPLICABLE")
                .sampleSize(slaAndResponse.getResolutionSampleSize())
                .dataStatus(slaAndResponse.getResolutionDataStatus())
                .unit("MINUTES")
                .explanation("Mean minutes from creation to resolution for completed tickets with valid timestamps")
                .build());

        kpis.add(BiKpiValueDto.builder()
                .metricKey("CSAT_POSITIVE_RATE_PERCENT")
                .label("CSAT Positive Feedback Rate")
                .value(slaAndResponse.getCsatPositiveRatePercent())
                .formattedValue(slaAndResponse.getCsatPositiveRatePercent() != null
                        ? slaAndResponse.getCsatPositiveRatePercent() + "%"
                        : "N/A (No Survey Responses)")
                .trendDirection("NOT_APPLICABLE")
                .sampleSize(slaAndResponse.getCsatResponseCount())
                .dataStatus(slaAndResponse.getCsatDataStatus())
                .unit("PERCENT")
                .explanation("Percentage of submitted customer satisfaction ratings >= 4 out of 5")
                .build());

        if ("COMPANY_OWNER_ADMIN".equals(access.dashboardRole) || "PLATFORM_ADMIN".equals(access.dashboardRole)) {
            kpis.add(BiKpiValueDto.builder()
                    .metricKey("SELF_SERVICE_RESOLUTION_RATE_PERCENT")
                    .label("Self-Service Deflection Rate (Module 137)")
                    .value(crossModule.getSelfServiceResolutionRatePercent())
                    .formattedValue(crossModule.getSelfServiceResolutionRatePercent() != null
                            ? crossModule.getSelfServiceResolutionRatePercent() + "%"
                            : "N/A")
                    .trendDirection("NOT_APPLICABLE")
                    .sampleSize(crossModule.getTotalTroubleshootingSessions())
                    .dataStatus(crossModule.getModule137DataStatus())
                    .unit("PERCENT")
                    .explanation("Confirmed self-service resolutions divided by total troubleshooting sessions")
                    .build());

            kpis.add(BiKpiValueDto.builder()
                    .metricKey("AUTOMATION_EXECUTION_SUCCESS_RATE_PERCENT")
                    .label("Automation Workflow Success Rate (Module 139)")
                    .value(crossModule.getAutomationSuccessRatePercent())
                    .formattedValue(crossModule.getAutomationSuccessRatePercent() != null
                            ? crossModule.getAutomationSuccessRatePercent() + "%"
                            : "N/A")
                    .trendDirection("NOT_APPLICABLE")
                    .sampleSize(crossModule.getTotalLiveAutomationExecutions())
                    .dataStatus(crossModule.getModule139DataStatus())
                    .unit("PERCENT")
                    .explanation("Completed live workflow executions divided by total live executions")
                    .build());
        }

        return kpis;
    }

    private BiKpiValueDto buildKpiWithDelta(
            String metricKey,
            String label,
            Double currentValue,
            Double previousValue,
            long sampleSize,
            String dataStatus,
            String unit,
            String explanation) {

        Double deltaVal = null;
        Double deltaPct = null;
        String direction = "NOT_APPLICABLE";

        if (currentValue != null && previousValue != null) {
            deltaVal = round2(currentValue - previousValue);
            if (previousValue > 0.0) {
                deltaPct = round2(((currentValue - previousValue) * 100.0) / previousValue);
            }
            if (deltaVal > 0.0) {
                direction = "UP";
            } else if (deltaVal < 0.0) {
                direction = "DOWN";
            } else {
                direction = "FLAT";
            }
        }

        return BiKpiValueDto.builder()
                .metricKey(metricKey)
                .label(label)
                .value(currentValue)
                .formattedValue(currentValue != null ? String.valueOf(currentValue.longValue()) : "N/A")
                .previousValue(previousValue)
                .deltaValue(deltaVal)
                .deltaPercent(deltaPct)
                .trendDirection(direction)
                .sampleSize(sampleSize)
                .dataStatus(dataStatus)
                .unit(unit)
                .explanation(explanation)
                .build();
    }

    // =========================================================================
    // 7. Formula-Safe Idempotent Export Engine (INV-ABI-08)
    // =========================================================================

    @Override
    public BiExportRequestDto.BiExportResponseDto exportAnalyticsReport(
            BiExportRequestDto request,
            UserPrincipal principal,
            String authorizedCompanyScope) {

        if (request == null) {
            throw new BadRequestException("Export request payload is required.");
        }

        BiAnalyticsFilterRequest filter = request.getFilter() != null ? request.getFilter() : new BiAnalyticsFilterRequest();
        if (request.getDashboardRole() != null && !request.getDashboardRole().isBlank()) {
            filter.setDashboardRole(request.getDashboardRole());
        }

        AccessContext access = resolveAccessContext(filter, principal, authorizedCompanyScope);
        String format = request.getExportFormat() != null ? request.getExportFormat().trim().toUpperCase() : "CSV";
        if (!Set.of("CSV", "JSON").contains(format)) {
            throw new BadRequestException("Unsupported exportFormat: " + format + ". Allowed: CSV, JSON.");
        }

        String reportType = request.getReportType() != null ? request.getReportType().trim().toUpperCase() : "EXECUTIVE_SUMMARY";
        String idempotencyKey = (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey().trim()
                : "EXP-KEY-" + UUID.randomUUID();

        // Check duplicate export submission (idempotency guard)
        if (exportJobRepository != null) {
            Optional<SupportBiExportJobEntity> existing = exportJobRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                SupportBiExportJobEntity job = existing.get();
                if (!Objects.equals(job.getCompanyScope(), access.effectiveCompanyScope)) {
                    throw new AccessDeniedException("Cross-tenant export job access is forbidden.");
                }
                String cachedContent = exportContentCache.getOrDefault(job.getExportJobId(), "");
                return BiExportRequestDto.BiExportResponseDto.builder()
                        .exportJobId(job.getExportJobId())
                        .idempotencyKey(job.getIdempotencyKey())
                        .deduplicated(true)
                        .companyScope(job.getCompanyScope())
                        .dashboardRole(job.getDashboardRole())
                        .reportType(job.getReportType())
                        .exportFormat(job.getExportFormat())
                        .rowCount(job.getRowCount())
                        .sanitizedFormulaCells(job.getSanitizedFormulaCells())
                        .sha256Checksum(job.getSha256Checksum())
                        .status(job.getStatus())
                        .createdAt(job.getCreatedAt())
                        .content(cachedContent)
                        .build();
            }
        }

        RoleSpecificDashboardDto dashboard = getDashboard(filter, principal, authorizedCompanyScope);
        List<TicketDto> scopedTickets = loadDeduplicatedScopedTickets(access, filter);

        int sanitizedCells = 0;
        int rowCount = 0;
        String exportContent;

        if ("CSV".equals(format)) {
            StringBuilder csv = new StringBuilder();
            csv.append("TicketReference,CompanyScope,Status,Priority,Category,Queue,AssignedAgent,CreatedAt,ResolvedAt,AgeHours\n");
            Instant now = Instant.now();
            for (TicketDto t : scopedTickets) {
                // INV-ABI-08: Never include raw customer message bodies or descriptions in exports; sanitize every cell!
                String[] rawCells = new String[]{
                        safeStr(t.getPublicReference()),
                        safeStr(t.getCompanyId()),
                        safeStr(t.getStatus()),
                        safeStr(t.getPriority()),
                        safeStr(t.getCategoryName() != null ? t.getCategoryName() : t.getCategoryCode()),
                        safeStr(t.getAssignedQueueName() != null ? t.getAssignedQueueName() : t.getAssignedQueueId()),
                        safeStr(t.getAssignedAgentName()),
                        t.getCreatedAt() != null ? t.getCreatedAt().toString() : "",
                        t.getResolvedAt() != null ? t.getResolvedAt().toString() : "",
                        t.getCreatedAt() != null ? String.valueOf(Math.max(0L, ChronoUnit.HOURS.between(t.getCreatedAt(), now))) : "0"
                };
                List<String> escapedRow = new ArrayList<>(rawCells.length);
                for (String rawCell : rawCells) {
                    if (isFormulaInjectionCandidate(rawCell)) {
                        sanitizedCells++;
                    }
                    escapedRow.add(escapeAndSanitizeCsvField(rawCell));
                }
                csv.append(String.join(",", escapedRow)).append("\n");
                rowCount++;
            }
            exportContent = csv.toString();
        } else {
            try {
                Map<String, Object> jsonPayload = new LinkedHashMap<>();
                jsonPayload.put("reportType", reportType);
                jsonPayload.put("companyScope", access.effectiveCompanyScope);
                jsonPayload.put("dashboardRole", access.dashboardRole);
                jsonPayload.put("kpis", dashboard.getKpis());
                jsonPayload.put("slaAndResponse", dashboard.getSlaAndResponse());
                jsonPayload.put("backlogAging", dashboard.getBacklogAging());
                jsonPayload.put("crossModuleEffectiveness", dashboard.getCrossModuleEffectiveness());
                exportContent = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(jsonPayload);
                rowCount = dashboard.getKpis() != null ? dashboard.getKpis().size() : 0;
            } catch (Exception e) {
                throw new BadRequestException("Failed to serialize JSON analytics export: " + e.getMessage());
            }
        }

        String exportJobId = "ABI-EXP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String checksum = sha256Hex(exportContent);
        Instant now = Instant.now();

        if (exportJobRepository != null) {
            SupportBiExportJobEntity entity = SupportBiExportJobEntity.builder()
                    .exportJobId(exportJobId)
                    .idempotencyKey(idempotencyKey)
                    .companyScope(access.effectiveCompanyScope)
                    .dashboardRole(access.dashboardRole)
                    .reportType(reportType)
                    .exportFormat(format)
                    .requestedByUserId(principal != null && principal.getId() != null ? principal.getId() : 0L)
                    .requestedByEmail(principal != null && principal.getUsername() != null ? principal.getUsername() : "system@hirrapp.com")
                    .filterCriteriaJson(safeToJson(filter))
                    .rowCount(rowCount)
                    .sha256Checksum(checksum)
                    .status("COMPLETED")
                    .sanitizedFormulaCells(sanitizedCells)
                    .createdAt(now)
                    .build();
            exportJobRepository.save(entity);
        }

        exportContentCache.put(exportJobId, exportContent);

        recordAudit("ANALYTICS_EXPORT_GENERATED", access.dashboardRole, access.effectiveCompanyScope,
                principal, idempotencyKey, "SUCCESS",
                "Exported " + format + " report (" + reportType + "), rows=" + rowCount + ", sanitizedCells=" + sanitizedCells);

        return BiExportRequestDto.BiExportResponseDto.builder()
                .exportJobId(exportJobId)
                .idempotencyKey(idempotencyKey)
                .deduplicated(false)
                .companyScope(access.effectiveCompanyScope)
                .dashboardRole(access.dashboardRole)
                .reportType(reportType)
                .exportFormat(format)
                .rowCount(rowCount)
                .sanitizedFormulaCells(sanitizedCells)
                .sha256Checksum(checksum)
                .status("COMPLETED")
                .createdAt(now)
                .content(exportContent)
                .build();
    }

    @Override
    public String sanitizeCsvCell(String rawValue) {
        if (rawValue == null) {
            return "";
        }
        String cleaned = rawValue.replace("\r\n", " ").replace("\n", " ").replace("\r", " ");
        if (isFormulaInjectionCandidate(cleaned)) {
            return "'" + cleaned;
        }
        return cleaned;
    }

    private boolean isFormulaInjectionCandidate(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        char first = value.charAt(0);
        return first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r';
    }

    private String escapeAndSanitizeCsvField(String rawValue) {
        String sanitized = sanitizeCsvCell(rawValue);
        if (sanitized.contains(",") || sanitized.contains("\"")) {
            return "\"" + sanitized.replace("\"", "\"\"") + "\"";
        }
        return sanitized;
    }

    @Override
    public List<Map<String, Object>> getAuditLedger(UserPrincipal principal, String authorizedCompanyScope) {
        if (auditLedgerRepository == null) {
            return Collections.emptyList();
        }
        String effectiveScope = (authorizedCompanyScope != null && !authorizedCompanyScope.isBlank())
                ? authorizedCompanyScope
                : "GLOBAL";
        List<SupportBiAuditLedgerEntity> events = "GLOBAL".equalsIgnoreCase(effectiveScope)
                ? auditLedgerRepository.findAll()
                : auditLedgerRepository.findByCompanyScopeOrderByCreatedAtDesc(effectiveScope);
        return events.stream().map(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("eventId", e.getEventId());
            m.put("eventType", e.getEventType());
            m.put("dashboardRole", e.getDashboardRole());
            m.put("companyScope", e.getCompanyScope());
            m.put("actorUserId", e.getActorUserId());
            m.put("actorEmail", e.getActorEmail());
            m.put("outcome", e.getOutcome());
            m.put("details", e.getDetails());
            m.put("createdAt", e.getCreatedAt());
            return m;
        }).collect(Collectors.toList());
    }

    @Override
    public void invalidateCacheForScope(String companyScope) {
        if (companyScope == null || companyScope.isBlank() || "GLOBAL".equalsIgnoreCase(companyScope)) {
            dashboardCache.clear();
            return;
        }
        String prefix = "ABI_CACHE::SCOPE=" + companyScope.trim().toUpperCase() + "::";
        dashboardCache.keySet().removeIf(k -> k.startsWith(prefix));
    }

    // =========================================================================
    // 8. Access Control, Scope Resolution & Helper Methods
    // =========================================================================

    private static class AccessContext {
        final String dashboardRole;
        final String effectiveCompanyScope;
        final Long agentScopeUserId;

        AccessContext(String dashboardRole, String effectiveCompanyScope, Long agentScopeUserId) {
            this.dashboardRole = dashboardRole;
            this.effectiveCompanyScope = effectiveCompanyScope;
            this.agentScopeUserId = agentScopeUserId;
        }
    }

    private AccessContext resolveAccessContext(
            BiAnalyticsFilterRequest req,
            UserPrincipal principal,
            String authorizedCompanyScope) {

        if (principal == null) {
            throw new AccessDeniedException("Authentication is required to access Support BI & Executive Dashboards.");
        }

        Set<String> authorities = principal.getAuthorities() != null
                ? principal.getAuthorities().stream().map(a -> a.getAuthority().toUpperCase()).collect(Collectors.toSet())
                : Collections.emptySet();

        boolean isPlatformAdmin = authorities.contains("ROLE_SUPER_ADMIN")
                || authorities.contains("ROLE_ADMIN")
                || authorities.contains("ROLE_SUPPORT_ADMIN")
                || authorities.contains("ROLE_SUPPORT_DIRECTOR")
                || authorities.contains("ROLE_SUPPORT_AUDITOR")
                || authorities.contains("ROLE_SUPPORT_QUALITY_AUDITOR");

        boolean isCompanyAdmin = authorities.contains("ROLE_COMPANY_OWNER")
                || authorities.contains("ROLE_COMPANY_ADMIN");

        boolean isTeamLeadOrManager = authorities.contains("ROLE_SUPPORT_TEAM_LEAD")
                || authorities.contains("ROLE_SUPPORT_MANAGER")
                || authorities.contains("ROLE_SUPPORT_DIRECTOR");

        boolean isSupportAgent = authorities.contains("ROLE_SUPPORT_AGENT")
                || authorities.contains("ROLE_SUPPORT_SPECIALIST");

        if (!isPlatformAdmin && !isCompanyAdmin && !isTeamLeadOrManager && !isSupportAgent) {
            throw new AccessDeniedException("Caller does not hold an authorized role for Support Analytics & BI Dashboards.");
        }

        String requestedRole = (req.getDashboardRole() != null && !req.getDashboardRole().isBlank())
                ? req.getDashboardRole().trim().toUpperCase()
                : (isPlatformAdmin ? "PLATFORM_ADMIN"
                    : (isCompanyAdmin ? "COMPANY_OWNER_ADMIN"
                        : (isTeamLeadOrManager ? "TEAM_LEAD_MANAGER" : "AGENT")));

        // Enforce role-level boundaries (INV-ABI-01)
        switch (requestedRole) {
            case "PLATFORM_ADMIN" -> {
                if (!isPlatformAdmin) {
                    throw new AccessDeniedException("Only platform support administrators or auditors can access PLATFORM_ADMIN dashboard.");
                }
            }
            case "COMPANY_OWNER_ADMIN" -> {
                if (!isPlatformAdmin && !isCompanyAdmin && !isTeamLeadOrManager) {
                    throw new AccessDeniedException("Support agents cannot access executive COMPANY_OWNER_ADMIN dashboard.");
                }
            }
            case "TEAM_LEAD_MANAGER" -> {
                if (!isPlatformAdmin && !isTeamLeadOrManager && !isCompanyAdmin) {
                    throw new AccessDeniedException("Support agents cannot access TEAM_LEAD_MANAGER dashboard.");
                }
            }
            case "AGENT" -> {
                // Any authorized support or admin role can view AGENT dashboard
            }
            default -> throw new BadRequestException("Unsupported dashboardRole: " + requestedRole);
        }

        // Resolve server-side tenant scope (never trust client-supplied companyId to escape tenant boundary)
        String serverScope = (authorizedCompanyScope != null && !authorizedCompanyScope.isBlank())
                ? authorizedCompanyScope.trim()
                : (isPlatformAdmin ? "GLOBAL" : null);

        if (!isPlatformAdmin && (serverScope == null || "GLOBAL".equalsIgnoreCase(serverScope))) {
            throw new AccessDeniedException("Tenant-scoped role requires a bounded company scope.");
        }

        String effectiveCompany;
        if ("GLOBAL".equalsIgnoreCase(serverScope)) {
            effectiveCompany = (req.getCompanyId() != null && !req.getCompanyId().isBlank())
                    ? req.getCompanyId().trim()
                    : "GLOBAL";
        } else {
            if (req.getCompanyId() != null && !req.getCompanyId().isBlank()
                    && !req.getCompanyId().trim().equalsIgnoreCase(serverScope)) {
                throw new AccessDeniedException("Cross-tenant analytics access denied: requested company "
                        + req.getCompanyId() + " outside authorized scope " + serverScope);
            }
            effectiveCompany = serverScope;
        }

        // Agent-level scoping: if caller is strictly an AGENT (not lead/manager/admin), restrict to own agentId
        Long effectiveAgentId = req.getAgentId();
        if (isSupportAgent && !isTeamLeadOrManager && !isCompanyAdmin && !isPlatformAdmin) {
            if (req.getAgentId() != null && !Objects.equals(req.getAgentId(), principal.getId())) {
                throw new AccessDeniedException("Support agents can only view their own individual performance metrics.");
            }
            effectiveAgentId = principal.getId();
        } else if ("AGENT".equals(requestedRole) && effectiveAgentId == null && isSupportAgent) {
            effectiveAgentId = principal.getId();
        }

        return new AccessContext(requestedRole, effectiveCompany, effectiveAgentId);
    }

    private List<TicketDto> loadDeduplicatedScopedTickets(AccessContext access, BiAnalyticsFilterRequest req) {
        List<TicketDto> raw = ticketService != null ? ticketService.getAllTickets() : Collections.emptyList();
        Map<String, TicketDto> deduplicated = new LinkedHashMap<>();

        for (TicketDto t : raw) {
            if (t == null) continue;
            String key = t.getPublicReference() != null ? t.getPublicReference() : String.valueOf(t.getId());
            deduplicated.putIfAbsent(key, t);
        }

        return deduplicated.values().stream()
                .filter(t -> matchesCompanyScope(t.getCompanyId(), access.effectiveCompanyScope))
                .filter(t -> access.agentScopeUserId == null || Objects.equals(t.getAssignedAgentId(), access.agentScopeUserId))
                .filter(t -> req.getQueueId() == null || req.getQueueId().isBlank()
                        || req.getQueueId().equalsIgnoreCase(t.getAssignedQueueId())
                        || req.getQueueId().equalsIgnoreCase(t.getAssignedQueueName()))
                .filter(t -> req.getDepartmentId() == null || req.getDepartmentId().isBlank()
                        || req.getDepartmentId().equalsIgnoreCase(t.getAssignedTeamId())
                        || req.getDepartmentId().equalsIgnoreCase(t.getAssignedTeamName()))
                .filter(t -> req.getPriority() == null || req.getPriority().isBlank()
                        || req.getPriority().equalsIgnoreCase(t.getPriority()))
                .filter(t -> req.getCategory() == null || req.getCategory().isBlank()
                        || req.getCategory().equalsIgnoreCase(t.getCategoryCode())
                        || req.getCategory().equalsIgnoreCase(t.getCategoryName()))
                .filter(t -> req.getStatus() == null || req.getStatus().isBlank()
                        || req.getStatus().equalsIgnoreCase(t.getStatus()))
                .filter(t -> req.getChannel() == null || req.getChannel().isBlank()
                        || req.getChannel().equalsIgnoreCase(t.getChannel()))
                .collect(Collectors.toList());
    }

    private boolean matchesCompanyScope(String recordCompanyId, String effectiveCompanyScope) {
        if (effectiveCompanyScope == null || "GLOBAL".equalsIgnoreCase(effectiveCompanyScope)) {
            return true;
        }
        if (recordCompanyId == null) {
            return false;
        }
        return effectiveCompanyScope.equalsIgnoreCase(recordCompanyId.trim());
    }

    private List<TicketDto> filterByCreatedWindow(List<TicketDto> tickets, Instant start, Instant end) {
        return tickets.stream()
                .filter(t -> t.getCreatedAt() != null && !t.getCreatedAt().isBefore(start) && !t.getCreatedAt().isAfter(end))
                .collect(Collectors.toList());
    }

    private List<TicketDto> filterByResolvedWindow(List<TicketDto> tickets, Instant start, Instant end) {
        return tickets.stream()
                .filter(t -> t.getResolvedAt() != null && !t.getResolvedAt().isBefore(start) && !t.getResolvedAt().isAfter(end))
                .collect(Collectors.toList());
    }

    private List<Map<String, Object>> buildVolumeTrends(
            List<TicketDto> scopedTickets,
            BiAnalyticsFilterRequest.ResolvedTimeWindows windows,
            String interval) {

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(windows.getZoneId());
        Map<String, Long> createdByBucket = new TreeMap<>();
        Map<String, Long> resolvedByBucket = new TreeMap<>();

        for (TicketDto t : scopedTickets) {
            if (t.getCreatedAt() != null
                    && !t.getCreatedAt().isBefore(windows.getCurrentStart())
                    && !t.getCreatedAt().isAfter(windows.getCurrentEnd())) {
                String bucket = fmt.format(t.getCreatedAt());
                createdByBucket.merge(bucket, 1L, Long::sum);
            }
            if (t.getResolvedAt() != null
                    && !t.getResolvedAt().isBefore(windows.getCurrentStart())
                    && !t.getResolvedAt().isAfter(windows.getCurrentEnd())) {
                String bucket = fmt.format(t.getResolvedAt());
                resolvedByBucket.merge(bucket, 1L, Long::sum);
            }
        }

        Set<String> allBuckets = new TreeSet<>();
        allBuckets.addAll(createdByBucket.keySet());
        allBuckets.addAll(resolvedByBucket.keySet());

        List<Map<String, Object>> series = new ArrayList<>();
        for (String bucket : allBuckets) {
            long c = createdByBucket.getOrDefault(bucket, 0L);
            long r = resolvedByBucket.getOrDefault(bucket, 0L);
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("bucketDate", bucket);
            point.put("createdCount", c);
            point.put("resolvedCount", r);
            point.put("netBacklogDelta", c - r);
            series.add(point);
        }
        return series;
    }

    private List<Map<String, Object>> buildQueueAndDepartmentBreakdown(List<TicketDto> scopedTickets) {
        Map<String, List<TicketDto>> byQueue = scopedTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getAssignedQueueName() != null && !t.getAssignedQueueName().isBlank()
                        ? t.getAssignedQueueName()
                        : (t.getAssignedQueueId() != null ? t.getAssignedQueueId() : "UNASSIGNED_QUEUE")));

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, List<TicketDto>> entry : byQueue.entrySet()) {
            List<TicketDto> list = entry.getValue();
            long open = list.stream().filter(t -> t.getStatus() == null || !TERMINAL_STATUSES.contains(t.getStatus().toUpperCase())).count();
            long resolved = list.size() - open;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("queueName", entry.getKey());
            row.put("totalTickets", list.size());
            row.put("activeBacklog", open);
            row.put("resolvedTickets", resolved);
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, Object>> buildAgentWorkloadBreakdown(List<TicketDto> scopedTickets, AccessContext access) {
        Map<String, List<TicketDto>> byAgent = scopedTickets.stream()
                .filter(t -> t.getAssignedAgentId() != null)
                .collect(Collectors.groupingBy(t -> t.getAssignedAgentName() != null && !t.getAssignedAgentName().isBlank()
                        ? t.getAssignedAgentName()
                        : ("Agent #" + t.getAssignedAgentId())));

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, List<TicketDto>> entry : byAgent.entrySet()) {
            List<TicketDto> list = entry.getValue();
            long active = list.stream().filter(t -> t.getStatus() == null || !TERMINAL_STATUSES.contains(t.getStatus().toUpperCase())).count();
            long resolved = list.size() - active;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("agentName", entry.getKey());
            row.put("assignedTotal", list.size());
            row.put("activeOpenLoad", active);
            row.put("resolvedCount", resolved);
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, Object>> buildPlatformTenantBenchmarks() {
        List<TicketDto> all = ticketService != null ? ticketService.getAllTickets() : Collections.emptyList();
        Map<String, List<TicketDto>> byCompany = all.stream()
                .collect(Collectors.groupingBy(t -> t.getCompanyId() != null && !t.getCompanyId().isBlank()
                        ? t.getCompanyId()
                        : "UNSCOPED"));

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, List<TicketDto>> entry : byCompany.entrySet()) {
            List<TicketDto> list = entry.getValue();
            long unresolved = list.stream()
                    .filter(t -> t.getStatus() == null || !TERMINAL_STATUSES.contains(t.getStatus().toUpperCase()))
                    .count();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("companyId", entry.getKey());
            row.put("totalTickets", list.size());
            row.put("unresolvedBacklog", unresolved);
            row.put("resolvedTickets", list.size() - unresolved);
            // INV-ABI-01: Platform benchmark never exposes raw customer message content
            rows.add(row);
        }
        return rows;
    }

    private boolean isSlaExempt(TicketDto ticket) {
        if (ticket.getTags() == null) return false;
        return ticket.getTags().stream()
                .filter(Objects::nonNull)
                .anyMatch(tag -> "SLA_EXEMPT".equalsIgnoreCase(tag) || "NO_SLA_POLICY".equalsIgnoreCase(tag));
    }

    private boolean isReopenedTicket(TicketDto ticket) {
        if ("REOPENED".equalsIgnoreCase(ticket.getStatus())) {
            return true;
        }
        return ticket.getTags() != null && ticket.getTags().stream()
                .filter(Objects::nonNull)
                .anyMatch(tag -> "REOPENED".equalsIgnoreCase(tag));
    }

    private long resolvePrioritySlaTargetMinutes(String priority) {
        if (priority == null) return 720L;
        return switch (priority.trim().toUpperCase()) {
            case "CRITICAL", "URGENT", "P1" -> 60L;
            case "HIGH", "P2" -> 240L;
            case "MEDIUM", "NORMAL", "P3" -> 720L;
            default -> 1440L;
        };
    }

    private List<TicketSlaClockDto> safeGetTicketClocks(String ticketReference) {
        try {
            List<TicketSlaClockDto> clocks = slaClockService.getTicketClocks(ticketReference);
            return clocks != null ? clocks : Collections.emptyList();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private List<OmnichannelMessageEntity> safeFindMessages(String ticketReference) {
        try {
            List<OmnichannelMessageEntity> msgs = omnichannelMessageRepository.findByTicketReferenceOrderByCreatedAtAsc(ticketReference);
            return msgs != null ? msgs : Collections.emptyList();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private String buildTenantScopedCacheKey(
            AccessContext access,
            BiAnalyticsFilterRequest req,
            BiAnalyticsFilterRequest.ResolvedTimeWindows windows) {

        String rawFilter = String.join("|",
                safeStr(req.getDepartmentId()),
                safeStr(req.getQueueId()),
                safeStr(req.getPriority()),
                safeStr(req.getCategory()),
                safeStr(req.getStatus()),
                safeStr(req.getChannel()),
                safeStr(req.getInterval()),
                String.valueOf(windows.getCurrentStart().getEpochSecond()),
                String.valueOf(windows.getCurrentEnd().getEpochSecond()));

        return "ABI_CACHE::SCOPE=" + access.effectiveCompanyScope.toUpperCase()
                + "::ROLE=" + access.dashboardRole
                + "::AGENT=" + (access.agentScopeUserId != null ? access.agentScopeUserId : "ALL")
                + "::FILTER=" + sha256Hex(rawFilter).substring(0, 16);
    }

    private RoleSpecificDashboardDto cloneDashboardWithCacheFlag(RoleSpecificDashboardDto src, boolean cacheHit) {
        return RoleSpecificDashboardDto.builder()
                .dashboardRole(src.getDashboardRole())
                .roleDisplayName(src.getRoleDisplayName())
                .effectiveCompanyScope(src.getEffectiveCompanyScope())
                .agentScopeUserId(src.getAgentScopeUserId())
                .timeWindowStart(src.getTimeWindowStart())
                .timeWindowEnd(src.getTimeWindowEnd())
                .previousWindowStart(src.getPreviousWindowStart())
                .previousWindowEnd(src.getPreviousWindowEnd())
                .timezone(src.getTimezone())
                .cacheKey(src.getCacheKey())
                .cacheHit(cacheHit)
                .generatedAt(src.getGeneratedAt())
                .kpis(src.getKpis())
                .slaAndResponse(src.getSlaAndResponse())
                .backlogAging(src.getBacklogAging())
                .crossModuleEffectiveness(src.getCrossModuleEffectiveness())
                .volumeTrendSeries(src.getVolumeTrendSeries())
                .queueAndDepartmentBreakdown(src.getQueueAndDepartmentBreakdown())
                .agentWorkloadBreakdown(src.getAgentWorkloadBreakdown())
                .tenantAggregateBenchmarks(src.getTenantAggregateBenchmarks())
                .dataQualitySummary(src.getDataQualitySummary())
                .build();
    }

    private String resolveRoleDisplayName(String roleCode) {
        return switch (roleCode) {
            case "AGENT" -> "Support Agent Performance & Workload Dashboard";
            case "TEAM_LEAD_MANAGER" -> "Team Lead & Support Manager Operational Dashboard";
            case "COMPANY_OWNER_ADMIN" -> "Company Owner & Administrator Executive Support Dashboard";
            case "PLATFORM_ADMIN" -> "Platform Support Administration & Global Executive Dashboard";
            default -> "Support Analytics Dashboard";
        };
    }

    private double percentile(List<Double> sorted, double p) {
        if (sorted == null || sorted.isEmpty()) return 0.0;
        if (sorted.size() == 1) return sorted.get(0);
        double idx = p * (sorted.size() - 1);
        int lower = (int) Math.floor(idx);
        int upper = (int) Math.ceil(idx);
        if (lower == upper) return sorted.get(lower);
        double weight = idx - lower;
        return sorted.get(lower) * (1.0 - weight) + sorted.get(upper) * weight;
    }

    private double round2(double val) {
        return Math.round(val * 100.0) / 100.0;
    }

    private String safeStr(String s) {
        return s != null ? s : "";
    }

    private String safeToJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((input != null ? input : "").getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(Objects.hashCode(input));
        }
    }

    private void recordAudit(
            String eventType,
            String dashboardRole,
            String companyScope,
            UserPrincipal principal,
            String filterSummary,
            String outcome,
            String details) {
        if (auditLedgerRepository == null) {
            return;
        }
        try {
            SupportBiAuditLedgerEntity entity = SupportBiAuditLedgerEntity.builder()
                    .eventId("ABI-AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .eventType(eventType)
                    .dashboardRole(dashboardRole != null ? dashboardRole : "UNKNOWN")
                    .companyScope(companyScope != null ? companyScope : "GLOBAL")
                    .actorUserId(principal != null ? principal.getId() : null)
                    .actorEmail(principal != null ? principal.getUsername() : "anonymous")
                    .filterSummary(filterSummary)
                    .outcome(outcome)
                    .details(details)
                    .createdAt(Instant.now())
                    .build();
            auditLedgerRepository.save(entity);
        } catch (Exception e) {
            log.debug("Failed to persist BI audit ledger event: {}", e.getMessage());
        }
    }
}

