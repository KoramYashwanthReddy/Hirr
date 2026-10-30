package com.hyrrapp.modules.candidate.analytics.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateAnalyticsPreferencesDto {
    private Long id;
    private Long userId;

    @NotNull
    private String defaultPeriod;

    @Min(0)
    private Integer targetApplicationsMonthly;

    @Min(0)
    private Integer targetInterviewsMonthly;

    private Boolean benchmarkVisibility;
    private LocalDateTime updatedAt;
}

