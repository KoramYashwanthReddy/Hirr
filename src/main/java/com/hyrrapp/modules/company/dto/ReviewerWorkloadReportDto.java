package com.hyrrapp.modules.company.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewerWorkloadReportDto {

    private Long reviewerId;
    private String reviewerName;
    private String reviewerEmail;
    private long assignedActiveCases;
    private long completedReviews;
    private double averageTurnaroundHours;
    private double slaComplianceRatePercent;
}
