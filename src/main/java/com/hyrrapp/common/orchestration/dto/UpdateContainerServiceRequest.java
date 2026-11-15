package com.hyrrapp.common.orchestration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateContainerServiceRequest {
    private String serviceName;
    private String imageReference;
    private String imageDigest;
    private Integer containerPort;
    private Integer hostPort;
    private String runAsUser;
    private String cpuLimit;
    private String memoryLimit;
    private Integer replicas;
    private String status;
    private String healthStatus;
    private String livenessProbePath;
    private String readinessProbePath;
}

