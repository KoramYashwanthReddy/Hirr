package com.hyrrapp.modules.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TimeToStageResponse {
    private Double averageTimeToInterviewDays;
    private Double averageTimeToOfferDays;
    private Double averageTimeToRejectionDays;
}
