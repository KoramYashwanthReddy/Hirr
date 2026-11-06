package com.hyrrapp.modules.resumeintelligence.monitoring.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeProcessingFailureAnalysisDto {
    private long totalFailedJobs;
    private long recoverableFailures;
    private long unrecoverableFailures;

    @Builder.Default
    private Map<String, Long> failuresByStage = new HashMap<>();

    @Builder.Default
    private Map<String, Long> failuresByCategory = new HashMap<>();

    @Builder.Default
    private List<ResumeProcessingJobSummaryDto> recentFailures = new ArrayList<>();
}

