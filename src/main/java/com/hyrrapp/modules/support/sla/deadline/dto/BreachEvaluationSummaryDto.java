package com.hyrrapp.modules.support.sla.deadline.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BreachEvaluationSummaryDto {

    private int evaluatedCount;
    private int breachesConfirmedCount;
    private int onTrackCount;
    private int overdueCount;
    private Instant evaluatedAt;
}

