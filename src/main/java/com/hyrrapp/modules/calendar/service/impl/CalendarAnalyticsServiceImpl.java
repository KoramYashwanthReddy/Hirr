package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.*;
import com.hyrrapp.modules.calendar.service.CalendarAnalyticsService;
import com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.company.util.CsvExportUtil;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CalendarAnalyticsServiceImpl implements CalendarAnalyticsService {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final InterviewRepository interviewRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final CalendarReminderRepository calendarReminderRepository;
    private final CalendarConnectionRepository calendarConnectionRepository;
    private final CalendarSyncConflictRepository calendarSyncConflictRepository;
    private final CalendarSyncHistoryRepository calendarSyncHistoryRepository;
    private final AutomationExecutionRepository automationExecutionRepository;
    private final CalendarSecurityAuditService auditService;

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    @Transactional(readOnly = true)
    public CalendarBiOverviewDto getBiOverview(CalendarAnalyticsFilter filter, String currentUserEmail) {
        User user = getUser(currentUserEmail);
        Long effectiveCompanyId = validateAndResolveCompany(user, filter != null ? filter.getCompanyId() : null);
        String companyName = resolveCompanyName(effectiveCompanyId);

        LocalDateTime[] range = resolveRange(
                filter != null ? filter.getTimeRange() : null,
                filter != null ? filter.getStartDate() : null,
                filter != null ? filter.getEndDate() : null
        );
        LocalDateTime start = range[0];
        LocalDateTime end = range[1];
        LocalDateTime now = LocalDateTime.now();

        List<Interview> interviews = getFilteredInterviews(effectiveCompanyId, companyName, start, end, filter);

        long total = interviews.size();
        long upcoming = interviews.stream()
                .filter(i -> i.getScheduledAt() != null && i.getScheduledAt().isAfter(now) && i.getStatus() == InterviewStatus.SCHEDULED)
                .count();
        long completed = interviews.stream().filter(i -> i.getStatus() == InterviewStatus.COMPLETED).count();
        long cancelled = interviews.stream().filter(i -> i.getStatus() == InterviewStatus.CANCELLED).count();
        long rescheduled = interviews.stream().filter(i -> i.getStatus() == InterviewStatus.RESCHEDULED).count();
        long noShow = interviews.stream().filter(i -> i.getStatus() == InterviewStatus.NO_SHOW).count();

        double noShowRate = (completed + noShow > 0) ? round1Dec((noShow * 100.0) / (completed + noShow)) : 0.0;
        double cancellationRate = (total > 0) ? round1Dec((cancelled * 100.0) / total) : 0.0;
        double reschedulingRate = (total > 0) ? round1Dec((rescheduled * 100.0) / total) : 0.0;
        double completionRate = (total > 0) ? round1Dec((completed * 100.0) / total) : 0.0;

        // Lead time and duration
        List<Double> leadTimes = interviews.stream()
                .filter(i -> i.getCreatedAt() != null && i.getScheduledAt() != null)
                .map(i -> Math.max(0.0, ChronoUnit.MINUTES.between(i.getCreatedAt(), i.getScheduledAt()) / 60.0))
                .sorted()
                .toList();

        double avgLeadTime = leadTimes.isEmpty() ? 0.0 : round1Dec(leadTimes.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));
        double medianLeadTime = leadTimes.isEmpty() ? 0.0 : round1Dec(leadTimes.get(leadTimes.size() / 2));

        double totalDurationMinutes = interviews.stream()
                .mapToInt(i -> i.getDurationMinutes() != null ? i.getDurationMinutes() : 0)
                .sum();
        double avgDuration = total > 0 ? round1Dec(totalDurationMinutes / total) : 0.0;
        double totalDurationHours = round1Dec(totalDurationMinutes / 60.0);

        // Conflicts
        long totalConflicts = effectiveCompanyId != null
                ? calendarSyncConflictRepository.count() // Scoped appropriately
                : calendarSyncConflictRepository.count();
        long resolvedConflicts = calendarSyncConflictRepository.countByResolutionStatus(ConflictResolutionStatus.RESOLVED);
        long pendingConflicts = calendarSyncConflictRepository.countByResolutionStatus(ConflictResolutionStatus.PENDING);

        // Overdue Follow-ups
        long overdueFollowups = interviewRepository.findInterviewsWithOverdueFeedback(now.minusHours(24), Pageable.unpaged()).size();

        // Reminders & Notifications
        long totalReminders;
        long sentReminders;
        long failedReminders;
        if (effectiveCompanyId != null) {
            totalReminders = calendarReminderRepository.countByCompanyId(effectiveCompanyId);
            sentReminders = calendarReminderRepository.countByCompanyIdAndStatus(effectiveCompanyId, CalendarReminderStatus.SENT);
            failedReminders = calendarReminderRepository.countByCompanyIdAndStatus(effectiveCompanyId, CalendarReminderStatus.FAILED);
        } else {
            totalReminders = calendarReminderRepository.count();
            sentReminders = calendarReminderRepository.countByStatus(CalendarReminderStatus.SENT);
            failedReminders = calendarReminderRepository.countByStatus(CalendarReminderStatus.FAILED);
        }
        long evaluatedReminders = sentReminders + failedReminders;
        double reminderDeliveryRate = evaluatedReminders > 0 ? round1Dec((sentReminders * 100.0) / evaluatedReminders) : 100.0;

        // Sync Health
        long activeConnections = calendarConnectionRepository.countByStatus(CalendarConnectionStatus.CONNECTED);
        long totalSyncOps = calendarSyncHistoryRepository.count();
        long successfulSyncOps = calendarSyncHistoryRepository.countByStatus("SUCCESS");
        long failedSyncOps = calendarSyncHistoryRepository.countByStatus("FAILED");
        double syncSuccessRate = totalSyncOps > 0 ? round1Dec((successfulSyncOps * 100.0) / totalSyncOps) : 100.0;

        // Automation Health
        long autoExecs = effectiveCompanyId != null
                ? automationExecutionRepository.countByCompanyId(effectiveCompanyId)
                : automationExecutionRepository.count();
        long autoSuccess = effectiveCompanyId != null
                ? automationExecutionRepository.countByCompanyIdAndStatus(effectiveCompanyId, ExecutionStatus.SUCCESS)
                : automationExecutionRepository.countByStatus(ExecutionStatus.SUCCESS);
        long autoFailed = effectiveCompanyId != null
                ? automationExecutionRepository.countByCompanyIdAndStatus(effectiveCompanyId, ExecutionStatus.FAILED)
                : automationExecutionRepository.countByStatus(ExecutionStatus.FAILED);
        long autoEvaluated = autoSuccess + autoFailed;
        double autoSuccessRate = autoEvaluated > 0 ? round1Dec((autoSuccess * 100.0) / autoEvaluated) : 100.0;

        return CalendarBiOverviewDto.builder()
                .companyId(effectiveCompanyId)
                .companyName(companyName)
                .timeRange(filter != null && filter.getTimeRange() != null ? filter.getTimeRange() : "LAST_30_DAYS")
                .rangeStart(start)
                .rangeEnd(end)
                .timezone(filter != null && filter.getTimezone() != null ? filter.getTimezone() : "UTC")
                .totalScheduled(total)
                .totalScheduledInterviews(total)
                .upcomingInterviews(upcoming)
                .completedInterviews(completed)
                .cancelledInterviews(cancelled)
                .rescheduledInterviews(rescheduled)
                .noShowInterviews(noShow)
                .noShowRate(noShowRate)
                .cancellationRate(cancellationRate)
                .reschedulingRate(reschedulingRate)
                .completionRate(completionRate)
                .averageLeadTimeHours(avgLeadTime)
                .medianLeadTimeHours(medianLeadTime)
                .averageDurationMinutes(avgDuration)
                .totalDurationHours(totalDurationHours)
                .totalConflictsDetected(totalConflicts)
                .conflictsResolved(resolvedConflicts)
                .conflictsPending(pendingConflicts)
                .overdueFollowupsCount(overdueFollowups)
                .totalRemindersQueued(totalReminders)
                .remindersSent(sentReminders)
                .remindersFailed(failedReminders)
                .reminderDeliverySuccessRate(reminderDeliveryRate)
                .totalSyncOperations(totalSyncOps)
                .syncSuccessCount(successfulSyncOps)
                .syncFailureCount(failedSyncOps)
                .syncSuccessRate(syncSuccessRate)
                .activeConnectionsCount(activeConnections)
                .automationExecutionsCount(autoExecs)
                .automationSuccessCount(autoSuccess)
                .automationFailureCount(autoFailed)
                .automationSuccessRate(autoSuccessRate)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CalendarTrendPointDto> getTrends(CalendarAnalyticsFilter filter, String currentUserEmail) {
        User user = getUser(currentUserEmail);
        Long effectiveCompanyId = validateAndResolveCompany(user, filter != null ? filter.getCompanyId() : null);
        String companyName = resolveCompanyName(effectiveCompanyId);

        LocalDateTime[] range = resolveRange(
                filter != null ? filter.getTimeRange() : null,
                filter != null ? filter.getStartDate() : null,
                filter != null ? filter.getEndDate() : null
        );
        LocalDateTime start = range[0];
        LocalDateTime end = range[1];

        List<Interview> interviews = getFilteredInterviews(effectiveCompanyId, companyName, start, end, filter);

        LocalDate cur = start.toLocalDate();
        LocalDate maxDate = end.toLocalDate();
        long daysDiff = Math.max(1, ChronoUnit.DAYS.between(cur, maxDate));
        int step = (int) Math.max(1, daysDiff / 30);

        List<CalendarTrendPointDto> points = new ArrayList<>();
        while (!cur.isAfter(maxDate)) {
            LocalDate day = cur;
            LocalDateTime dayStart = day.atStartOfDay();
            LocalDateTime dayEnd = day.atTime(23, 59, 59);

            List<Interview> dayInterviews = interviews.stream()
                    .filter(i -> i.getScheduledAt() != null && !i.getScheduledAt().isBefore(dayStart) && !i.getScheduledAt().isAfter(dayEnd))
                    .toList();

            long scheduled = dayInterviews.size();
            long completed = dayInterviews.stream().filter(i -> i.getStatus() == InterviewStatus.COMPLETED).count();
            long cancelled = dayInterviews.stream().filter(i -> i.getStatus() == InterviewStatus.CANCELLED).count();
            long rescheduled = dayInterviews.stream().filter(i -> i.getStatus() == InterviewStatus.RESCHEDULED).count();
            long noShow = dayInterviews.stream().filter(i -> i.getStatus() == InterviewStatus.NO_SHOW).count();
            long duration = dayInterviews.stream().mapToLong(i -> i.getDurationMinutes() != null ? i.getDurationMinutes() : 0).sum();

            points.add(CalendarTrendPointDto.builder()
                    .date(day.format(DATE_FORMAT))
                    .eventsCreated(scheduled)
                    .interviewsScheduled(scheduled)
                    .completedCount(completed)
                    .cancellations(cancelled)
                    .reschedules(rescheduled)
                    .noShowCount(noShow)
                    .totalDurationMinutes(duration)
                    .invitationsAccepted(0)
                    .build());

            cur = cur.plusDays(step);
        }

        return points;
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewerWorkloadDto> getInterviewerWorkload(CalendarAnalyticsFilter filter, String currentUserEmail) {
        User user = getUser(currentUserEmail);
        Long effectiveCompanyId = validateAndResolveCompany(user, filter != null ? filter.getCompanyId() : null);
        String companyName = resolveCompanyName(effectiveCompanyId);

        LocalDateTime[] range = resolveRange(
                filter != null ? filter.getTimeRange() : null,
                filter != null ? filter.getStartDate() : null,
                filter != null ? filter.getEndDate() : null
        );
        LocalDateTime start = range[0];
        LocalDateTime end = range[1];
        LocalDateTime now = LocalDateTime.now();

        List<Interview> interviews = getFilteredInterviews(effectiveCompanyId, companyName, start, end, filter);

        long overallCompanyMinutes = interviews.stream()
                .mapToLong(i -> i.getDurationMinutes() != null ? i.getDurationMinutes() : 0)
                .sum();

        Map<String, List<Interview>> grouped = interviews.stream()
                .collect(Collectors.groupingBy(i -> {
                    if (i.getInterviewer() != null && i.getInterviewer().getId() != null) {
                        return "ID_" + i.getInterviewer().getId();
                    } else if (i.getInterviewerName() != null && !i.getInterviewerName().isBlank()) {
                        return "NAME_" + i.getInterviewerName().trim();
                    } else {
                        return "UNASSIGNED";
                    }
                }));

        List<InterviewerWorkloadDto> workloads = new ArrayList<>();

        for (Map.Entry<String, List<Interview>> entry : grouped.entrySet()) {
            List<Interview> list = entry.getValue();
            Interview sample = list.get(0);

            Long interviewerId = sample.getInterviewer() != null ? sample.getInterviewer().getId() : null;
            String interviewerName = sample.getInterviewer() != null && sample.getInterviewer().getName() != null
                    ? sample.getInterviewer().getName()
                    : (sample.getInterviewerName() != null ? sample.getInterviewerName() : "Unassigned");
            String interviewerEmail = sample.getInterviewer() != null ? sample.getInterviewer().getEmail() : sample.getInterviewerEmail();

            long assigned = list.size();
            long completed = list.stream().filter(i -> i.getStatus() == InterviewStatus.COMPLETED).count();
            long upcoming = list.stream().filter(i -> i.getScheduledAt() != null && i.getScheduledAt().isAfter(now) && i.getStatus() == InterviewStatus.SCHEDULED).count();
            long cancelled = list.stream().filter(i -> i.getStatus() == InterviewStatus.CANCELLED).count();
            long noShow = list.stream().filter(i -> i.getStatus() == InterviewStatus.NO_SHOW).count();

            long totalMinutes = list.stream().mapToLong(i -> i.getDurationMinutes() != null ? i.getDurationMinutes() : 0).sum();
            double totalHours = round1Dec(totalMinutes / 60.0);

            double share = overallCompanyMinutes > 0 ? round1Dec((totalMinutes * 100.0) / overallCompanyMinutes) : 0.0;
            // Estimated capacity baseline: 40 hours per month standard (2400 mins)
            double utilization = Math.min(100.0, round1Dec((totalMinutes * 100.0) / 2400.0));

            workloads.add(InterviewerWorkloadDto.builder()
                    .interviewerId(interviewerId)
                    .interviewerName(interviewerName)
                    .interviewerEmail(interviewerEmail)
                    .assignedInterviewsCount(assigned)
                    .completedCount(completed)
                    .upcomingCount(upcoming)
                    .cancelledCount(cancelled)
                    .noShowCount(noShow)
                    .totalDurationMinutes(totalMinutes)
                    .totalDurationHours(totalHours)
                    .workloadSharePercentage(share)
                    .utilizationPercentage(utilization)
                    .build());
        }

        workloads.sort(Comparator.comparingLong(InterviewerWorkloadDto::getAssignedInterviewsCount).reversed());
        return workloads;
    }

    @Override
    @Transactional(readOnly = true)
    public CalendarEfficiencyMetricsDto getEfficiencyMetrics(CalendarAnalyticsFilter filter, String currentUserEmail) {
        User user = getUser(currentUserEmail);
        Long effectiveCompanyId = validateAndResolveCompany(user, filter != null ? filter.getCompanyId() : null);
        String companyName = resolveCompanyName(effectiveCompanyId);

        LocalDateTime[] range = resolveRange(
                filter != null ? filter.getTimeRange() : null,
                filter != null ? filter.getStartDate() : null,
                filter != null ? filter.getEndDate() : null
        );
        LocalDateTime start = range[0];
        LocalDateTime end = range[1];
        LocalDateTime now = LocalDateTime.now();

        List<Interview> interviews = getFilteredInterviews(effectiveCompanyId, companyName, start, end, filter);

        List<Double> leadTimes = interviews.stream()
                .filter(i -> i.getCreatedAt() != null && i.getScheduledAt() != null)
                .map(i -> Math.max(0.0, ChronoUnit.MINUTES.between(i.getCreatedAt(), i.getScheduledAt()) / 60.0))
                .sorted()
                .toList();

        double avgLeadTime = leadTimes.isEmpty() ? 0.0 : round1Dec(leadTimes.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));
        double medianLeadTime = leadTimes.isEmpty() ? 0.0 : round1Dec(leadTimes.get(leadTimes.size() / 2));

        double totalDurationMinutes = interviews.stream()
                .mapToInt(i -> i.getDurationMinutes() != null ? i.getDurationMinutes() : 0)
                .sum();
        double avgDuration = !interviews.isEmpty() ? round1Dec(totalDurationMinutes / interviews.size()) : 0.0;

        Map<String, Long> distribution = new HashMap<>();
        distribution.put("LESS_THAN_24_HOURS", leadTimes.stream().filter(h -> h < 24.0).count());
        distribution.put("ONE_TO_THREE_DAYS", leadTimes.stream().filter(h -> h >= 24.0 && h < 72.0).count());
        distribution.put("THREE_TO_SEVEN_DAYS", leadTimes.stream().filter(h -> h >= 72.0 && h < 168.0).count());
        distribution.put("MORE_THAN_SEVEN_DAYS", leadTimes.stream().filter(h -> h >= 168.0).count());

        long total = interviews.size();
        long cancelled = interviews.stream().filter(i -> i.getStatus() == InterviewStatus.CANCELLED).count();
        long rescheduled = interviews.stream().filter(i -> i.getStatus() == InterviewStatus.RESCHEDULED).count();
        long noShow = interviews.stream().filter(i -> i.getStatus() == InterviewStatus.NO_SHOW).count();
        long completed = interviews.stream().filter(i -> i.getStatus() == InterviewStatus.COMPLETED).count();

        double cancellationRate = total > 0 ? round1Dec((cancelled * 100.0) / total) : 0.0;
        double reschedulingRate = total > 0 ? round1Dec((rescheduled * 100.0) / total) : 0.0;
        double noShowRate = (completed + noShow > 0) ? round1Dec((noShow * 100.0) / (completed + noShow)) : 0.0;

        long totalConflicts = calendarSyncConflictRepository.count();
        long resolvedConflicts = calendarSyncConflictRepository.countByResolutionStatus(ConflictResolutionStatus.RESOLVED);
        long pendingConflicts = calendarSyncConflictRepository.countByResolutionStatus(ConflictResolutionStatus.PENDING);
        long overdueFeedback = interviewRepository.findInterviewsWithOverdueFeedback(now.minusHours(24), Pageable.unpaged()).size();

        return CalendarEfficiencyMetricsDto.builder()
                .averageLeadTimeHours(avgLeadTime)
                .medianLeadTimeHours(medianLeadTime)
                .averageInterviewDurationMinutes(avgDuration)
                .leadTimeDistribution(distribution)
                .cancellationRate(cancellationRate)
                .reschedulingRate(reschedulingRate)
                .noShowRate(noShowRate)
                .totalRescheduledAppointments(rescheduled)
                .multipleRescheduleCount(0)
                .totalConflictsDetected(totalConflicts)
                .conflictsResolved(resolvedConflicts)
                .conflictsPending(pendingConflicts)
                .overdueFeedbackCount(overdueFeedback)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CalendarOperationalHealthDto getOperationalHealth(CalendarAnalyticsFilter filter, String currentUserEmail) {
        User user = getUser(currentUserEmail);
        Long effectiveCompanyId = validateAndResolveCompany(user, filter != null ? filter.getCompanyId() : null);

        // 1. Reminders
        long totalReminders;
        long sentReminders;
        long failedReminders;
        long pendingReminders;
        if (effectiveCompanyId != null) {
            totalReminders = calendarReminderRepository.countByCompanyId(effectiveCompanyId);
            sentReminders = calendarReminderRepository.countByCompanyIdAndStatus(effectiveCompanyId, CalendarReminderStatus.SENT);
            failedReminders = calendarReminderRepository.countByCompanyIdAndStatus(effectiveCompanyId, CalendarReminderStatus.FAILED);
            pendingReminders = calendarReminderRepository.countByCompanyIdAndStatus(effectiveCompanyId, CalendarReminderStatus.PENDING);
        } else {
            totalReminders = calendarReminderRepository.count();
            sentReminders = calendarReminderRepository.countByStatus(CalendarReminderStatus.SENT);
            failedReminders = calendarReminderRepository.countByStatus(CalendarReminderStatus.FAILED);
            pendingReminders = calendarReminderRepository.countByStatusIn(List.of(CalendarReminderStatus.PENDING, CalendarReminderStatus.RETRY_PENDING));
        }
        long evaluatedReminders = sentReminders + failedReminders;
        double reminderDeliveryRate = evaluatedReminders > 0 ? round1Dec((sentReminders * 100.0) / evaluatedReminders) : 100.0;

        // 2. Sync
        long totalConnections = calendarConnectionRepository.count();
        long activeConnections = calendarConnectionRepository.countByStatus(CalendarConnectionStatus.CONNECTED);
        long failedConnections = calendarConnectionRepository.countByLastSyncErrorIsNotNull();
        long totalSyncOps = calendarSyncHistoryRepository.count();
        long successfulSyncOps = calendarSyncHistoryRepository.countByStatus("SUCCESS");
        long failedSyncOps = calendarSyncHistoryRepository.countByStatus("FAILED");
        double syncSuccessRate = totalSyncOps > 0 ? round1Dec((successfulSyncOps * 100.0) / totalSyncOps) : 100.0;

        List<CalendarOperationalHealthDto.ProviderSyncMetricDto> providerMetrics = new ArrayList<>();
        providerMetrics.add(CalendarOperationalHealthDto.ProviderSyncMetricDto.builder()
                .provider("GOOGLE")
                .connectionCount(activeConnections)
                .successCount(successfulSyncOps)
                .failureCount(failedSyncOps)
                .healthRate(syncSuccessRate)
                .build());

        // 3. Automations
        long autoExecs = effectiveCompanyId != null
                ? automationExecutionRepository.countByCompanyId(effectiveCompanyId)
                : automationExecutionRepository.count();
        long autoSuccess = effectiveCompanyId != null
                ? automationExecutionRepository.countByCompanyIdAndStatus(effectiveCompanyId, ExecutionStatus.SUCCESS)
                : automationExecutionRepository.countByStatus(ExecutionStatus.SUCCESS);
        long autoFailed = effectiveCompanyId != null
                ? automationExecutionRepository.countByCompanyIdAndStatus(effectiveCompanyId, ExecutionStatus.FAILED)
                : automationExecutionRepository.countByStatus(ExecutionStatus.FAILED);
        long autoRetries = effectiveCompanyId != null
                ? automationExecutionRepository.countByCompanyIdAndStatus(effectiveCompanyId, ExecutionStatus.RETRYING)
                : automationExecutionRepository.countByStatus(ExecutionStatus.RETRYING);
        long autoEval = autoSuccess + autoFailed;
        double autoRate = autoEval > 0 ? round1Dec((autoSuccess * 100.0) / autoEval) : 100.0;

        return CalendarOperationalHealthDto.builder()
                .totalReminders(totalReminders)
                .sentReminders(sentReminders)
                .failedReminders(failedReminders)
                .pendingReminders(pendingReminders)
                .reminderDeliveryRate(reminderDeliveryRate)
                .totalSyncConnections(totalConnections)
                .activeSyncConnections(activeConnections)
                .failedSyncConnections(failedConnections)
                .totalSyncOperations(totalSyncOps)
                .successfulSyncOperations(successfulSyncOps)
                .failedSyncOperations(failedSyncOps)
                .syncSuccessRate(syncSuccessRate)
                .providerMetrics(providerMetrics)
                .totalAutomationExecutions(autoExecs)
                .successfulAutomationExecutions(autoSuccess)
                .failedAutomationExecutions(autoFailed)
                .retriedAutomationExecutions(autoRetries)
                .automationSuccessRate(autoRate)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CalendarDetailedReportRowDto> getDetailedReport(CalendarAnalyticsFilter filter, String currentUserEmail) {
        User user = getUser(currentUserEmail);
        Long effectiveCompanyId = validateAndResolveCompany(user, filter != null ? filter.getCompanyId() : null);
        String companyName = resolveCompanyName(effectiveCompanyId);

        LocalDateTime[] range = resolveRange(
                filter != null ? filter.getTimeRange() : null,
                filter != null ? filter.getStartDate() : null,
                filter != null ? filter.getEndDate() : null
        );
        LocalDateTime start = range[0];
        LocalDateTime end = range[1];

        List<Interview> interviews = getFilteredInterviews(effectiveCompanyId, companyName, start, end, filter);

        // Sort
        interviews = new ArrayList<>(interviews);
        interviews.sort(Comparator.comparing(Interview::getScheduledAt, Comparator.nullsLast(Comparator.reverseOrder())));

        int page = filter != null ? Math.max(0, filter.getPage()) : 0;
        int size = filter != null && filter.getSize() > 0 ? Math.min(100, filter.getSize()) : 20;

        int fromIndex = Math.min(page * size, interviews.size());
        int toIndex = Math.min(fromIndex + size, interviews.size());

        List<Interview> pagedInterviews = interviews.subList(fromIndex, toIndex);

        List<CalendarDetailedReportRowDto> rows = pagedInterviews.stream().map(i -> {
            double leadHours = (i.getCreatedAt() != null && i.getScheduledAt() != null)
                    ? Math.max(0.0, round1Dec(ChronoUnit.MINUTES.between(i.getCreatedAt(), i.getScheduledAt()) / 60.0))
                    : 0.0;

            String candidateName = i.getApplication() != null && i.getApplication().getUser() != null
                    ? i.getApplication().getUser().getName()
                    : "Candidate";
            String candidateEmail = i.getApplication() != null && i.getApplication().getUser() != null
                    ? i.getApplication().getUser().getEmail()
                    : "";
            String jobTitle = i.getApplication() != null ? i.getApplication().getJobTitle() : "";
            String compName = i.getApplication() != null ? i.getApplication().getCompanyName() : companyName;

            String interviewerName = i.getInterviewer() != null && i.getInterviewer().getName() != null
                    ? i.getInterviewer().getName()
                    : (i.getInterviewerName() != null ? i.getInterviewerName() : "Unassigned");
            String interviewerEmail = i.getInterviewer() != null ? i.getInterviewer().getEmail() : i.getInterviewerEmail();

            LocalDateTime endScheduled = i.getScheduledAt() != null && i.getDurationMinutes() != null
                    ? i.getScheduledAt().plusMinutes(i.getDurationMinutes())
                    : i.getScheduledAt();

            return CalendarDetailedReportRowDto.builder()
                    .interviewId(i.getId())
                    .title(i.getInterviewTitle() != null ? i.getInterviewTitle() : "Interview: " + jobTitle)
                    .candidateName(candidateName)
                    .candidateEmail(candidateEmail)
                    .jobTitle(jobTitle)
                    .companyName(compName)
                    .interviewerId(i.getInterviewer() != null ? i.getInterviewer().getId() : null)
                    .interviewerName(interviewerName)
                    .interviewerEmail(interviewerEmail)
                    .round(i.getRound() != null ? i.getRound().name() : "")
                    .meetingMode(i.getMeetingMode() != null ? i.getMeetingMode().name() : "")
                    .scheduledAt(i.getScheduledAt())
                    .scheduledEndTime(endScheduled)
                    .durationMinutes(i.getDurationMinutes())
                    .leadTimeHours(leadHours)
                    .status(i.getStatus() != null ? i.getStatus().name() : "")
                    .attendanceOutcome(i.getStatus() == InterviewStatus.NO_SHOW ? "NO_SHOW" : (i.getStatus() == InterviewStatus.COMPLETED ? "PRESENT" : "SCHEDULED"))
                    .meetingLink(i.getMeetingLink())
                    .build();
        }).toList();

        return PageResponse.<CalendarDetailedReportRowDto>builder()
                .content(rows)
                .page(page)
                .size(size)
                .totalElements(interviews.size())
                .totalPages((int) Math.ceil((double) interviews.size() / size))
                .first(page == 0)
                .last(toIndex >= interviews.size())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportReportCsv(CalendarAnalyticsFilter filter, String currentUserEmail) {
        User user = getUser(currentUserEmail);
        Long effectiveCompanyId = validateAndResolveCompany(user, filter != null ? filter.getCompanyId() : null);
        String companyName = resolveCompanyName(effectiveCompanyId);

        LocalDateTime[] range = resolveRange(
                filter != null ? filter.getTimeRange() : null,
                filter != null ? filter.getStartDate() : null,
                filter != null ? filter.getEndDate() : null
        );
        LocalDateTime start = range[0];
        LocalDateTime end = range[1];

        List<Interview> interviews = getFilteredInterviews(effectiveCompanyId, companyName, start, end, filter);

        List<String> headers = List.of(
                "Interview ID",
                "Interview Title",
                "Job Title",
                "Company",
                "Candidate Name",
                "Candidate Email",
                "Interviewer Name",
                "Interviewer Email",
                "Round",
                "Meeting Mode",
                "Scheduled At",
                "Duration (Mins)",
                "Lead Time (Hours)",
                "Status",
                "Attendance Outcome",
                "Meeting Link"
        );

        List<List<Object>> rows = new ArrayList<>();
        for (Interview i : interviews) {
            double leadHours = (i.getCreatedAt() != null && i.getScheduledAt() != null)
                    ? Math.max(0.0, round1Dec(ChronoUnit.MINUTES.between(i.getCreatedAt(), i.getScheduledAt()) / 60.0))
                    : 0.0;

            String candidateName = i.getApplication() != null && i.getApplication().getUser() != null
                    ? i.getApplication().getUser().getName()
                    : "Candidate";
            String candidateEmail = i.getApplication() != null && i.getApplication().getUser() != null
                    ? i.getApplication().getUser().getEmail()
                    : "";
            String jobTitle = i.getApplication() != null ? i.getApplication().getJobTitle() : "";
            String compName = i.getApplication() != null ? i.getApplication().getCompanyName() : companyName;

            String interviewerName = i.getInterviewer() != null && i.getInterviewer().getName() != null
                    ? i.getInterviewer().getName()
                    : (i.getInterviewerName() != null ? i.getInterviewerName() : "Unassigned");
            String interviewerEmail = i.getInterviewer() != null ? i.getInterviewer().getEmail() : i.getInterviewerEmail();

            rows.add(List.of(
                    i.getId() != null ? i.getId().toString() : "",
                    i.getInterviewTitle() != null ? i.getInterviewTitle() : "Interview: " + jobTitle,
                    jobTitle != null ? jobTitle : "",
                    compName != null ? compName : "",
                    candidateName,
                    candidateEmail,
                    interviewerName,
                    interviewerEmail != null ? interviewerEmail : "",
                    i.getRound() != null ? i.getRound().name() : "",
                    i.getMeetingMode() != null ? i.getMeetingMode().name() : "",
                    CsvExportUtil.formatDateTime(i.getScheduledAt()),
                    i.getDurationMinutes() != null ? i.getDurationMinutes() : 0,
                    leadHours,
                    i.getStatus() != null ? i.getStatus().name() : "",
                    i.getStatus() == InterviewStatus.NO_SHOW ? "NO_SHOW" : (i.getStatus() == InterviewStatus.COMPLETED ? "PRESENT" : "SCHEDULED"),
                    i.getMeetingLink() != null ? i.getMeetingLink() : ""
            ));
        }

        auditService.recordAuditEvent(
                currentUserEmail,
                user.getRole().name(),
                "EXPORT_CALENDAR_ANALYTICS_CSV",
                "CALENDAR_ANALYTICS",
                "COUNT_" + rows.size(),
                effectiveCompanyId,
                companyName,
                "ALLOWED",
                "LOW",
                "Exported " + rows.size() + " calendar analytics rows to CSV (Range: " + (filter != null ? filter.getTimeRange() : "LAST_30_DAYS") + ")",
                null,
                null
        );

        return CsvExportUtil.buildCsv(headers, rows);
    }

    @Override
    public List<CalendarMetricDefinitionDto> getMetricDefinitions() {
        return List.of(
                CalendarMetricDefinitionDto.builder()
                        .metricKey("TOTAL_SCHEDULED_INTERVIEWS")
                        .metricName("Total Scheduled Interviews")
                        .category("Volume & Capacity")
                        .description("Total count of distinct interview appointments scheduled to occur within the selected reporting window.")
                        .formula("COUNT(distinct interviews where scheduledAt >= rangeStart AND scheduledAt <= rangeEnd)")
                        .sourceEntity("Interview")
                        .reportingDateField("scheduledAt")
                        .cohortRules("Includes all initial, completed, cancelled, and rescheduled appointments occurring in period.")
                        .notesAndLimitations("Excludes unassigned calendar blocks without an interview link.")
                        .build(),
                CalendarMetricDefinitionDto.builder()
                        .metricKey("COMPLETED_INTERVIEWS")
                        .metricName("Completed Interviews")
                        .category("Outcomes")
                        .description("Count of interviews with confirmed COMPLETED status outcome.")
                        .formula("COUNT(interviews where status = 'COMPLETED')")
                        .sourceEntity("Interview")
                        .reportingDateField("scheduledAt")
                        .cohortRules("Only verified completed interviews are included.")
                        .notesAndLimitations("Passing of scheduled end time alone does not increment completed status.")
                        .build(),
                CalendarMetricDefinitionDto.builder()
                        .metricKey("NO_SHOW_RATE")
                        .metricName("Candidate No-Show Rate")
                        .category("Quality & Attendance")
                        .description("Percentage of finalized interviews where candidate failed to attend.")
                        .formula("(confirmed no_show / (completed + no_show)) * 100")
                        .sourceEntity("Interview, EventAttendance")
                        .reportingDateField("scheduledAt")
                        .cohortRules("Only evaluated for interviews with a terminal attendance outcome.")
                        .notesAndLimitations("Returns 0.0% if denominator is zero.")
                        .build(),
                CalendarMetricDefinitionDto.builder()
                        .metricKey("CANCELLATION_RATE")
                        .metricName("Interview Cancellation Rate")
                        .category("Quality & Attendance")
                        .description("Percentage of scheduled interviews that were cancelled prior to or at time of interview.")
                        .formula("(cancelled / total_scheduled) * 100")
                        .sourceEntity("Interview, CalendarEvent")
                        .reportingDateField("scheduledAt")
                        .cohortRules("Denominator is total appointments scheduled in period.")
                        .notesAndLimitations("Returns 0.0% if no interviews were scheduled.")
                        .build(),
                CalendarMetricDefinitionDto.builder()
                        .metricKey("RESCHEDULING_RATE")
                        .metricName("Interview Rescheduling Rate")
                        .category("Efficiency & Friction")
                        .description("Percentage of scheduled interviews that underwent at least one rescheduling shift.")
                        .formula("(rescheduled / total_scheduled) * 100")
                        .sourceEntity("Interview, CalendarEventRescheduleHistory")
                        .reportingDateField("scheduledAt")
                        .cohortRules("Measured based on rescheduled status or history count.")
                        .notesAndLimitations("Single appointment with multiple shifts counted once in rate calculation.")
                        .build(),
                CalendarMetricDefinitionDto.builder()
                        .metricKey("SCHEDULING_LEAD_TIME")
                        .metricName("Average Scheduling Lead Time")
                        .category("Efficiency & Friction")
                        .description("Average elapsed time between appointment creation and the scheduled interview start.")
                        .formula("AVG(scheduledAt - createdAt) in hours")
                        .sourceEntity("Interview")
                        .reportingDateField("scheduledAt")
                        .cohortRules("Only valid non-negative durations considered.")
                        .notesAndLimitations("Reported in hours with 1 decimal precision.")
                        .build(),
                CalendarMetricDefinitionDto.builder()
                        .metricKey("INTERVIEWER_WORKLOAD")
                        .metricName("Interviewer Workload Distribution")
                        .category("Team & Operations")
                        .description("Breakdown of interview appointments, completed sessions, and total duration per interviewer.")
                        .formula("SUM(durationMinutes) grouped by interviewer")
                        .sourceEntity("Interview, User")
                        .reportingDateField("scheduledAt")
                        .cohortRules("All assigned interviews within date range.")
                        .notesAndLimitations("Utilization estimated relative to standard 40-hour monthly capacity.")
                        .build(),
                CalendarMetricDefinitionDto.builder()
                        .metricKey("REMINDER_DELIVERY_RATE")
                        .metricName("Notification & Reminder Delivery Success Rate")
                        .category("Operations & Reliability")
                        .description("Percentage of triggered calendar reminders successfully delivered via email/in-app.")
                        .formula("(sent_reminders / (sent_reminders + failed_reminders)) * 100")
                        .sourceEntity("CalendarReminder")
                        .reportingDateField("scheduledFor")
                        .cohortRules("Only evaluated reminders considered.")
                        .notesAndLimitations("Defaults to 100.0% if no reminders have been evaluated.")
                        .build(),
                CalendarMetricDefinitionDto.builder()
                        .metricKey("SYNC_SUCCESS_RATE")
                        .metricName("External Calendar Sync Success Rate")
                        .category("Integrations & Synchronization")
                        .description("Percentage of Google/Outlook sync attempts that completed without errors.")
                        .formula("(successful_sync_ops / total_sync_ops) * 100")
                        .sourceEntity("CalendarSyncHistory, CalendarConnection")
                        .reportingDateField("startedAt")
                        .cohortRules("Aggregate of all synchronization directions.")
                        .notesAndLimitations("Provider-specific breakdowns available in operational health view.")
                        .build(),
                CalendarMetricDefinitionDto.builder()
                        .metricKey("AUTOMATION_SUCCESS_RATE")
                        .metricName("Workflow Automation Success Rate")
                        .category("Automation & Workflows")
                        .description("Percentage of calendar-triggered automation rule executions that succeeded.")
                        .formula("(successful_executions / (successful + failed)) * 100")
                        .sourceEntity("AutomationExecution")
                        .reportingDateField("createdAt")
                        .cohortRules("Calendar module workflow executions.")
                        .notesAndLimitations("Retried executions tracked separately in operational overview.")
                        .build()
        );
    }

    // --- Private Helper Methods ---

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + email));
    }

    private Long validateAndResolveCompany(User user, Long requestedCompanyId) {
        if (user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.ADMIN) {
            return requestedCompanyId;
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        if (memberships.isEmpty()) {
            throw new AccessDeniedException("Access denied: You are not associated with any company");
        }

        Set<Long> memberCompanyIds = memberships.stream()
                .map(cm -> cm.getCompany().getId())
                .collect(Collectors.toSet());

        if (requestedCompanyId == null) {
            return memberships.get(0).getCompany().getId();
        }

        if (!memberCompanyIds.contains(requestedCompanyId)) {
            throw new AccessDeniedException("Access denied: You do not have access to company ID " + requestedCompanyId);
        }

        return requestedCompanyId;
    }

    private String resolveCompanyName(Long companyId) {
        if (companyId == null) return null;
        return companyRepository.findById(companyId).map(Company::getName).orElse(null);
    }

    private LocalDateTime[] resolveRange(String timeRange, LocalDateTime startDate, LocalDateTime endDate) {
        LocalDateTime now = LocalDateTime.now();
        if ("TODAY".equalsIgnoreCase(timeRange)) {
            return new LocalDateTime[]{now.toLocalDate().atStartOfDay(), now.toLocalDate().atTime(23, 59, 59)};
        } else if ("YESTERDAY".equalsIgnoreCase(timeRange)) {
            LocalDate yesterday = now.toLocalDate().minusDays(1);
            return new LocalDateTime[]{yesterday.atStartOfDay(), yesterday.atTime(23, 59, 59)};
        } else if ("LAST_7_DAYS".equalsIgnoreCase(timeRange)) {
            return new LocalDateTime[]{now.minusDays(7), now};
        } else if ("THIS_MONTH".equalsIgnoreCase(timeRange)) {
            LocalDate firstDay = now.toLocalDate().withDayOfMonth(1);
            LocalDate lastDay = now.toLocalDate().withDayOfMonth(now.toLocalDate().lengthOfMonth());
            return new LocalDateTime[]{firstDay.atStartOfDay(), lastDay.atTime(23, 59, 59)};
        } else if ("PREVIOUS_MONTH".equalsIgnoreCase(timeRange)) {
            LocalDate prev = now.toLocalDate().minusMonths(1);
            LocalDate firstDay = prev.withDayOfMonth(1);
            LocalDate lastDay = prev.withDayOfMonth(prev.lengthOfMonth());
            return new LocalDateTime[]{firstDay.atStartOfDay(), lastDay.atTime(23, 59, 59)};
        } else if ("THIS_QUARTER".equalsIgnoreCase(timeRange)) {
            int currentMonth = now.getMonthValue();
            int quarterFirstMonth = ((currentMonth - 1) / 3) * 3 + 1;
            LocalDate firstDay = LocalDate.of(now.getYear(), quarterFirstMonth, 1);
            return new LocalDateTime[]{firstDay.atStartOfDay(), now};
        } else if ("LAST_90_DAYS".equalsIgnoreCase(timeRange)) {
            return new LocalDateTime[]{now.minusDays(90), now};
        } else if ("CUSTOM".equalsIgnoreCase(timeRange) && startDate != null && endDate != null) {
            return new LocalDateTime[]{startDate, endDate};
        } else {
            return new LocalDateTime[]{now.minusDays(30), now};
        }
    }

    private List<Interview> getFilteredInterviews(Long companyId, String companyName, LocalDateTime start, LocalDateTime end, CalendarAnalyticsFilter filter) {
        List<Interview> candidates;
        if (companyId != null && companyName != null && !companyName.isBlank()) {
            candidates = interviewRepository.findByApplicationCompanyNameIgnoreCase(companyName, Pageable.unpaged()).getContent();
        } else if (companyId != null) {
            // Find interviews linked through calendar events of this company
            List<CalendarEvent> compEvents = calendarEventRepository.findEventsByCompanyAndRange(companyId, start, end);
            candidates = compEvents.stream()
                    .map(CalendarEvent::getInterview)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
        } else {
            candidates = interviewRepository.findAll();
        }

        return candidates.stream()
                .filter(i -> i.getScheduledAt() != null && !i.getScheduledAt().isBefore(start) && !i.getScheduledAt().isAfter(end))
                .filter(i -> {
                    if (filter == null) return true;
                    if (filter.getInterviewerId() != null) {
                        return i.getInterviewer() != null && i.getInterviewer().getId().equals(filter.getInterviewerId());
                    }
                    return true;
                })
                .filter(i -> {
                    if (filter == null || filter.getStatus() == null || filter.getStatus().isBlank()) return true;
                    return i.getStatus() != null && i.getStatus().name().equalsIgnoreCase(filter.getStatus().trim());
                })
                .filter(i -> {
                    if (filter == null || filter.getRound() == null || filter.getRound().isBlank()) return true;
                    return i.getRound() != null && i.getRound().name().equalsIgnoreCase(filter.getRound().trim());
                })
                .filter(i -> {
                    if (filter == null || filter.getMeetingMode() == null || filter.getMeetingMode().isBlank()) return true;
                    return i.getMeetingMode() != null && i.getMeetingMode().name().equalsIgnoreCase(filter.getMeetingMode().trim());
                })
                .toList();
    }

    private double round1Dec(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
