package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.EventAttendanceHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EventAttendanceHistoryRepository extends JpaRepository<EventAttendanceHistory, Long> {

    List<EventAttendanceHistory> findByEventIdOrderByChangedAtDesc(Long eventId);

    List<EventAttendanceHistory> findByAttendanceIdOrderByChangedAtDesc(Long attendanceId);
}
