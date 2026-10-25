package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateWorkingHoursRequest {

    private String timezone;

    @Builder.Default
    private Integer defaultBufferBeforeMinutes = 0;

    @Builder.Default
    private Integer defaultBufferAfterMinutes = 0;

    @Valid
    @Builder.Default
    private List<PeriodRequest> periods = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PeriodRequest {

        @NotNull(message = "Day of week is required")
        private DayOfWeek dayOfWeek;

        @NotNull(message = "Start time is required")
        @JsonFormat(pattern = "HH:mm")
        private LocalTime startTime;

        @NotNull(message = "End time is required")
        @JsonFormat(pattern = "HH:mm")
        private LocalTime endTime;

        @Builder.Default
        private Boolean isActive = true;

        @Builder.Default
        private Boolean isOvernight = false;

        private Integer bufferBeforeMinutes;
        private Integer bufferAfterMinutes;
    }
}
