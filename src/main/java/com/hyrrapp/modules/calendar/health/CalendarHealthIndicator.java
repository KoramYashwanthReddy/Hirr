package com.hyrrapp.modules.calendar.health;

import com.hyrrapp.modules.calendar.config.CalendarProperties;
import com.hyrrapp.modules.calendar.entity.CalendarConnectionStatus;
import com.hyrrapp.modules.calendar.entity.CalendarReminderStatus;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarReminderRepository;
import com.hyrrapp.modules.calendar.scheduler.CalendarReminderScheduler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Health indicator for the Calendar and Scheduling subsystem (Module 17).
 * Reports operational metrics, reminder queue state, external provider configuration,
 * and background scheduler health.
 */
@Slf4j
@Component("calendar")
@RequiredArgsConstructor
public class CalendarHealthIndicator implements HealthIndicator {

    private final CalendarReminderRepository reminderRepository;
    private final CalendarConnectionRepository connectionRepository;
    private final CalendarEventRepository eventRepository;
    private final CalendarProperties calendarProperties;
    private final CalendarReminderScheduler reminderScheduler;

    @Override
    public Health health() {
        try {
            long totalEvents = eventRepository.count();
            long pendingReminders = reminderRepository.countByStatusIn(
                    List.of(CalendarReminderStatus.PENDING, CalendarReminderStatus.RETRY_PENDING)
            );
            long failedReminders = reminderRepository.countByStatus(CalendarReminderStatus.FAILED);
            long connectedAccounts = connectionRepository.countByStatus(CalendarConnectionStatus.CONNECTED);

            boolean googleConfigured = calendarProperties.getGoogle().isEnabled()
                    && calendarProperties.getGoogle().getClientId() != null
                    && !calendarProperties.getGoogle().getClientId().isBlank();
            boolean microsoftConfigured = calendarProperties.getMicrosoft().isEnabled()
                    && calendarProperties.getMicrosoft().getClientId() != null
                    && !calendarProperties.getMicrosoft().getClientId().isBlank();

            int schedulerFailures = reminderScheduler.getConsecutiveFailures();
            boolean schedulerDegraded = schedulerFailures >= 5;

            Health.Builder builder = schedulerDegraded ? Health.status("DEGRADED") : Health.up();

            return builder
                    .withDetail("subsystem", "CALENDAR_AND_SCHEDULING")
                    .withDetail("status", schedulerDegraded ? "DEGRADED" : "OPERATIONAL")
                    .withDetail("calendarEnabled", calendarProperties.isEnabled())
                    .withDetail("totalEvents", totalEvents)
                    .withDetail("pendingReminders", pendingReminders)
                    .withDetail("failedReminders", failedReminders)
                    .withDetail("connectedExternalAccounts", connectedAccounts)
                    .withDetail("googleIntegration", googleConfigured ? "CONFIGURED" : (calendarProperties.getGoogle().isEnabled() ? "INCOMPLETE" : "DISABLED"))
                    .withDetail("microsoftIntegration", microsoftConfigured ? "CONFIGURED" : (calendarProperties.getMicrosoft().isEnabled() ? "INCOMPLETE" : "DISABLED"))
                    .withDetail("lastSchedulerRun", reminderScheduler.getLastExecutionTime() != null ? reminderScheduler.getLastExecutionTime().toString() : "NEVER")
                    .withDetail("schedulerConsecutiveFailures", schedulerFailures)
                    .withDetail("targetRtoMinutes", 15)
                    .withDetail("targetRpoMinutes", 5)
                    .withDetail("disasterRecoveryTier", "TIER_1_CRITICAL")
                    .build();

        } catch (Exception ex) {
            log.error("Calendar health indicator failed: {}", ex.getMessage());
            return Health.down(ex)
                    .withDetail("subsystem", "CALENDAR_AND_SCHEDULING")
                    .withDetail("error", "Database check failed for calendar repositories")
                    .build();
        }
    }
}
