package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CalendarSyncHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CalendarSyncHistoryRepository extends JpaRepository<CalendarSyncHistory, Long> {

    List<CalendarSyncHistory> findByCalendarConnectionIdOrderByStartedAtDesc(Long connectionId);

    List<CalendarSyncHistory> findByUserIdOrderByStartedAtDesc(Long userId);

    List<CalendarSyncHistory> findTop20ByUserIdOrderByStartedAtDesc(Long userId);

    List<CalendarSyncHistory> findTop20ByCalendarConnectionIdOrderByStartedAtDesc(Long connectionId);

    long countByStatus(String status);

    List<CalendarSyncHistory> findByStartedAtBetween(java.time.LocalDateTime from, java.time.LocalDateTime to);
}
