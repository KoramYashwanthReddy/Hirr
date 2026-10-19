package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationOverviewReportDto {

    private long totalApplications;
    private long pendingReview;
    private long approved;
    private long rejected;
    private long changesRequested;
    private long resubmitted;
    private long backlogCount;

    private double approvalRatePercent;
    private double rejectionRatePercent;
    private double averageTurnaroundHours;
    private double medianTurnaroundHours;

    private LocalDateTime reportingPeriodStart;
    private LocalDateTime reportingPeriodEnd;
}
