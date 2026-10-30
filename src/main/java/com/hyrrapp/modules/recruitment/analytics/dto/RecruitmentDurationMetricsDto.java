package com.hyrrapp.modules.recruitment.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentDurationMetricsDto {

    private Long companyId;
    private LocalDate startDate;
    private LocalDate endDate;

    /**
     * Time-to-screen (application created to screening status).
     */
    private MetricPercentileDto timeToScreenDays;

    /**
     * Time-to-interview (application created to first interview).
     */
    private MetricPercentileDto timeToInterviewDays;

    /**
     * Time-to-offer (application created to offer generated).
     */
    private MetricPercentileDto timeToOfferDays;

    /**
     * Time-to-hire (application created to hire confirmed).
     */
    private MetricPercentileDto timeToHireDays;

    private LocalDateTime calculatedAt;
}

