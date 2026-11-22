package com.hyrrapp.modules.support.sla.compliance.service.impl;

import com.hyrrapp.modules.support.escalation.dto.EscalationInstanceDto;
import com.hyrrapp.modules.support.escalation.service.EscalationExecutionService;
import com.hyrrapp.modules.support.sla.compliance.action.dto.CorrectiveActionDto;
import com.hyrrapp.modules.support.sla.compliance.action.dto.CorrectiveActionStatus;
import com.hyrrapp.modules.support.sla.compliance.dto.*;
import com.hyrrapp.modules.support.sla.compliance.investigation.dto.BreachInvestigationDto;
import com.hyrrapp.modules.support.sla.compliance.investigation.dto.InvestigationStatus;
import com.hyrrapp.modules.support.sla.compliance.service.BreachInvestigationService;
import com.hyrrapp.modules.support.sla.compliance.service.CorrectiveActionService;
import com.hyrrapp.modules.support.sla.compliance.service.SlaComplianceAnalyticsService;
import com.hyrrapp.modules.support.sla.deadline.dto.*;
import com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService;
import com.hyrrapp.modules.support.sla.deadline.service.SlaDeadlineCalculationService;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SlaComplianceAnalyticsServiceImpl implements SlaComplianceAnalyticsService {

    private final SlaDeadlineCalculationService deadlineService;
    private final SlaBreachDetectionService breachDetectionService;
    private final SupportTicketService ticketService;
    private final BreachInvestigationService investigationService;
    private final CorrectiveActionService correctiveActionService;
    private final EscalationExecutionService escalationService;

    @Override
    public SlaComplianceOverviewDto getComplianceOverview(String period, Instant fromTime, Instant toTime, String companyId, String callerCompanyScope) {
        TimeWindow window = resolveTimeWindow(period, fromTime, toTime);
        enforceTenantScope(companyId, callerCompanyScope);

        // Fetch all relevant deadlines
        List<TicketSlaDeadlineDto> allDeadlines = deadlineService.listDeadlines(null, null, companyId, 0, 5000);

        // Only deadlines attached to tickets visible inside the verified caller scope are reportable.
        List<TicketDto> allTickets = ticketService.getAllTickets();
        Map<String, TicketDto> ticketMap = allTickets.stream()
                .filter(t -> isCompanyScopeAllowed(t.getCompanyId(), callerCompanyScope))
                .filter(t -> companyId == null || companyId.isBlank() || companyId.equalsIgnoreCase(t.getCompanyId()))
                .collect(Collectors.toMap(TicketDto::getPublicReference, t -> t, (a, b) -> a));

        // Filter by time window & company scope
        List<TicketSlaDeadlineDto> scopedDeadlines = allDeadlines.stream()
                .filter(d -> ticketMap.containsKey(d.getTicketReference()))
                .filter(d -> isWithinWindow(d.getCreatedAt(), window.start, window.end))
                .collect(Collectors.toList());

        // First Response Metric Breakdown
        SlaMetricBreakdownDto frBreakdown = calculateCommitmentBreakdown(
                scopedDeadlines, SlaCommitmentType.FIRST_RESPONSE,
                "First-response deadlines with status MET",
                "Completed first-response deadlines (MET + BREACHED + OVERDUE)"
        );

        // Resolution Metric Breakdown
        SlaMetricBreakdownDto resBreakdown = calculateCommitmentBreakdown(
                scopedDeadlines, SlaCommitmentType.RESOLUTION,
                "Resolution deadlines with status MET",
                "Completed resolution deadlines (MET + BREACHED + OVERDUE)"
        );

        // Authoritative Breaches
        List<SlaBreachRecordDto> breaches = breachDetectionService.listBreaches(null, null, null, window.start, window.end, 0, 1000);
        List<SlaBreachRecordDto> filteredBreaches = breaches.stream()
                .filter(b -> {
                    TicketDto t = ticketMap.get(b.getTicketReference());
                    return t != null;
                })
                .collect(Collectors.toList());

        long confirmedBreaches = filteredBreaches.stream().filter(b -> b.getStatus() == BreachStatus.CONFIRMED).count();
        long frBreaches = filteredBreaches.stream().filter(b -> b.getCommitmentType() == SlaCommitmentType.FIRST_RESPONSE).count();
        long resBreaches = filteredBreaches.stream().filter(b -> b.getCommitmentType() == SlaCommitmentType.RESOLUTION).count();
        long resolvedLate = filteredBreaches.stream().filter(b -> b.getStatus() == BreachStatus.RESOLVED_LATE).count();

        long totalEvaluated = frBreakdown.getTotalEvaluated() + resBreakdown.getTotalEvaluated();
        double overallBreachRate = totalEvaluated > 0 ? ((double) confirmedBreaches / totalEvaluated) * 100.0 : 0.0;

        SlaBreachSummaryDto breachSummary = SlaBreachSummaryDto.builder()
                .totalConfirmedBreaches(confirmedBreaches)
                .firstResponseBreaches(frBreaches)
                .resolutionBreaches(resBreaches)
                .overallBreachRate(Math.round(overallBreachRate * 10.0) / 10.0)
                .resolvedLateCount(resolvedLate)
                .build();

        // Priority breakdown
        List<SlaPriorityComplianceDto> priorityBreakdown = calculatePriorityBreakdown(scopedDeadlines, ticketMap);

        // Queue breakdown
        List<SlaQueueComplianceDto> queueBreakdown = calculateQueueBreakdown(scopedDeadlines, ticketMap);

        // Active investigations and pending corrective actions
        List<BreachInvestigationDto> activeInvs = investigationService.listInvestigations(null, null, null, companyId, 0, 1000, callerCompanyScope).stream()
                .filter(i -> i.getStatus() != InvestigationStatus.COMPLETED && i.getStatus() != InvestigationStatus.CANCELLED)
                .collect(Collectors.toList());

        List<CorrectiveActionDto> pendingActions = correctiveActionService.listActions(null, null, null, null, null, null, companyId, 0, 1000, callerCompanyScope).stream()
                .filter(a -> a.getStatus() != CorrectiveActionStatus.VERIFIED && a.getStatus() != CorrectiveActionStatus.CANCELLED)
                .collect(Collectors.toList());

        return SlaComplianceOverviewDto.builder()
                .reportingPeriod(window.periodName)
                .fromTime(window.start)
                .toTime(window.end)
                .companyId(companyId != null ? companyId : "ALL")
                .totalApplicableTickets(ticketMap.size())
                .firstResponse(frBreakdown)
                .resolution(resBreakdown)
                .breachSummary(breachSummary)
                .priorityBreakdown(priorityBreakdown)
                .queueBreakdown(queueBreakdown)
                .activeInvestigationsCount(activeInvs.size())
                .pendingCorrectiveActionsCount(pendingActions.size())
                .generatedAt(Instant.now())
                .build();
    }

    @Override
    public SlaMetricBreakdownDto getFirstResponseCompliance(Instant fromTime, Instant toTime, String companyId, String callerCompanyScope) {
        SlaComplianceOverviewDto overview = getComplianceOverview(null, fromTime, toTime, companyId, callerCompanyScope);
        return overview.getFirstResponse();
    }

    @Override
    public SlaMetricBreakdownDto getResolutionCompliance(Instant fromTime, Instant toTime, String companyId, String callerCompanyScope) {
        SlaComplianceOverviewDto overview = getComplianceOverview(null, fromTime, toTime, companyId, callerCompanyScope);
        return overview.getResolution();
    }

    @Override
    public List<BreachReportItemDto> listBreachRecords(String period, Instant fromTime, Instant toTime, String companyId, String queueId, String priority, int page, int size, String callerCompanyScope) {
        TimeWindow window = resolveTimeWindow(period, fromTime, toTime);
        enforceTenantScope(companyId, callerCompanyScope);

        List<SlaBreachRecordDto> breaches = breachDetectionService.listBreaches(null, null, null, window.start, window.end, 0, 1000);

        List<TicketDto> allTickets = ticketService.getAllTickets();
        Map<String, TicketDto> ticketMap = allTickets.stream()
                .collect(Collectors.toMap(TicketDto::getPublicReference, t -> t, (a, b) -> a));

        List<BreachReportItemDto> reportItems = new ArrayList<>();

        for (SlaBreachRecordDto b : breaches) {
            TicketDto ticket = ticketMap.get(b.getTicketReference());
            if (ticket != null) {
                // Scope and filter checks
                if (!isCompanyScopeAllowed(ticket.getCompanyId(), callerCompanyScope)) continue;
                if (companyId != null && !companyId.isBlank() && !companyId.equalsIgnoreCase(ticket.getCompanyId())) continue;
                if (queueId != null && !queueId.isBlank() && !queueId.equalsIgnoreCase(ticket.getAssignedQueueId())) continue;
                if (priority != null && !priority.isBlank() && !priority.equalsIgnoreCase(ticket.getPriority())) continue;

                // Investigation status
                Optional<BreachInvestigationDto> invOpt = investigationService.getInvestigationByBreachId(b.getId(), callerCompanyScope);
                String invId = invOpt.map(BreachInvestigationDto::getId).orElse(null);
                InvestigationStatus invStatus = invOpt.map(BreachInvestigationDto::getStatus).orElse(null);

                // Escalation check
                boolean hasEscalation = false;
                Integer escalationLevel = null;
                if (escalationService != null) {
                    List<EscalationInstanceDto> escs = escalationService.getEscalationsForTicket(ticket.getPublicReference());
                    if (!escs.isEmpty()) {
                        hasEscalation = true;
                        escalationLevel = escs.get(0).getCurrentLevelNumber();
                    }
                }

                reportItems.add(BreachReportItemDto.builder()
                        .breachId(b.getId())
                        .ticketReference(b.getTicketReference())
                        .ticketSubject(ticket.getSubject())
                        .companyId(ticket.getCompanyId())
                        .commitmentType(b.getCommitmentType())
                        .priority(ticket.getPriority())
                        .categoryName(ticket.getCategoryName())
                        .assignedQueueName(ticket.getAssignedQueueName())
                        .assignedTeamName(ticket.getAssignedTeamName())
                        .deadline(b.getDeadline())
                        .breachConfirmedAt(b.getBreachConfirmedAt())
                        .overdueMinutes(b.getOverdueMinutes())
                        .breachReason(b.getBreachReason())
                        .status(b.getStatus())
                        .hasEscalation(hasEscalation)
                        .escalationLevel(escalationLevel)
                        .investigationId(invId)
                        .investigationStatus(invStatus)
                        .build());
            }
        }

        reportItems.sort(Comparator.comparing(BreachReportItemDto::getBreachConfirmedAt).reversed());
        return reportItems.stream()
                .skip((long) page * size)
                .limit(size)
                .collect(Collectors.toList());
    }

    @Override
    public ComplianceExportDto exportComplianceReport(String period, Instant fromTime, Instant toTime, String companyId, String format, Long callerUserId, String callerName, String callerRole, String callerCompanyScope) {
        enforceNotAuditor(callerRole, "export compliance report");
        SlaComplianceOverviewDto overview = getComplianceOverview(period, fromTime, toTime, companyId, callerCompanyScope);
        List<BreachReportItemDto> breachRecords = listBreachRecords(period, fromTime, toTime, companyId, null, null, 0, 1000, callerCompanyScope);

        StringBuilder csv = new StringBuilder();
        csv.append("Export ID,Period,Generated At,First Response Compliance %,Resolution Compliance %,Total Breaches,Breach Rate %\n");
        csv.append(String.format("EXP-%s,%s,%s,%.1f%%,%.1f%%,%d,%.1f%%\n\n",
                UUID.randomUUID().toString().substring(0, 8),
                overview.getReportingPeriod(),
                Instant.now(),
                overview.getFirstResponse().getComplianceRate(),
                overview.getResolution().getComplianceRate(),
                overview.getBreachSummary().getTotalConfirmedBreaches(),
                overview.getBreachSummary().getOverallBreachRate()
        ));

        csv.append("Breach ID,Ticket Ref,Commitment Type,Priority,Queue,Confirmed At,Overdue Min,Status,Investigation Status\n");
        for (BreachReportItemDto r : breachRecords) {
            csv.append(String.format("%s,%s,%s,%s,%s,%s,%d,%s,%s\n",
                    r.getBreachId(),
                    r.getTicketReference(),
                    r.getCommitmentType(),
                    r.getPriority(),
                    r.getAssignedQueueName() != null ? r.getAssignedQueueName() : "N/A",
                    r.getBreachConfirmedAt(),
                    r.getOverdueMinutes(),
                    r.getStatus(),
                    r.getInvestigationStatus() != null ? r.getInvestigationStatus() : "NONE"
            ));
        }

        return ComplianceExportDto.builder()
                .exportId("EXP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .reportingPeriod(overview.getReportingPeriod())
                .fromTime(overview.getFromTime())
                .toTime(overview.getToTime())
                .companyId(companyId != null ? companyId : "ALL")
                .exportedBy(callerName)
                .exportedAt(Instant.now())
                .overview(overview)
                .breachRecords(breachRecords)
                .format(format != null ? format.toUpperCase() : "CSV")
                .csvContent(csv.toString())
                .build();
    }

    private SlaMetricBreakdownDto calculateCommitmentBreakdown(List<TicketSlaDeadlineDto> deadlines, SlaCommitmentType type, String numDef, String denomDef) {
        List<TicketSlaDeadlineDto> matching = deadlines.stream()
                .filter(d -> d.getCommitmentType() == type)
                .collect(Collectors.toList());

        long met = matching.stream().filter(d -> d.getStatus() == DeadlineStatus.MET).count();
        long breached = matching.stream().filter(d -> d.getStatus() == DeadlineStatus.BREACHED).count();
        long overdue = matching.stream().filter(d -> d.getStatus() == DeadlineStatus.OVERDUE).count();
        long inProgress = matching.stream().filter(d -> d.getStatus() == DeadlineStatus.PENDING ||
                                                       d.getStatus() == DeadlineStatus.RUNNING ||
                                                       d.getStatus() == DeadlineStatus.PAUSED).count();
        long cancelled = matching.stream().filter(d -> d.getStatus() == DeadlineStatus.CANCELLED).count();

        long evaluated = met + breached + overdue;
        double rate = evaluated > 0 ? ((double) met / evaluated) * 100.0 : 100.0;

        return SlaMetricBreakdownDto.builder()
                .totalEvaluated(evaluated)
                .metCount(met)
                .breachedCount(breached)
                .overdueCount(overdue)
                .excludedInProgressCount(inProgress)
                .excludedCancelledCount(cancelled)
                .complianceRate(Math.round(rate * 10.0) / 10.0)
                .numeratorDefinition(numDef)
                .denominatorDefinition(denomDef)
                .build();
    }

    private List<SlaPriorityComplianceDto> calculatePriorityBreakdown(List<TicketSlaDeadlineDto> deadlines, Map<String, TicketDto> ticketMap) {
        Map<String, List<TicketSlaDeadlineDto>> byPriority = new HashMap<>();

        for (TicketSlaDeadlineDto d : deadlines) {
            TicketDto t = ticketMap.get(d.getTicketReference());
            String pri = t != null && t.getPriority() != null ? t.getPriority().toUpperCase() : "MEDIUM";
            byPriority.computeIfAbsent(pri, k -> new ArrayList<>()).add(d);
        }

        List<SlaPriorityComplianceDto> list = new ArrayList<>();
        List<String> canonicalPriorities = List.of("CRITICAL", "HIGH", "MEDIUM", "LOW");

        for (String pri : canonicalPriorities) {
            List<TicketSlaDeadlineDto> priDeadlines = byPriority.getOrDefault(pri, Collections.emptyList());
            long met = priDeadlines.stream().filter(d -> d.getStatus() == DeadlineStatus.MET).count();
            long breach = priDeadlines.stream().filter(d -> d.getStatus() == DeadlineStatus.BREACHED || d.getStatus() == DeadlineStatus.OVERDUE).count();
            long evaluated = met + breach;
            double rate = evaluated > 0 ? ((double) met / evaluated) * 100.0 : 100.0;

            list.add(SlaPriorityComplianceDto.builder()
                    .priority(pri)
                    .totalEvaluated(evaluated)
                    .metCount(met)
                    .breachedCount(breach)
                    .complianceRate(Math.round(rate * 10.0) / 10.0)
                    .build());
        }
        return list;
    }

    private List<SlaQueueComplianceDto> calculateQueueBreakdown(List<TicketSlaDeadlineDto> deadlines, Map<String, TicketDto> ticketMap) {
        Map<String, List<TicketSlaDeadlineDto>> byQueue = new HashMap<>();
        Map<String, String> queueNameMap = new HashMap<>();

        for (TicketSlaDeadlineDto d : deadlines) {
            TicketDto t = ticketMap.get(d.getTicketReference());
            String qId = t != null && t.getAssignedQueueId() != null ? t.getAssignedQueueId() : "UNASSIGNED";
            String qName = t != null && t.getAssignedQueueName() != null ? t.getAssignedQueueName() : "Unassigned Queue";
            byQueue.computeIfAbsent(qId, k -> new ArrayList<>()).add(d);
            queueNameMap.put(qId, qName);
        }

        List<SlaQueueComplianceDto> list = new ArrayList<>();
        for (Map.Entry<String, List<TicketSlaDeadlineDto>> entry : byQueue.entrySet()) {
            List<TicketSlaDeadlineDto> qDeadlines = entry.getValue();
            long met = qDeadlines.stream().filter(d -> d.getStatus() == DeadlineStatus.MET).count();
            long breach = qDeadlines.stream().filter(d -> d.getStatus() == DeadlineStatus.BREACHED || d.getStatus() == DeadlineStatus.OVERDUE).count();
            long evaluated = met + breach;
            double rate = evaluated > 0 ? ((double) met / evaluated) * 100.0 : 100.0;

            list.add(SlaQueueComplianceDto.builder()
                    .queueId(entry.getKey())
                    .queueName(queueNameMap.get(entry.getKey()))
                    .totalEvaluated(evaluated)
                    .metCount(met)
                    .breachedCount(breach)
                    .complianceRate(Math.round(rate * 10.0) / 10.0)
                    .build());
        }
        list.sort(Comparator.comparing(SlaQueueComplianceDto::getBreachedCount).reversed());
        return list;
    }

    private TimeWindow resolveTimeWindow(String period, Instant from, Instant to) {
        Instant now = Instant.now();
        if (from != null && to != null) {
            return new TimeWindow(from, to, "CUSTOM");
        }
        if ("TODAY".equalsIgnoreCase(period)) {
            Instant start = now.truncatedTo(ChronoUnit.DAYS);
            return new TimeWindow(start, now, "TODAY");
        }
        if ("LAST_7_DAYS".equalsIgnoreCase(period)) {
            return new TimeWindow(now.minus(7, ChronoUnit.DAYS), now, "LAST_7_DAYS");
        }
        if ("LAST_30_DAYS".equalsIgnoreCase(period)) {
            return new TimeWindow(now.minus(30, ChronoUnit.DAYS), now, "LAST_30_DAYS");
        }
        // Default to all / last 90 days
        return new TimeWindow(now.minus(90, ChronoUnit.DAYS), now, "ALL");
    }

    private boolean isWithinWindow(Instant time, Instant start, Instant end) {
        if (time == null) return false;
        return (time.equals(start) || time.isAfter(start)) && (time.equals(end) || time.isBefore(end));
    }

    private void enforceNotAuditor(String role, String operation) {
        if (role != null && (role.equals("ROLE_SUPPORT_QUALITY_AUDITOR") || role.equals("ROLE_SUPPORT_AUDITOR"))) {
            throw new SecurityException("Auditor Zero-Mutation Guard: Auditor cannot " + operation);
        }
    }

    private void enforceTenantScope(String resourceScope, String callerScope) {
        if (callerScope == null || callerScope.isBlank()
                || (resourceScope != null && !resourceScope.isBlank() && !"GLOBAL".equalsIgnoreCase(callerScope)
                && !resourceScope.equalsIgnoreCase(callerScope))) {
            throw new SecurityException("Tenant access violation: Caller scope " + callerScope + " cannot access " + resourceScope);
        }
    }

    private boolean isCompanyScopeAllowed(String resourceScope, String callerScope) {
        if (callerScope == null || callerScope.isBlank()) return false;
        if ("GLOBAL".equalsIgnoreCase(callerScope)) return true;
        if (resourceScope == null || "GLOBAL".equalsIgnoreCase(resourceScope)) return false;
        return callerScope.equalsIgnoreCase(resourceScope);
    }

    private static class TimeWindow {
        final Instant start;
        final Instant end;
        final String periodName;

        TimeWindow(Instant start, Instant end, String periodName) {
            this.start = start;
            this.end = end;
            this.periodName = periodName;
        }
    }
}

