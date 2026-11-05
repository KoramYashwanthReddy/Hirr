package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CalendarReminder;
import com.hyrrapp.modules.calendar.entity.CalendarReminderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CalendarReminderRepository extends JpaRepository<CalendarReminder, Long> {

    @Query("SELECT r FROM CalendarReminder r " +
           "LEFT JOIN FETCH r.event " +
           "LEFT JOIN FETCH r.interview " +
           "LEFT JOIN FETCH r.user " +
           "WHERE r.status IN :statuses " +
           "AND r.remindAt <= :now " +
           "AND (r.nextRetryAt IS NULL OR r.nextRetryAt <= :now) " +
           "ORDER BY r.remindAt ASC")
    List<CalendarReminder> findDueReminders(
            @Param("statuses") Collection<CalendarReminderStatus> statuses,
            @Param("now") LocalDateTime now,
            Pageable pageable
    );

    List<CalendarReminder> findByEventIdAndStatusIn(Long eventId, Collection<CalendarReminderStatus> statuses);

    List<CalendarReminder> findByInterviewIdAndStatusIn(Long interviewId, Collection<CalendarReminderStatus> statuses);

    List<CalendarReminder> findByEventIdAndUserIdAndStatusIn(Long eventId, Long userId, Collection<CalendarReminderStatus> statuses);

    Optional<CalendarReminder> findByIdempotencyKey(String idempotencyKey);

    Page<CalendarReminder> findByUserIdOrderByRemindAtDesc(Long userId, Pageable pageable);

    List<CalendarReminder> findByUserIdAndStatus(Long userId, CalendarReminderStatus status);

    void deleteByEventId(Long eventId);

    void deleteByInterviewId(Long interviewId);

    long countByStatus(CalendarReminderStatus status);

    long countByStatusIn(Collection<CalendarReminderStatus> statuses);

    long countByStatusAndRemindAtBetween(CalendarReminderStatus status, LocalDateTime start, LocalDateTime end);

    @Query("SELECT COUNT(r) FROM CalendarReminder r WHERE r.event.calendar.company.id = :companyId")
    long countByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT COUNT(r) FROM CalendarReminder r WHERE r.event.calendar.company.id = :companyId AND r.status = :status")
    long countByCompanyIdAndStatus(@Param("companyId") Long companyId, @Param("status") CalendarReminderStatus status);

    @Query("SELECT r FROM CalendarReminder r WHERE r.status = com.hyrrapp.modules.calendar.entity.CalendarReminderStatus.PROCESSING AND r.lastAttemptAt <= :staleThreshold")
    List<CalendarReminder> findStaleProcessingReminders(@Param("staleThreshold") LocalDateTime staleThreshold);
}
