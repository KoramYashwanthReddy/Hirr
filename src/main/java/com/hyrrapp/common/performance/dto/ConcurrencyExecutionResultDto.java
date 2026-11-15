package com.hyrrapp.common.performance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConcurrencyExecutionResultDto {
    private String resourceId;
    private Boolean success;
    private Boolean idempotentReplay;
    private Long versionNumber;
    private Integer availableQuota;
    private Integer consumedQuota;
    private String message;
    private Long executionDurationMs;
}

