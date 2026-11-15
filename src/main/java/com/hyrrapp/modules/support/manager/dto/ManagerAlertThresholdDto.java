package com.hyrrapp.modules.support.manager.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ManagerAlertThresholdDto {
    private String thresholdId;
    private String scopeType;
    private String scopeId;
    private int maxUnassignedMinutes;
    private int breachWarningPercentage;
    private int backlogWarningThreshold;
    private int criticalResolutionMinutes;
    private String updatedBy;
    private LocalDateTime updatedAt;
}

