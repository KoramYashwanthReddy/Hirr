package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CalendarEventRescheduleHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CalendarEventRescheduleHistoryRepository extends JpaRepository<CalendarEventRescheduleHistory, Long> {

    List<CalendarEventRescheduleHistory> findByEventIdOrderByCreatedAtDesc(Long eventId);

    List<CalendarEventRescheduleHistory> findByInterviewIdOrderByCreatedAtDesc(Long interviewId);
}
