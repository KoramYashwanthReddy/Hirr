package com.hyrrapp.common.processing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AcquireScheduleLockRequest {

    @NotBlank(message = "lockKey is required")
    private String lockKey;

    @NotBlank(message = "taskName is required")
    private String taskName;

    @NotBlank(message = "workerId is required")
    private String workerId;

    @Builder.Default
    private Integer lockDurationSeconds = 120;

    private String logicalPeriodKey;
}

