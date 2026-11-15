package com.hyrrapp.modules.support.automation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActionExecutionDto {

    private int actionOrder;
    private String actionType;
    private Object parameters;
    private String validationOutcome; // PASSED, FAILED
    private String executionOutcome; // SUCCESS, FAILED, SKIPPED
    private String resultSummary;
    private String errorDetails;
    private LocalDateTime startTime;
    private LocalDateTime completionTime;
}

