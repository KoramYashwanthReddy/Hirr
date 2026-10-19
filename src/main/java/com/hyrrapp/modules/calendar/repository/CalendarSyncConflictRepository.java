package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CalendarSyncConflict;
import com.hyrrapp.modules.calendar.entity.ConflictResolutionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CalendarSyncConflictRepository extends JpaRepository<CalendarSyncConflict, Long> {

    Page<CalendarSyncConflict> findByUserIdAndResolutionStatus(Long userId, ConflictResolutionStatus resolutionStatus, Pageable pageable);

    Page<CalendarSyncConflict> findByUserId(Long userId, Pageable pageable);

    Optional<CalendarSyncConflict> findByIdAndUserId(Long id, Long userId);

    List<CalendarSyncConflict> findByCalendarConnectionId(Long connectionId);

    List<CalendarSyncConflict> findByEventIdAndResolutionStatus(Long eventId, ConflictResolutionStatus resolutionStatus);

    List<CalendarSyncConflict> findByInterviewIdAndResolutionStatus(Long interviewId, ConflictResolutionStatus resolutionStatus);

    long countByUserIdAndResolutionStatus(Long userId, ConflictResolutionStatus resolutionStatus);

    List<CalendarSyncConflict> findTop10ByUserIdAndResolutionStatusOrderByCreatedAtDesc(Long userId, ConflictResolutionStatus resolutionStatus);

    long countByResolutionStatus(ConflictResolutionStatus resolutionStatus);
}
