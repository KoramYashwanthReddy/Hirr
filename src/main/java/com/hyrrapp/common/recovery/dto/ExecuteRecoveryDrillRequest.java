package com.hyrrapp.common.recovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteRecoveryDrillRequest {
    private String planId;
    private String drillType;
    private String targetEnvironment;
}

