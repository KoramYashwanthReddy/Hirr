package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.EventAttendance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EventAttendanceRepository extends JpaRepository<EventAttendance, Long> {

    List<EventAttendance> findByEventIdOrderByEmailAsc(Long eventId);

    Optional<EventAttendance> findByEventIdAndParticipantId(Long eventId, Long participantId);

    Optional<EventAttendance> findByEventIdAndEmailIgnoreCase(Long eventId, String email);

    Optional<EventAttendance> findByEventIdAndUserId(Long eventId, Long userId);

    List<EventAttendance> findByParticipantId(Long participantId);

    List<EventAttendance> findByEmailIgnoreCase(String email);
}

