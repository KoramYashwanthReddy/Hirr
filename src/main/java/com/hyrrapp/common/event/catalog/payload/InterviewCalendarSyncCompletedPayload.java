package com.hyrrapp.common.event.catalog.payload;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewCalendarSyncCompletedPayload {

    private Long interviewId;
    private String externalCalendarEventId;
    private String provider;
    private String syncStatus;
    private LocalDateTime syncedAt;
}
