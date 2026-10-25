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
public class InterviewCalendarSyncFailedPayload {

    private Long interviewId;
    private String provider;
    private String errorReason;
    private boolean retryable;
    private LocalDateTime failedAt;
}
