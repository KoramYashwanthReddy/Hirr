package com.hyrrapp.modules.support.businesshours.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BusinessTimeCalculationResultDto {

    private String scheduleId;
    private String scheduleName;
    private String timezone;
    private Instant startTime;
    private Instant calculatedEndTime;
    private long totalCalendarMinutes;
    private long totalBusinessMinutes;
    private boolean isStartTimeInBusinessHours;
    private Instant nextBusinessOpening;
}

