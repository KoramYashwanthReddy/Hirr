package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CalendarBackupVerificationResultDto {

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime verifiedAt;

    private String status; // SUCCESS, WARNING, FAILED

    private long totalEventsCount;

    private long totalCalendarsCount;

    private long totalParticipantsCount;

    private long totalRemindersCount;

    private long orphanedEventsCount;

    private long orphanedParticipantsCount;

    private int estimatedRtoMinutes;

    private int estimatedRpoMinutes;

    private boolean schemaIntegrityCheck;

    private boolean referentialIntegrityCheck;

    private String details;
}
