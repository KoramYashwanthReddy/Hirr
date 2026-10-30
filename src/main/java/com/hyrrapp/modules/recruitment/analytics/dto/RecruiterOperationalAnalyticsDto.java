package com.hyrrapp.modules.recruitment.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruiterOperationalAnalyticsDto {

    private Long companyId;
    private int totalActiveRecruiters;
    private int unreviewedApplicationsCount;
    private int overdueInterviewEvaluationsCount;
    private int staleOffersCount;

    /**
     * Pipeline aging distribution:
     * "under7Days", "7To14Days", "14To30Days", "over30Days"
     */
    private Map<String, Integer> pipelineAging;

    private List<RecruiterWorkloadItemDto> recruiterWorkloads;

    private LocalDateTime calculatedAt;
}

