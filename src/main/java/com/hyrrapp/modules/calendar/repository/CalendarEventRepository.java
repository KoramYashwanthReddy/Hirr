package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.entity.CalendarEventStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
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

    default Page<CalendarEvent> findEventsFiltered(
            Long calendarId,
            LocalDateTime start,
            LocalDateTime end,
            CalendarEventType type,
            CalendarEventStatus status,
            Pageable pageable
    ) {
        return findAll((Specification<CalendarEvent>) (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("calendar").get("id"), calendarId));
            if (start != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("endTime"), start));
            }
            if (end != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("startTime"), end));
            }
            if (type != null) {
                predicates.add(cb.equal(root.get("eventType"), type));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        }, pageable);
    }

    default Page<CalendarEvent> findEventsFilteredForCalendars(
            Collection<Long> calendarIds,
            LocalDateTime start,
            LocalDateTime end,
            CalendarEventType type,
            CalendarEventStatus status,
            Pageable pageable
    ) {
        if (calendarIds == null || calendarIds.isEmpty()) {
            return Page.empty(pageable);
        }
        return findAll((Specification<CalendarEvent>) (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(root.get("calendar").get("id").in(calendarIds));
            if (start != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("endTime"), start));
            }
            if (end != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("startTime"), end));
            }
            if (type != null) {
                predicates.add(cb.equal(root.get("eventType"), type));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        }, pageable);
    }

    Optional<CalendarEvent> findByInterviewId(Long interviewId);

    Optional<CalendarEvent> findByIdempotencyKey(String idempotencyKey);

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE e.calendar.id = :calendarId " +
           "AND e.status != 'CANCELLED' " +
           "AND e.startTime < :endTime AND e.endTime > :startTime")
    long countOverlappingEventsAll(
            @Param("calendarId") Long calendarId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE e.calendar.id = :calendarId " +
           "AND e.status != 'CANCELLED' " +
           "AND e.startTime < :endTime AND e.endTime > :startTime " +
           "AND e.id != :excludeEventId")
    long countOverlappingEventsExcluding(
            @Param("calendarId") Long calendarId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("excludeEventId") Long excludeEventId
    );

    default long countOverlappingEvents(
            Long calendarId,
            LocalDateTime startTime,
            LocalDateTime endTime,
            Long excludeEventId
    ) {
        if (excludeEventId != null) {
            return countOverlappingEventsExcluding(calendarId, startTime, endTime, excludeEventId);
        }
        return countOverlappingEventsAll(calendarId, startTime, endTime);
    }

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

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE e.calendar.company.id = :companyId")
    long countEventsByCompanyId(@Param("companyId") Long companyId);

    default long countEventsByCompany(Long companyId) {
        return companyId != null ? countEventsByCompanyId(companyId) : count();
    }

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE e.calendar.company.id = :companyId AND e.status = :status")
    long countEventsByCompanyIdAndStatus(
            @Param("companyId") Long companyId,
            @Param("status") CalendarEventStatus status
    );

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE e.status = :status")
    long countEventsByStatusOnly(@Param("status") CalendarEventStatus status);

    default long countEventsByCompanyAndStatus(Long companyId, CalendarEventStatus status) {
        return companyId != null ? countEventsByCompanyIdAndStatus(companyId, status) : countEventsByStatusOnly(status);
    }

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE e.calendar.company.id = :companyId AND e.startTime >= :now AND e.status != 'CANCELLED'")
    long countUpcomingEventsByCompanyId(
            @Param("companyId") Long companyId,
            @Param("now") LocalDateTime now
    );

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE e.startTime >= :now AND e.status != 'CANCELLED'")
    long countUpcomingEventsAll(@Param("now") LocalDateTime now);

    default long countUpcomingEventsByCompany(Long companyId, LocalDateTime now) {
        return companyId != null ? countUpcomingEventsByCompanyId(companyId, now) : countUpcomingEventsAll(now);
    }

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE e.calendar.company.id = :companyId AND e.meetingMode = :meetingMode")
    long countEventsByCompanyIdAndMeetingMode(
            @Param("companyId") Long companyId,
            @Param("meetingMode") com.hyrrapp.modules.calendar.entity.MeetingMode meetingMode
    );

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE e.meetingMode = :meetingMode")
    long countEventsByMeetingModeOnly(@Param("meetingMode") com.hyrrapp.modules.calendar.entity.MeetingMode meetingMode);

    default long countEventsByMeetingMode(Long companyId, com.hyrrapp.modules.calendar.entity.MeetingMode meetingMode) {
        return companyId != null ? countEventsByCompanyIdAndMeetingMode(companyId, meetingMode) : countEventsByMeetingModeOnly(meetingMode);
    }

    @Query("SELECT e FROM CalendarEvent e WHERE e.calendar.company.id = :companyId AND e.startTime >= :start AND e.startTime <= :end ORDER BY e.startTime ASC")
    List<CalendarEvent> findEventsByCompanyIdAndRange(
            @Param("companyId") Long companyId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    @Query("SELECT e FROM CalendarEvent e WHERE e.startTime >= :start AND e.startTime <= :end ORDER BY e.startTime ASC")
    List<CalendarEvent> findEventsByRangeAll(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    default List<CalendarEvent> findEventsByCompanyAndRange(Long companyId, LocalDateTime start, LocalDateTime end) {
        return companyId != null ? findEventsByCompanyIdAndRange(companyId, start, end) : findEventsByRangeAll(start, end);
    }

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE e.calendar.company.id = :companyId AND e.rescheduledCount > 0")
    long countRescheduledEventsByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT COUNT(e) FROM CalendarEvent e WHERE e.rescheduledCount > 0")
    long countRescheduledEventsAll();

    default long countRescheduledEventsByCompany(Long companyId) {
        return companyId != null ? countRescheduledEventsByCompanyId(companyId) : countRescheduledEventsAll();
    }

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

