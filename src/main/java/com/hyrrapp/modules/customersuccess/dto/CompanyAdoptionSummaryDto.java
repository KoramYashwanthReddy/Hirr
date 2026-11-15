package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyAdoptionSummaryDto {
    private Long companyId;
    private String companyName;
    private String reportingPeriod; // LAST_7_DAYS, LAST_30_DAYS, LAST_90_DAYS
    private boolean hasAuthoritativeData;
    private int activeTeamMembers;
    private int jobsCreated;
    private int jobsPublished;
    private int applicationsReceived;
    private int onboardingProgressPercentage;
    private String onboardingStatus;
    private int openBlockersCount;
    private int unresolvedCriticalTickets;
    private Double overallAdoptionScore; // 0-100 explainable score
    private Map<String, Double> categoryScores;
    private LocalDateTime calculatedAt;
}

