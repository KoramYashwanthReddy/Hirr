package com.hyrrapp.common.release.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerDeploymentRequest {
    private String strategy;
    private Boolean forceDeploy;
    private Boolean skipSmokeTests;
    private String notes;
}

