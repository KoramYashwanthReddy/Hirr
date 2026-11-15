package com.hyrrapp.modules.support.billing.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolutionPerformanceDto {

    private Double avgFirstResponseTimeMinutes;
    private Double avgResolutionTimeHours;
    private Double avgVerificationTimeHours;
    private Double reopenedCaseRatePercentage;
    private Double verificationFailureRatePercentage;
}
