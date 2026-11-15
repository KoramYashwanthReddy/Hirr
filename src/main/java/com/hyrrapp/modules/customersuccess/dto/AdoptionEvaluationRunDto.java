package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdoptionEvaluationRunDto {
    private String runId;
    private String runType;
    private Integer totalCompaniesEvaluated;
    private Integer recommendationsGenerated;
    private Integer failuresCount;
    private String status;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String runSummary;
}

