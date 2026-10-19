package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationReportResponse {

    private int totalEvaluated;
    private int driftDetectedCount;
    private int repairedCount;
    private int failedCount;

    @Builder.Default
    private List<String> details = new ArrayList<>();

    private LocalDateTime completedAt;
    private String triggeredBy;
}
