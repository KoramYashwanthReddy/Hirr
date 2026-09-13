package com.hyrrapp.modules.dashboard.dto;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationAnalyticsResponse {

    private long totalApplications;
    private long activeApplications;
    private long closedApplications;
    private Map<ApplicationStatus, Long> statusDistribution;
    private long applicationsLast7Days;
    private long applicationsLast30Days;
}
