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
public class InterviewAvailabilityChangedPayload {

    private Long userId;
    private String userEmail;
    private String changeType; // WORKING_HOURS_UPDATED, EXCEPTION_ADDED, SLOT_RESERVED, SLOT_RELEASED
    private LocalDateTime effectiveFrom;
    private LocalDateTime timestamp;
}
