package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.modules.calendar.dto.CalendarEventPayload;
import com.hyrrapp.modules.calendar.dto.CalendarSyncConflictDto;
import com.hyrrapp.modules.calendar.dto.ConflictSummaryDto;
import com.hyrrapp.modules.calendar.dto.ResolveConflictRequest;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.entity.CalendarSyncConflict;
import com.hyrrapp.modules.calendar.entity.ConflictResolutionStatus;
import com.hyrrapp.modules.calendar.entity.ExternalCalendarEvent;
import com.hyrrapp.modules.interview.entity.Interview;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface CalendarConflictReconciliationService {

    Optional<CalendarSyncConflict> detectEventConflict(
            ExternalCalendarEvent mapping,
            CalendarEvent internalEvent,
            CalendarEventPayload externalPayload
    );

    Optional<CalendarSyncConflict> detectInterviewConflict(
            ExternalCalendarEvent mapping,
            Interview internalInterview,
            CalendarEventPayload externalPayload
    );

    Optional<CalendarSyncConflict> recordExternalDeletionConflict(ExternalCalendarEvent mapping);

    CalendarSyncConflictDto resolveConflict(Long conflictId, ResolveConflictRequest request, String userEmail);

    Page<CalendarSyncConflictDto> listConflicts(String userEmail, ConflictResolutionStatus status, Pageable pageable);

    CalendarSyncConflictDto getConflict(Long conflictId, String userEmail);

    ConflictSummaryDto getConflictSummary(String userEmail);
}
