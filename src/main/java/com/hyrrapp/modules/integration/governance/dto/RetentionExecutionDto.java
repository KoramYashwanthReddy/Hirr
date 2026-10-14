package com.hyrrapp.modules.integration.governance.dto;

import com.hyrrapp.modules.integration.governance.model.RetentionJobStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetentionExecutionDto {
    private Long id;
    private Long companyId;
    private String policyCategory;
    private LocalDateTime cutoffDate;
    private Integer retentionDays;
    private Long eligibleRecordCount;
    private Long processedRecordCount;
    private RetentionJobStatus status;
    private Boolean isDryRun;
    private String executedBy;
    private Long executionDurationMs;
    private String details;
    private LocalDateTime createdAt;
}
