package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.ExternalCalendarEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExternalCalendarEventRepository extends JpaRepository<ExternalCalendarEvent, Long> {

    List<ExternalCalendarEvent> findByUserId(Long userId);

    Optional<ExternalCalendarEvent> findByInterviewIdAndUserId(Long interviewId, Long userId);

    Optional<ExternalCalendarEvent> findByEventIdAndUserId(Long eventId, Long userId);

    Optional<ExternalCalendarEvent> findByCalendarConnectionIdAndExternalEventId(Long connectionId, String externalEventId);

    Optional<ExternalCalendarEvent> findByCalendarConnectionIdAndExternalCalendarIdAndExternalEventId(
            Long connectionId, String externalCalendarId, String externalEventId);

    List<ExternalCalendarEvent> findByInterviewId(Long interviewId);

    List<ExternalCalendarEvent> findByEventId(Long eventId);

    List<ExternalCalendarEvent> findByCalendarConnectionId(Long connectionId);

    List<ExternalCalendarEvent> findByCalendarConnectionIdAndSyncStatus(Long connectionId, com.hyrrapp.modules.calendar.entity.CalendarSyncStatus syncStatus);

    List<ExternalCalendarEvent> findByExternalSeriesId(String externalSeriesId);

    List<ExternalCalendarEvent> findBySyncStatusAndNextRetryAtLessThanEqual(
            com.hyrrapp.modules.calendar.entity.CalendarSyncStatus syncStatus,
            java.time.LocalDateTime now,
            org.springframework.data.domain.Pageable pageable
    );

    long countByCalendarConnectionIdAndSyncStatus(Long connectionId, com.hyrrapp.modules.calendar.entity.CalendarSyncStatus syncStatus);

    Optional<ExternalCalendarEvent> findByExternalEventId(String externalEventId);

    Optional<ExternalCalendarEvent> findFirstByExternalEventIdAndProvider(String externalEventId, com.hyrrapp.modules.calendar.entity.CalendarProvider provider);

    boolean existsByCalendarConnectionIdAndExternalEventId(Long connectionId, String externalEventId);

    void deleteByInterviewId(Long interviewId);

    void deleteByEventId(Long eventId);
}
