package com.hyrrapp.modules.billing.dunning;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DunningMetricsDto {

    private long totalCases;
    private long openCases;
    private long retriesScheduled;
    private long actionRequired;
    private long outcomePending;
    private long inGracePeriod;
    private long recoveredCount;
    private long finalFailureCount;
    private long totalAttempts;
    private double recoverySuccessRate;
    private LocalDateTime oldestOpenCaseDate;
}
