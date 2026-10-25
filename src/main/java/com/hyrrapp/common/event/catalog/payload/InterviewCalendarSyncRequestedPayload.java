package com.hyrrapp.common.event.catalog.payload;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewCalendarSyncRequestedPayload {

    private Long interviewId;
    private Long candidateId;
    private List<Long> interviewerIds;
    private LocalDateTime scheduledAt;
    private Integer durationMinutes;
    private String action; // SCHEDULE, RESCHEDULE, CANCEL
    private String requestedBy;
}
