package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.entity.ConflictResolutionStatus;
import com.hyrrapp.modules.calendar.entity.ConflictResolutionStrategy;
import com.hyrrapp.modules.calendar.entity.ConflictType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalendarSyncConflictDto {
    private Long id;
    private Long connectionId;
    private Long userId;
    private Long eventId;
    private Long interviewId;
    private CalendarProvider provider;
    private String externalCalendarId;
    private String externalEventId;
    private ConflictType conflictType;
    private String conflictReason;
    private String internalData;
    private String externalData;
    private ConflictResolutionStrategy resolutionStrategy;
    private ConflictResolutionStatus resolutionStatus;
    private Long resolvedByUserId;
    private LocalDateTime resolvedAt;
    private String resolutionNotes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
