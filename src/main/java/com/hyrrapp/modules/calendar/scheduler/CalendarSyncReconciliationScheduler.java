package com.hyrrapp.modules.calendar.scheduler;

import com.hyrrapp.modules.calendar.entity.CalendarConnection;
import com.hyrrapp.modules.calendar.entity.CalendarConnectionStatus;
import com.hyrrapp.modules.calendar.entity.CalendarSyncStatus;
import com.hyrrapp.modules.calendar.entity.ExternalCalendarEvent;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.repository.ExternalCalendarEventRepository;
import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class CalendarSyncReconciliationScheduler {

    private final CalendarConnectionRepository calendarConnectionRepository;
    private final ExternalCalendarEventRepository externalCalendarEventRepository;
    private final CalendarIntegrationService calendarIntegrationService;

    /**
     * Periodically processes failed calendar synchronization operations eligible for exponential backoff retry.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.calendar.sync.retry-interval-ms:300000}", initialDelay = 60000)
    public void retryEligibleFailedOperations() {
        LocalDateTime now = LocalDateTime.now();
        List<ExternalCalendarEvent> eligible = externalCalendarEventRepository
                .findBySyncStatusAndNextRetryAtLessThanEqual(CalendarSyncStatus.FAILED, now, PageRequest.of(0, 50));

        if (eligible.isEmpty()) {
            return;
        }

        log.info("Found {} failed calendar synchronization mappings eligible for retry", eligible.size());
        for (ExternalCalendarEvent mapping : eligible) {
            try {
                if (mapping.getCalendarConnection() != null && mapping.getUser() != null) {
                    calendarIntegrationService.triggerSync(
                            mapping.getCalendarConnection().getId(),
                            mapping.getUser().getEmail()
                    );
                }
            } catch (Exception ex) {
                log.warn("Scheduled retry for mapping ID {} encountered an error: {}", mapping.getId(), ex.getMessage());
            }
        }
    }

    /**
     * Periodically triggers scheduled incremental synchronization for connections that have syncEnabled.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.calendar.sync.periodic-interval-ms:600000}", initialDelay = 120000)
    public void processScheduledIncrementalSync() {
        List<CalendarConnection> activeConnections = calendarConnectionRepository
                .findByStatusAndSyncEnabledTrue(CalendarConnectionStatus.CONNECTED);

        LocalDateTime now = LocalDateTime.now();
        for (CalendarConnection conn : activeConnections) {
            int intervalMinutes = (conn.getSyncIntervalMinutes() != null && conn.getSyncIntervalMinutes() > 0)
                    ? conn.getSyncIntervalMinutes() : 30;

            boolean dueForSync = (conn.getLastSyncedAt() == null)
                    || conn.getLastSyncedAt().isBefore(now.minusMinutes(intervalMinutes));

            if (dueForSync && conn.getUser() != null) {
                try {
                    calendarIntegrationService.triggerSync(conn.getId(), conn.getUser().getEmail());
                } catch (Exception ex) {
                    log.debug("Background incremental sync skipped or failed for connection ID {}: {}", conn.getId(), ex.getMessage());
                }
            }
        }
    }
}
