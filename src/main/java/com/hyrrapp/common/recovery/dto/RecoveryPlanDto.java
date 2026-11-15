package com.hyrrapp.common.recovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecoveryPlanDto {
    private String planId;
    private String title;
    private String incidentReference;
    private String targetEnvironment;
    private String selectedRecoveryPoint;
    private String status;
    private String initiatedBy;
    private String approvedBy;
    private String approvedAt;
    private String executionStepsJson;
    private String postValidationChecksJson;
    private String createdAt;
    private String updatedAt;
}

