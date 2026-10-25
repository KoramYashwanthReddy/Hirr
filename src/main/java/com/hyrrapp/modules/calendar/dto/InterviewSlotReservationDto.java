package com.hyrrapp.modules.calendar.dto;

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
public class InterviewSlotReservationDto {

    private Long interviewId;
    private List<Long> reservedSlotIds;
    private List<Long> interviewerUserIds;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String timezone;
    private String reservationStatus;
    private String notes;
    private LocalDateTime reservedAt;
}
