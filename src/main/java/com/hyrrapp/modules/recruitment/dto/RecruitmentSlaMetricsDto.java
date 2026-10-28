package com.hyrrapp.modules.recruitment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentSlaMetricsDto {

    private double averageScreeningHours;
    private double averageInterviewDecisionDays;
    private long overdueScreeningCount;
    private long overdueDecisionCount;
    private double slaCompliancePercentage;
    private double slaAdherencePercentage;

    public double getSlaAdherencePercentage() {
        return slaAdherencePercentage != 0.0 ? slaAdherencePercentage : slaCompliancePercentage;
    }
}
