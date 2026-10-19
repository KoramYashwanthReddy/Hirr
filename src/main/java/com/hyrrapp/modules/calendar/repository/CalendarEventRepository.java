package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.entity.CalendarEventStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CalendarEventRepository extends JpaRepository<CalendarEvent, Long>, JpaSpecificationExecutor<CalendarEvent> {

    List<CalendarEvent> findByCalendarId(Long calendarId);

    @Query("SELECT e FROM CalendarEvent e WHERE e.calendar.id = :calendarId " +
           "AND e.startTime <= :end AND e.endTime >= :start " +
           "ORDER BY e.startTime ASC")
    List<CalendarEvent> findEventsInRange(
            @Param("calendarId") Long calendarId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    @Query("SELECT e FROM CalendarEvent e WHERE e.calendar.id IN :calendarIds " +
           "AND e.startTime <= :end AND e.endTime >= :start " +
           "ORDER BY e.startTime ASC")
    List<CalendarEvent> findEventsInRangeForCalendars(
            @Param("calendarIds") Collection<Long> calendarIds,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    @Query("SELECT e FROM CalendarEvent e WHERE e.calendar.id = :calendarId " +
           "AND (:start IS NULL OR e.endTime >= :start) " +
           "AND (:end IS NULL OR e.startTime <= :end) " +
           "AND (:type IS NULL OR e.eventType = :type) " +
           "AND (:status IS NULL OR e.status = :status)")
    Page<CalendarEvent> findEventsFiltered(
            @Param("calendarId") Long calendarId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("type") CalendarEventType type,
            @Param("status") CalendarEventStatus status,
            Pageable pageable
    );

    @Query("SELECT e FROM CalendarEvent e WHERE e.calendar.id IN :calendarIds " +
           "AND (:start IS NULL OR e.endTime >= :start) " +
           "AND (:end IS NULL OR e.startTime <= :end) " +
           "AND (:type IS NULL OR e.eventType = :type) " +
           "AND (:status IS NULL OR e.status = :status)")
    Page<CalendarEvent> findEventsFilteredForCalendars(
            @Param("calendarIds") Collection<Long> calendarIds,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("type") CalendarEventType type,
            @Param("status") CalendarEventStatus status,
            Pageable pageable
    );

    Optional<CalendarEvent> findByInterviewId(Long interviewId);

    Optional<CalendarEvent> findByIdempotencyKey(String idempotencyKey);

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE e.calendar.id = :calendarId " +
           "AND e.status != 'CANCELLED' " +
           "AND e.startTime < :endTime AND e.endTime > :startTime " +
           "AND (:excludeEventId IS NULL OR e.id != :excludeEventId)")
    long countOverlappingEvents(
            @Param("calendarId") Long calendarId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("excludeEventId") Long excludeEventId
    );

    List<CalendarEvent> findByCreatedById(Long userId);

    long countByCalendarId(Long calendarId);

    long countByCalendarIdAndStatus(Long calendarId, CalendarEventStatus status);

    List<CalendarEvent> findByParentEventId(Long parentEventId);

    List<CalendarEvent> findByParentEventIdOrderByStartTimeAsc(Long parentEventId);

    List<CalendarEvent> findBySeriesIdOrderByStartTimeAsc(String seriesId);

    List<CalendarEvent> findByParentEventIdAndStartTimeGreaterThanEqualOrderByStartTimeAsc(Long parentEventId, LocalDateTime startTime);

    void deleteByParentEventId(Long parentEventId);

    @Query("SELECT e FROM CalendarEvent e WHERE e.calendar.id IN :calendarIds " +
           "AND e.startTime >= :now AND e.status != 'CANCELLED' " +
           "ORDER BY e.startTime ASC")
    List<CalendarEvent> findUpcomingEvents(
            @Param("calendarIds") Collection<Long> calendarIds,
            @Param("now") LocalDateTime now
    );

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE (:companyId IS NULL OR e.calendar.company.id = :companyId)")
    long countEventsByCompany(@Param("companyId") Long companyId);

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE (:companyId IS NULL OR e.calendar.company.id = :companyId) AND e.status = :status")
    long countEventsByCompanyAndStatus(
            @Param("companyId") Long companyId,
            @Param("status") CalendarEventStatus status
    );

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE (:companyId IS NULL OR e.calendar.company.id = :companyId) AND e.startTime >= :now AND e.status != 'CANCELLED'")
    long countUpcomingEventsByCompany(
            @Param("companyId") Long companyId,
            @Param("now") LocalDateTime now
    );

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE (:companyId IS NULL OR e.calendar.company.id = :companyId) AND e.meetingMode = :meetingMode")
    long countEventsByMeetingMode(
            @Param("companyId") Long companyId,
            @Param("meetingMode") com.hyrrapp.modules.calendar.entity.MeetingMode meetingMode
    );

    @Query("SELECT e FROM CalendarEvent e WHERE (:companyId IS NULL OR e.calendar.company.id = :companyId) AND e.startTime >= :start AND e.startTime <= :end ORDER BY e.startTime ASC")
    List<CalendarEvent> findEventsByCompanyAndRange(
            @Param("companyId") Long companyId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE (:companyId IS NULL OR e.calendar.company.id = :companyId) AND e.rescheduledCount > 0")
    long countRescheduledEventsByCompany(@Param("companyId") Long companyId);

    List<CalendarEvent> findBySeriesId(String seriesId);

    List<CalendarEvent> findBySeriesIdAndStartTimeGreaterThanEqual(String seriesId, LocalDateTime startTime);

    @Query("SELECT e FROM CalendarEvent e JOIN FETCH e.calendar c " +
           "WHERE e.status = 'CONFIRMED' " +
           "AND e.endTime <= :cutoff " +
           "AND e.endTime >= :windowStart")
    List<CalendarEvent> findRecentEndedEventsForFollowup(
           @Param("cutoff") LocalDateTime cutoff,
           @Param("windowStart") LocalDateTime windowStart,
           org.springframework.data.domain.Pageable pageable
    );
}

