package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckConflictRequest {

    @NotNull(message = "Start time is required")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime startTime;

    @NotNull(message = "End time is required")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime endTime;

    @Builder.Default
    private String timezone = "UTC";

    @Builder.Default
    private List<Long> participantUserIds = new ArrayList<>();

    @Builder.Default
    private List<String> participantEmails = new ArrayList<>();

    private Long excludeEventId;
    private Long excludeInterviewId;

    private Integer bufferBeforeMinutes;
    private Integer bufferAfterMinutes;

    @Builder.Default
    private boolean suggestAlternatives = true;
}
