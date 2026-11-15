package com.hyrrapp.modules.support.improvement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScheduleCoachingRequest {

    private String planId;

    @NotNull(message = "agentId is required")
    private Long agentId;

    @NotBlank(message = "sessionTitle is required")
    private String sessionTitle;

    @NotBlank(message = "sessionType is required")
    private String sessionType; // QUALITY_REVIEW_COACHING, TROUBLESHOOTING_COACHING, etc.

    @NotNull(message = "scheduledStartTime is required")
    private LocalDateTime scheduledStartTime;

    @NotNull(message = "scheduledEndTime is required")
    private LocalDateTime scheduledEndTime;

    private String timezone; // default UTC

    private String agenda;

    private String privateNotes; // Initial coach notes
}

