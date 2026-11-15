package com.hyrrapp.common.orchestration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContainerServiceDto {
    private String serviceId;
    private String clusterId;
    private String serviceName;
    private String imageReference;
    private String imageDigest;
    private String targetEnvironment;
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
    private String createdAt;
    private String updatedAt;
}

