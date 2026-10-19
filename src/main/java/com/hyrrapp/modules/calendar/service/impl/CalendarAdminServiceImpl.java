package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.*;
import com.hyrrapp.modules.calendar.scheduler.CalendarReminderScheduler;
import com.hyrrapp.modules.calendar.service.CalendarAdminService;
import com.hyrrapp.modules.calendar.service.CalendarMeetingService;
import com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.util.CsvExportUtil;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CalendarAdminServiceImpl implements CalendarAdminService {

    private final CalendarAuditLogRepository calendarAuditLogRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final CalendarParticipantRepository calendarParticipantRepository;
    private final CalendarReminderRepository calendarReminderRepository;
    private final CalendarConnectionRepository calendarConnectionRepository;
    private final InterviewRepository interviewRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CalendarMeetingService calendarMeetingService;
    private final CalendarReminderScheduler calendarReminderScheduler;
    private final CalendarSecurityAuditService auditService;

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    @Transactional(readOnly = true)
    public CalendarAnalyticsSummaryDto getCalendarAnalytics(
            String timeRange,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Long companyId,
            String currentUserEmail
    ) {
        User user = getUser(currentUserEmail);
        Long effectiveCompanyId = validateAndResolveCompany(user, companyId);
        String companyName = resolveCompanyName(effectiveCompanyId);

        LocalDateTime[] range = resolveRange(timeRange, startDate, endDate);
        LocalDateTime start = range[0];
        LocalDateTime end = range[1];
        LocalDateTime now = LocalDateTime.now();

        // 1. Calendar Events
        long totalEvents = calendarEventRepository.countEventsByCompany(effectiveCompanyId);
        long upcomingEvents = calendarEventRepository.countUpcomingEventsByCompany(effectiveCompanyId, now);
        long completedEvents = calendarEventRepository.countEventsByCompanyAndStatus(effectiveCompanyId, CalendarEventStatus.COMPLETED);
        long cancelledEvents = calendarEventRepository.countEventsByCompanyAndStatus(effectiveCompanyId, CalendarEventStatus.CANCELLED);
        long rescheduledEvents = calendarEventRepository.countRescheduledEventsByCompany(effectiveCompanyId);

        // 2. Interviews
        long totalInterviews;
        long upcomingInterviews;
        long completedInterviews;
        long cancelledInterviews;
        long rescheduledInterviews;

        if (effectiveCompanyId != null && companyName != null && !companyName.isBlank()) {
            totalInterviews = interviewRepository.countByApplicationCompanyNameIgnoreCase(companyName);
            List<Interview> compInterviews = interviewRepository.findByApplicationCompanyNameIgnoreCase(companyName, Pageable.unpaged()).getContent();
            upcomingInterviews = compInterviews.stream().filter(i -> i.getScheduledAt() != null && i.getScheduledAt().isAfter(now) && i.getStatus() == InterviewStatus.SCHEDULED).count();
            completedInterviews = compInterviews.stream().filter(i -> i.getStatus() == InterviewStatus.COMPLETED).count();
            cancelledInterviews = compInterviews.stream().filter(i -> i.getStatus() == InterviewStatus.CANCELLED).count();
            rescheduledInterviews = compInterviews.stream().filter(i -> i.getStatus() == InterviewStatus.RESCHEDULED).count();
        } else {
            totalInterviews = interviewRepository.count();
            upcomingInterviews = interviewRepository.countByStatus(InterviewStatus.SCHEDULED);
            completedInterviews = interviewRepository.countByStatus(InterviewStatus.COMPLETED);
            cancelledInterviews = interviewRepository.countByStatus(InterviewStatus.CANCELLED);
            rescheduledInterviews = interviewRepository.countByStatus(InterviewStatus.RESCHEDULED);
        }

        // 3. Invitations & Participants
        long totalInvitations = calendarParticipantRepository.countParticipantsByCompany(effectiveCompanyId);
        long acceptedInvitations = calendarParticipantRepository.countParticipantsByCompanyAndStatus(effectiveCompanyId, CalendarParticipantStatus.ACCEPTED);
        long declinedInvitations = calendarParticipantRepository.countParticipantsByCompanyAndStatus(effectiveCompanyId, CalendarParticipantStatus.DECLINED);
        long tentativeInvitations = calendarParticipantRepository.countParticipantsByCompanyAndStatus(effectiveCompanyId, CalendarParticipantStatus.TENTATIVE);
        long pendingInvitations = calendarParticipantRepository.countParticipantsByCompanyAndStatus(effectiveCompanyId, CalendarParticipantStatus.NEEDS_ACTION);
        double acceptanceRate = totalInvitations > 0 ? (acceptedInvitations * 100.0 / totalInvitations) : 0.0;

        // 4. Meeting Modes
        long videoMeetings = calendarEventRepository.countEventsByMeetingMode(effectiveCompanyId, MeetingMode.VIDEO);
        long phoneMeetings = calendarEventRepository.countEventsByMeetingMode(effectiveCompanyId, MeetingMode.PHONE);
        long inPersonMeetings = calendarEventRepository.countEventsByMeetingMode(effectiveCompanyId, MeetingMode.IN_PERSON);

        // 5. Reminders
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
        double reminderDeliveryRate = evaluatedReminders > 0 ? (sentReminders * 100.0 / evaluatedReminders) : 100.0;

        // 6. Integrations
        long totalConnections = calendarConnectionRepository.count();
        long activeConnections = calendarConnectionRepository.countByStatus(CalendarConnectionStatus.CONNECTED);
        long failedSyncCount = calendarConnectionRepository.countByLastSyncErrorIsNotNull();

        // 7. Security / Audit
        long totalAuditEvents;
        long deniedAuditEvents;
        long securityViolations;
        if (effectiveCompanyId != null) {
            totalAuditEvents = calendarAuditLogRepository.countByCompanyIdAndTimestampGreaterThanEqual(effectiveCompanyId, start);
            deniedAuditEvents = calendarAuditLogRepository.countByCompanyIdAndOutcomeAndTimestampGreaterThanEqual(effectiveCompanyId, "DENIED", start);
            securityViolations = calendarAuditLogRepository.countByCompanyIdAndOutcomeAndTimestampGreaterThanEqual(effectiveCompanyId, "VIOLATION", start);
        } else {
            totalAuditEvents = calendarAuditLogRepository.countByTimestampGreaterThanEqual(start);
            deniedAuditEvents = calendarAuditLogRepository.countByOutcomeAndTimestampGreaterThanEqual("DENIED", start);
            securityViolations = calendarAuditLogRepository.countByOutcomeAndTimestampGreaterThanEqual("VIOLATION", start);
        }

        // 8. Trends (Daily breakdown up to 30 days)
        List<CalendarTrendPointDto> trends = generateDailyTrends(effectiveCompanyId, start, end);

        return CalendarAnalyticsSummaryDto.builder()
                .companyId(effectiveCompanyId)
                .companyName(companyName)
                .timeRange(timeRange != null ? timeRange.toUpperCase() : "LAST_30_DAYS")
                .rangeStart(start)
                .rangeEnd(end)
                .totalEvents(totalEvents)
                .upcomingEvents(upcomingEvents)
                .completedEvents(completedEvents)
                .cancelledEvents(cancelledEvents)
                .rescheduledEvents(rescheduledEvents)
                .totalInterviews(totalInterviews)
                .upcomingInterviews(upcomingInterviews)
                .completedInterviews(completedInterviews)
                .cancelledInterviews(cancelledInterviews)
                .rescheduledInterviews(rescheduledInterviews)
                .totalInvitations(totalInvitations)
                .acceptedInvitations(acceptedInvitations)
                .declinedInvitations(declinedInvitations)
                .tentativeInvitations(tentativeInvitations)
                .pendingInvitations(pendingInvitations)
                .invitationAcceptanceRate(Math.round(acceptanceRate * 10.0) / 10.0)
                .videoMeetings(videoMeetings)
                .phoneMeetings(phoneMeetings)
                .inPersonMeetings(inPersonMeetings)
                .totalReminders(totalReminders)
                .sentReminders(sentReminders)
                .failedReminders(failedReminders)
                .pendingReminders(pendingReminders)
                .reminderDeliveryRate(Math.round(reminderDeliveryRate * 10.0) / 10.0)
                .totalConnections(totalConnections)
                .activeConnections(activeConnections)
                .failedSyncCount(failedSyncCount)
                .totalAuditEvents(totalAuditEvents)
                .deniedAuditEvents(deniedAuditEvents)
                .securityViolations(securityViolations)
                .trends(trends)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CalendarAuditLogDto> searchAuditLogs(
            CalendarAuditFilterRequest filter,
            String currentUserEmail
    ) {
        User user = getUser(currentUserEmail);
        Long effectiveCompanyId = validateAndResolveCompany(user, filter.getCompanyId());

        Specification<CalendarAuditLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (effectiveCompanyId != null) {
                predicates.add(cb.equal(root.get("companyId"), effectiveCompanyId));
            }
            if (filter.getStartDate() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("timestamp"), filter.getStartDate()));
            }
            if (filter.getEndDate() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("timestamp"), filter.getEndDate()));
            }
            if (filter.getAction() != null && !filter.getAction().isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("action")), filter.getAction().trim().toUpperCase()));
            }
            if (filter.getActorEmail() != null && !filter.getActorEmail().isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("actorEmail")), "%" + filter.getActorEmail().trim().toLowerCase() + "%"));
            }
            if (filter.getOutcome() != null && !filter.getOutcome().isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("outcome")), filter.getOutcome().trim().toUpperCase()));
            }
            if (filter.getSeverity() != null && !filter.getSeverity().isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("severity")), filter.getSeverity().trim().toUpperCase()));
            }
            if (filter.getResourceType() != null && !filter.getResourceType().isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("resourceType")), filter.getResourceType().trim().toUpperCase()));
            }
            if (filter.getSearch() != null && !filter.getSearch().isBlank()) {
                String searchPattern = "%" + filter.getSearch().trim().toLowerCase() + "%";
                Predicate msgMatch = cb.like(cb.lower(root.get("message")), searchPattern);
                Predicate summaryMatch = cb.like(cb.lower(root.get("changeSummary")), searchPattern);
                Predicate resMatch = cb.like(cb.lower(root.get("resourceId")), searchPattern);
                Predicate actorMatch = cb.like(cb.lower(root.get("actorEmail")), searchPattern);
                predicates.add(cb.or(msgMatch, summaryMatch, resMatch, actorMatch));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Sort sort = Sort.by(
                "ASC".equalsIgnoreCase(filter.getSortDirection()) ? Sort.Direction.ASC : Sort.Direction.DESC,
                filter.getSortBy() != null ? filter.getSortBy() : "timestamp"
        );
        Pageable pageable = PageRequest.of(Math.max(0, filter.getPage()), Math.max(1, Math.min(100, filter.getSize())), sort);

        Page<CalendarAuditLog> page = calendarAuditLogRepository.findAll(spec, pageable);
        return PageResponse.of(page, this::mapToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public CalendarAuditLogDto getAuditLogDetail(Long id, String currentUserEmail) {
        User user = getUser(currentUserEmail);
        CalendarAuditLog logEntity = calendarAuditLogRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Audit log record not found with ID: " + id));

        // Enforce tenant boundary
        if (user.getRole() != Role.SUPER_ADMIN && user.getRole() != Role.ADMIN) {
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
            Set<Long> allowedCompanyIds = memberships.stream().map(cm -> cm.getCompany().getId()).collect(Collectors.toSet());
            if (logEntity.getCompanyId() != null && !allowedCompanyIds.contains(logEntity.getCompanyId())) {
                throw new AccessDeniedException("Access denied: You do not have permission to view audit logs for this company");
            }
        }

        return mapToDto(logEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public CalendarIntegrationHealthDto getIntegrationHealth(Long companyId, String currentUserEmail) {
        User user = getUser(currentUserEmail);
        validateAndResolveCompany(user, companyId);

        List<CalendarIntegrationHealthDto.ProviderHealthDetailDto> providers = new ArrayList<>();

        // 1. Meeting Providers (Meet, Teams, Zoom)
        try {
            List<MeetingProviderStatusDto> meetingProviders = calendarMeetingService.getMeetingProviders(user.getEmail());
            for (MeetingProviderStatusDto mp : meetingProviders) {
                String statusStr = mp.isConnected() ? "HEALTHY" : (mp.isConfigured() ? "DEGRADED" : "NOT_CONFIGURED");
                providers.add(CalendarIntegrationHealthDto.ProviderHealthDetailDto.builder()
                        .provider(mp.getProvider().name())
                        .displayName(mp.getDisplayName())
                        .status(statusStr)
                        .configured(mp.isConfigured())
                        .activeConnections(mp.isConnected() ? 1 : 0)
                        .failedSyncCount(0)
                        .lastSyncTime(LocalDateTime.now())
                        .lastErrorCategory(mp.isConnected() ? null : (mp.isConfigured() ? "DISCONNECTED" : "UNCONFIGURED"))
                        .build());
            }
        } catch (Exception ex) {
            log.warn("Failed retrieving video meeting provider status: {}", ex.getMessage());
        }

        // 2. Calendar Providers (Google Calendar, Outlook/Microsoft)
        for (CalendarProvider cp : List.of(CalendarProvider.GOOGLE, CalendarProvider.MICROSOFT)) {
            long count = calendarConnectionRepository.countByProvider(cp);
            long active = calendarConnectionRepository.countByProviderAndStatus(cp, CalendarConnectionStatus.CONNECTED);
            List<CalendarConnection> conns = calendarConnectionRepository.findByProvider(cp);
            long failedSync = conns.stream().filter(c -> c.getLastSyncError() != null).count();
            LocalDateTime lastSync = conns.stream()
                    .map(CalendarConnection::getLastSyncedAt)
                    .filter(Objects::nonNull)
                    .max(LocalDateTime::compareTo)
                    .orElse(null);

            String statusStr = (count > 0 && failedSync == 0) ? "HEALTHY" : (count > 0 ? "DEGRADED" : "NOT_CONFIGURED");
            providers.add(CalendarIntegrationHealthDto.ProviderHealthDetailDto.builder()
                    .provider(cp.name() + "_CALENDAR")
                    .displayName(cp == CalendarProvider.GOOGLE ? "Google Calendar" : "Microsoft Outlook")
                    .status(statusStr)
                    .configured(count > 0)
                    .activeConnections(active)
                    .failedSyncCount(failedSync)
                    .lastSyncTime(lastSync)
                    .lastErrorCategory(failedSync > 0 ? "SYNC_ERROR" : null)
                    .build());
        }

        // 3. Background Job Health
        long pendingDue = calendarReminderRepository.countByStatusIn(List.of(CalendarReminderStatus.PENDING, CalendarReminderStatus.RETRY_PENDING));
        long failedReminders = calendarReminderRepository.countByStatus(CalendarReminderStatus.FAILED);
        long sentReminders = calendarReminderRepository.countByStatus(CalendarReminderStatus.SENT);
        int consecutiveFailures = calendarReminderScheduler.getConsecutiveFailures();
        LocalDateTime lastRun = calendarReminderScheduler.getLastExecutionTime();

        String jobStatus = consecutiveFailures > 2 ? "DEGRADED" : (pendingDue > 100 ? "DEGRADED" : "HEALTHY");
        CalendarIntegrationHealthDto.BackgroundJobHealthDto bgHealth = CalendarIntegrationHealthDto.BackgroundJobHealthDto.builder()
                .reminderJobStatus(jobStatus)
                .pendingDueReminders(pendingDue)
                .totalFailedReminders(failedReminders)
                .totalSentReminders(sentReminders)
                .lastExecutionTime(lastRun)
                .consecutiveFailures(consecutiveFailures)
                .build();

        // 4. Overall Health
        boolean anyDegraded = providers.stream().anyMatch(p -> "DEGRADED".equals(p.getStatus())) || "DEGRADED".equals(jobStatus);
        boolean anyHealthy = providers.stream().anyMatch(p -> "HEALTHY".equals(p.getStatus())) || "HEALTHY".equals(jobStatus);
        String overallStatus = anyDegraded ? "DEGRADED" : (anyHealthy ? "HEALTHY" : "NOT_CONFIGURED");

        return CalendarIntegrationHealthDto.builder()
                .overallStatus(overallStatus)
                .timestamp(LocalDateTime.now())
                .providers(providers)
                .backgroundJobs(bgHealth)
                .build();
    }

    @Override
    @Transactional
    public byte[] exportAnalyticsCsv(
            String timeRange,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Long companyId,
            String currentUserEmail
    ) {
        CalendarAnalyticsSummaryDto analytics = getCalendarAnalytics(timeRange, startDate, endDate, companyId, currentUserEmail);

        List<String> headers = List.of("Metric Category", "Metric Name", "Value", "Scope", "Time Range");
        List<List<Object>> rows = new ArrayList<>();

        String scopeStr = analytics.getCompanyName() != null ? analytics.getCompanyName() : "Platform-Wide";
        String trStr = analytics.getTimeRange();

        rows.add(List.of("Calendar Events", "Total Events", analytics.getTotalEvents(), scopeStr, trStr));
        rows.add(List.of("Calendar Events", "Upcoming Events", analytics.getUpcomingEvents(), scopeStr, trStr));
        rows.add(List.of("Calendar Events", "Completed Events", analytics.getCompletedEvents(), scopeStr, trStr));
        rows.add(List.of("Calendar Events", "Cancelled Events", analytics.getCancelledEvents(), scopeStr, trStr));
        rows.add(List.of("Calendar Events", "Rescheduled Events", analytics.getRescheduledEvents(), scopeStr, trStr));

        rows.add(List.of("Interviews", "Total Interviews", analytics.getTotalInterviews(), scopeStr, trStr));
        rows.add(List.of("Interviews", "Upcoming Interviews", analytics.getUpcomingInterviews(), scopeStr, trStr));
        rows.add(List.of("Interviews", "Completed Interviews", analytics.getCompletedInterviews(), scopeStr, trStr));
        rows.add(List.of("Interviews", "Cancelled Interviews", analytics.getCancelledInterviews(), scopeStr, trStr));
        rows.add(List.of("Interviews", "Rescheduled Interviews", analytics.getRescheduledInterviews(), scopeStr, trStr));

        rows.add(List.of("Participants & Invitations", "Total Invitations", analytics.getTotalInvitations(), scopeStr, trStr));
        rows.add(List.of("Participants & Invitations", "Accepted", analytics.getAcceptedInvitations(), scopeStr, trStr));
        rows.add(List.of("Participants & Invitations", "Declined", analytics.getDeclinedInvitations(), scopeStr, trStr));
        rows.add(List.of("Participants & Invitations", "Pending", analytics.getPendingInvitations(), scopeStr, trStr));
        rows.add(List.of("Participants & Invitations", "Acceptance Rate (%)", analytics.getInvitationAcceptanceRate(), scopeStr, trStr));

        rows.add(List.of("Delivery & Notifications", "Total Reminders", analytics.getTotalReminders(), scopeStr, trStr));
        rows.add(List.of("Delivery & Notifications", "Sent Reminders", analytics.getSentReminders(), scopeStr, trStr));
        rows.add(List.of("Delivery & Notifications", "Failed Reminders", analytics.getFailedReminders(), scopeStr, trStr));
        rows.add(List.of("Delivery & Notifications", "Delivery Rate (%)", analytics.getReminderDeliveryRate(), scopeStr, trStr));

        rows.add(List.of("Security & Audit", "Total Audit Events", analytics.getTotalAuditEvents(), scopeStr, trStr));
        rows.add(List.of("Security & Audit", "Denied Audit Events", analytics.getDeniedAuditEvents(), scopeStr, trStr));
        rows.add(List.of("Security & Audit", "Security Violations", analytics.getSecurityViolations(), scopeStr, trStr));

        auditService.recordAuditEvent(
                currentUserEmail,
                getUser(currentUserEmail).getRole().name(),
                "EXPORT_CALENDAR_ANALYTICS",
                "CALENDAR_ANALYTICS",
                String.valueOf(analytics.getCompanyId()),
                analytics.getCompanyId(),
                analytics.getCompanyName(),
                "ALLOWED",
                "MEDIUM",
                "Exported calendar analytics CSV report",
                "Range: " + trStr,
                null
        );

        return CsvExportUtil.buildCsv(headers, rows);
    }

    @Override
    @Transactional
    public byte[] exportAuditLogsCsv(CalendarAuditFilterRequest filter, String currentUserEmail) {
        filter.setPage(0);
        filter.setSize(5000); // safety cap
        PageResponse<CalendarAuditLogDto> page = searchAuditLogs(filter, currentUserEmail);

        List<String> headers = List.of(
                "ID", "Timestamp", "Actor Email", "Actor Role", "Action",
                "Resource Type", "Resource ID", "Company ID", "Company Name",
                "Outcome", "Severity", "Message", "Change Summary", "Error Code"
        );

        List<List<Object>> rows = new ArrayList<>();
        for (CalendarAuditLogDto item : page.getContent()) {
            rows.add(List.of(
                    item.getId() != null ? item.getId() : "",
                    CsvExportUtil.formatDateTime(item.getTimestamp()),
                    item.getActorEmail() != null ? item.getActorEmail() : "",
                    item.getActorRole() != null ? item.getActorRole() : "",
                    item.getAction() != null ? item.getAction() : "",
                    item.getResourceType() != null ? item.getResourceType() : "",
                    item.getResourceId() != null ? item.getResourceId() : "",
                    item.getCompanyId() != null ? item.getCompanyId() : "",
                    item.getCompanyName() != null ? item.getCompanyName() : "",
                    item.getOutcome() != null ? item.getOutcome() : "",
                    item.getSeverity() != null ? item.getSeverity() : "",
                    item.getMessage() != null ? item.getMessage() : "",
                    item.getChangeSummary() != null ? item.getChangeSummary() : "",
                    item.getErrorCode() != null ? item.getErrorCode() : ""
            ));
        }

        auditService.recordAuditEvent(
                currentUserEmail,
                getUser(currentUserEmail).getRole().name(),
                "EXPORT_CALENDAR_AUDIT_LOGS",
                "CALENDAR_AUDIT_LOG",
                "COUNT_" + rows.size(),
                filter.getCompanyId(),
                null,
                "ALLOWED",
                "MEDIUM",
                "Exported " + rows.size() + " calendar audit log records to CSV",
                "Action filter: " + filter.getAction(),
                null
        );

        return CsvExportUtil.buildCsv(headers, rows);
    }

    // --- Helper Methods ---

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
            throw new AccessDeniedException("Access denied: You do not have administrative access to company ID " + requestedCompanyId);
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
        } else if ("LAST_7_DAYS".equalsIgnoreCase(timeRange)) {
            return new LocalDateTime[]{now.minusDays(7), now};
        } else if ("LAST_90_DAYS".equalsIgnoreCase(timeRange)) {
            return new LocalDateTime[]{now.minusDays(90), now};
        } else if ("CUSTOM".equalsIgnoreCase(timeRange) && startDate != null && endDate != null) {
            return new LocalDateTime[]{startDate, endDate};
        } else {
            return new LocalDateTime[]{now.minusDays(30), now};
        }
    }

    private List<CalendarTrendPointDto> generateDailyTrends(Long companyId, LocalDateTime start, LocalDateTime end) {
        List<CalendarTrendPointDto> points = new ArrayList<>();
        LocalDate cur = start.toLocalDate();
        LocalDate maxDate = end.toLocalDate();

        // Cap at max 30 points for performance
        long daysDiff = java.time.temporal.ChronoUnit.DAYS.between(cur, maxDate);
        int step = (int) Math.max(1, daysDiff / 30);

        List<CalendarEvent> rangeEvents = calendarEventRepository.findEventsByCompanyAndRange(companyId, start, end);

        while (!cur.isAfter(maxDate)) {
            LocalDate day = cur;
            LocalDateTime dayStart = day.atStartOfDay();
            LocalDateTime dayEnd = day.atTime(23, 59, 59);

            long created = rangeEvents.stream()
                    .filter(e -> e.getStartTime() != null && !e.getStartTime().isBefore(dayStart) && !e.getStartTime().isAfter(dayEnd))
                    .count();

            long cancelled = rangeEvents.stream()
                    .filter(e -> e.getStatus() == CalendarEventStatus.CANCELLED && e.getStartTime() != null && !e.getStartTime().isBefore(dayStart) && !e.getStartTime().isAfter(dayEnd))
                    .count();

            long reschedules = rangeEvents.stream()
                    .filter(e -> e.getRescheduledCount() != null && e.getRescheduledCount() > 0 && e.getStartTime() != null && !e.getStartTime().isBefore(dayStart) && !e.getStartTime().isAfter(dayEnd))
                    .count();

            points.add(CalendarTrendPointDto.builder()
                    .date(day.format(DATE_FORMAT))
                    .eventsCreated(created)
                    .interviewsScheduled(created)
                    .cancellations(cancelled)
                    .reschedules(reschedules)
                    .invitationsAccepted(0)
                    .build());

            cur = cur.plusDays(step);
        }

        return points;
    }

    private CalendarAuditLogDto mapToDto(CalendarAuditLog entity) {
        return CalendarAuditLogDto.builder()
                .id(entity.getId())
                .actorEmail(entity.getActorEmail())
                .actorRole(entity.getActorRole())
                .action(entity.getAction())
                .resourceType(entity.getResourceType())
                .resourceId(entity.getResourceId())
                .companyId(entity.getCompanyId())
                .companyName(entity.getCompanyName())
                .outcome(entity.getOutcome())
                .severity(entity.getSeverity())
                .message(entity.getMessage())
                .changeSummary(entity.getChangeSummary())
                .errorCode(entity.getErrorCode())
                .ipAddress(entity.getIpAddress())
                .correlationId(entity.getCorrelationId())
                .timestamp(entity.getTimestamp())
                .build();
    }
}
