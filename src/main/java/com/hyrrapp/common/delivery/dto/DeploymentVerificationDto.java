package com.hyrrapp.common.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentVerificationDto {
    private String verificationId;
    private String deploymentId;
    private Boolean healthCheckPassed;
    private Boolean databaseConnectivityPassed;
    private Boolean smokeTestsPassed;
    private Double latencyP95Ms;
    private Double errorRatePercent;
    private String verifiedAt;
    private String diagnosticLog;
}

