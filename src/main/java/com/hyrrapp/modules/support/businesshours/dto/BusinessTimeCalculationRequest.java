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
public class BusinessTimeCalculationRequest {

    private String scheduleId;
    private Instant startTime;
    private Instant endTime;
    private Long targetMinutes;
}

