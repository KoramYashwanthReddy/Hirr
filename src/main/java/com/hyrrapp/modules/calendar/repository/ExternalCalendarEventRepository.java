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

    Optional<ExternalCalendarEvent> findByCalendarConnectionIdAndExternalEventId(Long connectionId, String externalEventId);

    List<ExternalCalendarEvent> findByInterviewId(Long interviewId);

    void deleteByInterviewId(Long interviewId);
}
