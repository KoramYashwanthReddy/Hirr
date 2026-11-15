package com.hyrrapp.common.loadrecovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerDisasterRecoveryDrillRequest {
    private String experimentId;
    private String drillType;
    private String isolatedTargetDatabase;
    private String environmentConfirmation;
}

