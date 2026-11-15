package com.hyrrapp.common.migration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteMigrationRequest {
    private Integer batchSize;
    private Boolean simulateFailure;
    private Integer maxBatchesToRun;
    private String executedBy;
}

