package com.hyrrapp.modules.calendar.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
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
public class ReserveInterviewSlotRequest {

    private Long interviewId;

    @NotEmpty(message = "At least one interviewer user ID is required")
    private List<Long> interviewerUserIds;

    @NotNull(message = "Start time is required")
    private LocalDateTime startTime;

    @NotNull(message = "End time is required")
    private LocalDateTime endTime;

    @Builder.Default
    private String timezone = "UTC";

    private String title;

    @Builder.Default
    private Integer bufferBeforeMinutes = 0;

    @Builder.Default
    private Integer bufferAfterMinutes = 0;
}
